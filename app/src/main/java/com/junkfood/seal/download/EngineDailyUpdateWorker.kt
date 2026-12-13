package com.junkfood.seal.download

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.junkfood.seal.App
import com.junkfood.seal.util.DEFAULT_INTERVAL
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getLong
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.YT_DLP_AUTO_UPDATE
import com.junkfood.seal.util.YT_DLP_UPDATE_INTERVAL
import com.junkfood.seal.util.YT_DLP_UPDATE_TIME
import com.junkfood.seal.util.YT_DLP_VERSION
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class EngineDailyUpdateWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            if (!YT_DLP_AUTO_UPDATE.getBoolean(true) && YT_DLP_VERSION.getString().isNotBlank()) {
                return@withContext Result.success()
            }

            if (!PreferenceUtil.isNetworkAvailableForDownload()) {
                return@withContext Result.retry()
            }

            val hasActiveScheduledDownload =
                runCatching {
                    ScheduledDownloadManager.scheduledFlow.value.any {
                        it.status == ScheduledDownloadStatus.DOWNLOADING
                    }
                }.getOrDefault(false)
            if (hasActiveScheduledDownload) {
                return@withContext Result.retry()
            }

            val configuredInterval =
                YT_DLP_UPDATE_INTERVAL.getLong().let {
                    if (it <= 0L) DEFAULT_INTERVAL else it
                }
            val effectiveInterval = minOf(configuredInterval, DEFAULT_INTERVAL)
            val lastUpdated = YT_DLP_UPDATE_TIME.getLong()
            val now = System.currentTimeMillis()
            if (YT_DLP_VERSION.getString().isNotBlank() && now < lastUpdated + effectiveInterval) {
                return@withContext Result.success()
            }

            runCatching {
                App.ensureEngineInitialized()
                UpdateUtil.updateYtDlp()
            }.onFailure { th ->
                Log.w(TAG, "Daily background engine update failed", th)
                if (runAttemptCount < 2) {
                    return@withContext Result.retry()
                }
            }

            Result.success()
        }

    companion object {
        private const val TAG = "EngineDailyWorker"
    }
}
