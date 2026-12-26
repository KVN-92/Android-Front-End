package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.cache.ArtworkDiskCache
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.AppStorageManager
import com.kvn92.androidfrontend.core.system.EmulatorLaunchResult
import com.kvn92.androidfrontend.core.system.EmulatorLauncher
import com.kvn92.androidfrontend.core.system.EmulatorOptimizationMode
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.EmulatorSessionSwitchPolicy
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.LibraryQueryEngine
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.core.system.ObtainiumPackEntry
import com.kvn92.androidfrontend.core.system.ObtainiumPackParser
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.core.system.RomDownloadQueueManager
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.CollectionDao
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.CollectionEntity
import com.kvn92.androidfrontend.data.local.entity.CollectionItemEntity
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.ActionDrawerTab
import com.kvn92.androidfrontend.data.model.AlphabetBarState
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.CREATE_COLLECTION_PRESETS
import com.kvn92.androidfrontend.data.model.ConsoleDecksLayoutMath
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.DiscEntry
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GAME_DETAILS_DRAWER_ROW_COUNT
import com.kvn92.androidfrontend.data.model.GameCollection
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.GameQuickDrawerRow
import com.kvn92.androidfrontend.data.model.GameTextEditField
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.data.model.LaunchIgnitionState
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LayoutDensityPreset
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.LibraryLandingSection
import com.kvn92.androidfrontend.data.model.LibrarySortOption
import com.kvn92.androidfrontend.data.model.LocalArtSlot
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.data.model.RaHashVerificationStatus
import com.kvn92.androidfrontend.data.model.RomRaVerificationResult
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.data.model.SuspendedGameSession
import com.kvn92.androidfrontend.data.model.buildGameQuickDrawerRows
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.LayeredArtworkScraper
import com.kvn92.androidfrontend.data.remote.impl.RetroAchievementsJsonParser
import com.kvn92.androidfrontend.data.remote.impl.mergeOnto
import com.kvn92.androidfrontend.ui.components.GameLaunchErrorState
import com.kvn92.androidfrontend.ui.components.LaunchErrorAction
import com.kvn92.androidfrontend.ui.components.NonRaLaunchGuardrail
import com.kvn92.androidfrontend.ui.components.NonRaLaunchWarningState
import com.kvn92.androidfrontend.ui.components.NonRaWarningAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import java.util.UUID

sealed interface LibraryUiEffect {
    data class LaunchGuideFilePicker(val gameId: String) : LibraryUiEffect
    data class LaunchLocalImagePicker(val gameId: String, val slot: LocalArtSlot) : LibraryUiEffect
    data class LaunchVideoSnapPicker(val gameId: String) : LibraryUiEffect
}

data class LibraryUiState(
    val consoles: List<ConsoleInfo> = emptyList(),
    val suspendedSession: SuspendedGameSession? = null,
    val continuePlayingGames: List<GameItem> = emptyList(),
    val selectedConsole: ConsoleInfo? = null,
    val selectedSmartCollection: SmartCollectionType? = null,
    val selectedCustomCollection: GameCollection? = null,
    val collections: List<GameCollection> = emptyList(),
    val smartCollectionCounts: Map<SmartCollectionType, Int> = emptyMap(),
    val gamesInConsole: List<GameItem> = emptyList(),
    val collectionApps: List<InstalledAppInfo> = emptyList(),
    val raTrackedGameIds: Set<String> = emptySet(),
    val sortOption: LibrarySortOption = LibrarySortOption.TITLE_ASC,
    val filterOption: LibraryFilterOption = LibraryFilterOption.ALL,
    val isBatchMode: Boolean = false,
    val selectedBatchGameIds: Set<String> = emptySet(),
    val landingSection: LibraryLandingSection = LibraryLandingSection.CONSOLE_DECKS,
    val focusedContinueIndex: Int = 0,
    val savedConsoleDeckIndex: Int = 0,
    val topSectionRow: Int = 1, // Legacy mirror kept in sync: 0 = Collections/Continue, 1 = Console Decks
    val focusedCollectionIndex: Int = 0,
    val focusedIndex: Int = 0,
    val columns: Int = ConsoleDecksLayoutMath.COLUMNS,
    val layoutDensity: LayoutDensityPreset = LayoutDensityPreset.BALANCED,
    val romRootFolderUri: String? = null,
    val hasScannedLibrary: Boolean = false,
    val actionMenuGame: GameItem? = null,
    val actionDrawerTab: ActionDrawerTab = ActionDrawerTab.QUICK,
    val actionDrawerFocusedIndex: Int = 0,
    val activeTextEditField: GameTextEditField? = null,
    val discPickerGame: GameItem? = null,
    val discPickerOptions: List<DiscEntry> = emptyList(),
    val discPickerFocusedIndex: Int = 0,
    val showCreateCollectionDialog: Boolean = false,
    val createCollectionPresetIndex: Int = 0,
    val createCollectionPinToFront: Boolean = false,
    val createCollectionFocusedRow: Int = 0,
    val availableEmulatorOptionsForMenu: List<EmulatorOptionUi> = emptyList(),
    val availableRetroArchCoresForMenu: List<String> = emptyList(),
    val alphabetBar: AlphabetBarState = AlphabetBarState(),
    val launchError: GameLaunchErrorState? = null,
    val raVerificationByGameId: Map<String, RomRaVerificationResult> = emptyMap(),
    val nonRaLaunchWarning: NonRaLaunchWarningState? = null
) {
    val isInDetailView: Boolean
        get() = selectedConsole != null || selectedSmartCollection != null || selectedCustomCollection != null
}

class LibraryViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val emulatorProfileDao: EmulatorProfileDao,
    private val collectionDao: CollectionDao,
    private val shortcutDao: ShortcutDao,
    private val systemBridge: AndroidSystemBridge,
    private val dualScreenEngine: DualScreenEngine,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val appStorageManager: AppStorageManager,
    private val emulatorLauncher: EmulatorLauncher,
    private val playSessionTracker: PlaySessionTracker,
    private val artworkScraper: LayeredArtworkScraper,
    private val artworkDiskCache: ArtworkDiskCache,
    private val rommClient: HttpRommClient,
    private val romDownloadQueueManager: RomDownloadQueueManager,
    private val retroAchievementsClient: HttpRetroAchievementsClient
) : ViewModel(), HubInputHandler {

    private var allGames: List<GameItem> = emptyList()
    private var allProfiles: List<EmulatorProfile> = emptyList()
    private var allInstalledApps: List<InstalledAppInfo> = emptyList()
    private var latestDefaultAppLaunchScreen: AppLaunchScreen = AppLaunchScreen.TOP_PRIMARY
    private var latestReduceMotion: Boolean = false
    private var latestOptimizationMode: EmulatorOptimizationMode = EmulatorOptimizationMode.RETRO_ACHIEVEMENTS
    private var latestSkippedNonRaWarningGameIds: Set<String> = emptySet()
    private var latestObtainiumByPackage: Map<String, ObtainiumPackEntry> = emptyMap()
    private var latestRaTrackedGameIds: Set<String> = emptySet()
    private var latestMasteredGameIds: Set<String> = emptySet()
    private var latestVerificationResults: Map<String, RomRaVerificationResult> = emptyMap()
    private var didAutoSelectInitialLanding: Boolean = false
    private var returnLandingSection: LibraryLandingSection = LibraryLandingSection.CONSOLE_DECKS
    private var ignitionJob: Job? = null
    private var verifyRomJob: Job? = null

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<LibraryUiEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<LibraryUiEffect> = _effects.asSharedFlow()

    init {
        coordinator.registerHandler(LauncherHub.LIBRARY, this)

        viewModelScope.launch {
            shortcutDao.observeAppShortcuts().collect { shortcuts ->
                allInstalledApps = systemBridge.loadInstalledApps(
                    recentLaunchMap = shortcuts.filter { it.lastLaunchedEpochMs != null }.associate { it.packageName to (it.lastLaunchedEpochMs ?: 0L) },
                    pinnedPackages = shortcuts.filter { it.isPinnedToHome }.map { it.packageName }.toSet(),
                    playTimeMap = shortcuts.associate { it.packageName to it.playTimeMinutes },
                    preferredScreenMap = shortcuts.associate { it.packageName to it.preferredLaunchScreen }
                )
                recomputeDetailAndPublish()
            }
        }

        val collectionsFlow = combine(
            collectionDao.observeCollections(),
            collectionDao.observeAllItems()
        ) { colEntities, itemEntities ->
            val itemsByCol = itemEntities.groupBy { it.collectionId }
            colEntities.map { col ->
                GameCollection(
                    id = col.id,
                    name = col.name,
                    isPinnedToHome = col.isPinnedToHome,
                    createdAtEpochMs = col.createdAtEpochMs,
                    itemKeys = itemsByCol[col.id].orEmpty().map { it.itemKey }
                )
            }
        }

        viewModelScope.launch {
            combine(
                consoleDao.observeAll(),
                gameDao.observeAll(),
                preferencesDataSource.preferencesFlow,
                emulatorProfileDao.observeAll(),
                collectionsFlow,
                appStorageManager.storageState,
                playSessionTracker.suspendedSession
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val dbConsoles = values[0] as List<com.kvn92.androidfrontend.data.local.entity.ConsoleEntity>
                @Suppress("UNCHECKED_CAST")
                val dbGames = values[1] as List<com.kvn92.androidfrontend.data.local.entity.GameEntity>
                val prefs = values[2] as com.kvn92.androidfrontend.data.local.LauncherPreferences
                latestDefaultAppLaunchScreen = prefs.defaultAppLaunchScreen
                latestReduceMotion = prefs.reduceMotion
                latestOptimizationMode = prefs.emulatorOptimizationMode
                latestSkippedNonRaWarningGameIds = prefs.skippedNonRaWarningGameIds()
                latestObtainiumByPackage = ObtainiumPackParser
                    .parsePackJson(prefs.obtainiumPackSnapshotJson)
                    .associateBy { it.packageId.lowercase() }
                @Suppress("UNCHECKED_CAST")
                val profiles = values[3] as List<com.kvn92.androidfrontend.data.local.entity.EmulatorProfileEntity>
                @Suppress("UNCHECKED_CAST")
                val collections = values[4] as List<GameCollection>
                val suspended = values[6] as SuspendedGameSession?

                allProfiles = profiles.map { it.toModel() }
                val hasScanned = dbConsoles.isNotEmpty() || dbGames.isNotEmpty()
                val consoles = dbConsoles.map { it.toModel() }
                val games = dbGames.map { it.toModel() }

                allGames = games
                val continuePlayingRaw = LibraryQueryEngine.resolveContinuePlaying(games, maxItems = 4)
                val continuePlaying = if (suspended != null) {
                    continuePlayingRaw.filterNot { it.id == suspended.gameId }.take(3)
                } else {
                    continuePlayingRaw
                }
                val raTrackedIds = computeRaTrackedIds(games)
                latestRaTrackedGameIds = raTrackedIds
                latestMasteredGameIds = computeMasteredGameIds(games)
                val smartCounts = SmartCollectionType.entries.associateWith { type ->
                    LibraryQueryEngine.resolveSmartCollection(type, games).size
                }

                val current = _uiState.value
                val selectedConsole = consoles.firstOrNull { it.id == current.selectedConsole?.id }
                val selectedCustom = collections.firstOrNull { it.id == current.selectedCustomCollection?.id }
                val menuGame = current.actionMenuGame?.let { g -> games.firstOrNull { it.id == g.id } ?: g }
                val (detailGames, detailApps) = computeDetailItems(
                    selectedConsole = selectedConsole,
                    selectedSmart = current.selectedSmartCollection,
                    selectedCustom = selectedCustom,
                    games = games,
                    sort = current.sortOption,
                    filter = current.filterOption
                )
                val totalDetail = detailGames.size + detailApps.size
                val topCount = if (current.isInDetailView) totalDetail else consoles.size
                val safeIndex = if (topCount > 0) current.focusedIndex.coerceIn(0, topCount - 1) else 0
                val safeSavedConsoleIdx = if (consoles.isNotEmpty()) {
                    current.savedConsoleDeckIndex.coerceIn(0, consoles.lastIndex)
                } else {
                    0
                }
                val safeContinueIdx = if (continuePlaying.isNotEmpty()) {
                    current.focusedContinueIndex.coerceIn(0, continuePlaying.lastIndex)
                } else {
                    0
                }
                // Strip = Surprise Me + Smart Collections + Custom Collections + "+ New" button
                val collectionsStripSize = 1 + SmartCollectionType.entries.size + collections.size + 1
                val safeColIdx = if (collectionsStripSize > 0) {
                    current.focusedCollectionIndex.coerceIn(0, collectionsStripSize - 1)
                } else {
                    0
                }
                val nextLandingSection = when {
                    !didAutoSelectInitialLanding && (consoles.isNotEmpty() || games.isNotEmpty()) -> {
                        didAutoSelectInitialLanding = true
                        when {
                            suspended != null -> LibraryLandingSection.SUSPENDED_GAME
                            continuePlaying.isNotEmpty() -> LibraryLandingSection.CONTINUE_PLAYING
                            else -> LibraryLandingSection.CONSOLE_DECKS
                        }
                    }
                    current.landingSection == LibraryLandingSection.SUSPENDED_GAME && suspended == null ->
                        if (continuePlaying.isNotEmpty()) LibraryLandingSection.CONTINUE_PLAYING else LibraryLandingSection.CONSOLE_DECKS
                    current.landingSection == LibraryLandingSection.CONTINUE_PLAYING && continuePlaying.isEmpty() ->
                        if (suspended != null) LibraryLandingSection.SUSPENDED_GAME else LibraryLandingSection.CONSOLE_DECKS
                    else -> current.landingSection
                }
                val (menuEmuOptions, menuCores) = buildMenuEmulatorOptions(menuGame)
                val updatedAlphabetBar = if (current.isInDetailView) {
                    buildDetailAlphabetBar(
                        games = detailGames,
                        apps = detailApps,
                        focusedIndex = safeIndex,
                        sort = current.sortOption,
                        isBarFocused = current.alphabetBar.isFocused &&
                            menuGame == null &&
                            current.discPickerGame == null &&
                            !current.showCreateCollectionDialog,
                        pulseToken = current.alphabetBar.jumpPulseToken
                    )
                } else {
                    AlphabetBarState()
                }

                current.copy(
                    consoles = consoles,
                    suspendedSession = suspended,
                    continuePlayingGames = continuePlaying,
                    selectedConsole = selectedConsole,
                    selectedCustomCollection = selectedCustom,
                    collections = collections,
                    smartCollectionCounts = smartCounts,
                    gamesInConsole = detailGames,
                    collectionApps = detailApps,
                    raTrackedGameIds = raTrackedIds,
                    landingSection = nextLandingSection,
                    focusedContinueIndex = safeContinueIdx,
                    savedConsoleDeckIndex = safeSavedConsoleIdx,
                    topSectionRow = if (nextLandingSection == LibraryLandingSection.CONSOLE_DECKS) 1 else 0,
                    focusedIndex = safeIndex,
                    focusedCollectionIndex = safeColIdx,
                    columns = ConsoleDecksLayoutMath.COLUMNS,
                    layoutDensity = prefs.layoutDensity,
                    romRootFolderUri = appStorageManager.resolveEffectiveRomFolderUri(prefs.romRootFolderUri),
                    hasScannedLibrary = hasScanned,
                    actionMenuGame = menuGame,
                    availableEmulatorOptionsForMenu = menuEmuOptions,
                    availableRetroArchCoresForMenu = menuCores,
                    alphabetBar = updatedAlphabetBar
                )
            }.collect { updated ->
                _uiState.value = updated
                if (coordinator.activeHub.value == LauncherHub.LIBRARY) {
                    publishCurrentFocus()
                }
            }
        }

        viewModelScope.launch {
            retroAchievementsClient.profileFeed.collect {
                val tracked = computeRaTrackedIds(allGames)
                latestRaTrackedGameIds = tracked
                latestMasteredGameIds = computeMasteredGameIds(allGames)
                _uiState.update { it.copy(raTrackedGameIds = tracked) }
                if (_uiState.value.filterOption in setOf(
                        LibraryFilterOption.RA_SUPPORTED,
                        LibraryFilterOption.UNMASTERED,
                        LibraryFilterOption.RA_VERIFIED
                    )
                ) {
                    recomputeDetailAndPublish()
                } else if (coordinator.activeHub.value == LauncherHub.LIBRARY) {
                    publishCurrentFocus()
                }
            }
        }

        viewModelScope.launch {
            retroAchievementsClient.verificationResults.collect { results ->
                latestVerificationResults = results
                _uiState.update { it.copy(raVerificationByGameId = results) }
                if (_uiState.value.filterOption in setOf(
                        LibraryFilterOption.RA_SUPPORTED,
                        LibraryFilterOption.UNMASTERED,
                        LibraryFilterOption.RA_VERIFIED
                    )
                ) {
                    recomputeDetailAndPublish()
                }
            }
        }

        viewModelScope.launch {
            coordinator.launchFocusedEvents.collect { preview ->
                if (preview.hub != LauncherHub.LIBRARY) return@collect
                val target = preview.launchTargetId ?: return@collect
                when {
                    target == "surprise:library" -> surpriseMe()
                    target.startsWith("game:") -> {
                        val gameId = target.removePrefix("game:")
                        val game = allGames.firstOrNull { it.id == gameId } ?: return@collect
                        activateOrPickDisc(game)
                    }
                    target.startsWith("console:") -> openConsole(target.removePrefix("console:"))
                    target.startsWith("app:") -> launchAndroidApp(target.removePrefix("app:"))
                }
            }
        }

        viewModelScope.launch {
            coordinator.surpriseMeRequests.collect {
                surpriseMe()
            }
        }

        viewModelScope.launch {
            coordinator.openGameMenuEvents.collect { gameId ->
                val game = allGames.firstOrNull { it.id == gameId } ?: return@collect
                openGameActionMenu(game)
            }
        }

        viewModelScope.launch {
            coordinator.activateSearchResultEvents.collect { item ->
                when {
                    item.targetKey.startsWith("console:") -> {
                        openConsole(item.targetKey.removePrefix("console:"))
                        coordinator.selectHub(LauncherHub.LIBRARY)
                    }
                    item.targetKey.startsWith("game:") -> {
                        val gameId = item.targetKey.removePrefix("game:")
                        val game = allGames.firstOrNull { it.id == gameId } ?: return@collect
                        coordinator.selectHub(LauncherHub.LIBRARY)
                        openConsole(game.consoleId)
                        activateOrPickDisc(game)
                    }
                }
            }
        }
    }

    override fun onHubActivated() {
        publishCurrentFocus()
    }

    override fun onReturnFromExternalAppToHome() {
        val suspended = playSessionTracker.suspendedSession.value ?: _uiState.value.suspendedSession
        _uiState.update { current ->
            val targetSection = when {
                suspended != null -> LibraryLandingSection.SUSPENDED_GAME
                current.continuePlayingGames.isNotEmpty() -> LibraryLandingSection.CONTINUE_PLAYING
                else -> LibraryLandingSection.CONSOLE_DECKS
            }
            current.copy(
                suspendedSession = suspended,
                selectedConsole = null,
                selectedSmartCollection = null,
                selectedCustomCollection = null,
                gamesInConsole = emptyList(),
                collectionApps = emptyList(),
                isBatchMode = false,
                selectedBatchGameIds = emptySet(),
                actionMenuGame = null,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionDrawerFocusedIndex = 0,
                activeTextEditField = null,
                discPickerGame = null,
                discPickerOptions = emptyList(),
                discPickerFocusedIndex = 0,
                showCreateCollectionDialog = false,
                launchError = null,
                nonRaLaunchWarning = null,
                alphabetBar = AlphabetBarState(),
                landingSection = targetSection,
                topSectionRow = if (targetSection == LibraryLandingSection.CONSOLE_DECKS) 1 else 0
            )
        }
        publishCurrentFocus()
    }

    fun focusSuspendedGameOnHomeIfPresent() {
        val suspended = playSessionTracker.suspendedSession.value ?: return
        _uiState.update { current ->
            if (current.isInDetailView) {
                current.copy(suspendedSession = suspended)
            } else {
                current.copy(
                    suspendedSession = suspended,
                    landingSection = LibraryLandingSection.SUSPENDED_GAME,
                    topSectionRow = 0
                )
            }
        }
        publishCurrentFocus()
    }

    override fun onHomePressedAtRootHub(): Boolean {
        val state = _uiState.value
        val hasLibrarySubViewOrOverlay = state.isInDetailView ||
            state.actionMenuGame != null ||
            state.discPickerGame != null ||
            state.showCreateCollectionDialog ||
            state.activeTextEditField != null ||
            state.launchError != null ||
            state.nonRaLaunchWarning != null ||
            state.isBatchMode
        if (hasLibrarySubViewOrOverlay) {
            onReturnFromExternalAppToHome()
            haptics.back()
            return true
        }
        val suspended = playSessionTracker.suspendedSession.value ?: state.suspendedSession
        if (EmulatorSessionSwitchPolicy.canResumeOnSecondHomePress(suspended, System.currentTimeMillis())) {
            resumeSuspendedGame()
            return true
        }
        return suspended != null
    }

    override fun onBack(): Boolean {
        val state = _uiState.value
        if (state.nonRaLaunchWarning != null) {
            dismissNonRaLaunchWarning()
            return true
        }
        if (state.launchError != null) {
            dismissLaunchError()
            return true
        }
        if (state.activeTextEditField != null) {
            dismissGameTextEditSheet()
            return true
        }
        if (state.showCreateCollectionDialog) {
            dismissCreateCollectionDialog()
            return true
        }
        if (state.discPickerGame != null) {
            dismissDiscPicker()
            return true
        }
        if (state.actionMenuGame != null) {
            dismissGameActionMenu()
            return true
        }
        if (state.isInDetailView && state.alphabetBar.isFocused) {
            setAlphabetBarFocused(false)
            return true
        }
        if (state.isBatchMode) {
            exitBatchMode()
            return true
        }
        return if (state.isInDetailView) {
            closeDetailView()
            true
        } else {
            false
        }
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        val activeWarning = state.nonRaLaunchWarning
        if (activeWarning != null) {
            handleNonRaWarningCommand(command, activeWarning)
            return
        }
        val activeError = state.launchError
        if (activeError != null) {
            handleLaunchErrorCommand(command, activeError)
            return
        }
        if (state.activeTextEditField != null) {
            return
        }
        if (state.showCreateCollectionDialog) {
            handleCreateCollectionCommand(command, state)
            return
        }
        val discGame = state.discPickerGame
        if (discGame != null) {
            handleDiscPickerCommand(command, discGame, state)
            return
        }
        val menuGame = state.actionMenuGame
        if (menuGame != null) {
            handleGameDrawerCommand(command, menuGame, state)
            return
        }

        if (!state.isInDetailView) {
            handleTopLevelInput(state, command)
            return
        }

        val totalCount = state.gamesInConsole.size + state.collectionApps.size
        if (totalCount == 0) {
            if (command != ControllerCommand.CONFIRM) haptics.boundaryThud()
            return
        }

        if (state.alphabetBar.isFocused) {
            when (command) {
                ControllerCommand.MOVE_UP -> stepAlphabetLetter(forward = false, pulseBubble = false)
                ControllerCommand.MOVE_DOWN -> stepAlphabetLetter(forward = true, pulseBubble = false)
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.CONFIRM -> {
                    setAlphabetBarFocused(false)
                    haptics.tick()
                }
                ControllerCommand.MOVE_RIGHT -> haptics.boundaryThud()
                else -> Unit
            }
            return
        }

        val cols = GamesGridLayoutMath.COLUMNS
        val idx = state.focusedIndex
        when (command) {
            ControllerCommand.MOVE_LEFT -> moveTo(idx - 1, totalCount)
            ControllerCommand.MOVE_RIGHT -> {
                val inRightmostSlot = (idx % cols == cols - 1) || (idx == totalCount - 1)
                if (inRightmostSlot && state.alphabetBar.showLetters) {
                    setAlphabetBarFocused(true)
                    haptics.tick()
                } else {
                    moveTo(idx + 1, totalCount)
                }
            }
            ControllerCommand.MOVE_UP -> moveTo(idx - cols, totalCount)
            ControllerCommand.MOVE_DOWN -> moveTo(idx + cols, totalCount)
            ControllerCommand.CONFIRM -> {
                if (idx < state.gamesInConsole.size) {
                    val game = state.gamesInConsole[idx]
                    if (state.isBatchMode) toggleBatchSelection(game.id) else activateGame(game)
                } else {
                    val app = state.collectionApps.getOrNull(idx - state.gamesInConsole.size) ?: return
                    launchAndroidApp(app.shortcut.packageName, app.shortcut.activityName)
                }
            }
            else -> Unit
        }
    }

    private fun handleCreateCollectionCommand(command: ControllerCommand, state: LibraryUiState) {
        val row = state.createCollectionFocusedRow.coerceIn(0, 2)
        when (command) {
            ControllerCommand.MOVE_UP -> {
                val next = (row - 1).coerceAtLeast(0)
                if (next == row) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(createCollectionFocusedRow = next) }
            }
            ControllerCommand.MOVE_DOWN -> {
                val next = (row + 1).coerceAtMost(2)
                if (next == row) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(createCollectionFocusedRow = next) }
            }
            ControllerCommand.MOVE_LEFT -> {
                when (row) {
                    0 -> cycleCreateCollectionPreset(-1)
                    1 -> toggleCreateCollectionPinToFront()
                    else -> haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_RIGHT -> {
                when (row) {
                    0 -> cycleCreateCollectionPreset(1)
                    1 -> toggleCreateCollectionPinToFront()
                    else -> haptics.boundaryThud()
                }
            }
            ControllerCommand.CONFIRM -> {
                when (row) {
                    0 -> cycleCreateCollectionPreset(1)
                    1 -> toggleCreateCollectionPinToFront()
                    2 -> {
                        val name = CREATE_COLLECTION_PRESETS.getOrElse(state.createCollectionPresetIndex) { "Favorites+" }
                        createCollection(name, state.createCollectionPinToFront)
                    }
                }
            }
            else -> Unit
        }
    }

    private fun handleDiscPickerCommand(
        command: ControllerCommand,
        game: GameItem,
        state: LibraryUiState
    ) {
        val count = state.discPickerOptions.size
        if (count == 0) {
            dismissDiscPicker()
            return
        }
        val idx = state.discPickerFocusedIndex.coerceIn(0, count - 1)
        when (command) {
            ControllerCommand.MOVE_UP -> {
                val next = (idx - 1).coerceAtLeast(0)
                if (next == idx) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(discPickerFocusedIndex = next) }
            }
            ControllerCommand.MOVE_DOWN -> {
                val next = (idx + 1).coerceAtMost(count - 1)
                if (next == idx) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(discPickerFocusedIndex = next) }
            }
            ControllerCommand.CONFIRM -> {
                val disc = state.discPickerOptions.getOrNull(idx) ?: return
                haptics.confirm()
                launchSpecificDisc(game, disc)
            }
            else -> Unit
        }
    }

    private fun handleGameDrawerCommand(
        command: ControllerCommand,
        game: GameItem,
        state: LibraryUiState
    ) {
        if (state.actionDrawerTab == ActionDrawerTab.QUICK) {
            val discCount = MultiDiscGrouper.decodeDiscs(game.discUrisJson).size.coerceAtLeast(1)
            val rows = buildGameQuickDrawerRows(
                discCount = discCount,
                hasRetroArchCores = state.availableRetroArchCoresForMenu.isNotEmpty(),
                collectionIds = state.collections.map { it.id },
                isSuspended = state.suspendedSession?.gameId == game.id
            )
            val maxIdx = (rows.size - 1).coerceAtLeast(0)
            val idx = state.actionDrawerFocusedIndex.coerceIn(0, maxIdx)
            when (command) {
                ControllerCommand.MOVE_UP -> {
                    val next = (idx - 1).coerceAtLeast(0)
                    if (next == idx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionDrawerFocusedIndex = next) }
                }
                ControllerCommand.MOVE_DOWN -> {
                    val next = (idx + 1).coerceAtMost(maxIdx)
                    if (next == idx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionDrawerFocusedIndex = next) }
                }
                ControllerCommand.MOVE_LEFT -> stepGameQuickDrawerRow(rows.getOrNull(idx), game, state, delta = -1)
                ControllerCommand.MOVE_RIGHT -> stepGameQuickDrawerRow(rows.getOrNull(idx), game, state, delta = 1)
                ControllerCommand.CONFIRM -> activateGameQuickDrawerRow(rows.getOrNull(idx), game, state)
                else -> Unit
            }
        } else {
            val maxIdx = GAME_DETAILS_DRAWER_ROW_COUNT - 1
            val idx = state.actionDrawerFocusedIndex.coerceIn(0, maxIdx)
            when (command) {
                ControllerCommand.MOVE_UP -> {
                    val next = (idx - 1).coerceAtLeast(0)
                    if (next == idx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionDrawerFocusedIndex = next) }
                }
                ControllerCommand.MOVE_DOWN -> {
                    val next = (idx + 1).coerceAtMost(maxIdx)
                    if (next == idx) haptics.boundaryThud() else haptics.tick()
                    _uiState.update { it.copy(actionDrawerFocusedIndex = next) }
                }
                ControllerCommand.CONFIRM -> activateGameDetailsDrawerRow(idx, game)
                else -> Unit
            }
        }
    }

    private fun stepGameQuickDrawerRow(
        row: GameQuickDrawerRow?,
        game: GameItem,
        state: LibraryUiState,
        delta: Int
    ) {
        when (row) {
            GameQuickDrawerRow.PlayStatus -> {
                val entries = GamePlayStatus.entries
                val cur = entries.indexOf(game.playStatusEnum).coerceAtLeast(0)
                val next = entries[(cur + delta + entries.size) % entries.size]
                setGamePlayStatus(game.id, next)
            }
            GameQuickDrawerRow.Emulator -> {
                val ids = listOf<String?>(null) + state.availableEmulatorOptionsForMenu.map { it.profileId }
                val cur = ids.indexOf(game.overrideEmulatorProfileId).coerceAtLeast(0)
                val nextId = ids[(cur + delta + ids.size) % ids.size]
                haptics.tick()
                setGameEmulatorOverride(game.id, nextId, game.overrideRetroArchCore)
            }
            GameQuickDrawerRow.RetroArchCore -> {
                val cores = listOf<String?>(null) + state.availableRetroArchCoresForMenu
                val cur = cores.indexOf(game.overrideRetroArchCore).coerceAtLeast(0)
                val nextCore = cores[(cur + delta + cores.size) % cores.size]
                haptics.tick()
                setGameEmulatorOverride(game.id, game.overrideEmulatorProfileId, nextCore)
            }
            else -> haptics.boundaryThud()
        }
    }

    private fun activateGameQuickDrawerRow(
        row: GameQuickDrawerRow?,
        game: GameItem,
        state: LibraryUiState
    ) {
        when (row) {
            GameQuickDrawerRow.CloseRunningGame -> closeSuspendedGame()
            GameQuickDrawerRow.Play -> launchGameFromMenu(game)
            GameQuickDrawerRow.ChooseDisc -> openDiscPicker(game)
            GameQuickDrawerRow.Favorite -> toggleFavorite(game)
            GameQuickDrawerRow.PlayStatus,
            GameQuickDrawerRow.Emulator,
            GameQuickDrawerRow.RetroArchCore -> stepGameQuickDrawerRow(row, game, state, delta = 1)
            is GameQuickDrawerRow.Collection -> {
                haptics.confirm()
                toggleGameInCollection(row.collectionId, game.id)
            }
            GameQuickDrawerRow.NewCollection -> openCreateCollectionDialog()
            GameQuickDrawerRow.SurpriseMe -> {
                dismissGameActionMenu()
                surpriseMe()
            }
            null -> Unit
        }
    }

    private fun activateGameDetailsDrawerRow(index: Int, game: GameItem) {
        when (index) {
            0 -> scrapeArtworkForSingleGame(game)
            1 -> requestPickLocalArtwork(game.id, LocalArtSlot.BOX_ART)
            2 -> requestPickLocalArtwork(game.id, LocalArtSlot.HERO_ART)
            3 -> requestPickLocalArtwork(game.id, LocalArtSlot.CLEAR_LOGO)
            4 -> requestPickVideoSnap(game.id)
            5 -> requestPickGuideForGame(game.id)
            6 -> openGameTextEditSheet(GameTextEditField.DISPLAY_TITLE)
            7 -> openGameTextEditSheet(GameTextEditField.RA_GAME_ID)
            8 -> openGameTextEditSheet(GameTextEditField.NOTES)
            9 -> {
                haptics.confirm()
                resetCustomMedia(game.id)
            }
            10 -> {
                haptics.confirm()
                setGameHidden(game.id, !game.isHidden)
            }
        }
    }

    private fun handleTopLevelInput(state: LibraryUiState, command: ControllerCommand) {
        val continueCount = state.continuePlayingGames.size
        val stripCount = 1 + SmartCollectionType.entries.size + state.collections.size + 1
        val consoleCount = state.consoles.size
        val cols = ConsoleDecksLayoutMath.COLUMNS

        when (state.landingSection) {
            LibraryLandingSection.SUSPENDED_GAME -> {
                if (state.suspendedSession == null) {
                    val fallback = if (continueCount > 0) {
                        LibraryLandingSection.CONTINUE_PLAYING
                    } else {
                        LibraryLandingSection.CONSOLE_DECKS
                    }
                    switchLandingSection(fallback)
                    return
                }
                when (command) {
                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.MOVE_UP -> haptics.boundaryThud()
                    ControllerCommand.MOVE_RIGHT -> {
                        if (continueCount > 0) {
                            _uiState.update { it.copy(focusedContinueIndex = 0) }
                            switchLandingSection(LibraryLandingSection.CONTINUE_PLAYING)
                        } else {
                            haptics.boundaryThud()
                        }
                    }
                    ControllerCommand.MOVE_DOWN -> switchLandingSection(LibraryLandingSection.COLLECTIONS)
                    ControllerCommand.CONFIRM -> resumeSuspendedGame()
                    else -> Unit
                }
            }

            LibraryLandingSection.CONTINUE_PLAYING -> {
                if (continueCount == 0) {
                    val fallback = if (state.suspendedSession != null) {
                        LibraryLandingSection.SUSPENDED_GAME
                    } else {
                        LibraryLandingSection.CONSOLE_DECKS
                    }
                    switchLandingSection(fallback)
                    return
                }
                val idx = state.focusedContinueIndex.coerceIn(0, continueCount - 1)
                when (command) {
                    ControllerCommand.MOVE_LEFT -> {
                        if (idx <= 0) {
                            if (state.suspendedSession != null) {
                                switchLandingSection(LibraryLandingSection.SUSPENDED_GAME)
                            } else {
                                haptics.boundaryThud()
                            }
                        } else {
                            _uiState.update { it.copy(focusedContinueIndex = idx - 1) }
                            haptics.tick()
                            publishCurrentFocus()
                        }
                    }
                    ControllerCommand.MOVE_RIGHT -> {
                        if (idx >= continueCount - 1) haptics.boundaryThud() else {
                            _uiState.update { it.copy(focusedContinueIndex = idx + 1) }
                            haptics.tick()
                            publishCurrentFocus()
                        }
                    }
                    ControllerCommand.MOVE_DOWN -> switchLandingSection(LibraryLandingSection.COLLECTIONS)
                    ControllerCommand.MOVE_UP -> haptics.boundaryThud()
                    ControllerCommand.CONFIRM -> {
                        val game = state.continuePlayingGames.getOrNull(idx) ?: return
                        activateGame(game)
                    }
                    else -> Unit
                }
            }

            LibraryLandingSection.COLLECTIONS -> {
                val idx = state.focusedCollectionIndex.coerceIn(0, stripCount - 1)
                when (command) {
                    ControllerCommand.MOVE_LEFT -> {
                        if (idx <= 0) {
                            haptics.boundaryThud()
                        } else {
                            _uiState.update { it.copy(focusedCollectionIndex = idx - 1) }
                            haptics.tick()
                            publishCurrentFocus()
                        }
                    }
                    ControllerCommand.MOVE_RIGHT -> {
                        if (idx >= stripCount - 1) {
                            haptics.boundaryThud()
                        } else {
                            _uiState.update { it.copy(focusedCollectionIndex = idx + 1) }
                            haptics.tick()
                            publishCurrentFocus()
                        }
                    }
                    ControllerCommand.MOVE_UP -> {
                        when {
                            state.suspendedSession != null -> switchLandingSection(LibraryLandingSection.SUSPENDED_GAME)
                            continueCount > 0 -> switchLandingSection(LibraryLandingSection.CONTINUE_PLAYING)
                            else -> haptics.boundaryThud()
                        }
                    }
                    ControllerCommand.MOVE_DOWN -> {
                        if (consoleCount > 0) {
                            switchLandingSection(LibraryLandingSection.CONSOLE_DECKS)
                        } else {
                            haptics.boundaryThud()
                        }
                    }
                    ControllerCommand.CONFIRM -> openCollectionAtStripIndex(idx)
                    else -> Unit
                }
            }

            LibraryLandingSection.CONSOLE_DECKS -> {
                if (consoleCount == 0) {
                    if (command == ControllerCommand.MOVE_UP) {
                        switchLandingSection(LibraryLandingSection.COLLECTIONS)
                    } else {
                        haptics.boundaryThud()
                    }
                    return
                }
                val idx = state.focusedIndex.coerceIn(0, consoleCount - 1)
                when (command) {
                    ControllerCommand.MOVE_LEFT -> moveToConsoleDeck(idx - 1, consoleCount)
                    ControllerCommand.MOVE_RIGHT -> moveToConsoleDeck(idx + 1, consoleCount)
                    ControllerCommand.MOVE_UP -> {
                        if (idx < cols) {
                            switchLandingSection(LibraryLandingSection.COLLECTIONS)
                        } else {
                            moveToConsoleDeck(idx - cols, consoleCount)
                        }
                    }
                    ControllerCommand.MOVE_DOWN -> moveToConsoleDeck(idx + cols, consoleCount)
                    ControllerCommand.CONFIRM -> openConsole(state.consoles[idx].id)
                    else -> Unit
                }
            }
        }
    }

    private fun switchLandingSection(target: LibraryLandingSection) {
        _uiState.update { current ->
            val safeConsole = if (current.consoles.isNotEmpty()) {
                current.savedConsoleDeckIndex.coerceIn(0, current.consoles.lastIndex)
            } else {
                0
            }
            current.copy(
                landingSection = target,
                topSectionRow = if (target == LibraryLandingSection.CONSOLE_DECKS) 1 else 0,
                focusedIndex = if (target == LibraryLandingSection.CONSOLE_DECKS) safeConsole else current.focusedIndex
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun moveToConsoleDeck(target: Int, count: Int) {
        if (target !in 0 until count) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                savedConsoleDeckIndex = target
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        if (state.launchError != null || state.activeTextEditField != null || state.showCreateCollectionDialog || state.discPickerGame != null) {
            return
        }
        if (state.actionMenuGame != null) {
            when (command) {
                ControllerCommand.PREV_HUB -> selectGameDrawerTab(ActionDrawerTab.QUICK)
                ControllerCommand.NEXT_HUB -> selectGameDrawerTab(ActionDrawerTab.DETAILS)
                ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
                ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }

        when (command) {
            ControllerCommand.LEFT_STICK_CLICK -> {
                coordinator.requestOpenSearch()
            }
            ControllerCommand.RIGHT_STICK_CLICK -> {
                if (state.isInDetailView) {
                    toggleBatchMode()
                } else {
                    val count = state.consoles.size
                    if (count > 0) moveToConsoleDeck(count - 1, count) else haptics.boundaryThud()
                }
            }
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            ControllerCommand.PREV_HUB -> {
                if (state.isInDetailView) {
                    cycleSort()
                } else {
                    val sections = buildList {
                        if (state.suspendedSession != null) add(LibraryLandingSection.SUSPENDED_GAME)
                        if (state.continuePlayingGames.isNotEmpty()) add(LibraryLandingSection.CONTINUE_PLAYING)
                        add(LibraryLandingSection.COLLECTIONS)
                        add(LibraryLandingSection.CONSOLE_DECKS)
                    }
                    val cur = sections.indexOf(state.landingSection).coerceAtLeast(0)
                    val prev = sections[(cur - 1).coerceAtLeast(0)]
                    if (prev == state.landingSection) haptics.boundaryThud() else switchLandingSection(prev)
                }
            }
            ControllerCommand.NEXT_HUB -> {
                if (state.isInDetailView) {
                    cycleFilter()
                } else {
                    val sections = buildList {
                        if (state.suspendedSession != null) add(LibraryLandingSection.SUSPENDED_GAME)
                        if (state.continuePlayingGames.isNotEmpty()) add(LibraryLandingSection.CONTINUE_PLAYING)
                        add(LibraryLandingSection.COLLECTIONS)
                        add(LibraryLandingSection.CONSOLE_DECKS)
                    }
                    val cur = sections.indexOf(state.landingSection).coerceAtLeast(0)
                    val next = sections[(cur + 1).coerceAtMost(sections.lastIndex)]
                    if (next == state.landingSection) haptics.boundaryThud() else switchLandingSection(next)
                }
            }
            ControllerCommand.TRIGGER_L2 -> {
                if (state.isInDetailView) {
                    handleDetailTrigger(state, forward = false)
                } else if (state.consoles.isNotEmpty()) {
                    val target = (state.focusedIndex - ConsoleDecksLayoutMath.ITEMS_PER_PAGE).coerceAtLeast(0)
                    if (state.landingSection != LibraryLandingSection.CONSOLE_DECKS) {
                        switchLandingSection(LibraryLandingSection.CONSOLE_DECKS)
                    }
                    moveToConsoleDeck(target, state.consoles.size)
                }
            }
            ControllerCommand.TRIGGER_R2 -> {
                if (state.isInDetailView) {
                    handleDetailTrigger(state, forward = true)
                } else if (state.consoles.isNotEmpty()) {
                    val target = (state.focusedIndex + ConsoleDecksLayoutMath.ITEMS_PER_PAGE)
                        .coerceAtMost(state.consoles.lastIndex)
                    if (state.landingSection != LibraryLandingSection.CONSOLE_DECKS) {
                        switchLandingSection(LibraryLandingSection.CONSOLE_DECKS)
                    }
                    moveToConsoleDeck(target, state.consoles.size)
                }
            }
            ControllerCommand.ACTION_X -> {
                if (!state.isInDetailView) {
                    when (state.landingSection) {
                        LibraryLandingSection.SUSPENDED_GAME -> closeSuspendedGame()
                        LibraryLandingSection.CONTINUE_PLAYING -> {
                            val game = state.continuePlayingGames.getOrNull(state.focusedContinueIndex) ?: return
                            openGameActionMenu(game)
                        }
                        LibraryLandingSection.COLLECTIONS -> {
                            val customIdx = state.focusedCollectionIndex - 1 - SmartCollectionType.entries.size
                            val custom = state.collections.getOrNull(customIdx)
                            if (custom != null) {
                                toggleCollectionPinned(custom.id)
                            } else {
                                openCollectionAtStripIndex(state.focusedCollectionIndex)
                            }
                        }
                        LibraryLandingSection.CONSOLE_DECKS -> {
                            val console = state.consoles.getOrNull(state.focusedIndex) ?: return
                            openConsole(console.id)
                        }
                    }
                } else {
                    val game = state.gamesInConsole.getOrNull(state.focusedIndex) ?: return
                    openGameActionMenu(game)
                }
            }
            ControllerCommand.ACTION_Y -> {
                if (state.isInDetailView) {
                    val game = state.gamesInConsole.getOrNull(state.focusedIndex) ?: return
                    toggleFavorite(game)
                } else if (state.landingSection == LibraryLandingSection.SUSPENDED_GAME) {
                    val suspended = state.suspendedSession ?: return
                    val game = allGames.firstOrNull { it.id == suspended.gameId } ?: return
                    openGameActionMenu(game)
                } else if (state.landingSection == LibraryLandingSection.CONTINUE_PLAYING) {
                    val game = state.continuePlayingGames.getOrNull(state.focusedContinueIndex) ?: return
                    toggleFavorite(game)
                } else {
                    surpriseMe()
                }
            }
            else -> Unit
        }
    }

    private fun openCollectionAtStripIndex(index: Int) {
        if (index == 0) {
            surpriseMe()
            return
        }
        val smartIndex = index - 1
        val smartEntries = SmartCollectionType.entries
        if (smartIndex < smartEntries.size) {
            openSmartCollection(smartEntries[smartIndex])
        } else {
            val customIdx = smartIndex - smartEntries.size
            val custom = _uiState.value.collections.getOrNull(customIdx)
            if (custom != null) {
                openCustomCollection(custom.id)
            } else {
                openCreateCollectionDialog()
            }
        }
    }

    fun onContinueGameTapped(index: Int) {
        val game = _uiState.value.continuePlayingGames.getOrNull(index) ?: return
        _uiState.update {
            it.copy(
                landingSection = LibraryLandingSection.CONTINUE_PLAYING,
                topSectionRow = 0,
                focusedContinueIndex = index
            )
        }
        publishCurrentFocus()
        activateGame(game)
    }

    fun surpriseMe() {
        val state = _uiState.value
        if (state.actionMenuGame != null) {
            dismissGameActionMenu()
        }
        if (state.isInDetailView) {
            val currentGameId = state.gamesInConsole.getOrNull(state.focusedIndex)?.id
            val pick = LibraryQueryEngine.pickRandomPlayableGame(
                games = state.gamesInConsole,
                excludeGameId = currentGameId
            )
            if (pick == null) {
                haptics.boundaryThud()
                coordinator.postMessage("No playable games available in this view.")
                return
            }
            val targetIdx = state.gamesInConsole.indexOfFirst { it.id == pick.id }.coerceAtLeast(0)
            _uiState.update { current ->
                current.copy(
                    focusedIndex = targetIdx,
                    alphabetBar = buildDetailAlphabetBar(
                        games = current.gamesInConsole,
                        apps = current.collectionApps,
                        focusedIndex = targetIdx,
                        sort = current.sortOption,
                        isBarFocused = false,
                        pulseToken = current.alphabetBar.jumpPulseToken + 1
                    )
                )
            }
            haptics.confirm()
            publishCurrentFocus()
            coordinator.postMessage("Surprise pick: ${pick.displayTitle} — press A to play!")
            return
        }

        val pick = LibraryQueryEngine.pickRandomPlayableGame(games = allGames)
        if (pick == null) {
            haptics.boundaryThud()
            coordinator.postMessage("No playable games found yet. Scan a ROM folder or sync RomM first.")
            return
        }
        val console = state.consoles.firstOrNull { it.id == pick.consoleId }
        val nextFilter = if (
            state.filterOption != LibraryFilterOption.ALL &&
            LibraryQueryEngine.applySortAndFilter(listOf(pick), state.sortOption, state.filterOption).isEmpty()
        ) {
            LibraryFilterOption.ALL
        } else {
            state.filterOption
        }
        val (games, _) = if (console != null) {
            computeDetailItems(
                selectedConsole = console,
                selectedSmart = null,
                selectedCustom = null,
                games = allGames,
                sort = state.sortOption,
                filter = nextFilter
            )
        } else {
            listOf(pick) to emptyList()
        }
        val targetIdx = games.indexOfFirst { it.id == pick.id }.coerceAtLeast(0)
        _uiState.update { current ->
            current.copy(
                selectedConsole = console,
                selectedSmartCollection = null,
                selectedCustomCollection = null,
                filterOption = nextFilter,
                gamesInConsole = games,
                collectionApps = emptyList(),
                isBatchMode = false,
                selectedBatchGameIds = emptySet(),
                focusedIndex = targetIdx,
                alphabetBar = buildDetailAlphabetBar(
                    games = games,
                    apps = emptyList(),
                    focusedIndex = targetIdx,
                    sort = current.sortOption,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken + 1
                )
            )
        }
        haptics.confirm()
        publishCurrentFocus()
        val consoleLabel = console?.shortName ?: pick.consoleId.uppercase()
        coordinator.postMessage("Surprise pick: ${pick.displayTitle} ($consoleLabel) — press A to play!")
    }

    fun openConsole(consoleId: String) {
        val consoleIdx = _uiState.value.consoles.indexOfFirst { it.id == consoleId }
        val console = _uiState.value.consoles.getOrNull(consoleIdx) ?: return
        returnLandingSection = LibraryLandingSection.CONSOLE_DECKS
        val (games, _) = computeDetailItems(
            selectedConsole = console,
            selectedSmart = null,
            selectedCustom = null,
            games = allGames,
            sort = _uiState.value.sortOption,
            filter = _uiState.value.filterOption
        )
        _uiState.update {
            it.copy(
                selectedConsole = console,
                selectedSmartCollection = null,
                selectedCustomCollection = null,
                gamesInConsole = games,
                collectionApps = emptyList(),
                isBatchMode = false,
                selectedBatchGameIds = emptySet(),
                savedConsoleDeckIndex = consoleIdx,
                focusedIndex = 0,
                alphabetBar = buildDetailAlphabetBar(
                    games = games,
                    apps = emptyList(),
                    focusedIndex = 0,
                    sort = it.sortOption,
                    isBarFocused = false,
                    pulseToken = it.alphabetBar.jumpPulseToken
                )
            )
        }
        haptics.confirm()
        publishCurrentFocus()
    }

    fun openSmartCollection(type: SmartCollectionType) {
        returnLandingSection = LibraryLandingSection.COLLECTIONS
        val (games, _) = computeDetailItems(
            selectedConsole = null,
            selectedSmart = type,
            selectedCustom = null,
            games = allGames,
            sort = _uiState.value.sortOption,
            filter = LibraryFilterOption.ALL
        )
        _uiState.update {
            it.copy(
                selectedConsole = null,
                selectedSmartCollection = type,
                selectedCustomCollection = null,
                gamesInConsole = games,
                collectionApps = emptyList(),
                isBatchMode = false,
                selectedBatchGameIds = emptySet(),
                focusedIndex = 0,
                alphabetBar = buildDetailAlphabetBar(
                    games = games,
                    apps = emptyList(),
                    focusedIndex = 0,
                    sort = it.sortOption,
                    isBarFocused = false,
                    pulseToken = it.alphabetBar.jumpPulseToken
                )
            )
        }
        haptics.confirm()
        publishCurrentFocus()
    }

    fun openCustomCollection(collectionId: String) {
        val collection = _uiState.value.collections.firstOrNull { it.id == collectionId } ?: return
        returnLandingSection = LibraryLandingSection.COLLECTIONS
        val (games, apps) = computeDetailItems(
            selectedConsole = null,
            selectedSmart = null,
            selectedCustom = collection,
            games = allGames,
            sort = _uiState.value.sortOption,
            filter = _uiState.value.filterOption
        )
        _uiState.update {
            it.copy(
                selectedConsole = null,
                selectedSmartCollection = null,
                selectedCustomCollection = collection,
                gamesInConsole = games,
                collectionApps = apps,
                isBatchMode = false,
                selectedBatchGameIds = emptySet(),
                focusedIndex = 0,
                alphabetBar = buildDetailAlphabetBar(
                    games = games,
                    apps = apps,
                    focusedIndex = 0,
                    sort = it.sortOption,
                    isBarFocused = false,
                    pulseToken = it.alphabetBar.jumpPulseToken
                )
            )
        }
        haptics.confirm()
        publishCurrentFocus()
    }

    fun closeDetailView() {
        val current = _uiState.value
        val previousConsoleId = current.selectedConsole?.id
        val restoredConsoleIndex = when {
            previousConsoleId != null -> current.consoles.indexOfFirst { it.id == previousConsoleId }.coerceAtLeast(0)
            current.consoles.isNotEmpty() -> current.savedConsoleDeckIndex.coerceIn(0, current.consoles.lastIndex)
            else -> 0
        }
        val restoredSection = if (previousConsoleId != null) {
            LibraryLandingSection.CONSOLE_DECKS
        } else {
            returnLandingSection
        }
        _uiState.update {
            it.copy(
                selectedConsole = null,
                selectedSmartCollection = null,
                selectedCustomCollection = null,
                gamesInConsole = emptyList(),
                collectionApps = emptyList(),
                isBatchMode = false,
                selectedBatchGameIds = emptySet(),
                landingSection = restoredSection,
                topSectionRow = if (restoredSection == LibraryLandingSection.CONSOLE_DECKS) 1 else 0,
                savedConsoleDeckIndex = restoredConsoleIndex,
                focusedIndex = restoredConsoleIndex,
                alphabetBar = AlphabetBarState()
            )
        }
        publishCurrentFocus()
    }

    fun closeSelectedConsole() = closeDetailView()

    fun setSortOption(sort: LibrarySortOption) {
        _uiState.update { it.copy(sortOption = sort, alphabetBar = it.alphabetBar.copy(isFocused = false)) }
        haptics.tick()
        recomputeDetailAndPublish()
    }

    fun cycleSort() {
        val values = LibrarySortOption.entries
        val next = values[(_uiState.value.sortOption.ordinal + 1) % values.size]
        setSortOption(next)
        coordinator.postMessage("Sort: ${next.label}")
    }

    fun setFilterOption(filter: LibraryFilterOption) {
        _uiState.update { it.copy(filterOption = filter, focusedIndex = 0, alphabetBar = it.alphabetBar.copy(isFocused = false)) }
        haptics.tick()
        recomputeDetailAndPublish()
    }

    fun cycleFilter() {
        val values = LibraryFilterOption.entries
        val next = values[(_uiState.value.filterOption.ordinal + 1) % values.size]
        setFilterOption(next)
        coordinator.postMessage("Filter: ${next.label}")
    }

    fun toggleBatchMode() {
        val next = !_uiState.value.isBatchMode
        _uiState.update { it.copy(isBatchMode = next, selectedBatchGameIds = emptySet()) }
        haptics.tick()
        coordinator.postMessage(if (next) "Batch select mode ON" else "Batch select mode OFF")
    }

    fun exitBatchMode() {
        _uiState.update { it.copy(isBatchMode = false, selectedBatchGameIds = emptySet()) }
    }

    fun toggleBatchSelection(gameId: String) {
        _uiState.update { current ->
            val updated = current.selectedBatchGameIds.toMutableSet()
            if (!updated.add(gameId)) updated.remove(gameId)
            current.copy(selectedBatchGameIds = updated)
        }
        haptics.tick()
    }

    fun batchSetHidden(hidden: Boolean) {
        val ids = _uiState.value.selectedBatchGameIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { gameDao.setHidden(it, hidden) }
            coordinator.postMessage(if (hidden) "Hid ${ids.size} games." else "Unhid ${ids.size} games.")
            exitBatchMode()
        }
    }

    fun batchSetPlayStatus(status: GamePlayStatus) {
        val ids = _uiState.value.selectedBatchGameIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { gameDao.setPlayStatus(it, status.name) }
            val msg = if (status == GamePlayStatus.NONE) {
                "Cleared status tag on ${ids.size} games."
            } else {
                "Marked ${ids.size} games as ${status.label}."
            }
            coordinator.postMessage(msg)
            exitBatchMode()
        }
    }

    fun batchAddToCollection(collectionId: String) {
        val ids = _uiState.value.selectedBatchGameIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            collectionDao.upsertItems(
                ids.map { gameId ->
                    CollectionItemEntity(collectionId = collectionId, itemKey = "game:$gameId", addedAtEpochMs = now)
                }
            )
            coordinator.postMessage("Added ${ids.size} games to collection.")
            exitBatchMode()
        }
    }

    fun batchScrapeArtwork() {
        val ids = _uiState.value.selectedBatchGameIds
        val targets = allGames.filter { it.id in ids }
        if (targets.isEmpty()) return
        exitBatchMode()
        coordinator.postMessage("Scraping artwork & details for ${targets.size} games...")
        viewModelScope.launch {
            val summary = artworkScraper.scrapeMissingForGames(
                games = targets,
                onGameUpdated = { id, res ->
                    val latest = allGames.firstOrNull { it.id == id } ?: gameDao.getById(id)?.toModel() ?: return@scrapeMissingForGames
                    val merged = res.mergeOnto(latest)
                    gameDao.updateScrapedArtworkAndMetadata(
                        gameId = id,
                        boxArtUrl = merged.boxArtUrl,
                        heroArtUrl = merged.heroArtUrl,
                        clearLogoUrl = merged.clearLogoUrl,
                        screenshotUrl = merged.screenshotUrl,
                        description = merged.description,
                        releaseYear = merged.releaseYear,
                        developer = merged.developer,
                        publisher = merged.publisher,
                        genre = merged.genre,
                        players = merged.players,
                        rating = merged.rating
                    )
                }
            )
            coordinator.postMessage(
                "Artwork scraped (${summary.updated}/${summary.processed} updated" +
                    if (summary.skippedCustom > 0) ", ${summary.skippedCustom} custom kept)." else ")."
            )
        }
    }

    fun openGameActionMenu(game: GameItem) {
        val (emuOptions, cores) = buildMenuEmulatorOptions(game)
        _uiState.update {
            it.copy(
                actionMenuGame = game,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionDrawerFocusedIndex = 0,
                activeTextEditField = null,
                availableEmulatorOptionsForMenu = emuOptions,
                availableRetroArchCoresForMenu = cores,
                alphabetBar = it.alphabetBar.copy(isFocused = false)
            )
        }
        haptics.panelSlide(opening = true)
    }

    fun dismissGameActionMenu() {
        val hadMenu = _uiState.value.actionMenuGame != null
        _uiState.update {
            it.copy(
                actionMenuGame = null,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionDrawerFocusedIndex = 0,
                activeTextEditField = null
            )
        }
        if (hadMenu) haptics.panelSlide(opening = false)
    }

    fun selectGameDrawerTab(tab: ActionDrawerTab) {
        if (_uiState.value.actionDrawerTab == tab) return
        _uiState.update {
            it.copy(
                actionDrawerTab = tab,
                actionDrawerFocusedIndex = 0,
                activeTextEditField = null
            )
        }
        haptics.tick()
    }

    fun openGameTextEditSheet(field: GameTextEditField) {
        _uiState.update { it.copy(activeTextEditField = field) }
        haptics.confirm()
    }

    fun dismissGameTextEditSheet() {
        _uiState.update { it.copy(activeTextEditField = null) }
    }

    fun dismissDiscPicker() {
        val hadPicker = _uiState.value.discPickerGame != null
        _uiState.update {
            it.copy(
                discPickerGame = null,
                discPickerOptions = emptyList(),
                discPickerFocusedIndex = 0
            )
        }
        if (hadPicker) haptics.panelSlide(opening = false)
    }

    fun openCreateCollectionDialog() {
        _uiState.update {
            it.copy(
                showCreateCollectionDialog = true,
                createCollectionPresetIndex = 0,
                createCollectionPinToFront = false,
                createCollectionFocusedRow = 0,
                alphabetBar = it.alphabetBar.copy(isFocused = false)
            )
        }
        haptics.panelSlide(opening = true)
    }

    fun dismissCreateCollectionDialog() {
        val wasOpen = _uiState.value.showCreateCollectionDialog
        _uiState.update {
            it.copy(
                showCreateCollectionDialog = false,
                createCollectionFocusedRow = 0
            )
        }
        if (wasOpen) haptics.panelSlide(opening = false)
    }

    fun cycleCreateCollectionPreset(delta: Int) {
        val size = CREATE_COLLECTION_PRESETS.size
        if (size == 0) return
        _uiState.update { state ->
            val next = ((state.createCollectionPresetIndex + delta) % size + size) % size
            state.copy(createCollectionPresetIndex = next)
        }
        haptics.tick()
    }

    fun toggleCreateCollectionPinToFront() {
        _uiState.update { it.copy(createCollectionPinToFront = !it.createCollectionPinToFront) }
        haptics.confirm()
    }

    fun createCollection(name: String, pinToHome: Boolean) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { it.copy(showCreateCollectionDialog = false) }
        viewModelScope.launch {
            val id = "col_${UUID.randomUUID().toString().take(8)}"
            collectionDao.upsertCollection(
                CollectionEntity(
                    id = id,
                    name = trimmed,
                    isPinnedToHome = pinToHome,
                    createdAtEpochMs = System.currentTimeMillis()
                )
            )
            coordinator.postMessage("Created collection '$trimmed'.")
        }
    }

    fun deleteCustomCollection(collectionId: String) {
        viewModelScope.launch {
            collectionDao.deleteItemsForCollection(collectionId)
            collectionDao.deleteCollection(collectionId)
            if (_uiState.value.selectedCustomCollection?.id == collectionId) {
                closeDetailView()
            }
            coordinator.postMessage("Collection removed.")
        }
    }

    fun toggleCollectionPinned(collectionId: String) {
        val col = _uiState.value.collections.firstOrNull { it.id == collectionId } ?: return
        viewModelScope.launch {
            collectionDao.setPinnedToHome(collectionId, !col.isPinnedToHome)
            coordinator.postMessage(if (!col.isPinnedToHome) "Pinned '${col.name}'." else "Unpinned '${col.name}'.")
        }
    }

    fun toggleGameInCollection(collectionId: String, gameId: String) {
        val col = _uiState.value.collections.firstOrNull { it.id == collectionId } ?: return
        val key = "game:$gameId"
        viewModelScope.launch {
            if (key in col.itemKeys) {
                collectionDao.deleteItem(collectionId, key)
            } else {
                collectionDao.upsertItem(CollectionItemEntity(collectionId, key, System.currentTimeMillis()))
            }
        }
    }

    fun setGamePlayStatus(gameId: String, status: GamePlayStatus) {
        haptics.confirm()
        viewModelScope.launch {
            gameDao.setPlayStatus(gameId, status.name)
            val gameTitle = allGames.firstOrNull { it.id == gameId }?.displayTitle ?: "Game"
            val msg = if (status == GamePlayStatus.NONE) {
                "Cleared status tag for $gameTitle."
            } else {
                "Marked $gameTitle as ${status.label}."
            }
            coordinator.postMessage(msg)
        }
    }

    fun setGameCustomTitle(gameId: String, newTitle: String) {
        val clean = newTitle.trim().takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            gameDao.setCustomTitle(gameId, clean)
            coordinator.postMessage(if (clean != null) "Renamed to '$clean'." else "Restored default title.")
        }
    }

    fun setGameHidden(gameId: String, hidden: Boolean) {
        dismissGameActionMenu()
        viewModelScope.launch {
            gameDao.setHidden(gameId, hidden)
            coordinator.postMessage(if (hidden) "Game hidden (view via Hidden filter)." else "Game restored to library.")
        }
    }

    fun setGameEmulatorOverride(gameId: String, profileId: String?, retroArchCore: String?) {
        viewModelScope.launch {
            gameDao.setEmulatorOverride(gameId, profileId?.takeIf { it.isNotBlank() }, retroArchCore?.takeIf { it.isNotBlank() })
            coordinator.postMessage("Saved emulator override for game.")
        }
    }

    fun setGameRaIdOverride(gameId: String, raGameId: String?) {
        val clean = raGameId?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            gameDao.setRaGameIdOverride(gameId, clean)
            coordinator.postMessage(if (clean != null) "Saved RA Game ID #$clean." else "Cleared RA Game ID override.")
        }
    }

    fun setGameNotes(gameId: String, notes: String) {
        viewModelScope.launch {
            gameDao.setNotes(gameId, notes)
            coordinator.postMessage("Saved game notes.")
        }
    }

    fun requestPickGuideForGame(gameId: String) {
        _effects.tryEmit(LibraryUiEffect.LaunchGuideFilePicker(gameId))
    }

    fun attachLocalGuide(gameId: String, uriString: String?) {
        if (uriString.isNullOrBlank()) return
        viewModelScope.launch {
            gameDao.setGuideOverride(gameId, uriString, 0)
            coordinator.postMessage("Attached local guide/manual.")
        }
    }

    fun requestPickLocalArtwork(gameId: String, slot: LocalArtSlot) {
        _effects.tryEmit(LibraryUiEffect.LaunchLocalImagePicker(gameId, slot))
    }

    fun importLocalArtwork(gameId: String, slot: LocalArtSlot, inputStream: InputStream?) {
        if (inputStream == null) return
        viewModelScope.launch {
            val game = gameDao.getById(gameId) ?: return@launch
            val esdeSystem = com.kvn92.androidfrontend.core.system.EsdeNaming.systemFolderForConsoleId(game.consoleId)
            val romStem = com.kvn92.androidfrontend.core.system.EsdeNaming.extractRomStem(game.romUri, game.title)
            val cacheKey = com.kvn92.androidfrontend.core.system.EsdeNaming.customMediaCacheKey(
                mediaType = slot.esdeMediaType,
                esdeSystem = esdeSystem,
                romStem = romStem
            )
            runCatching {
                inputStream.use { stream ->
                    artworkDiskCache.importFromStream(cacheKey, stream)
                }
            }.onSuccess { localUri ->
                when (slot) {
                    LocalArtSlot.BOX_ART -> gameDao.updateExtendedArtwork(
                        gameId = gameId,
                        boxArtUrl = localUri,
                        heroArtUrl = game.heroArtUrl,
                        clearLogoUrl = game.clearLogoUrl,
                        screenshotUrl = game.screenshotUrl
                    )
                    LocalArtSlot.HERO_ART -> gameDao.updateExtendedArtwork(
                        gameId = gameId,
                        boxArtUrl = game.boxArtUrl,
                        heroArtUrl = localUri,
                        clearLogoUrl = game.clearLogoUrl,
                        screenshotUrl = game.screenshotUrl
                    )
                    LocalArtSlot.CLEAR_LOGO -> gameDao.updateExtendedArtwork(
                        gameId = gameId,
                        boxArtUrl = game.boxArtUrl,
                        heroArtUrl = game.heroArtUrl,
                        clearLogoUrl = localUri,
                        screenshotUrl = game.screenshotUrl
                    )
                }
                coordinator.postMessage("Saved custom ${slot.label}.")
            }.onFailure { err ->
                coordinator.postMessage(err.message ?: "Could not import image.")
            }
        }
    }

    fun requestPickVideoSnap(gameId: String) {
        _effects.tryEmit(LibraryUiEffect.LaunchVideoSnapPicker(gameId))
    }

    fun attachVideoSnap(gameId: String, uriString: String?) {
        if (uriString.isNullOrBlank()) return
        viewModelScope.launch {
            gameDao.setVideoOverride(gameId, uriString)
            coordinator.postMessage("Attached preview video snap.")
        }
    }

    fun resetCustomMedia(gameId: String) {
        viewModelScope.launch {
            val game = gameDao.getById(gameId) ?: return@launch
            val esdeSystem = com.kvn92.androidfrontend.core.system.EsdeNaming.systemFolderForConsoleId(game.consoleId)
            val romStem = com.kvn92.androidfrontend.core.system.EsdeNaming.extractRomStem(game.romUri, game.title)
            LocalArtSlot.entries.forEach { slot ->
                artworkDiskCache.deleteKey(
                    com.kvn92.androidfrontend.core.system.EsdeNaming.customMediaCacheKey(
                        mediaType = slot.esdeMediaType,
                        esdeSystem = esdeSystem,
                        romStem = romStem
                    )
                )
                artworkDiskCache.deleteKey("${slot.keyPrefix}:$gameId")
            }
            val clearedBox = if (ArtworkDiskCache.isCustomArtworkUri(game.boxArtUrl)) null else game.boxArtUrl
            val clearedHero = if (ArtworkDiskCache.isCustomArtworkUri(game.heroArtUrl)) null else game.heroArtUrl
            val clearedLogo = if (ArtworkDiskCache.isCustomArtworkUri(game.clearLogoUrl)) null else game.clearLogoUrl
            gameDao.updateExtendedArtwork(
                gameId = gameId,
                boxArtUrl = clearedBox,
                heroArtUrl = clearedHero,
                clearLogoUrl = clearedLogo,
                screenshotUrl = game.screenshotUrl
            )
            gameDao.setVideoOverride(gameId, null)
            coordinator.postMessage("Reset custom artwork and video snap.")
        }
    }

    fun onGameTapped(index: Int) {
        val state = _uiState.value
        val game = state.gamesInConsole.getOrNull(index) ?: return
        _uiState.update { current ->
            current.copy(
                focusedIndex = index,
                alphabetBar = buildDetailAlphabetBar(
                    games = current.gamesInConsole,
                    apps = current.collectionApps,
                    focusedIndex = index,
                    sort = current.sortOption,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        publishCurrentFocus()
        if (state.isBatchMode) {
            toggleBatchSelection(game.id)
        } else {
            activateGame(game)
        }
    }

    fun onCollectionAppTapped(index: Int) {
        val state = _uiState.value
        val app = state.collectionApps.getOrNull(index) ?: return
        val targetIdx = state.gamesInConsole.size + index
        _uiState.update { current ->
            current.copy(
                focusedIndex = targetIdx,
                alphabetBar = buildDetailAlphabetBar(
                    games = current.gamesInConsole,
                    apps = current.collectionApps,
                    focusedIndex = targetIdx,
                    sort = current.sortOption,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        publishCurrentFocus()
        launchAndroidApp(app.shortcut.packageName, app.shortcut.activityName)
    }

    fun onConsoleTapped(index: Int) {
        val console = _uiState.value.consoles.getOrNull(index) ?: return
        _uiState.update {
            it.copy(
                landingSection = LibraryLandingSection.CONSOLE_DECKS,
                topSectionRow = 1,
                focusedIndex = index,
                savedConsoleDeckIndex = index
            )
        }
        openConsole(console.id)
    }

    fun onSmartCollectionTapped(type: SmartCollectionType) {
        _uiState.update {
            it.copy(
                landingSection = LibraryLandingSection.COLLECTIONS,
                topSectionRow = 0,
                focusedCollectionIndex = 1 + type.ordinal
            )
        }
        openSmartCollection(type)
    }

    fun onCustomCollectionTapped(index: Int) {
        val col = _uiState.value.collections.getOrNull(index) ?: return
        _uiState.update {
            it.copy(
                landingSection = LibraryLandingSection.COLLECTIONS,
                topSectionRow = 0,
                focusedCollectionIndex = 1 + SmartCollectionType.entries.size + index
            )
        }
        openCustomCollection(col.id)
    }

    fun launchGameFromMenu(game: GameItem) {
        dismissGameActionMenu()
        activateOrPickDisc(game)
    }

    fun launchSpecificDisc(game: GameItem, disc: DiscEntry) {
        dismissDiscPicker()
        launchGame(game, overrideRomUri = disc.uri)
    }

    fun openDiscPicker(game: GameItem) {
        val discs = MultiDiscGrouper.decodeDiscs(game.discUrisJson)
        if (discs.size >= 2) {
            _uiState.update {
                it.copy(
                    actionMenuGame = null,
                    actionDrawerTab = ActionDrawerTab.QUICK,
                    actionDrawerFocusedIndex = 0,
                    activeTextEditField = null,
                    discPickerGame = game,
                    discPickerOptions = discs,
                    discPickerFocusedIndex = 0,
                    alphabetBar = it.alphabetBar.copy(isFocused = false)
                )
            }
            haptics.panelSlide(opening = true)
        } else {
            launchGameFromMenu(game)
        }
    }

    fun toggleFavorite(game: GameItem) {
        haptics.confirm()
        val nextFav = !game.isFavorite
        viewModelScope.launch { gameDao.setFavorite(game.id, nextFav) }
        coordinator.postMessage(if (nextFav) "Added ${game.displayTitle} to favorites." else "Removed ${game.displayTitle} from favorites.")
    }

    fun scrapeArtworkForSingleGame(game: GameItem) {
        haptics.confirm()
        coordinator.postMessage("Looking up artwork & details for ${game.displayTitle}...")
        viewModelScope.launch {
            val res = artworkScraper.syncExtendedArtworkForGame(game, forceRefresh = false)
            val merged = res.mergeOnto(game)
            val changed = merged != game
            if (changed) {
                gameDao.updateScrapedArtworkAndMetadata(
                    gameId = game.id,
                    boxArtUrl = merged.boxArtUrl,
                    heroArtUrl = merged.heroArtUrl,
                    clearLogoUrl = merged.clearLogoUrl,
                    screenshotUrl = merged.screenshotUrl,
                    description = merged.description,
                    releaseYear = merged.releaseYear,
                    developer = merged.developer,
                    publisher = merged.publisher,
                    genre = merged.genre,
                    players = merged.players,
                    rating = merged.rating
                )
                val hasAny = merged.boxArtUrl != null || merged.heroArtUrl != null ||
                    merged.clearLogoUrl != null || merged.screenshotUrl != null ||
                    merged.developer != null || merged.genre != null || merged.rating != null
                coordinator.postMessage(
                    if (hasAny) "Saved artwork & details for ${game.displayTitle}."
                    else "No artwork found for ${game.displayTitle}."
                )
            } else if (res.boxArtUrl != null || res.heroArtUrl != null || res.screenshotUrl != null) {
                coordinator.postMessage("Artwork and details are already saved for ${game.displayTitle}.")
            } else {
                coordinator.postMessage("No artwork found for ${game.displayTitle}.")
            }
        }
    }

    private fun activateGame(game: GameItem) {
        haptics.confirm()
        activateOrPickDisc(game)
    }

    private fun activateOrPickDisc(game: GameItem) {
        if (playSessionTracker.suspendedSession.value?.gameId == game.id) {
            resumeSuspendedGame()
            return
        }
        val discs = MultiDiscGrouper.decodeDiscs(game.discUrisJson)
        if (discs.size >= 2) {
            _uiState.update {
                it.copy(
                    discPickerGame = game,
                    discPickerOptions = discs,
                    discPickerFocusedIndex = 0
                )
            }
            haptics.panelSlide(opening = true)
        } else {
            launchGame(game)
        }
    }

    fun resumeSuspendedGame() {
        val suspended = playSessionTracker.suspendedSession.value ?: _uiState.value.suspendedSession ?: return
        val game = allGames.firstOrNull { it.id == suspended.gameId } ?: return
        if (_uiState.value.actionMenuGame != null) {
            dismissGameActionMenu()
        }
        if (ignitionJob?.isActive == true) return
        _uiState.update { it.copy(launchError = null, nonRaLaunchWarning = null) }
        haptics.confirm()
        ignitionJob = viewModelScope.launch {
            when (
                val result = emulatorLauncher.launchGame(
                    game = game,
                    overrideRomUri = suspended.romUri,
                    suspendedSession = suspended,
                    trackedOpenPackages = playSessionTracker.trackedOpenEmulatorPackages.value
                )
            ) {
                is EmulatorLaunchResult.Launched -> {
                    playSessionTracker.onGameLaunched(
                        game = game,
                        emulatorLabel = result.emulatorName,
                        emulatorPackageName = result.packageName,
                        romUri = result.romUri ?: suspended.romUri,
                        retroArchCore = result.retroArchCore ?: suspended.retroArchCore,
                        isResume = true
                    )
                    coordinator.postMessage("Resuming ${game.displayTitle}...")
                }
                is EmulatorLaunchResult.OpenedAppFallback -> {
                    playSessionTracker.onGameLaunched(
                        game = game,
                        emulatorLabel = result.emulatorName,
                        emulatorPackageName = result.packageName,
                        romUri = suspended.romUri,
                        retroArchCore = suspended.retroArchCore,
                        isResume = true
                    )
                    coordinator.postMessage(result.tipMessage)
                }
                is EmulatorLaunchResult.NotInstalled -> {
                    haptics.boundaryThud()
                    _uiState.update {
                        it.copy(
                            launchError = GameLaunchErrorState(
                                game = game,
                                overrideRomUri = suspended.romUri,
                                emulatorName = result.suggestedEmulators.firstOrNull(),
                                packageName = null,
                                headline = "Emulator Not Installed",
                                reason = "Install ${result.suggestedEmulators.joinToString(" / ")} to play ${result.consoleName} games, or choose another installed emulator.",
                                technicalDetail = "Console: ${result.consoleName}\nSuggested: ${result.suggestedEmulators.joinToString(", ")}",
                                canOpenAppDirectly = false,
                                focusedActionIndex = 0
                            )
                        )
                    }
                }
                is EmulatorLaunchResult.Failed -> {
                    haptics.boundaryThud()
                    _uiState.update {
                        it.copy(
                            launchError = GameLaunchErrorState(
                                game = game,
                                overrideRomUri = suspended.romUri,
                                emulatorName = result.emulatorName,
                                packageName = result.packageName,
                                headline = "Could Not Launch Game",
                                reason = result.message,
                                technicalDetail = result.technicalDetail,
                                canOpenAppDirectly = result.canOpenAppDirectly,
                                focusedActionIndex = 0
                            )
                        )
                    }
                }
            }
        }
    }

    fun closeSuspendedGame() {
        val suspended = playSessionTracker.suspendedSession.value ?: _uiState.value.suspendedSession ?: return
        if (_uiState.value.actionMenuGame != null) {
            dismissGameActionMenu()
        }
        val packagesToClose = playSessionTracker.dismissSuspendedSession() + suspended.emulatorPackageName
        emulatorLauncher.closeEmulatorPackages(packagesToClose)
        haptics.back()
        _uiState.update { current ->
            val nextLanding = if (current.landingSection == LibraryLandingSection.SUSPENDED_GAME) {
                if (current.continuePlayingGames.isNotEmpty()) {
                    LibraryLandingSection.CONTINUE_PLAYING
                } else {
                    LibraryLandingSection.CONSOLE_DECKS
                }
            } else {
                current.landingSection
            }
            current.copy(
                suspendedSession = null,
                landingSection = nextLanding,
                topSectionRow = if (nextLanding == LibraryLandingSection.CONSOLE_DECKS) 1 else 0
            )
        }
        publishCurrentFocus()
        coordinator.postMessage("Closed ${suspended.gameTitle}.")
    }

    fun launchGameById(gameId: String) {
        val game = allGames.firstOrNull { it.id == gameId } ?: return
        activateOrPickDisc(game)
    }

    fun openSupportedGameFilesUrl(url: String) {
        haptics.confirm()
        val opened = systemBridge.openExternalUrl(primaryUrl = url, fallbackUrl = url)
        if (!opened) {
            coordinator.postMessage("Could not open RetroAchievements Supported Game Files page.")
        }
    }

    fun toggleNonRaWarningSkipForGame() {
        val warning = _uiState.value.nonRaLaunchWarning ?: return
        haptics.tick()
        _uiState.update {
            it.copy(nonRaLaunchWarning = warning.copy(skipWarningForThisGame = !warning.skipWarningForThisGame))
        }
    }

    fun dismissNonRaLaunchWarning() {
        if (_uiState.value.nonRaLaunchWarning != null) {
            haptics.back()
            _uiState.update { it.copy(nonRaLaunchWarning = null) }
        }
    }

    fun confirmPlayAnywayNonRa() {
        val warning = _uiState.value.nonRaLaunchWarning ?: return
        _uiState.update { it.copy(nonRaLaunchWarning = null) }
        if (warning.skipWarningForThisGame) {
            viewModelScope.launch {
                preferencesDataSource.addSkippedNonRaWarningGameId(warning.game.id)
            }
        }
        launchGame(warning.game, warning.overrideRomUri, bypassRaWarning = true)
    }

    fun confirmSwitchToRecommendedRaAndPlay() {
        val warning = _uiState.value.nonRaLaunchWarning ?: return
        val recommended = warning.recommendedRaProfile
        if (recommended == null) {
            confirmPlayAnywayNonRa()
            return
        }
        haptics.confirm()
        _uiState.update { it.copy(nonRaLaunchWarning = null) }
        viewModelScope.launch {
            if (!warning.game.overrideEmulatorProfileId.isNullOrBlank()) {
                gameDao.setEmulatorOverride(warning.game.id, recommended.id, null)
            } else {
                emulatorProfileDao.setDefaultForConsole(warning.game.consoleId.lowercase(), recommended.id)
            }
            val updatedGame = warning.game.copy(
                overrideEmulatorProfileId = if (!warning.game.overrideEmulatorProfileId.isNullOrBlank()) {
                    recommended.id
                } else {
                    null
                },
                overrideRetroArchCore = null
            )
            coordinator.postMessage("Switched to ${recommended.displayName} for RetroAchievements.")
            launchGame(updatedGame, warning.overrideRomUri, bypassRaWarning = true)
        }
    }

    fun openGetRecommendedRaEmulator() {
        val warning = _uiState.value.nonRaLaunchWarning ?: return
        val rec = warning.recommendedRaProfile
        val isObtainiumInstalled = emulatorLauncher.isPackageInstalled(ObtainiumPackParser.OBTAINIUM_PACKAGE_PRIMARY) ||
            emulatorLauncher.isPackageInstalled(ObtainiumPackParser.OBTAINIUM_PACKAGE_FDROID)
        val targetUri = ObtainiumPackParser.buildGetTargetUri(
            downloadUrl = warning.downloadUrl,
            packageId = rec?.packageName,
            displayName = rec?.displayName ?: "Recommended Emulator",
            obtainiumAppJson = warning.obtainiumAppJson,
            isObtainiumInstalled = isObtainiumInstalled
        ) ?: warning.downloadUrl ?: ObtainiumPackParser.REPO_WEB_URL
        haptics.confirm()
        val opened = systemBridge.openExternalUrl(
            primaryUrl = targetUri,
            fallbackUrl = warning.downloadUrl ?: ObtainiumPackParser.REPO_WEB_URL
        )
        if (!opened) {
            coordinator.postMessage("Could not open emulator download page.")
        }
    }

    private fun handleNonRaWarningCommand(command: ControllerCommand, warning: NonRaLaunchWarningState) {
        val actions = warning.availableActions
        if (actions.isEmpty()) {
            dismissNonRaLaunchWarning()
            return
        }
        val current = warning.focusedActionIndex.coerceIn(0, actions.lastIndex)
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.MOVE_LEFT -> {
                val next = (current - 1).coerceAtLeast(0)
                if (next == current) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(nonRaLaunchWarning = warning.copy(focusedActionIndex = next)) }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.MOVE_RIGHT -> {
                val next = (current + 1).coerceAtMost(actions.lastIndex)
                if (next == current) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(nonRaLaunchWarning = warning.copy(focusedActionIndex = next)) }
            }
            ControllerCommand.CONFIRM -> {
                when (actions[current]) {
                    NonRaWarningAction.SWITCH_AND_PLAY -> confirmSwitchToRecommendedRaAndPlay()
                    NonRaWarningAction.GET_RECOMMENDED -> openGetRecommendedRaEmulator()
                    NonRaWarningAction.PLAY_ANYWAY -> confirmPlayAnywayNonRa()
                    NonRaWarningAction.CANCEL -> dismissNonRaLaunchWarning()
                }
            }
            else -> Unit
        }
    }

    private fun launchGame(
        game: GameItem,
        overrideRomUri: String? = null,
        bypassRaWarning: Boolean = false
    ) {
        if (game.isStorageOffline) {
            haptics.boundaryThud()
            coordinator.postMessage("${game.displayTitle} is stored on your SD card. Insert the SD card to play.")
            return
        }
        val targetUri = overrideRomUri ?: game.romUri
        if (targetUri?.startsWith("romm://") == true) {
            viewModelScope.launch {
                romDownloadQueueManager.enqueueGame(game)
                    .onSuccess {
                        coordinator.postMessage(
                            "Added ${game.displayTitle} to Downloads — track or pause it on the Downloads page."
                        )
                    }
                    .onFailure { err ->
                        coordinator.postMessage(
                            err.message ?: "Grant storage access in Settings to use /ConsoleFrontEnd/ROMs, or select a custom ROM folder."
                        )
                    }
            }
            return
        }
        if (ignitionJob?.isActive == true) return
        _uiState.update { it.copy(launchError = null, nonRaLaunchWarning = null) }

        val activeSuspended = playSessionTracker.suspendedSession.value
        if (activeSuspended != null &&
            activeSuspended.gameId == game.id &&
            (overrideRomUri == null || overrideRomUri == activeSuspended.romUri)
        ) {
            viewModelScope.launch {
                val (effectiveProfile, _) = emulatorLauncher.resolveEffectiveProfileForGame(game)
                val targetCore = effectiveProfile?.let {
                    val m = com.kvn92.androidfrontend.core.system.EmulatorLaunchMeta.fromJson(it.extraArgsJson)
                    if (m.strategy == com.kvn92.androidfrontend.core.system.EmulatorLaunchMeta.STRATEGY_RETROARCH) {
                        game.overrideRetroArchCore?.takeIf { c -> c.isNotBlank() }
                            ?: m.retroArchCore?.takeIf { c -> c.isNotBlank() }
                    } else {
                        null
                    }
                }
                if (effectiveProfile != null &&
                    EmulatorSessionSwitchPolicy.shouldResumeSuspendedSession(
                        suspended = activeSuspended,
                        gameId = game.id,
                        targetRomUri = activeSuspended.romUri,
                        targetPackageName = effectiveProfile.packageName,
                        targetRetroArchCore = targetCore
                    )
                ) {
                    resumeSuspendedGame()
                } else {
                    proceedLaunchGameNow(game, overrideRomUri)
                }
            }
            return
        }

        if (!bypassRaWarning && latestOptimizationMode == EmulatorOptimizationMode.RETRO_ACHIEVEMENTS) {
            viewModelScope.launch {
                val (effectiveProfile, _) = emulatorLauncher.resolveEffectiveProfileForGame(game)
                val meta = effectiveProfile?.let {
                    EmulatorPresetCatalog.metadataForProfile(it, latestObtainiumByPackage)
                }
                val verificationStatus = latestVerificationResults[game.id]?.status
                val shouldWarn = effectiveProfile != null && NonRaLaunchGuardrail.shouldWarnBeforeLaunch(
                    optimizationMode = latestOptimizationMode,
                    consoleId = game.consoleId,
                    gameId = game.id,
                    effectiveProfileSupportsRa = meta?.supportsRetroAchievements == true,
                    verificationStatus = verificationStatus,
                    skippedGameIds = latestSkippedNonRaWarningGameIds
                )
                if (shouldWarn && effectiveProfile != null) {
                    val consoleProfiles = emulatorProfileDao
                        .getByConsole(game.consoleId.lowercase())
                        .map { it.toModel() }
                    val installedSet = emulatorLauncher.getInstalledPackages(
                        buildSet {
                            addAll(EmulatorPresetCatalog.RETROARCH_PACKAGES)
                            consoleProfiles.forEach { add(it.packageName) }
                        }
                    )
                    val recommended = EmulatorPresetCatalog.recommendedRaProfileForConsole(
                        consoleId = game.consoleId,
                        profiles = consoleProfiles,
                        installedPackages = installedSet,
                        obtainiumEntriesByPackage = latestObtainiumByPackage
                    )
                    val isRecInstalled = recommended != null &&
                        EmulatorPresetCatalog.isProfileInstalled(recommended, installedSet)
                    val recMeta = recommended?.let {
                        EmulatorPresetCatalog.metadataForProfile(it, latestObtainiumByPackage)
                    }
                    haptics.boundaryThud()
                    _uiState.update {
                        it.copy(
                            nonRaLaunchWarning = NonRaLaunchWarningState(
                                game = game,
                                overrideRomUri = overrideRomUri,
                                currentEmulatorName = effectiveProfile.displayName,
                                recommendedRaProfile = recommended,
                                isRecommendedInstalled = isRecInstalled,
                                raNote = meta?.raNote ?: recMeta?.raNote,
                                downloadUrl = recMeta?.downloadUrl
                                    ?: if (recommended != null && EmulatorPresetCatalog.isRetroArchProfile(recommended)) {
                                        ObtainiumPackParser.RETROARCH_DOWNLOAD_URL
                                    } else {
                                        null
                                    },
                                obtainiumAppJson = recMeta?.obtainiumAppJson,
                                skipWarningForThisGame = false,
                                focusedActionIndex = 0
                            )
                        )
                    }
                } else {
                    proceedLaunchGameNow(game, overrideRomUri)
                }
            }
            return
        }

        proceedLaunchGameNow(game, overrideRomUri)
    }

    private fun proceedLaunchGameNow(game: GameItem, overrideRomUri: String? = null) {
        val consoleLabel = _uiState.value.consoles
            .firstOrNull { it.id == game.consoleId }
            ?.shortName
            ?: game.consoleId.uppercase()

        haptics.launchIgnition()
        coordinator.beginLaunchIgnition(
            LaunchIgnitionState(
                title = game.displayTitle,
                subtitle = consoleLabel,
                consoleId = game.consoleId,
                artUrl = game.boxArtUrl ?: game.heroArtUrl,
                clearLogoUrl = game.clearLogoUrl,
                startedAtMs = android.os.SystemClock.uptimeMillis()
            )
        )

        ignitionJob = viewModelScope.launch {
            try {
                // Close any previously suspended/background emulators immediately so Android has
                // the full ignition animation window to finish reaping dying native processes.
                val priorPackages = playSessionTracker.dismissSuspendedSession()
                if (priorPackages.isNotEmpty()) {
                    emulatorLauncher.closeEmulatorPackages(priorPackages)
                }
                delay(if (latestReduceMotion) 120L else 340L)
                when (
                    val result = emulatorLauncher.launchGame(
                        game = game,
                        overrideRomUri = overrideRomUri,
                        suspendedSession = null,
                        trackedOpenPackages = priorPackages
                    )
                ) {
                    is EmulatorLaunchResult.Launched -> {
                        playSessionTracker.onGameLaunched(
                            game = game,
                            emulatorLabel = result.emulatorName,
                            emulatorPackageName = result.packageName,
                            romUri = result.romUri ?: overrideRomUri ?: game.romUri,
                            retroArchCore = result.retroArchCore,
                            isResume = result.wasResumed
                        )
                        coordinator.postMessage("Launching ${game.displayTitle} in ${result.emulatorName}...")
                    }
                    is EmulatorLaunchResult.OpenedAppFallback -> {
                        playSessionTracker.onGameLaunched(game, result.emulatorName)
                        coordinator.postMessage(result.tipMessage)
                    }
                    is EmulatorLaunchResult.NotInstalled -> {
                        haptics.boundaryThud()
                        _uiState.update {
                            it.copy(
                                launchError = GameLaunchErrorState(
                                    game = game,
                                    overrideRomUri = overrideRomUri,
                                    emulatorName = result.suggestedEmulators.firstOrNull(),
                                    packageName = null,
                                    headline = "Emulator Not Installed",
                                    reason = "Install ${result.suggestedEmulators.joinToString(" / ")} to play ${result.consoleName} games, or choose another installed emulator.",
                                    technicalDetail = "Console: ${result.consoleName}\nSuggested: ${result.suggestedEmulators.joinToString(", ")}",
                                    canOpenAppDirectly = false,
                                    focusedActionIndex = 0
                                )
                            )
                        }
                    }
                    is EmulatorLaunchResult.Failed -> {
                        haptics.boundaryThud()
                        _uiState.update {
                            it.copy(
                                launchError = GameLaunchErrorState(
                                    game = game,
                                    overrideRomUri = overrideRomUri,
                                    emulatorName = result.emulatorName,
                                    packageName = result.packageName,
                                    headline = "Could Not Launch Game",
                                    reason = result.message,
                                    technicalDetail = result.technicalDetail,
                                    canOpenAppDirectly = result.canOpenAppDirectly,
                                    focusedActionIndex = 0
                                )
                            )
                        }
                    }
                }
            } finally {
                coordinator.clearLaunchIgnition()
            }
        }
    }

    private fun handleLaunchErrorCommand(command: ControllerCommand, error: GameLaunchErrorState) {
        val actions = error.availableActions
        if (actions.isEmpty()) {
            dismissLaunchError()
            return
        }
        val current = error.focusedActionIndex.coerceIn(0, actions.lastIndex)
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.MOVE_LEFT -> {
                val next = (current - 1).coerceAtLeast(0)
                if (next == current) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(launchError = error.copy(focusedActionIndex = next)) }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.MOVE_RIGHT -> {
                val next = (current + 1).coerceAtMost(actions.lastIndex)
                if (next == current) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(launchError = error.copy(focusedActionIndex = next)) }
            }
            ControllerCommand.CONFIRM -> {
                when (actions[current]) {
                    LaunchErrorAction.RETRY -> retryFailedLaunch()
                    LaunchErrorAction.OPEN_APP_DIRECTLY -> openFailedEmulatorAppDirectly()
                    LaunchErrorAction.CHANGE_EMULATOR -> changeEmulatorForFailedLaunch()
                    LaunchErrorAction.DISMISS -> dismissLaunchError()
                }
            }
            else -> Unit
        }
    }

    fun dismissLaunchError() {
        if (_uiState.value.launchError != null) {
            haptics.tick()
            _uiState.update { it.copy(launchError = null) }
        }
    }

    fun retryFailedLaunch() {
        val error = _uiState.value.launchError ?: return
        _uiState.update { it.copy(launchError = null) }
        launchGame(error.game, error.overrideRomUri)
    }

    fun openFailedEmulatorAppDirectly() {
        val error = _uiState.value.launchError ?: return
        val pkg = error.packageName ?: return
        val label = error.emulatorName ?: pkg
        haptics.confirm()
        val opened = emulatorLauncher.openEmulatorAppDirectly(pkg)
        if (opened) {
            _uiState.update { it.copy(launchError = null) }
            viewModelScope.launch {
                playSessionTracker.onGameLaunched(error.game, label)
            }
            coordinator.postMessage("Opened $label — select ${error.game.displayTitle} inside the emulator.")
        } else {
            haptics.boundaryThud()
            coordinator.postMessage("Could not open $label directly.")
        }
    }

    fun changeEmulatorForFailedLaunch() {
        val error = _uiState.value.launchError ?: return
        haptics.confirm()
        _uiState.update { it.copy(launchError = null) }
        openGameActionMenu(error.game)
    }

    private fun launchAndroidApp(packageName: String, activityName: String? = null) {
        val app = allInstalledApps.firstOrNull { it.shortcut.packageName == packageName }
        val effectiveScreen = (app?.shortcut?.preferredScreen ?: PreferredAppScreen.DEFAULT)
            .resolveEffective(latestDefaultAppLaunchScreen)
        val targetDisplayId = dualScreenEngine.resolveAppLaunchDisplayId(effectiveScreen)
        val ok = systemBridge.launchApp(
            packageName = packageName,
            activityName = activityName ?: app?.shortcut?.activityName,
            targetDisplayId = targetDisplayId
        )
        if (ok) {
            if (targetDisplayId != null && targetDisplayId == dualScreenEngine.state.value.secondaryDisplayId) {
                dualScreenEngine.markExternalAppOnSecondaryDisplay(packageName)
            }
            viewModelScope.launch {
                playSessionTracker.onAppLaunched(
                    packageName = packageName,
                    label = app?.shortcut?.label ?: packageName,
                    launchedOnBottomScreen = effectiveScreen == AppLaunchScreen.BOTTOM_SECONDARY
                )
            }
        } else {
            val friendlyName = app?.shortcut?.label?.ifBlank { null } ?: "this app"
            coordinator.postMessage("Could not launch $friendlyName.")
        }
    }

    private fun computeDetailItems(
        selectedConsole: ConsoleInfo?,
        selectedSmart: SmartCollectionType?,
        selectedCustom: GameCollection?,
        games: List<GameItem>,
        sort: LibrarySortOption,
        filter: LibraryFilterOption
    ): Pair<List<GameItem>, List<InstalledAppInfo>> {
        val verifiedIds = latestVerificationResults.entries
            .asSequence()
            .filter { (_, res) -> res.status == RaHashVerificationStatus.VERIFIED }
            .map { it.key }
            .toSet()
        return when {
            selectedConsole != null -> {
                val base = games.filter { it.consoleId == selectedConsole.id }
                LibraryQueryEngine.applySortAndFilter(
                    games = base,
                    sort = sort,
                    filter = filter,
                    raTrackedGameIds = latestRaTrackedGameIds,
                    masteredGameIds = latestMasteredGameIds,
                    verifiedGameIds = verifiedIds
                ) to emptyList()
            }
            selectedSmart != null -> {
                val smart = LibraryQueryEngine.resolveSmartCollection(selectedSmart, games)
                LibraryQueryEngine.applySortAndFilter(
                    games = smart,
                    sort = sort,
                    filter = LibraryFilterOption.ALL,
                    raTrackedGameIds = latestRaTrackedGameIds,
                    masteredGameIds = latestMasteredGameIds,
                    verifiedGameIds = verifiedIds
                ) to emptyList()
            }
            selectedCustom != null -> {
                val keys = selectedCustom.itemKeys.toSet()
                val matchedGames = games.filter { "game:${it.id}" in keys }
                val matchedApps = allInstalledApps.filter { "app:${it.shortcut.packageName}" in keys }
                LibraryQueryEngine.applySortAndFilter(
                    games = matchedGames,
                    sort = sort,
                    filter = filter,
                    raTrackedGameIds = latestRaTrackedGameIds,
                    masteredGameIds = latestMasteredGameIds,
                    verifiedGameIds = verifiedIds
                ) to matchedApps
            }
            else -> emptyList<GameItem>() to emptyList()
        }
    }

    fun selectAlphabetBucket(bucket: Char) {
        val state = _uiState.value
        val target = state.alphabetBar.firstIndexByBucket[bucket] ?: return
        val nextPulse = state.alphabetBar.jumpPulseToken + 1
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                alphabetBar = buildDetailAlphabetBar(
                    games = current.gamesInConsole,
                    apps = current.collectionApps,
                    focusedIndex = target,
                    sort = current.sortOption,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = nextPulse
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun handleDetailTrigger(state: LibraryUiState, forward: Boolean) {
        val totalCount = state.gamesInConsole.size + state.collectionApps.size
        if (totalCount == 0) {
            haptics.boundaryThud()
            return
        }
        if (state.alphabetBar.showLetters) {
            stepAlphabetLetter(forward = forward, pulseBubble = true)
        } else if (totalCount > GamesGridLayoutMath.ITEMS_PER_PAGE) {
            val delta = if (forward) GamesGridLayoutMath.ITEMS_PER_PAGE else -GamesGridLayoutMath.ITEMS_PER_PAGE
            val target = (state.focusedIndex + delta).coerceIn(0, totalCount - 1)
            jumpTo(target, totalCount)
        } else {
            val target = if (forward) totalCount - 1 else 0
            jumpTo(target, totalCount)
        }
    }

    private fun setAlphabetBarFocused(focused: Boolean) {
        _uiState.update { current ->
            current.copy(
                alphabetBar = current.alphabetBar.copy(
                    isFocused = focused && current.alphabetBar.showLetters
                )
            )
        }
    }

    private fun stepAlphabetLetter(forward: Boolean, pulseBubble: Boolean) {
        val state = _uiState.value
        val next = AlphabetIndex.nextAvailableBucketIndex(
            firstIndexByBucket = state.alphabetBar.firstIndexByBucket,
            currentBucket = state.alphabetBar.activeBucket,
            forward = forward
        )
        if (next == null) {
            haptics.boundaryThud()
            return
        }
        val nextPulse = if (pulseBubble) state.alphabetBar.jumpPulseToken + 1 else state.alphabetBar.jumpPulseToken
        _uiState.update { current ->
            current.copy(
                focusedIndex = next.second,
                alphabetBar = buildDetailAlphabetBar(
                    games = current.gamesInConsole,
                    apps = current.collectionApps,
                    focusedIndex = next.second,
                    sort = current.sortOption,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = nextPulse
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun buildDetailAlphabetBar(
        games: List<GameItem>,
        apps: List<InstalledAppInfo>,
        focusedIndex: Int,
        sort: LibrarySortOption,
        isBarFocused: Boolean,
        pulseToken: Int
    ): AlphabetBarState {
        val titles = ArrayList<String>(games.size + apps.size)
        games.forEach { titles.add(it.displayTitle) }
        apps.forEach { titles.add(it.shortcut.label) }
        return AlphabetIndex.buildState(
            titles = titles,
            focusedIndex = focusedIndex,
            itemsPerPage = GamesGridLayoutMath.ITEMS_PER_PAGE,
            isAlphabeticalSort = sort == LibrarySortOption.TITLE_ASC,
            isBarFocused = isBarFocused,
            jumpPulseToken = pulseToken
        )
    }

    private fun recomputeDetailAndPublish() {
        val state = _uiState.value
        val (detailGames, detailApps) = computeDetailItems(
            selectedConsole = state.selectedConsole,
            selectedSmart = state.selectedSmartCollection,
            selectedCustom = state.selectedCustomCollection,
            games = allGames,
            sort = state.sortOption,
            filter = state.filterOption
        )
        val total = detailGames.size + detailApps.size
        _uiState.update { current ->
            val safeFocus = if (total > 0) current.focusedIndex.coerceIn(0, total - 1) else 0
            val alphabetBar = if (current.isInDetailView) {
                buildDetailAlphabetBar(
                    games = detailGames,
                    apps = detailApps,
                    focusedIndex = safeFocus,
                    sort = current.sortOption,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            } else {
                AlphabetBarState()
            }
            current.copy(
                gamesInConsole = detailGames,
                collectionApps = detailApps,
                focusedIndex = safeFocus,
                alphabetBar = alphabetBar
            )
        }
        if (coordinator.activeHub.value == LauncherHub.LIBRARY) {
            publishCurrentFocus()
        }
    }

    private fun buildMenuEmulatorOptions(game: GameItem?): Pair<List<EmulatorOptionUi>, List<String>> {
        if (game == null) return emptyList<EmulatorOptionUi>() to emptyList()
        val consoleProfiles = allProfiles.filter { it.consoleId == game.consoleId.lowercase() }
        val options = consoleProfiles.map { profile ->
            EmulatorOptionUi(
                profileId = profile.id,
                displayName = profile.displayName,
                packageName = profile.packageName,
                isInstalled = emulatorLauncher.isPackageInstalled(profile.packageName)
            )
        }
        val cores = EmulatorPresetCatalog.coresForConsole(game.consoleId)
        return options to cores
    }

    private fun jumpTo(target: Int, count: Int) {
        if (count == 0 || target == _uiState.value.focusedIndex) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                alphabetBar = if (current.isInDetailView) {
                    buildDetailAlphabetBar(
                        games = current.gamesInConsole,
                        apps = current.collectionApps,
                        focusedIndex = target,
                        sort = current.sortOption,
                        isBarFocused = current.alphabetBar.isFocused,
                        pulseToken = current.alphabetBar.jumpPulseToken
                    )
                } else {
                    current.alphabetBar
                }
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun moveTo(target: Int, count: Int) {
        if (target !in 0 until count) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                alphabetBar = if (current.isInDetailView) {
                    buildDetailAlphabetBar(
                        games = current.gamesInConsole,
                        apps = current.collectionApps,
                        focusedIndex = target,
                        sort = current.sortOption,
                        isBarFocused = current.alphabetBar.isFocused,
                        pulseToken = current.alphabetBar.jumpPulseToken
                    )
                } else {
                    current.alphabetBar
                }
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val preview = when {
            state.isInDetailView -> {
                val game = state.gamesInConsole.getOrNull(state.focusedIndex)
                if (game != null) {
                    val contextLabel = state.selectedConsole?.name
                        ?: state.selectedSmartCollection?.label
                        ?: state.selectedCustomCollection?.name
                        ?: game.consoleId.uppercase()
                    buildGameFocusPreview(game, contextLabel)
                } else {
                    val app = state.collectionApps.getOrNull(state.focusedIndex - state.gamesInConsole.size)
                    app?.let {
                        FocusedItemPreview(
                            hub = LauncherHub.LIBRARY,
                            title = it.shortcut.label,
                            subtitle = if (it.shortcut.isGame) "Android Game" else "Android App",
                            description = "Launches directly from Console Front-End on your preferred display.",
                            badgeText = if (it.shortcut.isGame) "GAME" else "APP",
                            playTimeMinutes = it.shortcut.playTimeMinutes,
                            canLaunch = true,
                            launchTargetId = "app:${it.shortcut.packageName}",
                            appPackageName = it.shortcut.packageName
                        )
                    }
                }
            }
            state.landingSection == LibraryLandingSection.SUSPENDED_GAME -> {
                val suspended = state.suspendedSession
                val game = suspended?.let { s -> allGames.firstOrNull { it.id == s.gameId } }
                when {
                    game != null -> {
                        val consoleName = state.consoles.firstOrNull { c -> c.id == game.consoleId }?.name
                            ?: game.consoleId.uppercase()
                        buildGameFocusPreview(game, "$consoleName • Suspended").copy(
                            badgeText = "PAUSED",
                            canLaunch = true,
                            launchTargetId = "game:${game.id}"
                        )
                    }
                    suspended != null -> {
                        val consoleName = state.consoles.firstOrNull { c -> c.id == suspended.consoleId }?.name
                            ?: suspended.consoleId.uppercase()
                        FocusedItemPreview(
                            hub = LauncherHub.LIBRARY,
                            title = suspended.gameTitle,
                            subtitle = "$consoleName • Suspended",
                            description = "Press A or Home to jump straight back in, or X to close this game.",
                            badgeText = "PAUSED",
                            canLaunch = true,
                            launchTargetId = "game:${suspended.gameId}",
                            artUrl = suspended.artUrl,
                            emulatorLabel = suspended.emulatorLabel,
                            consoleId = suspended.consoleId
                        )
                    }
                    else -> null
                }
            }
            state.landingSection == LibraryLandingSection.CONTINUE_PLAYING -> {
                val game = state.continuePlayingGames.getOrNull(state.focusedContinueIndex)
                game?.let {
                    val consoleName = state.consoles.firstOrNull { c -> c.id == it.consoleId }?.name
                        ?: it.consoleId.uppercase()
                    buildGameFocusPreview(it, "$consoleName • Continue Playing")
                }
            }
            state.landingSection == LibraryLandingSection.COLLECTIONS -> {
                if (state.focusedCollectionIndex == 0) {
                    val hasPlayable = allGames.any { !it.isHidden && !it.isStorageOffline }
                    FocusedItemPreview(
                        hub = LauncherHub.LIBRARY,
                        title = "Surprise Me",
                        subtitle = "Random Game Picker",
                        description = "Pick a random playable game from your library and preview its box art before launching.",
                        badgeText = "RNG",
                        canLaunch = hasPlayable,
                        launchTargetId = "surprise:library"
                    )
                } else {
                    val smartIndex = state.focusedCollectionIndex - 1
                    val smart = SmartCollectionType.entries
                    when {
                        smartIndex < smart.size -> {
                            val type = smart[smartIndex]
                            val count = state.smartCollectionCounts[type] ?: 0
                            FocusedItemPreview(
                                hub = LauncherHub.LIBRARY,
                                title = type.label,
                                subtitle = "Smart Collection • $count games",
                                description = "Automatically updates as you play, favorite, and tag games across your library.",
                                badgeText = "AUTO"
                            )
                        }
                        smartIndex - smart.size < state.collections.size -> {
                            val col = state.collections[smartIndex - smart.size]
                            FocusedItemPreview(
                                hub = LauncherHub.LIBRARY,
                                title = col.name,
                                subtitle = "Custom Collection • ${col.itemKeys.size} items",
                                description = if (col.isPinnedToHome) "Pinned to the front of your collections strip." else "Open to view ROMs and Android games in this playlist.",
                                badgeText = if (col.isPinnedToHome) "PIN" else "LIST"
                            )
                        }
                        else -> FocusedItemPreview(
                            hub = LauncherHub.LIBRARY,
                            title = "New Collection",
                            subtitle = "Create Custom Playlist",
                            description = "Group favorite ROMs and Android games into a custom shelf on your library stage.",
                            badgeText = "NEW"
                        )
                    }
                }
            }
            else -> {
                val console = state.consoles.getOrNull(state.focusedIndex)
                console?.let { c ->
                    val defaultEmu = allProfiles.filter { it.consoleId == c.id }
                        .let { list -> (list.firstOrNull { it.isDefault } ?: list.firstOrNull())?.displayName }
                    FocusedItemPreview(
                        hub = LauncherHub.LIBRARY,
                        title = c.name,
                        subtitle = "${c.manufacturer} • ${c.releaseYear}",
                        description = c.bio,
                        badgeText = c.shortName,
                        releaseYear = c.releaseYear,
                        manufacturer = c.manufacturer,
                        canLaunch = true,
                        launchTargetId = "console:${c.id}",
                        artUrl = c.photoUrl ?: c.logoUrl,
                        emulatorLabel = defaultEmu,
                        consoleId = c.id
                    )
                }
            }
        }

        coordinator.publishFocusedPreview(
            preview ?: FocusedItemPreview(
                hub = LauncherHub.LIBRARY,
                title = "ROM Library",
                subtitle = if (state.romRootFolderUri != null) "Folder configured" else "Grant storage or pick folder",
                description = "Drop ROMs into /ConsoleFrontEnd/ROMs, pick a custom folder, or sync RomM in Settings.",
                badgeText = "LIB"
            )
        )
    }

    private fun buildGameFocusPreview(game: GameItem, contextLabel: String): FocusedItemPreview {
        scheduleVerifyFocusedGame(game)
        val isCloud = game.romUri?.startsWith("romm://") == true
        val raMatch = RetroAchievementsJsonParser.findMatchingRecentGame(
            retroAchievementsClient.profileFeed.value,
            game.displayTitle
        )
        val discCount = MultiDiscGrouper.decodeDiscs(game.discUrisJson).size.coerceAtLeast(1)
        return FocusedItemPreview(
            hub = LauncherHub.LIBRARY,
            title = game.displayTitle,
            subtitle = if (isCloud) "$contextLabel • RomM Cloud" else contextLabel,
            description = game.description,
            badgeText = if (isCloud) "CLOUD" else game.consoleId.uppercase(),
            releaseYear = game.releaseYear,
            playTimeMinutes = game.playTimeMinutes,
            isFavorite = game.isFavorite,
            canLaunch = true,
            launchTargetId = "game:${game.id}",
            artUrl = game.boxArtUrl ?: game.heroArtUrl,
            emulatorLabel = emulatorLauncher.resolveEffectiveEmulatorLabel(game, allProfiles),
            achievementLabel = raMatch?.let { m -> "RA ${m.hardcoreUnlockedCount}/${m.totalCount} HC" },
            isCloudOnlyRom = isCloud,
            gameId = game.id,
            consoleId = game.consoleId,
            discCount = discCount,
            raGameId = game.raGameIdOverride ?: raMatch?.gameId,
            guideUri = game.guideUriOverride,
            notes = game.notes,
            clearLogoUrl = game.clearLogoUrl,
            screenshotUrl = game.screenshotUrl,
            videoUri = game.videoUriOverride,
            developer = game.developer,
            publisher = game.publisher,
            genre = game.genre,
            players = game.players,
            rating = game.rating,
            playStatus = game.playStatusEnum,
            isStorageOffline = game.isStorageOffline,
            hasGuide = !game.guideUriOverride.isNullOrBlank()
        )
    }

    private fun scheduleVerifyFocusedGame(game: GameItem) {
        if (game.isStorageOffline) return
        val existing = latestVerificationResults[game.id]
        if (existing != null &&
            existing.status != RaHashVerificationStatus.UNAVAILABLE &&
            existing.status != RaHashVerificationStatus.CHECKING
        ) {
            return
        }
        verifyRomJob?.cancel()
        verifyRomJob = viewModelScope.launch {
            delay(160L)
            retroAchievementsClient.verifyRomForGame(
                gameId = game.id,
                consoleId = game.consoleId,
                gameTitle = game.displayTitle,
                romUri = game.romUri,
                cachedRomMd5Hash = game.romMd5Hash,
                onRomHashComputed = { hash -> gameDao.setRomMd5Hash(game.id, hash) }
            )
        }
    }

    private fun computeRaTrackedIds(games: List<GameItem>): Set<String> {
        val feed = retroAchievementsClient.profileFeed.value
        val verifiedOrMatchedIds = latestVerificationResults.entries
            .asSequence()
            .filter { (_, res) ->
                res.status == RaHashVerificationStatus.VERIFIED ||
                    res.status == RaHashVerificationStatus.SET_MATCHED_BY_TITLE
            }
            .map { it.key }
            .toSet()
        return games.asSequence()
            .filter { game ->
                game.id in verifiedOrMatchedIds ||
                    !game.raGameIdOverride.isNullOrBlank() ||
                    RetroAchievementsJsonParser.findMatchingRecentGame(feed, game.displayTitle) != null
            }
            .map { it.id }
            .toSet()
    }

    private fun computeMasteredGameIds(games: List<GameItem>): Set<String> {
        val feed = retroAchievementsClient.profileFeed.value ?: return emptySet()
        val masteredRaIds = feed.allTrackedGames
            .filter { it.isHardcoreMastered }
            .map { it.gameId }
            .toSet()
        if (masteredRaIds.isEmpty()) return emptySet()
        return games.asSequence()
            .filter { game ->
                val raId = game.raGameIdOverride
                    ?: RetroAchievementsJsonParser.findMatchingRecentGame(feed, game.displayTitle)?.gameId
                raId != null && raId in masteredRaIds
            }
            .map { it.id }
            .toSet()
    }
}
