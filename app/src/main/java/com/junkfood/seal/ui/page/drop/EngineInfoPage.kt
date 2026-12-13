package com.junkfood.seal.ui.page.drop

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.YT_DLP_VERSION
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class EngineDiagnosticSnapshot(
    val ytdlpVersion: String = "",
    val ytdlpReady: Boolean = true,
    val ffmpegAvailable: Boolean = true,
    val pythonAvailable: Boolean = true,
    val aria2Available: Boolean = true,
    val storageWritable: Boolean = true,
    val diagnosticMessage: String? = null,
)

@Composable
fun EngineInfoPage(onNavigateBack: () -> Unit) {
    val colors = DropTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var snapshot by remember {
        mutableStateOf(
            EngineDiagnosticSnapshot(
                ytdlpVersion = YT_DLP_VERSION.getString().ifBlank {
                    context.getString(R.string.drop_engine_ready_pill)
                },
                ytdlpReady = true,
                ffmpegAvailable = true,
                pythonAvailable = true,
            )
        )
    }
    var isRunningDiagnostic by remember { mutableStateOf(false) }
    var envExpanded by remember { mutableStateOf(false) }

    suspend fun inspectEngine(showToast: Boolean): EngineDiagnosticSnapshot =
        withContext(Dispatchers.IO) {
            runCatching { App.ensureEngineInitialized() }
            val ytVer =
                runCatching { YoutubeDL.getInstance().version(context) }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: YT_DLP_VERSION.getString().ifBlank { "" }
            val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
            val packagesDir = File(context.noBackupFilesDir, "youtubedl-android/packages")
            val packageNames = packagesDir.list()?.toList().orEmpty()
            val nativeNames = nativeLibDir.list()?.toList().orEmpty()
            val hasFfmpeg =
                nativeNames.any { it.contains("ffmpeg", ignoreCase = true) } ||
                    packageNames.any { it.contains("ffmpeg", ignoreCase = true) } ||
                    File(packagesDir, "ffmpeg").exists()
            val hasPython =
                nativeNames.any { it.contains("python", ignoreCase = true) } ||
                    packageNames.any { it.contains("python", ignoreCase = true) } ||
                    File(packagesDir, "python").exists()
            val hasAria2 =
                nativeNames.any { it.contains("aria2", ignoreCase = true) } ||
                    packageNames.any { it.contains("aria2", ignoreCase = true) } ||
                    File(packagesDir, "aria2c").exists()
            val downloadDir = File(App.videoDownloadDir)
            val writable =
                FileUtil.isDirectoryWritable(downloadDir) ||
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

            val ytdlpReady = App.isEngineInitialized && ytVer.isNotBlank()
            val allOk = ytdlpReady && hasFfmpeg && hasPython && writable
            val msg =
                if (allOk) context.getString(R.string.drop_diagnostic_passed)
                else context.getString(R.string.drop_diagnostic_warning)

            if (showToast) {
                withContext(Dispatchers.Main) { ToastUtil.makeToast(msg) }
            }

            EngineDiagnosticSnapshot(
                ytdlpVersion = ytVer.ifBlank { context.getString(R.string.drop_unavailable) },
                ytdlpReady = ytdlpReady,
                ffmpegAvailable = hasFfmpeg,
                pythonAvailable = hasPython,
                aria2Available = hasAria2,
                storageWritable = writable,
                diagnosticMessage = if (showToast) msg else null,
            )
        }

    LaunchedEffect(Unit) { snapshot = inspectEngine(showToast = false) }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            DropCenteredBackTopBar(
                title = stringResource(R.string.drop_engine_info_title),
                onBack = onNavigateBack,
                circularBackButton = true,
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = DropDimens.Space16, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space20),
            ) {
                // Centered Status Circle & Hero Title (Screen 6 top)
                item {
                    DropStaggeredReveal(index = 0) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val engineHealthy =
                            snapshot.ytdlpReady &&
                                snapshot.ffmpegAvailable &&
                                snapshot.pythonAvailable &&
                                snapshot.storageWritable
                        val haloTransition = rememberInfiniteTransition(label = "engine_halo")
                        val haloScale by
                            haloTransition.animateFloat(
                                initialValue = 1.0f,
                                targetValue = 1.26f,
                                animationSpec =
                                    infiniteRepeatable(
                                        animation = tween(1600, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse,
                                    ),
                                label = "engine_halo_scale",
                            )
                        val haloAlpha by
                            haloTransition.animateFloat(
                                initialValue = 0.32f,
                                targetValue = 0.08f,
                                animationSpec =
                                    infiniteRepeatable(
                                        animation = tween(1600, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse,
                                    ),
                                label = "engine_halo_alpha",
                            )
                        Box(
                            modifier = Modifier.size(84.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (engineHealthy) {
                                Box(
                                    modifier =
                                        Modifier.size(64.dp)
                                            .graphicsLayer {
                                                scaleX = haloScale
                                                scaleY = haloScale
                                                alpha = haloAlpha
                                            }
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                )
                            }
                            Box(
                                modifier =
                                    Modifier.size(64.dp)
                                        .shadow(
                                            elevation = 14.dp,
                                            shape = CircleShape,
                                            ambientColor = colors.ctaShadow,
                                            spotColor = colors.ctaShadow,
                                        )
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors =
                                                    if (engineHealthy) {
                                                        if (colors.isBlackLime) {
                                                            listOf(colors.secondaryBlack, colors.darkSurface)
                                                        } else {
                                                            listOf(colors.primary, colors.limeStroke)
                                                        }
                                                    } else listOf(colors.error, colors.error)
                                            )
                                        )
                                        .then(
                                            if (engineHealthy && colors.isBlackLime) {
                                                Modifier.border(1.5.dp, colors.primary, CircleShape)
                                            } else Modifier
                                        ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector =
                                        if (engineHealthy) Icons.Filled.Check
                                        else Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint =
                                        if (engineHealthy && colors.isBlackLime) colors.primary
                                        else Color.White,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }

                        Text(
                            text =
                                stringResource(
                                    if (engineHealthy) R.string.drop_engine_ready_title
                                    else R.string.drop_diagnostic_warning
                                ),
                            style =
                                MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            color = colors.text,
                            textAlign = TextAlign.Center,
                        )

                        Text(
                            text =
                                snapshot.diagnosticMessage
                                    ?: stringResource(R.string.drop_engine_ready_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    }
                }

                // White Diagnostics Card with Soft Lime Border Glow
                item {
                    DropStaggeredReveal(index = 1) {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                        modifier = Modifier.fillMaxWidth().testTag("engine_info_card"),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            EngineMetricRow(
                                icon = Icons.Outlined.Settings,
                                label = stringResource(R.string.ytdlp_version),
                                value = snapshot.ytdlpVersion,
                                valueColor = colors.text,
                                valueBold = true,
                            )
                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            EngineMetricRow(
                                icon = Icons.Outlined.AspectRatio,
                                label = stringResource(R.string.drop_engine_media_processor),
                                value =
                                    stringResource(
                                        if (snapshot.ffmpegAvailable) R.string.drop_available
                                        else R.string.drop_unavailable
                                    ),
                                valueColor =
                                    if (snapshot.ffmpegAvailable) colors.onPrimarySoft else colors.error,
                                pillBg =
                                    if (snapshot.ffmpegAvailable) colors.primarySoft
                                    else colors.errorContainer,
                                showPulse = snapshot.ffmpegAvailable,
                            )
                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            EngineMetricRow(
                                icon = Icons.Outlined.Code,
                                label = stringResource(R.string.drop_engine_core_runtime),
                                value =
                                    stringResource(
                                        if (snapshot.pythonAvailable) R.string.drop_available
                                        else R.string.drop_unavailable
                                    ),
                                valueColor =
                                    if (snapshot.pythonAvailable) colors.onPrimarySoft else colors.error,
                                pillBg =
                                    if (snapshot.pythonAvailable) colors.primarySoft
                                    else colors.errorContainer,
                                showPulse = snapshot.pythonAvailable,
                            )
                            HorizontalDivider(
                                color = colors.border,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            EngineMetricRow(
                                icon = Icons.Outlined.Download,
                                label = stringResource(R.string.drop_supported_sites_label),
                                value = "100+",
                                valueColor = colors.onPrimarySoft,
                                pillBg = colors.primarySoft,
                            )
                        }
                    }
                    }
                }

                // Expandable "Environment Info" Accordion
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { envExpanded = !envExpanded }
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                                    .testTag("engine_env_accordion"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.drop_environment_info),
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                color = colors.text,
                            )
                            Icon(
                                imageVector =
                                    if (envExpanded) Icons.Outlined.KeyboardArrowUp
                                    else Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.text,
                            )
                        }

                        AnimatedVisibility(visible = envExpanded) {
                            Surface(
                                shape = RoundedCornerShape(DropDimens.RadiusCard),
                                color = colors.surface,
                                shadowElevation = DropDimens.CardElevationSubtle,
                                border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(DropDimens.Space16),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    EnvRow("Android", "API ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
                                    EnvRow("ABI", Build.SUPPORTED_ABIS.firstOrNull().orEmpty())
                                    EnvRow(
                                        stringResource(R.string.aria2),
                                        stringResource(
                                            if (snapshot.aria2Available) R.string.drop_available
                                            else R.string.drop_unavailable
                                        ),
                                    )
                                    EnvRow(
                                        stringResource(R.string.drop_storage_status),
                                        stringResource(
                                            if (snapshot.storageWritable) R.string.drop_available
                                            else R.string.drop_unavailable
                                        ),
                                    )
                                    EnvRow(
                                        stringResource(R.string.download_directory),
                                        App.videoDownloadDir.removePrefix("/storage/emulated/0/"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Full-Width Neon Lime "Run Diagnostic Test" Button
            val diagnosticBtnInteraction = remember { MutableInteractionSource() }
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Button(
                    onClick = {
                        if (isRunningDiagnostic) return@Button
                        isRunningDiagnostic = true
                        scope.launch {
                            snapshot = inspectEngine(showToast = true)
                            isRunningDiagnostic = false
                        }
                    },
                    interactionSource = diagnosticBtnInteraction,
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
                            defaultElevation = 6.dp,
                            pressedElevation = 2.dp,
                        ),
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(DropDimens.PrimaryControlHeight)
                            .dropPressScale(diagnosticBtnInteraction, pressedScale = 0.97f)
                            .shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                ambientColor = colors.ctaShadow.copy(alpha = 0.45f),
                                spotColor = colors.ctaShadow.copy(alpha = 0.45f),
                            )
                            .testTag("engine_run_diagnostic_btn"),
                ) {
                    if (isRunningDiagnostic) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = colors.onCta,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.BarChart,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.drop_run_diagnostic),
                        style =
                            MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun EngineMetricRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    valueBold: Boolean = false,
    pillBg: Color? = null,
    showPulse: Boolean = false,
) {
    val colors = DropTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier.size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.border.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier.size(19.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = colors.text,
            modifier = Modifier.weight(1f),
        )
        if (pillBg != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = pillBg,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (showPulse) {
                        DropLivePulseDot(color = colors.limeStroke, size = 5.5.dp)
                    }
                    Text(
                        text = value,
                        style =
                            MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                        color = valueColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Text(
                text = value,
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (valueBold) FontWeight.Bold else FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EnvRow(label: String, value: String) {
    val colors = DropTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp),
        )
    }
}
