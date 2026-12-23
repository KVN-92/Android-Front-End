package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsUiState

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onActivateRow: (SettingsRow) -> Unit,
    onCycleEmulator: (String) -> Unit,
    onDismissEmulatorDialog: () -> Unit,
    onSaveSteamGridKey: (String) -> Unit,
    onDismissSteamGridKeyDialog: () -> Unit,
    onSaveRommConfig: (String, String) -> Unit,
    onDismissRommDialog: () -> Unit,
    onSaveRaConfig: (String, String) -> Unit,
    onDismissRaDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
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
                    text = "Pass 2 • v${uiState.versionName} (${uiState.versionCode})",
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
                        uiState.preferences.romRootFolderUri ?: "Pick a root ROM folder with system subfolders (snes, psx, gba...).",
                        uiState.preferences.romRootFolderUri != null
                    )
                    SettingsRow.SCAN_ROMS -> Triple(
                        if (uiState.isScanningRoms) "Scanning" else "Scan Now",
                        uiState.romScanSummary.ifBlank { "Scan your SAF ROM folder into the local library." },
                        uiState.preferences.romRootFolderUri != null && !uiState.isScanningRoms
                    )
                    SettingsRow.EMULATOR_PROFILES -> {
                        val installedCount = uiState.consoleEmulatorRows.count { it.isInstalled }
                        Triple(
                            "$installedCount/${uiState.consoleEmulatorRows.size} Ready",
                            "Pick the default Android emulator for each console system.",
                            installedCount > 0
                        )
                    }
                    SettingsRow.ROMM_SERVER -> Triple(
                        if (uiState.preferences.rommBaseUrl.isNotBlank()) "Configured" else "Configure",
                        uiState.preferences.rommBaseUrl.ifBlank { "Connect your self-hosted RomM server with a read-only API token." },
                        uiState.preferences.rommBaseUrl.isNotBlank()
                    )
                    SettingsRow.ROMM_SYNC -> Triple(
                        if (uiState.isSyncingRomm) "Syncing..." else "Sync Now",
                        uiState.rommStatus.ifBlank { "Pull platforms, game descriptions, and offline covers from RomM." },
                        uiState.preferences.rommBaseUrl.isNotBlank() && !uiState.isSyncingRomm
                    )
                    SettingsRow.RETRO_ACHIEVEMENTS -> Triple(
                        if (uiState.preferences.raUsername.isNotBlank() && uiState.preferences.raApiKey.isNotBlank()) {
                            "Signed In"
                        } else {
                            "Connect"
                        },
                        uiState.raStatus.ifBlank { "Show points, rank, and unlocked counts on the Companion screen." },
                        uiState.preferences.raUsername.isNotBlank()
                    )
                    SettingsRow.SCRAPE_ARTWORK -> Triple(
                        if (uiState.isScrapingArtwork) uiState.artworkStatus else "Sync Art",
                        uiState.artworkStatus.ifBlank { "Fetch missing box art from Libretro Thumbnails & optional SteamGridDB." },
                        !uiState.isScrapingArtwork
                    )
                    SettingsRow.STEAMGRIDDB_KEY -> Triple(
                        if (uiState.preferences.steamGridDbApiKey.isNotBlank()) "Set" else "Optional",
                        if (uiState.preferences.steamGridDbApiKey.isNotBlank()) {
                            "Custom API key active for extra hero & box artwork."
                        } else {
                            "Optional API key for extra hero banners and box art."
                        },
                        uiState.preferences.steamGridDbApiKey.isNotBlank()
                    )
                    SettingsRow.CLEAR_ARTWORK_CACHE -> Triple(
                        uiState.artworkCacheLabel,
                        "Delete locally saved cover and title artwork files.",
                        false
                    )
                    SettingsRow.BACKUP_EXPORT -> Triple(
                        "Export",
                        uiState.backupStatus.ifBlank { "Save settings, emulator picks, favorites, and play time as JSON (no API keys)." },
                        true
                    )
                    SettingsRow.BACKUP_RESTORE -> Triple(
                        "Restore",
                        "Import a saved JSON backup without overwriting your API keys.",
                        true
                    )
                    SettingsRow.CHECK_UPDATES -> describeUpdateRow(uiState.updateState)
                    SettingsRow.INCLUDE_PRERELEASES -> Triple(
                        if (uiState.preferences.includePrereleases) "On" else "Off",
                        "Include alpha pre-releases when checking GitHub Releases.",
                        uiState.preferences.includePrereleases
                    )
                    SettingsRow.WHATS_NEW -> Triple(
                        "View",
                        "Open release notes for v${uiState.versionName} offline anytime.",
                        true
                    )
                    SettingsRow.PREVIEW_CARDS -> Triple(
                        if (uiState.preferences.showLayoutPreviewPlaceholders) "Shown" else "Hidden",
                        "Placeholder slots shown when no ROM folder has been scanned yet.",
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
                            Text(
                                text = detailText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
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
                text = "Pass 2 services connected: ${uiState.pass2ServicesConnected}/5 (RomM, RetroAchievements, Artwork, Catalog, Updater).",
                style = MaterialTheme.typography.labelSmall,
                color = LauncherColors.TextMuted,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (uiState.showEmulatorDialog) {
            EmulatorProfilesModal(
                rows = uiState.consoleEmulatorRows,
                focusedIndex = uiState.emulatorDialogFocusedIndex,
                onCycleEmulator = onCycleEmulator,
                onDismiss = onDismissEmulatorDialog
            )
        }

        if (uiState.showSteamGridKeyDialog) {
            SteamGridKeyDialog(
                initialKey = uiState.preferences.steamGridDbApiKey,
                onSave = onSaveSteamGridKey,
                onDismiss = onDismissSteamGridKeyDialog
            )
        }

        if (uiState.showRommDialog) {
            RommConfigDialog(
                initialUrl = uiState.preferences.rommBaseUrl,
                initialToken = uiState.preferences.rommApiToken,
                onSave = onSaveRommConfig,
                onDismiss = onDismissRommDialog
            )
        }

        if (uiState.showRaDialog) {
            RetroAchievementsDialog(
                initialUsername = uiState.preferences.raUsername,
                initialApiKey = uiState.preferences.raApiKey,
                onSave = onSaveRaConfig,
                onDismiss = onDismissRaDialog
            )
        }
    }
}

private fun describeUpdateRow(state: UpdateFlowState): Triple<String, String, Boolean> = when (state) {
    UpdateFlowState.Idle -> Triple("Check", "Check GitHub Releases for a newer signed APK.", true)
    UpdateFlowState.Checking -> Triple("Checking...", "Contacting GitHub Releases...", true)
    is UpdateFlowState.UpToDate -> Triple("Up to Date", "Latest build installed (v${state.checkedVersionName}).", true)
    is UpdateFlowState.UpdateAvailable -> Triple(
        "Download v${state.info.versionName}",
        "New signed release ready. Tap to download & verify.",
        false
    )
    is UpdateFlowState.Downloading -> {
        val pct = (state.progressFraction * 100f).toInt()
        Triple("$pct%", "Downloading v${state.versionName}...", true)
    }
    is UpdateFlowState.Verifying -> Triple("Verifying", "Checking SHA-256 signature for v${state.versionName}...", true)
    is UpdateFlowState.NeedsInstallPermission -> Triple(
        "Grant Install",
        "Allow 'Install unknown apps' to finish updating to v${state.versionName}.",
        false
    )
    is UpdateFlowState.ReadyToInstall -> Triple(
        "Install v${state.versionName}",
        "Verified APK ready. Tap to launch Android installer.",
        true
    )
    is UpdateFlowState.Error -> Triple("Retry", state.message, false)
}

@Composable
private fun EmulatorProfilesModal(
    rows: List<ConsoleEmulatorAssignment>,
    focusedIndex: Int,
    onCycleEmulator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .heightIn(max = 420.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LauncherColors.BackgroundElevated)
                .border(1.5.dp, LauncherColors.FocusCyan, RoundedCornerShape(14.dp))
                .clickable(onClick = {})
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Emulator Profiles", style = MaterialTheme.typography.titleMedium, color = LauncherColors.FocusCyan)
                Text("[A / Tap] Cycle • [B] Close", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextMuted)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rows.forEachIndexed { idx, assignment ->
                    val focused = idx == focusedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (focused) LauncherColors.FocusCyanSoft else LauncherColors.Surface)
                            .border(
                                width = if (focused) 1.5.dp else 1.dp,
                                color = if (focused) LauncherColors.FocusCyan else LauncherColors.BorderSubtle,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onCycleEmulator(assignment.consoleId) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (assignment.isInstalled) LauncherColors.StatusGreen else LauncherColors.TextMuted)
                            )
                            Text(
                                text = assignment.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                color = LauncherColors.FocusCyan
                            )
                            Text(
                                text = assignment.consoleName,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = assignment.selectedEmulatorName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (assignment.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LauncherColors.SurfaceVariant)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Done [B]", style = MaterialTheme.typography.labelMedium, color = LauncherColors.TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun SteamGridKeyDialog(
    initialKey: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draftKey by remember(initialKey) { mutableStateOf(initialKey) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SteamGridDB API Key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Optional key used as a fallback for extra hero banners and box covers when Libretro Thumbnails doesn't have a match.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = draftKey,
                    onValueChange = { draftKey = it },
                    label = { Text("API Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draftKey) }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (initialKey.isNotBlank()) {
                    TextButton(onClick = { onSave("") }) {
                        Text("Clear")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun RommConfigDialog(
    initialUrl: String,
    initialToken: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var draftUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var draftToken by remember(initialToken) { mutableStateOf(initialToken) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("RomM Server & API Token") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter your self-hosted RomM address and a read-only Client API Token (starts with rmm_).",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = { draftUrl = it },
                    label = { Text("Server URL (https://romm.example.com)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draftToken,
                    onValueChange = { draftToken = it },
                    label = { Text("Read-Only Client API Token") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draftUrl, draftToken) }) {
                Text("Test & Save")
            }
        },
        dismissButton = {
            Row {
                if (initialUrl.isNotBlank() || initialToken.isNotBlank()) {
                    TextButton(onClick = { onSave("", "") }) {
                        Text("Clear")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun RetroAchievementsDialog(
    initialUsername: String,
    initialApiKey: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var draftUser by remember(initialUsername) { mutableStateOf(initialUsername) }
    var draftKey by remember(initialApiKey) { mutableStateOf(initialApiKey) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("RetroAchievements Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Connect your RetroAchievements username and Web API key to display points, rank, and game progress on the Companion screen.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = draftUser,
                    onValueChange = { draftUser = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draftKey,
                    onValueChange = { draftKey = it },
                    label = { Text("Web API Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draftUser, draftKey) }) {
                Text("Save & Sync")
            }
        },
        dismissButton = {
            Row {
                if (initialUsername.isNotBlank() || initialApiKey.isNotBlank()) {
                    TextButton(onClick = { onSave("", "") }) {
                        Text("Clear")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
