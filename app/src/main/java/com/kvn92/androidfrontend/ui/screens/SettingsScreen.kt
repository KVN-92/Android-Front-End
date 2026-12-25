package com.kvn92.androidfrontend.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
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
import com.kvn92.androidfrontend.ui.components.ConsoleHardwareEmblem
import com.kvn92.androidfrontend.ui.components.ConsoleMechanicalSwitch
import com.kvn92.androidfrontend.ui.components.ConsoleModalFrame
import com.kvn92.androidfrontend.ui.components.ConsoleSegmentedBar
import com.kvn92.androidfrontend.ui.components.ConsoleValueStepper
import com.kvn92.androidfrontend.ui.components.ControllerGlyph
import com.kvn92.androidfrontend.ui.components.CustomWallpaperModal
import com.kvn92.androidfrontend.ui.components.KeepListItemVisible
import com.kvn92.androidfrontend.ui.components.SaveFoldersModal
import com.kvn92.androidfrontend.ui.components.ScraperQueueModal
import com.kvn92.androidfrontend.ui.components.StylizedPageTitle
import com.kvn92.androidfrontend.ui.components.consoleClickable
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.androidfrontend.viewmodel.EmulatorFilterTab
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsSubSection
import com.kvn92.androidfrontend.viewmodel.SettingsSubSectionId
import com.kvn92.androidfrontend.viewmodel.SettingsUiState

private val SETTINGS_CONTROL_BOX_WIDTH = 152.dp

private sealed interface SettingsPaneItem {
    val key: String

    data class SectionHeader(
        val section: SettingsSubSection,
        val isFirst: Boolean
    ) : SettingsPaneItem {
        override val key: String = "header_${section.id.name}"
    }

    data class OptionRow(
        val row: SettingsRow
    ) : SettingsPaneItem {
        override val key: String = "row_${row.name}"
    }
}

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
    onSelectEmulatorFilterTab: (EmulatorFilterTab) -> Unit = {},
    onCycleEmulatorDirection: (String, Boolean) -> Unit = { consoleId, _ -> onCycleEmulator(consoleId) },
    showFloatingPrompts: Boolean = true
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val isRailExpanded = uiState.paneFocus == SettingsPaneFocus.RAIL
    val paneItems = remember(uiState.selectedCategory) {
        buildList {
            uiState.selectedCategory.sections.forEachIndexed { sectionIndex, section ->
                add(SettingsPaneItem.SectionHeader(section = section, isFirst = sectionIndex == 0))
                section.rows.forEach { row ->
                    add(SettingsPaneItem.OptionRow(row = row))
                }
            }
        }
    }
    val focusedItemIdx = paneItems.indexOfFirst { item ->
        item is SettingsPaneItem.OptionRow && item.row == uiState.focusedRow
    }.coerceAtLeast(0)
    val scrollTargetIdx = if (focusedItemIdx == 1) 0 else focusedItemIdx
    val contentListState = rememberLazyListState()
    KeepListItemVisible(
        state = contentListState,
        focusedIndex = scrollTargetIdx
    )

    val missingPermsCount = (uiState.permissionsReadiness.totalCount - uiState.permissionsReadiness.grantedCount)
        .coerceAtLeast(0)
    val installedEmulatorsCount = uiState.consoleEmulatorRows.count { it.isInstalled }
    val totalEmulatorsCount = uiState.consoleEmulatorRows.size
    val animDurationMs = if (reduceMotion) 0 else 200

    val expandedContentAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "settingsRailExpandedAlpha"
    )
    val rightPaneAlpha by animateFloatAsState(
        targetValue = if (isRailExpanded) 0.52f else 1f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "settingsRightPaneAlpha"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StylizedPageTitle(
                    title = "Settings",
                    accentColor = accent
                )

                uiState.displayState.readinessMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherColors.AccentAmber,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }

            // Borderless Two-Pane Console System Menu (flush left & extending to bottom screen edge)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val expandedRailWidth = maxWidth * 0.30f
                val collapsedRailWidth = maxOf(maxWidth * 0.10f, 48.dp)
                val railWidth by animateDpAsState(
                    targetValue = if (isRailExpanded) expandedRailWidth else collapsedRailWidth,
                    animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                    label = "settingsRailWidth"
                )
                val dividerColor = if (isOled) {
                    LauncherColors.TextPrimary.copy(alpha = 0.48f)
                } else {
                    LauncherColors.TextPrimary.copy(alpha = 0.40f)
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Categories Rail: vertically centered ONLY in 30% expanded mode, top-aligned in 10% icon mode
                    Column(
                        modifier = Modifier
                            .width(railWidth)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                top = if (isRailExpanded) 8.dp else 6.dp,
                                bottom = 12.dp
                            )
                            .testTag("settings_category_rail"),
                        verticalArrangement = if (isRailExpanded) {
                            Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                        } else {
                            Arrangement.spacedBy(4.dp, Alignment.Top)
                        }
                    ) {
                        SettingsCategory.entries.forEach { category ->
                            val selected = category == uiState.selectedCategory
                            val statusChip: Pair<String, Color>? = when (category) {
                                SettingsCategory.LIBRARY_EMULATORS -> "$installedEmulatorsCount/$totalEmulatorsCount" to
                                    if (installedEmulatorsCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                                SettingsCategory.SYSTEM_UPDATES -> if (!uiState.permissionsReadiness.allEssentialGranted && missingPermsCount > 0) {
                                    "${missingPermsCount}!" to LauncherColors.AccentAmber
                                } else {
                                    null
                                }
                                else -> null
                            }
                            val showConnectedDot = category == SettingsCategory.CLOUD_SERVICES && uiState.pass2ServicesConnected > 0

                            val popAnimMs = if (reduceMotion) 0 else 160
                            val expandedPopProgress by animateFloatAsState(
                                targetValue = if (selected && isRailExpanded) 1f else 0f,
                                animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                label = "settingsCategoryPop_${category.name}"
                            )
                            val targetIconSize = when {
                                isRailExpanded -> (18f + 4.5f * expandedPopProgress).dp
                                selected -> 28.dp
                                else -> 22.dp
                            }
                            val iconSize by animateDpAsState(
                                targetValue = targetIconSize,
                                animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                label = "settingsCategoryIconSize_${category.name}"
                            )
                            val rightPopPx = with(LocalDensity.current) {
                                (if (reduceMotion) 0.dp else (7f * expandedPopProgress).dp).toPx()
                            }
                            val labelFontSize = (13f + 2.5f * expandedPopProgress).sp

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .consoleClickable(
                                        onClick = {
                                            // In 30% expanded mode: tap selects & enters (collapses to 10%).
                                            // In 10% collapsed mode: tap selects & expands menu back to 30%.
                                            onSelectCategory(category, isRailExpanded)
                                        }
                                    )
                                    .testTag("settings_category_${category.name.lowercase()}"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (expandedContentAlpha > 0.02f) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                alpha = expandedContentAlpha
                                                translationX = rightPopPx
                                            }
                                            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = settingsCategoryIcon(category),
                                            contentDescription = category.label,
                                            tint = if (selected) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.68f),
                                            modifier = Modifier.size(iconSize)
                                        )
                                        Text(
                                            text = category.label,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = CollectorDisplayFontFamily,
                                                fontSize = labelFontSize,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                            ),
                                            color = if (selected) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.70f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (statusChip != null) {
                                            Text(
                                                text = statusChip.first,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = CollectorHudMonoFontFamily,
                                                    fontSize = 9.5.sp,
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

                                val collapsedIconAlpha = 1f - expandedContentAlpha
                                if (collapsedIconAlpha > 0.02f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer { alpha = collapsedIconAlpha }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = settingsCategoryIcon(category),
                                            contentDescription = category.label,
                                            tint = if (selected) accent else LauncherColors.TextSecondary.copy(alpha = 0.56f),
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Crisp 2dp Solid High-Contrast Dividing Edge spanning down to bottom screen edge
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(dividerColor)
                            .testTag("settings_rail_divider")
                    )

                    // Right Content Pane (flush against the 2dp rail divider, slim expandable rows + 152dp aligned control boxes)
                    LazyColumn(
                        state = contentListState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer { alpha = rightPaneAlpha }
                            .testTag("settings_content_pane"),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        items(paneItems, key = { it.key }) { item ->
                            when (item) {
                                is SettingsPaneItem.SectionHeader -> {
                                    SettingsSubCategoryHeader(
                                        section = item.section,
                                        isFirst = item.isFirst,
                                        accent = accent
                                    )
                                }
                                is SettingsPaneItem.OptionRow -> {
                                    val isRowFocused = uiState.paneFocus == SettingsPaneFocus.CONTENT &&
                                        uiState.focusedRow == item.row
                                    SettingsOptionRow(
                                        row = item.row,
                                        uiState = uiState,
                                        focused = isRowFocused,
                                        accent = accent,
                                        onActivate = { onActivateRow(item.row) },
                                        onStep = { forward -> onStepRow(item.row, forward) },
                                        onResetCustomFolder = { onResetCustomFolder(item.row) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.showEmulatorDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            EmulatorProfilesFullScreenPage(
                allRows = uiState.consoleEmulatorRows,
                filteredRows = uiState.filteredEmulatorRows,
                customEmulators = uiState.customEmulators,
                selectedTab = uiState.emulatorFilterTab,
                focusedIndex = uiState.emulatorDialogFocusedIndex,
                onSelectTab = onSelectEmulatorFilterTab,
                onCycleEmulator = onCycleEmulatorDirection,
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
private fun SettingsSubCategoryHeader(
    section: SettingsSubSection,
    isFirst: Boolean,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirst) 6.dp else 18.dp, bottom = 4.dp)
            .testTag("settings_subsection_${section.id.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 20.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = settingsSubSectionIcon(section.id),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = section.title.uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = CollectorDisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = 1.2.sp
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Stronger 2dp gradient underline flush against the 2dp rail divider on the left
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to accent.copy(alpha = 0.95f),
                            0.46f to accent.copy(alpha = 0.42f),
                            0.84f to LauncherColors.TextPrimary.copy(alpha = 0.14f),
                            1.0f to Color.Transparent
                        )
                    )
                )
        )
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
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val animDurationMs = if (reduceMotion) 0 else 160

    val focusProgress by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
        label = "settingsRowFocusProgress_${row.name}"
    )

    val hasCustomOverride = when (row) {
        SettingsRow.ROM_FOLDER -> !uiState.preferences.romRootFolderUri.isNullOrBlank()
        SettingsRow.SECONDARY_ROM_FOLDER -> !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
        SettingsRow.ARTWORK_FOLDER -> !uiState.preferences.artworkFolderUri.isNullOrBlank()
        SettingsRow.AMBIENT_BGM_FOLDER -> !uiState.preferences.ambientBgmFolderUri.isNullOrBlank()
        else -> false
    }

    val (valueText, detailText, okTint) = describeSettingsRow(row, uiState)
    val valueTint = if (okTint) LauncherColors.TextPrimary else LauncherColors.AccentAmber

    val switchChecked: Boolean? = when (row) {
        SettingsRow.SWAP_DISPLAYS -> uiState.preferences.swapDisplays
        SettingsRow.IMMERSIVE_MODE -> uiState.preferences.immersiveModeEnabled
        SettingsRow.REDUCE_MOTION -> uiState.preferences.reduceMotion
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
        SettingsRow.FLOATING_PROMPTS,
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

    val useMonoValue = row in setOf(
        SettingsRow.EMULATOR_PROFILES,
        SettingsRow.CLEAR_ARTWORK_CACHE,
        SettingsRow.SAVE_FOLDERS,
        SettingsRow.PERMISSIONS_CHECKLIST,
        SettingsRow.CURRENT_VERSION,
        SettingsRow.CHECK_UPDATES
    )

    val rowBgAlpha = (if (isOled) 0.11f else 0.08f) * focusProgress
    val boxShape = RoundedCornerShape(8.dp)
    val darkBoxFill = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.78f)
    val boxBorderColor = if (focused) accent else LauncherColors.TextPrimary.copy(alpha = 0.22f)
    val boxBorderWidth = if (focused) 1.5.dp else 1.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .background(if (rowBgAlpha > 0.002f) accent.copy(alpha = rowBgAlpha) else Color.Transparent)
            .consoleClickable(onClick = onActivate)
            .padding(
                start = 18.dp,
                end = 20.dp,
                top = if (focused) 7.dp else 5.dp,
                bottom = if (focused) 7.dp else 5.dp
            )
            .testTag("settings_row_${row.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (reduceMotion) Modifier
                        else Modifier.animateContentSize(animationSpec = tween(150, easing = FastOutSlowInEasing))
                    ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontSize = if (focused) 14.5.sp else 13.5.sp,
                        fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (focused) LauncherColors.TextPrimary else LauncherColors.TextPrimary.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = if (focused) 12.sp else 11.5.sp,
                        lineHeight = if (focused) 16.sp else 14.5.sp
                    ),
                    color = if (focused) {
                        LauncherColors.TextSecondary.copy(alpha = 0.96f)
                    } else {
                        LauncherColors.TextSecondary.copy(alpha = 0.72f)
                    },
                    maxLines = if (focused) 3 else 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (inlineProgress != null) {
                    ConsoleSegmentedBar(
                        progress = inlineProgress,
                        accentColor = if (focused) accent else accent.copy(alpha = 0.65f),
                        segments = 16,
                        height = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.70f)
                            .padding(top = 2.dp)
                    )
                }
            }

            if (hasCustomOverride) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .consoleClickable(onClick = onResetCustomFolder)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = LauncherColors.AccentAmber
                    )
                }
            }

            // Uniform 152dp right-aligned bordered control boxes
            when {
                switchChecked != null -> {
                    val onTextColor = if (accent.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White
                    val fillColor = if (switchChecked) accent else darkBoxFill
                    val strokeColor = when {
                        focused && switchChecked -> Color.White.copy(alpha = 0.88f)
                        focused -> accent
                        switchChecked -> accent
                        else -> LauncherColors.TextPrimary.copy(alpha = 0.22f)
                    }
                    Box(
                        modifier = Modifier
                            .width(SETTINGS_CONTROL_BOX_WIDTH)
                            .height(30.dp)
                            .clip(boxShape)
                            .background(fillColor)
                            .border(boxBorderWidth, strokeColor, boxShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (switchChecked) "ON" else "OFF",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.9.sp
                            ),
                            color = if (switchChecked) onTextColor else LauncherColors.TextMuted,
                            maxLines = 1
                        )
                    }
                }
                isStepperRow -> {
                    val arrowColor = if (focused) accent else LauncherColors.TextMuted.copy(alpha = 0.65f)
                    Row(
                        modifier = Modifier
                            .width(SETTINGS_CONTROL_BOX_WIDTH)
                            .height(30.dp)
                            .clip(boxShape)
                            .background(darkBoxFill)
                            .border(boxBorderWidth, boxBorderColor, boxShape),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(28.dp)
                                .consoleClickable { onStep(false) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "◄",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = arrowColor
                            )
                        }
                        Text(
                            text = valueText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (focused) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(28.dp)
                                .consoleClickable { onStep(true) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "►",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = arrowColor
                            )
                        }
                    }
                }
                else -> {
                    val isReadOnly = row == SettingsRow.CURRENT_VERSION
                    Box(
                        modifier = Modifier
                            .width(SETTINGS_CONTROL_BOX_WIDTH)
                            .height(30.dp)
                            .clip(boxShape)
                            .background(if (isReadOnly) darkBoxFill.copy(alpha = 0.45f) else darkBoxFill)
                            .border(
                                width = boxBorderWidth,
                                color = if (isReadOnly && !focused) {
                                    LauncherColors.TextPrimary.copy(alpha = 0.14f)
                                } else {
                                    boxBorderColor
                                },
                                shape = boxShape
                            )
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = valueText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = if (useMonoValue) CollectorHudMonoFontFamily else CollectorDisplayFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = if (focused || isReadOnly) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = when {
                                isReadOnly -> accent
                                focused -> valueTint
                                else -> valueTint.copy(alpha = 0.86f)
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun describeSettingsRow(row: SettingsRow, uiState: SettingsUiState): Triple<String, String, Boolean> = when (row) {
    SettingsRow.SCREEN_MODE -> Triple(
        uiState.preferences.screenModePreference.label,
        "Choose between Single-Screen, automatic Dual-Screen, or Portrait Dual-Screen simulator. Active mode: ${uiState.displayState.activeMode.friendlyLabel} (${uiState.displayState.displayCount} display${if (uiState.displayState.displayCount == 1) "" else "s"} detected).",
        true
    )
    SettingsRow.SWAP_DISPLAYS -> Triple(
        if (uiState.preferences.swapDisplays) "Swapped" else "Normal",
        "Flip which physical screen displays the Primary console launcher and which hosts the bottom Companion desk on dual-screen handhelds.",
        uiState.preferences.swapDisplays
    )
    SettingsRow.IMMERSIVE_MODE -> Triple(
        if (uiState.preferences.immersiveModeEnabled) "On" else "Off",
        "Hides Android status and navigation bars edge-to-edge for a true console look (swipe any screen edge to peek system bars).",
        uiState.preferences.immersiveModeEnabled
    )
    SettingsRow.APP_LAUNCH_SCREEN -> Triple(
        uiState.preferences.defaultAppLaunchScreen.label,
        "Controls whether installed Android apps launched from the Apps drawer open on your top Primary display or bottom Companion screen.",
        true
    )
    SettingsRow.COMPANION_GAME_DIM -> Triple(
        uiState.preferences.companionGameDimMode.label,
        "Automatically dims or turns off the bottom Companion screen while you play a game to save battery and reduce screen glare.",
        uiState.preferences.companionGameDimMode != CompanionGameDimMode.OFF
    )
    SettingsRow.DEFAULT_HOME -> Triple(
        if (uiState.systemStatus.isDefaultHomeLauncher) "Active" else "Set Home",
        "Makes Console Front-End your Android Home launcher so pressing the Home button always returns straight to your game library.",
        uiState.systemStatus.isDefaultHomeLauncher
    )
    SettingsRow.OVERLAY_PERMISSION -> Triple(
        if (uiState.displayState.canDrawOverlays) "Granted" else "Optional",
        "Allows the launcher to present the Companion desk on a secondary display if your device firmware restricts multi-display windows.",
        uiState.displayState.canDrawOverlays
    )
    SettingsRow.BRIGHTNESS_PERMISSION -> Triple(
        if (uiState.systemStatus.canWriteSystemSettings) "Granted" else "Window Only",
        "Lets the Quick Settings slider control system-wide display brightness across Android instead of only dimming the launcher window.",
        uiState.systemStatus.canWriteSystemSettings
    )
    SettingsRow.STORAGE_ACCESS -> Triple(
        if (uiState.storageState.hasAllFilesAccess) "Ready" else "Grant Access",
        if (uiState.storageState.hasAllFilesAccess) {
            "All Files Access granted. Organizes ROMs, downloaded_media, music, backups, and updates automatically inside ${uiState.storageState.displayRootPath}/."
        } else {
            "Grants All Files Access so Console Front-End creates ${uiState.storageState.displayRootPath}/ for easy USB transfers and ES-DE media sharing."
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
                "Scanning custom ROM root ${StorageUriUtils.shortTreeLabel(uiState.preferences.romRootFolderUri)}. Select to change or tap Reset to return to default."
            uiState.storageState.hasAllFilesAccess ->
                "Using default ${uiState.storageState.defaultRomsDisplayPath} with per-console subfolders. Select to point to any custom storage folder."
            else ->
                "Choose the folder containing your per-console ROM subfolders, or grant All Files Access above to use ${uiState.storageState.defaultRomsDisplayPath}."
        },
        !uiState.preferences.romRootFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
    )
    SettingsRow.SECONDARY_ROM_FOLDER -> Triple(
        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) "Connected" else "Optional",
        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) {
            "Merging extra ROMs from ${StorageUriUtils.shortTreeLabel(uiState.preferences.secondaryRomFolderUri)} with Internal storage. Tap Reset to disconnect."
        } else {
            "Link a microSD card or external ROM directory alongside Internal storage. Internal wins duplicates and unplugging preserves favorites and play time."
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
            "Selects whether new RomM cloud downloads save to Internal storage or your linked SD Card folder (${uiState.preferences.romDownloadTarget.label} active)."
        } else {
            "New RomM downloads currently save to Internal (/ConsoleFrontEnd/ROMs). Connect an SD Card folder above to choose between storage locations."
        },
        true
    )
    SettingsRow.SCAN_ROMS -> Triple(
        if (uiState.isScanningRoms) "Scanning" else "Scan Now",
        uiState.romScanSummary.ifBlank {
            "Walks your active ROM folders to discover new games, detect console platforms, and match local ES-DE artwork automatically."
        },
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
                "Loading box art, heroes, logos, and snaps from custom folder ${StorageUriUtils.shortTreeLabel(uiState.preferences.artworkFolderUri)}."
            uiState.storageState.hasAllFilesAccess ->
                "Using ES-DE compatible ${uiState.storageState.defaultGameArtDisplayPath} with .nomedia enabled so game artwork stays hidden from your Gallery."
            else ->
                "Saves scraped covers in app-private cache until All Files Access is granted or a custom ES-DE artwork directory is selected."
        },
        !uiState.preferences.artworkFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
    )
    SettingsRow.EMULATOR_PROFILES -> {
        val installedCount = uiState.consoleEmulatorRows.count { it.isInstalled }
        Triple(
            "$installedCount/${uiState.consoleEmulatorRows.size} Ready",
            "Opens the full-screen Emulator Profiles workspace to inspect detected Android emulators, switch system defaults, and add custom cores.",
            installedCount > 0
        )
    }
    SettingsRow.ROMM_SERVER -> Triple(
        if (uiState.preferences.rommBaseUrl.isNotBlank()) "Configured" else "Configure",
        uiState.preferences.rommBaseUrl.ifBlank {
            "Connect your self-hosted RomM server using its base URL and a read-only Client API Token to browse and download cloud ROMs."
        },
        uiState.preferences.rommBaseUrl.isNotBlank()
    )
    SettingsRow.ROMM_SYNC -> Triple(
        if (uiState.isSyncingRomm) "Syncing..." else "Sync Now",
        uiState.rommStatus.ifBlank {
            "Fetches your latest platforms, cloud ROM catalog, metadata descriptions, and offline cover art from your connected RomM server."
        },
        uiState.preferences.rommBaseUrl.isNotBlank() && !uiState.isSyncingRomm
    )
    SettingsRow.RETRO_ACHIEVEMENTS -> Triple(
        if (uiState.preferences.raUsername.isNotBlank() && uiState.preferences.raApiKey.isNotBlank()) {
            "Signed In"
        } else {
            "Connect"
        },
        uiState.raStatus.ifBlank {
            "Links your RetroAchievements account via username and Web API key to track hardcore points, mastery badges, and per-game trophy checklists."
        },
        uiState.preferences.raUsername.isNotBlank()
    )
    SettingsRow.SCRAPE_ARTWORK -> Triple(
        if (uiState.isScrapingArtwork) uiState.artworkStatus else "Open Queue",
        uiState.artworkStatus.ifBlank {
            "Opens the cancellable bulk artwork queue to download missing box art, hero banners, clear logos, screenshots, and game descriptions."
        },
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
            if (configured) "Connected" else "Sign In",
            if (configured) {
                "Signed in$usernamePart. Uses MD5 ROM hashes to scrape accurate synopses, ratings, publisher details, box art, and fanart."
            } else {
                "Connect a free ScreenScraper account to enable MD5-accurate retro metadata, descriptions, ratings, clear logos, and high-res box art."
            },
            configured
        )
    }
    SettingsRow.STEAMGRIDDB_KEY -> Triple(
        if (uiState.preferences.steamGridDbApiKey.isNotBlank()) "Connected" else "Add Key",
        if (uiState.preferences.steamGridDbApiKey.isNotBlank()) {
            "API key configured. Automatically fetches widescreen hero banners, custom grids, and crisp clear logos for your games."
        } else {
            "Add your personal SteamGridDB API key to pull high-resolution widescreen hero banners, grid posters, and transparent clear logos."
        },
        uiState.preferences.steamGridDbApiKey.isNotBlank()
    )
    SettingsRow.CLEAR_ARTWORK_CACHE -> Triple(
        uiState.artworkCacheLabel,
        "Deletes cached remote artwork thumbnails to free storage space while leaving your ROMs, video snaps, manuals, and custom art untouched.",
        false
    )
    SettingsRow.BACKUP_EXPORT -> Triple(
        "Export JSON",
        uiState.backupStatus.ifBlank {
            if (uiState.storageState.hasAllFilesAccess) {
                "Saves launcher settings, themes, collections, custom emulators, favorites, and play time directly to ${uiState.storageState.defaultBackupsDisplayPath} (secrets excluded)."
            } else {
                "Exports your settings, themes, collections, custom emulators, favorites, notes, and play time as a portable JSON file (API keys excluded)."
            }
        },
        true
    )
    SettingsRow.BACKUP_RESTORE -> Triple(
        "Restore JSON",
        "Imports a previously exported v1 or v2 JSON backup to restore your library preferences and favorites without overwriting saved API keys.",
        true
    )
    SettingsRow.SAVE_FOLDERS -> Triple(
        "${uiState.saveFolders.size} Saved",
        "Choose which emulator save directories on your device are bundled together whenever you export a ZIP save snapshot.",
        uiState.saveFolders.isNotEmpty()
    )
    SettingsRow.SAVE_SNAPSHOT_EXPORT -> Triple(
        "Export ZIP",
        uiState.saveSnapshotStatus.ifBlank {
            if (uiState.storageState.hasAllFilesAccess) {
                "Compresses all registered emulator save folders into a timestamped ZIP archive inside ${uiState.storageState.defaultBackupsDisplayPath}."
            } else {
                "Compresses all registered emulator save folders (and optional launcher JSON config) into a timestamped ZIP archive for safekeeping."
            }
        },
        uiState.saveFolders.isNotEmpty() || uiState.preferences.bundleSavesWithBackup
    )
    SettingsRow.SAVE_SNAPSHOT_RESTORE -> Triple(
        "Restore ZIP",
        "Safely extracts emulator save files from a snapshot ZIP archive back into your registered save directories with path-traversal protection.",
        true
    )
    SettingsRow.THEME_PACK -> Triple(
        uiState.preferences.themePack.displayName,
        "${uiState.preferences.themePack.tagline}. Changes surface glass tint, obsidian depth, OLED contrast, and ambient styling across every hub.",
        true
    )
    SettingsRow.LAYOUT_DENSITY -> Triple(
        uiState.preferences.layoutDensity.displayName,
        "Controls how many game covers and app tiles fit on screen at once, adjusting poster sizing and spacing across Library and Apps.",
        true
    )
    SettingsRow.REDUCE_MOTION -> Triple(
        if (uiState.preferences.reduceMotion) "On" else "Off",
        "Replaces sliding transitions, pop-out springs, and animated pulses with crisp instant snaps for faster, calmer navigation.",
        uiState.preferences.reduceMotion
    )
    SettingsRow.FLOATING_PROMPTS -> Triple(
        uiState.preferences.floatingPromptMode.label,
        "Sets how long to wait while idle before the borderless bottom controller glyphs fade in (0.5s, 0.8s, 1s, Always On, or Off).",
        uiState.preferences.floatingPromptMode.enabled
    )
    SettingsRow.CUSTOM_WALLPAPER -> Triple(
        if (uiState.preferences.customWallpaperUri != null) "Active" else "Theme",
        "Pick any local photo or artwork to display as the ambient backdrop whenever the focused game or page has no hero banner.",
        uiState.preferences.customWallpaperUri != null
    )
    SettingsRow.UI_SOUND_PACK -> Triple(
        uiState.preferences.uiSoundPack.displayName,
        "${uiState.preferences.uiSoundPack.description}. Plays synthesized console clicks, ticks, and confirm chimes as you navigate.",
        uiState.preferences.uiSoundPack != UiSoundPack.MUTED
    )
    SettingsRow.UI_SFX_VOLUME -> Triple(
        "${(uiState.preferences.uiSfxVolume * 100).toInt()}%",
        "Adjusts the independent volume level for controller ticks, confirms, and navigation sound effects without changing Android media volume.",
        uiState.preferences.uiSfxVolume > 0.01f
    )
    SettingsRow.AMBIENT_BGM -> Triple(
        if (uiState.preferences.ambientBgmEnabled) "On" else "Off",
        "Plays calm background menu music while browsing your collection and automatically pauses whenever you launch a game or leave the app.",
        uiState.preferences.ambientBgmEnabled
    )
    SettingsRow.AMBIENT_BGM_VOLUME -> Triple(
        "${(uiState.preferences.ambientBgmVolume * 100).toInt()}%",
        "Sets the independent volume for ambient menu music relative to your UI clicks and system media playback.",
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
                "Shuffling custom music tracks from ${StorageUriUtils.shortTreeLabel(uiState.preferences.ambientBgmFolderUri)}."
            uiState.storageState.hasAllFilesAccess ->
                "Automatically plays audio files dropped into ${uiState.storageState.defaultMusicDisplayPath}, or falls back to the built-in synth pad."
            else ->
                "Pick a folder containing MP3, OGG, WAV, M4A, FLAC, or AAC tracks, or leave unset to use the seamless built-in synth pad loop."
        },
        !uiState.preferences.ambientBgmFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
    )
    SettingsRow.PERMISSIONS_CHECKLIST -> Triple(
        "${uiState.permissionsReadiness.grantedCount}/${uiState.permissionsReadiness.totalCount} Ready",
        if (uiState.permissionsReadiness.allGranted) {
            "All recommended Android permissions are granted so storage, dual-screen overlays, brightness, and Home integration work smoothly."
        } else {
            "Opens the guided readiness checklist to grant remaining permissions for storage, Home launcher role, brightness, and overlays."
        },
        uiState.permissionsReadiness.allEssentialGranted
    )
    SettingsRow.CURRENT_VERSION -> Triple(
        "v${uiState.versionName}",
        "Currently installed build of Console Front-End (v${uiState.versionName}, build ${uiState.versionCode}).",
        true
    )
    SettingsRow.CHECK_UPDATES -> describeUpdateRow(uiState.updateState)
    SettingsRow.INCLUDE_PRERELEASES -> Triple(
        if (uiState.preferences.includePrereleases) "On" else "Off",
        "Opt in to alpha pre-release builds from GitHub Releases so you receive the newest features and fixes ahead of stable releases.",
        uiState.preferences.includePrereleases
    )
    SettingsRow.WHATS_NEW -> Triple(
        "Changelog",
        "Opens the bundled offline release notes for v${uiState.versionName} detailing recent improvements, new features, and bug fixes.",
        true
    )
    SettingsRow.SWAP_FACE_BUTTONS -> Triple(
        if (uiState.preferences.swapFaceButtons) "Xbox (B/A)" else "AYN (A/B)",
        "Swaps A/B (Confirm/Back) and X/Y actions across physical gamepads, the portrait test deck, and on-screen controller glyphs.",
        uiState.preferences.swapFaceButtons
    )
    SettingsRow.HAPTICS -> Triple(
        if (uiState.preferences.hapticsEnabled) "On" else "Off",
        "Enables crisp micro-detent vibrations on D-pad ticks, button confirms, and list boundaries on supported controllers and handhelds.",
        uiState.preferences.hapticsEnabled
    )
}

private fun settingsCategoryIcon(category: SettingsCategory): ImageVector = when (category) {
    SettingsCategory.APPEARANCE_AUDIO -> Icons.Rounded.Palette
    SettingsCategory.DISPLAY_CONTROLS -> Icons.Rounded.DisplaySettings
    SettingsCategory.LIBRARY_EMULATORS -> Icons.Rounded.FolderSpecial
    SettingsCategory.CLOUD_SERVICES -> Icons.Rounded.CloudSync
    SettingsCategory.BACKUPS_SAVES -> Icons.Rounded.Backup
    SettingsCategory.SYSTEM_UPDATES -> Icons.Rounded.SystemUpdate
}

private fun settingsSubSectionIcon(sectionId: SettingsSubSectionId): ImageVector = when (sectionId) {
    SettingsSubSectionId.VISUALS_LAYOUT -> Icons.Rounded.Palette
    SettingsSubSectionId.AUDIO_MUSIC -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsSubSectionId.SCREENS_LAYOUT -> Icons.Rounded.DisplaySettings
    SettingsSubSectionId.CONTROLLER_HAPTICS -> Icons.Rounded.SportsEsports
    SettingsSubSectionId.ROM_FOLDERS_SCANNING -> Icons.Rounded.FolderOpen
    SettingsSubSectionId.ARTWORK_MEDIA -> Icons.Rounded.PhotoLibrary
    SettingsSubSectionId.EMULATORS -> Icons.Rounded.Tune
    SettingsSubSectionId.ROMM_CLOUD -> Icons.Rounded.CloudSync
    SettingsSubSectionId.RETRO_ACHIEVEMENTS -> Icons.Rounded.EmojiEvents
    SettingsSubSectionId.ARTWORK_SCRAPERS -> Icons.Rounded.AutoAwesome
    SettingsSubSectionId.LAUNCHER_CONFIG -> Icons.Rounded.Backup
    SettingsSubSectionId.SAVE_SNAPSHOTS -> Icons.Rounded.Save
    SettingsSubSectionId.PERMISSIONS_LAUNCHER -> Icons.Rounded.CheckCircle
    SettingsSubSectionId.UPDATES_ABOUT -> Icons.Rounded.SystemUpdate
}

private fun describeUpdateRow(state: UpdateFlowState): Triple<String, String, Boolean> = when (state) {
    UpdateFlowState.Idle -> Triple("Check Now", "Contacts GitHub Releases to check whether a newer signed Console Front-End APK is available.", true)
    UpdateFlowState.Checking -> Triple("Checking...", "Contacting GitHub Releases for the latest signed build...", true)
    is UpdateFlowState.UpToDate -> Triple("Up to Date", "You are already running the latest release (v${state.checkedVersionName}).", true)
    is UpdateFlowState.UpdateAvailable -> Triple(
        "Download",
        "New signed release v${state.info.versionName} is ready. Select to download and verify.",
        false
    )
    is UpdateFlowState.Downloading -> {
        val pct = (state.progressFraction * 100f).toInt()
        Triple("$pct%", "Downloading v${state.versionName} directly from GitHub Releases...", true)
    }
    is UpdateFlowState.Verifying -> Triple("Verifying", "Checking SHA-256 signature integrity for v${state.versionName}...", true)
    is UpdateFlowState.NeedsInstallPermission -> Triple(
        "Grant Install",
        "Enable 'Install unknown apps' for Console Front-End to complete updating to v${state.versionName}.",
        false
    )
    is UpdateFlowState.ReadyToInstall -> Triple(
        "Install Now",
        "Verified APK for v${state.versionName} is ready. Select to launch the Android installer.",
        true
    )
    is UpdateFlowState.Error -> Triple("Retry", state.message, false)
}

@Composable
private fun EmulatorProfilesFullScreenPage(
    allRows: List<ConsoleEmulatorAssignment>,
    filteredRows: List<ConsoleEmulatorAssignment>,
    customEmulators: List<EmulatorProfile>,
    selectedTab: EmulatorFilterTab,
    focusedIndex: Int,
    onSelectTab: (EmulatorFilterTab) -> Unit,
    onCycleEmulator: (String, Boolean) -> Unit,
    onOpenCustomBuilder: () -> Unit,
    onDeleteCustomEmulator: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val emuListState = rememberLazyListState()
    val installedCount = remember(allRows) { allRows.count { it.isInstalled } }
    val missingCount = (allRows.size - installedCount).coerceAtLeast(0)
    val readinessProgress = if (allRows.isNotEmpty()) installedCount.toFloat() / allRows.size.toFloat() else 0f
    val statusColor = if (installedCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
    val activeItemCount = if (selectedTab == EmulatorFilterTab.CUSTOM) customEmulators.size else filteredRows.size

    KeepListItemVisible(
        state = emuListState,
        focusedIndex = focusedIndex.coerceIn(0, (activeItemCount - 1).coerceAtLeast(0))
    )

    val pageBackground = if (isOled) {
        Color(0xFF000000)
    } else {
        theme.background.copy(alpha = 0.98f)
    }
    val boxShape = RoundedCornerShape(8.dp)
    val darkBoxFill = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.80f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("emulator_profiles_fullscreen_page"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 26sp Borderless Page Title + Always-Visible Top-Right "+ Custom Core" Button
        StylizedPageTitle(
            title = "Emulator Profiles",
            accentColor = accent,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ConsoleActionPillButton(
                        label = "+ Custom Core",
                        accentColor = accent,
                        primary = true,
                        onClick = onOpenCustomBuilder,
                        modifier = Modifier.testTag("emulator_add_custom_header_button")
                    )
                    ConsoleActionPillButton(
                        label = "Back",
                        accentColor = accent,
                        onClick = onDismiss,
                        modifier = Modifier.testTag("emulator_profiles_back_button")
                    )
                }
            }
        )

        // Filter Tabs Row (All / Installed / Missing / Custom) + LB/RB Hint
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmulatorFilterTab.entries.forEach { tab ->
                    val count = when (tab) {
                        EmulatorFilterTab.ALL -> allRows.size
                        EmulatorFilterTab.INSTALLED -> installedCount
                        EmulatorFilterTab.MISSING -> missingCount
                        EmulatorFilterTab.CUSTOM -> customEmulators.size
                    }
                    val active = tab == selectedTab
                    val pillShape = RoundedCornerShape(8.dp)
                    val activeTextColor = if (accent.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(pillShape)
                            .background(if (active) accent else darkBoxFill)
                            .border(
                                width = 1.dp,
                                color = if (active) accent else LauncherColors.TextPrimary.copy(alpha = 0.18f),
                                shape = pillShape
                            )
                            .consoleClickable { onSelectTab(tab) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("emulator_filter_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${tab.label} ($count)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = if (active) activeTextColor else LauncherColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = "LB / RB",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = CollectorHudMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = LauncherColors.TextMuted
            )
        }

        // Relocated Emulator Readiness Summary & Segmented Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EMULATOR READINESS • $installedCount / ${allRows.size} SYSTEMS READY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = LauncherColors.TextSecondary
                )
                Text(
                    text = "${(readinessProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = CollectorHudMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = statusColor
                )
            }
            ConsoleSegmentedBar(
                progress = readinessProgress,
                accentColor = statusColor,
                segments = 28,
                height = 6.dp,
                modifier = Modifier.fillMaxWidth()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.55f),
                                LauncherColors.TextPrimary.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Main List Area
        if (selectedTab == EmulatorFilterTab.CUSTOM) {
            if (customEmulators.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = accent.copy(alpha = 0.85f),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No Custom Emulators Yet",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LauncherColors.TextPrimary
                        )
                        Text(
                            text = "Link any standalone Android emulator or fork to launch ROMs for your systems.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LauncherColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        ConsoleActionPillButton(
                            label = "+ Add Custom Emulator",
                            accentColor = accent,
                            primary = true,
                            onClick = onOpenCustomBuilder,
                            modifier = Modifier.testTag("emulator_empty_custom_cta")
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = emuListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(customEmulators, key = { _, custom -> "cust_${custom.id}" }) { idx, custom ->
                        val focused = idx == focusedIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 42.dp)
                                .background(if (focused) accent.copy(alpha = 0.10f) else Color.Transparent)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val consoleAccent = ConsolePlatformPalette.forConsoleId(custom.consoleId).primaryAccent
                            ConsoleHardwareEmblem(
                                consoleId = custom.consoleId,
                                primaryAccent = consoleAccent,
                                modifier = Modifier.size(28.dp)
                            )
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = custom.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = LauncherColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "• ${custom.consoleId.uppercase()} • ${custom.packageName}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = CollectorHudMonoFontFamily,
                                        fontSize = 11.sp
                                    ),
                                    color = LauncherColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(SETTINGS_CONTROL_BOX_WIDTH)
                                    .height(30.dp)
                                    .clip(boxShape)
                                    .background(LauncherColors.StatusRed.copy(alpha = 0.14f))
                                    .border(
                                        width = if (focused) 1.5.dp else 1.dp,
                                        color = LauncherColors.StatusRed.copy(alpha = 0.72f),
                                        shape = boxShape
                                    )
                                    .consoleClickable { onDeleteCustomEmulator(custom.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = LauncherColors.StatusRed
                                )
                            }
                        }
                    }
                }
            }
        } else if (filteredRows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (selectedTab) {
                        EmulatorFilterTab.INSTALLED -> "No installed Android emulators detected yet."
                        EmulatorFilterTab.MISSING -> "Every console system has an installed emulator ready!"
                        else -> "No console profiles found."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LauncherColors.TextSecondary
                )
            }
        } else {
            LazyColumn(
                state = emuListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(filteredRows, key = { _, assignment -> assignment.consoleId }) { idx, assignment ->
                    val focused = idx == focusedIndex
                    val statusTint = if (assignment.isInstalled) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                    val borderColor = if (focused) accent else LauncherColors.TextPrimary.copy(alpha = 0.22f)
                    val borderWidth = if (focused) 1.5.dp else 1.dp
                    val arrowColor = if (focused) accent else LauncherColors.TextMuted.copy(alpha = 0.65f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .background(if (focused) accent.copy(alpha = 0.10f) else Color.Transparent)
                            .consoleClickable { onCycleEmulator(assignment.consoleId, true) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("emulator_profile_row_${assignment.consoleId}"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val consoleAccent = ConsolePlatformPalette.forConsoleId(assignment.consoleId).primaryAccent
                        ConsoleHardwareEmblem(
                            consoleId = assignment.consoleId,
                            primaryAccent = consoleAccent,
                            modifier = Modifier.size(28.dp)
                        )

                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = assignment.consoleName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = LauncherColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusTint)
                            )
                            Text(
                                text = if (assignment.isInstalled) "Installed" else "Not Installed",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = statusTint,
                                maxLines = 1
                            )
                        }

                        // Aligned 152dp Emulator Picker Box
                        Row(
                            modifier = Modifier
                                .width(SETTINGS_CONTROL_BOX_WIDTH)
                                .height(30.dp)
                                .clip(boxShape)
                                .background(darkBoxFill)
                                .border(borderWidth, borderColor, boxShape),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(26.dp)
                                    .consoleClickable { onCycleEmulator(assignment.consoleId, false) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "◄",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = arrowColor
                                )
                            }
                            Text(
                                text = assignment.selectedEmulatorName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = CollectorDisplayFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (assignment.isInstalled) LauncherColors.TextPrimary else LauncherColors.AccentAmber,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(26.dp)
                                    .consoleClickable { onCycleEmulator(assignment.consoleId, true) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "►",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = arrowColor
                                )
                            }
                        }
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
