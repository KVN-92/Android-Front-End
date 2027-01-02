package com.kvn92.arcds.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.arcds.core.cache.CoverLoadPrioritizer
import com.kvn92.arcds.core.cache.GridThumbnailCache
import com.kvn92.arcds.core.display.DualScreenEngine
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.system.AppStorageManager
import com.kvn92.arcds.core.system.DeveloperLogRecorder
import com.kvn92.arcds.core.system.EsdeNaming
import com.kvn92.arcds.core.system.LibraryQueryEngine
import com.kvn92.arcds.core.system.RomDownloadQueueManager
import com.kvn92.arcds.core.system.RomFilenameParser
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.local.dao.ConsoleDao
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.local.entity.toModel
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.AlphabetBarState
import com.kvn92.arcds.data.model.AlphabetIndex
import com.kvn92.arcds.data.model.BuiltInLibraryFolderKind
import com.kvn92.arcds.data.model.ConsoleDecksLayoutMath
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.DownloadQueueItem
import com.kvn92.arcds.data.model.DownloadQueueStatus
import com.kvn92.arcds.data.model.FocusedItemPreview
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.GamesGridLayoutMath
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibrarySortOption
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.data.model.ShortcutSlotAction
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.data.remote.impl.HttpRommClient
import com.kvn92.arcds.data.remote.impl.RommDownloadState
import com.kvn92.arcds.data.remote.impl.RommJsonParser
import com.kvn92.arcds.data.remote.impl.RommPlatformRecord
import com.kvn92.arcds.ui.components.SingleScreenListLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RommSystemFilterOption(
    val consoleId: String?,
    val label: String,
    val count: Int
)

enum class RommInstallFilter(val label: String) {
    ALL("All"),
    NOT_DOWNLOADED("Cloud Only"),
    ON_DEVICE("On Device")
}

/**
 * Pure Kotlin helper for building RomM system filter chips and filtering cloud ROM lists.
 */
object RommFilterHelper {
    fun buildFilters(
        cloudGames: List<GameItem>,
        consoleLabels: Map<String, String>
    ): List<RommSystemFilterOption> {
        if (cloudGames.isEmpty()) return emptyList()
        val counts = cloudGames.groupingBy { it.consoleId }.eachCount()
        val systems = counts.entries
            .map { (consoleId, count) ->
                RommSystemFilterOption(
                    consoleId = consoleId,
                    label = consoleLabels[consoleId] ?: consoleId.removePrefix("romm_").uppercase(),
                    count = count
                )
            }
            .sortedBy { it.label.lowercase() }
        return listOf(RommSystemFilterOption(consoleId = null, label = "All", count = cloudGames.size)) + systems
    }

    fun applyFilter(
        cloudGames: List<GameItem>,
        selectedConsoleId: String?
    ): List<GameItem> =
        if (selectedConsoleId.isNullOrBlank()) cloudGames
        else cloudGames.filter { it.consoleId == selectedConsoleId }
}

/**
 * Pure Kotlin helper for building the RomM two-stage Library-parity console carousel,
 * matching already-downloaded local games, and sorting/filtering detail views.
 */
object RommDeckHelper {
    fun buildRommConsolesAndDecks(
        cloudGames: List<GameItem>,
        dbConsoles: List<ConsoleInfo>,
        catalog: BuiltInConsoleCatalog,
        serverPlatforms: List<ConsoleInfo> = emptyList()
    ): Pair<List<ConsoleInfo>, List<LibraryDeckItem>> {
        val nonEmptyServerPlatforms = serverPlatforms.filter { it.gameCount > 0 }
        if (cloudGames.isEmpty() && nonEmptyServerPlatforms.isEmpty()) {
            return emptyList<ConsoleInfo>() to emptyList()
        }
        val counts = cloudGames.groupingBy { it.consoleId }.eachCount()
        val dbById = dbConsoles.associateBy { it.id }
        val serverById = nonEmptyServerPlatforms.associateBy { it.id }
        val mergedIds = LinkedHashSet<String>().apply {
            addAll(counts.keys)
            addAll(serverById.keys)
        }

        val consoles = mergedIds
            .mapNotNull { consoleId ->
                val count = counts[consoleId]?.takeIf { it > 0 }
                    ?: serverById[consoleId]?.gameCount
                    ?: 0
                if (count <= 0) return@mapNotNull null
                val spec = catalog.getSpecById(consoleId)
                    ?: catalog.getSpecById(consoleId.removePrefix("romm_"))
                if (spec != null) {
                    spec.info.copy(gameCount = count, logoUrl = null)
                } else {
                    val existing = serverById[consoleId] ?: dbById[consoleId]
                    existing?.copy(gameCount = count) ?: ConsoleInfo(
                        id = consoleId,
                        name = consoleId.removePrefix("romm_").replace('_', ' ')
                            .replaceFirstChar { it.uppercase() },
                        shortName = consoleId.removePrefix("romm_").take(4).uppercase(),
                        releaseYear = 0,
                        manufacturer = "RomM Library",
                        bio = "Platform synced from your RomM server.",
                        gameCount = count
                    )
                }
            }
            .sortedWith(
                compareBy<ConsoleInfo> { if (it.releaseYear > 0) it.releaseYear else Int.MAX_VALUE }
                    .thenBy { it.name.lowercase() }
            )

        val totalServerCount = nonEmptyServerPlatforms.sumOf { it.gameCount }
        val allDeckCount = if (cloudGames.isNotEmpty()) {
            maxOf(cloudGames.size, totalServerCount)
        } else {
            totalServerCount
        }
        val decks = listOf(
            LibraryDeckItem.BuiltInFolder(
                kind = BuiltInLibraryFolderKind.ALL,
                gameCount = allDeckCount
            )
        ) + consoles.map { LibraryDeckItem.ConsoleDeck(it) }
        return consoles to decks
    }

    fun computeLocallyInstalledCloudIds(
        cloudGames: List<GameItem>,
        localGames: List<GameItem>,
        queueItems: List<DownloadQueueItem>
    ): Set<String> {
        if (cloudGames.isEmpty()) return emptySet()
        val completedIds = queueItems
            .asSequence()
            .filter { it.status == DownloadQueueStatus.COMPLETED }
            .map { it.gameId }
            .toSet()

        val localTitleKeys = HashSet<String>(localGames.size * 2)
        val localStemKeys = HashSet<String>(localGames.size)
        for (local in localGames) {
            val cid = local.consoleId.lowercase()
            val rawKey = RommJsonParser.normalizeTitleKey(local.title)
            if (rawKey.isNotEmpty()) localTitleKeys.add("$cid:$rawKey")
            val displayKey = RommJsonParser.normalizeTitleKey(local.displayTitle)
            if (displayKey.isNotEmpty()) localTitleKeys.add("$cid:$displayKey")
            val uri = local.romUri
            if (!uri.isNullOrBlank()) {
                val stem = EsdeNaming.extractRomStem(uri, local.title)
                val stemKey = RommJsonParser.normalizeTitleKey(stem)
                if (stemKey.isNotEmpty()) localStemKeys.add("$cid:$stemKey")
                val cleanedStem = RomFilenameParser.cleanDisplayTitle(stem)
                val cleanedKey = RommJsonParser.normalizeTitleKey(cleanedStem)
                if (cleanedKey.isNotEmpty()) localTitleKeys.add("$cid:$cleanedKey")
            }
        }

        val installed = HashSet<String>()
        for (cloud in cloudGames) {
            if (cloud.id in completedIds) {
                installed.add(cloud.id)
                continue
            }
            val cid = cloud.consoleId.lowercase()
            val titleKey = RommJsonParser.normalizeTitleKey(cloud.title)
            if (titleKey.isNotEmpty() && "$cid:$titleKey" in localTitleKeys) {
                installed.add(cloud.id)
                continue
            }
            val cloudRef = RommJsonParser.parseCloudRomUri(cloud.romUri)
            if (cloudRef != null) {
                val stem = cloudRef.second.substringBeforeLast('.', cloudRef.second)
                val stemKey = RommJsonParser.normalizeTitleKey(stem)
                if (stemKey.isNotEmpty() && "$cid:$stemKey" in localStemKeys) {
                    installed.add(cloud.id)
                    continue
                }
                val cleanedKey = RommJsonParser.normalizeTitleKey(
                    RomFilenameParser.cleanDisplayTitle(cloudRef.second)
                )
                if (cleanedKey.isNotEmpty() && "$cid:$cleanedKey" in localTitleKeys) {
                    installed.add(cloud.id)
                }
            }
        }
        return installed
    }

    fun filterAndSortDetailGames(
        cloudGames: List<GameItem>,
        selectedConsoleId: String?,
        installFilter: RommInstallFilter,
        sortOption: LibrarySortOption,
        installedIds: Set<String>
    ): List<GameItem> {
        val byConsole = RommFilterHelper.applyFilter(cloudGames, selectedConsoleId)
        val byInstall = when (installFilter) {
            RommInstallFilter.ALL -> byConsole
            RommInstallFilter.NOT_DOWNLOADED -> byConsole.filter { it.id !in installedIds }
            RommInstallFilter.ON_DEVICE -> byConsole.filter { it.id in installedIds }
        }
        return when (sortOption) {
            LibrarySortOption.RELEASE_YEAR -> byInstall.sortedWith(
                compareByDescending<GameItem> { it.releaseYear ?: -1 }
                    .thenBy { AlphabetIndex.sortTitleKey(it.displayTitle) }
                    .thenBy { it.displayTitle.lowercase() }
            )
            LibrarySortOption.CONSOLE -> byInstall.sortedWith(
                compareBy<GameItem> { it.consoleId.lowercase().removePrefix("romm_") }
                    .thenBy { AlphabetIndex.sortTitleKey(it.displayTitle) }
                    .thenBy { it.displayTitle.lowercase() }
            )
            else -> byInstall.sortedWith(
                compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                    .thenBy { it.displayTitle.lowercase() }
            )
        }
    }
}

data class RommUiState(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val apiToken: String = "",
    val isConfigured: Boolean = false,
    val hasRomFolder: Boolean = false,
    val romRootFolderUri: String? = null,
    val isSyncing: Boolean = false,
    val statusMessage: String = "",
    val consoles: List<ConsoleInfo> = emptyList(),
    val deckItems: List<LibraryDeckItem> = emptyList(),
    val selectedConsole: ConsoleInfo? = null,
    val isViewingAllFolder: Boolean = false,
    val deckFocusedIndex: Int = 0,
    val cloudGames: List<GameItem> = emptyList(),
    val totalCloudCount: Int = 0,
    val localGamesCount: Int = 0,
    val platformCount: Int = 0,
    val systemFilters: List<RommSystemFilterOption> = emptyList(),
    val selectedConsoleId: String? = null,
    val sortOption: LibrarySortOption = LibrarySortOption.TITLE_ASC,
    val installFilter: RommInstallFilter = RommInstallFilter.ALL,
    val locallyInstalledGameIds: Set<String> = emptySet(),
    val isBatchMode: Boolean = false,
    val selectedGameIds: Set<String> = emptySet(),
    val queueStatusesByGameId: Map<String, DownloadQueueItem> = emptyMap(),
    val activeQueueCount: Int = 0,
    val activeDownloadItem: DownloadQueueItem? = null,
    val downloadState: RommDownloadState = RommDownloadState.Idle,
    val focusedIndex: Int = 0,
    val alphabetBar: AlphabetBarState = AlphabetBarState(),
    val loginFocusSlot: ServiceLoginFocusSlot = ServiceLoginFocusSlot.PRIMARY_FIELD,
    val loginActivationPulse: Long = 0L,
    val loginActivatedSlot: ServiceLoginFocusSlot? = null,
    val isLoadingConsole: Boolean = false,
    val previewCoverUrlsByDeckId: Map<String, List<String>> = emptyMap(),
    val bestGamesByConsoleId: Map<String, List<com.kvn92.arcds.ui.components.ConsoleBestGameShowcase>> = emptyMap(),
    val rommLoginAuthMode: RommAuthMode = RommAuthMode.ACCOUNT,
    val rommLoginSlot: RommLoginSlot = RommLoginSlot.SERVER_URL,
    val rommLoginActivationPulse: Long = 0L,
    val rommLoginActivatedSlot: RommLoginSlot? = null,
    val showQuickSortFilterDialog: Boolean = false,
    val quickSortFilterFocusIndex: Int = 0,
    val actionMenuGame: GameItem? = null,
    val actionMenuFocusedIndex: Int = 0,
    val consoleScreenConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig =
        com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen,
    val gamesScreenConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig =
        com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.DefaultGamesSingleScreen,
    val consoleSortOrder: com.kvn92.arcds.data.model.ConsoleSortOrder =
        com.kvn92.arcds.data.model.ConsoleSortOrder.ALPHABETICAL,
    val prefer3dBoxArt: Boolean = true,
    val pulledOutGameId: String? = null
) {
    val isInDetailView: Boolean
        get() = isViewingAllFolder || selectedConsole != null

    val isMultiConsoleFolder: Boolean
        get() = selectedConsole == null && isViewingAllFolder
}

class RommViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val appStorageManager: AppStorageManager,
    private val rommClient: HttpRommClient,
    private val romDownloadQueueManager: RomDownloadQueueManager,
    private val consoleCatalog: BuiltInConsoleCatalog = BuiltInConsoleCatalog(),
    private val coverLoadPrioritizer: CoverLoadPrioritizer? = null,
    private val gridThumbnailCache: GridThumbnailCache? = null,
    private val developerLogRecorder: DeveloperLogRecorder? = null,
    private val dualScreenEngine: DualScreenEngine? = null,
    private val onLaunchDownloadedGame: ((GameItem, DownloadQueueItem?) -> Unit)? = null
) : ViewModel(), HubInputHandler {

    private val _queryControls = MutableStateFlow(RommQueryControls())
    private val _catalogActive = MutableStateFlow(false)
    private val _uiState = MutableStateFlow(RommUiState())
    val uiState: StateFlow<RommUiState> = _uiState.asStateFlow()
    private var lastAppliedResetToken: Long = 0L
    private var lastAutoFetchedServerUrl: String = ""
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
    private var pendingTouchScrollVisibleIndex: Int? = null
    @Volatile
    private var latestAllCloud: List<GameItem> = emptyList()
    @Volatile
    private var latestInstalledIds: Set<String> = emptySet()

    init {
        coordinator.registerHandler(LauncherHub.ROMM, this)

        viewModelScope.launch {
            coordinator.activeHub.collect { hub ->
                if (hub == LauncherHub.ROMM) {
                    _catalogActive.value = true
                }
            }
        }

        viewModelScope.launch {
            var initializedAuthModeFromPrefs = false
            preferencesDataSource.preferencesFlow.collect { prefs ->
                if (!_catalogActive.value) {
                    val effectiveFolder = appStorageManager.resolveEffectiveRomFolderUri(prefs.romRootFolderUri)
                    _uiState.update { current ->
                        val nextAuthMode = if (!initializedAuthModeFromPrefs) {
                            initializedAuthModeFromPrefs = true
                            prefs.rommAuthMode
                        } else {
                            current.rommLoginAuthMode
                        }
                        current.copy(
                            serverUrl = prefs.rommBaseUrl,
                            username = prefs.rommUsername,
                            password = prefs.rommPassword,
                            apiToken = prefs.rommApiToken,
                            rommLoginAuthMode = nextAuthMode,
                            isConfigured = prefs.rommBaseUrl.isNotBlank(),
                            hasRomFolder = !effectiveFolder.isNullOrBlank(),
                            romRootFolderUri = effectiveFolder
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            coordinator.launchFocusedEvents.collect { preview ->
                if (preview.hub != LauncherHub.ROMM) return@collect
                val target = preview.launchTargetId ?: return@collect
                when {
                    target.startsWith("game:") -> {
                        val gameId = target.removePrefix("game:")
                        val game = _uiState.value.cloudGames.firstOrNull { it.id == gameId } ?: return@collect
                        downloadCloudGame(game)
                    }
                    target.startsWith("console:") -> openConsole(target.removePrefix("console:"))
                }
            }
        }

        viewModelScope.launch {
            coordinator.activateSearchResultEvents.collect { item ->
                if (!item.isCloud || !item.targetKey.startsWith("game:")) return@collect
                _catalogActive.value = true
                val gameId = item.targetKey.removePrefix("game:")
                val consoleId = item.consoleId
                coordinator.selectHub(LauncherHub.ROMM)
                _queryControls.update { current ->
                    current.copy(
                        selectedConsoleId = consoleId,
                        isViewingAllFolder = consoleId == null,
                        installFilter = RommInstallFilter.ALL,
                        isBatchMode = false,
                        selectedGameIds = emptySet(),
                        pendingFocusGameId = gameId,
                        resetFocusToken = current.resetFocusToken + 1L
                    )
                }
            }
        }

        val dbAndQueueFlow = combine(
            consoleDao.observeAll(),
            gameDao.observeCloudForRomm(),
            gameDao.observeLocalOnly(),
            romDownloadQueueManager.queueItems,
            rommClient.platformsState
        ) { consoles, cloudGames, localGames, queueItems, platforms ->
            DbAndQueueSnapshot(
                consoles = consoles.map { it.toModel() },
                cloudGames = cloudGames.map { it.toModel() },
                localGames = localGames.map { it.toModel() }.filter { !it.isHidden },
                queueItems = queueItems,
                serverPlatforms = platforms
            )
        }

        val activeDisplayModeFlow = dualScreenEngine?.state?.map { it.activeMode }
            ?: kotlinx.coroutines.flow.flowOf(ActiveScreenMode.SINGLE_LANDSCAPE)

        val externalSnapshot = combine(
            preferencesDataSource.preferencesFlow,
            appStorageManager.storageState,
            dbAndQueueFlow,
            activeDisplayModeFlow
        ) { prefs, _, dbSnap, activeMode ->
            val isSingleMode = activeMode == ActiveScreenMode.SINGLE_LANDSCAPE
            latestConsoleViewMode = prefs.consoleViewMode
            latestConsoleGridDensity = prefs.consoleGridDensity
            latestConsoleListDensity = prefs.consoleListDensity
            latestGamesViewMode = prefs.gamesViewMode
            latestGamesGridDensity = prefs.gamesGridDensity
            latestGamesListDensity = prefs.gamesListDensity
            latestGamesBookshelfDensity = prefs.gamesBookshelfDensity
            ExternalRommSnapshot(
                serverUrl = prefs.rommBaseUrl,
                username = prefs.rommUsername,
                password = prefs.rommPassword,
                apiToken = prefs.rommApiToken,
                authMode = prefs.rommAuthMode,
                effectiveRomFolder = appStorageManager.resolveEffectiveRomFolderUri(prefs.romRootFolderUri),
                dbConsoles = dbSnap.consoles,
                cloudGames = dbSnap.cloudGames,
                localGames = dbSnap.localGames,
                queueItems = dbSnap.queueItems,
                serverPlatforms = dbSnap.serverPlatforms,
                activeConsoleConfig = com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.forUserSelection(
                    scope = com.kvn92.arcds.data.model.LibraryScreenScope.CONSOLE_SCREEN,
                    isSingleScreen = isSingleMode,
                    viewMode = prefs.consoleViewMode,
                    gridDensity = prefs.consoleGridDensity,
                    listDensity = prefs.consoleListDensity,
                    consoleSortOrder = prefs.consoleSortOrder
                ),
                activeGamesConfig = com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig.forUserSelection(
                    scope = com.kvn92.arcds.data.model.LibraryScreenScope.GAMES_SCREEN,
                    isSingleScreen = isSingleMode,
                    viewMode = prefs.gamesViewMode,
                    gridDensity = prefs.gamesGridDensity,
                    listDensity = prefs.gamesListDensity,
                    bookshelfDensity = prefs.gamesBookshelfDensity
                ),
                consoleSortOrder = prefs.consoleSortOrder,
                prefer3dBoxArt = prefs.prefer3dBoxArt
            )
        }

        val baseCatalogFlow = externalSnapshot.map { ext ->
            val allCloud = ext.cloudGames
                .sortedWith(
                    compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                        .thenBy { it.displayTitle.lowercase() }
                )
            val localGames = ext.localGames
            val (rommConsoles, rawDeckItems) = RommDeckHelper.buildRommConsolesAndDecks(
                cloudGames = allCloud,
                dbConsoles = ext.dbConsoles,
                catalog = consoleCatalog,
                serverPlatforms = ext.serverPlatforms.map { it.consoleInfo }
            )
            val deckItems = com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath.sortAndOrderConsoleDeck(
                items = rawDeckItems,
                config = ext.activeConsoleConfig
            )
            val installedIds = RommDeckHelper.computeLocallyInstalledCloudIds(
                cloudGames = allCloud,
                localGames = localGames,
                queueItems = ext.queueItems
            )
            val consoleLabels = rommConsoles.associate { it.id to it.shortName }
            val filters = RommFilterHelper.buildFilters(allCloud, consoleLabels)
            val queueByGame = ext.queueItems.associateBy { it.gameId }
            val activeQueueCount = ext.queueItems.count { it.status.isActive }
            val activeDownloadItem = ext.queueItems.firstOrNull { it.status == DownloadQueueStatus.DOWNLOADING }

            val cloudByConsole = allCloud.groupBy { it.consoleId }
            val bestGamesByConsoleId = rommConsoles.associate { console ->
                val canonicalId = console.id.removePrefix("romm_")
                console.id to com.kvn92.arcds.ui.components.ConsoleBestGamesResolver.resolveCandidatePoolForConsole(
                    consoleId = canonicalId,
                    ownedGamesInConsole = cloudByConsole[console.id].orEmpty(),
                    prefer3dBoxArt = ext.prefer3dBoxArt
                )
            }
            val previewCoverUrls = buildMap<String, List<String>> {
                val allPreviews = allCloud.asSequence()
                    .mapNotNull { it.boxArtUrl?.takeIf(String::isNotBlank) }
                    .take(ROMM_ITEMS_PER_PAGE)
                    .toList()
                if (allPreviews.isNotEmpty()) {
                    put("builtin:${BuiltInLibraryFolderKind.ALL.smartType.id}", allPreviews)
                }
                rommConsoles.forEach { console ->
                    val previews = cloudByConsole[console.id].orEmpty().asSequence()
                        .mapNotNull { it.boxArtUrl?.takeIf(String::isNotBlank) }
                        .take(ROMM_ITEMS_PER_PAGE)
                        .toList()
                    if (previews.isNotEmpty()) {
                        put("console:${console.id}", previews)
                    }
                }
            }

            latestAllCloud = allCloud
            latestInstalledIds = installedIds

            RommBaseCatalog(
                serverUrl = ext.serverUrl,
                username = ext.username,
                password = ext.password,
                apiToken = ext.apiToken,
                authMode = ext.authMode,
                effectiveRomFolder = ext.effectiveRomFolder,
                allCloud = allCloud,
                allCloudIds = allCloud.mapTo(HashSet()) { it.id },
                localGamesCount = localGames.size,
                rommConsoles = rommConsoles,
                deckItems = deckItems,
                installedIds = installedIds,
                filters = filters,
                queueByGame = queueByGame,
                activeQueueCount = activeQueueCount,
                activeDownloadItem = activeDownloadItem,
                previewCoverUrlsByDeckId = previewCoverUrls,
                bestGamesByConsoleId = bestGamesByConsoleId,
                consoleScreenConfig = ext.activeConsoleConfig,
                gamesScreenConfig = ext.activeGamesConfig,
                consoleSortOrder = ext.consoleSortOrder,
                prefer3dBoxArt = ext.prefer3dBoxArt
            )
        }.flowOn(Dispatchers.Default)

        val detailFlow = combine(
            baseCatalogFlow,
            _queryControls,
            rommClient.downloadState
        ) { catalog, controls, downloadState ->
            val selectedConsole = controls.selectedConsoleId?.let { id ->
                catalog.rommConsoles.firstOrNull { it.id == id }
            }
            val isViewingAll = controls.isViewingAllFolder && catalog.allCloud.isNotEmpty()
            val inDetail = isViewingAll || selectedConsole != null
            val validSelectedConsoleId = selectedConsole?.id
            val detailGames = if (inDetail) {
                RommDeckHelper.filterAndSortDetailGames(
                    cloudGames = catalog.allCloud,
                    selectedConsoleId = validSelectedConsoleId,
                    installFilter = controls.installFilter,
                    sortOption = controls.sortOption,
                    installedIds = catalog.installedIds
                )
            } else {
                emptyList()
            }
            val validBatchIds = controls.selectedGameIds.intersect(catalog.allCloudIds)
            val pendingIdx = controls.pendingFocusGameId?.let { targetId ->
                detailGames.indexOfFirst { it.id == targetId }.takeIf { it >= 0 }
            }
            val detailAlphabetBar = if (inDetail) {
                val pageThreshold = 6
                AlphabetIndex.buildState(
                    titles = detailGames.map { it.displayTitle },
                    focusedIndex = pendingIdx ?: 0,
                    itemsPerPage = pageThreshold,
                    isAlphabeticalSort = controls.sortOption == LibrarySortOption.TITLE_ASC,
                    isBarFocused = false
                )
            } else {
                AlphabetBarState()
            }
            ComputedRommState(
                catalog = catalog,
                controls = controls,
                selectedConsole = selectedConsole,
                isViewingAll = isViewingAll,
                inDetail = inDetail,
                validSelectedConsoleId = validSelectedConsoleId,
                detailGames = detailGames,
                validBatchIds = validBatchIds,
                pendingFocusIndex = pendingIdx,
                detailAlphabetBar = detailAlphabetBar,
                downloadState = downloadState
            )
        }.flowOn(Dispatchers.Default)

        observeActiveCatalog(detailFlow)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeActiveCatalog(detailFlow: kotlinx.coroutines.flow.Flow<ComputedRommState>) {
        viewModelScope.launch {
            var initializedAuthModeFromPrefs = false
            _catalogActive
                .flatMapLatest { active ->
                    if (!active) emptyFlow() else detailFlow
                }
                .collect { computed ->
                val catalog = computed.catalog
                val controls = computed.controls
                val current = _uiState.value
                val shouldResetFocus = controls.resetFocusToken != lastAppliedResetToken
                if (shouldResetFocus) {
                    lastAppliedResetToken = controls.resetFocusToken
                }

                val prevDeckId = current.deckItems.getOrNull(current.deckFocusedIndex)?.id
                val safeDeckIndex = when {
                    catalog.deckItems.isEmpty() -> 0
                    prevDeckId != null -> {
                        val preserved = catalog.deckItems.indexOfFirst { it.id == prevDeckId }
                        if (preserved >= 0) preserved else current.deckFocusedIndex.coerceIn(0, catalog.deckItems.lastIndex)
                    }
                    else -> current.deckFocusedIndex.coerceIn(0, catalog.deckItems.lastIndex)
                }
                val rawDetailIndex = when {
                    computed.pendingFocusIndex != null -> computed.pendingFocusIndex
                    shouldResetFocus && controls.detailTargetIndex != null -> controls.detailTargetIndex
                    shouldResetFocus -> 0
                    else -> current.focusedIndex
                }
                val safeIndex = if (computed.inDetail) {
                    if (computed.detailGames.isNotEmpty()) {
                        rawDetailIndex.coerceIn(0, computed.detailGames.lastIndex)
                    } else {
                        0
                    }
                } else {
                    controls.returnDeckIndex?.takeIf { shouldResetFocus && catalog.deckItems.isNotEmpty() }
                        ?.coerceIn(0, catalog.deckItems.lastIndex)
                        ?: safeDeckIndex
                }
                val effectiveDeckIndex = if (!computed.inDetail) safeIndex else safeDeckIndex

                if (controls.pendingFocusGameId != null && computed.inDetail && computed.detailGames.isNotEmpty()) {
                    _queryControls.update {
                        if (it.pendingFocusGameId == controls.pendingFocusGameId) {
                            it.copy(pendingFocusGameId = null)
                        } else {
                            it
                        }
                    }
                }

                val focusedTitle = computed.detailGames.getOrNull(safeIndex)?.displayTitle
                val updatedAlphabetBar = if (computed.inDetail) {
                    AlphabetIndex.withUpdatedFocus(
                        current = computed.detailAlphabetBar,
                        focusedTitle = focusedTitle,
                        focusedIndex = safeIndex,
                        totalCount = computed.detailGames.size,
                        isBarFocused = !shouldResetFocus && current.alphabetBar.isFocused && computed.detailGames.isNotEmpty(),
                        jumpPulseToken = current.alphabetBar.jumpPulseToken
                    )
                } else {
                    AlphabetBarState()
                }
                val nextAuthMode = if (!initializedAuthModeFromPrefs) {
                    initializedAuthModeFromPrefs = true
                    catalog.authMode
                } else {
                    current.rommLoginAuthMode
                }
                _uiState.value = current.copy(
                    serverUrl = catalog.serverUrl,
                    username = catalog.username,
                    password = catalog.password,
                    apiToken = catalog.apiToken,
                    rommLoginAuthMode = nextAuthMode,
                    isConfigured = catalog.serverUrl.isNotBlank(),
                    hasRomFolder = !catalog.effectiveRomFolder.isNullOrBlank(),
                    romRootFolderUri = catalog.effectiveRomFolder,
                    consoles = catalog.rommConsoles,
                    deckItems = catalog.deckItems,
                    selectedConsole = computed.selectedConsole,
                    isViewingAllFolder = computed.isViewingAll,
                    deckFocusedIndex = effectiveDeckIndex,
                    cloudGames = computed.detailGames,
                    totalCloudCount = catalog.allCloud.size,
                    localGamesCount = catalog.localGamesCount,
                    platformCount = catalog.rommConsoles.size,
                    systemFilters = catalog.filters,
                    selectedConsoleId = computed.validSelectedConsoleId,
                    sortOption = controls.sortOption,
                    installFilter = controls.installFilter,
                    locallyInstalledGameIds = catalog.installedIds,
                    isBatchMode = controls.isBatchMode && computed.inDetail,
                    selectedGameIds = computed.validBatchIds,
                    queueStatusesByGameId = catalog.queueByGame,
                    activeQueueCount = catalog.activeQueueCount,
                    activeDownloadItem = catalog.activeDownloadItem,
                    downloadState = computed.downloadState,
                    focusedIndex = safeIndex,
                    alphabetBar = updatedAlphabetBar,
                    previewCoverUrlsByDeckId = catalog.previewCoverUrlsByDeckId,
                    bestGamesByConsoleId = catalog.bestGamesByConsoleId,
                    consoleScreenConfig = catalog.consoleScreenConfig,
                    gamesScreenConfig = catalog.gamesScreenConfig,
                    consoleSortOrder = catalog.consoleSortOrder,
                    prefer3dBoxArt = catalog.prefer3dBoxArt
                )
                val trimmedServer = catalog.serverUrl.trim()
                if (trimmedServer.isNotEmpty() && !trimmedServer.equals(lastAutoFetchedServerUrl, ignoreCase = true)) {
                    lastAutoFetchedServerUrl = trimmedServer
                    launch {
                        rommClient.refreshPlatformsOnly(consoleDao)
                            .onFailure { err ->
                                developerLogRecorder?.recordError(
                                    source = "RomM",
                                    summary = err.message ?: "Failed to load RomM platforms",
                                    throwable = err
                                )
                            }
                    }
                } else if (trimmedServer.isEmpty()) {
                    lastAutoFetchedServerUrl = ""
                }
                if (coordinator.activeHub.value == LauncherHub.ROMM) {
                    publishCurrentFocus()
                }
            }
        }
    }

    override fun onHubActivated() {
        _catalogActive.value = true
        publishCurrentFocus()
    }

    override fun hasActiveLocalModal(): Boolean {
        val state = _uiState.value
        return state.showQuickSortFilterDialog || state.actionMenuGame != null
    }

    override fun canScrollDescription(): Boolean {
        val state = _uiState.value
        return state.isConfigured &&
            state.isInDetailView &&
            !hasActiveLocalModal() &&
            !state.alphabetBar.isFocused &&
            state.cloudGames.getOrNull(state.focusedIndex) != null
    }

    override fun onShortcutSlotAction(action: ShortcutSlotAction): Boolean {
        val state = _uiState.value
        if (!state.isConfigured || hasActiveLocalModal()) return false
        return when (action) {
            ShortcutSlotAction.SMART_CONTEXT -> {
                if (state.isInDetailView) {
                    openQuickSortFilterDialog()
                } else {
                    syncLibrary()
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
            ShortcutSlotAction.SORT_AND_FILTER -> {
                if (state.isInDetailView) {
                    openQuickSortFilterDialog()
                } else {
                    haptics.boundaryThud()
                }
                true
            }
            ShortcutSlotAction.JUMP_TOP_OR_BOTTOM -> {
                if (state.isInDetailView) {
                    val count = state.cloudGames.size
                    if (count > 0) {
                        val target = if (state.focusedIndex >= count - 1) 0 else count - 1
                        updateFocusIndex(target)
                    } else {
                        haptics.boundaryThud()
                    }
                } else {
                    val count = state.deckItems.size
                    if (count > 0) {
                        val target = if (state.deckFocusedIndex >= count - 1) 0 else count - 1
                        moveToDeckItem(target, count)
                    } else {
                        haptics.boundaryThud()
                    }
                }
                true
            }
            ShortcutSlotAction.SURPRISE_ME,
            ShortcutSlotAction.TOGGLE_FAVORITES_FILTER,
            ShortcutSlotAction.GLOBAL_SEARCH,
            ShortcutSlotAction.DISABLED -> false
        }
    }

    override fun onBack(): Boolean {
        val state = _uiState.value
        if (!state.isConfigured) return false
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
            _queryControls.update { it.copy(isBatchMode = false, selectedGameIds = emptySet()) }
            return true
        }
        if (state.isInDetailView) {
            closeDetailView()
            return true
        }
        return false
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
        if (!state.isConfigured) {
            val hasClear = state.serverUrl.isNotBlank() || state.username.isNotBlank() ||
                state.password.isNotBlank() || state.apiToken.isNotBlank()
            val step = RommLoginNavigator.step(
                current = state.rommLoginSlot,
                command = command,
                authMode = state.rommLoginAuthMode,
                hasClear = hasClear
            )
            val modeChanged = step.nextAuthMode != null && step.nextAuthMode != state.rommLoginAuthMode
            val slotChanged = step.nextSlot != state.rommLoginSlot
            when {
                step.activatedSlot != null -> {
                    haptics.confirm()
                    _uiState.update {
                        it.copy(
                            rommLoginAuthMode = step.nextAuthMode ?: it.rommLoginAuthMode,
                            rommLoginSlot = step.nextSlot,
                            rommLoginActivatedSlot = step.activatedSlot,
                            rommLoginActivationPulse = it.rommLoginActivationPulse + 1L
                        )
                    }
                }
                modeChanged || slotChanged -> {
                    haptics.tick()
                    _uiState.update {
                        it.copy(
                            rommLoginAuthMode = step.nextAuthMode ?: it.rommLoginAuthMode,
                            rommLoginSlot = step.nextSlot
                        )
                    }
                }
                step.hitBoundary -> haptics.boundaryThud()
            }
            return
        }

        if (state.showQuickSortFilterDialog) {
            handleQuickSortFilterCommand(command, state)
            return
        }
        val menuGame = state.actionMenuGame
        if (menuGame != null) {
            handleActionMenuCommand(command, state, menuGame)
            return
        }

        if (!state.isInDetailView) {
            handleLandingInput(state, command)
            return
        }

        val count = state.cloudGames.size
        if (state.alphabetBar.isFocused) {
            when (command) {
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> stepAlphabetLetter(forward = false, pulseBubble = false, strongerDetent = true)
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> stepAlphabetLetter(forward = true, pulseBubble = false, strongerDetent = true)
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.RIGHT_STICK_LEFT,
                ControllerCommand.CONFIRM,
                ControllerCommand.BACK -> {
                    setAlphabetBarFocused(false)
                    haptics.tick()
                }
                ControllerCommand.MOVE_RIGHT,
                ControllerCommand.RIGHT_STICK_RIGHT -> haptics.boundaryThud()
                else -> Unit
            }
            return
        }

        val idx = state.focusedIndex
        val handoff = pendingTouchScrollVisibleIndex
        val isMoveCmd = command == ControllerCommand.MOVE_UP ||
            command == ControllerCommand.MOVE_DOWN ||
            command == ControllerCommand.MOVE_LEFT ||
            command == ControllerCommand.MOVE_RIGHT ||
            command == ControllerCommand.RIGHT_STICK_UP ||
            command == ControllerCommand.RIGHT_STICK_DOWN ||
            command == ControllerCommand.RIGHT_STICK_LEFT ||
            command == ControllerCommand.RIGHT_STICK_RIGHT
        if (isMoveCmd && handoff != null && count > 0) {
            pendingTouchScrollVisibleIndex = null
            val target = SingleScreenListLogic.resolveFirstVisibleHandoffIndex(
                firstVisibleIndex = handoff,
                currentFocusedIndex = idx,
                totalCount = count
            )
            updateFocusIndex(target)
            if (command != ControllerCommand.MOVE_RIGHT && command != ControllerCommand.RIGHT_STICK_RIGHT) {
                return
            }
        }
        pendingTouchScrollVisibleIndex = null
        val isSingleForDetail = (dualScreenEngine?.state?.value?.activeMode ?: ActiveScreenMode.SINGLE_LANDSCAPE) == ActiveScreenMode.SINGLE_LANDSCAPE
        val activeGamesCfg = resolveActiveGamesConfig(isSingleForDetail, state.selectedConsole?.id)
        if (activeGamesCfg.viewEngine == com.kvn92.arcds.data.model.LibraryViewEngine.BOOKSHELF) {
            if (command == ControllerCommand.CONFIRM) {
                val game = state.cloudGames.getOrNull(idx)
                if (game != null) {
                    if (state.isBatchMode) {
                        activateCloudGame(state, game)
                        return
                    }
                    when (com.kvn92.arcds.ui.components.BookshelfLayoutMath.resolveConfirm(game.id, state.pulledOutGameId)) {
                        com.kvn92.arcds.ui.components.BookshelfConfirmActionType.PULL_OUT -> {
                            _uiState.update { it.copy(pulledOutGameId = game.id) }
                            haptics.confirm()
                        }
                        com.kvn92.arcds.ui.components.BookshelfConfirmActionType.LAUNCH -> {
                            _uiState.update { it.copy(pulledOutGameId = null) }
                            activateCloudGame(state, game)
                        }
                    }
                } else if (state.isConfigured) {
                    syncLibrary()
                } else {
                    coordinator.selectHub(LauncherHub.SETTINGS)
                }
                return
            }
            val shelves = com.kvn92.arcds.ui.components.BookshelfLayoutMath.buildShelves(state.cloudGames)
            val nextTarget = com.kvn92.arcds.ui.components.BookshelfLayoutMath.navigate(
                shelves = shelves,
                currentGameIndex = idx,
                command = command,
                isPulledOut = state.pulledOutGameId != null
            )
            if (nextTarget != null) {
                if (count == 0 || nextTarget == idx) {
                    haptics.boundaryThud()
                } else {
                    updateFocusIndex(nextTarget)
                    if (state.pulledOutGameId != null) {
                        val nextGameId = state.cloudGames.getOrNull(nextTarget)?.id
                        _uiState.update { it.copy(pulledOutGameId = nextGameId) }
                    }
                }
            }
            return
        }
        if (activeGamesCfg.viewEngine != com.kvn92.arcds.data.model.LibraryViewEngine.LIST && command != ControllerCommand.CONFIRM) {
            val nextTarget = com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath.moveFocus(
                currentIndex = idx,
                totalCount = count,
                command = command,
                config = activeGamesCfg,
                isSingleScreen = isSingleForDetail,
                effectiveColumnsOverride = reportedGamesGridColumns ?: activeGamesCfg.gridDensity.gridColumns(isSingleForDetail)
            )
            if (nextTarget != null) {
                if (count == 0 || nextTarget == idx) haptics.boundaryThud() else updateFocusIndex(nextTarget)
            }
            return
        }
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                val target = SingleScreenListLogic.stepSingleColumnFocus(
                    currentIndex = idx,
                    totalCount = count,
                    delta = -1,
                    allowWrap = !isRepeat
                )
                if (count == 0 || target == idx) haptics.boundaryThud() else updateFocusIndex(target)
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                val target = SingleScreenListLogic.stepSingleColumnFocus(
                    currentIndex = idx,
                    totalCount = count,
                    delta = +1,
                    allowWrap = !isRepeat
                )
                if (count == 0 || target == idx) haptics.boundaryThud() else updateFocusIndex(target)
            }
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> Unit
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                val currentAlphaBar = _uiState.value.alphabetBar
                if (count > 0 && currentAlphaBar.showLetters) {
                    setAlphabetBarFocused(true)
                    haptics.confirm()
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.CONFIRM -> {
                val game = state.cloudGames.getOrNull(state.focusedIndex)
                if (game != null) {
                    activateCloudGame(state, game)
                } else if (state.isConfigured) {
                    syncLibrary()
                } else {
                    coordinator.selectHub(LauncherHub.SETTINGS)
                }
            }
            else -> Unit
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

    private fun handleLandingInput(state: RommUiState, command: ControllerCommand) {
        val count = state.deckItems.size
        if (count == 0) {
            if (command == ControllerCommand.CONFIRM) {
                syncLibrary()
            } else {
                haptics.boundaryThud()
            }
            return
        }
        val idx = state.deckFocusedIndex.coerceIn(0, count - 1)
        val activeMode = dualScreenEngine?.state?.value?.activeMode ?: ActiveScreenMode.SINGLE_LANDSCAPE
        val isSingleScreen = activeMode == ActiveScreenMode.SINGLE_LANDSCAPE
        if (command == ControllerCommand.CONFIRM) {
            activateDeckItem(idx)
            return
        }
        val consoleConfig = resolveActiveConsoleConfig(isSingleScreen)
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

    private fun moveToDeckItem(target: Int, count: Int) {
        if (target !in 0 until count) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { it.copy(deckFocusedIndex = target, focusedIndex = target) }
        haptics.tick()
        publishCurrentFocus()
    }

    fun onDeckItemFocused(index: Int) {
        val count = _uiState.value.deckItems.size
        if (count == 0) return
        val wrapped = com.kvn92.arcds.ui.components.VerticalCarouselMath.wrapIndex(index, count)
        if (_uiState.value.deckFocusedIndex == wrapped) return
        moveToDeckItem(wrapped, count)
    }

    fun reportConsoleGridColumns(columns: Int) {
        reportedConsoleGridColumns = columns.takeIf { it > 0 }
    }

    fun reportGamesGridColumns(columns: Int) {
        reportedGamesGridColumns = columns.takeIf { it > 0 }
    }

    private fun activateDeckItem(index: Int) {
        when (val item = _uiState.value.deckItems.getOrNull(index) ?: return) {
            is LibraryDeckItem.BuiltInFolder -> openAllFolder()
            is LibraryDeckItem.ConsoleDeck -> openConsole(item.console.id)
            is LibraryDeckItem.CustomCollectionFolder -> Unit
        }
    }

    fun onDeckItemTapped(index: Int) {
        val state = _uiState.value
        if (index !in state.deckItems.indices) return
        _uiState.update { it.copy(deckFocusedIndex = index, focusedIndex = index) }
        activateDeckItem(index)
    }

    fun openAllFolder() {
        haptics.confirm()
        rommClient.setPriorityConsoleId(null)
        val cached = RommDeckHelper.filterAndSortDetailGames(
            cloudGames = latestAllCloud,
            selectedConsoleId = null,
            installFilter = _queryControls.value.installFilter,
            sortOption = _queryControls.value.sortOption,
            installedIds = latestInstalledIds
        )
        prioritizeVisibleCovers(
            cached.take(ROMM_ITEMS_PER_PAGE).flatMap { listOfNotNull(it.boxArtUrl, it.heroArtUrl) }
        )
        _uiState.update { current ->
            current.copy(
                selectedConsole = null,
                isViewingAllFolder = true,
                cloudGames = cached,
                focusedIndex = 0,
                isLoadingConsole = cached.isEmpty(),
                isBatchMode = false,
                selectedGameIds = emptySet()
            )
        }
        _queryControls.update {
            it.copy(
                selectedConsoleId = null,
                isViewingAllFolder = true,
                isBatchMode = false,
                selectedGameIds = emptySet(),
                pendingFocusGameId = null,
                detailTargetIndex = 0,
                resetFocusToken = it.resetFocusToken + 1L
            )
        }
    }

    fun openConsole(consoleId: String) {
        val currentState = _uiState.value
        val consoleIdx = currentState.deckItems.indexOfFirst { it.id == "console:$consoleId" }
        val targetConsole = currentState.consoles.firstOrNull { it.id == consoleId }
        rommClient.setPriorityConsoleId(consoleId)
        val effectiveSort = if (_queryControls.value.sortOption == LibrarySortOption.CONSOLE) {
            LibrarySortOption.TITLE_ASC
        } else {
            _queryControls.value.sortOption
        }
        val cached = RommDeckHelper.filterAndSortDetailGames(
            cloudGames = latestAllCloud,
            selectedConsoleId = consoleId,
            installFilter = _queryControls.value.installFilter,
            sortOption = effectiveSort,
            installedIds = latestInstalledIds
        )
        prioritizeVisibleCovers(
            cached.take(ROMM_ITEMS_PER_PAGE).flatMap { listOfNotNull(it.boxArtUrl, it.heroArtUrl) }
        )
        haptics.confirm()
        _uiState.update { current ->
            current.copy(
                deckFocusedIndex = if (consoleIdx >= 0) consoleIdx else current.deckFocusedIndex,
                selectedConsole = targetConsole ?: current.selectedConsole,
                selectedConsoleId = consoleId,
                isViewingAllFolder = false,
                sortOption = effectiveSort,
                cloudGames = cached,
                focusedIndex = 0,
                isLoadingConsole = cached.isEmpty(),
                isBatchMode = false,
                selectedGameIds = emptySet()
            )
        }
        _queryControls.update { current ->
            current.copy(
                selectedConsoleId = consoleId,
                isViewingAllFolder = false,
                sortOption = effectiveSort,
                isBatchMode = false,
                selectedGameIds = emptySet(),
                pendingFocusGameId = null,
                detailTargetIndex = 0,
                resetFocusToken = current.resetFocusToken + 1L
            )
        }
        if (cached.isEmpty() && currentState.isConfigured) {
            viewModelScope.launch {
                try {
                    rommClient.syncConsoleToRoom(consoleId, consoleDao, gameDao)
                        .onFailure { err ->
                            val msg = err.message ?: "Could not load ${targetConsole?.name ?: consoleId}."
                            developerLogRecorder?.recordError("RomM", msg, err)
                            coordinator.postMessage(msg)
                        }
                } finally {
                    _uiState.update { it.copy(isLoadingConsole = false) }
                }
            }
        }
    }

    fun prioritizeVisibleCovers(urls: Collection<String>) {
        coverLoadPrioritizer?.prioritizeActiveUrls(
            urls.asSequence().filter { it.isNotBlank() }.toSet()
        )
    }

    fun isHighResCoverCached(url: String?): Boolean =
        !url.isNullOrBlank() && gridThumbnailCache?.getCachedFile(url) != null

    fun closeDetailView() {
        val state = _uiState.value
        val targetDeckId = when {
            state.selectedConsole != null -> "console:${state.selectedConsole.id}"
            state.isViewingAllFolder -> "builtin:${BuiltInLibraryFolderKind.ALL.smartType.id}"
            else -> null
        }
        val matchedIdx = targetDeckId?.let { id ->
            state.deckItems.indexOfFirst { it.id == id }
        } ?: -1
        val restoredIdx = when {
            matchedIdx >= 0 -> matchedIdx
            state.deckItems.isNotEmpty() -> state.deckFocusedIndex.coerceIn(0, state.deckItems.lastIndex)
            else -> 0
        }
        _queryControls.update {
            it.copy(
                selectedConsoleId = null,
                isViewingAllFolder = false,
                isBatchMode = false,
                selectedGameIds = emptySet(),
                pendingFocusGameId = null,
                detailTargetIndex = null,
                returnDeckIndex = restoredIdx,
                resetFocusToken = it.resetFocusToken + 1L
            )
        }
        _uiState.update {
            it.copy(
                selectedConsole = null,
                pulledOutGameId = null,
                isViewingAllFolder = false,
                isLoadingConsole = false,
                isBatchMode = false,
                selectedGameIds = emptySet(),
                deckFocusedIndex = restoredIdx,
                focusedIndex = restoredIdx,
                alphabetBar = AlphabetBarState()
            )
        }
        publishCurrentFocus()
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        onSecondaryAction(command, isRepeat = false)
    }

    override fun onSecondaryAction(command: ControllerCommand, isRepeat: Boolean) {
        val state = _uiState.value
        if (!state.isConfigured) {
            when (command) {
                ControllerCommand.PREV_HUB,
                ControllerCommand.NEXT_HUB,
                ControllerCommand.RIGHT_STICK_UP,
                ControllerCommand.RIGHT_STICK_DOWN,
                ControllerCommand.RIGHT_STICK_LEFT,
                ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(command)
                else -> Unit
            }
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

        val menuGame = state.actionMenuGame
        if (menuGame != null) {
            when (command) {
                ControllerCommand.RIGHT_STICK_UP -> handleActionMenuCommand(ControllerCommand.MOVE_UP, state, menuGame)
                ControllerCommand.RIGHT_STICK_DOWN -> handleActionMenuCommand(ControllerCommand.MOVE_DOWN, state, menuGame)
                else -> Unit
            }
            return
        }

        if (!state.isInDetailView) {
            val count = state.deckItems.size
            when (command) {
                ControllerCommand.PREV_HUB -> {
                    if (count > 1) {
                        val isSingleScreen = (dualScreenEngine?.state?.value?.activeMode ?: ActiveScreenMode.SINGLE_LANDSCAPE) == ActiveScreenMode.SINGLE_LANDSCAPE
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
                            currentIndex = state.deckFocusedIndex,
                            delta = -4,
                            count = count,
                            infiniteLoop = infiniteLoop,
                            reverseScroll = reverseScroll
                        )
                        if (target == state.deckFocusedIndex) {
                            haptics.boundaryThud()
                        } else {
                            moveToDeckItem(target, count)
                        }
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.NEXT_HUB -> {
                    if (count > 1) {
                        val isSingleScreen = (dualScreenEngine?.state?.value?.activeMode ?: ActiveScreenMode.SINGLE_LANDSCAPE) == ActiveScreenMode.SINGLE_LANDSCAPE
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
                            currentIndex = state.deckFocusedIndex,
                            delta = 4,
                            count = count,
                            infiniteLoop = infiniteLoop,
                            reverseScroll = reverseScroll
                        )
                        if (target == state.deckFocusedIndex) {
                            haptics.boundaryThud()
                        } else {
                            moveToDeckItem(target, count)
                        }
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.ACTION_X,
                ControllerCommand.HOLD_ACTION_X -> openDownloads()
                ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
                ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
                ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }

        val count = state.cloudGames.size
        when (command) {
            ControllerCommand.PREV_HUB -> {
                if (latestGamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF && count > 0) {
                    val shelves = com.kvn92.arcds.ui.components.BookshelfLayoutMath.buildShelves(state.cloudGames)
                    val target = com.kvn92.arcds.ui.components.BookshelfLayoutMath.navigate(
                        shelves = shelves,
                        currentGameIndex = state.focusedIndex,
                        command = ControllerCommand.PREV_HUB,
                        isPulledOut = state.pulledOutGameId != null
                    )
                    if (target != null && target != state.focusedIndex) {
                        updateFocusIndex(target)
                        if (state.pulledOutGameId != null) {
                            _uiState.update { it.copy(pulledOutGameId = state.cloudGames.getOrNull(target)?.id) }
                        }
                    } else {
                        haptics.boundaryThud()
                    }
                } else if (state.alphabetBar.showLetters) {
                    stepAlphabetLetter(forward = false, pulseBubble = true)
                } else if (count > 0) {
                    updateFocusIndex((state.focusedIndex - ROMM_ITEMS_PER_PAGE).coerceAtLeast(0))
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.NEXT_HUB -> {
                if (latestGamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF && count > 0) {
                    val shelves = com.kvn92.arcds.ui.components.BookshelfLayoutMath.buildShelves(state.cloudGames)
                    val target = com.kvn92.arcds.ui.components.BookshelfLayoutMath.navigate(
                        shelves = shelves,
                        currentGameIndex = state.focusedIndex,
                        command = ControllerCommand.NEXT_HUB,
                        isPulledOut = state.pulledOutGameId != null
                    )
                    if (target != null && target != state.focusedIndex) {
                        updateFocusIndex(target)
                        if (state.pulledOutGameId != null) {
                            _uiState.update { it.copy(pulledOutGameId = state.cloudGames.getOrNull(target)?.id) }
                        }
                    } else {
                        haptics.boundaryThud()
                    }
                } else if (state.alphabetBar.showLetters) {
                    stepAlphabetLetter(forward = true, pulseBubble = true)
                } else if (count > 0) {
                    updateFocusIndex((state.focusedIndex + ROMM_ITEMS_PER_PAGE).coerceAtMost(count - 1))
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.ACTION_X,
            ControllerCommand.HOLD_ACTION_X -> {
                val game = state.cloudGames.getOrNull(state.focusedIndex)
                if (game != null) {
                    openGameActionMenu(game)
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.HOLD_ACTION_Y -> {
                val game = state.cloudGames.getOrNull(state.focusedIndex)
                if (game != null) {
                    haptics.confirm()
                    val nextFav = !game.isFavorite
                    viewModelScope.launch { gameDao.setFavorite(game.id, nextFav) }
                    coordinator.postMessage(
                        if (nextFav) "Added ${game.displayTitle} to favorites."
                        else "Removed ${game.displayTitle} from favorites."
                    )
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP, isRepeat)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN, isRepeat)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT, isRepeat)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT, isRepeat)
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
        setInstallFilter(RommInstallFilter.ALL)
        coordinator.postMessage("Sort & Filter reset to A–Z • All")
    }

    fun setSortOption(option: LibrarySortOption) {
        val allowed = if (option == LibrarySortOption.RELEASE_YEAR) {
            LibrarySortOption.RELEASE_YEAR
        } else {
            LibrarySortOption.TITLE_ASC
        }
        haptics.tick()
        _queryControls.update {
            it.copy(
                sortOption = allowed,
                detailTargetIndex = 0,
                resetFocusToken = it.resetFocusToken + 1L
            )
        }
        coordinator.postMessage("Sort: ${allowed.label}")
    }

    fun setInstallFilter(filter: RommInstallFilter) {
        haptics.tick()
        _queryControls.update {
            it.copy(
                installFilter = filter,
                detailTargetIndex = 0,
                resetFocusToken = it.resetFocusToken + 1L
            )
        }
        coordinator.postMessage("Filter: ${filter.label}")
    }

    private fun handleQuickSortFilterCommand(command: ControllerCommand, state: RommUiState) {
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
                0 -> cycleSort()
                1 -> {
                    val values = RommInstallFilter.entries
                    val prev = values[(state.installFilter.ordinal - 1 + values.size) % values.size]
                    setInstallFilter(prev)
                }
                else -> haptics.boundaryThud()
            }
            ControllerCommand.MOVE_RIGHT -> when (idx) {
                0 -> cycleSort()
                1 -> cycleInstallFilter()
                else -> haptics.boundaryThud()
            }
            ControllerCommand.CONFIRM -> when (idx) {
                0 -> cycleSort()
                1 -> cycleInstallFilter()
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

    fun openGameActionMenu(game: GameItem) {
        haptics.confirm()
        _uiState.update {
            it.copy(
                actionMenuGame = game,
                actionMenuFocusedIndex = 0
            )
        }
    }

    fun dismissGameActionMenu() {
        if (_uiState.value.actionMenuGame == null) return
        haptics.back()
        _uiState.update { it.copy(actionMenuGame = null, actionMenuFocusedIndex = 0) }
    }

    fun activateActionMenuRow(index: Int) {
        val state = _uiState.value
        val game = state.actionMenuGame ?: return
        dismissGameActionMenu()
        when (index) {
            0 -> activateCloudGame(state.copy(isBatchMode = false), game)
            1 -> {
                if (state.isBatchMode && state.selectedGameIds.isNotEmpty()) {
                    downloadSelectedBatch()
                } else {
                    toggleBatchMode()
                }
            }
            2 -> syncLibrary()
            3 -> openDownloads()
        }
    }

    private fun handleActionMenuCommand(command: ControllerCommand, state: RommUiState, game: GameItem) {
        val rowCount = 4
        val idx = state.actionMenuFocusedIndex.coerceIn(0, rowCount - 1)
        when (command) {
            ControllerCommand.MOVE_UP -> {
                if (idx <= 0) {
                    haptics.boundaryThud()
                } else {
                    haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = idx - 1) }
                }
            }
            ControllerCommand.MOVE_DOWN -> {
                if (idx >= rowCount - 1) {
                    haptics.boundaryThud()
                } else {
                    haptics.tick()
                    _uiState.update { it.copy(actionMenuFocusedIndex = idx + 1) }
                }
            }
            ControllerCommand.CONFIRM -> activateActionMenuRow(idx)
            ControllerCommand.BACK -> dismissGameActionMenu()
            else -> Unit
        }
    }

    fun selectSystemFilter(consoleId: String?) {
        haptics.tick()
        _queryControls.update {
            it.copy(
                selectedConsoleId = consoleId,
                isViewingAllFolder = consoleId == null,
                sortOption = if (consoleId != null && it.sortOption == LibrarySortOption.CONSOLE) {
                    LibrarySortOption.TITLE_ASC
                } else {
                    it.sortOption
                },
                pendingFocusGameId = null,
                detailTargetIndex = 0,
                resetFocusToken = it.resetFocusToken + 1L
            )
        }
    }

    fun cycleSort(forward: Boolean = true) {
        val values = LibrarySortOption.rommOptionsFor(_uiState.value.selectedConsoleId == null)
        val currentIdx = values.indexOf(_uiState.value.sortOption).coerceAtLeast(0)
        val next = if (forward) {
            values[(currentIdx + 1) % values.size]
        } else {
            values[(currentIdx - 1 + values.size) % values.size]
        }
        setSortOption(next)
    }

    fun cycleInstallFilter() {
        val values = RommInstallFilter.entries
        val next = values[(_uiState.value.installFilter.ordinal + 1) % values.size]
        setInstallFilter(next)
    }

    fun cycleSystemFilter(forward: Boolean) {
        val filters = _uiState.value.systemFilters
        if (filters.size <= 1) {
            haptics.boundaryThud()
            return
        }
        val currentIdx = filters.indexOfFirst { it.consoleId == _uiState.value.selectedConsoleId }.coerceAtLeast(0)
        val nextIdx = if (forward) (currentIdx + 1) % filters.size else (currentIdx - 1 + filters.size) % filters.size
        selectSystemFilter(filters[nextIdx].consoleId)
    }

    fun toggleBatchMode() {
        haptics.tick()
        _queryControls.update { current ->
            val nextMode = !current.isBatchMode
            current.copy(
                isBatchMode = nextMode,
                selectedGameIds = if (nextMode) current.selectedGameIds else emptySet()
            )
        }
    }

    fun toggleSelectAllVisible() {
        val visibleIds = _uiState.value.cloudGames.mapTo(HashSet()) { it.id }
        if (visibleIds.isEmpty()) return
        haptics.tick()
        _queryControls.update { current ->
            val allSelected = visibleIds.all { it in current.selectedGameIds }
            val nextSet = if (allSelected) {
                current.selectedGameIds - visibleIds
            } else {
                current.selectedGameIds + visibleIds
            }
            current.copy(selectedGameIds = nextSet)
        }
    }

    fun downloadSelectedBatch() {
        val state = _uiState.value
        val selectedGames = state.cloudGames.filter { it.id in state.selectedGameIds }
        if (selectedGames.isEmpty()) {
            haptics.boundaryThud()
            return
        }
        haptics.confirm()
        viewModelScope.launch {
            romDownloadQueueManager.enqueueGames(selectedGames)
                .onSuccess { count ->
                    _queryControls.update { it.copy(isBatchMode = false, selectedGameIds = emptySet()) }
                    if (count > 0) {
                        coordinator.postMessage("Added $count game${if (count == 1) "" else "s"} to Downloads.")
                    } else {
                        coordinator.postMessage("Selected games are already queued in Downloads.")
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not queue downloads."
                    developerLogRecorder?.recordError("RomMDownload", msg, err)
                    coordinator.postMessage(msg)
                    coordinator.selectHub(LauncherHub.SETTINGS)
                }
        }
    }

    fun selectAlphabetBucket(bucket: Char) {
        val state = _uiState.value
        val target = state.alphabetBar.firstIndexByBucket[bucket] ?: return
        val nextPulse = state.alphabetBar.jumpPulseToken + 1
        _uiState.update { current ->
            val focusedTitle = current.cloudGames.getOrNull(target)?.displayTitle
            current.copy(
                focusedIndex = target,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = focusedTitle,
                    focusedIndex = target,
                    totalCount = current.cloudGames.size,
                    isBarFocused = current.alphabetBar.isFocused,
                    jumpPulseToken = nextPulse
                )
            )
        }
        haptics.confirm()
        publishCurrentFocus()
    }

    fun syncLibrary() {
        val state = _uiState.value
        if (state.isSyncing) return
        if (!state.isConfigured) {
            coordinator.postMessage("Configure your RomM server URL & token in Settings first.")
            coordinator.selectHub(LauncherHub.SETTINGS)
            return
        }
        _catalogActive.value = true
        _uiState.update { it.copy(isSyncing = true, statusMessage = "Starting RomM sync...") }
        viewModelScope.launch {
            rommClient.syncLibraryToRoom(
                consoleDao = consoleDao,
                gameDao = gameDao,
                onProgress = { msg -> _uiState.update { it.copy(statusMessage = msg) } }
            ).onSuccess { summary ->
                val text = "Synced ${summary.romsSynced} ROMs across ${summary.platformsSynced} platforms"
                _uiState.update { it.copy(isSyncing = false, statusMessage = text) }
                coordinator.postMessage(text)
            }.onFailure { err ->
                val msg = err.message ?: "RomM sync failed."
                developerLogRecorder?.recordError("RomM", msg, err)
                _uiState.update { it.copy(isSyncing = false, statusMessage = msg) }
                coordinator.postMessage(msg)
            }
        }
    }

    fun reportTouchScrollVisibleIndex(firstVisibleIndex: Int) {
        pendingTouchScrollVisibleIndex = firstVisibleIndex.coerceAtLeast(0)
    }

    fun selectDetailIndex(index: Int) {
        val state = _uiState.value
        val game = state.cloudGames.getOrNull(index) ?: return
        pendingTouchScrollVisibleIndex = null
        _uiState.update { current ->
            current.copy(
                focusedIndex = index,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = game.displayTitle,
                    focusedIndex = index,
                    totalCount = current.cloudGames.size,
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
        val game = state.cloudGames.getOrNull(index) ?: return
        _uiState.update { current ->
            current.copy(
                focusedIndex = index,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = game.displayTitle,
                    focusedIndex = index,
                    totalCount = current.cloudGames.size,
                    isBarFocused = false
                )
            )
        }
        publishCurrentFocus()
        if (!state.isBatchMode && latestGamesViewMode == com.kvn92.arcds.data.model.LibraryViewMode.BOOKSHELF) {
            when (com.kvn92.arcds.ui.components.BookshelfLayoutMath.resolveConfirm(game.id, state.pulledOutGameId)) {
                com.kvn92.arcds.ui.components.BookshelfConfirmActionType.PULL_OUT -> {
                    _uiState.update { it.copy(pulledOutGameId = game.id) }
                    haptics.confirm()
                    return
                }
                com.kvn92.arcds.ui.components.BookshelfConfirmActionType.LAUNCH -> {
                    _uiState.update { it.copy(pulledOutGameId = null) }
                }
            }
        }
        activateCloudGame(_uiState.value, game)
    }

    fun onDetailItemLongPress(index: Int) {
        pendingTouchScrollVisibleIndex = null
        val state = _uiState.value
        val game = state.cloudGames.getOrNull(index) ?: return
        selectDetailIndex(index)
        if (!state.isBatchMode) {
            _queryControls.update { current ->
                current.copy(
                    isBatchMode = true,
                    selectedGameIds = current.selectedGameIds + game.id
                )
            }
            haptics.confirm()
            coordinator.postMessage("Batch select active — tap rows to select games.")
        } else {
            toggleSelection(game.id)
        }
    }

    private fun activateCloudGame(state: RommUiState, game: GameItem) {
        if (state.isBatchMode) {
            toggleSelection(game.id)
            return
        }
        val queueItem = state.queueStatusesByGameId[game.id]
        when {
            queueItem != null && (queueItem.status == DownloadQueueStatus.DOWNLOADING || queueItem.status == DownloadQueueStatus.QUEUED) -> {
                haptics.tick()
                viewModelScope.launch {
                    romDownloadQueueManager.pause(queueItem.id)
                    coordinator.postMessage("Paused ${game.displayTitle}.")
                }
            }
            queueItem != null && queueItem.status == DownloadQueueStatus.PAUSED -> {
                haptics.confirm()
                viewModelScope.launch {
                    romDownloadQueueManager.resume(queueItem.id)
                    coordinator.postMessage("Resumed ${game.displayTitle}.")
                }
            }
            game.id in state.locallyInstalledGameIds || queueItem?.status == DownloadQueueStatus.COMPLETED -> {
                haptics.confirm()
                val launcher = onLaunchDownloadedGame
                if (launcher != null) {
                    launcher(game, queueItem)
                } else {
                    coordinator.postMessage("${game.displayTitle} is already downloaded in your Library.")
                }
            }
            else -> downloadCloudGame(game)
        }
    }

    fun onGameTapped(index: Int) {
        activateDetailIndex(index)
    }

    fun downloadCloudGame(game: GameItem) {
        haptics.confirm()
        viewModelScope.launch {
            romDownloadQueueManager.enqueueGame(game)
                .onSuccess { item ->
                    val msg = when (item.status) {
                        DownloadQueueStatus.DOWNLOADING -> "${game.displayTitle} is already downloading."
                        DownloadQueueStatus.QUEUED -> "Added ${game.displayTitle} to Downloads."
                        else -> "Queued ${game.displayTitle} in Downloads."
                    }
                    coordinator.postMessage(msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not queue download."
                    developerLogRecorder?.recordError("RomMDownload", msg, err)
                    coordinator.postMessage(msg)
                    coordinator.selectHub(LauncherHub.SETTINGS)
                }
        }
    }

    fun openSettings() {
        coordinator.selectHub(LauncherHub.SETTINGS)
    }

    fun openDownloads() {
        coordinator.selectHub(LauncherHub.DOWNLOADS)
    }

    fun setLoginFocusSlot(slot: ServiceLoginFocusSlot) {
        if (_uiState.value.loginFocusSlot != slot) {
            _uiState.update { it.copy(loginFocusSlot = slot) }
        }
    }

    fun setRommLoginSlot(slot: RommLoginSlot) {
        if (_uiState.value.rommLoginSlot != slot) {
            _uiState.update { it.copy(rommLoginSlot = slot) }
        }
    }

    fun setRommLoginAuthMode(mode: RommAuthMode) {
        if (_uiState.value.rommLoginAuthMode != mode) {
            _uiState.update { current ->
                val adjustedSlot = if (
                    mode == RommAuthMode.API_TOKEN &&
                    current.rommLoginSlot == RommLoginSlot.USERNAME
                ) {
                    RommLoginSlot.SECRET_FIELD
                } else {
                    current.rommLoginSlot
                }
                current.copy(rommLoginAuthMode = mode, rommLoginSlot = adjustedSlot)
            }
        }
    }

    private fun toggleSelection(gameId: String) {
        haptics.tick()
        _queryControls.update { current ->
            val nextSet = if (gameId in current.selectedGameIds) {
                current.selectedGameIds - gameId
            } else {
                current.selectedGameIds + gameId
            }
            current.copy(selectedGameIds = nextSet)
        }
    }

    private fun updateFocusIndex(target: Int) {
        val safeTarget = target.coerceIn(0, (_uiState.value.cloudGames.size - 1).coerceAtLeast(0))
        if (safeTarget == _uiState.value.focusedIndex) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            val focusedTitle = current.cloudGames.getOrNull(safeTarget)?.displayTitle
            current.copy(
                focusedIndex = safeTarget,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = focusedTitle,
                    focusedIndex = safeTarget,
                    totalCount = current.cloudGames.size,
                    isBarFocused = current.alphabetBar.isFocused
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun setAlphabetBarFocused(focused: Boolean) {
        _uiState.update { current ->
            current.copy(
                alphabetBar = current.alphabetBar.copy(isFocused = focused && current.alphabetBar.showLetters)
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
            val focusedTitle = current.cloudGames.getOrNull(next.second)?.displayTitle
            current.copy(
                focusedIndex = next.second,
                alphabetBar = AlphabetIndex.withUpdatedFocus(
                    current = current.alphabetBar,
                    focusedTitle = focusedTitle,
                    focusedIndex = next.second,
                    totalCount = current.cloudGames.size,
                    isBarFocused = current.alphabetBar.isFocused,
                    jumpPulseToken = nextPulse
                )
            )
        }
        if (strongerDetent) haptics.confirm() else haptics.tick()
        publishCurrentFocus()
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val preview = when {
            state.isInDetailView -> {
                val game = state.cloudGames.getOrNull(state.focusedIndex)
                if (game != null) {
                    val queueStatus = state.queueStatusesByGameId[game.id]
                    val isInstalled = game.id in state.locallyInstalledGameIds
                    val badge = when {
                        queueStatus != null -> queueStatus.status.label.uppercase()
                        isInstalled -> "SAVED"
                        else -> "CLOUD"
                    }
                    val actionHint = when {
                        state.isBatchMode -> "Press A to select • Y to download ${state.selectedGameIds.size} selected."
                        queueStatus != null -> "Queue status: ${queueStatus.status.label}."
                        isInstalled -> "Already downloaded on this device."
                        else -> "Press A to queue download • X for multi-select."
                    }
                    FocusedItemPreview(
                        hub = LauncherHub.ROMM,
                        title = game.displayTitle,
                        subtitle = "RomM Server • ${game.consoleId.removePrefix("romm_").uppercase()}",
                        description = game.description.ifBlank { actionHint },
                        badgeText = badge,
                        releaseYear = game.releaseYear,
                        isFavorite = game.isFavorite,
                        canLaunch = true,
                        launchTargetId = "game:${game.id}",
                        artUrl = game.preferredBoxArt(state.prefer3dBoxArt) ?: game.heroArtUrl,
                        isCloudOnlyRom = true,
                        gameId = game.id,
                        consoleId = game.consoleId,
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
                } else {
                    FocusedItemPreview(
                        hub = LauncherHub.ROMM,
                        title = state.selectedConsole?.name ?: "All Cloud Games",
                        subtitle = state.serverUrl.ifBlank { "RomM Server" },
                        description = "No matching cloud ROMs in this view.",
                        badgeText = "ROMM"
                    )
                }
            }
            state.isConfigured -> when (val deck = state.deckItems.getOrNull(state.deckFocusedIndex)) {
                is LibraryDeckItem.BuiltInFolder -> FocusedItemPreview(
                    hub = LauncherHub.ROMM,
                    title = "All Server Games",
                    subtitle = "${deck.gameCount} cloud ROMs • ${state.serverUrl}",
                    description = "Browse every ROM synced from your self-hosted RomM server across every platform in one unified shelf.",
                    badgeText = "ALL",
                    manufacturer = "RomM Server",
                    canLaunch = false,
                    gameCount = deck.gameCount,
                    isCloudCollection = true
                )
                is LibraryDeckItem.ConsoleDeck -> {
                    val c = deck.console
                    FocusedItemPreview(
                        hub = LauncherHub.ROMM,
                        title = c.name,
                        subtitle = "${c.manufacturer} • ${c.gameCount} cloud ROMs",
                        description = BuiltInConsoleCatalog.resolveRichSynopsis(c.id, c.bio) ?: c.bio,
                        badgeText = c.shortName,
                        releaseYear = c.releaseYear,
                        manufacturer = c.manufacturer,
                        canLaunch = true,
                        launchTargetId = "console:${c.id}",
                        artUrl = c.photoUrl,
                        clearLogoUrl = c.logoUrl,
                        consoleId = c.id,
                        gameCount = c.gameCount,
                        isCloudCollection = true
                    )
                }
                else -> FocusedItemPreview(
                    hub = LauncherHub.ROMM,
                    title = "RomM Server",
                    subtitle = state.serverUrl,
                    description = "Press Y to sync your server library or configure in Settings.",
                    badgeText = "ROMM"
                )
            }
            else -> FocusedItemPreview(
                hub = LauncherHub.ROMM,
                title = "RomM Server",
                subtitle = "Not configured",
                description = "Connect your self-hosted RomM server and sign in.",
                badgeText = "ROMM"
            )
        }
        coordinator.publishFocusedPreview(preview)
    }

    private data class DbAndQueueSnapshot(
        val consoles: List<ConsoleInfo>,
        val cloudGames: List<GameItem>,
        val localGames: List<GameItem>,
        val queueItems: List<DownloadQueueItem>,
        val serverPlatforms: List<RommPlatformRecord>
    )

    private data class ExternalRommSnapshot(
        val serverUrl: String,
        val username: String,
        val password: String,
        val apiToken: String,
        val authMode: RommAuthMode,
        val effectiveRomFolder: String?,
        val dbConsoles: List<ConsoleInfo>,
        val cloudGames: List<GameItem>,
        val localGames: List<GameItem>,
        val queueItems: List<DownloadQueueItem>,
        val serverPlatforms: List<RommPlatformRecord>,
        val activeConsoleConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig,
        val activeGamesConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig,
        val consoleSortOrder: com.kvn92.arcds.data.model.ConsoleSortOrder,
        val prefer3dBoxArt: Boolean
    )

    private data class RommBaseCatalog(
        val serverUrl: String,
        val username: String,
        val password: String,
        val apiToken: String,
        val authMode: RommAuthMode,
        val effectiveRomFolder: String?,
        val allCloud: List<GameItem>,
        val allCloudIds: Set<String>,
        val localGamesCount: Int,
        val rommConsoles: List<ConsoleInfo>,
        val deckItems: List<LibraryDeckItem>,
        val installedIds: Set<String>,
        val filters: List<RommSystemFilterOption>,
        val queueByGame: Map<String, DownloadQueueItem>,
        val activeQueueCount: Int,
        val activeDownloadItem: DownloadQueueItem?,
        val previewCoverUrlsByDeckId: Map<String, List<String>>,
        val bestGamesByConsoleId: Map<String, List<com.kvn92.arcds.ui.components.ConsoleBestGameShowcase>>,
        val consoleScreenConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig,
        val gamesScreenConfig: com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig,
        val consoleSortOrder: com.kvn92.arcds.data.model.ConsoleSortOrder,
        val prefer3dBoxArt: Boolean
    )

    private data class ComputedRommState(
        val catalog: RommBaseCatalog,
        val controls: RommQueryControls,
        val selectedConsole: ConsoleInfo?,
        val isViewingAll: Boolean,
        val inDetail: Boolean,
        val validSelectedConsoleId: String?,
        val detailGames: List<GameItem>,
        val validBatchIds: Set<String>,
        val pendingFocusIndex: Int?,
        val detailAlphabetBar: AlphabetBarState,
        val downloadState: RommDownloadState
    )

    private data class RommQueryControls(
        val selectedConsoleId: String? = null,
        val isViewingAllFolder: Boolean = false,
        val sortOption: LibrarySortOption = LibrarySortOption.TITLE_ASC,
        val installFilter: RommInstallFilter = RommInstallFilter.ALL,
        val isBatchMode: Boolean = false,
        val selectedGameIds: Set<String> = emptySet(),
        val pendingFocusGameId: String? = null,
        val detailTargetIndex: Int? = null,
        val returnDeckIndex: Int? = null,
        val resetFocusToken: Long = 0L
    )

    companion object {
        const val ROMM_COLUMNS = GamesGridLayoutMath.COLUMNS
        const val ROMM_ITEMS_PER_PAGE = GamesGridLayoutMath.ITEMS_PER_PAGE
    }
}
