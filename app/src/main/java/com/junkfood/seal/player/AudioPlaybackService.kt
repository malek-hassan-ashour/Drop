package com.junkfood.seal.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.junkfood.seal.MainActivity
import com.junkfood.seal.R
import com.junkfood.seal.util.PreferenceUtil

@OptIn(UnstableApi::class)
class AudioPlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        createAudioNotificationChannel()

        val notificationProvider =
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(AUDIO_CHANNEL_ID)
                .setChannelName(R.string.drop_audio_channel_name)
                .setNotificationId(AUDIO_NOTIFICATION_ID)
                .build()
                .apply { setSmallIcon(R.drawable.ic_stat_drop) }
        setMediaNotificationProvider(notificationProvider)

        val audioAttributes =
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build()

        val player =
            ExoPlayer.Builder(this)
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .build()

        player.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) {
                        PlaybackActivityTracker.notifyAudioStarted()
                    } else {
                        val currentId = player.currentMediaItem?.mediaId
                        if (!currentId.isNullOrBlank()) {
                            PreferenceUtil.savePlaybackPosition(currentId, player.currentPosition)
                        }
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    mediaItem?.mediaId?.takeIf { it.isNotBlank() }?.let { id ->
                        PreferenceUtil.savePlaybackPosition(id, player.currentPosition)
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        val currentId = player.currentMediaItem?.mediaId
                        if (!currentId.isNullOrBlank()) {
                            PreferenceUtil.savePlaybackPosition(currentId, 0L)
                        }
                    }
                }
            }
        )

        val sessionActivityIntent =
            PendingIntent.getActivity(
                this,
                AUDIO_PENDING_INTENT_REQUEST,
                Intent(this, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_OPEN_AUDIO_PLAYER
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        mediaSession =
            MediaSession.Builder(this, player)
                .setSessionActivity(sessionActivityIntent)
                .setCallback(
                    object : MediaSession.Callback {
                        override fun onConnect(
                            session: MediaSession,
                            controller: MediaSession.ControllerInfo,
                        ): MediaSession.ConnectionResult {
                            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).build()
                        }
                    }
                )
                .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (
            player == null ||
                !player.playWhenReady ||
                player.mediaItemCount == 0 ||
                player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            val currentId = player.currentMediaItem?.mediaId
            if (!currentId.isNullOrBlank()) {
                PreferenceUtil.savePlaybackPosition(currentId, player.currentPosition)
            }
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    private fun createAudioNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(AUDIO_CHANNEL_ID) == null) {
                val channel =
                    NotificationChannel(
                        AUDIO_CHANNEL_ID,
                        getString(R.string.drop_audio_channel_name),
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        description = getString(R.string.drop_audio_channel_desc)
                        setShowBadge(false)
                    }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        private const val AUDIO_CHANNEL_ID = "drop_audio_playback"
        private const val AUDIO_NOTIFICATION_ID = 7310
        private const val AUDIO_PENDING_INTENT_REQUEST = 7311
    }
}
