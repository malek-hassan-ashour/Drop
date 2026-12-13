package com.junkfood.seal.util

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PendingUpdateRecord(
    val tagName: String,
    val releaseName: String? = null,
    val releaseNotes: String? = null,
    val htmlUrl: String? = null,
    val publishedAt: String? = null,
    val hasApkAsset: Boolean = true,
    val assets: List<UpdateUtil.AssetsItem> = emptyList(),
    val savedAtMs: Long = 0L,
) {
    fun toRelease(): UpdateUtil.Release =
        UpdateUtil.Release(
            htmlUrl = htmlUrl,
            tagName = tagName,
            name = releaseName,
            draft = false,
            preRelease = false,
            publishedAt = publishedAt,
            assets = assets.ifEmpty { null },
            body = releaseNotes,
        )

    fun formattedVersion(): String =
        UpdateUtil.formatDisplayVersion(tagName.ifBlank { releaseName.orEmpty() })
}

interface PendingUpdateStore {
    fun load(): PendingUpdateRecord?

    fun save(record: PendingUpdateRecord)

    fun clear()
}

class MmkvPendingUpdateStore : PendingUpdateStore {
    private val json = Json { ignoreUnknownKeys = true }

    override fun load(): PendingUpdateRecord? {
        val raw = PreferenceUtil.getPendingUpdateJson()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { json.decodeFromString<PendingUpdateRecord>(raw) }.getOrNull()
    }

    override fun save(record: PendingUpdateRecord) {
        runCatching { json.encodeToString(record) }
            .onSuccess { encoded -> PreferenceUtil.savePendingUpdateJson(encoded) }
    }

    override fun clear() {
        PreferenceUtil.clearPendingUpdateJson()
    }
}

fun interface LatestReleaseFetcher {
    suspend fun fetchLatest(
        installedVersionName: String,
        installedVersionCode: Long,
    ): UpdateUtil.UpdateCheckResult
}

data class UpdatePromptUiState(
    val isVisible: Boolean = false,
    val installedVersion: String = "",
    val latestVersion: String = "",
    val releaseNotes: String = "",
    val release: UpdateUtil.Release? = null,
)

data class ManualCheckUiState(
    val isChecking: Boolean = false,
    val errorReason: UpdateUtil.UpdateErrorReason? = null,
    val errorMessage: String? = null,
)

enum class ManualCheckOutcome {
    AVAILABLE,
    UP_TO_DATE,
    ERROR,
    SKIPPED_BUSY,
}

class UpdateCoordinator(
    private val store: PendingUpdateStore,
    private val fetcher: LatestReleaseFetcher,
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val _promptState = MutableStateFlow(UpdatePromptUiState())
    val promptState: StateFlow<UpdatePromptUiState> = _promptState.asStateFlow()

    private val _manualState = MutableStateFlow(ManualCheckUiState())
    val manualState: StateFlow<ManualCheckUiState> = _manualState.asStateFlow()

    @Volatile private var launchCheckExecuted = false
    @Volatile private var promptShownInSession = false

    suspend fun checkOnAppLaunch(
        installedVersionName: String,
        installedVersionCode: Long,
        autoUpdateEnabled: Boolean = true,
    ) {
        val formattedInstalled = UpdateUtil.formatDisplayVersion(installedVersionName)
        var pending = loadValidPendingOrClear(installedVersionName, installedVersionCode)

        if (launchCheckExecuted) {
            return
        }
        launchCheckExecuted = true

        if (autoUpdateEnabled) {
            when (
                val result =
                    withContext(Dispatchers.IO) {
                        fetcher.fetchLatest(installedVersionName, installedVersionCode)
                    }
            ) {
                is UpdateUtil.UpdateCheckResult.Available -> {
                    val release = result.release
                    val record = release.toPendingRecord(nowMsProvider())
                    store.save(record)
                    pending = record
                    showPromptForSession(
                        installedVersion = formattedInstalled,
                        release = release,
                    )
                    return
                }
                UpdateUtil.UpdateCheckResult.UpToDate -> {
                    store.clear()
                    pending = null
                    return
                }
                is UpdateUtil.UpdateCheckResult.Error -> {
                    if (result.reason == UpdateUtil.UpdateErrorReason.MISSING_APK_ASSET) {
                        store.clear()
                        pending = null
                        return
                    }
                    // Network / transient API failure: keep previously stored valid pending update if any
                }
            }
        }

        val pendingRelease = pending?.toRelease()
        if (
            pending != null &&
                pending.hasApkAsset &&
                pendingRelease != null &&
                UpdateUtil.isNewerRelease(installedVersionName, installedVersionCode, pendingRelease)
        ) {
            showPromptForSession(
                installedVersion = formattedInstalled,
                release = pendingRelease,
            )
        }
    }

    suspend fun checkManually(
        installedVersionName: String,
        installedVersionCode: Long,
    ): ManualCheckOutcome {
        if (_manualState.value.isChecking) {
            return ManualCheckOutcome.SKIPPED_BUSY
        }
        _manualState.value = ManualCheckUiState(isChecking = true)
        return when (
            val result =
                withContext(Dispatchers.IO) {
                    fetcher.fetchLatest(installedVersionName, installedVersionCode)
                }
        ) {
            is UpdateUtil.UpdateCheckResult.Available -> {
                _manualState.value = ManualCheckUiState(isChecking = false)
                showManualAvailableUpdate(
                    installedVersionName = installedVersionName,
                    release = result.release,
                )
                ManualCheckOutcome.AVAILABLE
            }
            UpdateUtil.UpdateCheckResult.UpToDate -> {
                store.clear()
                _manualState.value = ManualCheckUiState(isChecking = false)
                ManualCheckOutcome.UP_TO_DATE
            }
            is UpdateUtil.UpdateCheckResult.Error -> {
                if (result.reason == UpdateUtil.UpdateErrorReason.MISSING_APK_ASSET) {
                    store.clear()
                }
                _manualState.value =
                    ManualCheckUiState(
                        isChecking = false,
                        errorReason = result.reason,
                        errorMessage = result.message,
                    )
                ManualCheckOutcome.ERROR
            }
        }
    }

    fun dismissManualError() {
        _manualState.update { it.copy(errorReason = null, errorMessage = null) }
    }

    fun showManualAvailableUpdate(
        installedVersionName: String,
        release: UpdateUtil.Release,
    ) {
        val formattedInstalled = UpdateUtil.formatDisplayVersion(installedVersionName)
        store.save(release.toPendingRecord(nowMsProvider()))
        promptShownInSession = true
        _promptState.value =
            UpdatePromptUiState(
                isVisible = true,
                installedVersion = formattedInstalled,
                latestVersion =
                    UpdateUtil.formatDisplayVersion(
                        release.tagName?.takeIf { it.isNotBlank() } ?: release.name
                    ),
                releaseNotes = release.body.orEmpty().trim(),
                release = release,
            )
    }

    fun recordPendingUpdate(release: UpdateUtil.Release) {
        store.save(release.toPendingRecord(nowMsProvider()))
        promptShownInSession = true
    }

    fun onUpdateNowClicked() {
        promptShownInSession = true
        _promptState.update { it.copy(isVisible = false) }
        // Intentionally preserve pending update until the newer version is actually installed.
    }

    fun onLaterClicked(release: UpdateUtil.Release? = null) {
        promptShownInSession = true
        val targetRelease = release ?: _promptState.value.release
        if (targetRelease != null) {
            store.save(targetRelease.toPendingRecord(nowMsProvider()))
        }
        _promptState.update { it.copy(isVisible = false) }
    }

    fun loadValidPendingOrClear(
        installedVersionName: String,
        installedVersionCode: Long,
    ): PendingUpdateRecord? {
        val existing = store.load() ?: return null
        if (!existing.hasApkAsset) {
            store.clear()
            return null
        }
        val release = existing.toRelease()
        return if (UpdateUtil.isNewerRelease(installedVersionName, installedVersionCode, release)) {
            existing
        } else {
            store.clear()
            null
        }
    }

    private fun showPromptForSession(
        installedVersion: String,
        release: UpdateUtil.Release,
    ) {
        if (promptShownInSession) return
        promptShownInSession = true
        _promptState.value =
            UpdatePromptUiState(
                isVisible = true,
                installedVersion = installedVersion,
                latestVersion =
                    UpdateUtil.formatDisplayVersion(
                        release.tagName?.takeIf { it.isNotBlank() } ?: release.name
                    ),
                releaseNotes = release.body.orEmpty().trim(),
                release = release,
            )
    }

    private fun UpdateUtil.Release.toPendingRecord(savedAtMs: Long): PendingUpdateRecord {
        val tag = tagName?.takeIf { it.isNotBlank() } ?: name.orEmpty()
        return PendingUpdateRecord(
            tagName = tag,
            releaseName = name,
            releaseNotes = body,
            htmlUrl = htmlUrl,
            publishedAt = publishedAt,
            hasApkAsset = UpdateUtil.hasValidApkAsset(this),
            assets = assets.orEmpty(),
            savedAtMs = savedAtMs,
        )
    }
}

object UpdateManager {
    private val coordinator =
        UpdateCoordinator(
            store = MmkvPendingUpdateStore(),
            fetcher =
                LatestReleaseFetcher { installedName, installedCode ->
                    UpdateUtil.checkForUpdateResult(
                        context = com.junkfood.seal.App.context,
                        installedVersionName = installedName,
                        installedVersionCode = installedCode,
                    )
                },
        )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _downloadState =
        MutableStateFlow<UpdateUtil.DownloadStatus>(UpdateUtil.DownloadStatus.NotYet)
    val downloadState: StateFlow<UpdateUtil.DownloadStatus> = _downloadState.asStateFlow()
    private var downloadJob: Job? = null

    val promptState: StateFlow<UpdatePromptUiState>
        get() = coordinator.promptState

    val manualState: StateFlow<ManualCheckUiState>
        get() = coordinator.manualState

    suspend fun checkOnAppLaunch(context: Context = com.junkfood.seal.App.context) {
        val installedName = UpdateUtil.getInstalledVersionName(context)
        val installedCode = UpdateUtil.getInstalledVersionCode(context)
        val autoEnabled = PreferenceUtil.isAutoUpdateEnabled()
        coordinator.checkOnAppLaunch(
            installedVersionName = installedName,
            installedVersionCode = installedCode,
            autoUpdateEnabled = autoEnabled,
        )
    }

    suspend fun checkManually(context: Context = com.junkfood.seal.App.context): ManualCheckOutcome {
        val installedName = UpdateUtil.getInstalledVersionName(context)
        val installedCode = UpdateUtil.getInstalledVersionCode(context)
        return coordinator.checkManually(
            installedVersionName = installedName,
            installedVersionCode = installedCode,
        )
    }

    fun dismissManualError() {
        coordinator.dismissManualError()
    }

    fun showManualAvailableUpdate(
        context: Context = com.junkfood.seal.App.context,
        release: UpdateUtil.Release,
    ) {
        _downloadState.value = UpdateUtil.DownloadStatus.NotYet
        coordinator.showManualAvailableUpdate(
            installedVersionName = UpdateUtil.getInstalledVersionName(context),
            release = release,
        )
    }

    fun recordPendingUpdate(release: UpdateUtil.Release) {
        coordinator.recordPendingUpdate(release)
    }

    fun startUpdateDownload(
        context: Context = com.junkfood.seal.App.context,
        release: UpdateUtil.Release?,
    ) {
        if (release == null) {
            SafeIntentUtil.openExternalUrl(context, DropLinks.RELEASES_URL)
            onUpdateNowClicked()
            return
        }
        val compatibleAsset =
            UpdateUtil.selectCompatibleApkAsset(release.assets, Build.SUPPORTED_ABIS.toList())
        if (compatibleAsset?.browserDownloadUrl.isNullOrBlank()) {
            val fallbackUrl =
                SafeIntentUtil.normalizeExternalUrl(release.htmlUrl.orEmpty())
                    ?: DropLinks.RELEASES_URL
            SafeIntentUtil.openExternalUrl(context, fallbackUrl)
            onUpdateNowClicked()
            return
        }
        if (downloadJob?.isActive == true) return
        val appContext = context.applicationContext
        downloadJob =
            scope.launch {
                UpdateUtil.downloadApk(appContext, release).collect { status ->
                    _downloadState.value = status
                    if (status is UpdateUtil.DownloadStatus.Finished) {
                        withContext(Dispatchers.Main) {
                            UpdateUtil.installLatestApk(appContext)
                        }
                    }
                }
            }
    }

    fun onUpdateNowClicked() {
        coordinator.onUpdateNowClicked()
    }

    fun onLaterClicked(release: UpdateUtil.Release? = null) {
        if (
            _downloadState.value !is UpdateUtil.DownloadStatus.Progress &&
                _downloadState.value !is UpdateUtil.DownloadStatus.Verifying
        ) {
            _downloadState.value = UpdateUtil.DownloadStatus.NotYet
        }
        coordinator.onLaterClicked(release)
    }
}
