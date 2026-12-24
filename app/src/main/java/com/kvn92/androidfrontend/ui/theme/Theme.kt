package com.kvn92.androidfrontend.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.kvn92.androidfrontend.data.model.ConsoleThemePack

@Immutable
data class ConsoleThemeTokens(
    val pack: ConsoleThemePack,
    val background: Color,
    val backgroundElevated: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val showSilkWaves: Boolean,
    val waveCount: Int,
    val waveIntensity: Float,
    val showScanlines: Boolean,
    val bloomAlphaMultiplier: Float,
    val showBokehMotes: Boolean
)

object ConsoleThemeCatalog {
    fun forPack(pack: ConsoleThemePack): ConsoleThemeTokens = when (pack) {
        ConsoleThemePack.OBSIDIAN_GLASS -> ConsoleThemeTokens(
            pack = pack,
            background = LauncherColors.Background,
            backgroundElevated = LauncherColors.BackgroundElevated,
            surface = LauncherColors.Surface,
            surfaceVariant = LauncherColors.SurfaceVariant,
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

@Composable
fun ConsoleLauncherTheme(
    themePack: ConsoleThemePack = ConsoleThemePack.OBSIDIAN_GLASS,
    swapFaceButtons: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = ConsoleThemeCatalog.forPack(themePack)
    val colorScheme = darkColorScheme(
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
        outline = LauncherColors.BorderSubtle
    )

    CompositionLocalProvider(
        LocalConsoleTheme provides tokens,
        LocalSwapFaceButtons provides swapFaceButtons
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LauncherTypography,
            content = content
        )
    }
}
