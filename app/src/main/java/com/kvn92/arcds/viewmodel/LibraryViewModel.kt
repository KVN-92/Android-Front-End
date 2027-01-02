package com.kvn92.arcds.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.arcds.core.cache.ArtworkDiskCache
import com.kvn92.arcds.core.cache.CoverLoadPrioritizer
import com.kvn92.arcds.core.display.DualScreenEngine
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.shizuku.EmulatorSwitchDecision
import com.kvn92.arcds.core.shizuku.ShizukuClosePolicy
import com.kvn92.arcds.core.shizuku.ShizukuController
import com.kvn92.arcds.core.system.AndroidSystemBridge
import com.kvn92.arcds.core.system.AppStorageManager
import com.kvn92.arcds.core.system.DeveloperLogRecorder
import com.kvn92.arcds.core.system.EmulatorLaunchResult
import com.kvn92.arcds.core.system.EmulatorLauncher
import com.kvn92.arcds.core.system.EmulatorOptimizationMode
import com.kvn92.arcds.core.system.EmulatorPresetCatalog
import com.kvn92.arcds.core.system.GameDetailHydrationCache
import com.kvn92.arcds.core.system.InstalledAppInfo
import com.kvn92.arcds.core.system.LargeLibraryRamOptimizer
import com.kvn92.arcds.core.system.LibraryQueryEngine
import com.kvn92.arcds.core.system.MultiDiscGrouper
import com.kvn92.arcds.core.system.ObtainiumPackEntry
import com.kvn92.arcds.core.system.ObtainiumPackParser
import com.kvn92.arcds.core.system.PlaySessionTracker
import com.kvn92.arcds.core.system.RomDownloadQueueManager
import com.kvn92.arcds.core.system.RomFilenameParser
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.local.dao.CollectionDao
import com.kvn92.arcds.data.local.dao.ConsoleDao
import com.kvn92.arcds.data.local.dao.EmulatorProfileDao
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.local.dao.ShortcutDao
import com.kvn92.arcds.data.local.entity.CollectionEntity
import com.kvn92.arcds.data.local.entity.CollectionItemEntity
import com.kvn92.arcds.data.local.entity.GameEntity
import com.kvn92.arcds.data.local.entity.toModel
import com.kvn92.arcds.data.model.ActionDrawerTab
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.AlphabetBarState
import com.kvn92.arcds.data.model.AlphabetIndex
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.CREATE_COLLECTION_PRESETS
import com.kvn92.arcds.data.model.ConsoleDecksLayoutMath
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.DiscEntry
import com.kvn92.arcds.data.model.DownloadQueueItem
import com.kvn92.arcds.data.model.EmulatorProfile
import com.kvn92.arcds.data.model.FocusedItemPreview
import com.kvn92.arcds.data.model.GAME_DETAILS_DRAWER_ROW_COUNT
import com.kvn92.arcds.data.model.GameCollection
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamePlayStatus
import com.kvn92.arcds.data.model.GameQuickDrawerRow
import com.kvn92.arcds.data.model.GameStorageSource
import com.kvn92.arcds.data.model.GameTextEditField
import com.kvn92.arcds.data.model.GamesGridLayoutMath
import com.kvn92.arcds.data.model.LaunchIgnitionState
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LayoutDensityPreset
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryFilterOption
import com.kvn92.arcds.data.model.LibraryLandingSection
import com.kvn92.arcds.data.model.LibrarySortOption
import com.kvn92.arcds.data.model.LocalArtSlot
import com.kvn92.arcds.data.model.PreferredAppScreen
import com.kvn92.arcds.data.model.RaHashVerificationStatus
import com.kvn92.arcds.data.model.RomRaVerificationResult
import com.kvn92.arcds.data.model.ShortcutSlotAction
import com.kvn92.arcds.data.model.SmartCollectionType
import com.kvn92.arcds.data.model.buildGameQuickDrawerRows
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.arcds.data.remote.impl.HttpRommClient
import com.kvn92.arcds.data.remote.impl.LayeredArtworkScraper
import com.kvn92.arcds.data.remote.impl.RetroAchievementsJsonParser
import com.kvn92.arcds.data.remote.impl.RommJsonParser
import com.kvn92.arcds.data.remote.impl.mergeOnto
import com.kvn92.arcds.ui.components.GameLaunchErrorState
import com.kvn92.arcds.ui.components.LaunchErrorAction
import com.kvn92.arcds.ui.components.NonRaLaunchGuardrail
import com.kvn92.arcds.ui.components.NonRaLaunchWarningState
import com.kvn92.arcds.ui.components.NonRaWarningAction
import com.kvn92.arcds.ui.components.RunningEmulatorSwitchAction
import com.kvn92.arcds.ui.components.RunningEmulatorSwitchPromptState
import com.kvn92.arcds.ui.components.SingleScreenListLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.UUID

sealed interface LibraryUiEffect {
    data class LaunchGuideFilePicker(val gameId: String) : LibraryUiEffect
    data class LaunchLocalImagePicker(val gameId: String, val slot: LocalArtSlot) : LibraryUiEffect
    data class LaunchVideoSnapPicker(val gameId: String) : LibraryUiEffect
}

data class LibraryUiState(
    val consoles: List<ConsoleInfo> = emptyList(),
    val deckItems: List<LibraryDeckItem> = emptyList(),
    val continuePlayingGames: List<GameItem> = emptyList(),
    val recentGamesByConsoleId: Map<String, List<GameItem>> = emptyMap(),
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
    val textEditDraftValue: String = "",
    val textEditFocusedSlot: Int = 0,
    val textEditKeyboardPulse: Long = 0L,
    val discPickerGame: GameItem? = null,
    val discPickerOptions: List<DiscEntry> = emptyList(),
    val discPickerFocusedIndex: Int = 0,
    val showCreateCollectionDialog: Boolean = false,
    val createCollectionPresetIndex: Int = 0,
    val createCollectionPinToFront: Boolean = false,
    val createCollectionFocusedRow: Int = 0,
    val createCollectionDraftName: String = CREATE_COLLECTION_PRESETS.first(),
    val createCollectionKeyboardPulse: Long = 0L,
    val manageCollectionTarget: GameCollection? = null,
    val manageCollectionDraftName: String = "",
    val manageCollectionFocusedRow: Int = 0,
    val manageCollectionKeyboardPulse: Long = 0L,
    val availableEmulatorOptionsForMenu: List<EmulatorOptionUi> = emptyList(),
    val availableRetroArchCoresForMenu: List<String> = emptyList(),
    val alphabetBar: AlphabetBarState = AlphabetBarState(),
    val launchError: GameLaunchErrorState? = null,
    val raVerificationByGameId: Map<String, RomRaVerificationResult> = emptyMap(),
    val nonRaLaunchWarning: NonRaLaunchWarningState? = null,
    val runningEmulatorSwitchPrompt: RunningEmulatorSwitchPromptState? = null,
    val pulledOutGameId: String? = null,
    val runningGameIds: Set<String> = emptySet(),
    val previewCoverUrlsByDeckId: Map<String, List<String>> = emptyMap(),
    val bestGamesByConsoleId: Map<String, List<com.kvn92.arcds.ui.components.ConsoleBestGameShowcase>> = emptyMap(),
    val runningEmulatorForMenuName: String? = null,
    val showQuickSortFilterDialog: Boolean = false,
    val quickSortFilterFocusIndex: Int = 0,
    val consoleScreenConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig =
        com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen,
    val gamesScreenConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig =
        com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.DefaultGamesSingleScreen,
    val consoleSortOrder: com.kvn92.arcds.data.model.ConsoleSortOrder =
        com.kvn92.arcds.data.model.ConsoleSortOrder.ALPHABETICAL,
    val prefer3dBoxArt: Boolean = true,
    val launchBoxPickerGame: GameItem? = null,
    val launchBoxPickerCandidates: List<com.kvn92.arcds.data.model.LaunchBoxCandidateGame> = emptyList(),
    val isLaunchBoxPickerLoading: Boolean = false,
    val launchBoxPickerStatus: String = "",
    val launchBoxConfig: com.kvn92.arcds.data.model.LaunchBoxScraperConfig =
        com.kvn92.arcds.data.model.LaunchBoxScraperConfig()
) {
    val isInDetailView: Boolean
        get() = selectedConsole != null || selectedSmartCollection != null || selectedCustomCollection != null

    val isMultiConsoleFolder: Boolean
        get() = selectedConsole == null && (selectedSmartCollection != null || selectedCustomCollection != null)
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
    private val retroAchievementsClient: HttpRetroAchievementsClient,
    private val consoleCatalog: com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog =
        com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog(),
    private val coverLoadPrioritizer: CoverLoadPrioritizer? = null,
    private val developerLogRecorder: DeveloperLogRecorder? = null,
    private val shizukuController: ShizukuController? = null
) : ViewModel(), HubInputHandler {

    private val catalogConsolesById: Map<String, ConsoleInfo> =
        consoleCatalog.allSpecs().associate { it.info.id to it.info }
    @Volatile
    private var allGames: List<GameItem> = emptyList()
    @Volatile
    private var allProfiles: List<EmulatorProfile> = emptyList()
    private var allInstalledApps: List<InstalledAppInfo> = emptyList()
    @Volatile
    private var latestDefaultAppLaunchScreen: AppLaunchScreen = AppLaunchScreen.TOP_PRIMARY
    @Volatile
    private var latestDefaultEmulatorLaunchScreen: AppLaunchScreen = AppLaunchScreen.TOP_PRIMARY
    @Volatile
    private var latestReduceMotion: Boolean = false
    @Volatile
    private var latestSingleScreenCarouselInfiniteLoop: Boolean = true
    @Volatile
    private var latestDualScreenCarouselInfiniteLoop: Boolean = true
    @Volatile
    private var latestSingleScreenCarouselReverseScroll: Boolean = false
    @Volatile
    private var latestDualScreenCarouselReverseScroll: Boolean = false
    @Volatile
    private var reportedConsoleGridColumns: Int? = null
    @Volatile
    private var reportedGamesGridColumns: Int? = null
    @Volatile
    private var latestConsoleViewMode: com.kvn92.arcds.data.model.LibraryViewMode =
        com.kvn92.arcds.data.model.LibraryViewMode.CAROUSEL
    @Volatile
    private var latestConsoleGridDensity: com.kvn92.arcds.data.model.LibraryDisplayDensity =
        com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM
    @Volatile
    private var latestConsoleListDensity: com.kvn92.arcds.data.model.LibraryDisplayDensity =
        com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM
    @Volatile
    private var latestGamesViewMode: com.kvn92.arcds.data.model.LibraryViewMode =
        com.kvn92.arcds.data.model.LibraryViewMode.LIST
    @Volatile
    private var latestGamesGridDensity: com.kvn92.arcds.data.model.LibraryDisplayDensity =
        com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM
    @Volatile
    private var latestGamesListDensity: com.kvn92.arcds.data.model.LibraryDisplayDensity =
        com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM
    @Volatile
    private var latestGamesBookshelfDensity: com.kvn92.arcds.data.model.LibraryDisplayDensity =
        com.kvn92.arcds.data.model.LibraryDisplayDensity.MEDIUM
    @Volatile
    private var latestOptimizationMode: EmulatorOptimizationMode = EmulatorOptimizationMode.RETRO_ACHIEVEMENTS
    @Volatile
    private var latestSkippedNonRaWarningGameIds: Set<String> = emptySet()
    private val _launchBoxPickerCommands = MutableSharedFlow<ControllerCommand>(extraBufferCapacity = 16)
    val launchBoxPickerCommands: SharedFlow<ControllerCommand> = _launchBoxPickerCommands.asSharedFlow()
    @Volatile
    private var latestObtainiumByPackage: Map<String, ObtainiumPackEntry> = emptyMap()
    @Volatile
    private var latestRaTrackedGameIds: Set<String> = emptySet()
    @Volatile
    private var latestMasteredGameIds: Set<String> = emptySet()
    private var latestVerificationResults: Map<String, RomRaVerificationResult> = emptyMap()
    private var didAutoSelectInitialLanding: Boolean = false
    private var returnLandingSection: LibraryLandingSection = LibraryLandingSection.CONSOLE_DECKS
    private var ignitionJob: Job? = null
    private var verifyRomJob: Job? = null
    private var hydrateFocusJob: Job? = null
    private val detailHydrationCache = GameDetailHydrationCache()
    private var pendingTouchScrollVisibleIndex: Int? = null

    fun clearDetailHydrationCache() {
        detailHydrationCache.clear()
    }

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<LibraryUiEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<LibraryUiEffect> = _effects.asSharedFlow()

    init {
        coordinator.registerHandler(LauncherHub.LIBRARY, this)

        viewModelScope.launch {
            coordinator.createCollectionRequests.collect {
                openCreateCollectionDialog()
            }
        }

        viewModelScope.launch {
            var wasRunning = false
            var lastUpdatedCount = 0
            artworkScraper.queueState.collect { queue ->
                val finishedRun = wasRunning && !queue.isRunning
                val updatedMore = queue.updated > lastUpdatedCount
                wasRunning = queue.isRunning
                lastUpdatedCount = queue.updated
                if (finishedRun || updatedMore) {
                    detailHydrationCache.clear()
                    val state = _uiState.value
                    val focusedGameId = when {
                        state.isInDetailView -> state.gamesInConsole.getOrNull(state.focusedIndex)?.id
                        state.landingSection == LibraryLandingSection.CONTINUE_PLAYING ->
                            state.continuePlayingGames.getOrNull(state.focusedContinueIndex)?.id
                        else -> null
                    }
                    if (focusedGameId != null) {
                        scheduleHydrateFocusedGame(focusedGameId)
                    }
                }
            }
        }

        shizukuController?.let { controller ->
            viewModelScope.launch {
                combine(
                    controller.status,
                    controller.trackedEmulator,
                    preferencesDataSource.preferencesFlow
                ) { status, tracked, prefs ->
                    if (ShizukuClosePolicy.shouldShowManualCloseInUi(status, prefs, tracked)) {
                        tracked?.displayName
                    } else {
                        null
                    }
                }.collect { emuName ->
                    _uiState.update { it.copy(runningEmulatorForMenuName = emuName) }
                }
            }
            viewModelScope.launch {
                controller.activeSessions.collect { sessions ->
                    val alive = sessions.filter { it.verifiedAlive }
                    val ids = buildSet {
                        alive.forEach { s ->
                            if (s.gameId.isNotBlank()) add(s.gameId)
                            if (s.romKey.isNotBlank()) {
                                allGames.firstOrNull { it.romUri == s.romKey }?.let { add(it.id) }
                            }
                        }
                    }
                    _uiState.update { it.copy(runningGameIds = ids) }
                }
            }
        }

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
                gameDao.observeLocalCatalogSlim(),
                preferencesDataSource.preferencesFlow,
                emulatorProfileDao.observeAll(),
                collectionsFlow,
                appStorageManager.storageState,
                dualScreenEngine.state
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val dbConsoles = values[0] as List<com.kvn92.arcds.data.local.entity.ConsoleEntity>
                @Suppress("UNCHECKED_CAST")
                val dbGames = values[1] as List<com.kvn92.arcds.data.local.entity.GameEntity>
                val prefs = values[2] as com.kvn92.arcds.data.local.LauncherPreferences
                val displayEnv = values[6] as com.kvn92.arcds.core.display.DisplayEnvironmentState
                val isSingleMode = displayEnv.activeMode == ActiveScreenMode.SINGLE_LANDSCAPE
                @Suppress("UNCHECKED_CAST")
                val profiles = values[3] as List<com.kvn92.arcds.data.local.entity.EmulatorProfileEntity>
                @Suppress("UNCHECKED_CAST")
                val collections = values[4] as List<GameCollection>

                val mappedProfiles = profiles.map { it.toModel() }
                val rawConsoles = dbConsoles.map { it.toModel() }
                val rawGames = dbGames.map { LargeLibraryRamOptimizer.compactForCatalogCache(it.toModel()) }
                val (consoles, games) = LibraryQueryEngine.filterLocalLibrary(
                    consoles = rawConsoles,
                    games = rawGames,
                    catalogConsolesById = catalogConsolesById,
                    includeAllCatalogConsoles = prefs.effectiveDevShowAllConsoles
                )
                val hasScanned = consoles.isNotEmpty() || games.isNotEmpty()
                val continuePlaying = LibraryQueryEngine.resolveContinuePlaying(games, maxItems = 4)
                val raTrackedIds = computeRaTrackedIds(games)
                val masteredIds = computeMasteredGameIds(games)
                val smartCounts = SmartCollectionType.entries.associateWith { type ->
                    LibraryQueryEngine.resolveSmartCollection(type, games).size
                }
                val rawDeckItems = LibraryQueryEngine.buildLibraryDeckItems(
                    consoles = consoles,
                    games = games,
                    collections = collections,
                    showAll = true,
                    showRecent = true,
                    showFavourites = true
                )
                val activeConsoleCfg = com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.forUserSelection(
                    scope = com.kvn92.arcds.data.model.LibraryScreenScope.CONSOLE_SCREEN,
                    isSingleScreen = isSingleMode,
                    viewMode = prefs.consoleViewMode,
                    gridDensity = prefs.consoleGridDensity,
                    listDensity = prefs.consoleListDensity,
                    consoleSortOrder = prefs.consoleSortOrder
                )
                val activeGamesCfg = com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.forUserSelection(
                    scope = com.kvn92.arcds.data.model.LibraryScreenScope.GAMES_SCREEN,
                    isSingleScreen = isSingleMode,
                    viewMode = prefs.gamesViewMode,
                    gridDensity = prefs.gamesGridDensity,
                    listDensity = prefs.gamesListDensity,
                    bookshelfDensity = prefs.gamesBookshelfDensity
                )
                val deckItems = com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath.sortAndOrderConsoleDeck(
                    items = rawDeckItems,
                    config = activeConsoleCfg
                )
                val previewCoverUrls = LibraryPreviewCoverHelper.buildPreviewCoverUrls(deckItems, games)
                val gamesByConsole = games.groupBy { it.consoleId }
                val bestGamesByConsoleId = consoles.associate { console ->
                    console.id to com.kvn92.arcds.ui.components.ConsoleBestGamesResolver.resolveCandidatePoolForConsole(
                        consoleId = console.id,
                        ownedGamesInConsole = gamesByConsole[console.id].orEmpty(),
                        prefer3dBoxArt = prefs.prefer3dBoxArt
                    )
                }
                val skippedNonRaIds = prefs.skippedNonRaWarningGameIds()
                val obtainiumByPackage = ObtainiumPackParser
                    .parsePackJson(prefs.obtainiumPackSnapshotJson)
                    .associateBy { it.packageId.lowercase() }
                val effectiveRomFolderUri = appStorageManager.resolveEffectiveRomFolderUri(prefs.romRootFolderUri)

                LibraryCatalogSnapshot(
                    consoles = consoles,
                    games = games,
                    profiles = mappedProfiles,
                    collections = collections,
                    prefs = prefs,
                    hasScanned = hasScanned,
                    continuePlaying = continuePlaying,
                    raTrackedIds = raTrackedIds,
                    masteredIds = masteredIds,
                    smartCounts = smartCounts,
                    deckItems = deckItems,
                    previewCoverUrls = previewCoverUrls,
                    bestGamesByConsoleId = bestGamesByConsoleId,
                    obtainiumByPackage = obtainiumByPackage,
                    skippedNonRaIds = skippedNonRaIds,
                    effectiveRomFolderUri = effectiveRomFolderUri,
                    consoleScreenConfig = activeConsoleCfg,
                    gamesScreenConfig = activeGamesCfg
                )
            }
                .flowOn(Dispatchers.Default)
                .collect { snap ->
                    latestDefaultAppLaunchScreen = snap.prefs.defaultAppLaunchScreen
                    latestDefaultEmulatorLaunchScreen = snap.prefs.defaultEmulatorLaunchScreen
                    latestReduceMotion = snap.prefs.reduceMotion
                    latestConsoleViewMode = snap.prefs.consoleViewMode
                    latestConsoleGridDensity = snap.prefs.consoleGridDensity
                    latestConsoleListDensity = snap.prefs.consoleListDensity
                    latestGamesViewMode = snap.prefs.gamesViewMode
                    latestGamesGridDensity = snap.prefs.gamesGridDensity
                    latestGamesListDensity = snap.prefs.gamesListDensity
                    latestGamesBookshelfDensity = snap.prefs.gamesBookshelfDensity
                    latestOptimizationMode = snap.prefs.emulatorOptimizationMode
                    latestSkippedNonRaWarningGameIds = snap.skippedNonRaIds
                    latestObtainiumByPackage = snap.obtainiumByPackage
                    allProfiles = snap.profiles
                    allGames = snap.games
                    latestRaTrackedGameIds = snap.raTrackedIds
                    latestMasteredGameIds = snap.masteredIds

                    val consoles = snap.consoles
                    val games = snap.games
                    val collections = snap.collections
                    val deckItems = snap.deckItems

                    val current = _uiState.value
                    val normalizedFilter = if (current.filterOption in LibraryFilterOption.LOCAL_LIBRARY_OPTIONS) {
                        current.filterOption
                    } else {
                        LibraryFilterOption.ALL
                    }
                    val selectedConsole = consoles.firstOrNull { it.id == current.selectedConsole?.id }
                    val selectedCustom = collections.firstOrNull { it.id == current.selectedCustomCollection?.id }
                    val managedTarget = current.manageCollectionTarget?.let { t ->
                        collections.firstOrNull { it.id == t.id }
                    }
                    val menuGame = current.actionMenuGame?.let { g -> games.firstOrNull { it.id == g.id } ?: g }
                    val (detailGames, detailApps) = if (current.isInDetailView) {
                        computeDetailItems(
                            selectedConsole = selectedConsole,
                            selectedSmart = current.selectedSmartCollection,
                            selectedCustom = selectedCustom,
                            games = games,
                            sort = current.sortOption,
                            filter = normalizedFilter
                        )
                    } else {
                        emptyList<GameItem>() to emptyList()
                    }
                    val totalDetail = detailGames.size + detailApps.size
                    val prevDeckId = if (!current.isInDetailView) current.deckItems.getOrNull(current.focusedIndex)?.id else null
                    val prevSavedDeckId = current.deckItems.getOrNull(current.savedConsoleDeckIndex)?.id
                    val topCount = if (current.isInDetailView) totalDetail else deckItems.size
                    val safeIndex = when {
                        topCount <= 0 -> 0
                        !current.isInDetailView && prevDeckId != null -> {
                            val preserved = deckItems.indexOfFirst { it.id == prevDeckId }
                            if (preserved >= 0) preserved else current.focusedIndex.coerceIn(0, topCount - 1)
                        }
                        else -> current.focusedIndex.coerceIn(0, topCount - 1)
                    }
                    val safeSavedDeckIdx = when {
                        deckItems.isEmpty() -> 0
                        prevSavedDeckId != null -> {
                            val preserved = deckItems.indexOfFirst { it.id == prevSavedDeckId }
                            if (preserved >= 0) preserved else current.savedConsoleDeckIndex.coerceIn(0, deckItems.lastIndex)
                        }
                        else -> current.savedConsoleDeckIndex.coerceIn(0, deckItems.lastIndex)
                    }
                    val safeContinueIdx = if (snap.continuePlaying.isNotEmpty()) {
                        current.focusedContinueIndex.coerceIn(0, snap.continuePlaying.lastIndex)
                    } else {
                        0
                    }
                    val collectionsStripSize = 1 + SmartCollectionType.entries.size + collections.size + 1
                    val safeColIdx = if (collectionsStripSize > 0) {
                        current.focusedCollectionIndex.coerceIn(0, collectionsStripSize - 1)
                    } else {
                        0
                    }
                    if (!didAutoSelectInitialLanding && (deckItems.isNotEmpty() || games.isNotEmpty())) {
                        didAutoSelectInitialLanding = true
                    }
                    val nextLandingSection = LibraryLandingSection.CONSOLE_DECKS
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
                                !current.showCreateCollectionDialog &&
                                managedTarget == null,
                            pulseToken = current.alphabetBar.jumpPulseToken
                        )
                    } else {
                        AlphabetBarState()
                    }

                    _uiState.value = current.copy(
                        consoles = consoles,
                        deckItems = deckItems,
                        continuePlayingGames = snap.continuePlaying,
                        recentGamesByConsoleId = snap.continuePlaying.groupBy { it.consoleId },
                        selectedConsole = selectedConsole,
                        selectedCustomCollection = selectedCustom,
                        manageCollectionTarget = managedTarget,
                        collections = collections,
                        smartCollectionCounts = snap.smartCounts,
                        gamesInConsole = detailGames,
                        collectionApps = detailApps,
                        raTrackedGameIds = snap.raTrackedIds,
                        filterOption = normalizedFilter,
                        landingSection = nextLandingSection,
                        focusedContinueIndex = safeContinueIdx,
                        savedConsoleDeckIndex = safeSavedDeckIdx,
                        topSectionRow = 1,
                        focusedIndex = safeIndex,
                        focusedCollectionIndex = safeColIdx,
                        columns = ConsoleDecksLayoutMath.COLUMNS,
                        layoutDensity = snap.prefs.layoutDensity,
                        romRootFolderUri = snap.effectiveRomFolderUri,
                        hasScannedLibrary = snap.hasScanned,
                        actionMenuGame = menuGame,
                        availableEmulatorOptionsForMenu = menuEmuOptions,
                        availableRetroArchCoresForMenu = menuCores,
                        alphabetBar = updatedAlphabetBar,
                        previewCoverUrlsByDeckId = snap.previewCoverUrls,
                        bestGamesByConsoleId = snap.bestGamesByConsoleId,
                        consoleScreenConfig = snap.consoleScreenConfig,
                        gamesScreenConfig = snap.gamesScreenConfig,
                        consoleSortOrder = snap.prefs.consoleSortOrder,
                        prefer3dBoxArt = snap.prefs.prefer3dBoxArt,
                        launchBoxConfig = snap.prefs.launchBoxScraperConfig
                    )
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
                if (item.isCloud) return@collect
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

    override fun hasActiveLocalModal(): Boolean {
        val state = _uiState.value
        return state.runningEmulatorSwitchPrompt != null ||
            state.nonRaLaunchWarning != null ||
            state.launchError != null ||
            state.launchBoxPickerGame != null ||
            state.activeTextEditField != null ||
            state.manageCollectionTarget != null ||
            state.showCreateCollectionDialog ||
            state.discPickerGame != null ||
            state.actionMenuGame != null ||
            state.showQuickSortFilterDialog
    }

    override fun canScrollDescription(): Boolean {
        val state = _uiState.value
        return state.isInDetailView &&
            !hasActiveLocalModal() &&
            !state.alphabetBar.isFocused &&
            state.gamesInConsole.getOrNull(state.focusedIndex) != null
    }

    override fun onShortcutSlotAction(action: ShortcutSlotAction): Boolean {
        val state = _uiState.value
        if (hasActiveLocalModal()) return false
        return when (action) {
            ShortcutSlotAction.SMART_CONTEXT -> {
                if (state.isInDetailView) {
                    openQuickSortFilterDialog()
                } else {
                    surpriseMe()
                }
                true
            }
            ShortcutSlotAction.BATCH_MULTI_SELECT -> {
                if (state.isInDetailView) {
                    toggleBatchMode()
                } else {
                    val count = state.deckItems.size
                    if (count > 0) moveToDeckItem(count - 1, count) else haptics.boundaryThud()
                }
                true
            }
            ShortcutSlotAction.SURPRISE_ME -> {
                surpriseMe()
                true
            }
            ShortcutSlotAction.SORT_AND_FILTER -> {
                if (state.isInDetailView) {
                    openQuickSortFilterDialog()
                } else {
                    haptics.boundaryThud()
                }
                true
            }
            ShortcutSlotAction.TOGGLE_FAVORITES_FILTER -> {
                if (state.isInDetailView) {
                    val next = if (state.filterOption == LibraryFilterOption.FAVORITES) {
                        LibraryFilterOption.ALL
                    } else {
                        LibraryFilterOption.FAVORITES
                    }
                    setFilterOption(next)
                } else {
                    openSmartCollection(SmartCollectionType.ALL_FAVORITES)
                }
                true
            }
            ShortcutSlotAction.JUMP_TOP_OR_BOTTOM -> {
                if (state.isInDetailView) {
                    val total = state.gamesInConsole.size + state.collectionApps.size
                    if (total > 0) {
                        val target = if (state.focusedIndex >= total - 1) 0 else total - 1
                        jumpTo(target, total)
                    } else {
                        haptics.boundaryThud()
                    }
                } else {
                    val count = state.deckItems.size
                    if (count > 0) {
                        val target = if (state.focusedIndex >= count - 1) 0 else count - 1
                        moveToDeckItem(target, count)
                    } else {
                        haptics.boundaryThud()
                    }
                }
                true
            }
            ShortcutSlotAction.GLOBAL_SEARCH,
            ShortcutSlotAction.DISABLED -> false
        }
    }

    override fun onBack(): Boolean {
        val state = _uiState.value
        if (state.runningEmulatorSwitchPrompt != null) {
            dismissRunningSwitchPrompt()
            return true
        }
        if (state.nonRaLaunchWarning != null) {
            dismissNonRaLaunchWarning()
            return true
        }
        if (state.launchError != null) {
            dismissLaunchError()
            return true
        }
        if (state.launchBoxPickerGame != null) {
            dismissLaunchBoxMediaPicker()
            return true
        }
        if (state.activeTextEditField != null) {
            dismissGameTextEditSheet()
            return true
        }
        if (state.manageCollectionTarget != null) {
            dismissManageCollectionDialog()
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
        if (state.showQuickSortFilterDialog) {
            dismissQuickSortFilterDialog()
            return true
        }
        if (state.actionMenuGame != null) {
            dismissGameActionMenu()
            return true
        }
        if (state.isInDetailView && state.alphabetBar.isFocused) {
            setAlphabetBarFocused(false)
            haptics.tick()
            return true
        }
        if (state.isInDetailView && state.pulledOutGameId != null) {
            returnPulledOutBoxToShelf()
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

    fun returnPulledOutBoxToShelf() {
        if (_uiState.value.pulledOutGameId != null) {
            _uiState.update { it.copy(pulledOutGameId = null) }
            haptics.tick()
        }
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        onDirectionOrConfirm(command, isRepeat = false)
    }

    override fun onDirectionOrConfirm(command: ControllerCommand, isRepeat: Boolean) {
        val state = _uiState.value
        val activeSwitchPrompt = state.runningEmulatorSwitchPrompt
        if (activeSwitchPrompt != null) {
            handleRunningSwitchPromptCommand(command, activeSwitchPrompt)
            return
        }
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
        if (state.launchBoxPickerGame != null) {
            _launchBoxPickerCommands.tryEmit(command)
            return
        }
        if (state.activeTextEditField != null) {
            handleTextEditModalCommand(command, state)
            return
        }
        if (state.manageCollectionTarget != null) {
            handleManageCollectionCommand(command, state)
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
        if (state.showQuickSortFilterDialog) {
            handleQuickSortFilterCommand(command, state)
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
                ControllerCommand.MOVE_UP -> stepAlphabetLetter(forward = false, pulseBubble = false, strongerDetent = true)
                ControllerCommand.MOVE_DOWN -> stepAlphabetLetter(forward = true, pulseBubble = false, strongerDetent = true)
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.CONFIRM,
                ControllerCommand.BACK -> {
                    setAlphabetBarFocused(false)
                    haptics.tick()
                }
                ControllerCommand.MOVE_RIGHT -> haptics.boundaryThud()
                else -> Unit
            }
            return
        }

        val idx = state.focusedIndex
        val handoff = pendingTouchScrollVisibleIndex
        val isMoveCmd = command == ControllerCommand.MOVE_UP ||
            command == ControllerCommand.MOVE_DOWN ||
            command == ControllerCommand.MOVE_LEFT ||
            command == ControllerCommand.MOVE_RIGHT
        if (isMoveCmd && handoff != null) {
            pendingTouchScrollVisibleIndex = null
            val target = SingleScreenListLogic.resolveFirstVisibleHandoffIndex(
                firstVisibleIndex = handoff,
                currentFocusedIndex = idx,
                totalCount = totalCount
            )
            moveTo(target, totalCount)
            if (command != ControllerCommand.MOVE_RIGHT) {
                return
            }
        }
        pendingTouchScrollVisibleIndex = null
        val isSingleForDetail = dualScreenEngine.state.value.activeMode == ActiveScreenMode.SINGLE_LANDSCAPE
        val activeGamesCfg = resolveActiveGamesConfig(isSingleForDetail, state.selectedConsole?.id)
        if (state.collectionApps.isEmpty() && activeGamesCfg.viewEngine == com.kvn92.arcds.data.model.LibraryViewEngine.BOOKSHELF) {
            if (command == ControllerCommand.CONFIRM) {
                val game = state.gamesInConsole.getOrNull(idx) ?: return
                if (state.isBatchMode) {
                    toggleBatchSelection(game.id)
                    return
                }
                when (com.kvn92.arcds.ui.components.BookshelfLayoutMath.resolveConfirm(game.id, state.pulledOutGameId)) {
                    com.kvn92.arcds.ui.components.BookshelfConfirmActionType.PULL_OUT -> {
                        _uiState.update { it.copy(pulledOutGameId = game.id) }
                        haptics.confirm()
                    }
                    com.kvn92.arcds.ui.components.BookshelfConfirmActionType.LAUNCH -> {
                        _uiState.update { it.copy(pulledOutGameId = null) }
                        activateGame(game)
                    }
                }
                return
            }
            val shelves = com.kvn92.arcds.ui.components.BookshelfLayoutMath.buildShelves(state.gamesInConsole)
            val nextTarget = com.kvn92.arcds.ui.components.BookshelfLayoutMath.navigate(
                shelves = shelves,
                currentGameIndex = idx,
                command = command,
                isPulledOut = state.pulledOutGameId != null
            )
            if (nextTarget != null) {
                if (nextTarget == idx) {
                    haptics.boundaryThud()
                } else {
                    moveTo(nextTarget, totalCount)
                    if (state.pulledOutGameId != null) {
                        val nextGameId = state.gamesInConsole.getOrNull(nextTarget)?.id
                        _uiState.update { it.copy(pulledOutGameId = nextGameId) }
                    }
                }
            }
            return
        }
        if (state.collectionApps.isEmpty() && activeGamesCfg.viewEngine != com.kvn92.arcds.data.model.LibraryViewEngine.LIST && command != ControllerCommand.CONFIRM) {
            val nextTarget = com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath.moveFocus(
                currentIndex = idx,
                totalCount = totalCount,
                command = command,
                config = activeGamesCfg,
                isSingleScreen = isSingleForDetail,
                effectiveColumnsOverride = reportedGamesGridColumns ?: activeGamesCfg.gridDensity.gridColumns(isSingleForDetail)
            )
            if (nextTarget != null) {
                if (nextTarget == idx) haptics.boundaryThud() else moveTo(nextTarget, totalCount)
            }
            return
        }
        when (command) {
            ControllerCommand.MOVE_UP -> {
                val target = SingleScreenListLogic.stepSingleColumnFocus(
                    currentIndex = idx,
                    totalCount = totalCount,
                    delta = -1,
                    allowWrap = !isRepeat
                )
                if (target == idx) haptics.boundaryThud() else moveTo(target, totalCount)
            }
            ControllerCommand.MOVE_DOWN -> {
                val target = SingleScreenListLogic.stepSingleColumnFocus(
                    currentIndex = idx,
                    totalCount = totalCount,
                    delta = +1,
                    allowWrap = !isRepeat
                )
                if (target == idx) haptics.boundaryThud() else moveTo(target, totalCount)
            }
            ControllerCommand.MOVE_LEFT -> Unit
            ControllerCommand.MOVE_RIGHT -> {
                val currentAlphaBar = _uiState.value.alphabetBar
                if (currentAlphaBar.showLetters) {
                    setAlphabetBarFocused(true)
                    haptics.confirm()
                } else {
                    haptics.boundaryThud()
                }
            }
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

    private fun handleTextEditModalCommand(command: ControllerCommand, state: LibraryUiState) {
        val field = state.activeTextEditField ?: return
        val slot = state.textEditFocusedSlot.coerceIn(0, 3)
        when (command) {
            ControllerCommand.MOVE_UP -> {
                val next = 0
                if (next == slot) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(textEditFocusedSlot = next) }
            }
            ControllerCommand.MOVE_DOWN -> {
                val next = if (slot == 0) 3 else slot
                if (next == slot) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(textEditFocusedSlot = next) }
            }
            ControllerCommand.MOVE_LEFT -> {
                val next = if (slot > 1) slot - 1 else slot
                if (next == slot) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(textEditFocusedSlot = next) }
            }
            ControllerCommand.MOVE_RIGHT -> {
                val next = when (slot) {
                    0 -> 1
                    1, 2 -> slot + 1
                    else -> slot
                }
                if (next == slot) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(textEditFocusedSlot = next) }
            }
            ControllerCommand.CONFIRM -> {
                val game = state.actionMenuGame
                when (slot) {
                    0 -> {
                        haptics.confirm()
                        _uiState.update { it.copy(textEditKeyboardPulse = it.textEditKeyboardPulse + 1L) }
                    }
                    1 -> {
                        if (game != null) {
                            when (field) {
                                GameTextEditField.DISPLAY_TITLE -> setGameCustomTitle(game.id, "")
                                GameTextEditField.RA_GAME_ID -> setGameRaIdOverride(game.id, "")
                                GameTextEditField.NOTES -> setGameNotes(game.id, "")
                            }
                        }
                        dismissGameTextEditSheet()
                    }
                    2 -> dismissGameTextEditSheet()
                    3 -> {
                        if (game != null) {
                            when (field) {
                                GameTextEditField.DISPLAY_TITLE -> setGameCustomTitle(game.id, state.textEditDraftValue)
                                GameTextEditField.RA_GAME_ID -> setGameRaIdOverride(game.id, state.textEditDraftValue)
                                GameTextEditField.NOTES -> setGameNotes(game.id, state.textEditDraftValue)
                            }
                        }
                        haptics.confirm()
                        dismissGameTextEditSheet()
                    }
                }
            }
            else -> Unit
        }
    }

    private fun handleCreateCollectionCommand(command: ControllerCommand, state: LibraryUiState) {
        val row = state.createCollectionFocusedRow.coerceIn(0, 3)
        when (command) {
            ControllerCommand.MOVE_UP -> {
                val next = when (row) {
                    3 -> 1
                    else -> (row - 1).coerceAtLeast(0)
                }
                if (next == row) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(createCollectionFocusedRow = next) }
            }
            ControllerCommand.MOVE_DOWN -> {
                val next = when (row) {
                    2, 3 -> row
                    else -> (row + 1).coerceAtMost(2)
                }
                if (next == row) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(createCollectionFocusedRow = next) }
            }
            ControllerCommand.MOVE_LEFT -> {
                when (row) {
                    0 -> cycleCreateCollectionPreset(-1)
                    2 -> {
                        haptics.tick()
                        _uiState.update { it.copy(createCollectionFocusedRow = 3) }
                    }
                    else -> haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_RIGHT -> {
                when (row) {
                    0 -> cycleCreateCollectionPreset(1)
                    3 -> {
                        haptics.tick()
                        _uiState.update { it.copy(createCollectionFocusedRow = 2) }
                    }
                    else -> haptics.boundaryThud()
                }
            }
            ControllerCommand.CONFIRM -> {
                when (row) {
                    0 -> cycleCreateCollectionPreset(1)
                    1 -> {
                        haptics.confirm()
                        _uiState.update { it.copy(createCollectionKeyboardPulse = it.createCollectionKeyboardPulse + 1L) }
                    }
                    2 -> {
                        val fallback = CREATE_COLLECTION_PRESETS.getOrElse(state.createCollectionPresetIndex) { "Favorites+" }
                        createCollection(state.createCollectionDraftName.ifBlank { fallback }, false)
                    }
                    3 -> dismissCreateCollectionDialog()
                }
            }
            else -> Unit
        }
    }

    private fun handleManageCollectionCommand(command: ControllerCommand, state: LibraryUiState) {
        val target = state.manageCollectionTarget ?: return
        val row = state.manageCollectionFocusedRow.coerceIn(0, 3)
        when (command) {
            ControllerCommand.MOVE_UP -> {
                val next = when (row) {
                    3 -> 1
                    else -> (row - 1).coerceAtLeast(0)
                }
                if (next == row) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(manageCollectionFocusedRow = next) }
            }
            ControllerCommand.MOVE_DOWN -> {
                val next = when (row) {
                    2, 3 -> row
                    else -> (row + 1).coerceAtMost(2)
                }
                if (next == row) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(manageCollectionFocusedRow = next) }
            }
            ControllerCommand.MOVE_LEFT -> {
                if (row == 3) {
                    haptics.tick()
                    _uiState.update { it.copy(manageCollectionFocusedRow = 2) }
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_RIGHT -> {
                if (row == 2) {
                    haptics.tick()
                    _uiState.update { it.copy(manageCollectionFocusedRow = 3) }
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.CONFIRM -> {
                when (row) {
                    0 -> {
                        haptics.confirm()
                        _uiState.update { it.copy(manageCollectionKeyboardPulse = it.manageCollectionKeyboardPulse + 1L) }
                    }
                    1 -> renameCustomCollection(target.id, state.manageCollectionDraftName)
                    2 -> {
                        deleteCustomCollection(target.id)
                        dismissManageCollectionDialog()
                    }
                    3 -> dismissManageCollectionDialog()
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
                canCloseRunningEmulator = !state.runningEmulatorForMenuName.isNullOrBlank()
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
            GameQuickDrawerRow.CloseRunningEmulator -> closeRunningEmulatorFromMenu()
            null -> Unit
        }
    }

    private fun activateGameDetailsDrawerRow(index: Int, game: GameItem) {
        when (index) {
            0 -> scrapeArtworkForSingleGame(game)
            1 -> openLaunchBoxMediaPicker(game)
            2 -> requestPickLocalArtwork(game.id, LocalArtSlot.BOX_ART)
            3 -> requestPickLocalArtwork(game.id, LocalArtSlot.HERO_ART)
            4 -> requestPickLocalArtwork(game.id, LocalArtSlot.CLEAR_LOGO)
            5 -> requestPickVideoSnap(game.id)
            6 -> requestPickGuideForGame(game.id)
            7 -> openGameTextEditSheet(GameTextEditField.DISPLAY_TITLE)
            8 -> openGameTextEditSheet(GameTextEditField.RA_GAME_ID)
            9 -> openGameTextEditSheet(GameTextEditField.NOTES)
            10 -> {
                haptics.confirm()
                resetCustomMedia(game.id)
            }
            11 -> {
                haptics.confirm()
                setGameHidden(game.id, !game.isHidden)
            }
        }
    }

    private fun resolveActiveConsoleConfig(isSingleScreen: Boolean) =
        com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.forUserSelection(
            scope = com.kvn92.arcds.data.model.LibraryScreenScope.CONSOLE_SCREEN,
            isSingleScreen = isSingleScreen,
            viewMode = latestConsoleViewMode,
            gridDensity = latestConsoleGridDensity,
            listDensity = latestConsoleListDensity
        )

    @Suppress("UNUSED_PARAMETER")
    private fun resolveActiveGamesConfig(
        isSingleScreen: Boolean,
        consoleId: String?
    ): com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig =
        com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.forUserSelection(
            scope = com.kvn92.arcds.data.model.LibraryScreenScope.GAMES_SCREEN,
            isSingleScreen = isSingleScreen,
            viewMode = latestGamesViewMode,
            gridDensity = latestGamesGridDensity,
            listDensity = latestGamesListDensity,
            bookshelfDensity = latestGamesBookshelfDensity
        )

    private fun handleTopLevelInput(state: LibraryUiState, command: ControllerCommand) {
        val count = state.deckItems.size
        if (count == 0) {
            if (command != ControllerCommand.CONFIRM) haptics.boundaryThud()
            return
        }
        val idx = state.focusedIndex.coerceIn(0, count - 1)
        val isSingleScreen = dualScreenEngine.state.value.activeMode == ActiveScreenMode.SINGLE_LANDSCAPE
        val consoleConfig = resolveActiveConsoleConfig(isSingleScreen)
        if (command == ControllerCommand.CONFIRM) {
            activateDeckItem(idx)
            return
        }
        val target = com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath.moveFocus(
            currentIndex = idx,
            totalCount = count,
            command = command,
            config = consoleConfig,
            isSingleScreen = isSingleScreen,
            effectiveColumnsOverride = reportedConsoleGridColumns ?: consoleConfig.gridDensity.gridColumns(isSingleScreen)
        )
        if (target != null) {
            if (count == 1 || target == idx) {
                haptics.boundaryThud()
            } else {
                moveToDeckItem(target, count)
            }
        }
    }

    private fun switchLandingSection(target: LibraryLandingSection) {
        _uiState.update { current ->
            val safeIdx = if (current.deckItems.isNotEmpty()) {
                current.savedConsoleDeckIndex.coerceIn(0, current.deckItems.lastIndex)
            } else {
                0
            }
            current.copy(
                landingSection = LibraryLandingSection.CONSOLE_DECKS,
                topSectionRow = 1,
                focusedIndex = safeIdx
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun moveToConsoleDeck(target: Int, count: Int) = moveToDeckItem(target, count)

    private fun moveToDeckItem(target: Int, count: Int) {
        if (target !in 0 until count) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            current.copy(
                landingSection = LibraryLandingSection.CONSOLE_DECKS,
                topSectionRow = 1,
                focusedIndex = target,
                savedConsoleDeckIndex = target
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    fun onDeckItemFocused(index: Int) {
        val count = _uiState.value.deckItems.size
        if (count == 0) return
        val wrapped = com.kvn92.arcds.ui.components.VerticalCarouselMath.wrapIndex(index, count)
        if (_uiState.value.focusedIndex == wrapped && _uiState.value.savedConsoleDeckIndex == wrapped) return
        moveToDeckItem(wrapped, count)
    }

    private fun activateDeckItem(index: Int) {
        when (val item = _uiState.value.deckItems.getOrNull(index) ?: return) {
            is LibraryDeckItem.BuiltInFolder -> openSmartCollection(item.kind.smartType)
            is LibraryDeckItem.CustomCollectionFolder -> openCustomCollection(item.collection.id)
            is LibraryDeckItem.ConsoleDeck -> openConsole(item.console.id)
        }
    }

    fun onDeckItemTapped(index: Int) {
        val state = _uiState.value
        if (index !in state.deckItems.indices) return
        _uiState.update {
            it.copy(
                landingSection = LibraryLandingSection.CONSOLE_DECKS,
                topSectionRow = 1,
                focusedIndex = index,
                savedConsoleDeckIndex = index
            )
        }
        activateDeckItem(index)
    }

    fun onDeckItemLongPress(index: Int) {
        val item = _uiState.value.deckItems.getOrNull(index) ?: return
        if (item is LibraryDeckItem.CustomCollectionFolder) {
            _uiState.update {
                it.copy(
                    landingSection = LibraryLandingSection.CONSOLE_DECKS,
                    topSectionRow = 1,
                    focusedIndex = index,
                    savedConsoleDeckIndex = index
                )
            }
            openManageCollectionDialog(item.collection)
        }
    }

    fun reportTouchScrollVisibleIndex(firstVisibleIndex: Int) {
        pendingTouchScrollVisibleIndex = firstVisibleIndex.coerceAtLeast(0)
    }

    fun reportConsoleGridColumns(columns: Int) {
        reportedConsoleGridColumns = columns.takeIf { it > 0 }
    }

    fun reportGamesGridColumns(columns: Int) {
        reportedGamesGridColumns = columns.takeIf { it > 0 }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        onSecondaryAction(command, isRepeat = false)
    }

    override fun onSecondaryAction(command: ControllerCommand, isRepeat: Boolean) {
        val state = _uiState.value
        val switchPrompt = state.runningEmulatorSwitchPrompt
        if (switchPrompt != null) {
            when (command) {
                ControllerCommand.ACTION_X -> confirmKeepRunningAndPlaySwitch()
                ControllerCommand.RIGHT_STICK_UP -> handleRunningSwitchPromptCommand(ControllerCommand.MOVE_UP, switchPrompt)
                ControllerCommand.RIGHT_STICK_DOWN -> handleRunningSwitchPromptCommand(ControllerCommand.MOVE_DOWN, switchPrompt)
                else -> Unit
            }
            return
        }
        val nonRaWarning = state.nonRaLaunchWarning
        if (nonRaWarning != null) {
            when (command) {
                ControllerCommand.ACTION_X -> confirmPlayAnywayNonRa()
                ControllerCommand.ACTION_Y -> toggleNonRaWarningSkipForGame()
                ControllerCommand.RIGHT_STICK_UP -> handleNonRaWarningCommand(ControllerCommand.MOVE_UP, nonRaWarning)
                ControllerCommand.RIGHT_STICK_DOWN -> handleNonRaWarningCommand(ControllerCommand.MOVE_DOWN, nonRaWarning)
                else -> Unit
            }
            return
        }
        val launchErr = state.launchError
        if (launchErr != null) {
            when (command) {
                ControllerCommand.ACTION_X -> changeEmulatorForFailedLaunch()
                ControllerCommand.ACTION_Y -> if (launchErr.canOpenAppDirectly && !launchErr.packageName.isNullOrBlank()) {
                    openFailedEmulatorAppDirectly()
                } else {
                    haptics.boundaryThud()
                }
                ControllerCommand.RIGHT_STICK_UP -> handleLaunchErrorCommand(ControllerCommand.MOVE_UP, launchErr)
                ControllerCommand.RIGHT_STICK_DOWN -> handleLaunchErrorCommand(ControllerCommand.MOVE_DOWN, launchErr)
                else -> Unit
            }
            return
        }
        if (state.launchBoxPickerGame != null) {
            _launchBoxPickerCommands.tryEmit(command)
            return
        }
        val editField = state.activeTextEditField
        if (editField != null) {
            val game = state.actionMenuGame
            when (command) {
                ControllerCommand.ACTION_Y -> {
                    haptics.confirm()
                    _uiState.update { it.copy(textEditKeyboardPulse = it.textEditKeyboardPulse + 1L) }
                }
                ControllerCommand.ACTION_X -> {
                    if (game != null) {
                        when (editField) {
                            GameTextEditField.DISPLAY_TITLE -> setGameCustomTitle(game.id, "")
                            GameTextEditField.RA_GAME_ID -> setGameRaIdOverride(game.id, "")
                            GameTextEditField.NOTES -> setGameNotes(game.id, "")
                        }
                    }
                    haptics.confirm()
                    dismissGameTextEditSheet()
                }
                else -> Unit
            }
            return
        }
        val manageTarget = state.manageCollectionTarget
        if (manageTarget != null) {
            when (command) {
                ControllerCommand.ACTION_Y -> {
                    haptics.confirm()
                    _uiState.update { it.copy(manageCollectionKeyboardPulse = it.manageCollectionKeyboardPulse + 1L) }
                }
                ControllerCommand.ACTION_X -> {
                    haptics.confirm()
                    deleteCustomCollection(manageTarget.id)
                    dismissManageCollectionDialog()
                }
                else -> Unit
            }
            return
        }
        if (state.showCreateCollectionDialog) {
            when (command) {
                ControllerCommand.ACTION_Y -> {
                    haptics.confirm()
                    _uiState.update { it.copy(createCollectionKeyboardPulse = it.createCollectionKeyboardPulse + 1L) }
                }
                else -> Unit
            }
            return
        }
        if (state.discPickerGame != null) {
            return
        }
        if (state.showQuickSortFilterDialog) {
            when (command) {
                ControllerCommand.RIGHT_STICK_UP -> handleQuickSortFilterCommand(ControllerCommand.MOVE_UP, state)
                ControllerCommand.RIGHT_STICK_DOWN -> handleQuickSortFilterCommand(ControllerCommand.MOVE_DOWN, state)
                ControllerCommand.RIGHT_STICK_LEFT -> handleQuickSortFilterCommand(ControllerCommand.MOVE_LEFT, state)
                ControllerCommand.RIGHT_STICK_RIGHT -> handleQuickSortFilterCommand(ControllerCommand.MOVE_RIGHT, state)
                ControllerCommand.ACTION_Y -> {
                    dismissQuickSortFilterDialog()
                    coordinator.requestOpenSearch()
                }
                else -> Unit
            }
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
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP, isRepeat)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN, isRepeat)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT, isRepeat)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT, isRepeat)
            ControllerCommand.PREV_HUB -> {
                if (state.isInDetailView) {
                    handleDetailTrigger(state, forward = false)
                } else if (state.deckItems.size > 1) {
                    val isSingleScreen = dualScreenEngine.state.value.activeMode == ActiveScreenMode.SINGLE_LANDSCAPE
                    val infiniteLoop = if (isSingleScreen) {
                        latestSingleScreenCarouselInfiniteLoop
                    } else {
                        latestDualScreenCarouselInfiniteLoop
                    }
                    val reverseScroll = if (isSingleScreen) {
                        latestSingleScreenCarouselReverseScroll
                    } else {
                        latestDualScreenCarouselReverseScroll
                    }
                    val target = com.kvn92.arcds.ui.components.CarouselDynamicMath.stepIndex(
                        currentIndex = state.focusedIndex,
                        delta = -4,
                        count = state.deckItems.size,
                        infiniteLoop = infiniteLoop,
                        reverseScroll = reverseScroll
                    )
                    if (target == state.focusedIndex) {
                        haptics.boundaryThud()
                    } else {
                        moveToDeckItem(target, state.deckItems.size)
                    }
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.NEXT_HUB -> {
                if (state.isInDetailView) {
                    handleDetailTrigger(state, forward = true)
                } else if (state.deckItems.size > 1) {
                    val isSingleScreen = dualScreenEngine.state.value.activeMode == ActiveScreenMode.SINGLE_LANDSCAPE
                    val infiniteLoop = if (isSingleScreen) {
                        latestSingleScreenCarouselInfiniteLoop
                    } else {
                        latestDualScreenCarouselInfiniteLoop
                    }
                    val reverseScroll = if (isSingleScreen) {
                        latestSingleScreenCarouselReverseScroll
                    } else {
                        latestDualScreenCarouselReverseScroll
                    }
                    val target = com.kvn92.arcds.ui.components.CarouselDynamicMath.stepIndex(
                        currentIndex = state.focusedIndex,
                        delta = 4,
                        count = state.deckItems.size,
                        infiniteLoop = infiniteLoop,
                        reverseScroll = reverseScroll
                    )
                    if (target == state.focusedIndex) {
                        haptics.boundaryThud()
                    } else {
                        moveToDeckItem(target, state.deckItems.size)
                    }
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.ACTION_X,
            ControllerCommand.HOLD_ACTION_X -> {
                if (!state.isInDetailView) {
                    val item = state.deckItems.getOrNull(state.focusedIndex) ?: return
                    if (item is LibraryDeckItem.CustomCollectionFolder) {
                        openManageCollectionDialog(item.collection)
                    } else {
                        activateDeckItem(state.focusedIndex)
                    }
                } else {
                    val game = state.gamesInConsole.getOrNull(state.focusedIndex) ?: return
                    openGameActionMenu(game)
                }
            }
            ControllerCommand.HOLD_ACTION_Y -> {
                if (state.isInDetailView) {
                    val game = state.gamesInConsole.getOrNull(state.focusedIndex)
                    if (game != null) {
                        toggleFavorite(game)
                    } else {
                        haptics.boundaryThud()
                    }
                } else {
                    haptics.boundaryThud()
                }
            }
            else -> Unit
        }
    }

    fun openQuickSortFilterDialog() {
        if (!_uiState.value.isInDetailView) return
        haptics.confirm()
        _uiState.update {
            it.copy(
                showQuickSortFilterDialog = true,
                quickSortFilterFocusIndex = 0
            )
        }
    }

    fun dismissQuickSortFilterDialog() {
        if (!_uiState.value.showQuickSortFilterDialog) return
        haptics.back()
        _uiState.update { it.copy(showQuickSortFilterDialog = false) }
    }

    fun resetSortAndFilter() {
        setSortOption(LibrarySortOption.TITLE_ASC)
        setFilterOption(LibraryFilterOption.ALL)
        coordinator.postMessage("Sort & Filter reset to A–Z • All")
    }

    private fun stepLibrarySort(delta: Int) {
        val values = LibrarySortOption.optionsFor(_uiState.value.isMultiConsoleFolder)
        val currentIdx = values.indexOf(_uiState.value.sortOption).coerceAtLeast(0)
        val next = values[(currentIdx + delta + values.size) % values.size]
        setSortOption(next)
    }

    private fun stepLibraryFilter(delta: Int) {
        val values = LibraryFilterOption.LOCAL_LIBRARY_OPTIONS
        val currentIdx = values.indexOf(_uiState.value.filterOption).coerceAtLeast(0)
        val next = values[(currentIdx + delta + values.size) % values.size]
        setFilterOption(next)
    }

    private fun handleQuickSortFilterCommand(command: ControllerCommand, state: LibraryUiState) {
        val rowCount = 4
        val idx = state.quickSortFilterFocusIndex.coerceIn(0, rowCount - 1)
        when (command) {
            ControllerCommand.MOVE_UP -> {
                if (idx <= 0) {
                    haptics.boundaryThud()
                } else {
                    haptics.tick()
                    _uiState.update { it.copy(quickSortFilterFocusIndex = idx - 1) }
                }
            }
            ControllerCommand.MOVE_DOWN -> {
                if (idx >= rowCount - 1) {
                    haptics.boundaryThud()
                } else {
                    haptics.tick()
                    _uiState.update { it.copy(quickSortFilterFocusIndex = idx + 1) }
                }
            }
            ControllerCommand.MOVE_LEFT -> when (idx) {
                0 -> stepLibrarySort(-1)
                1 -> stepLibraryFilter(-1)
                else -> haptics.boundaryThud()
            }
            ControllerCommand.MOVE_RIGHT -> when (idx) {
                0 -> stepLibrarySort(1)
                1 -> stepLibraryFilter(1)
                else -> haptics.boundaryThud()
            }
            ControllerCommand.CONFIRM -> when (idx) {
                0 -> stepLibrarySort(1)
                1 -> stepLibraryFilter(1)
                2 -> {
                    dismissQuickSortFilterDialog()
                    coordinator.requestOpenSearch()
                }
                else -> {
                    resetSortAndFilter()
                    dismissQuickSortFilterDialog()
                }
            }
            ControllerCommand.BACK -> dismissQuickSortFilterDialog()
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
        val effectiveSort = if (_uiState.value.sortOption == LibrarySortOption.CONSOLE) {
            LibrarySortOption.TITLE_ASC
        } else {
            _uiState.value.sortOption
        }
        val (games, _) = computeDetailItems(
            selectedConsole = console,
            selectedSmart = null,
            selectedCustom = null,
            games = allGames,
            sort = effectiveSort,
            filter = _uiState.value.filterOption
        )
        _uiState.update {
            it.copy(
                selectedConsole = console,
                selectedSmartCollection = null,
                selectedCustomCollection = null,
                sortOption = effectiveSort,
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
                    sort = effectiveSort,
                    isBarFocused = false,
                    pulseToken = it.alphabetBar.jumpPulseToken
                )
            )
        }
        haptics.confirm()
        publishCurrentFocus()
    }

    fun openSmartCollection(type: SmartCollectionType) {
        returnLandingSection = LibraryLandingSection.CONSOLE_DECKS
        val targetSort = if (type == SmartCollectionType.RECENTLY_PLAYED) {
            LibrarySortOption.RECENTLY_PLAYED
        } else {
            LibrarySortOption.TITLE_ASC
        }
        val (games, _) = computeDetailItems(
            selectedConsole = null,
            selectedSmart = type,
            selectedCustom = null,
            games = allGames,
            sort = targetSort,
            filter = LibraryFilterOption.ALL
        )
        _uiState.update {
            it.copy(
                selectedConsole = null,
                selectedSmartCollection = type,
                selectedCustomCollection = null,
                gamesInConsole = games,
                collectionApps = emptyList(),
                sortOption = targetSort,
                filterOption = LibraryFilterOption.ALL,
                isBatchMode = false,
                selectedBatchGameIds = emptySet(),
                focusedIndex = 0,
                alphabetBar = buildDetailAlphabetBar(
                    games = games,
                    apps = emptyList(),
                    focusedIndex = 0,
                    sort = targetSort,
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
        returnLandingSection = LibraryLandingSection.CONSOLE_DECKS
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
        val targetDeckId = when {
            current.selectedConsole != null -> "console:${current.selectedConsole.id}"
            current.selectedSmartCollection != null -> "builtin:${current.selectedSmartCollection.id}"
            current.selectedCustomCollection != null -> "collection:${current.selectedCustomCollection.id}"
            else -> null
        }
        val matchedIndex = targetDeckId?.let { id ->
            current.deckItems.indexOfFirst { it.id == id }
        } ?: -1
        val restoredDeckIndex = when {
            matchedIndex >= 0 -> matchedIndex
            current.deckItems.isNotEmpty() -> current.savedConsoleDeckIndex.coerceIn(0, current.deckItems.lastIndex)
            else -> 0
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
                landingSection = LibraryLandingSection.CONSOLE_DECKS,
                topSectionRow = 1,
                savedConsoleDeckIndex = restoredDeckIndex,
                focusedIndex = restoredDeckIndex,
                pulledOutGameId = null,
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

    fun cycleSort(forward: Boolean = true) {
        val values = LibrarySortOption.optionsFor(_uiState.value.isMultiConsoleFolder)
        val currentIdx = values.indexOf(_uiState.value.sortOption).coerceAtLeast(0)
        val next = if (forward) {
            values[(currentIdx + 1) % values.size]
        } else {
            values[(currentIdx - 1 + values.size) % values.size]
        }
        setSortOption(next)
        coordinator.postMessage("Sort: ${next.label}")
    }

    fun setFilterOption(filter: LibraryFilterOption) {
        _uiState.update { it.copy(filterOption = filter, focusedIndex = 0, alphabetBar = it.alphabetBar.copy(isFocused = false)) }
        haptics.tick()
        recomputeDetailAndPublish()
    }

    fun cycleFilter() {
        val values = LibraryFilterOption.LOCAL_LIBRARY_OPTIONS
        val currentIdx = values.indexOf(_uiState.value.filterOption).takeIf { it >= 0 } ?: 0
        val next = values[(currentIdx + 1) % values.size]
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
                    val latest = withContext(Dispatchers.IO) { gameDao.getById(id)?.toModel() }
                        ?: allGames.firstOrNull { it.id == id }
                        ?: return@scrapeMissingForGames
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
                        rating = merged.rating,
                        videoPreviewUrl = merged.videoPreviewUrl,
                        metacriticScore = merged.metacriticScore,
                        box3dArtUrl = merged.box3dArtUrl,
                        spineArtUrl = merged.spineArtUrl,
                        boxBackArtUrl = merged.boxBackArtUrl,
                        boxFullArtUrl = merged.boxFullArtUrl,
                        cartDiscArtUrl = merged.cartDiscArtUrl,
                        titleScreenUrl = merged.titleScreenUrl,
                        bannerArtUrl = merged.bannerArtUrl,
                        launchboxDbId = merged.launchboxDbId
                    )
                    detailHydrationCache.invalidate(id)
                }
            )
            coordinator.postMessage(
                "Artwork scraped (${summary.updated}/${summary.processed} updated" +
                    if (summary.skippedCustom > 0) ", ${summary.skippedCustom} custom kept)." else ")."
            )
        }
    }

    fun openGameActionMenu(game: GameItem) {
        val cachedHydrated = detailHydrationCache.get(game.id)
        val initialGame = LargeLibraryRamOptimizer.mergeHydratedDetail(game, cachedHydrated)
        val (emuOptions, cores) = buildMenuEmulatorOptions(initialGame)
        _uiState.update {
            it.copy(
                actionMenuGame = initialGame,
                actionDrawerTab = ActionDrawerTab.QUICK,
                actionDrawerFocusedIndex = 0,
                activeTextEditField = null,
                availableEmulatorOptionsForMenu = emuOptions,
                availableRetroArchCoresForMenu = cores,
                alphabetBar = it.alphabetBar.copy(isFocused = false)
            )
        }
        haptics.panelSlide(opening = true)
        if (cachedHydrated == null) {
            viewModelScope.launch {
                val full = withContext(Dispatchers.IO) { gameDao.getById(game.id)?.toModel() }
                if (full != null) {
                    detailHydrationCache.put(full)
                    _uiState.update { current ->
                        if (current.actionMenuGame?.id == game.id) {
                            current.copy(
                                actionMenuGame = LargeLibraryRamOptimizer.mergeHydratedDetail(
                                    current.actionMenuGame,
                                    full
                                )
                            )
                        } else {
                            current
                        }
                    }
                }
            }
        }
        shizukuController?.let { controller ->
            viewModelScope.launch {
                controller.refreshTrackedEmulatorAliveState()
            }
        }
    }

    fun closeRunningEmulatorFromMenu() {
        val controller = shizukuController ?: return
        haptics.confirm()
        dismissGameActionMenu()
        viewModelScope.launch {
            val closed = controller.manualCloseTrackedEmulator()
            if (closed) {
                playSessionTracker.finishActiveSessionIfAny()
            }
        }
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
        val game = _uiState.value.actionMenuGame
        val initialDraft = when (field) {
            GameTextEditField.DISPLAY_TITLE -> (game?.customTitle ?: game?.title).orEmpty()
            GameTextEditField.RA_GAME_ID -> game?.raGameIdOverride.orEmpty()
            GameTextEditField.NOTES -> game?.notes.orEmpty()
        }
        _uiState.update {
            it.copy(
                activeTextEditField = field,
                textEditDraftValue = initialDraft,
                textEditFocusedSlot = 0,
                textEditKeyboardPulse = 0L
            )
        }
        haptics.confirm()
    }

    fun dismissGameTextEditSheet() {
        _uiState.update {
            it.copy(
                activeTextEditField = null,
                textEditDraftValue = "",
                textEditFocusedSlot = 0,
                textEditKeyboardPulse = 0L
            )
        }
    }

    fun setGameTextEditDraft(value: String) {
        _uiState.update { it.copy(textEditDraftValue = value) }
    }

    fun onTextEditKeyboardDone() {
        _uiState.update { it.copy(textEditFocusedSlot = 3) }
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
                createCollectionDraftName = CREATE_COLLECTION_PRESETS.first(),
                createCollectionKeyboardPulse = 0L,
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
                createCollectionFocusedRow = 0,
                createCollectionKeyboardPulse = 0L
            )
        }
        if (wasOpen) haptics.panelSlide(opening = false)
    }

    fun cycleCreateCollectionPreset(delta: Int) {
        val size = CREATE_COLLECTION_PRESETS.size
        if (size == 0) return
        _uiState.update { state ->
            val next = ((state.createCollectionPresetIndex + delta) % size + size) % size
            state.copy(
                createCollectionPresetIndex = next,
                createCollectionDraftName = CREATE_COLLECTION_PRESETS[next]
            )
        }
        haptics.tick()
    }

    fun setCreateCollectionDraftName(name: String) {
        _uiState.update { it.copy(createCollectionDraftName = name) }
    }

    fun onCreateCollectionKeyboardDone() {
        _uiState.update { it.copy(createCollectionFocusedRow = 2) }
    }

    fun openManageCollectionDialog(collection: GameCollection) {
        _uiState.update {
            it.copy(
                manageCollectionTarget = collection,
                manageCollectionDraftName = collection.name,
                manageCollectionFocusedRow = 0,
                manageCollectionKeyboardPulse = 0L,
                alphabetBar = it.alphabetBar.copy(isFocused = false)
            )
        }
        haptics.panelSlide(opening = true)
    }

    fun dismissManageCollectionDialog() {
        val wasOpen = _uiState.value.manageCollectionTarget != null
        _uiState.update {
            it.copy(
                manageCollectionTarget = null,
                manageCollectionFocusedRow = 0,
                manageCollectionKeyboardPulse = 0L
            )
        }
        if (wasOpen) haptics.panelSlide(opening = false)
    }

    fun setManageCollectionDraftName(name: String) {
        _uiState.update { it.copy(manageCollectionDraftName = name) }
    }

    fun onManageCollectionKeyboardDone() {
        _uiState.update { it.copy(manageCollectionFocusedRow = 1) }
    }

    fun renameCustomCollection(collectionId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        dismissManageCollectionDialog()
        viewModelScope.launch {
            collectionDao.renameCollection(collectionId, trimmed)
            coordinator.postMessage("Renamed collection to '$trimmed'.")
        }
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
            detailHydrationCache.invalidate(gameId)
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
            detailHydrationCache.invalidate(gameId)
            coordinator.postMessage("Attached local guide/manual.")
        }
    }

    fun requestPickLocalArtwork(gameId: String, slot: LocalArtSlot) {
        _effects.tryEmit(LibraryUiEffect.LaunchLocalImagePicker(gameId, slot))
    }

    fun importLocalArtworkFromProvider(
        gameId: String,
        slot: LocalArtSlot,
        openStream: () -> InputStream?
    ) {
        viewModelScope.launch {
            val stream = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { openStream() }.getOrNull()
            }
            if (stream == null) {
                coordinator.postMessage("Could not open selected image.")
                return@launch
            }
            importLocalArtwork(gameId, slot, stream)
        }
    }

    fun importLocalArtwork(gameId: String, slot: LocalArtSlot, inputStream: InputStream?) {
        if (inputStream == null) return
        viewModelScope.launch {
            val game = gameDao.getById(gameId) ?: return@launch
            val esdeSystem = com.kvn92.arcds.core.system.EsdeNaming.systemFolderForConsoleId(game.consoleId)
            val romStem = com.kvn92.arcds.core.system.EsdeNaming.extractRomStem(game.romUri, game.title)
            val cacheKey = com.kvn92.arcds.core.system.EsdeNaming.customMediaCacheKey(
                mediaType = slot.esdeMediaType,
                esdeSystem = esdeSystem,
                romStem = romStem
            )
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    inputStream.use { stream ->
                        artworkDiskCache.importFromStream(cacheKey, stream)
                    }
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
                detailHydrationCache.invalidate(gameId)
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
            detailHydrationCache.invalidate(gameId)
            coordinator.postMessage("Attached preview video snap.")
        }
    }

    fun resetCustomMedia(gameId: String) {
        viewModelScope.launch {
            val game = gameDao.getById(gameId) ?: return@launch
            val esdeSystem = com.kvn92.arcds.core.system.EsdeNaming.systemFolderForConsoleId(game.consoleId)
            val romStem = com.kvn92.arcds.core.system.EsdeNaming.extractRomStem(game.romUri, game.title)
            LocalArtSlot.entries.forEach { slot ->
                artworkDiskCache.deleteKey(
                    com.kvn92.arcds.core.system.EsdeNaming.customMediaCacheKey(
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
            detailHydrationCache.invalidate(gameId)
            coordinator.postMessage("Reset custom artwork and video snap.")
        }
    }

    fun selectDetailIndex(index: Int) {
        val state = _uiState.value
        val totalCount = state.gamesInConsole.size + state.collectionApps.size
        if (index !in 0 until totalCount) return
        pendingTouchScrollVisibleIndex = null
        val focusedTitle = state.gamesInConsole.getOrNull(index)?.displayTitle
            ?: state.collectionApps.getOrNull(index - state.gamesInConsole.size)?.shortcut?.label
        _uiState.update { current ->
            current.copy(
                focusedIndex = index,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = focusedTitle,
                    focusedIndex = index,
                    totalCount = totalCount,
                    isBarFocused = false
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    fun activateDetailIndex(index: Int) {
        pendingTouchScrollVisibleIndex = null
        val state = _uiState.value
        if (index < state.gamesInConsole.size) {
            onGameTapped(index)
        } else {
            onCollectionAppTapped(index - state.gamesInConsole.size)
        }
    }

    fun onDetailItemLongPress(index: Int) {
        pendingTouchScrollVisibleIndex = null
        val state = _uiState.value
        val game = state.gamesInConsole.getOrNull(index)
        if (game != null) {
            selectDetailIndex(index)
            openGameActionMenu(game)
            return
        }
        val app = state.collectionApps.getOrNull(index - state.gamesInConsole.size) ?: return
        selectDetailIndex(index)
        coordinator.postMessage("Manage ${app.shortcut.label} from the Apps hub.")
    }

    fun onGameTapped(index: Int) {
        pendingTouchScrollVisibleIndex = null
        val state = _uiState.value
        val game = state.gamesInConsole.getOrNull(index) ?: return
        _uiState.update { current ->
            val totalCount = current.gamesInConsole.size + current.collectionApps.size
            current.copy(
                focusedIndex = index,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = game.displayTitle,
                    focusedIndex = index,
                    totalCount = totalCount,
                    isBarFocused = false
                )
            )
        }
        publishCurrentFocus()
        if (state.isBatchMode) {
            toggleBatchSelection(game.id)
        } else if (state.collectionApps.isEmpty() && latestGamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF) {
            when (com.kvn92.arcds.ui.components.BookshelfLayoutMath.resolveConfirm(game.id, state.pulledOutGameId)) {
                com.kvn92.arcds.ui.components.BookshelfConfirmActionType.PULL_OUT -> {
                    _uiState.update { it.copy(pulledOutGameId = game.id) }
                    haptics.confirm()
                }
                com.kvn92.arcds.ui.components.BookshelfConfirmActionType.LAUNCH -> {
                    _uiState.update { it.copy(pulledOutGameId = null) }
                    activateGame(game)
                }
            }
        } else {
            activateGame(game)
        }
    }

    fun onCollectionAppTapped(index: Int) {
        pendingTouchScrollVisibleIndex = null
        val state = _uiState.value
        val app = state.collectionApps.getOrNull(index) ?: return
        val targetIdx = state.gamesInConsole.size + index
        _uiState.update { current ->
            val totalCount = current.gamesInConsole.size + current.collectionApps.size
            current.copy(
                focusedIndex = targetIdx,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = app.shortcut.label,
                    focusedIndex = targetIdx,
                    totalCount = totalCount,
                    isBarFocused = false
                )
            )
        }
        publishCurrentFocus()
        launchAndroidApp(app.shortcut.packageName, app.shortcut.activityName)
    }

    /**
     * Launches a downloaded RomM cloud game immediately; if the downloaded ROM is not yet
     * present in the local Room game catalog, auto-indexes it on the spot and launches.
     */
    fun launchOrIndexRommDownload(cloudGame: GameItem, queueItem: DownloadQueueItem?) {
        viewModelScope.launch {
            val allLocal = gameDao.getAllOnce()
                .map { it.toModel() }
                .filter {
                    !it.id.startsWith("romm_") &&
                        it.romUri?.startsWith("romm://") != true &&
                        it.storageSource != GameStorageSource.CLOUD
                }

            val rommRef = RommJsonParser.parseCloudRomUri(cloudGame.romUri)
            val folderSlug = consoleCatalog.esdeFolderForConsoleId(cloudGame.consoleId)
            val expectedLocalId = rommRef?.second?.let { fileName ->
                RomFilenameParser.stableGameId(cloudGame.consoleId, "$folderSlug/$fileName")
            }
            val downloadedUri = queueItem?.downloadedUri?.takeIf { it.isNotBlank() }

            val matchedLocal = allLocal.firstOrNull { local ->
                (downloadedUri != null && local.romUri == downloadedUri) ||
                    (expectedLocalId != null && local.id == expectedLocalId)
            } ?: allLocal.firstOrNull { local ->
                local.consoleId == cloudGame.consoleId &&
                    local.displayTitle.equals(cloudGame.displayTitle, ignoreCase = true)
            }

            if (matchedLocal != null) {
                activateOrPickDisc(matchedLocal)
                return@launch
            }

            if (downloadedUri != null) {
                val targetId = expectedLocalId ?: "local_${cloudGame.id.removePrefix("romm_")}"
                val newEntity = GameEntity(
                    id = targetId,
                    consoleId = cloudGame.consoleId,
                    title = cloudGame.title,
                    romUri = downloadedUri,
                    boxArtUrl = cloudGame.boxArtUrl,
                    heroArtUrl = cloudGame.heroArtUrl,
                    description = cloudGame.description.takeIf { !it.startsWith("Hosted on RomM") }.orEmpty(),
                    releaseYear = cloudGame.releaseYear,
                    lastPlayedEpochMs = null,
                    playTimeMinutes = 0,
                    isFavorite = false,
                    customTitle = null,
                    isHidden = false,
                    overrideEmulatorProfileId = null,
                    overrideRetroArchCore = null,
                    discUrisJson = "[]",
                    raGameIdOverride = null,
                    guideUriOverride = null,
                    guideBookmarkPage = 0,
                    notes = "",
                    clearLogoUrl = cloudGame.clearLogoUrl,
                    screenshotUrl = cloudGame.screenshotUrl,
                    videoUriOverride = null,
                    videoPreviewUrl = cloudGame.videoPreviewUrl,
                    storageSource = queueItem?.storageSource ?: GameStorageSource.INTERNAL,
                    isStorageOffline = false,
                    romMd5Hash = null,
                    developer = cloudGame.developer,
                    publisher = cloudGame.publisher,
                    genre = cloudGame.genre,
                    players = cloudGame.players,
                    rating = cloudGame.rating,
                    metacriticScore = cloudGame.metacriticScore,
                    playStatus = GamePlayStatus.NONE.name
                )
                gameDao.upsertAll(listOf(newEntity))
                activateOrPickDisc(newEntity.toModel())
            } else {
                coordinator.postMessage("Local file for ${cloudGame.displayTitle} not found yet. Try rescanning in Settings.")
            }
        }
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
        if (com.kvn92.arcds.data.model.StressTestSafetyGuard.shouldBlock("library_launch_menu:${game.displayTitle}")) {
            return
        }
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
            val fullGame = withContext(Dispatchers.IO) { gameDao.getById(game.id)?.toModel() } ?: game
            val cfg = _uiState.value.launchBoxConfig
            val indexer = artworkScraper.launchBoxIndexer
            if (indexer != null && cfg.autoSyncCatalog &&
                (!indexer.hasShard(fullGame.consoleId) || (cfg.videoPreview && !indexer.isSchemaCurrent()))
            ) {
                coordinator.postMessage("Syncing LaunchBox catalog for ${fullGame.consoleId.uppercase()}...")
                artworkScraper.syncLaunchBoxCatalog(
                    targetConsoleIds = setOf(fullGame.consoleId),
                    reportToQueueState = true
                )
            }
            val res = artworkScraper.syncExtendedArtworkForGame(fullGame, forceRefresh = false)
            val merged = res.mergeOnto(fullGame)
            val changed = merged != fullGame
            if (changed) {
                gameDao.updateScrapedArtworkAndMetadata(
                    gameId = fullGame.id,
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
                    rating = merged.rating,
                    videoPreviewUrl = merged.videoPreviewUrl,
                    metacriticScore = merged.metacriticScore,
                    box3dArtUrl = merged.box3dArtUrl,
                    spineArtUrl = merged.spineArtUrl,
                    boxBackArtUrl = merged.boxBackArtUrl,
                    boxFullArtUrl = merged.boxFullArtUrl,
                    cartDiscArtUrl = merged.cartDiscArtUrl,
                    titleScreenUrl = merged.titleScreenUrl,
                    bannerArtUrl = merged.bannerArtUrl,
                    launchboxDbId = merged.launchboxDbId
                )
                detailHydrationCache.invalidate(fullGame.id)
                scheduleHydrateFocusedGame(fullGame.id)
                val hasAny = merged.boxArtUrl != null || merged.heroArtUrl != null ||
                    merged.clearLogoUrl != null || merged.screenshotUrl != null ||
                    merged.videoPreviewUrl != null ||
                    merged.developer != null || merged.genre != null || merged.rating != null
                coordinator.postMessage(
                    if (hasAny) "Saved artwork & details for ${fullGame.displayTitle}."
                    else "No artwork found for ${fullGame.displayTitle}."
                )
            } else if (res.boxArtUrl != null || res.heroArtUrl != null || res.screenshotUrl != null || res.videoPreviewUrl != null) {
                coordinator.postMessage("Artwork and details are already saved for ${fullGame.displayTitle}.")
            } else {
                coordinator.postMessage("No artwork found for ${fullGame.displayTitle}.")
            }
        }
    }

    fun openLaunchBoxMediaPicker(game: GameItem) {
        haptics.confirm()
        _uiState.update {
            it.copy(
                launchBoxPickerGame = game,
                launchBoxPickerCandidates = emptyList(),
                isLaunchBoxPickerLoading = true,
                launchBoxPickerStatus = "Searching local LaunchBox catalog..."
            )
        }
        viewModelScope.launch {
            val candidates = artworkScraper.searchLaunchBoxCandidates(
                consoleId = game.consoleId,
                title = game.title,
                limit = 12
            )
            _uiState.update { current ->
                if (current.launchBoxPickerGame?.id != game.id) current
                else current.copy(
                    launchBoxPickerCandidates = candidates,
                    isLaunchBoxPickerLoading = false,
                    launchBoxPickerStatus = if (candidates.isEmpty()) {
                        "No local LaunchBox match for ${game.displayTitle}. Tap Sync to download Metadata.zip."
                    } else {
                        "${candidates.size} match(es) found."
                    }
                )
            }
        }
    }

    fun dismissLaunchBoxMediaPicker() {
        if (_uiState.value.launchBoxPickerGame == null) return
        haptics.back()
        _uiState.update {
            it.copy(
                launchBoxPickerGame = null,
                launchBoxPickerCandidates = emptyList(),
                isLaunchBoxPickerLoading = false,
                launchBoxPickerStatus = ""
            )
        }
    }

    fun syncLaunchBoxForPicker(game: GameItem) {
        haptics.confirm()
        _uiState.update {
            it.copy(
                isLaunchBoxPickerLoading = true,
                launchBoxPickerStatus = "Downloading LaunchBox Metadata.zip..."
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val activeConsoles = runCatching {
                gameDao.getLocalCatalogSlimOnce().map { it.consoleId }.toSet()
            }.getOrDefault(emptySet()) + game.consoleId
            val syncRes = artworkScraper.syncLaunchBoxCatalog(
                targetConsoleIds = activeConsoles,
                reportToQueueState = true
            )
            if (syncRes.isSuccess) {
                val candidates = artworkScraper.searchLaunchBoxCandidates(
                    consoleId = game.consoleId,
                    title = game.title,
                    limit = 12
                )
                _uiState.update { current ->
                    if (current.launchBoxPickerGame?.id != game.id) current
                    else current.copy(
                        launchBoxPickerCandidates = candidates,
                        isLaunchBoxPickerLoading = false,
                        launchBoxPickerStatus = if (candidates.isEmpty()) {
                            "Synced, but no match found for ${game.displayTitle}."
                        } else {
                            "${candidates.size} match(es) found."
                        }
                    )
                }
            } else {
                _uiState.update { current ->
                    if (current.launchBoxPickerGame?.id != game.id) current
                    else current.copy(
                        isLaunchBoxPickerLoading = false,
                        launchBoxPickerStatus = syncRes.exceptionOrNull()?.message ?: "LaunchBox sync failed."
                    )
                }
            }
        }
    }

    fun applyLaunchBoxSingleSlot(
        game: GameItem,
        slot: com.kvn92.arcds.data.model.LaunchBoxMediaSlot,
        remoteUrl: String,
        dbId: Int
    ) {
        haptics.confirm()
        coordinator.postMessage("Caching ${slot.label} for ${game.displayTitle}...")
        viewModelScope.launch {
            val fullGame = withContext(Dispatchers.IO) { gameDao.getById(game.id)?.toModel() } ?: game
            val localUri = artworkScraper.cacheLaunchBoxImageUrl(fullGame, slot, remoteUrl) ?: remoteUrl
            var nextBack = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_BACK) localUri else fullGame.boxBackArtUrl
            var nextSpine = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_SPINE) localUri else fullGame.spineArtUrl
            if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_FULL && _uiState.value.launchBoxConfig.boxFullWrapAutoSlice) {
                val (slicedBack, slicedSpine) = artworkScraper.sliceFullWrapIfPossible(
                    game = fullGame,
                    fullWrapUri = localUri,
                    needBack = nextBack.isNullOrBlank(),
                    needSpine = nextSpine.isNullOrBlank()
                )
                if (!slicedBack.isNullOrBlank()) nextBack = slicedBack
                if (!slicedSpine.isNullOrBlank()) nextSpine = slicedSpine
            }
            gameDao.updateScrapedArtworkAndMetadata(
                gameId = fullGame.id,
                boxArtUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_FRONT) localUri else fullGame.boxArtUrl,
                heroArtUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.HERO_BG) localUri else fullGame.heroArtUrl,
                clearLogoUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.CLEAR_LOGO) localUri else fullGame.clearLogoUrl,
                screenshotUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.SCREENSHOT) localUri else fullGame.screenshotUrl,
                description = fullGame.description,
                releaseYear = fullGame.releaseYear,
                developer = fullGame.developer,
                publisher = fullGame.publisher,
                genre = fullGame.genre,
                players = fullGame.players,
                rating = fullGame.rating,
                videoPreviewUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.VIDEO_PREVIEW) localUri else fullGame.videoPreviewUrl,
                metacriticScore = fullGame.metacriticScore,
                box3dArtUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_3D) localUri else fullGame.box3dArtUrl,
                spineArtUrl = nextSpine,
                boxBackArtUrl = nextBack,
                boxFullArtUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_FULL) localUri else fullGame.boxFullArtUrl,
                cartDiscArtUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.CART_DISC) localUri else fullGame.cartDiscArtUrl,
                titleScreenUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.TITLE_SCREEN) localUri else fullGame.titleScreenUrl,
                bannerArtUrl = if (slot == com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BANNER) localUri else fullGame.bannerArtUrl,
                launchboxDbId = dbId
            )
            detailHydrationCache.invalidate(fullGame.id)
            scheduleHydrateFocusedGame(fullGame.id)
            coordinator.postMessage("Saved ${slot.label} for ${fullGame.displayTitle}.")
        }
    }

    fun applyLaunchBoxAllMedia(
        game: GameItem,
        resolved: com.kvn92.arcds.data.model.LaunchBoxResolvedMedia
    ) {
        haptics.confirm()
        coordinator.postMessage("Downloading LaunchBox media pack for ${game.displayTitle}...")
        viewModelScope.launch {
            val fullGame = withContext(Dispatchers.IO) { gameDao.getById(game.id)?.toModel() } ?: game
            suspend fun grab(slot: com.kvn92.arcds.data.model.LaunchBoxMediaSlot, url: String?, current: String?): String? {
                if (url.isNullOrBlank()) return current
                return artworkScraper.cacheLaunchBoxImageUrl(fullGame, slot, url) ?: url
            }
            val boxFront = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_FRONT, resolved.boxFrontUrl, fullGame.boxArtUrl)
            var boxBack = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_BACK, resolved.boxBackUrl, fullGame.boxBackArtUrl)
            var boxSpine = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_SPINE, resolved.boxSpineUrl, fullGame.spineArtUrl)
            val boxFull = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_FULL, resolved.boxFullUrl, fullGame.boxFullArtUrl)
            if (!boxFull.isNullOrBlank() && _uiState.value.launchBoxConfig.boxFullWrapAutoSlice &&
                (boxBack.isNullOrBlank() || boxSpine.isNullOrBlank())
            ) {
                val (slicedBack, slicedSpine) = artworkScraper.sliceFullWrapIfPossible(
                    game = fullGame,
                    fullWrapUri = boxFull,
                    needBack = boxBack.isNullOrBlank(),
                    needSpine = boxSpine.isNullOrBlank()
                )
                if (boxBack.isNullOrBlank() && !slicedBack.isNullOrBlank()) boxBack = slicedBack
                if (boxSpine.isNullOrBlank() && !slicedSpine.isNullOrBlank()) boxSpine = slicedSpine
            }
            val box3d = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BOX_3D, resolved.box3dUrl, fullGame.box3dArtUrl)
            val clearLogo = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.CLEAR_LOGO, resolved.clearLogoUrl, fullGame.clearLogoUrl)
            val cartDisc = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.CART_DISC, resolved.cartDiscUrl, fullGame.cartDiscArtUrl)
            val heroBg = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.HERO_BG, resolved.heroBackgroundUrl, fullGame.heroArtUrl)
            val shot = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.SCREENSHOT, resolved.screenshotUrl, fullGame.screenshotUrl)
            val titleShot = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.TITLE_SCREEN, resolved.titleScreenUrl, fullGame.titleScreenUrl)
            val banner = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.BANNER, resolved.bannerUrl, fullGame.bannerArtUrl)
            val videoPreview = grab(com.kvn92.arcds.data.model.LaunchBoxMediaSlot.VIDEO_PREVIEW, resolved.videoPreviewUrl, fullGame.videoPreviewUrl)

            val cfg = _uiState.value.launchBoxConfig
            gameDao.updateScrapedArtworkAndMetadata(
                gameId = fullGame.id,
                boxArtUrl = boxFront,
                heroArtUrl = heroBg,
                clearLogoUrl = clearLogo,
                screenshotUrl = shot,
                description = if (cfg.richTextMetadata && !resolved.synopsis.isNullOrBlank()) resolved.synopsis else fullGame.description,
                releaseYear = if (cfg.richTextMetadata) resolved.releaseYear ?: fullGame.releaseYear else fullGame.releaseYear,
                developer = if (cfg.richTextMetadata) resolved.developer ?: fullGame.developer else fullGame.developer,
                publisher = if (cfg.richTextMetadata) resolved.publisher ?: fullGame.publisher else fullGame.publisher,
                genre = if (cfg.richTextMetadata) resolved.genre ?: fullGame.genre else fullGame.genre,
                players = if (cfg.richTextMetadata) resolved.players ?: fullGame.players else fullGame.players,
                rating = if (cfg.richTextMetadata) resolved.rating ?: fullGame.rating else fullGame.rating,
                videoPreviewUrl = videoPreview,
                metacriticScore = fullGame.metacriticScore,
                box3dArtUrl = box3d,
                spineArtUrl = boxSpine,
                boxBackArtUrl = boxBack,
                boxFullArtUrl = boxFull,
                cartDiscArtUrl = cartDisc,
                titleScreenUrl = titleShot,
                bannerArtUrl = banner,
                launchboxDbId = resolved.databaseId
            )
            detailHydrationCache.invalidate(fullGame.id)
            scheduleHydrateFocusedGame(fullGame.id)
            dismissLaunchBoxMediaPicker()
            coordinator.postMessage("Applied LaunchBox media pack for ${fullGame.displayTitle}.")
        }
    }

    private fun activateGame(game: GameItem) {
        haptics.confirm()
        activateOrPickDisc(game)
    }

    private fun activateOrPickDisc(game: GameItem) {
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

    fun launchGameById(gameId: String) {
        if (com.kvn92.arcds.data.model.StressTestSafetyGuard.shouldBlock("library_launch_id:$gameId")) {
            return
        }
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

    fun dismissRunningSwitchPrompt() {
        if (_uiState.value.runningEmulatorSwitchPrompt != null) {
            haptics.tick()
            _uiState.update { it.copy(runningEmulatorSwitchPrompt = null) }
        }
    }

    fun confirmCloseAndPlayRunningSwitch() {
        val prompt = _uiState.value.runningEmulatorSwitchPrompt ?: return
        haptics.confirm()
        _uiState.update { it.copy(runningEmulatorSwitchPrompt = null) }
        viewModelScope.launch {
            val closed = shizukuController?.closeSessionsForGameSwitch(
                sessions = prompt.sessionsToClose,
                externalAppOnSecondaryPackage = dualScreenEngine.state.value.externalAppOnSecondaryPackage,
                reason = if (prompt.isSameEmulatorDifferentGame) "user_restart_same_emulator" else "user_close_other_emulators"
            ) ?: 0
            if (closed > 0) {
                delay(220L)
            }
            executeLaunchGameNow(
                game = prompt.game,
                overrideRomUri = prompt.overrideRomUri,
                skipProcessRecycle = closed > 0
            )
        }
    }

    fun confirmKeepRunningAndPlaySwitch() {
        val prompt = _uiState.value.runningEmulatorSwitchPrompt ?: return
        haptics.confirm()
        _uiState.update { it.copy(runningEmulatorSwitchPrompt = null) }
        executeLaunchGameNow(
            game = prompt.game,
            overrideRomUri = prompt.overrideRomUri,
            skipProcessRecycle = true
        )
    }

    private fun handleRunningSwitchPromptCommand(
        command: ControllerCommand,
        prompt: RunningEmulatorSwitchPromptState
    ) {
        if (command == ControllerCommand.BACK) {
            dismissRunningSwitchPrompt()
            return
        }
        val actions = prompt.availableActions
        val current = prompt.focusedActionIndex.coerceIn(0, actions.lastIndex)
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.MOVE_LEFT -> {
                val next = (current - 1).coerceAtLeast(0)
                if (next == current) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(runningEmulatorSwitchPrompt = prompt.copy(focusedActionIndex = next)) }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.MOVE_RIGHT -> {
                val next = (current + 1).coerceAtMost(actions.lastIndex)
                if (next == current) haptics.boundaryThud() else haptics.tick()
                _uiState.update { it.copy(runningEmulatorSwitchPrompt = prompt.copy(focusedActionIndex = next)) }
            }
            ControllerCommand.CONFIRM -> {
                when (actions[current]) {
                    RunningEmulatorSwitchAction.CLOSE_AND_PLAY -> confirmCloseAndPlayRunningSwitch()
                    RunningEmulatorSwitchAction.CONTINUE_KEEP_RUNNING -> confirmKeepRunningAndPlaySwitch()
                    RunningEmulatorSwitchAction.CANCEL -> dismissRunningSwitchPrompt()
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
                            err.message ?: "Grant storage access in Settings to use /ArcDS/ROMs, or select a custom ROM folder."
                        )
                    }
            }
            return
        }
        if (ignitionJob?.isActive == true) return
        _uiState.update { it.copy(launchError = null, nonRaLaunchWarning = null) }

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
        val shizuku = shizukuController
        if (shizuku == null || shizuku.activeSessions.value.isEmpty()) {
            executeLaunchGameNow(game, overrideRomUri)
            return
        }

        viewModelScope.launch {
            val liveSessions = shizuku.refreshActiveSessionsAliveState()
            val (effectiveProfile, _) = emulatorLauncher.resolveEffectiveProfileForGame(game)
            val nextPkg = effectiveProfile?.packageName.orEmpty()
            val nextRomKey = overrideRomUri?.takeIf { it.isNotBlank() } ?: game.romUri.orEmpty()
            val decision = ShizukuClosePolicy.evaluateGameSwitch(
                activeSessions = liveSessions,
                nextGameId = game.id,
                nextPackageName = nextPkg,
                nextRomKey = nextRomKey,
                externalAppOnSecondaryPackage = dualScreenEngine.state.value.externalAppOnSecondaryPackage,
                status = shizuku.status.value,
                prefs = shizuku.currentPreferences()
            )
            when (decision) {
                is EmulatorSwitchDecision.ResumeSameGame -> {
                    haptics.confirm()
                    val session = decision.session
                    val result = emulatorLauncher.resumeRunningSession(
                        packageName = session.packageName,
                        displayName = session.displayName,
                        targetDisplayId = session.launchedDisplayId
                    )
                    if (result is EmulatorLaunchResult.Launched) {
                        coordinator.postMessage("Resuming ${game.displayTitle} in ${session.displayName}...")
                    } else {
                        executeLaunchGameNow(game, overrideRomUri)
                    }
                }
                is EmulatorSwitchDecision.PromptUser -> {
                    haptics.tick()
                    _uiState.update {
                        it.copy(
                            runningEmulatorSwitchPrompt = RunningEmulatorSwitchPromptState(
                                game = game,
                                overrideRomUri = overrideRomUri,
                                sessionsToClose = decision.sessionsToClose,
                                isSameEmulatorDifferentGame = decision.isSameEmulatorDifferentGame,
                                sameEmulatorName = decision.sameEmulatorName,
                                focusedActionIndex = 0
                            )
                        )
                    }
                }
                is EmulatorSwitchDecision.AutoCloseAndLaunch -> {
                    val closed = shizuku.closeSessionsSeamlessOrFallback(
                        sessions = decision.sessionsToClose,
                        externalAppOnSecondaryPackage = dualScreenEngine.state.value.externalAppOnSecondaryPackage,
                        useShizukuForceStop = decision.useShizukuForceStop
                    )
                    if (closed > 0) {
                        delay(180L)
                        coordinator.postMessage(
                            "Closed $closed background emulator${if (closed == 1) "" else "s"} to free RAM."
                        )
                    }
                    executeLaunchGameNow(
                        game = game,
                        overrideRomUri = overrideRomUri,
                        skipProcessRecycle = decision.useShizukuForceStop && closed > 0
                    )
                }
                EmulatorSwitchDecision.LaunchDirectly -> {
                    executeLaunchGameNow(game, overrideRomUri)
                }
            }
        }
    }

    private fun executeLaunchGameNow(
        game: GameItem,
        overrideRomUri: String? = null,
        skipProcessRecycle: Boolean = false
    ) {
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
                delay(if (latestReduceMotion) 120L else 340L)
                val (effectiveProfile, _) = emulatorLauncher.resolveEffectiveProfileForGame(game)
                val effectiveScreen = (effectiveProfile?.preferredScreen ?: PreferredAppScreen.DEFAULT)
                    .resolveEffective(latestDefaultEmulatorLaunchScreen)
                val targetDisplayId = dualScreenEngine.resolveAppLaunchDisplayId(effectiveScreen)
                when (val result = emulatorLauncher.launchGame(
                    game = game,
                    overrideRomUri = overrideRomUri,
                    targetDisplayId = targetDisplayId,
                    skipProcessRecycle = skipProcessRecycle
                )) {
                    is EmulatorLaunchResult.Launched -> {
                        val launchedOnSecondary = result.launchedDisplayId != null &&
                            result.launchedDisplayId == dualScreenEngine.state.value.secondaryDisplayId
                        if (launchedOnSecondary) {
                            dualScreenEngine.markExternalAppOnSecondaryDisplay(result.packageName)
                        }
                        if (playSessionTracker.shouldShowDolphinSwitchTip(game.id, result.packageName)) {
                            val tip = "Tip: Use Exit Emulation inside Dolphin before switching discs if Dolphin opens to its menu."
                            coordinator.postMessage(tip)
                        } else if (launchedOnSecondary) {
                            coordinator.postMessage("Launching ${game.displayTitle} on bottom screen (${result.emulatorName})...")
                        } else {
                            coordinator.postMessage("Launching ${game.displayTitle} in ${result.emulatorName}...")
                        }
                        if (result.packageName !in EmulatorPresetCatalog.RETROARCH_PACKAGES) {
                            playSessionTracker.recordStandaloneLaunch(game.id, result.packageName)
                        }
                        playSessionTracker.onGameLaunched(
                            game = game,
                            emulatorLabel = result.emulatorName,
                            emulatorPackageName = result.packageName,
                            launchedOnBottomScreen = launchedOnSecondary
                        )
                    }
                    is EmulatorLaunchResult.OpenedAppFallback -> {
                        playSessionTracker.onGameLaunched(
                            game = game,
                            emulatorLabel = result.emulatorName,
                            emulatorPackageName = result.packageName
                        )
                        coordinator.postMessage(result.tipMessage)
                    }
                    is EmulatorLaunchResult.NotInstalled -> {
                        haptics.boundaryThud()
                        developerLogRecorder?.recordWarning(
                            source = "Launcher",
                            summary = "Emulator not installed for ${result.consoleName}",
                            details = "Game: ${game.displayTitle}\nSuggested: ${result.suggestedEmulators.joinToString(", ")}"
                        )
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
                        developerLogRecorder?.recordError(
                            source = "Launcher",
                            summary = "Launch failed for ${game.displayTitle}: ${result.message}",
                            extraDetails = "Emulator: ${result.emulatorName ?: "unknown"} (${result.packageName ?: "n/a"})\n${result.technicalDetail.orEmpty()}"
                        )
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

    fun prioritizeVisibleCovers(urls: Collection<String>) {
        coverLoadPrioritizer?.prioritizeActiveUrls(
            urls.asSequence().filter { it.isNotBlank() }.toSet()
        )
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
        val profile = allProfiles.firstOrNull {
            it.consoleId.equals(error.game.consoleId, ignoreCase = true) &&
                it.packageName.equals(pkg, ignoreCase = true)
        }
        val effectiveScreen = (profile?.preferredScreen ?: PreferredAppScreen.DEFAULT)
            .resolveEffective(latestDefaultEmulatorLaunchScreen)
        val targetDisplayId = dualScreenEngine.resolveAppLaunchDisplayId(effectiveScreen)
        haptics.confirm()
        val opened = emulatorLauncher.openEmulatorAppDirectly(pkg, targetDisplayId = targetDisplayId)
        if (opened) {
            val launchedOnSecondary = targetDisplayId != null &&
                targetDisplayId == dualScreenEngine.state.value.secondaryDisplayId
            if (launchedOnSecondary) {
                dualScreenEngine.markExternalAppOnSecondaryDisplay(pkg)
            }
            _uiState.update { it.copy(launchError = null) }
            viewModelScope.launch {
                playSessionTracker.onGameLaunched(
                    game = error.game,
                    emulatorLabel = label,
                    emulatorPackageName = pkg,
                    launchedOnBottomScreen = launchedOnSecondary
                )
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
            val totalCount = current.gamesInConsole.size + current.collectionApps.size
            val focusedTitle = current.gamesInConsole.getOrNull(target)?.displayTitle
                ?: current.collectionApps.getOrNull(target - current.gamesInConsole.size)?.shortcut?.label
            current.copy(
                focusedIndex = target,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = focusedTitle,
                    focusedIndex = target,
                    totalCount = totalCount,
                    isBarFocused = current.alphabetBar.isFocused,
                    jumpPulseToken = nextPulse
                )
            )
        }
        haptics.confirm()
        publishCurrentFocus()
    }

    private fun handleDetailTrigger(state: LibraryUiState, forward: Boolean) {
        val totalCount = state.gamesInConsole.size + state.collectionApps.size
        if (totalCount == 0) {
            haptics.boundaryThud()
            return
        }
        if (state.collectionApps.isEmpty() && latestGamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF) {
            val shelves = com.kvn92.arcds.ui.components.BookshelfLayoutMath.buildShelves(state.gamesInConsole)
            val target = com.kvn92.arcds.ui.components.BookshelfLayoutMath.navigate(
                shelves = shelves,
                currentGameIndex = state.focusedIndex,
                command = if (forward) ControllerCommand.NEXT_HUB else ControllerCommand.PREV_HUB,
                isPulledOut = state.pulledOutGameId != null
            )
            if (target != null && target != state.focusedIndex) {
                jumpTo(target, totalCount)
                if (state.pulledOutGameId != null) {
                    _uiState.update { it.copy(pulledOutGameId = state.gamesInConsole.getOrNull(target)?.id) }
                }
            } else {
                haptics.boundaryThud()
            }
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

    private fun stepAlphabetLetter(
        forward: Boolean,
        pulseBubble: Boolean,
        strongerDetent: Boolean = false
    ) {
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
            val totalCount = current.gamesInConsole.size + current.collectionApps.size
            val focusedTitle = current.gamesInConsole.getOrNull(next.second)?.displayTitle
                ?: current.collectionApps.getOrNull(next.second - current.gamesInConsole.size)?.shortcut?.label
            current.copy(
                focusedIndex = next.second,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = focusedTitle,
                    focusedIndex = next.second,
                    totalCount = totalCount,
                    isBarFocused = current.alphabetBar.isFocused,
                    jumpPulseToken = nextPulse
                )
            )
        }
        if (strongerDetent) haptics.confirm() else haptics.tick()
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
        val pageThreshold = 6
        return AlphabetIndex.buildState(
            titles = titles,
            focusedIndex = focusedIndex,
            itemsPerPage = pageThreshold,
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
            val focusedTitle = current.gamesInConsole.getOrNull(target)?.displayTitle
                ?: current.collectionApps.getOrNull(target - current.gamesInConsole.size)?.shortcut?.label
            current.copy(
                focusedIndex = target,
                alphabetBar = if (current.isInDetailView) {
                    AlphabetIndex.withUpdatedFocus(
                        current = current.alphabetBar,
                        focusedTitle = focusedTitle,
                        focusedIndex = target,
                        totalCount = count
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
            val focusedTitle = current.gamesInConsole.getOrNull(target)?.displayTitle
                ?: current.collectionApps.getOrNull(target - current.gamesInConsole.size)?.shortcut?.label
            current.copy(
                focusedIndex = target,
                alphabetBar = if (current.isInDetailView) {
                    AlphabetIndex.withUpdatedFocus(
                        current = current.alphabetBar,
                        focusedTitle = focusedTitle,
                        focusedIndex = target,
                        totalCount = count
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
                            description = "Launches directly from ArcDS on your preferred display.",
                            badgeText = if (it.shortcut.isGame) "GAME" else "APP",
                            playTimeMinutes = it.shortcut.playTimeMinutes,
                            canLaunch = true,
                            launchTargetId = "app:${it.shortcut.packageName}",
                            appPackageName = it.shortcut.packageName
                        )
                    }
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
                when (val item = state.deckItems.getOrNull(state.focusedIndex)) {
                    is LibraryDeckItem.BuiltInFolder -> {
                        FocusedItemPreview(
                            hub = LauncherHub.LIBRARY,
                            title = item.kind.title,
                            subtitle = "${item.kind.subtitle} • ${item.gameCount} games",
                            description = when (item.kind) {
                                com.kvn92.arcds.data.model.BuiltInLibraryFolderKind.ALL ->
                                    "Browse every visible game across all consoles and platforms in one unified shelf."
                                com.kvn92.arcds.data.model.BuiltInLibraryFolderKind.RECENT ->
                                    "Your 15 most recently played games across every console, sorted newest first."
                                com.kvn92.arcds.data.model.BuiltInLibraryFolderKind.FAVOURITES ->
                                    "Every game you have starred across all consoles."
                            },
                            badgeText = item.kind.badgeText,
                            manufacturer = item.kind.subtitle.ifBlank { "Library Folder" },
                            canLaunch = false,
                            gameCount = item.gameCount
                        )
                    }
                    is LibraryDeckItem.CustomCollectionFolder -> {
                        FocusedItemPreview(
                            hub = LauncherHub.LIBRARY,
                            title = item.collection.name,
                            subtitle = "Custom Collection • ${item.gameCount} items",
                            description = "Curated custom folder grouping your chosen ROMs and Android games in one dedicated shelf.",
                            badgeText = "LIST",
                            manufacturer = "Custom Collection",
                            canLaunch = false,
                            gameCount = item.gameCount
                        )
                    }
                    is LibraryDeckItem.ConsoleDeck -> {
                        val c = item.console
                        val defaultEmu = allProfiles.filter { it.consoleId == c.id }
                            .let { list -> (list.firstOrNull { it.isDefault } ?: list.firstOrNull())?.displayName }
                        FocusedItemPreview(
                            hub = LauncherHub.LIBRARY,
                            title = c.name,
                            subtitle = "${c.manufacturer} • ${c.releaseYear}",
                            description = BuiltInConsoleCatalog.resolveRichSynopsis(c.id, c.bio) ?: c.bio,
                            badgeText = c.shortName,
                            releaseYear = c.releaseYear,
                            manufacturer = c.manufacturer,
                            canLaunch = true,
                            launchTargetId = "console:${c.id}",
                            artUrl = c.photoUrl ?: c.logoUrl,
                            clearLogoUrl = c.logoUrl,
                            emulatorLabel = defaultEmu,
                            consoleId = c.id,
                            gameCount = c.gameCount
                        )
                    }
                    null -> null
                }
            }
        }

        coordinator.publishFocusedPreview(
            preview ?: FocusedItemPreview(
                hub = LauncherHub.LIBRARY,
                title = "ROM Library",
                subtitle = if (state.romRootFolderUri != null) "Folder configured" else "Grant storage or pick folder",
                description = "Drop ROMs into /ArcDS/ROMs, pick a custom folder, or sync RomM in Settings.",
                badgeText = "LIB"
            )
        )
    }

    private fun buildGameFocusPreview(slimGame: GameItem, contextLabel: String): FocusedItemPreview {
        val cachedHydrated = detailHydrationCache.get(slimGame.id)
        if (cachedHydrated == null) {
            scheduleHydrateFocusedGame(slimGame.id)
        }
        val game = LargeLibraryRamOptimizer.mergeHydratedDetail(slimGame, cachedHydrated)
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
            artUrl = game.preferredBoxArt(_uiState.value.prefer3dBoxArt) ?: game.heroArtUrl,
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
            heroArtUrl = game.heroArtUrl,
            videoUri = game.videoUriOverride ?: game.videoPreviewUrl,
            developer = game.developer,
            publisher = game.publisher,
            genre = game.genre,
            players = game.players,
            rating = game.rating,
            metacriticScore = game.metacriticScore,
            playStatus = game.playStatusEnum,
            isStorageOffline = game.isStorageOffline,
            hasGuide = !game.guideUriOverride.isNullOrBlank()
        )
    }

    private fun scheduleHydrateFocusedGame(gameId: String) {
        hydrateFocusJob?.cancel()
        hydrateFocusJob = viewModelScope.launch {
            delay(70L)
            val full = withContext(Dispatchers.IO) { gameDao.getById(gameId)?.toModel() } ?: return@launch
            detailHydrationCache.put(full)
            _uiState.update { current ->
                val nextGames = if (current.gamesInConsole.any { it.id == gameId }) {
                    current.gamesInConsole.map { item ->
                        if (item.id == gameId) LargeLibraryRamOptimizer.mergeHydratedDetail(item, full) else item
                    }
                } else {
                    current.gamesInConsole
                }
                val nextContinue = if (current.continuePlayingGames.any { it.id == gameId }) {
                    current.continuePlayingGames.map { item ->
                        if (item.id == gameId) LargeLibraryRamOptimizer.mergeHydratedDetail(item, full) else item
                    }
                } else {
                    current.continuePlayingGames
                }
                if (nextGames === current.gamesInConsole && nextContinue === current.continuePlayingGames) {
                    current
                } else {
                    current.copy(gamesInConsole = nextGames, continuePlayingGames = nextContinue)
                }
            }
            val state = _uiState.value
            val focusedGameId = when {
                state.isInDetailView -> state.gamesInConsole.getOrNull(state.focusedIndex)?.id
                state.landingSection == LibraryLandingSection.CONTINUE_PLAYING ->
                    state.continuePlayingGames.getOrNull(state.focusedContinueIndex)?.id
                else -> null
            }
            if (focusedGameId == gameId) {
                publishCurrentFocus()
            }
        }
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

private data class LibraryCatalogSnapshot(
    val consoles: List<ConsoleInfo>,
    val games: List<GameItem>,
    val profiles: List<EmulatorProfile>,
    val collections: List<GameCollection>,
    val prefs: com.kvn92.arcds.data.local.LauncherPreferences,
    val hasScanned: Boolean,
    val continuePlaying: List<GameItem>,
    val raTrackedIds: Set<String>,
    val masteredIds: Set<String>,
    val smartCounts: Map<SmartCollectionType, Int>,
    val deckItems: List<LibraryDeckItem>,
    val previewCoverUrls: Map<String, List<String>>,
    val bestGamesByConsoleId: Map<String, List<com.kvn92.arcds.ui.components.ConsoleBestGameShowcase>>,
    val obtainiumByPackage: Map<String, ObtainiumPackEntry>,
    val skippedNonRaIds: Set<String>,
    val effectiveRomFolderUri: String?,
    val consoleScreenConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig,
    val gamesScreenConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
)

internal object LibraryPreviewCoverHelper {
    fun buildPreviewCoverUrls(
        deckItems: List<LibraryDeckItem>,
        games: List<GameItem>,
        limitPerDeck: Int = GamesGridLayoutMath.ITEMS_PER_PAGE
    ): Map<String, List<String>> {
        if (deckItems.isEmpty() || games.isEmpty() || limitPerDeck <= 0) return emptyMap()
        // Pre-sort visible local games with artwork once in O(N log N) total instead of re-sorting per deck.
        val sortedWithArt = games.asSequence()
            .filter { !it.isHidden && !it.boxArtUrl.isNullOrBlank() }
            .map { game ->
                Triple(
                    AlphabetIndex.sortTitleKey(game.displayTitle),
                    game.displayTitle.lowercase(),
                    game
                )
            }
            .sortedWith(compareBy<Triple<String, String, GameItem>> { it.first }.thenBy { it.second })
            .map { it.third }
            .toList()
        if (sortedWithArt.isEmpty()) return emptyMap()

        val byConsole = sortedWithArt.groupBy { it.consoleId }
        val recentIds by lazy {
            LibraryQueryEngine.resolveSmartCollection(SmartCollectionType.RECENTLY_PLAYED, games)
                .mapTo(HashSet()) { it.id }
        }
        return buildMap {
            for (deck in deckItems) {
                val urls = when (deck) {
                    is LibraryDeckItem.ConsoleDeck -> byConsole[deck.console.id].orEmpty()
                        .asSequence()
                        .mapNotNull { it.boxArtUrl }
                        .take(limitPerDeck)
                        .toList()
                    is LibraryDeckItem.BuiltInFolder -> when (deck.kind.smartType) {
                        SmartCollectionType.ALL_GAMES -> sortedWithArt.asSequence()
                            .mapNotNull { it.boxArtUrl }
                            .take(limitPerDeck)
                            .toList()
                        SmartCollectionType.ALL_FAVORITES -> sortedWithArt.asSequence()
                            .filter { it.isFavorite }
                            .mapNotNull { it.boxArtUrl }
                            .take(limitPerDeck)
                            .toList()
                        SmartCollectionType.RECENTLY_PLAYED -> sortedWithArt.asSequence()
                            .filter { it.id in recentIds }
                            .mapNotNull { it.boxArtUrl }
                            .take(limitPerDeck)
                            .toList()
                        else -> {
                            val ids = LibraryQueryEngine.resolveSmartCollection(deck.kind.smartType, games)
                                .mapTo(HashSet()) { it.id }
                            sortedWithArt.asSequence()
                                .filter { it.id in ids }
                                .mapNotNull { it.boxArtUrl }
                                .take(limitPerDeck)
                                .toList()
                        }
                    }
                    is LibraryDeckItem.CustomCollectionFolder -> {
                        val keySet = deck.collection.itemKeys.toHashSet()
                        sortedWithArt.asSequence()
                            .filter { "game:${it.id}" in keySet }
                            .mapNotNull { it.boxArtUrl }
                            .take(limitPerDeck)
                            .toList()
                    }
                }
                if (urls.isNotEmpty()) {
                    put(deck.id, urls)
                }
            }
        }
    }
}

