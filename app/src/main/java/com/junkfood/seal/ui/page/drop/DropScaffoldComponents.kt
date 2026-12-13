package com.junkfood.seal.ui.page.drop

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.junkfood.seal.R
import com.junkfood.seal.player.AudioPlayerState
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme

enum class DropTab(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(Route.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_home"),
    DOWNLOADS(
        Route.DOWNLOAD_QUEUE,
        R.string.nav_downloads,
        Icons.Filled.Download,
        Icons.Outlined.Download,
        "nav_tab_downloads",
    ),
    LIBRARY(
        Route.DOWNLOADS,
        R.string.nav_library,
        Icons.Filled.Folder,
        Icons.Outlined.Folder,
        "nav_tab_library",
    ),
    MORE(
        Route.SETTINGS_PAGE,
        R.string.settings,
        Icons.Filled.Settings,
        Icons.Outlined.Settings,
        "nav_tab_more",
    ),
}

/**
 * Custom enterprise duotone vector icons crafted on a unified 24dp optical grid
 * with smooth selected fill transitions and active-download micro-motion.
 */
@Composable
fun DropNavTabIcon(
    tab: DropTab,
    selected: Boolean,
    tint: Color,
    cutoutColor: Color,
    contentDescription: String,
    isDownloading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val fillAlpha by
        animateFloatAsState(
            targetValue = if (selected) 1f else 0f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            label = "nav_icon_fill_alpha",
        )

    val downloadArrowOffsetFraction =
        if (tab == DropTab.DOWNLOADS && isDownloading) {
            val infiniteTransition = rememberInfiniteTransition(label = "nav_dl_pulse")
            val bob by
                infiniteTransition.animateFloat(
                    initialValue = -0.025f,
                    targetValue = 0.045f,
                    animationSpec =
                        infiniteRepeatable(
                            animation = tween(durationMillis = 780, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                    label = "nav_dl_bob",
                )
            bob
        } else 0f

    Canvas(
        modifier =
            modifier.size(23.dp).semantics {
                this.contentDescription = contentDescription
            }
    ) {
        val w = size.width
        val h = size.height
        val strokePx = 1.85.dp.toPx()
        val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (tab) {
            DropTab.HOME -> {
                val housePath =
                    Path().apply {
                        moveTo(w * 0.50f, h * 0.13f)
                        lineTo(w * 0.85f, h * 0.41f)
                        quadraticTo(w * 0.88f, h * 0.435f, w * 0.865f, h * 0.48f)
                        lineTo(w * 0.84f, h * 0.76f)
                        quadraticTo(w * 0.84f, h * 0.86f, w * 0.74f, h * 0.86f)
                        lineTo(w * 0.26f, h * 0.86f)
                        quadraticTo(w * 0.16f, h * 0.86f, w * 0.16f, h * 0.76f)
                        lineTo(w * 0.135f, h * 0.48f)
                        quadraticTo(w * 0.12f, h * 0.435f, w * 0.15f, h * 0.41f)
                        close()
                    }
                if (fillAlpha > 0.01f) {
                    drawPath(path = housePath, color = tint.copy(alpha = fillAlpha), style = Fill)
                }
                drawPath(path = housePath, color = tint, style = strokeStyle)

                val doorwayPath =
                    Path().apply {
                        moveTo(w * 0.40f, h * 0.86f)
                        lineTo(w * 0.40f, h * 0.63f)
                        quadraticTo(w * 0.40f, h * 0.53f, w * 0.50f, h * 0.53f)
                        quadraticTo(w * 0.60f, h * 0.53f, w * 0.60f, h * 0.63f)
                        lineTo(w * 0.60f, h * 0.86f)
                    }
                if (fillAlpha > 0.01f) {
                    val cutoutDoor =
                        Path().apply {
                            addPath(doorwayPath)
                            close()
                        }
                    drawPath(
                        path = cutoutDoor,
                        color = cutoutColor.copy(alpha = fillAlpha),
                        style = Fill,
                    )
                } else {
                    drawPath(path = doorwayPath, color = tint, style = strokeStyle)
                }
            }

            DropTab.DOWNLOADS -> {
                val dy = h * downloadArrowOffsetFraction
                // Sleek rounded tray
                val trayPath =
                    Path().apply {
                        moveTo(w * 0.16f, h * 0.62f)
                        lineTo(w * 0.16f, h * 0.76f)
                        quadraticTo(w * 0.16f, h * 0.86f, w * 0.26f, h * 0.86f)
                        lineTo(w * 0.74f, h * 0.86f)
                        quadraticTo(w * 0.84f, h * 0.86f, w * 0.84f, h * 0.76f)
                        lineTo(w * 0.84f, h * 0.62f)
                    }
                if (fillAlpha > 0.01f) {
                    drawRoundRect(
                        color = tint.copy(alpha = fillAlpha),
                        topLeft = Offset(w * 0.14f, h * 0.73f),
                        size = Size(w * 0.72f, h * 0.14f),
                        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
                    )
                }
                drawPath(
                    path = trayPath,
                    color = tint,
                    style =
                        Stroke(
                            width = if (selected) strokePx * 1.1f else strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                )

                // Dynamic arrow head + stem
                val arrowHeadFill =
                    Path().apply {
                        moveTo(w * 0.30f, h * 0.43f + dy)
                        lineTo(w * 0.70f, h * 0.43f + dy)
                        lineTo(w * 0.50f, h * 0.66f + dy)
                        close()
                    }
                if (fillAlpha > 0.01f) {
                    drawPath(
                        path = arrowHeadFill,
                        color = tint.copy(alpha = fillAlpha),
                        style = Fill,
                    )
                    drawPath(
                        path = arrowHeadFill,
                        color = tint.copy(alpha = fillAlpha),
                        style = strokeStyle,
                    )
                } else {
                    val chevron =
                        Path().apply {
                            moveTo(w * 0.31f, h * 0.45f + dy)
                            lineTo(w * 0.50f, h * 0.65f + dy)
                            lineTo(w * 0.69f, h * 0.45f + dy)
                        }
                    drawPath(path = chevron, color = tint, style = strokeStyle)
                }
                drawLine(
                    color = tint,
                    start = Offset(w * 0.50f, h * 0.14f + dy),
                    end = Offset(w * 0.50f, h * 0.60f + dy),
                    strokeWidth = if (selected) strokePx * 1.18f else strokePx,
                    cap = StrokeCap.Round,
                )
            }

            DropTab.LIBRARY -> {
                // Top stacked media card rim
                drawLine(
                    color = tint.copy(alpha = if (selected) 0.85f else 0.6f),
                    start = Offset(w * 0.25f, h * 0.15f),
                    end = Offset(w * 0.75f, h * 0.15f),
                    strokeWidth = strokePx * 0.9f,
                    cap = StrokeCap.Round,
                )

                // Folder / Media Vault body
                val folderPath =
                    Path().apply {
                        moveTo(w * 0.14f, h * 0.31f)
                        quadraticTo(w * 0.14f, h * 0.23f, w * 0.22f, h * 0.23f)
                        lineTo(w * 0.41f, h * 0.23f)
                        lineTo(w * 0.49f, h * 0.30f)
                        lineTo(w * 0.78f, h * 0.30f)
                        quadraticTo(w * 0.86f, h * 0.30f, w * 0.86f, h * 0.38f)
                        lineTo(w * 0.86f, h * 0.77f)
                        quadraticTo(w * 0.86f, h * 0.85f, w * 0.78f, h * 0.85f)
                        lineTo(w * 0.22f, h * 0.85f)
                        quadraticTo(w * 0.14f, h * 0.85f, w * 0.14f, h * 0.77f)
                        close()
                    }
                if (fillAlpha > 0.01f) {
                    drawPath(path = folderPath, color = tint.copy(alpha = fillAlpha), style = Fill)
                }
                drawPath(path = folderPath, color = tint, style = strokeStyle)

                // Play triangle emblem inside media library
                val playPath =
                    Path().apply {
                        moveTo(w * 0.43f, h * 0.46f)
                        lineTo(w * 0.62f, h * 0.575f)
                        lineTo(w * 0.43f, h * 0.69f)
                        close()
                    }
                if (fillAlpha > 0.01f) {
                    drawPath(
                        path = playPath,
                        color = cutoutColor.copy(alpha = fillAlpha),
                        style = Fill,
                    )
                    drawPath(
                        path = playPath,
                        color = cutoutColor.copy(alpha = fillAlpha),
                        style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round),
                    )
                } else {
                    drawPath(
                        path = playPath,
                        color = tint,
                        style =
                            Stroke(
                                width = 1.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                    )
                }
            }

            DropTab.MORE -> {
                // Symmetrical 8-tooth precision rounded gear
                val cx = w * 0.5f
                val cy = h * 0.5f
                val rOuter = w * 0.405f
                val rInner = w * 0.305f
                val teeth = 8
                val gearPath =
                    Path().apply {
                        for (i in 0 until teeth) {
                            val baseAngle = (i * 2.0 * PI / teeth)
                            val a0 = baseAngle - 0.24
                            val a1 = baseAngle - 0.14
                            val a2 = baseAngle + 0.14
                            val a3 = baseAngle + 0.24
                            val p0x = cx + (rInner * cos(a0)).toFloat()
                            val p0y = cy + (rInner * sin(a0)).toFloat()
                            val p1x = cx + (rOuter * cos(a1)).toFloat()
                            val p1y = cy + (rOuter * sin(a1)).toFloat()
                            val p2x = cx + (rOuter * cos(a2)).toFloat()
                            val p2y = cy + (rOuter * sin(a2)).toFloat()
                            val p3x = cx + (rInner * cos(a3)).toFloat()
                            val p3y = cy + (rInner * sin(a3)).toFloat()
                            if (i == 0) moveTo(p0x, p0y) else lineTo(p0x, p0y)
                            lineTo(p1x, p1y)
                            lineTo(p2x, p2y)
                            lineTo(p3x, p3y)
                        }
                        close()
                    }
                if (fillAlpha > 0.01f) {
                    drawPath(path = gearPath, color = tint.copy(alpha = fillAlpha), style = Fill)
                }
                drawPath(path = gearPath, color = tint, style = strokeStyle)

                if (fillAlpha > 0.01f) {
                    drawCircle(
                        color = cutoutColor.copy(alpha = fillAlpha),
                        radius = w * 0.155f,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = tint.copy(alpha = fillAlpha * 0.35f),
                        radius = w * 0.155f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                } else {
                    drawCircle(
                        color = tint,
                        radius = w * 0.14f,
                        center = Offset(cx, cy),
                        style = strokeStyle,
                    )
                }
            }
        }
    }
}

@Composable
fun DropLogoBadge(
    size: Dp = 44.dp,
    cornerRadius: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    val colors = DropTheme.colors
    val resolvedCornerRadius =
        if (colors.isBlackLime && cornerRadius >= 20.dp) 14.dp else cornerRadius
    val badgeShape = RoundedCornerShape(resolvedCornerRadius)
    Box(
        modifier =
            modifier
                .size(size)
                .shadow(
                    elevation = if (colors.isBlackLime) 6.dp else 4.dp,
                    shape = badgeShape,
                    ambientColor = colors.limeStroke,
                    spotColor = colors.limeStroke,
                )
                .clip(badgeShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.headerBadgeBgStart, colors.headerBadgeBgEnd)
                    )
                )
                .border(
                    width = if (colors.isBlackLime) 1.25.dp else 0.8.dp,
                    color = colors.headerBadgeBorder,
                    shape = badgeShape,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.52f)) {
            val w = this.size.width
            val h = this.size.height
            val strokePx = (w * 0.14f).coerceAtLeast(2.dp.toPx())
            // Downward arrow shaft + head
            val arrowPath =
                Path().apply {
                    moveTo(w * 0.5f, h * 0.12f)
                    lineTo(w * 0.5f, h * 0.64f)
                    moveTo(w * 0.28f, h * 0.44f)
                    lineTo(w * 0.5f, h * 0.66f)
                    lineTo(w * 0.72f, h * 0.44f)
                }
            drawPath(
                path = arrowPath,
                color = colors.headerBadgeArrow,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Tray base
            val trayPath =
                Path().apply {
                    moveTo(w * 0.18f, h * 0.72f)
                    lineTo(w * 0.18f, h * 0.84f)
                    lineTo(w * 0.82f, h * 0.84f)
                    lineTo(w * 0.82f, h * 0.72f)
                }
            drawPath(
                path = trayPath,
                color = colors.headerBadgeTray,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun DropHomeTopHeader(
    title: String,
    subtitle: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DropTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = DropDimens.Space16, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            DropLogoBadge(size = 44.dp, cornerRadius = 22.dp)
            Column {
                val annotatedTitle =
                    remember(title, colors.isBlackLime, colors.brandHighlight, colors.text) {
                        buildAnnotatedString {
                            if (colors.isBlackLime && title.startsWith("Drop", ignoreCase = true)) {
                                withStyle(
                                    SpanStyle(
                                        color = colors.brandHighlight,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                ) {
                                    append(title.substring(0, 4))
                                }
                                append(title.substring(4))
                            } else {
                                append(title)
                            }
                        }
                    }
                val annotatedSubtitle =
                    remember(subtitle, colors.isBlackLime, colors.secondaryLime) {
                        buildAnnotatedString {
                            if (colors.isBlackLime && subtitle.contains("•")) {
                                val parts = subtitle.split("•")
                                parts.forEachIndexed { index, part ->
                                    append(part)
                                    if (index < parts.lastIndex) {
                                        withStyle(
                                            SpanStyle(
                                                color = colors.secondaryLime,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        ) {
                                            append("•")
                                        }
                                    }
                                }
                            } else {
                                append(subtitle)
                            }
                        }
                    }
                Text(
                    text = annotatedTitle,
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = annotatedSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val settingsInteraction = remember { MutableInteractionSource() }
        IconButton(
            onClick = onOpenSettings,
            interactionSource = settingsInteraction,
            modifier =
                Modifier.size(DropDimens.TouchTarget)
                    .dropPressScale(settingsInteraction, pressedScale = 0.90f)
                    .padding(3.dp)
                    .then(
                        if (colors.headerSettingsShadow != Color.Transparent) {
                            Modifier.shadow(
                                elevation = 6.dp,
                                shape = CircleShape,
                                ambientColor = colors.headerSettingsShadow,
                                spotColor = colors.headerSettingsShadow,
                            )
                        } else Modifier
                    )
                    .clip(CircleShape)
                    .background(colors.headerSettingsBg)
                    .border(
                        if (colors.isBlackLime) 1.25.dp else DropDimens.CardBorderWidth,
                        colors.headerSettingsBorder,
                        CircleShape,
                    )
                    .testTag("header_settings_btn"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.settings),
                tint = colors.headerSettingsTint,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
fun DropTopHeader(
    title: String,
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    val colors = DropTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = DropDimens.Space16, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style =
                MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                ),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            trailingContent()
            if (onOpenSettings != null) {
                val settingsInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onOpenSettings,
                    interactionSource = settingsInteraction,
                    modifier =
                        Modifier.size(DropDimens.TouchTarget)
                            .dropPressScale(settingsInteraction, pressedScale = 0.90f)
                            .padding(3.dp)
                            .then(
                                if (colors.headerSettingsShadow != Color.Transparent) {
                                    Modifier.shadow(
                                        elevation = 6.dp,
                                        shape = CircleShape,
                                        ambientColor = colors.headerSettingsShadow,
                                        spotColor = colors.headerSettingsShadow,
                                    )
                                } else Modifier
                            )
                            .clip(CircleShape)
                            .background(colors.headerSettingsBg)
                            .border(
                                if (colors.isBlackLime) 1.25.dp else DropDimens.CardBorderWidth,
                                colors.headerSettingsBorder,
                                CircleShape,
                            )
                            .testTag("header_settings_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.settings),
                        tint = colors.headerSettingsTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun DropCenteredBackTopBar(
    title: String,
    onBack: () -> Unit,
    circularBackButton: Boolean = false,
    modifier: Modifier = Modifier,
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    val colors = DropTheme.colors
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = DropDimens.Space12, vertical = 10.dp),
    ) {
        Box(modifier = Modifier.align(Alignment.CenterStart)) {
            if (circularBackButton) {
                Surface(
                    shape = CircleShape,
                    color = colors.surface2,
                    modifier = Modifier.size(40.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.fillMaxSize().testTag("top_bar_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.back),
                            tint = colors.text,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            } else {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(DropDimens.TouchTarget).testTag("top_bar_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = colors.text,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Text(
            text = title,
            style =
                MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                ),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 56.dp),
        )

        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            trailingContent()
        }
    }
}

@Composable
fun dropNavBarBottomPadding(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        DropDimens.NavBarScrollClearance

@Composable
fun DropMiniAudioBar(
    audioState: AudioPlayerState,
    onOpenAudioPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = audioState.currentTrack ?: return
    val colors = DropTheme.colors
    val cardInteraction = remember { MutableInteractionSource() }
    val playBtnInteraction = remember { MutableInteractionSource() }
    val progressFraction =
        if (audioState.durationMs > 0L) {
            (audioState.positionMs.toFloat() / audioState.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

    Surface(
        modifier =
            modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = DropDimens.Space16, vertical = 6.dp)
                .dropPressScale(cardInteraction, pressedScale = 0.98f)
                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = onOpenAudioPlayer,
                )
                .testTag("mini_audio_bar"),
        color = colors.darkSurface,
        shape = RoundedCornerShape(DropDimens.RadiusCard),
        shadowElevation = 8.dp,
        border = BorderStroke(DropDimens.CardBorderWidth, colors.darkSurfaceBorder),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier.size(38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(colors.primary, colors.limeStroke)
                                )
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.onDarkSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (audioState.isPlaying) {
                            DropLivePulseDot(color = colors.primary, size = 5.5.dp)
                        }
                        Text(
                            text = stringResource(R.string.drop_audio_now_playing),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.darkSurfaceMuted,
                        )
                    }
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    interactionSource = playBtnInteraction,
                    modifier =
                        Modifier.size(DropDimens.TouchTarget)
                            .dropPressScale(playBtnInteraction, pressedScale = 0.88f)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(colors.darkSurfaceElevated)
                            .border(0.8.dp, colors.darkSurfaceBorder, CircleShape)
                            .testTag("mini_audio_play_pause"),
                ) {
                    Icon(
                        imageVector =
                            if (audioState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription =
                            if (audioState.isPlaying) stringResource(R.string.drop_pause)
                            else stringResource(R.string.drop_action_play),
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (progressFraction > 0f) {
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(2.5.dp)
                            .background(colors.darkSurfaceTrack)
                ) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth(progressFraction)
                                .fillMaxHeight()
                                .background(colors.primary)
                    )
                }
            }
        }
    }
}

@Composable
fun DropNavigationScaffold(
    currentRoute: String?,
    showNavigationBar: Boolean,
    audioState: AudioPlayerState,
    activeDownloadCount: Int = 0,
    onSelectTab: (DropTab) -> Unit,
    onOpenAudioPlayer: () -> Unit,
    onToggleAudioPlayPause: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = DropTheme.colors
    val view = LocalView.current
    val windowWidth = LocalWindowWidthState.current
    val isCompact = windowWidth == WindowWidthSizeClass.Compact
    val showMiniPlayer =
        showNavigationBar &&
            audioState.currentTrack != null &&
            (audioState.isPlaying || audioState.positionMs > 0L)

    if (!showNavigationBar) {
        Box(modifier = Modifier.fillMaxSize().background(colors.bg)) { content() }
        return
    }

    if (isCompact) {
        Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
            Box(modifier = Modifier.fillMaxSize()) { content() }

            Column(
                modifier =
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = DropDimens.NavBarBottomMargin),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedVisibility(
                    visible = showMiniPlayer,
                    enter =
                        slideInVertically(
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                            initialOffsetY = { it / 2 },
                        ) + fadeIn(tween(220)),
                    exit =
                        slideOutVertically(
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                            targetOffsetY = { it / 2 },
                        ) + fadeOut(tween(180)),
                ) {
                    DropMiniAudioBar(
                        audioState = audioState,
                        onOpenAudioPlayer = onOpenAudioPlayer,
                        onTogglePlayPause = onToggleAudioPlayPause,
                    )
                }

                // Enterprise Floating White Capsule Bottom Dock with Spring-Sliding Lime Indicator
                Surface(
                    shape = RoundedCornerShape(DropDimens.RadiusNav),
                    color = colors.nav,
                    shadowElevation = 10.dp,
                    border = BorderStroke(DropDimens.CardBorderWidth, colors.border),
                    modifier =
                        Modifier.widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .padding(horizontal = DropDimens.Space16)
                            .height(DropDimens.NavBarHeight),
                ) {
                    BoxWithConstraints(
                        modifier =
                            Modifier.fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(colors.nav, colors.navSurfaceBottom)
                                    )
                                )
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        val tabs = DropTab.entries
                        val selectedIndex =
                            tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
                        val slotWidth = maxWidth / tabs.size
                        val indicatorOffset by
                            animateDpAsState(
                                targetValue = slotWidth * selectedIndex,
                                animationSpec =
                                    spring(
                                        dampingRatio = 0.78f,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                label = "nav_sliding_pill_offset",
                            )

                        if (colors.navShowDividers) {
                            for (slot in 1 until tabs.size) {
                                Box(
                                    modifier =
                                        Modifier.offset(x = slotWidth * slot)
                                            .width(1.dp)
                                            .height(26.dp)
                                            .align(Alignment.CenterStart)
                                            .background(colors.border)
                                )
                            }
                        }

                        // Gliding Active Indicator Pill
                        Box(
                            modifier =
                                Modifier.offset(x = indicatorOffset)
                                    .width(slotWidth)
                                    .fillMaxHeight()
                                    .padding(horizontal = 2.dp)
                                    .shadow(
                                        elevation = 5.dp,
                                        shape = RoundedCornerShape(28.dp),
                                        ambientColor = colors.navIndicatorShadow,
                                        spotColor = colors.navIndicatorShadow,
                                    )
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            colors =
                                                listOf(
                                                    colors.navIndicatorTop,
                                                    colors.navIndicatorBottom,
                                                )
                                        )
                                    )
                                    .border(
                                        width = if (colors.isBlackLime) 1.dp else 0.8.dp,
                                        color = colors.navIndicatorBorder,
                                        shape = RoundedCornerShape(28.dp),
                                    )
                        )

                        // Foreground Tab Items (Icon + Label + Live Active Badge)
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                val interactionSource = remember { MutableInteractionSource() }
                                val contentTint by
                                    animateColorAsState(
                                        targetValue =
                                            if (selected) colors.navSelectedTint
                                            else colors.textSecondary,
                                        animationSpec = tween(durationMillis = 180),
                                        label = "nav_tab_tint",
                                    )
                                val iconScale by
                                    animateFloatAsState(
                                        targetValue = if (selected) 1.08f else 0.96f,
                                        animationSpec =
                                            spring(
                                                dampingRatio = 0.7f,
                                                stiffness = Spring.StiffnessMedium,
                                            ),
                                        label = "nav_icon_scale",
                                    )
                                Box(
                                    modifier =
                                        Modifier.weight(1f)
                                            .fillMaxHeight()
                                            .dropPressScale(interactionSource, pressedScale = 0.92f)
                                            .clip(RoundedCornerShape(28.dp))
                                            .clickable(
                                                interactionSource = interactionSource,
                                                indication = null,
                                                role = Role.Tab,
                                                onClick = {
                                                    view.slightHapticFeedback()
                                                    onSelectTab(tab)
                                                },
                                            )
                                            .testTag(tab.testTag),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Box(contentAlignment = Alignment.TopEnd) {
                                            DropNavTabIcon(
                                                tab = tab,
                                                selected = selected,
                                                tint = contentTint,
                                                cutoutColor =
                                                    if (selected) colors.navIndicatorBottom
                                                    else colors.nav,
                                                contentDescription = stringResource(tab.labelRes),
                                                isDownloading = activeDownloadCount > 0,
                                                modifier =
                                                    Modifier.graphicsLayer {
                                                        scaleX = iconScale
                                                        scaleY = iconScale
                                                    },
                                            )
                                            if (
                                                tab == DropTab.DOWNLOADS && activeDownloadCount > 0
                                            ) {
                                                val badgeBg =
                                                    when {
                                                        selected && colors.isBlackLime -> colors.primary
                                                        selected -> colors.darkSurface
                                                        else -> colors.primary
                                                    }
                                                val badgeFg =
                                                    when {
                                                        selected && colors.isBlackLime -> colors.onPrimary
                                                        selected -> colors.primary
                                                        else -> colors.onPrimary
                                                    }
                                                val badgeBorder =
                                                    when {
                                                        selected && colors.isBlackLime -> colors.surface
                                                        selected -> colors.primary
                                                        else -> colors.surface
                                                    }
                                                Box(
                                                    modifier =
                                                        Modifier.offset(x = 7.dp, y = (-3).dp)
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(badgeBg)
                                                            .border(1.dp, badgeBorder, CircleShape),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text =
                                                            if (activeDownloadCount > 9) "9+"
                                                            else activeDownloadCount.toString(),
                                                        style =
                                                            MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 8.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                fontFeatureSettings = "tnum",
                                                            ),
                                                        color = badgeFg,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style =
                                                MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.5.sp,
                                                    lineHeight = 13.sp,
                                                    fontWeight =
                                                        if (selected) FontWeight.Bold
                                                        else FontWeight.Medium,
                                                ),
                                            color = contentTint,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        Row(modifier = Modifier.fillMaxSize().background(colors.bg)) {
            NavigationRail(
                containerColor = colors.nav,
                modifier = Modifier.fillMaxHeight().statusBarsPadding(),
            ) {
                Spacer(Modifier.height(16.dp))
                DropTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationRailItem(
                        selected = selected,
                        onClick = {
                            view.slightHapticFeedback()
                            onSelectTab(tab)
                        },
                        modifier = Modifier.testTag(tab.testTag),
                        icon = {
                            if (tab == DropTab.DOWNLOADS && activeDownloadCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = colors.primary,
                                            contentColor = colors.onPrimary,
                                        ) {
                                            Text(
                                                text =
                                                    if (activeDownloadCount > 9) "9+"
                                                    else activeDownloadCount.toString()
                                            )
                                        }
                                    }
                                ) {
                                    DropNavTabIcon(
                                        tab = tab,
                                        selected = selected,
                                        tint =
                                            if (selected) colors.navSelectedTint
                                            else colors.textSecondary,
                                        cutoutColor =
                                            if (selected) colors.navIndicatorBottom else colors.nav,
                                        contentDescription = stringResource(tab.labelRes),
                                        isDownloading = activeDownloadCount > 0,
                                    )
                                }
                            } else {
                                DropNavTabIcon(
                                    tab = tab,
                                    selected = selected,
                                    tint =
                                        if (selected) colors.navSelectedTint else colors.textSecondary,
                                    cutoutColor =
                                        if (selected) colors.navIndicatorBottom else colors.nav,
                                    contentDescription = stringResource(tab.labelRes),
                                    isDownloading = activeDownloadCount > 0,
                                )
                            }
                        },
                        label = { Text(stringResource(tab.labelRes)) },
                        colors =
                            NavigationRailItemDefaults.colors(
                                selectedIconColor = colors.navSelectedTint,
                                selectedTextColor = colors.text,
                                indicatorColor = colors.navIndicatorBottom,
                                unselectedIconColor = colors.textSecondary,
                                unselectedTextColor = colors.textSecondary,
                            ),
                    )
                }
            }
            VerticalDivider(thickness = 1.dp, color = colors.border)
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
                AnimatedVisibility(
                    visible = showMiniPlayer,
                    enter = slideInVertically { it / 2 } + fadeIn(),
                    exit = slideOutVertically { it / 2 } + fadeOut(),
                ) {
                    DropMiniAudioBar(
                        audioState = audioState,
                        onOpenAudioPlayer = onOpenAudioPlayer,
                        onTogglePlayPause = onToggleAudioPlayPause,
                    )
                }
            }
        }
    }
}
