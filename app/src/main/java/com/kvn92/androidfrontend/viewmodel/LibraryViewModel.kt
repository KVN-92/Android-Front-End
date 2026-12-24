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
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.LibraryQueryEngine
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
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
import com.kvn92.androidfrontend.data.model.AlphabetBarState
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.DiscEntry
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameCollection
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LayoutDensityPreset
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.LibrarySortOption
import com.kvn92.androidfrontend.data.model.LocalArtSlot
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.LayeredArtworkScraper
import com.kvn92.androidfrontend.data.remote.impl.RetroAchievementsJsonParser
import com.kvn92.androidfrontend.data.remote.impl.mergeOnto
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
    val selectedConsole: ConsoleInfo? = null,
    val selectedSmartCollection: SmartCollectionType? = null,
    val selectedCustomCollection: GameCollection? = null,
    val collections: List<GameCollection> = emptyList(),
    val smartCollectionCounts: Map<SmartCollectionType, Int> = emptyMap(),
    val gamesInConsole: List<GameItem> = emptyList(),
    val collectionApps: List<InstalledAppInfo> = emptyList(),
    val sortOption: LibrarySortOption = LibrarySortOption.TITLE_ASC,
    val filterOption: LibraryFilterOption = LibraryFilterOption.ALL,
    val isBatchMode: Boolean = false,
    val selectedBatchGameIds: Set<String> = emptySet(),
    val topSectionRow: Int = 1, // 0 = Collections strip, 1 = Consoles grid
    val focusedCollectionIndex: Int = 0,
    val focusedIndex: Int = 0,
    val columns: Int = 3,
    val layoutDensity: LayoutDensityPreset = LayoutDensityPreset.BALANCED,
    val romRootFolderUri: String? = null,
    val hasScannedLibrary: Boolean = false,
    val actionMenuGame: GameItem? = null,
    val discPickerGame: GameItem? = null,
    val discPickerOptions: List<DiscEntry> = emptyList(),
    val showCreateCollectionDialog: Boolean = false,
    val availableEmulatorOptionsForMenu: List<EmulatorOptionUi> = emptyList(),
    val availableRetroArchCoresForMenu: List<String> = emptyList(),
    val alphabetBar: AlphabetBarState = AlphabetBarState()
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
                appStorageManager.storageState
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val dbConsoles = values[0] as List<com.kvn92.androidfrontend.data.local.entity.ConsoleEntity>
                @Suppress("UNCHECKED_CAST")
                val dbGames = values[1] as List<com.kvn92.androidfrontend.data.local.entity.GameEntity>
                val prefs = values[2] as com.kvn92.androidfrontend.data.local.LauncherPreferences
                latestDefaultAppLaunchScreen = prefs.defaultAppLaunchScreen
                @Suppress("UNCHECKED_CAST")
                val profiles = values[3] as List<com.kvn92.androidfrontend.data.local.entity.EmulatorProfileEntity>
                @Suppress("UNCHECKED_CAST")
                val collections = values[4] as List<GameCollection>

                allProfiles = profiles.map { it.toModel() }
                val hasScanned = dbConsoles.isNotEmpty() || dbGames.isNotEmpty()
                val consoles = dbConsoles.map { it.toModel() }
                val games = dbGames.map { it.toModel() }

                allGames = games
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
                val collectionsStripSize = 1 + SmartCollectionType.entries.size + collections.size
                val safeColIdx = if (collectionsStripSize > 0) {
                    current.focusedCollectionIndex.coerceIn(0, collectionsStripSize - 1)
                } else {
                    0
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
                    selectedConsole = selectedConsole,
                    selectedCustomCollection = selectedCustom,
                    collections = collections,
                    smartCollectionCounts = smartCounts,
                    gamesInConsole = detailGames,
                    collectionApps = detailApps,
                    focusedIndex = safeIndex,
                    focusedCollectionIndex = safeColIdx,
                    columns = prefs.layoutDensity.compactGridColumns,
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
                if (coordinator.activeHub.value == LauncherHub.LIBRARY) {
                    publishCurrentFocus()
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

    override fun onBack(): Boolean {
        val state = _uiState.value
        if (state.discPickerGame != null) {
            dismissDiscPicker()
            return true
        }
        if (state.showCreateCollectionDialog) {
            dismissCreateCollectionDialog()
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
        if (state.actionMenuGame != null || state.discPickerGame != null || state.showCreateCollectionDialog) {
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

    private fun handleTopLevelInput(state: LibraryUiState, command: ControllerCommand) {
        val stripCount = 1 + SmartCollectionType.entries.size + state.collections.size
        val consoleCount = state.consoles.size
        val cols = state.columns.coerceAtLeast(1)

        if (state.topSectionRow == 0) {
            when (command) {
                ControllerCommand.MOVE_LEFT -> {
                    if (state.focusedCollectionIndex <= 0) {
                        haptics.boundaryThud()
                    } else {
                        _uiState.update { it.copy(focusedCollectionIndex = it.focusedCollectionIndex - 1) }
                        haptics.tick()
                        publishCurrentFocus()
                    }
                }
                ControllerCommand.MOVE_RIGHT -> {
                    if (state.focusedCollectionIndex >= stripCount - 1) {
                        haptics.boundaryThud()
                    } else {
                        _uiState.update { it.copy(focusedCollectionIndex = it.focusedCollectionIndex + 1) }
                        haptics.tick()
                        publishCurrentFocus()
                    }
                }
                ControllerCommand.MOVE_DOWN -> {
                    if (consoleCount > 0) {
                        _uiState.update { it.copy(topSectionRow = 1, focusedIndex = it.focusedIndex.coerceIn(0, consoleCount - 1)) }
                        haptics.tick()
                        publishCurrentFocus()
                    } else {
                        haptics.boundaryThud()
                    }
                }
                ControllerCommand.MOVE_UP -> haptics.boundaryThud()
                ControllerCommand.CONFIRM -> {
                    openCollectionAtStripIndex(state.focusedCollectionIndex)
                }
                else -> Unit
            }
        } else {
            if (consoleCount == 0) {
                if (command == ControllerCommand.MOVE_UP) {
                    _uiState.update { it.copy(topSectionRow = 0) }
                    haptics.tick()
                    publishCurrentFocus()
                } else {
                    haptics.boundaryThud()
                }
                return
            }
            val idx = state.focusedIndex
            when (command) {
                ControllerCommand.MOVE_LEFT -> moveTo(idx - 1, consoleCount)
                ControllerCommand.MOVE_RIGHT -> moveTo(idx + 1, consoleCount)
                ControllerCommand.MOVE_UP -> {
                    if (idx < cols) {
                        _uiState.update { it.copy(topSectionRow = 0) }
                        haptics.tick()
                        publishCurrentFocus()
                    } else {
                        moveTo(idx - cols, consoleCount)
                    }
                }
                ControllerCommand.MOVE_DOWN -> moveTo(idx + cols, consoleCount)
                ControllerCommand.CONFIRM -> openConsole(state.consoles[idx].id)
                else -> Unit
            }
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        if (state.actionMenuGame != null || state.discPickerGame != null || state.showCreateCollectionDialog) {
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
                    if (count > 0) jumpTo(count - 1, count) else haptics.boundaryThud()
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
                    _uiState.update { it.copy(topSectionRow = 0) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.NEXT_HUB -> {
                if (state.isInDetailView) {
                    cycleFilter()
                } else {
                    _uiState.update { it.copy(topSectionRow = 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.TRIGGER_L2 -> {
                if (state.isInDetailView) {
                    handleDetailTrigger(state, forward = false)
                } else {
                    val count = state.consoles.size
                    jumpTo((state.focusedIndex - state.columns * 2).coerceAtLeast(0), count)
                }
            }
            ControllerCommand.TRIGGER_R2 -> {
                if (state.isInDetailView) {
                    handleDetailTrigger(state, forward = true)
                } else {
                    val count = state.consoles.size
                    jumpTo((state.focusedIndex + state.columns * 2).coerceAtMost((count - 1).coerceAtLeast(0)), count)
                }
            }
            ControllerCommand.ACTION_X -> {
                if (!state.isInDetailView) {
                    if (state.topSectionRow == 0) {
                        openCollectionAtStripIndex(state.focusedCollectionIndex)
                    } else {
                        val console = state.consoles.getOrNull(state.focusedIndex) ?: return
                        openConsole(console.id)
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
            val custom = _uiState.value.collections.getOrNull(smartIndex - smartEntries.size) ?: return
            openCustomCollection(custom.id)
        }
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
        val console = _uiState.value.consoles.firstOrNull { it.id == consoleId } ?: return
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
        val previousConsoleId = _uiState.value.selectedConsole?.id
        val restoredIndex = if (previousConsoleId != null) {
            _uiState.value.consoles.indexOfFirst { it.id == previousConsoleId }.coerceAtLeast(0)
        } else {
            _uiState.value.focusedIndex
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
                topSectionRow = if (previousConsoleId != null) 1 else 0,
                focusedIndex = restoredIndex,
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
                availableEmulatorOptionsForMenu = emuOptions,
                availableRetroArchCoresForMenu = cores,
                alphabetBar = it.alphabetBar.copy(isFocused = false)
            )
        }
        haptics.confirm()
    }

    fun dismissGameActionMenu() {
        _uiState.update { it.copy(actionMenuGame = null) }
    }

    fun dismissDiscPicker() {
        _uiState.update { it.copy(discPickerGame = null, discPickerOptions = emptyList()) }
    }

    fun openCreateCollectionDialog() {
        _uiState.update { it.copy(showCreateCollectionDialog = true, alphabetBar = it.alphabetBar.copy(isFocused = false)) }
    }

    fun dismissCreateCollectionDialog() {
        _uiState.update { it.copy(showCreateCollectionDialog = false) }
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
        _uiState.update { it.copy(topSectionRow = 1, focusedIndex = index) }
        openConsole(console.id)
    }

    fun onSmartCollectionTapped(type: SmartCollectionType) {
        _uiState.update { it.copy(topSectionRow = 0, focusedCollectionIndex = 1 + type.ordinal) }
        openSmartCollection(type)
    }

    fun onCustomCollectionTapped(index: Int) {
        val col = _uiState.value.collections.getOrNull(index) ?: return
        _uiState.update {
            it.copy(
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
            dismissGameActionMenu()
            _uiState.update {
                it.copy(
                    discPickerGame = game,
                    discPickerOptions = discs,
                    alphabetBar = it.alphabetBar.copy(isFocused = false)
                )
            }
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
        val discs = MultiDiscGrouper.decodeDiscs(game.discUrisJson)
        if (discs.size >= 2) {
            _uiState.update { it.copy(discPickerGame = game, discPickerOptions = discs) }
        } else {
            launchGame(game)
        }
    }

    private fun launchGame(game: GameItem, overrideRomUri: String? = null) {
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

        viewModelScope.launch {
            val gameToLaunch = game

            when (val result = emulatorLauncher.launchGame(gameToLaunch, overrideRomUri)) {
                is EmulatorLaunchResult.Launched -> {
                    playSessionTracker.onGameLaunched(gameToLaunch, result.emulatorName)
                    coordinator.postMessage("Launching ${gameToLaunch.displayTitle} in ${result.emulatorName}...")
                }
                is EmulatorLaunchResult.OpenedAppFallback -> {
                    playSessionTracker.onGameLaunched(gameToLaunch, result.emulatorName)
                    coordinator.postMessage(result.tipMessage)
                }
                is EmulatorLaunchResult.NotInstalled -> {
                    coordinator.postMessage(
                        "Install ${result.suggestedEmulators.joinToString(" / ")} to play ${result.consoleName} games."
                    )
                }
                is EmulatorLaunchResult.Failed -> {
                    coordinator.postMessage(result.message)
                }
            }
        }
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
            coordinator.postMessage("Could not launch $packageName.")
        }
    }

    private fun computeDetailItems(
        selectedConsole: ConsoleInfo?,
        selectedSmart: SmartCollectionType?,
        selectedCustom: GameCollection?,
        games: List<GameItem>,
        sort: LibrarySortOption,
        filter: LibraryFilterOption
    ): Pair<List<GameItem>, List<InstalledAppInfo>> = when {
        selectedConsole != null -> {
            val base = games.filter { it.consoleId == selectedConsole.id }
            LibraryQueryEngine.applySortAndFilter(base, sort, filter) to emptyList()
        }
        selectedSmart != null -> {
            val smart = LibraryQueryEngine.resolveSmartCollection(selectedSmart, games)
            LibraryQueryEngine.applySortAndFilter(smart, sort, LibraryFilterOption.ALL) to emptyList()
        }
        selectedCustom != null -> {
            val keys = selectedCustom.itemKeys.toSet()
            val matchedGames = games.filter { "game:${it.id}" in keys }
            val matchedApps = allInstalledApps.filter { "app:${it.shortcut.packageName}" in keys }
            LibraryQueryEngine.applySortAndFilter(matchedGames, sort, filter) to matchedApps
        }
        else -> emptyList<GameItem>() to emptyList()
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
                    val isCloud = game.romUri?.startsWith("romm://") == true
                    val raMatch = RetroAchievementsJsonParser.findMatchingRecentGame(
                        retroAchievementsClient.profileFeed.value,
                        game.displayTitle
                    )
                    val discCount = MultiDiscGrouper.decodeDiscs(game.discUrisJson).size.coerceAtLeast(1)
                    val contextLabel = state.selectedConsole?.name
                        ?: state.selectedSmartCollection?.label
                        ?: state.selectedCustomCollection?.name
                        ?: game.consoleId.uppercase()
                    FocusedItemPreview(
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
                        achievementLabel = raMatch?.let { m -> "RA ${m.unlockedCount}/${m.totalCount}" },
                        isCloudOnlyRom = isCloud,
                        gameId = game.id,
                        consoleId = game.consoleId,
                        discCount = discCount,
                        raGameId = game.raGameIdOverride ?: raMatch?.gameId,
                        guideUri = game.guideUriOverride,
                        notes = game.notes,
                        clearLogoUrl = game.clearLogoUrl,
                        screenshotUrl = game.screenshotUrl,
                        developer = game.developer,
                        publisher = game.publisher,
                        genre = game.genre,
                        players = game.players,
                        rating = game.rating,
                        playStatus = game.playStatusEnum
                    )
                } else {
                    val app = state.collectionApps.getOrNull(state.focusedIndex - state.gamesInConsole.size)
                    app?.let {
                        FocusedItemPreview(
                            hub = LauncherHub.LIBRARY,
                            title = it.shortcut.label,
                            subtitle = if (it.shortcut.isGame) "Android Game" else "Android App",
                            description = it.shortcut.packageName,
                            badgeText = if (it.shortcut.isGame) "GAME" else "APP",
                            playTimeMinutes = it.shortcut.playTimeMinutes,
                            canLaunch = true,
                            launchTargetId = "app:${it.shortcut.packageName}",
                            appPackageName = it.shortcut.packageName
                        )
                    }
                }
            }
            state.topSectionRow == 0 -> {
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
                    if (smartIndex < smart.size) {
                        val type = smart[smartIndex]
                        val count = state.smartCollectionCounts[type] ?: 0
                        FocusedItemPreview(
                            hub = LauncherHub.LIBRARY,
                            title = type.label,
                            subtitle = "Smart Collection • $count games",
                            description = "Automatically updates as you play, favorite, and tag games across your library.",
                            badgeText = "AUTO"
                        )
                    } else {
                        val col = state.collections.getOrNull(smartIndex - smart.size)
                        col?.let {
                            FocusedItemPreview(
                                hub = LauncherHub.LIBRARY,
                                title = it.name,
                                subtitle = "Custom Collection • ${it.itemKeys.size} items",
                                description = if (it.isPinnedToHome) "Pinned to the front of your collections strip." else "Open to view ROMs and Android games in this playlist.",
                                badgeText = if (it.isPinnedToHome) "PIN" else "LIST"
                            )
                        }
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
}
