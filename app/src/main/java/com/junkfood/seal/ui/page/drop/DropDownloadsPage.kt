package com.junkfood.seal.ui.page.drop

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloadProgressParser
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.DropErrorInfo
import com.junkfood.seal.download.PAUSED_REASON_SERVICE_TIMEOUT
import com.junkfood.seal.download.PAUSED_REASON_WAITING_NETWORK
import com.junkfood.seal.download.ScheduledDownload
import com.junkfood.seal.download.ScheduledDownloadManager
import com.junkfood.seal.download.ScheduledDownloadStatus
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.download.classifyDownloadError
import com.junkfood.seal.player.MediaKind
import com.junkfood.seal.player.PlaybackRepository
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.FileUtil.getFileSize
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.toFileSizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private enum class MyDownloadsFilter {
    ALL,
    VIDEOS,
    AUDIO,
    COMPLETED,
}

@Composable
fun DropDownloadsPage(
    onOpenTaskLog: (Task) -> Unit,
    onOpenTaskDetail: (String) -> Unit = {},
    onOpenMedia: (String, String) -> Unit,
    downloader: DownloaderV2 = koinInject(),
) {
    val colors = DropTheme.colors
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val taskMap = downloader.getTaskStateMap()
    val history by DatabaseUtil.getDownloadHistoryFlow().collectAsStateWithLifecycle(emptyList())

    var filter by rememberSaveable { mutableStateOf(MyDownloadsFilter.ALL) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showHeaderMenu by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var editingScheduledItem by remember { mutableStateOf<ScheduledDownload?>(null) }
    var inspectedScheduledError by remember { mutableStateOf<ScheduledDownload?>(null) }
    var inspectedError by remember { mutableStateOf<Pair<Task, DropErrorInfo>?>(null) }

    val scheduledDownloads by ScheduledDownloadManager.scheduledFlow.collectAsStateWithLifecycle()
    val visibleScheduled =
        remember(scheduledDownloads, searchQuery, filter) {
            scheduledDownloads.filter { item ->
                val matchesSearch =
                    searchQuery.isBlank() ||
                        item.title.contains(searchQuery, ignoreCase = true) ||
                        item.url.contains(searchQuery, ignoreCase = true)
                val matchesFilter =
                    when (filter) {
                        MyDownloadsFilter.ALL -> true
                        MyDownloadsFilter.VIDEOS -> !item.extractAudio
                        MyDownloadsFilter.AUDIO -> item.extractAudio
                        MyDownloadsFilter.COMPLETED ->
                            item.status == ScheduledDownloadStatus.COMPLETED
                    }
                matchesSearch && matchesFilter
            }
        }

    val activeAndQueueTasks =
        taskMap.entries
            .filter {
                it.value.downloadState !is Completed
            }
            .filter { (task, state) ->
                val matchesSearch =
                    searchQuery.isBlank() ||
                        state.viewState.title.contains(searchQuery, ignoreCase = true) ||
                        task.url.contains(searchQuery, ignoreCase = true)
                val isAudioTask = task.preferences.extractAudio
                val matchesFilter =
                    when (filter) {
                        MyDownloadsFilter.ALL -> true
                        MyDownloadsFilter.VIDEOS -> !isAudioTask
                        MyDownloadsFilter.AUDIO -> isAudioTask
                        MyDownloadsFilter.COMPLETED -> false
                    }
                matchesSearch && matchesFilter
            }
            .sortedBy { it.value.downloadState }

    val completedTaskEntries =
        taskMap.entries
            .filter { it.value.downloadState is Completed }
            .filter { (task, state) ->
                val filePath = (state.downloadState as Completed).filePath.orEmpty()
                val kind = PlaybackRepository.classifyFileExtension(filePath)
                val matchesSearch =
                    searchQuery.isBlank() ||
                        state.viewState.title.contains(searchQuery, ignoreCase = true) ||
                        task.url.contains(searchQuery, ignoreCase = true)
                val matchesFilter =
                    when (filter) {
                        MyDownloadsFilter.ALL,
                        MyDownloadsFilter.COMPLETED -> true
                        MyDownloadsFilter.VIDEOS -> kind == MediaKind.VIDEO
                        MyDownloadsFilter.AUDIO -> kind == MediaKind.AUDIO
                    }
                matchesSearch && matchesFilter
            }

    val completedPaths =
        completedTaskEntries.mapNotNull { (it.value.downloadState as? Completed)?.filePath }.toSet()

    val completedHistoryItems =
        remember(history, searchQuery, filter, completedPaths) {
            history
                .asReversed()
                .filter { info ->
                    info.videoPath !in completedPaths
                }
                .filter { info ->
                    val matchesSearch =
                        searchQuery.isBlank() ||
                            info.videoTitle.contains(searchQuery, ignoreCase = true) ||
                            info.videoAuthor.contains(searchQuery, ignoreCase = true)
                    val kind = PlaybackRepository.classifyFileExtension(info.videoPath)
                    val matchesFilter =
                        when (filter) {
                            MyDownloadsFilter.ALL,
                            MyDownloadsFilter.COMPLETED -> true
                            MyDownloadsFilter.VIDEOS -> kind == MediaKind.VIDEO
                            MyDownloadsFilter.AUDIO -> kind == MediaKind.AUDIO
                        }
                    matchesSearch && matchesFilter
                }
        }

    val isCompletelyEmpty =
        visibleScheduled.isEmpty() &&
            activeAndQueueTasks.isEmpty() &&
            completedTaskEntries.isEmpty() &&
            completedHistoryItems.isEmpty()

    Box(modifier = Modifier.fillMaxSize().background(colors.bg), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            DropTopHeader(
                title = stringResource(R.string.drop_my_downloads),
                trailingContent = {
                    IconButton(
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        },
                        modifier = Modifier.size(44.dp).testTag("downloads_search_toggle"),
                    ) {
                        Icon(
                            imageVector = if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.search),
                            tint = colors.text,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showHeaderMenu = true },
                            modifier = Modifier.size(44.dp).testTag("downloads_header_menu_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = stringResource(R.string.show_more_actions),
                                tint = colors.text,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = { showHeaderMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.drop_pause_all)) },
                                onClick = {
                                    showHeaderMenu = false
                                    downloader.pauseAll()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.drop_resume_all)) },
                                onClick = {
                                    showHeaderMenu = false
                                    downloader.resumeAll()
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Outlined.Schedule, null) },
                                text = { Text(stringResource(R.string.drop_schedule_title)) },
                                onClick = {
                                    showHeaderMenu = false
                                    showScheduleDialog = true
                                },
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Outlined.DeleteSweep, null) },
                                text = { Text(stringResource(R.string.drop_clear_finished)) },
                                onClick = {
                                    showHeaderMenu = false
                                    downloader.clearCompletedAndFailed()
                                },
                            )
                        }
                    }
                },
            )

            AnimatedVisibility(visible = showSearch) {
                var isSearchFocused by remember { mutableStateOf(false) }
                val searchBorder by
                    animateColorAsState(
                        targetValue = if (isSearchFocused) colors.limeStroke else colors.border,
                        animationSpec = tween(180),
                        label = "downloads_search_border",
                    )
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(horizontal = DropDimens.Space16, vertical = 4.dp)
                            .height(DropDimens.SearchBarHeight)
                            .clip(RoundedCornerShape(DropDimens.RadiusInput))
                            .background(colors.surface)
                            .border(
                                width = if (isSearchFocused) 1.5.dp else 1.dp,
                                color = searchBorder,
                                shape = RoundedCornerShape(DropDimens.RadiusInput),
                            )
                            .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = if (isSearchFocused) colors.accentLimeDeep else colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.drop_search_downloads),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle =
                                TextStyle(
                                    color = colors.text,
                                    fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                                    fontFamily = MaterialTheme.typography.bodyMedium.fontFamily,
                                ),
                            cursorBrush = SolidColor(colors.accentLimeDeep),
                            modifier =
                                Modifier.fillMaxWidth()
                                    .onFocusChanged { isSearchFocused = it.isFocused }
                                    .testTag("downloads_search_input"),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Close, stringResource(R.string.clear), tint = colors.textSecondary)
                        }
                    }
                }
            }

            // 4 Filter Pills (All | Videos | Audio | Completed) matching Screen 4
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = DropDimens.Space16, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DownloadsFilterPill(
                    label = stringResource(R.string.drop_filter_all),
                    selected = filter == MyDownloadsFilter.ALL,
                    onClick = { filter = MyDownloadsFilter.ALL },
                    modifier = Modifier.testTag("downloads_filter_all"),
                )
                DownloadsFilterPill(
                    label = stringResource(R.string.drop_cat_videos),
                    selected = filter == MyDownloadsFilter.VIDEOS,
                    onClick = { filter = MyDownloadsFilter.VIDEOS },
                    modifier = Modifier.testTag("downloads_filter_videos"),
                )
                DownloadsFilterPill(
                    label = stringResource(R.string.drop_cat_audio),
                    selected = filter == MyDownloadsFilter.AUDIO,
                    onClick = { filter = MyDownloadsFilter.AUDIO },
                    modifier = Modifier.testTag("downloads_filter_audio"),
                )
                DownloadsFilterPill(
                    label = stringResource(R.string.drop_filter_completed),
                    selected = filter == MyDownloadsFilter.COMPLETED,
                    onClick = { filter = MyDownloadsFilter.COMPLETED },
                    modifier = Modifier.testTag("downloads_filter_completed"),
                )
            }

            AnimatedContent(
                targetState = filter to isCompletelyEmpty,
                transitionSpec = {
                    (fadeIn(tween(190)) togetherWith fadeOut(tween(140))) using SizeTransform(clip = false)
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "downloads_filter_transition",
            ) { (_, emptyState) ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = DropDimens.Space16,
                        end = DropDimens.Space16,
                        top = 10.dp,
                        bottom = dropNavBarBottomPadding(),
                    ),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space12),
            ) {
                if (visibleScheduled.isNotEmpty()) {
                    item(key = "scheduled_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.drop_schedule_section),
                                style =
                                    MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                color = colors.text,
                            )
                            TextButton(
                                onClick = { showScheduleDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("downloads_add_scheduled_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = colors.accentLimeDeep,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.drop_schedule_add_new),
                                    style =
                                        MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                    color = colors.accentLimeDeep,
                                )
                            }
                        }
                    }
                    items(visibleScheduled, key = { "sched_${it.id}" }) { scheduled ->
                        ScheduledDownloadCard(
                            item = scheduled,
                            onRunNow = { ScheduledDownloadManager.runNow(scheduled.id) },
                            onEdit = { editingScheduledItem = scheduled },
                            onCancel = { ScheduledDownloadManager.cancel(scheduled.id) },
                            onRemove = { ScheduledDownloadManager.remove(scheduled.id) },
                            onPlay = {
                                val path = scheduled.outputFilePath.orEmpty()
                                if (path.isNotBlank()) {
                                    onOpenMedia(path, scheduled.title.ifBlank { scheduled.url })
                                } else {
                                    ToastUtil.makeToast(R.string.file_unavailable)
                                }
                            },
                            onInspectError = { inspectedScheduledError = scheduled },
                        )
                    }
                }

                // Active / Paused / Failed Tasks
                items(activeAndQueueTasks, key = { "task_${it.key.id}" }) { (task, state) ->
                    val dl = state.downloadState
                    val errInfo =
                        remember(dl) {
                            (dl as? Error)?.let { classifyDownloadError(it) }
                        }
                    LemonActiveTaskCard(
                        task = task,
                        state = state,
                        errorInfo = errInfo,
                        onCardClick = { onOpenTaskDetail(task.id) },
                        onTogglePauseResume = {
                            if (dl is Running || dl is FetchingInfo || dl is Idle || dl is ReadyWithInfo) {
                                downloader.cancel(task)
                            } else {
                                downloader.restart(task)
                            }
                        },
                        onInspectLog = { onOpenTaskLog(task) },
                        onInspectError = {
                            if (errInfo != null) inspectedError = task to errInfo
                        },
                        onRemove = { downloader.remove(task) },
                    )
                }

                // Freshly completed session tasks
                items(completedTaskEntries, key = { "done_task_${it.key.id}" }) { (task, state) ->
                    val filePath = (state.downloadState as Completed).filePath.orEmpty()
                    val sizeText = filePath.getFileSize().let { if (it > 0) it.toFileSizeText() else "" }
                    val extText = PlaybackRepository.extractExtension(filePath).uppercase()
                    val meta = listOf(sizeText, extText).filter { it.isNotBlank() }.joinToString(" • ")

                    LemonCompletedDownloadCard(
                        title = state.viewState.title.ifBlank { task.url },
                        subtitle = meta.ifBlank { stringResource(R.string.status_completed) },
                        thumbnailUrl = state.viewState.thumbnailUrl,
                        onPlay = {
                            if (filePath.isNotBlank()) {
                                onOpenMedia(filePath, state.viewState.title)
                            } else {
                                ToastUtil.makeToast(R.string.file_unavailable)
                            }
                        },
                        onShare = {
                            FileUtil.createIntentForSharingFile(filePath)?.let {
                                context.startActivity(
                                    Intent.createChooser(it, context.getString(R.string.share))
                                )
                            } ?: ToastUtil.makeToast(R.string.file_unavailable)
                        },
                        onDelete = { downloader.remove(task) },
                    )
                }

                // Completed Downloads from Database History
                items(completedHistoryItems, key = { "hist_${it.id}" }) { info ->
                    val sizeText = info.videoPath.getFileSize().let { if (it > 0) it.toFileSizeText() else "" }
                    val extText = PlaybackRepository.extractExtension(info.videoPath).uppercase()
                    val sampleAuthor = stringResource(R.string.video_creator_sample_text)
                    val cleanAuthor =
                        info.videoAuthor
                            .takeIf { it.isNotBlank() && it != "NA" && it != sampleAuthor }
                            .orEmpty()
                    val meta =
                        listOf(sizeText, extText, cleanAuthor)
                            .filter { it.isNotBlank() }
                            .take(2)
                            .joinToString(" • ")

                    LemonCompletedDownloadCard(
                        title = info.videoTitle,
                        subtitle = meta.ifBlank { cleanAuthor },
                        thumbnailUrl = info.thumbnailUrl,
                        onPlay = { onOpenMedia(info.videoPath, info.videoTitle) },
                        onShare = {
                            FileUtil.createIntentForSharingFile(info.videoPath)?.let {
                                context.startActivity(
                                    Intent.createChooser(it, context.getString(R.string.share))
                                )
                            } ?: ToastUtil.makeToast(R.string.file_unavailable)
                        },
                        onDelete = {
                            scope.launch(Dispatchers.IO) {
                                DatabaseUtil.deleteInfoList(listOf(info), deleteFile = true)
                            }
                        },
                    )
                }

                if (emptyState) {
                    item {
                        DropStaggeredReveal(index = 0) {
                        Card(
                            shape = RoundedCornerShape(DropDimens.RadiusCard),
                            colors = CardDefaults.cardColors(containerColor = colors.surface),
                            elevation =
                                CardDefaults.cardElevation(
                                    defaultElevation = DropDimens.CardElevation
                                ),
                            border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .drawBehind {
                                            drawCircle(
                                                brush =
                                                    Brush.radialGradient(
                                                        colors =
                                                            listOf(
                                                                colors.primarySoft.copy(alpha = 0.6f),
                                                                Color.Transparent,
                                                            ),
                                                        center = Offset(size.width * 0.5f, size.height * 0.25f),
                                                        radius = size.width * 0.6f,
                                                    )
                                            )
                                        }
                                        .padding(DropDimens.Space24),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(52.dp)
                                            .clip(CircleShape)
                                            .background(colors.primarySoft)
                                            .border(1.dp, colors.softBorderAccent, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                        tint = colors.accentLimeDeep,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.drop_no_active_downloads),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.text,
                                )
                                Text(
                                    text = stringResource(R.string.download_hint),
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

    // Human-readable Error Center Dialog
    inspectedError?.let { (task, errInfo) ->
        var showTechnical by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { inspectedError = null },
            containerColor = colors.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.ErrorOutline, null, tint = colors.error)
                    Text(
                        text = stringResource(R.string.drop_error_center_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(errInfo.titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.error,
                    )
                    if (errInfo.causeText.isNotBlank()) {
                        Text(
                            text = "${stringResource(R.string.drop_error_cause_label)}: ${errInfo.causeText}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Surface(
                        color = colors.primarySoft,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.drop_error_action_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onPrimarySoft,
                            )
                            Text(
                                text = stringResource(errInfo.actionRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.text,
                            )
                        }
                    }
                    TextButton(onClick = { showTechnical = !showTechnical }) {
                        Text(
                            stringResource(R.string.drop_error_tech_details),
                            color = colors.accentLimeDeep,
                        )
                    }
                    if (showTechnical) {
                        Surface(
                            color = colors.surface2,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .heightIn(max = 220.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp)
                            ) {
                                Text(
                                    text = errInfo.technicalDetails.take(4000),
                                    style =
                                        MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        downloader.restart(task)
                        inspectedError = null
                    },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colors.ctaContainer,
                            contentColor = colors.onCta,
                        ),
                ) {
                    Text(stringResource(R.string.drop_retry))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(errInfo.technicalDetails))
                        ToastUtil.makeToast(R.string.error_copied)
                    }
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.copy_error_report), color = colors.text)
                }
            },
        )
    }

    if (showScheduleDialog) {
        ScheduleDownloadDialog(onDismiss = { showScheduleDialog = false })
    }

    editingScheduledItem?.let { editing ->
        ScheduleDownloadDialog(
            editingItem = editing,
            onDismiss = { editingScheduledItem = null },
        )
    }

    inspectedScheduledError?.let { failedItem ->
        AlertDialog(
            onDismissRequest = { inspectedScheduledError = null },
            containerColor = colors.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.ErrorOutline, null, tint = colors.error)
                    Text(
                        text = stringResource(R.string.drop_error_center_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.text,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = failedItem.title.ifBlank { failedItem.url },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!failedItem.lastError.isNullOrBlank()) {
                        Text(
                            text = failedItem.lastError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error,
                        )
                    }
                    if (!failedItem.diagnosticDetails.isNullOrBlank()) {
                        Surface(
                            color = colors.surface2,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = failedItem.diagnosticDetails.take(1200),
                                style =
                                    MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                color = colors.textSecondary,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ScheduledDownloadManager.runNow(failedItem.id)
                        inspectedScheduledError = null
                    },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colors.ctaContainer,
                            contentColor = colors.onCta,
                        ),
                ) {
                    Text(stringResource(R.string.drop_retry))
                }
            },
            dismissButton = {
                if (!failedItem.diagnosticDetails.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(failedItem.diagnosticDetails))
                            ToastUtil.makeToast(R.string.error_copied)
                        }
                    ) {
                        Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.copy_error_report), color = colors.text)
                    }
                }
            },
        )
    }
}

@Composable
private fun ScheduledDownloadCard(
    item: ScheduledDownload,
    onRunNow: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
    onPlay: () -> Unit,
    onInspectError: () -> Unit,
) {
    val colors = DropTheme.colors
    val formatter = remember {
        java.text.DateFormat.getDateTimeInstance(
            java.text.DateFormat.MEDIUM,
            java.text.DateFormat.SHORT,
        )
    }
    val (statusLabelRes, badgeBg, badgeFg) =
        when (item.status) {
            ScheduledDownloadStatus.SCHEDULED ->
                Triple(R.string.drop_schedule_status_scheduled, colors.primarySoft, colors.onPrimarySoft)
            ScheduledDownloadStatus.WAITING_FOR_INTERNET ->
                Triple(
                    R.string.drop_schedule_status_waiting,
                    colors.warningContainer,
                    colors.warning,
                )
            ScheduledDownloadStatus.DOWNLOADING ->
                Triple(R.string.drop_schedule_status_running, colors.infoContainer, colors.info)
            ScheduledDownloadStatus.COMPLETED ->
                Triple(R.string.drop_schedule_status_completed, colors.successContainer, colors.success)
            ScheduledDownloadStatus.FAILED ->
                Triple(R.string.drop_schedule_status_failed, colors.errorContainer, colors.error)
            ScheduledDownloadStatus.CANCELED ->
                Triple(R.string.drop_schedule_status_canceled, colors.surface2, colors.textSecondary)
        }

    Card(
        shape = RoundedCornerShape(DropDimens.RadiusCard),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevationSubtle),
        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
        modifier =
            Modifier.fillMaxWidth()
                .let { base ->
                    if (item.status == ScheduledDownloadStatus.FAILED && !item.diagnosticDetails.isNullOrBlank()) {
                        base.clickable(onClick = onInspectError)
                    } else if (item.status == ScheduledDownloadStatus.COMPLETED && !item.outputFilePath.isNullOrBlank()) {
                        base.clickable(onClick = onPlay)
                    } else {
                        base
                    }
                }
                .testTag("scheduled_download_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space14),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.primarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.title.ifBlank { item.url },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatter.format(java.util.Date(item.scheduledAtMillis)),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DropStatusChip(
                            text = stringResource(statusLabelRes),
                            containerColor = badgeBg,
                            contentColor = badgeFg,
                        )
                        DropStatusChip(
                            text =
                                stringResource(
                                    if (item.extractAudio) R.string.drop_schedule_type_audio
                                    else R.string.drop_schedule_type_video
                                ),
                            containerColor = colors.surface2,
                            contentColor = colors.textSecondary,
                        )
                        if (item.retryCount > 0 && item.status != ScheduledDownloadStatus.COMPLETED) {
                            DropStatusChip(
                                text = stringResource(R.string.drop_schedule_retry_badge, item.retryCount),
                                containerColor = colors.surface2,
                                contentColor = colors.textSecondary,
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (
                        item.status == ScheduledDownloadStatus.SCHEDULED ||
                            item.status == ScheduledDownloadStatus.WAITING_FOR_INTERNET ||
                            item.status == ScheduledDownloadStatus.FAILED ||
                            item.status == ScheduledDownloadStatus.CANCELED
                    ) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(36.dp).testTag("scheduled_edit_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.drop_schedule_edit),
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onRunNow,
                            modifier = Modifier.size(36.dp).testTag("scheduled_run_now_${item.id}"),
                        ) {
                            Icon(
                                imageVector =
                                    if (item.status == ScheduledDownloadStatus.FAILED) Icons.Outlined.Refresh
                                    else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.drop_schedule_run_now),
                                tint = colors.accentLimeDeep,
                            )
                        }
                    } else if (
                        item.status == ScheduledDownloadStatus.COMPLETED &&
                            !item.outputFilePath.isNullOrBlank()
                    ) {
                        IconButton(
                            onClick = onPlay,
                            modifier = Modifier.size(36.dp).testTag("scheduled_play_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.drop_schedule_play_file),
                                tint = colors.accentLimeDeep,
                            )
                        }
                    }

                    if (
                        item.status == ScheduledDownloadStatus.SCHEDULED ||
                            item.status == ScheduledDownloadStatus.WAITING_FOR_INTERNET ||
                            item.status == ScheduledDownloadStatus.DOWNLOADING
                    ) {
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier.size(36.dp).testTag("scheduled_cancel_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cancel),
                                tint = colors.textSecondary,
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier.size(36.dp).testTag("scheduled_remove_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.remove),
                                tint = colors.textSecondary,
                            )
                        }
                    }
                }
            }

            if (item.status == ScheduledDownloadStatus.DOWNLOADING) {
                val animatedProgress by
                    animateFloatAsState(
                        targetValue = (item.progressPercent / 100f).coerceIn(0f, 1f),
                        animationSpec = tween(220),
                        label = "scheduled_progress",
                    )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = colors.primary,
                    trackColor = colors.surface2,
                    strokeCap = StrokeCap.Round,
                )
                val telemetry =
                    listOfNotNull(
                            "${item.progressPercent}%".takeIf { item.progressPercent > 0 },
                            item.lastSpeedText.takeIf { it.isNotBlank() },
                            item.fileSizeText.takeIf { it.isNotBlank() },
                        )
                        .joinToString(" • ")
                if (telemetry.isNotBlank()) {
                    Text(
                        text = telemetry,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }
            } else if (
                item.status == ScheduledDownloadStatus.COMPLETED &&
                    item.fileSizeText.isNotBlank()
            ) {
                Text(
                    text = item.fileSizeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
            } else if (!item.lastError.isNullOrBlank()) {
                Text(
                    text = item.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == ScheduledDownloadStatus.FAILED) colors.error else colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DownloadsFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DropTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pillBg by
        animateColorAsState(
            targetValue = if (selected) colors.chipSelectedContainer else colors.surface,
            animationSpec = tween(180),
            label = "filter_pill_bg",
        )
    val pillBorder by
        animateColorAsState(
            targetValue = if (selected) colors.chipSelectedBorder else colors.border,
            animationSpec = tween(180),
            label = "filter_pill_border",
        )
    val labelColor by
        animateColorAsState(
            targetValue = if (selected) colors.chipSelectedContent else colors.text,
            animationSpec = tween(180),
            label = "filter_pill_text",
        )
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = pillBg,
        shadowElevation = if (selected) 3.dp else 0.dp,
        border = BorderStroke(DropDimens.CardBorderWidth, pillBorder),
        modifier =
            modifier
                .height(DropDimens.FilterPillHeight)
                .dropPressScale(interactionSource, pressedScale = 0.95f)
                .clip(RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                ),
    ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style =
                    MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                color = labelColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LemonCompletedDownloadCard(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = DropTheme.colors
    val cardInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    var showMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(DropDimens.RadiusCard),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = DropDimens.DownloadItemMinHeight)
                .dropPressScale(cardInteraction, pressedScale = 0.98f)
                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                .clickable(
                    interactionSource = cardInteraction,
                    indication = LocalIndication.current,
                    onClick = onPlay,
                ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(DropDimens.Space14)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(DropDimens.DownloadThumbnailSize)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(DropDimens.CardBorderWidth, colors.border, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(22.dp),
                    )
                    if (!thumbnailUrl.isNullOrBlank()) {
                        AsyncImageImpl(
                            model = thumbnailUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = colors.circleActionBg,
                    border = BorderStroke(1.dp, colors.circleActionBorder),
                    modifier =
                        Modifier.size(38.dp)
                            .dropPressScale(playInteraction, pressedScale = 0.90f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = playInteraction,
                                indication = LocalIndication.current,
                                onClick = onPlay,
                            ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.drop_action_play),
                            tint = colors.circleActionContent,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.show_more_actions),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.drop_action_play)) },
                            onClick = {
                                showMenu = false
                                onPlay()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share)) },
                            onClick = {
                                showMenu = false
                                onShare()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Soft Lime-Gradient "Completed ✓" Strip matching Screen 4
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(colors.completedStripStart, colors.completedStripEnd)
                            )
                        )
                        .border(1.dp, colors.completedStripBorder, RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${stringResource(R.string.status_completed)} ✓",
                    style =
                        MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    color = colors.onPrimarySoft,
                )
            }
        }
    }
}

@Composable
private fun LemonActiveTaskCard(
    task: Task,
    state: Task.State,
    errorInfo: DropErrorInfo?,
    onCardClick: () -> Unit,
    onTogglePauseResume: () -> Unit,
    onInspectLog: () -> Unit,
    onInspectError: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = DropTheme.colors
    val cardInteraction = remember { MutableInteractionSource() }
    val btnInteraction = remember { MutableInteractionSource() }
    val dl = state.downloadState
    val isRunning = dl is Running || dl is FetchingInfo || dl is Idle || dl is ReadyWithInfo
    val progress =
        when (dl) {
            is Running -> dl.progress
            is Canceled -> dl.progress ?: 0f
            else -> -1f
        }
    val percentText =
        when {
            dl is Error -> stringResource(R.string.status_error)
            progress >= 0f -> "${(progress.coerceIn(0f, 1f) * 100).toInt()}%"
            else -> "..."
        }

    var showMenu by remember { mutableStateOf(false) }
    val animatedProgress by
        animateFloatAsState(
            targetValue = progress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 250),
            label = "active_task_progress",
        )

    Card(
        shape = RoundedCornerShape(DropDimens.RadiusCard),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
        border =
            BorderStroke(
                DropDimens.CardBorderWidth,
                if (dl is Error) colors.error.copy(alpha = 0.35f) else colors.border,
            ),
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = DropDimens.DownloadItemMinHeight)
                .dropPressScale(cardInteraction, pressedScale = 0.98f)
                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                .clickable(
                    interactionSource = cardInteraction,
                    indication = LocalIndication.current,
                    onClick = onCardClick,
                ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(DropDimens.Space14)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(DropDimens.DownloadThumbnailSize)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(DropDimens.CardBorderWidth, colors.border, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(22.dp),
                    )
                    if (!state.viewState.thumbnailUrl.isNullOrBlank()) {
                        AsyncImageImpl(
                            model = state.viewState.thumbnailUrl,
                            contentDescription = state.viewState.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = state.viewState.title.ifBlank { task.url },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val isWaitingNetwork =
                        state.waitingForNetwork ||
                            (dl as? Canceled)?.pausedReason == PAUSED_REASON_WAITING_NETWORK
                    val statusLabel =
                        when (dl) {
                            is Running -> stringResource(R.string.status_downloading)
                            is FetchingInfo -> stringResource(R.string.status_fetching_video_info)
                            is Canceled ->
                                if (isWaitingNetwork) stringResource(R.string.drop_schedule_status_waiting)
                                else stringResource(R.string.drop_paused_section)
                            is Error -> stringResource(R.string.status_error)
                            else -> stringResource(R.string.status_enqueued)
                        }
                    val byteMeta =
                        remember(state.downloadedBytes, state.totalBytes) {
                            when {
                                state.downloadedBytes > 0L && state.totalBytes > 0L ->
                                    "${DownloadProgressParser.formatBytesCompact(state.downloadedBytes)} / ${DownloadProgressParser.formatBytesCompact(state.totalBytes)}"
                                state.downloadedBytes > 0L ->
                                    DownloadProgressParser.formatBytesCompact(state.downloadedBytes)
                                else -> ""
                            }
                        }
                    val subtitle =
                        when (dl) {
                            is Running -> dl.progressText.ifBlank { byteMeta.ifBlank { statusLabel } }
                            is FetchingInfo -> statusLabel
                            is Canceled ->
                                when {
                                    isWaitingNetwork -> stringResource(R.string.drop_waiting_for_network)
                                    dl.pausedReason == PAUSED_REASON_SERVICE_TIMEOUT ->
                                        stringResource(R.string.drop_service_paused_timeout)
                                    byteMeta.isNotBlank() && dl.resumableHint -> byteMeta
                                    dl.resumableHint -> stringResource(R.string.drop_paused_resumable)
                                    else -> statusLabel
                                }
                            is Error -> {
                                val title = errorInfo?.let { stringResource(it.titleRes) } ?: statusLabel
                                if (dl.retryCount > 0) {
                                    "$title • ${stringResource(R.string.drop_retry_count_badge, dl.retryCount)}"
                                } else {
                                    title
                                }
                            }
                            else -> statusLabel
                        }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DropStatusChip(
                            text = statusLabel,
                            containerColor =
                                when {
                                    dl is Error -> colors.errorContainer
                                    isWaitingNetwork -> colors.warningContainer
                                    dl is Canceled -> colors.surface2
                                    else -> colors.primarySoft
                                },
                            contentColor =
                                when {
                                    dl is Error -> colors.error
                                    isWaitingNetwork -> colors.warning
                                    dl is Canceled -> colors.textSecondary
                                    else -> colors.onPrimarySoft
                                },
                            showPulse = isRunning,
                            pulseColor = colors.limeStroke,
                        )
                        if (subtitle != statusLabel) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (dl is Error) colors.error else colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (dl is Error) colors.errorContainer else colors.circleActionBg,
                    border =
                        BorderStroke(
                            1.dp,
                            if (dl is Error) colors.error.copy(alpha = 0.25f)
                            else colors.circleActionBorder,
                        ),
                    modifier =
                        Modifier.size(38.dp)
                            .dropPressScale(btnInteraction, pressedScale = 0.90f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = btnInteraction,
                                indication = LocalIndication.current,
                                onClick = onTogglePauseResume,
                            ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector =
                                if (isRunning) Icons.Filled.Pause else Icons.Outlined.Refresh,
                            contentDescription =
                                if (isRunning) stringResource(R.string.drop_pause)
                                else stringResource(R.string.resume),
                            tint = if (dl is Error) colors.error else colors.circleActionContent,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.show_more_actions),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.status_downloading)) },
                            onClick = {
                                showMenu = false
                                onCardClick()
                            },
                        )
                        if (dl is Error) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.drop_error_tech_details)) },
                                onClick = {
                                    showMenu = false
                                    onInspectError()
                                },
                            )
                        }
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Terminal, null) },
                            text = { Text(stringResource(R.string.logs)) },
                            onClick = {
                                showMenu = false
                                onInspectLog()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.remove)) },
                            onClick = {
                                showMenu = false
                                onRemove()
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (progress < 0f && isRunning) {
                    LinearProgressIndicator(
                        modifier =
                            Modifier.weight(1f)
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
                            Modifier.weight(1f)
                                .height(DropDimens.DownloadProgressHeight)
                                .clip(RoundedCornerShape(3.dp)),
                        color = if (dl is Error) colors.error else colors.limeStroke,
                        trackColor = colors.track,
                        strokeCap = StrokeCap.Round,
                    )
                }

                Text(
                    text = percentText,
                    style =
                        MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                    color = if (dl is Error) colors.error else colors.text,
                )
            }
        }
    }
}
