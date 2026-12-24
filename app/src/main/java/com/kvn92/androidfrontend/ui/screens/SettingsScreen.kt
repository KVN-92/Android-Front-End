package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.StorageUriUtils
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.data.remote.impl.ScreenScraperJsonParser
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.CustomWallpaperModal
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.SaveFoldersModal
import com.kvn92.androidfrontend.ui.components.ScraperQueueModal
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsUiState

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onActivateRow: (SettingsRow) -> Unit,
    onResetCustomFolder: (SettingsRow) -> Unit = {},
    onCycleEmulator: (String) -> Unit,
    onDismissEmulatorDialog: () -> Unit,
    onOpenCustomEmulatorDialog: () -> Unit = {},
    onDismissCustomEmulatorDialog: () -> Unit = {},
    onSaveCustomEmulator: (
        consoleId: String,
        displayName: String,
        packageName: String,
        activityName: String,
        launchAction: String,
        uriExtraKey: String,
        setAsDefault: Boolean
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteCustomEmulator: (String) -> Unit = {},
    onSaveScreenScraperConfig: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onDismissScreenScraperDialog: () -> Unit = {},
    onSaveSteamGridKey: (String) -> Unit,
    onDismissSteamGridKeyDialog: () -> Unit,
    onSaveRommConfig: (String, String) -> Unit,
    onDismissRommDialog: () -> Unit,
    onSaveRaConfig: (String, String) -> Unit,
    onDismissRaDialog: () -> Unit,
    onStartScrapeQueue: (ScrapeQueueMode) -> Unit = {},
    onCancelScrapeQueue: () -> Unit = {},
    onDismissScrapeQueueModal: () -> Unit = {},
    onAddSaveFolder: () -> Unit = {},
    onRemoveSaveFolder: (String) -> Unit = {},
    onToggleBundleSavesWithBackup: () -> Unit = {},
    onExportSaveSnapshot: () -> Unit = {},
    onRestoreSaveSnapshot: () -> Unit = {},
    onDismissSaveFoldersModal: () -> Unit = {},
    onPickCustomWallpaper: () -> Unit = {},
    onClearCustomWallpaper: () -> Unit = {},
    onDismissWallpaperModal: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val listState = rememberLazyListState()
    val headerItemCount = 1 + if (uiState.displayState.readinessMessage != null) 1 else 0
    KeepListItemVisible(
        state = listState,
        focusedIndex = headerItemCount + uiState.focusedIndex
    )

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "settings_header") {
                StylizedPageTitle(
                    title = "Settings",
                    accentColor = accent,
                    modifier = Modifier.padding(bottom = 2.dp),
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${uiState.pass2ServicesConnected}/5 SERVICES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                            Text(
                                text = "v${uiState.versionName} (${uiState.versionCode})",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextMuted
                            )
                        }
                    }
                )
            }

            uiState.displayState.readinessMessage?.let { message ->
                item(key = "settings_readiness") {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.AccentAmber,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            itemsIndexed(SettingsRow.entries) { _, row ->
                val sectionTitle = when (row) {
                    SettingsRow.SCREEN_MODE -> "DISPLAY & DUAL-SCREEN"
                    SettingsRow.STORAGE_ACCESS -> "LIBRARY, EMULATORS & CLOUD"
                    SettingsRow.BACKUP_EXPORT -> "BACKUP, SAVES & SNAPSHOTS"
                    SettingsRow.THEME_PACK -> "THEMES, AUDIO & EXPERIENCE"
                    SettingsRow.CHECK_UPDATES -> "UPDATES & FEEDBACK"
                    else -> null
                }

                val hasCustomOverride = when (row) {
                    SettingsRow.ROM_FOLDER -> !uiState.preferences.romRootFolderUri.isNullOrBlank()
                    SettingsRow.SECONDARY_ROM_FOLDER -> !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
                    SettingsRow.ARTWORK_FOLDER -> !uiState.preferences.artworkFolderUri.isNullOrBlank()
                    SettingsRow.AMBIENT_BGM_FOLDER -> !uiState.preferences.ambientBgmFolderUri.isNullOrBlank()
                    else -> false
                }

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
                    SettingsRow.IMMERSIVE_MODE -> Triple(
                        if (uiState.preferences.immersiveModeEnabled) "On" else "Off",
                        "Hide status & nav bars edge-to-edge (swipe an edge to peek). Portrait simulator keeps cutout padding.",
                        uiState.preferences.immersiveModeEnabled
                    )
                    SettingsRow.APP_LAUNCH_SCREEN -> Triple(
                        uiState.preferences.defaultAppLaunchScreen.label,
                        uiState.preferences.defaultAppLaunchScreen.subtitle,
                        true
                    )
                    SettingsRow.COMPANION_GAME_DIM -> Triple(
                        uiState.preferences.companionGameDimMode.label,
                        uiState.preferences.companionGameDimMode.subtitle,
                        uiState.preferences.companionGameDimMode != com.kvn92.androidfrontend.data.model.CompanionGameDimMode.OFF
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
                        "Allows Quick Settings to change global device screen brightness.",
                        uiState.systemStatus.canWriteSystemSettings
                    )
                    SettingsRow.STORAGE_ACCESS -> Triple(
                        if (uiState.storageState.hasAllFilesAccess) "Ready" else "Grant Access",
                        if (uiState.storageState.hasAllFilesAccess) {
                            "${uiState.storageState.displayRootPath}/ (ROMs, downloaded_media, music, backups, updates)"
                        } else {
                            "Allow All Files Access to auto-create ${uiState.storageState.displayRootPath}/ for easy file access."
                        },
                        uiState.storageState.hasAllFilesAccess
                    )
                    SettingsRow.ROM_FOLDER -> Triple(
                        when {
                            !uiState.preferences.romRootFolderUri.isNullOrBlank() -> "Custom"
                            uiState.storageState.hasAllFilesAccess -> "Default"
                            else -> "Choose"
                        },
                        when {
                            !uiState.preferences.romRootFolderUri.isNullOrBlank() ->
                                "${StorageUriUtils.shortTreeLabel(uiState.preferences.romRootFolderUri)} (override)"
                            uiState.storageState.hasAllFilesAccess ->
                                "${uiState.storageState.defaultRomsDisplayPath} (tap to choose a custom folder)"
                            else ->
                                "Grant storage access above for ${uiState.storageState.defaultRomsDisplayPath}, or pick a custom folder."
                        },
                        !uiState.preferences.romRootFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
                    )
                    SettingsRow.SECONDARY_ROM_FOLDER -> Triple(
                        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) "Connected" else "Optional",
                        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) {
                            "${StorageUriUtils.shortTreeLabel(uiState.preferences.secondaryRomFolderUri)} (press X / Left to clear)"
                        } else {
                            "Add an SD card or second ROM folder. Internal wins on duplicates; unplugging keeps stats."
                        },
                        !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
                    )
                    SettingsRow.ROM_DOWNLOAD_TARGET -> Triple(
                        if (uiState.preferences.romDownloadTarget == com.kvn92.androidfrontend.data.model.RomDownloadTarget.SECONDARY_SD &&
                            !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
                        ) {
                            "SD Card"
                        } else {
                            "Internal"
                        },
                        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) {
                            "Save new RomM downloads to ${uiState.preferences.romDownloadTarget.label} (Left/Right to toggle)."
                        } else {
                            "Saving new downloads to Internal (/ConsoleFrontEnd/ROMs). Add an SD card folder above to switch."
                        },
                        true
                    )
                    SettingsRow.SCAN_ROMS -> Triple(
                        if (uiState.isScanningRoms) "Scanning" else "Scan Now",
                        uiState.romScanSummary.ifBlank { "Scan your active ROM folder into the local library." },
                        (!uiState.preferences.romRootFolderUri.isNullOrBlank() ||
                            !uiState.preferences.secondaryRomFolderUri.isNullOrBlank() ||
                            uiState.storageState.hasAllFilesAccess) && !uiState.isScanningRoms
                    )
                    SettingsRow.ARTWORK_FOLDER -> Triple(
                        when {
                            !uiState.preferences.artworkFolderUri.isNullOrBlank() -> "Custom"
                            uiState.storageState.hasAllFilesAccess -> "Default"
                            else -> "App Cache"
                        },
                        when {
                            !uiState.preferences.artworkFolderUri.isNullOrBlank() ->
                                "${StorageUriUtils.shortTreeLabel(uiState.preferences.artworkFolderUri)} (override)"
                            uiState.storageState.hasAllFilesAccess ->
                                "ES-DE ${uiState.storageState.defaultGameArtDisplayPath} (.nomedia hidden from Gallery)"
                            else ->
                                "Stored in app-private cache until storage access is granted or a custom folder is chosen."
                        },
                        !uiState.preferences.artworkFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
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
                        uiState.raStatus.ifBlank { "Show points, rank, and unlocked counts on the Companion desk." },
                        uiState.preferences.raUsername.isNotBlank()
                    )
                    SettingsRow.SCRAPE_ARTWORK -> Triple(
                        if (uiState.isScrapingArtwork) uiState.artworkStatus else "Queue",
                        uiState.artworkStatus.ifBlank { "Fetch box art, hero banners, screenshots & clear logos (cancellable queue)." },
                        !uiState.isScrapingArtwork
                    )
                    SettingsRow.SCREENSCRAPER_ACCOUNT -> {
                        val configured = ScreenScraperJsonParser.isConfigured(
                            username = uiState.preferences.screenScraperUsername,
                            password = uiState.preferences.screenScraperPassword,
                            devId = uiState.preferences.screenScraperDevId,
                            devPassword = uiState.preferences.screenScraperDevPassword
                        )
                        val usernamePart = uiState.preferences.screenScraperUsername
                            .takeIf { it.isNotBlank() }
                            ?.let { " as $it" }
                            .orEmpty()
                        Triple(
                            if (configured) "Connected" else "Optional",
                            if (configured) {
                                "Signed in$usernamePart for MD5 rich metadata, ratings & box/fanart."
                            } else {
                                "Optional ScreenScraper login for MD5 rich metadata, ratings, synopses & logos."
                            },
                            configured
                        )
                    }
                    SettingsRow.STEAMGRIDDB_KEY -> Triple(
                        if (uiState.preferences.steamGridDbApiKey.isNotBlank()) "Set" else "Optional",
                        if (uiState.preferences.steamGridDbApiKey.isNotBlank()) {
                            "Custom API key active for extra hero banners, grids & clear logos."
                        } else {
                            "Optional API key for extra hero banners and clear logos."
                        },
                        uiState.preferences.steamGridDbApiKey.isNotBlank()
                    )
                    SettingsRow.CLEAR_ARTWORK_CACHE -> Triple(
                        uiState.artworkCacheLabel,
                        "Delete downloaded artwork files while preserving custom picked images.",
                        false
                    )
                    SettingsRow.BACKUP_EXPORT -> Triple(
                        "Export",
                        uiState.backupStatus.ifBlank {
                            if (uiState.storageState.hasAllFilesAccess) {
                                "Save JSON backup directly into ${uiState.storageState.defaultBackupsDisplayPath} (no API keys)."
                            } else {
                                "Save settings, themes, emulator picks, favorites & play time as JSON (no API keys)."
                            }
                        },
                        true
                    )
                    SettingsRow.BACKUP_RESTORE -> Triple(
                        "Restore",
                        "Import a saved v1/v2 JSON backup without overwriting your API keys.",
                        true
                    )
                    SettingsRow.SAVE_FOLDERS -> Triple(
                        "${uiState.saveFolders.size} Saved",
                        "Register emulator save folders to include in ZIP snapshots.",
                        uiState.saveFolders.isNotEmpty()
                    )
                    SettingsRow.SAVE_SNAPSHOT_EXPORT -> Triple(
                        "Export ZIP",
                        uiState.saveSnapshotStatus.ifBlank {
                            if (uiState.storageState.hasAllFilesAccess) {
                                "Save timestamped ZIP archive directly into ${uiState.storageState.defaultBackupsDisplayPath}."
                            } else {
                                "Create a timestamped ZIP archive of your emulator saves."
                            }
                        },
                        uiState.saveFolders.isNotEmpty() || uiState.preferences.bundleSavesWithBackup
                    )
                    SettingsRow.SAVE_SNAPSHOT_RESTORE -> Triple(
                        "Restore ZIP",
                        "Safely unpack saves (and optional JSON backup) from a snapshot ZIP.",
                        true
                    )
                    SettingsRow.THEME_PACK -> Triple(
                        uiState.preferences.themePack.displayName,
                        uiState.preferences.themePack.tagline,
                        true
                    )
                    SettingsRow.LAYOUT_DENSITY -> Triple(
                        uiState.preferences.layoutDensity.displayName,
                        "Adjusts card size & grid density across Library & Apps.",
                        true
                    )
                    SettingsRow.CUSTOM_WALLPAPER -> Triple(
                        if (uiState.preferences.customWallpaperUri != null) "Active" else "Theme",
                        "Fallback image behind Library & pages when focused item has no hero art.",
                        uiState.preferences.customWallpaperUri != null
                    )
                    SettingsRow.UI_SOUND_PACK -> Triple(
                        uiState.preferences.uiSoundPack.displayName,
                        uiState.preferences.uiSoundPack.description,
                        uiState.preferences.uiSoundPack != com.kvn92.androidfrontend.data.model.UiSoundPack.MUTED
                    )
                    SettingsRow.UI_SFX_VOLUME -> Triple(
                        "${(uiState.preferences.uiSfxVolume * 100).toInt()}%",
                        "Use D-pad Left/Right or tap to step navigation sound volume.",
                        uiState.preferences.uiSfxVolume > 0.01f
                    )
                    SettingsRow.AMBIENT_BGM -> Triple(
                        if (uiState.preferences.ambientBgmEnabled) "On" else "Off",
                        "Off by default. Auto-pauses when launching games or leaving the launcher.",
                        uiState.preferences.ambientBgmEnabled
                    )
                    SettingsRow.AMBIENT_BGM_VOLUME -> Triple(
                        "${(uiState.preferences.ambientBgmVolume * 100).toInt()}%",
                        "Independent volume for ambient background music (D-pad Left/Right to adjust).",
                        uiState.preferences.ambientBgmEnabled && uiState.preferences.ambientBgmVolume > 0.01f
                    )
                    SettingsRow.AMBIENT_BGM_FOLDER -> Triple(
                        when {
                            !uiState.preferences.ambientBgmFolderUri.isNullOrBlank() -> "Custom"
                            uiState.storageState.hasAllFilesAccess -> "Default"
                            else -> "Synth Pad"
                        },
                        when {
                            !uiState.preferences.ambientBgmFolderUri.isNullOrBlank() ->
                                "${StorageUriUtils.shortTreeLabel(uiState.preferences.ambientBgmFolderUri)} (override)"
                            uiState.storageState.hasAllFilesAccess ->
                                "${uiState.storageState.defaultMusicDisplayPath} (or built-in synth pad if empty)"
                            else ->
                                "Pick a folder with MP3/OGG/WAV/M4A/FLAC/AAC tracks or use built-in pad loop."
                        },
                        !uiState.preferences.ambientBgmFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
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
                    SettingsRow.SWAP_FACE_BUTTONS -> Triple(
                        if (uiState.preferences.swapFaceButtons) "Xbox (B/A)" else "AYN (A/B)",
                        "Swaps A/B (Confirm/Back) and X/Y actions on controllers, portrait deck & prompts.",
                        uiState.preferences.swapFaceButtons
                    )
                    SettingsRow.HAPTICS -> Triple(
                        if (uiState.preferences.hapticsEnabled) "On" else "Off",
                        "Subtle controller detents on D-pad movement and button presses.",
                        uiState.preferences.hapticsEnabled
                    )
                }

                val pillColor = if (okTint) LauncherColors.FocusCyan else LauncherColors.AccentAmber
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (sectionTitle != null) {
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                        )
                    }
                    FocusFrame(
                        focused = uiState.focusedIndex == row.ordinal,
                        onClick = { onActivateRow(row) },
                        cornerRadius = 11.dp,
                        accentColor = accent,
                        surfaceColor = LauncherColors.GlassSurface,
                        focusedScale = 1.012f,
                        unfocusedAlpha = 0.94f
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(LauncherColors.SurfaceVariant.copy(alpha = 0.9f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = settingsRowIcon(row),
                                    contentDescription = null,
                                    tint = if (uiState.focusedIndex == row.ordinal) accent else LauncherColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(row.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = detailText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LauncherColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (hasCustomOverride) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(LauncherColors.SurfaceVariant)
                                        .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
                                        .clickable { onResetCustomFolder(row) }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LauncherColors.TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(pillColor.copy(alpha = 0.14f))
                                    .border(1.dp, pillColor.copy(alpha = 0.48f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = valueText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pillColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            item(key = "settings_footer") {
                Text(
                    text = "Console Front-End • Pass 4B Rich Media, Themes, Audio & Save Snapshots • Connected: ${uiState.pass2ServicesConnected}/5 (RomM, RetroAchievements, Artwork, Catalog, Updater).",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted,
                    modifier = Modifier.padding(top = 6.dp, bottom = 6.dp, start = 4.dp)
                )
            }
        }

        if (uiState.showEmulatorDialog) {
            EmulatorProfilesModal(
                rows = uiState.consoleEmulatorRows,
                customEmulators = uiState.customEmulators,
                focusedIndex = uiState.emulatorDialogFocusedIndex,
                onCycleEmulator = onCycleEmulator,
                onOpenCustomBuilder = onOpenCustomEmulatorDialog,
                onDeleteCustomEmulator = onDeleteCustomEmulator,
                onDismiss = onDismissEmulatorDialog
            )
        }

        if (uiState.showCustomEmulatorDialog) {
            CustomEmulatorBuilderDialog(
                availableConsoles = uiState.consoleEmulatorRows,
                installedApps = uiState.installedAppsForPicker,
                onSave = onSaveCustomEmulator,
                onDismiss = onDismissCustomEmulatorDialog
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

        if (uiState.showScreenScraperDialog) {
            ScreenScraperDialog(
                initialUsername = uiState.preferences.screenScraperUsername,
                initialPassword = uiState.preferences.screenScraperPassword,
                initialDevId = uiState.preferences.screenScraperDevId,
                initialDevPassword = uiState.preferences.screenScraperDevPassword,
                onSave = onSaveScreenScraperConfig,
                onDismiss = onDismissScreenScraperDialog
            )
        }

        if (uiState.showScraperQueueModal) {
            ScraperQueueModal(
                queueState = uiState.scrapeQueueState,
                cacheLabel = uiState.artworkCacheLabel,
                onStartQueue = onStartScrapeQueue,
                onCancelQueue = onCancelScrapeQueue,
                onDismiss = onDismissScrapeQueueModal
            )
        }

        if (uiState.showSaveFoldersModal) {
            SaveFoldersModal(
                folders = uiState.saveFolders,
                bundleWithBackup = uiState.preferences.bundleSavesWithBackup,
                statusText = uiState.saveSnapshotStatus,
                onAddFolder = onAddSaveFolder,
                onRemoveFolder = onRemoveSaveFolder,
                onToggleBundleBackup = onToggleBundleSavesWithBackup,
                onExportSnapshot = onExportSaveSnapshot,
                onRestoreSnapshot = onRestoreSaveSnapshot,
                onDismiss = onDismissSaveFoldersModal
            )
        }

        if (uiState.showWallpaperModal) {
            CustomWallpaperModal(
                currentWallpaperUri = uiState.preferences.customWallpaperUri,
                onPickImage = onPickCustomWallpaper,
                onClearWallpaper = onClearCustomWallpaper,
                onDismiss = onDismissWallpaperModal
            )
        }
    }
}

private fun settingsRowIcon(row: SettingsRow): ImageVector = when (row) {
    SettingsRow.SCREEN_MODE -> Icons.Rounded.DisplaySettings
    SettingsRow.SWAP_DISPLAYS -> Icons.Rounded.SwapHoriz
    SettingsRow.IMMERSIVE_MODE -> Icons.Rounded.Fullscreen
    SettingsRow.APP_LAUNCH_SCREEN -> Icons.Rounded.DisplaySettings
    SettingsRow.COMPANION_GAME_DIM -> Icons.Rounded.BrightnessMedium
    SettingsRow.DEFAULT_HOME -> Icons.Rounded.Home
    SettingsRow.OVERLAY_PERMISSION -> Icons.Rounded.Layers
    SettingsRow.BRIGHTNESS_PERMISSION -> Icons.Rounded.BrightnessMedium
    SettingsRow.STORAGE_ACCESS -> Icons.Rounded.FolderSpecial
    SettingsRow.ROM_FOLDER -> Icons.Rounded.FolderOpen
    SettingsRow.SECONDARY_ROM_FOLDER -> Icons.Rounded.Storage
    SettingsRow.ROM_DOWNLOAD_TARGET -> Icons.Rounded.CloudSync
    SettingsRow.SCAN_ROMS -> Icons.Rounded.Search
    SettingsRow.ARTWORK_FOLDER -> Icons.Rounded.PhotoLibrary
    SettingsRow.EMULATOR_PROFILES -> Icons.Rounded.SportsEsports
    SettingsRow.ROMM_SERVER -> Icons.Rounded.Storage
    SettingsRow.ROMM_SYNC -> Icons.Rounded.CloudSync
    SettingsRow.RETRO_ACHIEVEMENTS -> Icons.Rounded.EmojiEvents
    SettingsRow.SCRAPE_ARTWORK -> Icons.Rounded.Collections
    SettingsRow.SCREENSCRAPER_ACCOUNT -> Icons.Rounded.Key
    SettingsRow.STEAMGRIDDB_KEY -> Icons.Rounded.Key
    SettingsRow.CLEAR_ARTWORK_CACHE -> Icons.Rounded.DeleteSweep
    SettingsRow.BACKUP_EXPORT -> Icons.Rounded.Backup
    SettingsRow.BACKUP_RESTORE -> Icons.Rounded.Restore
    SettingsRow.SAVE_FOLDERS -> Icons.Rounded.Save
    SettingsRow.SAVE_SNAPSHOT_EXPORT -> Icons.Rounded.Backup
    SettingsRow.SAVE_SNAPSHOT_RESTORE -> Icons.Rounded.Restore
    SettingsRow.THEME_PACK -> Icons.Rounded.Palette
    SettingsRow.LAYOUT_DENSITY -> Icons.Rounded.GridView
    SettingsRow.CUSTOM_WALLPAPER -> Icons.Rounded.Wallpaper
    SettingsRow.UI_SOUND_PACK -> Icons.Rounded.MusicNote
    SettingsRow.UI_SFX_VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsRow.AMBIENT_BGM -> Icons.Rounded.MusicNote
    SettingsRow.AMBIENT_BGM_VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsRow.AMBIENT_BGM_FOLDER -> Icons.Rounded.FolderOpen
    SettingsRow.CHECK_UPDATES -> Icons.Rounded.SystemUpdate
    SettingsRow.INCLUDE_PRERELEASES -> Icons.Rounded.NewReleases
    SettingsRow.WHATS_NEW -> Icons.Rounded.AutoAwesome
    SettingsRow.SWAP_FACE_BUTTONS -> Icons.Rounded.SportsEsports
    SettingsRow.HAPTICS -> Icons.Rounded.Vibration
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
    customEmulators: List<com.kvn92.androidfrontend.data.model.EmulatorProfile>,
    focusedIndex: Int,
    onCycleEmulator: (String) -> Unit,
    onOpenCustomBuilder: () -> Unit,
    onDeleteCustomEmulator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    val emuListState = rememberLazyListState()
    KeepListItemVisible(state = emuListState, focusedIndex = focusedIndex)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .heightIn(max = 420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(LauncherColors.GlassSurfaceStrong)
                .border(1.5.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                .clickable(onClick = {})
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Emulator Profiles", style = MaterialTheme.typography.titleMedium, color = accent)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent.copy(alpha = 0.2f))
                            .border(1.dp, accent, RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenCustomBuilder)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("+ Custom", style = MaterialTheme.typography.labelSmall, color = accent)
                    }
                    ControllerGlyph(button = "A", actionLabel = "Cycle", tint = accent)
                    ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
                }
            }

            LazyColumn(
                state = emuListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(rows) { idx, assignment ->
                    val focused = idx == focusedIndex
                    FocusFrame(
                        focused = focused,
                        onClick = { onCycleEmulator(assignment.consoleId) },
                        cornerRadius = 9.dp,
                        accentColor = accent,
                        surfaceColor = LauncherColors.GlassSurface,
                        focusedScale = 1.01f,
                        unfocusedAlpha = 0.92f
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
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
                                    color = accent
                                )
                                Text(
                                    text = assignment.consoleName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LauncherColors.TextPrimary,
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

                if (customEmulators.isNotEmpty()) {
                    item(key = "custom_emulators_header") {
                        Text(
                            text = "CUSTOM EMULATORS",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
                        )
                    }
                    itemsIndexed(customEmulators) { _, custom ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(LauncherColors.BackgroundElevated)
                                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${custom.displayName} (${custom.consoleId.uppercase()})", style = MaterialTheme.typography.labelMedium, color = LauncherColors.TextPrimary)
                                Text(custom.packageName, style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = { onDeleteCustomEmulator(custom.id) }) {
                                Text("Remove", style = MaterialTheme.typography.labelSmall, color = LauncherColors.StatusRed)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(LauncherColors.SurfaceVariant)
                        .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(999.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    ControllerGlyph(button = "B", actionLabel = "Done", tint = accent)
                }
            }
        }
    }
}

@Composable
private fun CustomEmulatorBuilderDialog(
    availableConsoles: List<ConsoleEmulatorAssignment>,
    installedApps: List<com.kvn92.androidfrontend.core.system.InstalledAppInfo>,
    onSave: (
        consoleId: String,
        displayName: String,
        packageName: String,
        activityName: String,
        launchAction: String,
        uriExtraKey: String,
        setAsDefault: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    var consoleIndex by remember { mutableStateOf(0) }
    var displayName by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("") }
    var activityName by remember { mutableStateOf("") }
    var launchAction by remember { mutableStateOf("android.intent.action.VIEW") }
    var uriExtraKey by remember { mutableStateOf("") }
    var setAsDefault by remember { mutableStateOf(true) }
    val selectedConsole = availableConsoles.getOrNull(consoleIndex)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Emulator") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (availableConsoles.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(LauncherColors.SurfaceVariant)
                            .clickable { consoleIndex = (consoleIndex + 1) % availableConsoles.size }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Platform: ${selectedConsole?.consoleName ?: ""}", style = MaterialTheme.typography.labelMedium)
                        Text("Tap to switch", style = MaterialTheme.typography.labelSmall, color = accent)
                    }
                }
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text("Package Name (e.g., org.example.emu)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (installedApps.isNotEmpty()) {
                    Text("Or tap an installed app:", style = MaterialTheme.typography.labelSmall, color = LauncherColors.TextMuted)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        installedApps.take(6).forEach { app ->
                            Text(
                                text = "${app.shortcut.label} • ${app.shortcut.packageName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (displayName.isBlank()) displayName = app.shortcut.label
                                        packageName = app.shortcut.packageName
                                        activityName = app.shortcut.activityName
                                    }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = activityName,
                    onValueChange = { activityName = it },
                    label = { Text("Activity Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = launchAction,
                    onValueChange = { launchAction = it },
                    label = { Text("Intent Action") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = uriExtraKey,
                    onValueChange = { uriExtraKey = it },
                    label = { Text("ROM Extra Key (optional, e.g., ROM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { setAsDefault = !setAsDefault }
                ) {
                    androidx.compose.material3.Checkbox(checked = setAsDefault, onCheckedChange = { setAsDefault = it })
                    Text("Set as console default", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cid = selectedConsole?.consoleId ?: "snes"
                    onSave(cid, displayName, packageName, activityName, launchAction, uriExtraKey, setAsDefault)
                },
                enabled = displayName.isNotBlank() && packageName.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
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
            TextButton(onClick = { onSave(draftKey) }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (initialKey.isNotBlank()) {
                    TextButton(onClick = { onSave("") }) { Text("Clear") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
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
            TextButton(onClick = { onSave(draftUrl, draftToken) }) { Text("Test & Save") }
        },
        dismissButton = {
            Row {
                if (initialUrl.isNotBlank() || initialToken.isNotBlank()) {
                    TextButton(onClick = { onSave("", "") }) { Text("Clear") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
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
                    text = "Connect your RetroAchievements username and Web API key to display points, rank, and game progress on the Companion desk.",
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
            TextButton(onClick = { onSave(draftUser, draftKey) }) { Text("Save & Sync") }
        },
        dismissButton = {
            Row {
                if (initialUsername.isNotBlank() || initialApiKey.isNotBlank()) {
                    TextButton(onClick = { onSave("", "") }) { Text("Clear") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun ScreenScraperDialog(
    initialUsername: String,
    initialPassword: String,
    initialDevId: String,
    initialDevPassword: String,
    onSave: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var draftUser by remember(initialUsername) { mutableStateOf(initialUsername) }
    var draftPass by remember(initialPassword) { mutableStateOf(initialPassword) }
    var draftDevId by remember(initialDevId) { mutableStateOf(initialDevId) }
    var draftDevPass by remember(initialDevPassword) { mutableStateOf(initialDevPassword) }
    val hasInitial = initialUsername.isNotBlank() ||
        initialPassword.isNotBlank() ||
        initialDevId.isNotBlank() ||
        initialDevPassword.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ScreenScraper Account") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Optional free account used to match games by file fingerprint and pull descriptions, ratings, genres, developers, and artwork. Passwords and developer keys are never included in backups.",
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
                    value = draftPass,
                    onValueChange = { draftPass = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draftDevId,
                    onValueChange = { draftDevId = it },
                    label = { Text("Developer ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draftDevPass,
                    onValueChange = { draftDevPass = it },
                    label = { Text("Developer Password (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(draftUser, draftPass, draftDevId, draftDevPass) }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (hasInitial) {
                    TextButton(onClick = { onSave("", "", "", "") }) { Text("Clear") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

