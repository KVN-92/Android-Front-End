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
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.dao.ShortcutDao
import com.kvn92.androidfrontend.data.local.entity.toEntity
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.RetroAchievementsJsonParser
import com.kvn92.androidfrontend.data.remote.impl.RommJsonParser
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
    val focusedRow: Int = 0,
    val focusedCol: Int = 0,
    val showPreviewPlaceholders: Boolean = true
)

class HomeViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val shortcutDao: ShortcutDao,
    private val emulatorProfileDao: EmulatorProfileDao,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val emulatorLauncher: EmulatorLauncher,
    private val playSessionTracker: PlaySessionTracker,
    private val rommClient: HttpRommClient,
    private val retroAchievementsClient: HttpRetroAchievementsClient,
    private val onOpenConsoleInLibrary: (String) -> Unit
) : ViewModel(), HubInputHandler {

    private var defaultEmulatorsByConsole: Map<String, String> = emptyMap()

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.HOME, this)

        viewModelScope.launch {
            combine(
                gameDao.observeAll(),
                consoleDao.observeAll(),
                shortcutDao.observeAppShortcuts(),
                preferencesDataSource.preferencesFlow,
                emulatorProfileDao.observeAll()
            ) { games, consoles, shortcuts, prefs, profiles ->
                defaultEmulatorsByConsole = profiles
                    .groupBy { it.consoleId }
                    .mapValues { (_, list) ->
                        (list.firstOrNull { it.isDefault } ?: list.first()).displayName
                    }

                val recentMap = shortcuts
                    .filter { it.lastLaunchedEpochMs != null }
                    .associate { it.packageName to (it.lastLaunchedEpochMs ?: 0L) }
                val installed = systemBridge.loadInstalledApps(recentLaunchMap = recentMap)
                val recentApps = installed
                    .filter { it.shortcut.lastLaunchedEpochMs != null }
                    .sortedByDescending { it.shortcut.lastLaunchedEpochMs }
                    .take(6)

                val resolvedConsoles = if (consoles.isNotEmpty()) {
                    consoles.map { it.toModel() }
                } else if (prefs.showLayoutPreviewPlaceholders) {
                    Pass1PreviewCatalog.previewConsoles
                } else {
                    emptyList()
                }

                val resolvedGames = if (games.isNotEmpty()) {
                    games.map { it.toModel() }.take(8)
                } else if (prefs.showLayoutPreviewPlaceholders) {
                    Pass1PreviewCatalog.previewGames.take(6)
                } else {
                    emptyList()
                }

                HomeUiState(
                    recentGames = resolvedGames,
                    recentApps = recentApps,
                    highlightedConsoles = resolvedConsoles,
                    focusedRow = _uiState.value.focusedRow,
                    focusedCol = _uiState.value.focusedCol,
                    showPreviewPlaceholders = prefs.showLayoutPreviewPlaceholders
                )
            }.collect { merged ->
                val maxRow = if (merged.highlightedConsoles.isNotEmpty()) 1 else 0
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
                }
            }
        }
    }

    override fun onHubActivated() {
        publishCurrentFocus()
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        val hasConsoles = state.highlightedConsoles.isNotEmpty()
        val maxRow = if (hasConsoles) 1 else 0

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
            ControllerCommand.LEFT_STICK_CLICK,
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
                if (state.focusedRow == 0) {
                    val appsSize = state.recentApps.size
                    if (state.focusedCol < appsSize) {
                        val app = state.recentApps[state.focusedCol]
                        coordinator.postMessage("Package: ${app.shortcut.packageName}")
                    } else {
                        val game = state.recentGames.getOrNull(state.focusedCol - appsSize) ?: return
                        onOpenConsoleInLibrary(game.consoleId)
                        coordinator.selectHub(LauncherHub.LIBRARY)
                    }
                } else {
                    val console = state.highlightedConsoles.getOrNull(state.focusedCol) ?: return
                    onOpenConsoleInLibrary(console.id)
                    coordinator.selectHub(LauncherHub.LIBRARY)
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
                        coordinator.postMessage(
                            if (toggled) "Pinned favorite on ${game.title}." else "Removed favorite on ${game.title}."
                        )
                    } else {
                        val nextFav = !game.isFavorite
                        viewModelScope.launch { gameDao.setFavorite(game.id, nextFav) }
                        coordinator.postMessage(
                            if (nextFav) "Added ${game.title} to favorites." else "Removed ${game.title} from favorites."
                        )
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

    private fun activateFocusedItem() {
        val state = _uiState.value
        if (state.focusedRow == 0) {
            val appsSize = state.recentApps.size
            if (state.focusedCol < appsSize) {
                val app = state.recentApps[state.focusedCol]
                haptics.confirm()
                launchAppByPackage(app.shortcut.packageName, app.shortcut.activityName)
            } else {
                val gameIndex = state.focusedCol - appsSize
                val game = state.recentGames.getOrNull(gameIndex) ?: return
                haptics.confirm()
                if (game.isPreviewPlaceholder) {
                    onOpenConsoleInLibrary(game.consoleId)
                    coordinator.selectHub(LauncherHub.LIBRARY)
                } else {
                    launchGameItem(game)
                }
            }
        } else {
            val console = state.highlightedConsoles.getOrNull(state.focusedCol) ?: return
            haptics.confirm()
            onOpenConsoleInLibrary(console.id)
            coordinator.selectHub(LauncherHub.LIBRARY)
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
                    coordinator.postMessage("Invalid RomM link for ${game.title}.")
                    return@launch
                }
                coordinator.postMessage("Downloading ${game.title} from RomM...")
                val localUri = rommClient.downloadRom(parsed.first, targetRoot)
                    .getOrElse { err ->
                        coordinator.postMessage(err.message ?: "Could not download ${game.title}.")
                        return@launch
                    }
                gameDao.updateRomUri(game.id, localUri)
                game.copy(romUri = localUri)
            } else {
                game
            }

            when (val result = emulatorLauncher.launchGame(gameToLaunch)) {
                is EmulatorLaunchResult.Launched -> {
                    playSessionTracker.onGameLaunched(gameToLaunch.id, gameToLaunch.title)
                    coordinator.postMessage("Launching ${gameToLaunch.title} in ${result.emulatorName}...")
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
        val launched = systemBridge.launchApp(packageName, activityName)
        if (launched) {
            val match = _uiState.value.recentApps.firstOrNull { it.shortcut.packageName == packageName }
            viewModelScope.launch {
                val now = System.currentTimeMillis()
                if (match != null) {
                    shortcutDao.upsertAppShortcut(match.shortcut.copy(lastLaunchedEpochMs = now).toEntity())
                } else {
                    shortcutDao.recordAppLaunch(packageName, now)
                }
            }
        } else {
            coordinator.postMessage("Unable to launch $packageName.")
        }
    }

    private fun rowItemCount(state: HomeUiState, row: Int): Int =
        if (row == 0) state.recentApps.size + state.recentGames.size
        else state.highlightedConsoles.size

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val preview = if (state.focusedRow == 0) {
            val appsSize = state.recentApps.size
            if (state.focusedCol < appsSize) {
                val app = state.recentApps[state.focusedCol]
                FocusedItemPreview(
                    hub = LauncherHub.HOME,
                    title = app.shortcut.label,
                    subtitle = if (app.shortcut.isGame) "Recently Played Android Game" else "Recently Launched App",
                    description = "Package: ${app.shortcut.packageName}. Tap Launch or press A to open immediately.",
                    badgeText = if (app.shortcut.isGame) "GAME" else "APP",
                    canLaunch = true,
                    launchTargetId = "app:${app.shortcut.packageName}"
                )
            } else {
                val game = state.recentGames.getOrNull(state.focusedCol - appsSize)
                if (game != null) {
                    val isCloud = game.romUri?.startsWith("romm://") == true
                    val raMatch = RetroAchievementsJsonParser.findMatchingRecentGame(
                        retroAchievementsClient.profileFeed.value,
                        game.title
                    )
                    FocusedItemPreview(
                        hub = LauncherHub.HOME,
                        title = game.title,
                        subtitle = if (game.isPreviewPlaceholder) "Preview Box Art Slot" else if (isCloud) "RomM Cloud Game" else "Library Game",
                        description = game.description,
                        badgeText = if (game.isPreviewPlaceholder) "PREVIEW" else if (isCloud) "CLOUD" else "ROM",
                        releaseYear = game.releaseYear,
                        playTimeMinutes = game.playTimeMinutes,
                        isFavorite = game.isFavorite,
                        canLaunch = true,
                        launchTargetId = if (game.isPreviewPlaceholder) "console:${game.consoleId}" else "game:${game.id}",
                        artUrl = game.boxArtUrl ?: game.heroArtUrl,
                        emulatorLabel = if (game.isPreviewPlaceholder) null else defaultEmulatorsByConsole[game.consoleId],
                        achievementLabel = raMatch?.let { "RA ${it.unlockedCount}/${it.totalCount}" },
                        isCloudOnlyRom = isCloud
                    )
                } else null
            }
        } else {
            val console = state.highlightedConsoles.getOrNull(state.focusedCol)
            console?.let {
                FocusedItemPreview(
                    hub = LauncherHub.HOME,
                    title = it.name,
                    subtitle = "${it.manufacturer} • ${it.releaseYear}",
                    description = it.bio,
                    badgeText = it.shortName,
                    releaseYear = it.releaseYear,
                    manufacturer = it.manufacturer,
                    canLaunch = true,
                    launchTargetId = "console:${it.id}",
                    artUrl = it.photoUrl ?: it.logoUrl,
                    emulatorLabel = defaultEmulatorsByConsole[it.id]
                )
            }
        }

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
}
