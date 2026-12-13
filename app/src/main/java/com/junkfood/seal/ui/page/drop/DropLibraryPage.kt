package com.junkfood.seal.ui.page.drop

import android.content.Intent
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.database.backup.BackupUtil
import com.junkfood.seal.database.backup.BackupUtil.toJsonString
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.player.AudioPlayerController
import com.junkfood.seal.player.MediaKind
import com.junkfood.seal.player.PlaybackRepository
import com.junkfood.seal.player.PlaybackRepository.toPlayableTrack
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.page.videolist.VideoListViewModel
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.DownloadStatisticsCalculator
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.toFileSizeText
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private enum class LibrarySubTab {
    RECENT,
    FOLDERS,
    BREAKDOWN,
    SELECT,
}

@Composable
fun DropLibraryPage(
    onOpenSettings: () -> Unit,
    onOpenVideoPlayer: (String, String) -> Unit,
    onOpenAudioPlayer: (String, String) -> Unit,
    viewModel: VideoListViewModel = koinViewModel(),
    audioController: AudioPlayerController = koinInject(),
) {
    val colors = DropTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val fullHistory by viewModel.videoListFlow.collectAsStateWithLifecycle(emptyList())
    val fileSizeMap by viewModel.fileSizeMapFlow.collectAsStateWithLifecycle(emptyMap())

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<MediaKind?>(null) }
    var activeSubTab by rememberSaveable { mutableStateOf(LibrarySubTab.RECENT) }
    var isGridView by rememberSaveable { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteFilesToo by remember { mutableStateOf(true) }

    val selectedIds = remember { mutableStateListOf<Int>() }

    val exportBackupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val json = with(BackupUtil) { fullHistory.toJsonString() }
                    runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(json.toByteArray(Charsets.UTF_8))
                            } ?: error("Cannot open output stream")
                        }
                        .onSuccess {
                            ToastUtil.makeToastSuspend(
                                context.getString(R.string.drop_history_exported, fullHistory.size)
                            )
                        }
                        .onFailure {
                            ToastUtil.makeToastSuspend(context.getString(R.string.file_unavailable))
                        }
                }
            }
        }

    val importBackupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                viewModel.importBackupFromUri(context, uri) { count ->
                    val countText =
                        context.resources.getQuantityString(R.plurals.item_count, count, count)
                    ToastUtil.makeToast(
                        context.getString(R.string.download_history_imported, countText)
                    )
                }
            }
        }

    val filteredHistory =
        remember(fullHistory, searchQuery, selectedCategory) {
            fullHistory.filter { info ->
                val matchesSearch =
                    searchQuery.isBlank() ||
                        info.videoTitle.contains(searchQuery, ignoreCase = true) ||
                        info.videoAuthor.contains(searchQuery, ignoreCase = true) ||
                        info.videoPath.contains(searchQuery, ignoreCase = true)
                val matchesCat =
                    selectedCategory == null ||
                        PlaybackRepository.classifyFileExtension(info.videoPath) == selectedCategory
                matchesSearch && matchesCat
            }
        }

    val videoCount = fullHistory.count { PlaybackRepository.classifyFileExtension(it.videoPath) == MediaKind.VIDEO }
    val audioCount = fullHistory.count { PlaybackRepository.classifyFileExtension(it.videoPath) == MediaKind.AUDIO }
    val imageCount = fullHistory.count { PlaybackRepository.classifyFileExtension(it.videoPath) == MediaKind.IMAGE }

    fun openItem(info: DownloadedVideoInfo) {
        if (!PlaybackRepository.isFileAvailable(info.videoPath)) {
            ToastUtil.makeToast(R.string.drop_missing_file)
            return
        }
        when (PlaybackRepository.classifyFileExtension(info.videoPath)) {
            MediaKind.VIDEO -> onOpenVideoPlayer(info.videoPath, info.videoTitle)
            MediaKind.AUDIO -> onOpenAudioPlayer(info.videoPath, info.videoTitle)
            else ->
                FileUtil.openFile(info.videoPath) {
                    ToastUtil.makeToast(R.string.file_unavailable)
                }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            DropTopHeader(
                title = stringResource(R.string.nav_library),
                onOpenSettings = onOpenSettings,
            ) {
                Surface(
                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                    color = colors.surface,
                    border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                    modifier = Modifier.size(DropDimens.IconButtonSize).testTag("library_grid_toggle"),
                ) {
                    IconButton(onClick = { isGridView = !isGridView }) {
                        Icon(
                            imageVector =
                                if (isGridView) Icons.AutoMirrored.Outlined.List
                                else Icons.Outlined.GridView,
                            contentDescription = stringResource(R.string.drop_toggle_grid_list),
                            tint = colors.text,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Box {
                    Surface(
                        shape = RoundedCornerShape(DropDimens.RadiusButton),
                        color = colors.surface,
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier = Modifier.size(DropDimens.IconButtonSize),
                    ) {
                        IconButton(onClick = { showOverflow = true }) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = stringResource(R.string.show_more_actions),
                                tint = colors.text,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.export_backup)) },
                            onClick = {
                                showOverflow = false
                                exportBackupLauncher.launch("drop_history_backup.json")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.import_backup)) },
                            onClick = {
                                showOverflow = false
                                importBackupLauncher.launch(arrayOf("application/json"))
                            },
                        )
                    }
                }
            }

            // 48dp Search Bar with animated focus highlight
            var isSearchFocused by remember { mutableStateOf(false) }
            val searchBorder by
                animateColorAsState(
                    targetValue = if (isSearchFocused) colors.limeStroke else colors.border,
                    animationSpec = tween(180),
                    label = "library_search_border",
                )
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = DropDimens.Space16)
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = if (isSearchFocused) colors.accentLimeDeep else colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.drop_search_downloads),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                                .testTag("library_search_input"),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.clear), tint = colors.textSecondary)
                    }
                }
            }

            Spacer(Modifier.height(DropDimens.Space12))

            // 3-Column Category Stats Grid (Videos | Audio | Images)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = DropDimens.Space16),
                horizontalArrangement = Arrangement.spacedBy(DropDimens.Space12),
            ) {
                CategoryStatCard(
                    title = stringResource(R.string.drop_cat_videos),
                    count = videoCount,
                    icon = Icons.Outlined.VideoLibrary,
                    badgeBg = colors.primarySoft,
                    badgeTint = colors.onPrimarySoft,
                    selected = selectedCategory == MediaKind.VIDEO,
                    onClick = {
                        selectedCategory =
                            if (selectedCategory == MediaKind.VIDEO) null else MediaKind.VIDEO
                    },
                    modifier = Modifier.weight(1f).testTag("library_cat_videos"),
                )
                CategoryStatCard(
                    title = stringResource(R.string.drop_cat_audio),
                    count = audioCount,
                    icon = Icons.Outlined.Headphones,
                    badgeBg = colors.infoContainer,
                    badgeTint = colors.info,
                    selected = selectedCategory == MediaKind.AUDIO,
                    onClick = {
                        selectedCategory =
                            if (selectedCategory == MediaKind.AUDIO) null else MediaKind.AUDIO
                    },
                    modifier = Modifier.weight(1f).testTag("library_cat_audio"),
                )
                CategoryStatCard(
                    title = stringResource(R.string.drop_cat_images),
                    count = imageCount,
                    icon = Icons.Outlined.Image,
                    badgeBg = colors.successContainer,
                    badgeTint = colors.success,
                    selected = selectedCategory == MediaKind.IMAGE,
                    onClick = {
                        selectedCategory =
                            if (selectedCategory == MediaKind.IMAGE) null else MediaKind.IMAGE
                    },
                    modifier = Modifier.weight(1f).testTag("library_cat_images"),
                )
            }

            Spacer(Modifier.height(DropDimens.Space12))

            // Sub-tabs: Recent / Folders / Breakdown / Select
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = DropDimens.Space16),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SubTabChip(
                    label = stringResource(R.string.drop_tab_recent),
                    selected = activeSubTab == LibrarySubTab.RECENT,
                    onClick = { activeSubTab = LibrarySubTab.RECENT },
                    modifier = Modifier.weight(1f),
                )
                SubTabChip(
                    label = stringResource(R.string.drop_tab_folders),
                    selected = activeSubTab == LibrarySubTab.FOLDERS,
                    onClick = { activeSubTab = LibrarySubTab.FOLDERS },
                    modifier = Modifier.weight(1f),
                )
                SubTabChip(
                    label = stringResource(R.string.drop_tab_breakdown),
                    selected = activeSubTab == LibrarySubTab.BREAKDOWN,
                    onClick = { activeSubTab = LibrarySubTab.BREAKDOWN },
                    modifier = Modifier.weight(1f),
                )
                SubTabChip(
                    label = stringResource(R.string.drop_tab_select),
                    selected = activeSubTab == LibrarySubTab.SELECT,
                    onClick = { activeSubTab = LibrarySubTab.SELECT },
                    modifier = Modifier.weight(1f),
                )
            }

            val playableAudioTracks =
                remember(filteredHistory) {
                    filteredHistory
                        .filter {
                            PlaybackRepository.classifyFileExtension(it.videoPath) ==
                                MediaKind.AUDIO &&
                                PlaybackRepository.isFileAvailable(it.videoPath)
                        }
                        .map { it.toPlayableTrack() }
                }

            if (
                playableAudioTracks.size > 1 &&
                    (selectedCategory == MediaKind.AUDIO ||
                        activeSubTab == LibrarySubTab.RECENT)
            ) {
                Spacer(Modifier.height(DropDimens.Space8))
                Surface(
                    shape = RoundedCornerShape(DropDimens.RadiusButton),
                    color = colors.primarySoft,
                    border = BorderStroke(1.dp, colors.limeStroke.copy(alpha = 0.55f)),
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(horizontal = DropDimens.Space16)
                            .clip(RoundedCornerShape(DropDimens.RadiusButton))
                            .clickable {
                                audioController.playQueue(playableAudioTracks, 0)
                                val first = playableAudioTracks.first()
                                onOpenAudioPlayer(first.path, first.title)
                            }
                            .testTag("library_play_all_audio_btn"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.QueueMusic,
                                contentDescription = null,
                                tint = colors.accentLimeDeep,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.drop_library_play_all),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.text,
                            )
                        }
                        Text(
                            text = "${playableAudioTracks.size}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentLimeDeep,
                        )
                    }
                }
            }

            Spacer(Modifier.height(DropDimens.Space8))

            AnimatedContent(
                targetState = activeSubTab,
                transitionSpec = { fadeIn(tween(190)) togetherWith fadeOut(tween(140)) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "library_subtab_transition",
            ) { tab ->
            when (tab) {
                LibrarySubTab.BREAKDOWN -> {
                    LibraryStorageBreakdown(
                        history = fullHistory,
                        fileSizeMap = fileSizeMap,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                LibrarySubTab.FOLDERS -> {
                    val grouped =
                        remember(filteredHistory) {
                            filteredHistory.groupBy { info ->
                                if (info.videoPath.startsWith("content://")) "Drop"
                                else File(info.videoPath).parentFile?.name ?: "Drop"
                            }
                        }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding =
                            PaddingValues(
                                start = DropDimens.Space16,
                                end = DropDimens.Space16,
                                top = 8.dp,
                                bottom = dropNavBarBottomPadding(),
                            ),
                        verticalArrangement = Arrangement.spacedBy(DropDimens.Space12),
                    ) {
                        grouped.forEach { (folder, itemsInFolder) ->
                            item(key = "folder_$folder") {
                                Card(
                                    shape = RoundedCornerShape(DropDimens.RadiusCard),
                                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                                    elevation =
                                        CardDefaults.cardElevation(
                                            defaultElevation = DropDimens.CardElevationSubtle
                                        ),
                                    border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(DropDimens.Space16),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier.size(40.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(colors.primarySoft),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Folder,
                                                contentDescription = null,
                                                tint = colors.onPrimarySoft,
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = folder,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.text,
                                            )
                                            Text(
                                                text =
                                                    pluralStringResource(
                                                        R.plurals.item_count,
                                                        itemsInFolder.size,
                                                        itemsInFolder.size,
                                                    ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                            items(itemsInFolder, key = { "folder_item_${it.id}" }) { item ->
                                LibraryFileRowCard(
                                    info = item,
                                    sizeBytes = fileSizeMap[item.id] ?: 0L,
                                    onOpen = { openItem(item) },
                                    onAddToQueue =
                                        if (
                                            PlaybackRepository.classifyFileExtension(item.videoPath) ==
                                                MediaKind.AUDIO
                                        ) {
                                            {
                                                audioController.addToQueue(item.toPlayableTrack())
                                                ToastUtil.makeToast(R.string.drop_added_to_queue)
                                            }
                                        } else null,
                                    onShare = {
                                        FileUtil.createIntentForSharingFile(item.videoPath)?.let {
                                            context.startActivity(
                                                Intent.createChooser(it, context.getString(R.string.share))
                                            )
                                        } ?: ToastUtil.makeToast(R.string.file_unavailable)
                                    },
                                    onDelete = {
                                        viewModel.deleteDownloadHistory(listOf(item), deleteFile = true)
                                    },
                                )
                            }
                        }
                    }
                }

                LibrarySubTab.RECENT,
                LibrarySubTab.SELECT -> {
                    val inSelectMode = tab == LibrarySubTab.SELECT
                    Column(modifier = Modifier.fillMaxSize()) {

                    if (inSelectMode) {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = DropDimens.Space16, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.selected_item_count, selectedIds.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.text,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = {
                                        if (selectedIds.size == filteredHistory.size) {
                                            selectedIds.clear()
                                        } else {
                                            selectedIds.clear()
                                            selectedIds.addAll(filteredHistory.map { it.id })
                                        }
                                    }
                                ) {
                                    Text(stringResource(R.string.select_all))
                                }
                                Button(
                                    onClick = { if (selectedIds.isNotEmpty()) showDeleteConfirm = true },
                                    enabled = selectedIds.isNotEmpty(),
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = colors.errorContainer,
                                            contentColor = colors.error,
                                        ),
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.delete))
                                }
                            }
                        }
                    }

                    if (filteredHistory.isEmpty()) {
                        Box(
                            modifier =
                                Modifier.weight(1f)
                                    .fillMaxWidth()
                                    .padding(
                                        start = DropDimens.Space16,
                                        end = DropDimens.Space16,
                                        top = 12.dp,
                                        bottom = dropNavBarBottomPadding(),
                                    ),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Card(
                                shape = RoundedCornerShape(DropDimens.RadiusCard),
                                colors = CardDefaults.cardColors(containerColor = colors.surface),
                                elevation =
                                    CardDefaults.cardElevation(
                                        defaultElevation = DropDimens.CardElevationSubtle
                                    ),
                                border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(DropDimens.Space24),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier.size(52.dp)
                                                .clip(CircleShape)
                                                .background(colors.primarySoft),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.VideoLibrary,
                                            contentDescription = null,
                                            tint = colors.accentLimeDeep,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.no_downloaded_media),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.text,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = stringResource(R.string.download_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else if (isGridView && !inSelectMode) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(160.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding =
                                PaddingValues(
                                    start = DropDimens.Space16,
                                    end = DropDimens.Space16,
                                    top = 8.dp,
                                    bottom = dropNavBarBottomPadding(),
                                ),
                            horizontalArrangement = Arrangement.spacedBy(DropDimens.Space12),
                            verticalArrangement = Arrangement.spacedBy(DropDimens.Space12),
                        ) {
                            items(filteredHistory, key = { it.id }) { item ->
                                LibraryFileGridCard(
                                    info = item,
                                    sizeBytes = fileSizeMap[item.id] ?: 0L,
                                    onOpen = { openItem(item) },
                                    onAddToQueue =
                                        if (
                                            PlaybackRepository.classifyFileExtension(item.videoPath) ==
                                                MediaKind.AUDIO
                                        ) {
                                            {
                                                audioController.addToQueue(item.toPlayableTrack())
                                                ToastUtil.makeToast(R.string.drop_added_to_queue)
                                            }
                                        } else null,
                                    onShare = {
                                        FileUtil.createIntentForSharingFile(item.videoPath)?.let {
                                            context.startActivity(
                                                Intent.createChooser(it, context.getString(R.string.share))
                                            )
                                        } ?: ToastUtil.makeToast(R.string.file_unavailable)
                                    },
                                    onDelete = {
                                        viewModel.deleteDownloadHistory(listOf(item), deleteFile = true)
                                    },
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding =
                                PaddingValues(
                                    start = DropDimens.Space16,
                                    end = DropDimens.Space16,
                                    top = 8.dp,
                                    bottom = dropNavBarBottomPadding(),
                                ),
                            verticalArrangement = Arrangement.spacedBy(DropDimens.Space12),
                        ) {
                            items(filteredHistory, key = { it.id }) { item ->
                                val isChecked = selectedIds.contains(item.id)
                                LibraryFileRowCard(
                                    info = item,
                                    sizeBytes = fileSizeMap[item.id] ?: 0L,
                                    showCheckbox = inSelectMode,
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked) selectedIds.add(item.id)
                                        else selectedIds.remove(item.id)
                                    },
                                    onOpen = {
                                        if (inSelectMode) {
                                            if (isChecked) selectedIds.remove(item.id)
                                            else selectedIds.add(item.id)
                                        } else {
                                            openItem(item)
                                        }
                                    },
                                    onAddToQueue =
                                        if (
                                            PlaybackRepository.classifyFileExtension(item.videoPath) ==
                                                MediaKind.AUDIO
                                        ) {
                                            {
                                                audioController.addToQueue(item.toPlayableTrack())
                                                ToastUtil.makeToast(R.string.drop_added_to_queue)
                                            }
                                        } else null,
                                    onShare = {
                                        FileUtil.createIntentForSharingFile(item.videoPath)?.let {
                                            context.startActivity(
                                                Intent.createChooser(it, context.getString(R.string.share))
                                            )
                                        } ?: ToastUtil.makeToast(R.string.file_unavailable)
                                    },
                                    onDelete = {
                                        viewModel.deleteDownloadHistory(listOf(item), deleteFile = true)
                                    },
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

    if (showDeleteConfirm) {
        val toDelete = fullHistory.filter { selectedIds.contains(it.id) }
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.delete), color = colors.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.delete_multiple_items_msg, toDelete.size),
                        color = colors.textSecondary,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { deleteFilesToo = !deleteFilesToo },
                    ) {
                        Checkbox(checked = deleteFilesToo, onCheckedChange = { deleteFilesToo = it })
                        Text(stringResource(R.string.delete_file), color = colors.text)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteDownloadHistory(toDelete, deleteFile = deleteFilesToo)
                        selectedIds.clear()
                        showDeleteConfirm = false
                    }
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.dismiss))
                }
            },
        )
    }
}

@Composable
private fun CategoryStatCard(
    title: String,
    count: Int,
    icon: ImageVector,
    badgeBg: Color,
    badgeTint: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DropTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val cardBg by
        animateColorAsState(
            targetValue = if (selected) colors.primarySoft else colors.surface,
            animationSpec = tween(180),
            label = "cat_stat_bg",
        )
    val cardBorder by
        animateColorAsState(
            targetValue = if (selected) colors.limeStroke else colors.border,
            animationSpec = tween(180),
            label = "cat_stat_border",
        )
    Card(
        shape = RoundedCornerShape(DropDimens.RadiusCategory),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation =
            CardDefaults.cardElevation(
                defaultElevation = if (selected) 5.dp else DropDimens.CardElevationSubtle
            ),
        border = BorderStroke(DropDimens.CardBorderWidth, cardBorder),
        modifier =
            modifier
                .dropPressScale(interactionSource, pressedScale = 0.96f)
                .clip(RoundedCornerShape(DropDimens.RadiusCategory))
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space14),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier.size(34.dp)
                            .clip(RoundedCornerShape(DropDimens.RadiusBadge))
                            .background(badgeBg)
                            .border(
                                1.dp,
                                colors.border.copy(alpha = 0.45f),
                                RoundedCornerShape(DropDimens.RadiusBadge),
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = badgeTint, modifier = Modifier.size(18.dp))
                }
                if (selected) {
                    Box(
                        modifier =
                            Modifier.size(8.dp)
                                .clip(CircleShape)
                                .background(badgeTint)
                    )
                }
            }
            DropAnimatedCounter(
                count = count,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) colors.onPrimarySoft else colors.text,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.onPrimarySoft else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (selected) badgeTint else colors.track)
            )
        }
    }
}

@Composable
private fun SubTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DropTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val chipBg by
        animateColorAsState(
            targetValue = if (selected) colors.chipSelectedContainer else colors.surface,
            animationSpec = tween(180),
            label = "subtab_bg",
        )
    val chipBorder by
        animateColorAsState(
            targetValue = if (selected) colors.chipSelectedBorder else colors.border,
            animationSpec = tween(180),
            label = "subtab_border",
        )
    val labelColor by
        animateColorAsState(
            targetValue = if (selected) colors.chipSelectedContent else colors.text,
            animationSpec = tween(180),
            label = "subtab_text",
        )
    Surface(
        shape = RoundedCornerShape(DropDimens.RadiusButton),
        color = chipBg,
        shadowElevation = if (selected) 3.dp else 0.dp,
        border = BorderStroke(DropDimens.CardBorderWidth, chipBorder),
        modifier =
            modifier
                .height(38.dp)
                .dropPressScale(interactionSource, pressedScale = 0.95f)
                .clip(RoundedCornerShape(DropDimens.RadiusButton))
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                ),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = label,
                style =
                    MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LibraryFileRowCard(
    info: DownloadedVideoInfo,
    sizeBytes: Long,
    showCheckbox: Boolean = false,
    checked: Boolean = false,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    onOpen: () -> Unit,
    onAddToQueue: (() -> Unit)? = null,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = DropTheme.colors
    val cardInteraction = remember { MutableInteractionSource() }
    val actionInteraction = remember { MutableInteractionSource() }
    val kind = PlaybackRepository.classifyFileExtension(info.videoPath)
    val available = remember(info.videoPath) { PlaybackRepository.isFileAvailable(info.videoPath) }
    val hasResume =
        remember(info.videoPath) {
            (kind == MediaKind.VIDEO || kind == MediaKind.AUDIO) &&
                PreferenceUtil.getPlaybackPosition(info.videoPath) >= 2000L
        }

    val (icon, badgeBg, badgeTint, actionLabel) =
        when (kind) {
            MediaKind.VIDEO ->
                Quad(
                    Icons.Outlined.VideoLibrary,
                    colors.primarySoft,
                    colors.onPrimarySoft,
                    stringResource(R.string.drop_action_play),
                )
            MediaKind.AUDIO ->
                Quad(
                    Icons.Outlined.Audiotrack,
                    colors.infoContainer,
                    colors.info,
                    stringResource(R.string.drop_action_listen),
                )
            MediaKind.IMAGE ->
                Quad(
                    Icons.Outlined.Image,
                    colors.successContainer,
                    colors.success,
                    stringResource(R.string.drop_action_view),
                )
            MediaKind.ARCHIVE ->
                Quad(
                    Icons.Outlined.Archive,
                    colors.surface2,
                    colors.chartArchives,
                    stringResource(R.string.open_file),
                )
            MediaKind.APK ->
                Quad(
                    Icons.Outlined.Android,
                    colors.successContainer,
                    colors.chartApks,
                    stringResource(R.string.open_file),
                )
            MediaKind.OTHER ->
                Quad(
                    Icons.Outlined.Folder,
                    colors.surface2,
                    colors.chartOther,
                    stringResource(R.string.open_file),
                )
        }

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
                    onClick = onOpen,
                ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space14),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showCheckbox && onCheckedChange != null) {
                Checkbox(checked = checked, onCheckedChange = onCheckedChange)
            } else {
                Box(
                    modifier =
                        Modifier.size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(badgeBg)
                            .border(DropDimens.CardBorderWidth, colors.border, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = badgeTint, modifier = Modifier.size(21.dp))
                    if (info.thumbnailUrl.isNotBlank()) {
                        AsyncImageImpl(
                            model = info.thumbnailUrl,
                            contentDescription = info.videoTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = info.videoTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!available) {
                        Icon(
                            Icons.Outlined.WarningAmber,
                            null,
                            tint = colors.error,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.drop_missing_file),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                        )
                    } else {
                        val sampleAuthor = stringResource(R.string.video_creator_sample_text)
                        val cleanAuthor =
                            info.videoAuthor
                                .takeIf { it.isNotBlank() && it != "NA" && it != sampleAuthor }
                                .orEmpty()
                        val meta =
                            listOf(
                                PlaybackRepository.extractExtension(info.videoPath).uppercase(),
                                if (sizeBytes > 0L) sizeBytes.toFileSizeText() else "",
                                cleanAuthor,
                            )
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (!showCheckbox) {
                var showRowMenu by remember { mutableStateOf(false) }
                Surface(
                    shape = RoundedCornerShape(DropDimens.RadiusBadge),
                    color = colors.primarySoft,
                    border = BorderStroke(1.dp, colors.limeStroke.copy(alpha = 0.4f)),
                    modifier =
                        Modifier.height(34.dp)
                            .dropPressScale(actionInteraction, pressedScale = 0.94f)
                            .clip(RoundedCornerShape(DropDimens.RadiusBadge))
                            .clickable(
                                interactionSource = actionInteraction,
                                indication = LocalIndication.current,
                                onClick = onOpen,
                            ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.PlayArrow,
                            null,
                            tint = colors.onPrimarySoft,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (hasResume) stringResource(R.string.drop_resume_badge) else actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onPrimarySoft,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { showRowMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            stringResource(R.string.show_more_actions),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showRowMenu,
                        onDismissRequest = { showRowMenu = false },
                    ) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.PlayArrow, null) },
                            text = { Text(if (hasResume) stringResource(R.string.drop_resume_badge) else actionLabel) },
                            onClick = {
                                showRowMenu = false
                                onOpen()
                            },
                        )
                        if (onAddToQueue != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.QueueMusic, null) },
                                text = { Text(stringResource(R.string.drop_add_to_queue)) },
                                onClick = {
                                    showRowMenu = false
                                    onAddToQueue()
                                },
                            )
                        }
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            text = { Text(stringResource(R.string.share)) },
                            onClick = {
                                showRowMenu = false
                                onShare()
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                            text = { Text(stringResource(R.string.delete)) },
                            onClick = {
                                showRowMenu = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryFileGridCard(
    info: DownloadedVideoInfo,
    sizeBytes: Long,
    onOpen: () -> Unit,
    onAddToQueue: (() -> Unit)? = null,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = DropTheme.colors
    val cardInteraction = remember { MutableInteractionSource() }
    val kind = PlaybackRepository.classifyFileExtension(info.videoPath)
    var showMenu by remember { mutableStateOf(false) }
    Card(
        shape = RoundedCornerShape(DropDimens.RadiusCard),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
        modifier =
            Modifier.fillMaxWidth()
                .dropPressScale(cardInteraction, pressedScale = 0.96f)
                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                .clickable(
                    interactionSource = cardInteraction,
                    indication = LocalIndication.current,
                    onClick = onOpen,
                ),
    ) {
        Column(
            modifier = Modifier.padding(DropDimens.Space14),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .height(86.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.primarySoft)
                        .border(DropDimens.CardBorderWidth, colors.border, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector =
                        when (kind) {
                            MediaKind.AUDIO -> Icons.Outlined.Headphones
                            MediaKind.IMAGE -> Icons.Outlined.Image
                            else -> Icons.Outlined.PlayArrow
                        },
                    contentDescription = null,
                    tint = colors.onPrimarySoft,
                    modifier = Modifier.size(28.dp),
                )
                if (info.thumbnailUrl.isNotBlank()) {
                    AsyncImageImpl(
                        model = info.thumbnailUrl,
                        contentDescription = info.videoTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier =
                        Modifier.align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colors.darkSurface.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector =
                            when (kind) {
                                MediaKind.AUDIO -> Icons.Outlined.Headphones
                                MediaKind.IMAGE -> Icons.Outlined.Image
                                else -> Icons.Outlined.PlayArrow
                            },
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Text(
                text = info.videoTitle,
                style = MaterialTheme.typography.titleSmall,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (sizeBytes > 0L) sizeBytes.toFileSizeText() else kind.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Outlined.MoreVert,
                            stringResource(R.string.show_more_actions),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        if (onAddToQueue != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.QueueMusic, null) },
                                text = { Text(stringResource(R.string.drop_add_to_queue)) },
                                onClick = {
                                    showMenu = false
                                    onAddToQueue()
                                },
                            )
                        }
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            text = { Text(stringResource(R.string.share)) },
                            onClick = {
                                showMenu = false
                                onShare()
                            },
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                            text = { Text(stringResource(R.string.delete)) },
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryStorageBreakdown(
    history: List<DownloadedVideoInfo>,
    fileSizeMap: Map<Int, Long>,
    modifier: Modifier = Modifier,
) {
    val colors = DropTheme.colors
    val stat = remember {
        runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
    }
    val totalBytes = stat?.totalBytes ?: 1L
    val freeBytes = stat?.availableBytes ?: 0L
    val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

    val stats =
        remember(history, fileSizeMap) {
            DownloadStatisticsCalculator.compute(history, fileSizeMap)
        }
    val byKind = stats.bytesByKind
    val downloadedTotal = stats.totalSizeBytes.coerceAtLeast(1L)

    val segments =
        listOf(
            Triple(stringResource(R.string.drop_cat_videos), byKind[MediaKind.VIDEO] ?: 0L, colors.primary),
            Triple(stringResource(R.string.drop_cat_audio), byKind[MediaKind.AUDIO] ?: 0L, colors.chartMusic),
            Triple(stringResource(R.string.drop_cat_images), byKind[MediaKind.IMAGE] ?: 0L, colors.chartImages),
            Triple(stringResource(R.string.drop_cat_archives), byKind[MediaKind.ARCHIVE] ?: 0L, colors.chartArchives),
            Triple(stringResource(R.string.drop_cat_apks), byKind[MediaKind.APK] ?: 0L, colors.chartApks),
            Triple(stringResource(R.string.drop_cat_other), byKind[MediaKind.OTHER] ?: 0L, colors.chartOther),
        )

    LazyColumn(
        modifier = modifier,
        contentPadding =
            PaddingValues(
                start = DropDimens.Space16,
                end = DropDimens.Space16,
                top = 8.dp,
                bottom = dropNavBarBottomPadding(),
            ),
        verticalArrangement = Arrangement.spacedBy(DropDimens.Space14),
    ) {
        item {
            DropStaggeredReveal(index = 0) {
                Card(
                    shape = RoundedCornerShape(DropDimens.RadiusCard),
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
                    border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                    modifier = Modifier.fillMaxWidth().testTag("library_download_stats_card"),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(DropDimens.Space16),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.drop_stats_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.primarySoft,
                                border = BorderStroke(1.dp, colors.limeStroke.copy(alpha = 0.4f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.drop_stats_total_files),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onPrimarySoft,
                                    )
                                    Text(
                                        text = "${stats.totalFiles}",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.text,
                                    )
                                    Text(
                                        text = stringResource(R.string.drop_stats_on_device, stats.availableFiles),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surface2,
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.drop_stats_total_size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary,
                                    )
                                    Text(
                                        text = stats.totalSizeBytes.toFileSizeText(),
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accentLimeDeep,
                                    )
                                    Text(
                                        text = stringResource(R.string.drop_stats_files_count, stats.totalFiles),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            DropStaggeredReveal(index = 1) {
            Card(
                shape = RoundedCornerShape(DropDimens.RadiusCard),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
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
                                                    colors.primarySoft.copy(alpha = 0.5f),
                                                    Color.Transparent,
                                                ),
                                            center = Offset(size.width * 0.9f, 0f),
                                            radius = size.width * 0.65f,
                                        )
                                )
                            }
                            .padding(DropDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.drop_internal_storage),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                        )
                        Text(
                            text = stringResource(R.string.drop_storage_free, freeBytes.toFileSizeText()),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = colors.accentLimeDeep,
                        )
                    }

                    Text(
                        text =
                            stringResource(
                                R.string.drop_storage_used_total,
                                usedBytes.toFileSizeText(),
                                totalBytes.toFileSizeText(),
                            ),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary,
                    )

                    // Multi-color segmented storage bar (PDF Page 4)
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.track)
                    ) {
                        segments.forEach { (_, bytes, color) ->
                            val weight = (bytes.toFloat() / downloadedTotal.toFloat()).coerceAtLeast(0f)
                            if (weight > 0.01f) {
                                Box(
                                    modifier =
                                        Modifier.weight(weight)
                                            .fillMaxHeight()
                                            .background(color)
                                )
                            }
                        }
                    }

                    // Legend
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        segments.forEach { (label, bytes, color) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier.size(10.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(color)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.text,
                                    )
                                }
                                Text(
                                    text = bytes.toFileSizeText(),
                                    style =
                                        MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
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

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
