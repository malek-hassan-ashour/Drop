package com.junkfood.seal.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DropColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val track: Color,
    val border: Color,
    val nav: Color,
    val text: Color,
    val textSecondary: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val onPrimarySoft: Color,
    val info: Color,
    val infoContainer: Color,
    val warning: Color = Color(0xFFB45309),
    val warningContainer: Color = Color(0xFFFEF3C7),
    val success: Color,
    val successContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val chartArchives: Color,
    val chartMusic: Color,
    val chartImages: Color,
    val chartApks: Color,
    val chartOther: Color,
    val isDark: Boolean,
    val accentLimeDeep: Color = Color(0xFF5CA808),
    val limeStroke: Color = Color(0xFF81DA14),
    val darkSurface: Color = Color(0xFF151813),
    val onDarkSurface: Color = Color(0xFFFFFFFF),
    val darkSurfaceMuted: Color = Color(0xFF9EA598),
    val heroGradientTop: Color = Color(0xFFD6F949),
    val heroGradientMid: Color = Color(0xFFA0E91D),
    val heroGradientBottom: Color = Color(0xFF7AD614),
    val completedStripStart: Color = Color(0xFFF0FBD9),
    val completedStripEnd: Color = Color(0xFFDCF6A4),
) {
    // Video player viewport colors
    val videoBg: Color = Color(0xFF0E120C)
    val videoFrame: Color = Color(0xFF1A2016)
    val videoTrack: Color = Color(0xFF343D2D)
    val videoProgress: Color = Color(0xFFBDF51B)
    val videoPauseBtn: Color = Color(0xFFBDF51B)
    val videoPauseIcon: Color = Color(0xFF000000)
    val videoFrameLabel: Color = Color(0xFFD5DCCD)
    val videoText: Color = Color(0xFFFFFFFF)
}

enum class DropThemeStyle(val key: String, val isDarkDefault: Boolean) {
    LEMON(key = "lemon", isDarkDefault = false),
    DARK(key = "dark", isDarkDefault = false),
    DARK_CAMEL(key = "dark_camel", isDarkDefault = false),
    WARM_LIGHT(key = "warm_light", isDarkDefault = false),
    THEME_4(key = "theme_4", isDarkDefault = false);

    companion object {
        fun fromKey(key: String?): DropThemeStyle =
            entries.firstOrNull { it.key == key } ?: LEMON
    }
}

val LemonDropColors =
    DropColors(
        bg = Color(0xFFF5F7F2),
        surface = Color(0xFFFFFFFF),
        surface2 = Color(0xFFEEF1EA),
        track = Color(0xFFE1E6DC),
        border = Color(0xFFDDE3D6),
        nav = Color(0xFFFFFFFF),
        text = Color(0xFF000000),
        textSecondary = Color(0xFF1A1D18),
        primary = Color(0xFFBDF51B),
        onPrimary = Color(0xFF000000),
        primarySoft = Color(0xFFEAF9CB),
        onPrimarySoft = Color(0xFF000000),
        info = Color(0xFF2D5E02),
        infoContainer = Color(0xFFE9F8CD),
        warning = Color(0xFF92400E),
        warningContainer = Color(0xFFFEF3C7),
        success = Color(0xFF3A7304),
        successContainer = Color(0xFFE7F8C8),
        error = Color(0xFFB91C1C),
        errorContainer = Color(0xFFFCE8E8),
        chartArchives = Color(0xFF72CA0D),
        chartMusic = Color(0xFF4B9E05),
        chartImages = Color(0xFF9DE61E),
        chartApks = Color(0xFF2F6E03),
        chartOther = Color(0xFF545B4E),
        isDark = false,
        accentLimeDeep = Color(0xFF3E7804),
        limeStroke = Color(0xFF81DA14),
        darkSurface = Color(0xFF151813),
        onDarkSurface = Color(0xFFFFFFFF),
        darkSurfaceMuted = Color(0xFFD6DDD0),
        heroGradientTop = Color(0xFFD6F949),
        heroGradientMid = Color(0xFFA0E91D),
        heroGradientBottom = Color(0xFF7AD614),
        completedStripStart = Color(0xFFF0FBD9),
        completedStripEnd = Color(0xFFDCF6A4),
    )

// Unified single Lemon-Lime palette across all aliases
val LightDropColors = LemonDropColors
val DarkDropColors = LemonDropColors
val DarkCamelDropColors = LemonDropColors
val WarmLightDropColors = LemonDropColors
val ProvisionalTheme4Colors = LemonDropColors

fun DropThemeStyle.palette(@Suppress("UNUSED_PARAMETER") highContrastDark: Boolean = false): DropColors =
    LemonDropColors

object DropThemeResolver {
    const val MODE_FOLLOW_SYSTEM = 1
    const val MODE_DARK = 2
    const val MODE_LIGHT = 3

    fun resolveEffectiveStyle(
        selectedStyle: DropThemeStyle,
        @Suppress("UNUSED_PARAMETER") darkThemeMode: Int,
        @Suppress("UNUSED_PARAMETER") isSystemInDarkTheme: Boolean,
        @Suppress("UNUSED_PARAMETER") preferredDarkStyle: DropThemeStyle = DropThemeStyle.LEMON,
        @Suppress("UNUSED_PARAMETER") preferredLightStyle: DropThemeStyle = DropThemeStyle.LEMON,
    ): DropThemeStyle = DropThemeStyle.LEMON
}

object DropDimens {
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space10 = 10.dp
    val Space12 = 12.dp
    val Space14 = 14.dp
    val Space16 = 16.dp
    val Space20 = 20.dp
    val Space24 = 24.dp
    val Space32 = 32.dp

    val RadiusBadge = 12.dp
    val RadiusButton = 28.dp
    val RadiusInput = 16.dp
    val RadiusCategory = 24.dp
    val RadiusCard = 24.dp
    val RadiusPill = 28.dp
    val RadiusNav = 36.dp

    val TouchTarget = 48.dp
    val IconButtonSize = 44.dp
    val PrimaryControlHeight = 54.dp
    val SecondaryButtonHeight = 52.dp
    val SearchBarHeight = 48.dp
    val FilterPillHeight = 40.dp
    val ActionButtonHeight = 48.dp

    val CardElevation = 4.dp
    val CardElevationSubtle = 3.dp
    val CardBorderWidth = 1.dp

    val NavBarHeight = 68.dp
    val NavBarBottomMargin = 14.dp
    val NavBarHorizontalPadding = 12.dp
    val NavBarElevation = 6.dp
    val NavBarIconSize = 24.dp
    val NavBarScrollClearance = 104.dp

    val DownloadItemMinHeight = 88.dp
    val DownloadThumbnailSize = 64.dp
    val DownloadProgressHeight = 6.dp
}

val LocalDropColors = staticCompositionLocalOf { LemonDropColors }

object DropTheme {
    val colors: DropColors
        @Composable @ReadOnlyComposable get() = LocalDropColors.current
}
