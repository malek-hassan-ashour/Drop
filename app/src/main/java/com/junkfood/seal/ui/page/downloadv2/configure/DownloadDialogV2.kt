package com.junkfood.seal.ui.page.downloadv2.configure

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NewLabel
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.AsyncImageImpl
import com.junkfood.seal.ui.common.HapticFeedback.longPressHapticFeedback
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.motion.materialSharedAxisX
import com.junkfood.seal.ui.component.ButtonChip
import com.junkfood.seal.ui.component.DrawerSheetSubtitle
import com.junkfood.seal.ui.component.DropModalBottomSheet
import com.junkfood.seal.ui.component.DropModalBottomSheetM2Variant
import com.junkfood.seal.ui.component.OutlinedButtonWithIcon
import com.junkfood.seal.ui.component.SingleChoiceChip
import com.junkfood.seal.ui.component.SingleChoiceSegmentedButton
import com.junkfood.seal.ui.component.VideoFilterChip
import com.junkfood.seal.ui.page.command.TemplatePickerDialog
import com.junkfood.seal.ui.page.downloadv2.configure.ActionButton.Download
import com.junkfood.seal.ui.page.downloadv2.configure.ActionButton.FetchInfo
import com.junkfood.seal.ui.page.downloadv2.configure.ActionButton.StartTask
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SelectionState
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.Configure
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.Error
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.FormatSelection
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.InputUrl
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.SheetState.Loading
import com.junkfood.seal.ui.page.drop.ScheduleDownloadDialog
import com.junkfood.seal.ui.page.settings.command.CommandTemplateDialog
import com.junkfood.seal.ui.page.settings.format.AudioQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.format.VideoQuickSettingsDialog
import com.junkfood.seal.ui.page.settings.network.CookiesQuickSettingsDialog
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.FavoritesManager
import com.junkfood.seal.util.AUDIO_CONVERSION_FORMAT
import com.junkfood.seal.util.AUDIO_CONVERT
import com.junkfood.seal.util.AUDIO_FORMAT
import com.junkfood.seal.util.AUDIO_QUALITY
import com.junkfood.seal.util.COOKIES
import com.junkfood.seal.util.CUSTOM_COMMAND
import com.junkfood.seal.util.CookieVault
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.DownloadType
import com.junkfood.seal.util.DownloadType.Audio
import com.junkfood.seal.util.DownloadType.Command
import com.junkfood.seal.util.DownloadType.Playlist
import com.junkfood.seal.util.DownloadType.Video
import com.junkfood.seal.util.DownloadType.entries
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FORMAT_SELECTION
import com.junkfood.seal.util.PreferenceStrings
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.SUBTITLE
import com.junkfood.seal.util.TEMPLATE_ID
import com.junkfood.seal.util.THUMBNAIL
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.USE_CUSTOM_AUDIO_PRESET
import com.junkfood.seal.util.VIDEO_FORMAT
import com.junkfood.seal.util.VIDEO_QUALITY
import com.junkfood.seal.util.toDurationText
import com.junkfood.seal.util.toFileSizeText
import com.junkfood.seal.util.toHttpsUrl
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
private fun DownloadType.label(): String =
    stringResource(
        when (this) {
            Audio -> R.string.audio
            Video -> R.string.video
            Command -> R.string.commands
            Playlist -> R.string.playlist
        }
    )

val PreferencesMock = DownloadUtil.DownloadPreferences.EMPTY

data class Config(
    val downloadType: DownloadType? = PreferenceUtil.getDownloadType(),
    val typeEntries: List<DownloadType> =
        when (CUSTOM_COMMAND.getBoolean()) {
            true -> DownloadType.entries
            false -> DownloadType.entries - Command
        },
    val useFormatSelection: Boolean = FORMAT_SELECTION.getBoolean(),
    val savedLinks: Set<String> = PreferenceUtil.getSavedLinks(),
) {
    companion object {
        fun updatePreferences(newValue: Config, oldValue: Config) {
            with(newValue) {
                if (downloadType != oldValue.downloadType) {
                    downloadType?.let { PreferenceUtil.updateDownloadType(it) }
                }
                if (useFormatSelection != oldValue.useFormatSelection) {
                    FORMAT_SELECTION.updateBoolean(useFormatSelection)
                }
                if (savedLinks != oldValue.savedLinks) {
                    PreferenceUtil.updateSavedLinks(savedLinks)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadDialog(
    modifier: Modifier = Modifier,
    config: Config,
    sheetState: SheetState,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit,
    state: DownloadDialogViewModel.SheetState = InputUrl,
    onActionPost: (Action) -> Unit = {},
) {
    var showVideoPresetDialog by remember { mutableStateOf(false) }
    var showAudioPresetDialog by remember { mutableStateOf(false) }

    LimeGlassBottomSheet(
        sheetState = sheetState,
        onDismissRequest = { onActionPost(Action.HideSheet) },
    ) {
        DownloadDialogContent(
            modifier = modifier,
            state = state,
            config = config,
            preferences = preferences,
            onPreferencesUpdate = onPreferencesUpdate,
            onPresetEdit = { type ->
                when (type) {
                    Audio -> showAudioPresetDialog = true
                    Video -> showVideoPresetDialog = true
                    else -> {}
                }
            },
            onActionPost = onActionPost,
        )
    }

    if (showVideoPresetDialog) {
        var res by remember(preferences) { mutableIntStateOf(preferences.videoResolution) }
        var format by remember(preferences) { mutableIntStateOf(preferences.videoFormat) }

        VideoQuickSettingsDialog(
            videoResolution = res,
            videoFormatPreference = format,
            onResolutionSelect = { res = it },
            onFormatSelect = { format = it },
            onDismissRequest = { showVideoPresetDialog = false },
            onSave = {
                VIDEO_FORMAT.updateInt(format)
                VIDEO_QUALITY.updateInt(res)
                onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
            },
        )
    }

    if (showAudioPresetDialog) {
        var quality by remember(preferences) { mutableIntStateOf(preferences.audioQuality) }
        var customPreset by
            remember(preferences) { mutableStateOf(preferences.useCustomAudioPreset) }
        var conversionFmt by
            remember(preferences) { mutableIntStateOf(preferences.audioConvertFormat) }
        var convertAudio by remember(preferences) { mutableStateOf(preferences.convertAudio) }
        var preferredFormat by remember(preferences) { mutableIntStateOf(preferences.audioFormat) }

        AudioQuickSettingsDialog(
            modifier = Modifier,
            preferences = preferences,
            audioQuality = quality,
            onQualitySelect = { quality = it },
            useCustomAudioPreset = customPreset,
            onCustomPresetToggle = { customPreset = it },
            convertAudio = convertAudio,
            onConvertToggled = { convertAudio = it },
            conversionFormat = conversionFmt,
            onConversionSelect = { conversionFmt = it },
            preferredFormat = preferredFormat,
            onPreferredSelect = { preferredFormat = it },
            onDismissRequest = { showAudioPresetDialog = false },
            onSave = {
                AUDIO_QUALITY.updateInt(quality)
                USE_CUSTOM_AUDIO_PRESET.updateBoolean(customPreset)
                AUDIO_CONVERSION_FORMAT.updateInt(conversionFmt)
                AUDIO_CONVERT.updateBoolean(convertAudio)
                AUDIO_FORMAT.updateInt(preferredFormat)
                onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LimeGlassBottomSheet(
    sheetState: SheetState,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = DropTheme.colors
    val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    val glassGradient =
        Brush.verticalGradient(
            colors =
                listOf(
                    colors.sheetGlassTop.copy(alpha = 0.97f),
                    colors.sheetGlassMid.copy(alpha = 0.95f),
                    colors.sheetGlassBottom.copy(alpha = 0.96f),
                )
        )
    val borderBrush =
        Brush.verticalGradient(
            colors =
                listOf(
                    colors.sheetBorderTop,
                    colors.sheetBorderMid,
                    colors.sheetBorderBottom,
                )
        )

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = Color.Transparent,
        scrimColor = colors.darkSurface.copy(alpha = 0.46f),
        dragHandle = null,
        tonalElevation = 0.dp,
        contentWindowInsets = { WindowInsets(0) },
        properties = ModalBottomSheetDefaults.properties,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val maxSheetHeight = (maxHeight * 0.64f).coerceAtLeast(380.dp)
            Box(
                modifier =
                    Modifier.widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .heightIn(min = 300.dp, max = maxSheetHeight)
                        .shadow(
                            elevation = 20.dp,
                            shape = sheetShape,
                            ambientColor = colors.ctaShadow.copy(alpha = 0.28f),
                            spotColor = colors.darkSurface.copy(alpha = 0.24f),
                        )
                        .clip(sheetShape)
                        .background(glassGradient)
                        .drawBehind {
                            drawCircle(
                                brush =
                                    Brush.radialGradient(
                                        colors =
                                            listOf(
                                                colors.sheetGlowColor.copy(alpha = 0.30f),
                                                Color.Transparent,
                                            ),
                                        center = Offset(size.width * 0.85f, size.height * 0.14f),
                                        radius = size.width * 0.65f,
                                    ),
                                radius = size.width * 0.65f,
                                center = Offset(size.width * 0.85f, size.height * 0.14f),
                            )
                            drawCircle(
                                brush =
                                    Brush.radialGradient(
                                        colors =
                                            listOf(
                                                Color.White.copy(alpha = 0.55f),
                                                Color.Transparent,
                                            ),
                                        center = Offset(size.width * 0.15f, size.height * 0.08f),
                                        radius = size.width * 0.55f,
                                    ),
                                radius = size.width * 0.55f,
                                center = Offset(size.width * 0.15f, size.height * 0.08f),
                            )
                        }
                        .border(width = 1.25.dp, brush = borderBrush, shape = sheetShape)
            ) {
                Column(
                    modifier =
                        Modifier.fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp)
                ) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier.size(width = 42.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(colors.text.copy(alpha = 0.24f))
                        )
                    }
                    content()
                }
            }
        }
    }
}

@Composable
private fun ErrorPage(
    modifier: Modifier = Modifier,
    state: Error,
    onActionPost: (Action) -> Unit,
) {
    val colors = DropTheme.colors
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    val url =
        state.action.run {
            when (this) {
                is Action.ExtractMediaInfo -> url
                is Action.FetchFormats -> url
                is Action.FetchPlaylist -> url
                else -> ""
            }
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = colors.errorContainer,
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = colors.error,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        Text(
            text = stringResource(R.string.fetch_info_error_msg),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center,
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.9f)),
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 160.dp),
        ) {
            Text(
                text =
                    state.throwable.message?.let(com.junkfood.seal.util.SecretRedactor::redact)
                        ?: stringResource(R.string.unknown),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = colors.textSecondary,
                modifier =
                    Modifier.padding(14.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                maxLines = 20,
                overflow = TextOverflow.Clip,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { onActionPost(Action.HideSheet) },
                shape = CircleShape,
                border = BorderStroke(1.dp, colors.text.copy(alpha = 0.22f)),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White.copy(alpha = 0.78f),
                        contentColor = colors.text,
                    ),
                modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.cancel), fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = {
                    view.longPressHapticFeedback()
                    val safeReport =
                        com.junkfood.seal.util.SecretRedactor.redact(
                            App.getVersionReport() + "\nURL: ${url}\n${state.throwable.message}"
                        )
                    clipboardManager.setText(AnnotatedString(safeReport))
                    ToastUtil.makeToast(R.string.error_copied)
                },
                shape = CircleShape,
                border = BorderStroke(1.dp, colors.text.copy(alpha = 0.22f)),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White.copy(alpha = 0.78f),
                        contentColor = colors.text,
                    ),
                modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.copy_error_report), maxLines = 1)
            }

            Button(
                onClick = { onActionPost(state.action) },
                shape = CircleShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colors.text,
                        contentColor = Color.White,
                    ),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.drop_retry), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ColumnScope.DownloadDialogContent(
    modifier: Modifier = Modifier,
    state: DownloadDialogViewModel.SheetState,
    config: Config,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit,
    onPresetEdit: (DownloadType?) -> Unit,
    onActionPost: (Action) -> Unit,
) {
    AnimatedContent(
        modifier = modifier.fillMaxWidth().weight(1f, fill = false),
        targetState = state,
        contentKey = { target ->
            when (target) {
                is FormatSelection -> "format_${target.url}"
                is Configure -> "configure"
                is Error -> "error"
                is Loading -> "loading"
                InputUrl -> "input"
            }
        },
        label = "drop_sheet_state",
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(150))
        },
    ) { targetState ->
        when (targetState) {
            is FormatSelection -> {
                FormatSelectionSheetContent(
                    state = targetState,
                    preferences = preferences,
                    onActionPost = onActionPost,
                )
            }

            is Configure -> {
                check(targetState.urlList.isNotEmpty())
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (targetState.urlList.size == 1) {
                        ConfigurePage(
                            url = targetState.urlList.first(),
                            config = config,
                            preferences = preferences,
                            onPresetEdit = onPresetEdit,
                            onConfigSave = {
                                Config.updatePreferences(newValue = it, oldValue = config)
                            },
                            settingChips = {
                                AdditionalSettings(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    isQuickDownload = false,
                                    preference = preferences,
                                    selectedType = config.downloadType,
                                    targetUrl = targetState.urlList.first(),
                                    onProfileSelected = { profileId ->
                                        onPreferencesUpdate(preferences.copy(cookieProfileId = profileId))
                                    },
                                    onPreferenceUpdate = {
                                        onPreferencesUpdate(
                                            DownloadUtil.DownloadPreferences.createFromPreferences(
                                                cookieProfileId = preferences.cookieProfileId
                                            )
                                        )
                                    },
                                )
                            },
                            onActionPost = { onActionPost(it) },
                        )
                    } else {
                        ConfigurePagePlaylistVariant(
                            initialDownloadType = config.downloadType ?: Video,
                            preferences = preferences,
                            onPreferencesUpdate = onPreferencesUpdate,
                            onPresetEdit = onPresetEdit,
                            onDismissRequest = { onActionPost(Action.HideSheet) },
                        ) {
                            onActionPost(
                                Action.DownloadWithPreset(
                                    urlList = targetState.urlList,
                                    preferences = preferences.copy(extractAudio = it == Audio),
                                )
                            )
                        }
                    }
                }
            }

            is Error -> {
                ErrorPage(state = targetState, onActionPost = onActionPost)
            }

            is Loading -> {
                ExtractingLoadingView(url = targetState.url, onCancel = { onActionPost(Action.HideSheet) })
            }

            InputUrl -> {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
                    InputUrlPage(
                        config = config,
                        onConfigUpdate = { Config.updatePreferences(newValue = it, oldValue = config) },
                        onActionPost = onActionPost,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtractingLoadingView(
    url: String,
    onCancel: () -> Unit,
) {
    val colors = DropTheme.colors
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.88f),
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, Color.White),
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(34.dp),
                    color = colors.text,
                    trackColor = colors.primary.copy(alpha = 0.45f),
                    strokeWidth = 3.5.dp,
                )
            }
        }

        Text(
            text = stringResource(R.string.drop_sheet_extracting),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
            textAlign = TextAlign.Center,
        )

        if (url.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.88f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        OutlinedButton(
            onClick = onCancel,
            shape = CircleShape,
            border = BorderStroke(1.dp, colors.text.copy(alpha = 0.25f)),
            colors =
                ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White.copy(alpha = 0.82f),
                    contentColor = colors.text,
                ),
            modifier =
                Modifier.padding(top = 6.dp)
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 48.dp)
                    .testTag("sheet_loading_cancel_button"),
        ) {
            Text(stringResource(R.string.cancel), fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormatSelectionSheetContent(
    state: FormatSelection,
    preferences: DownloadUtil.DownloadPreferences,
    onActionPost: (Action) -> Unit,
) {
    val colors = DropTheme.colors
    val view = LocalView.current
    val catalog = state.catalog
    val videoInfo = state.videoInfo
    var showScheduleDialog by remember { mutableStateOf(false) }

    val selectedVideoOption =
        catalog.videoOptions.firstOrNull { it.id == state.selectedVideoOptionId }
            ?: catalog.videoOptions.firstOrNull()
    val selectedAudioOption =
        catalog.audioOptions.firstOrNull { it.id == state.selectedAudioOptionId }
            ?: catalog.audioOptions.firstOrNull()

    val canDownload =
        when (state.selectedMediaType) {
            MediaSelectionType.VIDEO -> selectedVideoOption != null
            MediaSelectionType.AUDIO -> selectedAudioOption != null
        }

    val selectedBadgeLabel =
        when (state.selectedMediaType) {
            MediaSelectionType.VIDEO -> selectedVideoOption?.label
            MediaSelectionType.AUDIO ->
                selectedAudioOption?.let { option ->
                    option.bitrateKbps?.let { "${option.formatLabel} ${it}k" } ?: option.formatLabel
                }
        }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Frosted White Media Summary Card
        MediaSummaryGlassCard(
            url = state.url,
            videoInfo = videoInfo,
        )

        // 2. Large Rounded Video vs Audio Selection Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val videoSummary =
                if (catalog.videoOptions.isEmpty()) {
                    stringResource(R.string.drop_unavailable)
                } else {
                    val topLabel = catalog.videoOptions.first().label
                    val countText =
                        stringResource(R.string.drop_sheet_formats_count, catalog.videoOptions.size)
                    "$topLabel • $countText"
                }

            MediaTypeGlassCard(
                modifier = Modifier.weight(1f).testTag("sheet_media_type_video"),
                title = stringResource(R.string.video),
                subtitle = videoSummary,
                icon = Icons.Rounded.Videocam,
                selected = state.selectedMediaType == MediaSelectionType.VIDEO,
                enabled = catalog.videoOptions.isNotEmpty(),
                onClick = {
                    view.slightHapticFeedback()
                    onActionPost(Action.SelectMediaType(MediaSelectionType.VIDEO))
                },
            )

            val audioSummary =
                when {
                    catalog.audioOptions.isEmpty() -> stringResource(R.string.drop_unavailable)
                    catalog.audioOptions.first().isFromMuxedFallback ->
                        stringResource(
                            R.string.drop_sheet_audio_from_source,
                            catalog.audioOptions.first().formatLabel,
                        )
                    else -> {
                        val topBitrate = catalog.audioOptions.first().bitrateLabel
                        val countText =
                            stringResource(
                                R.string.drop_sheet_formats_count,
                                catalog.audioOptions.size,
                            )
                        "$topBitrate • $countText"
                    }
                }

            MediaTypeGlassCard(
                modifier = Modifier.weight(1f).testTag("sheet_media_type_audio"),
                title = stringResource(R.string.audio),
                subtitle = audioSummary,
                icon = Icons.Outlined.MusicNote,
                selected = state.selectedMediaType == MediaSelectionType.AUDIO,
                enabled = catalog.audioOptions.isNotEmpty(),
                onClick = {
                    view.slightHapticFeedback()
                    onActionPost(Action.SelectMediaType(MediaSelectionType.AUDIO))
                },
            )
        }

        // 3. Scrollable Quality Pills Area
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedContent(
                targetState = state.selectedMediaType,
                label = "quality_options_switcher",
                transitionSpec = {
                    fadeIn(animationSpec = tween(180)) togetherWith
                        fadeOut(animationSpec = tween(120))
                },
            ) { mediaType ->
                when (mediaType) {
                    MediaSelectionType.VIDEO -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            QualitySectionHeader(
                                title = stringResource(R.string.drop_sheet_video_quality),
                                subtitle =
                                    stringResource(R.string.drop_sheet_select_before_download),
                            )

                            if (catalog.videoOptions.isEmpty()) {
                                EmptyFormatsBanner(
                                    message = stringResource(R.string.drop_sheet_no_video_formats)
                                )
                            } else {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    maxItemsInEachRow = 2,
                                ) {
                                    catalog.videoOptions.forEach { option ->
                                        val isSelected = option.id == selectedVideoOption?.id
                                        val pillTag =
                                            if (option.height > 0) {
                                                "video_quality_pill_${option.height}"
                                            } else {
                                                "video_quality_pill_${option.id}"
                                            }
                                        VideoQualityPill(
                                            modifier = Modifier.weight(1f).testTag(pillTag),
                                            option = option,
                                            selected = isSelected,
                                            onClick = {
                                                view.slightHapticFeedback()
                                                onActionPost(Action.SelectVideoQuality(option.id))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    MediaSelectionType.AUDIO -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            QualitySectionHeader(
                                title = stringResource(R.string.drop_sheet_audio_quality),
                                subtitle =
                                    stringResource(R.string.drop_sheet_select_before_download),
                            )

                            if (catalog.audioOptions.isEmpty()) {
                                EmptyFormatsBanner(
                                    message = stringResource(R.string.drop_sheet_no_audio_formats)
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    catalog.audioOptions.forEach { option ->
                                        val isSelected = option.id == selectedAudioOption?.id
                                        AudioQualityPill(
                                            modifier =
                                                Modifier.fillMaxWidth()
                                                    .testTag("audio_quality_pill_${option.id}"),
                                            option = option,
                                            selected = isSelected,
                                            onClick = {
                                                view.slightHapticFeedback()
                                                onActionPost(Action.SelectAudioQuality(option.id))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact optional glass toggles inside scroll area
            val hasSubtitles =
                videoInfo.subtitles.isNotEmpty() || videoInfo.automaticCaptions.isNotEmpty()
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (hasSubtitles) {
                    GlassOptionTogglePill(
                        label = stringResource(R.string.download_subtitles),
                        icon = Icons.Outlined.Subtitles,
                        selected = state.downloadSubtitles,
                        onClick = {
                            onActionPost(Action.ToggleSubtitles(!state.downloadSubtitles))
                        },
                    )
                }
                GlassOptionTogglePill(
                    label = stringResource(R.string.create_thumbnail),
                    icon = Icons.Outlined.Image,
                    selected = state.createThumbnail,
                    onClick = {
                        onActionPost(Action.ToggleThumbnail(!state.createThumbnail))
                    },
                )
                GlassOptionTogglePill(
                    label = stringResource(R.string.drop_schedule_download),
                    icon = Icons.Outlined.Schedule,
                    selected = false,
                    onClick = { showScheduleDialog = true },
                )
            }
        }

        // 4. Pinned Bottom Action Bar (Always visible; starts download ONLY on explicit click)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { onActionPost(Action.HideSheet) },
                shape = CircleShape,
                border = BorderStroke(1.dp, colors.text.copy(alpha = 0.22f)),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White.copy(alpha = 0.80f),
                        contentColor = colors.text,
                    ),
                modifier =
                    Modifier.minimumInteractiveComponentSize()
                        .heightIn(min = 52.dp)
                        .testTag("sheet_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.cancel),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            Button(
                onClick = {
                    view.slightHapticFeedback()
                    onActionPost(Action.ConfirmFormatDownload(preferences))
                },
                enabled = canDownload,
                shape = CircleShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colors.text,
                        contentColor = Color.White,
                        disabledContainerColor = colors.text.copy(alpha = 0.35f),
                        disabledContentColor = Color.White.copy(alpha = 0.7f),
                    ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                modifier =
                    Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 52.dp)
                        .testTag("sheet_download_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.download),
                        style =
                            MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                    )
                    if (!selectedBadgeLabel.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = colors.primary,
                            contentColor = colors.onPrimary,
                        ) {
                            Text(
                                text = selectedBadgeLabel,
                                style =
                                    MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showScheduleDialog) {
        ScheduleDownloadDialog(
            initialUrl = state.url,
            initialTitle = videoInfo.title,
            initialExtractAudio = state.selectedMediaType == MediaSelectionType.AUDIO,
            onDismiss = { showScheduleDialog = false },
            onScheduled = { onActionPost(Action.HideSheet) },
        )
    }
}

@Composable
private fun MediaSummaryGlassCard(
    url: String,
    videoInfo: com.junkfood.seal.util.VideoInfo,
) {
    val colors = DropTheme.colors
    val durationSec = videoInfo.duration?.roundToInt() ?: 0
    val subtitleText =
        listOfNotNull(
            videoInfo.uploader?.takeIf { it.isNotBlank() },
            videoInfo.extractorKey.takeIf { it.isNotBlank() },
        ).joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.94f)),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(width = 88.dp, height = 58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.primarySoft),
                contentAlignment = Alignment.Center,
            ) {
                val thumbUrl = videoInfo.thumbnail.toHttpsUrl()
                if (thumbUrl.isNotBlank()) {
                    AsyncImageImpl(
                        model = thumbUrl,
                        contentDescription = videoInfo.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = colors.accentLimeDeep,
                        modifier = Modifier.size(26.dp),
                    )
                }
                if (durationSec > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.darkSurface.copy(alpha = 0.82f),
                        modifier =
                            Modifier.align(Alignment.BottomEnd).padding(4.dp),
                    ) {
                        Text(
                            text = durationSec.toDurationText(),
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = videoInfo.title.ifBlank { url },
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 18.sp,
                        ),
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (subtitleText.isNotBlank()) {
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = colors.primary,
                        contentColor = colors.onPrimary,
                    ) {
                        Text(
                            text = stringResource(R.string.drop_sheet_extracted_badge),
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            val favorites by FavoritesManager.favoritesFlow.collectAsStateWithLifecycle()
            val isFav = remember(url, favorites) { FavoritesManager.isFavorite(url) }
            androidx.compose.material3.IconButton(
                onClick = {
                    val added = FavoritesManager.toggleFavorite(url, videoInfo.title)
                    ToastUtil.makeToast(
                        if (added) R.string.drop_favorites_added else R.string.drop_favorites_removed
                    )
                },
                modifier = Modifier.size(40.dp).testTag("sheet_favorite_button"),
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription =
                        if (isFav) stringResource(R.string.drop_favorites_remove)
                        else stringResource(R.string.drop_favorites_save),
                    tint = if (isFav) colors.accentLimeDeep else colors.textSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun MediaTypeGlassCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = DropTheme.colors
    val containerColor by
        animateColorAsState(
            targetValue =
                when {
                    !enabled -> Color.White.copy(alpha = 0.45f)
                    selected -> colors.text
                    else -> Color.White.copy(alpha = 0.84f)
                },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "media_card_bg",
        )
    val titleColor by
        animateColorAsState(
            targetValue = if (selected && enabled) Color.White else colors.text,
            label = "media_card_title",
        )
    val subtitleColor by
        animateColorAsState(
            targetValue =
                if (selected && enabled) Color.White.copy(alpha = 0.78f) else colors.textSecondary,
            label = "media_card_subtitle",
        )
    val scale by
        animateFloatAsState(
            targetValue = if (selected && enabled) 1.0f else 0.985f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
            label = "media_card_scale",
        )

    Surface(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        shadowElevation = if (selected && enabled) 6.dp else 2.dp,
        border =
            BorderStroke(
                width = if (selected && enabled) 1.5.dp else 1.dp,
                color =
                    if (selected && enabled) colors.primary.copy(alpha = 0.9f)
                    else Color.White.copy(alpha = 0.92f),
            ),
        modifier =
            modifier
                .scale(scale)
                .minimumInteractiveComponentSize()
                .heightIn(min = 72.dp)
                .alpha(if (enabled) 1f else 0.55f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (selected && enabled) colors.primary else colors.primarySoft,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected && enabled) colors.onPrimary else colors.accentLimeDeep,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = titleColor,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QualitySectionHeader(
    title: String,
    subtitle: String,
) {
    val colors = DropTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.text,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VideoQualityPill(
    modifier: Modifier = Modifier,
    option: VideoQualityOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = DropTheme.colors
    val containerColor by
        animateColorAsState(
            targetValue = if (selected) colors.text else Color.White.copy(alpha = 0.86f),
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "video_pill_bg",
        )
    val primaryTextColor by
        animateColorAsState(
            targetValue = if (selected) Color.White else colors.text,
            label = "video_pill_text",
        )
    val secondaryTextColor by
        animateColorAsState(
            targetValue =
                if (selected) Color.White.copy(alpha = 0.76f) else colors.textSecondary,
            label = "video_pill_subtext",
        )
    val scale by
        animateFloatAsState(
            targetValue = if (selected) 1.015f else 1f,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
            label = "video_pill_scale",
        )

    val sizeText = option.estimatedSizeBytes?.toFileSizeText()
    val metaText =
        listOfNotNull(
            option.containerLabel,
            option.fpsLabel,
            sizeText,
        ).joinToString(" • ")

    Surface(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        shadowElevation = if (selected) 5.dp else 1.5.dp,
        border =
            BorderStroke(
                width = if (selected) 1.5.dp else 1.dp,
                color =
                    if (selected) colors.primary
                    else Color.White.copy(alpha = 0.92f),
            ),
        modifier = modifier.scale(scale).minimumInteractiveComponentSize().heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectionDotIndicator(selected = selected)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.label,
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold
                        ),
                    color = primaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = secondaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (option.isBest) {
                BestBadgePill(selected = selected)
            }
        }
    }
}

@Composable
private fun AudioQualityPill(
    modifier: Modifier = Modifier,
    option: AudioQualityOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = DropTheme.colors
    val containerColor by
        animateColorAsState(
            targetValue = if (selected) colors.text else Color.White.copy(alpha = 0.86f),
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "audio_pill_bg",
        )
    val primaryTextColor by
        animateColorAsState(
            targetValue = if (selected) Color.White else colors.text,
            label = "audio_pill_text",
        )
    val secondaryTextColor by
        animateColorAsState(
            targetValue =
                if (selected) Color.White.copy(alpha = 0.76f) else colors.textSecondary,
            label = "audio_pill_subtext",
        )
    val scale by
        animateFloatAsState(
            targetValue = if (selected) 1.01f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
            label = "audio_pill_scale",
        )

    val sizeText = option.estimatedSizeBytes?.toFileSizeText()
    val metaLine =
        listOfNotNull(
            option.codecLabel.takeIf { it.isNotBlank() && !it.equals(option.formatLabel, true) },
            sizeText,
        ).joinToString(" • ")

    Surface(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        shadowElevation = if (selected) 5.dp else 1.5.dp,
        border =
            BorderStroke(
                width = if (selected) 1.5.dp else 1.dp,
                color =
                    if (selected) colors.primary
                    else Color.White.copy(alpha = 0.92f),
            ),
        modifier = modifier.scale(scale).minimumInteractiveComponentSize().heightIn(min = 54.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SelectionDotIndicator(selected = selected)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${option.formatLabel} • ${option.bitrateLabel}",
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                    color = primaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (option.isBest) {
                BestBadgePill(selected = selected)
            }
        }
    }
}

@Composable
private fun SelectionDotIndicator(selected: Boolean) {
    val colors = DropTheme.colors
    Surface(
        shape = CircleShape,
        color = if (selected) colors.primary else colors.surface2,
        border =
            if (selected) null
            else BorderStroke(1.25.dp, colors.text.copy(alpha = 0.2f)),
        modifier = Modifier.size(20.dp),
    ) {
        if (selected) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun BestBadgePill(selected: Boolean) {
    val colors = DropTheme.colors
    Surface(
        shape = CircleShape,
        color = if (selected) colors.primary else colors.text,
        contentColor = if (selected) colors.onPrimary else colors.primary,
    ) {
        Text(
            text = stringResource(R.string.drop_sheet_best),
            style =
                MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun GlassOptionTogglePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = DropTheme.colors
    Surface(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) colors.text else Color.White.copy(alpha = 0.78f),
        border =
            BorderStroke(
                width = 1.dp,
                color = if (selected) colors.primary else Color.White.copy(alpha = 0.9f),
            ),
        modifier = Modifier.minimumInteractiveComponentSize().heightIn(min = 38.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.primary else colors.text,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style =
                    MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                color = if (selected) Color.White else colors.text,
            )
        }
    }
}

@Composable
private fun EmptyFormatsBanner(message: String) {
    val colors = DropTheme.colors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.9f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
private fun ErrorPreview() {
    DropTheme {
        LimeGlassBottomSheet(
            onDismissRequest = {},
            sheetState =
                with(LocalDensity.current) {
                    SheetState(
                        initialValue = SheetValue.Expanded,
                        skipPartiallyExpanded = true,
                        velocityThreshold = { 56.dp.toPx() },
                        positionalThreshold = { 125.dp.toPx() },
                    )
                },
        ) {
            ErrorPage(
                state =
                    Error(
                        action =
                            Action.ExtractMediaInfo(
                                url = "https://example.com/video",
                                preferences = PreferencesMock,
                            ),
                        throwable = Exception("Not good"),
                    ),
                onActionPost = {},
            )
        }
    }
}

@Composable
fun FormatPage(
    modifier: Modifier = Modifier,
    state: SelectionState.FormatSelection,
    onDismissRequest: () -> Unit,
) {
    val sheetState =
        androidx.compose.material.rememberModalBottomSheetState(
            initialValue = ModalBottomSheetValue.Hidden,
            skipHalfExpanded = true,
        )

    LaunchedEffect(state) { sheetState.show() }
    val scope = rememberCoroutineScope()
    BackHandler { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismissRequest() } }

    DropModalBottomSheetM2Variant(sheetState = sheetState, sheetGesturesEnabled = false) {
        FormatPage(
            modifier = modifier,
            videoInfo = state.info,
            onNavigateBack = {
                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismissRequest() }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigurePagePreview() {
    DropTheme {
        DropModalBottomSheet(
            sheetState =
                with(LocalDensity.current) {
                    SheetState(
                        initialValue = SheetValue.Expanded,
                        skipPartiallyExpanded = true,
                        velocityThreshold = { 56.dp.toPx() },
                        positionalThreshold = { 125.dp.toPx() },
                    )
                },
            onDismissRequest = {},
            contentPadding = PaddingValues(),
        ) {
            ConfigurePage(
                config =
                    Config(
                        downloadType = Audio,
                        useFormatSelection = true,
                        typeEntries = entries - Command,
                    ),
                preferences = PreferencesMock,
                onConfigSave = {},
                settingChips = {},
            ) {}
        }
    }
}

@Composable
private fun ConfigurePage(
    modifier: Modifier = Modifier,
    url: String = "",
    config: Config,
    preferences: DownloadUtil.DownloadPreferences,
    settingChips: @Composable () -> Unit,
    onPresetEdit: (DownloadType?) -> Unit = {},
    onConfigSave: (Config) -> Unit,
    onActionPost: (Action) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var selectedType by remember(config) { mutableStateOf(config.downloadType) }
    var useFormatSelection by remember(config) { mutableStateOf(config.useFormatSelection) }
    val canProceed = selectedType in config.typeEntries

    var showTemplateSelectionDialog by remember { mutableStateOf(false) }
    var showTemplateCreatorDialog by remember { mutableStateOf(false) }
    var showTemplateEditorDialog by remember { mutableStateOf(false) }
    val template by
        remember(showTemplateCreatorDialog, showTemplateSelectionDialog, showTemplateEditorDialog) {
            mutableStateOf(PreferenceUtil.getTemplate())
        }

    LaunchedEffect(selectedType) {
        if (selectedType == Playlist) {
            useFormatSelection = false
        }
    }

    Column {
        Column(modifier = modifier.padding(horizontal = 20.dp)) {
            Header(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                title = stringResource(R.string.settings_before_download),
                icon = Icons.Outlined.DoneAll,
            )
            DrawerSheetSubtitle(
                text = stringResource(id = R.string.download_type),
                color = DropTheme.colors.text,
            )
            DownloadTypeSelectionGroup(
                typeEntries = config.typeEntries,
                selectedType = selectedType,
                onSelect = { selectedType = it },
            )
            Column(modifier = Modifier.animateContentSize()) {
                if (selectedType != Command) {
                    DrawerSheetSubtitle(
                        text = stringResource(id = R.string.format_selection),
                        color = DropTheme.colors.text,
                        modifier = Modifier,
                    )
                    Preset(
                        modifier = Modifier,
                        preference = preferences,
                        selected = !useFormatSelection,
                        downloadType = selectedType,
                        onClick = { useFormatSelection = false },
                        showEditIcon = !useFormatSelection && selectedType != Playlist,
                        onEdit = { onPresetEdit(selectedType) },
                    )
                    Custom(
                        selected = useFormatSelection,
                        enabled = selectedType != Playlist,
                        onClick = { useFormatSelection = true },
                    )
                } else {
                    if (showTemplateSelectionDialog) {
                        TemplatePickerDialog { showTemplateSelectionDialog = false }
                    }
                    if (showTemplateCreatorDialog) {
                        CommandTemplateDialog(
                            onDismissRequest = { showTemplateCreatorDialog = false },
                            confirmationCallback = { scope.launch { TEMPLATE_ID.updateInt(it) } },
                        )
                    }
                    if (showTemplateEditorDialog) {
                        CommandTemplateDialog(
                            commandTemplate = template,
                            onDismissRequest = { showTemplateEditorDialog = false },
                        )
                    }
                    DrawerSheetSubtitle(
                        text = stringResource(id = R.string.template_selection),
                        color = DropTheme.colors.text,
                        modifier = Modifier,
                    )
                    LazyRow(modifier = Modifier) {
                        item {
                            ButtonChip(
                                icon = Icons.Outlined.Code,
                                label = template.name,
                                onClick = { showTemplateSelectionDialog = true },
                            )
                        }
                        item {
                            ButtonChip(
                                icon = Icons.Outlined.NewLabel,
                                label = stringResource(id = R.string.new_template),
                                onClick = { showTemplateCreatorDialog = true },
                            )
                        }
                        item {
                            ButtonChip(
                                icon = Icons.Outlined.Edit,
                                label = stringResource(id = R.string.edit_template, template.name),
                                onClick = { showTemplateEditorDialog = true },
                            )
                        }
                    }
                }
            }
        }
        var expanded by remember { mutableStateOf(false) }
        ExpandableTitle(expanded = expanded, onClick = { expanded = true }) { settingChips() }

        ActionButtons(
            modifier = Modifier.padding(horizontal = 20.dp),
            canProceed = canProceed,
            selectedType = selectedType,
            useFormatSelection = useFormatSelection,
            onCancel = { onActionPost(Action.HideSheet) },
            onDownload = {
                onConfigSave(
                    config.copy(
                        useFormatSelection = useFormatSelection,
                        downloadType = selectedType,
                    )
                )
                onActionPost(
                    Action.DownloadWithPreset(
                        urlList = listOf(url),
                        preferences = preferences.copy(extractAudio = selectedType == Audio),
                    )
                )
            },
            onFetchInfo = {
                onConfigSave(
                    config.copy(
                        useFormatSelection = useFormatSelection,
                        downloadType = selectedType,
                    )
                )
                if (selectedType == Playlist) {
                    onActionPost(Action.FetchPlaylist(url = url, preferences = preferences))
                } else {
                    onActionPost(
                        Action.FetchFormats(
                            url = url,
                            audioOnly = selectedType == Audio,
                            preferences = preferences,
                        )
                    )
                }
            },
            onTaskStart = {
                onConfigSave(
                    config.copy(
                        useFormatSelection = useFormatSelection,
                        downloadType = selectedType,
                    )
                )
                onActionPost(
                    Action.RunCommand(url = url, template = template, preferences = preferences)
                )
            },
        )
    }
}

@Composable
fun ConfigurePagePlaylistVariant(
    modifier: Modifier = Modifier,
    initialDownloadType: DownloadType,
    preferences: DownloadUtil.DownloadPreferences,
    onPreferencesUpdate: (DownloadUtil.DownloadPreferences) -> Unit,
    onPresetEdit: (DownloadType?) -> Unit = {},
    onDismissRequest: () -> Unit,
    onDownload: (DownloadType) -> Unit,
) {
    var selectedType by remember(initialDownloadType) { mutableStateOf(initialDownloadType) }

    Column {
        Column(modifier = modifier.padding(horizontal = 20.dp)) {
            Header(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                title = stringResource(R.string.settings_before_download),
                icon = Icons.Outlined.DoneAll,
            )
            DrawerSheetSubtitle(
                text = stringResource(id = R.string.download_type),
                color = DropTheme.colors.text,
            )
            DownloadTypeSelectionGroup(
                typeEntries = listOf(Video, Audio),
                selectedType = selectedType,
                onSelect = { selectedType = it },
            )
            DrawerSheetSubtitle(
                text = stringResource(id = R.string.format_selection),
                color = DropTheme.colors.text,
                modifier = Modifier,
            )
            Preset(
                modifier = Modifier,
                preference = preferences,
                selected = true,
                downloadType = selectedType,
                onClick = { onPresetEdit(selectedType) },
                showEditIcon = true,
                onEdit = { onPresetEdit(selectedType) },
            )
        }
        var expanded by remember { mutableStateOf(false) }
        ExpandableTitle(expanded = expanded, onClick = { expanded = true }) {
            AdditionalSettings(
                modifier = Modifier.padding(horizontal = 16.dp),
                isQuickDownload = false,
                preference = preferences,
                selectedType = selectedType,
                onPreferenceUpdate = {
                    onPreferencesUpdate(DownloadUtil.DownloadPreferences.createFromPreferences())
                },
            )
        }

        ActionButtons(
            modifier = Modifier.padding(horizontal = 20.dp),
            canProceed = true,
            selectedType = selectedType,
            useFormatSelection = false,
            onCancel = onDismissRequest,
            onDownload = {
                onDownload(selectedType)
                onDismissRequest()
            },
            onFetchInfo = { throw IllegalStateException() },
            onTaskStart = { throw IllegalStateException() },
        )
    }
}

@Composable
private fun AdditionalSettings(
    modifier: Modifier = Modifier,
    isQuickDownload: Boolean,
    selectedType: DownloadType?,
    preference: DownloadUtil.DownloadPreferences,
    targetUrl: String = "",
    onProfileSelected: ((Int?) -> Unit)? = null,
    onNavigateToCookieGeneratorPage: (String) -> Unit = {},
    onPreferenceUpdate: () -> Unit,
) {
    val cookiesProfiles by DatabaseUtil.getCookiesFlow().collectAsStateWithLifecycle(emptyList())
    val vaultMeta by CookieVault.metaFlow.collectAsStateWithLifecycle()
    var showCookiesDialog by rememberSaveable { mutableStateOf(false) }

    with(preference) {
        Row(modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            if (cookiesProfiles.isNotEmpty()) {
                VideoFilterChip(
                    selected = preference.cookies,
                    onClick = {
                        if (isQuickDownload) {
                            COOKIES.updateBoolean(!cookies)
                            onPreferenceUpdate()
                        } else {
                            showCookiesDialog = true
                        }
                    },
                    label = stringResource(id = R.string.cookies),
                )
            }

            VideoFilterChip(
                selected = downloadSubtitle,
                enabled = selectedType != Command,
                onClick = {
                    SUBTITLE.updateBoolean(!downloadSubtitle)
                    onPreferenceUpdate()
                },
                label = stringResource(id = R.string.download_subtitles),
            )
            VideoFilterChip(
                selected = createThumbnail,
                enabled = selectedType != Command,
                onClick = {
                    THUMBNAIL.updateBoolean(!createThumbnail)
                    onPreferenceUpdate()
                },
                label = stringResource(R.string.create_thumbnail),
            )
        }

        if (showCookiesDialog && cookiesProfiles.isNotEmpty()) {
            CookiesQuickSettingsDialog(
                onDismissRequest = { showCookiesDialog = false },
                onConfirm = {},
                cookieProfiles = cookiesProfiles,
                onCookieProfileClicked = { onNavigateToCookieGeneratorPage(it.url) },
                isCookiesEnabled = cookies,
                onCookiesToggled = {
                    COOKIES.updateBoolean(!cookies)
                    onPreferenceUpdate()
                },
                targetUrl = targetUrl,
                selectedProfileId = preference.cookieProfileId,
                onProfileSelected = onProfileSelected,
                vaultMeta = vaultMeta,
            )
        }
    }
}

@Composable
fun ExpandableTitle(
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column {
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = Dp.Hairline, modifier = Modifier.padding(horizontal = 20.dp))
        Column(
            modifier =
                modifier
                    .clickable(
                        onClick = onClick,
                        onClickLabel = stringResource(R.string.show_more_actions),
                        enabled = !expanded,
                    )
                    .padding(top = 12.dp, bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.width(24.dp))
                Text(
                    text = stringResource(R.string.additional_settings),
                    style = MaterialTheme.typography.labelLarge,
                    color = DropTheme.colors.text,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (!expanded) {
                    Icon(
                        imageVector = Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = DropTheme.colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(32.dp))
                }
            }
            AnimatedVisibility(expanded) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    content()
                }
            }
        }
    }
}

@Composable
private fun SingleChoiceItem(
    modifier: Modifier = Modifier,
    title: String,
    desc: String,
    selected: Boolean,
    icon: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    val colors = DropTheme.colors
    val corner by
        animateDpAsState(
            if (selected) 24.dp else 16.dp,
            animationSpec =
                spring(
                    stiffness = Spring.StiffnessMedium,
                    visibilityThreshold = Dp.VisibilityThreshold,
                ),
            label = "",
        )
    val color by
        animateColorAsState(
            if (selected) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.72f),
            label = "",
        )

    Surface(
        selected = selected,
        onClick = onClick,
        color = color,
        shape = RoundedCornerShape(corner),
        border =
            BorderStroke(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.text else Color.White.copy(alpha = 0.9f),
            ),
        modifier = modifier.padding(vertical = 4.dp).run { if (!enabled) alpha(0.32f) else this },
        enabled = enabled,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    icon?.invoke()
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                    )
                }
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 32.dp),
                )
            }
            action?.invoke()
        }
    }
}

@Composable
internal fun Header(modifier: Modifier = Modifier, icon: ImageVector, title: String) {
    Column(modifier = modifier) {
        Icon(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            imageVector = icon,
            contentDescription = null,
            tint = DropTheme.colors.text,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = DropTheme.colors.text,
            modifier =
                Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp, bottom = 8.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DownloadTypeSelectionGroup(
    modifier: Modifier = Modifier,
    typeEntries: List<DownloadType>,
    selectedType: DownloadType?,
    onSelect: (DownloadType) -> Unit,
) {
    val typeCount = typeEntries.size
    if (typeCount == DownloadType.entries.size) {
        LazyRow(modifier = modifier) {
            items(typeEntries) { type ->
                SingleChoiceChip(
                    selected = selectedType == type,
                    label = type.label(),
                    onClick = { onSelect(type) },
                )
            }
        }
    } else {
        SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
            typeEntries.forEachIndexed { index, type ->
                SingleChoiceSegmentedButton(
                    selected = selectedType == type,
                    onClick = { onSelect(type) },
                    shape = SegmentedButtonDefaults.itemShape(index, typeCount),
                ) {
                    Text(text = type.label())
                }
            }
        }
    }
}

@Composable
private fun Preset(
    modifier: Modifier = Modifier,
    preference: DownloadUtil.DownloadPreferences,
    downloadType: DownloadType?,
    selected: Boolean,
    showEditIcon: Boolean,
    onEdit: () -> Unit,
    onClick: () -> Unit,
) {
    val description =
        when (downloadType) {
            Audio -> PreferenceStrings.getAudioPresetText(preference)
            Video -> PreferenceStrings.getVideoPresetText(preference)
            Playlist -> stringResource(R.string.preset_format_selection_desc)
            else -> ""
        }

    SingleChoiceItem(
        modifier = modifier,
        title = stringResource(R.string.preset),
        desc = description,
        icon = {
            Crossfade(selected, animationSpec = spring(stiffness = Spring.StiffnessMedium)) {
                if (it) {
                    Icon(
                        imageVector = Icons.Filled.SettingsSuggest,
                        contentDescription = null,
                        tint = DropTheme.colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.SettingsSuggest,
                        contentDescription = null,
                        tint = DropTheme.colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        selected = selected,
        action = {
            Crossfade(showEditIcon, animationSpec = spring(stiffness = Spring.StiffnessMedium)) {
                if (it) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.edit),
                        tint = DropTheme.colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        onClick = {
            if (showEditIcon) onEdit() else onClick()
        },
    )
}

@Composable
private fun Custom(
    modifier: Modifier = Modifier,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    SingleChoiceItem(
        modifier = modifier,
        title = stringResource(R.string.custom),
        desc = stringResource(R.string.custom_format_selection_desc),
        icon = {
            Crossfade(selected, animationSpec = spring(stiffness = Spring.StiffnessMedium)) {
                if (it) {
                    Icon(
                        imageVector = Icons.Filled.VideoFile,
                        contentDescription = null,
                        tint = DropTheme.colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.VideoFile,
                        contentDescription = null,
                        tint = DropTheme.colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        selected = selected,
        enabled = enabled,
        onClick = onClick,
    )
}

private enum class ActionButton {
    FetchInfo,
    Download,
    StartTask,
}

@Composable
private fun ActionButton.Icon() {
    Icon(
        imageVector =
            when (this) {
                FetchInfo -> Icons.AutoMirrored.Filled.ArrowForward
                Download -> Icons.Outlined.FileDownload
                StartTask -> Icons.Filled.DownloadDone
            },
        contentDescription = null,
        modifier = Modifier.size(18.dp),
    )
}

@Composable
private fun ActionButton.Label() {
    Text(
        stringResource(
            when (this) {
                FetchInfo -> R.string.proceed
                Download -> R.string.download
                StartTask -> R.string.start
            }
        ),
        modifier = Modifier.padding(start = 8.dp),
    )
}

@Composable
private fun ActionButtons(
    modifier: Modifier = Modifier,
    canProceed: Boolean,
    selectedType: DownloadType?,
    useFormatSelection: Boolean,
    onCancel: () -> Unit,
    onFetchInfo: () -> Unit,
    onDownload: () -> Unit,
    onTaskStart: () -> Unit,
) {
    val action =
        if (selectedType == Command) {
            StartTask
        } else if (selectedType == Playlist || useFormatSelection) {
            FetchInfo
        } else {
            Download
        }

    val state = rememberLazyListState()
    LazyRow(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.End,
        state = state,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item {
            OutlinedButtonWithIcon(
                modifier = Modifier.padding(horizontal = 12.dp),
                onClick = onCancel,
                icon = Icons.Outlined.Cancel,
                text = stringResource(R.string.cancel),
            )
        }
        item {
            Button(
                modifier = Modifier,
                onClick = {
                    when (action) {
                        FetchInfo -> onFetchInfo()
                        Download -> onDownload()
                        StartTask -> onTaskStart()
                    }
                },
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = DropTheme.colors.text,
                        contentColor = Color.White,
                    ),
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                enabled = canProceed,
            ) {
                AnimatedContent(
                    targetState = action,
                    label = "",
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(220, delayMillis = 90))).togetherWith(
                            fadeOut(animationSpec = tween(90))
                        )
                    },
                ) { action ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        action.Icon()
                        action.Label()
                    }
                }
            }
        }
    }
}
