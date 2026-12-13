package com.junkfood.seal.ui.theme

import android.os.Build
import android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import com.google.android.material.color.MaterialColors
import com.junkfood.seal.ui.common.LocalDropThemeStyle
import com.junkfood.seal.ui.common.LocalFixedColorRoles

fun Color.applyOpacity(enabled: Boolean): Color {
    return if (enabled) this else this.copy(alpha = 0.62f)
}

@Composable
@ReadOnlyComposable
fun Color.harmonizeWith(other: Color) =
    Color(MaterialColors.harmonize(this.toArgb(), other.toArgb()))

@Composable
@ReadOnlyComposable
fun Color.harmonizeWithPrimary(): Color =
    this.harmonizeWith(other = MaterialTheme.colorScheme.primary)

fun DropColors.toMaterialColorScheme(): ColorScheme {
    return lightColorScheme(
        primary = ctaContainer,
        onPrimary = onCta,
        primaryContainer = primarySoft,
        onPrimaryContainer = onPrimarySoft,
        secondary = accentLimeDeep,
        onSecondary = Color.White,
        secondaryContainer = primarySoft,
        onSecondaryContainer = onPrimarySoft,
        tertiary = success,
        onTertiary = Color.White,
        tertiaryContainer = successContainer,
        onTertiaryContainer = onPrimarySoft,
        error = error,
        onError = Color.White,
        errorContainer = errorContainer,
        onErrorContainer = error,
        background = bg,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surface2,
        onSurfaceVariant = textSecondary,
        outline = border,
        outlineVariant = border,
        surfaceContainerLowest = surface,
        surfaceContainerLow = bg,
        surfaceContainer = surface,
        surfaceContainerHigh = surface2,
        surfaceContainerHighest = track,
    )
}

@Composable
fun DropTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = false,
    isHighContrastModeEnabled: Boolean = false,
    themeStyle: DropThemeStyle? = null,
    @Suppress("UNUSED_PARAMETER") isDynamicColorEnabled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current

    LaunchedEffect(Unit) {
        if (!view.isInEditMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.windowInsetsController?.setSystemBarsAppearance(
                APPEARANCE_LIGHT_STATUS_BARS,
                APPEARANCE_LIGHT_STATUS_BARS,
            )
        }
    }

    val selectedStyle = themeStyle ?: LocalDropThemeStyle.current
    val resolvedStyle =
        DropThemeResolver.resolveEffectiveStyle(
            selectedStyle = selectedStyle,
            darkThemeMode = DropThemeResolver.MODE_LIGHT,
            isSystemInDarkTheme = false,
        )
    val dropColors = resolvedStyle.palette(highContrastDark = isHighContrastModeEnabled)
    val colorScheme = dropColors.toMaterialColorScheme()

    val textStyle =
        LocalTextStyle.current.copy(
            color = dropColors.text,
            lineBreak = LineBreak.Paragraph,
            textDirection = TextDirection.Content,
        )

    val fixedRoles =
        FixedColorRoles.fromColorSchemes(
            lightColors = colorScheme,
            darkColors = colorScheme,
        )

    CompositionLocalProvider(
        LocalDropColors provides dropColors,
        LocalDropThemeStyle provides resolvedStyle,
        LocalFixedColorRoles provides fixedRoles,
        LocalTextStyle provides textStyle,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content,
        )
    }
}
