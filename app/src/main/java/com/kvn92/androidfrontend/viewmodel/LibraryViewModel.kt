package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.di.Pass1PreviewCatalog
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LauncherHub
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val consoles: List<ConsoleInfo> = emptyList(),
    val selectedConsole: ConsoleInfo? = null,
    val gamesInConsole: List<GameItem> = emptyList(),
    val focusedIndex: Int = 0,
    val columns: Int = 3,
    val romRootFolderUri: String? = null,
    val showPreviewPlaceholders: Boolean = true
)

class LibraryViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val preferencesDataSource: LauncherPreferencesDataSource
) : ViewModel(), HubInputHandler {

    private var allGames: List<GameItem> = emptyList()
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
                previewFavoriteOverrides
            ) { dbConsoles, dbGames, prefs, favOverrides ->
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

                Triple(consoles, games, prefs)
            }.collect { (consoles, games, prefs) ->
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
                        showPreviewPlaceholders = prefs.showLayoutPreviewPlaceholders
                    )
                }

                if (coordinator.activeHub.value == LauncherHub.LIBRARY) {
                    publishCurrentFocus()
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
                    haptics.confirm()
                    coordinator.postMessage("${state.selectedConsole.name}: ${state.selectedConsole.manufacturer} (${state.selectedConsole.releaseYear})")
                }
            }
            ControllerCommand.ACTION_Y -> {
                if (state.selectedConsole != null) {
                    val game = state.gamesInConsole.getOrNull(state.focusedIndex) ?: return
                    activateGame(game)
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
            val nextFav = !game.isFavorite
            previewFavoriteOverrides.update { it + (game.id to nextFav) }
            coordinator.postMessage(
                if (nextFav) "Pinned favorite on preview card." else "Removed favorite on preview card."
            )
        } else {
            viewModelScope.launch {
                gameDao.setFavorite(game.id, !game.isFavorite)
            }
            coordinator.postMessage("Emulator launching connects in Pass 2.")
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
                    canLaunch = false
                )
            }
        } else {
            val game = state.gamesInConsole.getOrNull(state.focusedIndex)
            game?.let {
                FocusedItemPreview(
                    hub = LauncherHub.LIBRARY,
                    title = it.title,
                    subtitle = selected.name,
                    description = it.description,
                    badgeText = if (it.isPreviewPlaceholder) "SLOT" else selected.shortName,
                    releaseYear = it.releaseYear,
                    playTimeMinutes = it.playTimeMinutes,
                    isFavorite = it.isFavorite,
                    canLaunch = false
                )
            }
        }

        coordinator.publishFocusedPreview(
            preview ?: FocusedItemPreview(
                hub = LauncherHub.LIBRARY,
                title = "ROM Library",
                subtitle = if (state.romRootFolderUri != null) "Folder configured" else "Ready for Pass 2",
                description = "Pick a ROM root folder in Settings or enable Pass 1 layout preview cards.",
                badgeText = "LIB"
            )
        )
    }
}
