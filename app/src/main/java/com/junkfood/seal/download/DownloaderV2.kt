package com.junkfood.seal.download

import android.app.PendingIntent
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.download.Task.RestartableAction.Download
import com.junkfood.seal.download.Task.RestartableAction.FetchInfo
import com.junkfood.seal.download.Task.TypeInfo
import com.junkfood.seal.util.CELLULAR_DOWNLOAD
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.SMART_RETRY_ENABLED
import com.junkfood.seal.util.SecretRedactor
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.VideoInfo
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.SSLException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent

private const val TAG = "DownloaderV2"

const val PAUSED_REASON_USER = "user_paused"
const val PAUSED_REASON_WAITING_NETWORK = "waiting_for_network"
const val PAUSED_REASON_SERVICE_TIMEOUT = "service_timeout"
const val PAUSED_REASON_APP_RESTART = "app_restarted"

enum class DropErrorCategory {
    INVALID_URL,
    UNSUPPORTED_WEBSITE,
    AUTH_OR_COOKIE,
    NETWORK,
    RATE_LIMIT,
    STORAGE_PERMISSION,
    INSUFFICIENT_STORAGE,
    ENGINE_FAILURE,
    FFMPEG_FAILURE,
    UNKNOWN,
}

data class ThroughputSnapshot(
    val speedBytesPerSec: Double = 0.0,
    val speedText: String = "0 KB/s",
    val etaText: String = "",
    val history: List<Float> = List(18) { 0f },
)

data class DropErrorInfo(
    @StringRes val titleRes: Int,
    val causeText: String,
    @StringRes val actionRes: Int,
    val technicalDetails: String,
    val category: DropErrorCategory = DropErrorCategory.UNKNOWN,
)

data class RetryDecision(
    val shouldRetry: Boolean,
    val delayMs: Long,
    val waitForNetworkFirst: Boolean = false,
)

object RetryPolicy {
    const val MAX_TRANSIENT_RETRIES = 2
    const val MAX_RATE_LIMIT_RETRIES = 1

    fun evaluate(
        category: DropErrorCategory,
        attemptIndex: Int,
        smartRetryEnabled: Boolean,
        isNetworkAvailable: Boolean,
    ): RetryDecision {
        if (!smartRetryEnabled) return RetryDecision(shouldRetry = false, delayMs = 0L)
        return when (category) {
            DropErrorCategory.NETWORK -> {
                if (!isNetworkAvailable) {
                    RetryDecision(shouldRetry = false, delayMs = 0L, waitForNetworkFirst = true)
                } else if (attemptIndex < MAX_TRANSIENT_RETRIES) {
                    val backoff = if (attemptIndex == 0) 2_000L else 5_000L
                    RetryDecision(shouldRetry = true, delayMs = backoff)
                } else {
                    RetryDecision(shouldRetry = false, delayMs = 0L)
                }
            }
            DropErrorCategory.RATE_LIMIT -> {
                if (attemptIndex < MAX_RATE_LIMIT_RETRIES) {
                    RetryDecision(shouldRetry = true, delayMs = 6_000L)
                } else {
                    RetryDecision(shouldRetry = false, delayMs = 0L)
                }
            }
            DropErrorCategory.INVALID_URL,
            DropErrorCategory.UNSUPPORTED_WEBSITE,
            DropErrorCategory.AUTH_OR_COOKIE,
            DropErrorCategory.STORAGE_PERMISSION,
            DropErrorCategory.INSUFFICIENT_STORAGE,
            DropErrorCategory.ENGINE_FAILURE,
            DropErrorCategory.FFMPEG_FAILURE,
            DropErrorCategory.UNKNOWN -> RetryDecision(shouldRetry = false, delayMs = 0L)
        }
    }
}

internal fun extractPrimaryErrorSummary(raw: String): String {
    val sanitized = SecretRedactor.redact(raw)
    val lines =
        sanitized.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
    if (lines.isEmpty()) return ""
    val prioritized =
        lines.firstOrNull { line ->
            val l = line.lowercase(Locale.ROOT)
            l.startsWith("error:") ||
                l.contains(" error:") ||
                l.contains("ffmpeg exited") ||
                l.contains("http error") ||
                l.contains("requested format is not available") ||
                l.contains("unable to extract") ||
                l.contains("postprocessing")
        }
            ?: lines.lastOrNull { !it.lowercase(Locale.ROOT).startsWith("warning:") }
            ?: lines.first()
    return prioritized.take(220)
}

internal fun formatTechnicalErrorDetails(throwable: Throwable): String {
    val rawMessage = SecretRedactor.redact((throwable.message ?: "").trim())
    val trace = SecretRedactor.redact(throwable.stackTraceToString().trim())
    return if (rawMessage.isNotBlank() && !trace.startsWith(rawMessage)) {
        "$rawMessage\n\n$trace"
    } else {
        trace.ifBlank { rawMessage }
    }
}

fun classifyDownloadError(errorState: Error): DropErrorInfo {
    val hasLiveThrowable =
        !errorState.throwable.message.isNullOrBlank() ||
            errorState.throwable.cause != null ||
            errorState.throwable.javaClass != Throwable::class.java
    if (hasLiveThrowable && errorState.errorMessage.isNullOrBlank()) {
        return classifyDownloadError(errorState.throwable)
    }
    val raw = errorState.errorMessage.orEmpty().ifBlank { errorState.throwable.message.orEmpty() }
    val details =
        errorState.technicalDetails.orEmpty().ifBlank {
            if (hasLiveThrowable) formatTechnicalErrorDetails(errorState.throwable) else raw
        }
    val classified = classifyDownloadErrorMessage(rawMessage = raw, technicalDetails = details)
    val explicitCategory =
        errorState.errorCategoryCode?.let { code ->
            runCatching { DropErrorCategory.valueOf(code) }.getOrNull()
        }
    return if (explicitCategory != null && classified.category == DropErrorCategory.UNKNOWN) {
        classified.copy(category = explicitCategory)
    } else {
        classified
    }
}

fun classifyDownloadError(throwable: Throwable): DropErrorInfo {
    val raw = SecretRedactor.redact((throwable.message ?: throwable.toString()).trim())
    val details = formatTechnicalErrorDetails(throwable)
    return classifyDownloadErrorMessage(
        rawMessage = raw,
        technicalDetails = details,
        throwable = throwable,
    )
}

internal fun classifyDownloadErrorMessage(
    rawMessage: String,
    technicalDetails: String = rawMessage,
    throwable: Throwable? = null,
): DropErrorInfo {
    val sanitizedRaw = SecretRedactor.redact(rawMessage.trim())
    val sanitizedDetails = SecretRedactor.redact(technicalDetails.trim())
    val lower = sanitizedRaw.lowercase(Locale.ROOT)
    val causeSummary = extractPrimaryErrorSummary(sanitizedRaw)

    return when {
        // 1. Insufficient storage (must precede IOException)
        lower.contains("no space") ||
            lower.contains("enospc") ||
            lower.contains("disk full") ||
            lower.contains("not enough space") ||
            lower.contains("insufficient storage") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_storage_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_insufficient_storage_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.INSUFFICIENT_STORAGE,
            )

        // 2. Storage permission / destination failure (must precede IOException)
        lower.contains("permission") ||
            lower.contains("eacces") ||
            lower.contains("eperm") ||
            lower.contains("read-only") ||
            lower.contains("erofs") ||
            lower.contains("open failed") ||
            lower.contains("cannot create directory") ||
            lower.contains("unable to open file") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_storage_permission_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_storage_permission_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.STORAGE_PERMISSION,
            )

        // 3. FFmpeg / media postprocessing failure
        lower.contains("ffmpeg") ||
            lower.contains("ffprobe") ||
            lower.contains("postprocessing") ||
            lower.contains("postprocessor") ||
            lower.contains("muxing") ||
            lower.contains("could not write header") ||
            lower.contains("moov atom") ||
            lower.contains("atomicparsley") ||
            lower.contains("mutagen") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_ffmpeg_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_ffmpeg_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.FFMPEG_FAILURE,
            )

        // 4. Rate limit
        lower.contains("429") ||
            lower.contains("too many requests") ||
            lower.contains("rate limit") ||
            lower.contains("rate-limit") ||
            lower.contains("quota exceeded") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_rate_limit_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_rate_limit_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.RATE_LIMIT,
            )

        // 5. Auth / cookies failure
        lower.contains("401") ||
            lower.contains("403") ||
            lower.contains("sign in") ||
            lower.contains("cookies") ||
            lower.contains("cookie") ||
            lower.contains("login") ||
            lower.contains("po token") ||
            lower.contains("private video") ||
            lower.contains("members-only") ||
            lower.contains("unauthorized") ||
            lower.contains("authentication") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_auth_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_auth_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.AUTH_OR_COOKIE,
            )

        // 6. Invalid URL
        throwable is MalformedURLException ||
            lower.contains("is not a valid url") ||
            lower.contains("invalid url") ||
            lower.contains("malformedurl") ||
            lower.contains("unsupported protocol") ||
            lower.contains("no url provided") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_invalid_url_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_invalid_url_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.INVALID_URL,
            )

        // 7. Network / timeout / DNS / 502-504
        throwable is SocketTimeoutException ||
            throwable is UnknownHostException ||
            throwable is ConnectException ||
            throwable is SSLException ||
            throwable is IOException ||
            lower.contains("timed out") ||
            lower.contains("timeout") ||
            lower.contains("connection reset") ||
            lower.contains("connection refused") ||
            lower.contains("connection aborted") ||
            lower.contains("network") ||
            lower.contains("unable to resolve host") ||
            lower.contains("temporarily") ||
            lower.contains("http error 502") ||
            lower.contains("http error 503") ||
            lower.contains("http error 504") ||
            lower.contains("unable to download webpage") ||
            lower.contains("eof") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_network_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_network_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.NETWORK,
            )

        // 8. Geo-locked / 404 / unsupported site
        lower.contains("geo") ||
            lower.contains("country") ||
            lower.contains("copyright") ||
            lower.contains("404") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_geo_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_geo_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.UNSUPPORTED_WEBSITE,
            )

        lower.contains("unsupported url") ||
            lower.contains("no suitable extractor") ||
            lower.contains("generic: please report") ||
            lower.contains("unavailable") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_unsupported_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_unsupported_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.UNSUPPORTED_WEBSITE,
            )

        // 9. Engine / extractor failure
        lower.contains("unable to extract") ||
            lower.contains("failed to extract") ||
            lower.contains("requested format is not available") ||
            lower.contains("no video formats found") ||
            lower.contains("player response") ||
            lower.contains("youtubedl") ||
            lower.contains("yt-dlp") ||
            lower.contains("returned non-zero") ||
            lower.contains("exit code") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_engine_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_engine_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.ENGINE_FAILURE,
            )

        // 10. Unknown fallback
        else ->
            DropErrorInfo(
                titleRes = R.string.drop_error_unknown_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_unknown_action,
                technicalDetails = sanitizedDetails,
                category = DropErrorCategory.UNKNOWN,
            )
    }
}

private fun formatSpeed(bytesPerSec: Double): String {
    if (bytesPerSec <= 0.0) return "0 KB/s"
    return when {
        bytesPerSec >= 1024.0 * 1024.0 ->
            String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
        bytesPerSec >= 1024.0 ->
            String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
        else -> String.format(Locale.US, "%.0f B/s", bytesPerSec)
    }
}

interface DownloaderV2 {
    val throughputFlow: StateFlow<ThroughputSnapshot>

    fun getTaskStateMap(): SnapshotStateMap<Task, Task.State>

    fun cancel(task: Task): Boolean

    fun cancel(taskId: String): Boolean {
        return getTaskStateMap().keys.find { it.id == taskId }?.let { cancel(it) } ?: false
    }

    fun restart(task: Task)

    /** Enqueue a [Task] with an empty [Task.State] */
    fun enqueue(task: Task)

    fun enqueue(task: Task, state: Task.State)

    fun enqueue(taskWithState: TaskFactory.TaskWithState) {
        val (task, state) = taskWithState
        enqueue(task, state)
    }

    fun remove(task: Task): Boolean

    fun getTaskLog(taskHashCode: Int): StateFlow<String> = MutableStateFlow("")

    fun pauseAll() {}

    fun resumeAll() {}

    fun clearCompletedAndFailed() {}

    fun boostTask(task: Task) {}

    fun pauseActiveTasksOnServiceTimeout() {}
}

internal object FakeDownloaderV2 : DownloaderV2 {
    override val throughputFlow: StateFlow<ThroughputSnapshot> =
        MutableStateFlow(ThroughputSnapshot())

    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return mutableStateMapOf()
    }

    override fun cancel(task: Task): Boolean = false

    override fun restart(task: Task) {}

    override fun enqueue(task: Task) {}

    override fun enqueue(task: Task, state: Task.State) {}

    override fun remove(task: Task): Boolean = true
}

@OptIn(FlowPreview::class)
class DownloaderV2Impl(private val appContext: Context) : DownloaderV2, KoinComponent {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mapLock = Any()
    private val taskStateMap = mutableStateMapOf<Task, Task.State>()
    private val snapshotFlow = snapshotFlow { synchronized(mapLock) { taskStateMap.toMap() } }
    private val taskSpeeds = ConcurrentHashMap<String, Double>()
    private val taskEtas = ConcurrentHashMap<String, String>()
    private val taskLogs = ConcurrentHashMap<Int, MutableStateFlow<String>>()

    private val _throughputFlow = MutableStateFlow(ThroughputSnapshot())
    override val throughputFlow: StateFlow<ThroughputSnapshot> = _throughputFlow.asStateFlow()

    override fun getTaskLog(taskHashCode: Int): StateFlow<String> =
        taskLogs.getOrPut(taskHashCode) { MutableStateFlow("") }.asStateFlow()

    private fun appendTaskLog(task: Task, line: String) {
        val cleaned = SecretRedactor.redactLine(line.trimEnd())
        if (cleaned.isBlank()) return
        val flow = taskLogs.getOrPut(task.hashCode()) { MutableStateFlow("") }
        flow.update { current ->
            val combined = if (current.isEmpty()) cleaned else "$current\n$cleaned"
            if (combined.length > 20_000) combined.takeLast(20_000) else combined
        }
    }

    private fun isSuitableNetworkAvailable(): Boolean {
        val cm =
            appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
        val allowCellular = CELLULAR_DOWNLOAD.getBoolean()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val isUnmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            hasInternet && (allowCellular || isUnmetered)
        } else {
            @Suppress("DEPRECATION")
            val activeInfo = cm.activeNetworkInfo ?: return false
            activeInfo.isConnected && (allowCellular || !cm.isActiveNetworkMetered)
        }
    }

    private fun registerConnectivityObserver() {
        val cm =
            appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    resumeTasksWaitingForNetwork()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    resumeTasksWaitingForNetwork()
                }
            }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
            .onFailure { Log.w(TAG, "Unable to register default network callback", it) }
    }

    private fun resumeTasksWaitingForNetwork() {
        if (!isSuitableNetworkAvailable()) return
        val waitingTasks =
            synchronized(mapLock) {
                taskStateMap.entries
                    .filter { (_, state) ->
                        state.waitingForNetwork ||
                            (state.downloadState as? Canceled)?.pausedReason ==
                                PAUSED_REASON_WAITING_NETWORK
                    }
                    .map { it.key }
            }
        if (waitingTasks.isEmpty()) return
        waitingTasks.forEach { task ->
            synchronized(mapLock) {
                val existing = taskStateMap[task] ?: return@forEach
                taskStateMap[task] = existing.copy(waitingForNetwork = false)
            }
            restart(task)
        }
    }

    init {
        registerConnectivityObserver()

        scope.launch(Dispatchers.Default) {
            snapshotFlow
                .distinctUntilChangedBy { it.schedulingSignature() }
                .onEach { doYourWork() }
                .map { it.countRunning() }
                .distinctUntilChanged()
                .collect { activeCount ->
                    if (activeCount > 0) {
                        App.startService()
                        NotificationUtil.updateServiceNotificationForActiveCount(activeCount)
                    } else {
                        App.stopService()
                        taskSpeeds.clear()
                        taskEtas.clear()
                        _throughputFlow.update { prev ->
                            prev.copy(
                                speedBytesPerSec = 0.0,
                                speedText = "0 KB/s",
                                etaText = "",
                                history = (prev.history.drop(1) + 0f),
                            )
                        }
                    }
                }
        }

        scope.launch(Dispatchers.IO) {
            enqueueFromBackup()

            snapshotFlow
                .map { it.filter { entry -> entry.value.downloadState !is Completed } }
                .distinctUntilChangedBy { it.persistenceSignature() }
                .debounce(600L)
                .collect { persistable ->
                    PreferenceUtil.encodeTaskListBackup(persistable)
                }
        }

        // Periodic throughput sampler while downloads are active
        scope.launch(Dispatchers.Default) {
            while (true) {
                delay(1000L)
                val runningCount = synchronized(mapLock) { taskStateMap.countRunning() }
                if (runningCount > 0) {
                    val totalSpeed = taskSpeeds.values.sum()
                    val bestEta = taskEtas.values.firstOrNull { it.isNotBlank() }.orEmpty()
                    val mbps = (totalSpeed / (1024.0 * 1024.0)).toFloat().coerceAtLeast(0f)
                    _throughputFlow.update { prev ->
                        prev.copy(
                            speedBytesPerSec = totalSpeed,
                            speedText = formatSpeed(totalSpeed),
                            etaText = bestEta,
                            history = (prev.history.drop(1) + mbps).takeLast(18),
                        )
                    }
                }
            }
        }
    }

    private fun persistBackupNow() {
        val snapshot =
            synchronized(mapLock) {
                taskStateMap.filter { entry -> entry.value.downloadState !is Completed }.toMap()
            }
        PreferenceUtil.encodeTaskListBackup(snapshot)
    }

    private fun hasPartialTransferFiles(taskId: String): Boolean {
        val candidates =
            listOf(
                FileUtil.getTaskTempDir(taskId),
                FileUtil.getStagingDownloadDir(taskId),
            )
        return candidates.any { dir ->
            dir.exists() &&
                dir.walkTopDown().any { file ->
                    file.isFile &&
                        file.length() > 0L &&
                        (file.name.endsWith(".part", ignoreCase = true) ||
                            file.name.endsWith(".aria2", ignoreCase = true) ||
                            file.name.endsWith(".ytdl", ignoreCase = true))
                }
        }
    }

    private fun enqueueFromBackup() {
        val taskList =
            PreferenceUtil.decodeTaskListBackup()
                .filter { it.value.downloadState !is Completed }
                .mapValues { (task, state) ->
                    val preState = state.downloadState
                    val downloadState =
                        when (preState) {
                            is FetchingInfo,
                            Idle ->
                                Canceled(
                                    action = FetchInfo,
                                    pausedReason = PAUSED_REASON_APP_RESTART,
                                    resumableHint = false,
                                )
                            is Running -> {
                                val bytes = maxOf(preState.downloadedBytes, state.downloadedBytes)
                                val total = maxOf(preState.totalBytes, state.totalBytes)
                                val canResumeHint =
                                    (bytes > 0L || preState.progress > 0f) &&
                                        hasPartialTransferFiles(task.id)
                                Canceled(
                                    action = Download,
                                    progress = preState.progress,
                                    downloadedBytes = bytes,
                                    totalBytes = total,
                                    pausedReason = PAUSED_REASON_APP_RESTART,
                                    resumableHint = canResumeHint,
                                )
                            }
                            ReadyWithInfo ->
                                Canceled(
                                    action = Download,
                                    progress = null,
                                    downloadedBytes = state.downloadedBytes,
                                    totalBytes = state.totalBytes,
                                    pausedReason = PAUSED_REASON_APP_RESTART,
                                    resumableHint = hasPartialTransferFiles(task.id),
                                )
                            else -> preState
                        }
                    state.copy(
                        downloadState = downloadState,
                        waitingForNetwork = false,
                        resumableHint = (downloadState as? Canceled)?.resumableHint ?: state.resumableHint,
                    )
                }
        synchronized(mapLock) {
            taskList.forEach { (task, state) -> taskStateMap[task] = state }
        }
    }

    private fun Map<Task, Task.State>.countRunning(): Int = count { (_, state) ->
        state.downloadState is Running || state.downloadState is FetchingInfo
    }

    private fun Map<Task, Task.State>.schedulingSignature(): List<Pair<String, Int>> =
        entries
            .map { (task, state) ->
                val stateCode =
                    when (state.downloadState) {
                        Idle -> 0
                        is FetchingInfo -> 1
                        ReadyWithInfo -> 2
                        is Running -> 3
                        is Canceled -> 4
                        is Error -> 5
                        is Completed -> 6
                    }
                task.id to stateCode
            }
            .sortedBy { it.first }

    private fun Map<Task, Task.State>.persistenceSignature(): List<String> =
        entries
            .map { (task, state) ->
                val pctBucket =
                    when (val dl = state.downloadState) {
                        is Running -> ((dl.progress * 20f).toInt())
                        is Canceled -> ((dl.progress ?: 0f) * 20f).toInt()
                        else -> -1
                    }
                "${task.id}:${state.downloadState::class.simpleName}:$pctBucket:${state.retryCount}:${state.waitingForNetwork}"
            }
            .sorted()

    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return taskStateMap
    }

    private fun hasActiveDuplicate(task: Task): Boolean {
        val normalizedUrl = task.url.trim()
        return taskStateMap.entries.any { (existingTask, state) ->
            existingTask.url.trim() == normalizedUrl &&
                existingTask.type == task.type &&
                (state.downloadState is Idle ||
                    state.downloadState is FetchingInfo ||
                    state.downloadState is ReadyWithInfo ||
                    state.downloadState is Running)
        }
    }

    override fun enqueue(task: Task) {
        synchronized(mapLock) {
            if (hasActiveDuplicate(task)) {
                ToastUtil.makeToastSuspend(appContext.getString(R.string.drop_duplicate_task))
                return
            }
            taskStateMap +=
                task to
                    Task.State(
                        downloadState = Idle,
                        videoInfo = null,
                        viewState = Task.ViewState(url = task.url, title = task.url),
                    )
        }
    }

    override fun enqueue(task: Task, state: Task.State) {
        synchronized(mapLock) {
            if (hasActiveDuplicate(task)) {
                ToastUtil.makeToastSuspend(appContext.getString(R.string.drop_duplicate_task))
                return
            }
            taskStateMap += task to state
        }
    }

    override fun remove(task: Task): Boolean {
        taskSpeeds.remove(task.id)
        taskEtas.remove(task.id)
        taskLogs.remove(task.hashCode())
        val preState = synchronized(mapLock) { taskStateMap[task]?.downloadState }
        if (preState is DownloadState.Cancelable) {
            runCatching { YoutubeDL.destroyProcessById(preState.taskId) }
            preState.job.cancel()
        }
        runCatching { FileUtil.getTaskTempDir(task.id).deleteRecursively() }
        runCatching { FileUtil.getStagingDownloadDir(task.id).deleteRecursively() }
        NotificationUtil.cancelNotification(task.notificationId)
        return synchronized(mapLock) {
            if (taskStateMap.contains(task)) {
                taskStateMap.remove(task)
                true
            } else {
                false
            }
        }
    }

    override fun cancel(task: Task): Boolean {
        taskSpeeds.remove(task.id)
        taskEtas.remove(task.id)
        return task.cancelImpl(pausedReason = PAUSED_REASON_USER)
    }

    override fun pauseActiveTasksOnServiceTimeout() {
        val activeTasks =
            synchronized(mapLock) {
                taskStateMap.entries
                    .filter { (_, state) ->
                        state.downloadState is Running || state.downloadState is FetchingInfo
                    }
                    .map { it.key }
            }
        activeTasks.forEach { task ->
            taskSpeeds.remove(task.id)
            taskEtas.remove(task.id)
            task.cancelImpl(pausedReason = PAUSED_REASON_SERVICE_TIMEOUT)
        }
        persistBackupNow()
    }

    override fun restart(task: Task) {
        task.restartImpl()
    }

    override fun pauseAll() {
        val activeTasks =
            synchronized(mapLock) {
                taskStateMap.entries
                    .filter { (_, state) ->
                        state.downloadState is Running ||
                            state.downloadState is FetchingInfo ||
                            state.downloadState is Idle ||
                            state.downloadState is ReadyWithInfo
                    }
                    .map { it.key }
            }
        activeTasks.forEach { cancel(it) }
    }

    override fun resumeAll() {
        val restartable =
            synchronized(mapLock) {
                taskStateMap.entries
                    .filter { (_, state) -> state.downloadState is DownloadState.Restartable }
                    .map { it.key }
            }
        restartable.forEach { restart(it) }
    }

    override fun clearCompletedAndFailed() {
        val toRemove =
            synchronized(mapLock) {
                taskStateMap.entries
                    .filter { (_, state) ->
                        state.downloadState is Completed ||
                            state.downloadState is Error ||
                            state.downloadState is Canceled
                    }
                    .map { it.key }
            }
        toRemove.forEach { remove(it) }
    }

    override fun boostTask(task: Task) {
        val currentState = synchronized(mapLock) { taskStateMap[task]?.downloadState } ?: return
        if (currentState is DownloadState.Restartable) {
            restart(task)
        }
        doYourWork()
    }

    private var Task.state: Task.State?
        get() = synchronized(mapLock) { taskStateMap[this] }
        set(value) {
            if (value == null) return
            synchronized(mapLock) { taskStateMap[this] = value }
        }

    private var Task.downloadState: DownloadState?
        get() = state?.downloadState
        set(value) {
            if (value == null) return
            synchronized(mapLock) {
                val prevState = taskStateMap[this] ?: return
                taskStateMap[this] = prevState.copy(downloadState = value)
            }
        }

    private var Task.info: VideoInfo?
        get() = state?.videoInfo
        set(value) {
            synchronized(mapLock) {
                val prevState = taskStateMap[this] ?: return
                taskStateMap[this] = prevState.copy(videoInfo = value)
            }
        }

    private var Task.viewState: Task.ViewState
        get() = state?.viewState ?: Task.ViewState(url = url, title = url)
        set(value) {
            synchronized(mapLock) {
                val prevState = taskStateMap[this] ?: return
                taskStateMap[this] = prevState.copy(viewState = value)
            }
        }

    private val Task.notificationId: Int
        get() = id.hashCode()

    private fun Task.updateTelemetry(
        downloadedBytes: Long? = null,
        totalBytes: Long? = null,
        retryCount: Int? = null,
        lastErrorSummary: String? = null,
        errorCategoryCode: String? = null,
        resumableHint: Boolean? = null,
        waitingForNetwork: Boolean? = null,
    ) {
        synchronized(mapLock) {
            val prev = taskStateMap[this] ?: return
            taskStateMap[this] =
                prev.copy(
                    downloadedBytes = downloadedBytes ?: prev.downloadedBytes,
                    totalBytes = totalBytes ?: prev.totalBytes,
                    retryCount = retryCount ?: prev.retryCount,
                    lastErrorSummary = lastErrorSummary ?: prev.lastErrorSummary,
                    errorCategoryCode = errorCategoryCode ?: prev.errorCategoryCode,
                    resumableHint = resumableHint ?: prev.resumableHint,
                    waitingForNetwork = waitingForNetwork ?: prev.waitingForNetwork,
                )
        }
    }

    private fun doYourWork() {
        synchronized(mapLock) {
            val maxConcurrency = PreferenceUtil.getMaxConcurrentDownloads()
            var runningCount = taskStateMap.countRunning()
            if (runningCount >= maxConcurrency) return

            val pending =
                taskStateMap.entries
                    .sortedBy { (_, state) -> state.downloadState }
                    .filter { (_, state) ->
                        state.downloadState == ReadyWithInfo || state.downloadState == Idle
                    }

            for ((task, state) in pending) {
                if (runningCount >= maxConcurrency) break
                when (state.downloadState) {
                    Idle -> {
                        task.prepare()
                        runningCount++
                    }
                    ReadyWithInfo -> {
                        task.download()
                        runningCount++
                    }
                    else -> {}
                }
            }
        }
    }

    private fun Task.prepare() {
        if (downloadState != Idle) return
        if (type is TypeInfo.CustomCommand) {
            execute()
        } else {
            fetchInfo()
        }
    }

    private fun Task.fetchInfo() {
        if (downloadState != Idle) return
        val task = this
        val taskInfo = task.type
        val playlistIndex = if (taskInfo is TypeInfo.Playlist) taskInfo.index else null
        updateTelemetry(waitingForNetwork = false)
        scope
            .launch(Dispatchers.IO) {
                val smartRetry = SMART_RETRY_ENABLED.getBoolean(true)
                var attempt = 0
                var attemptedSelfHeal = false
                var result: Result<VideoInfo>
                var pausedForNetwork = false
                while (true) {
                    result =
                        DownloadUtil.fetchVideoInfoFromUrl(
                            url = url,
                            playlistIndex = playlistIndex,
                            preferences = preferences,
                            taskKey = id,
                            attemptLogger = { logLine -> appendTaskLog(task, logLine) },
                        )
                    val err = result.exceptionOrNull()
                    if (err == null || err is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                        break
                    }
                    if (!attemptedSelfHeal && UpdateUtil.isExtractorOrOutdatedEngineFailure(err)) {
                        attemptedSelfHeal = true
                        appendTaskLog(task, "[engine] attempting yt-dlp self-heal update...")
                        if (UpdateUtil.trySelfHealEngineIfNeeded()) {
                            continue
                        }
                    }
                    val classified = classifyDownloadError(err)
                    val decision =
                        RetryPolicy.evaluate(
                            category = classified.category,
                            attemptIndex = attempt,
                            smartRetryEnabled = smartRetry,
                            isNetworkAvailable = isSuitableNetworkAvailable(),
                        )
                    if (decision.waitForNetworkFirst) {
                        pausedForNetwork = true
                        break
                    }
                    if (!decision.shouldRetry) {
                        break
                    }
                    attempt++
                    task.updateTelemetry(retryCount = attempt)
                    appendTaskLog(task, "[retry] attempt #$attempt after ${decision.delayMs}ms (${classified.category})")
                    delay(decision.delayMs)
                }

                if (pausedForNetwork) {
                    NotificationUtil.cancelNotification(notificationId)
                    synchronized(mapLock) {
                        val prev = taskStateMap[task] ?: return@synchronized
                        taskStateMap[task] =
                            prev.copy(
                                downloadState =
                                    Canceled(
                                        action = FetchInfo,
                                        pausedReason = PAUSED_REASON_WAITING_NETWORK,
                                    ),
                                waitingForNetwork = true,
                            )
                    }
                    return@launch
                }

                result
                    .onSuccess {
                        info = it
                        val approxTotal =
                            it.fileSize?.takeIf { s -> s > 0.0 }?.toLong()
                                ?: it.fileSizeApprox?.takeIf { s -> s > 0.0 }?.toLong()
                                ?: 0L
                        task.updateTelemetry(
                            totalBytes = approxTotal,
                            lastErrorSummary = null,
                            errorCategoryCode = null,
                            waitingForNetwork = false,
                        )
                        downloadState = ReadyWithInfo
                        viewState = Task.ViewState.fromVideoInfo(it)
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                            return@onFailure
                        }
                        val errInfo = classifyDownloadError(throwable)
                        appendTaskLog(task, "[fatal:${errInfo.category}] ${errInfo.technicalDetails}")
                        synchronized(mapLock) {
                            val prev = taskStateMap[task] ?: return@synchronized
                            taskStateMap[task] =
                                prev.copy(
                                    downloadState =
                                        Error(
                                            throwable = throwable,
                                            action = FetchInfo,
                                            errorCategoryCode = errInfo.category.name,
                                            errorMessage = errInfo.causeText,
                                            technicalDetails = errInfo.technicalDetails,
                                            retryCount = attempt,
                                        ),
                                    retryCount = attempt,
                                    lastErrorSummary = errInfo.causeText,
                                    errorCategoryCode = errInfo.category.name,
                                    waitingForNetwork = false,
                                )
                        }
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.fetch_info_error_msg,
                            notificationId = notificationId,
                            report = errInfo.technicalDetails,
                            contentTextOverride = appContext.getString(errInfo.titleRes),
                        )
                    }
            }
            .also { job -> downloadState = FetchingInfo(job = job, taskId = id) }
    }

    private fun Task.download() {
        if (downloadState != ReadyWithInfo || info == null) return
        if (type is TypeInfo.CustomCommand) {
            execute()
            return
        }
        val task = this
        updateTelemetry(waitingForNetwork = false)
        scope
            .launch(Dispatchers.IO) {
                val smartRetry = SMART_RETRY_ENABLED.getBoolean(true)
                var attempt = 0
                var attemptedSelfHeal = false
                var result: Result<List<String>>
                var pausedForNetwork = false
                while (true) {
                    result =
                        DownloadUtil.downloadVideo(
                            videoInfo = info,
                            taskId = id,
                            downloadPreferences = preferences,
                            progressCallback = { progressPercentage, _, text ->
                                val sanitizedLine = SecretRedactor.redactLine(text)
                                val parsed =
                                    DownloadProgressParser.parseLine(
                                        sanitizedLine,
                                        fallbackPercent = progressPercentage,
                                    )
                                val progress = progressPercentage / 100f
                                if (parsed.speedBytesPerSec > 0.0) {
                                    taskSpeeds[id] = parsed.speedBytesPerSec
                                }
                                if (parsed.etaText.isNotBlank()) {
                                    taskEtas[id] = parsed.etaText
                                }
                                synchronized(mapLock) {
                                    val prevTaskState = taskStateMap[task]
                                    val preState = prevTaskState?.downloadState
                                    if (preState is Running) {
                                        val nextDownloaded =
                                            parsed.downloadedBytes
                                                ?: preState.downloadedBytes
                                        val nextTotal =
                                            parsed.totalBytes
                                                ?: preState.totalBytes.takeIf { it > 0L }
                                                ?: prevTaskState.totalBytes
                                        taskStateMap[task] =
                                            prevTaskState.copy(
                                                downloadState =
                                                    preState.copy(
                                                        progress = progress,
                                                        progressText = sanitizedLine,
                                                        downloadedBytes = nextDownloaded,
                                                        totalBytes = nextTotal,
                                                    ),
                                                downloadedBytes = maxOf(prevTaskState.downloadedBytes, nextDownloaded),
                                                totalBytes = maxOf(prevTaskState.totalBytes, nextTotal),
                                                resumableHint = nextDownloaded > 0L,
                                            )
                                        NotificationUtil.notifyProgress(
                                            notificationId = notificationId,
                                            progress = progressPercentage.toInt(),
                                            text = sanitizedLine,
                                            title = viewState.title,
                                            taskId = id,
                                        )
                                    }
                                }
                            },
                            attemptLogger = { logLine -> appendTaskLog(task, logLine) },
                        )
                    val err = result.exceptionOrNull()
                    if (err == null || err is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                        break
                    }
                    if (!attemptedSelfHeal && UpdateUtil.isExtractorOrOutdatedEngineFailure(err)) {
                        attemptedSelfHeal = true
                        appendTaskLog(task, "[engine] attempting yt-dlp self-heal update...")
                        taskSpeeds.remove(id)
                        taskEtas.remove(id)
                        synchronized(mapLock) {
                            val preState = taskStateMap[task]?.downloadState
                            if (preState is Running) {
                                downloadState =
                                    preState.copy(
                                        progress = -1f,
                                        progressText = appContext.getString(R.string.drop_notif_preparing_desc),
                                    )
                            }
                        }
                        if (UpdateUtil.trySelfHealEngineIfNeeded()) {
                            continue
                        }
                    }
                    val classified = classifyDownloadError(err)
                    val decision =
                        RetryPolicy.evaluate(
                            category = classified.category,
                            attemptIndex = attempt,
                            smartRetryEnabled = smartRetry,
                            isNetworkAvailable = isSuitableNetworkAvailable(),
                        )
                    if (decision.waitForNetworkFirst) {
                        pausedForNetwork = true
                        break
                    }
                    if (!decision.shouldRetry) {
                        break
                    }
                    attempt++
                    taskSpeeds.remove(id)
                    taskEtas.remove(id)
                    synchronized(mapLock) {
                        val prevState = taskStateMap[task]
                        val preState = prevState?.downloadState
                        if (preState is Running && prevState != null) {
                            taskStateMap[task] =
                                prevState.copy(
                                    downloadState =
                                        preState.copy(
                                            progress = preState.progress,
                                            progressText =
                                                appContext.getString(
                                                    R.string.drop_retrying_attempt,
                                                    attempt,
                                                    RetryPolicy.MAX_TRANSIENT_RETRIES,
                                                ),
                                        ),
                                    retryCount = attempt,
                                )
                        }
                    }
                    appendTaskLog(task, "[retry] attempt #$attempt after ${decision.delayMs}ms (${classified.category})")
                    delay(decision.delayMs)
                }

                if (pausedForNetwork) {
                    taskSpeeds.remove(id)
                    taskEtas.remove(id)
                    NotificationUtil.cancelNotification(notificationId)
                    synchronized(mapLock) {
                        val prev = taskStateMap[task] ?: return@synchronized
                        val running = prev.downloadState as? Running
                        val canResume =
                            ((running?.downloadedBytes ?: prev.downloadedBytes) > 0L) &&
                                hasPartialTransferFiles(task.id)
                        taskStateMap[task] =
                            prev.copy(
                                downloadState =
                                    Canceled(
                                        action = Download,
                                        progress = running?.progress,
                                        downloadedBytes = running?.downloadedBytes ?: prev.downloadedBytes,
                                        totalBytes = running?.totalBytes ?: prev.totalBytes,
                                        pausedReason = PAUSED_REASON_WAITING_NETWORK,
                                        resumableHint = canResume,
                                    ),
                                waitingForNetwork = true,
                                resumableHint = canResume,
                            )
                    }
                    return@launch
                }

                result
                    .onSuccess { pathList ->
                        taskSpeeds.remove(id)
                        taskEtas.remove(id)
                        appendTaskLog(
                            task,
                            "[completed] files=${pathList.joinToString()}",
                        )
                        synchronized(mapLock) {
                            val prev = taskStateMap[task]
                            if (prev != null) {
                                taskStateMap[task] =
                                    prev.copy(
                                        downloadState = Completed(pathList.firstOrNull()),
                                        waitingForNetwork = false,
                                        lastErrorSummary = null,
                                        errorCategoryCode = null,
                                    )
                            }
                        }

                        val text =
                            appContext.getString(
                                if (pathList.isEmpty()) R.string.status_completed
                                else R.string.download_finish_notification
                            )
                        FileUtil.createIntentForOpeningFile(pathList.firstOrNull()).run {
                            NotificationUtil.finishNotification(
                                notificationId,
                                title = viewState.title,
                                text = text,
                                intent =
                                    if (this != null)
                                        PendingIntent.getActivity(
                                            appContext,
                                            notificationId,
                                            this,
                                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                                        )
                                    else null,
                            )
                        }
                    }
                    .onFailure { throwable ->
                        taskSpeeds.remove(id)
                        taskEtas.remove(id)
                        if (throwable is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                            return@onFailure
                        }
                        val errInfo = classifyDownloadError(throwable)
                        appendTaskLog(task, "[fatal:${errInfo.category}] ${errInfo.technicalDetails}")
                        synchronized(mapLock) {
                            val prev = taskStateMap[task] ?: return@synchronized
                            taskStateMap[task] =
                                prev.copy(
                                    downloadState =
                                        Error(
                                            throwable = throwable,
                                            action = Download,
                                            errorCategoryCode = errInfo.category.name,
                                            errorMessage = errInfo.causeText,
                                            technicalDetails = errInfo.technicalDetails,
                                            retryCount = attempt,
                                        ),
                                    retryCount = attempt,
                                    lastErrorSummary = errInfo.causeText,
                                    errorCategoryCode = errInfo.category.name,
                                    waitingForNetwork = false,
                                )
                        }
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.download_error_msg,
                            notificationId = notificationId,
                            report = errInfo.technicalDetails,
                            contentTextOverride = appContext.getString(errInfo.titleRes),
                        )
                    }
            }
            .also { job -> downloadState = Running(job = job, taskId = id) }
    }

    private fun Task.cancelImpl(pausedReason: String = PAUSED_REASON_USER): Boolean {
        val currentState = state
        when (val preState = currentState?.downloadState) {
            is DownloadState.Cancelable -> {
                runCatching { YoutubeDL.destroyProcessById(preState.taskId) }
                preState.job.cancel()
                val progress = if (preState is Running) preState.progress else null
                val downloaded =
                    if (preState is Running) maxOf(preState.downloadedBytes, currentState.downloadedBytes)
                    else currentState.downloadedBytes
                val total =
                    if (preState is Running) maxOf(preState.totalBytes, currentState.totalBytes)
                    else currentState.totalBytes
                val canResumeHint =
                    (downloaded > 0L || (progress != null && progress > 0f)) &&
                        hasPartialTransferFiles(id)
                NotificationUtil.cancelNotification(notificationId)
                synchronized(mapLock) {
                    val latest = taskStateMap[this] ?: return true
                    taskStateMap[this] =
                        latest.copy(
                            downloadState =
                                Canceled(
                                    action = preState.action,
                                    progress = progress,
                                    downloadedBytes = downloaded,
                                    totalBytes = total,
                                    pausedReason = pausedReason,
                                    resumableHint = canResumeHint,
                                ),
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            resumableHint = canResumeHint,
                            waitingForNetwork = false,
                        )
                }
                return true
            }
            Idle -> {
                downloadState = Canceled(action = FetchInfo, pausedReason = pausedReason)
            }
            ReadyWithInfo -> {
                downloadState =
                    Canceled(
                        action = Download,
                        downloadedBytes = currentState.downloadedBytes,
                        totalBytes = currentState.totalBytes,
                        pausedReason = pausedReason,
                        resumableHint = hasPartialTransferFiles(id),
                    )
            }
            else -> {
                return false
            }
        }
        return true
    }

    private fun Task.restartImpl() {
        when (val preState = downloadState) {
            is DownloadState.Restartable -> {
                updateTelemetry(waitingForNetwork = false)
                downloadState =
                    when (preState.action) {
                        Download -> if (info != null) ReadyWithInfo else Idle
                        FetchInfo -> Idle
                    }
            }
            else -> {}
        }
    }

    private fun Task.execute() {
        if (downloadState != Idle || type !is TypeInfo.CustomCommand) return
        val template = type.template
        val task = this
        scope
            .launch(Dispatchers.IO) {
                DownloadUtil.executeCustomCommandTask(url, id, template, preferences) {
                        progressPercentage,
                        _,
                        text ->
                        val sanitized = SecretRedactor.redactLine(text)
                        val progress = progressPercentage / 100f
                        synchronized(mapLock) {
                            val preState = taskStateMap[task]?.downloadState
                            if (preState is Running) {
                                downloadState =
                                    preState.copy(progress = progress, progressText = sanitized)
                                NotificationUtil.makeNotificationForCustomCommand(
                                    notificationId = notificationId,
                                    taskId = id,
                                    progress = progressPercentage.toInt(),
                                    templateName = template.name,
                                    taskUrl = url,
                                    text = sanitized,
                                )
                            }
                        }
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                            return@onFailure
                        }
                        val errInfo = classifyDownloadError(throwable)
                        appendTaskLog(task, "[fatal:${errInfo.category}] ${errInfo.technicalDetails}")
                        synchronized(mapLock) {
                            val prev = taskStateMap[task] ?: return@synchronized
                            taskStateMap[task] =
                                prev.copy(
                                    downloadState =
                                        Error(
                                            throwable = throwable,
                                            action = Download,
                                            errorCategoryCode = errInfo.category.name,
                                            errorMessage = errInfo.causeText,
                                            technicalDetails = errInfo.technicalDetails,
                                        ),
                                    lastErrorSummary = errInfo.causeText,
                                    errorCategoryCode = errInfo.category.name,
                                    waitingForNetwork = false,
                                )
                        }
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.download_error_msg,
                            notificationId = notificationId,
                            report = errInfo.technicalDetails,
                            contentTextOverride = appContext.getString(errInfo.titleRes),
                        )
                    }
                    .onSuccess {
                        downloadState = Completed(null)
                        val text = appContext.getString(R.string.status_completed)
                        NotificationUtil.finishNotification(
                            notificationId = notificationId,
                            title = viewState.title,
                            text = text,
                            intent = null,
                        )
                    }
            }
            .also { downloadState = Running(job = it, taskId = id) }
    }
}
