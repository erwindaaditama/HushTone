package com.hushtone.app.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.hushtone.app.model.ThemePreference

@Immutable
data class LiquidGlassPalette(
    val isDark: Boolean,
    val lightProgress: Float,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val orbIce: Color,
    val orbIndigo: Color,
    val orbCyan: Color,
    val contentSurface: Color,
    val contentSurfaceElevated: Color,
    val contentInnerWell: Color,
    val contentBorder: Color,
    val contentBorderActive: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassInnerCard: Color,
    val glassHighlightTop: Color,
    val glassHighlightBottom: Color,
    val glassBorder: Color,
    val glassBorderActive: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentIce: Color,
    val accentIndigo: Color,
    val onAccent: Color,
    val scrim: Color,
    val noiseWhite: Color,
    val noisePink: Color,
    val noiseBrown: Color
)

private val DarkLiquidGlassPalette = LiquidGlassPalette(
    isDark = true,
    lightProgress = 0f,
    bgTop = DarkBgTop,
    bgMid = DarkBgMid,
    bgBottom = DarkBgBottom,
    orbIce = DarkOrbIce,
    orbIndigo = DarkOrbIndigo,
    orbCyan = DarkOrbCyan,
    contentSurface = DarkContentSurface,
    contentSurfaceElevated = DarkContentSurfaceElevated,
    contentInnerWell = DarkContentInnerWell,
    contentBorder = DarkContentBorder,
    contentBorderActive = DarkContentBorderActive,
    glassSurface = DarkGlassSurface,
    glassSurfaceElevated = DarkGlassSurfaceElevated,
    glassInnerCard = DarkGlassInnerCard,
    glassHighlightTop = DarkGlassHighlightTop,
    glassHighlightBottom = DarkGlassHighlightBottom,
    glassBorder = DarkGlassBorder,
    glassBorderActive = DarkGlassBorderActive,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textMuted = DarkTextMuted,
    accentIce = DarkAccentIce,
    accentIndigo = DarkAccentIndigo,
    onAccent = DarkOnAccent,
    scrim = DarkScrim,
    noiseWhite = NoiseWhiteDark,
    noisePink = NoisePinkDark,
    noiseBrown = NoiseBrownDark
)

private val LightLiquidGlassPalette = LiquidGlassPalette(
    isDark = false,
    lightProgress = 1f,
    bgTop = LightBgTop,
    bgMid = LightBgMid,
    bgBottom = LightBgBottom,
    orbIce = LightOrbIce,
    orbIndigo = LightOrbIndigo,
    orbCyan = LightOrbCyan,
    contentSurface = LightContentSurface,
    contentSurfaceElevated = LightContentSurfaceElevated,
    contentInnerWell = LightContentInnerWell,
    contentBorder = LightContentBorder,
    contentBorderActive = LightContentBorderActive,
    glassSurface = LightGlassSurface,
    glassSurfaceElevated = LightGlassSurfaceElevated,
    glassInnerCard = LightGlassInnerCard,
    glassHighlightTop = LightGlassHighlightTop,
    glassHighlightBottom = LightGlassHighlightBottom,
    glassBorder = LightGlassBorder,
    glassBorderActive = LightGlassBorderActive,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted,
    accentIce = LightAccentIce,
    accentIndigo = LightAccentIndigo,
    onAccent = LightOnAccent,
    scrim = LightScrim,
    noiseWhite = NoiseWhiteLight,
    noisePink = NoisePinkLight,
    noiseBrown = NoiseBrownLight
)

val LocalLiquidGlass = staticCompositionLocalOf { DarkLiquidGlassPalette }

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccentIce,
    onPrimary = DarkOnAccent,
    secondary = DarkAccentIndigo,
    onSecondary = DarkOnAccent,
    background = DarkBgTop,
    onBackground = DarkTextPrimary,
    surface = DarkContentSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkContentInnerWell,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkContentBorder
)

private val LightColorScheme = lightColorScheme(
    primary = LightAccentIce,
    onPrimary = LightOnAccent,
    secondary = LightAccentIndigo,
    onSecondary = LightOnAccent,
    background = LightBgTop,
    onBackground = LightTextPrimary,
    surface = LightContentSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightContentInnerWell,
    onSurfaceVariant = LightTextSecondary,
    outline = LightContentBorder
)

private fun lerpPalette(
    dark: LiquidGlassPalette,
    light: LiquidGlassPalette,
    fraction: Float
): LiquidGlassPalette {
    val t = fraction.coerceIn(0f, 1f)
    if (t <= 0.0001f) return dark
    if (t >= 0.9999f) return light
    return LiquidGlassPalette(
        isDark = t < 0.5f,
        lightProgress = t,
        bgTop = lerp(dark.bgTop, light.bgTop, t),
        bgMid = lerp(dark.bgMid, light.bgMid, t),
        bgBottom = lerp(dark.bgBottom, light.bgBottom, t),
        orbIce = lerp(dark.orbIce, light.orbIce, t),
        orbIndigo = lerp(dark.orbIndigo, light.orbIndigo, t),
        orbCyan = lerp(dark.orbCyan, light.orbCyan, t),
        contentSurface = lerp(dark.contentSurface, light.contentSurface, t),
        contentSurfaceElevated = lerp(dark.contentSurfaceElevated, light.contentSurfaceElevated, t),
        contentInnerWell = lerp(dark.contentInnerWell, light.contentInnerWell, t),
        contentBorder = lerp(dark.contentBorder, light.contentBorder, t),
        contentBorderActive = lerp(dark.contentBorderActive, light.contentBorderActive, t),
        glassSurface = lerp(dark.glassSurface, light.glassSurface, t),
        glassSurfaceElevated = lerp(dark.glassSurfaceElevated, light.glassSurfaceElevated, t),
        glassInnerCard = lerp(dark.glassInnerCard, light.glassInnerCard, t),
        glassHighlightTop = lerp(dark.glassHighlightTop, light.glassHighlightTop, t),
        glassHighlightBottom = lerp(dark.glassHighlightBottom, light.glassHighlightBottom, t),
        glassBorder = lerp(dark.glassBorder, light.glassBorder, t),
        glassBorderActive = lerp(dark.glassBorderActive, light.glassBorderActive, t),
        textPrimary = lerp(dark.textPrimary, light.textPrimary, t),
        textSecondary = lerp(dark.textSecondary, light.textSecondary, t),
        textMuted = lerp(dark.textMuted, light.textMuted, t),
        accentIce = lerp(dark.accentIce, light.accentIce, t),
        accentIndigo = lerp(dark.accentIndigo, light.accentIndigo, t),
        onAccent = lerp(dark.onAccent, light.onAccent, t),
        scrim = lerp(dark.scrim, light.scrim, t),
        noiseWhite = lerp(dark.noiseWhite, light.noiseWhite, t),
        noisePink = lerp(dark.noisePink, light.noisePink, t),
        noiseBrown = lerp(dark.noiseBrown, light.noiseBrown, t)
    )
}

private fun lerpColorScheme(
    dark: ColorScheme,
    light: ColorScheme,
    fraction: Float
): ColorScheme {
    val t = fraction.coerceIn(0f, 1f)
    if (t <= 0.0001f) return dark
    if (t >= 0.9999f) return light
    return dark.copy(
        primary = lerp(dark.primary, light.primary, t),
        onPrimary = lerp(dark.onPrimary, light.onPrimary, t),
        secondary = lerp(dark.secondary, light.secondary, t),
        onSecondary = lerp(dark.onSecondary, light.onSecondary, t),
        background = lerp(dark.background, light.background, t),
        onBackground = lerp(dark.onBackground, light.onBackground, t),
        surface = lerp(dark.surface, light.surface, t),
        onSurface = lerp(dark.onSurface, light.onSurface, t),
        surfaceVariant = lerp(dark.surfaceVariant, light.surfaceVariant, t),
        onSurfaceVariant = lerp(dark.onSurfaceVariant, light.onSurfaceVariant, t),
        outline = lerp(dark.outline, light.outline, t)
    )
}

@Composable
fun LuminaNoiseTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> systemDark
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }

    val lightProgress by animateFloatAsState(
        targetValue = if (useDarkTheme) 0f else 1f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "themeLightProgress"
    )

    val glassPalette = lerpPalette(DarkLiquidGlassPalette, LightLiquidGlassPalette, lightProgress)
    val colorScheme = lerpColorScheme(DarkColorScheme, LightColorScheme, lightProgress)

    CompositionLocalProvider(LocalLiquidGlass provides glassPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LuminaTypography,
            content = content
        )
    }
}
