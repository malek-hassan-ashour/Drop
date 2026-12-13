package com.junkfood.seal.ui.page.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaItem.SubtitleConfiguration
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.junkfood.seal.R
import com.junkfood.seal.player.AudioPlayerController
import com.junkfood.seal.player.MediaErrorKind
import com.junkfood.seal.player.PlayableTrack
import com.junkfood.seal.player.PlaybackActivityTracker
import com.junkfood.seal.player.PlaybackRepository
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.toFileSizeText
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

private enum class FitMode(val resizeMode: Int) {
    FIT(AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM(AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    FILL(AspectRatioFrameLayout.RESIZE_MODE_FILL),
}

private enum class GestureHudType {
    BRIGHTNESS,
    VOLUME,
    SEEK,
}

private data class TrackOption(
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean,
)

@OptIn(UnstableApi::class)
@Composable
fun TaskInspectionPlayerPage(
    initialPath: String,
    initialTitle: String,
    onNavigateBack: () -> Unit,
    onOpenAudioPlayer: (PlayableTrack) -> Unit,
    audioPlayerController: AudioPlayerController = koinInject(),
) {
    val colors = DropTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    val history by DatabaseUtil.getDownloadHistoryFlow().collectAsStateWithLifecycle(emptyList())
    val isInPipMode by PlaybackActivityTracker.isInPipMode.collectAsStateWithLifecycle()

    var currentPath by remember(initialPath) { mutableStateOf(initialPath) }
    var currentTitle by remember(initialTitle, initialPath) {
        mutableStateOf(
            initialTitle.ifBlank { File(initialPath).nameWithoutExtension.ifBlank { "Video" } }
        )
    }

    val videoPlaylistResult =
        remember(currentPath, currentTitle, history) {
            PlaybackRepository.buildPlaylistAround(
                currentPath = currentPath,
                currentTitle = currentTitle,
                history = history,
                audioOnly = false,
            )
        }
    val videoPlaylist = videoPlaylistResult.tracks
    val currentVideoIndex = videoPlaylistResult.currentIndex
    val prevVideoTrack =
        PlaybackRepository.previousIndex(currentVideoIndex, videoPlaylist.size, wrapAround = false)
            ?.let { videoPlaylist.getOrNull(it) }
    val nextVideoTrack =
        PlaybackRepository.nextIndex(currentVideoIndex, videoPlaylist.size, wrapAround = false)
            ?.let { videoPlaylist.getOrNull(it) }

    val audioCandidates =
        remember(currentPath, history) {
            PlaybackRepository.scanUpNextInFolder(currentPath, history, audioOnly = true)
        }

    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isTouchLocked by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var fitMode by remember { mutableStateOf(FitMode.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showTrackMenu by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Unified HUD for Brightness, Volume, and Horizontal Swipe Seek
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var gestureHudType by remember { mutableStateOf(GestureHudType.BRIGHTNESS) }
    var swipeSeekTargetMs by remember { mutableLongStateOf(-1L) }

    val subtitleOptions = remember { mutableStateListOf<TrackOption>() }
    val audioTrackOptions = remember { mutableStateListOf<TrackOption>() }
    var activeSubtitleLabel by remember { mutableStateOf<String?>(null) }
    var externalSubtitleUri by remember { mutableStateOf<Uri?>(null) }
    var externalSubtitleName by remember { mutableStateOf<String?>(null) }

    val exoPlayer =
        remember(context) {
            val videoAudioAttrs =
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build()
            ExoPlayer.Builder(context)
                .setAudioAttributes(videoAudioAttrs, true)
                .setHandleAudioBecomingNoisy(true)
                .build()
        }

    fun switchToVideoTrack(track: PlayableTrack) {
        PreferenceUtil.savePlaybackPosition(currentPath, exoPlayer.currentPosition.coerceAtLeast(0L))
        externalSubtitleUri = null
        externalSubtitleName = null
        currentPath = track.path
        currentTitle = track.title
    }

    fun updateTrackLists(tracks: Tracks) {
        subtitleOptions.clear()
        audioTrackOptions.clear()
        var foundSub: String? = null
        tracks.groups.forEachIndexed { gIndex, group ->
            if (group.type == C.TRACK_TYPE_TEXT) {
                for (tIndex in 0 until group.length) {
                    val format = group.getTrackFormat(tIndex)
                    val label =
                        listOfNotNull(format.label, format.language)
                            .distinct()
                            .joinToString(" • ")
                            .ifBlank { "Subtitle ${tIndex + 1}" }
                    val selected = group.isTrackSelected(tIndex)
                    if (selected) foundSub = label
                    subtitleOptions.add(TrackOption(label, gIndex, tIndex, selected))
                }
            } else if (group.type == C.TRACK_TYPE_AUDIO) {
                for (tIndex in 0 until group.length) {
                    val format = group.getTrackFormat(tIndex)
                    val label =
                        listOfNotNull(format.label, format.language)
                            .distinct()
                            .joinToString(" • ")
                            .ifBlank { "Audio ${tIndex + 1}" }
                    audioTrackOptions.add(
                        TrackOption(label, gIndex, tIndex, group.isTrackSelected(tIndex))
                    )
                }
            }
        }
        activeSubtitleLabel = foundSub ?: externalSubtitleName
    }

    fun loadMedia(path: String, subUri: Uri? = externalSubtitleUri) {
        errorMessage = null
        val exists = PlaybackRepository.isFileAvailable(path)
        val uri = PlaybackRepository.resolvePlayableUri(path)
        if (!exists || uri == null) {
            errorMessage = context.getString(R.string.drop_missing_file)
            return
        }
        PlaybackActivityTracker.notifyVideoStarted { audioPlayerController.pauseIfPlaying() }
        val mediaItemBuilder = MediaItem.Builder().setMediaId(path).setUri(uri)
        if (subUri != null) {
            val mime =
                when {
                    subUri.toString().endsWith(".vtt", true) -> MimeTypes.TEXT_VTT
                    subUri.toString().endsWith(".ass", true) ||
                        subUri.toString().endsWith(".ssa", true) -> MimeTypes.TEXT_SSA
                    else -> MimeTypes.APPLICATION_SUBRIP
                }
            val subConfig =
                SubtitleConfiguration.Builder(subUri)
                    .setMimeType(mime)
                    .setLanguage("und")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
            mediaItemBuilder.setSubtitleConfigurations(listOf(subConfig))
        }
        val savedPos = PreferenceUtil.getPlaybackPosition(path)
        val startPos = if (PlaybackRepository.shouldResumeFromPosition(savedPos, 0L)) savedPos else 0L
        exoPlayer.setMediaItem(mediaItemBuilder.build(), startPos)
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(currentPath) {
        loadMedia(currentPath, externalSubtitleUri)
    }

    // Lifecycle & session coordination (pause video when backgrounded outside PiP or when audio starts)
    DisposableEffect(exoPlayer, lifecycleOwner) {
        PlaybackActivityTracker.registerActiveVideoPauseHandler {
            if (exoPlayer.isPlaying) {
                exoPlayer.pause()
            }
        }
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP && !PlaybackActivityTracker.isInPipMode.value) {
                    if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                    }
                    PreferenceUtil.savePlaybackPosition(
                        currentPath,
                        exoPlayer.currentPosition.coerceAtLeast(0L),
                    )
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)

        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                    if (playing) {
                        PlaybackActivityTracker.notifyVideoStarted {
                            audioPlayerController.pauseIfPlaying()
                        }
                    } else {
                        PlaybackActivityTracker.setVideoPlaying(false)
                        PreferenceUtil.savePlaybackPosition(
                            currentPath,
                            exoPlayer.currentPosition.coerceAtLeast(0L),
                        )
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    if (!isScrubbing) {
                        positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    }
                    if (playbackState == Player.STATE_ENDED) {
                        PreferenceUtil.savePlaybackPosition(currentPath, 0L)
                        nextVideoTrack?.let { next ->
                            switchToVideoTrack(next)
                        }
                    }
                }

                override fun onTracksChanged(tracks: Tracks) {
                    updateTrackLists(tracks)
                }

                override fun onPlayerError(error: PlaybackException) {
                    PlaybackActivityTracker.setVideoPlaying(false)
                    val kind =
                        PlaybackRepository.classifyPlaybackError(
                            fileExists = PlaybackRepository.isFileAvailable(currentPath),
                            errorMessage = error.localizedMessage,
                        )
                    errorMessage =
                        when (kind) {
                            MediaErrorKind.FILE_MISSING -> context.getString(R.string.drop_missing_file)
                            MediaErrorKind.UNSUPPORTED_FORMAT ->
                                context.getString(R.string.drop_player_unsupported_codec)
                            MediaErrorKind.CORRUPT_OR_UNREADABLE,
                            MediaErrorKind.UNKNOWN ->
                                error.localizedMessage
                                    ?: context.getString(R.string.drop_player_unsupported_codec)
                        }
                }
            }
        exoPlayer.addListener(listener)
        onDispose {
            PlaybackActivityTracker.registerActiveVideoPauseHandler(null)
            PlaybackActivityTracker.setVideoPlaying(false)
            PlaybackActivityTracker.setInPipMode(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
            PreferenceUtil.savePlaybackPosition(
                currentPath,
                exoPlayer.currentPosition.coerceAtLeast(0L),
            )
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, isScrubbing) {
        while (true) {
            if (!isScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (isPlaying) {
                PreferenceUtil.savePlaybackPosition(currentPath, exoPlayer.currentPosition)
            }
            delay(350L)
        }
    }

    // Auto-hide controls cleanly during playback
    LaunchedEffect(showControls, isPlaying, isTouchLocked, showSpeedMenu, showTrackMenu) {
        if (showControls && isPlaying && !isTouchLocked && !showSpeedMenu && !showTrackMenu) {
            delay(4000L)
            showControls = false
        }
    }

    LaunchedEffect(gestureHudText, swipeSeekTargetMs) {
        if (gestureHudText != null && swipeSeekTargetMs < 0L) {
            delay(1100L)
            gestureHudText = null
        }
    }

    LaunchedEffect(isFullscreen) {
        activity?.let { act ->
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler(enabled = isFullscreen && !isInPipMode) {
        isFullscreen = false
    }

    val subtitlePickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                externalSubtitleUri = uri
                externalSubtitleName = uri.lastPathSegment?.substringAfterLast('/') ?: "Subtitle"
                loadMedia(currentPath, uri)
            }
        }

    val audioManager =
        remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var volumeAccumulator by remember { mutableFloatStateOf(0f) }

    val currentTrackInfo = videoPlaylist.getOrNull(currentVideoIndex)
    val effectiveFullscreen = isFullscreen || isInPipMode

    Column(
        modifier =
            Modifier.fillMaxSize()
                .background(if (effectiveFullscreen) Color.Black else colors.bg)
                .then(
                    if (!effectiveFullscreen) Modifier.statusBarsPadding().navigationBarsPadding()
                    else Modifier
                )
    ) {
        if (!effectiveFullscreen) {
            // Top Header with Back + Title + Audio Mode switch
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = DropDimens.Space16, vertical = DropDimens.Space10),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.size(DropDimens.TouchTarget).testTag("video_player_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = colors.text,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val headerMeta =
                        listOfNotNull(
                                PlaybackRepository.extractExtension(currentPath)
                                    .takeIf { it.isNotBlank() }
                                    ?.uppercase(),
                                if (durationMs > 0L) PlaybackRepository.formatDurationMs(durationMs)
                                else null,
                                currentTrackInfo?.sizeBytes?.takeIf { it > 0L }?.toFileSizeText(),
                            )
                            .joinToString(" • ")
                    Text(
                        text = headerMeta.ifBlank { stringResource(R.string.drop_player_video_tab) },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(DropDimens.RadiusPill),
                    color = colors.primarySoft,
                    border = BorderStroke(1.dp, colors.limeStroke.copy(alpha = 0.45f)),
                    modifier =
                        Modifier.height(40.dp)
                            .clip(RoundedCornerShape(DropDimens.RadiusPill))
                            .clickable {
                                exoPlayer.pause()
                                val track =
                                    currentTrackInfo?.copy(isAudio = false)
                                        ?: PlayableTrack(
                                            path = currentPath,
                                            title = currentTitle,
                                            isAudio = false,
                                        )
                                audioPlayerController.playSingle(track, audioCandidates)
                                onOpenAudioPlayer(track)
                            }
                            .testTag("switch_to_audio_mode_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Headphones,
                            contentDescription = null,
                            tint = colors.onPrimarySoft,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.drop_player_audio_tab),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onPrimarySoft,
                        )
                    }
                }
            }
        }

        // Pure Cinema Viewport
        Box(
            modifier =
                if (effectiveFullscreen) {
                    Modifier.fillMaxSize().background(Color.Black)
                } else {
                    Modifier.fillMaxWidth()
                        .padding(horizontal = DropDimens.Space16)
                        .clip(RoundedCornerShape(DropDimens.RadiusCard))
                        .background(Color.Black)
                        .aspectRatio(16f / 9.5f)
                }
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                        resizeMode = fitMode.resizeMode
                        layoutParams =
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                    }
                },
                update = { view ->
                    view.resizeMode = fitMode.resizeMode
                    if (view.player != exoPlayer) view.player = exoPlayer
                },
            )

            // Gesture Layer: Tap / Double-Tap / Vertical Brightness & Volume / Horizontal Seek Drag
            if (!isInPipMode) {
                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .pointerInput(isTouchLocked, currentPath) {
                                detectTapGestures(
                                    onTap = { showControls = !showControls },
                                    onDoubleTap = { offset ->
                                        if (isTouchLocked) return@detectTapGestures
                                        val delta =
                                            if (offset.x < size.width / 2f) -10_000L else 10_000L
                                        val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                                        val target =
                                            (exoPlayer.currentPosition + delta).coerceIn(
                                                0L,
                                                maxDur.coerceAtLeast(exoPlayer.currentPosition + 10_000L),
                                            )
                                        exoPlayer.seekTo(target)
                                        positionMs = target
                                        gestureHudType = GestureHudType.SEEK
                                        gestureHudText =
                                            "${PlaybackRepository.formatDurationMs(target)} (${if (delta > 0) "+10s" else "-10s"})"
                                    },
                                )
                            }
                            .pointerInput(isTouchLocked) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        volumeAccumulator =
                                            audioManager
                                                .getStreamVolume(AudioManager.STREAM_MUSIC)
                                                .toFloat()
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        if (isTouchLocked) return@detectVerticalDragGestures
                                        change.consume()
                                        val isLeft = change.position.x < size.width / 2f
                                        if (isLeft && activity != null) {
                                            gestureHudType = GestureHudType.BRIGHTNESS
                                            val lp = activity.window.attributes
                                            val current =
                                                if (lp.screenBrightness < 0f) 0.5f
                                                else lp.screenBrightness
                                            val next =
                                                (current - dragAmount / 520f).coerceIn(0.05f, 1f)
                                            lp.screenBrightness = next
                                            activity.window.attributes = lp
                                            gestureHudText = "${(next * 100).roundToInt()}%"
                                        } else {
                                            gestureHudType = GestureHudType.VOLUME
                                            val maxVol =
                                                audioManager.getStreamMaxVolume(
                                                    AudioManager.STREAM_MUSIC
                                                )
                                            if (maxVol > 0) {
                                                val deltaVol = (-dragAmount / 480f) * maxVol
                                                volumeAccumulator =
                                                    (volumeAccumulator + deltaVol).coerceIn(
                                                        0f,
                                                        maxVol.toFloat(),
                                                    )
                                                val targetVol =
                                                    volumeAccumulator.roundToInt().coerceIn(0, maxVol)
                                                audioManager.setStreamVolume(
                                                    AudioManager.STREAM_MUSIC,
                                                    targetVol,
                                                    0,
                                                )
                                                val pct = (targetVol * 100) / maxVol
                                                gestureHudText = "$pct%"
                                            }
                                        }
                                    },
                                )
                            }
                            .pointerInput(isTouchLocked, durationMs) {
                                var dragStartPosMs = 0L
                                var dragDeltaMs = 0L
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        if (isTouchLocked) return@detectHorizontalDragGestures
                                        dragStartPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                        dragDeltaMs = 0L
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        if (isTouchLocked) return@detectHorizontalDragGestures
                                        change.consume()
                                        val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                                        if (maxDur > 0L) {
                                            val ratio = dragAmount / size.width.coerceAtLeast(1)
                                            dragDeltaMs += (ratio * maxDur.coerceAtMost(180_000L)).toLong()
                                            val target =
                                                (dragStartPosMs + dragDeltaMs).coerceIn(0L, maxDur)
                                            swipeSeekTargetMs = target
                                            val diffSec = ((target - dragStartPosMs) / 1000L)
                                            val sign = if (diffSec >= 0L) "+" else "-"
                                            gestureHudType = GestureHudType.SEEK
                                            gestureHudText =
                                                "${PlaybackRepository.formatDurationMs(target)} ($sign${abs(diffSec)}s)"
                                        }
                                    },
                                    onDragEnd = {
                                        if (!isTouchLocked && swipeSeekTargetMs >= 0L) {
                                            exoPlayer.seekTo(swipeSeekTargetMs)
                                            positionMs = swipeSeekTargetMs
                                        }
                                        swipeSeekTargetMs = -1L
                                    },
                                    onDragCancel = {
                                        swipeSeekTargetMs = -1L
                                    },
                                )
                            }
                )
            }

            // Gesture Feedback Pill HUD (Brightness / Volume / Seek Preview)
            if (!isInPipMode) {
                gestureHudText?.let { hud ->
                    val hudIcon: ImageVector =
                        when (gestureHudType) {
                            GestureHudType.BRIGHTNESS -> Icons.Outlined.BrightnessHigh
                            GestureHudType.VOLUME -> Icons.Outlined.VolumeUp
                            GestureHudType.SEEK -> Icons.Filled.FastForward
                        }
                    Surface(
                        modifier = Modifier.align(Alignment.Center).padding(bottom = 110.dp),
                        color = Color.Black.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(DropDimens.RadiusPill),
                        border = BorderStroke(1.dp, colors.videoProgress.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = hudIcon,
                                contentDescription = null,
                                tint = colors.videoProgress,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = hud,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }

            // Locked State Floating Unlock Chip
            if (isTouchLocked && showControls && !isInPipMode) {
                Surface(
                    modifier =
                        Modifier.align(Alignment.TopEnd)
                            .then(if (isFullscreen) Modifier.statusBarsPadding() else Modifier)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(DropDimens.RadiusPill))
                            .clickable { isTouchLocked = false }
                            .testTag("video_touch_unlock_btn"),
                    shape = RoundedCornerShape(DropDimens.RadiusPill),
                    color = Color.Black.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, colors.videoProgress.copy(alpha = 0.6f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = stringResource(R.string.drop_player_touch_unlock),
                            tint = colors.videoProgress,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.drop_player_touch_unlock),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }
            }

            // Full Player Controls Overlay (hidden when locked or in PiP)
            androidx.compose.animation.AnimatedVisibility(
                visible = showControls && !isTouchLocked && !isInPipMode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.34f))
                ) {
                    // Top Overlay Bar (inside Fullscreen displays Back + Title + Duration; inline shows Lock)
                    Row(
                        modifier =
                            Modifier.align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                                    )
                                )
                                .then(if (isFullscreen) Modifier.statusBarsPadding() else Modifier)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (isFullscreen) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                IconButton(
                                    onClick = { isFullscreen = false },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = stringResource(R.string.back),
                                        tint = Color.White,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (durationMs > 0L) {
                                        Text(
                                            text = PlaybackRepository.formatDurationMs(durationMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.8f),
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }

                        // Touch Lock button
                        Surface(
                            shape = RoundedCornerShape(DropDimens.RadiusPill),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier =
                                Modifier.clip(RoundedCornerShape(DropDimens.RadiusPill))
                                    .clickable { isTouchLocked = true }
                                    .testTag("video_touch_lock_btn"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LockOpen,
                                    contentDescription = stringResource(R.string.drop_player_touch_lock),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                if (isFullscreen) {
                                    Text(
                                        text = stringResource(R.string.drop_player_touch_lock),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }

                    // Center Transport Row: Prev | -10s | Lime Play/Pause | +10s | Next
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 18.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { prevVideoTrack?.let { switchToVideoTrack(it) } },
                            enabled = prevVideoTrack != null,
                            modifier = Modifier.size(DropDimens.TouchTarget).testTag("video_prev_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.drop_prev),
                                tint =
                                    if (prevVideoTrack != null) Color.White
                                    else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(28.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                val nextPos = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(nextPos)
                                positionMs = nextPos
                            },
                            modifier = Modifier.size(DropDimens.TouchTarget).testTag("video_rewind_10_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Replay10,
                                contentDescription = "-10s",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }

                        Box(
                            modifier =
                                Modifier.size(62.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(colors.videoPauseBtn)
                                    .clickable {
                                        if (exoPlayer.isPlaying) {
                                            exoPlayer.pause()
                                        } else {
                                            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                                exoPlayer.seekTo(0L)
                                            }
                                            exoPlayer.play()
                                        }
                                    }
                                    .testTag("video_play_pause_btn"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector =
                                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription =
                                    if (isPlaying) stringResource(R.string.drop_pause)
                                    else stringResource(R.string.drop_action_play),
                                tint = colors.videoPauseIcon,
                                modifier = Modifier.size(34.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                                val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                                exoPlayer.seekTo(target)
                                positionMs = target
                            },
                            modifier = Modifier.size(DropDimens.TouchTarget).testTag("video_forward_10_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Forward10,
                                contentDescription = "+10s",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }

                        IconButton(
                            onClick = { nextVideoTrack?.let { switchToVideoTrack(it) } },
                            enabled = nextVideoTrack != null,
                            modifier = Modifier.size(DropDimens.TouchTarget).testTag("video_next_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.drop_next),
                                tint =
                                    if (nextVideoTrack != null) Color.White
                                    else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    // Bottom Scrubber & Action Bar
                    Column(
                        modifier =
                            Modifier.align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                    )
                                )
                                .then(if (isFullscreen) Modifier.navigationBarsPadding() else Modifier)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
                        Slider(
                            value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                            onValueChange = { newValue ->
                                isScrubbing = true
                                positionMs = newValue.toLong()
                            },
                            onValueChangeFinished = {
                                exoPlayer.seekTo(positionMs)
                                isScrubbing = false
                            },
                            valueRange = 0f..sliderMax,
                            colors =
                                SliderDefaults.colors(
                                    thumbColor = colors.videoProgress,
                                    activeTrackColor = colors.videoProgress,
                                    inactiveTrackColor = colors.videoTrack,
                                ),
                            modifier = Modifier.fillMaxWidth().height(28.dp).testTag("video_scrubber"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text =
                                    "${PlaybackRepository.formatDurationMs(positionMs)} / ${
                                        PlaybackRepository.formatDurationMs(durationMs)
                                    }",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Speed Selector
                                Box {
                                    Text(
                                        text = "${playbackSpeed}x",
                                        style =
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                        color = colors.videoProgress,
                                        modifier =
                                            Modifier.clip(RoundedCornerShape(8.dp))
                                                .clickable { showSpeedMenu = true }
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                                .testTag("video_speed_btn"),
                                    )
                                    DropdownMenu(
                                        expanded = showSpeedMenu,
                                        onDismissRequest = { showSpeedMenu = false },
                                    ) {
                                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (playbackSpeed == speed) "✓ ${speed}x"
                                                        else "${speed}x"
                                                    )
                                                },
                                                onClick = {
                                                    playbackSpeed = speed
                                                    exoPlayer.setPlaybackSpeed(speed)
                                                    showSpeedMenu = false
                                                },
                                            )
                                        }
                                    }
                                }

                                // Aspect Fit Toggle
                                IconButton(
                                    onClick = {
                                        fitMode =
                                            when (fitMode) {
                                                FitMode.FIT -> FitMode.ZOOM
                                                FitMode.ZOOM -> FitMode.FILL
                                                FitMode.FILL -> FitMode.FIT
                                            }
                                        val labelRes =
                                            when (fitMode) {
                                                FitMode.FIT -> R.string.drop_player_fit_fit
                                                FitMode.ZOOM -> R.string.drop_player_fit_zoom
                                                FitMode.FILL -> R.string.drop_player_fit_fill
                                            }
                                        ToastUtil.makeToast(context.getString(labelRes))
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AspectRatio,
                                        contentDescription = stringResource(R.string.drop_player_fit_fit),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                // Track / Subtitles Menu
                                Box {
                                    IconButton(
                                        onClick = { showTrackMenu = true },
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ClosedCaption,
                                            contentDescription = stringResource(R.string.drop_player_subtitles_title),
                                            tint =
                                                if (activeSubtitleLabel != null) colors.videoProgress
                                                else Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showTrackMenu,
                                        onDismissRequest = { showTrackMenu = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.drop_player_subtitles_off)) },
                                            onClick = {
                                                exoPlayer.trackSelectionParameters =
                                                    exoPlayer.trackSelectionParameters
                                                        .buildUpon()
                                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                                        .build()
                                                activeSubtitleLabel = null
                                                showTrackMenu = false
                                            },
                                        )
                                        subtitleOptions.forEach { option ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (option.selected) "✓ ${option.label}"
                                                        else option.label
                                                    )
                                                },
                                                onClick = {
                                                    val group =
                                                        exoPlayer.currentTracks.groups.getOrNull(
                                                            option.groupIndex
                                                        )
                                                    if (group != null) {
                                                        exoPlayer.trackSelectionParameters =
                                                            exoPlayer.trackSelectionParameters
                                                                .buildUpon()
                                                                .setTrackTypeDisabled(
                                                                    C.TRACK_TYPE_TEXT,
                                                                    false,
                                                                )
                                                                .setOverrideForType(
                                                                    TrackSelectionOverride(
                                                                        group.mediaTrackGroup,
                                                                        option.trackIndex,
                                                                    )
                                                                )
                                                                .build()
                                                    }
                                                    showTrackMenu = false
                                                },
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Text(stringResource(R.string.drop_player_load_external_subs))
                                            },
                                            onClick = {
                                                showTrackMenu = false
                                                subtitlePickerLauncher.launch(arrayOf("*/*"))
                                            },
                                        )
                                    }
                                }

                                // Picture in Picture
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                    IconButton(
                                        onClick = {
                                            runCatching {
                                                val params =
                                                    PictureInPictureParams.Builder()
                                                        .setAspectRatio(Rational(16, 9))
                                                        .build()
                                                activity.enterPictureInPictureMode(params)
                                            }
                                        },
                                        modifier = Modifier.size(40.dp).testTag("video_pip_btn"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PictureInPictureAlt,
                                            contentDescription = stringResource(R.string.drop_player_pip),
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                // Fullscreen Toggle
                                IconButton(
                                    onClick = { isFullscreen = !isFullscreen },
                                    modifier = Modifier.size(40.dp).testTag("video_fullscreen_btn"),
                                ) {
                                    Icon(
                                        imageVector =
                                            if (isFullscreen) Icons.Outlined.FullscreenExit
                                            else Icons.Outlined.Fullscreen,
                                        contentDescription = stringResource(R.string.drop_player_fullscreen),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!effectiveFullscreen) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(DropDimens.Space16),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space12),
            ) {
                errorMessage?.let { err ->
                    item {
                        Card(
                            shape = RoundedCornerShape(DropDimens.RadiusCard),
                            colors = CardDefaults.cardColors(containerColor = colors.errorContainer),
                            border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(DropDimens.Space16),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = colors.error,
                                    )
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.error,
                                    )
                                }
                                Button(
                                    onClick = {
                                        FileUtil.openFile(currentPath) {
                                            ToastUtil.makeToast(R.string.file_unavailable)
                                        }
                                    },
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = colors.error,
                                            contentColor = Color.White,
                                        ),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.OpenInNew,
                                        null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.drop_action_open_ext))
                                }
                            }
                        }
                    }
                }

                // Active Subtitles, Audio Tracks & Share Card
                item {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation =
                            CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevationSubtle),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(DropDimens.Space16),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Subtitles,
                                        contentDescription = null,
                                        tint = colors.accentLimeDeep,
                                    )
                                    Text(
                                        text = stringResource(R.string.drop_player_active_subtitles),
                                        style =
                                            MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                        color = colors.text,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(DropDimens.RadiusBadge),
                                    color =
                                        if (activeSubtitleLabel != null) colors.primarySoft
                                        else colors.surface2,
                                ) {
                                    Text(
                                        text =
                                            activeSubtitleLabel
                                                ?: stringResource(R.string.drop_player_subtitles_off),
                                        style = MaterialTheme.typography.labelSmall,
                                        color =
                                            if (activeSubtitleLabel != null) colors.onPrimarySoft
                                            else colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            if (audioTrackOptions.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Audiotrack,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text =
                                            "${stringResource(R.string.drop_player_audio_tracks)}: " +
                                                audioTrackOptions.joinToString(", ") { it.label },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { subtitlePickerLauncher.launch(arrayOf("*/*")) },
                                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                                    modifier =
                                        Modifier.weight(1f).height(DropDimens.ActionButtonHeight),
                                ) {
                                    Text(
                                        text = stringResource(R.string.drop_player_load_external_subs),
                                        color = colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        FileUtil.createIntentForSharingFile(currentPath)?.let {
                                            context.startActivity(
                                                Intent.createChooser(
                                                    it,
                                                    context.getString(R.string.share),
                                                )
                                            )
                                        } ?: ToastUtil.makeToast(R.string.file_unavailable)
                                    },
                                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                                    modifier = Modifier.height(DropDimens.ActionButtonHeight),
                                ) {
                                    Icon(
                                        Icons.Outlined.Share,
                                        stringResource(R.string.share),
                                        tint = colors.text,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Video Playlist / Up Next
                val otherVideos = videoPlaylist.filter { it.path != currentPath }
                if (otherVideos.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.drop_player_up_next),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    itemsIndexed(videoPlaylist, key = { _, t -> t.path }) { _, track ->
                        val isCurrent = track.path == currentPath
                        Card(
                            shape = RoundedCornerShape(DropDimens.RadiusCategory),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor =
                                        if (isCurrent) colors.primarySoft else colors.surface
                                ),
                            border =
                                BorderStroke(
                                    DropDimens.CardBorderWidth,
                                    if (isCurrent) colors.limeStroke else colors.border,
                                ),
                            modifier =
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(DropDimens.RadiusCategory))
                                    .clickable {
                                        if (!isCurrent) {
                                            switchToVideoTrack(track)
                                        }
                                    },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(42.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isCurrent) colors.circleActionBg else colors.primarySoft
                                            )
                                            .then(
                                                if (isCurrent) {
                                                    Modifier.border(
                                                        1.dp,
                                                        colors.circleActionBorder,
                                                        CircleShape,
                                                    )
                                                } else Modifier
                                            ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector =
                                            if (isCurrent) Icons.Filled.Pause
                                            else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint =
                                            if (isCurrent) colors.circleActionContent
                                            else colors.onPrimarySoft,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style =
                                            MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                        color = colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val subMeta =
                                        listOf(
                                                PlaybackRepository.extractExtension(track.path)
                                                    .uppercase(),
                                                track.sizeBytes.toFileSizeText(),
                                            )
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • ")
                                    Text(
                                        text = subMeta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
