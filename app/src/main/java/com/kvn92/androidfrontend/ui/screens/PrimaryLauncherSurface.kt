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
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.shizuku.PendingAutoCloseCountdown
import com.kvn92.androidfrontend.core.shizuku.ShizukuRebootReminder
import com.kvn92.androidfrontend.core.system.ReleaseSummaryDigest
import com.kvn92.androidfrontend.core.system.EmulatorOptimizationMode
import com.kvn92.androidfrontend.viewmodel.WhatsNewTab
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.ActionDrawerTab
import com.kvn92.androidfrontend.data.model.AppCategoryOverride
import com.kvn92.androidfrontend.data.model.AppDrawerPresentationState
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.CompanionTrophyFilter
import com.kvn92.androidfrontend.data.model.DeveloperLogEntry
import com.kvn92.androidfrontend.data.model.DiscEntry
import com.kvn92.androidfrontend.data.model.FloatingPromptMode
import com.kvn92.androidfrontend.data.model.FloatingPromptOrder
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.GameTextEditField
import com.kvn92.androidfrontend.data.model.LaunchIgnitionState
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LauncherPermissionId
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.LibraryLandingSection
import com.kvn92.androidfrontend.data.model.LibrarySortOption
import com.kvn92.androidfrontend.data.model.LocalArtSlot
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.data.model.RommAuthMode
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.data.model.SettingsPaneFocus
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.viewmodel.TopPageVisorSoundEvent
import com.kvn92.androidfrontend.data.model.TopPageVisorState
import com.kvn92.androidfrontend.data.model.TrophyRoomTab
import com.kvn92.androidfrontend.ui.audio.ConsoleUiSoundPlayer
import com.kvn92.androidfrontend.ui.components.AppActionMenuDialog
import com.kvn92.androidfrontend.ui.components.AppDrawerBottomSwipeTrigger
import com.kvn92.androidfrontend.ui.components.ArcDsBootRevealOverlay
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
import com.kvn92.androidfrontend.ui.components.LocalIsDualScreenMode
import com.kvn92.androidfrontend.ui.components.LocalIsTouchOnlyMode
import com.kvn92.androidfrontend.ui.components.ManageCollectionDialog
import com.kvn92.androidfrontend.ui.components.NonRaLaunchWarningDialog
import com.kvn92.androidfrontend.ui.components.PermissionsSetupOverlay
import com.kvn92.androidfrontend.ui.components.RightQuickSettingsDrawer
import com.kvn92.androidfrontend.ui.components.RunningEmulatorSwitchDialog
import com.kvn92.androidfrontend.ui.components.SearchOverlayDialog
import com.kvn92.androidfrontend.ui.components.ShizukuRebootReminderBanner
import com.kvn92.androidfrontend.ui.components.SingleScreenAppDrawerOverlay
import com.kvn92.androidfrontend.ui.components.TopPageVisorOverlay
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
import com.kvn92.androidfrontend.viewmodel.EmulatorProfilesPaneFocus
import com.kvn92.androidfrontend.viewmodel.EmulatorRailEntry
import com.kvn92.androidfrontend.viewmodel.buildEmulatorRailEntries
import com.kvn92.androidfrontend.viewmodel.LibraryUiState
import com.kvn92.androidfrontend.viewmodel.RetroAchievementsUiState
import com.kvn92.androidfrontend.viewmodel.RommInstallFilter
import com.kvn92.androidfrontend.viewmodel.RommLoginSlot
import com.kvn92.androidfrontend.viewmodel.RommUiState
import com.kvn92.androidfrontend.viewmodel.ServiceLoginFocusSlot
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsUiState

@Immutable
class PrimaryShellState(
    val activeHub: LauncherHub,
    val systemStatus: SystemStatusSnapshot,
    val isQuickPanelOpen: Boolean,
    val quickPanelFocusedIndex: Int,
    val topPageVisorState: TopPageVisorState = TopPageVisorState(),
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
    val shizukuRebootReminder: ShizukuRebootReminder? = null
)

@Immutable
class PrimaryShellActions(
    val onActivatePermission: (LauncherPermissionId) -> Unit = {},
    val onDismissPermissionsChecklist: () -> Unit = {},
    val onSearchQueryChange: (String) -> Unit = {},
    val onSelectSearchResult: (SearchResultItem) -> Unit = {},
    val onDismissSearchOverlay: () -> Unit = {},
    val onOpenSearch: () -> Unit = {},
    val onSelectHub: (LauncherHub) -> Unit,
    val onSelectHubFromVisorTouch: (LauncherHub) -> Unit = onSelectHub,
    val onStepVisorFromTouch: (Int) -> Unit = {},
    val onOpenVisorFromTouch: () -> Unit = {},
    val onCancelVisor: () -> Unit = {},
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
    val onToggleMenuSounds: () -> Unit = {},
    val onToggleSwapScreens: () -> Unit = {},
    val onBrightnessChange: (Float) -> Unit,
    val onRequestBrightnessPermission: () -> Unit,
    val onVolumeChange: (Float) -> Unit,
    val onOpenSystemSettings: () -> Unit,
    val onFloatingPromptAction: (String) -> Unit = {},
    val whatsNewScrollEvents: SharedFlow<Int>? = null,
    val whatsNewCommandEvents: SharedFlow<ControllerCommand>? = null,
    val visorSoundEvents: SharedFlow<TopPageVisorSoundEvent>? = null,
    val descriptionScrollEvents: SharedFlow<Int>? = null,
    val onShizukuAutoGrantAll: () -> Unit = {},
    val onCancelShizukuReturnClose: () -> Unit = {},
    val onOpenShizukuFromRebootReminder: () -> Unit = {},
    val onDismissShizukuRebootReminder: () -> Unit = {}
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
    val onDismissQuickSortFilter: () -> Unit = {}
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
    val onCloseRunningEmulator: () -> Unit = {}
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
    val onDismissActionMenu: () -> Unit = {}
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

@Immutable
class PrimarySettingsActions(
    val onRowClick: (SettingsRow) -> Unit,
    val onSelectCategory: (SettingsCategory, Boolean) -> Unit = { _, _ -> },
    val onStepRow: (SettingsRow, Boolean) -> Unit = { _, _ -> },
    val onResetCustomFolder: (SettingsRow) -> Unit = {},
    val onConfirmFolderReset: () -> Unit = {},
    val onDismissFolderReset: () -> Unit = {},
    val onCycleEmulator: (String) -> Unit,
    val onCycleEmulatorDirection: (String, Boolean) -> Unit = { consoleId, _ -> onCycleEmulator(consoleId) },
    val onSelectEmulatorFilterTab: (EmulatorFilterTab) -> Unit = {},
    val onDismissEmulatorDialog: () -> Unit,
    val onOpenCustomEmulatorDialog: () -> Unit = {},
    val onDismissCustomEmulatorDialog: () -> Unit = {},
    val onSaveCustomEmulator: (String, String, String, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    val onDeleteCustomEmulator: (String) -> Unit = {},
    val onSaveSteamGridKey: (String) -> Unit,
    val onDismissSteamGridKeyDialog: () -> Unit,
    val onSaveRommConfig: (String, String, String, String, RommAuthMode) -> Unit,
    val onDismissRommDialog: () -> Unit,
    val onSaveRaConfig: (String, String) -> Unit,
    val onDismissRaDialog: () -> Unit,
    val onStartScrapeQueue: (ScrapeQueueMode) -> Unit = {},
    val onCancelScrapeQueue: () -> Unit = {},
    val onDismissScrapeQueueModal: () -> Unit = {},
    val onDismissCreditsModal: () -> Unit = {},
    val onDismissControllerShortcutsGuide: () -> Unit = {},
    val onCopyDeveloperLogEntry: (DeveloperLogEntry) -> Unit = {},
    val onCopyAllDeveloperLogs: () -> Unit = {},
    val onCopyPerformanceReport: () -> Unit = {},
    val onExportDeveloperLogs: () -> Unit = {},
    val onExportFullDiagnosticBundle: () -> Unit = {},
    val onForceGcAndLeakCheck: () -> Unit = {},
    val onClearDeveloperLogs: () -> Unit = {},
    val onDismissDeveloperLogsModal: () -> Unit = {},
    val onFocusEmulatorConsole: (Int, Boolean) -> Unit = { _, _ -> },
    val onSelectEmulatorProfile: (String, String) -> Unit = { _, _ -> },
    val onOptimizeEmulatorMode: (EmulatorOptimizationMode) -> Unit = {},
    val onRefreshObtainiumPack: () -> Unit = {},
    val onGetEmulatorOption: (EmulatorOptionUi) -> Unit = {},
    val onGetRetroArch: () -> Unit = {},
    val onRemoveCustomEmulator: (String, String) -> Unit = { _, _ -> },
    val onOpenAppPickerForConsole: (String) -> Unit = {},
    val onDismissAppPicker: () -> Unit = {},
    val onAssignInstalledAppAsEmulator: (String, InstalledAppInfo) -> Unit = { _, _ -> },
    val subPageCommands: SharedFlow<ControllerCommand> = MutableSharedFlow(),
    val onSubPageHapticTick: () -> Unit = {},
    val onSubPageHapticConfirm: () -> Unit = {},
    val onSubPageHapticBoundary: () -> Unit = {},
    val screenRoutingActions: ScreenRoutingActions = ScreenRoutingActions(),
    val emulatorProfilesActions: EmulatorProfilesActions = EmulatorProfilesActions(),
    val shizukuGuideActions: ShizukuGuideActions = ShizukuGuideActions()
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
    settingsActions: PrimarySettingsActions,
    modifier: Modifier = Modifier
) {
    val activeHub = shellState.activeHub
    val systemStatus = shellState.systemStatus
    val isQuickPanelOpen = shellState.isQuickPanelOpen
    val quickPanelFocusedIndex = shellState.quickPanelFocusedIndex
    val topPageVisorState = shellState.topPageVisorState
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
    LaunchedEffect(shellActions.visorSoundEvents) {
        val events = shellActions.visorSoundEvents ?: return@LaunchedEffect
        events.collect { evt ->
            when (evt) {
                TopPageVisorSoundEvent.STEP -> soundPlayer.playTick()
                TopPageVisorSoundEvent.COMMIT -> soundPlayer.playConfirm()
                TopPageVisorSoundEvent.CANCEL -> soundPlayer.playBack()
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
        settingsUiState.pendingFolderResetRow != null
    val backdropScrimAlpha = 0.72f
    val hasModalOpen = isQuickPanelOpen ||
        topPageVisorState.isVisible ||
        (isSingleScreenMode && appDrawerState.isOpen) ||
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
        hasModalOpen && (isQuickPanelOpen || topPageVisorState.isVisible || (isSingleScreenMode && appDrawerState.isOpen) ||
            isPermissionsChecklistOpen || isSearchOverlayOpen || whatsNewDigest != null ||
            (isSingleScreenMode && keyboardState.isOpen) || launchIgnition != null)
    } else {
        hasModalOpen
    }

    val promptMode = settingsUiState.preferences.floatingPromptMode
    var promptsIdleVisible by remember { mutableStateOf(false) }
    var topHudIdleVisible by remember { mutableStateOf(false) }
    var coverFlowMenuAwake by remember { mutableStateOf(true) }
    var coverFlowTouchWakePulse by remember { mutableLongStateOf(0L) }

    val isInGameGridFolder =
        (activeHub == LauncherHub.LIBRARY && libraryUiState.isInDetailView) ||
            (activeHub == LauncherHub.ROMM && rommUiState.isInDetailView)

    val isCoverFlowLanding = !hasModalOpen && (
        (activeHub == LauncherHub.LIBRARY && !libraryUiState.isInDetailView) ||
            (activeHub == LauncherHub.ROMM && rommUiState.isConfigured && !rommUiState.isInDetailView)
        )

    LaunchedEffect(isTouchOnlyMode, isCoverFlowLanding, coverFlowTouchWakePulse) {
        if (!isTouchOnlyMode || !isCoverFlowLanding) {
            coverFlowMenuAwake = false
        } else {
            coverFlowMenuAwake = true
            delay(3000L)
            coverFlowMenuAwake = false
        }
    }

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
    // CoverFlow Touch-Only Menu button dims to a faint 30% ghost icon at rest (never 0% invisible).
    val coverFlowMenuAlpha by animateFloatAsState(
        targetValue = if (coverFlowMenuAwake) 1f else 0.30f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else if (coverFlowMenuAwake) 180 else 600,
            easing = FastOutSlowInEasing
        ),
        label = "coverFlowMenuGhostAlpha"
    )
    val density = LocalDensity.current
    val promptDriftPx = with(density) { promptDriftDp.toPx() }
    val topHudDriftPx = with(density) { topHudDriftDp.toPx() }

    CompositionLocalProvider(
        LocalPlatformStyle provides activeStyle,
        LocalIsTouchOnlyMode provides isTouchOnlyMode,
        LocalIsDualScreenMode provides hasDualScreen
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(isTouchOnlyMode, isCoverFlowLanding) {
                    if (!isTouchOnlyMode || !isCoverFlowLanding) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.pressed }) {
                                coverFlowTouchWakePulse++
                            }
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                val isBackdropOccluded = activeHub == LauncherHub.SETTINGS ||
                    hasModalOpen ||
                    isQuickPanelOpen ||
                    isRightDrawerOpen ||
                    isCenteredPopupOpen ||
                    whatsNewDigest != null ||
                    isPermissionsChecklistOpen ||
                    settingsUiState.showDeveloperLogsModal ||
                    settingsUiState.showCreditsModal ||
                    settingsUiState.showScraperQueueModal ||
                    settingsUiState.showScreenRoutingModal
                val backdropArtUrl = if (isInGameGridFolder) {
                    null
                } else {
                    activeArtUrl
                }
                AtmosphericBackdrop(
                    artUrl = backdropArtUrl,
                    platformStyle = activeStyle,
                    wallpaperUrl = null,
                    animatedBackground = settingsUiState.preferences.animatedBackground,
                    debounceMs = if (activeHub == LauncherHub.ROMM && rommUiState.isInDetailView) 200L else 120L,
                    lowResHint = activeHub == LauncherHub.ROMM,
                    pauseAnimation = isBackdropOccluded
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
                            showFloatingPrompts = effectiveShowFloatingPrompts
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
                            onConnectRomm = settingsActions.onSaveRommConfig,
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
                            showFloatingPrompts = effectiveShowFloatingPrompts
                        )
                        LauncherHub.RETRO_ACHIEVEMENTS -> RetroAchievementsScreen(
                            uiState = raUiState,
                            onRefreshClick = raActions.onRefreshClick,
                            onOpenSettings = raActions.onOpenSettings,
                            onConnectRa = settingsActions.onSaveRaConfig,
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
                            onActivateRow = settingsActions.onRowClick,
                            onSelectCategory = settingsActions.onSelectCategory,
                            onStepRow = settingsActions.onStepRow,
                            onResetCustomFolder = settingsActions.onResetCustomFolder,
                            onConfirmFolderReset = settingsActions.onConfirmFolderReset,
                            onDismissFolderReset = settingsActions.onDismissFolderReset,
                            onCycleEmulator = settingsActions.onCycleEmulator,
                            onCycleEmulatorDirection = settingsActions.onCycleEmulatorDirection,
                            onSelectEmulatorFilterTab = settingsActions.onSelectEmulatorFilterTab,
                            onDismissEmulatorDialog = settingsActions.onDismissEmulatorDialog,
                            onOpenCustomEmulatorDialog = settingsActions.onOpenCustomEmulatorDialog,
                            onDismissCustomEmulatorDialog = settingsActions.onDismissCustomEmulatorDialog,
                            onSaveCustomEmulator = settingsActions.onSaveCustomEmulator,
                            onDeleteCustomEmulator = settingsActions.onDeleteCustomEmulator,
                            onSaveSteamGridKey = settingsActions.onSaveSteamGridKey,
                            onDismissSteamGridKeyDialog = settingsActions.onDismissSteamGridKeyDialog,
                            onSaveRommConfig = settingsActions.onSaveRommConfig,
                            onDismissRommDialog = settingsActions.onDismissRommDialog,
                            onSaveRaConfig = settingsActions.onSaveRaConfig,
                            onDismissRaDialog = settingsActions.onDismissRaDialog,
                            onStartScrapeQueue = settingsActions.onStartScrapeQueue,
                            onCancelScrapeQueue = settingsActions.onCancelScrapeQueue,
                            onDismissScrapeQueueModal = settingsActions.onDismissScrapeQueueModal,
                            onDismissCreditsModal = settingsActions.onDismissCreditsModal,
                            onDismissControllerShortcutsGuide = settingsActions.onDismissControllerShortcutsGuide,
                            onCopyDeveloperLogEntry = settingsActions.onCopyDeveloperLogEntry,
                            onCopyAllDeveloperLogs = settingsActions.onCopyAllDeveloperLogs,
                            onCopyPerformanceReport = settingsActions.onCopyPerformanceReport,
                            onExportDeveloperLogs = settingsActions.onExportDeveloperLogs,
                            onExportFullDiagnosticBundle = settingsActions.onExportFullDiagnosticBundle,
                            onForceGcAndLeakCheck = settingsActions.onForceGcAndLeakCheck,
                            onClearDeveloperLogs = settingsActions.onClearDeveloperLogs,
                            onDismissDeveloperLogsModal = settingsActions.onDismissDeveloperLogsModal,
                            onFocusEmulatorConsole = settingsActions.onFocusEmulatorConsole,
                            onSelectEmulatorProfile = settingsActions.onSelectEmulatorProfile,
                            onOptimizeEmulatorMode = settingsActions.onOptimizeEmulatorMode,
                            onRefreshObtainiumPack = settingsActions.onRefreshObtainiumPack,
                            onGetEmulatorOption = settingsActions.onGetEmulatorOption,
                            onGetRetroArch = settingsActions.onGetRetroArch,
                            onRemoveCustomEmulator = settingsActions.onRemoveCustomEmulator,
                            onOpenAppPickerForConsole = settingsActions.onOpenAppPickerForConsole,
                            onDismissAppPicker = settingsActions.onDismissAppPicker,
                            onAssignInstalledAppAsEmulator = settingsActions.onAssignInstalledAppAsEmulator,
                            subPageCommands = settingsActions.subPageCommands,
                            onSubPageHapticTick = settingsActions.onSubPageHapticTick,
                            onSubPageHapticConfirm = settingsActions.onSubPageHapticConfirm,
                            onSubPageHapticBoundary = settingsActions.onSubPageHapticBoundary,
                            showFloatingPrompts = effectiveShowFloatingPrompts,
                            screenRoutingActions = settingsActions.screenRoutingActions,
                            emulatorProfilesActions = settingsActions.emulatorProfilesActions,
                            shizukuGuideActions = settingsActions.shizukuGuideActions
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

                if (isTouchOnlyMode && isCoverFlowLanding) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                            .padding(start = 10.dp, top = 10.dp)
                            .zIndex(12f)
                            .graphicsLayer { alpha = coverFlowMenuAlpha }
                    ) {
                        IconButton(
                            onClick = {
                                coverFlowTouchWakePulse++
                                shellActions.onOpenQuickPanel()
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.44f))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                .testTag("coverflow_touch_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Open Menu",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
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
                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                                .graphicsLayer {
                                    alpha = promptAlpha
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

            RightQuickSettingsDrawer(
                visible = isQuickPanelOpen,
                focusedIndex = quickPanelFocusedIndex,
                systemStatus = systemStatus,
                hapticsEnabled = settingsUiState.preferences.hapticsEnabled,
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
                modifier = Modifier.zIndex(22f)
            )

            TopPageVisorOverlay(
                state = topPageVisorState,
                activeHub = activeHub,
                hasActiveDownloadsOrScrape = downloadsUiState.activeCount > 0 ||
                    downloadsUiState.artworkQueueState.isRunning ||
                    settingsUiState.scrapeQueueState.isRunning,
                hasAppUpdateReady = settingsUiState.hasAppUpdateAvailable,
                onSelectHubTouch = shellActions.onSelectHubFromVisorTouch,
                onTriggerTouchStep = shellActions.onStepVisorFromTouch,
                onOpenFromTouch = shellActions.onOpenVisorFromTouch,
                onCancelTouch = shellActions.onCancelVisor,
                showAutoHideGrabber = !hasModalOpen || topPageVisorState.isVisible,
                activeConsoleAccent = activeStyle.primaryAccent,
                activeConsoleSecondaryAccent = activeStyle.secondaryAccent,
                modifier = Modifier.zIndex(24f)
            )

            if (activeHub != LauncherHub.DOWNLOADS) {
                com.kvn92.androidfrontend.ui.components.TopEdgeDownloadLightBar(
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
                val isOledToast = theme.pack == com.kvn92.androidfrontend.data.model.ConsoleThemePack.OLED_PITCH_BLACK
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
                            if (isOledToast) {
                                Brush.horizontalGradient(
                                    listOf(Color(0xF204070E), Color(0xE80A101C))
                                )
                            } else {
                                Brush.horizontalGradient(
                                    listOf(
                                        theme.glassSurfaceStrong.copy(alpha = 0.96f),
                                        theme.glassSurfaceStrong.copy(alpha = 0.90f)
                                    )
                                )
                            }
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
                    versionLabel = com.kvn92.androidfrontend.BuildConfig.VERSION_NAME,
                    reduceMotion = reduceMotion,
                    onFinished = shellActions.onFinishBootReveal,
                    modifier = Modifier.zIndex(50f)
                )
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
                "LT/RT" to "Pages",
                "LB/RB" to "Jump",
                "SELECT" to "Apps",
                "L3" to "Sort",
                "START" to "Quick",
                "R3" to "Batch",
                "Y" to "Search",
                "X" to "Options",
                "B" to "Back",
                "A" to "Play"
            )
            libraryUiState.landingSection == LibraryLandingSection.CONTINUE_PLAYING -> mapOf(
                "LT/RT" to "Pages",
                "SELECT" to "Apps",
                "L3" to "Surprise",
                "START" to "Quick",
                "Y" to "Search",
                "X" to "Options",
                "A" to "Play"
            )
            else -> buildMap {
                put("LT/RT", "Pages")
                put("LB/RB", "Jump")
                put("SELECT", "Apps")
                put("L3", "Surprise")
                put("START", "Quick")
                put("Y", "Search")
                if (libraryUiState.deckItems.getOrNull(libraryUiState.focusedIndex) is LibraryDeckItem.CustomCollectionFolder) {
                    put("X", "Manage")
                }
                put("A", "Open")
            }
        }
        LauncherHub.ROMM -> when {
            !rommUiState.isConfigured -> mapOf(
                "LT/RT" to "Pages",
                "SELECT" to "Apps",
                "START" to "Quick",
                "A" to "Select"
            )
            !rommUiState.isInDetailView -> mapOf(
                "LT/RT" to "Pages",
                "LB/RB" to "Jump",
                "SELECT" to "Apps",
                "L3" to "Sync",
                "START" to "Quick",
                "Y" to "Search",
                "X" to "Queue",
                "A" to if (rommUiState.deckItems.isNotEmpty()) "Open" else "Sync"
            )
            rommUiState.isBatchMode -> mapOf(
                "LB/RB" to "Jump",
                "L3" to "Sort",
                "START" to "Quick",
                "R3" to "Done",
                "Y" to "Search",
                "X" to "Options",
                "B" to "Cancel",
                "A" to "Toggle"
            )
            else -> mapOf(
                "LT/RT" to "Pages",
                "LB/RB" to "Jump",
                "SELECT" to "Apps",
                "L3" to "Sort",
                "START" to "Quick",
                "R3" to "Batch",
                "Y" to "Search",
                "X" to "Options",
                "B" to "Back",
                "A" to "Queue"
            )
        }
        LauncherHub.RETRO_ACHIEVEMENTS -> when {
            !raUiState.isConfigured -> mapOf(
                "LT/RT" to "Pages",
                "SELECT" to "Apps",
                "START" to "Quick",
                "A" to "Select"
            )
            raUiState.selectedGame != null -> mapOf(
                "LT/RT" to "Pages",
                "LB/RB" to "Filter",
                "SELECT" to "Apps",
                "L3" to "Refresh",
                "START" to "Quick",
                "Y" to "Search",
                "X" to "Play",
                "A" to "Pin",
                "B" to "Back"
            )
            else -> mapOf(
                "LT/RT" to "Pages",
                "LB/RB" to "Tab",
                "SELECT" to "Apps",
                "L3" to "Refresh",
                "START" to "Quick",
                "Y" to "Search",
                "X" to "Play",
                "A" to "Open"
            )
        }
        LauncherHub.DOWNLOADS -> if (downloadsUiState.paneFocus == DownloadsPaneFocus.RAIL) {
            mapOf(
                "LT/RT" to "Pages",
                "LB/RB" to "Tab",
                "SELECT" to "Apps",
                "START" to "Quick",
                "Y" to "Search",
                "A" to "Enter"
            )
        } else {
            when (downloadsUiState.selectedCategory) {
                DownloadsCategory.QUEUE -> if (downloadsUiState.queueItems.isEmpty()) {
                    mapOf(
                        "LT/RT" to "Pages",
                        "LB/RB" to "Tab",
                        "SELECT" to "Apps",
                        "START" to "Quick",
                        "Y" to "Search",
                        "B" to "Tabs",
                        "A" to "RomM"
                    )
                } else {
                    buildMap {
                        put("LT/RT", "Pages")
                        put("LB/RB", "Tab")
                        put("SELECT", "Apps")
                        when {
                            downloadsUiState.completedCount > 0 -> put("L3", "Clear")
                            downloadsUiState.activeCount > 0 -> put("L3", "Pause")
                            downloadsUiState.pausedCount > 0 -> put("L3", "Resume")
                        }
                        put("START", "Quick")
                        put("Y", "Search")
                        put("X", "Cancel")
                        put("B", "Tabs")
                        put("A", "Toggle")
                    }
                }
                DownloadsCategory.UPDATES -> mapOf(
                    "LT/RT" to "Pages",
                    "LB/RB" to "Tab",
                    "SELECT" to "Apps",
                    "L3" to "Update",
                    "START" to "Quick",
                    "Y" to "Search",
                    "B" to "Tabs",
                    "A" to "Select"
                )
                DownloadsCategory.ARTWORK -> mapOf(
                    "LT/RT" to "Pages",
                    "LB/RB" to "Tab",
                    "SELECT" to "Apps",
                    "L3" to (if (downloadsUiState.artworkQueueState.isRunning) "Stop" else "Scrape"),
                    "START" to "Quick",
                    "Y" to "Search",
                    "B" to "Tabs",
                    "A" to "Select"
                )
            }
        }
        LauncherHub.SETTINGS -> if (settingsUiState.showEmulatorDialog) {
            resolveEmulatorProfilesPrompts(settingsUiState)
        } else if (settingsUiState.paneFocus == SettingsPaneFocus.RAIL) {
            mapOf(
                "LT/RT" to "Pages",
                "LB/RB" to "Category",
                "SELECT" to "Apps",
                "START" to "Quick",
                "Y" to "Search",
                "A" to "Enter"
            )
        } else {
            buildMap {
                put("LT/RT", "Pages")
                put("SELECT", "Apps")
                put("START", "Quick")
                put("Y", "Search")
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
            val hasDualScreen = state.displayState.activeMode != com.kvn92.androidfrontend.data.model.ActiveScreenMode.SINGLE_LANDSCAPE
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
                        ?: game?.boxArtUrl?.takeIf { it.isNotBlank() }
                    art to ConsolePlatformPalette.forConsoleId(selected.id)
                }
                libraryUiState.isInDetailView -> {
                    val game = libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
                    val art = game?.heroArtUrl?.takeIf { it.isNotBlank() }
                        ?: game?.boxArtUrl?.takeIf { it.isNotBlank() }
                    val style = game?.consoleId?.let(ConsolePlatformPalette::forConsoleId) ?: hubStyle
                    art to style
                }
                else -> {
                    val activeIndex = visualLibraryDeckIndex ?: libraryUiState.focusedIndex
                    val style = when (val item = libraryUiState.deckItems.getOrNull(activeIndex)) {
                        is LibraryDeckItem.ConsoleDeck -> ConsolePlatformPalette.forConsoleId(item.console.id)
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
                        ?: game?.boxArtUrl?.takeIf { it.isNotBlank() }
                    art to ConsolePlatformPalette.forConsoleId(selected.id)
                }
                rommUiState.isInDetailView -> {
                    val game = rommUiState.cloudGames.getOrNull(rommUiState.focusedIndex)
                    val art = game?.heroArtUrl?.takeIf { it.isNotBlank() }
                        ?: game?.boxArtUrl?.takeIf { it.isNotBlank() }
                    val style = game?.consoleId?.let(ConsolePlatformPalette::forConsoleId) ?: hubStyle
                    art to style
                }
                else -> {
                    val activeIndex = visualRommDeckIndex ?: rommUiState.deckFocusedIndex
                    val style = when (val item = rommUiState.deckItems.getOrNull(activeIndex)) {
                        is LibraryDeckItem.ConsoleDeck -> ConsolePlatformPalette.forConsoleId(item.console.id)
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

