package com.junkfood.seal.ui.page.drop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloadProgressParser
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.PAUSED_REASON_SERVICE_TIMEOUT
import com.junkfood.seal.download.PAUSED_REASON_WAITING_NETWORK
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.download.ThroughputSnapshot
import com.junkfood.seal.download.classifyDownloadError
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.ToastUtil
import org.koin.compose.koinInject

private val SIZE_TOTAL_REGEX =
    Regex("""of\s+~?\s*([0-9.]+\s*(?:KiB|MiB|GiB|KB|MB|GB|B))""", RegexOption.IGNORE_CASE)
private val SPEED_TEXT_REGEX =
    Regex("""([0-9.]+\s*(?:KiB|MiB|GiB|KB|MB|GB|B)/s)""", RegexOption.IGNORE_CASE)
private val ETA_TEXT_REGEX = Regex("""ETA\s+([0-9:]+)""", RegexOption.IGNORE_CASE)

@Composable
fun DropDownloadingDetailPage(
    taskId: String,
    onNavigateBack: () -> Unit,
    onOpenTaskLog: (Task) -> Unit,
    onOpenMedia: (String, String) -> Unit,
    downloader: DownloaderV2 = koinInject(),
) {
    val colors = DropTheme.colors
    val taskMap = downloader.getTaskStateMap()
    val throughput by downloader.throughputFlow.collectAsStateWithLifecycle()

    val entry =
        remember(taskMap.toMap(), taskId) {
            taskMap.entries.firstOrNull { it.key.id == taskId } ?: taskMap.entries.firstOrNull()
        }

    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            DropCenteredBackTopBar(
                title = stringResource(R.string.status_downloading),
                onBack = onNavigateBack,
                trailingContent = {
                    if (entry != null) {
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = stringResource(R.string.show_more_actions),
                                    tint = colors.text,
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                            ) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.Terminal, null) },
                                    text = { Text(stringResource(R.string.logs)) },
                                    onClick = {
                                        showMenu = false
                                        onOpenTaskLog(entry.key)
                                    },
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.Close, null) },
                                    text = { Text(stringResource(R.string.remove)) },
                                    onClick = {
                                        showMenu = false
                                        downloader.remove(entry.key)
                                        onNavigateBack()
                                    },
                                )
                            }
                        }
                    }
                },
            )

            if (entry == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.drop_no_active_downloads),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                    )
                }
                return@Column
            }

            val task = entry.key
            val state = entry.value
            val dl = state.downloadState
            val isRunning = dl is Running || dl is FetchingInfo || dl is Task.DownloadState.Idle
            val progressFraction =
                when (dl) {
                    is Running -> dl.progress.coerceIn(0f, 1f)
                    is Canceled -> (dl.progress ?: 0f).coerceIn(0f, 1f)
                    is Completed -> 1f
                    else -> 0f
                }
            val percentInt = (progressFraction * 100f).toInt().coerceIn(0, 100)
            val animatedProgress by
                animateFloatAsState(
                    targetValue = progressFraction,
                    animationSpec = tween(durationMillis = 280),
                    label = "detail_progress",
                )

            val rawLine = (dl as? Running)?.progressText.orEmpty()
            val totalSizeStr = SIZE_TOTAL_REGEX.find(rawLine)?.groupValues?.getOrNull(1)
            val parsedSpeed =
                SPEED_TEXT_REGEX.find(rawLine)?.groupValues?.getOrNull(1)
                    ?: throughput.speedText.takeIf { it.isNotBlank() && isRunning }
                    ?: "0 KB/s"
            val parsedEta =
                ETA_TEXT_REGEX.find(rawLine)?.groupValues?.getOrNull(1)
                    ?: throughput.etaText.takeIf { it.isNotBlank() && isRunning }
                    ?: "--:--"

            val title = state.viewState.title.ifBlank { task.url }
            val qualityMeta =
                listOfNotNull(
                        state.viewState.videoFormats?.firstOrNull()?.resolution?.takeIf {
                            it.isNotBlank() && it != "null"
                        },
                        state.viewState.videoFormats?.firstOrNull()?.ext?.uppercase()
                            ?: state.viewState.extractorKey.takeIf { it.isNotBlank() },
                    )
                    .joinToString(" • ")
                    .ifBlank { if (task.preferences.extractAudio) "AUDIO" else "VIDEO" }

            LazyColumn(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding =
                    PaddingValues(
                        start = DropDimens.Space16,
                        end = DropDimens.Space16,
                        top = 6.dp,
                        bottom = DropDimens.Space24,
                    ),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space20),
            ) {
                // Hero 16:9 Rounded Thumbnail Card
                item {
                    DropStaggeredReveal(index = 0) {
                    val thumbInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        shadowElevation = 6.dp,
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier =
                            Modifier.fillMaxWidth()
                                .aspectRatio(16f / 9.2f)
                                .dropPressScale(thumbInteraction, pressedScale = 0.98f)
                                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                                .clickable(
                                    interactionSource = thumbInteraction,
                                    indication = LocalIndication.current,
                                ) {
                                    if (dl is Completed && !dl.filePath.isNullOrBlank()) {
                                        onOpenMedia(dl.filePath, title)
                                    } else {
                                        onOpenTaskLog(task)
                                    }
                                },
                    ) {
                        Box(
                            modifier =
                                Modifier.fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(colors.primarySoft, colors.surface2)
                                        )
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!state.viewState.thumbnailUrl.isNullOrBlank()) {
                                AsyncImageImpl(
                                    model = state.viewState.thumbnailUrl,
                                    contentDescription = title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier =
                                    Modifier.size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.56f))
                                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.drop_action_play),
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }
                    }
                }

                // Title & Format Subtitle
                item {
                    DropStaggeredReveal(index = 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = title,
                            style =
                                MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            color = colors.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = qualityMeta,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    }
                }

                // Circular Progress Ring + Side Telemetry + Linear Bar inside a cohesive Dashboard Card
                item {
                    DropStaggeredReveal(index = 2) {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation =
                            CardDefaults.cardElevation(defaultElevation = 6.dp),
                        border =
                            BorderStroke(
                                DropDimens.CardBorderWidth,
                                if (dl is Error) colors.error.copy(alpha = 0.35f) else colors.border,
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space16),
                            verticalArrangement = Arrangement.spacedBy(DropDimens.Space16),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(118.dp).testTag("download_detail_ring"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val strokePx = 11.dp.toPx()
                                        if (dl !is Error) {
                                            drawCircle(
                                                color = colors.primarySoft.copy(alpha = 0.45f),
                                                radius = (size.minDimension - strokePx) / 2f,
                                                style = Stroke(width = strokePx + 5.dp.toPx()),
                                            )
                                        }
                                        drawArc(
                                            color = colors.track,
                                            startAngle = 0f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                        )
                                        val sweep =
                                            if (dl is Running && dl.progress < 0f) 90f
                                            else 360f * animatedProgress
                                        val ringBrush =
                                            Brush.sweepGradient(
                                                colors =
                                                    if (dl is Error) listOf(colors.error, colors.error)
                                                    else
                                                        listOf(
                                                            colors.primary,
                                                            colors.limeStroke,
                                                            colors.accentLimeDeep,
                                                            colors.primary,
                                                        )
                                            )
                                        drawArc(
                                            brush = ringBrush,
                                            startAngle = -90f,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                        )
                                    }
                                    Text(
                                        text =
                                            if (dl is Running && dl.progress < 0f) "..."
                                            else "$percentInt%",
                                        style =
                                            MaterialTheme.typography.headlineSmall.copy(
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                        color = colors.text,
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    val isWaitingNetwork =
                                        state.waitingForNetwork ||
                                            (dl as? Canceled)?.pausedReason == PAUSED_REASON_WAITING_NETWORK
                                    val classifiedError =
                                        remember(dl) { (dl as? Error)?.let { classifyDownloadError(it) } }
                                    val byteSummary =
                                        remember(state.downloadedBytes, state.totalBytes) {
                                            when {
                                                state.downloadedBytes > 0L && state.totalBytes > 0L ->
                                                    "${DownloadProgressParser.formatBytesCompact(state.downloadedBytes)} / ${DownloadProgressParser.formatBytesCompact(state.totalBytes)}"
                                                state.downloadedBytes > 0L ->
                                                    DownloadProgressParser.formatBytesCompact(state.downloadedBytes)
                                                state.totalBytes > 0L ->
                                                    DownloadProgressParser.formatBytesCompact(state.totalBytes)
                                                else -> null
                                            }
                                        }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (isRunning) {
                                            DropLivePulseDot(color = colors.limeStroke, size = 6.dp)
                                        }
                                        Text(
                                            text =
                                                when (dl) {
                                                    is Running -> stringResource(R.string.drop_downloading_ellipsis)
                                                    is FetchingInfo ->
                                                        stringResource(R.string.status_fetching_video_info)
                                                    is Canceled ->
                                                        if (isWaitingNetwork) stringResource(R.string.drop_schedule_status_waiting)
                                                        else stringResource(R.string.drop_paused_section)
                                                    is Error ->
                                                        classifiedError?.let { stringResource(it.titleRes) }
                                                            ?: stringResource(R.string.status_error)
                                                    is Completed -> stringResource(R.string.status_completed)
                                                    else -> stringResource(R.string.status_enqueued)
                                                },
                                            style =
                                                MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                            color = if (dl is Error) colors.error else colors.text,
                                        )
                                    }
                                    val statusDetail =
                                        when (dl) {
                                            is Error ->
                                                classifiedError?.causeText?.takeIf { it.isNotBlank() }
                                                    ?: classifiedError?.let { stringResource(it.actionRes) }
                                                    ?: stringResource(R.string.status_error)
                                            is Completed -> stringResource(R.string.status_completed)
                                            is Canceled ->
                                                when {
                                                    isWaitingNetwork ->
                                                        stringResource(R.string.drop_waiting_for_network)
                                                    dl.pausedReason == PAUSED_REASON_SERVICE_TIMEOUT ->
                                                        stringResource(R.string.drop_service_paused_timeout)
                                                    byteSummary != null -> byteSummary
                                                    dl.resumableHint ->
                                                        stringResource(R.string.drop_paused_resumable)
                                                    else ->
                                                        stringResource(R.string.drop_paused_no_resume)
                                                }
                                            else ->
                                                byteSummary
                                                    ?: totalSizeStr
                                                    ?: rawLine.ifBlank {
                                                        stringResource(R.string.status_enqueued)
                                                    }
                                        }
                                    Text(
                                        text = statusDetail,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (dl is Error) colors.error else colors.textSecondary,
                                        maxLines = if (dl is Error) 2 else 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier =
                                            if (dl is Error) Modifier.clickable { onOpenTaskLog(task) }
                                            else Modifier,
                                    )
                                    Text(
                                        text = "$parsedSpeed • ETA: $parsedEta",
                                        style =
                                            MaterialTheme.typography.bodySmall.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (dl is Running && dl.progress < 0f) {
                                LinearProgressIndicator(
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .height(DropDimens.DownloadProgressHeight)
                                            .clip(RoundedCornerShape(3.dp)),
                                    color = colors.limeStroke,
                                    trackColor = colors.track,
                                    strokeCap = StrokeCap.Round,
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier =
                                        Modifier.fillMaxWidth()
                                            .height(DropDimens.DownloadProgressHeight)
                                            .clip(RoundedCornerShape(3.dp)),
                                    color = if (dl is Error) colors.error else colors.limeStroke,
                                    trackColor = colors.track,
                                    strokeCap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                    }
                }

                // Dual Outlined Pill Action Buttons
                item {
                    DropStaggeredReveal(index = 3) {
                    val primaryBtnInteraction = remember { MutableInteractionSource() }
                    val secondaryBtnInteraction = remember { MutableInteractionSource() }
                    val primaryBtnIcon =
                        when {
                            dl is Completed -> Icons.Filled.PlayArrow
                            isRunning -> Icons.Filled.Pause
                            else -> Icons.Outlined.Refresh
                        }
                    val primaryBtnLabel =
                        when {
                            dl is Completed -> stringResource(R.string.drop_action_play)
                            dl is Error -> stringResource(R.string.drop_retry)
                            isRunning -> stringResource(R.string.drop_pause)
                            else -> stringResource(R.string.resume)
                        }
                    val secondaryBtnLabel =
                        if (isRunning) stringResource(R.string.cancel)
                        else stringResource(R.string.remove)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(DropDimens.Space12),
                    ) {
                        OutlinedButton(
                            onClick = {
                                when {
                                    dl is Completed -> {
                                        if (!dl.filePath.isNullOrBlank()) {
                                            onOpenMedia(dl.filePath, title)
                                        } else {
                                            ToastUtil.makeToast(R.string.file_unavailable)
                                        }
                                    }
                                    isRunning -> downloader.cancel(task)
                                    else -> downloader.restart(task)
                                }
                            },
                            interactionSource = primaryBtnInteraction,
                            shape = RoundedCornerShape(DropDimens.RadiusButton),
                            border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = colors.surface,
                                    contentColor = colors.text,
                                ),
                            modifier =
                                Modifier.weight(1f)
                                    .height(DropDimens.SecondaryButtonHeight)
                                    .dropPressScale(primaryBtnInteraction, pressedScale = 0.96f)
                                    .testTag("download_detail_pause_resume_btn"),
                        ) {
                            Box(
                                modifier =
                                    Modifier.size(22.dp)
                                        .border(1.2.dp, colors.text, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = primaryBtnIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = primaryBtnLabel,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                downloader.remove(task)
                                onNavigateBack()
                            },
                            interactionSource = secondaryBtnInteraction,
                            shape = RoundedCornerShape(DropDimens.RadiusButton),
                            border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = colors.surface,
                                    contentColor = colors.text,
                                ),
                            modifier =
                                Modifier.weight(1f)
                                    .height(DropDimens.SecondaryButtonHeight)
                                    .dropPressScale(secondaryBtnInteraction, pressedScale = 0.96f)
                                    .testTag("download_detail_cancel_btn"),
                        ) {
                            Box(
                                modifier =
                                    Modifier.size(22.dp)
                                        .border(1.2.dp, colors.text, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = secondaryBtnLabel,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                    }
                }

                // High-Contrast Dark Telemetry Capsule (#151813)
                item {
                    DropStaggeredReveal(index = 4) {
                    Surface(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        color = colors.darkSurface,
                        shadowElevation = 6.dp,
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.darkSurfaceBorder),
                        modifier = Modifier.fillMaxWidth().testTag("download_detail_telemetry_box"),
                    ) {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .drawBehind {
                                        drawCircle(
                                            brush =
                                                Brush.radialGradient(
                                                    colors =
                                                        listOf(
                                                            colors.primary.copy(alpha = 0.14f),
                                                            Color.Transparent,
                                                        ),
                                                    center = Offset(size.width * 0.9f, size.height * 0.25f),
                                                    radius = size.width * 0.5f,
                                                )
                                        )
                                    }
                                    .padding(DropDimens.Space16),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BarChart,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.drop_speed_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.darkSurfaceMuted,
                                    )
                                    Text(
                                        text = parsedSpeed,
                                        style =
                                            MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                        color = colors.onDarkSurface,
                                        maxLines = 1,
                                    )
                                }
                            }

                            Box(
                                modifier =
                                    Modifier.width(1.dp)
                                        .height(36.dp)
                                        .background(colors.darkSurfaceBorder)
                            )

                            Spacer(Modifier.width(16.dp))

                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(30.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = colors.onPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.drop_time_left_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.darkSurfaceMuted,
                                    )
                                    Text(
                                        text = parsedEta,
                                        style =
                                            MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                        color = colors.onDarkSurface,
                                        maxLines = 1,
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
}
