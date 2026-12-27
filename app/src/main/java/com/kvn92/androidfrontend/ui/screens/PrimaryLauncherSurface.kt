package com.kvn92.androidfrontend.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.system.ReleaseSummaryDigest
import com.kvn92.androidfrontend.core.system.EmulatorOptimizationMode
import com.kvn92.androidfrontend.viewmodel.WhatsNewTab
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.ActionDrawerTab
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.CompanionTrophyFilter
import com.kvn92.androidfrontend.data.model.DiscEntry
import com.kvn92.androidfrontend.data.model.FloatingPromptMode
import com.kvn92.androidfrontend.data.model.FloatingPromptOrder
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.GameTextEditField
import com.kvn92.androidfrontend.data.model.LaunchIgnitionState
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LauncherPermissionId
import com.kvn92.androidfrontend.data.model.LeftBladeTab
import com.kvn92.androidfrontend.data.model.LibraryLandingSection
import com.kvn92.androidfrontend.data.model.LocalArtSlot
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.data.model.SettingsPaneFocus
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.data.model.TrophyRoomTab
import com.kvn92.androidfrontend.ui.audio.ConsoleUiSoundPlayer
import com.kvn92.androidfrontend.ui.components.AppActionMenuDialog
import com.kvn92.androidfrontend.ui.components.ConsoleControllerKeyboardPanel
import com.kvn92.androidfrontend.ui.components.ConsolePlateShapes
import com.kvn92.androidfrontend.ui.components.AtmosphericBackdrop
import com.kvn92.androidfrontend.ui.components.ConsoleFloatingPromptBar
import com.kvn92.androidfrontend.ui.components.CreateCollectionDialog
import com.kvn92.androidfrontend.ui.components.DiscPickerDialog
import com.kvn92.androidfrontend.ui.components.GameActionMenuDialog
import com.kvn92.androidfrontend.ui.components.GameLaunchErrorDialog
import com.kvn92.androidfrontend.ui.components.IdleGameHudFormatter
import com.kvn92.androidfrontend.ui.components.IdleGameSpotlightHud
import com.kvn92.androidfrontend.ui.components.LaunchIgnitionOverlay
import com.kvn92.androidfrontend.ui.components.LeftBladeOverlay
import com.kvn92.androidfrontend.ui.components.ManageCollectionDialog
import com.kvn92.androidfrontend.ui.components.NonRaLaunchWarningDialog
import com.kvn92.androidfrontend.ui.components.PermissionsSetupOverlay
import com.kvn92.androidfrontend.ui.components.SearchOverlayDialog
import com.kvn92.androidfrontend.ui.components.WhatsNewDialog
import com.kvn92.androidfrontend.ui.components.consoleClickable
import kotlinx.coroutines.delay
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.AppsPaneFocus
import com.kvn92.androidfrontend.viewmodel.AppsUiState
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardController
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardState
import com.kvn92.androidfrontend.viewmodel.DownloadsCategory
import com.kvn92.androidfrontend.viewmodel.DownloadsPaneFocus
import com.kvn92.androidfrontend.viewmodel.DownloadsUiState
import com.kvn92.androidfrontend.viewmodel.EmulatorFilterTab
import com.kvn92.androidfrontend.viewmodel.EmulatorOptionUi
import com.kvn92.androidfrontend.viewmodel.LibraryUiState
import com.kvn92.androidfrontend.viewmodel.RetroAchievementsUiState
import com.kvn92.androidfrontend.viewmodel.RommUiState
import com.kvn92.androidfrontend.viewmodel.ServiceLoginFocusSlot
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsUiState

@Composable
fun PrimaryLauncherSurface(
    activeHub: LauncherHub,
    systemStatus: SystemStatusSnapshot,
    isQuickPanelOpen: Boolean,
    leftBladeTab: LeftBladeTab,
    leftBladePageFocusedIndex: Int,
    quickPanelFocusedIndex: Int,
    whatsNewDigest: ReleaseSummaryDigest?,
    whatsNewTab: WhatsNewTab = WhatsNewTab.SUMMARY,
    whatsNewHistoryIndex: Int = 0,
    whatsNewLightboxIndex: Int? = null,
    statusBanner: String?,
    libraryUiState: LibraryUiState,
    appsUiState: AppsUiState,
    rommUiState: RommUiState,
    raUiState: RetroAchievementsUiState,
    downloadsUiState: DownloadsUiState,
    settingsUiState: SettingsUiState,
    controllerActivityPulse: Long = 0L,
    isSingleScreenMode: Boolean = true,
    isPermissionsChecklistOpen: Boolean = false,
    permissionsChecklistIsFirstRun: Boolean = false,
    permissionsChecklistFocusedIndex: Int = 0,
    onActivatePermission: (LauncherPermissionId) -> Unit = {},
    onDismissPermissionsChecklist: () -> Unit = {},
    launchIgnition: LaunchIgnitionState? = null,
    isSearchOverlayOpen: Boolean = false,
    searchQuery: String = "",
    searchResults: List<SearchResultItem> = emptyList(),
    searchOverlayFocusedIndex: Int = 0,
    searchKeyboardPulse: Long = 0L,
    keyboardState: ConsoleKeyboardState = ConsoleKeyboardState(),
    consoleKeyboardController: ConsoleKeyboardController? = null,
    onSearchQueryChange: (String) -> Unit = {},
    onSelectSearchResult: (SearchResultItem) -> Unit = {},
    onDismissSearchOverlay: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onSelectHub: (LauncherHub) -> Unit,
    onSelectLeftBladeTab: (LeftBladeTab) -> Unit,
    onOpenQuickPanel: () -> Unit,
    onDismissQuickPanel: () -> Unit,
    onToggleAppsFilter: () -> Unit,
    onSelectWhatsNewTab: (WhatsNewTab) -> Unit = {},
    onSelectWhatsNewHistoryIndex: (Int) -> Unit = {},
    onOpenWhatsNewLightbox: (Int) -> Unit = {},
    onCloseWhatsNewLightbox: () -> Unit = {},
    onStepWhatsNewLightbox: (Int) -> Unit = {},
    onDismissWhatsNew: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onToggleMute: () -> Unit = {},
    onToggleAutoBrightness: () -> Unit = {},
    onToggleHaptics: () -> Unit = {},
    onToggleMenuSounds: () -> Unit = {},
    onToggleSwapScreens: () -> Unit = {},
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightnessPermission: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onLibraryConsoleClick: (Int) -> Unit,
    onLibraryDeckItemClick: (Int) -> Unit = {},
    onLibraryContinueGameClick: (Int) -> Unit = {},
    onLibrarySurpriseMeClick: () -> Unit = {},
    onLibrarySmartCollectionClick: (SmartCollectionType) -> Unit = {},
    onLibraryCustomCollectionClick: (Int) -> Unit = {},
    onLibraryCreateCollectionClick: () -> Unit = {},
    onLibraryCreateCollection: (name: String, pinToHome: Boolean) -> Unit = { _, _ -> },
    onLibraryDismissCreateCollection: () -> Unit = {},
    onLibraryCreateCollectionDraftChange: (String) -> Unit = {},
    onLibraryCreateCollectionKeyboardDone: () -> Unit = {},
    onLibraryManageCollectionDraftChange: (String) -> Unit = {},
    onLibraryManageCollectionSave: (String, String) -> Unit = { _, _ -> },
    onLibraryManageCollectionDelete: (String) -> Unit = {},
    onLibraryManageCollectionDismiss: () -> Unit = {},
    onLibraryManageCollectionKeyboardDone: () -> Unit = {},
    onGameCreateCollectionCyclePreset: (Int) -> Unit = {},
    onGameCreateCollectionTogglePin: () -> Unit = {},
    onLibraryToggleCollectionPin: (String) -> Unit = {},
    onLibraryDeleteCollection: (String) -> Unit = {},
    onLibraryGameClick: (Int) -> Unit,
    onLibraryCollectionAppClick: (Int) -> Unit = {},
    onLibrarySelectAlphabetBucket: (Char) -> Unit = {},
    onLibraryBack: () -> Unit,
    onLibraryCycleSort: () -> Unit = {},
    onLibraryCycleFilter: () -> Unit = {},
    onLibraryToggleBatchMode: () -> Unit = {},
    onLibraryBatchHide: (Boolean) -> Unit = {},
    onLibraryBatchSetPlayStatus: (GamePlayStatus) -> Unit = {},
    onLibraryBatchScrapeArt: () -> Unit = {},
    onLibraryBatchAddToCollection: (String) -> Unit = {},
    onGameMenuLaunch: (GameItem) -> Unit = {},
    onGameMenuChooseDisc: (GameItem) -> Unit = {},
    onGameMenuToggleFavorite: (GameItem) -> Unit = {},
    onGameMenuSetPlayStatus: (gameId: String, status: GamePlayStatus) -> Unit = { _, _ -> },
    onGameMenuSetEmulatorOverride: (gameId: String, profileId: String?, core: String?) -> Unit = { _, _, _ -> },
    onGameMenuToggleCollection: (collectionId: String, gameId: String) -> Unit = { _, _ -> },
    onGameMenuScrapeArt: (GameItem) -> Unit = {},
    onGameMenuAttachGuide: (String) -> Unit = {},
    onGameMenuPickLocalArt: (String, LocalArtSlot) -> Unit = { _, _ -> },
    onGameMenuPickVideoSnap: (String) -> Unit = {},
    onGameMenuResetCustomMedia: (String) -> Unit = {},
    onGameMenuSaveTitle: (gameId: String, title: String) -> Unit = { _, _ -> },
    onGameMenuSaveRaId: (gameId: String, raId: String) -> Unit = { _, _ -> },
    onGameMenuSaveNotes: (gameId: String, notes: String) -> Unit = { _, _ -> },
    onGameMenuToggleHidden: (gameId: String, hidden: Boolean) -> Unit = { _, _ -> },
    onGameMenuDismiss: () -> Unit = {},
    onGameDrawerSelectTab: (ActionDrawerTab) -> Unit = {},
    onGameOpenTextEdit: (GameTextEditField) -> Unit = {},
    onGameDismissTextEdit: () -> Unit = {},
    onGameTextEditDraftChange: (String) -> Unit = {},
    onGameTextEditKeyboardDone: () -> Unit = {},
    onDiscSelected: (GameItem, DiscEntry) -> Unit = { _, _ -> },
    onDiscPickerDismiss: () -> Unit = {},
    onLaunchErrorRetry: () -> Unit = {},
    onLaunchErrorOpenApp: () -> Unit = {},
    onLaunchErrorChangeEmulator: () -> Unit = {},
    onLaunchErrorDismiss: () -> Unit = {},
    onLibraryOpenSupportedFiles: (String) -> Unit = {},
    onNonRaWarningSwitchAndPlay: () -> Unit = {},
    onNonRaWarningGetRecommended: () -> Unit = {},
    onNonRaWarningPlayAnyway: () -> Unit = {},
    onNonRaWarningToggleSkip: () -> Unit = {},
    onNonRaWarningCancel: () -> Unit = {},
    onAppsItemClick: (Int) -> Unit,
    onAppsSelectCategory: (AppsFilter, Boolean) -> Unit = { _, _ -> },
    onAppsSelectAlphabetBucket: (Char) -> Unit = {},
    onAppsLaunchFromMenu: (InstalledAppInfo) -> Unit = {},
    onAppsLaunchOnScreen: (InstalledAppInfo, AppLaunchScreen) -> Unit = { app, _ -> onAppsLaunchFromMenu(app) },
    onAppsSetPreferredScreen: (InstalledAppInfo, PreferredAppScreen) -> Unit = { _, _ -> },
    onAppsTogglePinToHome: (InstalledAppInfo) -> Unit = {},
    onAppsToggleInCollection: (collectionId: String, packageName: String) -> Unit = { _, _ -> },
    onAppsDismissMenu: () -> Unit = {},
    onAppsDrawerSelectTab: (ActionDrawerTab) -> Unit = {},
    onAppsRefresh: () -> Unit = {},
    onRommSyncClick: () -> Unit = {},
    onRommGameClick: (Int) -> Unit = {},
    onRommDeckItemClick: (Int) -> Unit = {},
    onRommBack: () -> Unit = {},
    onRommCycleSort: () -> Unit = {},
    onRommCycleFilter: () -> Unit = {},
    onRommSelectSystemFilter: (String?) -> Unit = {},
    onRommToggleBatchMode: () -> Unit = {},
    onRommToggleSelectAll: () -> Unit = {},
    onRommDownloadSelectedBatch: () -> Unit = {},
    onRommSelectAlphabetBucket: (Char) -> Unit = {},
    onRommOpenSettings: () -> Unit = {},
    onRommOpenDownloads: () -> Unit = {},
    onRommLoginFocusSlotChange: (com.kvn92.androidfrontend.viewmodel.RommLoginSlot) -> Unit = {},
    onRommAuthModeChange: (com.kvn92.androidfrontend.data.model.RommAuthMode) -> Unit = {},
    onRaRefreshClick: () -> Unit = {},
    onRaOpenSettings: () -> Unit = {},
    onRaLoginFocusSlotChange: (ServiceLoginFocusSlot) -> Unit = {},
    onRaOpenGameChecklist: (Int) -> Unit = {},
    onRaCloseGameChecklist: () -> Unit = {},
    onRaSelectTab: (TrophyRoomTab) -> Unit = {},
    onRaSelectChecklistFilter: (CompanionTrophyFilter) -> Unit = {},
    onRaRefreshChecklist: () -> Unit = {},
    onRaTogglePinAchievement: (String, String) -> Unit = { _, _ -> },
    onRaPlayLocalGame: (String) -> Unit = {},
    onRaOpenGuideForGame: (String) -> Unit = {},
    onDownloadsSelectCategory: (DownloadsCategory, Boolean) -> Unit = { _, _ -> },
    onDownloadsToggleItem: (String) -> Unit = {},
    onDownloadsCancelItem: (String) -> Unit = {},
    onDownloadsPauseAll: () -> Unit = {},
    onDownloadsResumeAll: () -> Unit = {},
    onDownloadsClearFinished: () -> Unit = {},
    onDownloadsOpenRomm: () -> Unit = {},
    onDownloadsTriggerAppUpdate: () -> Unit = {},
    onDownloadsOpenWhatsNew: () -> Unit = {},
    onDownloadsStartArtworkScrape: (ScrapeQueueMode) -> Unit = {},
    onDownloadsCancelArtworkQueue: () -> Unit = {},
    onDownloadsOpenSettings: () -> Unit = {},
    onFloatingPromptAction: (String) -> Unit = {},
    onSettingsRowClick: (SettingsRow) -> Unit,
    onSettingsSelectCategory: (SettingsCategory, Boolean) -> Unit = { _, _ -> },
    onSettingsStepRow: (SettingsRow, Boolean) -> Unit = { _, _ -> },
    onResetCustomFolder: (SettingsRow) -> Unit = {},
    onConfirmFolderReset: () -> Unit = {},
    onDismissFolderReset: () -> Unit = {},
    onCycleEmulator: (String) -> Unit,
    onCycleEmulatorDirection: (String, Boolean) -> Unit = { consoleId, _ -> onCycleEmulator(consoleId) },
    onSelectEmulatorFilterTab: (EmulatorFilterTab) -> Unit = {},
    onDismissEmulatorDialog: () -> Unit,
    onOpenCustomEmulatorDialog: () -> Unit = {},
    onDismissCustomEmulatorDialog: () -> Unit = {},
    onSaveCustomEmulator: (String, String, String, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteCustomEmulator: (String) -> Unit = {},
    onSaveScreenScraperConfig: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onDismissScreenScraperDialog: () -> Unit = {},
    onSaveSteamGridKey: (String) -> Unit,
    onDismissSteamGridKeyDialog: () -> Unit,
    onSaveRommConfig: (String, String, String, String, com.kvn92.androidfrontend.data.model.RommAuthMode) -> Unit,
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
    onLibraryPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    onRommPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    onRommCheckHighResCached: (String?) -> Boolean = { false },
    onDismissCreditsModal: () -> Unit = {},
    onCopyDeveloperLogEntry: (com.kvn92.androidfrontend.data.model.DeveloperLogEntry) -> Unit = {},
    onCopyAllDeveloperLogs: () -> Unit = {},
    onCopyPerformanceReport: () -> Unit = {},
    onExportDeveloperLogs: () -> Unit = {},
    onClearDeveloperLogs: () -> Unit = {},
    onDismissDeveloperLogsModal: () -> Unit = {},
    onFocusEmulatorConsole: (Int, Boolean) -> Unit = { _, _ -> },
    onSelectEmulatorProfile: (String, String) -> Unit = { _, _ -> },
    onOptimizeEmulatorMode: (EmulatorOptimizationMode) -> Unit = {},
    onRefreshObtainiumPack: () -> Unit = {},
    onGetEmulatorOption: (EmulatorOptionUi) -> Unit = {},
    onGetRetroArch: () -> Unit = {},
    onRemoveCustomEmulator: (String, String) -> Unit = { _, _ -> },
    onOpenAppPickerForConsole: (String) -> Unit = {},
    onDismissAppPicker: () -> Unit = {},
    onAssignInstalledAppAsEmulator: (String, InstalledAppInfo) -> Unit = { _, _ -> },
    settingsSubPageCommands: SharedFlow<ControllerCommand> = remember { MutableSharedFlow() },
    whatsNewScrollEvents: SharedFlow<Int>? = null,
    onSettingsSubPageHapticTick: () -> Unit = {},
    onSettingsSubPageHapticConfirm: () -> Unit = {},
    onSettingsSubPageHapticBoundary: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var visualLibraryDeckIndex by remember { mutableStateOf<Int?>(null) }
    var visualRommDeckIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(activeHub, libraryUiState.focusedIndex, libraryUiState.isInDetailView) {
        visualLibraryDeckIndex = null
    }
    LaunchedEffect(activeHub, rommUiState.deckFocusedIndex, rommUiState.isInDetailView) {
        visualRommDeckIndex = null
    }
    val (activeArtUrl, activeStyle) = resolveActiveAtmosphere(
        activeHub = activeHub,
        libraryUiState = libraryUiState,
        rommUiState = rommUiState,
        raUiState = raUiState,
        downloadsUiState = downloadsUiState,
        visualLibraryDeckIndex = visualLibraryDeckIndex,
        visualRommDeckIndex = visualRommDeckIndex
    )

    val effectiveUiSoundPack = if (settingsUiState.preferences.uiSfxEnabled) {
        settingsUiState.preferences.uiSoundPack
    } else {
        com.kvn92.androidfrontend.data.model.UiSoundPack.MUTED
    }
    val soundPlayer = remember { ConsoleUiSoundPlayer() }
    LaunchedEffect(
        effectiveUiSoundPack,
        settingsUiState.preferences.uiSfxVolume,
        systemStatus.mediaVolumeStep
    ) {
        soundPlayer.configure(
            pack = effectiveUiSoundPack,
            volume = settingsUiState.preferences.uiSfxVolume,
            systemVolumeStep = systemStatus.mediaVolumeStep
        )
    }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    var previousHubOrdinal by remember { mutableIntStateOf(activeHub.ordinal) }
    var previousQuickPanelOpen by remember { mutableStateOf(isQuickPanelOpen) }
    var previousBladeTab by remember { mutableStateOf(leftBladeTab) }
    var previousGameDrawerOpen by remember { mutableStateOf(libraryUiState.actionMenuGame != null) }
    var previousGameDrawerTab by remember { mutableStateOf(libraryUiState.actionDrawerTab) }
    var previousAppDrawerOpen by remember { mutableStateOf(appsUiState.actionMenuApp != null) }
    var previousAppDrawerTab by remember { mutableStateOf(appsUiState.actionDrawerTab) }
    var previousWhatsNewOpen by remember { mutableStateOf(whatsNewDigest != null) }
    var previousLibraryDetailKey by remember {
        mutableStateOf(
            libraryUiState.selectedConsole?.id
                ?: libraryUiState.selectedSmartCollection?.id
                ?: libraryUiState.selectedCustomCollection?.id
        )
    }
    var previousRommDetailKey by remember {
        mutableStateOf(
            when {
                rommUiState.selectedConsole != null -> "console:${rommUiState.selectedConsole.id}"
                rommUiState.isViewingAllFolder -> "all"
                else -> null
            }
        )
    }

    val focusKey = when {
        libraryUiState.launchError != null -> "launcherr:${libraryUiState.launchError.focusedActionIndex}"
        isPermissionsChecklistOpen -> "perms:$permissionsChecklistFocusedIndex"
        isSearchOverlayOpen -> "search:$searchOverlayFocusedIndex"
        libraryUiState.manageCollectionTarget != null -> "mgcol:${libraryUiState.manageCollectionFocusedRow}"
        libraryUiState.activeTextEditField != null -> "txtedit:${libraryUiState.textEditFocusedSlot}"
        libraryUiState.showCreateCollectionDialog -> "newcol:${libraryUiState.createCollectionFocusedRow}:${libraryUiState.createCollectionPresetIndex}"
        libraryUiState.discPickerGame != null -> "disc:${libraryUiState.discPickerFocusedIndex}"
        libraryUiState.actionMenuGame != null -> "gdrawer:${libraryUiState.actionDrawerTab.name}:${libraryUiState.actionDrawerFocusedIndex}"
        appsUiState.actionMenuApp != null -> "adrawer:${appsUiState.actionDrawerTab.name}:${appsUiState.actionMenuFocusedIndex}"
        isQuickPanelOpen -> "blade:${leftBladeTab.name}:${if (leftBladeTab == LeftBladeTab.PAGES) leftBladePageFocusedIndex else quickPanelFocusedIndex}"
        activeHub == LauncherHub.LIBRARY -> "lib:${libraryUiState.selectedConsole?.id}:${libraryUiState.selectedSmartCollection?.id}:${libraryUiState.selectedCustomCollection?.id}:${libraryUiState.focusedIndex}:${libraryUiState.alphabetBar.isFocused}"
        activeHub == LauncherHub.APPS -> "apps:${appsUiState.paneFocus.name}:${appsUiState.activeFilter}:${appsUiState.focusedIndex}:${appsUiState.alphabetBar.isFocused}"
        activeHub == LauncherHub.ROMM -> "romm:${rommUiState.isInDetailView}:${rommUiState.selectedConsole?.id}:${rommUiState.deckFocusedIndex}:${rommUiState.focusedIndex}:${rommUiState.alphabetBar.isFocused}"
        activeHub == LauncherHub.RETRO_ACHIEVEMENTS -> "ra:${raUiState.selectedGame?.gameId}:${raUiState.focusedIndex}:${raUiState.checklistFilter.name}:${raUiState.checklistFocusedIndex}"
        activeHub == LauncherHub.DOWNLOADS -> "dl:${downloadsUiState.paneFocus.name}:${downloadsUiState.selectedCategory.name}:${downloadsUiState.focusedIndex}"
        activeHub == LauncherHub.SETTINGS -> "set:${settingsUiState.paneFocus.name}:${settingsUiState.selectedCategory.name}:${settingsUiState.focusedIndex}:${settingsUiState.emulatorDialogFocusedIndex}:${settingsUiState.emulatorPaneFocus.name}:${settingsUiState.emulatorCoreFocusedIndex}"
        else -> ""
    }
    var previousFocusKey by remember { mutableStateOf(focusKey) }
    var previousPermissionsOpen by remember { mutableStateOf(isPermissionsChecklistOpen) }

    LaunchedEffect(launchIgnition?.startedAtMs) {
        if (launchIgnition != null) {
            soundPlayer.playLaunchIgnition()
        }
    }
    LaunchedEffect(activeHub) {
        if (activeHub.ordinal != previousHubOrdinal) {
            soundPlayer.playSwoosh(rising = activeHub.ordinal > previousHubOrdinal)
            previousHubOrdinal = activeHub.ordinal
        }
    }
    LaunchedEffect(isQuickPanelOpen) {
        if (isQuickPanelOpen != previousQuickPanelOpen) {
            soundPlayer.playSwoosh(rising = isQuickPanelOpen)
            previousQuickPanelOpen = isQuickPanelOpen
        }
    }
    LaunchedEffect(libraryUiState.actionMenuGame != null) {
        val open = libraryUiState.actionMenuGame != null
        if (open != previousGameDrawerOpen) {
            soundPlayer.playSwoosh(rising = open)
            previousGameDrawerOpen = open
        }
    }
    LaunchedEffect(libraryUiState.actionDrawerTab) {
        if (libraryUiState.actionDrawerTab != previousGameDrawerTab) {
            if (libraryUiState.actionMenuGame != null) {
                soundPlayer.playSwoosh(rising = libraryUiState.actionDrawerTab == ActionDrawerTab.DETAILS)
            }
            previousGameDrawerTab = libraryUiState.actionDrawerTab
        }
    }
    LaunchedEffect(appsUiState.actionMenuApp != null) {
        val open = appsUiState.actionMenuApp != null
        if (open != previousAppDrawerOpen) {
            soundPlayer.playSwoosh(rising = open)
            previousAppDrawerOpen = open
        }
    }
    LaunchedEffect(appsUiState.actionDrawerTab) {
        if (appsUiState.actionDrawerTab != previousAppDrawerTab) {
            if (appsUiState.actionMenuApp != null) {
                soundPlayer.playSwoosh(rising = appsUiState.actionDrawerTab == ActionDrawerTab.DETAILS)
            }
            previousAppDrawerTab = appsUiState.actionDrawerTab
        }
    }
    LaunchedEffect(isPermissionsChecklistOpen) {
        if (isPermissionsChecklistOpen != previousPermissionsOpen) {
            soundPlayer.playSwoosh(rising = isPermissionsChecklistOpen)
            previousPermissionsOpen = isPermissionsChecklistOpen
        }
    }
    LaunchedEffect(leftBladeTab) {
        if (leftBladeTab != previousBladeTab) {
            if (isQuickPanelOpen) {
                soundPlayer.playSwoosh(rising = leftBladeTab == LeftBladeTab.QUICK_SETTINGS)
            }
            previousBladeTab = leftBladeTab
        }
    }
    LaunchedEffect(whatsNewDigest != null) {
        val open = whatsNewDigest != null
        if (open != previousWhatsNewOpen) {
            if (open) soundPlayer.playConfirm() else soundPlayer.playBack()
            previousWhatsNewOpen = open
        }
    }
    LaunchedEffect(
        libraryUiState.selectedConsole?.id,
        libraryUiState.selectedSmartCollection?.id,
        libraryUiState.selectedCustomCollection?.id
    ) {
        val currentId = libraryUiState.selectedConsole?.id
            ?: libraryUiState.selectedSmartCollection?.id
            ?: libraryUiState.selectedCustomCollection?.id
        if (currentId != previousLibraryDetailKey) {
            if (currentId != null) soundPlayer.playConfirm() else soundPlayer.playBack()
            previousLibraryDetailKey = currentId
        }
    }
    LaunchedEffect(rommUiState.selectedConsole?.id, rommUiState.isViewingAllFolder) {
        val currentId = when {
            rommUiState.selectedConsole != null -> "console:${rommUiState.selectedConsole.id}"
            rommUiState.isViewingAllFolder -> "all"
            else -> null
        }
        if (currentId != previousRommDetailKey) {
            if (currentId != null) soundPlayer.playConfirm() else soundPlayer.playBack()
            previousRommDetailKey = currentId
        }
    }
    LaunchedEffect(focusKey) {
        if (focusKey != previousFocusKey) {
            val sameSurface = focusKey.substringBefore(':') == previousFocusKey.substringBefore(':')
            if (sameSurface) {
                soundPlayer.playTick()
            }
            previousFocusKey = focusKey
        }
    }

    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val isRightDrawerOpen = libraryUiState.actionMenuGame != null || appsUiState.actionMenuApp != null
    val blurActive = !reduceMotion &&
        (isQuickPanelOpen || isRightDrawerOpen) &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val backdropScrimAlpha = if (blurActive) 0.50f else 0.72f
    val contentBlurModifier = if (blurActive) Modifier.blur(8.dp) else Modifier
    val hasModalOpen = isQuickPanelOpen ||
        isPermissionsChecklistOpen ||
        isSearchOverlayOpen ||
        whatsNewDigest != null ||
        libraryUiState.actionMenuGame != null ||
        appsUiState.actionMenuApp != null ||
        libraryUiState.discPickerGame != null ||
        libraryUiState.showCreateCollectionDialog ||
        libraryUiState.manageCollectionTarget != null ||
        (isSingleScreenMode && keyboardState.isOpen) ||
        libraryUiState.launchError != null ||
        libraryUiState.nonRaLaunchWarning != null ||
        settingsUiState.hasOpenModal ||
        launchIgnition != null

    val promptMode = settingsUiState.preferences.floatingPromptMode
    var isTouchMode by remember { mutableStateOf(false) }
    var lastHandledControllerPulse by remember { mutableLongStateOf(controllerActivityPulse) }
    var promptsIdleVisible by remember { mutableStateOf(false) }
    var topHudIdleVisible by remember { mutableStateOf(false) }

    val isInGameGridFolder =
        (activeHub == LauncherHub.LIBRARY && libraryUiState.isInDetailView) ||
            (activeHub == LauncherHub.ROMM && rommUiState.isInDetailView)

    LaunchedEffect(controllerActivityPulse) {
        if (controllerActivityPulse != lastHandledControllerPulse) {
            lastHandledControllerPulse = controllerActivityPulse
            if (isTouchMode) {
                isTouchMode = false
            }
        }
    }

    LaunchedEffect(
        promptMode,
        controllerActivityPulse,
        isTouchMode,
        activeHub,
        hasModalOpen,
        settingsUiState.paneFocus,
        libraryUiState.isInDetailView,
        libraryUiState.landingSection,
        rommUiState.isInDetailView,
        raUiState.selectedGame?.gameId,
        appsUiState.paneFocus,
        downloadsUiState.paneFocus,
        downloadsUiState.selectedCategory
    ) {
        if (!promptMode.enabled || hasModalOpen || isTouchMode) {
            promptsIdleVisible = false
        } else if (promptMode == FloatingPromptMode.ALWAYS_ON) {
            promptsIdleVisible = true
        } else {
            promptsIdleVisible = false
            delay(promptMode.idleDelayMs ?: 500L)
            promptsIdleVisible = true
        }
    }

    LaunchedEffect(
        promptMode,
        controllerActivityPulse,
        isTouchMode,
        activeHub,
        hasModalOpen,
        libraryUiState.isInDetailView,
        libraryUiState.focusedIndex,
        libraryUiState.selectedConsole?.id,
        libraryUiState.selectedSmartCollection?.id,
        libraryUiState.selectedCustomCollection?.id,
        rommUiState.isInDetailView,
        rommUiState.focusedIndex,
        rommUiState.selectedConsole?.id
    ) {
        if (!isInGameGridFolder || hasModalOpen) {
            topHudIdleVisible = false
        } else if (promptMode == FloatingPromptMode.ALWAYS_ON && !isTouchMode) {
            topHudIdleVisible = true
        } else {
            topHudIdleVisible = false
            delay(promptMode.idleDelayMs ?: 500L)
            topHudIdleVisible = true
        }
    }

    val promptAlpha by animateFloatAsState(
        targetValue = if (promptsIdleVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = when {
                reduceMotion -> 0
                promptsIdleVisible -> 1200
                else -> 250
            },
            easing = FastOutSlowInEasing
        ),
        label = "floatingPromptAlpha"
    )
    val promptDriftDp by animateDpAsState(
        targetValue = if (promptsIdleVisible || reduceMotion) 0.dp else 8.dp,
        animationSpec = tween(
            durationMillis = when {
                reduceMotion -> 0
                promptsIdleVisible -> 1200
                else -> 250
            },
            easing = FastOutSlowInEasing
        ),
        label = "floatingPromptDrift"
    )
    val topHudAlpha by animateFloatAsState(
        targetValue = if (topHudIdleVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = when {
                reduceMotion -> 0
                topHudIdleVisible -> 1200
                else -> 250
            },
            easing = FastOutSlowInEasing
        ),
        label = "topHudAlpha"
    )
    val topHudDriftDp by animateDpAsState(
        targetValue = if (topHudIdleVisible || reduceMotion) 0.dp else (-10).dp,
        animationSpec = tween(
            durationMillis = when {
                reduceMotion -> 0
                topHudIdleVisible -> 1200
                else -> 250
            },
            easing = FastOutSlowInEasing
        ),
        label = "topHudDrift"
    )
    val density = LocalDensity.current
    val promptDriftPx = with(density) { promptDriftDp.toPx() }
    val topHudDriftPx = with(density) { topHudDriftDp.toPx() }
    val bottomPromptGuardPx = with(density) { 46.dp.toPx() }

    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(bottomPromptGuardPx) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.pressed && it.position.y < size.height - bottomPromptGuardPx }) {
                                isTouchMode = true
                            }
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(contentBlurModifier)
            ) {
                AtmosphericBackdrop(
                    artUrl = activeArtUrl,
                    platformStyle = activeStyle,
                    wallpaperUrl = settingsUiState.preferences.customWallpaperUri,
                    animatedBackground = settingsUiState.preferences.animatedBackground,
                    debounceMs = if (activeHub == LauncherHub.ROMM && rommUiState.isInDetailView) 200L else 120L,
                    lowResHint = activeHub == LauncherHub.ROMM
                )

                AnimatedContent(
                    targetState = activeHub,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(0)).togetherWith(fadeOut(tween(0)))
                        } else {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val slideOffset = { fullWidth: Int ->
                                if (forward) fullWidth / 12 else -fullWidth / 12
                            }
                            (fadeIn(tween(170, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(170, easing = FastOutSlowInEasing), slideOffset))
                                .togetherWith(
                                    fadeOut(tween(120)) +
                                        slideOutHorizontally(tween(120)) { fullWidth ->
                                            if (forward) -fullWidth / 16 else fullWidth / 16
                                        }
                                )
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "hubBladeTransition"
                ) { hub ->
                    when (hub) {
                        LauncherHub.LIBRARY -> LibraryScreen(
                            uiState = libraryUiState,
                            onConsoleClick = onLibraryConsoleClick,
                            onDeckItemClick = onLibraryDeckItemClick,
                            onVisualDeckIndexChange = { visualLibraryDeckIndex = it },
                            onContinueGameClick = onLibraryContinueGameClick,
                            onSurpriseMeClick = onLibrarySurpriseMeClick,
                            onSmartCollectionClick = onLibrarySmartCollectionClick,
                            onCustomCollectionClick = onLibraryCustomCollectionClick,
                            onCreateCollectionClick = onLibraryCreateCollectionClick,
                            onToggleCollectionPin = onLibraryToggleCollectionPin,
                            onDeleteCollection = onLibraryDeleteCollection,
                            onOpenSearch = onOpenSearch,
                            onGameClick = onLibraryGameClick,
                            onCollectionAppClick = onLibraryCollectionAppClick,
                            onSelectAlphabetBucket = onLibrarySelectAlphabetBucket,
                            onBackToConsoles = onLibraryBack,
                            onCycleSort = onLibraryCycleSort,
                            onCycleFilter = onLibraryCycleFilter,
                            onToggleBatchMode = onLibraryToggleBatchMode,
                            onBatchHide = onLibraryBatchHide,
                            onBatchSetPlayStatus = onLibraryBatchSetPlayStatus,
                            onBatchScrapeArt = onLibraryBatchScrapeArt,
                            onBatchAddToCollection = onLibraryBatchAddToCollection,
                            onOpenSupportedFiles = onLibraryOpenSupportedFiles,
                            onPrioritizeVisibleCovers = onLibraryPrioritizeVisibleCovers,
                            showFloatingPrompts = settingsUiState.preferences.showFloatingPrompts
                        )
                        LauncherHub.APPS -> AppsScreen(
                            uiState = appsUiState,
                            onAppClick = onAppsItemClick,
                            onSelectCategory = onAppsSelectCategory,
                            onSelectAlphabetBucket = onAppsSelectAlphabetBucket,
                            onAppLaunchFromMenu = onAppsLaunchFromMenu,
                            onAppLaunchOnScreen = onAppsLaunchOnScreen,
                            onSetAppPreferredScreen = onAppsSetPreferredScreen,
                            onTogglePinToHome = onAppsTogglePinToHome,
                            onToggleAppInCollection = onAppsToggleInCollection,
                            onDismissAppMenu = onAppsDismissMenu,
                            showFloatingPrompts = settingsUiState.preferences.showFloatingPrompts
                        )
                        LauncherHub.ROMM -> RommScreen(
                            uiState = rommUiState,
                            onSyncClick = onRommSyncClick,
                            onGameClick = onRommGameClick,
                            onDeckItemClick = onRommDeckItemClick,
                            onVisualDeckIndexChange = { visualRommDeckIndex = it },
                            onBackToConsoles = onRommBack,
                            onCycleSort = onRommCycleSort,
                            onCycleFilter = onRommCycleFilter,
                            onSelectSystemFilter = onRommSelectSystemFilter,
                            onToggleBatchMode = onRommToggleBatchMode,
                            onToggleSelectAll = onRommToggleSelectAll,
                            onDownloadSelectedBatch = onRommDownloadSelectedBatch,
                            onSelectAlphabetBucket = onRommSelectAlphabetBucket,
                            onOpenSettings = onRommOpenSettings,
                            onOpenDownloads = onRommOpenDownloads,
                            onConnectRomm = onSaveRommConfig,
                            onLoginFocusSlotChange = onRommLoginFocusSlotChange,
                            onAuthModeChange = onRommAuthModeChange,
                            onPrioritizeVisibleCovers = onRommPrioritizeVisibleCovers,
                            onCheckHighResCached = onRommCheckHighResCached,
                            showFloatingPrompts = settingsUiState.preferences.showFloatingPrompts
                        )
                        LauncherHub.RETRO_ACHIEVEMENTS -> RetroAchievementsScreen(
                            uiState = raUiState,
                            onRefreshClick = onRaRefreshClick,
                            onOpenSettings = onRaOpenSettings,
                            onConnectRa = onSaveRaConfig,
                            onLoginFocusSlotChange = onRaLoginFocusSlotChange,
                            onSelectTab = onRaSelectTab,
                            onOpenGameChecklist = onRaOpenGameChecklist,
                            onCloseGameChecklist = onRaCloseGameChecklist,
                            onSelectChecklistFilter = onRaSelectChecklistFilter,
                            onRefreshChecklist = onRaRefreshChecklist,
                            onTogglePinAchievement = onRaTogglePinAchievement,
                            onPlayLocalGame = onRaPlayLocalGame,
                            onOpenGuideForGame = onRaOpenGuideForGame,
                            showFloatingPrompts = settingsUiState.preferences.showFloatingPrompts
                        )
                        LauncherHub.DOWNLOADS -> DownloadsScreen(
                            uiState = downloadsUiState,
                            onSelectCategory = onDownloadsSelectCategory,
                            onToggleItem = onDownloadsToggleItem,
                            onCancelItem = onDownloadsCancelItem,
                            onPauseAll = onDownloadsPauseAll,
                            onResumeAll = onDownloadsResumeAll,
                            onClearFinished = onDownloadsClearFinished,
                            onOpenRomm = onDownloadsOpenRomm,
                            onTriggerAppUpdate = onDownloadsTriggerAppUpdate,
                            onOpenWhatsNew = onDownloadsOpenWhatsNew,
                            onStartArtworkScrape = onDownloadsStartArtworkScrape,
                            onCancelArtworkQueue = onDownloadsCancelArtworkQueue,
                            onOpenSettings = onDownloadsOpenSettings,
                            showFloatingPrompts = settingsUiState.preferences.showFloatingPrompts
                        )
                        LauncherHub.SETTINGS -> SettingsScreen(
                            uiState = settingsUiState,
                            onActivateRow = onSettingsRowClick,
                            onSelectCategory = onSettingsSelectCategory,
                            onStepRow = onSettingsStepRow,
                            onResetCustomFolder = onResetCustomFolder,
                            onConfirmFolderReset = onConfirmFolderReset,
                            onDismissFolderReset = onDismissFolderReset,
                            onCycleEmulator = onCycleEmulator,
                            onCycleEmulatorDirection = onCycleEmulatorDirection,
                            onSelectEmulatorFilterTab = onSelectEmulatorFilterTab,
                            onDismissEmulatorDialog = onDismissEmulatorDialog,
                            onOpenCustomEmulatorDialog = onOpenCustomEmulatorDialog,
                            onDismissCustomEmulatorDialog = onDismissCustomEmulatorDialog,
                            onSaveCustomEmulator = onSaveCustomEmulator,
                            onDeleteCustomEmulator = onDeleteCustomEmulator,
                            onSaveScreenScraperConfig = onSaveScreenScraperConfig,
                            onDismissScreenScraperDialog = onDismissScreenScraperDialog,
                            onSaveSteamGridKey = onSaveSteamGridKey,
                            onDismissSteamGridKeyDialog = onDismissSteamGridKeyDialog,
                            onSaveRommConfig = onSaveRommConfig,
                            onDismissRommDialog = onDismissRommDialog,
                            onSaveRaConfig = onSaveRaConfig,
                            onDismissRaDialog = onDismissRaDialog,
                            onStartScrapeQueue = onStartScrapeQueue,
                            onCancelScrapeQueue = onCancelScrapeQueue,
                            onDismissScrapeQueueModal = onDismissScrapeQueueModal,
                            onAddSaveFolder = onAddSaveFolder,
                            onRemoveSaveFolder = onRemoveSaveFolder,
                            onToggleBundleSavesWithBackup = onToggleBundleSavesWithBackup,
                            onExportSaveSnapshot = onExportSaveSnapshot,
                            onRestoreSaveSnapshot = onRestoreSaveSnapshot,
                            onDismissSaveFoldersModal = onDismissSaveFoldersModal,
                            onPickCustomWallpaper = onPickCustomWallpaper,
                            onClearCustomWallpaper = onClearCustomWallpaper,
                            onDismissWallpaperModal = onDismissWallpaperModal,
                            onDismissCreditsModal = onDismissCreditsModal,
                            onCopyDeveloperLogEntry = onCopyDeveloperLogEntry,
                            onCopyAllDeveloperLogs = onCopyAllDeveloperLogs,
                            onCopyPerformanceReport = onCopyPerformanceReport,
                            onExportDeveloperLogs = onExportDeveloperLogs,
                            onClearDeveloperLogs = onClearDeveloperLogs,
                            onDismissDeveloperLogsModal = onDismissDeveloperLogsModal,
                            onFocusEmulatorConsole = onFocusEmulatorConsole,
                            onSelectEmulatorProfile = onSelectEmulatorProfile,
                            onOptimizeEmulatorMode = onOptimizeEmulatorMode,
                            onRefreshObtainiumPack = onRefreshObtainiumPack,
                            onGetEmulatorOption = onGetEmulatorOption,
                            onGetRetroArch = onGetRetroArch,
                            onRemoveCustomEmulator = onRemoveCustomEmulator,
                            onOpenAppPickerForConsole = onOpenAppPickerForConsole,
                            onDismissAppPicker = onDismissAppPicker,
                            onAssignInstalledAppAsEmulator = onAssignInstalledAppAsEmulator,
                            subPageCommands = settingsSubPageCommands,
                            onSubPageHapticTick = onSettingsSubPageHapticTick,
                            onSubPageHapticConfirm = onSettingsSubPageHapticConfirm,
                            onSubPageHapticBoundary = onSettingsSubPageHapticBoundary,
                            showFloatingPrompts = settingsUiState.preferences.showFloatingPrompts
                        )
                    }
                }

                if (isInGameGridFolder && topHudAlpha > 0.005f) {
                    val focusedGame = when (activeHub) {
                        LauncherHub.LIBRARY -> libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
                        LauncherHub.ROMM -> rommUiState.cloudGames.getOrNull(rommUiState.focusedIndex)
                        else -> null
                    }
                    val focusedAppLabel = if (activeHub == LauncherHub.LIBRARY && focusedGame == null) {
                        libraryUiState.collectionApps.getOrNull(
                            libraryUiState.focusedIndex - libraryUiState.gamesInConsole.size
                        )?.shortcut?.label
                    } else {
                        null
                    }
                    val hudTitle = focusedGame?.displayTitle ?: focusedAppLabel
                    if (!hudTitle.isNullOrBlank()) {
                        IdleGameSpotlightHud(
                            title = hudTitle,
                            clearLogoUrl = focusedGame?.clearLogoUrl,
                            metadataLine = focusedGame?.let { IdleGameHudFormatter.buildMetadataLine(it) }.orEmpty(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .graphicsLayer {
                                    alpha = topHudAlpha
                                    translationY = topHudDriftPx
                                }
                        )
                    }
                }

                if (promptAlpha > 0.005f) {
                    val (leftPrompts, rightPrompts) = resolveFloatingPrompts(
                        activeHub = activeHub,
                        libraryUiState = libraryUiState,
                        appsUiState = appsUiState,
                        rommUiState = rommUiState,
                        raUiState = raUiState,
                        downloadsUiState = downloadsUiState,
                        settingsUiState = settingsUiState
                    )
                    if (leftPrompts.isNotEmpty() || rightPrompts.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = promptAlpha
                                    translationY = promptDriftPx
                                }
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.44f to Color.Black.copy(alpha = 0.56f),
                                        1.0f to Color.Black.copy(alpha = 0.88f)
                                    )
                                )
                                .padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 8.dp)
                        ) {
                            ConsoleFloatingPromptBar(
                                leftPrompts = leftPrompts,
                                rightPrompts = rightPrompts,
                                accentColor = activeStyle.primaryAccent,
                                onPromptClick = onFloatingPromptAction
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !statusBanner.isNullOrBlank(),
                    enter = fadeIn(tween(if (reduceMotion) 0 else 140)),
                    exit = fadeOut(tween(if (reduceMotion) 0 else 180)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = if (promptMode.enabled && !hasModalOpen) 38.dp else 12.dp
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ConsolePlateShapes.Banner)
                            .background(theme.glassSurfaceStrong)
                            .border(1.dp, activeStyle.primaryAccent.copy(alpha = 0.6f), ConsolePlateShapes.Banner)
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = LauncherColors.TextPrimary
                        )
                    }
                }
            }

            if (!hasModalOpen) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(28.dp)
                        .pointerInput(Unit) {
                            var dragAccum = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { dragAccum = 0f },
                                onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                                onDragEnd = {
                                    if (dragAccum > 40f) {
                                        onOpenQuickPanel()
                                    }
                                }
                            )
                        }
                )
            }

            var lastMenuGame by remember { mutableStateOf(libraryUiState.actionMenuGame) }
            if (libraryUiState.actionMenuGame != null) {
                lastMenuGame = libraryUiState.actionMenuGame
            }
            var lastMenuApp by remember { mutableStateOf(appsUiState.actionMenuApp) }
            if (appsUiState.actionMenuApp != null) {
                lastMenuApp = appsUiState.actionMenuApp
            }

            AnimatedVisibility(
                visible = isRightDrawerOpen,
                enter = fadeIn(tween(if (reduceMotion) 0 else 150)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 140))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = backdropScrimAlpha))
                        .consoleClickable(
                            onClick = {
                                when {
                                    libraryUiState.actionMenuGame != null -> onGameMenuDismiss()
                                    appsUiState.actionMenuApp != null -> onAppsDismissMenu()
                                }
                            }
                        )
                )
            }

            AnimatedVisibility(
                visible = libraryUiState.actionMenuGame != null,
                enter = if (reduceMotion) fadeIn(tween(0)) else slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) { it },
                exit = if (reduceMotion) fadeOut(tween(0)) else slideOutHorizontally(tween(150)) { it }
            ) {
                val menuGame = libraryUiState.actionMenuGame ?: lastMenuGame
                if (menuGame != null) {
                    val discCount = MultiDiscGrouper.decodeDiscs(menuGame.discUrisJson).size.coerceAtLeast(1)
                    GameActionMenuDialog(
                        game = menuGame,
                        discCount = discCount,
                        emulatorOptions = libraryUiState.availableEmulatorOptionsForMenu,
                        retroArchCores = libraryUiState.availableRetroArchCoresForMenu,
                        collections = libraryUiState.collections,
                        onLaunch = { onGameMenuLaunch(menuGame) },
                        onChooseDisc = { onGameMenuChooseDisc(menuGame) },
                        onToggleFavorite = { onGameMenuToggleFavorite(menuGame) },
                        onSetPlayStatus = { status -> onGameMenuSetPlayStatus(menuGame.id, status) },
                        onSurpriseMe = {
                            onGameMenuDismiss()
                            onLibrarySurpriseMeClick()
                        },
                        onSetEmulatorOverride = { profileId, core ->
                            onGameMenuSetEmulatorOverride(menuGame.id, profileId, core)
                        },
                        onToggleInCollection = { colId ->
                            onGameMenuToggleCollection(colId, menuGame.id)
                        },
                        onCreateCollectionClick = onLibraryCreateCollectionClick,
                        onFetchCoverArt = { onGameMenuScrapeArt(menuGame) },
                        onAttachLocalGuide = { onGameMenuAttachGuide(menuGame.id) },
                        onPickLocalArt = { slot -> onGameMenuPickLocalArt(menuGame.id, slot) },
                        onPickVideoSnap = { onGameMenuPickVideoSnap(menuGame.id) },
                        onResetCustomMedia = { onGameMenuResetCustomMedia(menuGame.id) },
                        onSaveCustomTitle = { title -> onGameMenuSaveTitle(menuGame.id, title) },
                        onSaveRaGameId = { raId -> onGameMenuSaveRaId(menuGame.id, raId) },
                        onSaveNotes = { notes -> onGameMenuSaveNotes(menuGame.id, notes) },
                        onToggleHidden = { onGameMenuToggleHidden(menuGame.id, !menuGame.isHidden) },
                        onDismiss = onGameMenuDismiss,
                        activeTab = libraryUiState.actionDrawerTab,
                        focusedRowIndex = libraryUiState.actionDrawerFocusedIndex,
                        activeTextEditField = libraryUiState.activeTextEditField,
                        textEditDraftValue = libraryUiState.textEditDraftValue,
                        onTextEditDraftChange = onGameTextEditDraftChange,
                        textEditFocusedSlot = libraryUiState.textEditFocusedSlot,
                        textEditKeyboardPulse = libraryUiState.textEditKeyboardPulse,
                        onTextEditKeyboardDone = onGameTextEditKeyboardDone,
                        onSelectTab = onGameDrawerSelectTab,
                        onOpenTextEdit = onGameOpenTextEdit,
                        onDismissTextEdit = onGameDismissTextEdit,
                        raVerification = libraryUiState.raVerificationByGameId[menuGame.id],
                        onOpenSupportedFiles = onLibraryOpenSupportedFiles,
                        showScrim = false
                    )
                }
            }

            AnimatedVisibility(
                visible = appsUiState.actionMenuApp != null,
                enter = if (reduceMotion) fadeIn(tween(0)) else slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) { it },
                exit = if (reduceMotion) fadeOut(tween(0)) else slideOutHorizontally(tween(150)) { it }
            ) {
                val menuApp = appsUiState.actionMenuApp ?: lastMenuApp
                if (menuApp != null) {
                    AppActionMenuDialog(
                        app = menuApp,
                        collections = appsUiState.collections,
                        onLaunch = { onAppsLaunchFromMenu(menuApp) },
                        onTogglePinToHome = { onAppsTogglePinToHome(menuApp) },
                        onToggleInCollection = { colId ->
                            onAppsToggleInCollection(colId, menuApp.shortcut.packageName)
                        },
                        onDismiss = onAppsDismissMenu,
                        defaultAppLaunchScreen = appsUiState.defaultAppLaunchScreen,
                        hasSecondaryDisplay = appsUiState.hasSecondaryDisplay,
                        focusedActionIndex = appsUiState.actionMenuFocusedIndex,
                        onLaunchOnScreen = { screen -> onAppsLaunchOnScreen(menuApp, screen) },
                        onSetPreferredScreen = { preferred -> onAppsSetPreferredScreen(menuApp, preferred) },
                        activeTab = appsUiState.actionDrawerTab,
                        onSelectTab = onAppsDrawerSelectTab,
                        onRefreshApps = onAppsRefresh,
                        showScrim = false
                    )
                }
            }

            libraryUiState.discPickerGame?.let { game ->
                DiscPickerDialog(
                    game = game,
                    discs = libraryUiState.discPickerOptions,
                    onSelectDisc = { disc -> onDiscSelected(game, disc) },
                    onDismiss = onDiscPickerDismiss,
                    focusedIndex = libraryUiState.discPickerFocusedIndex
                )
            }

            if (libraryUiState.showCreateCollectionDialog) {
                CreateCollectionDialog(
                    onCreate = onLibraryCreateCollection,
                    onDismiss = onLibraryDismissCreateCollection,
                    presetIndex = libraryUiState.createCollectionPresetIndex,
                    pinToHome = libraryUiState.createCollectionPinToFront,
                    focusedRow = libraryUiState.createCollectionFocusedRow,
                    draftName = libraryUiState.createCollectionDraftName,
                    openKeyboardPulse = libraryUiState.createCollectionKeyboardPulse,
                    onDraftNameChange = onLibraryCreateCollectionDraftChange,
                    onCyclePreset = onGameCreateCollectionCyclePreset,
                    onTogglePin = onGameCreateCollectionTogglePin,
                    onKeyboardDone = onLibraryCreateCollectionKeyboardDone
                )
            }

            libraryUiState.manageCollectionTarget?.let { col ->
                ManageCollectionDialog(
                    collection = col,
                    draftName = libraryUiState.manageCollectionDraftName,
                    focusedRow = libraryUiState.manageCollectionFocusedRow,
                    openKeyboardPulse = libraryUiState.manageCollectionKeyboardPulse,
                    onDraftNameChange = onLibraryManageCollectionDraftChange,
                    onSaveName = { newName -> onLibraryManageCollectionSave(col.id, newName) },
                    onDelete = {
                        onLibraryManageCollectionDelete(col.id)
                        onLibraryManageCollectionDismiss()
                    },
                    onDismiss = onLibraryManageCollectionDismiss,
                    onKeyboardDone = onLibraryManageCollectionKeyboardDone
                )
            }

            libraryUiState.launchError?.let { errorState ->
                GameLaunchErrorDialog(
                    state = errorState,
                    onRetry = onLaunchErrorRetry,
                    onOpenEmulatorApp = onLaunchErrorOpenApp,
                    onChangeEmulator = onLaunchErrorChangeEmulator,
                    onDismiss = onLaunchErrorDismiss
                )
            }

            libraryUiState.nonRaLaunchWarning?.let { warningState ->
                NonRaLaunchWarningDialog(
                    state = warningState,
                    onSwitchAndPlay = onNonRaWarningSwitchAndPlay,
                    onGetRecommended = onNonRaWarningGetRecommended,
                    onPlayAnyway = onNonRaWarningPlayAnyway,
                    onToggleSkipForGame = onNonRaWarningToggleSkip,
                    onCancel = onNonRaWarningCancel
                )
            }

            if (isSearchOverlayOpen) {
                SearchOverlayDialog(
                    query = searchQuery,
                    results = searchResults,
                    onQueryChange = onSearchQueryChange,
                    onSelectResult = onSelectSearchResult,
                    onDismiss = onDismissSearchOverlay,
                    focusedResultIndex = searchOverlayFocusedIndex,
                    openKeyboardPulse = searchKeyboardPulse
                )
            }

            AnimatedVisibility(
                visible = isQuickPanelOpen,
                enter = fadeIn(tween(if (reduceMotion) 0 else 150)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 140))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = backdropScrimAlpha))
                        .consoleClickable(onClick = onDismissQuickPanel)
                )
            }

            AnimatedVisibility(
                visible = isQuickPanelOpen,
                enter = if (reduceMotion) fadeIn(tween(0)) else slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it },
                exit = if (reduceMotion) fadeOut(tween(0)) else slideOutHorizontally(tween(150)) { -it },
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                LeftBladeOverlay(
                    activeHub = activeHub,
                    activeTab = leftBladeTab,
                    pageFocusedIndex = leftBladePageFocusedIndex,
                    quickFocusedIndex = quickPanelFocusedIndex,
                    appsFilter = appsUiState.activeFilter,
                    systemStatus = systemStatus,
                    onSelectTab = onSelectLeftBladeTab,
                    onSelectHub = onSelectHub,
                    onDismiss = onDismissQuickPanel,
                    onOpenWifi = onOpenWifi,
                    onOpenBluetooth = onOpenBluetooth,
                    onToggleMute = onToggleMute,
                    onToggleAutoBrightness = onToggleAutoBrightness,
                    onToggleHaptics = onToggleHaptics,
                    onToggleMenuSounds = onToggleMenuSounds,
                    onToggleSwapScreens = onToggleSwapScreens,
                    onOpenSearch = {
                        onDismissQuickPanel()
                        onOpenSearch()
                    },
                    onBrightnessChange = onBrightnessChange,
                    onRequestBrightnessPermission = onRequestBrightnessPermission,
                    onVolumeChange = onVolumeChange,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onToggleAppsFilter = onToggleAppsFilter,
                    hapticsEnabled = settingsUiState.preferences.hapticsEnabled,
                    menuSoundsEnabled = settingsUiState.preferences.uiSfxEnabled &&
                        settingsUiState.preferences.uiSoundPack != com.kvn92.androidfrontend.data.model.UiSoundPack.MUTED,
                    swapDisplays = settingsUiState.preferences.swapDisplays,
                    hasDualScreen = settingsUiState.displayState.activeMode != com.kvn92.androidfrontend.data.model.ActiveScreenMode.SINGLE_LANDSCAPE,
                    activeDownloadsCount = downloadsUiState.activeCount +
                        (if (downloadsUiState.artworkQueueState.isRunning) 1 else 0),
                    permissionsMissingCount = (
                        settingsUiState.permissionsReadiness.totalCount -
                            settingsUiState.permissionsReadiness.grantedCount
                        ).coerceAtLeast(0),
                    hasAppUpdateAvailable = settingsUiState.hasAppUpdateAvailable,
                    showClockAndBattery = isSingleScreenMode
                )
            }

            AnimatedVisibility(
                visible = isPermissionsChecklistOpen,
                enter = fadeIn(tween(if (reduceMotion) 0 else 160)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 140))
            ) {
                PermissionsSetupOverlay(
                    snapshot = settingsUiState.permissionsReadiness,
                    isFirstRun = permissionsChecklistIsFirstRun,
                    focusedIndex = permissionsChecklistFocusedIndex,
                    onActivatePermission = onActivatePermission,
                    onDismiss = onDismissPermissionsChecklist
                )
            }

            AnimatedVisibility(
                visible = whatsNewDigest != null,
                enter = fadeIn(tween(if (reduceMotion) 0 else 160)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 140))
            ) {
                whatsNewDigest?.let { digest ->
                    WhatsNewDialog(
                        digest = digest,
                        activeTab = whatsNewTab,
                        selectedHistoryIndex = whatsNewHistoryIndex,
                        onSelectTab = onSelectWhatsNewTab,
                        onSelectHistoryIndex = onSelectWhatsNewHistoryIndex,
                        onDismiss = onDismissWhatsNew,
                        lightboxIndex = whatsNewLightboxIndex,
                        onOpenLightbox = onOpenWhatsNewLightbox,
                        onCloseLightbox = onCloseWhatsNewLightbox,
                        onStepLightbox = onStepWhatsNewLightbox,
                        scrollEvents = whatsNewScrollEvents
                    )
                }
            }

            if (isSingleScreenMode && keyboardState.isOpen && consoleKeyboardController != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .consoleClickable { consoleKeyboardController.closeKeepingText() }
                ) {
                    ConsoleControllerKeyboardPanel(
                        state = keyboardState,
                        controller = consoleKeyboardController,
                        accentColor = activeStyle.primaryAccent,
                        compact = false,
                        uiSoundPack = effectiveUiSoundPack,
                        uiSfxVolume = settingsUiState.preferences.uiSfxVolume,
                        systemVolumeStep = systemStatus.mediaVolumeStep,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .widthIn(max = 820.dp)
                            .fillMaxHeight(0.58f)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = launchIgnition != null,
                enter = fadeIn(tween(if (reduceMotion) 0 else 110)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 120))
            ) {
                launchIgnition?.let { ignition ->
                    LaunchIgnitionOverlay(state = ignition)
                }
            }
        }
    }
}

private fun resolveFloatingPrompts(
    activeHub: LauncherHub,
    libraryUiState: LibraryUiState,
    appsUiState: AppsUiState,
    rommUiState: RommUiState,
    raUiState: RetroAchievementsUiState,
    downloadsUiState: DownloadsUiState,
    settingsUiState: SettingsUiState
): Pair<List<Pair<String, String>>, List<Pair<String, String>>> {
    val actions: Map<String, String> = when (activeHub) {
        LauncherHub.LIBRARY -> when {
            libraryUiState.isInDetailView -> mapOf(
                "LT/RT" to "A–Z",
                "LB/RB" to "Sort",
                "L3" to "Search",
                "START" to "Guide",
                "Y" to "Fav",
                "X" to "Options",
                "B" to "Back",
                "A" to "Play"
            )
            libraryUiState.landingSection == LibraryLandingSection.CONTINUE_PLAYING -> mapOf(
                "L3" to "Search",
                "START" to "Guide",
                "Y" to "Fav",
                "X" to "Options",
                "A" to "Play"
            )
            else -> buildMap {
                put("L3", "Search")
                put("START", "Guide")
                put("Y", "Surprise")
                if (libraryUiState.deckItems.getOrNull(libraryUiState.focusedIndex) is LibraryDeckItem.CustomCollectionFolder) {
                    put("X", "Manage")
                }
                put("A", "Open")
            }
        }
        LauncherHub.APPS -> if (appsUiState.paneFocus == AppsPaneFocus.RAIL) {
            mapOf(
                "LB/RB" to "Category",
                "START" to "Guide",
                "A" to "Enter"
            )
        } else {
            mapOf(
                "LT/RT" to "A–Z",
                "LB/RB" to "Category",
                "START" to "Guide",
                "Y" to "Refresh",
                "X" to "Options",
                "B" to "Categories",
                "A" to "Launch"
            )
        }
        LauncherHub.ROMM -> when {
            !rommUiState.isConfigured -> mapOf(
                "START" to "Guide",
                "A" to "Select"
            )
            !rommUiState.isInDetailView -> mapOf(
                "L3" to "Search",
                "START" to "Guide",
                "Y" to "Sync",
                "X" to "Queue",
                "A" to if (rommUiState.deckItems.isNotEmpty()) "Open" else "Sync"
            )
            rommUiState.isBatchMode -> mapOf(
                "LB/RB" to "Sort/Filter",
                "START" to "Guide",
                "Y" to "Download",
                "X" to "Done",
                "B" to "Cancel",
                "A" to "Toggle"
            )
            else -> mapOf(
                "LT/RT" to "A–Z",
                "LB/RB" to "Sort/Filter",
                "L3" to "Search",
                "START" to "Guide",
                "Y" to "Sync",
                "X" to "Select",
                "B" to "Back",
                "A" to "Queue"
            )
        }
        LauncherHub.RETRO_ACHIEVEMENTS -> when {
            !raUiState.isConfigured -> mapOf(
                "START" to "Guide",
                "A" to "Select"
            )
            raUiState.selectedGame != null -> mapOf(
                "LB/RB" to "Filter",
                "START" to "Guide",
                "Y" to "Refresh",
                "X" to "Play",
                "A" to "Pin",
                "B" to "Back"
            )
            else -> mapOf(
                "LB/RB" to "Tab",
                "START" to "Guide",
                "Y" to "Refresh",
                "X" to "Play",
                "A" to "Open"
            )
        }
        LauncherHub.DOWNLOADS -> if (downloadsUiState.paneFocus == DownloadsPaneFocus.RAIL) {
            mapOf(
                "LB/RB" to "Category",
                "START" to "Guide",
                "A" to "Enter"
            )
        } else {
            when (downloadsUiState.selectedCategory) {
                DownloadsCategory.QUEUE -> if (downloadsUiState.queueItems.isEmpty()) {
                    mapOf(
                        "LB/RB" to "Category",
                        "START" to "Guide",
                        "B" to "Categories",
                        "A" to "RomM"
                    )
                } else {
                    buildMap {
                        put("LB/RB", "Category")
                        put("START", "Guide")
                        when {
                            downloadsUiState.completedCount > 0 -> put("Y", "Clear")
                            downloadsUiState.activeCount > 0 -> put("Y", "Pause")
                            downloadsUiState.pausedCount > 0 -> put("Y", "Resume")
                        }
                        put("X", "Cancel")
                        put("B", "Categories")
                        put("A", "Toggle")
                    }
                }
                DownloadsCategory.UPDATES -> mapOf(
                    "LB/RB" to "Category",
                    "START" to "Guide",
                    "Y" to "Update",
                    "B" to "Categories",
                    "A" to "Select"
                )
                DownloadsCategory.ARTWORK -> mapOf(
                    "LB/RB" to "Category",
                    "START" to "Guide",
                    "Y" to (if (downloadsUiState.artworkQueueState.isRunning) "Stop" else "Scrape"),
                    "B" to "Categories",
                    "A" to "Select"
                )
            }
        }
        LauncherHub.SETTINGS -> if (settingsUiState.paneFocus == SettingsPaneFocus.RAIL) {
            mapOf(
                "LB/RB" to "Category",
                "START" to "Guide",
                "A" to "Enter"
            )
        } else {
            buildMap {
                put("START", "Guide")
                if (settingsUiState.hasFocusedCustomFolderOverride) {
                    put("X", "Reset")
                }
                put("B", "Categories")
                put("A", "Change")
            }
        }
    }
    return FloatingPromptOrder.orderPrompts(actions)
}

private fun resolveActiveAtmosphere(
    activeHub: LauncherHub,
    libraryUiState: LibraryUiState,
    rommUiState: RommUiState,
    raUiState: RetroAchievementsUiState,
    downloadsUiState: DownloadsUiState,
    visualLibraryDeckIndex: Int? = null,
    visualRommDeckIndex: Int? = null
): Pair<String?, PlatformVisualStyle> {
    val hubStyle = ConsolePlatformPalette.forHub(activeHub)
    val artUrl: String? = when (activeHub) {
        LauncherHub.LIBRARY -> {
            val selected = libraryUiState.selectedConsole
            when {
                selected != null -> {
                    val game = libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
                    game?.heroArtUrl ?: game?.boxArtUrl ?: selected.photoUrl
                }
                libraryUiState.isInDetailView -> {
                    val game = libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
                    game?.heroArtUrl ?: game?.boxArtUrl
                }
                else -> {
                    val activeIndex = visualLibraryDeckIndex ?: libraryUiState.focusedIndex
                    when (val item = libraryUiState.deckItems.getOrNull(activeIndex)) {
                        is LibraryDeckItem.ConsoleDeck -> item.console.photoUrl
                        else -> null
                    }
                }
            }
        }
        LauncherHub.APPS -> null
        LauncherHub.ROMM -> {
            val selected = rommUiState.selectedConsole
            when {
                selected != null -> {
                    val game = rommUiState.cloudGames.getOrNull(rommUiState.focusedIndex)
                    game?.heroArtUrl ?: game?.boxArtUrl ?: selected.photoUrl
                }
                rommUiState.isInDetailView -> {
                    val game = rommUiState.cloudGames.getOrNull(rommUiState.focusedIndex)
                    game?.heroArtUrl ?: game?.boxArtUrl
                }
                else -> {
                    val activeIndex = visualRommDeckIndex ?: rommUiState.deckFocusedIndex
                    when (val item = rommUiState.deckItems.getOrNull(activeIndex)) {
                        is LibraryDeckItem.ConsoleDeck -> item.console.photoUrl
                        else -> null
                    }
                }
            }
        }
        LauncherHub.RETRO_ACHIEVEMENTS -> {
            val raGame = raUiState.selectedGame
                ?: raUiState.displayedGames.getOrNull(raUiState.focusedIndex)
                ?: raUiState.profileFeed?.recentGames?.getOrNull(raUiState.focusedIndex)
            raGame?.let { raUiState.gameArtByRaId[it.gameId] }
        }
        LauncherHub.DOWNLOADS -> if (downloadsUiState.selectedCategory == DownloadsCategory.QUEUE) {
            val queueItem = downloadsUiState.queueItems.getOrNull(downloadsUiState.focusedIndex)
            queueItem?.let { downloadsUiState.gameArtByGameId[it.gameId] }
        } else {
            null
        }
        LauncherHub.SETTINGS -> null
    }
    return artUrl to hubStyle
}
