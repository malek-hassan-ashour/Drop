package com.junkfood.seal.ui.page.player

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.StopCircle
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.junkfood.seal.R
import com.junkfood.seal.player.AudioPlayerController
import com.junkfood.seal.player.PlaybackRepository
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.toFileSizeText
import org.koin.compose.koinInject

@Composable
fun AudioPlayerPage(
    initialPath: String? = null,
    initialTitle: String? = null,
    onNavigateBack: () -> Unit,
    audioController: AudioPlayerController = koinInject(),
) {
    val colors = DropTheme.colors
    val context = LocalContext.current
    val playerState by audioController.state.collectAsStateWithLifecycle()
    val history by DatabaseUtil.getDownloadHistoryFlow().collectAsStateWithLifecycle(emptyList())
    var showSpeedMenu by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(initialPath) {
        audioController.ensureConnected()
        if (!initialPath.isNullOrBlank()) {
            val existingIndex = playerState.queue.indexOfFirst { it.path == initialPath }
            if (existingIndex >= 0) {
                audioController.skipToIndex(existingIndex)
            } else {
                val built =
                    PlaybackRepository.buildPlaylistAround(
                        currentPath = initialPath,
                        currentTitle = initialTitle.orEmpty(),
                        history = history,
                        audioOnly = true,
                    )
                audioController.playQueue(built.tracks, built.currentIndex)
            }
        }
    }

    val currentTrack = playerState.currentTrack
    val embeddedArtworkBitmap =
        remember(playerState.embeddedArtworkBytes) {
            playerState.embeddedArtworkBytes?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
                    .getOrNull()
            }
        }

    val infiniteTransition = rememberInfiniteTransition(label = "audio_eq")
    val eqPulse by
        infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "eq_pulse",
        )

    Column(
        modifier =
            Modifier.fillMaxSize()
                .background(colors.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            // Top bar
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = DropDimens.Space16, vertical = DropDimens.Space12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.size(DropDimens.TouchTarget).testTag("audio_player_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = colors.text,
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.drop_audio_now_playing),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.drop_audio_queue_count,
                                playerState.queue.size,
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }

                IconButton(
                    onClick = {
                        currentTrack?.let {
                            FileUtil.createIntentForSharingFile(it.path)?.let { shareIntent ->
                                context.startActivity(
                                    Intent.createChooser(shareIntent, context.getString(R.string.share))
                                )
                            } ?: ToastUtil.makeToast(R.string.file_unavailable)
                        }
                    },
                    enabled = currentTrack != null,
                    modifier = Modifier.size(DropDimens.TouchTarget).testTag("audio_share_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.share),
                        tint = if (currentTrack != null) colors.text else colors.textSecondary,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = DropDimens.Space16, vertical = DropDimens.Space8),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space16),
            ) {
                // Dedicated DROP Audio Hero Card
                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space20),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            // Artwork (Embedded ID3 -> URL thumbnail -> DROP Live Equalizer)
                            Box(
                                modifier =
                                    Modifier.size(188.dp)
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = RoundedCornerShape(32.dp),
                                            ambientColor = colors.limeStroke,
                                            spotColor = colors.limeStroke,
                                        )
                                        .clip(RoundedCornerShape(32.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(colors.primarySoft, colors.surface2)
                                            )
                                        )
                                        .border(1.dp, colors.limeStroke.copy(alpha = 0.45f), RoundedCornerShape(32.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    embeddedArtworkBitmap != null -> {
                                        Image(
                                            bitmap = embeddedArtworkBitmap,
                                            contentDescription = currentTrack?.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    !currentTrack?.artworkUrl.isNullOrBlank() -> {
                                        AsyncImageImpl(
                                            model = currentTrack?.artworkUrl,
                                            contentDescription = currentTrack?.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    else -> {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            verticalAlignment = Alignment.Bottom,
                                            modifier = Modifier.height(64.dp),
                                        ) {
                                            val bars = listOf(0.45f, 0.9f, 0.65f, 1.0f, 0.55f)
                                            bars.forEachIndexed { idx, base ->
                                                val hFactor =
                                                    if (playerState.isPlaying) {
                                                        if (idx % 2 == 0) base * eqPulse
                                                        else base * (1.25f - eqPulse * 0.4f)
                                                    } else base * 0.4f
                                                Box(
                                                    modifier =
                                                        Modifier.width(12.dp)
                                                            .height((64f * hFactor.coerceIn(0.2f, 1f)).dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(colors.primary)
                                                            .border(
                                                                0.6.dp,
                                                                colors.limeStroke,
                                                                RoundedCornerShape(6.dp),
                                                            )
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = currentTrack?.title ?: stringResource(R.string.drop_audio_no_track),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.text,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )

                                val artistOrAlbum =
                                    listOfNotNull(
                                            currentTrack?.artist?.takeIf { it.isNotBlank() }
                                                ?: playerState.currentMetadata?.artist,
                                            playerState.currentMetadata?.album,
                                        )
                                        .distinct()
                                        .joinToString(" • ")

                                val fileBadge =
                                    currentTrack?.let { trk ->
                                        listOfNotNull(
                                                PlaybackRepository.extractExtension(trk.path)
                                                    .takeIf { it.isNotBlank() }
                                                    ?.uppercase(),
                                                trk.sizeBytes.takeIf { it > 0L }?.toFileSizeText(),
                                            )
                                            .joinToString(" • ")
                                    }.orEmpty()

                                Text(
                                    text =
                                        listOf(artistOrAlbum, fileBadge)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • ")
                                            .ifBlank { stringResource(R.string.drop_app_full_name) },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            playerState.errorMessage?.let { err ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.errorContainer,
                                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.WarningAmber,
                                            null,
                                            tint = colors.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.error,
                                            modifier = Modifier.weight(1f),
                                        )
                                        currentTrack?.let { trk ->
                                            Button(
                                                onClick = {
                                                    FileUtil.openFile(trk.path) {
                                                        ToastUtil.makeToast(R.string.file_unavailable)
                                                    }
                                                },
                                                colors =
                                                    ButtonDefaults.buttonColors(
                                                        containerColor = colors.error,
                                                        contentColor = Color.White,
                                                    ),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Outlined.OpenInNew,
                                                    null,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Precision Scrubber
                            Column(modifier = Modifier.fillMaxWidth()) {
                                val displayedPos =
                                    if (isScrubbing) scrubPositionMs else playerState.positionMs
                                val maxDur = playerState.durationMs.coerceAtLeast(1L).toFloat()
                                Slider(
                                    value = displayedPos.coerceIn(0L, playerState.durationMs.coerceAtLeast(1L)).toFloat(),
                                    onValueChange = {
                                        isScrubbing = true
                                        scrubPositionMs = it.toLong()
                                    },
                                    onValueChangeFinished = {
                                        audioController.seekTo(scrubPositionMs)
                                        isScrubbing = false
                                    },
                                    valueRange = 0f..maxDur,
                                    colors =
                                        SliderDefaults.colors(
                                            thumbColor = colors.accentLimeDeep,
                                            activeTrackColor = colors.primary,
                                            inactiveTrackColor = colors.track,
                                        ),
                                    modifier = Modifier.fillMaxWidth().testTag("audio_scrubber"),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = PlaybackRepository.formatDurationMs(displayedPos),
                                        style =
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                        color = colors.textSecondary,
                                    )
                                    Text(
                                        text = PlaybackRepository.formatDurationMs(playerState.durationMs),
                                        style =
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                        color = colors.textSecondary,
                                    )
                                }
                            }

                            // Primary Transport Row (Shuffle | Prev | Giant Lime Play/Pause | Next | Repeat)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { audioController.toggleShuffle() },
                                    modifier = Modifier.size(DropDimens.TouchTarget).testTag("audio_shuffle_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Shuffle,
                                        contentDescription = stringResource(R.string.drop_audio_shuffle),
                                        tint =
                                            if (playerState.shuffleEnabled) colors.accentLimeDeep
                                            else colors.textSecondary,
                                    )
                                }
                                IconButton(
                                    onClick = { audioController.previous() },
                                    modifier = Modifier.size(DropDimens.TouchTarget).testTag("audio_prev_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipPrevious,
                                        contentDescription = stringResource(R.string.drop_prev),
                                        tint = colors.text,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                                Box(
                                    modifier =
                                        Modifier.size(68.dp)
                                            .shadow(
                                                elevation = 6.dp,
                                                shape = CircleShape,
                                                ambientColor = colors.ctaShadow,
                                                spotColor = colors.ctaShadow,
                                            )
                                            .clip(CircleShape)
                                            .background(colors.circleActionBg)
                                            .border(1.25.dp, colors.circleActionBorder, CircleShape)
                                            .clickable { audioController.togglePlayPause() }
                                            .testTag("audio_play_pause_btn"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector =
                                            if (playerState.isPlaying) Icons.Filled.Pause
                                            else Icons.Filled.PlayArrow,
                                        contentDescription =
                                            if (playerState.isPlaying) stringResource(R.string.drop_pause)
                                            else stringResource(R.string.drop_action_play),
                                        tint = colors.circleActionContent,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { audioController.next() },
                                    modifier = Modifier.size(DropDimens.TouchTarget).testTag("audio_next_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipNext,
                                        contentDescription = stringResource(R.string.drop_next),
                                        tint = colors.text,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { audioController.cycleRepeatMode() },
                                    modifier = Modifier.size(DropDimens.TouchTarget).testTag("audio_repeat_btn"),
                                ) {
                                    Icon(
                                        imageVector =
                                            if (playerState.repeatMode == Player.REPEAT_MODE_ONE)
                                                Icons.Outlined.RepeatOne
                                            else Icons.Outlined.Repeat,
                                        contentDescription =
                                            when (playerState.repeatMode) {
                                                Player.REPEAT_MODE_ONE ->
                                                    stringResource(R.string.drop_audio_repeat_one)
                                                Player.REPEAT_MODE_ALL ->
                                                    stringResource(R.string.drop_audio_repeat_all)
                                                else -> stringResource(R.string.drop_audio_repeat_off)
                                            },
                                        tint =
                                            if (playerState.repeatMode != Player.REPEAT_MODE_OFF)
                                                colors.accentLimeDeep
                                            else colors.textSecondary,
                                    )
                                }
                            }

                            // Secondary audio controls: -10s, Speed, +10s, Stop Service
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = { audioController.seekBy(-10_000L) },
                                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                                    modifier = Modifier.weight(1f).height(44.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Replay10,
                                        "-10s",
                                        tint = colors.text,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedButton(
                                        onClick = { showSpeedMenu = true },
                                        shape = RoundedCornerShape(DropDimens.RadiusButton),
                                        modifier = Modifier.fillMaxWidth().height(44.dp),
                                    ) {
                                        Text(
                                            text = "${playerState.playbackSpeed}x",
                                            color = colors.text,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showSpeedMenu,
                                        onDismissRequest = { showSpeedMenu = false },
                                    ) {
                                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (playerState.playbackSpeed == speed) "✓ ${speed}x"
                                                        else "${speed}x"
                                                    )
                                                },
                                                onClick = {
                                                    audioController.setPlaybackSpeed(speed)
                                                    showSpeedMenu = false
                                                },
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { audioController.seekBy(10_000L) },
                                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                                    modifier = Modifier.weight(1f).height(44.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Forward10,
                                        "+10s",
                                        tint = colors.text,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                OutlinedButton(
                                    onClick = { audioController.stopService() },
                                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                                    modifier = Modifier.height(44.dp).testTag("audio_stop_service_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.StopCircle,
                                        contentDescription = stringResource(R.string.drop_audio_stop_service),
                                        tint = colors.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Queue Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.QueueMusic,
                            contentDescription = null,
                            tint = colors.accentLimeDeep,
                        )
                        Text(
                            text = stringResource(R.string.drop_player_queue_tab),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                        )
                    }
                }

                // Queue Items
                itemsIndexed(playerState.queue, key = { index, item -> "${index}_${item.path}" }) { index, track ->
                    val isCurrent = index == playerState.currentIndex
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCategory),
                        colors =
                            CardDefaults.cardColors(
                                containerColor = if (isCurrent) colors.primarySoft else colors.surface
                            ),
                        border =
                            BorderStroke(
                                DropDimens.CardBorderWidth,
                                if (isCurrent) colors.limeStroke else colors.border,
                            ),
                        modifier =
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(DropDimens.RadiusCategory))
                                .clickable { audioController.skipToIndex(index) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier.size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isCurrent) colors.circleActionBg else colors.surface2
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
                                        if (isCurrent) Icons.Outlined.GraphicEq
                                        else Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    tint = if (isCurrent) colors.circleActionContent else colors.text,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style =
                                        MaterialTheme.typography.titleSmall.copy(
                                            fontWeight =
                                                if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                        ),
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val trackMeta =
                                    listOfNotNull(
                                            PlaybackRepository.extractExtension(track.path)
                                                .takeIf { it.isNotBlank() }
                                                ?.uppercase(),
                                            track.sizeBytes.takeIf { it > 0L }?.toFileSizeText(),
                                            track.durationMs
                                                .takeIf { it > 0L }
                                                ?.let { PlaybackRepository.formatDurationMs(it) },
                                        )
                                        .joinToString(" • ")
                                Text(
                                    text = trackMeta.ifBlank { track.sizeBytes.toFileSizeText() },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }
                            IconButton(
                                onClick = { audioController.removeFromQueue(index) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.remove),
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
