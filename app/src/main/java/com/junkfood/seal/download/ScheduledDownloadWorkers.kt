package com.junkfood.seal.download

import android.app.PendingIntent
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.UpdateUtil
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ScheduledDownloadWorkers {
    const val KEY_SCHEDULED_ID = "scheduled_download_id"
    const val TAG_SCHEDULED_WORK = "drop_scheduled_download"
    const val MAX_BACKGROUND_RETRIES = 2

    fun dueWorkName(itemId: String): String = "drop_sched_due_$itemId"

    fun execWorkName(itemId: String): String = "drop_sched_exec_$itemId"
}

internal object ScheduledProgressParser {
    private val SPEED_REGEX =
        Regex("""(\d+(?:\.\d+)?)\s*(KiB|MiB|GiB|KB|MB|GB|B)/s""", RegexOption.IGNORE_CASE)
    private val SIZE_REGEX =
        Regex("""\bof\s+~?\s*(\d+(?:\.\d+)?)\s*(KiB|MiB|GiB|KB|MB|GB|B)""", RegexOption.IGNORE_CASE)

    fun extractSpeed(line: String): String {
        val m = SPEED_REGEX.find(line) ?: return ""
        return "${m.groupValues[1]} ${m.groupValues[2]}/s"
    }

    fun extractSize(line: String): String {
        val m = SIZE_REGEX.find(line) ?: return ""
        return "${m.groupValues[1]} ${m.groupValues[2]}"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kib = 1024.0
        val mib = kib * 1024.0
        val gib = mib * 1024.0
        return when {
            bytes >= gib -> String.format(Locale.US, "%.2f GiB", bytes / gib)
            bytes >= mib -> String.format(Locale.US, "%.2f MiB", bytes / mib)
            bytes >= kib -> String.format(Locale.US, "%.1f KiB", bytes / kib)
            else -> "$bytes B"
        }
    }

    fun isTransientFailure(throwable: Throwable): Boolean {
        if (
            throwable is SocketTimeoutException ||
                throwable is UnknownHostException ||
                throwable is IOException
        ) {
            return true
        }
        val lower = (throwable.message ?: "").lowercase(Locale.ROOT)
        val permanent =
            lower.contains("401") ||
                lower.contains("403") ||
                lower.contains("404") ||
                lower.contains("unsupported url") ||
                lower.contains("requested format is not available") ||
                lower.contains("no video formats found") ||
                lower.contains("unable to extract") ||
                lower.contains("ffmpeg exited") ||
                lower.contains("copyright") ||
                lower.contains("private video") ||
                lower.contains("sign in") ||
                lower.contains("cookies") ||
                lower.contains("archive") ||
                lower.contains("permission")
        if (permanent) return false
        return lower.contains("timed out") ||
            lower.contains("timeout") ||
            lower.contains("connection reset") ||
            lower.contains("network") ||
            lower.contains("temporarily") ||
            lower.contains("503") ||
            lower.contains("502") ||
            lower.contains("unable to download webpage")
    }
}

class ScheduledDueWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val itemId = inputData.getString(ScheduledDownloadWorkers.KEY_SCHEDULED_ID)
            ?: return Result.failure()
        ScheduledDownloadManager.coordinator.handleDueItem(itemId)
        return Result.success()
    }
}

class ScheduledExecutionWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    private fun isDeviceOnline(): Boolean {
        val cm =
            applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            @Suppress("DEPRECATION")
            cm.activeNetworkInfo?.isConnected == true
        }
    }

    private fun buildForegroundInfo(
        scheduledId: String,
        title: String,
        progressPercent: Int,
        detailText: String,
    ): ForegroundInfo {
        val notifId = NotificationUtil.scheduledNotificationId(scheduledId)
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notification =
            NotificationUtil.buildScheduledForegroundNotification(
                scheduledId = scheduledId,
                title = title,
                progressPercent = progressPercent,
                detailText = detailText,
                cancelIntent = cancelIntent,
            )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notification)
        }
    }

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            val scheduledId =
                inputData.getString(ScheduledDownloadWorkers.KEY_SCHEDULED_ID)
                    ?: return@withContext Result.failure()
            val coordinator = ScheduledDownloadManager.coordinator

            if (!isDeviceOnline()) {
                coordinator.markWaitingForInternet(scheduledId, notify = true)
                return@withContext Result.retry()
            }

            val taskId = "sched_${scheduledId}"
            val item = coordinator.tryAcquireExecution(scheduledId, taskId)
                ?: return@withContext Result.success()

            val notifId = NotificationUtil.scheduledNotificationId(scheduledId)
            try {
                runCatching {
                    setForeground(
                        buildForegroundInfo(
                            scheduledId = scheduledId,
                            title = item.title.ifBlank { item.url },
                            progressPercent = 0,
                            detailText =
                                applicationContext.getString(R.string.drop_notif_preparing_desc),
                        )
                    )
                }.onFailure { th ->
                    Log.w(TAG, "Unable to promote scheduled worker to foreground", th)
                }

                App.ensureEngineInitializedBlocking()

                val prefs =
                    DownloadUtil.DownloadPreferences.createFromPreferences()
                        .copy(extractAudio = item.extractAudio)

                var infoResult =
                    DownloadUtil.fetchVideoInfoFromUrl(
                        url = item.url,
                        playlistIndex = null,
                        preferences = prefs,
                        taskKey = taskId,
                    )
                val infoErr = infoResult.exceptionOrNull()
                if (
                    infoErr != null &&
                        infoErr !is YoutubeDL.CanceledException &&
                        !isStopped &&
                        UpdateUtil.isExtractorOrOutdatedEngineFailure(infoErr) &&
                        UpdateUtil.trySelfHealEngineIfNeeded()
                ) {
                    infoResult =
                        DownloadUtil.fetchVideoInfoFromUrl(
                            url = item.url,
                            playlistIndex = null,
                            preferences = prefs,
                            taskKey = taskId,
                        )
                }

                if (isStopped || coordinator.getById(scheduledId)?.status == ScheduledDownloadStatus.CANCELED) {
                    runCatching { YoutubeDL.destroyProcessById(taskId) }
                    coordinator.markCanceledIfNotTerminal(scheduledId)
                    NotificationUtil.cancelNotification(notifId)
                    return@withContext Result.success()
                }

                val videoInfo =
                    infoResult.getOrElse { throwable ->
                        return@withContext handleFailure(
                            coordinator = coordinator,
                            scheduledId = scheduledId,
                            title = item.title.ifBlank { item.url },
                            notifId = notifId,
                            throwable = throwable,
                        )
                    }

                val resolvedTitle = videoInfo.title.ifBlank { item.title.ifBlank { item.url } }
                val approxBytes =
                    videoInfo.fileSize?.takeIf { it > 0.0 }?.toLong()
                        ?: videoInfo.fileSizeApprox?.takeIf { it > 0.0 }?.toLong()
                        ?: 0L
                val approxSizeText = ScheduledProgressParser.formatBytes(approxBytes)
                coordinator.updateDownloadingMetadata(
                    id = scheduledId,
                    title = resolvedTitle,
                    fileSizeText = approxSizeText,
                )

                runCatching {
                    setForegroundAsync(
                        buildForegroundInfo(
                            scheduledId = scheduledId,
                            title = resolvedTitle,
                            progressPercent = 0,
                            detailText = approxSizeText.ifBlank { item.url },
                        )
                    )
                }

                val lastNotifyTime = AtomicLong(0L)
                suspend fun runScheduledDownloadAttempt() =
                    DownloadUtil.downloadVideo(
                        videoInfo = videoInfo,
                        taskId = taskId,
                        downloadPreferences = prefs,
                        progressCallback = { progress, _, line ->
                            if (isStopped) {
                                runCatching { YoutubeDL.destroyProcessById(taskId) }
                                return@downloadVideo
                            }
                            val pct = progress.roundToInt().coerceIn(0, 100)
                            val speed = ScheduledProgressParser.extractSpeed(line)
                            val parsedSize =
                                ScheduledProgressParser.extractSize(line).ifBlank { approxSizeText }
                            val detailParts =
                                listOfNotNull(
                                        speed.takeIf { it.isNotBlank() },
                                        parsedSize.takeIf { it.isNotBlank() },
                                    )
                                    .joinToString(" • ")
                                    .ifBlank { line.trim().take(80) }

                            coordinator.updateDownloadingProgress(
                                id = scheduledId,
                                progressPercent = pct,
                                speedText = speed,
                                fileSizeText = parsedSize,
                                title = resolvedTitle,
                            )

                            val now = System.currentTimeMillis()
                            if (now - lastNotifyTime.get() >= 650L || pct >= 100) {
                                lastNotifyTime.set(now)
                                setForegroundAsync(
                                    buildForegroundInfo(
                                        scheduledId = scheduledId,
                                        title = resolvedTitle,
                                        progressPercent = pct,
                                        detailText = detailParts,
                                    )
                                )
                            }
                        },
                    )

                var downloadResult = runScheduledDownloadAttempt()
                val downloadErr = downloadResult.exceptionOrNull()
                if (
                    downloadErr != null &&
                        downloadErr !is YoutubeDL.CanceledException &&
                        !isStopped &&
                        UpdateUtil.isExtractorOrOutdatedEngineFailure(downloadErr) &&
                        UpdateUtil.trySelfHealEngineIfNeeded()
                ) {
                    downloadResult = runScheduledDownloadAttempt()
                }

                if (isStopped || coordinator.getById(scheduledId)?.status == ScheduledDownloadStatus.CANCELED) {
                    runCatching { YoutubeDL.destroyProcessById(taskId) }
                    coordinator.markCanceledIfNotTerminal(scheduledId)
                    NotificationUtil.cancelNotification(notifId)
                    return@withContext Result.success()
                }

                downloadResult
                    .onSuccess { paths ->
                        val outputPath = paths.firstOrNull()
                        val finalSizeBytes =
                            outputPath
                                ?.takeIf { !it.startsWith("content://") }
                                ?.let { path ->
                                    runCatching { File(path).takeIf { it.exists() }?.length() ?: 0L }
                                        .getOrDefault(0L)
                                } ?: approxBytes
                        val finalSizeText =
                            ScheduledProgressParser.formatBytes(finalSizeBytes).ifBlank { approxSizeText }

                        coordinator.markCompleted(
                            id = scheduledId,
                            title = resolvedTitle,
                            outputFilePath = outputPath,
                            fileSizeText = finalSizeText,
                        )
                        NotificationUtil.cancelNotification(notifId)
                        val finishIntent =
                            FileUtil.createIntentForOpeningFile(outputPath)?.let { openIntent ->
                                PendingIntent.getActivity(
                                    applicationContext,
                                    notifId,
                                    openIntent,
                                    PendingIntent.FLAG_IMMUTABLE or
                                        PendingIntent.FLAG_UPDATE_CURRENT,
                                )
                            }
                        val completionText =
                            applicationContext.getString(
                                if (paths.isEmpty()) R.string.status_completed
                                else R.string.download_finish_notification
                            )
                        NotificationUtil.finishNotification(
                            notificationId = notifId,
                            title = resolvedTitle,
                            text = completionText,
                            intent = finishIntent,
                        )
                    }
                    .onFailure { throwable ->
                        return@withContext handleFailure(
                            coordinator = coordinator,
                            scheduledId = scheduledId,
                            title = resolvedTitle,
                            notifId = notifId,
                            throwable = throwable,
                        )
                    }

                Result.success()
            } catch (ce: CancellationException) {
                runCatching { YoutubeDL.destroyProcessById(taskId) }
                coordinator.markCanceledIfNotTerminal(scheduledId)
                NotificationUtil.cancelNotification(notifId)
                Result.success()
            } catch (th: Throwable) {
                handleFailure(
                    coordinator = coordinator,
                    scheduledId = scheduledId,
                    title = item.title.ifBlank { item.url },
                    notifId = notifId,
                    throwable = th,
                )
            } finally {
                coordinator.releaseExecution(scheduledId)
            }
        }

    private fun handleFailure(
        coordinator: ScheduledDownloadCoordinator,
        scheduledId: String,
        title: String,
        notifId: Int,
        throwable: Throwable,
    ): Result {
        if (
            isStopped ||
                throwable is YoutubeDL.CanceledException ||
                coordinator.getById(scheduledId)?.status == ScheduledDownloadStatus.CANCELED
        ) {
            coordinator.markCanceledIfNotTerminal(scheduledId)
            NotificationUtil.cancelNotification(notifId)
            return Result.success()
        }

        val errInfo = classifyDownloadError(throwable)
        val friendlyTitle = applicationContext.getString(errInfo.titleRes)
        val summary =
            com.junkfood.seal.util.SecretRedactor.redact(
                listOf(friendlyTitle, errInfo.causeText)
                    .filter { it.isNotBlank() }
                    .joinToString(": ")
            )
        val diagnostics = com.junkfood.seal.util.SecretRedactor.redact(errInfo.technicalDetails)

        val offline = !isDeviceOnline()
        val canRetry =
            offline ||
                ((errInfo.category == DropErrorCategory.NETWORK ||
                    ScheduledProgressParser.isTransientFailure(throwable)) &&
                    runAttemptCount < ScheduledDownloadWorkers.MAX_BACKGROUND_RETRIES)

        return if (canRetry) {
            coordinator.markRetryScheduled(
                id = scheduledId,
                attempt = runAttemptCount + 1,
                errorSummary = summary,
                diagnosticDetails = diagnostics,
                waitingForInternet = offline,
            )
            Result.retry()
        } else {
            coordinator.markFailed(
                id = scheduledId,
                errorSummary = summary,
                diagnosticDetails = diagnostics,
                retryAttempt = runAttemptCount,
            )
            NotificationUtil.notifyError(
                title = title,
                textId = R.string.download_error_msg,
                notificationId = notifId,
                report = diagnostics,
                contentTextOverride = friendlyTitle,
            )
            Result.failure()
        }
    }

    companion object {
        private const val TAG = "ScheduledExecWorker"
    }
}
