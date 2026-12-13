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
    val isBlackLime: Boolean = false,
    val secondaryLime: Color = Color(0xFF81DA14),
    val secondaryBlack: Color = Color(0xFF23281F),
    val ctaContainer: Color = primary,
    val onCta: Color = onPrimary,
    val ctaBorder: Color = Color.Transparent,
    val ctaShadow: Color = limeStroke,
    val brandHighlight: Color = text,
    val headerBadgeBgStart: Color = Color(0xFFD5FA48),
    val headerBadgeBgEnd: Color = primary,
    val headerBadgeBorder: Color = Color(0xFFE7FF96),
    val headerBadgeArrow: Color = onPrimary,
    val headerBadgeTray: Color = onPrimary,
    val headerSettingsBg: Color = surface,
    val headerSettingsTint: Color = text,
    val headerSettingsBorder: Color = border,
    val headerSettingsShadow: Color = Color.Transparent,
    val navSurfaceBottom: Color = Color(0xFFF9FAF7),
    val navIndicatorTop: Color = Color(0xFFC9FA2D),
    val navIndicatorBottom: Color = primary,
    val navIndicatorBorder: Color = Color(0xFF8BE216).copy(alpha = 0.45f),
    val navIndicatorShadow: Color = limeStroke,
    val navSelectedTint: Color = onPrimary,
    val navShowDividers: Boolean = false,
    val showSectionAccentBar: Boolean = false,
    val engineCardStart: Color = primarySoft,
    val engineCardEnd: Color = Color(0xFFF6FDE7),
    val engineCardBorder: Color = Color(0xFFD7F2A3),
    val engineCornerWash: Color = primary.copy(alpha = 0.25f),
    val engineBoltBg: Color = Color(0xFFD8F59C),
    val engineBoltBorder: Color = Color(0xFFBFEA72),
    val engineBoltTint: Color = onPrimary,
    val engineCheckBg: Color = limeStroke,
    val actionPrimaryTileBg: Color = darkSurface,
    val actionPrimaryTileTint: Color = Color.White,
    val actionSecondaryTileBg: Color = primarySoft,
    val actionSecondaryTileTint: Color = accentLimeDeep,
    val actionNeutralTileBg: Color = surface2,
    val actionNeutralTileTint: Color = text,
    val tileCornerWash: Color = primarySoft.copy(alpha = 0.45f),
    val chipSelectedContainer: Color = primary,
    val chipSelectedContent: Color = onPrimary,
    val chipSelectedBorder: Color = limeStroke,
    val circleActionBg: Color = primary,
    val circleActionContent: Color = onPrimary,
    val circleActionBorder: Color = limeStroke.copy(alpha = 0.55f),
    val completedStripBorder: Color = Color(0xFFC7ECA0),
    val softBorderAccent: Color = Color(0xFFD5F09E),
    val darkSurfaceElevated: Color = Color(0xFF23281F),
    val darkSurfaceBorder: Color = Color(0xFF2B3027),
    val darkSurfaceTrack: Color = Color(0xFF2D3328),
    val sheetGlassTop: Color = Color(0xFFF3FDE2),
    val sheetGlassMid: Color = Color(0xFFE3F9B4),
    val sheetGlassBottom: Color = Color(0xFFD2F390),
    val sheetBorderTop: Color = Color.White.copy(alpha = 0.92f),
    val sheetBorderMid: Color = primary.copy(alpha = 0.55f),
    val sheetBorderBottom: Color = limeStroke.copy(alpha = 0.35f),
    val sheetGlowColor: Color = primary,
    val onboardingWaveBackStart: Color = Color(0xFF8BE216),
    val onboardingWaveBackEnd: Color = Color(0xFF72C90C),
    val onboardingWaveFrontStart: Color = Color(0xFFA7EF28),
    val onboardingWaveFrontEnd: Color = Color(0xFF8CE119),
    val onboardingIconStart: Color = Color(0xFFB4F329),
    val onboardingIconEnd: Color = Color(0xFF53AA05),
    val onboardingIconShadow: Color = Color(0xFF3E7802),
    val onboardingSkipBg: Color = Color.White.copy(alpha = 0.28f),
    val onboardingSkipText: Color = onPrimary,
    val onboardingPlayShadow: Color = Color(0xFFDDE5CF),
) {
    // Video player viewport colors
    val videoBg: Color = Color(0xFF0E120C)
    val videoFrame: Color = Color(0xFF1A2016)
    val videoTrack: Color = Color(0xFF343D2D)
    val videoProgress: Color = primary
    val videoPauseBtn: Color = primary
    val videoPauseIcon: Color = onPrimary
    val videoFrameLabel: Color = Color(0xFFD5DCCD)
    val videoText: Color = Color(0xFFFFFFFF)
}

enum class DropThemeStyle(val key: String, val isDarkDefault: Boolean) {
    LEMON(key = "lemon", isDarkDefault = false),
    BLACK_LIME(key = "black_lime", isDarkDefault = false),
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

val BlackLimeDropColors =
    DropColors(
        bg = Color(0xFFF4F5F1),
        surface = Color(0xFFFFFFFF),
        surface2 = Color(0xFFEEF0E9),
        track = Color(0xFFE1E3DC),
        border = Color(0xFFE1E3DC),
        nav = Color(0xFFFFFFFF),
        text = Color(0xFF080808),
        textSecondary = Color(0xFF555555),
        primary = Color(0xFFA6E900),
        onPrimary = Color(0xFF080808),
        primarySoft = Color(0xFFEAF6C8),
        onPrimarySoft = Color(0xFF080808),
        info = Color(0xFF3E6800),
        infoContainer = Color(0xFFEAF6C8),
        warning = Color(0xFF92400E),
        warningContainer = Color(0xFFFEF3C7),
        success = Color(0xFF3A7304),
        successContainer = Color(0xFFE8F7C6),
        error = Color(0xFFB91C1C),
        errorContainer = Color(0xFFFCE8E8),
        chartArchives = Color(0xFF8CC900),
        chartMusic = Color(0xFF547E00),
        chartImages = Color(0xFFA6E900),
        chartApks = Color(0xFF181818),
        chartOther = Color(0xFF555555),
        isDark = false,
        accentLimeDeep = Color(0xFF4F7A00),
        limeStroke = Color(0xFF8CC900),
        darkSurface = Color(0xFF080808),
        onDarkSurface = Color(0xFFFFFFFF),
        darkSurfaceMuted = Color(0xFFD4D7CE),
        heroGradientTop = Color(0xFFF4F5F1),
        heroGradientMid = Color(0xFFEEF0E9),
        heroGradientBottom = Color(0xFFE5ECDA),
        completedStripStart = Color(0xFFEEF7D2),
        completedStripEnd = Color(0xFFDEF3A1),
        isBlackLime = true,
        secondaryLime = Color(0xFF8CC900),
        secondaryBlack = Color(0xFF181818),
        ctaContainer = Color(0xFF080808),
        onCta = Color(0xFFFFFFFF),
        ctaBorder = Color(0xFFA6E900),
        ctaShadow = Color(0xFFA6E900),
        brandHighlight = Color(0xFF8CC900),
        headerBadgeBgStart = Color(0xFF181818),
        headerBadgeBgEnd = Color(0xFF080808),
        headerBadgeBorder = Color(0xFFA6E900).copy(alpha = 0.72f),
        headerBadgeArrow = Color(0xFFFFFFFF),
        headerBadgeTray = Color(0xFFA6E900),
        headerSettingsBg = Color(0xFF080808),
        headerSettingsTint = Color(0xFFFFFFFF),
        headerSettingsBorder = Color(0xFFA6E900),
        headerSettingsShadow = Color(0xFFA6E900),
        navSurfaceBottom = Color(0xFFF9FAF7),
        navIndicatorTop = Color(0xFF181818),
        navIndicatorBottom = Color(0xFF080808),
        navIndicatorBorder = Color(0xFFA6E900).copy(alpha = 0.85f),
        navIndicatorShadow = Color(0xFFA6E900),
        navSelectedTint = Color(0xFFA6E900),
        navShowDividers = true,
        showSectionAccentBar = true,
        engineCardStart = Color(0xFFFFFFFF),
        engineCardEnd = Color(0xFFFFFFFF),
        engineCardBorder = Color(0xFFCDE988),
        engineCornerWash = Color(0xFFA6E900).copy(alpha = 0.34f),
        engineBoltBg = Color(0xFF080808),
        engineBoltBorder = Color(0xFFA6E900),
        engineBoltTint = Color(0xFFFFFFFF),
        engineCheckBg = Color(0xFF8CC900),
        actionPrimaryTileBg = Color(0xFF080808),
        actionPrimaryTileTint = Color(0xFFFFFFFF),
        actionSecondaryTileBg = Color(0xFF080808),
        actionSecondaryTileTint = Color(0xFFFFFFFF),
        actionNeutralTileBg = Color(0xFF080808),
        actionNeutralTileTint = Color(0xFFFFFFFF),
        tileCornerWash = Color(0xFFA6E900).copy(alpha = 0.36f),
        chipSelectedContainer = Color(0xFF080808),
        chipSelectedContent = Color(0xFFA6E900),
        chipSelectedBorder = Color(0xFFA6E900),
        circleActionBg = Color(0xFF080808),
        circleActionContent = Color(0xFFA6E900),
        circleActionBorder = Color(0xFFA6E900).copy(alpha = 0.85f),
        completedStripBorder = Color(0xFF8CC900),
        softBorderAccent = Color(0xFFCDE988),
        darkSurfaceElevated = Color(0xFF181818),
        darkSurfaceBorder = Color(0xFF2B2B2B),
        darkSurfaceTrack = Color(0xFF262626),
        sheetGlassTop = Color(0xFFFFFFFF),
        sheetGlassMid = Color(0xFFF4F5F1),
        sheetGlassBottom = Color(0xFFEEF0E9),
        sheetBorderTop = Color.White,
        sheetBorderMid = Color(0xFFA6E900).copy(alpha = 0.65f),
        sheetBorderBottom = Color(0xFF8CC900).copy(alpha = 0.45f),
        sheetGlowColor = Color(0xFFA6E900),
        onboardingWaveBackStart = Color(0xFFE6F3C2),
        onboardingWaveBackEnd = Color(0xFFD6EFA0),
        onboardingWaveFrontStart = Color(0xFFEEF0E9),
        onboardingWaveFrontEnd = Color(0xFFF4F5F1),
        onboardingIconStart = Color(0xFF181818),
        onboardingIconEnd = Color(0xFF080808),
        onboardingIconShadow = Color(0xFFA6E900),
        onboardingSkipBg = Color(0xFF080808).copy(alpha = 0.08f),
        onboardingSkipText = Color(0xFF080808),
        onboardingPlayShadow = Color(0xFFE1E3DC),
    )

// Unified single Lemon-Lime palette across legacy aliases
val LightDropColors = LemonDropColors
val DarkDropColors = LemonDropColors
val DarkCamelDropColors = LemonDropColors
val WarmLightDropColors = LemonDropColors
val ProvisionalTheme4Colors = LemonDropColors

fun DropThemeStyle.palette(@Suppress("UNUSED_PARAMETER") highContrastDark: Boolean = false): DropColors =
    when (this) {
        DropThemeStyle.BLACK_LIME -> BlackLimeDropColors
        else -> LemonDropColors
    }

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
    ): DropThemeStyle =
        when (selectedStyle) {
            DropThemeStyle.BLACK_LIME -> DropThemeStyle.BLACK_LIME
            else -> DropThemeStyle.LEMON
        }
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
