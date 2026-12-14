package com.junkfood.seal.util

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.MainActivity
import com.junkfood.seal.NotificationActionReceiver
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_CANCEL_TASK
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_ERROR_REPORT
import com.junkfood.seal.NotificationActionReceiver.Companion.ACTION_KEY
import com.junkfood.seal.NotificationActionReceiver.Companion.ERROR_REPORT_KEY
import com.junkfood.seal.NotificationActionReceiver.Companion.NOTIFICATION_ID_KEY
import com.junkfood.seal.NotificationActionReceiver.Companion.TASK_ID_KEY
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateString
import kotlin.math.absoluteValue

private const val TAG = "NotificationUtil"

internal object CompletionChannelRouter {
    const val CHANNEL_COMPLETE_DEFAULT = "download_complete_default"
    const val CHANNEL_COMPLETE_MUTED = "download_complete_muted"
    const val CHANNEL_COMPLETE_CUSTOM_PREFIX = "download_complete_custom_"

    fun resolveChannelId(mode: Int, customUri: String): String {
        return when (mode) {
            SOUND_MODE_MUTED -> CHANNEL_COMPLETE_MUTED
            SOUND_MODE_CUSTOM -> {
                if (customUri.isNotBlank()) {
                    "$CHANNEL_COMPLETE_CUSTOM_PREFIX${customUri.hashCode().absoluteValue}"
                } else {
                    CHANNEL_COMPLETE_DEFAULT
                }
            }
            else -> CHANNEL_COMPLETE_DEFAULT
        }
    }
}

@SuppressLint("StaticFieldLeak")
object NotificationUtil {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private const val PROGRESS_MAX = 100
    private const val PROGRESS_INITIAL = 0
    private const val CHANNEL_ID = "download_notification"
    private const val SERVICE_CHANNEL_ID = "download_service"
    internal const val SCHEDULED_CHANNEL_ID = "scheduled_downloads"
    internal const val CHANNEL_COMPLETE_DEFAULT = CompletionChannelRouter.CHANNEL_COMPLETE_DEFAULT
    internal const val CHANNEL_COMPLETE_MUTED = CompletionChannelRouter.CHANNEL_COMPLETE_MUTED
    internal const val CHANNEL_COMPLETE_CUSTOM_PREFIX =
        CompletionChannelRouter.CHANNEL_COMPLETE_CUSTOM_PREFIX
    private const val NOTIFICATION_GROUP_ID = "drop.download.notification"
    private const val DEFAULT_NOTIFICATION_ID = 100
    const val SERVICE_NOTIFICATION_ID = 123
    private const val PROGRESS_UPDATE_INTERVAL_MS = 350L
    private val lastProgressNotifyAt = java.util.concurrent.ConcurrentHashMap<Int, Long>()
    private lateinit var serviceNotification: Notification

    @RequiresApi(Build.VERSION_CODES.O)
    fun createNotificationChannel() {
        val name = context.getString(R.string.channel_name)
        val descriptionText = context.getString(R.string.channel_description)
        val importance = NotificationManager.IMPORTANCE_LOW
        val channelGroup =
            NotificationChannelGroup(NOTIFICATION_GROUP_ID, context.getString(R.string.download))
        val channel =
            NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                group = NOTIFICATION_GROUP_ID
            }
        val serviceChannel =
            NotificationChannel(SERVICE_CHANNEL_ID, name, importance).apply {
                description = context.getString(R.string.service_title)
                group = NOTIFICATION_GROUP_ID
            }
        val scheduledChannel =
            NotificationChannel(
                SCHEDULED_CHANNEL_ID,
                context.getString(R.string.drop_notif_channel_scheduled),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.drop_notif_channel_scheduled_desc)
                group = NOTIFICATION_GROUP_ID
            }
        notificationManager.createNotificationChannelGroup(channelGroup)
        notificationManager.createNotificationChannel(channel)
        notificationManager.createNotificationChannel(serviceChannel)
        notificationManager.createNotificationChannel(scheduledChannel)
        ensureCompletionNotificationChannel()
    }

    fun scheduledNotificationId(scheduledId: String): Int =
        10_000 + (scheduledId.hashCode().absoluteValue % 80_000)

    private fun ensureScheduledChannelExists() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (notificationManager.getNotificationChannel(SCHEDULED_CHANNEL_ID) == null) {
            createNotificationChannel()
        }
    }

    private fun openDownloadsPendingIntent(requestCode: Int): PendingIntent {
        val intent =
            Intent(context.applicationContext, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_DOWNLOADS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        return PendingIntent.getActivity(
            context.applicationContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun notifyScheduledCreated(
        scheduledId: String,
        label: String,
        formattedTime: String,
    ) {
        if (!NOTIFICATION.getBoolean()) return
        ensureScheduledChannelExists()
        val notifId = scheduledNotificationId(scheduledId)
        val content =
            listOf(formattedTime, label).filter { it.isNotBlank() }.joinToString(" • ")
        val body = context.getString(R.string.drop_notif_scheduled_body, content)
        val notification =
            NotificationCompat.Builder(context, SCHEDULED_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_drop)
                .setContentTitle(context.getString(R.string.drop_notif_scheduled_title))
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(openDownloadsPendingIntent(notifId))
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .build()
        runCatching { notificationManager.notify(notifId, notification) }
    }

    fun notifyScheduledDue(scheduledId: String, label: String) {
        if (!NOTIFICATION.getBoolean()) return
        ensureScheduledChannelExists()
        val notifId = scheduledNotificationId(scheduledId)
        val notification =
            NotificationCompat.Builder(context, SCHEDULED_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_drop)
                .setContentTitle(context.getString(R.string.drop_notif_due_title))
                .setContentText(context.getString(R.string.drop_notif_due_body, label))
                .setContentIntent(openDownloadsPendingIntent(notifId))
                .setAutoCancel(true)
                .build()
        runCatching { notificationManager.notify(notifId, notification) }
    }

    fun notifyScheduledWaitingForInternet(scheduledId: String, label: String) {
        if (!NOTIFICATION.getBoolean()) return
        ensureScheduledChannelExists()
        val notifId = scheduledNotificationId(scheduledId)
        val body = context.getString(R.string.drop_notif_waiting_body, label)
        val notification =
            NotificationCompat.Builder(context, SCHEDULED_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_drop)
                .setContentTitle(context.getString(R.string.drop_notif_waiting_title))
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(openDownloadsPendingIntent(notifId))
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .build()
        runCatching { notificationManager.notify(notifId, notification) }
    }

    fun buildScheduledForegroundNotification(
        scheduledId: String,
        title: String,
        progressPercent: Int,
        detailText: String,
        cancelIntent: PendingIntent? = null,
    ): Notification {
        ensureScheduledChannelExists()
        val notifId = scheduledNotificationId(scheduledId)
        val header =
            if (progressPercent > 0) {
                "${context.getString(R.string.drop_notif_in_progress_title)} ($progressPercent%)"
            } else {
                context.getString(R.string.drop_notif_started_title)
            }
        val contentTitle = if (title.isNotBlank()) "$header • $title" else header
        val resolvedDetail =
            detailText.ifBlank { context.getString(R.string.drop_notif_preparing_desc) }
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_drop)
            .setContentTitle(contentTitle)
            .setContentText(resolvedDetail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(resolvedDetail))
            .setProgress(PROGRESS_MAX, progressPercent.coerceIn(0, PROGRESS_MAX), progressPercent <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openDownloadsPendingIntent(notifId))
            .apply {
                if (cancelIntent != null) {
                    addAction(
                        R.drawable.outline_cancel_24,
                        context.getString(R.string.cancel),
                        cancelIntent,
                    )
                }
            }
            .build()
    }

    fun getCompletionSoundMode(): Int =
        DOWNLOAD_COMPLETE_SOUND_MODE.getInt(SOUND_MODE_DEFAULT).let { mode ->
            if (mode == SOUND_MODE_CUSTOM && DOWNLOAD_COMPLETE_SOUND_URI.getString().isBlank()) {
                SOUND_MODE_DEFAULT
            } else {
                mode
            }
        }

    fun getCompletionSoundUriString(): String = DOWNLOAD_COMPLETE_SOUND_URI.getString()

    fun getCompletionSoundName(): String = DOWNLOAD_COMPLETE_SOUND_NAME.getString()

    fun updateCompletionSoundPreference(
        mode: Int,
        customUri: String = "",
        customName: String = "",
    ) {
        val effectiveMode =
            if (mode == SOUND_MODE_CUSTOM && customUri.isBlank()) SOUND_MODE_DEFAULT else mode
        DOWNLOAD_COMPLETE_SOUND_MODE.updateInt(effectiveMode)
        if (effectiveMode == SOUND_MODE_CUSTOM) {
            DOWNLOAD_COMPLETE_SOUND_URI.updateString(customUri)
            DOWNLOAD_COMPLETE_SOUND_NAME.updateString(customName)
        } else if (effectiveMode == SOUND_MODE_DEFAULT) {
            DOWNLOAD_COMPLETE_SOUND_URI.updateString("")
            DOWNLOAD_COMPLETE_SOUND_NAME.updateString("")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ensureCompletionNotificationChannel(effectiveMode, customUri)
        }
    }

    internal fun resolveCompletionChannelId(
        mode: Int = getCompletionSoundMode(),
        customUri: String = getCompletionSoundUriString(),
    ): String = CompletionChannelRouter.resolveChannelId(mode = mode, customUri = customUri)

    internal fun resolveNotificationSoundUri(
        mode: Int = getCompletionSoundMode(),
        customUri: String = getCompletionSoundUriString(),
    ): Uri? {
        return when (mode) {
            SOUND_MODE_MUTED -> null
            SOUND_MODE_CUSTOM ->
                customUri.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    ?: Settings.System.DEFAULT_NOTIFICATION_URI
            else -> Settings.System.DEFAULT_NOTIFICATION_URI
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun ensureCompletionNotificationChannel(
        mode: Int = getCompletionSoundMode(),
        customUri: String = getCompletionSoundUriString(),
    ): String {
        val channelId = resolveCompletionChannelId(mode, customUri)
        val groupName = context.getString(R.string.download)
        notificationManager.createNotificationChannelGroup(
            NotificationChannelGroup(NOTIFICATION_GROUP_ID, groupName)
        )

        // Remove stale custom completion channels if a different URI is chosen
        runCatching {
            notificationManager.notificationChannels
                .filter { ch ->
                    ch.id.startsWith(CHANNEL_COMPLETE_CUSTOM_PREFIX) && ch.id != channelId
                }
                .forEach { stale -> notificationManager.deleteNotificationChannel(stale.id) }
        }

        val audioAttributes =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

        val channel =
            when (channelId) {
                CHANNEL_COMPLETE_MUTED ->
                    NotificationChannel(
                        CHANNEL_COMPLETE_MUTED,
                        context.getString(R.string.drop_notif_channel_complete_muted),
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        description = context.getString(R.string.drop_notif_channel_complete_desc)
                        group = NOTIFICATION_GROUP_ID
                        setSound(null, null)
                        enableVibration(false)
                    }
                else -> {
                    val isCustom = channelId.startsWith(CHANNEL_COMPLETE_CUSTOM_PREFIX)
                    val channelTitle =
                        if (isCustom) context.getString(R.string.drop_notif_channel_complete_custom)
                        else context.getString(R.string.drop_notif_channel_complete)
                    val soundUri = resolveNotificationSoundUri(mode, customUri)
                    NotificationChannel(
                        channelId,
                        channelTitle,
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ).apply {
                        description = context.getString(R.string.drop_notif_channel_complete_desc)
                        group = NOTIFICATION_GROUP_ID
                        if (soundUri != null) {
                            setSound(soundUri, audioAttributes)
                        } else {
                            setSound(null, null)
                        }
                    }
                }
            }
        notificationManager.createNotificationChannel(channel)
        return channelId
    }

    private fun safeNotify(notificationId: Int, notification: Notification) {
        if (!areNotificationsEnabled()) return
        try {
            notificationManager.notify(notificationId, notification)
        } catch (se: SecurityException) {
            Log.w(TAG, "Notification permission denied; skipping notify($notificationId)", se)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to post notification($notificationId)", t)
        }
    }

    fun notifyProgress(
        title: String,
        notificationId: Int = DEFAULT_NOTIFICATION_ID,
        progress: Int = PROGRESS_INITIAL,
        taskId: String? = null,
        text: String? = null,
    ) {
        if (!NOTIFICATION.getBoolean() || !areNotificationsEnabled()) return
        val now = android.os.SystemClock.elapsedRealtime()
        val last = lastProgressNotifyAt[notificationId] ?: 0L
        if (progress in 1..99 && now - last < PROGRESS_UPDATE_INTERVAL_MS) {
            return
        }
        lastProgressNotifyAt[notificationId] = now
        val pendingIntent =
            taskId?.let {
                Intent(context.applicationContext, NotificationActionReceiver::class.java)
                    .putExtra(TASK_ID_KEY, taskId)
                    .putExtra(NOTIFICATION_ID_KEY, notificationId)
                    .putExtra(ACTION_KEY, ACTION_CANCEL_TASK)
                    .run {
                        PendingIntent.getBroadcast(
                            context.applicationContext,
                            notificationId,
                            this,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                    }
            }

        val safeTitle = SecretRedactor.redact(title)
        val safeText = text?.let(SecretRedactor::redact)
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_drop)
            .setContentTitle(safeTitle)
            .setProgress(PROGRESS_MAX, progress, progress <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeText))
            .run {
                pendingIntent?.let {
                    addAction(R.drawable.outline_cancel_24, context.getString(R.string.cancel), it)
                }
                safeNotify(notificationId, build())
            }
    }

    fun finishNotification(
        notificationId: Int = DEFAULT_NOTIFICATION_ID,
        title: String? = null,
        text: String? = null,
        intent: PendingIntent? = null,
    ) {
        Log.d(TAG, "finishNotification: ")
        lastProgressNotifyAt.remove(notificationId)
        runCatching { notificationManager.cancel(notificationId) }
        if (!NOTIFICATION.getBoolean() || !areNotificationsEnabled()) return

        val builder =
            buildCompletionNotification(
                title = title?.let(SecretRedactor::redact),
                text = text?.let(SecretRedactor::redact),
                intent = intent,
            )
        safeNotify(notificationId, builder.build())
    }

    internal fun buildCompletionNotification(
        title: String? = null,
        text: String? = null,
        intent: PendingIntent? = null,
        mode: Int = getCompletionSoundMode(),
        customUri: String = getCompletionSoundUriString(),
    ): NotificationCompat.Builder {
        val channelId =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ensureCompletionNotificationChannel(mode, customUri)
            } else {
                resolveCompletionChannelId(mode, customUri)
            }
        val soundUri = resolveNotificationSoundUri(mode, customUri)
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_drop)
            .setContentText(text)
            .setOngoing(false)
            .setAutoCancel(true)
            .apply {
                title?.let { setContentTitle(it) }
                intent?.let { setContentIntent(it) }
                if (mode == SOUND_MODE_MUTED) {
                    setSilent(true)
                    setSound(null)
                } else {
                    setSilent(false)
                    if (soundUri != null) {
                        setSound(soundUri)
                    }
                }
            }
    }

    fun finishNotificationForCustomCommands(
        notificationId: Int = DEFAULT_NOTIFICATION_ID,
        title: String? = null,
        text: String? = null,
    ) {
        if (!NOTIFICATION.getBoolean() || !areNotificationsEnabled()) return
        val builder =
            buildCompletionNotification(
                    title = title?.let(SecretRedactor::redact),
                    text = text?.let(SecretRedactor::redact),
                )
                .setProgress(0, 0, false)
                .setStyle(null)

        safeNotify(notificationId, builder.build())
    }

    fun makeServiceNotification(intent: PendingIntent, text: String? = null): Notification {
        serviceNotification =
            NotificationCompat.Builder(context, SERVICE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_drop)
                .setContentTitle(context.getString(R.string.service_title))
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(intent)
                .setForegroundServiceBehavior(FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        return serviceNotification
    }

    fun updateServiceNotificationForActiveCount(activeCount: Int) {
        if (!::serviceNotification.isInitialized || !areNotificationsEnabled()) return
        val content =
            if (activeCount > 0) context.getString(R.string.drop_service_active_count, activeCount)
            else null
        serviceNotification =
            NotificationCompat.Builder(context, serviceNotification)
                .setContentTitle(context.getString(R.string.service_title))
                .setContentText(content)
                .build()
        safeNotify(SERVICE_NOTIFICATION_ID, serviceNotification)
    }

    fun updateServiceNotificationForPlaylist(index: Int, itemCount: Int) {
        if (!::serviceNotification.isInitialized || !areNotificationsEnabled()) return
        serviceNotification =
            NotificationCompat.Builder(context, serviceNotification)
                .setContentTitle(context.getString(R.string.service_title) + " ($index/$itemCount)")
                .build()
        safeNotify(SERVICE_NOTIFICATION_ID, serviceNotification)
    }

    fun cancelNotification(notificationId: Int) {
        lastProgressNotifyAt.remove(notificationId)
        runCatching { notificationManager.cancel(notificationId) }
    }

    fun notifyError(
        title: String,
        textId: Int = R.string.download_error_msg,
        notificationId: Int,
        report: String,
        contentTextOverride: String? = null,
    ) {
        lastProgressNotifyAt.remove(notificationId)
        runCatching { notificationManager.cancel(notificationId) }
        if (!NOTIFICATION.getBoolean() || !areNotificationsEnabled()) return

        val safeTitle = SecretRedactor.redact(title)
        val safeReport = SecretRedactor.redact(report).take(3000)
        val safeContent =
            contentTextOverride?.let(SecretRedactor::redact) ?: context.getString(textId)

        val intent =
            Intent()
                .setClass(context, NotificationActionReceiver::class.java)
                .putExtra(NOTIFICATION_ID_KEY, notificationId)
                .putExtra(ERROR_REPORT_KEY, safeReport)
                .putExtra(ACTION_KEY, ACTION_ERROR_REPORT)

        val pendingIntent =
            PendingIntent.getBroadcast(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_ONE_SHOT or
                    PendingIntent.FLAG_IMMUTABLE or
                    PendingIntent.FLAG_UPDATE_CURRENT,
            )
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_drop)
            .setContentTitle(safeTitle)
            .setContentText(safeContent)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeContent))
            .setOngoing(false)
            .setAutoCancel(true)
            .addAction(
                R.drawable.outline_content_copy_24,
                context.getString(R.string.copy_error_report),
                pendingIntent,
            )
            .run {
                safeNotify(notificationId, build())
            }
    }

    fun makeNotificationForCustomCommand(
        notificationId: Int,
        taskId: String,
        progress: Int,
        text: String? = null,
        templateName: String,
        taskUrl: String,
    ) {
        if (!NOTIFICATION.getBoolean() || !areNotificationsEnabled()) return

        val intent =
            Intent(context.applicationContext, NotificationActionReceiver::class.java)
                .putExtra(TASK_ID_KEY, taskId)
                .putExtra(NOTIFICATION_ID_KEY, notificationId)
                .putExtra(ACTION_KEY, ACTION_CANCEL_TASK)

        val pendingIntent =
            PendingIntent.getBroadcast(
                context.applicationContext,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val safeUrl = SecretRedactor.redact(taskUrl)
        val safeText = text?.let(SecretRedactor::redact)
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_drop)
            .setContentTitle(
                "[${templateName}_$safeUrl] " +
                    context.getString(R.string.execute_command_notification)
            )
            .setContentText(safeText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(PROGRESS_MAX, progress, progress == -1)
            .addAction(
                R.drawable.outline_cancel_24,
                context.getString(R.string.cancel),
                pendingIntent,
            )
            .run { safeNotify(notificationId, build()) }
    }

    fun cancelAllNotifications() {
        lastProgressNotifyAt.clear()
        notificationManager.cancelAll()
    }

    fun areNotificationsEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT <= 24) true
        else notificationManager.areNotificationsEnabled()
    }
}
