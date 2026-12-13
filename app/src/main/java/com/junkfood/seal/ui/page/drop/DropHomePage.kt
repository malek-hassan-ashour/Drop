package com.junkfood.seal.ui.page.drop

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.VideoLibrary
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.player.PlaybackRepository
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.ClipboardHistoryManager
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.FavoritesManager
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.FileUtil.getFileSize
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.matchUrlFromClipboard
import com.junkfood.seal.util.normalizeInputUrls
import com.junkfood.seal.util.toFileSizeText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private data class SupportedSiteEntry(val name: String, val domain: String)

private val PopularSupportedSites =
    listOf(
        SupportedSiteEntry("YouTube", "https://youtube.com"),
        SupportedSiteEntry("Instagram", "https://instagram.com"),
        SupportedSiteEntry("TikTok", "https://tiktok.com"),
        SupportedSiteEntry("X / Twitter", "https://x.com"),
        SupportedSiteEntry("Reddit", "https://reddit.com"),
        SupportedSiteEntry("SoundCloud", "https://soundcloud.com"),
        SupportedSiteEntry("Vimeo", "https://vimeo.com"),
        SupportedSiteEntry("Twitch", "https://twitch.tv"),
    )

@Composable
fun DropHomePage(
    dialogViewModel: DownloadDialogViewModel,
    onOpenDownloadsTab: () -> Unit,
    onOpenLibraryTab: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEngineInfo: () -> Unit = {},
    onOpenTaskDetail: (String) -> Unit = {},
    onOpenMedia: (String, String) -> Unit,
    downloader: DownloaderV2 = koinInject(),
) {
    val colors = DropTheme.colors
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current

    var urlText by rememberSaveable { mutableStateOf("") }
    var isUrlFocused by remember { mutableStateOf(false) }
    var showPopularSitesDialog by remember { mutableStateOf(false) }
    var showFavoritesDialog by remember { mutableStateOf(false) }
    var showClipboardHistoryDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    val favorites by FavoritesManager.favoritesFlow.collectAsStateWithLifecycle()
    val clipboardEntries by ClipboardHistoryManager.historyFlow.collectAsStateWithLifecycle()
    val isCurrentFavorite =
        remember(urlText, favorites) {
            urlText.isNotBlank() && FavoritesManager.isFavorite(urlText)
        }

    val taskMap = downloader.getTaskStateMap()
    val activeTasks =
        taskMap.entries
            .filter { (_, state) ->
                state.downloadState is Running ||
                    state.downloadState is FetchingInfo ||
                    state.downloadState is Idle ||
                    state.downloadState is ReadyWithInfo ||
                    state.downloadState is Canceled ||
                    state.downloadState is Error
            }
            .sortedBy { (_, state) -> state.downloadState }

    val history by DatabaseUtil.getDownloadHistoryFlow().collectAsStateWithLifecycle(emptyList())
    val recentDownloads = history.asReversed().take(5)

    fun extractOrOpenSheet() {
        view.slightHapticFeedback()
        val trimmed = urlText.trim()
        if (trimmed.isNotEmpty()) {
            ClipboardHistoryManager.recordFromRawText(trimmed)
            val urls =
                normalizeInputUrls(trimmed).ifEmpty {
                    trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
                }
            dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(urls))
        } else {
            val rawClipboard = clipboardManager.getText()?.text
            ClipboardHistoryManager.recordFromRawText(rawClipboard)
            val normalizedClip = rawClipboard?.let { normalizeInputUrls(it) }.orEmpty()
            if (normalizedClip.isNotEmpty()) {
                ToastUtil.makeToast(R.string.paste_msg)
                dialogViewModel.postAction(
                    DownloadDialogViewModel.Action.ShowSheet(listOf(normalizedClip.first()))
                )
            } else {
                dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet())
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            DropHomeTopHeader(
                title = stringResource(R.string.drop_app_full_name),
                subtitle = stringResource(R.string.drop_home_tagline),
                onOpenSettings = onOpenSettings,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = DropDimens.Space16,
                        end = DropDimens.Space16,
                        top = 4.dp,
                        bottom = dropNavBarBottomPadding(),
                    ),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space14),
            ) {
                // Main White URL Card (Screen 2 top card)
                item {
                    DropStaggeredReveal(index = 0) {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        border =
                            BorderStroke(
                                DropDimens.CardBorderWidth,
                                if (isUrlFocused) colors.limeStroke.copy(alpha = 0.55f) else colors.border,
                            ),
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
                                                            colors.primarySoft.copy(alpha = 0.55f),
                                                            Color.Transparent,
                                                        ),
                                                    center = Offset(size.width * 0.9f, 0f),
                                                    radius = size.width * 0.65f,
                                                )
                                        )
                                    }
                                    .padding(DropDimens.Space16),
                            verticalArrangement = Arrangement.spacedBy(DropDimens.Space14),
                        ) {
                            // Rounded Link Input Field with animated focus state
                            val inputBorderColor by
                                animateColorAsState(
                                    targetValue =
                                        if (isUrlFocused) colors.limeStroke else colors.border,
                                    animationSpec = tween(180),
                                    label = "home_url_border",
                                )
                            val inputBgColor by
                                animateColorAsState(
                                    targetValue =
                                        if (isUrlFocused) colors.surface else colors.surface2,
                                    animationSpec = tween(180),
                                    label = "home_url_bg",
                                )
                            val linkIconTint by
                                animateColorAsState(
                                    targetValue =
                                        if (isUrlFocused) colors.accentLimeDeep
                                        else colors.textSecondary,
                                    animationSpec = tween(180),
                                    label = "home_url_icon",
                                )
                            Row(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(inputBgColor)
                                        .border(
                                            width = if (isUrlFocused) 1.5.dp else 1.dp,
                                            color = inputBorderColor,
                                            shape = RoundedCornerShape(16.dp),
                                        )
                                        .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Link,
                                    contentDescription = null,
                                    tint = linkIconTint,
                                    modifier = Modifier.size(20.dp).rotate(-35f),
                                )

                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (urlText.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.drop_url_hint),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    BasicTextField(
                                        value = urlText,
                                        onValueChange = { urlText = it },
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
                                                .onFocusChanged { isUrlFocused = it.isFocused }
                                                .testTag("home_url_input"),
                                    )
                                }

                                if (urlText.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            val added = FavoritesManager.toggleFavorite(urlText)
                                            ToastUtil.makeToast(
                                                if (added) R.string.drop_favorites_added
                                                else R.string.drop_favorites_removed
                                            )
                                        },
                                        modifier = Modifier.size(36.dp).testTag("home_favorite_toggle_btn"),
                                    ) {
                                        Icon(
                                            imageVector =
                                                if (isCurrentFavorite) Icons.Filled.Star
                                                else Icons.Outlined.StarBorder,
                                            contentDescription =
                                                if (isCurrentFavorite) stringResource(R.string.drop_favorites_remove)
                                                else stringResource(R.string.drop_favorites_save),
                                            tint =
                                                if (isCurrentFavorite) colors.accentLimeDeep
                                                else colors.textSecondary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { urlText = "" },
                                        modifier = Modifier.size(36.dp).testTag("home_clear_url_btn"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.clear),
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            // Primary CTA Pill Button (Neon Lime in Lemon theme, Deep Black + Lime border in Black & Lime)
                            val ctaInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = ::extractOrOpenSheet,
                                interactionSource = ctaInteraction,
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = colors.ctaContainer,
                                        contentColor = colors.onCta,
                                    ),
                                border =
                                    if (colors.ctaBorder != Color.Transparent) {
                                        BorderStroke(1.5.dp, colors.ctaBorder)
                                    } else null,
                                elevation =
                                    ButtonDefaults.buttonElevation(
                                        defaultElevation = 4.dp,
                                        pressedElevation = 1.dp,
                                    ),
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.PrimaryControlHeight)
                                        .dropPressScale(ctaInteraction, pressedScale = 0.97f)
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = RoundedCornerShape(DropDimens.RadiusButton),
                                            ambientColor = colors.ctaShadow.copy(alpha = 0.45f),
                                            spotColor = colors.ctaShadow.copy(alpha = 0.45f),
                                        )
                                        .testTag("home_download_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.drop_extract_info),
                                    style =
                                        MaterialTheme.typography.titleSmall.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                )
                            }

                            // Secondary Compact Row: Schedule Download + Favorites quick pill
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surface2,
                                    border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                                    modifier =
                                        Modifier.weight(1f)
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                view.slightHapticFeedback()
                                                showScheduleDialog = true
                                            }
                                            .testTag("home_schedule_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = colors.accentLimeDeep,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.drop_schedule_download),
                                            style =
                                                MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                            color = colors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surface2,
                                    border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                                    modifier =
                                        Modifier.weight(1f)
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                view.slightHapticFeedback()
                                                showFavoritesDialog = true
                                            }
                                            .testTag("home_favorites_pill"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.StarBorder,
                                            contentDescription = null,
                                            tint = colors.accentLimeDeep,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text =
                                                if (favorites.isNotEmpty()) {
                                                    "${stringResource(R.string.drop_favorites_title)} (${favorites.size})"
                                                } else {
                                                    stringResource(R.string.drop_favorites_title)
                                                },
                                            style =
                                                MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                            color = colors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                // Engine Status Banner ("Powered by yt-dlp" / "Supports 100+ websites")
                item {
                    DropStaggeredReveal(index = 1) {
                    val engineInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        color = colors.engineCardStart,
                        shadowElevation = DropDimens.CardElevation,
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.engineCardBorder),
                        modifier =
                            Modifier.fillMaxWidth()
                                .dropPressScale(engineInteraction, pressedScale = 0.98f)
                                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                                .clickable(
                                    interactionSource = engineInteraction,
                                    indication = LocalIndication.current,
                                    onClick = onOpenEngineInfo,
                                )
                                .testTag("home_engine_banner"),
                    ) {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(colors.engineCardStart, colors.engineCardEnd)
                                        )
                                    )
                                    .drawBehind {
                                        if (colors.isBlackLime) {
                                            drawCircle(
                                                brush =
                                                    Brush.radialGradient(
                                                        colors =
                                                            listOf(
                                                                colors.engineCornerWash,
                                                                Color.Transparent,
                                                            ),
                                                        center = Offset(size.width * 0.08f, size.height * 0.25f),
                                                        radius = size.height * 1.45f,
                                                    )
                                            )
                                            drawCircle(
                                                brush =
                                                    Brush.radialGradient(
                                                        colors =
                                                            listOf(
                                                                colors.engineCornerWash,
                                                                Color.Transparent,
                                                            ),
                                                        center = Offset(size.width * 0.95f, size.height * 0.88f),
                                                        radius = size.height * 1.45f,
                                                    )
                                            )
                                        } else {
                                            drawCircle(
                                                brush =
                                                    Brush.radialGradient(
                                                        colors =
                                                            listOf(
                                                                colors.engineCornerWash,
                                                                Color.Transparent,
                                                            ),
                                                        center = Offset(size.width * 0.92f, size.height * 0.5f),
                                                        radius = size.height * 1.4f,
                                                    )
                                            )
                                        }
                                    }
                                    .padding(DropDimens.Space16),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier.size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.engineBoltBg)
                                        .border(1.2.dp, colors.engineBoltBorder, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = colors.engineBoltTint,
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.drop_powered_by_ytdlp),
                                        style =
                                            MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                        color = colors.text,
                                    )
                                    DropLivePulseDot(color = colors.limeStroke, size = 5.5.dp)
                                }
                                Text(
                                    text = stringResource(R.string.drop_supports_websites),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }

                            Box(
                                modifier =
                                    Modifier.size(28.dp)
                                        .clip(CircleShape)
                                        .background(colors.engineCheckBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                    }
                }

                // Live Active Task Strip (only shown when tasks are active/paused so user can tap straight into Screen 3)
                if (activeTasks.isNotEmpty()) {
                    item {
                        DropStaggeredReveal(index = 2) {
                            val (firstTask, firstState) = activeTasks.first()
                            HomeLiveTaskCard(
                                task = firstTask,
                                state = firstState,
                                totalActive = activeTasks.size,
                                onClick = { onOpenTaskDetail(firstTask.id) },
                                onOpenAll = onOpenDownloadsTab,
                            )
                        }
                    }
                }

                // Quick Actions Header + 2-Card Row
                item {
                    DropStaggeredReveal(index = 2) {
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(DropDimens.Space12),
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
                                if (colors.showSectionAccentBar) {
                                    Box(
                                        modifier =
                                            Modifier.size(width = 4.dp, height = 20.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(colors.primary)
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.drop_quick_actions),
                                    style =
                                        MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    color = colors.text,
                                )
                            }
                            Text(
                                text = stringResource(R.string.drop_view_all),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentLimeDeep,
                                modifier =
                                    Modifier.clip(RoundedCornerShape(8.dp))
                                        .clickable { showPopularSitesDialog = true }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(DropDimens.Space12),
                        ) {
                            QuickActionTile(
                                title = stringResource(R.string.drop_popular_sites),
                                iconBg = colors.actionPrimaryTileBg,
                                iconTint = colors.actionPrimaryTileTint,
                                icon = Icons.Filled.PlayArrow,
                                onClick = { showPopularSitesDialog = true },
                                modifier = Modifier.weight(1f).testTag("quick_action_popular_sites"),
                            )
                            QuickActionTile(
                                title = stringResource(R.string.drop_paste_clipboard),
                                iconBg = colors.actionSecondaryTileBg,
                                iconTint = colors.actionSecondaryTileTint,
                                icon = Icons.Outlined.Link,
                                rotateIcon = true,
                                onClick = {
                                    view.slightHapticFeedback()
                                    val rawClipboard = clipboardManager.getText()?.text
                                    if (!rawClipboard.isNullOrBlank()) {
                                        val matched = matchUrlFromClipboard(rawClipboard)
                                        val resolved = matched.ifBlank { rawClipboard.trim() }
                                        urlText = resolved
                                        ClipboardHistoryManager.recordFromRawText(resolved)
                                        ToastUtil.makeToast(R.string.paste_msg)
                                    } else {
                                        ToastUtil.makeToast(R.string.paste_fail_msg)
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("home_paste_btn"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(DropDimens.Space12),
                        ) {
                            QuickActionTile(
                                title = stringResource(R.string.drop_favorites_title),
                                iconBg = colors.actionSecondaryTileBg,
                                iconTint = colors.actionSecondaryTileTint,
                                icon = Icons.Outlined.StarBorder,
                                onClick = { showFavoritesDialog = true },
                                modifier = Modifier.weight(1f).testTag("quick_action_favorites"),
                            )
                            QuickActionTile(
                                title =
                                    if (clipboardEntries.isNotEmpty()) {
                                        "${stringResource(R.string.drop_clipboard_history_title)} (${clipboardEntries.size})"
                                    } else {
                                        stringResource(R.string.drop_clipboard_history_short)
                                    },
                                iconBg = colors.actionNeutralTileBg,
                                iconTint = colors.actionNeutralTileTint,
                                icon = Icons.Outlined.History,
                                onClick = {
                                    val rawClipboard = clipboardManager.getText()?.text
                                    ClipboardHistoryManager.recordFromRawText(rawClipboard)
                                    showClipboardHistoryDialog = true
                                },
                                modifier = Modifier.weight(1f).testTag("quick_action_clipboard_history"),
                            )
                        }
                    }
                    }
                }

                // Recent Downloads Section Header + Independent Item Cards
                item {
                    DropStaggeredReveal(index = 3) {
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(DropDimens.Space12),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.drop_recent_section),
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                color = colors.text,
                            )
                            Text(
                                text = stringResource(R.string.drop_view_all),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentLimeDeep,
                                modifier =
                                    Modifier.clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onOpenDownloadsTab)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                        .testTag("home_view_all_recent"),
                            )
                        }

                        if (recentDownloads.isEmpty()) {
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
                                            Modifier.size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(colors.primarySoft),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.VideoLibrary,
                                            contentDescription = null,
                                            tint = colors.accentLimeDeep,
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.drop_no_recent_downloads),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        } else {
                            recentDownloads.forEach { info ->
                                HomeRecentDownloadCard(
                                    info = info,
                                    onPlay = { onOpenMedia(info.videoPath, info.videoTitle) },
                                    onShare = {
                                        FileUtil.createIntentForSharingFile(info.videoPath)?.let {
                                            context.startActivity(
                                                Intent.createChooser(it, context.getString(R.string.share))
                                            )
                                        } ?: ToastUtil.makeToast(R.string.file_unavailable)
                                    },
                                    onDelete = {
                                        CoroutineScope(Dispatchers.IO).launch {
                                            DatabaseUtil.deleteInfoList(listOf(info), deleteFile = true)
                                        }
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

    if (showPopularSitesDialog) {
        AlertDialog(
            onDismissRequest = { showPopularSitesDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = stringResource(R.string.drop_popular_sites_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.drop_popular_sites_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    PopularSupportedSites.forEach { site ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface2,
                            modifier =
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        urlText = site.domain + "/"
                                        showPopularSitesDialog = false
                                    },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = site.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.text,
                                )
                                Text(
                                    text = site.domain.removePrefix("https://"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.accentLimeDeep,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPopularSitesDialog = false }) {
                    Text(stringResource(R.string.close), color = colors.accentLimeDeep)
                }
            },
        )
    }

    if (showFavoritesDialog) {
        FavoritesDialog(
            onDismiss = { showFavoritesDialog = false },
            onDownloadUrl = { chosenUrl ->
                urlText = chosenUrl
                dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(listOf(chosenUrl)))
            },
        )
    }

    if (showClipboardHistoryDialog) {
        ClipboardHistoryDialog(
            onDismiss = { showClipboardHistoryDialog = false },
            onSendToDownload = { chosenUrl ->
                urlText = chosenUrl
                dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(listOf(chosenUrl)))
            },
        )
    }

    if (showScheduleDialog) {
        val defaultUrl =
            urlText.trim().ifBlank {
                clipboardManager.getText()?.text?.let { normalizeInputUrls(it).firstOrNull() }.orEmpty()
            }
        ScheduleDownloadDialog(
            initialUrl = defaultUrl,
            onDismiss = { showScheduleDialog = false },
            onScheduled = { onOpenDownloadsTab() },
        )
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    iconBg: Color,
    iconTint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    rotateIcon: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DropTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        shape = RoundedCornerShape(DropDimens.RadiusCard),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
        modifier =
            modifier
                .dropPressScale(interactionSource, pressedScale = 0.96f)
                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                ),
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
                                            colors.tileCornerWash,
                                            Color.Transparent,
                                        ),
                                    center = Offset(size.width * 0.95f, size.height * 0.1f),
                                    radius = size.width * 0.7f,
                                )
                        )
                    }
                    .padding(DropDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier.size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(iconBg)
                        .border(
                            1.dp,
                            if (colors.isBlackLime) colors.engineBoltBorder.copy(alpha = 0.45f)
                            else colors.border.copy(alpha = 0.6f),
                            RoundedCornerShape(14.dp),
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier =
                        Modifier.size(22.dp).let {
                            if (rotateIcon) it.rotate(-35f) else it
                        },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 18.sp,
                        ),
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier =
                        Modifier.size(28.dp)
                            .clip(CircleShape)
                            .background(colors.surface2),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeLiveTaskCard(
    task: Task,
    state: Task.State,
    totalActive: Int,
    onClick: () -> Unit,
    onOpenAll: () -> Unit,
) {
    val colors = DropTheme.colors
    val cardInteraction = remember { MutableInteractionSource() }
    val dl = state.downloadState
    val isRunning = dl is Running || dl is FetchingInfo || dl is Idle || dl is ReadyWithInfo
    val progress =
        when (dl) {
            is Running -> dl.progress
            is Canceled -> dl.progress ?: 0f
            else -> -1f
        }
    val pct = if (progress >= 0f) "${(progress.coerceIn(0f, 1f) * 100).toInt()}%" else "..."
    val animatedProgress by
        animateFloatAsState(
            targetValue = progress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 250),
            label = "home_live_progress",
        )

    Card(
        shape = RoundedCornerShape(DropDimens.RadiusCard),
        colors = CardDefaults.cardColors(containerColor = colors.darkSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        border = BorderStroke(DropDimens.CardBorderWidth, colors.darkSurfaceBorder),
        modifier =
            Modifier.fillMaxWidth()
                .dropPressScale(cardInteraction, pressedScale = 0.98f)
                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                .clickable(
                    interactionSource = cardInteraction,
                    indication = LocalIndication.current,
                    onClick = onClick,
                )
                .testTag("home_live_task_card"),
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
                                            colors.primary.copy(alpha = 0.14f),
                                            Color.Transparent,
                                        ),
                                    center = Offset(size.width * 0.9f, size.height * 0.15f),
                                    radius = size.width * 0.55f,
                                )
                        )
                    }
                    .padding(DropDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = state.viewState.title.ifBlank { task.url },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.onDarkSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isRunning) {
                            DropLivePulseDot(color = colors.primary, size = 5.5.dp)
                        }
                        Text(
                            text =
                                if (totalActive > 1) "$pct • +${totalActive - 1} ${stringResource(R.string.nav_downloads)}"
                                else (dl as? Running)?.progressText?.take(48)
                                    ?: stringResource(R.string.status_downloading),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.darkSurfaceMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.darkSurfaceElevated,
                    border = BorderStroke(1.dp, colors.darkSurfaceBorder),
                    modifier =
                        Modifier.clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenAll),
                ) {
                    Text(
                        text = pct,
                        style =
                            MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            if (progress < 0f) {
                LinearProgressIndicator(
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(DropDimens.DownloadProgressHeight)
                            .clip(RoundedCornerShape(3.dp)),
                    color = colors.primary,
                    trackColor = colors.darkSurfaceTrack,
                    strokeCap = StrokeCap.Round,
                )
            } else {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(DropDimens.DownloadProgressHeight)
                            .clip(RoundedCornerShape(3.dp)),
                    color = colors.primary,
                    trackColor = colors.darkSurfaceTrack,
                    strokeCap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun HomeRecentDownloadCard(
    info: DownloadedVideoInfo,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = DropTheme.colors
    val cardInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val sizeText = info.videoPath.getFileSize().let { if (it > 0) it.toFileSizeText() else "" }
    val extText = PlaybackRepository.extractExtension(info.videoPath).uppercase()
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
                )
                .testTag("home_recent_item_${info.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space14),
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
                if (info.thumbnailUrl.isNotBlank()) {
                    AsyncImageImpl(
                        model = info.thumbnailUrl,
                        contentDescription = info.videoTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = info.videoTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (extText.isNotBlank()) {
                        DropStatusChip(
                            text = extText,
                            containerColor = colors.primarySoft,
                            contentColor = colors.onPrimarySoft,
                        )
                    }
                    val sampleAuthor = stringResource(R.string.video_creator_sample_text)
                    val cleanAuthor =
                        info.videoAuthor
                            .takeIf { it.isNotBlank() && it != "NA" && it != sampleAuthor }
                            .orEmpty()
                    val meta =
                        listOf(sizeText, cleanAuthor)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                    Text(
                        text = meta.ifBlank { cleanAuthor },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
                        )
                        .testTag("home_recent_play_${info.id}"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.drop_action_play),
                        tint = colors.circleActionContent,
                        modifier = Modifier.size(20.dp),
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
    }
}
