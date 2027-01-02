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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kvn92.arcds.core.di.AppContainer
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.ui.components.ArtworkDebugOverlayState
import com.kvn92.arcds.ui.components.ConsoleControllerKeyboardPanel
import com.kvn92.arcds.ui.components.DeveloperCompanionDisplayOverlay
import com.kvn92.arcds.ui.components.DeveloperPrimaryScreenOverlays
import com.kvn92.arcds.ui.components.LocalArtworkDebugState
import com.kvn92.arcds.ui.components.LocalBackdropIdleAtRest
import com.kvn92.arcds.ui.components.LocalConsoleKeyboard
import com.kvn92.arcds.ui.screens.CompanionScreen
import com.kvn92.arcds.ui.screens.PrimaryAppsActions
import com.kvn92.arcds.ui.screens.PrimaryDownloadsActions
import com.kvn92.arcds.ui.screens.PrimaryGameModalActions
import com.kvn92.arcds.ui.screens.PrimaryLauncherSurface
import com.kvn92.arcds.ui.screens.PrimaryLibraryActions
import com.kvn92.arcds.ui.screens.PrimaryRaActions
import com.kvn92.arcds.ui.screens.PrimaryRommActions
import com.kvn92.arcds.ui.screens.PrimaryShellActions
import com.kvn92.arcds.ui.screens.PrimaryShellState
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.ButtonGlyphStyle
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.FloatingPromptOrder
import com.kvn92.arcds.data.model.UiSoundPack
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal data class RootThemePreferences(
    val themePack: ConsoleThemePack = ConsoleThemePack.DARK,
    val swapFaceButtons: Boolean = false,
    val reduceMotion: Boolean = false,
    val buttonGlyphStyle: ButtonGlyphStyle = ButtonGlyphStyle.AYN,
    val batterySaverMode: Boolean = false,
    val consoleLogoVariant: ConsoleLogoVariant = ConsoleLogoVariant.AUTO,
    val performanceConfig: com.kvn92.arcds.core.system.EffectiveOptimizationConfig =
        com.kvn92.arcds.core.system.EffectiveOptimizationConfig(),
    val directVideosOnlyLowRam: Boolean = false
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
    val onboardingState by container.sessionCoordinator.onboardingState.collectAsStateWithLifecycle()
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

    val livePrefsSnapshot by remember(container) {
        container.preferencesDataSource.preferencesFlow
    }.collectAsStateWithLifecycle(initialValue = com.kvn92.arcds.data.local.LauncherPreferences())

    val libraryState by container.libraryViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState = if (secondaryViewModelsReady || activeHub == LauncherHub.SETTINGS || isQuickPanelOpen || onboardingState.isOpen) {
        container.settingsViewModel.uiState.collectAsStateWithLifecycle().value
    } else {
        com.kvn92.arcds.viewmodel.SettingsUiState(preferences = livePrefsSnapshot)
    }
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
    val pendingShizukuReturnClose = if (secondaryViewModelsReady) {
        container.shizukuController.pendingReturnClose.collectAsStateWithLifecycle().value
    } else {
        null
    }
    val shizukuRebootReminder = if (secondaryViewModelsReady) {
        container.shizukuController.rebootReminder.collectAsStateWithLifecycle().value
    } else {
        null
    }

    val shellActions = remember(container) {
        PrimaryShellActions(
            onActivatePermission = container.sessionCoordinator::requestPermissionAction,
            onDismissPermissionsChecklist = container.sessionCoordinator::dismissPermissionsChecklist,
            onboardingActions = com.kvn92.arcds.ui.components.OnboardingWizardActions(
                onJumpToStep = container.sessionCoordinator::jumpToOnboardingStep,
                onFocusRow = container.sessionCoordinator::setOnboardingFocusedRow,
                onConfirmRow = container.sessionCoordinator::confirmOnboardingRow,
                onStepDelta = { step, rowIdx, forward ->
                    container.settingsViewModel.handleOnboardingStepDelta(step, rowIdx, forward)
                },
                onPreviousStep = container.sessionCoordinator::retreatOnboardingStep,
                onContinueOrFinish = container.sessionCoordinator::advanceOnboardingStep,
                onSkip = { container.sessionCoordinator.completeOnboardingWizard(skipped = true) },
                onActivatePermission = container.sessionCoordinator::requestPermissionAction,
                onShizukuAutoGrantAll = { container.settingsViewModel.autoGrantPermissionsViaShizuku() },
                onToggleAutoScrapeOnFinish = container.sessionCoordinator::toggleOnboardingAutoScrapeOnFinish,
                onSettingsEvent = container.settingsViewModel::onEvent
            ),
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
                container.settingsViewModel.openBluetoothSettingsOrRequestPermission()
            },
            onToggleMute = { container.systemBridge.toggleMediaMute() },
            onToggleAutoBrightness = { container.systemBridge.toggleAutoBrightness() },
            onToggleHaptics = { container.settingsViewModel.toggleHaptics() },
            onToggleDevShowAllConsoles = { container.settingsViewModel.toggleDevShowAllConsoles() },
            onToggleMenuSounds = { container.settingsViewModel.toggleMenuSoundsQuick() },
            onToggleSwapScreens = { container.settingsViewModel.toggleSwapDisplays() },
            onBrightnessChange = { container.systemBridge.setBrightnessFraction(it) },
            onRequestBrightnessPermission = { container.systemBridge.openWriteSettingsPermission() },
            onVolumeChange = { container.systemBridge.setMediaVolumeFraction(it) },
            onOpenSystemSettings = { container.systemBridge.openSystemSettings() },
            onFloatingPromptAction = { button ->
                FloatingPromptOrder.commandForSlot(button)?.let { cmd ->
                    container.sessionCoordinator.dispatchCommand(cmd)
                }
            },
            whatsNewScrollEvents = container.sessionCoordinator.whatsNewScrollEvents,
            whatsNewCommandEvents = container.sessionCoordinator.whatsNewCommandEvents,
            pagesMenuSoundEvents = container.sessionCoordinator.pagesMenuSoundEvents,
            descriptionScrollEvents = container.sessionCoordinator.descriptionScrollEvents,
            onShizukuAutoGrantAll = { container.settingsViewModel.autoGrantPermissionsViaShizuku() },
            onCancelShizukuReturnClose = {
                container.shizukuController.cancelPendingReturnAutoClose(notifyUser = true)
            },
            onOpenShizukuFromRebootReminder = {
                container.shizukuController.dismissRebootReminder()
                container.settingsViewModel.openShizukuApp()
            },
            onDismissShizukuRebootReminder = { container.shizukuController.dismissRebootReminder() },
            onStepQuickView = { forward ->
                val hub = container.sessionCoordinator.activeHub.value
                val inDetail = when (hub) {
                    LauncherHub.LIBRARY -> container.libraryViewModel.uiState.value.isInDetailView
                    LauncherHub.ROMM -> container.rommViewModel.uiState.value.isInDetailView
                    else -> false
                }
                if (inDetail) {
                    container.settingsViewModel.cycleGamesViewMode(forward)
                } else {
                    container.settingsViewModel.cycleConsoleViewMode(forward)
                }
            },
            onStepQuickDensity = { forward ->
                val hub = container.sessionCoordinator.activeHub.value
                val inDetail = when (hub) {
                    LauncherHub.LIBRARY -> container.libraryViewModel.uiState.value.isInDetailView
                    LauncherHub.ROMM -> container.rommViewModel.uiState.value.isInDetailView
                    else -> false
                }
                if (inDetail) {
                    container.settingsViewModel.cycleGamesDensity(forward)
                } else {
                    container.settingsViewModel.cycleConsoleDensity(forward)
                }
            },
            onStepQuickTheme = { forward ->
                container.settingsViewModel.cycleThemePack(forward)
            },
            onStepQuickSort = { forward ->
                when (container.sessionCoordinator.activeHub.value) {
                    LauncherHub.LIBRARY -> {
                        if (container.libraryViewModel.uiState.value.isInDetailView) {
                            container.libraryViewModel.cycleSort(forward)
                        } else {
                            container.settingsViewModel.cycleConsoleSortOrder(forward)
                        }
                    }
                    LauncherHub.ROMM -> {
                        if (container.rommViewModel.uiState.value.isInDetailView) {
                            container.rommViewModel.cycleSort(forward)
                        } else {
                            container.settingsViewModel.cycleConsoleSortOrder(forward)
                        }
                    }
                    else -> Unit
                }
            },
            onSyncQuickPanelContext = container.sessionCoordinator::updateQuickPanelLibraryContext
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
            onBack = { container.libraryViewModel.onBack() },
            onCycleSort = { container.libraryViewModel.cycleSort() },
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
            onCloseRunningEmulator = container.libraryViewModel::closeRunningEmulatorFromMenu,
            onBrowseLaunchBoxMedia = container.libraryViewModel::openLaunchBoxMediaPicker,
            onDismissLaunchBoxPicker = container.libraryViewModel::dismissLaunchBoxMediaPicker,
            onApplyLaunchBoxSlot = container.libraryViewModel::applyLaunchBoxSingleSlot,
            onApplyLaunchBoxAll = container.libraryViewModel::applyLaunchBoxAllMedia,
            onSyncLaunchBoxForPicker = container.libraryViewModel::syncLaunchBoxForPicker,
            launchBoxPickerCommands = container.libraryViewModel.launchBoxPickerCommands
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
            onBack = { container.rommViewModel.onBack() },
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
        shizukuRebootReminder = shizukuRebootReminder,
        onboardingState = onboardingState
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
    val isGamesCarouselActive = (
        (activeHub == com.kvn92.arcds.data.model.LauncherHub.LIBRARY &&
            libraryState.isInDetailView &&
            (settingsState.preferences.gamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.CAROUSEL ||
                (settingsState.preferences.gamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF &&
                    libraryState.pulledOutGameId != null))) ||
            (activeHub == com.kvn92.arcds.data.model.LauncherHub.ROMM &&
                rommState.isInDetailView &&
                (settingsState.preferences.gamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.CAROUSEL ||
                    (settingsState.preferences.gamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF &&
                        rommState.pulledOutGameId != null)))
        )
    val latestIsGamesCarouselActive by androidx.compose.runtime.rememberUpdatedState(isGamesCarouselActive)
    androidx.compose.runtime.DisposableEffect(container) {
        container.sessionCoordinator.is3dBoxCarouselActiveProvider = { latestIsGamesCarouselActive }
        onDispose {
            container.sessionCoordinator.is3dBoxCarouselActiveProvider = { false }
            container.sessionCoordinator.set3dBoxRotatedFromFront(false)
        }
    }
    val box3dInspectionState = remember(container) {
        com.kvn92.arcds.ui.components.Box3DInspectionState(
            rightStickVectorFlow = container.inputRouter.rightStickVector,
            resetPulseFlow = container.sessionCoordinator.box3dResetPulse,
            onRotatedStateChanged = container.sessionCoordinator::set3dBoxRotatedFromFront,
            onDetentHaptic = { container.haptics.tick() },
            triggerZoomVectorFlow = container.inputRouter.triggerZoomVector
        )
    }

    val stressTestActive by container.stressTestActive.collectAsStateWithLifecycle()
    val isScorecardModalOpen by remember(container, stressTestActive) {
        if (stressTestActive) {
            container.fullAppStressTestRunner.uiState
                .map { it.showScorecardModal }
                .distinctUntilChanged()
        } else {
            kotlinx.coroutines.flow.flowOf(false)
        }
    }.collectAsStateWithLifecycle(initialValue = false)

    CompositionLocalProvider(
        LocalConsoleKeyboard provides container.consoleKeyboardController,
        LocalArtworkDebugState provides artworkOverlayState,
        LocalBackdropIdleAtRest provides isBackdropIdleAtRest,
        com.kvn92.arcds.ui.components.LocalBackdropForcePaused provides (stressTestActive && isScorecardModalOpen),
        com.kvn92.arcds.ui.components.LocalBox3DInspectionState provides box3dInspectionState
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            PrimaryLauncherSurface(
                shellState = shellState,
                libraryUiState = libraryState,
                appsUiState = appsState,
                rommUiState = rommState,
                raUiState = raState,
                downloadsUiState = downloadsState,
                settingsUiState = settingsState,
                shellActions = shellActions,
                libraryActions = libraryActions,
                gameModalActions = gameModalActions,
                appsActions = appsActions,
                rommActions = rommActions,
                raActions = raActions,
                downloadsActions = downloadsActions,
                onSettingsEvent = container.settingsViewModel::onEvent,
                settingsSubPageCommands = container.settingsViewModel.subPageCommands,
                modifier = Modifier.fillMaxSize()
            )
            DeveloperPrimaryScreenOverlays(
                showHud = devOverlayPrefs.showHud,
                showInputFocus = devOverlayPrefs.showInputFocus,
                showDisplayFocus = devOverlayPrefs.showDisplayFocus,
                performanceSnapshot = hudPerfSnapshot,
                inputState = inputDebugState,
                dualScreenState = dualScreenDebugState,
                modifier = Modifier.fillMaxSize()
            )
            if (stressTestActive) {
                val stressTestState by container.fullAppStressTestRunner.uiState.collectAsStateWithLifecycle()
                val scorecardTabIndex by container.fullAppStressTestRunner.scorecardTabIndex.collectAsStateWithLifecycle()
                com.kvn92.arcds.ui.components.FullAppStressTestOverlays(
                    state = stressTestState,
                    scorecardScrollEvents = container.fullAppStressTestRunner.scorecardScrollEvents,
                    activeScorecardTab = scorecardTabIndex,
                    onSelectScorecardTab = { container.fullAppStressTestRunner.selectScorecardTab(it) },
                    onDismissScorecard = { container.fullAppStressTestRunner.dismissScorecard() },
                    onExportBundleClick = { container.fullAppStressTestRunner.exportDiagnosticBundleFromScorecard() },
                    onOpenDiagnosticsClick = { container.fullAppStressTestRunner.openDiagnosticsFromScorecard() },
                    onRetestWorstPhaseClick = { container.fullAppStressTestRunner.retestWorstPhase() },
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
    val onboardingState by container.sessionCoordinator.onboardingState.collectAsStateWithLifecycle()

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
            onCancelDownloadItem = container.downloadsViewModel::cancelItem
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
    val stressTestActive by container.stressTestActive.collectAsStateWithLifecycle()
    val isScorecardModalOpen by remember(container, stressTestActive) {
        if (stressTestActive) {
            container.fullAppStressTestRunner.uiState
                .map { it.showScorecardModal }
                .distinctUntilChanged()
        } else {
            kotlinx.coroutines.flow.flowOf(false)
        }
    }.collectAsStateWithLifecycle(initialValue = false)

    CompositionLocalProvider(
        LocalConsoleKeyboard provides container.consoleKeyboardController,
        com.kvn92.arcds.ui.components.LocalIsDualScreenMode provides isDualScreenMode,
        LocalBackdropIdleAtRest provides isBackdropIdleAtRest,
        com.kvn92.arcds.ui.components.LocalBackdropForcePaused provides (stressTestActive && isScorecardModalOpen)
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            CompanionScreen(
                uiState = companionState,
                animatedBackground = settingsState.preferences.animatedBackground,
                backgroundMotion = settingsState.preferences.backgroundMotionMode,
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
                onboardingState = onboardingState,
                modifier = Modifier.fillMaxSize()
            )
            val companionKeyboardSoundPlayer = remember {
                com.kvn92.arcds.ui.audio.ConsoleUiSoundPlayer()
            }
            androidx.compose.runtime.DisposableEffect(Unit) {
                onDispose { companionKeyboardSoundPlayer.release() }
            }
            if (isDualScreenMode && keyboardState.isOpen) {
                ConsoleControllerKeyboardPanel(
                    state = keyboardState,
                    controller = container.consoleKeyboardController,
                    accentColor = kbAccent,
                    compact = true,
                    fullScreen = true,
                    uiSoundPack = effectiveKbSoundPack,
                    uiSfxVolume = audioPrefs.uiSfxVolume,
                    systemVolumeStep = systemStatus.mediaVolumeStep,
                    sharedSoundPlayer = companionKeyboardSoundPlayer,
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
