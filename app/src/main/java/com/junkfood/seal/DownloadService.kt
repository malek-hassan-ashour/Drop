package com.junkfood.seal

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.NotificationUtil.SERVICE_NOTIFICATION_ID
import org.koin.core.context.GlobalContext

private const val TAG = "DownloadService"

class DownloadService : Service() {

    @Volatile private var isForegroundPromoted = false

    private fun promoteToForeground() {
        if (isForegroundPromoted) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { NotificationUtil.createNotificationChannel() }
        }
        val pendingIntent: PendingIntent =
            Intent(this, MainActivity::class.java).let { notificationIntent ->
                PendingIntent.getActivity(
                    this,
                    0,
                    notificationIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
        val notification = NotificationUtil.makeServiceNotification(pendingIntent)
        val foregroundType =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
        runCatching {
            ServiceCompat.startForeground(
                this,
                SERVICE_NOTIFICATION_ID,
                notification,
                foregroundType,
            )
            isForegroundPromoted = true
        }.onFailure { throwable ->
            Log.w(TAG, "Unable to promote DownloadService to foreground", throwable)
        }
    }

    private fun stopForegroundAndSelf() {
        isForegroundPromoted = false
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }
        promoteToForeground()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent): IBinder {
        promoteToForeground()
        return DownloadServiceBinder()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Log.d(TAG, "onUnbind: ")
        stopForegroundAndSelf()
        return super.onUnbind(intent)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "DownloadService reached foreground service timeout; pausing active tasks cleanly")
        runCatching {
            GlobalContext.getOrNull()?.getOrNull<DownloaderV2>()?.pauseActiveTasksOnServiceTimeout()
        }.onFailure { th ->
            Log.w(TAG, "Failed notifying DownloaderV2 of service timeout", th)
        }
        stopForegroundAndSelf()
    }

    override fun onDestroy() {
        isForegroundPromoted = false
        App.onServiceDestroyed()
        super.onDestroy()
    }

    inner class DownloadServiceBinder : Binder() {
        fun getService(): DownloadService = this@DownloadService
    }

    companion object {
        const val ACTION_START_SERVICE = "com.malek.dropdownloader.action.START_DOWNLOAD_SERVICE"
        const val ACTION_STOP_SERVICE = "com.malek.dropdownloader.action.STOP_DOWNLOAD_SERVICE"
    }
}
