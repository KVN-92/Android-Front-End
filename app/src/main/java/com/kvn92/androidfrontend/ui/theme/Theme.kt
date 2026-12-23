package com.kvn92.androidfrontend.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ConsoleDarkColorScheme = darkColorScheme(
    primary = LauncherColors.FocusCyan,
    secondary = LauncherColors.AccentAmber,
    background = LauncherColors.Background,
    surface = LauncherColors.Surface,
    surfaceVariant = LauncherColors.SurfaceVariant,
    onPrimary = LauncherColors.Background,
    onSecondary = LauncherColors.Background,
    onBackground = LauncherColors.TextPrimary,
    onSurface = LauncherColors.TextPrimary,
    onSurfaceVariant = LauncherColors.TextSecondary,
    outline = LauncherColors.BorderSubtle
)

@Composable
fun ConsoleLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ConsoleDarkColorScheme,
        typography = LauncherTypography,
        content = content
    )
}
