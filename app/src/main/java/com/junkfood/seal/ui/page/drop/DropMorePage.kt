package com.junkfood.seal.ui.page.drop

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SettingsApplications
import androidx.compose.material.icons.outlined.SignalWifi4Bar
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.ViewComfy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.ui.common.LocalDropThemeStyle
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.ui.theme.DropThemeStyle
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.MAX_CONCURRENT_DOWNLOADS
import com.junkfood.seal.util.ManualCheckOutcome
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.SMART_RETRY_ENABLED
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.UpdateManager
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.YT_DLP_VERSION
import com.yausername.youtubedl_android.YoutubeDL
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import com.junkfood.seal.util.NotificationUtil
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@Composable
fun DropMorePage(
    onNavigateTo: (String) -> Unit,
    onNavigateBack: () -> Unit = { onNavigateTo(Route.HOME) },
    downloader: DownloaderV2 = koinInject(),
) {
    val colors = DropTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var maxConcurrent by remember { mutableIntStateOf(PreferenceUtil.getMaxConcurrentDownloads()) }
    var smartRetry by remember { mutableStateOf(SMART_RETRY_ENABLED.getBoolean(true)) }
    var ytdlpVersion by remember { mutableStateOf(YT_DLP_VERSION.getString()) }
    var isUpdatingYtdlp by remember { mutableStateOf(false) }
    var showMorePreferences by remember { mutableStateOf(false) }
    var showSoundDialog by remember { mutableStateOf(false) }
    var showBatteryDialog by remember { mutableStateOf(false) }
    var soundRefreshKey by remember { mutableIntStateOf(0) }
    var engineReady by remember { mutableStateOf(App.isEngineInitialized) }
    val manualUpdateState by UpdateManager.manualState.collectAsStateWithLifecycle()
    val soundSummary = rememberCompletionSoundSummary(soundRefreshKey)
    val notificationsEnabled = remember(soundRefreshKey) { NotificationUtil.areNotificationsEnabled() }
    val powerManager = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var isIgnoringBattery by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
            } else {
                true
            }
        )
    }
    val batterySettingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                isIgnoringBattery =
                    powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
            }
        }

    LaunchedEffect(Unit) {
        if (!engineReady) {
            runCatching { App.ensureEngineInitialized() }
            engineReady = App.isEngineInitialized
        }
    }

    val versionName = UpdateUtil.getInstalledVersionName(context)

    Box(modifier = Modifier.fillMaxSize().background(colors.bg), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            DropCenteredBackTopBar(
                title = stringResource(R.string.settings),
                onBack = onNavigateBack,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = DropDimens.Space16,
                        end = DropDimens.Space16,
                        top = 6.dp,
                        bottom = dropNavBarBottomPadding(),
                    ),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space14),
            ) {
                // Hero App Identity Card (Screen 5 top card)
                item {
                    DropStaggeredReveal(index = 0) {
                    val heroInteraction = remember { MutableInteractionSource() }
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.softBorderAccent),
                        modifier =
                            Modifier.fillMaxWidth()
                                .dropPressScale(heroInteraction, pressedScale = 0.98f)
                                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                                .clickable(
                                    interactionSource = heroInteraction,
                                    indication = LocalIndication.current,
                                ) { onNavigateTo(Route.ABOUT) }
                                .testTag("settings_hero_card"),
                    ) {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(colors.surface, colors.engineCardEnd)
                                        )
                                    )
                                    .drawBehind {
                                        drawCircle(
                                            brush =
                                                Brush.radialGradient(
                                                    colors =
                                                        listOf(
                                                            colors.primary.copy(alpha = 0.18f),
                                                            Color.Transparent,
                                                        ),
                                                    center = Offset(size.width * 0.92f, size.height * 0.15f),
                                                    radius = size.width * 0.5f,
                                                )
                                        )
                                    }
                                    .padding(DropDimens.Space16),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            DropLogoBadge(size = 64.dp, cornerRadius = 18.dp)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.drop_app_full_name),
                                    style =
                                        MaterialTheme.typography.titleLarge.copy(
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    color = colors.text,
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.primarySoft,
                                    border =
                                        BorderStroke(
                                            DropDimens.CardBorderWidth,
                                            colors.softBorderAccent,
                                        ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (engineReady) {
                                            DropLivePulseDot(color = colors.limeStroke, size = 5.5.dp)
                                        }
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.drop_settings_version,
                                                    versionName,
                                                ),
                                            style =
                                                MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                            color = colors.onPrimarySoft,
                                            modifier = Modifier.testTag("settings_version_label"),
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier =
                                    Modifier.size(30.dp)
                                        .clip(CircleShape)
                                        .background(colors.surface2),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    }
                }

                // Primary 5-Row Settings Group Card (exact Screen 5 layout)
                item {
                    DropStaggeredReveal(index = 1) {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // 1. Engine Status -> Ready pill -> Engine Information screen
                            SettingsSimpleRow(
                                icon = Icons.Outlined.TrackChanges,
                                title = stringResource(R.string.drop_engine_status),
                                testTag = "settings_engine_status_row",
                                onClick = { onNavigateTo(Route.ENGINE_INFO) },
                                trailing = {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (engineReady) colors.primarySoft else colors.surface2,
                                        border =
                                            BorderStroke(
                                                1.dp,
                                                if (engineReady) colors.softBorderAccent else colors.border,
                                            ),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            if (engineReady) {
                                                DropLivePulseDot(color = colors.limeStroke, size = 5.5.dp)
                                            }
                                            Text(
                                                text =
                                                    stringResource(
                                                        if (engineReady) R.string.drop_engine_ready_pill
                                                        else R.string.drop_unavailable
                                                    ),
                                                style =
                                                    MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                color =
                                                    if (engineReady) colors.onPrimarySoft
                                                    else colors.textSecondary,
                                            )
                                        }
                                    }
                                },
                            )

                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )

                            // 2. Update yt-dlp
                            SettingsSimpleRow(
                                icon = Icons.Outlined.Campaign,
                                title = stringResource(R.string.ytdlp_update_action),
                                subtitle =
                                    ytdlpVersion.ifBlank { stringResource(R.string.drop_latest_version) },
                                testTag = "settings_update_ytdlp_row",
                                onClick = {
                                    if (isUpdatingYtdlp) return@SettingsSimpleRow
                                    isUpdatingYtdlp = true
                                    scope.launch {
                                        runCatching { UpdateUtil.updateYtDlp() }
                                            .onSuccess { status ->
                                                ytdlpVersion = YT_DLP_VERSION.getString()
                                                val msg =
                                                    if (status == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE)
                                                        R.string.yt_dlp_up_to_date
                                                    else R.string.yt_dlp_updated
                                                ToastUtil.makeToast(msg)
                                            }
                                            .onFailure {
                                                ToastUtil.makeToast(R.string.yt_dlp_update_fail)
                                            }
                                        isUpdatingYtdlp = false
                                    }
                                },
                                trailing = {
                                    if (isUpdatingYtdlp) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.accentLimeDeep,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Sync,
                                            contentDescription = stringResource(R.string.ytdlp_update_action),
                                            tint = colors.text,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                },
                            )

                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )

                            // 3. Download Location
                            SettingsSimpleRow(
                                icon = Icons.Outlined.Folder,
                                title = stringResource(R.string.download_directory),
                                subtitle =
                                    App.videoDownloadDir.removePrefix("/storage/emulated/0/"),
                                testTag = "settings_download_location_row",
                                onClick = { onNavigateTo(Route.DOWNLOAD_DIRECTORY) },
                                trailing = {
                                    Icon(
                                        imageVector = Icons.Outlined.Folder,
                                        contentDescription = null,
                                        tint = colors.text,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                            )

                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )

                            // 4. Appearance
                            val currentThemeStyle = LocalDropThemeStyle.current
                            val currentThemeLabel =
                                stringResource(
                                    if (currentThemeStyle == DropThemeStyle.BLACK_LIME) {
                                        R.string.drop_black_lime_theme_name
                                    } else {
                                        R.string.drop_lemon_theme_name
                                    }
                                )
                            SettingsSimpleRow(
                                icon = Icons.Outlined.Palette,
                                title = stringResource(R.string.look_and_feel),
                                testTag = "settings_appearance_row",
                                onClick = { onNavigateTo(Route.APPEARANCE) },
                                trailing = {
                                    Text(
                                        text = currentThemeLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                    )
                                },
                            )

                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )

                            // Completion Notification Sound
                            SettingsSimpleRow(
                                icon = Icons.Outlined.NotificationsActive,
                                title = stringResource(R.string.drop_notif_sound_title),
                                subtitle = soundSummary,
                                testTag = "settings_notification_sound_row",
                                onClick = { showSoundDialog = true },
                                trailing = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                            )

                            if (!notificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                HorizontalDivider(
                                    color = colors.border,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                                SettingsSimpleRow(
                                    icon = Icons.Outlined.NotificationsOff,
                                    title = stringResource(R.string.drop_notif_disabled_title),
                                    subtitle = stringResource(R.string.drop_notif_disabled_desc),
                                    testTag = "settings_notifications_disabled_row",
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                }
                                            )
                                        }
                                    },
                                    trailing = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    },
                                )
                            }

                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )

                            // Cookies & Site Sign-In
                            SettingsSimpleRow(
                                icon = Icons.Outlined.Cookie,
                                title = stringResource(R.string.drop_cookies_settings_title),
                                subtitle = stringResource(R.string.drop_cookies_settings_desc),
                                testTag = "settings_cookies_row",
                                onClick = { onNavigateTo(Route.COOKIE_PROFILE) },
                                trailing = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                            )

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                HorizontalDivider(
                                    color = colors.border,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                                SettingsSimpleRow(
                                    icon = Icons.Outlined.BatteryChargingFull,
                                    title = stringResource(R.string.drop_battery_title),
                                    subtitle =
                                        stringResource(
                                            if (isIgnoringBattery) R.string.drop_battery_unrestricted
                                            else R.string.drop_battery_restricted
                                        ),
                                    testTag = "settings_battery_optimization_row",
                                    onClick = { showBatteryDialog = true },
                                    trailing = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    },
                                )
                            }

                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )

                            // 5. Check for Updates
                            SettingsSimpleRow(
                                icon = Icons.Outlined.Update,
                                title = stringResource(R.string.drop_about_check_updates),
                                subtitle =
                                    if (manualUpdateState.isChecking) {
                                        stringResource(R.string.drop_about_checking_updates)
                                    } else {
                                        stringResource(R.string.drop_settings_version, versionName)
                                    },
                                testTag = "settings_check_updates_row",
                                onClick = {
                                    if (manualUpdateState.isChecking) return@SettingsSimpleRow
                                    scope.launch {
                                        if (
                                            UpdateManager.checkManually(context) ==
                                                ManualCheckOutcome.UP_TO_DATE
                                        ) {
                                            ToastUtil.makeToast(
                                                context.getString(R.string.app_up_to_date)
                                            )
                                        }
                                    }
                                },
                                trailing = {
                                    if (manualUpdateState.isChecking) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.accentLimeDeep,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                },
                            )

                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )

                            // 6. About App
                            SettingsSimpleRow(
                                icon = Icons.Outlined.Info,
                                title = stringResource(R.string.about),
                                testTag = "settings_about_row",
                                onClick = { onNavigateTo(Route.ABOUT) },
                                trailing = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                            )
                        }
                    }
                    }
                }

                // Expandable Advanced & Engine Preferences Card (preserves full Seal/yt-dlp settings)
                item {
                    DropStaggeredReveal(index = 2) {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .clickable { showMorePreferences = !showMorePreferences }
                                        .padding(DropDimens.Space16)
                                        .testTag("settings_advanced_toggle"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.drop_more_all_settings),
                                    style =
                                        MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                    color = colors.text,
                                )
                                Icon(
                                    imageVector =
                                        if (showMorePreferences) Icons.Outlined.KeyboardArrowUp
                                        else Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                )
                            }

                            AnimatedVisibility(visible = showMorePreferences) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    HorizontalDivider(color = colors.border)

                                    // Max Concurrent Downloads Slider
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.drop_more_max_concurrent),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.text,
                                            )
                                            Text(
                                                text = "$maxConcurrent",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.accentLimeDeep,
                                            )
                                        }
                                        Slider(
                                            value = maxConcurrent.toFloat(),
                                            onValueChange = { value ->
                                                val clamped = value.roundToInt().coerceIn(1, 5)
                                                maxConcurrent = clamped
                                                MAX_CONCURRENT_DOWNLOADS.updateInt(clamped)
                                            },
                                            valueRange = 1f..5f,
                                            steps = 3,
                                            colors =
                                                SliderDefaults.colors(
                                                    thumbColor = colors.limeStroke,
                                                    activeTrackColor = colors.limeStroke,
                                                    inactiveTrackColor = colors.track,
                                                ),
                                            modifier = Modifier.testTag("more_concurrent_slider"),
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                                Text(
                                                    text = stringResource(R.string.drop_more_smart_retry),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = colors.text,
                                                )
                                                Text(
                                                    text = stringResource(R.string.drop_more_smart_retry_desc),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textSecondary,
                                                )
                                            }
                                            Switch(
                                                checked = smartRetry,
                                                onCheckedChange = {
                                                    smartRetry = it
                                                    SMART_RETRY_ENABLED.updateBoolean(it)
                                                },
                                                modifier = Modifier.testTag("more_smart_retry_switch"),
                                            )
                                        }

                                        Spacer(Modifier.height(4.dp))

                                        OutlinedButton(
                                            onClick = {
                                                val activeIds =
                                                    downloader.getTaskStateMap().entries
                                                        .filter { (_, st) ->
                                                            st.downloadState is Task.DownloadState.Running ||
                                                                st.downloadState is Task.DownloadState.FetchingInfo ||
                                                                st.downloadState is Task.DownloadState.Idle ||
                                                                st.downloadState is Task.DownloadState.ReadyWithInfo
                                                        }
                                                        .map { it.key.id }
                                                        .toSet()
                                                scope.launch(Dispatchers.IO) {
                                                    val count = FileUtil.clearAllTaskTempFiles(activeIds)
                                                    withContext(Dispatchers.Main) {
                                                        ToastUtil.makeToast(
                                                            context.getString(
                                                                R.string.clear_temp_files_count,
                                                                count,
                                                            )
                                                        )
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(DropDimens.RadiusButton),
                                            border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                                            modifier =
                                                Modifier.fillMaxWidth()
                                                    .height(DropDimens.SecondaryButtonHeight),
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteSweep,
                                                null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.clear_temp_files))
                                        }
                                    }

                                    HorizontalDivider(color = colors.border)
                                    SettingsSimpleRow(
                                        icon = Icons.Outlined.SettingsApplications,
                                        title = stringResource(R.string.general_settings),
                                        subtitle = stringResource(R.string.general_settings_desc),
                                        onClick = { onNavigateTo(Route.GENERAL_DOWNLOAD_PREFERENCES) },
                                        trailing = {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                null,
                                                tint = colors.textSecondary,
                                            )
                                        },
                                    )
                                    HorizontalDivider(color = colors.border)
                                    SettingsSimpleRow(
                                        icon = Icons.Outlined.AudioFile,
                                        title = stringResource(R.string.format),
                                        subtitle = stringResource(R.string.format_settings_desc),
                                        onClick = { onNavigateTo(Route.DOWNLOAD_FORMAT) },
                                        trailing = {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                null,
                                                tint = colors.textSecondary,
                                            )
                                        },
                                    )
                                    HorizontalDivider(color = colors.border)
                                    SettingsSimpleRow(
                                        icon = Icons.Outlined.SignalWifi4Bar,
                                        title = stringResource(R.string.network),
                                        subtitle = stringResource(R.string.network_settings_desc),
                                        onClick = { onNavigateTo(Route.NETWORK_PREFERENCES) },
                                        trailing = {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                null,
                                                tint = colors.textSecondary,
                                            )
                                        },
                                    )
                                    HorizontalDivider(color = colors.border)
                                    SettingsSimpleRow(
                                        icon = Icons.Outlined.Terminal,
                                        title = stringResource(R.string.custom_command),
                                        subtitle = stringResource(R.string.custom_command_desc),
                                        onClick = { onNavigateTo(Route.TEMPLATE) },
                                        trailing = {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                null,
                                                tint = colors.textSecondary,
                                            )
                                        },
                                    )
                                    HorizontalDivider(color = colors.border)
                                    SettingsSimpleRow(
                                        icon = Icons.Outlined.Language,
                                        title = stringResource(R.string.language),
                                        subtitle = stringResource(R.string.language_settings),
                                        onClick = { onNavigateTo(Route.LANGUAGES) },
                                        trailing = {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                null,
                                                tint = colors.textSecondary,
                                            )
                                        },
                                    )
                                    HorizontalDivider(color = colors.border)
                                    SettingsSimpleRow(
                                        icon = Icons.Outlined.ViewComfy,
                                        title = stringResource(R.string.interface_and_interaction),
                                        subtitle = stringResource(R.string.settings_before_download),
                                        onClick = { onNavigateTo(Route.INTERACTION) },
                                        trailing = {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                null,
                                                tint = colors.textSecondary,
                                            )
                                        },
                                    )
                                    HorizontalDivider(color = colors.border)
                                    SettingsSimpleRow(
                                        icon = Icons.Outlined.BugReport,
                                        title = stringResource(R.string.trouble_shooting),
                                        subtitle = stringResource(R.string.trouble_shooting_desc),
                                        onClick = { onNavigateTo(Route.TROUBLESHOOTING) },
                                        trailing = {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                null,
                                                tint = colors.textSecondary,
                                            )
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

    if (showSoundDialog) {
        NotificationSoundDialog(
            onDismiss = { showSoundDialog = false },
            onPreferenceChanged = { soundRefreshKey++ },
        )
    }

    if (showBatteryDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        AlertDialog(
            onDismissRequest = { showBatteryDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = stringResource(R.string.drop_battery_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.text,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.drop_battery_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBatteryDialog = false
                        val reqIntent =
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                        val launched =
                            runCatching {
                                batterySettingsLauncher.launch(reqIntent)
                                true
                            }.getOrDefault(false)
                        if (!launched) {
                            runCatching {
                                batterySettingsLauncher.launch(
                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                )
                            }
                        }
                    },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colors.ctaContainer,
                            contentColor = colors.onCta,
                        ),
                ) {
                    Text(stringResource(R.string.drop_battery_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatteryDialog = false }) {
                    Text(stringResource(R.string.close), color = colors.text)
                }
            },
        )
    }
}

@Composable
private fun SettingsSimpleRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    testTag: String? = null,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    val colors = DropTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .dropPressScale(interactionSource, pressedScale = 0.985f)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                )
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .padding(DropDimens.Space16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier =
                Modifier.size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.border.copy(alpha = 0.7f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style =
                    MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}
