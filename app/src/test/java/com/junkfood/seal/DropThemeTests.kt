package com.junkfood.seal

import androidx.compose.ui.graphics.Color
import com.junkfood.seal.ui.theme.BlackLimeDropColors
import com.junkfood.seal.ui.theme.DropThemeResolver
import com.junkfood.seal.ui.theme.DropThemeStyle
import com.junkfood.seal.ui.theme.LemonDropColors
import com.junkfood.seal.ui.theme.palette
import com.junkfood.seal.ui.theme.toMaterialColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DropThemeTests {

    @Test
    fun themeStylesResolveExpectedPalettesAndKeys() {
        assertEquals(DropThemeStyle.LEMON, DropThemeStyle.fromKey("lemon"))
        assertEquals(DropThemeStyle.BLACK_LIME, DropThemeStyle.fromKey("black_lime"))
        assertEquals(DropThemeStyle.LEMON, DropThemeStyle.fromKey("unknown_key"))
        assertEquals(DropThemeStyle.LEMON, DropThemeStyle.fromKey(null))

        listOf(
            DropThemeStyle.LEMON,
            DropThemeStyle.DARK,
            DropThemeStyle.DARK_CAMEL,
            DropThemeStyle.WARM_LIGHT,
            DropThemeStyle.THEME_4,
        ).forEach { style ->
            assertEquals(LemonDropColors, style.palette())
            assertEquals(LemonDropColors, style.palette(highContrastDark = true))
            assertFalse(style.palette().isDark)
        }

        assertEquals(BlackLimeDropColors, DropThemeStyle.BLACK_LIME.palette())
        assertEquals(BlackLimeDropColors, DropThemeStyle.BLACK_LIME.palette(highContrastDark = true))
        assertFalse(DropThemeStyle.BLACK_LIME.palette().isDark)
    }

    @Test
    fun lemonPaletteMatchesReferenceColors() {
        assertEquals(Color(0xFFF5F7F2), LemonDropColors.bg)
        assertEquals(Color(0xFFFFFFFF), LemonDropColors.surface)
        assertEquals(Color(0xFFBDF51B), LemonDropColors.primary)
        assertEquals(Color(0xFF000000), LemonDropColors.onPrimary)
        assertEquals(Color(0xFF000000), LemonDropColors.text)
        assertEquals(Color(0xFF1A1D18), LemonDropColors.textSecondary)
        assertEquals(Color(0xFFEAF9CB), LemonDropColors.primarySoft)
        assertEquals(Color(0xFF151813), LemonDropColors.darkSurface)
        assertFalse(LemonDropColors.isBlackLime)
    }

    @Test
    fun blackLimePaletteMatchesApprovedReferenceColors() {
        assertEquals(Color(0xFFF4F5F1), BlackLimeDropColors.bg)
        assertEquals(Color(0xFFFFFFFF), BlackLimeDropColors.surface)
        assertEquals(Color(0xFFEEF0E9), BlackLimeDropColors.surface2)
        assertEquals(Color(0xFF080808), BlackLimeDropColors.darkSurface)
        assertEquals(Color(0xFF181818), BlackLimeDropColors.secondaryBlack)
        assertEquals(Color(0xFFA6E900), BlackLimeDropColors.primary)
        assertEquals(Color(0xFF8CC900), BlackLimeDropColors.secondaryLime)
        assertEquals(Color(0xFF080808), BlackLimeDropColors.text)
        assertEquals(Color(0xFF555555), BlackLimeDropColors.textSecondary)
        assertEquals(Color(0xFFE1E3DC), BlackLimeDropColors.border)
        assertEquals(Color(0xFF080808), BlackLimeDropColors.ctaContainer)
        assertEquals(Color(0xFFFFFFFF), BlackLimeDropColors.onCta)
        assertEquals(Color(0xFFA6E900), BlackLimeDropColors.ctaBorder)
        assertEquals(Color(0xFF080808), BlackLimeDropColors.navIndicatorBottom)
        assertEquals(Color(0xFFA6E900), BlackLimeDropColors.navSelectedTint)
        assertTrue(BlackLimeDropColors.isBlackLime)
        assertTrue(BlackLimeDropColors.navShowDividers)
        assertTrue(BlackLimeDropColors.showSectionAccentBar)
    }

    @Test
    fun materialColorScheme_preservesLemonTokens() {
        val scheme = DropThemeStyle.LEMON.palette().toMaterialColorScheme()
        assertEquals(LemonDropColors.primary, scheme.primary)
        assertEquals(LemonDropColors.onPrimary, scheme.onPrimary)
        assertEquals(LemonDropColors.bg, scheme.background)
        assertEquals(LemonDropColors.surface, scheme.surface)
    }

    @Test
    fun materialColorScheme_mapsBlackLimeCtaTokens() {
        val scheme = DropThemeStyle.BLACK_LIME.palette().toMaterialColorScheme()
        assertEquals(Color(0xFF080808), scheme.primary)
        assertEquals(Color(0xFFFFFFFF), scheme.onPrimary)
        assertEquals(Color(0xFFF4F5F1), scheme.background)
        assertEquals(Color(0xFFFFFFFF), scheme.surface)
    }

    @Test
    fun themeResolver_resolvesLegacyToLemonAndPreservesBlackLime() {
        assertEquals(
            DropThemeStyle.LEMON,
            DropThemeResolver.resolveEffectiveStyle(
                selectedStyle = DropThemeStyle.DARK,
                darkThemeMode = DropThemeResolver.MODE_DARK,
                isSystemInDarkTheme = true,
            ),
        )
        assertEquals(
            DropThemeStyle.BLACK_LIME,
            DropThemeResolver.resolveEffectiveStyle(
                selectedStyle = DropThemeStyle.BLACK_LIME,
                darkThemeMode = DropThemeResolver.MODE_DARK,
                isSystemInDarkTheme = true,
            ),
        )
    }
}
