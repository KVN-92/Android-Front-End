package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AppStorageManager
import com.kvn92.androidfrontend.core.system.EsdeNaming
import com.kvn92.androidfrontend.core.system.LibraryQueryEngine
import com.kvn92.androidfrontend.core.system.RomDownloadQueueManager
import com.kvn92.androidfrontend.core.system.RomFilenameParser
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.AlphabetBarState
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.data.model.BuiltInLibraryFolderKind
import com.kvn92.androidfrontend.data.model.ConsoleDecksLayoutMath
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.data.model.LibrarySortOption
import com.kvn92.androidfrontend.data.model.RommAuthMode
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.RommDownloadState
import com.kvn92.androidfrontend.data.remote.impl.RommJsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
        catalog: BuiltInConsoleCatalog
    ): Pair<List<ConsoleInfo>, List<LibraryDeckItem>> {
        if (cloudGames.isEmpty()) return emptyList<ConsoleInfo>() to emptyList()
        val counts = cloudGames.groupingBy { it.consoleId }.eachCount()
        val dbById = dbConsoles.associateBy { it.id }

        val consoles = counts.entries
            .filter { it.value > 0 }
            .map { (consoleId, count) ->
                val spec = catalog.getSpecById(consoleId)
                    ?: catalog.getSpecById(consoleId.removePrefix("romm_"))
                if (spec != null) {
                    spec.info.copy(gameCount = count, logoUrl = null)
                } else {
                    val existing = dbById[consoleId]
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

        val decks = listOf(
            LibraryDeckItem.BuiltInFolder(
                kind = BuiltInLibraryFolderKind.ALL,
                gameCount = cloudGames.size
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
    val rommLoginAuthMode: RommAuthMode = RommAuthMode.ACCOUNT,
    val rommLoginSlot: RommLoginSlot = RommLoginSlot.SERVER_URL,
    val rommLoginActivationPulse: Long = 0L,
    val rommLoginActivatedSlot: RommLoginSlot? = null
) {
    val isInDetailView: Boolean
        get() = isViewingAllFolder || selectedConsole != null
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
    private val consoleCatalog: BuiltInConsoleCatalog = BuiltInConsoleCatalog()
) : ViewModel(), HubInputHandler {

    private val _localControls = MutableStateFlow(RommLocalControls())
    private val _uiState = MutableStateFlow(RommUiState())
    val uiState: StateFlow<RommUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.ROMM, this)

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
                val gameId = item.targetKey.removePrefix("game:")
                val consoleId = item.consoleId
                coordinator.selectHub(LauncherHub.ROMM)
                _localControls.update { current ->
                    current.copy(
                        selectedConsoleId = consoleId,
                        isViewingAllFolder = consoleId == null,
                        installFilter = RommInstallFilter.ALL,
                        isBatchMode = false,
                        selectedGameIds = emptySet(),
                        focusedIndex = 0,
                        pendingFocusGameId = gameId
                    )
                }
            }
        }

        val externalSnapshot = combine(
            preferencesDataSource.preferencesFlow,
            appStorageManager.storageState,
            consoleDao.observeAll(),
            gameDao.observeAll(),
            romDownloadQueueManager.queueItems
        ) { prefs, _, consoles, games, queueItems ->
            ExternalRommSnapshot(
                serverUrl = prefs.rommBaseUrl,
                username = prefs.rommUsername,
                password = prefs.rommPassword,
                apiToken = prefs.rommApiToken,
                authMode = prefs.rommAuthMode,
                effectiveRomFolder = appStorageManager.resolveEffectiveRomFolderUri(prefs.romRootFolderUri),
                dbConsoles = consoles.map { it.toModel() },
                games = games.map { it.toModel() }.filter { !it.isHidden },
                queueItems = queueItems
            )
        }

        viewModelScope.launch {
            var initializedAuthModeFromPrefs = false
            combine(externalSnapshot, _localControls) { ext, controls ->
                val allCloud = ext.games
                    .filter { LibraryQueryEngine.isCloudOnlyGame(it) }
                    .sortedWith(
                        compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                            .thenBy { it.displayTitle.lowercase() }
                    )
                val localGames = ext.games.filter { LibraryQueryEngine.isLocalGame(it) }
                val localCount = localGames.size

                val (rommConsoles, deckItems) = RommDeckHelper.buildRommConsolesAndDecks(
                    cloudGames = allCloud,
                    dbConsoles = ext.dbConsoles,
                    catalog = consoleCatalog
                )
                val installedIds = RommDeckHelper.computeLocallyInstalledCloudIds(
                    cloudGames = allCloud,
                    localGames = localGames,
                    queueItems = ext.queueItems
                )
                val consoleLabels = rommConsoles.associate { it.id to it.shortName }
                val filters = RommFilterHelper.buildFilters(allCloud, consoleLabels)

                val selectedConsole = controls.selectedConsoleId?.let { id ->
                    rommConsoles.firstOrNull { it.id == id }
                }
                val isViewingAll = controls.isViewingAllFolder && allCloud.isNotEmpty()
                val inDetail = isViewingAll || selectedConsole != null
                val validSelectedConsoleId = selectedConsole?.id

                val detailGames = if (inDetail) {
                    RommDeckHelper.filterAndSortDetailGames(
                        cloudGames = allCloud,
                        selectedConsoleId = validSelectedConsoleId,
                        installFilter = controls.installFilter,
                        sortOption = controls.sortOption,
                        installedIds = installedIds
                    )
                } else {
                    emptyList()
                }
                val validBatchIds = controls.selectedGameIds.intersect(allCloud.mapTo(HashSet()) { it.id })

                val queueByGame = ext.queueItems.associateBy { it.gameId }
                val activeQueueCount = ext.queueItems.count { it.status.isActive }
                val activeDownloadItem = ext.queueItems.firstOrNull { it.status == DownloadQueueStatus.DOWNLOADING }

                val current = _uiState.value
                val safeDeckIndex = if (deckItems.isNotEmpty()) {
                    controls.deckFocusedIndex.coerceIn(0, deckItems.lastIndex)
                } else {
                    0
                }
                val resolvedDetailIndex = controls.pendingFocusGameId?.let { targetId ->
                    detailGames.indexOfFirst { it.id == targetId }.takeIf { it >= 0 }
                } ?: controls.focusedIndex
                val safeIndex = if (inDetail) {
                    if (detailGames.isNotEmpty()) resolvedDetailIndex.coerceIn(0, detailGames.lastIndex) else 0
                } else {
                    safeDeckIndex
                }
                if (controls.pendingFocusGameId != null && inDetail && detailGames.isNotEmpty()) {
                    _localControls.update {
                        if (it.pendingFocusGameId == controls.pendingFocusGameId) {
                            it.copy(focusedIndex = safeIndex, pendingFocusGameId = null)
                        } else {
                            it
                        }
                    }
                }
                val alphabetBar = if (inDetail) {
                    buildAlphabetBar(
                        games = detailGames,
                        focusedIndex = safeIndex,
                        sortOption = controls.sortOption,
                        isBarFocused = current.alphabetBar.isFocused && detailGames.isNotEmpty(),
                        pulseToken = current.alphabetBar.jumpPulseToken
                    )
                } else {
                    AlphabetBarState()
                }
                val nextAuthMode = if (!initializedAuthModeFromPrefs) {
                    initializedAuthModeFromPrefs = true
                    ext.authMode
                } else {
                    current.rommLoginAuthMode
                }
                current.copy(
                    serverUrl = ext.serverUrl,
                    username = ext.username,
                    password = ext.password,
                    apiToken = ext.apiToken,
                    rommLoginAuthMode = nextAuthMode,
                    isConfigured = ext.serverUrl.isNotBlank(),
                    hasRomFolder = !ext.effectiveRomFolder.isNullOrBlank(),
                    romRootFolderUri = ext.effectiveRomFolder,
                    consoles = rommConsoles,
                    deckItems = deckItems,
                    selectedConsole = selectedConsole,
                    isViewingAllFolder = isViewingAll,
                    deckFocusedIndex = safeDeckIndex,
                    cloudGames = detailGames,
                    totalCloudCount = allCloud.size,
                    localGamesCount = localCount,
                    platformCount = rommConsoles.size,
                    systemFilters = filters,
                    selectedConsoleId = validSelectedConsoleId,
                    sortOption = controls.sortOption,
                    installFilter = controls.installFilter,
                    locallyInstalledGameIds = installedIds,
                    isBatchMode = controls.isBatchMode && inDetail,
                    selectedGameIds = validBatchIds,
                    queueStatusesByGameId = queueByGame,
                    activeQueueCount = activeQueueCount,
                    activeDownloadItem = activeDownloadItem,
                    downloadState = rommClient.downloadState.value,
                    focusedIndex = safeIndex,
                    alphabetBar = alphabetBar
                )
            }.collect { updated ->
                _uiState.value = updated
                if (coordinator.activeHub.value == LauncherHub.ROMM) {
                    publishCurrentFocus()
                }
            }
        }
    }

    override fun onHubActivated() {
        publishCurrentFocus()
    }

    override fun onBack(): Boolean {
        val state = _uiState.value
        if (!state.isConfigured) return false
        if (state.isInDetailView && state.alphabetBar.isFocused) {
            setAlphabetBarFocused(false)
            return true
        }
        if (state.isBatchMode) {
            _localControls.update { it.copy(isBatchMode = false, selectedGameIds = emptySet()) }
            return true
        }
        if (state.isInDetailView) {
            closeDetailView()
            return true
        }
        return false
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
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

        if (!state.isInDetailView) {
            handleLandingInput(state, command)
            return
        }

        val count = state.cloudGames.size
        if (state.alphabetBar.isFocused) {
            when (command) {
                ControllerCommand.MOVE_UP,
                ControllerCommand.RIGHT_STICK_UP -> stepAlphabetLetter(forward = false, pulseBubble = false)
                ControllerCommand.MOVE_DOWN,
                ControllerCommand.RIGHT_STICK_DOWN -> stepAlphabetLetter(forward = true, pulseBubble = false)
                ControllerCommand.MOVE_LEFT,
                ControllerCommand.RIGHT_STICK_LEFT,
                ControllerCommand.CONFIRM -> {
                    setAlphabetBarFocused(false)
                    haptics.tick()
                }
                ControllerCommand.MOVE_RIGHT,
                ControllerCommand.RIGHT_STICK_RIGHT -> haptics.boundaryThud()
                else -> Unit
            }
            return
        }

        val cols = ROMM_COLUMNS
        val idx = state.focusedIndex
        when (command) {
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> {
                if (count == 0 || idx <= 0) {
                    haptics.boundaryThud()
                } else {
                    updateFocusIndex(idx - 1)
                }
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                val atRowRightEdge = count == 0 || idx >= count - 1 || (idx % cols) == (cols - 1)
                if (atRowRightEdge) {
                    if (state.alphabetBar.showLetters) {
                        setAlphabetBarFocused(true)
                        haptics.tick()
                    } else {
                        haptics.boundaryThud()
                    }
                } else {
                    updateFocusIndex(idx + 1)
                }
            }
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                val target = idx - cols
                if (count == 0 || target < 0) {
                    haptics.boundaryThud()
                } else {
                    updateFocusIndex(target)
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (count == 0) {
                    haptics.boundaryThud()
                } else {
                    val target = idx + cols
                    if (target < count) {
                        updateFocusIndex(target)
                    } else if ((idx / cols) < ((count - 1) / cols)) {
                        updateFocusIndex(count - 1)
                    } else {
                        haptics.boundaryThud()
                    }
                }
            }
            ControllerCommand.CONFIRM -> {
                val game = state.cloudGames.getOrNull(state.focusedIndex)
                if (game != null) {
                    if (state.isBatchMode) {
                        toggleSelection(game.id)
                    } else {
                        downloadCloudGame(game)
                    }
                } else if (state.isConfigured) {
                    syncLibrary()
                } else {
                    coordinator.selectHub(LauncherHub.SETTINGS)
                }
            }
            else -> Unit
        }
    }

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
        when (command) {
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> moveToDeckItem(idx - 1, count)
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> moveToDeckItem(idx + 1, count)
            ControllerCommand.CONFIRM -> activateDeckItem(idx)
            else -> Unit
        }
    }

    private fun moveToDeckItem(target: Int, count: Int) {
        if (target !in 0 until count) {
            haptics.boundaryThud()
            return
        }
        _localControls.update { it.copy(deckFocusedIndex = target, focusedIndex = target) }
        _uiState.update { it.copy(deckFocusedIndex = target, focusedIndex = target) }
        haptics.tick()
        publishCurrentFocus()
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
        _localControls.update { it.copy(deckFocusedIndex = index, focusedIndex = index) }
        _uiState.update { it.copy(deckFocusedIndex = index, focusedIndex = index) }
        activateDeckItem(index)
    }

    fun openAllFolder() {
        haptics.confirm()
        _localControls.update {
            it.copy(
                selectedConsoleId = null,
                isViewingAllFolder = true,
                isBatchMode = false,
                selectedGameIds = emptySet(),
                focusedIndex = 0,
                pendingFocusGameId = null
            )
        }
    }

    fun openConsole(consoleId: String) {
        val consoleIdx = _uiState.value.deckItems.indexOfFirst { it.id == "console:$consoleId" }
        haptics.confirm()
        _localControls.update { current ->
            current.copy(
                selectedConsoleId = consoleId,
                isViewingAllFolder = false,
                isBatchMode = false,
                selectedGameIds = emptySet(),
                deckFocusedIndex = if (consoleIdx >= 0) consoleIdx else current.deckFocusedIndex,
                focusedIndex = 0,
                pendingFocusGameId = null
            )
        }
    }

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
        _localControls.update {
            it.copy(
                selectedConsoleId = null,
                isViewingAllFolder = false,
                isBatchMode = false,
                selectedGameIds = emptySet(),
                deckFocusedIndex = restoredIdx,
                focusedIndex = restoredIdx,
                pendingFocusGameId = null
            )
        }
        _uiState.update {
            it.copy(
                selectedConsole = null,
                isViewingAllFolder = false,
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

        if (!state.isInDetailView) {
            val count = state.deckItems.size
            when (command) {
                ControllerCommand.PREV_HUB,
                ControllerCommand.TRIGGER_L2 -> {
                    if (count > 0) {
                        val target = (state.deckFocusedIndex - ConsoleDecksLayoutMath.ITEMS_PER_PAGE).coerceAtLeast(0)
                        moveToDeckItem(target, count)
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.NEXT_HUB,
                ControllerCommand.TRIGGER_R2 -> {
                    if (count > 0) {
                        val target = (state.deckFocusedIndex + ConsoleDecksLayoutMath.ITEMS_PER_PAGE)
                            .coerceAtMost(count - 1)
                        moveToDeckItem(target, count)
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.LEFT_STICK_CLICK -> coordinator.requestOpenSearch()
                ControllerCommand.RIGHT_STICK_CLICK -> {
                    if (count > 0) moveToDeckItem(count - 1, count) else haptics.boundaryThud()
                }
                ControllerCommand.ACTION_Y -> syncLibrary()
                ControllerCommand.ACTION_X -> openDownloads()
                ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
                ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
                else -> Unit
            }
            return
        }

        val count = state.cloudGames.size
        when (command) {
            ControllerCommand.PREV_HUB -> cycleSort()
            ControllerCommand.NEXT_HUB -> cycleInstallFilter()
            ControllerCommand.LEFT_STICK_CLICK -> coordinator.requestOpenSearch()
            ControllerCommand.ACTION_X -> toggleBatchMode()
            ControllerCommand.ACTION_Y -> {
                if (state.isBatchMode && state.selectedGameIds.isNotEmpty()) {
                    downloadSelectedBatch()
                } else {
                    syncLibrary()
                }
            }
            ControllerCommand.TRIGGER_L2 -> {
                if (state.alphabetBar.showLetters) {
                    stepAlphabetLetter(forward = false, pulseBubble = true)
                } else if (count > 0) {
                    updateFocusIndex((state.focusedIndex - ROMM_ITEMS_PER_PAGE).coerceAtLeast(0))
                }
            }
            ControllerCommand.TRIGGER_R2 -> {
                if (state.alphabetBar.showLetters) {
                    stepAlphabetLetter(forward = true, pulseBubble = true)
                } else if (count > 0) {
                    updateFocusIndex((state.focusedIndex + ROMM_ITEMS_PER_PAGE).coerceAtMost(count - 1))
                }
            }
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            else -> Unit
        }
    }

    fun selectSystemFilter(consoleId: String?) {
        haptics.tick()
        _localControls.update {
            it.copy(
                selectedConsoleId = consoleId,
                isViewingAllFolder = consoleId == null,
                focusedIndex = 0,
                pendingFocusGameId = null
            )
        }
    }

    fun cycleSort() {
        val next = if (_uiState.value.sortOption == LibrarySortOption.TITLE_ASC) {
            LibrarySortOption.RELEASE_YEAR
        } else {
            LibrarySortOption.TITLE_ASC
        }
        haptics.tick()
        _localControls.update { it.copy(sortOption = next, focusedIndex = 0) }
        coordinator.postMessage("Sort: ${next.label}")
    }

    fun cycleInstallFilter() {
        val values = RommInstallFilter.entries
        val next = values[(_uiState.value.installFilter.ordinal + 1) % values.size]
        haptics.tick()
        _localControls.update { it.copy(installFilter = next, focusedIndex = 0) }
        coordinator.postMessage("Filter: ${next.label}")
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
        _localControls.update { current ->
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
        _localControls.update { current ->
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
                    _localControls.update { it.copy(isBatchMode = false, selectedGameIds = emptySet()) }
                    if (count > 0) {
                        coordinator.postMessage("Added $count game${if (count == 1) "" else "s"} to Downloads.")
                    } else {
                        coordinator.postMessage("Selected games are already queued in Downloads.")
                    }
                }
                .onFailure { err ->
                    coordinator.postMessage(err.message ?: "Could not queue downloads.")
                    coordinator.selectHub(LauncherHub.SETTINGS)
                }
        }
    }

    fun selectAlphabetBucket(bucket: Char) {
        val state = _uiState.value
        val target = state.alphabetBar.firstIndexByBucket[bucket] ?: return
        val nextPulse = state.alphabetBar.jumpPulseToken + 1
        _localControls.update { it.copy(focusedIndex = target) }
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                alphabetBar = buildAlphabetBar(
                    games = current.cloudGames,
                    focusedIndex = target,
                    sortOption = current.sortOption,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = nextPulse
                )
            )
        }
        haptics.tick()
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
                _uiState.update { it.copy(isSyncing = false, statusMessage = msg) }
                coordinator.postMessage(msg)
            }
        }
    }

    fun onGameTapped(index: Int) {
        val game = _uiState.value.cloudGames.getOrNull(index) ?: return
        _localControls.update { it.copy(focusedIndex = index) }
        _uiState.update { current ->
            current.copy(
                focusedIndex = index,
                alphabetBar = buildAlphabetBar(
                    games = current.cloudGames,
                    focusedIndex = index,
                    sortOption = current.sortOption,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        publishCurrentFocus()
        if (_uiState.value.isBatchMode) {
            toggleSelection(game.id)
        } else {
            downloadCloudGame(game)
        }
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
                    coordinator.postMessage(err.message ?: "Could not queue download.")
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
        _localControls.update { current ->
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
        _localControls.update { it.copy(focusedIndex = safeTarget) }
        _uiState.update { current ->
            current.copy(
                focusedIndex = safeTarget,
                alphabetBar = buildAlphabetBar(
                    games = current.cloudGames,
                    focusedIndex = safeTarget,
                    sortOption = current.sortOption,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = current.alphabetBar.jumpPulseToken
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
        _localControls.update { it.copy(focusedIndex = next.second) }
        _uiState.update { current ->
            current.copy(
                focusedIndex = next.second,
                alphabetBar = buildAlphabetBar(
                    games = current.cloudGames,
                    focusedIndex = next.second,
                    sortOption = current.sortOption,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = nextPulse
                )
            )
        }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun buildAlphabetBar(
        games: List<GameItem>,
        focusedIndex: Int,
        sortOption: LibrarySortOption,
        isBarFocused: Boolean,
        pulseToken: Int
    ): AlphabetBarState = AlphabetIndex.buildState(
        titles = games.map { it.displayTitle },
        focusedIndex = focusedIndex,
        itemsPerPage = ROMM_ITEMS_PER_PAGE,
        isAlphabeticalSort = sortOption == LibrarySortOption.TITLE_ASC,
        isBarFocused = isBarFocused,
        jumpPulseToken = pulseToken
    )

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
                        artUrl = game.boxArtUrl ?: game.heroArtUrl,
                        isCloudOnlyRom = true,
                        gameId = game.id,
                        consoleId = game.consoleId,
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
                    description = "Browse every ROM synced from your RomM server.",
                    badgeText = "ALL",
                    canLaunch = false
                )
                is LibraryDeckItem.ConsoleDeck -> {
                    val c = deck.console
                    FocusedItemPreview(
                        hub = LauncherHub.ROMM,
                        title = c.name,
                        subtitle = "${c.manufacturer} • ${c.gameCount} cloud ROMs",
                        description = c.bio,
                        badgeText = c.shortName,
                        releaseYear = c.releaseYear,
                        manufacturer = c.manufacturer,
                        canLaunch = true,
                        launchTargetId = "console:${c.id}",
                        artUrl = c.photoUrl,
                        consoleId = c.id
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

    private data class ExternalRommSnapshot(
        val serverUrl: String,
        val username: String,
        val password: String,
        val apiToken: String,
        val authMode: RommAuthMode,
        val effectiveRomFolder: String?,
        val dbConsoles: List<ConsoleInfo>,
        val games: List<GameItem>,
        val queueItems: List<DownloadQueueItem>
    )

    private data class RommLocalControls(
        val selectedConsoleId: String? = null,
        val isViewingAllFolder: Boolean = false,
        val deckFocusedIndex: Int = 0,
        val sortOption: LibrarySortOption = LibrarySortOption.TITLE_ASC,
        val installFilter: RommInstallFilter = RommInstallFilter.ALL,
        val isBatchMode: Boolean = false,
        val selectedGameIds: Set<String> = emptySet(),
        val focusedIndex: Int = 0,
        val pendingFocusGameId: String? = null
    )

    companion object {
        const val ROMM_COLUMNS = GamesGridLayoutMath.COLUMNS
        const val ROMM_ITEMS_PER_PAGE = GamesGridLayoutMath.ITEMS_PER_PAGE
    }
}
