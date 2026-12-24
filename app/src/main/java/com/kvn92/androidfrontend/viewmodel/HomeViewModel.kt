package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.di.Pass1PreviewCatalog
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.EmulatorLaunchResult
import com.kvn92.androidfrontend.core.system.EmulatorLauncher
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.core.system.VideoSnapResolver
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.CollectionDao
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.toEntity
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameCollection
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.HeroStageMode
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.LayoutDensityPreset
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.RetroAchievementsJsonParser
import com.kvn92.androidfrontend.data.remote.impl.RommJsonParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val recentGames: List<GameItem> = emptyList(),
    val recentApps: List<InstalledAppInfo> = emptyList(),
    val highlightedConsoles: List<ConsoleInfo> = emptyList(),
    val pinnedCollections: List<GameCollection> = emptyList(),
    val focusedRow: Int = 0,
    val focusedCol: Int = 0,
    val showPreviewPlaceholders: Boolean = true,
    val themePack: ConsoleThemePack = ConsoleThemePack.OBSIDIAN_GLASS,
    val layoutDensity: LayoutDensityPreset = LayoutDensityPreset.BALANCED,
    val heroStageMode: HeroStageMode = HeroStageMode.FULL,
    val romRootFolderUri: String? = null,
    val activeHeroVideoUri: String? = null
)

class HomeViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val shortcutDao: ShortcutDao,
    private val emulatorProfileDao: EmulatorProfileDao,
    private val collectionDao: CollectionDao,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val emulatorLauncher: EmulatorLauncher,
    private val playSessionTracker: PlaySessionTracker,
    private val rommClient: HttpRommClient,
    private val retroAchievementsClient: HttpRetroAchievementsClient,
    private val videoSnapResolver: VideoSnapResolver,
    private val onOpenConsoleInLibrary: (String) -> Unit,
    private val onOpenCollectionInLibrary: (String) -> Unit = {}
) : ViewModel(), HubInputHandler {

    private var allProfiles: List<EmulatorProfile> = emptyList()
    private var videoResolveJob: Job? = null
    private var lastVideoLookupKey: String? = null

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.HOME, this)

        val collectionsFlow = combine(
            collectionDao.observeCollections(),
            collectionDao.observeAllItems()
        ) { cols, items ->
            val grouped = items.groupBy { it.collectionId }
            cols.filter { it.isPinnedToHome }.map { c ->
                GameCollection(
                    id = c.id,
                    name = c.name,
                    isPinnedToHome = true,
                    createdAtEpochMs = c.createdAtEpochMs,
                    itemKeys = grouped[c.id].orEmpty().map { it.itemKey }
                )
            }
        }

        viewModelScope.launch {
            combine(
                gameDao.observeAll(),
                consoleDao.observeAll(),
                shortcutDao.observeAppShortcuts(),
                preferencesDataSource.preferencesFlow,
                emulatorProfileDao.observeAll(),
                collectionsFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val games = values[0] as List<com.kvn92.androidfrontend.data.local.entity.GameEntity>
                @Suppress("UNCHECKED_CAST")
                val consoles = values[1] as List<com.kvn92.androidfrontend.data.local.entity.ConsoleEntity>
                @Suppress("UNCHECKED_CAST")
                val shortcuts = values[2] as List<com.kvn92.androidfrontend.data.local.entity.AppShortcutEntity>
                val prefs = values[3] as com.kvn92.androidfrontend.data.local.LauncherPreferences
                @Suppress("UNCHECKED_CAST")
                val profiles = values[4] as List<com.kvn92.androidfrontend.data.local.entity.EmulatorProfileEntity>
                @Suppress("UNCHECKED_CAST")
                val pinnedCols = values[5] as List<GameCollection>

                allProfiles = profiles.map { it.toModel() }

                val recentMap = shortcuts
                    .filter { it.lastLaunchedEpochMs != null }
                    .associate { it.packageName to (it.lastLaunchedEpochMs ?: 0L) }
                val pinnedPackages = shortcuts.filter { it.isPinnedToHome }.map { it.packageName }.toSet()
                val playTimeMap = shortcuts.associate { it.packageName to it.playTimeMinutes }

                val installed = systemBridge.loadInstalledApps(
                    recentLaunchMap = recentMap,
                    pinnedPackages = pinnedPackages,
                    playTimeMap = playTimeMap
                )
                val pinnedOrRecentApps = installed
                    .filter { it.shortcut.isPinnedToHome || it.shortcut.lastLaunchedEpochMs != null }
                    .sortedWith(
                        compareByDescending<InstalledAppInfo> { it.shortcut.isPinnedToHome }
                            .thenByDescending { it.shortcut.lastLaunchedEpochMs ?: 0L }
                    )
                    .take(8)

                val resolvedConsoles = if (consoles.isNotEmpty()) {
                    consoles.map { it.toModel() }
                } else if (prefs.showLayoutPreviewPlaceholders) {
                    Pass1PreviewCatalog.previewConsoles
                } else {
                    emptyList()
                }

                val visibleGames = games.map { it.toModel() }.filter { !it.isHidden }
                val resolvedGames = if (visibleGames.isNotEmpty()) {
                    visibleGames.take(8)
                } else if (prefs.showLayoutPreviewPlaceholders) {
                    Pass1PreviewCatalog.previewGames.take(6)
                } else {
                    emptyList()
                }

                val prev = _uiState.value
                HomeUiState(
                    recentGames = resolvedGames,
                    recentApps = pinnedOrRecentApps,
                    highlightedConsoles = resolvedConsoles,
                    pinnedCollections = pinnedCols,
                    focusedRow = prev.focusedRow,
                    focusedCol = prev.focusedCol,
                    showPreviewPlaceholders = prefs.showLayoutPreviewPlaceholders,
                    themePack = prefs.themePack,
                    layoutDensity = prefs.layoutDensity,
                    heroStageMode = prefs.heroStageMode,
                    romRootFolderUri = prefs.romRootFolderUri,
                    activeHeroVideoUri = if (prefs.heroStageMode == HeroStageMode.FULL) prev.activeHeroVideoUri else null
                )
            }.collect { merged ->
                val maxRow = maxRowIndex(merged)
                val safeRow = merged.focusedRow.coerceIn(0, maxRow)
                val rowCount = rowItemCount(merged, safeRow)
                val safeCol = if (rowCount > 0) merged.focusedCol.coerceIn(0, rowCount - 1) else 0
                _uiState.value = merged.copy(focusedRow = safeRow, focusedCol = safeCol)
                if (coordinator.activeHub.value == LauncherHub.HOME) {
                    publishCurrentFocus()
                }
            }
        }

        viewModelScope.launch {
            retroAchievementsClient.profileFeed.collect {
                if (coordinator.activeHub.value == LauncherHub.HOME) {
                    publishCurrentFocus()
                }
            }
        }

        viewModelScope.launch {
            coordinator.launchFocusedEvents.collect { preview ->
                if (preview.hub != LauncherHub.HOME) return@collect
                val target = preview.launchTargetId ?: return@collect
                when {
                    target.startsWith("app:") -> launchAppByPackage(target.removePrefix("app:"))
                    target.startsWith("game:") -> {
                        val gameId = target.removePrefix("game:")
                        val game = _uiState.value.recentGames.firstOrNull { it.id == gameId }
                        if (game != null) launchGameItem(game)
                    }
                    target.startsWith("console:") -> {
                        onOpenConsoleInLibrary(target.removePrefix("console:"))
                        coordinator.selectHub(LauncherHub.LIBRARY)
                    }
                    target.startsWith("collection:") -> {
                        onOpenCollectionInLibrary(target.removePrefix("collection:"))
                        coordinator.selectHub(LauncherHub.LIBRARY)
                    }
                }
            }
        }
    }

    override fun onHubActivated() {
        publishCurrentFocus()
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        val maxRow = maxRowIndex(state)

        when (command) {
            ControllerCommand.MOVE_LEFT -> {
                val count = rowItemCount(state, state.focusedRow)
                if (count == 0 || state.focusedCol <= 0) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(focusedCol = it.focusedCol - 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_RIGHT -> {
                val count = rowItemCount(state, state.focusedRow)
                if (count == 0 || state.focusedCol >= count - 1) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(focusedCol = it.focusedCol + 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_UP -> {
                if (state.focusedRow <= 0) {
                    haptics.boundaryThud()
                } else {
                    val newRow = state.focusedRow - 1
                    val newCount = rowItemCount(state, newRow)
                    val newCol = if (newCount > 0) state.focusedCol.coerceAtMost(newCount - 1) else 0
                    _uiState.update { it.copy(focusedRow = newRow, focusedCol = newCol) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_DOWN -> {
                if (state.focusedRow >= maxRow) {
                    haptics.boundaryThud()
                } else {
                    val newRow = state.focusedRow + 1
                    val newCount = rowItemCount(state, newRow)
                    val newCol = if (newCount > 0) state.focusedCol.coerceAtMost(newCount - 1) else 0
                    _uiState.update { it.copy(focusedRow = newRow, focusedCol = newCol) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.CONFIRM -> activateFocusedItem()
            else -> Unit
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        val count = rowItemCount(state, state.focusedRow)
        when (command) {
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            ControllerCommand.LEFT_STICK_CLICK -> coordinator.requestOpenSearch()
            ControllerCommand.TRIGGER_L2 -> {
                if (count == 0 || state.focusedCol <= 0) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(focusedCol = 0) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.RIGHT_STICK_CLICK,
            ControllerCommand.TRIGGER_R2 -> {
                val last = (count - 1).coerceAtLeast(0)
                if (count == 0 || state.focusedCol >= last) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(focusedCol = last) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.ACTION_X -> {
                haptics.confirm()
                when (state.focusedRow) {
                    0 -> {
                        val appsSize = state.recentApps.size
                        if (state.focusedCol < appsSize) {
                            val app = state.recentApps[state.focusedCol]
                            coordinator.postMessage("Package: ${app.shortcut.packageName}")
                        } else {
                            val game = state.recentGames.getOrNull(state.focusedCol - appsSize) ?: return
                            if (game.isPreviewPlaceholder) {
                                onOpenConsoleInLibrary(game.consoleId)
                                coordinator.selectHub(LauncherHub.LIBRARY)
                            } else {
                                coordinator.requestOpenGameMenu(game.id)
                            }
                        }
                    }
                    1 -> {
                        val console = state.highlightedConsoles.getOrNull(state.focusedCol) ?: return
                        onOpenConsoleInLibrary(console.id)
                        coordinator.selectHub(LauncherHub.LIBRARY)
                    }
                    2 -> {
                        val col = state.pinnedCollections.getOrNull(state.focusedCol) ?: return
                        onOpenCollectionInLibrary(col.id)
                        coordinator.selectHub(LauncherHub.LIBRARY)
                    }
                }
            }
            ControllerCommand.ACTION_Y -> {
                if (state.focusedRow == 0 && state.focusedCol >= state.recentApps.size) {
                    val gameIndex = state.focusedCol - state.recentApps.size
                    val game = state.recentGames.getOrNull(gameIndex) ?: return
                    haptics.confirm()
                    if (game.isPreviewPlaceholder) {
                        val toggled = !game.isFavorite
                        _uiState.update { current ->
                            current.copy(
                                recentGames = current.recentGames.mapIndexed { idx, item ->
                                    if (idx == gameIndex) item.copy(isFavorite = toggled) else item
                                }
                            )
                        }
                        coordinator.postMessage(if (toggled) "Pinned favorite on ${game.displayTitle}." else "Removed favorite on ${game.displayTitle}.")
                    } else {
                        val nextFav = !game.isFavorite
                        viewModelScope.launch { gameDao.setFavorite(game.id, nextFav) }
                        coordinator.postMessage(if (nextFav) "Added ${game.displayTitle} to favorites." else "Removed ${game.displayTitle} from favorites.")
                    }
                    publishCurrentFocus()
                } else {
                    haptics.boundaryThud()
                }
            }
            else -> Unit
        }
    }

    fun focusAndActivateRecentApp(index: Int) {
        _uiState.update { it.copy(focusedRow = 0, focusedCol = index) }
        publishCurrentFocus()
        val app = _uiState.value.recentApps.getOrNull(index) ?: return
        launchAppByPackage(app.shortcut.packageName, app.shortcut.activityName)
    }

    fun focusAndActivateGame(index: Int) {
        val state = _uiState.value
        val col = state.recentApps.size + index
        _uiState.update { it.copy(focusedRow = 0, focusedCol = col) }
        publishCurrentFocus()
        val game = state.recentGames.getOrNull(index) ?: return
        haptics.confirm()
        if (game.isPreviewPlaceholder) {
            onOpenConsoleInLibrary(game.consoleId)
            coordinator.selectHub(LauncherHub.LIBRARY)
            coordinator.postMessage("Opening preview slot console folder in Library.")
        } else {
            launchGameItem(game)
        }
    }

    fun focusAndActivateConsole(index: Int) {
        _uiState.update { it.copy(focusedRow = 1, focusedCol = index) }
        publishCurrentFocus()
        val console = _uiState.value.highlightedConsoles.getOrNull(index) ?: return
        haptics.confirm()
        onOpenConsoleInLibrary(console.id)
        coordinator.selectHub(LauncherHub.LIBRARY)
    }

    fun focusAndActivatePinnedCollection(index: Int) {
        _uiState.update { it.copy(focusedRow = 2, focusedCol = index) }
        publishCurrentFocus()
        val collection = _uiState.value.pinnedCollections.getOrNull(index) ?: return
        haptics.confirm()
        onOpenCollectionInLibrary(collection.id)
        coordinator.selectHub(LauncherHub.LIBRARY)
    }

    private fun activateFocusedItem() {
        val state = _uiState.value
        when (state.focusedRow) {
            0 -> {
                val appsSize = state.recentApps.size
                if (state.focusedCol < appsSize) {
                    val app = state.recentApps[state.focusedCol]
                    haptics.confirm()
                    launchAppByPackage(app.shortcut.packageName, app.shortcut.activityName)
                } else {
                    val game = state.recentGames.getOrNull(state.focusedCol - appsSize) ?: return
                    haptics.confirm()
                    if (game.isPreviewPlaceholder) {
                        onOpenConsoleInLibrary(game.consoleId)
                        coordinator.selectHub(LauncherHub.LIBRARY)
                    } else {
                        launchGameItem(game)
                    }
                }
            }
            1 -> {
                val console = state.highlightedConsoles.getOrNull(state.focusedCol) ?: return
                haptics.confirm()
                onOpenConsoleInLibrary(console.id)
                coordinator.selectHub(LauncherHub.LIBRARY)
            }
            2 -> {
                val col = state.pinnedCollections.getOrNull(state.focusedCol) ?: return
                haptics.confirm()
                onOpenCollectionInLibrary(col.id)
                coordinator.selectHub(LauncherHub.LIBRARY)
            }
        }
    }

    private fun launchGameItem(game: GameItem) {
        viewModelScope.launch {
            val gameToLaunch = if (game.romUri?.startsWith("romm://") == true) {
                val targetRoot = preferencesDataSource.preferencesFlow.first().romRootFolderUri
                if (targetRoot.isNullOrBlank()) {
                    coordinator.postMessage("Select a ROM root folder in Settings before downloading from RomM.")
                    return@launch
                }
                val parsed = RommJsonParser.parseCloudRomUri(game.romUri)
                if (parsed == null) {
                    coordinator.postMessage("Invalid RomM link for ${game.displayTitle}.")
                    return@launch
                }
                coordinator.postMessage("Downloading ${game.displayTitle} from RomM...")
                val localUri = rommClient.downloadRom(parsed.first, targetRoot)
                    .getOrElse { err ->
                        coordinator.postMessage(err.message ?: "Could not download ${game.displayTitle}.")
                        return@launch
                    }
                gameDao.updateRomUri(game.id, localUri)
                game.copy(romUri = localUri)
            } else {
                game
            }

            when (val result = emulatorLauncher.launchGame(gameToLaunch)) {
                is EmulatorLaunchResult.Launched -> {
                    playSessionTracker.onGameLaunched(gameToLaunch, result.emulatorName)
                    coordinator.postMessage("Launching ${gameToLaunch.displayTitle} in ${result.emulatorName}...")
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

    private fun launchAppByPackage(packageName: String, activityName: String? = null) {
        val match = _uiState.value.recentApps.firstOrNull { it.shortcut.packageName == packageName }
        val launched = systemBridge.launchApp(packageName, activityName ?: match?.shortcut?.activityName)
        if (launched) {
            viewModelScope.launch {
                val now = System.currentTimeMillis()
                if (match != null) {
                    shortcutDao.upsertAppShortcut(match.shortcut.copy(lastLaunchedEpochMs = now).toEntity())
                }
                playSessionTracker.onAppLaunched(packageName, match?.shortcut?.label ?: packageName)
            }
        } else {
            coordinator.postMessage("Unable to launch $packageName.")
        }
    }

    private fun maxRowIndex(state: HomeUiState): Int = when {
        state.pinnedCollections.isNotEmpty() -> 2
        state.highlightedConsoles.isNotEmpty() -> 1
        else -> 0
    }

    private fun rowItemCount(state: HomeUiState, row: Int): Int = when (row) {
        0 -> state.recentApps.size + state.recentGames.size
        1 -> state.highlightedConsoles.size
        2 -> state.pinnedCollections.size
        else -> 0
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val preview = when (state.focusedRow) {
            0 -> {
                val appsSize = state.recentApps.size
                if (state.focusedCol < appsSize) {
                    val app = state.recentApps[state.focusedCol]
                    FocusedItemPreview(
                        hub = LauncherHub.HOME,
                        title = app.shortcut.label,
                        subtitle = if (app.shortcut.isPinnedToHome) "Pinned Android ${if (app.shortcut.isGame) "Game" else "App"}" else if (app.shortcut.isGame) "Recently Played Android Game" else "Recently Launched App",
                        description = "Package: ${app.shortcut.packageName}. Tap Launch or press A to open immediately.",
                        badgeText = if (app.shortcut.isPinnedToHome) "PIN" else if (app.shortcut.isGame) "GAME" else "APP",
                        playTimeMinutes = app.shortcut.playTimeMinutes,
                        canLaunch = true,
                        launchTargetId = "app:${app.shortcut.packageName}",
                        appPackageName = app.shortcut.packageName
                    )
                } else {
                    val game = state.recentGames.getOrNull(state.focusedCol - appsSize)
                    game?.let {
                        val isCloud = it.romUri?.startsWith("romm://") == true
                        val raMatch = RetroAchievementsJsonParser.findMatchingRecentGame(
                            retroAchievementsClient.profileFeed.value,
                            it.displayTitle
                        )
                        FocusedItemPreview(
                            hub = LauncherHub.HOME,
                            title = it.displayTitle,
                            subtitle = if (it.isPreviewPlaceholder) "Preview Box Art Slot" else if (isCloud) "RomM Cloud Game" else "Library Game",
                            description = it.description,
                            badgeText = if (it.isPreviewPlaceholder) "PREVIEW" else if (isCloud) "CLOUD" else "ROM",
                            releaseYear = it.releaseYear,
                            playTimeMinutes = it.playTimeMinutes,
                            isFavorite = it.isFavorite,
                            canLaunch = true,
                            launchTargetId = if (it.isPreviewPlaceholder) "console:${it.consoleId}" else "game:${it.id}",
                            artUrl = it.boxArtUrl ?: it.heroArtUrl,
                            emulatorLabel = if (it.isPreviewPlaceholder) null else emulatorLauncher.resolveEffectiveEmulatorLabel(it, allProfiles),
                            achievementLabel = raMatch?.let { m -> "RA ${m.unlockedCount}/${m.totalCount}" },
                            isCloudOnlyRom = isCloud,
                            gameId = it.id,
                            consoleId = it.consoleId,
                            discCount = MultiDiscGrouper.decodeDiscs(it.discUrisJson).size.coerceAtLeast(1),
                            raGameId = it.raGameIdOverride ?: raMatch?.gameId,
                            guideUri = it.guideUriOverride,
                            notes = it.notes,
                            clearLogoUrl = it.clearLogoUrl,
                            screenshotUrl = it.screenshotUrl,
                            videoUri = state.activeHeroVideoUri
                        )
                    }
                }
            }
            1 -> state.highlightedConsoles.getOrNull(state.focusedCol)?.let { c ->
                val defaultEmu = allProfiles.filter { it.consoleId == c.id }
                    .let { list -> (list.firstOrNull { it.isDefault } ?: list.firstOrNull())?.displayName }
                FocusedItemPreview(
                    hub = LauncherHub.HOME,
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
            else -> state.pinnedCollections.getOrNull(state.focusedCol)?.let { col ->
                FocusedItemPreview(
                    hub = LauncherHub.HOME,
                    title = col.name,
                    subtitle = "Pinned Collection • ${col.itemKeys.size} items",
                    description = "Open this playlist directly in the Library hub.",
                    badgeText = "LIST",
                    canLaunch = true,
                    launchTargetId = "collection:${col.id}"
                )
            }
        }

        scheduleHeroVideoLookup(state)

        coordinator.publishFocusedPreview(
            preview ?: FocusedItemPreview(
                hub = LauncherHub.HOME,
                title = "Console Front-End",
                subtitle = "Home Sanctuary",
                description = "Pick a ROM folder or connect RomM in Settings to populate your library.",
                badgeText = "HOME"
            )
        )
    }

    private fun scheduleHeroVideoLookup(state: HomeUiState) {
        val focusedGame = if (state.heroStageMode == HeroStageMode.FULL &&
            state.focusedRow == 0 &&
            state.focusedCol >= state.recentApps.size
        ) {
            state.recentGames.getOrNull(state.focusedCol - state.recentApps.size)
                ?.takeIf { !it.isPreviewPlaceholder }
        } else {
            null
        }

        val lookupKey = focusedGame?.let { "${it.id}|${it.videoUriOverride.orEmpty()}|${state.romRootFolderUri.orEmpty()}" }
        if (lookupKey == lastVideoLookupKey) return
        lastVideoLookupKey = lookupKey
        videoResolveJob?.cancel()

        if (focusedGame == null) {
            if (state.activeHeroVideoUri != null) {
                _uiState.update { it.copy(activeHeroVideoUri = null) }
            }
            return
        }

        _uiState.update { it.copy(activeHeroVideoUri = null) }
        val rootUri = state.romRootFolderUri
        videoResolveJob = viewModelScope.launch {
            delay(650L)
            val resolved = videoSnapResolver.resolveVideoUri(
                romRootUri = rootUri,
                consoleId = focusedGame.consoleId,
                gameTitle = focusedGame.title,
                overrideUri = focusedGame.videoUriOverride
            )
            if (lastVideoLookupKey == lookupKey) {
                _uiState.update { it.copy(activeHeroVideoUri = resolved) }
            }
        }
    }
}
