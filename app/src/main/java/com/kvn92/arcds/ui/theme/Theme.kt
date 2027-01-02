package com.kvn92.arcds.ui.theme

import android.animation.ValueAnimator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
    val surfaceHighlight: Color,
    val borderSubtle: Color,
    val hairlineBorder: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorder: Color,
    val glassRimLight: Color,
    val scrim: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val textPrimary: Color,
    val textStrong: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val drawerPanelStart: Color,
    val drawerPanelEnd: Color,
    val bloomAlphaMultiplier: Float,
    val showSilkWaves: Boolean = false,
    val waveCount: Int = 0,
    val waveIntensity: Float = 0f,
    val showScanlines: Boolean = false,
    val showBokehMotes: Boolean = false,
    val pageBackground: Color = when (pack) {
        ConsoleThemePack.OLED -> Color(0xFF000000)
        ConsoleThemePack.LIGHT -> Color(0xFCF2F5F9)
        ConsoleThemePack.DARK -> background.copy(alpha = 0.98f)
    },
    val cardSurface: Color = when (pack) {
        ConsoleThemePack.OLED -> Color(0xFF06080D)
        ConsoleThemePack.LIGHT -> Color(0xF2FFFFFF)
        ConsoleThemePack.DARK -> Color(0xDC0C111B)
    },
    val cardSurfaceStrong: Color = when (pack) {
        ConsoleThemePack.OLED -> Color(0xFF080B11)
        ConsoleThemePack.LIGHT -> Color(0xFFFFFFFF)
        ConsoleThemePack.DARK -> Color(0xEB151D2B)
    },
    val inactivePaneAlpha: Float = 0.52f,
    val railTransitionDurationMs: Int = 200
) {
    val isOled: Boolean
        get() = pack == ConsoleThemePack.OLED

    val isLight: Boolean
        get() = pack == ConsoleThemePack.LIGHT

    val themePack: ConsoleThemePack
        get() = pack

    fun railDurationMs(reduceMotion: Boolean): Int =
        if (reduceMotion) 0 else railTransitionDurationMs

    fun onAccentColor(accent: Color = primaryAccent): Color =
        if (accent.luminance() > 0.45f) LauncherColors.OnLightAccent else Color.White

    /**
     * Deepens pale bright console accents slightly on Light surfaces so text/icons stay readable.
     */
    fun readableAccent(accent: Color): Color =
        if (isLight && accent.luminance() > 0.52f) {
            lerp(accent, Color(0xFF0F172A), 0.28f)
        } else {
            accent
        }

    fun subtleFillColor(): Color =
        if (isLight) Color(0x0D0F172A) else Color.White.copy(alpha = 0.06f)

    fun railSurfaceBrush(): Brush = when {
        isOled -> Brush.horizontalGradient(
            listOf(
                pageBackground.copy(alpha = 0.72f),
                cardSurface.copy(alpha = 0.56f)
            )
        )
        isLight -> Brush.horizontalGradient(
            listOf(
                Color(0xE8FFFFFF),
                Color(0xCCF2F5F9)
            )
        )
        else -> Brush.horizontalGradient(
            listOf(
                glassSurfaceStrong.copy(alpha = 0.62f),
                glassSurfaceStrong.copy(alpha = 0.34f)
            )
        )
    }
}

object ConsoleThemeCatalog {
    fun forPack(pack: ConsoleThemePack): ConsoleThemeTokens = when (pack) {
        ConsoleThemePack.OLED -> ConsoleThemeTokens(
            pack = pack,
            background = Color(0xFF000000),
            backgroundElevated = Color(0xFF050507),
            surface = Color(0xFF0A0A0D),
            surfaceVariant = Color(0xFF121218),
            surfaceHighlight = Color(0xFF1A1E29),
            borderSubtle = Color(0xFF202736),
            hairlineBorder = Color(0x1FFFFFFF),
            glassSurface = Color(0xF004060A),
            glassSurfaceStrong = Color(0xFF000000),
            glassBorder = Color(0x28FFFFFF),
            glassRimLight = Color(0x42FFFFFF),
            scrim = Color(0xCC000000),
            primaryAccent = Color(0xFF38BDF8),
            secondaryAccent = Color(0xFFF59E0B),
            textPrimary = Color(0xFFF8FAFC),
            textStrong = Color.White,
            textSecondary = Color(0xFF94A3B8),
            textMuted = Color(0xFF64748B),
            drawerPanelStart = Color(0xF505080F),
            drawerPanelEnd = Color(0xFA080D16),
            bloomAlphaMultiplier = 0.35f,
            pageBackground = Color(0xFF000000),
            cardSurface = Color(0xFF06080D),
            cardSurfaceStrong = Color(0xFF080B11)
        )
        ConsoleThemePack.DARK -> ConsoleThemeTokens(
            pack = pack,
            background = LauncherColors.DarkBackground,
            backgroundElevated = LauncherColors.DarkBackgroundElevated,
            surface = LauncherColors.DarkSurface,
            surfaceVariant = LauncherColors.DarkSurfaceVariant,
            surfaceHighlight = LauncherColors.DarkSurfaceHighlight,
            borderSubtle = LauncherColors.DarkBorderSubtle,
            hairlineBorder = Color(0x1FFFFFFF),
            glassSurface = Color(0xCC111722),
            glassSurfaceStrong = Color(0xEB151D2B),
            glassBorder = Color(0x28FFFFFF),
            glassRimLight = Color(0x42FFFFFF),
            scrim = Color(0xA606090F),
            primaryAccent = LauncherColors.FocusCyan,
            secondaryAccent = LauncherColors.AccentAmber,
            textPrimary = LauncherColors.DarkTextPrimary,
            textStrong = Color.White,
            textSecondary = LauncherColors.DarkTextSecondary,
            textMuted = LauncherColors.DarkTextMuted,
            drawerPanelStart = Color(0xF00B101A),
            drawerPanelEnd = Color(0xF70F1624),
            bloomAlphaMultiplier = 1.0f,
            pageBackground = Color(0xFA070A10),
            cardSurface = Color(0xDC0C111B),
            cardSurfaceStrong = Color(0xEB151D2B)
        )
        ConsoleThemePack.LIGHT -> ConsoleThemeTokens(
            pack = pack,
            background = LauncherColors.LightBackground,
            backgroundElevated = LauncherColors.LightBackgroundElevated,
            surface = LauncherColors.LightSurface,
            surfaceVariant = LauncherColors.LightSurfaceVariant,
            surfaceHighlight = LauncherColors.LightSurfaceHighlight,
            borderSubtle = LauncherColors.LightBorderSubtle,
            hairlineBorder = Color(0x1F0F172A),
            glassSurface = Color(0xE6FFFFFF),
            glassSurfaceStrong = Color(0xF7F8FAFC),
            glassBorder = Color(0x240F172A),
            glassRimLight = Color(0xB3FFFFFF),
            scrim = Color(0x7A0F172A),
            primaryAccent = Color(0xFF0284C7),
            secondaryAccent = Color(0xFFD97706),
            textPrimary = LauncherColors.LightTextPrimary,
            textStrong = LauncherColors.LightTextStrong,
            textSecondary = LauncherColors.LightTextSecondary,
            textMuted = LauncherColors.LightTextMuted,
            drawerPanelStart = Color(0xF5F8FAFC),
            drawerPanelEnd = Color(0xFAEEF2F8),
            bloomAlphaMultiplier = 0.55f,
            pageBackground = Color(0xFCF2F5F9),
            cardSurface = Color(0xF2FFFFFF),
            cardSurfaceStrong = Color(0xFFFFFFFF)
        )
    }
}

val LocalConsoleTheme = staticCompositionLocalOf {
    ConsoleThemeCatalog.forPack(ConsoleThemePack.DARK)
}

val LocalSwapFaceButtons = staticCompositionLocalOf { false }

val LocalButtonGlyphStyle = staticCompositionLocalOf { ButtonGlyphStyle.AYN }

val LocalReduceMotion = staticCompositionLocalOf { false }

val LocalBatterySaver = staticCompositionLocalOf { false }

val LocalConsoleLogoVariant = staticCompositionLocalOf { ConsoleLogoVariant.AUTO }

val LocalPerformanceConfig = staticCompositionLocalOf { EffectiveOptimizationConfig() }

val LocalDirectVideosOnly = staticCompositionLocalOf { false }

@Composable
fun ArcDsTheme(
    themePack: ConsoleThemePack = ConsoleThemePack.DARK,
    swapFaceButtons: Boolean = false,
    reduceMotion: Boolean = false,
    buttonGlyphStyle: ButtonGlyphStyle = ButtonGlyphStyle.AYN,
    batterySaverMode: Boolean = false,
    consoleLogoVariant: ConsoleLogoVariant = ConsoleLogoVariant.AUTO,
    performanceConfig: EffectiveOptimizationConfig = EffectiveOptimizationConfig(),
    directVideosOnlyLowRam: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = remember(themePack) { ConsoleThemeCatalog.forPack(themePack) }
    val systemAnimatorsEnabled = remember {
        runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    }
    val effectiveReduceMotion = reduceMotion || !systemAnimatorsEnabled
    val colorScheme = remember(tokens) {
        if (tokens.isLight) {
            lightColorScheme(
                primary = tokens.primaryAccent,
                secondary = tokens.secondaryAccent,
                background = tokens.background,
                surface = tokens.surface,
                surfaceVariant = tokens.surfaceVariant,
                onPrimary = Color.White,
                onSecondary = Color.White,
                onBackground = tokens.textPrimary,
                onSurface = tokens.textPrimary,
                onSurfaceVariant = tokens.textSecondary,
                outline = tokens.glassBorder
            )
        } else {
            darkColorScheme(
                primary = tokens.primaryAccent,
                secondary = tokens.secondaryAccent,
                background = tokens.background,
                surface = tokens.surface,
                surfaceVariant = tokens.surfaceVariant,
                onPrimary = tokens.background,
                onSecondary = tokens.background,
                onBackground = tokens.textPrimary,
                onSurface = tokens.textPrimary,
                onSurfaceVariant = tokens.textSecondary,
                outline = tokens.glassBorder
            )
        }
    }
    val typography = remember(tokens) { launcherTypographyFor(tokens) }

    CompositionLocalProvider(
        LocalConsoleTheme provides tokens,
        LocalSwapFaceButtons provides swapFaceButtons,
        LocalButtonGlyphStyle provides buttonGlyphStyle,
        LocalReduceMotion provides effectiveReduceMotion,
        LocalBatterySaver provides batterySaverMode,
        LocalConsoleLogoVariant provides consoleLogoVariant,
        LocalPerformanceConfig provides performanceConfig,
        LocalDirectVideosOnly provides directVideosOnlyLowRam
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
