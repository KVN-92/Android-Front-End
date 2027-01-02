package com.kvn92.arcds.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.shizuku.PendingAutoCloseCountdown
import com.kvn92.arcds.core.shizuku.ShizukuRebootReminder
import com.kvn92.arcds.core.system.ReleaseSummaryDigest
import com.kvn92.arcds.core.system.EmulatorOptimizationMode
import com.kvn92.arcds.viewmodel.WhatsNewTab
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.MultiDiscGrouper
import com.kvn92.arcds.core.system.SystemStatusSnapshot
import com.kvn92.arcds.data.model.ActionDrawerTab
import com.kvn92.arcds.data.model.AppCategoryOverride
import com.kvn92.arcds.data.model.AppDrawerPresentationState
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.CompanionTrophyFilter
import com.kvn92.arcds.data.model.DeveloperLogEntry
import com.kvn92.arcds.data.model.DiscEntry
import com.kvn92.arcds.data.model.FloatingPromptMode
import com.kvn92.arcds.data.model.FloatingPromptOrder
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.GameTextEditField
import com.kvn92.arcds.data.model.LaunchIgnitionState
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LauncherPermissionId
import com.kvn92.arcds.data.model.LibraryFilterOption
import com.kvn92.arcds.data.model.LibraryLandingSection
import com.kvn92.arcds.data.model.LibrarySortOption
import com.kvn92.arcds.data.model.LocalArtSlot
import com.kvn92.arcds.data.model.PreferredAppScreen
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.data.model.ScrapeQueueMode
import com.kvn92.arcds.data.model.SearchResultItem
import com.kvn92.arcds.data.model.SettingsPaneFocus
import com.kvn92.arcds.data.model.LeftPagesMenuState
import com.kvn92.arcds.data.model.SmartCollectionType
import com.kvn92.arcds.data.model.TrophyRoomTab
import com.kvn92.arcds.ui.audio.ConsoleUiSoundPlayer
import com.kvn92.arcds.ui.components.AppActionMenuDialog
import com.kvn92.arcds.ui.components.AppDrawerBottomSwipeTrigger
import com.kvn92.arcds.ui.components.ArcDsBootRevealOverlay
import com.kvn92.arcds.ui.components.AtmosphericBackdrop
import com.kvn92.arcds.ui.components.ConsoleControllerKeyboardPanel
import com.kvn92.arcds.ui.components.ConsoleFloatingPromptBar
import com.kvn92.arcds.ui.components.ConsolePlateShapes
import com.kvn92.arcds.ui.components.CreateCollectionDialog
import com.kvn92.arcds.ui.components.DiscPickerDialog
import com.kvn92.arcds.ui.components.FloatingCornerHud
import com.kvn92.arcds.ui.components.GameActionMenuDialog
import com.kvn92.arcds.ui.components.GameLaunchErrorDialog
import com.kvn92.arcds.ui.components.IdleGameHudFormatter
import com.kvn92.arcds.ui.components.IdleGameSpotlightHud
import com.kvn92.arcds.ui.components.LaunchIgnitionOverlay
import com.kvn92.arcds.ui.components.LeftPagesMenuOverlay
import com.kvn92.arcds.ui.components.LeftPagesNeonPalette
import com.kvn92.arcds.ui.components.LocalIsDualScreenMode
import com.kvn92.arcds.ui.components.LocalIsTouchOnlyMode
import com.kvn92.arcds.ui.components.ManageCollectionDialog
import com.kvn92.arcds.ui.components.NonRaLaunchWarningDialog
import com.kvn92.arcds.ui.components.PermissionsSetupOverlay
import com.kvn92.arcds.ui.components.RightQuickSettingsDrawer
import com.kvn92.arcds.ui.components.RunningEmulatorSwitchDialog
import com.kvn92.arcds.ui.components.SearchOverlayDialog
import com.kvn92.arcds.ui.components.ShizukuRebootReminderBanner
import com.kvn92.arcds.ui.components.SingleScreenAppDrawerOverlay
import com.kvn92.arcds.ui.components.WhatsNewDialog
import com.kvn92.arcds.ui.components.consoleClickable
import com.kvn92.arcds.viewmodel.LeftPagesMenuSoundEvent
import kotlinx.coroutines.delay
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import com.kvn92.arcds.ui.theme.PlatformVisualStyle
import com.kvn92.arcds.viewmodel.AppsFilter
import com.kvn92.arcds.viewmodel.AppsPaneFocus
import com.kvn92.arcds.viewmodel.AppsUiState
import com.kvn92.arcds.viewmodel.ConsoleKeyboardController
import com.kvn92.arcds.viewmodel.ConsoleKeyboardState
import com.kvn92.arcds.viewmodel.DownloadsCategory
import com.kvn92.arcds.viewmodel.DownloadsPaneFocus
import com.kvn92.arcds.viewmodel.DownloadsUiState
import com.kvn92.arcds.viewmodel.EmulatorFilterTab
import com.kvn92.arcds.viewmodel.EmulatorOptionUi
import com.kvn92.arcds.viewmodel.EmulatorProfilesPaneFocus
import com.kvn92.arcds.viewmodel.EmulatorRailEntry
import com.kvn92.arcds.viewmodel.buildEmulatorRailEntries
import com.kvn92.arcds.viewmodel.LibraryUiState
import com.kvn92.arcds.viewmodel.RetroAchievementsUiState
import com.kvn92.arcds.viewmodel.RommInstallFilter
import com.kvn92.arcds.viewmodel.RommLoginSlot
import com.kvn92.arcds.viewmodel.RommUiState
import com.kvn92.arcds.viewmodel.ServiceLoginFocusSlot
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsRow
import com.kvn92.arcds.viewmodel.SettingsUiEvent
import com.kvn92.arcds.viewmodel.SettingsUiState

@Immutable
class PrimaryShellState(
    val activeHub: LauncherHub,
    val systemStatus: SystemStatusSnapshot,
    val isQuickPanelOpen: Boolean,
    val quickPanelFocusedIndex: Int,
    val leftPagesMenuState: LeftPagesMenuState = LeftPagesMenuState(),
    val appDrawerState: AppDrawerPresentationState = AppDrawerPresentationState(),
    val isBootRevealVisible: Boolean = false,
    val whatsNewDigest: ReleaseSummaryDigest?,
    val whatsNewTab: WhatsNewTab = WhatsNewTab.SUMMARY,
    val whatsNewHistoryIndex: Int = 0,
    val whatsNewLightboxIndex: Int? = null,
    val statusBanner: String?,
    val controllerActivityPulse: Long = 0L,
    val isSingleScreenMode: Boolean = true,
    val hasDualScreen: Boolean = false,
    val isTouchOnlyMode: Boolean = false,
    val isPermissionsChecklistOpen: Boolean = false,
    val permissionsChecklistIsFirstRun: Boolean = false,
    val permissionsChecklistFocusedIndex: Int = 0,
    val launchIgnition: LaunchIgnitionState? = null,
    val isSearchOverlayOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<SearchResultItem> = emptyList(),
    val searchOverlayFocusedIndex: Int = 0,
    val searchKeyboardPulse: Long = 0L,
    val keyboardState: ConsoleKeyboardState = ConsoleKeyboardState(),
    val consoleKeyboardController: ConsoleKeyboardController? = null,
    val pendingShizukuReturnClose: PendingAutoCloseCountdown? = null,
    val shizukuRebootReminder: ShizukuRebootReminder? = null,
    val onboardingState: com.kvn92.arcds.data.model.OnboardingUiState = com.kvn92.arcds.data.model.OnboardingUiState()
)

@Immutable
class PrimaryShellActions(
    val onActivatePermission: (LauncherPermissionId) -> Unit = {},
    val onDismissPermissionsChecklist: () -> Unit = {},
    val onboardingActions: com.kvn92.arcds.ui.components.OnboardingWizardActions =
        com.kvn92.arcds.ui.components.OnboardingWizardActions(),
    val onSearchQueryChange: (String) -> Unit = {},
    val onSelectSearchResult: (SearchResultItem) -> Unit = {},
    val onDismissSearchOverlay: () -> Unit = {},
    val onOpenSearch: () -> Unit = {},
    val onSelectHub: (LauncherHub) -> Unit,
    val onSelectHubFromLeftPagesMenuTouch: (LauncherHub) -> Unit = onSelectHub,
    val onHoverLeftPagesMenuHubTouch: (LauncherHub) -> Unit = {},
    val onOpenLeftPagesMenuFromTouch: () -> Unit = {},
    val onCancelLeftPagesMenu: () -> Unit = {},
    val onOpenAppDrawer: () -> Unit = {},
    val onCloseAppDrawer: () -> Unit = {},
    val onToggleAppDrawerInlineSearch: () -> Unit = {},
    val onAppDrawerInlineSearchQueryChange: (String) -> Unit = {},
    val onFinishBootReveal: () -> Unit = {},
    val onOpenQuickPanel: () -> Unit,
    val onDismissQuickPanel: () -> Unit,
    val onToggleAppsFilter: () -> Unit,
    val onSelectWhatsNewTab: (WhatsNewTab) -> Unit = {},
    val onSelectWhatsNewHistoryIndex: (Int) -> Unit = {},
    val onOpenWhatsNewLightbox: (Int) -> Unit = {},
    val onCloseWhatsNewLightbox: () -> Unit = {},
    val onStepWhatsNewLightbox: (Int) -> Unit = {},
    val onDismissWhatsNew: () -> Unit,
    val onOpenWifi: () -> Unit,
    val onOpenBluetooth: () -> Unit,
    val onToggleMute: () -> Unit = {},
    val onToggleAutoBrightness: () -> Unit = {},
    val onToggleHaptics: () -> Unit = {},
    val onToggleDevShowAllConsoles: () -> Unit = {},
    val onToggleMenuSounds: () -> Unit = {},
    val onToggleSwapScreens: () -> Unit = {},
    val onBrightnessChange: (Float) -> Unit,
    val onRequestBrightnessPermission: () -> Unit,
    val onVolumeChange: (Float) -> Unit,
    val onOpenSystemSettings: () -> Unit,
    val onFloatingPromptAction: (String) -> Unit = {},
    val whatsNewScrollEvents: SharedFlow<Int>? = null,
    val whatsNewCommandEvents: SharedFlow<ControllerCommand>? = null,
    val pagesMenuSoundEvents: SharedFlow<LeftPagesMenuSoundEvent>? = null,
    val descriptionScrollEvents: SharedFlow<Int>? = null,
    val onShizukuAutoGrantAll: () -> Unit = {},
    val onCancelShizukuReturnClose: () -> Unit = {},
    val onOpenShizukuFromRebootReminder: () -> Unit = {},
    val onDismissShizukuRebootReminder: () -> Unit = {},
    val onStepQuickView: (Boolean) -> Unit = {},
    val onStepQuickDensity: (Boolean) -> Unit = {},
    val onStepQuickTheme: (Boolean) -> Unit = {},
    val onStepQuickSort: (Boolean) -> Unit = {},
    val onSyncQuickPanelContext: (com.kvn92.arcds.viewmodel.QuickPanelLibraryContext) -> Unit = {}
)

@Immutable
class PrimaryLibraryActions(
    val onConsoleClick: (Int) -> Unit,
    val onDeckItemFocus: (Int) -> Unit = {},
    val onDeckItemClick: (Int) -> Unit = {},
    val onDeckItemLongPress: (Int) -> Unit = {},
    val onRecentGameClick: (GameItem) -> Unit = {},
    val onContinueGameClick: (Int) -> Unit = {},
    val onSurpriseMeClick: () -> Unit = {},
    val onSmartCollectionClick: (SmartCollectionType) -> Unit = {},
    val onCustomCollectionClick: (Int) -> Unit = {},
    val onCreateCollectionClick: () -> Unit = {},
    val onCreateCollection: (name: String, pinToHome: Boolean) -> Unit = { _, _ -> },
    val onDismissCreateCollection: () -> Unit = {},
    val onCreateCollectionDraftChange: (String) -> Unit = {},
    val onCreateCollectionKeyboardDone: () -> Unit = {},
    val onManageCollectionDraftChange: (String) -> Unit = {},
    val onManageCollectionSave: (String, String) -> Unit = { _, _ -> },
    val onManageCollectionDelete: (String) -> Unit = {},
    val onManageCollectionDismiss: () -> Unit = {},
    val onManageCollectionKeyboardDone: () -> Unit = {},
    val onCreateCollectionCyclePreset: (Int) -> Unit = {},
    val onCreateCollectionTogglePin: () -> Unit = {},
    val onToggleCollectionPin: (String) -> Unit = {},
    val onDeleteCollection: (String) -> Unit = {},
    val onGameClick: (Int) -> Unit,
    val onCollectionAppClick: (Int) -> Unit = {},
    val onSelectAlphabetBucket: (Char) -> Unit = {},
    val onBack: () -> Unit,
    val onCycleSort: () -> Unit = {},
    val onCycleFilter: () -> Unit = {},
    val onToggleBatchMode: () -> Unit = {},
    val onBatchHide: (Boolean) -> Unit = {},
    val onBatchSetPlayStatus: (GamePlayStatus) -> Unit = {},
    val onBatchScrapeArt: () -> Unit = {},
    val onBatchAddToCollection: (String) -> Unit = {},
    val onOpenSupportedFiles: (String) -> Unit = {},
    val onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    val onSelectDetailIndex: (Int) -> Unit = {},
    val onActivateDetailIndex: (Int) -> Unit = {},
    val onDetailItemLongPress: (Int) -> Unit = {},
    val onTouchScrollVisibleIndexChanged: (Int) -> Unit = {},
    val onOpenQuickSortFilter: () -> Unit = {},
    val onSelectSortOption: (LibrarySortOption) -> Unit = {},
    val onSelectFilterOption: (LibraryFilterOption) -> Unit = {},
    val onResetSortFilter: () -> Unit = {},
    val onDismissQuickSortFilter: () -> Unit = {},
    val onConsoleGridColumnsChange: (Int) -> Unit = {},
    val onGamesGridColumnsChange: (Int) -> Unit = {}
)

@Immutable
class PrimaryGameModalActions(
    val onLaunch: (GameItem) -> Unit = {},
    val onChooseDisc: (GameItem) -> Unit = {},
    val onToggleFavorite: (GameItem) -> Unit = {},
    val onSetPlayStatus: (gameId: String, status: GamePlayStatus) -> Unit = { _, _ -> },
    val onSetEmulatorOverride: (gameId: String, profileId: String?, core: String?) -> Unit = { _, _, _ -> },
    val onToggleCollection: (collectionId: String, gameId: String) -> Unit = { _, _ -> },
    val onScrapeArt: (GameItem) -> Unit = {},
    val onAttachGuide: (String) -> Unit = {},
    val onPickLocalArt: (String, LocalArtSlot) -> Unit = { _, _ -> },
    val onPickVideoSnap: (String) -> Unit = {},
    val onResetCustomMedia: (String) -> Unit = {},
    val onSaveTitle: (gameId: String, title: String) -> Unit = { _, _ -> },
    val onSaveRaId: (gameId: String, raId: String) -> Unit = { _, _ -> },
    val onSaveNotes: (gameId: String, notes: String) -> Unit = { _, _ -> },
    val onToggleHidden: (gameId: String, hidden: Boolean) -> Unit = { _, _ -> },
    val onDismissMenu: () -> Unit = {},
    val onDrawerSelectTab: (ActionDrawerTab) -> Unit = {},
    val onOpenTextEdit: (GameTextEditField) -> Unit = {},
    val onDismissTextEdit: () -> Unit = {},
    val onTextEditDraftChange: (String) -> Unit = {},
    val onTextEditKeyboardDone: () -> Unit = {},
    val onDiscSelected: (GameItem, DiscEntry) -> Unit = { _, _ -> },
    val onDiscPickerDismiss: () -> Unit = {},
    val onLaunchErrorRetry: () -> Unit = {},
    val onLaunchErrorOpenApp: () -> Unit = {},
    val onLaunchErrorChangeEmulator: () -> Unit = {},
    val onLaunchErrorDismiss: () -> Unit = {},
    val onNonRaWarningSwitchAndPlay: () -> Unit = {},
    val onNonRaWarningGetRecommended: () -> Unit = {},
    val onNonRaWarningPlayAnyway: () -> Unit = {},
    val onNonRaWarningToggleSkip: () -> Unit = {},
    val onNonRaWarningCancel: () -> Unit = {},
    val onRunningSwitchCloseAndPlay: () -> Unit = {},
    val onRunningSwitchKeepRunning: () -> Unit = {},
    val onRunningSwitchCancel: () -> Unit = {},
    val onCloseRunningEmulator: () -> Unit = {},
    val onBrowseLaunchBoxMedia: (GameItem) -> Unit = {},
    val onDismissLaunchBoxPicker: () -> Unit = {},
    val onApplyLaunchBoxSlot: (GameItem, com.kvn92.arcds.data.model.LaunchBoxMediaSlot, String, Int) -> Unit = { _, _, _, _ -> },
    val onApplyLaunchBoxAll: (GameItem, com.kvn92.arcds.data.model.LaunchBoxResolvedMedia) -> Unit = { _, _ -> },
    val onSyncLaunchBoxForPicker: (GameItem) -> Unit = {},
    val launchBoxPickerCommands: kotlinx.coroutines.flow.SharedFlow<ControllerCommand>? = null
)

@Immutable
class PrimaryAppsActions(
    val onItemClick: (Int) -> Unit,
    val onItemLongPress: (Int) -> Unit = {},
    val onSelectCategory: (AppsFilter, Boolean) -> Unit = { _, _ -> },
    val onSelectAlphabetBucket: (Char) -> Unit = {},
    val onLaunchFromMenu: (InstalledAppInfo) -> Unit = {},
    val onLaunchOnScreen: (InstalledAppInfo, AppLaunchScreen) -> Unit = { app, _ -> onLaunchFromMenu(app) },
    val onSetPreferredScreen: (InstalledAppInfo, PreferredAppScreen) -> Unit = { _, _ -> },
    val onSetCustomCategory: (InstalledAppInfo, AppCategoryOverride) -> Unit = { _, _ -> },
    val onTogglePinToHome: (InstalledAppInfo) -> Unit = {},
    val onToggleInCollection: (collectionId: String, packageName: String) -> Unit = { _, _ -> },
    val onDismissMenu: () -> Unit = {},
    val onDrawerSelectTab: (ActionDrawerTab) -> Unit = {},
    val onRefresh: () -> Unit = {}
)

@Immutable
class PrimaryRommActions(
    val onSyncClick: () -> Unit = {},
    val onGameClick: (Int) -> Unit = {},
    val onDeckItemFocus: (Int) -> Unit = {},
    val onDeckItemClick: (Int) -> Unit = {},
    val onBack: () -> Unit = {},
    val onCycleSort: () -> Unit = {},
    val onCycleFilter: () -> Unit = {},
    val onSelectSystemFilter: (String?) -> Unit = {},
    val onToggleBatchMode: () -> Unit = {},
    val onToggleSelectAll: () -> Unit = {},
    val onDownloadSelectedBatch: () -> Unit = {},
    val onSelectAlphabetBucket: (Char) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenDownloads: () -> Unit = {},
    val onLoginFocusSlotChange: (RommLoginSlot) -> Unit = {},
    val onAuthModeChange: (RommAuthMode) -> Unit = {},
    val onPrioritizeVisibleCovers: (Collection<String>) -> Unit = {},
    val onCheckHighResCached: (String?) -> Boolean = { false },
    val onSelectDetailIndex: (Int) -> Unit = {},
    val onActivateDetailIndex: (Int) -> Unit = {},
    val onDetailItemLongPress: (Int) -> Unit = {},
    val onTouchScrollVisibleIndexChanged: (Int) -> Unit = {},
    val onOpenQuickSortFilter: () -> Unit = {},
    val onSelectSortOption: (LibrarySortOption) -> Unit = {},
    val onSelectInstallFilter: (RommInstallFilter) -> Unit = {},
    val onResetSortFilter: () -> Unit = {},
    val onDismissQuickSortFilter: () -> Unit = {},
    val onActivateActionMenuRow: (Int) -> Unit = {},
    val onDismissActionMenu: () -> Unit = {},
    val onConsoleGridColumnsChange: (Int) -> Unit = {},
    val onGamesGridColumnsChange: (Int) -> Unit = {}
)

@Immutable
class PrimaryRaActions(
    val onRefreshClick: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onLoginFocusSlotChange: (ServiceLoginFocusSlot) -> Unit = {},
    val onOpenGameChecklist: (Int) -> Unit = {},
    val onOpenRecentUnlock: (Int) -> Unit = {},
    val onCloseGameChecklist: () -> Unit = {},
    val onSelectTab: (TrophyRoomTab) -> Unit = {},
    val onSelectChecklistFilter: (CompanionTrophyFilter) -> Unit = {},
    val onRefreshChecklist: () -> Unit = {},
    val onTogglePinAchievement: (String, String) -> Unit = { _, _ -> },
    val onPlayLocalGame: (String) -> Unit = {},
    val onOpenGuideForGame: (String) -> Unit = {}
)

@Immutable
class PrimaryDownloadsActions(
    val onSelectCategory: (DownloadsCategory, Boolean) -> Unit = { _, _ -> },
    val onToggleItem: (String) -> Unit = {},
    val onCancelItem: (String) -> Unit = {},
    val onPauseAll: () -> Unit = {},
    val onResumeAll: () -> Unit = {},
    val onClearFinished: () -> Unit = {},
    val onOpenRomm: () -> Unit = {},
    val onTriggerAppUpdate: () -> Unit = {},
    val onOpenWhatsNew: () -> Unit = {},
    val onStartArtworkScrape: (ScrapeQueueMode) -> Unit = {},
    val onCancelArtworkQueue: () -> Unit = {},
    val onOpenSettings: () -> Unit = {}
)

@Composable
fun PrimaryLauncherSurface(
    shellState: PrimaryShellState,
    libraryUiState: LibraryUiState,
    appsUiState: AppsUiState,
    rommUiState: RommUiState,
    raUiState: RetroAchievementsUiState,
    downloadsUiState: DownloadsUiState,
    settingsUiState: SettingsUiState,
    shellActions: PrimaryShellActions,
    libraryActions: PrimaryLibraryActions,
    gameModalActions: PrimaryGameModalActions,
    appsActions: PrimaryAppsActions,
    rommActions: PrimaryRommActions,
    raActions: PrimaryRaActions,
    downloadsActions: PrimaryDownloadsActions,
    onSettingsEvent: (SettingsUiEvent) -> Unit,
    settingsSubPageCommands: SharedFlow<ControllerCommand> = MutableSharedFlow(),
    modifier: Modifier = Modifier
) {
    val activeHub = shellState.activeHub
    val systemStatus = shellState.systemStatus
    val isQuickPanelOpen = shellState.isQuickPanelOpen
    val quickPanelFocusedIndex = shellState.quickPanelFocusedIndex
    val leftPagesMenuState = shellState.leftPagesMenuState
    val appDrawerState = shellState.appDrawerState
    val isBootRevealVisible = shellState.isBootRevealVisible
    val whatsNewDigest = shellState.whatsNewDigest
    val whatsNewTab = shellState.whatsNewTab
    val whatsNewHistoryIndex = shellState.whatsNewHistoryIndex
    val whatsNewLightboxIndex = shellState.whatsNewLightboxIndex
    val statusBanner = shellState.statusBanner
    val controllerActivityPulse = shellState.controllerActivityPulse
    val isSingleScreenMode = shellState.isSingleScreenMode
    val hasDualScreen = shellState.hasDualScreen
    val isTouchOnlyMode = shellState.isTouchOnlyMode
    val isPermissionsChecklistOpen = shellState.isPermissionsChecklistOpen
    val permissionsChecklistIsFirstRun = shellState.permissionsChecklistIsFirstRun
    val permissionsChecklistFocusedIndex = shellState.permissionsChecklistFocusedIndex
    val onboardingState = shellState.onboardingState
    val launchIgnition = shellState.launchIgnition
    val isSearchOverlayOpen = shellState.isSearchOverlayOpen
    val searchQuery = shellState.searchQuery
    val searchResults = shellState.searchResults
    val searchOverlayFocusedIndex = shellState.searchOverlayFocusedIndex
    val searchKeyboardPulse = shellState.searchKeyboardPulse
    val keyboardState = shellState.keyboardState
    val consoleKeyboardController = shellState.consoleKeyboardController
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
        com.kvn92.arcds.data.model.UiSoundPack.MUTED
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
    val keyboardSoundPlayer = remember { ConsoleUiSoundPlayer() }
    DisposableEffect(Unit) {
        onDispose { keyboardSoundPlayer.release() }
    }

    var previousHubOrdinal by remember { mutableIntStateOf(activeHub.ordinal) }
    var previousQuickPanelOpen by remember { mutableStateOf(isQuickPanelOpen) }
    var previousAppDrawerOpenState by remember { mutableStateOf(appDrawerState.isOpen) }
    var previousGameDrawerOpen by remember { mutableStateOf(libraryUiState.actionMenuGame != null) }
    var previousGameDrawerTab by remember { mutableStateOf(libraryUiState.actionDrawerTab) }
    var previousAppMenuOpen by remember { mutableStateOf(appsUiState.actionMenuApp != null) }
    var previousAppMenuTab by remember { mutableStateOf(appsUiState.actionDrawerTab) }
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
        onboardingState.isOpen -> "onboard:${onboardingState.stepIndex}:${onboardingState.focusedRowIndex}:${settingsUiState.preferences.uiSoundPack.name}:${settingsUiState.preferences.themePack.name}"
        isPermissionsChecklistOpen -> "perms:$permissionsChecklistFocusedIndex"
        isSearchOverlayOpen -> "search:$searchOverlayFocusedIndex"
        libraryUiState.manageCollectionTarget != null -> "mgcol:${libraryUiState.manageCollectionFocusedRow}"
        libraryUiState.activeTextEditField != null -> "txtedit:${libraryUiState.textEditFocusedSlot}"
        libraryUiState.showCreateCollectionDialog -> "newcol:${libraryUiState.createCollectionFocusedRow}:${libraryUiState.createCollectionPresetIndex}"
        libraryUiState.discPickerGame != null -> "disc:${libraryUiState.discPickerFocusedIndex}"
        libraryUiState.showQuickSortFilterDialog -> "libqsf:${libraryUiState.quickSortFilterFocusIndex}"
        libraryUiState.actionMenuGame != null -> "gdrawer:${libraryUiState.actionDrawerTab.name}:${libraryUiState.actionDrawerFocusedIndex}"
        rommUiState.showQuickSortFilterDialog -> "rommqsf:${rommUiState.quickSortFilterFocusIndex}"
        rommUiState.actionMenuGame != null -> "rommdrawer:${rommUiState.actionMenuFocusedIndex}"
        libraryUiState.runningEmulatorSwitchPrompt != null -> "switchprompt:${libraryUiState.runningEmulatorSwitchPrompt.focusedActionIndex}"
        libraryUiState.nonRaLaunchWarning != null -> "nonra:${libraryUiState.nonRaLaunchWarning.focusedActionIndex}"
        appsUiState.actionMenuApp != null -> "adrawer:${appsUiState.actionDrawerTab.name}:${appsUiState.actionMenuFocusedIndex}"
        isQuickPanelOpen -> "quick:$quickPanelFocusedIndex"
        isSingleScreenMode && appDrawerState.isOpen -> "apps:${appsUiState.paneFocus.name}:${appsUiState.activeFilter}:${appsUiState.focusedIndex}:${appsUiState.alphabetBar.isFocused}"
        activeHub == LauncherHub.LIBRARY -> "lib:${libraryUiState.selectedConsole?.id}:${libraryUiState.selectedSmartCollection?.id}:${libraryUiState.selectedCustomCollection?.id}:${libraryUiState.focusedIndex}:${libraryUiState.alphabetBar.isFocused}"
        activeHub == LauncherHub.ROMM -> "romm:${rommUiState.isInDetailView}:${rommUiState.selectedConsole?.id}:${rommUiState.deckFocusedIndex}:${rommUiState.focusedIndex}:${rommUiState.alphabetBar.isFocused}"
        activeHub == LauncherHub.RETRO_ACHIEVEMENTS -> "ra:${raUiState.selectedGame?.gameId}:${raUiState.focusedIndex}:${raUiState.checklistFilter.name}:${raUiState.checklistFocusedIndex}"
        activeHub == LauncherHub.DOWNLOADS -> "dl:${downloadsUiState.paneFocus.name}:${downloadsUiState.selectedCategory.name}:${downloadsUiState.focusedIndex}"
        activeHub == LauncherHub.SETTINGS && settingsUiState.isSettingsSearchOpen ->
            "setsearch:${settingsUiState.settingsSearchFocusedIndex}"
        activeHub == LauncherHub.SETTINGS && settingsUiState.activeDeveloperSheet != null ->
            "devsheet:${settingsUiState.activeDeveloperSheet.name}:${settingsUiState.developerSheetFocusedIndex}"
        activeHub == LauncherHub.SETTINGS -> "set:${settingsUiState.paneFocus.name}:${settingsUiState.selectedCategory.name}:${settingsUiState.focusedIndex}:${settingsUiState.emulatorDialogFocusedIndex}:${settingsUiState.emulatorPaneFocus.name}:${settingsUiState.emulatorCoreFocusedIndex}"
        else -> ""
    }
    var previousFocusKey by remember { mutableStateOf(focusKey) }
    var previousPermissionsOpen by remember { mutableStateOf(isPermissionsChecklistOpen) }
    var previousOnboardingOpen by remember { mutableStateOf(onboardingState.isOpen) }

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
    LaunchedEffect(shellActions.pagesMenuSoundEvents) {
        val events = shellActions.pagesMenuSoundEvents ?: return@LaunchedEffect
        events.collect { evt ->
            when (evt) {
                LeftPagesMenuSoundEvent.STEP -> soundPlayer.playTick()
                LeftPagesMenuSoundEvent.COMMIT -> soundPlayer.playConfirm()
                LeftPagesMenuSoundEvent.CANCEL -> soundPlayer.playBack()
            }
        }
    }
    LaunchedEffect(appsUiState.actionMenuApp != null) {
        val open = appsUiState.actionMenuApp != null
        if (open != previousAppMenuOpen) {
            soundPlayer.playSwoosh(rising = open)
            previousAppMenuOpen = open
        }
    }
    LaunchedEffect(appsUiState.actionDrawerTab) {
        if (appsUiState.actionDrawerTab != previousAppMenuTab) {
            if (appsUiState.actionMenuApp != null) {
                soundPlayer.playSwoosh(rising = appsUiState.actionDrawerTab == ActionDrawerTab.DETAILS)
            }
            previousAppMenuTab = appsUiState.actionDrawerTab
        }
    }
    LaunchedEffect(isPermissionsChecklistOpen) {
        if (isPermissionsChecklistOpen != previousPermissionsOpen) {
            soundPlayer.playSwoosh(rising = isPermissionsChecklistOpen)
            previousPermissionsOpen = isPermissionsChecklistOpen
        }
    }
    LaunchedEffect(onboardingState.isOpen) {
        if (onboardingState.isOpen != previousOnboardingOpen) {
            soundPlayer.playSwoosh(rising = onboardingState.isOpen)
            previousOnboardingOpen = onboardingState.isOpen
        }
    }
    LaunchedEffect(appDrawerState.isOpen) {
        if (appDrawerState.isOpen != previousAppDrawerOpenState) {
            soundPlayer.playSwoosh(rising = appDrawerState.isOpen)
            previousAppDrawerOpenState = appDrawerState.isOpen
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
    val isCenteredPopupOpen = libraryUiState.runningEmulatorSwitchPrompt != null ||
        libraryUiState.nonRaLaunchWarning != null ||
        libraryUiState.launchError != null ||
        libraryUiState.discPickerGame != null ||
        libraryUiState.showCreateCollectionDialog ||
        libraryUiState.manageCollectionTarget != null ||
        libraryUiState.activeTextEditField != null ||
        isSearchOverlayOpen ||
        settingsUiState.pendingFolderResetRow != null ||
        settingsUiState.pendingBackupRestore != null ||
        settingsUiState.isSettingsSearchOpen ||
        settingsUiState.activeDeveloperSheet != null
    val backdropScrimAlpha = 0.72f
    val hasModalOpen = isQuickPanelOpen ||
        leftPagesMenuState.isVisible ||
        (isSingleScreenMode && appDrawerState.isOpen) ||
        onboardingState.isOpen ||
        isPermissionsChecklistOpen ||
        isSearchOverlayOpen ||
        whatsNewDigest != null ||
        libraryUiState.actionMenuGame != null ||
        libraryUiState.showQuickSortFilterDialog ||
        rommUiState.actionMenuGame != null ||
        rommUiState.showQuickSortFilterDialog ||
        appsUiState.actionMenuApp != null ||
        libraryUiState.discPickerGame != null ||
        libraryUiState.showCreateCollectionDialog ||
        libraryUiState.manageCollectionTarget != null ||
        (isSingleScreenMode && keyboardState.isOpen) ||
        libraryUiState.launchError != null ||
        libraryUiState.nonRaLaunchWarning != null ||
        libraryUiState.runningEmulatorSwitchPrompt != null ||
        settingsUiState.hasOpenModal ||
        settingsUiState.showControllerShortcutsGuide ||
        launchIgnition != null
    // Emulator Profiles is a full-screen workspace (not a popup), so it keeps the idle bottom button glyphs.
    val isEmulatorProfilesPageOpen = activeHub == LauncherHub.SETTINGS &&
        settingsUiState.showEmulatorDialog &&
        settingsUiState.appPickerConsoleId == null &&
        !settingsUiState.showCustomEmulatorDialog
    val promptsBlockedByModal = if (isEmulatorProfilesPageOpen) {
        hasModalOpen && (isQuickPanelOpen || leftPagesMenuState.isVisible || (isSingleScreenMode && appDrawerState.isOpen) ||
            isPermissionsChecklistOpen || isSearchOverlayOpen || whatsNewDigest != null ||
            (isSingleScreenMode && keyboardState.isOpen) || launchIgnition != null)
    } else {
        hasModalOpen
    }

    val promptMode = settingsUiState.preferences.floatingPromptMode
    var promptsIdleVisible by remember { mutableStateOf(false) }
    var topHudIdleVisible by remember { mutableStateOf(false) }

    val isInGameGridFolder =
        (activeHub == LauncherHub.LIBRARY && libraryUiState.isInDetailView) ||
            (activeHub == LauncherHub.ROMM && rommUiState.isInDetailView)

    LaunchedEffect(
        promptMode,
        controllerActivityPulse,
        isTouchOnlyMode,
        activeHub,
        hasModalOpen,
        settingsUiState.paneFocus,
        libraryUiState.isInDetailView,
        libraryUiState.landingSection,
        rommUiState.isInDetailView,
        raUiState.selectedGame?.gameId,
        appsUiState.paneFocus,
        downloadsUiState.paneFocus,
        downloadsUiState.selectedCategory,
        promptsBlockedByModal,
        settingsUiState.emulatorPaneFocus,
        settingsUiState.emulatorRailFocusedIndex,
        settingsUiState.emulatorCoreFocusedIndex
    ) {
        // Hybrid Mode keeps controller prompts active and tappable even after finger taps.
        // Touch-Only Mode hides controller prompts completely.
        if (!promptMode.enabled || promptsBlockedByModal || isTouchOnlyMode) {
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
        isSingleScreenMode,
        isTouchOnlyMode,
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
        // Both Single Screen (42% left pane) and Dual Screen (Bottom Screen art + metadata)
        // already display Clear Logo + Title + metadata cleanly, so keep Top Screen grid unobstructed.
        topHudIdleVisible = false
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

    CompositionLocalProvider(
        LocalPlatformStyle provides activeStyle,
        LocalIsTouchOnlyMode provides isTouchOnlyMode,
        LocalIsDualScreenMode provides hasDualScreen
    ) {
        val canLiveBlurStage = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
            !reduceMotion &&
            !settingsUiState.preferences.batterySaverMode
        val isAnyTwinBladeOpen = leftPagesMenuState.isPresenting || isQuickPanelOpen || isRightDrawerOpen
        val stageMenuBlurDp = if (canLiveBlurStage && isAnyTwinBladeOpen) 8.dp else 0.dp
        val menuPromptHideAlpha by animateFloatAsState(
            targetValue = if (leftPagesMenuState.isPresenting) 0f else 1f,
            animationSpec = if (reduceMotion) {
                androidx.compose.animation.core.snap()
            } else {
                tween(
                    durationMillis = if (leftPagesMenuState.isPresenting) 160 else 320,
                    easing = FastOutSlowInEasing
                )
            },
            label = "menuPromptHideAlpha"
        )

        Box(
            modifier = modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (stageMenuBlurDp > 0.dp) {
                            Modifier.blur(stageMenuBlurDp)
                        } else {
                            Modifier
                        }
                    )
            ) {
                val isBackdropOccluded = hasModalOpen ||
                    isAnyTwinBladeOpen ||
                    isSearchOverlayOpen ||
                    (isSingleScreenMode && appDrawerState.isOpen) ||
                    isQuickPanelOpen ||
                    isRightDrawerOpen ||
                    isCenteredPopupOpen ||
                    isPermissionsChecklistOpen ||
                    settingsUiState.showDeveloperLogsModal ||
                    settingsUiState.showAboutArcDsModal ||
                    settingsUiState.showCreditsModal ||
                    settingsUiState.showScraperQueueModal ||
                    settingsUiState.showLaunchBoxOptionsModal ||
                    settingsUiState.showScreenRoutingModal ||
                    libraryUiState.launchBoxPickerGame != null
                val isSingleScreenGameLibrary = isSingleScreenMode && (
                    (activeHub == LauncherHub.LIBRARY && libraryUiState.isInDetailView) ||
                        (activeHub == LauncherHub.ROMM && rommUiState.isInDetailView)
                    )
                val focusedGameBoxArtUrl = when {
                    activeHub == LauncherHub.LIBRARY && libraryUiState.isInDetailView -> {
                        val game = libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
                        game?.boxArtUrl?.takeIf { it.isNotBlank() }
                            ?: game?.heroArtUrl?.takeIf { it.isNotBlank() }
                    }
                    activeHub == LauncherHub.ROMM && rommUiState.isInDetailView -> {
                        val game = rommUiState.cloudGames.getOrNull(rommUiState.focusedIndex)
                        game?.boxArtUrl?.takeIf { it.isNotBlank() }
                            ?: game?.heroArtUrl?.takeIf { it.isNotBlank() }
                    }
                    else -> null
                }
                val useStaticArtBackdrop = isSingleScreenGameLibrary &&
                    settingsUiState.preferences.animatedBackground == com.kvn92.arcds.data.model.AnimatedBackgroundStyle.OFF
                val backdropArtUrl = if (useStaticArtBackdrop) activeArtUrl else null
                val focusedConsoleIdForSpotlights = resolveFocusedConsoleIdForSpotlights(
                    activeHub = activeHub,
                    libraryUiState = libraryUiState,
                    rommUiState = rommUiState,
                    visualLibraryDeckIndex = visualLibraryDeckIndex,
                    visualRommDeckIndex = visualRommDeckIndex
                )
                val rawBackdropStyle = if (
                    settingsUiState.preferences.animatedBackground == com.kvn92.arcds.data.model.AnimatedBackgroundStyle.DUAL_SPOTLIGHTS
                ) {
                    ConsolePlatformPalette.spotlightStyleForConsoleOrSignature(focusedConsoleIdForSpotlights)
                } else {
                    activeStyle
                }
                val backdropPlatformStyle = com.kvn92.arcds.ui.theme.rememberConsoleAndGameBackdropStyle(
                    baseStyle = rawBackdropStyle,
                    gameArtUrl = focusedGameBoxArtUrl,
                    reduceMotion = reduceMotion
                )
                AtmosphericBackdrop(
                    artUrl = backdropArtUrl,
                    platformStyle = backdropPlatformStyle,
                    wallpaperUrl = null,
                    animatedBackground = settingsUiState.preferences.animatedBackground,
                    backgroundMotion = settingsUiState.preferences.backgroundMotionMode,
                    debounceMs = if (activeHub == LauncherHub.ROMM && rommUiState.isInDetailView) 200L else 120L,
                    lowResHint = activeHub == LauncherHub.ROMM,
                    pauseAnimation = isBackdropOccluded,
                    backdropBrightnessPercent = com.kvn92.arcds.data.model.CarouselCustomizationConfig.Default.backdropBrightnessPercent,
                    artAlphaOverride = if (useStaticArtBackdrop) 0.38f else null,
                    addReadabilityVignette = useStaticArtBackdrop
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
                    val effectiveShowFloatingPrompts = promptMode.enabled &&
                        settingsUiState.preferences.showFloatingPrompts &&
                        !isTouchOnlyMode
                    val isFullBleedSurface =
                        (hub == LauncherHub.LIBRARY && !libraryUiState.isInDetailView) ||
                            (hub == LauncherHub.ROMM && rommUiState.isConfigured && !rommUiState.isInDetailView)
                    val hubContainerModifier = if (isFullBleedSurface || settingsUiState.preferences.immersiveModeEnabled) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    }
                    Box(modifier = hubContainerModifier) {
                        when (hub) {
                        LauncherHub.LIBRARY -> LibraryScreen(
                            uiState = libraryUiState,
                            onConsoleClick = libraryActions.onConsoleClick,
                            onDeckItemFocus = libraryActions.onDeckItemFocus,
                            onDeckItemClick = libraryActions.onDeckItemClick,
                            onDeckItemLongPress = libraryActions.onDeckItemLongPress,
                            onRecentGameClick = libraryActions.onRecentGameClick,
                            onVisualDeckIndexChange = { visualLibraryDeckIndex = it },
                            onContinueGameClick = libraryActions.onContinueGameClick,
                            onSurpriseMeClick = libraryActions.onSurpriseMeClick,
                            onSmartCollectionClick = libraryActions.onSmartCollectionClick,
                            onCustomCollectionClick = libraryActions.onCustomCollectionClick,
                            onCreateCollectionClick = libraryActions.onCreateCollectionClick,
                            onToggleCollectionPin = libraryActions.onToggleCollectionPin,
                            onDeleteCollection = libraryActions.onDeleteCollection,
                            onOpenSearch = shellActions.onOpenSearch,
                            onGameClick = libraryActions.onGameClick,
                            onCollectionAppClick = libraryActions.onCollectionAppClick,
                            onSelectAlphabetBucket = libraryActions.onSelectAlphabetBucket,
                            onBackToConsoles = libraryActions.onBack,
                            onCycleSort = libraryActions.onCycleSort,
                            onCycleFilter = libraryActions.onCycleFilter,
                            onToggleBatchMode = libraryActions.onToggleBatchMode,
                            onBatchHide = libraryActions.onBatchHide,
                            onBatchSetPlayStatus = libraryActions.onBatchSetPlayStatus,
                            onBatchScrapeArt = libraryActions.onBatchScrapeArt,
                            onBatchAddToCollection = libraryActions.onBatchAddToCollection,
                            onOpenSupportedFiles = libraryActions.onOpenSupportedFiles,
                            onPrioritizeVisibleCovers = libraryActions.onPrioritizeVisibleCovers,
                            onSelectDetailIndex = libraryActions.onSelectDetailIndex,
                            onActivateDetailIndex = libraryActions.onActivateDetailIndex,
                            onDetailItemLongPress = libraryActions.onDetailItemLongPress,
                            onTouchScrollVisibleIndexChanged = libraryActions.onTouchScrollVisibleIndexChanged,
                            onOpenQuickSortFilter = libraryActions.onOpenQuickSortFilter,
                            onSelectSortOption = libraryActions.onSelectSortOption,
                            onSelectFilterOption = libraryActions.onSelectFilterOption,
                            onResetSortFilter = libraryActions.onResetSortFilter,
                            onDismissQuickSortFilter = libraryActions.onDismissQuickSortFilter,
                            descriptionScrollEvents = shellActions.descriptionScrollEvents,
                            isSingleScreenMode = isSingleScreenMode,
                            isTouchOnlyMode = isTouchOnlyMode,
                            showFloatingPrompts = effectiveShowFloatingPrompts,
                            onConsoleGridColumnsChange = libraryActions.onConsoleGridColumnsChange,
                            onGamesGridColumnsChange = libraryActions.onGamesGridColumnsChange
                        )
                        LauncherHub.ROMM -> RommScreen(
                            uiState = rommUiState,
                            onSyncClick = rommActions.onSyncClick,
                            onGameClick = rommActions.onGameClick,
                            onDeckItemFocus = rommActions.onDeckItemFocus,
                            onDeckItemClick = rommActions.onDeckItemClick,
                            onVisualDeckIndexChange = { visualRommDeckIndex = it },
                            onBackToConsoles = rommActions.onBack,
                            onCycleSort = rommActions.onCycleSort,
                            onCycleFilter = rommActions.onCycleFilter,
                            onSelectSystemFilter = rommActions.onSelectSystemFilter,
                            onToggleBatchMode = rommActions.onToggleBatchMode,
                            onToggleSelectAll = rommActions.onToggleSelectAll,
                            onDownloadSelectedBatch = rommActions.onDownloadSelectedBatch,
                            onSelectAlphabetBucket = rommActions.onSelectAlphabetBucket,
                            onOpenSettings = rommActions.onOpenSettings,
                            onOpenDownloads = rommActions.onOpenDownloads,
                            onOpenSearch = shellActions.onOpenSearch,
                            onConnectRomm = { url, user, pass, token, mode ->
                                onSettingsEvent(SettingsUiEvent.SaveRommConfig(url, user, pass, token, mode))
                            },
                            loginBusy = settingsUiState.rommLoginBusy,
                            loginError = settingsUiState.rommLoginError,
                            loginFailedSlots = settingsUiState.rommLoginFailedSlots,
                            loginErrorFocusSlot = settingsUiState.rommLoginFocusSlot,
                            loginErrorPulse = settingsUiState.rommLoginErrorPulse,
                            onLoginFocusSlotChange = rommActions.onLoginFocusSlotChange,
                            onAuthModeChange = rommActions.onAuthModeChange,
                            onPrioritizeVisibleCovers = rommActions.onPrioritizeVisibleCovers,
                            onCheckHighResCached = rommActions.onCheckHighResCached,
                            isSingleScreenMode = isSingleScreenMode,
                            isTouchOnlyMode = isTouchOnlyMode,
                            onSelectDetailIndex = rommActions.onSelectDetailIndex,
                            onActivateDetailIndex = rommActions.onActivateDetailIndex,
                            onDetailItemLongPress = rommActions.onDetailItemLongPress,
                            onTouchScrollVisibleIndexChanged = rommActions.onTouchScrollVisibleIndexChanged,
                            onOpenQuickSortFilter = rommActions.onOpenQuickSortFilter,
                            onSelectSortOption = rommActions.onSelectSortOption,
                            onSelectInstallFilter = rommActions.onSelectInstallFilter,
                            onResetSortFilter = rommActions.onResetSortFilter,
                            onDismissQuickSortFilter = rommActions.onDismissQuickSortFilter,
                            onActivateActionMenuRow = rommActions.onActivateActionMenuRow,
                            onDismissActionMenu = rommActions.onDismissActionMenu,
                            descriptionScrollEvents = shellActions.descriptionScrollEvents,
                            showFloatingPrompts = effectiveShowFloatingPrompts,
                            onConsoleGridColumnsChange = rommActions.onConsoleGridColumnsChange,
                            onGamesGridColumnsChange = rommActions.onGamesGridColumnsChange
                        )
                        LauncherHub.RETRO_ACHIEVEMENTS -> RetroAchievementsScreen(
                            uiState = raUiState,
                            onRefreshClick = raActions.onRefreshClick,
                            onOpenSettings = raActions.onOpenSettings,
                            onConnectRa = { user, key ->
                                onSettingsEvent(SettingsUiEvent.SaveRaConfig(user, key))
                            },
                            loginBusy = settingsUiState.raLoginBusy,
                            loginError = settingsUiState.raLoginError,
                            loginFailedSlots = settingsUiState.raLoginFailedSlots,
                            loginErrorFocusSlot = settingsUiState.raLoginFocusSlot,
                            loginErrorPulse = settingsUiState.raLoginErrorPulse,
                            onLoginFocusSlotChange = raActions.onLoginFocusSlotChange,
                            onSelectTab = raActions.onSelectTab,
                            onOpenGameChecklist = raActions.onOpenGameChecklist,
                            onOpenRecentUnlock = raActions.onOpenRecentUnlock,
                            onCloseGameChecklist = raActions.onCloseGameChecklist,
                            onSelectChecklistFilter = raActions.onSelectChecklistFilter,
                            onRefreshChecklist = raActions.onRefreshChecklist,
                            onTogglePinAchievement = raActions.onTogglePinAchievement,
                            onPlayLocalGame = raActions.onPlayLocalGame,
                            onOpenGuideForGame = raActions.onOpenGuideForGame,
                            isTouchOnlyMode = isTouchOnlyMode,
                            hasDualScreen = hasDualScreen,
                            showFloatingPrompts = effectiveShowFloatingPrompts
                        )
                        LauncherHub.DOWNLOADS -> DownloadsScreen(
                            uiState = downloadsUiState,
                            onSelectCategory = downloadsActions.onSelectCategory,
                            onToggleItem = downloadsActions.onToggleItem,
                            onCancelItem = downloadsActions.onCancelItem,
                            onPauseAll = downloadsActions.onPauseAll,
                            onResumeAll = downloadsActions.onResumeAll,
                            onClearFinished = downloadsActions.onClearFinished,
                            onOpenRomm = downloadsActions.onOpenRomm,
                            onTriggerAppUpdate = downloadsActions.onTriggerAppUpdate,
                            onOpenWhatsNew = downloadsActions.onOpenWhatsNew,
                            onStartArtworkScrape = downloadsActions.onStartArtworkScrape,
                            onCancelArtworkQueue = downloadsActions.onCancelArtworkQueue,
                            onOpenSettings = downloadsActions.onOpenSettings,
                            showFloatingPrompts = effectiveShowFloatingPrompts
                        )
                        LauncherHub.SETTINGS -> SettingsScreen(
                            uiState = settingsUiState,
                            onEvent = onSettingsEvent,
                            subPageCommands = settingsSubPageCommands,
                            showFloatingPrompts = effectiveShowFloatingPrompts
                        )
                        }
                    }
                }

                val isGamesCarouselActive = (
                    activeHub == LauncherHub.LIBRARY &&
                        libraryUiState.isInDetailView &&
                        (libraryUiState.gamesScreenConfig.viewEngine == com.kvn92.arcds.data.model.LibraryViewEngine.CAROUSEL_3D ||
                            libraryUiState.gamesScreenConfig.viewEngine == com.kvn92.arcds.data.model.LibraryViewEngine.BOOKSHELF)
                    ) || (
                    activeHub == LauncherHub.ROMM &&
                        rommUiState.isInDetailView &&
                        (rommUiState.gamesScreenConfig.viewEngine == com.kvn92.arcds.data.model.LibraryViewEngine.CAROUSEL_3D ||
                            rommUiState.gamesScreenConfig.viewEngine == com.kvn92.arcds.data.model.LibraryViewEngine.BOOKSHELF)
                    )
                if (isInGameGridFolder && !isGamesCarouselActive && topHudAlpha > 0.005f) {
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

                val effectivePromptAlpha = promptAlpha * menuPromptHideAlpha
                if (effectivePromptAlpha > 0.005f) {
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
                                    alpha = effectivePromptAlpha
                                    translationY = promptDriftPx
                                }
                        ) {
                            ConsoleFloatingPromptBar(
                                leftPrompts = leftPrompts,
                                rightPrompts = rightPrompts,
                                accentColor = activeStyle.primaryAccent,
                                onPromptClick = shellActions.onFloatingPromptAction
                            )
                        }
                    }
                }
            }

            if (isSingleScreenMode && !appDrawerState.isOpen && !hasModalOpen) {
                AppDrawerBottomSwipeTrigger(
                    onOpenAppDrawer = shellActions.onOpenAppDrawer,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(14f)
                )
            }

            if (isSingleScreenMode) {
                SingleScreenAppDrawerOverlay(
                    visible = appDrawerState.isOpen,
                    uiState = appsUiState,
                    onDismiss = shellActions.onCloseAppDrawer,
                    onToggleInlineSearch = shellActions.onToggleAppDrawerInlineSearch,
                    onInlineSearchQueryChange = shellActions.onAppDrawerInlineSearchQueryChange,
                    onAppClick = appsActions.onItemClick,
                    onAppLongPress = appsActions.onItemLongPress,
                    onSelectCategory = appsActions.onSelectCategory,
                    onSelectAlphabetBucket = appsActions.onSelectAlphabetBucket,
                    onAppLaunchFromMenu = appsActions.onLaunchFromMenu,
                    onAppLaunchOnScreen = appsActions.onLaunchOnScreen,
                    onSetAppPreferredScreen = appsActions.onSetPreferredScreen,
                    onTogglePinToHome = appsActions.onTogglePinToHome,
                    onToggleAppInCollection = appsActions.onToggleInCollection,
                    onDismissAppMenu = appsActions.onDismissMenu,
                    onRefreshClick = appsActions.onRefresh,
                    isTouchOnlyMode = isTouchOnlyMode,
                    showFloatingPrompts = promptMode.enabled &&
                        settingsUiState.preferences.showFloatingPrompts &&
                        !isTouchOnlyMode,
                    modifier = Modifier.zIndex(18f)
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
                                    libraryUiState.actionMenuGame != null -> gameModalActions.onDismissMenu()
                                    appsUiState.actionMenuApp != null -> appsActions.onDismissMenu()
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
                        onLaunch = { gameModalActions.onLaunch(menuGame) },
                        onChooseDisc = { gameModalActions.onChooseDisc(menuGame) },
                        onToggleFavorite = { gameModalActions.onToggleFavorite(menuGame) },
                        onSetPlayStatus = { status -> gameModalActions.onSetPlayStatus(menuGame.id, status) },
                        onSurpriseMe = {
                            gameModalActions.onDismissMenu()
                            libraryActions.onSurpriseMeClick()
                        },
                        onSetEmulatorOverride = { profileId, core ->
                            gameModalActions.onSetEmulatorOverride(menuGame.id, profileId, core)
                        },
                        onToggleInCollection = { colId ->
                            gameModalActions.onToggleCollection(colId, menuGame.id)
                        },
                        onCreateCollectionClick = libraryActions.onCreateCollectionClick,
                        onFetchCoverArt = { gameModalActions.onScrapeArt(menuGame) },
                        onAttachLocalGuide = { gameModalActions.onAttachGuide(menuGame.id) },
                        onPickLocalArt = { slot -> gameModalActions.onPickLocalArt(menuGame.id, slot) },
                        onPickVideoSnap = { gameModalActions.onPickVideoSnap(menuGame.id) },
                        onResetCustomMedia = { gameModalActions.onResetCustomMedia(menuGame.id) },
                        onSaveCustomTitle = { title -> gameModalActions.onSaveTitle(menuGame.id, title) },
                        onSaveRaGameId = { raId -> gameModalActions.onSaveRaId(menuGame.id, raId) },
                        onSaveNotes = { notes -> gameModalActions.onSaveNotes(menuGame.id, notes) },
                        onToggleHidden = { gameModalActions.onToggleHidden(menuGame.id, !menuGame.isHidden) },
                        onDismiss = gameModalActions.onDismissMenu,
                        activeTab = libraryUiState.actionDrawerTab,
                        focusedRowIndex = libraryUiState.actionDrawerFocusedIndex,
                        activeTextEditField = libraryUiState.activeTextEditField,
                        textEditDraftValue = libraryUiState.textEditDraftValue,
                        onTextEditDraftChange = gameModalActions.onTextEditDraftChange,
                        textEditFocusedSlot = libraryUiState.textEditFocusedSlot,
                        textEditKeyboardPulse = libraryUiState.textEditKeyboardPulse,
                        onTextEditKeyboardDone = gameModalActions.onTextEditKeyboardDone,
                        onSelectTab = gameModalActions.onDrawerSelectTab,
                        onOpenTextEdit = gameModalActions.onOpenTextEdit,
                        onDismissTextEdit = gameModalActions.onDismissTextEdit,
                        raVerification = libraryUiState.raVerificationByGameId[menuGame.id],
                        onOpenSupportedFiles = libraryActions.onOpenSupportedFiles,
                        runningEmulatorName = libraryUiState.runningEmulatorForMenuName,
                        onCloseRunningEmulator = gameModalActions.onCloseRunningEmulator,
                        showScrim = false,
                        showTouchCloseButton = isTouchOnlyMode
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
                        onLaunch = { appsActions.onLaunchFromMenu(menuApp) },
                        onTogglePinToHome = { appsActions.onTogglePinToHome(menuApp) },
                        onToggleInCollection = { colId ->
                            appsActions.onToggleInCollection(colId, menuApp.shortcut.packageName)
                        },
                        onDismiss = appsActions.onDismissMenu,
                        defaultAppLaunchScreen = appsUiState.defaultAppLaunchScreen,
                        hasSecondaryDisplay = appsUiState.hasSecondaryDisplay,
                        hasDualScreen = hasDualScreen,
                        focusedActionIndex = appsUiState.actionMenuFocusedIndex,
                        onLaunchOnScreen = { screen -> appsActions.onLaunchOnScreen(menuApp, screen) },
                        onSetPreferredScreen = { preferred -> appsActions.onSetPreferredScreen(menuApp, preferred) },
                        resolvedCategory = appsUiState.resolvedCategoriesByPackage[menuApp.shortcut.packageName],
                        onSetCustomCategory = { category -> appsActions.onSetCustomCategory(menuApp, category) },
                        activeTab = appsUiState.actionDrawerTab,
                        onSelectTab = appsActions.onDrawerSelectTab,
                        onRefreshApps = appsActions.onRefresh,
                        showScrim = false,
                        showTouchCloseButton = isTouchOnlyMode
                    )
                }
            }

            libraryUiState.discPickerGame?.let { game ->
                DiscPickerDialog(
                    game = game,
                    discs = libraryUiState.discPickerOptions,
                    onSelectDisc = { disc -> gameModalActions.onDiscSelected(game, disc) },
                    onDismiss = gameModalActions.onDiscPickerDismiss,
                    focusedIndex = libraryUiState.discPickerFocusedIndex
                )
            }

            if (libraryUiState.showCreateCollectionDialog) {
                CreateCollectionDialog(
                    onCreate = libraryActions.onCreateCollection,
                    onDismiss = libraryActions.onDismissCreateCollection,
                    presetIndex = libraryUiState.createCollectionPresetIndex,
                    pinToHome = libraryUiState.createCollectionPinToFront,
                    focusedRow = libraryUiState.createCollectionFocusedRow,
                    draftName = libraryUiState.createCollectionDraftName,
                    openKeyboardPulse = libraryUiState.createCollectionKeyboardPulse,
                    onDraftNameChange = libraryActions.onCreateCollectionDraftChange,
                    onCyclePreset = libraryActions.onCreateCollectionCyclePreset,
                    onTogglePin = libraryActions.onCreateCollectionTogglePin,
                    onKeyboardDone = libraryActions.onCreateCollectionKeyboardDone
                )
            }

            libraryUiState.manageCollectionTarget?.let { col ->
                ManageCollectionDialog(
                    collection = col,
                    draftName = libraryUiState.manageCollectionDraftName,
                    focusedRow = libraryUiState.manageCollectionFocusedRow,
                    openKeyboardPulse = libraryUiState.manageCollectionKeyboardPulse,
                    onDraftNameChange = libraryActions.onManageCollectionDraftChange,
                    onSaveName = { newName -> libraryActions.onManageCollectionSave(col.id, newName) },
                    onDelete = {
                        libraryActions.onManageCollectionDelete(col.id)
                        libraryActions.onManageCollectionDismiss()
                    },
                    onDismiss = libraryActions.onManageCollectionDismiss,
                    onKeyboardDone = libraryActions.onManageCollectionKeyboardDone
                )
            }

            libraryUiState.launchError?.let { errorState ->
                GameLaunchErrorDialog(
                    state = errorState,
                    onRetry = gameModalActions.onLaunchErrorRetry,
                    onOpenEmulatorApp = gameModalActions.onLaunchErrorOpenApp,
                    onChangeEmulator = gameModalActions.onLaunchErrorChangeEmulator,
                    onDismiss = gameModalActions.onLaunchErrorDismiss
                )
            }

            libraryUiState.nonRaLaunchWarning?.let { warningState ->
                NonRaLaunchWarningDialog(
                    state = warningState,
                    onSwitchAndPlay = gameModalActions.onNonRaWarningSwitchAndPlay,
                    onGetRecommended = gameModalActions.onNonRaWarningGetRecommended,
                    onPlayAnyway = gameModalActions.onNonRaWarningPlayAnyway,
                    onToggleSkipForGame = gameModalActions.onNonRaWarningToggleSkip,
                    onCancel = gameModalActions.onNonRaWarningCancel
                )
            }

            libraryUiState.runningEmulatorSwitchPrompt?.let { switchState ->
                RunningEmulatorSwitchDialog(
                    state = switchState,
                    onCloseAndPlay = gameModalActions.onRunningSwitchCloseAndPlay,
                    onContinueKeepRunning = gameModalActions.onRunningSwitchKeepRunning,
                    onCancel = gameModalActions.onRunningSwitchCancel
                )
            }

            libraryUiState.launchBoxPickerGame?.let { pickerGame ->
                com.kvn92.arcds.ui.components.LaunchBoxGameMediaPickerModal(
                    game = pickerGame,
                    candidates = libraryUiState.launchBoxPickerCandidates,
                    config = libraryUiState.launchBoxConfig,
                    isLoading = libraryUiState.isLaunchBoxPickerLoading,
                    statusMessage = libraryUiState.launchBoxPickerStatus,
                    onApplySingleSlot = { slot, remoteUrl, dbId ->
                        gameModalActions.onApplyLaunchBoxSlot(pickerGame, slot, remoteUrl, dbId)
                    },
                    onApplyAll = { resolved ->
                        gameModalActions.onApplyLaunchBoxAll(pickerGame, resolved)
                    },
                    onSyncCatalogIfMissing = {
                        gameModalActions.onSyncLaunchBoxForPicker(pickerGame)
                    },
                    onDismiss = gameModalActions.onDismissLaunchBoxPicker,
                    subPageCommands = gameModalActions.launchBoxPickerCommands
                )
            }

            if (isSearchOverlayOpen) {
                SearchOverlayDialog(
                    query = searchQuery,
                    results = searchResults,
                    onQueryChange = shellActions.onSearchQueryChange,
                    onSelectResult = shellActions.onSelectSearchResult,
                    onDismiss = shellActions.onDismissSearchOverlay,
                    focusedResultIndex = searchOverlayFocusedIndex,
                    openKeyboardPulse = searchKeyboardPulse
                )
            }

            val qsPrefs = settingsUiState.preferences
            val qsIsLibraryOrRomm = activeHub == LauncherHub.LIBRARY || activeHub == LauncherHub.ROMM
            val qsInDetail = when (activeHub) {
                LauncherHub.LIBRARY -> libraryUiState.isInDetailView
                LauncherHub.ROMM -> rommUiState.isInDetailView
                else -> false
            }
            val qsViewMode = if (qsInDetail) qsPrefs.gamesViewMode else qsPrefs.consoleViewMode.coerceForConsoles()
            val qsDensityLabel = when (qsViewMode) {
                com.kvn92.arcds.data.model.LibraryViewMode.GRID ->
                    (if (qsInDetail) qsPrefs.gamesGridDensity else qsPrefs.consoleGridDensity).coerceForGrid().label
                com.kvn92.arcds.data.model.LibraryViewMode.LIST ->
                    (if (qsInDetail) qsPrefs.gamesListDensity else qsPrefs.consoleListDensity).coerceForList().label
                com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF ->
                    "${qsPrefs.gamesBookshelfDensity.coerceForBookshelf().label} (${qsPrefs.gamesBookshelfDensity.coerceForBookshelf().bookshelfVisibleShelves})"
                com.kvn92.arcds.data.model.LibraryViewMode.CAROUSEL -> null
            }
            val qsSortLabel = when {
                !qsInDetail -> qsPrefs.consoleSortOrder.label
                activeHub == LauncherHub.LIBRARY -> libraryUiState.sortOption.label
                activeHub == LauncherHub.ROMM -> rommUiState.sortOption.label
                else -> ""
            }
            val quickSettingsLibraryContext = com.kvn92.arcds.ui.components.QuickSettingsLibraryContext(
                activeHub = activeHub,
                isAvailable = qsIsLibraryOrRomm,
                isInDetailView = qsInDetail,
                viewLabel = qsViewMode.label,
                densityLabel = qsDensityLabel,
                sortLabel = qsSortLabel,
                onStepView = shellActions.onStepQuickView,
                onStepDensity = shellActions.onStepQuickDensity,
                onStepSort = shellActions.onStepQuickSort,
                themeLabel = qsPrefs.themePack.displayName,
                onStepTheme = shellActions.onStepQuickTheme,
                showDevAllConsolesToggle = qsPrefs.developerModeUnlocked,
                devShowAllConsolesEnabled = qsPrefs.effectiveDevShowAllConsoles,
                onToggleDevShowAllConsoles = shellActions.onToggleDevShowAllConsoles
            )
            LaunchedEffect(
                qsIsLibraryOrRomm,
                qsInDetail,
                qsDensityLabel != null,
                qsPrefs.developerModeUnlocked,
                activeHub
            ) {
                shellActions.onSyncQuickPanelContext(quickSettingsLibraryContext.toCoordinatorContext())
            }

            RightQuickSettingsDrawer(
                visible = isQuickPanelOpen,
                focusedIndex = quickPanelFocusedIndex,
                systemStatus = systemStatus,
                hapticsEnabled = qsPrefs.hapticsEnabled,
                onDismiss = shellActions.onDismissQuickPanel,
                onOpenWifi = shellActions.onOpenWifi,
                onOpenBluetooth = shellActions.onOpenBluetooth,
                onToggleMute = shellActions.onToggleMute,
                onToggleAutoBrightness = shellActions.onToggleAutoBrightness,
                onToggleHaptics = shellActions.onToggleHaptics,
                onBrightnessChange = shellActions.onBrightnessChange,
                onRequestBrightnessPermission = shellActions.onRequestBrightnessPermission,
                onVolumeChange = shellActions.onVolumeChange,
                onOpenSystemSettings = shellActions.onOpenSystemSettings,
                libraryContext = quickSettingsLibraryContext,
                modifier = Modifier.zIndex(22f)
            )

            LeftPagesMenuOverlay(
                state = leftPagesMenuState,
                activeHub = activeHub,
                systemStatus = systemStatus,
                hasActiveDownloadsOrScrape = downloadsUiState.activeCount > 0 ||
                    downloadsUiState.artworkQueueState.isRunning ||
                    settingsUiState.scrapeQueueState.isRunning,
                hasAppUpdateReady = settingsUiState.hasAppUpdateAvailable,
                isTouchOnlyMode = isTouchOnlyMode,
                batterySaverMode = settingsUiState.preferences.batterySaverMode,
                allowSwipeAndTouchCue = !hasModalOpen,
                activeConsoleAccent = activeStyle.primaryAccent,
                onOpenFromTouch = shellActions.onOpenLeftPagesMenuFromTouch,
                onHoverHubTouch = shellActions.onHoverLeftPagesMenuHubTouch,
                onSelectHubTouch = shellActions.onSelectHubFromLeftPagesMenuTouch,
                onCancelTouch = shellActions.onCancelLeftPagesMenu,
                modifier = Modifier.zIndex(24f)
            )

            if (activeHub != LauncherHub.DOWNLOADS) {
                com.kvn92.arcds.ui.components.TopEdgeDownloadLightBar(
                    downloadTasks = downloadsUiState.queueItems,
                    updateState = settingsUiState.updateState,
                    scrapeQueueState = settingsUiState.scrapeQueueState,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(30f)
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
                    onActivatePermission = shellActions.onActivatePermission,
                    showShizukuAutoGrant = settingsUiState.shizukuStatus.isReady,
                    onShizukuAutoGrantAll = shellActions.onShizukuAutoGrantAll,
                    onDismiss = shellActions.onDismissPermissionsChecklist
                )
            }

            AnimatedVisibility(
                visible = onboardingState.isOpen,
                enter = fadeIn(tween(if (reduceMotion) 0 else 180)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 150)),
                modifier = Modifier.zIndex(35f)
            ) {
                com.kvn92.arcds.ui.components.ConsoleOnboardingWizardOverlay(
                    onboardingState = onboardingState,
                    settingsUiState = settingsUiState,
                    actions = shellActions.onboardingActions,
                    settingsSubPageCommands = settingsSubPageCommands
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
                        onSelectTab = shellActions.onSelectWhatsNewTab,
                        onSelectHistoryIndex = shellActions.onSelectWhatsNewHistoryIndex,
                        onDismiss = shellActions.onDismissWhatsNew,
                        lightboxIndex = whatsNewLightboxIndex,
                        onOpenLightbox = shellActions.onOpenWhatsNewLightbox,
                        onCloseLightbox = shellActions.onCloseWhatsNewLightbox,
                        onStepLightbox = shellActions.onStepWhatsNewLightbox,
                        scrollEvents = shellActions.whatsNewScrollEvents,
                        commandEvents = shellActions.whatsNewCommandEvents
                    )
                }
            }

            if (isSingleScreenMode && keyboardState.isOpen && consoleKeyboardController != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(45f)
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
                        sharedSoundPlayer = keyboardSoundPlayer,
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
                visible = shellState.shizukuRebootReminder != null,
                enter = if (reduceMotion) fadeIn(tween(0)) else slideInVertically(tween(200)) { -it } + fadeIn(tween(180)),
                exit = if (reduceMotion) fadeOut(tween(0)) else slideOutVertically(tween(160)) { -it } + fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(26f)
                    .padding(top = 14.dp, start = 24.dp, end = 24.dp)
            ) {
                shellState.shizukuRebootReminder?.let { reminder ->
                    ShizukuRebootReminderBanner(
                        reminder = reminder,
                        onOpenShizuku = shellActions.onOpenShizukuFromRebootReminder,
                        onDismiss = shellActions.onDismissShizukuRebootReminder
                    )
                }
            }

            var lastStatusBanner by remember { mutableStateOf("") }
            if (!statusBanner.isNullOrBlank()) {
                lastStatusBanner = statusBanner
            }
            AnimatedVisibility(
                visible = !statusBanner.isNullOrBlank(),
                enter = if (reduceMotion) {
                    fadeIn(tween(0))
                } else {
                    slideInVertically(tween(220, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(180))
                },
                exit = if (reduceMotion) {
                    fadeOut(tween(0))
                } else {
                    slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(150))
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(25f)
                    .padding(top = 12.dp, start = 24.dp, end = 24.dp)
            ) {
                val toastText = lastStatusBanner
                val tone = remember(toastText) { ConsoleToastClassifier.classify(toastText) }
                val toneAccent = when (tone) {
                    ConsoleToastTone.ERROR -> Color(0xFFFB7185)
                    ConsoleToastTone.WARNING -> LauncherColors.AccentAmber
                    ConsoleToastTone.SUCCESS -> LauncherColors.StatusGreen
                    ConsoleToastTone.ACCENT -> activeStyle.primaryAccent
                }
                val toneIcon = when (tone) {
                    ConsoleToastTone.ERROR -> Icons.Rounded.ErrorOutline
                    ConsoleToastTone.WARNING -> Icons.Rounded.Info
                    ConsoleToastTone.SUCCESS -> Icons.Rounded.CheckCircle
                    ConsoleToastTone.ACCENT -> Icons.Rounded.Notifications
                }
                Row(
                    modifier = Modifier
                        .widthIn(min = 160.dp, max = 520.dp)
                        .shadow(
                            elevation = 12.dp,
                            shape = ConsolePlateShapes.Control,
                            ambientColor = Color.Black,
                            spotColor = toneAccent.copy(alpha = 0.28f)
                        )
                        .clip(ConsolePlateShapes.Control)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    theme.cardSurfaceStrong.copy(alpha = 0.96f),
                                    theme.cardSurface.copy(alpha = 0.94f)
                                )
                            )
                        )
                        .background(
                            Brush.horizontalGradient(
                                0.0f to toneAccent.copy(alpha = 0.16f),
                                0.45f to Color.Transparent
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    toneAccent.copy(alpha = 0.72f),
                                    Color.White.copy(alpha = 0.16f)
                                )
                            ),
                            shape = ConsolePlateShapes.Control
                        )
                        .padding(end = 14.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                            .background(toneAccent)
                    )
                    Icon(
                        imageVector = toneIcon,
                        contentDescription = null,
                        tint = toneAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = toastText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 16.sp
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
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

            if (isBootRevealVisible) {
                ArcDsBootRevealOverlay(
                    isPrimaryDisplay = true,
                    isDualScreenActive = hasDualScreen,
                    versionLabel = com.kvn92.arcds.BuildConfig.VERSION_NAME,
                    reduceMotion = reduceMotion,
                    onFinished = shellActions.onFinishBootReveal,
                    modifier = Modifier.zIndex(50f)
                )
            }

            BackHandler(enabled = keyboardState.isOpen && consoleKeyboardController != null) {
                consoleKeyboardController?.handleCommand(ControllerCommand.BACK)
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
                "LB/RB" to "Jump",
                "SELECT" to "Quick",
                "L3" to "Sort",
                "START" to "Pages",
                "R3" to "Batch",
                "Y" to "Search",
                "X" to "Apps",
                "B" to "Back",
                "A" to "Play"
            )
            libraryUiState.landingSection == LibraryLandingSection.CONTINUE_PLAYING -> mapOf(
                "SELECT" to "Quick",
                "L3" to "Surprise",
                "START" to "Pages",
                "Y" to "Search",
                "X" to "Apps",
                "A" to "Play"
            )
            else -> buildMap {
                put("LB/RB", "Jump")
                put("SELECT", "Quick")
                put("L3", "Surprise")
                put("START", "Pages")
                put("Y", "Search")
                put("X", "Apps")
                put("A", "Open")
            }
        }
        LauncherHub.ROMM -> when {
            !rommUiState.isConfigured -> mapOf(
                "SELECT" to "Quick",
                "START" to "Pages",
                "X" to "Apps",
                "A" to "Select"
            )
            !rommUiState.isInDetailView -> mapOf(
                "LB/RB" to "Jump",
                "SELECT" to "Quick",
                "L3" to "Sync",
                "START" to "Pages",
                "Y" to "Search",
                "X" to "Apps",
                "A" to if (rommUiState.deckItems.isNotEmpty()) "Open" else "Sync"
            )
            rommUiState.isBatchMode -> mapOf(
                "LB/RB" to "Jump",
                "SELECT" to "Quick",
                "L3" to "Sort",
                "START" to "Pages",
                "R3" to "Done",
                "Y" to "Search",
                "X" to "Apps",
                "B" to "Cancel",
                "A" to "Toggle"
            )
            else -> mapOf(
                "LB/RB" to "Jump",
                "SELECT" to "Quick",
                "L3" to "Sort",
                "START" to "Pages",
                "R3" to "Batch",
                "Y" to "Search",
                "X" to "Apps",
                "B" to "Back",
                "A" to "Queue"
            )
        }
        LauncherHub.RETRO_ACHIEVEMENTS -> when {
            !raUiState.isConfigured -> mapOf(
                "SELECT" to "Quick",
                "START" to "Pages",
                "X" to "Apps",
                "A" to "Select"
            )
            raUiState.selectedGame != null -> mapOf(
                "LB/RB" to "Filter",
                "SELECT" to "Quick",
                "L3" to "Refresh",
                "START" to "Pages",
                "Y" to "Search",
                "X" to "Apps",
                "A" to "Pin",
                "B" to "Back"
            )
            else -> mapOf(
                "LB/RB" to "Tab",
                "SELECT" to "Quick",
                "L3" to "Refresh",
                "START" to "Pages",
                "Y" to "Search",
                "X" to "Apps",
                "A" to "Open"
            )
        }
        LauncherHub.DOWNLOADS -> if (downloadsUiState.paneFocus == DownloadsPaneFocus.RAIL) {
            mapOf(
                "LB/RB" to "Tab",
                "SELECT" to "Quick",
                "START" to "Pages",
                "Y" to "Search",
                "X" to "Apps",
                "A" to "Enter"
            )
        } else {
            when (downloadsUiState.selectedCategory) {
                DownloadsCategory.QUEUE -> if (downloadsUiState.queueItems.isEmpty()) {
                    mapOf(
                        "LB/RB" to "Tab",
                        "SELECT" to "Quick",
                        "START" to "Pages",
                        "Y" to "Search",
                        "X" to "Apps",
                        "B" to "Tabs",
                        "A" to "RomM"
                    )
                } else {
                    buildMap {
                        put("LB/RB", "Tab")
                        put("SELECT", "Quick")
                        when {
                            downloadsUiState.completedCount > 0 -> put("L3", "Clear")
                            downloadsUiState.activeCount > 0 -> put("L3", "Pause")
                            downloadsUiState.pausedCount > 0 -> put("L3", "Resume")
                        }
                        put("START", "Pages")
                        put("Y", "Search")
                        put("X", "Apps")
                        put("B", "Tabs")
                        put("A", "Toggle")
                    }
                }
                DownloadsCategory.UPDATES -> mapOf(
                    "LB/RB" to "Tab",
                    "SELECT" to "Quick",
                    "L3" to "Update",
                    "START" to "Pages",
                    "Y" to "Search",
                    "X" to "Apps",
                    "B" to "Tabs",
                    "A" to "Select"
                )
                DownloadsCategory.ARTWORK -> mapOf(
                    "LB/RB" to "Tab",
                    "SELECT" to "Quick",
                    "L3" to (if (downloadsUiState.artworkQueueState.isRunning) "Stop" else "Scrape"),
                    "START" to "Pages",
                    "Y" to "Search",
                    "X" to "Apps",
                    "B" to "Tabs",
                    "A" to "Select"
                )
            }
        }
        LauncherHub.SETTINGS -> if (settingsUiState.showEmulatorDialog) {
            resolveEmulatorProfilesPrompts(settingsUiState)
        } else if (settingsUiState.paneFocus == SettingsPaneFocus.RAIL) {
            mapOf(
                "LB/RB" to "Category",
                "SELECT" to "Quick",
                "START" to "Pages",
                "Y" to "Search",
                "X" to "Apps",
                "A" to "Enter"
            )
        } else {
            buildMap {
                put("SELECT", "Quick")
                put("START", "Pages")
                put("Y", "Search")
                if (settingsUiState.focusedRowPresentation.hasCustomFolderOverride) {
                    put("X", "Reset")
                } else {
                    put("X", "Apps")
                }
                put("B", "Categories")
                put("A", "Change")
            }
        }
    }
    return FloatingPromptOrder.orderPrompts(actions)
}

/** Context-aware idle bottom glyphs for the brand-accordion Emulator Profiles page. */
private fun resolveEmulatorProfilesPrompts(state: SettingsUiState): Map<String, String> {
    val rows = state.consoleEmulatorRows
    return when (state.emulatorPaneFocus) {
        EmulatorProfilesPaneFocus.HEADER -> mapOf(
            "B" to "Return",
            "A" to "Select"
        )
        EmulatorProfilesPaneFocus.CONSOLES -> {
            val entry = buildEmulatorRailEntries(rows, state.emulatorExpandedBrand)
                .getOrNull(state.emulatorRailFocusedIndex)
            buildMap {
                put("Y", "Refresh")
                put("B", if (state.emulatorExpandedBrand != null) "Collapse" else "Settings")
                put(
                    "A",
                    when (entry) {
                        is EmulatorRailEntry.BrandHeader -> if (entry.isExpanded) "Collapse" else "Expand"
                        is EmulatorRailEntry.ConsoleItem -> "Emulators"
                        null -> "Select"
                    }
                )
            }
        }
        EmulatorProfilesPaneFocus.CORES -> {
            val row = rows.getOrNull(state.emulatorDialogFocusedIndex)
            val option = row?.availableOptions?.getOrNull(state.emulatorCoreFocusedIndex)
            val hasDualScreen = state.displayState.activeMode != com.kvn92.arcds.data.model.ActiveScreenMode.SINGLE_LANDSCAPE
            buildMap {
                if (option != null) {
                    if (hasDualScreen) {
                        put("X", "Screen")
                    }
                    val canGet = !option.isInstalled && (
                        (!option.isRetroArchCore && !option.downloadUrl.isNullOrBlank()) ||
                            (option.isRetroArchCore && state.detectedRetroArchBuild == null)
                        )
                    put("Y", if (canGet) "Get" else "Refresh")
                }
                put("B", "Consoles")
                put("A", if (option == null) "Browse" else "Set Default")
            }
        }
    }
}

private fun resolveFocusedConsoleIdForSpotlights(
    activeHub: LauncherHub,
    libraryUiState: LibraryUiState,
    rommUiState: RommUiState,
    visualLibraryDeckIndex: Int? = null,
    visualRommDeckIndex: Int? = null
): String? = when (activeHub) {
    LauncherHub.LIBRARY -> libraryUiState.selectedConsole?.id
        ?: if (libraryUiState.isInDetailView) {
            libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)?.consoleId
        } else {
            val activeIndex = visualLibraryDeckIndex ?: libraryUiState.focusedIndex
            (libraryUiState.deckItems.getOrNull(activeIndex) as? LibraryDeckItem.ConsoleDeck)?.console?.id
        }
    LauncherHub.ROMM -> rommUiState.selectedConsole?.id
        ?: if (rommUiState.isInDetailView) {
            rommUiState.cloudGames.getOrNull(rommUiState.focusedIndex)?.consoleId
        } else {
            val activeIndex = visualRommDeckIndex ?: rommUiState.deckFocusedIndex
            (rommUiState.deckItems.getOrNull(activeIndex) as? LibraryDeckItem.ConsoleDeck)?.console?.id
        }
    LauncherHub.RETRO_ACHIEVEMENTS,
    LauncherHub.DOWNLOADS,
    LauncherHub.SETTINGS -> null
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
    return when (activeHub) {
        LauncherHub.LIBRARY -> {
            val selected = libraryUiState.selectedConsole
            when {
                selected != null -> {
                    val game = libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
                    val art = game?.heroArtUrl?.takeIf { it.isNotBlank() }
                        ?: game?.screenshotUrl?.takeIf { it.isNotBlank() }
                        ?: game?.boxArtUrl?.takeIf { it.isNotBlank() }
                    art to ConsolePlatformPalette.forConsoleId(selected.id)
                }
                libraryUiState.isInDetailView -> {
                    val game = libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
                    val art = game?.heroArtUrl?.takeIf { it.isNotBlank() }
                        ?: game?.screenshotUrl?.takeIf { it.isNotBlank() }
                        ?: game?.boxArtUrl?.takeIf { it.isNotBlank() }
                    val style = game?.consoleId?.let(ConsolePlatformPalette::forConsoleId) ?: hubStyle
                    art to style
                }
                else -> {
                    val activeIndex = visualLibraryDeckIndex ?: libraryUiState.focusedIndex
                    val style = when (val item = libraryUiState.deckItems.getOrNull(activeIndex)) {
                        is LibraryDeckItem.ConsoleDeck -> ConsolePlatformPalette.forConsoleId(item.console.id)
                        is LibraryDeckItem.BuiltInFolder -> ConsolePlatformPalette.forConsoleId(item.kind.paletteKey)
                        is LibraryDeckItem.CustomCollectionFolder -> ConsolePlatformPalette.forConsoleId("folder_collection")
                        else -> hubStyle
                    }
                    // Console carousel landing keeps artUrl null so the calm Soft Obsidian Mist shines cleanly.
                    null to style
                }
            }
        }
        LauncherHub.ROMM -> {
            val selected = rommUiState.selectedConsole
            when {
                selected != null -> {
                    val game = rommUiState.cloudGames.getOrNull(rommUiState.focusedIndex)
                    val art = game?.heroArtUrl?.takeIf { it.isNotBlank() }
                        ?: game?.screenshotUrl?.takeIf { it.isNotBlank() }
                        ?: game?.boxArtUrl?.takeIf { it.isNotBlank() }
                    art to ConsolePlatformPalette.forConsoleId(selected.id)
                }
                rommUiState.isInDetailView -> {
                    val game = rommUiState.cloudGames.getOrNull(rommUiState.focusedIndex)
                    val art = game?.heroArtUrl?.takeIf { it.isNotBlank() }
                        ?: game?.screenshotUrl?.takeIf { it.isNotBlank() }
                        ?: game?.boxArtUrl?.takeIf { it.isNotBlank() }
                    val style = game?.consoleId?.let(ConsolePlatformPalette::forConsoleId) ?: hubStyle
                    art to style
                }
                else -> {
                    val activeIndex = visualRommDeckIndex ?: rommUiState.deckFocusedIndex
                    val style = when (val item = rommUiState.deckItems.getOrNull(activeIndex)) {
                        is LibraryDeckItem.ConsoleDeck -> ConsolePlatformPalette.forConsoleId(item.console.id)
                        is LibraryDeckItem.BuiltInFolder -> ConsolePlatformPalette.forConsoleId(item.kind.paletteKey)
                        is LibraryDeckItem.CustomCollectionFolder -> ConsolePlatformPalette.forConsoleId("folder_collection")
                        else -> hubStyle
                    }
                    // RomM console carousel landing mirrors Library's calm single-hue Soft Obsidian Mist.
                    null to style
                }
            }
        }
        LauncherHub.RETRO_ACHIEVEMENTS -> {
            val raGame = raUiState.selectedGame
                ?: raUiState.displayedGames.getOrNull(raUiState.focusedIndex)
                ?: raUiState.profileFeed?.recentGames?.getOrNull(raUiState.focusedIndex)
            val art = raGame?.let { raUiState.gameArtByRaId[it.gameId] }
            art to hubStyle
        }
        LauncherHub.DOWNLOADS -> {
            val art = if (downloadsUiState.selectedCategory == DownloadsCategory.QUEUE) {
                val queueItem = downloadsUiState.queueItems.getOrNull(downloadsUiState.focusedIndex)
                queueItem?.let { downloadsUiState.gameArtByGameId[it.gameId] }
            } else {
                null
            }
            art to hubStyle
        }
        LauncherHub.SETTINGS -> null to hubStyle
    }
}

internal enum class ConsoleToastTone {
    ACCENT,
    SUCCESS,
    WARNING,
    ERROR
}

internal object ConsoleToastClassifier {
    fun classify(message: String): ConsoleToastTone {
        val m = message.lowercase()
        return when {
            m.contains("could not") ||
                m.contains("failed") ||
                m.contains("error") ||
                m.contains("unable") ||
                m.contains("missing") ||
                m.contains("not installed") -> ConsoleToastTone.ERROR
            m.contains("tip:") ||
                m.contains("warning") ||
                m.contains("offline") ||
                m.contains("cancelled") ||
                m.contains("canceled") -> ConsoleToastTone.WARNING
            m.contains("saved") ||
                m.contains("copied") ||
                m.contains("pinned") ||
                m.contains("unpinned") ||
                m.contains("refreshed") ||
                m.contains("synced") ||
                m.contains("done") ||
                m.contains("connected") ||
                m.contains("installed") ||
                m.contains("category set") -> ConsoleToastTone.SUCCESS
            else -> ConsoleToastTone.ACCENT
        }
    }
}

