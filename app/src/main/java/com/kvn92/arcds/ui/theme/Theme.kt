package com.kvn92.arcds.ui.theme

import android.animation.ValueAnimator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.kvn92.arcds.core.system.EffectiveOptimizationConfig
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.ConsoleThemePack

@Immutable
data class ConsoleThemeTokens(
    val pack: ConsoleThemePack,
    val background: Color,
    val backgroundElevated: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorder: Color,
    val glassRimLight: Color,
    val scrim: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val showSilkWaves: Boolean,
    val waveCount: Int,
    val waveIntensity: Float,
    val showScanlines: Boolean,
    val bloomAlphaMultiplier: Float,
    val showBokehMotes: Boolean,
    val pageBackground: Color = if (pack == ConsoleThemePack.OLED_PITCH_BLACK) {
        Color(0xFF000000)
    } else {
        background.copy(alpha = 0.98f)
    },
    val cardSurface: Color = if (pack == ConsoleThemePack.OLED_PITCH_BLACK) {
        Color(0xFF06080D)
    } else {
        backgroundElevated.copy(alpha = 0.86f)
    },
    val cardSurfaceStrong: Color = if (pack == ConsoleThemePack.OLED_PITCH_BLACK) {
        Color(0xFF080B11)
    } else {
        glassSurfaceStrong.copy(alpha = 0.92f)
    },
    val inactivePaneAlpha: Float = 0.52f,
    val railTransitionDurationMs: Int = 200
) {
    val isOled: Boolean
        get() = pack == ConsoleThemePack.OLED_PITCH_BLACK

    fun railDurationMs(reduceMotion: Boolean): Int =
        if (reduceMotion) 0 else railTransitionDurationMs

    fun onAccentColor(accent: Color = primaryAccent): Color =
        if (accent.luminance() > 0.45f) LauncherColors.OnLightAccent else Color.White

    fun railSurfaceBrush(): Brush = if (isOled) {
        Brush.horizontalGradient(
            listOf(
                pageBackground.copy(alpha = 0.72f),
                cardSurface.copy(alpha = 0.56f)
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                glassSurfaceStrong.copy(alpha = 0.62f),
                glassSurfaceStrong.copy(alpha = 0.34f)
            )
        )
    }
}

object ConsoleThemeCatalog {
    fun forPack(pack: ConsoleThemePack): ConsoleThemeTokens = when (pack) {
        ConsoleThemePack.OBSIDIAN_GLASS -> ConsoleThemeTokens(
            pack = pack,
            background = LauncherColors.Background,
            backgroundElevated = LauncherColors.BackgroundElevated,
            surface = LauncherColors.Surface,
            surfaceVariant = LauncherColors.SurfaceVariant,
            glassSurface = Color(0xCC111722),
            glassSurfaceStrong = Color(0xEB151D2B),
            glassBorder = Color(0x28FFFFFF),
            glassRimLight = Color(0x42FFFFFF),
            scrim = Color(0xA606090F),
            primaryAccent = LauncherColors.FocusCyan,
            secondaryAccent = LauncherColors.AccentAmber,
            showSilkWaves = true,
            waveCount = 3,
            waveIntensity = 1.0f,
            showScanlines = false,
            bloomAlphaMultiplier = 1.0f,
            showBokehMotes = true
        )
        ConsoleThemePack.XMB_SILK_WAVE -> ConsoleThemeTokens(
            pack = pack,
            background = Color(0xFF060B1E),
            backgroundElevated = Color(0xFF0C1633),
            surface = Color(0xFF101D3F),
            surfaceVariant = Color(0xFF162854),
            glassSurface = Color(0xCC0D1838),
            glassSurfaceStrong = Color(0xEC112047),
            glassBorder = Color(0x3082D4FF),
            glassRimLight = Color(0x4DA8DFFF),
            scrim = Color(0xAD040814),
            primaryAccent = Color(0xFF60C5FF),
            secondaryAccent = Color(0xFFB388FF),
            showSilkWaves = true,
            waveCount = 5,
            waveIntensity = 1.65f,
            showScanlines = false,
            bloomAlphaMultiplier = 1.25f,
            showBokehMotes = true
        )
        ConsoleThemePack.HANDHELD_MINIMAL -> ConsoleThemeTokens(
            pack = pack,
            background = Color(0xFF12151B),
            backgroundElevated = Color(0xFF191D26),
            surface = Color(0xFF1E232D),
            surfaceVariant = Color(0xFF262D3A),
            glassSurface = Color(0xD6191D26),
            glassSurfaceStrong = Color(0xF21E232D),
            glassBorder = Color(0x24FFFFFF),
            glassRimLight = Color(0x3CFFFFFF),
            scrim = Color(0xA80C0E13),
            primaryAccent = Color(0xFF7DD3FC),
            secondaryAccent = Color(0xFFFDE68A),
            showSilkWaves = false,
            waveCount = 0,
            waveIntensity = 0f,
            showScanlines = false,
            bloomAlphaMultiplier = 0.45f,
            showBokehMotes = false
        )
        ConsoleThemePack.RETRO_CRT_GLOW -> ConsoleThemeTokens(
            pack = pack,
            background = Color(0xFF090B0E),
            backgroundElevated = Color(0xFF111618),
            surface = Color(0xFF151C1E),
            surfaceVariant = Color(0xFF1E282B),
            glassSurface = Color(0xD6101618),
            glassSurfaceStrong = Color(0xF2141D20),
            glassBorder = Color(0x324ADE80),
            glassRimLight = Color(0x4D86EFAC),
            scrim = Color(0xB3050809),
            primaryAccent = Color(0xFF4ADE80),
            secondaryAccent = Color(0xFFFBBF24),
            showSilkWaves = true,
            waveCount = 2,
            waveIntensity = 0.65f,
            showScanlines = true,
            bloomAlphaMultiplier = 1.05f,
            showBokehMotes = false
        )
        ConsoleThemePack.OLED_PITCH_BLACK -> ConsoleThemeTokens(
            pack = pack,
            background = Color(0xFF000000),
            backgroundElevated = Color(0xFF050507),
            surface = Color(0xFF0A0A0D),
            surfaceVariant = Color(0xFF121218),
            glassSurface = Color(0xF0000000),
            glassSurfaceStrong = Color(0xFF000000),
            glassBorder = Color(0x28FFFFFF),
            glassRimLight = Color(0x42FFFFFF),
            scrim = Color(0xCC000000),
            primaryAccent = Color(0xFF38BDF8),
            secondaryAccent = Color(0xFFF59E0B),
            showSilkWaves = false,
            waveCount = 0,
            waveIntensity = 0f,
            showScanlines = false,
            bloomAlphaMultiplier = 0.35f,
            showBokehMotes = false
        )
    }
}

val LocalConsoleTheme = staticCompositionLocalOf {
    ConsoleThemeCatalog.forPack(ConsoleThemePack.OBSIDIAN_GLASS)
}

val LocalSwapFaceButtons = staticCompositionLocalOf { false }

val LocalButtonGlyphStyle = staticCompositionLocalOf { ButtonGlyphStyle.AYN }

val LocalReduceMotion = staticCompositionLocalOf { false }

val LocalBatterySaver = staticCompositionLocalOf { false }

val LocalConsoleLogoVariant = staticCompositionLocalOf { ConsoleLogoVariant.COLORED }

val LocalPerformanceConfig = staticCompositionLocalOf { EffectiveOptimizationConfig() }

@Composable
fun ArcDsTheme(
    themePack: ConsoleThemePack = ConsoleThemePack.OBSIDIAN_GLASS,
    swapFaceButtons: Boolean = false,
    reduceMotion: Boolean = false,
    buttonGlyphStyle: ButtonGlyphStyle = ButtonGlyphStyle.AYN,
    batterySaverMode: Boolean = false,
    consoleLogoVariant: ConsoleLogoVariant = ConsoleLogoVariant.COLORED,
    performanceConfig: EffectiveOptimizationConfig = EffectiveOptimizationConfig(),
    content: @Composable () -> Unit
) {
    val tokens = remember(themePack) { ConsoleThemeCatalog.forPack(themePack) }
    val systemAnimatorsEnabled = remember {
        runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    }
    val effectiveReduceMotion = reduceMotion || !systemAnimatorsEnabled
    val colorScheme = remember(tokens) {
        darkColorScheme(
            primary = tokens.primaryAccent,
            secondary = tokens.secondaryAccent,
            background = tokens.background,
            surface = tokens.surface,
            surfaceVariant = tokens.surfaceVariant,
            onPrimary = tokens.background,
            onSecondary = tokens.background,
            onBackground = LauncherColors.TextPrimary,
            onSurface = LauncherColors.TextPrimary,
            onSurfaceVariant = LauncherColors.TextSecondary,
            outline = tokens.glassBorder
        )
    }

    CompositionLocalProvider(
        LocalConsoleTheme provides tokens,
        LocalSwapFaceButtons provides swapFaceButtons,
        LocalButtonGlyphStyle provides buttonGlyphStyle,
        LocalReduceMotion provides effectiveReduceMotion,
        LocalBatterySaver provides batterySaverMode,
        LocalConsoleLogoVariant provides consoleLogoVariant,
        LocalPerformanceConfig provides performanceConfig
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LauncherTypography,
            content = content
        )
    }
}
