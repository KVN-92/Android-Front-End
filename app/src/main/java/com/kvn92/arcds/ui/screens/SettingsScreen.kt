package com.kvn92.arcds.ui.screens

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
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.system.EmulatorOptimizationMode
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.StorageUriUtils
import com.kvn92.arcds.data.model.CarouselControlId
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.CarouselProfileTarget
import com.kvn92.arcds.data.model.CarouselStarterPreset
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.DeveloperLogEntry
import com.kvn92.arcds.data.model.DeveloperLogSeverity
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.PerformanceHealthStatus
import com.kvn92.arcds.data.model.RomDownloadTarget
import com.kvn92.arcds.data.model.ScrapeQueueMode
import com.kvn92.arcds.data.model.SettingsPaneFocus
import com.kvn92.arcds.data.model.UiSoundPack
import com.kvn92.arcds.data.remote.impl.UpdateFlowState
import com.kvn92.arcds.ui.components.ArcDsWordmark
import com.kvn92.arcds.ui.components.CarouselCustomizerWindow
import com.kvn92.arcds.ui.components.ConsolePlateShapes
import com.kvn92.arcds.ui.components.ConsoleLazyColumnScrollbar
import com.kvn92.arcds.ui.components.ConsoleSegmentedBar
import com.kvn92.arcds.ui.components.ControllerGlyph
import com.kvn92.arcds.ui.components.ControllerLegendBar
import com.kvn92.arcds.ui.components.ControllerShortcutsGuideDialog
import com.kvn92.arcds.ui.components.ArtworkCreditsDialog
import com.kvn92.arcds.ui.components.DeveloperLogsDialog
import com.kvn92.arcds.ui.components.FocusFrame
import com.kvn92.arcds.ui.components.KeepListItemVisible
import com.kvn92.arcds.ui.components.LibraryCustomizationHubWindow
import com.kvn92.arcds.ui.components.ScraperQueueModal
import com.kvn92.arcds.ui.components.SlidingCenterRailRowLayout
import com.kvn92.arcds.ui.components.StylizedPageTitle
import com.kvn92.arcds.ui.components.UnifiedScreenStudioWindow
import com.kvn92.arcds.ui.components.XboxCurvedBladeShape
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.ui.components.drawRightCurvedHighlight
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LauncherMenuTypography
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kvn92.arcds.LocalDebugStyleInspectorController
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.viewmodel.CarouselStudioRow
import com.kvn92.arcds.viewmodel.ConsoleEmulatorAssignment
import com.kvn92.arcds.viewmodel.EmulatorFilterTab
import com.kvn92.arcds.viewmodel.EmulatorOptionUi
import com.kvn92.arcds.viewmodel.ScreenStudioRow
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsRow
import com.kvn92.arcds.viewmodel.SettingsSubSection
import com.kvn92.arcds.viewmodel.SettingsSubSectionId
import com.kvn92.arcds.viewmodel.SettingsUiState
import com.kvn92.arcds.viewmodel.StudioTab
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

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

@androidx.compose.runtime.Immutable
data class CarouselCustomizerActions(
    val onSelectProfile: (CarouselProfileTarget) -> Unit = {},
    val onCopyToOtherProfile: () -> Unit = {},
    val onApplyPreset: (CarouselStarterPreset) -> Unit = {},
    val onUpdateConfig: ((CarouselCustomizationConfig) -> CarouselCustomizationConfig, Boolean) -> Unit = { _, _ -> },
    val onFocusRow: (CarouselStudioRow) -> Unit = {},
    val onResetSingleControl: (CarouselControlId) -> Unit = {},
    val onResetActiveProfile: () -> Unit = {},
    val onToggleCompareSaved: () -> Unit = {},
    val onPreviewFocusChanged: (Int, Int) -> Unit = { _, _ -> },
    val onSpinFeedback: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onRequestClose: () -> Unit = {},
    val onDismissDiscardDialog: () -> Unit = {},
    val onDiscardAndClose: () -> Unit = {}
)

@androidx.compose.runtime.Immutable
data class LibraryCustomizationActions(
    // Hub callbacks
    val onCloseHub: () -> Unit = {},
    val onFocusHubRow: (Int) -> Unit = {},
    val onToggleHubProfile: (Boolean) -> Unit = {},
    val onOpenScreenStudio: (LibraryScreenScope) -> Unit = {},
    val onCycleHubBundle: (Int) -> Unit = {},
    val onApplyHubBundle: () -> Unit = {},
    val onToggleHubDemoDeck: () -> Unit = {},
    val onStepHubPreview: (Int) -> Unit = {},
    val onExportLayoutLog: () -> Unit = {},
    val onRequestResetAll: () -> Unit = {},
    val onConfirmResetAll: () -> Unit = {},
    val onDismissResetAll: () -> Unit = {},
    // Unified 7-tab Studio callbacks
    val onSelectStudioTab: (StudioTab) -> Unit = {},
    val onFocusStudioRow: (Int) -> Unit = {},
    val onAdjustStudioRow: (ScreenStudioRow, Int) -> Unit = { _, _ -> },
    val onResetStudioRow: (ScreenStudioRow) -> Unit = {},
    val onResetStudioDefaults: () -> Unit = {},
    val onLoadStudioSlot: (Int) -> Unit = {},
    val onSaveStudioSlot: (Int) -> Unit = {},
    val onClearStudioSlot: (Int) -> Unit = {},
    val onCopyStudioToOtherProfile: () -> Unit = {},
    val onCopyStudioFromOtherScreen: () -> Unit = {},
    val onClearStudioConsoleOverride: () -> Unit = {},
    val onOpenStudioShareCode: () -> Unit = {},
    val onDismissStudioShareCode: () -> Unit = {},
    val onImportStudioShareCode: (String) -> Boolean = { false },
    val onToggleStudioDemoDeck: () -> Unit = {},
    val onToggleStudioModifiedOnly: () -> Unit = {},
    val onToggleStudioCompareSaved: () -> Unit = {},
    val onToggleStudioAutoSpin: (Int) -> Unit = {},
    val onSetStudioPreviewIndex: (Int) -> Unit = {},
    val onSaveStudio: (Boolean) -> Unit = {},
    val onRequestCloseStudio: () -> Unit = {},
    val onDismissStudioDiscardConfirm: () -> Unit = {},
    val onDiscardAndCloseStudio: () -> Unit = {}
)

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onActivateRow: (SettingsRow) -> Unit,
    onResetCustomFolder: (SettingsRow) -> Unit = {},
    onConfirmFolderReset: () -> Unit = {},
    onDismissFolderReset: () -> Unit = {},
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
    onSaveSteamGridKey: (String) -> Unit,
    onDismissSteamGridKeyDialog: () -> Unit,
    onSaveRommConfig: (String, String, String, String, com.kvn92.arcds.data.model.RommAuthMode) -> Unit,
    onDismissRommDialog: () -> Unit,
    onSaveRaConfig: (String, String) -> Unit,
    onDismissRaDialog: () -> Unit,
    onStartScrapeQueue: (ScrapeQueueMode) -> Unit = {},
    onCancelScrapeQueue: () -> Unit = {},
    onDismissScrapeQueueModal: () -> Unit = {},
    onDismissCreditsModal: () -> Unit = {},
    onDismissControllerShortcutsGuide: () -> Unit = {},
    onCopyDeveloperLogEntry: (DeveloperLogEntry) -> Unit = {},
    onCopyAllDeveloperLogs: () -> Unit = {},
    onCopyPerformanceReport: () -> Unit = {},
    onExportDeveloperLogs: () -> Unit = {},
    onExportFullDiagnosticBundle: () -> Unit = {},
    onForceGcAndLeakCheck: () -> Unit = {},
    onClearDeveloperLogs: () -> Unit = {},
    onDismissDeveloperLogsModal: () -> Unit = {},
    modifier: Modifier = Modifier,
    onSelectCategory: (SettingsCategory, Boolean) -> Unit = { _, _ -> },
    onStepRow: (SettingsRow, Boolean) -> Unit = { _, _ -> },
    onSelectEmulatorFilterTab: (EmulatorFilterTab) -> Unit = {},
    onCycleEmulatorDirection: (String, Boolean) -> Unit = { consoleId, _ -> onCycleEmulator(consoleId) },
    onFocusEmulatorConsole: (Int, Boolean) -> Unit = { _, _ -> },
    onSelectEmulatorProfile: (String, String) -> Unit = { _, _ -> },
    onOptimizeEmulatorMode: (EmulatorOptimizationMode) -> Unit = {},
    onRefreshObtainiumPack: () -> Unit = {},
    onGetEmulatorOption: (EmulatorOptionUi) -> Unit = {},
    onGetRetroArch: () -> Unit = {},
    onRemoveCustomEmulator: (consoleId: String, profileId: String) -> Unit = { _, _ -> },
    onOpenAppPickerForConsole: (String) -> Unit = {},
    onDismissAppPicker: () -> Unit = {},
    onAssignInstalledAppAsEmulator: (consoleId: String, app: InstalledAppInfo) -> Unit = { _, _ -> },
    subPageCommands: SharedFlow<ControllerCommand> = remember { MutableSharedFlow() },
    onSubPageHapticTick: () -> Unit = {},
    onSubPageHapticConfirm: () -> Unit = {},
    onSubPageHapticBoundary: () -> Unit = {},
    showFloatingPrompts: Boolean = true,
    screenRoutingActions: ScreenRoutingActions = ScreenRoutingActions(),
    emulatorProfilesActions: EmulatorProfilesActions = EmulatorProfilesActions(),
    shizukuGuideActions: ShizukuGuideActions = ShizukuGuideActions(),
    carouselCustomizerActions: CarouselCustomizerActions = CarouselCustomizerActions(),
    libraryCustomizationActions: LibraryCustomizationActions = LibraryCustomizationActions(),
    previewLibraryDeckItems: List<LibraryDeckItem> = emptyList(),
    previewLibraryGames: List<GameItem> = emptyList(),
    isSingleScreenMode: Boolean = !uiState.hasDualScreen
) {
    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val isRailExpanded = uiState.paneFocus == SettingsPaneFocus.RAIL
    val hasRemovableSdCard = uiState.storageState.hasRemovableSdCard
    val hasDualScreen = uiState.hasDualScreen
    val paneItems = remember(uiState.selectedCategory, hasRemovableSdCard, hasDualScreen) {
        val visibleSections = uiState.selectedCategory.visibleSections(
            hasRemovableSdCard = hasRemovableSdCard,
            hasDualScreen = hasDualScreen
        )
        val showHeaders = visibleSections.size > 1
        buildList {
            visibleSections.forEachIndexed { sectionIndex, section ->
                if (showHeaders) {
                    add(SettingsPaneItem.SectionHeader(section = section, isFirst = sectionIndex == 0))
                }
                section.rows.forEach { row ->
                    add(SettingsPaneItem.OptionRow(row = row))
                }
            }
        }
    }
    val focusedItemIdx = paneItems.indexOfFirst { item ->
        item is SettingsPaneItem.OptionRow && item.row == uiState.focusedRow
    }.coerceAtLeast(0)
    val hasSectionHeader = paneItems.firstOrNull() is SettingsPaneItem.SectionHeader
    val scrollTargetIdx = if (hasSectionHeader && focusedItemIdx == 1) 0 else focusedItemIdx
    val contentListState = rememberLazyListState()
    KeepListItemVisible(
        state = contentListState,
        focusedIndex = scrollTargetIdx
    )

    val missingPermsCount = (uiState.permissionsReadiness.totalCount - uiState.permissionsReadiness.grantedCount)
        .coerceAtLeast(0)
    val installedEmulatorsCount = uiState.consoleEmulatorRows.count { it.isInstalled }
    val totalEmulatorsCount = uiState.consoleEmulatorRows.size
    val hasOnlineServiceConnected = uiState.preferences.rommBaseUrl.isNotBlank() ||
        uiState.preferences.raUsername.isNotBlank() ||
        uiState.preferences.steamGridDbApiKey.isNotBlank()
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

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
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
                val railCurveShape = remember { XboxCurvedBladeShape(rightCurveDepthDp = 14.dp) }
                val railEdgeFocus by animateFloatAsState(
                    targetValue = if (isRailExpanded) 1f else 0f,
                    animationSpec = tween(durationMillis = animDurationMs, easing = FastOutSlowInEasing),
                    label = "settingsRailEdgeFocus"
                )
                val railSurfaceBrush = remember(theme.glassSurfaceStrong, isOled) {
                    if (isOled) {
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF000000).copy(alpha = 0.72f),
                                Color(0xFF06090F).copy(alpha = 0.56f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(
                                theme.glassSurfaceStrong.copy(alpha = 0.62f),
                                theme.glassSurfaceStrong.copy(alpha = 0.34f)
                            )
                        )
                    }
                }

                val crashCount = uiState.developerLogs.count { it.severity == DeveloperLogSeverity.CRASH }
                val highPerfAlert = uiState.performanceSnapshot.latest?.health == PerformanceHealthStatus.HIGH

                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Categories Rail: 7 compact non-scrolling items centered vertically inside the curved blade border
                    Box(
                        modifier = Modifier
                            .width(railWidth)
                            .fillMaxHeight()
                            .clip(railCurveShape)
                            .background(railSurfaceBrush)
                            .drawWithContent {
                                drawContent()
                                drawRightCurvedHighlight(
                                    curveDepthPx = 14.dp.toPx(),
                                    color = accent.copy(alpha = 0.42f + 0.46f * railEdgeFocus),
                                    strokeWidthPx = (1.1.dp + 0.75.dp * railEdgeFocus).toPx()
                                )
                            }
                            .testTag("settings_rail_divider")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    top = 4.dp,
                                    bottom = if (showFloatingPrompts) 36.dp else 12.dp
                                )
                                .testTag("settings_category_rail"),
                            verticalArrangement = Arrangement.spacedBy(
                                space = 2.dp,
                                alignment = Alignment.CenterVertically
                            )
                        ) {
                            SettingsCategory.entries.forEach { category ->
                                val interactionSource = remember { MutableInteractionSource() }
                                val isHovered by interactionSource.collectIsHoveredAsState()
                                val selected = category == uiState.selectedCategory
                                val highlighted = selected || isHovered
                                val statusChip: Pair<String, Color>? = when (category) {
                                    SettingsCategory.EMULATORS -> "$installedEmulatorsCount/$totalEmulatorsCount" to
                                        if (installedEmulatorsCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                                    SettingsCategory.SYSTEM -> when {
                                        uiState.hasAppUpdateAvailable -> "UPD" to LauncherColors.StatusGreen
                                        !uiState.permissionsReadiness.allEssentialGranted && missingPermsCount > 0 ->
                                            "${missingPermsCount}!" to LauncherColors.AccentAmber
                                        else -> null
                                    }
                                    SettingsCategory.DEVELOPER -> when {
                                        crashCount > 0 -> "${crashCount}!" to LauncherColors.StatusRed
                                        highPerfAlert -> "HI" to LauncherColors.StatusRed
                                        uiState.developerLogs.isNotEmpty() -> "${uiState.developerLogs.size}" to LauncherColors.AccentAmber
                                        else -> null
                                    }
                                    else -> null
                                }
                                val showConnectedDot = category == SettingsCategory.SERVICES && hasOnlineServiceConnected

                                val popAnimMs = if (reduceMotion) 0 else 200
                                val expandedPopProgress by animateFloatAsState(
                                    targetValue = if ((selected || isHovered) && isRailExpanded) 1f else 0f,
                                    animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                    label = "settingsCategoryPop_${category.name}"
                                )
                                val highlightAlpha by animateFloatAsState(
                                    targetValue = when {
                                        (selected && isRailExpanded) || isHovered -> 1f
                                        selected -> 0.72f
                                        else -> 0f
                                    },
                                    animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                    label = "settingsCategoryHighlight_${category.name}"
                                )
                                val targetIconSize = when {
                                    isRailExpanded -> LauncherMenuTypography.iconSizeDp(expandedPopProgress).dp
                                    highlighted -> 24.dp
                                    else -> 20.dp
                                }
                                val iconSize by animateDpAsState(
                                    targetValue = targetIconSize,
                                    animationSpec = tween(durationMillis = popAnimMs, easing = FastOutSlowInEasing),
                                    label = "settingsCategoryIconSize_${category.name}"
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .fillMaxWidth()
                                        .heightIn(min = 30.dp, max = 38.dp)
                                        .background(
                                            if (highlightAlpha > 0.01f) {
                                                Brush.horizontalGradient(
                                                    colorStops = arrayOf(
                                                        0.0f to accent.copy(alpha = 0.30f * highlightAlpha),
                                                        0.55f to accent.copy(alpha = 0.10f * highlightAlpha),
                                                        1.0f to Color.Transparent
                                                    )
                                                )
                                            } else {
                                                Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                            }
                                        )
                                        .hoverable(interactionSource)
                                        .consoleClickable(
                                            onClick = {
                                                // Tapping any category icon (collapsed or expanded) switches immediately in 1 tap.
                                                onSelectCategory(category, true)
                                            }
                                        )
                                        .testTag("settings_category_${category.name.lowercase()}"),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (highlightAlpha > 0.02f) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .width(3.dp)
                                                .height(20.dp)
                                                .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                                                .background(accent.copy(alpha = 0.95f * highlightAlpha))
                                        )
                                    }

                                    if (expandedContentAlpha > 0.02f) {
                                        SlidingCenterRailRowLayout(
                                            centerProgress = expandedPopProgress,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer { alpha = expandedContentAlpha }
                                                .padding(start = 14.dp, end = 18.dp, top = 4.dp, bottom = 4.dp),
                                            trailingGap = 6.dp,
                                            mainContent = {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = settingsCategoryIcon(category),
                                                        contentDescription = category.label,
                                                        tint = if (highlighted) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.68f),
                                                        modifier = Modifier.size(iconSize)
                                                    )
                                                    Text(
                                                        text = category.label,
                                                        style = LauncherMenuTypography.labelStyle(focusProgress = expandedPopProgress, highlighted = highlighted),
                                                        color = if (highlighted) Color.White else LauncherColors.TextSecondary.copy(alpha = 0.70f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                }
                                            },
                                            trailingContent = {
                                                if (statusChip != null) {
                                                    Text(
                                                        text = statusChip.first,
                                                        style = LauncherMenuTypography.badgeStyle,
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
                                        )
                                    }

                                    val collapsedIconAlpha = 1f - expandedContentAlpha
                                    if (collapsedIconAlpha > 0.02f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer { alpha = collapsedIconAlpha }
                                                .padding(end = 5.dp, top = 4.dp, bottom = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = settingsCategoryIcon(category),
                                                contentDescription = category.label,
                                                tint = if (highlighted) accent else LauncherColors.TextSecondary.copy(alpha = 0.56f),
                                                modifier = Modifier.size(iconSize)
                                            )
                                            if (category == SettingsCategory.SYSTEM && uiState.hasAppUpdateAvailable) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(end = 10.dp)
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(LauncherColors.StatusGreen)
                                                )
                                            } else if (category == SettingsCategory.SERVICES && hasOnlineServiceConnected) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(end = 10.dp)
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(LauncherColors.StatusGreen)
                                                )
                                            } else if (category == SettingsCategory.DEVELOPER && (crashCount > 0 || highPerfAlert)) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(end = 10.dp)
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(LauncherColors.StatusRed)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right Content Pane (sits cleanly beside the curved rail border, slim expandable rows + 152dp aligned control boxes)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer { alpha = rightPaneAlpha }
                    ) {
                        LazyColumn(
                            state = contentListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("settings_content_pane"),
                            contentPadding = PaddingValues(
                                top = 2.dp,
                                bottom = if (showFloatingPrompts) 52.dp else 28.dp
                            ),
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
                            if (uiState.selectedCategory == SettingsCategory.EMULATORS) {
                                item(key = "emulators_live_summary_card") {
                                    EmulatorsCategorySummaryCard(
                                        installedCount = installedEmulatorsCount,
                                        totalCount = totalEmulatorsCount,
                                        retroArchLabel = uiState.detectedRetroArchBuild?.label,
                                        accent = accent,
                                        onOpenManager = { onActivateRow(SettingsRow.EMULATOR_PROFILES) }
                                    )
                                }
                            }
                            if (uiState.selectedCategory == SettingsCategory.SYSTEM) {
                                item(key = "arcds_system_brand_card") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(accent.copy(alpha = 0.08f))
                                            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                            .testTag("settings_system_arcds_brand_card"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ArcDsWordmark(
                                            showTagline = true,
                                            emblemSize = 34.dp,
                                            titleSize = 20.sp
                                        )
                                        Text(
                                            text = "v${uiState.versionName} (${uiState.versionCode})",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = CollectorHudMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = accent
                                        )
                                    }
                                }
                            }
                            if (uiState.selectedCategory == SettingsCategory.DEVELOPER) {
                                item(key = "developer_live_debug_style_inspector_card") {
                                    val debugController = LocalDebugStyleInspectorController.current
                                    if (debugController != null) {
                                        val dbg by debugController.uiState.collectAsStateWithLifecycle()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (dbg.isDevModeEnabled) accent.copy(alpha = 0.10f)
                                                    else Color.White.copy(alpha = 0.04f)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (dbg.isDevModeEnabled) accent.copy(alpha = 0.55f)
                                                    else Color.White.copy(alpha = 0.12f),
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "Live Debug Style Inspector (Select + Start)",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = LauncherColors.TextPrimary
                                                )
                                                Text(
                                                    text = if (dbg.isDevModeEnabled) {
                                                        "Enabled • Press Select + Start together on any screen (${dbg.totalStyleChangesCount} tweaks, ${dbg.journalEntries.size} notes)"
                                                    } else {
                                                        "Disabled • Select & Start behave with 0ms delay and debug overrides are paused"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = LauncherColors.TextSecondary
                                                )
                                            }
                                            if (dbg.isDevModeEnabled) {
                                                com.kvn92.arcds.ui.components.DebugChipButton(
                                                    label = if (dbg.isOpen) "Close" else "Open",
                                                    selected = dbg.isOpen,
                                                    accentColor = accent,
                                                    onClick = { debugController.toggleOpen() },
                                                    testTag = "settings_dev_open_debug_inspector"
                                                )
                                            }
                                            com.kvn92.arcds.ui.components.DebugChipButton(
                                                label = if (dbg.isDevModeEnabled) "On" else "Off",
                                                selected = dbg.isDevModeEnabled,
                                                accentColor = if (dbg.isDevModeEnabled) LauncherColors.StatusGreen else LauncherColors.TextMuted,
                                                onClick = { debugController.setDevModeEnabled(!dbg.isDevModeEnabled) },
                                                testTag = "settings_dev_toggle_debug_inspector"
                                            )
                                        }
                                    }
                                }
                                item(key = "developer_live_summary_card") {
                                    DeveloperCategorySummaryCard(
                                        uiState = uiState,
                                        accent = accent,
                                        onOpenDiagnostics = { onActivateRow(SettingsRow.DEVELOPER_VIEW_LOGS) }
                                    )
                                }
                            }
                        }

                        ConsoleLazyColumnScrollbar(
                            state = contentListState,
                            accentColor = accent,
                            bottomPadding = if (showFloatingPrompts) 44.dp else 12.dp,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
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
                rows = uiState.consoleEmulatorRows,
                focusedConsoleIndex = uiState.emulatorDialogFocusedIndex,
                paneFocus = uiState.emulatorPaneFocus,
                focusedCoreIndex = uiState.emulatorCoreFocusedIndex,
                optimizationMode = uiState.preferences.emulatorOptimizationMode,
                detectedRetroArchBuild = uiState.detectedRetroArchBuild,
                isObtainiumInstalled = uiState.isObtainiumInstalled,
                isRefreshingPack = uiState.isRefreshingObtainiumPack,
                packStatusLabel = uiState.obtainiumPackStatusLabel,
                onOptimizeMode = onOptimizeEmulatorMode,
                onRefreshPack = onRefreshObtainiumPack,
                onFocusConsole = onFocusEmulatorConsole,
                onSelectEmulatorProfile = onSelectEmulatorProfile,
                onGetEmulator = onGetEmulatorOption,
                onGetRetroArch = onGetRetroArch,
                onRemoveCustomEmulator = onRemoveCustomEmulator,
                onOpenChooseOtherApp = onOpenAppPickerForConsole,
                onDismiss = onDismissEmulatorDialog,
                onCycleEmulatorScreen = screenRoutingActions.onCycleEmulatorPreferredScreen,
                expandedBrand = uiState.emulatorExpandedBrand,
                railFocusedIndex = uiState.emulatorRailFocusedIndex,
                cardSubActionIndex = uiState.emulatorCardSubActionIndex,
                headerFocusedIndex = uiState.emulatorHeaderFocusedIndex,
                headerReturnPane = uiState.emulatorHeaderReturnPane,
                hasDualScreen = hasDualScreen,
                actions = emulatorProfilesActions
            )
        }

        val pickerConsoleId = uiState.appPickerConsoleId
        AnimatedVisibility(
            visible = pickerConsoleId != null,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            val activeCid = pickerConsoleId ?: uiState.consoleEmulatorRows
                .getOrNull(uiState.emulatorDialogFocusedIndex)?.consoleId
                ?: "snes"
            val consoleTitle = uiState.consoleEmulatorRows
                .firstOrNull { it.consoleId == activeCid }?.consoleName ?: activeCid.uppercase()
            ChooseEmulatorAppFullScreenPage(
                consoleName = consoleTitle,
                installedApps = uiState.installedAppsForPicker,
                subPageCommands = subPageCommands,
                onPickApp = { app -> onAssignInstalledAppAsEmulator(activeCid, app) },
                onDismiss = onDismissAppPicker,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showSteamGridKeyDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            SteamGridDbFullScreenPage(
                initialKey = uiState.preferences.steamGridDbApiKey,
                subPageCommands = subPageCommands,
                onSave = onSaveSteamGridKey,
                onDismiss = onDismissSteamGridKeyDialog,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showRommDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            RommConfigFullScreenPage(
                initialUrl = uiState.preferences.rommBaseUrl,
                initialUsername = uiState.preferences.rommUsername,
                initialPassword = uiState.preferences.rommPassword,
                initialToken = uiState.preferences.rommApiToken,
                initialAuthMode = uiState.preferences.rommAuthMode,
                subPageCommands = subPageCommands,
                onSave = onSaveRommConfig,
                onDismiss = onDismissRommDialog,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showRaDialog,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            RetroAchievementsConfigFullScreenPage(
                initialUsername = uiState.preferences.raUsername,
                initialApiKey = uiState.preferences.raApiKey,
                subPageCommands = subPageCommands,
                onSave = onSaveRaConfig,
                onDismiss = onDismissRaDialog,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showScraperQueueModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ScraperQueueModal(
                queueState = uiState.scrapeQueueState,
                cacheLabel = uiState.artworkCacheLabel,
                onStartQueue = onStartScrapeQueue,
                onCancelQueue = onCancelScrapeQueue,
                onDismiss = onDismissScrapeQueueModal,
                subPageCommands = subPageCommands,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showCreditsModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ArtworkCreditsDialog(
                onDismiss = onDismissCreditsModal,
                subPageCommands = subPageCommands,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm
            )
        }

        AnimatedVisibility(
            visible = uiState.showControllerShortcutsGuide,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ControllerShortcutsGuideDialog(
                shortcutL3 = uiState.preferences.shortcutL3Action,
                shortcutR3 = uiState.preferences.shortcutR3Action,
                subPageCommands = subPageCommands,
                onHapticTick = onSubPageHapticTick,
                onDismiss = onDismissControllerShortcutsGuide
            )
        }

        AnimatedVisibility(
            visible = uiState.showDeveloperLogsModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            DeveloperLogsDialog(
                entries = uiState.developerLogs,
                performanceSnapshot = uiState.performanceSnapshot,
                logFolderDisplay = uiState.developerLogFolderDisplay,
                statusMessage = uiState.developerLogStatus,
                onCopyEntry = onCopyDeveloperLogEntry,
                onCopyAll = onCopyAllDeveloperLogs,
                onCopyPerformanceReport = onCopyPerformanceReport,
                onExportLogs = onExportDeveloperLogs,
                onExportFullDiagnosticBundle = onExportFullDiagnosticBundle,
                onForceGcAndLeakCheck = onForceGcAndLeakCheck,
                onClearLogs = onClearDeveloperLogs,
                onDismiss = onDismissDeveloperLogsModal,
                subPageCommands = subPageCommands,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showScreenRoutingModal,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ScreenLaunchRoutingFullScreenPage(
                installedApps = uiState.installedAppsForPicker,
                emulatorProfiles = uiState.allEmulatorProfilesForRouting,
                consoleRows = uiState.consoleEmulatorRows,
                defaultAppLaunchScreen = uiState.preferences.defaultAppLaunchScreen,
                defaultEmulatorLaunchScreen = uiState.preferences.defaultEmulatorLaunchScreen,
                buttonGlyphStyle = uiState.preferences.buttonGlyphStyle,
                swapFaceButtons = uiState.preferences.swapFaceButtons,
                subPageCommands = subPageCommands,
                actions = screenRoutingActions,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.showShizukuGuide,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            ShizukuGuideFullScreenPage(
                status = uiState.shizukuStatus,
                preferences = uiState.preferences,
                activeChapter = uiState.shizukuGuideChapter,
                excludedEmulators = uiState.shizukuExcludedEmulators,
                testResultMessage = uiState.shizukuTestResultMessage,
                isTestingConnection = uiState.isTestingShizuku,
                buttonGlyphStyle = uiState.preferences.buttonGlyphStyle,
                swapFaceButtons = uiState.preferences.swapFaceButtons,
                hasDualScreen = hasDualScreen,
                subPageCommands = subPageCommands,
                actions = shizukuGuideActions,
                onHapticTick = onSubPageHapticTick,
                onHapticConfirm = onSubPageHapticConfirm,
                onHapticBoundary = onSubPageHapticBoundary
            )
        }

        AnimatedVisibility(
            visible = uiState.carouselCustomizer.isOpen,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(170)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(140))
        ) {
            CarouselCustomizerWindow(
                state = uiState.carouselCustomizer,
                isSingleScreenMode = isSingleScreenMode,
                libraryDeckItems = previewLibraryDeckItems,
                animatedBackground = uiState.preferences.animatedBackground,
                onSelectProfile = carouselCustomizerActions.onSelectProfile,
                onCopyToOtherProfile = carouselCustomizerActions.onCopyToOtherProfile,
                onApplyPreset = carouselCustomizerActions.onApplyPreset,
                onUpdateConfig = carouselCustomizerActions.onUpdateConfig,
                onFocusRow = carouselCustomizerActions.onFocusRow,
                onResetSingleControl = carouselCustomizerActions.onResetSingleControl,
                onResetActiveProfile = carouselCustomizerActions.onResetActiveProfile,
                onToggleCompareSaved = carouselCustomizerActions.onToggleCompareSaved,
                onPreviewFocusChanged = carouselCustomizerActions.onPreviewFocusChanged,
                onSpinFeedback = carouselCustomizerActions.onSpinFeedback,
                onSave = carouselCustomizerActions.onSave,
                onRequestClose = carouselCustomizerActions.onRequestClose,
                onDismissDiscardDialog = carouselCustomizerActions.onDismissDiscardDialog,
                onDiscardAndClose = carouselCustomizerActions.onDiscardAndClose
            )
        }

        AnimatedVisibility(
            visible = uiState.libraryCustomizationHub.isOpen && !uiState.unifiedScreenStudio.isOpen,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(170)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(140))
        ) {
            LibraryCustomizationHubWindow(
                hubState = uiState.libraryCustomizationHub,
                preferences = uiState.preferences,
                isDualScreenActive = !isSingleScreenMode,
                reduceMotion = reduceMotion,
                realConsoleDeck = previewLibraryDeckItems,
                realGames = previewLibraryGames,
                onClose = libraryCustomizationActions.onCloseHub,
                onFocusRow = libraryCustomizationActions.onFocusHubRow,
                onToggleProfile = libraryCustomizationActions.onToggleHubProfile,
                onOpenConsoleStudio = { libraryCustomizationActions.onOpenScreenStudio(LibraryScreenScope.CONSOLE_SCREEN) },
                onOpenGamesStudio = { libraryCustomizationActions.onOpenScreenStudio(LibraryScreenScope.GAMES_SCREEN) },
                onCycleBundle = libraryCustomizationActions.onCycleHubBundle,
                onApplyBundle = libraryCustomizationActions.onApplyHubBundle,
                onToggleDemoDeck = libraryCustomizationActions.onToggleHubDemoDeck,
                onStepPreview = libraryCustomizationActions.onStepHubPreview,
                onExportLayoutLog = libraryCustomizationActions.onExportLayoutLog,
                onRequestResetAll = libraryCustomizationActions.onRequestResetAll,
                onConfirmResetAll = libraryCustomizationActions.onConfirmResetAll,
                onDismissResetAll = libraryCustomizationActions.onDismissResetAll
            )
        }

        AnimatedVisibility(
            visible = uiState.unifiedScreenStudio.isOpen,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(170)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(140))
        ) {
            UnifiedScreenStudioWindow(
                studioState = uiState.unifiedScreenStudio,
                isDualScreenActive = !isSingleScreenMode,
                reduceMotion = reduceMotion,
                realConsoleDeck = previewLibraryDeckItems,
                realGames = previewLibraryGames,
                onSelectTab = libraryCustomizationActions.onSelectStudioTab,
                onFocusRow = libraryCustomizationActions.onFocusStudioRow,
                onAdjustRow = libraryCustomizationActions.onAdjustStudioRow,
                onResetRow = libraryCustomizationActions.onResetStudioRow,
                onResetDefaults = libraryCustomizationActions.onResetStudioDefaults,
                onLoadSlot = libraryCustomizationActions.onLoadStudioSlot,
                onSaveSlot = libraryCustomizationActions.onSaveStudioSlot,
                onClearSlot = libraryCustomizationActions.onClearStudioSlot,
                onCopyToOtherProfile = libraryCustomizationActions.onCopyStudioToOtherProfile,
                onCopyFromOtherScreen = libraryCustomizationActions.onCopyStudioFromOtherScreen,
                onClearConsoleOverride = libraryCustomizationActions.onClearStudioConsoleOverride,
                onOpenShareCode = libraryCustomizationActions.onOpenStudioShareCode,
                onDismissShareCode = libraryCustomizationActions.onDismissStudioShareCode,
                onImportShareCode = libraryCustomizationActions.onImportStudioShareCode,
                onExportLayoutLog = libraryCustomizationActions.onExportLayoutLog,
                onToggleDemoDeck = libraryCustomizationActions.onToggleStudioDemoDeck,
                onToggleModifiedOnly = libraryCustomizationActions.onToggleStudioModifiedOnly,
                onToggleCompareSaved = libraryCustomizationActions.onToggleStudioCompareSaved,
                onToggleAutoSpin = libraryCustomizationActions.onToggleStudioAutoSpin,
                onSetPreviewIndex = libraryCustomizationActions.onSetStudioPreviewIndex,
                onSave = libraryCustomizationActions.onSaveStudio,
                onRequestClose = libraryCustomizationActions.onRequestCloseStudio,
                onDismissDiscardConfirm = libraryCustomizationActions.onDismissStudioDiscardConfirm,
                onDiscardAndClose = libraryCustomizationActions.onDiscardAndCloseStudio
            )
        }

        val pendingResetRow = uiState.pendingFolderResetRow
        AnimatedVisibility(
            visible = pendingResetRow != null,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(120))
        ) {
            if (pendingResetRow != null) {
                ConfirmFolderResetDialog(
                    row = pendingResetRow,
                    uiState = uiState,
                    focusedIndex = uiState.pendingFolderResetFocusedIndex,
                    onConfirm = onConfirmFolderReset,
                    onDismiss = onDismissFolderReset
                )
            }
        }
    }
}

@Composable
private fun ConfirmFolderResetDialog(
    row: SettingsRow,
    uiState: SettingsUiState,
    focusedIndex: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val accent = LauncherColors.AccentAmber
    val safeFocus = focusedIndex.coerceIn(0, 1)

    val (title, body, confirmLabel) = when (row) {
        SettingsRow.ROM_FOLDER -> Triple(
            "Reset ROM Folder?",
            "Stop using the custom ROM folder and return to ${uiState.storageState.defaultRomsDisplayPath}. Your game files will not be deleted.",
            "Reset"
        )
        SettingsRow.SECONDARY_ROM_FOLDER -> Triple(
            "Disconnect SD Card Folder?",
            "Remove the linked SD card or extra ROM folder and re-scan your library. Play time, favorites, and notes are kept, and files will not be deleted.",
            "Disconnect"
        )
        SettingsRow.ARTWORK_FOLDER -> Triple(
            "Reset Game Art Folder?",
            "Stop using the custom artwork folder and return to ${uiState.storageState.defaultGameArtDisplayPath}. Existing images will not be deleted.",
            "Reset"
        )
        else -> Triple(
            "Reset Folder Override?",
            "Return this folder setting to its default location. Your files will not be deleted.",
            "Reset"
        )
    }

    BackHandler(enabled = true) { onDismiss() }

    com.kvn92.arcds.ui.components.ConsoleModalFrame(
        title = title,
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 490.dp,
        modifier = Modifier.testTag("settings_confirm_folder_reset_dialog"),
        headerThumbnail = {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.58f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp)
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                com.kvn92.arcds.ui.components.ConsoleModalActionButton(
                    glyphButton = "B",
                    label = "Cancel",
                    accentColor = LauncherColors.FocusCyan,
                    focused = safeFocus == 0,
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_confirm_folder_reset_cancel")
                )
                com.kvn92.arcds.ui.components.ConsoleModalActionButton(
                    glyphButton = "A",
                    label = confirmLabel,
                    accentColor = accent,
                    focused = safeFocus == 1,
                    onClick = onConfirm,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_confirm_folder_reset_confirm")
                )
            }
        }
    ) {
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = LauncherColors.TextSecondary
        )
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
        else -> false
    }

    val (valueText, detailText, okTint) = describeSettingsRow(row, uiState)
    val valueTint = if (okTint) LauncherColors.TextPrimary else LauncherColors.AccentAmber

    val switchChecked: Boolean? = when (row) {
        SettingsRow.REDUCE_MOTION -> uiState.preferences.reduceMotion
        SettingsRow.BATTERY_SAVER_MODE -> uiState.preferences.batterySaverMode
        SettingsRow.AMBIENT_BGM -> uiState.preferences.ambientBgmEnabled
        SettingsRow.SEAMLESS_EMULATOR_SWITCH -> uiState.preferences.seamlessAutoCloseEmulatorsOnSwitch
        else -> null
    }

    val isStepperRow = when (row) {
        SettingsRow.SCREEN_MODE,
        SettingsRow.REFRESH_RATE_LOCK,
        SettingsRow.APP_LAUNCH_SCREEN,
        SettingsRow.COMPANION_GAME_DIM,
        SettingsRow.INPUT_MODE,
        SettingsRow.BUTTON_GLYPH_STYLE,
        SettingsRow.SWAP_FACE_BUTTONS,
        SettingsRow.HAPTICS_INTENSITY,
        SettingsRow.SHORTCUT_L3,
        SettingsRow.SHORTCUT_R3,
        SettingsRow.THEME_PACK,
        SettingsRow.ANIMATED_BACKGROUND,
        SettingsRow.WALLPAPER_PERFORMANCE,
        SettingsRow.CONSOLE_LOGO_VARIANT,
        SettingsRow.FLOATING_PROMPTS,
        SettingsRow.UI_SOUND_PACK,
        SettingsRow.UI_SFX_VOLUME,
        SettingsRow.AMBIENT_BGM_VOLUME,
        SettingsRow.OPTIMIZATION_PROFILE -> true
        SettingsRow.ROM_DOWNLOAD_TARGET -> !uiState.preferences.secondaryRomFolderUri.isNullOrBlank()
        else -> false
    }

    val inlineProgress: Float? = when (row) {
        SettingsRow.UI_SFX_VOLUME -> uiState.preferences.uiSfxVolume.coerceIn(0f, 1f)
        SettingsRow.AMBIENT_BGM_VOLUME -> uiState.preferences.ambientBgmVolume.coerceIn(0f, 1f)
        SettingsRow.HAPTICS_INTENSITY -> if (uiState.preferences.hapticsEnabled) {
            uiState.preferences.hapticsIntensity.coerceIn(0f, 1f)
        } else {
            0f
        }
        else -> null
    }

    val useMonoValue = row in setOf(
        SettingsRow.EMULATOR_PROFILES,
        SettingsRow.CLEAR_ARTWORK_CACHE,
        SettingsRow.PERMISSIONS_CHECKLIST,
        SettingsRow.SHIZUKU_CONTROL,
        SettingsRow.CHECK_UPDATES
    )

    val rowBgAlpha = (if (isOled) 0.11f else 0.08f) * focusProgress
    val boxShape = ConsolePlateShapes.Control
    val darkBoxFill = if (isOled) Color(0xFF080A0F) else theme.backgroundElevated.copy(alpha = 0.78f)
    val boxBorderColor = if (focused) accent else LauncherColors.TextPrimary.copy(alpha = 0.22f)
    val boxBorderWidth = if (focused) 1.5.dp else 1.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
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
                        .testTag("settings_reset_custom_folder_${row.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(ConsolePlateShapes.Control)
                            .background(LauncherColors.AccentAmber.copy(alpha = 0.12f))
                            .border(
                                width = 1.dp,
                                color = LauncherColors.AccentAmber.copy(alpha = 0.55f),
                                shape = ConsolePlateShapes.Control
                            )
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ControllerGlyph(
                            button = "X",
                            actionLabel = "Reset",
                            tint = LauncherColors.AccentAmber
                        )
                    }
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
                    Box(
                        modifier = Modifier
                            .width(SETTINGS_CONTROL_BOX_WIDTH)
                            .height(30.dp)
                            .clip(boxShape)
                            .background(darkBoxFill)
                            .border(
                                width = boxBorderWidth,
                                color = boxBorderColor,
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
                                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (focused) valueTint else valueTint.copy(alpha = 0.86f),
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

@Composable
private fun EmulatorsCategorySummaryCard(
    installedCount: Int,
    totalCount: Int,
    retroArchLabel: String?,
    accent: Color,
    onOpenManager: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val missingCount = (totalCount - installedCount).coerceAtLeast(0)
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val cardBg = if (isOled) Color(0xFF07090F) else theme.backgroundElevated.copy(alpha = 0.72f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .clip(ConsolePlateShapes.Control)
            .background(cardBg)
            .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
            .consoleClickable(onClick = onOpenManager)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_emulators_summary_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Installed Emulators",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = "$installedCount Ready",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (installedCount > 0) LauncherColors.StatusGreen else LauncherColors.AccentAmber
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Missing Platforms",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = "$missingCount Unassigned",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (missingCount == 0) LauncherColors.StatusGreen else LauncherColors.TextPrimary
                )
            }
        }
        if (!retroArchLabel.isNullOrBlank()) {
            Text(
                text = "Detected RetroArch: $retroArchLabel",
                style = MaterialTheme.typography.bodySmall,
                color = accent
            )
        }
        Text(
            text = "Press A or ► to manage emulators and RetroArch cores across all 55 consoles.",
            style = MaterialTheme.typography.bodySmall,
            color = LauncherColors.TextSecondary
        )
    }
}

@Composable
private fun DeveloperCategorySummaryCard(
    uiState: SettingsUiState,
    accent: Color,
    onOpenDiagnostics: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val cardBg = if (isOled) Color(0xFF07090F) else theme.backgroundElevated.copy(alpha = 0.72f)
    val crashCount = uiState.developerLogs.count { it.severity == DeveloperLogSeverity.CRASH }
    val issueCount = uiState.developerLogs.size
    val perf = uiState.performanceSnapshot.latest
    val health = perf?.health ?: PerformanceHealthStatus.OPTIMAL
    val healthColor = when {
        crashCount > 0 || health == PerformanceHealthStatus.HIGH -> LauncherColors.StatusRed
        health == PerformanceHealthStatus.ELEVATED || issueCount > 0 -> LauncherColors.AccentAmber
        else -> LauncherColors.StatusGreen
    }
    val statusHeadline = when {
        crashCount > 0 -> "$crashCount Crash${if (crashCount == 1) "" else "es"}"
        issueCount > 0 -> "$issueCount Issue${if (issueCount == 1) "" else "s"}"
        else -> health.label
    }
    val logSubtitle = if (issueCount == 0) {
        "No crashes or errors captured"
    } else {
        "$issueCount recorded • $crashCount crash${if (crashCount == 1) "" else "es"}"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .clip(ConsolePlateShapes.Control)
            .background(cardBg)
            .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
            .consoleClickable(onClick = onOpenDiagnostics)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_developer_summary_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Health Status",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = statusHeadline,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = healthColor
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Captured Logs",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = CollectorHudMonoFontFamily),
                    color = LauncherColors.TextMuted
                )
                Text(
                    text = "$issueCount Logged",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CollectorDisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (crashCount > 0) LauncherColors.StatusRed else LauncherColors.TextPrimary
                )
            }
        }
        Text(
            text = if (perf != null) {
                "RAM ${perf.totalPssMb.toInt()} MB • CPU ${perf.cpuCoreUsagePercent.toInt()}% • Jank ${perf.jankPercent.toInt()}% • ${perf.estimatedFps.toInt()} FPS"
            } else {
                "Collecting live sample..."
            },
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = CollectorHudMonoFontFamily),
            color = accent
        )
        Text(
            text = "$logSubtitle • Folder: ${uiState.developerLogFolderDisplay}",
            style = MaterialTheme.typography.bodySmall,
            color = LauncherColors.TextMuted
        )
        Text(
            text = "Press A or ► to inspect logs, copy performance reports, export, or clear.",
            style = MaterialTheme.typography.bodySmall,
            color = LauncherColors.TextSecondary
        )
    }
}

private fun describeSettingsRow(row: SettingsRow, uiState: SettingsUiState): Triple<String, String, Boolean> = when (row) {
    SettingsRow.SCREEN_MODE -> Triple(
        uiState.preferences.screenModePreference.label,
        "Choose between Single-Screen, automatic Dual-Screen, or Portrait Dual-Screen simulator. Active mode: ${uiState.displayState.activeMode.friendlyLabel} (${uiState.displayState.displayCount} display${if (uiState.displayState.displayCount == 1) "" else "s"} detected).",
        true
    )
    SettingsRow.REFRESH_RATE_LOCK -> Triple(
        uiState.preferences.refreshRateLockMode.shortLabel,
        "${uiState.preferences.refreshRateLockMode.description}. Prevents dual-screen handhelds from dropping the Home or Companion window to half refresh rate (30 Hz).",
        uiState.preferences.refreshRateLockMode != com.kvn92.arcds.core.system.RefreshRateLockMode.SYSTEM_DEFAULT
    )
    SettingsRow.APP_LAUNCH_SCREEN -> Triple(
        uiState.preferences.defaultAppLaunchScreen.label,
        "Controls whether installed Android apps launched from the Apps drawer open on your top Primary display or bottom Companion screen.",
        true
    )
    SettingsRow.EMULATOR_LAUNCH_SCREEN -> Triple(
        uiState.preferences.defaultEmulatorLaunchScreen.label,
        "Controls whether games and emulators set to Auto open on your top Primary display or bottom Companion screen.",
        true
    )
    SettingsRow.SCREEN_LAUNCH_ROUTING -> Triple(
        "Manage",
        "Set per-app and per-emulator Top or Bottom screen launch overrides with search, filters, and quick toggles.",
        true
    )
    SettingsRow.COMPANION_GAME_DIM -> Triple(
        uiState.preferences.companionGameDimMode.label,
        uiState.preferences.companionGameDimMode.subtitle,
        true
    )
    SettingsRow.ROM_FOLDER -> Triple(
        when {
            !uiState.preferences.romRootFolderUri.isNullOrBlank() -> "Custom"
            uiState.storageState.hasAllFilesAccess -> "Default"
            else -> "Choose"
        },
        when {
            !uiState.preferences.romRootFolderUri.isNullOrBlank() ->
                "Scanning custom ROM root ${StorageUriUtils.shortTreeLabel(uiState.preferences.romRootFolderUri)}. Select to change or press X to reset to default."
            uiState.storageState.hasAllFilesAccess ->
                "Using default ${uiState.storageState.defaultRomsDisplayPath} with per-console subfolders. Select to point to any custom storage folder."
            else ->
                "Choose the folder containing your per-console ROM subfolders, or grant All Files Access inside Permissions & Readiness."
        },
        !uiState.preferences.romRootFolderUri.isNullOrBlank() || uiState.storageState.hasAllFilesAccess
    )
    SettingsRow.SECONDARY_ROM_FOLDER -> Triple(
        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) "Connected" else "Optional",
        if (!uiState.preferences.secondaryRomFolderUri.isNullOrBlank()) {
            "Merging extra ROMs from ${StorageUriUtils.shortTreeLabel(uiState.preferences.secondaryRomFolderUri)} with Internal storage. Press X to disconnect."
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
            "New RomM downloads currently save to Internal (/ArcDS/ROMs). Connect an SD Card folder above to choose between storage locations."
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
            "Enter your RomM IP (e.g. 192.168.1.50:8080) or URL and sign in."
        },
        uiState.preferences.rommBaseUrl.isNotBlank()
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
            "Opens the cancellable bulk artwork queue using Libretro Thumbnails and optional SteamGridDB to download box art, hero banners, clear logos, and screenshots."
        },
        !uiState.isScrapingArtwork
    )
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
    SettingsRow.THEME_PACK -> Triple(
        uiState.preferences.themePack.displayName,
        "${uiState.preferences.themePack.tagline}. Changes surface glass tint, obsidian depth, OLED contrast, and ambient styling across every hub.",
        true
    )
    SettingsRow.ANIMATED_BACKGROUND -> Triple(
        uiState.preferences.animatedBackground.displayName,
        "${uiState.preferences.animatedBackground.description}. Syncs smoothly to the focused console color on both screens, yields automatically behind game art, and pauses under Reduce Motion.",
        uiState.preferences.animatedBackground != com.kvn92.arcds.data.model.AnimatedBackgroundStyle.OFF
    )
    SettingsRow.WALLPAPER_PERFORMANCE -> Triple(
        uiState.preferences.wallpaperPerformanceMode.shortLabel,
        "${uiState.preferences.wallpaperPerformanceMode.description}. Effective backdrop pacing: ${uiState.effectiveOptimizationConfig.targetBackdropFps} FPS.",
        true
    )
    SettingsRow.CONSOLE_LOGO_VARIANT -> Triple(
        uiState.preferences.consoleLogoVariant.displayName,
        "${uiState.preferences.consoleLogoVariant.description}. Switches console logos live across Library, RomM Server, and Screen 2.",
        true
    )
    SettingsRow.LIBRARY_CUSTOMIZATION -> {
        val isSingle = !uiState.hasDualScreen
        val consoleCfg = uiState.preferences.resolveConsoleScreenConfig(isSingle)
        val gamesCfg = uiState.preferences.resolveGamesScreenConfig(isSingle)
        Triple(
            "${consoleCfg.viewEngine.label} • ${gamesCfg.viewEngine.label}",
            "Open the unified Library Customization Hub to interchange 3D Carousel, Grid, List, and Cover Strip across Console Screen and Games Screen — with separate Single-Screen and Dual-Screen profiles, per-console overrides, Look Bundles, and live previews.",
            true
        )
    }
    SettingsRow.REDUCE_MOTION -> Triple(
        if (uiState.preferences.reduceMotion) "On" else "Off",
        "Replaces sliding transitions, pop-out springs, and animated pulses with crisp instant snaps for faster, calmer navigation.",
        uiState.preferences.reduceMotion
    )
    SettingsRow.BATTERY_SAVER_MODE -> Triple(
        if (uiState.preferences.batterySaverMode) "On" else "Off",
        "Freezes animated backgrounds, pauses background thumbnail prebaking and hover prefetch, narrows CoverFlow wings, and slows background telemetry for maximum battery life.",
        uiState.preferences.batterySaverMode
    )
    SettingsRow.FLOATING_PROMPTS -> Triple(
        uiState.preferences.floatingPromptMode.label,
        "Sets how long to wait while idle before the borderless bottom controller glyphs fade in (0.5s, 0.8s, 1s, Always On, or Off).",
        uiState.preferences.floatingPromptMode.enabled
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
    SettingsRow.OPTIMIZATION_PROFILE -> {
        val cfg = uiState.effectiveOptimizationConfig
        val pill = if (uiState.preferences.optimizationProfileMode == com.kvn92.arcds.core.system.OptimizationProfileMode.AUTO) {
            "Auto (${cfg.resolvedTier.shortBadge})"
        } else {
            uiState.preferences.optimizationProfileMode.displayName
        }
        Triple(
            pill,
            "${uiState.preferences.optimizationProfileMode.description}. Detected ${uiState.deviceCapabilities.displayLabel} • Active budget: ${cfg.summaryBadge}.",
            true
        )
    }
    SettingsRow.PERMISSIONS_CHECKLIST -> Triple(
        "${uiState.permissionsReadiness.grantedCount}/${uiState.permissionsReadiness.totalCount} Ready",
        if (uiState.permissionsReadiness.allGranted) {
            "All recommended Android permissions are granted so storage, dual-screen overlays, brightness, and Home integration work smoothly."
        } else {
            "Opens the guided checklist for all 8 permissions: storage access, Default Home role, overlays, brightness, notifications, and battery."
        },
        uiState.permissionsReadiness.allEssentialGranted
    )
    SettingsRow.SHIZUKU_CONTROL -> Triple(
        uiState.shizukuStatus.settingsSummaryPill(uiState.preferences.shizukuEnabled),
        "Optional — the launcher works completely fine without Shizuku. Open to compare With vs. Without Shizuku, follow the offline setup tutorial, or toggle silent emulator controls.",
        uiState.shizukuStatus.isReady && uiState.preferences.shizukuEnabled
    )
    SettingsRow.SEAMLESS_EMULATOR_SWITCH -> Triple(
        if (uiState.preferences.seamlessAutoCloseEmulatorsOnSwitch) "On" else "Off",
        "Automatically closes background emulators when launching a new game to free RAM & CPU immediately without opening the Android app switcher (uses Shizuku force-stop when authorized or standard Android background reclaim; Screen 2 is never closed).",
        uiState.preferences.seamlessAutoCloseEmulatorsOnSwitch
    )
    SettingsRow.CHECK_UPDATES -> describeUpdateRow(uiState.updateState, uiState.versionName, uiState.versionCode)
    SettingsRow.WHATS_NEW -> Triple(
        "Changelog",
        "Opens the bundled offline release notes for v${uiState.versionName} detailing recent improvements, new features, and bug fixes.",
        true
    )
    SettingsRow.ARTWORK_CREDITS -> Triple(
        "View Credits",
        "Credits the open-source artists and projects behind the console hardware artwork, vector logos, and monochrome badges.",
        true
    )
    SettingsRow.INPUT_MODE -> Triple(
        uiState.preferences.inputModePreference.label,
        "${uiState.preferences.inputModePreference.subtitle}  •  ${uiState.controllerPresence.settingsStatusSummary()}",
        true
    )
    SettingsRow.BUTTON_GLYPH_STYLE -> Triple(
        uiState.preferences.buttonGlyphStyle.displayName,
        "${uiState.preferences.buttonGlyphStyle.tagline}. Updates button legends across every screen and keyboard footer.",
        true
    )
    SettingsRow.SWAP_FACE_BUTTONS -> Triple(
        if (uiState.preferences.swapFaceButtons) "Xbox (B/A)" else "AYN (A/B)",
        "Swaps A/B (Confirm/Back) and X/Y actions across physical gamepads, the portrait test deck, and on-screen controller glyphs.",
        uiState.preferences.swapFaceButtons
    )
    SettingsRow.HAPTICS_INTENSITY -> {
        val pct = (uiState.preferences.hapticsIntensity * 100).toInt()
        val label = when {
            pct <= 0 -> "Off"
            !uiState.preferences.hapticsEnabled -> "Muted ($pct%)"
            else -> "$pct%"
        }
        Triple(
            label,
            "Adjusts vibration strength for navigation, button presses, and keyboard (0% turns haptics off; Quick Settings can mute/restore). Fires a test tap as you step it.",
            uiState.preferences.hapticsEnabled && pct > 0
        )
    }
    SettingsRow.SHORTCUT_L3 -> Triple(
        uiState.preferences.shortcutL3Action.label,
        "Left Stick Click (L3): ${uiState.preferences.shortcutL3Action.summary}",
        true
    )
    SettingsRow.SHORTCUT_R3 -> Triple(
        uiState.preferences.shortcutR3Action.label,
        "Right Stick Click (R3): ${uiState.preferences.shortcutR3Action.summary}",
        true
    )
    SettingsRow.CONTROLLER_SHORTCUTS_GUIDE -> Triple(
        "View Guide",
        "Opens an interactive cheat sheet of every ArcDS gamepad button, START Top Page Bar, SELECT Quick Settings, X/Y Tap & Hold shortcuts, and your live L3/R3 bindings.",
        true
    )
    SettingsRow.DEVELOPER_VIEW_LOGS -> {
        val crashCount = uiState.developerLogs.count { it.severity == DeveloperLogSeverity.CRASH }
        val perf = uiState.performanceSnapshot.latest
        val valueLabel = when {
            crashCount > 0 -> "$crashCount Crash${if (crashCount == 1) "" else "es"}"
            uiState.developerLogs.isNotEmpty() -> "${uiState.developerLogs.size} Issues"
            perf != null -> perf.health.label
            else -> "Open"
        }
        val perfSummary = perf?.let {
            " • RAM ${it.totalPssMb.toInt()} MB, CPU ${it.cpuCoreUsagePercent.toInt()}%, Jank ${it.jankPercent.toInt()}%"
        }.orEmpty()
        Triple(
            valueLabel,
            "Inspect recorded app crashes, caught errors, warnings, and live RAM/CPU/GPU telemetry stored in ${uiState.developerLogFolderDisplay}$perfSummary.",
            crashCount == 0 && perf?.health != PerformanceHealthStatus.HIGH
        )
    }
    SettingsRow.DEV_SPIKE_PROFILER -> Triple(
        if (uiState.preferences.developerSpikeProfilerEnabled) "On" else "Off",
        "Watches closely for sudden lag, heavy processor or graphics spikes, overheating, fast battery drain, and memory that keeps climbing. Automatically pauses while playing games.",
        uiState.preferences.developerSpikeProfilerEnabled
    )
    SettingsRow.DEV_TRACE_INPUT -> Triple(
        if (uiState.preferences.developerTraceInputEnabled) "On" else "Off",
        "Records every controller button press, thumbstick move, and menu highlight jump to diagnose unresponsive buttons or focus skips.",
        uiState.preferences.developerTraceInputEnabled
    )
    SettingsRow.DEV_TRACE_LAUNCH -> Triple(
        if (uiState.preferences.developerTraceLaunchEnabled) "On" else "Off",
        "Writes down the exact launch message sent to an emulator, Android app, or app updater to troubleshoot launch failures.",
        uiState.preferences.developerTraceLaunchEnabled
    )
    SettingsRow.DEV_TRACE_NETWORK_MEDIA -> Triple(
        if (uiState.preferences.developerTraceNetworkMediaEnabled) "On" else "Off",
        "Tracks how long server syncs, cover downloads, and box-art loading take, and flags oversized images.",
        uiState.preferences.developerTraceNetworkMediaEnabled
    )
    SettingsRow.DEV_TRACE_DUAL_SCREEN -> Triple(
        if (uiState.preferences.developerTraceDualScreenEnabled) "On" else "Off",
        "Logs when the second screen connects, switches modes, or changes input focus.",
        uiState.preferences.developerTraceDualScreenEnabled
    )
    SettingsRow.DEV_TRACE_VIDEO -> Triple(
        if (uiState.preferences.developerTraceVideoEnabled) "On" else "Off",
        "Watches gameplay preview video playback on Screen 2—recording startup delay, buffering, errors, and screenshot fallbacks.",
        uiState.preferences.developerTraceVideoEnabled
    )
    SettingsRow.DEV_OVERLAY_HUD -> Triple(
        if (uiState.preferences.developerOverlayHudEnabled) "On" else "Off",
        "Shows a compact live telemetry pill with FPS, CPU load, RAM used, and battery draw.",
        uiState.preferences.developerOverlayHudEnabled
    )
    SettingsRow.DEV_OVERLAY_INPUT_FOCUS -> Triple(
        if (uiState.preferences.developerOverlayInputFocusEnabled) "On" else "Off",
        "Shows a small live tag with the last button pressed, response latency, and focused item.",
        uiState.preferences.developerOverlayInputFocusEnabled
    )
    SettingsRow.DEV_OVERLAY_ARTWORK_INFO -> Triple(
        if (uiState.preferences.developerOverlayArtworkInfoEnabled) "On" else "Off",
        "Adds a small tag on game covers showing image source (RAM, disk, or network) and pixel dimensions.",
        uiState.preferences.developerOverlayArtworkInfoEnabled
    )
    SettingsRow.DEV_OVERLAY_DISPLAY_FOCUS -> Triple(
        if (uiState.preferences.developerOverlayDisplayFocusEnabled) "On" else "Off",
        "Shows a small label on both screens displaying display IDs and current input focus ownership.",
        uiState.preferences.developerOverlayDisplayFocusEnabled
    )
    SettingsRow.DEV_EXPORT_FULL_BUNDLE -> Triple(
        "Export",
        "Packages recent crashes, spike logs, performance stats, and redacted settings into a shareable diagnostic bundle.",
        true
    )
    SettingsRow.DEV_FULL_APP_STRESS_TEST -> Triple(
        "Run 2m Suite",
        "Live 2-minute visual & backend soak test across every hub, carousel, overlay, DB query burst, and memory trim (safe lock enabled).",
        true
    )
    SettingsRow.DEV_FORCE_GC_LEAK_CHECK -> Triple(
        "Run Check",
        "Requests immediate garbage collection and checks retained memory to spot slow memory leaks.",
        true
    )
    SettingsRow.DEV_SIMULATE_LOW_MEMORY -> Triple(
        "Run Test",
        "Safely simulates a low-memory trim signal to verify artwork cache trimming and recovery.",
        true
    )
    SettingsRow.DEV_CLEAR_COIL_RAM_CACHE -> Triple(
        "Clear RAM",
        "Clears in-memory cover images and logs freed memory without deleting downloaded artwork on disk.",
        true
    )
}

private fun settingsCategoryIcon(category: SettingsCategory): ImageVector = when (category) {
    SettingsCategory.APPEARANCE -> Icons.Rounded.Palette
    SettingsCategory.AUDIO_CONTROLS -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsCategory.LIBRARY_MEDIA -> Icons.Rounded.FolderSpecial
    SettingsCategory.EMULATORS -> Icons.Rounded.Memory
    SettingsCategory.SERVICES -> Icons.Rounded.CloudSync
    SettingsCategory.SYSTEM -> Icons.Rounded.SystemUpdate
    SettingsCategory.DEVELOPER -> Icons.Rounded.BugReport
}

private fun settingsSubSectionIcon(sectionId: SettingsSubSectionId): ImageVector = when (sectionId) {
    SettingsSubSectionId.APPEARANCE -> Icons.Rounded.Palette
    SettingsSubSectionId.DISPLAY -> Icons.Rounded.DisplaySettings
    SettingsSubSectionId.AUDIO -> Icons.AutoMirrored.Rounded.VolumeUp
    SettingsSubSectionId.CONTROLS -> Icons.Rounded.SportsEsports
    SettingsSubSectionId.ROM_FOLDERS_SCANNING -> Icons.Rounded.FolderSpecial
    SettingsSubSectionId.ARTWORK_CACHE -> Icons.Rounded.PhotoLibrary
    SettingsSubSectionId.EMULATORS -> Icons.Rounded.Memory
    SettingsSubSectionId.SERVICES -> Icons.Rounded.CloudSync
    SettingsSubSectionId.SYSTEM -> Icons.Rounded.SystemUpdate
    SettingsSubSectionId.DEVELOPER,
    SettingsSubSectionId.DEVELOPER_TRACERS,
    SettingsSubSectionId.DEVELOPER_OVERLAYS,
    SettingsSubSectionId.DEVELOPER_MAINTENANCE -> Icons.Rounded.BugReport
}

private fun describeUpdateRow(
    state: UpdateFlowState,
    versionName: String,
    versionCode: Int
): Triple<String, String, Boolean> = when (state) {
    UpdateFlowState.Idle -> Triple(
        "v$versionName",
        "Installed v$versionName (build $versionCode). Automatically checks GitHub pre-releases daily — select to check now.",
        true
    )
    UpdateFlowState.Checking -> Triple(
        "Checking...",
        "Installed v$versionName. Contacting GitHub Releases for the latest signed pre-release build...",
        true
    )
    is UpdateFlowState.UpToDate -> Triple(
        "v$versionName • OK",
        "You are running the latest release (v${state.checkedVersionName}, build $versionCode).",
        true
    )
    is UpdateFlowState.UpdateAvailable -> Triple(
        "Get v${state.info.versionName}",
        "Update ready: v${state.info.versionName} (currently v$versionName). Select to download and verify.",
        false
    )
    is UpdateFlowState.Downloading -> {
        val pct = (state.progressFraction * 100f).toInt()
        Triple("$pct%", "Downloading v${state.versionName} directly from GitHub Releases...", true)
    }
    is UpdateFlowState.Verifying -> Triple("Verifying", "Checking SHA-256 signature integrity for v${state.versionName}...", true)
    is UpdateFlowState.NeedsInstallPermission -> Triple(
        "Grant Install",
        "Enable 'Install unknown apps' for ArcDS to complete updating to v${state.versionName}.",
        false
    )
    is UpdateFlowState.ReadyToInstall -> Triple(
        "Install Now",
        "Verified APK for v${state.versionName} is ready. Select to launch the Android installer.",
        true
    )
    is UpdateFlowState.Error -> Triple("Retry", "${state.message} (Installed: v$versionName)", false)
}



