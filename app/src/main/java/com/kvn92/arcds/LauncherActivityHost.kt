package com.kvn92.arcds

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kvn92.arcds.core.debug.DebugDisplayProfile
import com.kvn92.arcds.core.debug.DebugStyleInspectorController
import com.kvn92.arcds.core.debug.DebugStylePageId
import com.kvn92.arcds.core.debug.DebugTargetScreen
import com.kvn92.arcds.core.di.AppContainer
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.CompanionSurfaceMode
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.ui.components.ArtworkDebugOverlayState
import com.kvn92.arcds.ui.components.ConsoleControllerKeyboardPanel
import com.kvn92.arcds.ui.components.DebugInlineEditBar
import com.kvn92.arcds.ui.components.DebugStyleInspectorDrawerOverlay
import com.kvn92.arcds.ui.components.DeveloperCompanionDisplayOverlay
import com.kvn92.arcds.ui.components.DeveloperPrimaryScreenOverlays
import com.kvn92.arcds.ui.components.LocalArtworkDebugState
import com.kvn92.arcds.ui.components.LocalBackdropIdleAtRest
import com.kvn92.arcds.ui.components.LocalConsoleKeyboard
import com.kvn92.arcds.ui.components.PageDebugStyleHost
import com.kvn92.arcds.ui.components.applyDebugLibraryPreview
import com.kvn92.arcds.ui.components.toDebugHexString
import com.kvn92.arcds.ui.screens.CompanionScreen
import com.kvn92.arcds.ui.screens.PrimaryAppsActions
import com.kvn92.arcds.ui.screens.PrimaryDownloadsActions
import com.kvn92.arcds.ui.screens.PrimaryGameModalActions
import com.kvn92.arcds.ui.screens.PrimaryLauncherSurface
import com.kvn92.arcds.ui.screens.PrimaryLibraryActions
import com.kvn92.arcds.ui.screens.PrimaryRaActions
import com.kvn92.arcds.ui.screens.PrimaryRommActions
import com.kvn92.arcds.ui.screens.PrimarySettingsActions
import com.kvn92.arcds.ui.screens.PrimaryShellActions
import com.kvn92.arcds.ui.screens.PrimaryShellState
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.UiSoundPack
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

val LocalDebugStyleInspectorController = staticCompositionLocalOf<DebugStyleInspectorController?> { null }

internal data class RootThemePreferences(
    val themePack: ConsoleThemePack = ConsoleThemePack.OBSIDIAN_GLASS,
    val swapFaceButtons: Boolean = false,
    val reduceMotion: Boolean = false,
    val buttonGlyphStyle: ButtonGlyphStyle = ButtonGlyphStyle.AYN,
    val batterySaverMode: Boolean = false,
    val consoleLogoVariant: ConsoleLogoVariant = ConsoleLogoVariant.COLORED,
    val performanceConfig: com.kvn92.arcds.core.system.EffectiveOptimizationConfig =
        com.kvn92.arcds.core.system.EffectiveOptimizationConfig()
)

private data class CompanionAudioPrefs(
    val uiSfxEnabled: Boolean = true,
    val uiSoundPack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE,
    val uiSfxVolume: Float = 0.80f
)

private data class DeveloperOverlayPrefs(
    val showHud: Boolean = false,
    val showInputFocus: Boolean = false,
    val showArtworkInfo: Boolean = false,
    val showDisplayFocus: Boolean = false
)

/**
 * Shared state-binding helpers used by MainActivity, CompanionActivity, and
 * CompanionPresentation fallback so Screen 1 and Screen 2 remain strictly identical.
 */
@Composable
fun BoundPrimarySurface(
    container: AppContainer,
    compact: Boolean,
    statusBanner: String?,
    modifier: Modifier = Modifier
) {
    val activeHub by container.sessionCoordinator.activeHub.collectAsStateWithLifecycle()
    val isQuickPanelOpen by container.sessionCoordinator.isQuickPanelOpen.collectAsStateWithLifecycle()
    val quickPanelFocus by container.sessionCoordinator.quickPanelFocusedIndex.collectAsStateWithLifecycle()
    val leftPagesMenuState by container.sessionCoordinator.leftPagesMenuState.collectAsStateWithLifecycle()
    val appDrawerState by container.sessionCoordinator.appDrawerState.collectAsStateWithLifecycle()
    val isBootRevealVisible by container.sessionCoordinator.isBootRevealVisible.collectAsStateWithLifecycle()
    val whatsNewDigest by container.sessionCoordinator.whatsNewDigest.collectAsStateWithLifecycle()
    val whatsNewTab by container.sessionCoordinator.whatsNewTab.collectAsStateWithLifecycle()
    val whatsNewHistoryIndex by container.sessionCoordinator.whatsNewHistoryIndex.collectAsStateWithLifecycle()
    val whatsNewLightboxIndex by container.sessionCoordinator.whatsNewLightboxIndex.collectAsStateWithLifecycle()
    val isPermissionsChecklistOpen by container.sessionCoordinator.isPermissionsChecklistOpen.collectAsStateWithLifecycle()
    val permissionsChecklistIsFirstRun by container.sessionCoordinator.permissionsChecklistIsFirstRun.collectAsStateWithLifecycle()
    val permissionsChecklistFocus by container.sessionCoordinator.permissionsChecklistFocusedIndex.collectAsStateWithLifecycle()
    val launchIgnition by container.sessionCoordinator.launchIgnition.collectAsStateWithLifecycle()
    val searchOverlayFocusedIndex by container.sessionCoordinator.searchOverlayFocusedIndex.collectAsStateWithLifecycle()
    val searchKeyboardPulse by container.sessionCoordinator.searchKeyboardPulse.collectAsStateWithLifecycle()
    val keyboardState by container.consoleKeyboardController.state.collectAsStateWithLifecycle()
    val systemStatus by container.systemBridge.systemStatus.collectAsStateWithLifecycle()
    val controllerActivityPulse by container.inputRouter.controllerActivityPulse.collectAsStateWithLifecycle()

    // Warm up inactive hub ViewModels on the frame immediately following first draw so the
    // initial SurfaceSyncGroup commits without constructing all 7 ViewModels synchronously.
    var secondaryViewModelsReady by remember(container) { mutableStateOf(false) }
    LaunchedEffect(container) {
        withFrameNanos {}
        secondaryViewModelsReady = true
    }

    val libraryState by container.libraryViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
    val appsState = if (secondaryViewModelsReady || appDrawerState.isOpen) {
        container.appsViewModel.uiState.collectAsStateWithLifecycle().value
    } else {
        com.kvn92.arcds.viewmodel.AppsUiState()
    }
    val rommState = if (secondaryViewModelsReady || activeHub == com.kvn92.arcds.data.model.LauncherHub.ROMM) {
        container.rommViewModel.uiState.collectAsStateWithLifecycle().value
    } else {
        com.kvn92.arcds.viewmodel.RommUiState()
    }
    val raState = if (secondaryViewModelsReady || activeHub == com.kvn92.arcds.data.model.LauncherHub.RETRO_ACHIEVEMENTS) {
        container.retroAchievementsViewModel.uiState.collectAsStateWithLifecycle().value
    } else {
        com.kvn92.arcds.viewmodel.RetroAchievementsUiState()
    }
    val downloadsState = if (secondaryViewModelsReady || activeHub == com.kvn92.arcds.data.model.LauncherHub.DOWNLOADS) {
        container.downloadsViewModel.uiState.collectAsStateWithLifecycle().value
    } else {
        com.kvn92.arcds.viewmodel.DownloadsUiState()
    }
    val companionState = if (secondaryViewModelsReady) {
        container.companionViewModel.uiState.collectAsStateWithLifecycle().value
    } else {
        com.kvn92.arcds.viewmodel.CompanionUiState()
    }
    val controllerPresence by container.controllerPresenceMonitor.state.collectAsStateWithLifecycle()
    val pendingShizukuReturnClose by container.shizukuController.pendingReturnClose.collectAsStateWithLifecycle()
    val shizukuRebootReminder by container.shizukuController.rebootReminder.collectAsStateWithLifecycle()

    val shellActions = remember(container) {
        PrimaryShellActions(
            onActivatePermission = container.sessionCoordinator::requestPermissionAction,
            onDismissPermissionsChecklist = container.sessionCoordinator::dismissPermissionsChecklist,
            onSearchQueryChange = { q -> container.companionViewModel.updateSearchQuery(q) },
            onSelectSearchResult = { item -> container.companionViewModel.activateSearchResult(item) },
            onDismissSearchOverlay = { container.companionViewModel.closeSearchOverlay() },
            onOpenSearch = container.sessionCoordinator::requestOpenSearch,
            onSelectHub = container.sessionCoordinator::selectHub,
            onSelectHubFromLeftPagesMenuTouch = container.sessionCoordinator::selectHubFromLeftPagesMenuTouch,
            onHoverLeftPagesMenuHubTouch = container.sessionCoordinator::focusLeftPagesMenuHub,
            onOpenLeftPagesMenuFromTouch = container.sessionCoordinator::openLeftPagesMenuFromTouch,
            onCancelLeftPagesMenu = { container.sessionCoordinator.cancelLeftPagesMenu(silent = false) },
            onOpenAppDrawer = { container.sessionCoordinator.openAppDrawer() },
            onCloseAppDrawer = { container.sessionCoordinator.closeAppDrawer(silent = false) },
            onToggleAppDrawerInlineSearch = {
                val active = container.sessionCoordinator.appDrawerState.value.isInlineSearchActive
                container.sessionCoordinator.setAppDrawerInlineSearchActive(!active)
            },
            onAppDrawerInlineSearchQueryChange = container.sessionCoordinator::updateAppDrawerInlineSearchQuery,
            onFinishBootReveal = container.sessionCoordinator::finishBootReveal,
            onOpenQuickPanel = container.sessionCoordinator::toggleQuickPanel,
            onDismissQuickPanel = { container.sessionCoordinator.setQuickPanelOpen(false) },
            onToggleAppsFilter = container.sessionCoordinator::requestToggleAppsFilter,
            onSelectWhatsNewTab = container.sessionCoordinator::selectWhatsNewTab,
            onSelectWhatsNewHistoryIndex = container.sessionCoordinator::selectWhatsNewHistoryIndex,
            onOpenWhatsNewLightbox = container.sessionCoordinator::openWhatsNewLightbox,
            onCloseWhatsNewLightbox = container.sessionCoordinator::closeWhatsNewLightbox,
            onStepWhatsNewLightbox = container.sessionCoordinator::stepWhatsNewLightbox,
            onDismissWhatsNew = container::dismissWhatsNew,
            onOpenWifi = { container.systemBridge.openWifiPanel() },
            onOpenBluetooth = {
                if (!container.systemBridge.systemStatus.value.hasBluetoothPermission) {
                    container.sessionCoordinator.requestPermissionAction(
                        com.kvn92.arcds.data.model.LauncherPermissionId.BLUETOOTH_CONNECT
                    )
                } else {
                    container.systemBridge.openBluetoothSettings()
                }
            },
            onToggleMute = { container.systemBridge.toggleMediaMute() },
            onToggleAutoBrightness = { container.systemBridge.toggleAutoBrightness() },
            onToggleHaptics = container.settingsViewModel::toggleHaptics,
            onToggleMenuSounds = container.settingsViewModel::toggleMenuSoundsQuick,
            onToggleSwapScreens = container.settingsViewModel::toggleSwapDisplays,
            onBrightnessChange = container.systemBridge::setBrightnessFraction,
            onRequestBrightnessPermission = { container.systemBridge.openWriteSettingsPermission() },
            onVolumeChange = container.systemBridge::setMediaVolumeFraction,
            onOpenSystemSettings = { container.systemBridge.openSystemSettings() },
            onFloatingPromptAction = { button ->
                val cmd = when (button.trim().uppercase()) {
                    "A" -> com.kvn92.arcds.core.input.ControllerCommand.CONFIRM
                    "B" -> com.kvn92.arcds.core.input.ControllerCommand.BACK
                    "X" -> com.kvn92.arcds.core.input.ControllerCommand.ACTION_X
                    "Y" -> com.kvn92.arcds.core.input.ControllerCommand.ACTION_Y
                    "LB/RB" -> com.kvn92.arcds.core.input.ControllerCommand.NEXT_HUB
                    "LT/RT" -> com.kvn92.arcds.core.input.ControllerCommand.TRIGGER_R2
                    "SELECT" -> com.kvn92.arcds.core.input.ControllerCommand.SELECT
                    "L3" -> com.kvn92.arcds.core.input.ControllerCommand.LEFT_STICK_CLICK
                    "R3" -> com.kvn92.arcds.core.input.ControllerCommand.RIGHT_STICK_CLICK
                    "START" -> com.kvn92.arcds.core.input.ControllerCommand.TOGGLE_QUICK_PANEL
                    else -> null
                }
                if (cmd != null) {
                    container.sessionCoordinator.dispatchCommand(cmd)
                }
            },
            whatsNewScrollEvents = container.sessionCoordinator.whatsNewScrollEvents,
            whatsNewCommandEvents = container.sessionCoordinator.whatsNewCommandEvents,
            pagesMenuSoundEvents = container.sessionCoordinator.pagesMenuSoundEvents,
            descriptionScrollEvents = container.sessionCoordinator.descriptionScrollEvents,
            onShizukuAutoGrantAll = container.settingsViewModel::autoGrantPermissionsViaShizuku,
            onCancelShizukuReturnClose = {
                container.shizukuController.cancelPendingReturnAutoClose(notifyUser = true)
            },
            onOpenShizukuFromRebootReminder = {
                container.shizukuController.dismissRebootReminder()
                container.settingsViewModel.openShizukuApp()
            },
            onDismissShizukuRebootReminder = container.shizukuController::dismissRebootReminder
        )
    }

    val libraryActions = remember(container) {
        PrimaryLibraryActions(
            onConsoleClick = container.libraryViewModel::onConsoleTapped,
            onDeckItemFocus = container.libraryViewModel::onDeckItemFocused,
            onDeckItemClick = container.libraryViewModel::onDeckItemTapped,
            onDeckItemLongPress = container.libraryViewModel::onDeckItemLongPress,
            onRecentGameClick = container.libraryViewModel::launchGameFromMenu,
            onContinueGameClick = container.libraryViewModel::onContinueGameTapped,
            onSurpriseMeClick = container.libraryViewModel::surpriseMe,
            onSmartCollectionClick = container.libraryViewModel::onSmartCollectionTapped,
            onCustomCollectionClick = container.libraryViewModel::onCustomCollectionTapped,
            onCreateCollectionClick = container.libraryViewModel::openCreateCollectionDialog,
            onCreateCollection = container.libraryViewModel::createCollection,
            onDismissCreateCollection = container.libraryViewModel::dismissCreateCollectionDialog,
            onCreateCollectionDraftChange = container.libraryViewModel::setCreateCollectionDraftName,
            onCreateCollectionKeyboardDone = container.libraryViewModel::onCreateCollectionKeyboardDone,
            onManageCollectionDraftChange = container.libraryViewModel::setManageCollectionDraftName,
            onManageCollectionSave = container.libraryViewModel::renameCustomCollection,
            onManageCollectionDelete = container.libraryViewModel::deleteCustomCollection,
            onManageCollectionDismiss = container.libraryViewModel::dismissManageCollectionDialog,
            onManageCollectionKeyboardDone = container.libraryViewModel::onManageCollectionKeyboardDone,
            onCreateCollectionCyclePreset = container.libraryViewModel::cycleCreateCollectionPreset,
            onCreateCollectionTogglePin = container.libraryViewModel::toggleCreateCollectionPinToFront,
            onToggleCollectionPin = container.libraryViewModel::toggleCollectionPinned,
            onDeleteCollection = container.libraryViewModel::deleteCustomCollection,
            onGameClick = container.libraryViewModel::onGameTapped,
            onCollectionAppClick = container.libraryViewModel::onCollectionAppTapped,
            onSelectAlphabetBucket = container.libraryViewModel::selectAlphabetBucket,
            onBack = container.libraryViewModel::closeDetailView,
            onCycleSort = container.libraryViewModel::cycleSort,
            onCycleFilter = container.libraryViewModel::cycleFilter,
            onToggleBatchMode = container.libraryViewModel::toggleBatchMode,
            onBatchHide = container.libraryViewModel::batchSetHidden,
            onBatchSetPlayStatus = container.libraryViewModel::batchSetPlayStatus,
            onBatchScrapeArt = container.libraryViewModel::batchScrapeArtwork,
            onBatchAddToCollection = container.libraryViewModel::batchAddToCollection,
            onOpenSupportedFiles = container.libraryViewModel::openSupportedGameFilesUrl,
            onPrioritizeVisibleCovers = container.libraryViewModel::prioritizeVisibleCovers,
            onSelectDetailIndex = container.libraryViewModel::selectDetailIndex,
            onActivateDetailIndex = container.libraryViewModel::activateDetailIndex,
            onDetailItemLongPress = container.libraryViewModel::onDetailItemLongPress,
            onTouchScrollVisibleIndexChanged = container.libraryViewModel::reportTouchScrollVisibleIndex,
            onOpenQuickSortFilter = container.libraryViewModel::openQuickSortFilterDialog,
            onSelectSortOption = container.libraryViewModel::setSortOption,
            onSelectFilterOption = container.libraryViewModel::setFilterOption,
            onResetSortFilter = container.libraryViewModel::resetSortAndFilter,
            onDismissQuickSortFilter = container.libraryViewModel::dismissQuickSortFilterDialog,
            onSelectQuickViewPreset = container.libraryViewModel::applyQuickFolderViewPreset,
            onCustomizeGamesScreen = { consoleId ->
                container.settingsViewModel.openStudioFromLibraryShortcut(
                    scope = com.kvn92.arcds.data.model.LibraryScreenScope.GAMES_SCREEN,
                    consoleId = consoleId
                )
                container.sessionCoordinator.selectHub(com.kvn92.arcds.data.model.LauncherHub.SETTINGS)
            },
            onConsoleGridColumnsChange = container.libraryViewModel::reportConsoleGridColumns,
            onGamesGridColumnsChange = container.libraryViewModel::reportGamesGridColumns
        )
    }

    val gameModalActions = remember(container) {
        PrimaryGameModalActions(
            onLaunch = container.libraryViewModel::launchGameFromMenu,
            onChooseDisc = container.libraryViewModel::openDiscPicker,
            onToggleFavorite = container.libraryViewModel::toggleFavorite,
            onSetPlayStatus = container.libraryViewModel::setGamePlayStatus,
            onSetEmulatorOverride = container.libraryViewModel::setGameEmulatorOverride,
            onToggleCollection = container.libraryViewModel::toggleGameInCollection,
            onScrapeArt = container.libraryViewModel::scrapeArtworkForSingleGame,
            onAttachGuide = container.libraryViewModel::requestPickGuideForGame,
            onPickLocalArt = container.libraryViewModel::requestPickLocalArtwork,
            onPickVideoSnap = container.libraryViewModel::requestPickVideoSnap,
            onResetCustomMedia = container.libraryViewModel::resetCustomMedia,
            onSaveTitle = container.libraryViewModel::setGameCustomTitle,
            onSaveRaId = container.libraryViewModel::setGameRaIdOverride,
            onSaveNotes = container.libraryViewModel::setGameNotes,
            onToggleHidden = container.libraryViewModel::setGameHidden,
            onDismissMenu = container.libraryViewModel::dismissGameActionMenu,
            onDrawerSelectTab = container.libraryViewModel::selectGameDrawerTab,
            onOpenTextEdit = container.libraryViewModel::openGameTextEditSheet,
            onDismissTextEdit = container.libraryViewModel::dismissGameTextEditSheet,
            onTextEditDraftChange = container.libraryViewModel::setGameTextEditDraft,
            onTextEditKeyboardDone = container.libraryViewModel::onTextEditKeyboardDone,
            onDiscSelected = container.libraryViewModel::launchSpecificDisc,
            onDiscPickerDismiss = container.libraryViewModel::dismissDiscPicker,
            onLaunchErrorRetry = container.libraryViewModel::retryFailedLaunch,
            onLaunchErrorOpenApp = container.libraryViewModel::openFailedEmulatorAppDirectly,
            onLaunchErrorChangeEmulator = container.libraryViewModel::changeEmulatorForFailedLaunch,
            onLaunchErrorDismiss = container.libraryViewModel::dismissLaunchError,
            onNonRaWarningSwitchAndPlay = container.libraryViewModel::confirmSwitchToRecommendedRaAndPlay,
            onNonRaWarningGetRecommended = container.libraryViewModel::openGetRecommendedRaEmulator,
            onNonRaWarningPlayAnyway = container.libraryViewModel::confirmPlayAnywayNonRa,
            onNonRaWarningToggleSkip = container.libraryViewModel::toggleNonRaWarningSkipForGame,
            onNonRaWarningCancel = container.libraryViewModel::dismissNonRaLaunchWarning,
            onRunningSwitchCloseAndPlay = container.libraryViewModel::confirmCloseAndPlayRunningSwitch,
            onRunningSwitchKeepRunning = container.libraryViewModel::confirmKeepRunningAndPlaySwitch,
            onRunningSwitchCancel = container.libraryViewModel::dismissRunningSwitchPrompt,
            onCloseRunningEmulator = container.libraryViewModel::closeRunningEmulatorFromMenu
        )
    }

    val appsActions = remember(container) {
        PrimaryAppsActions(
            onItemClick = { container.appsViewModel.onAppTapped(it) },
            onItemLongPress = { container.appsViewModel.openAppActionMenuAt(it) },
            onSelectCategory = { cat, user -> container.appsViewModel.selectCategory(cat, user) },
            onSelectAlphabetBucket = { container.appsViewModel.selectAlphabetBucket(it) },
            onLaunchFromMenu = { container.appsViewModel.launchFromMenu(it) },
            onLaunchOnScreen = { app, screen -> container.appsViewModel.launchFromMenuOnScreen(app, screen) },
            onSetPreferredScreen = { app, screen -> container.appsViewModel.setAppPreferredScreen(app, screen) },
            onSetCustomCategory = { app, cat -> container.appsViewModel.setAppCustomCategory(app, cat) },
            onTogglePinToHome = { container.appsViewModel.togglePinnedToHome(it) },
            onToggleInCollection = { colId, pkg -> container.appsViewModel.toggleAppInCollection(colId, pkg) },
            onDismissMenu = { container.appsViewModel.dismissAppActionMenu() },
            onDrawerSelectTab = { container.appsViewModel.selectAppDrawerTab(it) },
            onRefresh = { container.appsViewModel.refreshFromMenu() }
        )
    }

    val rommActions = remember(container) {
        PrimaryRommActions(
            onSyncClick = { container.rommViewModel.syncLibrary() },
            onGameClick = { container.rommViewModel.onGameTapped(it) },
            onDeckItemFocus = { container.rommViewModel.onDeckItemFocused(it) },
            onDeckItemClick = { container.rommViewModel.onDeckItemTapped(it) },
            onBack = { container.rommViewModel.closeDetailView() },
            onCycleSort = { container.rommViewModel.cycleSort() },
            onCycleFilter = { container.rommViewModel.cycleInstallFilter() },
            onSelectSystemFilter = { container.rommViewModel.selectSystemFilter(it) },
            onToggleBatchMode = { container.rommViewModel.toggleBatchMode() },
            onToggleSelectAll = { container.rommViewModel.toggleSelectAllVisible() },
            onDownloadSelectedBatch = { container.rommViewModel.downloadSelectedBatch() },
            onSelectAlphabetBucket = { container.rommViewModel.selectAlphabetBucket(it) },
            onOpenSettings = { container.rommViewModel.openSettings() },
            onOpenDownloads = { container.rommViewModel.openDownloads() },
            onLoginFocusSlotChange = { container.rommViewModel.setRommLoginSlot(it) },
            onAuthModeChange = { container.rommViewModel.setRommLoginAuthMode(it) },
            onPrioritizeVisibleCovers = { container.rommViewModel.prioritizeVisibleCovers(it) },
            onCheckHighResCached = { container.rommViewModel.isHighResCoverCached(it) },
            onSelectDetailIndex = { container.rommViewModel.selectDetailIndex(it) },
            onActivateDetailIndex = { container.rommViewModel.activateDetailIndex(it) },
            onDetailItemLongPress = { container.rommViewModel.onDetailItemLongPress(it) },
            onTouchScrollVisibleIndexChanged = { container.rommViewModel.reportTouchScrollVisibleIndex(it) },
            onOpenQuickSortFilter = { container.rommViewModel.openQuickSortFilterDialog() },
            onSelectSortOption = { container.rommViewModel.setSortOption(it) },
            onSelectInstallFilter = { container.rommViewModel.setInstallFilter(it) },
            onResetSortFilter = { container.rommViewModel.resetSortAndFilter() },
            onDismissQuickSortFilter = { container.rommViewModel.dismissQuickSortFilterDialog() },
            onActivateActionMenuRow = { container.rommViewModel.activateActionMenuRow(it) },
            onDismissActionMenu = { container.rommViewModel.dismissGameActionMenu() },
            onSelectQuickViewPreset = { container.rommViewModel.applyQuickFolderViewPreset(it) },
            onCustomizeGamesScreen = { consoleId ->
                container.settingsViewModel.openStudioFromLibraryShortcut(
                    scope = com.kvn92.arcds.data.model.LibraryScreenScope.GAMES_SCREEN,
                    consoleId = consoleId
                )
                container.sessionCoordinator.selectHub(com.kvn92.arcds.data.model.LauncherHub.SETTINGS)
            },
            onConsoleGridColumnsChange = { container.rommViewModel.reportConsoleGridColumns(it) },
            onGamesGridColumnsChange = { container.rommViewModel.reportGamesGridColumns(it) }
        )
    }

    val raActions = remember(container) {
        PrimaryRaActions(
            onRefreshClick = { container.retroAchievementsViewModel.refreshProfile() },
            onOpenSettings = { container.retroAchievementsViewModel.openSettings() },
            onLoginFocusSlotChange = { container.retroAchievementsViewModel.setLoginFocusSlot(it) },
            onOpenGameChecklist = { container.retroAchievementsViewModel.openGameChecklistAt(it) },
            onOpenRecentUnlock = { container.retroAchievementsViewModel.openRecentUnlockAt(it) },
            onCloseGameChecklist = { container.retroAchievementsViewModel.closeGameChecklist() },
            onSelectTab = { container.retroAchievementsViewModel.selectTab(it) },
            onSelectChecklistFilter = { container.retroAchievementsViewModel.setChecklistFilter(it) },
            onRefreshChecklist = { container.retroAchievementsViewModel.refreshActiveChecklist() },
            onTogglePinAchievement = { gId, aId -> container.retroAchievementsViewModel.togglePinAchievement(gId, aId) },
            onPlayLocalGame = { container.retroAchievementsViewModel.launchMatchedLocalGame(it) },
            onOpenGuideForGame = { container.retroAchievementsViewModel.openGuideForRaGame(it) }
        )
    }

    val downloadsActions = remember(container) {
        PrimaryDownloadsActions(
            onSelectCategory = { cat, user -> container.downloadsViewModel.selectCategory(cat, user) },
            onToggleItem = { container.downloadsViewModel.togglePauseResumeOrRetry(it) },
            onCancelItem = { container.downloadsViewModel.cancelItem(it) },
            onPauseAll = { container.downloadsViewModel.pauseAll() },
            onResumeAll = { container.downloadsViewModel.resumeAll() },
            onClearFinished = { container.downloadsViewModel.clearFinished() },
            onOpenRomm = { container.downloadsViewModel.openRomm() },
            onTriggerAppUpdate = { container.downloadsViewModel.triggerAppUpdate() },
            onOpenWhatsNew = { container.downloadsViewModel.openWhatsNew() },
            onStartArtworkScrape = { container.downloadsViewModel.startArtworkScrape(it) },
            onCancelArtworkQueue = { container.downloadsViewModel.cancelArtworkQueue() },
            onOpenSettings = { container.downloadsViewModel.openSettings() }
        )
    }

    val settingsActions = remember(container) {
        PrimarySettingsActions(
            onRowClick = container.settingsViewModel::activateRow,
            onSelectCategory = container.settingsViewModel::selectCategory,
            onStepRow = container.settingsViewModel::stepRow,
            onResetCustomFolder = container.settingsViewModel::requestResetCustomFolder,
            onConfirmFolderReset = container.settingsViewModel::confirmResetCustomFolder,
            onDismissFolderReset = container.settingsViewModel::dismissFolderResetDialog,
            onCycleEmulator = { consoleId -> container.settingsViewModel.cycleEmulatorForConsole(consoleId) },
            onCycleEmulatorDirection = container.settingsViewModel::cycleEmulatorForConsole,
            onSelectEmulatorFilterTab = container.settingsViewModel::selectEmulatorFilterTab,
            onDismissEmulatorDialog = container.settingsViewModel::dismissEmulatorDialog,
            onOpenCustomEmulatorDialog = container.settingsViewModel::openCustomEmulatorDialog,
            onDismissCustomEmulatorDialog = container.settingsViewModel::dismissCustomEmulatorDialog,
            onSaveCustomEmulator = container.settingsViewModel::saveCustomEmulator,
            onDeleteCustomEmulator = container.settingsViewModel::deleteCustomEmulator,
            onSaveSteamGridKey = container.settingsViewModel::saveSteamGridDbApiKey,
            onDismissSteamGridKeyDialog = container.settingsViewModel::dismissSteamGridKeyDialog,
            onSaveRommConfig = { url, user, pass, token, mode ->
                container.settingsViewModel.saveRommConfig(url, user, pass, token, mode)
            },
            onDismissRommDialog = container.settingsViewModel::dismissRommDialog,
            onSaveRaConfig = container.settingsViewModel::saveRetroAchievementsConfig,
            onDismissRaDialog = container.settingsViewModel::dismissRaDialog,
            onStartScrapeQueue = container.settingsViewModel::startScrapeQueue,
            onCancelScrapeQueue = container.settingsViewModel::cancelScrapeQueue,
            onDismissScrapeQueueModal = container.settingsViewModel::dismissScraperQueueModal,
            onDismissCreditsModal = container.settingsViewModel::dismissCreditsModal,
            onDismissControllerShortcutsGuide = container.settingsViewModel::dismissControllerShortcutsGuide,
            onCopyDeveloperLogEntry = container.settingsViewModel::copyDeveloperLogEntry,
            onCopyAllDeveloperLogs = container.settingsViewModel::copyAllDeveloperLogs,
            onCopyPerformanceReport = container.settingsViewModel::copyPerformanceReport,
            onExportDeveloperLogs = container.settingsViewModel::exportDeveloperLogs,
            onExportFullDiagnosticBundle = container.settingsViewModel::exportFullDiagnosticBundle,
            onForceGcAndLeakCheck = container.settingsViewModel::forceGcAndLeakCheck,
            onClearDeveloperLogs = container.settingsViewModel::clearDeveloperLogs,
            onDismissDeveloperLogsModal = container.settingsViewModel::dismissDeveloperLogsModal,
            onFocusEmulatorConsole = container.settingsViewModel::focusEmulatorConsole,
            onSelectEmulatorProfile = container.settingsViewModel::selectEmulatorForConsole,
            onOptimizeEmulatorMode = container.settingsViewModel::optimizeEmulatorsForMode,
            onRefreshObtainiumPack = container.settingsViewModel::refreshObtainiumEmulationPack,
            onGetEmulatorOption = container.settingsViewModel::openGetEmulatorLink,
            onGetRetroArch = container.settingsViewModel::openGetRetroArchLink,
            onRemoveCustomEmulator = container.settingsViewModel::removeCustomEmulatorForConsole,
            onOpenAppPickerForConsole = container.settingsViewModel::openAppPickerForConsole,
            onDismissAppPicker = container.settingsViewModel::dismissAppPicker,
            onAssignInstalledAppAsEmulator = container.settingsViewModel::assignInstalledAppAsEmulator,
            subPageCommands = container.settingsViewModel.subPageCommands,
            onSubPageHapticTick = container.settingsViewModel::triggerSubPageHapticTick,
            onSubPageHapticConfirm = container.settingsViewModel::triggerSubPageHapticConfirm,
            onSubPageHapticBoundary = container.settingsViewModel::triggerSubPageHapticBoundary,
            screenRoutingActions = com.kvn92.arcds.ui.screens.ScreenRoutingActions(
                onOpen = container.settingsViewModel::openScreenRoutingModal,
                onDismiss = container.settingsViewModel::dismissScreenRoutingModal,
                onSetDefaultAppScreen = container.settingsViewModel::setDefaultAppLaunchScreenExplicit,
                onSetDefaultEmulatorScreen = container.settingsViewModel::setDefaultEmulatorLaunchScreenExplicit,
                onCycleAppPreferredScreen = container.settingsViewModel::cycleAppPreferredLaunchScreen,
                onResetAppPreferredScreen = container.settingsViewModel::resetAppPreferredLaunchScreen,
                onCycleEmulatorPreferredScreen = container.settingsViewModel::cycleEmulatorProfilePreferredScreen,
                onResetEmulatorPreferredScreen = container.settingsViewModel::resetEmulatorProfilePreferredScreen
            ),
            emulatorProfilesActions = com.kvn92.arcds.ui.screens.EmulatorProfilesActions(
                onToggleBrand = container.settingsViewModel::toggleEmulatorBrand,
                onExpandRail = container.settingsViewModel::expandEmulatorRail,
                onActivateHeaderItem = container.settingsViewModel::activateEmulatorHeaderItem,
                onNavigateBack = container.settingsViewModel::navigateBackInEmulatorProfiles
            ),
            shizukuGuideActions = com.kvn92.arcds.ui.screens.ShizukuGuideActions(
                onDismiss = container.settingsViewModel::dismissShizukuGuide,
                onSelectChapter = container.settingsViewModel::selectShizukuGuideChapter,
                onToggleMasterEnabled = container.settingsViewModel::toggleShizukuMasterEnabled,
                onToggleFeature = container.settingsViewModel::toggleShizukuFeature,
                onToggleExcludedPackage = container.settingsViewModel::toggleShizukuExcludedPackage,
                onGetShizuku = container.settingsViewModel::openGetShizuku,
                onOpenShizukuApp = container.settingsViewModel::openShizukuApp,
                onOpenDeveloperOptions = container.settingsViewModel::openDeveloperOptionsForShizuku,
                onOpenAboutPhone = container.settingsViewModel::openAboutPhoneForShizuku,
                onRequestPermission = container.settingsViewModel::requestShizukuPermission,
                onRefreshStatus = container.settingsViewModel::refreshShizukuStatus,
                onTestConnection = container.settingsViewModel::testShizukuConnection,
                onAutoGrantPermissions = container.settingsViewModel::autoGrantPermissionsViaShizuku,
                onCopyAdbCommand = container.settingsViewModel::copyShizukuAdbCommand
            ),
            carouselCustomizerActions = com.kvn92.arcds.ui.screens.CarouselCustomizerActions(
                onSelectProfile = container.settingsViewModel::selectCarouselCustomizerProfile,
                onCopyToOtherProfile = container.settingsViewModel::copyCarouselProfileToOther,
                onApplyPreset = container.settingsViewModel::applyCarouselPreset,
                onUpdateConfig = container.settingsViewModel::updateActiveCarouselConfig,
                onFocusRow = container.settingsViewModel::focusCarouselStudioRow,
                onResetSingleControl = container.settingsViewModel::resetSingleCarouselControl,
                onResetActiveProfile = container.settingsViewModel::resetActiveCarouselProfile,
                onToggleCompareSaved = container.settingsViewModel::toggleCarouselCompareSaved,
                onPreviewFocusChanged = container.settingsViewModel::jumpCarouselPreview,
                onSpinFeedback = container.settingsViewModel::fireCarouselPreviewSpinFeedback,
                onSave = container.settingsViewModel::saveCarouselCustomizer,
                onRequestClose = container.settingsViewModel::requestCloseCarouselCustomizer,
                onDismissDiscardDialog = container.settingsViewModel::dismissCarouselDiscardDialog,
                onDiscardAndClose = container.settingsViewModel::discardCarouselCustomizerAndClose
            ),
            libraryCustomizationActions = com.kvn92.arcds.ui.screens.LibraryCustomizationActions(
                onCloseHub = container.settingsViewModel::closeLibraryCustomizationHub,
                onFocusHubRow = container.settingsViewModel::focusHubRow,
                onToggleHubProfile = container.settingsViewModel::toggleHubProfile,
                onOpenScreenStudio = { scope -> container.settingsViewModel.openScreenStudio(scope) },
                onCycleHubBundle = container.settingsViewModel::cycleHubBundle,
                onApplyHubBundle = container.settingsViewModel::applySelectedHubBundle,
                onToggleHubDemoDeck = container.settingsViewModel::toggleHubDemoDeck,
                onStepHubPreview = { delta -> container.settingsViewModel.stepHubPreview(delta) },
                onExportLayoutLog = container.settingsViewModel::exportLayoutDefaultsLog,
                onRequestResetAll = container.settingsViewModel::requestResetAllLibraryCustomizations,
                onConfirmResetAll = container.settingsViewModel::confirmResetAllLibraryCustomizations,
                onDismissResetAll = container.settingsViewModel::dismissResetAllLibraryCustomizations,
                onSelectStudioTab = container.settingsViewModel::selectStudioTab,
                onFocusStudioRow = container.settingsViewModel::focusStudioRow,
                onAdjustStudioRow = container.settingsViewModel::adjustStudioRow,
                onResetStudioRow = container.settingsViewModel::resetStudioRow,
                onResetStudioDefaults = container.settingsViewModel::resetActiveStudioToDefaults,
                onLoadStudioSlot = container.settingsViewModel::loadStudioCustomSlot,
                onSaveStudioSlot = container.settingsViewModel::saveStudioCustomSlot,
                onClearStudioSlot = container.settingsViewModel::clearStudioCustomSlot,
                onCopyStudioToOtherProfile = container.settingsViewModel::copyStudioToOtherProfile,
                onCopyStudioFromOtherScreen = container.settingsViewModel::copyStyleFromOtherScreen,
                onClearStudioConsoleOverride = container.settingsViewModel::clearStudioConsoleOverride,
                onOpenStudioShareCode = container.settingsViewModel::openStudioShareCodeDialog,
                onDismissStudioShareCode = container.settingsViewModel::dismissStudioShareCodeDialog,
                onImportStudioShareCode = container.settingsViewModel::importStudioShareCode,
                onToggleStudioDemoDeck = container.settingsViewModel::toggleStudioDemoDeck,
                onToggleStudioModifiedOnly = container.settingsViewModel::toggleStudioModifiedOnly,
                onToggleStudioCompareSaved = container.settingsViewModel::toggleStudioCompareSaved,
                onToggleStudioAutoSpin = container.settingsViewModel::toggleStudioAutoSpin,
                onSetStudioPreviewIndex = container.settingsViewModel::setStudioPreviewIndex,
                onSaveStudio = container.settingsViewModel::saveUnifiedStudio,
                onRequestCloseStudio = container.settingsViewModel::requestCloseUnifiedStudio,
                onDismissStudioDiscardConfirm = container.settingsViewModel::dismissStudioDiscardConfirm,
                onDiscardAndCloseStudio = container.settingsViewModel::discardAndCloseUnifiedStudio
            )
        )
    }

    val shellState = PrimaryShellState(
        activeHub = activeHub,
        systemStatus = systemStatus,
        isQuickPanelOpen = isQuickPanelOpen,
        quickPanelFocusedIndex = quickPanelFocus,
        leftPagesMenuState = leftPagesMenuState,
        appDrawerState = appDrawerState,
        isBootRevealVisible = isBootRevealVisible,
        whatsNewDigest = whatsNewDigest,
        whatsNewTab = whatsNewTab,
        whatsNewHistoryIndex = whatsNewHistoryIndex,
        whatsNewLightboxIndex = whatsNewLightboxIndex,
        statusBanner = statusBanner,
        controllerActivityPulse = controllerActivityPulse,
        isSingleScreenMode = settingsState.displayState.activeMode == ActiveScreenMode.SINGLE_LANDSCAPE,
        hasDualScreen = settingsState.displayState.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE,
        isTouchOnlyMode = controllerPresence.isTouchOnlyMode,
        isPermissionsChecklistOpen = isPermissionsChecklistOpen,
        permissionsChecklistIsFirstRun = permissionsChecklistIsFirstRun,
        permissionsChecklistFocusedIndex = permissionsChecklistFocus,
        launchIgnition = launchIgnition,
        isSearchOverlayOpen = companionState.isSearchOverlayOpen,
        searchQuery = companionState.searchQuery,
        searchResults = companionState.searchResults,
        searchOverlayFocusedIndex = searchOverlayFocusedIndex,
        searchKeyboardPulse = searchKeyboardPulse,
        keyboardState = keyboardState,
        consoleKeyboardController = container.consoleKeyboardController,
        pendingShizukuReturnClose = pendingShizukuReturnClose,
        shizukuRebootReminder = shizukuRebootReminder
    )

    val devOverlayPrefs = remember(
        settingsState.preferences.developerOverlayHudEnabled,
        settingsState.preferences.developerOverlayInputFocusEnabled,
        settingsState.preferences.developerOverlayArtworkInfoEnabled,
        settingsState.preferences.developerOverlayDisplayFocusEnabled
    ) {
        DeveloperOverlayPrefs(
            showHud = settingsState.preferences.developerOverlayHudEnabled,
            showInputFocus = settingsState.preferences.developerOverlayInputFocusEnabled,
            showArtworkInfo = settingsState.preferences.developerOverlayArtworkInfoEnabled,
            showDisplayFocus = settingsState.preferences.developerOverlayDisplayFocusEnabled
        )
    }

    val artworkDebugMap = if (devOverlayPrefs.showArtworkInfo) {
        container.developerTelemetryHub.artworkDebugMap.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }
    val artworkOverlayState = remember(devOverlayPrefs.showArtworkInfo, artworkDebugMap) {
        ArtworkDebugOverlayState(
            enabled = devOverlayPrefs.showArtworkInfo,
            metaByKey = artworkDebugMap
        )
    }
    val hudPerfSnapshot = if (devOverlayPrefs.showHud) {
        container.performanceTelemetryRecorder.snapshot.collectAsStateWithLifecycle().value
    } else {
        null
    }
    val inputDebugState = if (devOverlayPrefs.showInputFocus) {
        container.developerTelemetryHub.inputDebugState.collectAsStateWithLifecycle().value
    } else {
        null
    }
    val dualScreenDebugState = if (devOverlayPrefs.showDisplayFocus) {
        container.developerTelemetryHub.dualScreenDebugState.collectAsStateWithLifecycle().value
    } else {
        null
    }

    val isBackdropIdleAtRest by container.sessionCoordinator.isBackdropIdleAtRest.collectAsStateWithLifecycle()
    val debugState by container.debugStyleInspectorController.uiState.collectAsStateWithLifecycle()
    val displayProfile = if (settingsState.displayState.activeMode == ActiveScreenMode.SINGLE_LANDSCAPE) {
        DebugDisplayProfile.SINGLE_SCREEN
    } else {
        DebugDisplayProfile.DUAL_SCREEN
    }
    val detectedPrimaryPage = remember(
        activeHub,
        isQuickPanelOpen,
        leftPagesMenuState.isPresenting,
        appDrawerState.isOpen,
        companionState.isSearchOverlayOpen,
        whatsNewDigest != null,
        isPermissionsChecklistOpen,
        libraryState.isInDetailView,
        settingsState.unifiedScreenStudio.isOpen,
        settingsState.libraryCustomizationHub.isOpen,
        settingsState.carouselCustomizer.isOpen,
        settingsState.showEmulatorDialog,
        settingsState.showCustomEmulatorDialog,
        settingsState.appPickerConsoleId,
        settingsState.showScreenRoutingModal,
        settingsState.showRommDialog,
        settingsState.showRaDialog,
        settingsState.showSteamGridKeyDialog,
        settingsState.showShizukuGuide
    ) {
        detectPrimaryDebugPage(
            activeHub = activeHub,
            isQuickPanelOpen = isQuickPanelOpen,
            isLeftPagesMenuOpen = leftPagesMenuState.isPresenting,
            isSingleScreenAppDrawerOpen = appDrawerState.isOpen && displayProfile == DebugDisplayProfile.SINGLE_SCREEN,
            isSearchOpen = companionState.isSearchOverlayOpen,
            isWhatsNewOpen = whatsNewDigest != null,
            isPermissionsOpen = isPermissionsChecklistOpen,
            libraryInDetail = libraryState.isInDetailView,
            settingsState = settingsState
        )
    }

    val activeConsoleId = libraryState.selectedConsole?.id
        ?: companionState.syncedConsoleId
        ?: libraryState.consoles.getOrNull(libraryState.focusedIndex)?.id
    val activeConsoleName = libraryState.selectedConsole?.name
        ?: libraryState.consoles.firstOrNull { it.id == activeConsoleId }?.name
        ?: ""
    val activeConsoleAccentHex = remember(activeConsoleId) {
        activeConsoleId?.let { ConsolePlatformPalette.forConsoleId(it).primaryAccent.toDebugHexString() }
    }
    val focusedItemLabel = companionState.focusedPreview?.title.orEmpty()
    val activeViewEngineName = remember(
        detectedPrimaryPage,
        displayProfile,
        settingsState.preferences.singleScreenConsoleConfig.viewEngine,
        settingsState.preferences.dualScreenConsoleConfig.viewEngine,
        settingsState.preferences.singleScreenGamesConfig.viewEngine,
        settingsState.preferences.dualScreenGamesConfig.viewEngine
    ) {
        val isSingle = displayProfile == DebugDisplayProfile.SINGLE_SCREEN
        when (detectedPrimaryPage) {
            DebugStylePageId.PRIMARY_CONSOLE_DECK ->
                (if (isSingle) settingsState.preferences.singleScreenConsoleConfig else settingsState.preferences.dualScreenConsoleConfig).viewEngine.name
            DebugStylePageId.PRIMARY_GAMES_LIBRARY ->
                (if (isSingle) settingsState.preferences.singleScreenGamesConfig else settingsState.preferences.dualScreenGamesConfig).viewEngine.name
            else -> ""
        }
    }

    LaunchedEffect(
        displayProfile,
        settingsState.displayState.activeMode,
        detectedPrimaryPage,
        activeConsoleName,
        focusedItemLabel,
        activeViewEngineName,
        activeConsoleAccentHex
    ) {
        container.debugStyleInspectorController.updateRuntimeContext { ctx ->
            ctx.copy(
                displayProfile = displayProfile,
                displayModeLabel = settingsState.displayState.activeMode.name,
                primaryPageId = detectedPrimaryPage,
                activeConsoleName = activeConsoleName,
                focusedItemLabel = focusedItemLabel,
                activeViewEngine = activeViewEngineName,
                activeConsoleAccentHex = activeConsoleAccentHex
            )
        }
    }

    val primaryEffectiveOverride = remember(debugState, detectedPrimaryPage, displayProfile) {
        debugState.effectiveOverrideFor(detectedPrimaryPage, displayProfile)
    }
    val consoleDebugOverride = remember(debugState, displayProfile) {
        debugState.effectiveOverrideFor(DebugStylePageId.PRIMARY_CONSOLE_DECK, displayProfile)
    }
    val gamesDebugOverride = remember(debugState, displayProfile) {
        debugState.effectiveOverrideFor(DebugStylePageId.PRIMARY_GAMES_LIBRARY, displayProfile)
    }
    val effectiveSettingsState = remember(settingsState, consoleDebugOverride, gamesDebugOverride) {
        val prefs = settingsState.preferences
        val layeredPrefs = prefs.copy(
            singleScreenConsoleConfig = applyDebugLibraryPreview(prefs.singleScreenConsoleConfig, consoleDebugOverride),
            dualScreenConsoleConfig = applyDebugLibraryPreview(prefs.dualScreenConsoleConfig, consoleDebugOverride),
            singleScreenGamesConfig = applyDebugLibraryPreview(prefs.singleScreenGamesConfig, gamesDebugOverride),
            dualScreenGamesConfig = applyDebugLibraryPreview(prefs.dualScreenGamesConfig, gamesDebugOverride)
        )
        if (layeredPrefs == prefs) settingsState else settingsState.copy(preferences = layeredPrefs)
    }

    CompositionLocalProvider(
        LocalConsoleKeyboard provides container.consoleKeyboardController,
        LocalArtworkDebugState provides artworkOverlayState,
        LocalBackdropIdleAtRest provides isBackdropIdleAtRest,
        LocalDebugStyleInspectorController provides container.debugStyleInspectorController
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            PageDebugStyleHost(
                override = primaryEffectiveOverride,
                rulerOptions = debugState.rulerOptions,
                showTargetGuides = debugState.isOpen && debugState.targetScreen == DebugTargetScreen.PRIMARY,
                pageLabel = detectedPrimaryPage.displayName,
                screenBadge = "S1",
                onResolutionMeasured = { resLabel ->
                    container.debugStyleInspectorController.updateRuntimeContext {
                        it.copy(primaryResolutionLabel = resLabel)
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                PrimaryLauncherSurface(
                    shellState = shellState,
                    libraryUiState = libraryState,
                    appsUiState = appsState,
                    rommUiState = rommState,
                    raUiState = raState,
                    downloadsUiState = downloadsState,
                    settingsUiState = effectiveSettingsState,
                    shellActions = shellActions,
                    libraryActions = libraryActions,
                    gameModalActions = gameModalActions,
                    appsActions = appsActions,
                    rommActions = rommActions,
                    raActions = raActions,
                    downloadsActions = downloadsActions,
                    settingsActions = settingsActions,
                    modifier = Modifier.fillMaxSize()
                )
            }
            DeveloperPrimaryScreenOverlays(
                showHud = devOverlayPrefs.showHud,
                showInputFocus = devOverlayPrefs.showInputFocus,
                showDisplayFocus = devOverlayPrefs.showDisplayFocus,
                performanceSnapshot = hudPerfSnapshot,
                inputState = inputDebugState,
                dualScreenState = dualScreenDebugState,
                modifier = Modifier.fillMaxSize()
            )
            DebugStyleInspectorDrawerOverlay(
                hostScreen = DebugTargetScreen.PRIMARY,
                state = debugState,
                controller = container.debugStyleInspectorController,
                isConsoleKeyboardOpen = keyboardState.isOpen,
                onHoldTalkStart = { isAppend ->
                    container.debugVoiceJournalEngine.onHoldStart(
                        isAppend = isAppend,
                        initiatedFromSecondary = false
                    )
                },
                onHoldTalkEnd = { container.debugVoiceJournalEngine.onHoldEnd() },
                onOpenConsoleKeyboardForInlineEditor = {
                    val ed = container.debugStyleInspectorController.uiState.value.inlineEditor
                    if (ed.isOpen) {
                        container.consoleKeyboardController.open(
                            fieldId = "debug_inline_editor",
                            title = ed.title,
                            initialText = ed.text,
                            placeholder = if (ed.isHexColorInput) "#RRGGBB" else "Type note...",
                            onTextChanged = { container.debugStyleInspectorController.updateInlineEditorText(it) },
                            onSubmit = {
                                container.debugStyleInspectorController.updateInlineEditorText(it)
                                container.debugStyleInspectorController.commitInlineEditor()
                            }
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            val stressTestActive by container.stressTestActive.collectAsStateWithLifecycle()
            if (stressTestActive) {
                val stressTestState by container.fullAppStressTestRunner.uiState.collectAsStateWithLifecycle()
                com.kvn92.arcds.ui.components.FullAppStressTestOverlays(
                    state = stressTestState,
                    scorecardScrollEvents = container.fullAppStressTestRunner.scorecardScrollEvents,
                    onDismissScorecard = { container.fullAppStressTestRunner.dismissScorecard() },
                    onExportBundleClick = { container.fullAppStressTestRunner.exportDiagnosticBundleFromScorecard() },
                    onOpenDiagnosticsClick = { container.fullAppStressTestRunner.openDiagnosticsFromScorecard() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun BoundCompanionSurface(
    container: AppContainer,
    modifier: Modifier = Modifier
) {
    val companionState by container.companionViewModel.uiState.collectAsStateWithLifecycle()
    val libraryState by container.libraryViewModel.uiState.collectAsStateWithLifecycle()
    val rommState by container.rommViewModel.uiState.collectAsStateWithLifecycle()
    val raState by container.retroAchievementsViewModel.uiState.collectAsStateWithLifecycle()
    val downloadsState by container.downloadsViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
    val appsState by container.appsViewModel.uiState.collectAsStateWithLifecycle()
    val isBootRevealVisible by container.sessionCoordinator.isBootRevealVisible.collectAsStateWithLifecycle()
    val leftPagesMenuState by container.sessionCoordinator.leftPagesMenuState.collectAsStateWithLifecycle()

    val audioPrefsFlow = remember(container) {
        container.preferencesDataSource.preferencesFlow
            .map { prefs ->
                CompanionAudioPrefs(
                    uiSfxEnabled = prefs.uiSfxEnabled,
                    uiSoundPack = prefs.uiSoundPack,
                    uiSfxVolume = prefs.uiSfxVolume
                )
            }
            .distinctUntilChanged()
    }
    val audioPrefs by audioPrefsFlow.collectAsStateWithLifecycle(initialValue = CompanionAudioPrefs())
    val displayState by container.dualScreenEngine.state.collectAsStateWithLifecycle()
    val keyboardState by container.consoleKeyboardController.state.collectAsStateWithLifecycle()
    val systemStatus by container.systemBridge.systemStatus.collectAsStateWithLifecycle()
    val isDualScreenMode = displayState.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE
    val kbAccent = ConsolePlatformPalette.forHub(companionState.activeHub).primaryAccent
    val effectiveKbSoundPack = if (audioPrefs.uiSfxEnabled) {
        audioPrefs.uiSoundPack
    } else {
        UiSoundPack.MUTED
    }

    val browsingContext = com.kvn92.arcds.ui.screens.CompanionBrowsingContext(
        libraryState = libraryState,
        rommState = rommState,
        raState = raState,
        downloadsState = downloadsState,
        settingsState = settingsState,
        appsState = appsState,
        recentGamesByConsoleId = companionState.recentGamesByConsoleId,
        focusedPreview = companionState.focusedPreview,
        descriptionScrollEvents = container.sessionCoordinator.descriptionScrollEvents
    )

    val browsingActions = remember(container) {
        com.kvn92.arcds.ui.screens.CompanionBrowsingActions(
            onLaunchRecentGame = container.libraryViewModel::launchGameFromMenu,
            onSelectRaFilter = container.retroAchievementsViewModel::setChecklistFilter,
            onTogglePinRaAchievement = container.retroAchievementsViewModel::togglePinAchievement,
            onRefreshRaChecklist = container.retroAchievementsViewModel::refreshActiveChecklist,
            onToggleDownloadItem = container.downloadsViewModel::togglePauseResumeOrRetry,
            onCancelDownloadItem = container.downloadsViewModel::cancelItem,
            onCarouselPreviewFocusChanged = container.settingsViewModel::jumpCarouselPreview,
            onCarouselPreviewSpinFeedback = container.settingsViewModel::fireCarouselPreviewSpinFeedback
        )
    }

    val activeGameActions = remember(container) {
        com.kvn92.arcds.ui.screens.CompanionActiveGameActions(
            onSelectTab = container.companionViewModel::selectActiveGameTab,
            onSelectRaFilter = container.companionViewModel::setActiveGameRaFilter,
            onTogglePinRaAchievement = container.companionViewModel::togglePinActiveGameAchievement,
            onRefreshRaChecklist = container.companionViewModel::refreshActiveGameChecklist,
            onToggleStopwatchPause = container.companionViewModel::toggleStopwatchPause,
            onResetStopwatch = container.companionViewModel::resetStopwatch,
            onStartCountdownPreset = container.companionViewModel::startCountdownPreset,
            onToggleCountdownPause = container.companionViewModel::toggleCountdownPause,
            onResetCountdown = container.companionViewModel::resetCountdown,
            onDismissCountdownAlarm = container.companionViewModel::dismissCountdownAlarm,
            onCloseRunningEmulator = container.companionViewModel::closeRunningEmulatorViaShizuku,
            onSleepCompanion = container.companionViewModel::sleepCompanionScreen
        )
    }

    val appDrawerActions = remember(container) {
        com.kvn92.arcds.ui.screens.CompanionAppDrawerActions(
            onOpen = { container.sessionCoordinator.openAppDrawer() },
            onDismiss = { container.sessionCoordinator.closeAppDrawer(silent = false) },
            onToggleInlineSearch = {
                val active = container.sessionCoordinator.appDrawerState.value.isInlineSearchActive
                container.sessionCoordinator.setAppDrawerInlineSearchActive(!active)
            },
            onInlineSearchQueryChange = container.sessionCoordinator::updateAppDrawerInlineSearchQuery,
            onAppClick = container.appsViewModel::onAppTapped,
            onAppLongPress = container.appsViewModel::openAppActionMenuAt,
            onSelectCategory = container.appsViewModel::selectCategory,
            onSelectAlphabetBucket = container.appsViewModel::selectAlphabetBucket,
            onRefreshClick = container.appsViewModel::refreshFromMenu
        )
    }

    val showCompanionDisplayOverlay = settingsState.preferences.developerOverlayDisplayFocusEnabled
    val companionDualScreenDebugState = if (showCompanionDisplayOverlay) {
        container.developerTelemetryHub.dualScreenDebugState.collectAsStateWithLifecycle().value
    } else {
        null
    }

    val isBackdropIdleAtRest by container.sessionCoordinator.isBackdropIdleAtRest.collectAsStateWithLifecycle()
    val debugState by container.debugStyleInspectorController.uiState.collectAsStateWithLifecycle()
    val displayProfile = if (isDualScreenMode) DebugDisplayProfile.DUAL_SCREEN else DebugDisplayProfile.SINGLE_SCREEN
    val detectedSecondaryPage = remember(
        companionState.surfaceMode,
        companionState.activeHub,
        libraryState.isInDetailView
    ) {
        detectCompanionDebugPage(
            surfaceMode = companionState.surfaceMode,
            activeHub = companionState.activeHub,
            libraryInDetail = libraryState.isInDetailView
        )
    }

    LaunchedEffect(detectedSecondaryPage) {
        container.debugStyleInspectorController.updateRuntimeContext {
            it.copy(secondaryPageId = detectedSecondaryPage)
        }
    }

    val secondaryEffectiveOverride = remember(debugState, detectedSecondaryPage, displayProfile) {
        debugState.effectiveOverrideFor(detectedSecondaryPage, displayProfile)
    }

    CompositionLocalProvider(
        LocalConsoleKeyboard provides container.consoleKeyboardController,
        com.kvn92.arcds.ui.components.LocalIsDualScreenMode provides isDualScreenMode,
        LocalBackdropIdleAtRest provides isBackdropIdleAtRest,
        LocalDebugStyleInspectorController provides container.debugStyleInspectorController
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            PageDebugStyleHost(
                override = secondaryEffectiveOverride,
                rulerOptions = debugState.rulerOptions,
                showTargetGuides = debugState.isOpen && debugState.targetScreen == DebugTargetScreen.SECONDARY,
                pageLabel = detectedSecondaryPage.displayName,
                screenBadge = "S2",
                onResolutionMeasured = { resLabel ->
                    container.debugStyleInspectorController.updateRuntimeContext {
                        it.copy(secondaryResolutionLabel = resLabel)
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                CompanionScreen(
                    uiState = companionState,
                    animatedBackground = settingsState.preferences.animatedBackground,
                    leftPagesMenuState = leftPagesMenuState,
                    browsingContext = browsingContext,
                    browsingActions = browsingActions,
                    activeGameActions = activeGameActions,
                    appDrawerActions = appDrawerActions,
                    isBootRevealVisible = isBootRevealVisible,
                    onBootRevealFinished = container.sessionCoordinator::finishBootReveal,
                    onWakeCompanion = container.companionViewModel::wakeCompanionScreen,
                    onSleepCompanion = container.companionViewModel::sleepCompanionScreen,
                    onCloseRunningEmulator = container.companionViewModel::closeRunningEmulatorViaShizuku,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isDualScreenMode && keyboardState.isOpen) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (debugState.inlineEditor.isOpen) {
                        DebugInlineEditBar(
                            editor = debugState.inlineEditor,
                            accentColor = kbAccent,
                            onTextChange = { container.debugStyleInspectorController.updateInlineEditorText(it) },
                            onSave = {
                                container.debugStyleInspectorController.commitInlineEditor()
                                container.consoleKeyboardController.closeKeepingText()
                            },
                            onCancel = {
                                container.debugStyleInspectorController.dismissInlineEditor()
                                container.consoleKeyboardController.closeKeepingText()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    ConsoleControllerKeyboardPanel(
                        state = keyboardState,
                        controller = container.consoleKeyboardController,
                        accentColor = kbAccent,
                        compact = true,
                        fullScreen = true,
                        uiSoundPack = effectiveKbSoundPack,
                        uiSfxVolume = audioPrefs.uiSfxVolume,
                        systemVolumeStep = systemStatus.mediaVolumeStep,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
            if (!keyboardState.isOpen) {
                DebugStyleInspectorDrawerOverlay(
                    hostScreen = DebugTargetScreen.SECONDARY,
                    state = debugState,
                    controller = container.debugStyleInspectorController,
                    isConsoleKeyboardOpen = false,
                    onHoldTalkStart = { isAppend ->
                        container.debugVoiceJournalEngine.onHoldStart(
                            isAppend = isAppend,
                            initiatedFromSecondary = true
                        )
                    },
                    onHoldTalkEnd = { container.debugVoiceJournalEngine.onHoldEnd() },
                    onOpenConsoleKeyboardForInlineEditor = {
                        val ed = container.debugStyleInspectorController.uiState.value.inlineEditor
                        if (ed.isOpen) {
                            container.consoleKeyboardController.open(
                                fieldId = "debug_inline_editor",
                                title = ed.title,
                                initialText = ed.text,
                                placeholder = if (ed.isHexColorInput) "#RRGGBB" else "Type note...",
                                onTextChanged = { container.debugStyleInspectorController.updateInlineEditorText(it) },
                                onSubmit = {
                                    container.debugStyleInspectorController.updateInlineEditorText(it)
                                    container.debugStyleInspectorController.commitInlineEditor()
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            DeveloperCompanionDisplayOverlay(
                showDisplayFocus = showCompanionDisplayOverlay,
                dualScreenState = companionDualScreenDebugState,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun detectPrimaryDebugPage(
    activeHub: LauncherHub,
    isQuickPanelOpen: Boolean,
    isLeftPagesMenuOpen: Boolean,
    isSingleScreenAppDrawerOpen: Boolean,
    isSearchOpen: Boolean,
    isWhatsNewOpen: Boolean,
    isPermissionsOpen: Boolean,
    libraryInDetail: Boolean,
    settingsState: com.kvn92.arcds.viewmodel.SettingsUiState
): DebugStylePageId = when {
    isPermissionsOpen -> DebugStylePageId.PRIMARY_PERMISSIONS_MODAL
    isSearchOpen -> DebugStylePageId.PRIMARY_SEARCH_OVERLAY
    isQuickPanelOpen -> DebugStylePageId.PRIMARY_QUICK_PANEL
    isLeftPagesMenuOpen -> DebugStylePageId.PRIMARY_LEFT_PAGES_MENU
    isSingleScreenAppDrawerOpen -> DebugStylePageId.PRIMARY_APPS_DRAWER
    isWhatsNewOpen -> DebugStylePageId.PRIMARY_GAME_DETAIL_MODAL
    else -> when (activeHub) {
        LauncherHub.LIBRARY ->
            if (libraryInDetail) DebugStylePageId.PRIMARY_GAMES_LIBRARY else DebugStylePageId.PRIMARY_CONSOLE_DECK
        LauncherHub.ROMM -> DebugStylePageId.PRIMARY_ROMM_HUB
        LauncherHub.RETRO_ACHIEVEMENTS -> DebugStylePageId.PRIMARY_RA_HUB
        LauncherHub.DOWNLOADS -> DebugStylePageId.PRIMARY_DOWNLOADS_HUB
        LauncherHub.SETTINGS -> when {
            settingsState.unifiedScreenStudio.isOpen -> DebugStylePageId.SETTINGS_SCREEN_STUDIO
            settingsState.libraryCustomizationHub.isOpen || settingsState.carouselCustomizer.isOpen ->
                DebugStylePageId.SETTINGS_CUSTOMIZATION_HUB
            settingsState.showEmulatorDialog || settingsState.showCustomEmulatorDialog ||
                settingsState.appPickerConsoleId != null -> DebugStylePageId.SETTINGS_EMULATOR_PROFILES
            settingsState.showScreenRoutingModal -> DebugStylePageId.SETTINGS_SCREEN_ROUTING
            settingsState.showRommDialog || settingsState.showRaDialog ||
                settingsState.showSteamGridKeyDialog -> DebugStylePageId.SETTINGS_CREDENTIALS
            settingsState.showShizukuGuide -> DebugStylePageId.SETTINGS_SHIZUKU_GUIDE
            else -> DebugStylePageId.SETTINGS_MAIN
        }
    }
}

private fun detectCompanionDebugPage(
    surfaceMode: CompanionSurfaceMode,
    activeHub: LauncherHub,
    libraryInDetail: Boolean
): DebugStylePageId = when (surfaceMode) {
    CompanionSurfaceMode.APP_DRAWER -> DebugStylePageId.COMPANION_APP_DRAWER
    CompanionSurfaceMode.ACTIVE_GAME_COMPANION,
    CompanionSurfaceMode.SLEEP_CURTAIN -> DebugStylePageId.COMPANION_ACTIVE_GAME
    CompanionSurfaceMode.BROWSING_HUB,
    CompanionSurfaceMode.STEP_ASIDE -> when (activeHub) {
        LauncherHub.LIBRARY ->
            if (libraryInDetail) DebugStylePageId.COMPANION_BROWSE_GAME else DebugStylePageId.COMPANION_BROWSE_CONSOLE
        LauncherHub.ROMM,
        LauncherHub.RETRO_ACHIEVEMENTS,
        LauncherHub.DOWNLOADS,
        LauncherHub.SETTINGS -> DebugStylePageId.COMPANION_HUB_PREVIEW
    }
}
