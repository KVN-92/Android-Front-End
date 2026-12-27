package com.kvn92.androidfrontend

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kvn92.androidfrontend.core.di.AppContainer
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.ui.components.ConsoleControllerKeyboardPanel
import com.kvn92.androidfrontend.ui.components.LocalConsoleKeyboard
import com.kvn92.androidfrontend.ui.screens.CompanionScreen
import com.kvn92.androidfrontend.ui.screens.PrimaryLauncherSurface
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette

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
    val leftBladeTab by container.sessionCoordinator.leftBladeTab.collectAsStateWithLifecycle()
    val leftBladePageFocus by container.sessionCoordinator.leftBladePageFocusedIndex.collectAsStateWithLifecycle()
    val quickPanelFocus by container.sessionCoordinator.quickPanelFocusedIndex.collectAsStateWithLifecycle()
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

    val libraryState by container.libraryViewModel.uiState.collectAsStateWithLifecycle()
    val appsState by container.appsViewModel.uiState.collectAsStateWithLifecycle()
    val rommState by container.rommViewModel.uiState.collectAsStateWithLifecycle()
    val raState by container.retroAchievementsViewModel.uiState.collectAsStateWithLifecycle()
    val downloadsState by container.downloadsViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
    val companionState by container.companionViewModel.uiState.collectAsStateWithLifecycle()

    CompositionLocalProvider(LocalConsoleKeyboard provides container.consoleKeyboardController) {
        PrimaryLauncherSurface(
            activeHub = activeHub,
            systemStatus = systemStatus,
            isQuickPanelOpen = isQuickPanelOpen,
            leftBladeTab = leftBladeTab,
            leftBladePageFocusedIndex = leftBladePageFocus,
            quickPanelFocusedIndex = quickPanelFocus,
            whatsNewDigest = whatsNewDigest,
            whatsNewTab = whatsNewTab,
            whatsNewHistoryIndex = whatsNewHistoryIndex,
            whatsNewLightboxIndex = whatsNewLightboxIndex,
            isPermissionsChecklistOpen = isPermissionsChecklistOpen,
            permissionsChecklistIsFirstRun = permissionsChecklistIsFirstRun,
            permissionsChecklistFocusedIndex = permissionsChecklistFocus,
            onActivatePermission = container.sessionCoordinator::requestPermissionAction,
            onDismissPermissionsChecklist = container.sessionCoordinator::dismissPermissionsChecklist,
            launchIgnition = launchIgnition,
            statusBanner = statusBanner,
            libraryUiState = libraryState,
            appsUiState = appsState,
            rommUiState = rommState,
            raUiState = raState,
            downloadsUiState = downloadsState,
            settingsUiState = settingsState,
            controllerActivityPulse = controllerActivityPulse,
            isSingleScreenMode = settingsState.displayState.activeMode == ActiveScreenMode.SINGLE_LANDSCAPE,
            isSearchOverlayOpen = companionState.isSearchOverlayOpen,
            searchQuery = companionState.searchQuery,
            searchResults = companionState.searchResults,
            searchOverlayFocusedIndex = searchOverlayFocusedIndex,
            searchKeyboardPulse = searchKeyboardPulse,
            keyboardState = keyboardState,
            consoleKeyboardController = container.consoleKeyboardController,
            onSearchQueryChange = container.companionViewModel::updateSearchQuery,
            onSelectSearchResult = container.companionViewModel::activateSearchResult,
            onDismissSearchOverlay = container.companionViewModel::closeSearchOverlay,
            onOpenSearch = container.sessionCoordinator::requestOpenSearch,
            onSelectHub = container.sessionCoordinator::selectHub,
            onSelectLeftBladeTab = container.sessionCoordinator::setLeftBladeTab,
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
                if (!systemStatus.hasBluetoothPermission) {
                    container.sessionCoordinator.requestPermissionAction(
                        com.kvn92.androidfrontend.data.model.LauncherPermissionId.BLUETOOTH_CONNECT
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
            onLibraryConsoleClick = container.libraryViewModel::onConsoleTapped,
            onLibraryDeckItemClick = container.libraryViewModel::onDeckItemTapped,
            onLibraryContinueGameClick = container.libraryViewModel::onContinueGameTapped,
            onLibrarySurpriseMeClick = container.libraryViewModel::surpriseMe,
            onLibrarySmartCollectionClick = container.libraryViewModel::onSmartCollectionTapped,
            onLibraryCustomCollectionClick = container.libraryViewModel::onCustomCollectionTapped,
            onLibraryCreateCollectionClick = container.libraryViewModel::openCreateCollectionDialog,
            onLibraryCreateCollection = container.libraryViewModel::createCollection,
            onLibraryDismissCreateCollection = container.libraryViewModel::dismissCreateCollectionDialog,
            onLibraryCreateCollectionDraftChange = container.libraryViewModel::setCreateCollectionDraftName,
            onLibraryCreateCollectionKeyboardDone = container.libraryViewModel::onCreateCollectionKeyboardDone,
            onLibraryManageCollectionDraftChange = container.libraryViewModel::setManageCollectionDraftName,
            onLibraryManageCollectionSave = container.libraryViewModel::renameCustomCollection,
            onLibraryManageCollectionDelete = container.libraryViewModel::deleteCustomCollection,
            onLibraryManageCollectionDismiss = container.libraryViewModel::dismissManageCollectionDialog,
            onLibraryManageCollectionKeyboardDone = container.libraryViewModel::onManageCollectionKeyboardDone,
            onGameCreateCollectionCyclePreset = container.libraryViewModel::cycleCreateCollectionPreset,
            onGameCreateCollectionTogglePin = container.libraryViewModel::toggleCreateCollectionPinToFront,
            onLibraryToggleCollectionPin = container.libraryViewModel::toggleCollectionPinned,
            onLibraryDeleteCollection = container.libraryViewModel::deleteCustomCollection,
            onLibraryGameClick = container.libraryViewModel::onGameTapped,
            onLibraryCollectionAppClick = container.libraryViewModel::onCollectionAppTapped,
            onLibrarySelectAlphabetBucket = container.libraryViewModel::selectAlphabetBucket,
            onLibraryBack = container.libraryViewModel::closeDetailView,
            onLibraryCycleSort = container.libraryViewModel::cycleSort,
            onLibraryCycleFilter = container.libraryViewModel::cycleFilter,
            onLibraryToggleBatchMode = container.libraryViewModel::toggleBatchMode,
            onLibraryBatchHide = container.libraryViewModel::batchSetHidden,
            onLibraryBatchSetPlayStatus = container.libraryViewModel::batchSetPlayStatus,
            onLibraryBatchScrapeArt = container.libraryViewModel::batchScrapeArtwork,
            onLibraryBatchAddToCollection = container.libraryViewModel::batchAddToCollection,
            onGameMenuLaunch = container.libraryViewModel::launchGameFromMenu,
            onGameMenuChooseDisc = container.libraryViewModel::openDiscPicker,
            onGameMenuToggleFavorite = container.libraryViewModel::toggleFavorite,
            onGameMenuSetPlayStatus = container.libraryViewModel::setGamePlayStatus,
            onGameMenuSetEmulatorOverride = container.libraryViewModel::setGameEmulatorOverride,
            onGameMenuToggleCollection = container.libraryViewModel::toggleGameInCollection,
            onGameMenuScrapeArt = container.libraryViewModel::scrapeArtworkForSingleGame,
            onGameMenuAttachGuide = container.libraryViewModel::requestPickGuideForGame,
            onGameMenuPickLocalArt = container.libraryViewModel::requestPickLocalArtwork,
            onGameMenuPickVideoSnap = container.libraryViewModel::requestPickVideoSnap,
            onGameMenuResetCustomMedia = container.libraryViewModel::resetCustomMedia,
            onGameMenuSaveTitle = container.libraryViewModel::setGameCustomTitle,
            onGameMenuSaveRaId = container.libraryViewModel::setGameRaIdOverride,
            onGameMenuSaveNotes = container.libraryViewModel::setGameNotes,
            onGameMenuToggleHidden = container.libraryViewModel::setGameHidden,
            onGameMenuDismiss = container.libraryViewModel::dismissGameActionMenu,
            onGameDrawerSelectTab = container.libraryViewModel::selectGameDrawerTab,
            onGameOpenTextEdit = container.libraryViewModel::openGameTextEditSheet,
            onGameDismissTextEdit = container.libraryViewModel::dismissGameTextEditSheet,
            onGameTextEditDraftChange = container.libraryViewModel::setGameTextEditDraft,
            onGameTextEditKeyboardDone = container.libraryViewModel::onTextEditKeyboardDone,
            onDiscSelected = container.libraryViewModel::launchSpecificDisc,
            onDiscPickerDismiss = container.libraryViewModel::dismissDiscPicker,
            onLaunchErrorRetry = container.libraryViewModel::retryFailedLaunch,
            onLaunchErrorOpenApp = container.libraryViewModel::openFailedEmulatorAppDirectly,
            onLaunchErrorChangeEmulator = container.libraryViewModel::changeEmulatorForFailedLaunch,
            onLaunchErrorDismiss = container.libraryViewModel::dismissLaunchError,
            onLibraryOpenSupportedFiles = container.libraryViewModel::openSupportedGameFilesUrl,
            onNonRaWarningSwitchAndPlay = container.libraryViewModel::confirmSwitchToRecommendedRaAndPlay,
            onNonRaWarningGetRecommended = container.libraryViewModel::openGetRecommendedRaEmulator,
            onNonRaWarningPlayAnyway = container.libraryViewModel::confirmPlayAnywayNonRa,
            onNonRaWarningToggleSkip = container.libraryViewModel::toggleNonRaWarningSkipForGame,
            onNonRaWarningCancel = container.libraryViewModel::dismissNonRaLaunchWarning,
            onAppsItemClick = container.appsViewModel::onAppTapped,
            onAppsSelectCategory = container.appsViewModel::selectCategory,
            onAppsSelectAlphabetBucket = container.appsViewModel::selectAlphabetBucket,
            onAppsLaunchFromMenu = container.appsViewModel::launchFromMenu,
            onAppsLaunchOnScreen = container.appsViewModel::launchFromMenuOnScreen,
            onAppsSetPreferredScreen = container.appsViewModel::setAppPreferredScreen,
            onAppsTogglePinToHome = container.appsViewModel::togglePinnedToHome,
            onAppsToggleInCollection = container.appsViewModel::toggleAppInCollection,
            onAppsDismissMenu = container.appsViewModel::dismissAppActionMenu,
            onAppsDrawerSelectTab = container.appsViewModel::selectAppDrawerTab,
            onAppsRefresh = container.appsViewModel::refreshFromMenu,
            onRommSyncClick = container.rommViewModel::syncLibrary,
            onRommGameClick = container.rommViewModel::onGameTapped,
            onRommDeckItemClick = container.rommViewModel::onDeckItemTapped,
            onRommBack = container.rommViewModel::closeDetailView,
            onRommCycleSort = container.rommViewModel::cycleSort,
            onRommCycleFilter = container.rommViewModel::cycleInstallFilter,
            onRommSelectSystemFilter = container.rommViewModel::selectSystemFilter,
            onRommToggleBatchMode = container.rommViewModel::toggleBatchMode,
            onRommToggleSelectAll = container.rommViewModel::toggleSelectAllVisible,
            onRommDownloadSelectedBatch = container.rommViewModel::downloadSelectedBatch,
            onRommSelectAlphabetBucket = container.rommViewModel::selectAlphabetBucket,
            onRommOpenSettings = container.rommViewModel::openSettings,
            onRommOpenDownloads = container.rommViewModel::openDownloads,
            onRommLoginFocusSlotChange = container.rommViewModel::setRommLoginSlot,
            onRommAuthModeChange = container.rommViewModel::setRommLoginAuthMode,
            onRaRefreshClick = container.retroAchievementsViewModel::refreshProfile,
            onRaOpenSettings = container.retroAchievementsViewModel::openSettings,
            onRaLoginFocusSlotChange = container.retroAchievementsViewModel::setLoginFocusSlot,
            onRaOpenGameChecklist = container.retroAchievementsViewModel::openGameChecklistAt,
            onRaCloseGameChecklist = container.retroAchievementsViewModel::closeGameChecklist,
            onRaSelectTab = container.retroAchievementsViewModel::selectTab,
            onRaSelectChecklistFilter = container.retroAchievementsViewModel::setChecklistFilter,
            onRaRefreshChecklist = container.retroAchievementsViewModel::refreshActiveChecklist,
            onRaTogglePinAchievement = container.retroAchievementsViewModel::togglePinAchievement,
            onRaPlayLocalGame = container.retroAchievementsViewModel::launchMatchedLocalGame,
            onRaOpenGuideForGame = container.retroAchievementsViewModel::openGuideForRaGame,
            onDownloadsSelectCategory = container.downloadsViewModel::selectCategory,
            onDownloadsToggleItem = container.downloadsViewModel::togglePauseResumeOrRetry,
            onDownloadsCancelItem = container.downloadsViewModel::cancelItem,
            onDownloadsPauseAll = container.downloadsViewModel::pauseAll,
            onDownloadsResumeAll = container.downloadsViewModel::resumeAll,
            onDownloadsClearFinished = container.downloadsViewModel::clearFinished,
            onDownloadsOpenRomm = container.downloadsViewModel::openRomm,
            onDownloadsTriggerAppUpdate = container.downloadsViewModel::triggerAppUpdate,
            onDownloadsOpenWhatsNew = container.downloadsViewModel::openWhatsNew,
            onDownloadsStartArtworkScrape = container.downloadsViewModel::startArtworkScrape,
            onDownloadsCancelArtworkQueue = container.downloadsViewModel::cancelArtworkQueue,
            onDownloadsOpenSettings = container.downloadsViewModel::openSettings,
            onFloatingPromptAction = { button ->
                val cmd = when (button.trim().uppercase()) {
                    "A" -> com.kvn92.androidfrontend.core.input.ControllerCommand.CONFIRM
                    "B" -> com.kvn92.androidfrontend.core.input.ControllerCommand.BACK
                    "X" -> com.kvn92.androidfrontend.core.input.ControllerCommand.ACTION_X
                    "Y" -> com.kvn92.androidfrontend.core.input.ControllerCommand.ACTION_Y
                    "LB/RB" -> com.kvn92.androidfrontend.core.input.ControllerCommand.NEXT_HUB
                    "LT/RT" -> com.kvn92.androidfrontend.core.input.ControllerCommand.TRIGGER_R2
                    "L3" -> com.kvn92.androidfrontend.core.input.ControllerCommand.LEFT_STICK_CLICK
                    "START" -> com.kvn92.androidfrontend.core.input.ControllerCommand.TOGGLE_QUICK_PANEL
                    else -> null
                }
                if (cmd != null) {
                    container.sessionCoordinator.dispatchCommand(cmd)
                }
            },
            onSettingsRowClick = container.settingsViewModel::activateRow,
            onSettingsSelectCategory = container.settingsViewModel::selectCategory,
            onSettingsStepRow = container.settingsViewModel::stepRow,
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
            onSaveScreenScraperConfig = container.settingsViewModel::saveScreenScraperConfig,
            onDismissScreenScraperDialog = container.settingsViewModel::dismissScreenScraperDialog,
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
            onAddSaveFolder = container.settingsViewModel::requestAddSaveFolder,
            onRemoveSaveFolder = container.settingsViewModel::removeSaveFolder,
            onToggleBundleSavesWithBackup = container.settingsViewModel::toggleBundleSavesWithBackup,
            onExportSaveSnapshot = container.settingsViewModel::requestExportSaveSnapshot,
            onRestoreSaveSnapshot = container.settingsViewModel::requestRestoreSaveSnapshot,
            onDismissSaveFoldersModal = container.settingsViewModel::dismissSaveFoldersModal,
            onPickCustomWallpaper = container.settingsViewModel::requestPickCustomWallpaper,
            onClearCustomWallpaper = container.settingsViewModel::clearCustomWallpaper,
            onDismissWallpaperModal = container.settingsViewModel::dismissWallpaperModal,
            onDismissCreditsModal = container.settingsViewModel::dismissCreditsModal,
            onLibraryPrioritizeVisibleCovers = container.libraryViewModel::prioritizeVisibleCovers,
            onRommPrioritizeVisibleCovers = container.rommViewModel::prioritizeVisibleCovers,
            onRommCheckHighResCached = container.rommViewModel::isHighResCoverCached,
            onCopyDeveloperLogEntry = container.settingsViewModel::copyDeveloperLogEntry,
            onCopyAllDeveloperLogs = container.settingsViewModel::copyAllDeveloperLogs,
            onCopyPerformanceReport = container.settingsViewModel::copyPerformanceReport,
            onExportDeveloperLogs = container.settingsViewModel::exportDeveloperLogs,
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
            settingsSubPageCommands = container.settingsViewModel.subPageCommands,
            whatsNewScrollEvents = container.sessionCoordinator.whatsNewScrollEvents,
            onSettingsSubPageHapticTick = container.settingsViewModel::triggerSubPageHapticTick,
            onSettingsSubPageHapticConfirm = container.settingsViewModel::triggerSubPageHapticConfirm,
            onSettingsSubPageHapticBoundary = container.settingsViewModel::triggerSubPageHapticBoundary,
            modifier = modifier
        )
    }
}

@Composable
fun BoundCompanionSurface(
    container: AppContainer,
    modifier: Modifier = Modifier
) {
    val companionState by container.companionViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
    val displayState by container.dualScreenEngine.state.collectAsStateWithLifecycle()
    val keyboardState by container.consoleKeyboardController.state.collectAsStateWithLifecycle()
    val systemStatus by container.systemBridge.systemStatus.collectAsStateWithLifecycle()
    val isDualScreenMode = displayState.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE
    val kbAccent = ConsolePlatformPalette.forHub(companionState.activeHub).primaryAccent
    val effectiveKbSoundPack = if (settingsState.preferences.uiSfxEnabled) {
        settingsState.preferences.uiSoundPack
    } else {
        com.kvn92.androidfrontend.data.model.UiSoundPack.MUTED
    }

    CompositionLocalProvider(LocalConsoleKeyboard provides container.consoleKeyboardController) {
        Box(modifier = modifier.fillMaxSize()) {
            CompanionScreen(
                uiState = companionState,
                animatedBackground = settingsState.preferences.animatedBackground,
                onWakeCompanion = container.companionViewModel::wakeCompanionScreen,
                modifier = Modifier.fillMaxSize()
            )
            if (isDualScreenMode && keyboardState.isOpen) {
                ConsoleControllerKeyboardPanel(
                    state = keyboardState,
                    controller = container.consoleKeyboardController,
                    accentColor = kbAccent,
                    compact = true,
                    fullScreen = true,
                    uiSoundPack = effectiveKbSoundPack,
                    uiSfxVolume = settingsState.preferences.uiSfxVolume,
                    systemVolumeStep = systemStatus.mediaVolumeStep,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
