package com.junkfood.seal.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.R
import com.junkfood.seal.download.EngineDailyUpdateWorker
import com.junkfood.seal.util.FileUtil.getFileProvider
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateLong
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody

object UpdateUtil {

    private const val OWNER = DropLinks.GITHUB_OWNER
    private const val REPO = DropLinks.GITHUB_REPO
    private const val ARM64 = "arm64-v8a"
    private const val ARM32 = "armeabi-v7a"
    private const val X86 = "x86"
    private const val X64 = "x86_64"
    private const val TAG = "UpdateUtil"

    private val ABI_TOKENS = listOf(ARM64, ARM32, "armeabi", X64, X86)
    private val SHA256_REGEX = Regex("""\b([A-Fa-f0-9]{64})\b""")
    private val VERSION_CODE_REGEX =
        Regex("""(?:version[\s_-]*code|versionCode)\s*[:=]\s*([0-9_]+)""", RegexOption.IGNORE_CASE)

    private val client =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

    private fun latestReleaseRequest(): Request =
        Request.Builder()
            .url(DropLinks.LATEST_RELEASE_API_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "DropDownloader-Android")
            .build()

    private fun releasesRequest(): Request =
        Request.Builder()
            .url(DropLinks.RELEASES_API_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "DropDownloader-Android")
            .build()

    private val jsonFormat = Json { ignoreUnknownKeys = true }

    enum class UpdateErrorReason {
        NETWORK_ERROR,
        HTTP_ERROR,
        INVALID_RESPONSE,
        MISSING_APK_ASSET,
    }

    class MissingApkAssetException(message: String) : IllegalStateException(message)

    sealed class UpdateCheckResult {
        data class Available(val release: Release, val expectedSha256: String?) : UpdateCheckResult()

        data object UpToDate : UpdateCheckResult()

        data class Error(
            val message: String,
            val cause: Throwable? = null,
            val reason: UpdateErrorReason = UpdateErrorReason.NETWORK_ERROR,
        ) : UpdateCheckResult()
    }

    private val ytDlpBinaryLock = java.util.concurrent.locks.ReentrantReadWriteLock()
    private val engineUpdateMutex = Mutex()
    @Volatile private var lastSelfHealAttemptAtMs: Long = 0L
    private const val SELF_HEAL_COOLDOWN_MS = 10 * 60 * 1000L
    private const val ENGINE_DAILY_WORK_NAME = "drop_engine_daily_update"

    fun <T> withYtDlpExecutionLock(block: () -> T): T {
        val readLock = ytDlpBinaryLock.readLock()
        readLock.lock()
        return try {
            block()
        } finally {
            readLock.unlock()
        }
    }

    suspend fun updateYtDlp(): YoutubeDL.UpdateStatus? =
        withContext(Dispatchers.IO) {
            engineUpdateMutex.withLock {
                App.ensureEngineInitialized()
                val primaryChannel =
                    when (YT_DLP_UPDATE_CHANNEL.getInt()) {
                        YT_DLP_STABLE -> YoutubeDL.UpdateChannel.STABLE
                        else -> YoutubeDL.UpdateChannel.NIGHTLY
                    }
                val fallbackChannel =
                    if (primaryChannel == YoutubeDL.UpdateChannel.NIGHTLY) {
                        YoutubeDL.UpdateChannel.STABLE
                    } else {
                        YoutubeDL.UpdateChannel.NIGHTLY
                    }

                val attempts = listOf(primaryChannel, primaryChannel, fallbackChannel)
                var lastError: Throwable? = null

                for ((index, channel) in attempts.withIndex()) {
                    val attemptResult = runCatching {
                        val writeLock = ytDlpBinaryLock.writeLock()
                        writeLock.lock()
                        try {
                            YoutubeDL.getInstance()
                                .updateYoutubeDL(appContext = context, updateChannel = channel)
                                .also { status ->
                                    YoutubeDL.getInstance()
                                        .version(context)
                                        ?.takeIf { it.isNotBlank() }
                                        ?.let { ver -> PreferenceUtil.encodeString(YT_DLP_VERSION, ver) }
                                    YT_DLP_UPDATE_TIME.updateLong(System.currentTimeMillis())
                                    if (
                                        status == YoutubeDL.UpdateStatus.DONE ||
                                            status == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE
                                    ) {
                                        Log.d(TAG, "Engine update finished on attempt ${index + 1}: $status")
                                    }
                                }
                        } finally {
                            writeLock.unlock()
                        }
                    }
                    attemptResult.onSuccess { return@withContext it }
                    lastError = attemptResult.exceptionOrNull()
                    Log.w(TAG, "Engine update attempt ${index + 1} failed", lastError)
                    if (index < attempts.lastIndex) {
                        delay(900L * (index + 1))
                    }
                }
                throw (lastError ?: IllegalStateException("Engine update failed"))
            }
        }

    fun isExtractorOrOutdatedEngineFailure(throwable: Throwable?): Boolean {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 5) {
            if (isExtractorOrOutdatedEngineFailureMessage(current.message)) {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }

    fun isExtractorOrOutdatedEngineFailureMessage(rawMessage: String?): Boolean {
        val lower = rawMessage?.lowercase(Locale.ROOT)?.trim().orEmpty()
        if (lower.isEmpty()) return false
        return lower.contains("unable to extract") ||
            lower.contains("failed to extract any player response") ||
            lower.contains("unable to download api page") ||
            lower.contains("nsig") ||
            lower.contains("sigfunc") ||
            lower.contains("signature extraction") ||
            lower.contains("cipher") ||
            lower.contains("sabr") ||
            lower.contains("po token") ||
            lower.contains("po_token") ||
            lower.contains("js challenge") ||
            lower.contains("challenge solving") ||
            lower.contains("javascript runtime") ||
            lower.contains("only images are available") ||
            lower.contains("requested format is not available") ||
            lower.contains("no video formats found") ||
            lower.contains("http error 403") ||
            lower.contains("403 forbidden") ||
            lower.contains("not a bot") ||
            lower.contains("extractor error") ||
            lower.contains("unable to parse json") ||
            lower.contains("unsupported url") ||
            lower.contains("keyerror") ||
            lower.contains("attributeerror") ||
            lower.contains("indexerror")
    }

    suspend fun trySelfHealEngineIfNeeded(): Boolean {
        if (!PreferenceUtil.isNetworkAvailableForDownload()) return false
        val now = System.currentTimeMillis()
        if (now - lastSelfHealAttemptAtMs < SELF_HEAL_COOLDOWN_MS) return false
        lastSelfHealAttemptAtMs = now
        return runCatching {
            val status = updateYtDlp()
            status == YoutubeDL.UpdateStatus.DONE || status == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE
        }.onFailure { th ->
            Log.w(TAG, "Self-healing engine update failed", th)
        }.getOrDefault(false)
    }

    fun scheduleDailyEngineUpdateWork(context: Context = App.context) {
        runCatching {
            val constraints =
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            val workRequest =
                PeriodicWorkRequestBuilder<EngineDailyUpdateWorker>(1, TimeUnit.DAYS)
                    .setConstraints(constraints)
                    .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    ENGINE_DAILY_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    workRequest,
                )
        }.onFailure { th ->
            Log.w(TAG, "Unable to schedule daily engine update worker", th)
        }
    }

    fun selectLatestRelease(releases: List<Release>, stableOnly: Boolean): Release? {
        return releases
            .filter { release ->
                if (release.draft == true) return@filter false
                if (!stableOnly) return@filter true
                val isPre = release.preRelease == true
                val ver = (release.tagName ?: release.name).toVersion()
                !isPre && ver is Version.Stable
            }
            .maxByOrNull { (it.tagName ?: it.name).toVersion() }
    }

    fun parseVersionCodeFromText(vararg sources: String?): Long? {
        for (source in sources) {
            if (source.isNullOrBlank()) continue
            val match = VERSION_CODE_REGEX.find(source) ?: continue
            val digits = match.groupValues[1].replace("_", "")
            digits.toLongOrNull()?.let { return it }
        }
        return null
    }

    fun isNewerRelease(
        currentVersionName: String?,
        currentVersionCode: Long,
        release: Release,
    ): Boolean {
        if (release.draft == true) return false
        val currentVersion = currentVersionName.toVersion()
        val authoritativeVersion =
            release.tagName.toVersionOrNull()
                ?: if (release.tagName.isNullOrBlank()) release.name.toVersionOrNull() else null
        val latestVersion = authoritativeVersion ?: return false
        if (latestVersion > currentVersion) {
            return true
        }
        if (latestVersion < currentVersion) {
            return false
        }
        val releaseVersionCode = parseVersionCodeFromText(release.body, release.name, release.tagName)
        return releaseVersionCode != null && releaseVersionCode > currentVersionCode
    }

    fun isNewerVersion(installedVersionName: String?, candidateVersionName: String?): Boolean {
        val installed = installedVersionName.toVersionOrNull() ?: return false
        val candidate = candidateVersionName.toVersionOrNull() ?: return false
        return candidate > installed
    }

    fun formatDisplayVersion(rawVersion: String?): String {
        val trimmed = rawVersion?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val parsed = trimmed.toVersionOrNull()
        return if (parsed != null) {
            "v${parsed.toVersionName()}"
        } else {
            val withoutPrefix = trimmed.dropWhile { it == 'v' || it == 'V' }
            "v$withoutPrefix"
        }
    }

    fun getInstalledVersionName(context: Context? = null): String {
        val fromBuildConfig = com.junkfood.seal.BuildConfig.VERSION_NAME.takeIf { it.isNotBlank() }
        val raw =
            fromBuildConfig
                ?: runCatching { (context ?: App.context).getPackageInfoCompat().versionName }
                    .getOrNull()
                    .orEmpty()
        return formatDisplayVersion(raw)
    }

    fun getInstalledVersionCode(context: Context? = null): Long {
        val fromBuildConfig = com.junkfood.seal.BuildConfig.VERSION_CODE.toLong()
        if (fromBuildConfig > 0L) return fromBuildConfig
        return runCatching {
                val pkgInfo = (context ?: App.context).getPackageInfoCompat()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode
                else @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
            }
            .getOrDefault(0L)
    }

    fun hasValidApkAsset(release: Release): Boolean {
        return release.assets.orEmpty().any { asset ->
            val name = asset.name?.trim().orEmpty()
            val url = SafeIntentUtil.normalizeExternalUrl(asset.browserDownloadUrl.orEmpty())
            val validSize = asset.size == null || asset.size > 0
            name.endsWith(".apk", ignoreCase = true) && url != null && validSize
        }
    }

    fun selectCompatibleApkAsset(
        assets: List<AssetsItem>?,
        supportedAbis: List<String>,
    ): AssetsItem? {
        if (assets.isNullOrEmpty()) return null
        val apkAssets =
            assets.filter { asset ->
                val name = asset.name.orEmpty()
                val url = asset.browserDownloadUrl.orEmpty()
                name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()
            }
        if (apkAssets.isEmpty()) return null

        for (abi in supportedAbis) {
            apkAssets
                .firstOrNull { it.name.orEmpty().contains(abi, ignoreCase = true) }
                ?.let { return it }
        }

        apkAssets
            .firstOrNull { it.name.orEmpty().contains("universal", ignoreCase = true) }
            ?.let { return it }

        apkAssets
            .firstOrNull { asset ->
                val lower = asset.name.orEmpty().lowercase(Locale.US)
                ABI_TOKENS.none { abiToken -> lower.contains(abiToken) }
            }
            ?.let { return it }

        return null
    }

    fun extractExpectedSha256(
        releaseBody: String?,
        checksumFileContent: String?,
        assetName: String?,
    ): String? {
        if (!checksumFileContent.isNullOrBlank()) {
            parseSha256FromChecksumLines(checksumFileContent, assetName)?.let { return it }
        }
        if (!releaseBody.isNullOrBlank()) {
            parseSha256FromChecksumLines(releaseBody, assetName)?.let { return it }
        }
        return null
    }

    private fun parseSha256FromChecksumLines(text: String, assetName: String?): String? {
        val lines = text.lines()
        if (!assetName.isNullOrBlank()) {
            for (line in lines) {
                if (line.contains(assetName, ignoreCase = true)) {
                    SHA256_REGEX.find(line)?.let { return it.groupValues[1].lowercase(Locale.US) }
                }
            }
        }
        // Fallback: single checksum line or explicit "SHA256: <hex>" without filename
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.contains("sha", ignoreCase = true) || trimmed.matches(Regex("^[A-Fa-f0-9]{64}$"))) {
                SHA256_REGEX.find(trimmed)?.let { return it.groupValues[1].lowercase(Locale.US) }
            }
        }
        return null
    }

    fun computeSha256Hex(file: File): String =
        file.inputStream().use { input -> computeSha256Hex(input) }

    fun computeSha256Hex(inputStream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8_192)
        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifySha256(file: File, expectedSha256: String?): Boolean {
        if (expectedSha256.isNullOrBlank()) return true
        val actual = computeSha256Hex(file)
        return actual.equals(expectedSha256.trim(), ignoreCase = true)
    }

    fun verifyPackageArchiveInfo(
        expectedPackageName: String,
        archivePackageName: String?,
        expectedCertDigests: Set<String>,
        archiveCertDigests: Set<String>,
    ): Boolean {
        if (archivePackageName.isNullOrBlank() || archivePackageName != expectedPackageName) {
            return false
        }
        if (expectedCertDigests.isEmpty() || archiveCertDigests.isEmpty()) {
            return false
        }
        return expectedCertDigests.any { it in archiveCertDigests }
    }

    fun parseLatestReleaseJson(rawBody: String, requireApkAsset: Boolean = true): Release {
        val release = jsonFormat.decodeFromString<Release>(rawBody)
        require(release.draft != true) { "Release is a draft" }
        val parsedVersion = release.tagName.toVersionOrNull()
        require(parsedVersion != null) { "Release tag_name does not contain a valid semantic version" }
        if (requireApkAsset && !hasValidApkAsset(release)) {
            throw MissingApkAssetException("Release ${release.tagName} is missing a valid APK asset")
        }
        return release
    }

    fun checkForUpdateResult(
        context: Context? = null,
        stableOnly: Boolean = UPDATE_CHANNEL.getInt() == STABLE,
        httpClient: OkHttpClient = client,
        installedVersionName: String? = null,
        installedVersionCode: Long? = null,
    ): UpdateCheckResult {
        return try {
            val request = if (stableOnly) latestReleaseRequest() else releasesRequest()
            val response = httpClient.newCall(request).execute()
            response.use { res ->
                if (!res.isSuccessful) {
                    if (stableOnly && res.code == 404) {
                        httpClient.newCall(releasesRequest()).execute().use { fallbackRes ->
                            if (!fallbackRes.isSuccessful) {
                                return UpdateCheckResult.Error(
                                    message = "GitHub API HTTP ${res.code}",
                                    reason = UpdateErrorReason.HTTP_ERROR,
                                )
                            }
                            val fallbackBody =
                                fallbackRes.body?.string()?.takeIf { it.isNotBlank() }
                                    ?: return UpdateCheckResult.Error(
                                        message = "Empty response",
                                        reason = UpdateErrorReason.INVALID_RESPONSE,
                                    )
                            val releases = jsonFormat.decodeFromString<List<Release>>(fallbackBody)
                            val picked =
                                selectLatestRelease(releases, stableOnly = true)
                                    ?: return UpdateCheckResult.UpToDate
                            if (!hasValidApkAsset(picked)) {
                                return UpdateCheckResult.Error(
                                    message =
                                        "Release ${picked.tagName} is missing a valid APK asset",
                                    reason = UpdateErrorReason.MISSING_APK_ASSET,
                                )
                            }
                            return evaluateSelectedRelease(
                                context = context,
                                latest = picked,
                                installedVersionName = installedVersionName,
                                installedVersionCode = installedVersionCode,
                            )
                        }
                    }
                    return UpdateCheckResult.Error(
                        message = "GitHub API HTTP ${res.code}",
                        reason = UpdateErrorReason.HTTP_ERROR,
                    )
                }
                val rawBody = res.body?.string()?.takeIf { it.isNotBlank() }
                    ?: return UpdateCheckResult.Error(
                        message = "Empty response",
                        reason = UpdateErrorReason.INVALID_RESPONSE,
                    )

                val latest =
                    if (stableOnly) {
                        parseLatestReleaseJson(rawBody, requireApkAsset = true)
                    } else {
                        val releases = jsonFormat.decodeFromString<List<Release>>(rawBody)
                        val picked =
                            selectLatestRelease(releases, stableOnly = false)
                                ?: return UpdateCheckResult.UpToDate
                        if (!hasValidApkAsset(picked)) {
                            return UpdateCheckResult.Error(
                                message = "Release ${picked.tagName} is missing a valid APK asset",
                                reason = UpdateErrorReason.MISSING_APK_ASSET,
                            )
                        }
                        picked
                    }

                evaluateSelectedRelease(
                    context = context,
                    latest = latest,
                    installedVersionName = installedVersionName,
                    installedVersionCode = installedVersionCode,
                )
            }
        } catch (e: MissingApkAssetException) {
            runCatching { Log.w(TAG, "checkForUpdateResult missing APK asset", e) }
            UpdateCheckResult.Error(
                message = e.message ?: "Missing APK asset",
                cause = e,
                reason = UpdateErrorReason.MISSING_APK_ASSET,
            )
        } catch (e: kotlinx.serialization.SerializationException) {
            runCatching { Log.w(TAG, "checkForUpdateResult malformed JSON", e) }
            UpdateCheckResult.Error(
                message = e.message ?: "Invalid GitHub response",
                cause = e,
                reason = UpdateErrorReason.INVALID_RESPONSE,
            )
        } catch (e: IllegalArgumentException) {
            runCatching { Log.w(TAG, "checkForUpdateResult invalid release metadata", e) }
            UpdateCheckResult.Error(
                message = e.message ?: "Invalid GitHub release",
                cause = e,
                reason = UpdateErrorReason.INVALID_RESPONSE,
            )
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "checkForUpdateResult failed", e) }
            UpdateCheckResult.Error(
                message = e.message ?: "Network error",
                cause = e,
                reason = UpdateErrorReason.NETWORK_ERROR,
            )
        }
    }

    fun checkForUpdate(context: Context = App.context): Release? {
        return when (val result = checkForUpdateResult(context)) {
            is UpdateCheckResult.Available -> result.release
            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private fun Context.getPackageInfoCompat(): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            packageManager.getPackageInfo(packageName, 0)
        }

    private fun Context.getCurrentVersion(): Version = getPackageInfoCompat().versionName.toVersion()

    private fun Context.getApkDirectory(): File =
        (getExternalFilesDir("apk") ?: File(cacheDir, "apk")).apply { mkdirs() }

    private fun Context.getLatestApk(): File = File(getApkDirectory(), "latest.apk")

    private fun Context.getStagingApk(): File = File(getApkDirectory(), "latest.apk.part")

    fun installLatestApk(context: Context = App.context) =
        context.run {
            val apkFile = getLatestApk()
            if (!apkFile.exists()) {
                ToastUtil.makeToast(R.string.app_update_failed)
                return@run
            }
            kotlin
                .runCatching {
                    val contentUri = FileProvider.getUriForFile(this, getFileProvider(), apkFile)
                    val intent =
                        Intent(Intent.ACTION_VIEW).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            setDataAndType(contentUri, "application/vnd.android.package-archive")
                        }
                    startActivity(intent)
                }
                .onFailure { throwable: Throwable ->
                    throwable.printStackTrace()
                    ToastUtil.makeToast(R.string.app_update_failed)
                }
        }

    suspend fun deleteOutdatedApk(context: Context = App.context) =
        context.runCatching {
            val apkFile = getLatestApk()
            if (apkFile.exists()) {
                val apkVersion =
                    context.packageManager
                        .getPackageArchiveInfo(apkFile.absolutePath, 0)
                        ?.versionName
                        .toVersion()
                if (apkVersion <= context.getCurrentVersion()) {
                    apkFile.delete()
                }
            }
            val staging = getStagingApk()
            if (staging.exists()) staging.delete()
        }

    private fun evaluateSelectedRelease(
        context: Context?,
        latest: Release,
        installedVersionName: String?,
        installedVersionCode: Long?,
    ): UpdateCheckResult {
        val installedName =
            installedVersionName?.let(::formatDisplayVersion) ?: getInstalledVersionName(context)
        val installedCode = installedVersionCode ?: getInstalledVersionCode(context)

        if (!isNewerRelease(installedName, installedCode, latest)) {
            return UpdateCheckResult.UpToDate
        }

        val supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val targetAsset = selectCompatibleApkAsset(latest.assets, supportedAbis)
        val shaFromBody =
            extractExpectedSha256(
                releaseBody = latest.body,
                checksumFileContent = null,
                assetName = targetAsset?.name,
            )
        return UpdateCheckResult.Available(release = latest, expectedSha256 = shaFromBody)
    }

    private fun fetchOptionalChecksumText(
        release: Release,
        assetName: String,
        httpClient: OkHttpClient = client,
    ): String? {
        val checksumAsset =
            release.assets?.firstOrNull { asset ->
                val name = asset.name.orEmpty().lowercase(Locale.US)
                (name == "$assetName.sha256".lowercase(Locale.US) ||
                    name.endsWith(".sha256") ||
                    name.contains("checksum") ||
                    name == "sha256sums.txt") &&
                    !asset.browserDownloadUrl.isNullOrBlank()
            } ?: return null

        val url = checksumAsset.browserDownloadUrl ?: return null
        return runCatching {
                httpClient.newCall(Request.Builder().url(url).build()).execute().use { res ->
                    if (res.isSuccessful) res.body?.string() else null
                }
            }
            .getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractPackageSigningDigests(pkgInfo: PackageInfo?): Set<String> {
        if (pkgInfo == null) return emptySet()
        val signatures =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = pkgInfo.signingInfo ?: return emptySet()
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
                else signingInfo.signingCertificateHistory
            } else {
                pkgInfo.signatures
            } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return signatures
            .mapNotNull { sig ->
                runCatching {
                        md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
                    }
                    .getOrNull()
            }
            .toSet()
    }

    @Suppress("DEPRECATION")
    private fun verifyApkArchiveSecurity(context: Context, apkFile: File): Boolean {
        val pm = context.packageManager
        val flags =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
        val installedInfo =
            runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(
                            context.packageName,
                            PackageManager.PackageInfoFlags.of(flags.toLong()),
                        )
                    } else {
                        pm.getPackageInfo(context.packageName, flags)
                    }
                }
                .getOrNull() ?: return false

        val archiveInfo =
            runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageArchiveInfo(
                            apkFile.absolutePath,
                            PackageManager.PackageInfoFlags.of(flags.toLong()),
                        )
                    } else {
                        pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                    }
                }
                .getOrNull() ?: return false

        val installedDigests = extractPackageSigningDigests(installedInfo)
        val archiveDigests = extractPackageSigningDigests(archiveInfo)

        return verifyPackageArchiveInfo(
            expectedPackageName = context.packageName,
            archivePackageName = archiveInfo.packageName,
            expectedCertDigests = installedDigests,
            archiveCertDigests = archiveDigests,
        )
    }

    suspend fun downloadApk(
        context: Context = App.context,
        release: Release,
        httpClient: OkHttpClient = client,
    ): Flow<DownloadStatus> =
        flow {
                val finalApk = context.getLatestApk()
                val stagingApk = context.getStagingApk()

                // Reuse cached valid APK only if already downloaded for this release AND verified
                val existingVersion =
                    if (finalApk.exists()) {
                        context.packageManager
                            .getPackageArchiveInfo(finalApk.absolutePath, 0)
                            ?.versionName
                            .toVersion()
                    } else {
                        EMPTY_VERSION
                    }

                val targetReleaseVersion = (release.tagName ?: release.name).toVersion()
                if (
                    finalApk.exists() &&
                        existingVersion >= targetReleaseVersion &&
                        verifyApkArchiveSecurity(context, finalApk)
                ) {
                    emit(DownloadStatus.Finished(finalApk))
                    return@flow
                }

                val targetAsset =
                    selectCompatibleApkAsset(release.assets, Build.SUPPORTED_ABIS.toList())
                val assetName = targetAsset?.name
                val targetUrl = targetAsset?.browserDownloadUrl
                if (targetUrl.isNullOrBlank() || assetName.isNullOrBlank()) {
                    emit(DownloadStatus.Failed(R.string.drop_update_no_apk_asset))
                    return@flow
                }

                val checksumFileText = fetchOptionalChecksumText(release, assetName, httpClient)
                val expectedSha256 =
                    extractExpectedSha256(
                        releaseBody = release.body,
                        checksumFileContent = checksumFileText,
                        assetName = assetName,
                    )

                emit(DownloadStatus.Progress(0))
                val request =
                    Request.Builder()
                        .url(targetUrl)
                        .header("User-Agent", "DropDownloader-Android")
                        .build()

                var deleteStaging = true
                try {
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            emit(DownloadStatus.Failed(R.string.drop_update_download_failed))
                            return@flow
                        }
                        val responseBody = response.body
                        if (responseBody == null) {
                            emit(DownloadStatus.Failed(R.string.drop_update_download_failed))
                            return@flow
                        }

                        val totalBytes = responseBody.contentLength()
                        var progressBytes = 0L
                        var lastPercent = -1

                        responseBody.byteStream().use { inputStream ->
                            stagingApk.outputStream().use { outputStream ->
                                val data = ByteArray(8_192)
                                while (true) {
                                    val bytes = inputStream.read(data)
                                    if (bytes == -1) break
                                    outputStream.write(data, 0, bytes)
                                    progressBytes += bytes
                                    if (totalBytes > 0L) {
                                        val pct =
                                            ((progressBytes * 100L) / totalBytes)
                                                .toInt()
                                                .coerceIn(0, 100)
                                        if (pct != lastPercent) {
                                            lastPercent = pct
                                            emit(DownloadStatus.Progress(pct))
                                        }
                                    }
                                }
                            }
                        }

                        if (totalBytes > 0L && progressBytes != totalBytes) {
                            emit(DownloadStatus.Failed(R.string.drop_update_download_failed))
                            return@flow
                        }
                        if (progressBytes <= 0L) {
                            emit(DownloadStatus.Failed(R.string.drop_update_download_failed))
                            return@flow
                        }

                        emit(DownloadStatus.Verifying)

                        if (!verifySha256(stagingApk, expectedSha256)) {
                            emit(DownloadStatus.Failed(R.string.drop_update_sha_failed))
                            return@flow
                        }

                        if (!verifyApkArchiveSecurity(context, stagingApk)) {
                            emit(DownloadStatus.Failed(R.string.drop_update_sig_failed))
                            return@flow
                        }

                        if (finalApk.exists()) finalApk.delete()
                        if (!stagingApk.renameTo(finalApk)) {
                            stagingApk.copyTo(finalApk, overwrite = true)
                            stagingApk.delete()
                        }
                        deleteStaging = false
                        emit(DownloadStatus.Finished(finalApk))
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "downloadApk failed", e)
                    emit(DownloadStatus.Failed(R.string.drop_update_download_failed))
                } finally {
                    if (deleteStaging && stagingApk.exists()) {
                        stagingApk.delete()
                    }
                }
            }
            .flowOn(Dispatchers.IO)

    @Serializable
    data class Release(
        @SerialName("html_url") val htmlUrl: String? = null,
        @SerialName("tag_name") val tagName: String? = null,
        val name: String? = null,
        val draft: Boolean? = null,
        @SerialName("prerelease") val preRelease: Boolean? = null,
        @SerialName("created_at") val createdAt: String? = null,
        @SerialName("published_at") val publishedAt: String? = null,
        val assets: List<AssetsItem>? = null,
        val body: String? = null,
    )

    @Serializable
    data class AssetsItem(
        val name: String? = null,
        @SerialName("content_type") val contentType: String? = null,
        val size: Int? = null,
        @SerialName("download_count") val downloadCount: Int? = null,
        @SerialName("created_at") val createdAt: String? = null,
        @SerialName("updated_at") val updatedAt: String? = null,
        @SerialName("browser_download_url") val browserDownloadUrl: String? = null,
    )

    sealed class DownloadStatus {
        data object NotYet : DownloadStatus()

        data class Progress(val percent: Int) : DownloadStatus()

        data object Verifying : DownloadStatus()

        data class Finished(val file: File) : DownloadStatus()

        data class Failed(val errorMessageRes: Int) : DownloadStatus()
    }

    private val pattern =
        Pattern.compile(
            """v?(\d+)\.(\d+)(?:\.(\d+))?(?:[-_.]?(alpha|beta|rc)[._-]?(\d*))?""",
            Pattern.CASE_INSENSITIVE,
        )
    private val EMPTY_VERSION = Version.Stable()

    fun String?.toVersionOrNull(): Version? {
        val raw = this?.trim() ?: return null
        if (raw.isEmpty()) return null
        val matcher = pattern.matcher(raw)
        if (!matcher.find()) return null
        val major = matcher.group(1)?.toIntOrNull() ?: 0
        val minor = matcher.group(2)?.toIntOrNull() ?: 0
        val patch = matcher.group(3)?.toIntOrNull() ?: 0
        val preLabel = matcher.group(4)?.lowercase(Locale.US)
        val buildNumber = matcher.group(5)?.takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        return when (preLabel) {
            "alpha" -> Version.Alpha(major, minor, patch, buildNumber)
            "beta" -> Version.Beta(major, minor, patch, buildNumber)
            "rc" -> Version.ReleaseCandidate(major, minor, patch, buildNumber)
            else -> Version.Stable(major, minor, patch)
        }
    }

    fun String?.toVersion(): Version = this.toVersionOrNull() ?: EMPTY_VERSION

    sealed class Version(val major: Int, val minor: Int, val patch: Int, val build: Int = 0) :
        Comparable<Version> {
        companion object {
            private const val BUILD = 10L
            private const val VARIANT = 100L
            private const val PATCH = 10_000L
            private const val MINOR = 1_000_000L
            private const val MAJOR = 100_000_000L

            private const val STABLE = VARIANT * 4
            private const val ALPHA = VARIANT * 1
            private const val BETA = VARIANT * 2
            private const val RELEASE_CANDIDATE = VARIANT * 3
        }

        internal abstract val variantRank: Int

        abstract fun toVersionName(): String

        abstract fun toNumber(): Long

        class Alpha(
            versionMajor: Int = 0,
            versionMinor: Int = 0,
            versionPatch: Int = 0,
            versionBuild: Int = 0,
        ) : Version(versionMajor, versionMinor, versionPatch, versionBuild) {
            override val variantRank: Int = 1

            override fun toVersionName(): String = "$major.$minor.$patch-alpha.$build"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + ALPHA
        }

        class Beta(versionMajor: Int, versionMinor: Int, versionPatch: Int, versionBuild: Int) :
            Version(versionMajor, versionMinor, versionPatch, versionBuild) {
            override val variantRank: Int = 2

            override fun toVersionName(): String = "$major.$minor.$patch-beta.$build"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + BETA
        }

        class ReleaseCandidate(
            versionMajor: Int,
            versionMinor: Int,
            versionPatch: Int,
            versionBuild: Int,
        ) : Version(versionMajor, versionMinor, versionPatch, versionBuild) {
            override val variantRank: Int = 3

            override fun toVersionName(): String = "$major.$minor.$patch-rc.$build"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + RELEASE_CANDIDATE
        }

        class Stable(versionMajor: Int = 0, versionMinor: Int = 0, versionPatch: Int = 0) :
            Version(versionMajor, versionMinor, versionPatch) {
            override val variantRank: Int = 4

            override fun toVersionName(): String = "$major.$minor.$patch"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + STABLE
        }

        override operator fun compareTo(other: Version): Int {
            major.compareTo(other.major).let { if (it != 0) return it }
            minor.compareTo(other.minor).let { if (it != 0) return it }
            patch.compareTo(other.patch).let { if (it != 0) return it }
            variantRank.compareTo(other.variantRank).let { if (it != 0) return it }
            return build.compareTo(other.build)
        }
    }
}
