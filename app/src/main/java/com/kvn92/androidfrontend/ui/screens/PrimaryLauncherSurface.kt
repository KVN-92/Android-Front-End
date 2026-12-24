package com.kvn92.androidfrontend.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.kvn92.androidfrontend.core.system.ChangelogSection
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.DiscEntry
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LeftBladeTab
import com.kvn92.androidfrontend.data.model.LocalArtSlot
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.data.model.SearchResultItem
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.ui.audio.ConsoleUiSoundPlayer
import com.kvn92.androidfrontend.ui.components.AtmosphericBackdrop
import com.kvn92.androidfrontend.ui.components.CreateCollectionDialog
import com.kvn92.androidfrontend.ui.components.DiscPickerDialog
import com.kvn92.androidfrontend.ui.components.GameActionMenuDialog
import com.kvn92.androidfrontend.ui.components.LeftBladeOverlay
import com.kvn92.androidfrontend.ui.components.SearchOverlayDialog
import com.kvn92.androidfrontend.ui.components.WhatsNewDialog
import com.kvn92.androidfrontend.ui.theme.ConsolePlatformPalette
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.PlatformVisualStyle
import com.kvn92.androidfrontend.viewmodel.AppsUiState
import com.kvn92.androidfrontend.viewmodel.DownloadsUiState
import com.kvn92.androidfrontend.viewmodel.LibraryUiState
import com.kvn92.androidfrontend.viewmodel.RetroAchievementsUiState
import com.kvn92.androidfrontend.viewmodel.RommUiState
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
    whatsNewSection: ChangelogSection?,
    statusBanner: String?,
    libraryUiState: LibraryUiState,
    appsUiState: AppsUiState,
    rommUiState: RommUiState,
    raUiState: RetroAchievementsUiState,
    downloadsUiState: DownloadsUiState,
    settingsUiState: SettingsUiState,
    isSearchOverlayOpen: Boolean = false,
    searchQuery: String = "",
    searchResults: List<SearchResultItem> = emptyList(),
    onSearchQueryChange: (String) -> Unit = {},
    onSelectSearchResult: (SearchResultItem) -> Unit = {},
    onDismissSearchOverlay: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onSelectHub: (LauncherHub) -> Unit,
    onSelectLeftBladeTab: (LeftBladeTab) -> Unit,
    onOpenQuickPanel: () -> Unit,
    onDismissQuickPanel: () -> Unit,
    onToggleAppsFilter: () -> Unit,
    onDismissWhatsNew: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onRequestBrightnessPermission: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onLibraryConsoleClick: (Int) -> Unit,
    onLibrarySurpriseMeClick: () -> Unit = {},
    onLibrarySmartCollectionClick: (SmartCollectionType) -> Unit = {},
    onLibraryCustomCollectionClick: (Int) -> Unit = {},
    onLibraryCreateCollectionClick: () -> Unit = {},
    onLibraryCreateCollection: (name: String, pinToHome: Boolean) -> Unit = { _, _ -> },
    onLibraryDismissCreateCollection: () -> Unit = {},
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
    onDiscSelected: (GameItem, DiscEntry) -> Unit = { _, _ -> },
    onDiscPickerDismiss: () -> Unit = {},
    onAppsItemClick: (Int) -> Unit,
    onAppsSelectAlphabetBucket: (Char) -> Unit = {},
    onAppsLaunchFromMenu: (InstalledAppInfo) -> Unit = {},
    onAppsLaunchOnScreen: (InstalledAppInfo, AppLaunchScreen) -> Unit = { app, _ -> onAppsLaunchFromMenu(app) },
    onAppsSetPreferredScreen: (InstalledAppInfo, PreferredAppScreen) -> Unit = { _, _ -> },
    onAppsTogglePinToHome: (InstalledAppInfo) -> Unit = {},
    onAppsToggleInCollection: (collectionId: String, packageName: String) -> Unit = { _, _ -> },
    onAppsDismissMenu: () -> Unit = {},
    onRommSyncClick: () -> Unit = {},
    onRommGameClick: (Int) -> Unit = {},
    onRommSelectSystemFilter: (String?) -> Unit = {},
    onRommToggleBatchMode: () -> Unit = {},
    onRommToggleSelectAll: () -> Unit = {},
    onRommDownloadSelectedBatch: () -> Unit = {},
    onRommSelectAlphabetBucket: (Char) -> Unit = {},
    onRommOpenSettings: () -> Unit = {},
    onRommOpenDownloads: () -> Unit = {},
    onRaRefreshClick: () -> Unit = {},
    onRaOpenSettings: () -> Unit = {},
    onDownloadsToggleItem: (String) -> Unit = {},
    onDownloadsCancelItem: (String) -> Unit = {},
    onDownloadsPauseAll: () -> Unit = {},
    onDownloadsResumeAll: () -> Unit = {},
    onDownloadsClearFinished: () -> Unit = {},
    onDownloadsOpenRomm: () -> Unit = {},
    onDownloadsTriggerAppUpdate: () -> Unit = {},
    onDownloadsCancelArtworkQueue: () -> Unit = {},
    onDownloadsOpenSettings: () -> Unit = {},
    onSettingsRowClick: (SettingsRow) -> Unit,
    onResetCustomFolder: (SettingsRow) -> Unit = {},
    onCycleEmulator: (String) -> Unit,
    onDismissEmulatorDialog: () -> Unit,
    onOpenCustomEmulatorDialog: () -> Unit = {},
    onDismissCustomEmulatorDialog: () -> Unit = {},
    onSaveCustomEmulator: (String, String, String, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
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
    val (activeArtUrl, activeStyle) = resolveActiveAtmosphere(
        activeHub = activeHub,
        libraryUiState = libraryUiState,
        rommUiState = rommUiState
    )

    val soundPlayer = remember { ConsoleUiSoundPlayer() }
    soundPlayer.configure(
        pack = settingsUiState.preferences.uiSoundPack,
        volume = settingsUiState.preferences.uiSfxVolume,
        systemVolumeStep = systemStatus.mediaVolumeStep
    )
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    var previousHubOrdinal by remember { mutableIntStateOf(activeHub.ordinal) }
    var previousQuickPanelOpen by remember { mutableStateOf(isQuickPanelOpen) }
    var previousBladeTab by remember { mutableStateOf(leftBladeTab) }
    var previousWhatsNewOpen by remember { mutableStateOf(whatsNewSection != null) }
    var previousLibraryDetailKey by remember {
        mutableStateOf(
            libraryUiState.selectedConsole?.id
                ?: libraryUiState.selectedSmartCollection?.id
                ?: libraryUiState.selectedCustomCollection?.id
        )
    }

    val focusKey = when {
        isQuickPanelOpen -> "blade:${leftBladeTab.name}:${if (leftBladeTab == LeftBladeTab.PAGES) leftBladePageFocusedIndex else quickPanelFocusedIndex}"
        activeHub == LauncherHub.LIBRARY -> "lib:${libraryUiState.topSectionRow}:${libraryUiState.focusedCollectionIndex}:${libraryUiState.selectedConsole?.id}:${libraryUiState.focusedIndex}:${libraryUiState.alphabetBar.isFocused}"
        activeHub == LauncherHub.APPS -> "apps:${appsUiState.activeFilter}:${appsUiState.focusedIndex}:${appsUiState.alphabetBar.isFocused}"
        activeHub == LauncherHub.ROMM -> "romm:${rommUiState.focusedIndex}:${rommUiState.alphabetBar.isFocused}"
        activeHub == LauncherHub.RETRO_ACHIEVEMENTS -> "ra:${raUiState.focusedIndex}"
        activeHub == LauncherHub.DOWNLOADS -> "dl:${downloadsUiState.focusedIndex}"
        activeHub == LauncherHub.SETTINGS -> "set:${settingsUiState.focusedIndex}:${settingsUiState.emulatorDialogFocusedIndex}"
        else -> ""
    }
    var previousFocusKey by remember { mutableStateOf(focusKey) }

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
    LaunchedEffect(leftBladeTab) {
        if (leftBladeTab != previousBladeTab) {
            if (isQuickPanelOpen) {
                soundPlayer.playSwoosh(rising = leftBladeTab == LeftBladeTab.QUICK_SETTINGS)
            }
            previousBladeTab = leftBladeTab
        }
    }
    LaunchedEffect(whatsNewSection != null) {
        val open = whatsNewSection != null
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
    LaunchedEffect(focusKey) {
        if (focusKey != previousFocusKey) {
            val sameSurface = focusKey.substringBefore(':') == previousFocusKey.substringBefore(':')
            if (sameSurface) {
                soundPlayer.playTick()
            }
            previousFocusKey = focusKey
        }
    }

    val blurActive = isQuickPanelOpen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val backdropScrimAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.50f else 0.72f
    val contentBlurModifier = if (blurActive) Modifier.blur(12.dp) else Modifier

    CompositionLocalProvider(LocalPlatformStyle provides activeStyle) {
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(contentBlurModifier)
            ) {
                AtmosphericBackdrop(
                    artUrl = activeArtUrl,
                    platformStyle = activeStyle,
                    wallpaperUrl = settingsUiState.preferences.customWallpaperUri
                )

                AnimatedContent(
                    targetState = activeHub,
                    transitionSpec = {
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
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "hubBladeTransition"
                ) { hub ->
                    when (hub) {
                        LauncherHub.LIBRARY -> LibraryScreen(
                            uiState = libraryUiState,
                            onConsoleClick = onLibraryConsoleClick,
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
                            onBatchAddToCollection = onLibraryBatchAddToCollection
                        )
                        LauncherHub.APPS -> AppsScreen(
                            uiState = appsUiState,
                            onAppClick = onAppsItemClick,
                            onSelectAlphabetBucket = onAppsSelectAlphabetBucket,
                            onAppLaunchFromMenu = onAppsLaunchFromMenu,
                            onAppLaunchOnScreen = onAppsLaunchOnScreen,
                            onSetAppPreferredScreen = onAppsSetPreferredScreen,
                            onTogglePinToHome = onAppsTogglePinToHome,
                            onToggleAppInCollection = onAppsToggleInCollection,
                            onDismissAppMenu = onAppsDismissMenu
                        )
                        LauncherHub.ROMM -> RommScreen(
                            uiState = rommUiState,
                            onSyncClick = onRommSyncClick,
                            onGameClick = onRommGameClick,
                            onSelectSystemFilter = onRommSelectSystemFilter,
                            onToggleBatchMode = onRommToggleBatchMode,
                            onToggleSelectAll = onRommToggleSelectAll,
                            onDownloadSelectedBatch = onRommDownloadSelectedBatch,
                            onSelectAlphabetBucket = onRommSelectAlphabetBucket,
                            onOpenSettings = onRommOpenSettings,
                            onOpenDownloads = onRommOpenDownloads
                        )
                        LauncherHub.RETRO_ACHIEVEMENTS -> RetroAchievementsScreen(
                            uiState = raUiState,
                            onRefreshClick = onRaRefreshClick,
                            onOpenSettings = onRaOpenSettings
                        )
                        LauncherHub.DOWNLOADS -> DownloadsScreen(
                            uiState = downloadsUiState,
                            onToggleItem = onDownloadsToggleItem,
                            onCancelItem = onDownloadsCancelItem,
                            onPauseAll = onDownloadsPauseAll,
                            onResumeAll = onDownloadsResumeAll,
                            onClearFinished = onDownloadsClearFinished,
                            onOpenRomm = onDownloadsOpenRomm,
                            onTriggerAppUpdate = onDownloadsTriggerAppUpdate,
                            onCancelArtworkQueue = onDownloadsCancelArtworkQueue,
                            onOpenSettings = onDownloadsOpenSettings
                        )
                        LauncherHub.SETTINGS -> SettingsScreen(
                            uiState = settingsUiState,
                            onActivateRow = onSettingsRowClick,
                            onResetCustomFolder = onResetCustomFolder,
                            onCycleEmulator = onCycleEmulator,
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
                            onDismissWallpaperModal = onDismissWallpaperModal
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !statusBanner.isNullOrBlank(),
                    enter = fadeIn(tween(140)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(LauncherColors.GlassSurfaceStrong)
                            .border(1.dp, activeStyle.primaryAccent.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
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

            if (!isQuickPanelOpen && !isSearchOverlayOpen && whatsNewSection == null) {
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

            libraryUiState.actionMenuGame?.let { menuGame ->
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
                    onDismiss = onGameMenuDismiss
                )
            }

            libraryUiState.discPickerGame?.let { game ->
                DiscPickerDialog(
                    game = game,
                    discs = libraryUiState.discPickerOptions,
                    onSelectDisc = { disc -> onDiscSelected(game, disc) },
                    onDismiss = onDiscPickerDismiss
                )
            }

            if (libraryUiState.showCreateCollectionDialog) {
                CreateCollectionDialog(
                    onCreate = onLibraryCreateCollection,
                    onDismiss = onLibraryDismissCreateCollection
                )
            }

            if (isSearchOverlayOpen) {
                SearchOverlayDialog(
                    query = searchQuery,
                    results = searchResults,
                    onQueryChange = onSearchQueryChange,
                    onSelectResult = onSelectSearchResult,
                    onDismiss = onDismissSearchOverlay
                )
            }

            AnimatedVisibility(
                visible = isQuickPanelOpen,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(140))
            ) {
                val scrimInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = backdropScrimAlpha))
                        .clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            onClick = onDismissQuickPanel
                        )
                )
            }

            AnimatedVisibility(
                visible = isQuickPanelOpen,
                enter = slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it },
                exit = slideOutHorizontally(tween(150)) { -it },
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
                    onBrightnessChange = onBrightnessChange,
                    onRequestBrightnessPermission = onRequestBrightnessPermission,
                    onVolumeChange = onVolumeChange,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onToggleAppsFilter = onToggleAppsFilter
                )
            }

            AnimatedVisibility(
                visible = whatsNewSection != null,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(140))
            ) {
                whatsNewSection?.let { section ->
                    WhatsNewDialog(
                        section = section,
                        onDismiss = onDismissWhatsNew
                    )
                }
            }
        }
    }
}

private fun resolveActiveAtmosphere(
    activeHub: LauncherHub,
    libraryUiState: LibraryUiState,
    rommUiState: RommUiState
): Pair<String?, PlatformVisualStyle> = when (activeHub) {
    LauncherHub.LIBRARY -> {
        val selected = libraryUiState.selectedConsole
        when {
            selected != null -> {
                val game = libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
                val art = game?.heroArtUrl ?: game?.boxArtUrl ?: selected.photoUrl
                art to ConsolePlatformPalette.forConsoleId(selected.id)
            }
            libraryUiState.isInDetailView -> {
                val game = libraryUiState.gamesInConsole.getOrNull(libraryUiState.focusedIndex)
                val art = game?.heroArtUrl ?: game?.boxArtUrl
                art to ConsolePlatformPalette.forConsoleId(game?.consoleId)
            }
            libraryUiState.topSectionRow == 1 -> {
                val console = libraryUiState.consoles.getOrNull(libraryUiState.focusedIndex)
                (console?.photoUrl ?: console?.logoUrl) to ConsolePlatformPalette.forConsoleId(console?.id)
            }
            else -> null to ConsolePlatformPalette.forHub(LauncherHub.LIBRARY)
        }
    }
    LauncherHub.APPS -> null to ConsolePlatformPalette.forHub(LauncherHub.APPS)
    LauncherHub.ROMM -> {
        val game = rommUiState.cloudGames.getOrNull(rommUiState.focusedIndex)
        (game?.heroArtUrl ?: game?.boxArtUrl) to ConsolePlatformPalette.forHub(LauncherHub.ROMM)
    }
    LauncherHub.RETRO_ACHIEVEMENTS -> null to ConsolePlatformPalette.forHub(LauncherHub.RETRO_ACHIEVEMENTS)
    LauncherHub.DOWNLOADS -> null to ConsolePlatformPalette.forHub(LauncherHub.DOWNLOADS)
    LauncherHub.SETTINGS -> null to ConsolePlatformPalette.forHub(LauncherHub.SETTINGS)
}
