package com.junkfood.seal

import androidx.compose.ui.graphics.Color
import com.junkfood.seal.ui.theme.DropThemeResolver
import com.junkfood.seal.ui.theme.DropThemeStyle
import com.junkfood.seal.ui.theme.LemonDropColors
import com.junkfood.seal.ui.theme.palette
import com.junkfood.seal.ui.theme.toMaterialColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DropThemeTests {

    @Test
    fun lemonThemeIsDefaultAndUnifiedAcrossStyles() {
        assertEquals(DropThemeStyle.LEMON, DropThemeStyle.fromKey("lemon"))
        assertEquals(DropThemeStyle.LEMON, DropThemeStyle.fromKey("unknown_key"))
        assertEquals(DropThemeStyle.LEMON, DropThemeStyle.fromKey(null))

        DropThemeStyle.entries.forEach { style ->
            assertEquals(LemonDropColors, style.palette())
            assertEquals(LemonDropColors, style.palette(highContrastDark = true))
            assertFalse(style.palette().isDark)
        }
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
    fun themeResolver_alwaysResolvesToLemon() {
        assertEquals(
            DropThemeStyle.LEMON,
            DropThemeResolver.resolveEffectiveStyle(
                selectedStyle = DropThemeStyle.DARK,
                darkThemeMode = DropThemeResolver.MODE_DARK,
                isSystemInDarkTheme = true,
            ),
        )
    }
}
