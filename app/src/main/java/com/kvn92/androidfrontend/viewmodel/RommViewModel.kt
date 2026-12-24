package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AppStorageManager
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.RommDownloadState
import com.kvn92.androidfrontend.data.remote.impl.RommJsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RommUiState(
    val serverUrl: String = "",
    val isConfigured: Boolean = false,
    val hasRomFolder: Boolean = false,
    val romRootFolderUri: String? = null,
    val isSyncing: Boolean = false,
    val statusMessage: String = "",
    val cloudGames: List<GameItem> = emptyList(),
    val localGamesCount: Int = 0,
    val platformCount: Int = 0,
    val downloadState: RommDownloadState = RommDownloadState.Idle,
    val focusedIndex: Int = 0
)

class RommViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val appStorageManager: AppStorageManager,
    private val rommClient: HttpRommClient
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(RommUiState())
    val uiState: StateFlow<RommUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.ROMM, this)

        viewModelScope.launch {
            combine(
                preferencesDataSource.preferencesFlow,
                appStorageManager.storageState,
                consoleDao.observeAll(),
                gameDao.observeAll(),
                rommClient.downloadState
            ) { prefs, _, consoles, games, dlState ->
                val effectiveRomFolder = appStorageManager.resolveEffectiveRomFolderUri(prefs.romRootFolderUri)
                val models = games.map { it.toModel() }.filter { !it.isHidden }
                val cloud = models.filter { it.romUri?.startsWith("romm://") == true }
                val localCount = models.size - cloud.size
                val current = _uiState.value
                val safeIndex = if (cloud.isNotEmpty()) {
                    current.focusedIndex.coerceIn(0, cloud.lastIndex)
                } else {
                    0
                }
                current.copy(
                    serverUrl = prefs.rommBaseUrl,
                    isConfigured = prefs.rommBaseUrl.isNotBlank(),
                    hasRomFolder = !effectiveRomFolder.isNullOrBlank(),
                    romRootFolderUri = effectiveRomFolder,
                    cloudGames = cloud,
                    localGamesCount = localCount,
                    platformCount = consoles.size,
                    downloadState = dlState,
                    focusedIndex = safeIndex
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

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        val count = state.cloudGames.size
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                if (count == 0 || state.focusedIndex <= 0) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(focusedIndex = it.focusedIndex - 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (count == 0 || state.focusedIndex >= count - 1) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(focusedIndex = it.focusedIndex + 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.CONFIRM -> {
                val game = state.cloudGames.getOrNull(state.focusedIndex)
                if (game != null) {
                    downloadCloudGame(game)
                } else if (state.isConfigured) {
                    syncLibrary()
                } else {
                    coordinator.selectHub(LauncherHub.SETTINGS)
                }
            }
            else -> Unit
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        when (command) {
            ControllerCommand.ACTION_Y -> syncLibrary()
            ControllerCommand.ACTION_X -> coordinator.selectHub(LauncherHub.DOWNLOADS)
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            else -> Unit
        }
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
        _uiState.update { it.copy(focusedIndex = index) }
        publishCurrentFocus()
        downloadCloudGame(game)
    }

    fun downloadCloudGame(game: GameItem) {
        val state = _uiState.value
        val rommRef = RommJsonParser.parseCloudRomUri(game.romUri) ?: return
        val folderUri = state.romRootFolderUri
        if (folderUri.isNullOrBlank()) {
            coordinator.postMessage("Grant storage access in Settings to use /ConsoleFrontEnd/ROMs, or choose a custom ROM folder.")
            coordinator.selectHub(LauncherHub.SETTINGS)
            return
        }
        haptics.confirm()
        coordinator.postMessage("Downloading ${game.displayTitle}...")
        viewModelScope.launch {
            rommClient.downloadRom(rommRef.first, folderUri)
                .onSuccess { localUri ->
                    gameDao.updateRomUri(game.id, localUri)
                    coordinator.postMessage("Downloaded ${game.displayTitle}.")
                }
                .onFailure { err ->
                    coordinator.postMessage(err.message ?: "Download failed.")
                }
        }
    }

    fun openSettings() {
        coordinator.selectHub(LauncherHub.SETTINGS)
    }

    fun openDownloads() {
        coordinator.selectHub(LauncherHub.DOWNLOADS)
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val game = state.cloudGames.getOrNull(state.focusedIndex)
        coordinator.publishFocusedPreview(
            if (game != null) {
                FocusedItemPreview(
                    hub = LauncherHub.ROMM,
                    title = game.displayTitle,
                    subtitle = "RomM Cloud ROM • ${game.consoleId.uppercase()}",
                    description = game.description.ifBlank { "Press A to download to your ROM folder." },
                    badgeText = "CLOUD",
                    artUrl = game.boxArtUrl,
                    isCloudOnlyRom = true,
                    gameId = game.id,
                    consoleId = game.consoleId
                )
            } else {
                FocusedItemPreview(
                    hub = LauncherHub.ROMM,
                    title = "RomM Server",
                    subtitle = if (state.isConfigured) state.serverUrl else "Not configured",
                    description = if (state.isConfigured) {
                        "Press Y to sync your server library or configure in Settings."
                    } else {
                        "Connect your self-hosted RomM server and read-only API token in Settings."
                    },
                    badgeText = "ROMM"
                )
            }
        )
    }
}
