package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.di.Pass1PreviewCatalog
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.EmulatorLaunchResult
import com.kvn92.androidfrontend.core.system.EmulatorLauncher
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.LayeredArtworkScraper
import com.kvn92.androidfrontend.data.remote.impl.RetroAchievementsJsonParser
import com.kvn92.androidfrontend.data.remote.impl.RommJsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val consoles: List<ConsoleInfo> = emptyList(),
    val selectedConsole: ConsoleInfo? = null,
    val gamesInConsole: List<GameItem> = emptyList(),
    val focusedIndex: Int = 0,
    val columns: Int = 3,
    val romRootFolderUri: String? = null,
    val showPreviewPlaceholders: Boolean = true,
    val hasScannedLibrary: Boolean = false
)

class LibraryViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val emulatorProfileDao: EmulatorProfileDao,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val emulatorLauncher: EmulatorLauncher,
    private val playSessionTracker: PlaySessionTracker,
    private val artworkScraper: LayeredArtworkScraper,
    private val rommClient: HttpRommClient,
    private val retroAchievementsClient: HttpRetroAchievementsClient
) : ViewModel(), HubInputHandler {

    private var allGames: List<GameItem> = emptyList()
    private var defaultEmulatorsByConsole: Map<String, String> = emptyMap()
    private val previewFavoriteOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.LIBRARY, this)

        viewModelScope.launch {
            combine(
                consoleDao.observeAll(),
                gameDao.observeAll(),
                preferencesDataSource.preferencesFlow,
                previewFavoriteOverrides,
                emulatorProfileDao.observeAll()
            ) { dbConsoles, dbGames, prefs, favOverrides, profiles ->
                defaultEmulatorsByConsole = profiles
                    .groupBy { it.consoleId }
                    .mapValues { (_, list) ->
                        (list.firstOrNull { it.isDefault } ?: list.first()).displayName
                    }

                val hasScanned = dbConsoles.isNotEmpty() || dbGames.isNotEmpty()
                val consoles = if (dbConsoles.isNotEmpty()) {
                    dbConsoles.map { it.toModel() }
                } else if (prefs.showLayoutPreviewPlaceholders) {
                    Pass1PreviewCatalog.previewConsoles
                } else {
                    emptyList()
                }

                val games = if (dbGames.isNotEmpty()) {
                    dbGames.map { it.toModel() }
                } else if (prefs.showLayoutPreviewPlaceholders) {
                    Pass1PreviewCatalog.previewGames.map { item ->
                        item.copy(isFavorite = favOverrides[item.id] ?: item.isFavorite)
                    }
                } else {
                    emptyList()
                }

                Triple(consoles, games, prefs to hasScanned)
            }.collect { (consoles, games, meta) ->
                val (prefs, hasScanned) = meta
                allGames = games
                val currentSelectedId = _uiState.value.selectedConsole?.id
                val selected = consoles.firstOrNull { it.id == currentSelectedId }
                val gamesForSelected = selected?.let { c -> games.filter { it.consoleId == c.id } }.orEmpty()
                val itemCount = if (selected == null) consoles.size else gamesForSelected.size
                val safeIndex = if (itemCount > 0) _uiState.value.focusedIndex.coerceIn(0, itemCount - 1) else 0

                _uiState.update {
                    it.copy(
                        consoles = consoles,
                        selectedConsole = selected,
                        gamesInConsole = gamesForSelected,
                        focusedIndex = safeIndex,
                        romRootFolderUri = prefs.romRootFolderUri,
                        showPreviewPlaceholders = prefs.showLayoutPreviewPlaceholders,
                        hasScannedLibrary = hasScanned
                    )
                }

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
                if (target.startsWith("game:")) {
                    val gameId = target.removePrefix("game:")
                    val game = allGames.firstOrNull { it.id == gameId } ?: return@collect
                    launchGame(game)
                } else if (target.startsWith("console:")) {
                    openConsole(target.removePrefix("console:"))
                }
            }
        }
    }

    override fun onHubActivated() {
        publishCurrentFocus()
    }

    override fun onBack(): Boolean {
        return if (_uiState.value.selectedConsole != null) {
            closeSelectedConsole()
            true
        } else {
            false
        }
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        val count = if (state.selectedConsole == null) state.consoles.size else state.gamesInConsole.size
        if (count == 0) {
            if (command != ControllerCommand.CONFIRM) haptics.boundaryThud()
            return
        }

        val cols = state.columns.coerceAtLeast(1)
        val idx = state.focusedIndex
        when (command) {
            ControllerCommand.MOVE_LEFT -> moveTo(idx - 1, count)
            ControllerCommand.MOVE_RIGHT -> moveTo(idx + 1, count)
            ControllerCommand.MOVE_UP -> moveTo(idx - cols, count)
            ControllerCommand.MOVE_DOWN -> moveTo(idx + cols, count)
            ControllerCommand.CONFIRM -> {
                if (state.selectedConsole == null) {
                    openConsole(state.consoles[idx].id)
                } else {
                    activateGame(state.gamesInConsole[idx])
                }
            }
            else -> Unit
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        val count = if (state.selectedConsole == null) state.consoles.size else state.gamesInConsole.size
        val pageStep = (state.columns.coerceAtLeast(1) * 2).coerceAtLeast(2)
        when (command) {
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            ControllerCommand.LEFT_STICK_CLICK -> jumpTo(0, count)
            ControllerCommand.RIGHT_STICK_CLICK -> jumpTo((count - 1).coerceAtLeast(0), count)
            ControllerCommand.TRIGGER_L2 -> jumpTo((state.focusedIndex - pageStep).coerceAtLeast(0), count)
            ControllerCommand.TRIGGER_R2 -> jumpTo((state.focusedIndex + pageStep).coerceAtMost((count - 1).coerceAtLeast(0)), count)
            ControllerCommand.ACTION_X -> {
                if (state.selectedConsole == null) {
                    val console = state.consoles.getOrNull(state.focusedIndex) ?: return
                    openConsole(console.id)
                } else {
                    val game = state.gamesInConsole.getOrNull(state.focusedIndex) ?: return
                    if (game.isPreviewPlaceholder) {
                        haptics.confirm()
                        coordinator.postMessage("${state.selectedConsole.name}: ${state.selectedConsole.manufacturer} (${state.selectedConsole.releaseYear})")
                    } else {
                        scrapeArtworkForSingleGame(game)
                    }
                }
            }
            ControllerCommand.ACTION_Y -> {
                if (state.selectedConsole != null) {
                    val game = state.gamesInConsole.getOrNull(state.focusedIndex) ?: return
                    toggleFavorite(game)
                } else {
                    haptics.boundaryThud()
                }
            }
            else -> Unit
        }
    }

    private fun jumpTo(target: Int, count: Int) {
        if (count == 0 || target == _uiState.value.focusedIndex) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { it.copy(focusedIndex = target) }
        haptics.tick()
        publishCurrentFocus()
    }

    fun openConsole(consoleId: String) {
        val console = _uiState.value.consoles.firstOrNull { it.id == consoleId } ?: return
        val games = allGames.filter { it.consoleId == consoleId }
        _uiState.update {
            it.copy(
                selectedConsole = console,
                gamesInConsole = games,
                focusedIndex = 0
            )
        }
        haptics.confirm()
        publishCurrentFocus()
    }

    fun closeSelectedConsole() {
        val previousId = _uiState.value.selectedConsole?.id
        val restoredIndex = _uiState.value.consoles.indexOfFirst { it.id == previousId }.coerceAtLeast(0)
        _uiState.update {
            it.copy(
                selectedConsole = null,
                gamesInConsole = emptyList(),
                focusedIndex = restoredIndex
            )
        }
        publishCurrentFocus()
    }

    fun onGameTapped(index: Int) {
        val game = _uiState.value.gamesInConsole.getOrNull(index) ?: return
        _uiState.update { it.copy(focusedIndex = index) }
        publishCurrentFocus()
        activateGame(game)
    }

    fun onConsoleTapped(index: Int) {
        val console = _uiState.value.consoles.getOrNull(index) ?: return
        _uiState.update { it.copy(focusedIndex = index) }
        openConsole(console.id)
    }

    private fun activateGame(game: GameItem) {
        haptics.confirm()
        if (game.isPreviewPlaceholder) {
            toggleFavorite(game)
        } else {
            launchGame(game)
        }
    }

    private fun toggleFavorite(game: GameItem) {
        haptics.confirm()
        if (game.isPreviewPlaceholder) {
            val nextFav = !game.isFavorite
            previewFavoriteOverrides.update { it + (game.id to nextFav) }
            coordinator.postMessage(
                if (nextFav) "Pinned favorite on preview card." else "Removed favorite on preview card."
            )
        } else {
            val nextFav = !game.isFavorite
            viewModelScope.launch {
                gameDao.setFavorite(game.id, nextFav)
            }
            coordinator.postMessage(
                if (nextFav) "Added ${game.title} to favorites." else "Removed ${game.title} from favorites."
            )
        }
    }

    private fun scrapeArtworkForSingleGame(game: GameItem) {
        haptics.confirm()
        coordinator.postMessage("Looking up cover art for ${game.title}...")
        viewModelScope.launch {
            val (boxUri, heroUri) = artworkScraper.syncArtworkForGame(game)
            if (boxUri != game.boxArtUrl || heroUri != game.heroArtUrl) {
                gameDao.updateArtwork(game.id, boxUri, heroUri)
                coordinator.postMessage(
                    if (boxUri != null || heroUri != null) "Saved artwork for ${game.title}."
                    else "No cover art found for ${game.title}."
                )
            } else if (boxUri != null || heroUri != null) {
                coordinator.postMessage("Artwork is already cached for ${game.title}.")
            } else {
                coordinator.postMessage("No cover art found for ${game.title}.")
            }
        }
    }

    private fun launchGame(game: GameItem) {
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

    private fun moveTo(target: Int, count: Int) {
        if (target !in 0 until count) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { it.copy(focusedIndex = target) }
        haptics.tick()
        publishCurrentFocus()
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val selected = state.selectedConsole
        val preview = if (selected == null) {
            val console = state.consoles.getOrNull(state.focusedIndex)
            console?.let {
                FocusedItemPreview(
                    hub = LauncherHub.LIBRARY,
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
        } else {
            val game = state.gamesInConsole.getOrNull(state.focusedIndex)
            game?.let {
                val isCloud = it.romUri?.startsWith("romm://") == true
                val raMatch = RetroAchievementsJsonParser.findMatchingRecentGame(
                    retroAchievementsClient.profileFeed.value,
                    it.title
                )
                FocusedItemPreview(
                    hub = LauncherHub.LIBRARY,
                    title = it.title,
                    subtitle = if (isCloud) "${selected.name} • RomM Cloud" else selected.name,
                    description = it.description,
                    badgeText = if (it.isPreviewPlaceholder) "SLOT" else if (isCloud) "CLOUD" else selected.shortName,
                    releaseYear = it.releaseYear,
                    playTimeMinutes = it.playTimeMinutes,
                    isFavorite = it.isFavorite,
                    canLaunch = !it.isPreviewPlaceholder,
                    launchTargetId = if (it.isPreviewPlaceholder) null else "game:${it.id}",
                    artUrl = it.boxArtUrl ?: it.heroArtUrl,
                    emulatorLabel = if (it.isPreviewPlaceholder) null else defaultEmulatorsByConsole[it.consoleId],
                    achievementLabel = raMatch?.let { m -> "RA ${m.unlockedCount}/${m.totalCount}" },
                    isCloudOnlyRom = isCloud
                )
            }
        }

        coordinator.publishFocusedPreview(
            preview ?: FocusedItemPreview(
                hub = LauncherHub.LIBRARY,
                title = "ROM Library",
                subtitle = if (state.romRootFolderUri != null) "Folder configured" else "Choose a ROM folder",
                description = "Pick a ROM root folder or sync RomM in Settings to fill your library.",
                badgeText = "LIB"
            )
        )
    }
}
