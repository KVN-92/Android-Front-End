package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsUiState

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onActivateRow: (SettingsRow) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Settings", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Pass 1 • v${uiState.versionName} (${uiState.versionCode})",
                style = MaterialTheme.typography.labelSmall,
                color = LauncherColors.TextMuted
            )
        }

        uiState.displayState.readinessMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = LauncherColors.AccentAmber
            )
        }

        SettingsRow.entries.forEach { row ->
            val (valueText, detailText, okTint) = when (row) {
                SettingsRow.SCREEN_MODE -> Triple(
                    uiState.preferences.screenModePreference.label,
                    "Active: ${uiState.displayState.activeMode.name} • Displays detected: ${uiState.displayState.displayCount}",
                    true
                )
                SettingsRow.SWAP_DISPLAYS -> Triple(
                    if (uiState.preferences.swapDisplays) "Swapped" else "Normal",
                    "Swap which physical screen hosts Primary vs. Companion.",
                    uiState.preferences.swapDisplays
                )
                SettingsRow.DEFAULT_HOME -> Triple(
                    if (uiState.systemStatus.isDefaultHomeLauncher) "Active" else "Set Home",
                    "Pressing Home restores the launcher and secondary Companion screen.",
                    uiState.systemStatus.isDefaultHomeLauncher
                )
                SettingsRow.OVERLAY_PERMISSION -> Triple(
                    if (uiState.displayState.canDrawOverlays) "Granted" else "Optional",
                    "Needed only if your device blocks second-screen Companion windows.",
                    uiState.displayState.canDrawOverlays
                )
                SettingsRow.BRIGHTNESS_PERMISSION -> Triple(
                    if (uiState.systemStatus.canWriteSystemSettings) "Granted" else "Window Only",
                    "Allows Quick Panel to change global device screen brightness.",
                    uiState.systemStatus.canWriteSystemSettings
                )
                SettingsRow.ROM_FOLDER -> Triple(
                    if (uiState.preferences.romRootFolderUri != null) "Selected" else "Choose",
                    uiState.preferences.romRootFolderUri ?: "Pick a root ROM folder for Pass 2 scanning.",
                    uiState.preferences.romRootFolderUri != null
                )
                SettingsRow.PREVIEW_CARDS -> Triple(
                    if (uiState.preferences.showLayoutPreviewPlaceholders) "Shown" else "Hidden",
                    "Local Pass 1 placeholder slots for testing Home & Library layout.",
                    uiState.preferences.showLayoutPreviewPlaceholders
                )
                SettingsRow.HAPTICS -> Triple(
                    if (uiState.preferences.hapticsEnabled) "On" else "Off",
                    "Subtle controller detents on D-pad movement and button presses.",
                    uiState.preferences.hapticsEnabled
                )
            }

            FocusFrame(
                focused = uiState.focusedIndex == row.ordinal,
                onClick = { onActivateRow(row) },
                cornerRadius = 10.dp,
                surfaceColor = LauncherColors.Surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(row.title, style = MaterialTheme.typography.titleMedium)
                        Text(detailText, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (okTint) LauncherColors.FocusCyan else LauncherColors.AccentAmber
                    )
                }
            }
        }

        Text(
            text = "Pass 2 services connected: ${uiState.pass2ServicesConnected}/5 (RomM, RetroAchievements, ArtworkScraper, ConsoleCatalog, AppUpdater).",
            style = MaterialTheme.typography.labelSmall,
            color = LauncherColors.TextMuted,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
