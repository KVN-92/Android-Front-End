package com.kvn92.androidfrontend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.StorageUriUtils
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.RomDownloadTarget
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.data.model.SettingsPaneFocus
import com.kvn92.androidfrontend.data.model.UiSoundPack
import com.kvn92.androidfrontend.data.remote.impl.ScreenScraperJsonParser
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.components.ConsoleActionPillButton
import com.kvn92.androidfrontend.ui.components.ConsoleDarkTextField
import com.kvn92.androidfrontend.ui.components.ConsoleMechanicalSwitch
import com.kvn92.androidfrontend.ui.components.ConsoleModalFrame
import com.kvn92.androidfrontend.ui.components.ConsoleSegmentedBar
import com.kvn92.androidfrontend.ui.components.ConsoleValueStepper
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.CustomWallpaperModal
import com.kvn92.androidfrontend.ui.components.FocusFrame
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.SaveFoldersModal
import com.kvn92.androidfrontend.ui.components.ScraperQueueModal
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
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
    modifier: Modifier = Modifier,
    onSelectCategory: (SettingsCategory, Boolean) -> Unit = { _, _ -> },
    onStepRow: (SettingsRow, Boolean) -> Unit = { _, _ -> },
    showFloatingPrompts: Boolean = true
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val categoryRows = uiState.selectedCategory.rows
    val focusedCategoryIdx = categoryRows.indexOf(uiState.focusedRow).coerceAtLeast(0)
    val contentListState = rememberLazyListState()
    KeepListItemVisible(
        state = contentListState,
        focusedIndex = focusedCategoryIdx
    )

    val missingPermsCount = (uiState.permissionsReadiness.totalCount - uiState.permissionsReadiness.grantedCount)
        .coerceAtLeast(0)
    val installedEmulatorsCount = uiState.consoleEmulatorRows.count { it.isInstalled }
    val totalEmulatorsCount = uiState.consoleEmulatorRows.size

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = if (showFloatingPrompts) 34.dp else 8.dp
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StylizedPageTitle(
                title = "Settings",
                accentColor = accent,
                modifier = Modifier.padding(end = 106.dp),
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
                                text = "${uiState.permissionsReadiness.grantedCount}/${uiState.permissionsReadiness.totalCount} READY",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                                color = accent
                            )
                        }
                        Text(
                            text = "v${uiState.versionName} (${uiState.versionCode})",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                            color = LauncherColors.TextMuted
                        )
                    }
                }
            )

            uiState.displayState.readinessMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.AccentAmber,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }

            // Two-Pane Console System Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left Category Rail (178.dp)
                Column(
                    modifier = Modifier
                        .width(178.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (isOled) Color(0xFF040609) else theme.glassSurfaceStrong.copy(alpha = 0.90f))
                        .border(1.dp, theme.glassBorder, RoundedCornerShape(13.dp))
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ControllerGlyph(button = "LB", tint = accent)
                        Text(
                            text = "CATEGORIES",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LauncherColors.TextMuted
                        )
                        ControllerGlyph(button = "RB", tint = accent)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(theme.glassBorder)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SettingsCategory.entries.forEach { category ->
                            val selected = category == uiState.selectedCategory
                            val railFocused = selected && uiState.paneFocus == SettingsPaneFocus.RAIL
                            val statusChip: Pair<String, Color>? = when (category) {
                                SettingsCategory.EMULATORS -> "$installedEmulatorsCount/$totalEmulatorsCount" to
                                    if (installedEmulatorsCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                                SettingsCategory.SYSTEM_UPDATES -> if (!uiState.permissionsReadiness.allEssentialGranted && missingPermsCount > 0) {
                                    "${missingPermsCount}!" to LauncherColors.AccentAmber
                                } else {
                                    null
                                }
                                else -> null
                            }
                            val showConnectedDot = category == SettingsCategory.CLOUD_TROPHIES && uiState.pass2ServicesConnected > 0

                            FocusFrame(
                                focused = railFocused,
                                onClick = { onSelectCategory(category, true) },
                                cornerRadius = 9.dp,
                                accentColor = accent,
                                surfaceColor = when {
                                    selected -> accent.copy(alpha = 0.16f)
                                    else -> Color.Transparent
                                },
                                focusedScale = 1.015f,
                                unfocusedAlpha = if (selected) 1f else 0.88f,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height(16.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (selected) accent else Color.Transparent)
                                    )
                                    Icon(
                                        imageVector = settingsCategoryIcon(category),
                                        contentDescription = null,
                                        tint = if (selected) accent else LauncherColors.TextSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = category.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (statusChip != null) {
                                        Text(
                                            text = statusChip.first,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = CollectorHudMonoFontFamily,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = statusChip.second,
                                            maxLines = 1
                                        )
                                    } else if (showConnectedDot) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(LauncherColors.StatusGreen)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(theme.backgroundElevated.copy(alpha = 0.72f))
                            .border(0.8.dp, theme.glassBorder, RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "v${uiState.versionName}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = LauncherColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }

                // Right Content Pane
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.selectedCategory.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accent
                        )
                        Text(
                            text = "${categoryRows.size} ${if (categoryRows.size == 1) "OPTION" else "OPTIONS"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = LauncherColors.TextMuted
                        )
                    }

                    LazyColumn(
                        state = contentListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(categoryRows, key = { _, row -> row.name }) { _, row ->
                            val isRowFocused = uiState.paneFocus == SettingsPaneFocus.CONTENT &&
                                uiState.focusedRow == row
                            SettingsOptionRow(
                                row = row,
                                uiState = uiState,
                                focused = isRowFocused,
                                accent = accent,
                                onActivate = { onActivateRow(row) },
                                onStep = { forward -> onStepRow(row, forward) },
                                onResetCustomFolder = { onResetCustomFolder(row) }
                            )
                        }

                        if (uiState.selectedCategory == SettingsCategory.EMULATORS) {
                            item(key = "emulators_readiness_card") {
                                EmulatorReadinessCard(
                                    rows = uiState.consoleEmulatorRows,
                                    customEmulators = uiState.customEmulators,
                                    accent = accent,
                                    onManageProfiles = { onActivateRow(SettingsRow.EMULATOR_PROFILES) },
                                    onAddCustomEmulator = onOpenCustomEmulatorDialog
                                )
                            }
                        }

                        item(key = "settings_pane_footer") {
                            Text(
                                text = "Permissions: ${uiState.permissionsReadiness.grantedCount}/${uiState.permissionsReadiness.totalCount} • Services: ${uiState.pass2ServicesConnected}/5",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.sp
                                ),
                                color = LauncherColors.TextMuted,
                                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                            )
                        }
                    }
                }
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

@Composable
private fun SettingsOptionRow(
    row: SettingsRow,
    uiState: SettingsUiState,
    focused: Boolean,
    accent: Color,
    onActivate: () -> Unit,
    onStep: (Boolean) -> Unit,
    onResetCustomFolder: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val hasCustomOverride = when (row) {
        SettingsRow.ROM_FOLDER -> !uiState.preferences.romRootFolderUri.isNullOrBlank()
        SettingsRow.SECONDARY_ROM_FOLDER -> !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
        SettingsRow.ARTWORK_FOLDER -> !uiState.preferences.artworkFolderUri.isNullOrBlank()
        SettingsRow.AMBIENT_BGM_FOLDER -> !uiState.preferences.ambientBgmFolderUri.isNullOrBlank()
        else -> false
    }

    val (valueText, detailText, okTint) = describeSettingsRow(row, uiState)
    val pillColor = if (okTint) LauncherColors.FocusCyan else LauncherColors.AccentAmber

    val switchChecked: Boolean? = when (row) {
        SettingsRow.SWAP_DISPLAYS -> uiState.preferences.swapDisplays
        SettingsRow.IMMERSIVE_MODE -> uiState.preferences.immersiveModeEnabled
        SettingsRow.REDUCE_MOTION -> uiState.preferences.reduceMotion
        SettingsRow.FLOATING_PROMPTS -> uiState.preferences.showFloatingPrompts
        SettingsRow.AMBIENT_BGM -> uiState.preferences.ambientBgmEnabled
        SettingsRow.INCLUDE_PRERELEASES -> uiState.preferences.includePrereleases
        SettingsRow.HAPTICS -> uiState.preferences.hapticsEnabled
        else -> null
    }

    val isStepperRow = when (row) {
        SettingsRow.SCREEN_MODE,
        SettingsRow.APP_LAUNCH_SCREEN,
        SettingsRow.COMPANION_GAME_DIM,
        SettingsRow.SWAP_FACE_BUTTONS,
        SettingsRow.THEME_PACK,
        SettingsRow.LAYOUT_DENSITY,
        SettingsRow.UI_SOUND_PACK,
        SettingsRow.UI_SFX_VOLUME,
        SettingsRow.AMBIENT_BGM_VOLUME -> true
        SettingsRow.ROM_DOWNLOAD_TARGET -> !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
        else -> false
    }

    val inlineProgress: Float? = when (row) {
        SettingsRow.UI_SFX_VOLUME -> uiState.preferences.uiSfxVolume.coerceIn(0f, 1f)
        SettingsRow.AMBIENT_BGM_VOLUME -> uiState.preferences.ambientBgmVolume.coerceIn(0f, 1f)
        else -> null
    }

    val useMonoCapsule = row in setOf(
        SettingsRow.EMULATOR_PROFILES,
        SettingsRow.CLEAR_ARTWORK_CACHE,
        SettingsRow.SAVE_FOLDERS,
        SettingsRow.PERMISSIONS_CHECKLIST,
        SettingsRow.WHATS_NEW,
        SettingsRow.CHECK_UPDATES
    )

    FocusFrame(
        focused = focused,
        onClick = onActivate,
        cornerRadius = 11.dp,
        accentColor = accent,
        surfaceColor = theme.glassSurface,
        focusedScale = 1.012f,
        unfocusedAlpha = 0.94f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.surfaceVariant.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = settingsRowIcon(row),
                    contentDescription = null,
                    tint = if (focused) accent else LauncherColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(row.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = detailText,
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (inlineProgress != null) {
                    ConsoleSegmentedBar(
                        progress = inlineProgress,
                        accentColor = accent,
                        segments = 16,
                        height = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .padding(top = 1.dp)
                    )
                }
            }

            if (hasCustomOverride) {
                ConsoleActionPillButton(
                    label = "Reset",
                    accentColor = accent,
                    onClick = onResetCustomFolder
                )
            }

            when {
                switchChecked != null -> ConsoleMechanicalSwitch(
                    checked = switchChecked,
                    accentColor = accent
                )
                isStepperRow -> ConsoleValueStepper(
                    valueText = valueText,
                    focused = focused,
                    accentColor = accent,
                    onStepPrev = { onStep(false) },
                    onStepNext = { onStep(true) }
                )
                else -> Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillColor.copy(alpha = 0.14f))
                        .border(1.dp, pillColor.copy(alpha = 0.48f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = if (useMonoCapsule) CollectorHudMonoFontFamily else MaterialTheme.typography.labelSmall.fontFamily
                        ),
                        color = pillColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun EmulatorReadinessCard(
    rows: List<ConsoleEmulatorAssignment>,
    customEmulators: List<EmulatorProfile>,
    accent: Color,
    onManageProfiles: () -> Unit,
    onAddCustomEmulator: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val installedCount = rows.count { it.isInstalled }
    val totalCount = rows.size
    val progress = if (totalCount > 0) installedCount.toFloat() / totalCount.toFloat() else 0f
    val sampleReady = rows.filter { it.isInstalled }.take(6)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(theme.glassSurfaceStrong)
            .border(1.dp, theme.glassBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EMULATOR READINESS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
                Text(
                    text = "$installedCount of $totalCount systems have a detected Android emulator.",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextSecondary
                )
            }
            Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (installedCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
            )
        }

        ConsoleSegmentedBar(
            progress = progress,
            accentColor = if (installedCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber,
            segments = 20,
            height = 7.dp,
            modifier = Modifier.fillMaxWidth()
        )

        if (sampleReady.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                sampleReady.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(LauncherColors.StatusGreen)
                            )
                            Text(
                                text = "${entry.shortName} • ${entry.consoleName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = entry.selectedEmulatorName,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                            color = LauncherColors.StatusGreen,
                            maxLines = 1
                        )
                    }
                }
            }
        } else {
            Text(
                text = "Install emulators (e.g., RetroArch, DuckStation, Dolphin) or link custom apps below.",
                style = MaterialTheme.typography.labelSmall,
                color = LauncherColors.TextMuted
            )
        }

        if (customEmulators.isNotEmpty()) {
            Text(
                text = "${customEmulators.size} custom emulator profile${if (customEmulators.size == 1) "" else "s"} registered.",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                color = accent
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ConsoleActionPillButton(
                label = "Manage All",
                accentColor = accent,
                onClick = onManageProfiles
            )
            ConsoleActionPillButton(
                label = "+ Add Custom Emulator",
                accentColor = accent,
                primary = true,
                onClick = onAddCustomEmulator
            )
        }
    }
}

private fun describeSettingsRow(row: SettingsRow, uiState: SettingsUiState): Triple<String, String, Boolean> = when (row) {
    SettingsRow.SCREEN_MODE -> Triple(
        uiState.preferences.screenModePreference.label,
        "Active: ${uiState.displayState.activeMode.friendlyLabel} • Displays detected: ${uiState.displayState.displayCount}",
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
        uiState.preferences.companionGameDimMode != CompanionGameDimMode.OFF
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
                "${uiState.storageState.defaultRomsDisplayPath} (press A to choose a custom folder)"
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
        if (uiState.preferences.romDownloadTarget == RomDownloadTarget.SECONDARY_SD &&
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
    SettingsRow.REDUCE_MOTION -> Triple(
        if (uiState.preferences.reduceMotion) "On" else "Off",
        "Disables page slides, scale motion, and animated glows for calmer instant transitions.",
        uiState.preferences.reduceMotion
    )
    SettingsRow.FLOATING_PROMPTS -> Triple(
        if (uiState.preferences.showFloatingPrompts) "On" else "Off",
        "Show subtle floating button hints at the bottom edge of screens.",
        uiState.preferences.showFloatingPrompts
    )
    SettingsRow.CUSTOM_WALLPAPER -> Triple(
        if (uiState.preferences.customWallpaperUri != null) "Active" else "Theme",
        "Fallback image behind Library & pages when focused item has no hero art.",
        uiState.preferences.customWallpaperUri != null
    )
    SettingsRow.UI_SOUND_PACK -> Triple(
        uiState.preferences.uiSoundPack.displayName,
        uiState.preferences.uiSoundPack.description,
        uiState.preferences.uiSoundPack != UiSoundPack.MUTED
    )
    SettingsRow.UI_SFX_VOLUME -> Triple(
        "${(uiState.preferences.uiSfxVolume * 100).toInt()}%",
        "Use D-pad Left/Right or press A to step navigation sound volume.",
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
    SettingsRow.PERMISSIONS_CHECKLIST -> Triple(
        "${uiState.permissionsReadiness.grantedCount}/${uiState.permissionsReadiness.totalCount} Ready",
        if (uiState.permissionsReadiness.allGranted) {
            "All recommended Android permissions are enabled."
        } else {
            "Open the guided permission checklist to finish setting up storage, Home, battery & alerts."
        },
        uiState.permissionsReadiness.allEssentialGranted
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

private fun settingsCategoryIcon(category: SettingsCategory): ImageVector = when (category) {
    SettingsCategory.DISPLAY -> Icons.Rounded.DisplaySettings
    SettingsCategory.LIBRARY_STORAGE -> Icons.Rounded.FolderSpecial
    SettingsCategory.EMULATORS -> Icons.Rounded.SportsEsports
    SettingsCategory.CLOUD_TROPHIES -> Icons.Rounded.CloudSync
    SettingsCategory.THEME_SOUND -> Icons.Rounded.Palette
    SettingsCategory.SYSTEM_UPDATES -> Icons.Rounded.SystemUpdate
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
    SettingsRow.REDUCE_MOTION -> Icons.Rounded.Tune
    SettingsRow.FLOATING_PROMPTS -> Icons.Rounded.SportsEsports
    SettingsRow.CUSTOM_WALLPAPER -> Icons.Rounded.Wallpaper
    SettingsRow.UI_SOUND_PACK -> Icons.Rounded.MusicNote
    SettingsRow.UI_SFX_VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsRow.AMBIENT_BGM -> Icons.Rounded.MusicNote
    SettingsRow.AMBIENT_BGM_VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsRow.AMBIENT_BGM_FOLDER -> Icons.Rounded.FolderOpen
    SettingsRow.PERMISSIONS_CHECKLIST -> Icons.Rounded.CheckCircle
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
        "New signed release ready. Press A to download & verify.",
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
        "Verified APK ready. Press A to launch Android installer.",
        true
    )
    is UpdateFlowState.Error -> Triple("Retry", state.message, false)
}

@Composable
private fun EmulatorProfilesModal(
    rows: List<ConsoleEmulatorAssignment>,
    customEmulators: List<EmulatorProfile>,
    focusedIndex: Int,
    onCycleEmulator: (String) -> Unit,
    onOpenCustomBuilder: () -> Unit,
    onDeleteCustomEmulator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val emuListState = rememberLazyListState()
    KeepListItemVisible(state = emuListState, focusedIndex = focusedIndex)

    ConsoleModalFrame(
        title = "Emulator Profiles",
        subtitle = "Press A on any system to cycle its default installed emulator.",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 580.dp,
        maxHeight = 420.dp,
        headerTrailing = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConsoleActionPillButton(
                    label = "+ Custom",
                    accentColor = accent,
                    primary = true,
                    onClick = onOpenCustomBuilder
                )
                ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControllerGlyph(button = "A", actionLabel = "Cycle", tint = accent)
                ConsoleActionPillButton(
                    label = "Done",
                    accentColor = accent,
                    primary = true,
                    onClick = onDismiss
                )
            }
        }
    ) {
        LazyColumn(
            state = emuListState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(rows, key = { _, assignment -> assignment.consoleId }) { idx, assignment ->
                val focused = idx == focusedIndex
                FocusFrame(
                    focused = focused,
                    onClick = { onCycleEmulator(assignment.consoleId) },
                    cornerRadius = 9.dp,
                    accentColor = accent,
                    surfaceColor = theme.glassSurface,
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
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = CollectorHudMonoFontFamily),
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
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                        color = accent,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
                    )
                }
                itemsIndexed(customEmulators, key = { _, custom -> "cust_${custom.id}" }) { _, custom ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.backgroundElevated)
                            .border(1.dp, theme.glassBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${custom.displayName} (${custom.consoleId.uppercase()})",
                                style = MaterialTheme.typography.labelMedium,
                                color = LauncherColors.TextPrimary
                            )
                            Text(
                                text = "Custom Emulator",
                                style = MaterialTheme.typography.labelSmall,
                                color = LauncherColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ConsoleActionPillButton(
                            label = "Remove",
                            accentColor = accent,
                            danger = true,
                            onClick = { onDeleteCustomEmulator(custom.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomEmulatorBuilderDialog(
    availableConsoles: List<ConsoleEmulatorAssignment>,
    installedApps: List<InstalledAppInfo>,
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
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    var consoleIndex by remember { mutableIntStateOf(0) }
    var displayName by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("") }
    var activityName by remember { mutableStateOf("") }
    var launchAction by remember { mutableStateOf("android.intent.action.VIEW") }
    var uriExtraKey by remember { mutableStateOf("") }
    var setAsDefault by remember { mutableStateOf(true) }
    val selectedConsole = availableConsoles.getOrNull(consoleIndex)
    val canSave = displayName.isNotBlank() && packageName.isNotBlank()

    ConsoleModalFrame(
        title = "Add Custom Emulator",
        subtitle = "Link any installed Android app to launch ROMs for a console system.",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        maxHeight = 430.dp,
        headerTrailing = {
            ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConsoleActionPillButton(
                    label = "Cancel",
                    accentColor = accent,
                    onClick = onDismiss
                )
                ConsoleActionPillButton(
                    label = "Save",
                    accentColor = accent,
                    primary = true,
                    enabled = canSave,
                    onClick = {
                        val cid = selectedConsole?.consoleId ?: "snes"
                        onSave(cid, displayName, packageName, activityName, launchAction, uriExtraKey, setAsDefault)
                    }
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 270.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (availableConsoles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(theme.backgroundElevated)
                        .border(1.dp, theme.glassBorder, RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Platform",
                        style = MaterialTheme.typography.labelMedium,
                        color = LauncherColors.TextSecondary
                    )
                    ConsoleValueStepper(
                        valueText = selectedConsole?.consoleName ?: "SNES",
                        focused = true,
                        accentColor = accent,
                        onStepPrev = {
                            consoleIndex = (consoleIndex - 1 + availableConsoles.size) % availableConsoles.size
                        },
                        onStepNext = {
                            consoleIndex = (consoleIndex + 1) % availableConsoles.size
                        }
                    )
                }
            }
            ConsoleDarkTextField(
                value = displayName,
                onValueChange = { displayName = it },
                placeholder = "Display Name (e.g., My Retro Emulator)",
                accentColor = accent,
                clearable = true,
                modifier = Modifier.fillMaxWidth()
            )
            ConsoleDarkTextField(
                value = packageName,
                onValueChange = { packageName = it },
                placeholder = "Package Name (e.g., org.example.emu)",
                accentColor = accent,
                clearable = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (installedApps.isNotEmpty()) {
                Text(
                    text = "Quick-fill from installed apps:",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    installedApps.take(6).chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pair.forEach { app ->
                                ConsoleActionPillButton(
                                    label = app.shortcut.label,
                                    accentColor = accent,
                                    onClick = {
                                        if (displayName.isBlank()) displayName = app.shortcut.label
                                        packageName = app.shortcut.packageName
                                        activityName = app.shortcut.activityName
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            ConsoleDarkTextField(
                value = activityName,
                onValueChange = { activityName = it },
                placeholder = "Activity Name (optional)",
                accentColor = accent,
                clearable = true,
                modifier = Modifier.fillMaxWidth()
            )
            ConsoleDarkTextField(
                value = launchAction,
                onValueChange = { launchAction = it },
                placeholder = "Intent Action (android.intent.action.VIEW)",
                accentColor = accent,
                modifier = Modifier.fillMaxWidth()
            )
            ConsoleDarkTextField(
                value = uriExtraKey,
                onValueChange = { uriExtraKey = it },
                placeholder = "ROM Extra Key (optional, e.g., ROM)",
                accentColor = accent,
                clearable = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.backgroundElevated)
                    .border(1.dp, theme.glassBorder, RoundedCornerShape(10.dp))
                    .consoleClickable { setAsDefault = !setAsDefault }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Set as console default",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherColors.TextPrimary
                )
                ConsoleMechanicalSwitch(
                    checked = setAsDefault,
                    accentColor = accent
                )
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
    val accent = LocalPlatformStyle.current.primaryAccent
    var draftKey by remember(initialKey) { mutableStateOf(initialKey) }
    ConsoleModalFrame(
        title = "SteamGridDB API Key",
        subtitle = "Optional fallback key for extra hero banners and box covers when Libretro doesn't have a match.",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 460.dp,
        headerTrailing = {
            ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (initialKey.isNotBlank()) {
                    ConsoleActionPillButton(
                        label = "Clear",
                        accentColor = accent,
                        danger = true,
                        onClick = { onSave("") }
                    )
                }
                ConsoleActionPillButton(
                    label = "Cancel",
                    accentColor = accent,
                    onClick = onDismiss
                )
                ConsoleActionPillButton(
                    label = "Save",
                    accentColor = accent,
                    primary = true,
                    onClick = { onSave(draftKey) }
                )
            }
        }
    ) {
        ConsoleDarkTextField(
            value = draftKey,
            onValueChange = { draftKey = it },
            placeholder = "Paste SteamGridDB API Key...",
            accentColor = accent,
            visualTransformation = PasswordVisualTransformation(),
            clearable = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RommConfigDialog(
    initialUrl: String,
    initialToken: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    var draftUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var draftToken by remember(initialToken) { mutableStateOf(initialToken) }
    ConsoleModalFrame(
        title = "RomM Server & API Token",
        subtitle = "Enter your self-hosted RomM address and a read-only Client API Token (starts with rmm_).",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 480.dp,
        headerTrailing = {
            ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (initialUrl.isNotBlank() || initialToken.isNotBlank()) {
                    ConsoleActionPillButton(
                        label = "Clear",
                        accentColor = accent,
                        danger = true,
                        onClick = { onSave("", "") }
                    )
                }
                ConsoleActionPillButton(
                    label = "Cancel",
                    accentColor = accent,
                    onClick = onDismiss
                )
                ConsoleActionPillButton(
                    label = "Test & Save",
                    accentColor = accent,
                    primary = true,
                    onClick = { onSave(draftUrl, draftToken) }
                )
            }
        }
    ) {
        ConsoleDarkTextField(
            value = draftUrl,
            onValueChange = { draftUrl = it },
            placeholder = "Server URL (https://romm.example.com)",
            accentColor = accent,
            clearable = true,
            modifier = Modifier.fillMaxWidth()
        )
        ConsoleDarkTextField(
            value = draftToken,
            onValueChange = { draftToken = it },
            placeholder = "Read-Only Client API Token",
            accentColor = accent,
            visualTransformation = PasswordVisualTransformation(),
            clearable = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RetroAchievementsDialog(
    initialUsername: String,
    initialApiKey: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalPlatformStyle.current.primaryAccent
    var draftUser by remember(initialUsername) { mutableStateOf(initialUsername) }
    var draftKey by remember(initialApiKey) { mutableStateOf(initialApiKey) }
    ConsoleModalFrame(
        title = "RetroAchievements Account",
        subtitle = "Connect your username and Web API key to display points, rank, and trophy checklists.",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 480.dp,
        headerTrailing = {
            ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (initialUsername.isNotBlank() || initialApiKey.isNotBlank()) {
                    ConsoleActionPillButton(
                        label = "Clear",
                        accentColor = accent,
                        danger = true,
                        onClick = { onSave("", "") }
                    )
                }
                ConsoleActionPillButton(
                    label = "Cancel",
                    accentColor = accent,
                    onClick = onDismiss
                )
                ConsoleActionPillButton(
                    label = "Save & Sync",
                    accentColor = accent,
                    primary = true,
                    onClick = { onSave(draftUser, draftKey) }
                )
            }
        }
    ) {
        ConsoleDarkTextField(
            value = draftUser,
            onValueChange = { draftUser = it },
            placeholder = "RetroAchievements Username",
            accentColor = accent,
            clearable = true,
            modifier = Modifier.fillMaxWidth()
        )
        ConsoleDarkTextField(
            value = draftKey,
            onValueChange = { draftKey = it },
            placeholder = "Web API Key",
            accentColor = accent,
            visualTransformation = PasswordVisualTransformation(),
            clearable = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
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
    val accent = LocalPlatformStyle.current.primaryAccent
    var draftUser by remember(initialUsername) { mutableStateOf(initialUsername) }
    var draftPass by remember(initialPassword) { mutableStateOf(initialPassword) }
    var draftDevId by remember(initialDevId) { mutableStateOf(initialDevId) }
    var draftDevPass by remember(initialDevPassword) { mutableStateOf(initialDevPassword) }
    val hasInitial = initialUsername.isNotBlank() ||
        initialPassword.isNotBlank() ||
        initialDevId.isNotBlank() ||
        initialDevPassword.isNotBlank()

    ConsoleModalFrame(
        title = "ScreenScraper Account",
        subtitle = "Optional free account for file-fingerprint matching, ratings, descriptions, and art. Passwords are never backed up.",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 500.dp,
        maxHeight = 420.dp,
        headerTrailing = {
            ControllerGlyph(button = "B", actionLabel = "Close", tint = accent)
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasInitial) {
                    ConsoleActionPillButton(
                        label = "Clear",
                        accentColor = accent,
                        danger = true,
                        onClick = { onSave("", "", "", "") }
                    )
                }
                ConsoleActionPillButton(
                    label = "Cancel",
                    accentColor = accent,
                    onClick = onDismiss
                )
                ConsoleActionPillButton(
                    label = "Save",
                    accentColor = accent,
                    primary = true,
                    onClick = { onSave(draftUser, draftPass, draftDevId, draftDevPass) }
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 240.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ConsoleDarkTextField(
                value = draftUser,
                onValueChange = { draftUser = it },
                placeholder = "Username",
                accentColor = accent,
                clearable = true,
                modifier = Modifier.fillMaxWidth()
            )
            ConsoleDarkTextField(
                value = draftPass,
                onValueChange = { draftPass = it },
                placeholder = "Password",
                accentColor = accent,
                visualTransformation = PasswordVisualTransformation(),
                clearable = true,
                modifier = Modifier.fillMaxWidth()
            )
            ConsoleDarkTextField(
                value = draftDevId,
                onValueChange = { draftDevId = it },
                placeholder = "Developer ID (optional)",
                accentColor = accent,
                clearable = true,
                modifier = Modifier.fillMaxWidth()
            )
            ConsoleDarkTextField(
                value = draftDevPass,
                onValueChange = { draftDevPass = it },
                placeholder = "Developer Password (optional)",
                accentColor = accent,
                visualTransformation = PasswordVisualTransformation(),
                clearable = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
