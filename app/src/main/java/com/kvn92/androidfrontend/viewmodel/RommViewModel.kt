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
import com.kvn92.androidfrontend.data.model.AlphabetBarState
import com.kvn92.androidfrontend.data.model.AlphabetIndex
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
import kotlinx.coroutines.flow.first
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
    val focusedIndex: Int = 0,
    val alphabetBar: AlphabetBarState = AlphabetBarState()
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
                val cloud = models
                    .filter { it.romUri?.startsWith("romm://") == true }
                    .sortedWith(
                        compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                            .thenBy { it.displayTitle.lowercase() }
                    )
                val localCount = models.size - cloud.size
                val current = _uiState.value
                val safeIndex = if (cloud.isNotEmpty()) {
                    current.focusedIndex.coerceIn(0, cloud.lastIndex)
                } else {
                    0
                }
                val alphabetBar = buildAlphabetBar(
                    games = cloud,
                    focusedIndex = safeIndex,
                    isBarFocused = current.alphabetBar.isFocused,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
                current.copy(
                    serverUrl = prefs.rommBaseUrl,
                    isConfigured = prefs.rommBaseUrl.isNotBlank(),
                    hasRomFolder = !effectiveRomFolder.isNullOrBlank(),
                    romRootFolderUri = effectiveRomFolder,
                    cloudGames = cloud,
                    localGamesCount = localCount,
                    platformCount = consoles.size,
                    downloadState = dlState,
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
        if (_uiState.value.alphabetBar.isFocused) {
            setAlphabetBarFocused(false)
            return true
        }
        return false
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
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

        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                if (count == 0 || state.focusedIndex <= 0) {
                    haptics.boundaryThud()
                } else {
                    updateFocusIndex(state.focusedIndex - 1)
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (count == 0 || state.focusedIndex >= count - 1) {
                    haptics.boundaryThud()
                } else {
                    updateFocusIndex(state.focusedIndex + 1)
                }
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                if (state.alphabetBar.showLetters) {
                    setAlphabetBarFocused(true)
                    haptics.tick()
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
        val state = _uiState.value
        val count = state.cloudGames.size
        when (command) {
            ControllerCommand.ACTION_Y -> syncLibrary()
            ControllerCommand.ACTION_X -> coordinator.selectHub(LauncherHub.DOWNLOADS)
            ControllerCommand.TRIGGER_L2 -> {
                if (state.alphabetBar.showLetters) {
                    stepAlphabetLetter(forward = false, pulseBubble = true)
                } else if (count > 0) {
                    updateFocusIndex(0)
                }
            }
            ControllerCommand.TRIGGER_R2 -> {
                if (state.alphabetBar.showLetters) {
                    stepAlphabetLetter(forward = true, pulseBubble = true)
                } else if (count > 0) {
                    updateFocusIndex(count - 1)
                }
            }
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            else -> Unit
        }
    }

    fun selectAlphabetBucket(bucket: Char) {
        val state = _uiState.value
        val target = state.alphabetBar.firstIndexByBucket[bucket] ?: return
        val nextPulse = state.alphabetBar.jumpPulseToken + 1
        _uiState.update { current ->
            current.copy(
                focusedIndex = target,
                alphabetBar = buildAlphabetBar(
                    games = current.cloudGames,
                    focusedIndex = target,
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
        _uiState.update { current ->
            current.copy(
                focusedIndex = index,
                alphabetBar = buildAlphabetBar(
                    games = current.cloudGames,
                    focusedIndex = index,
                    isBarFocused = false,
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
            )
        }
        publishCurrentFocus()
        downloadCloudGame(game)
    }

    fun downloadCloudGame(game: GameItem) {
        val rommRef = RommJsonParser.parseCloudRomUri(game.romUri) ?: return
        haptics.confirm()
        viewModelScope.launch {
            val prefs = preferencesDataSource.preferencesFlow.first()
            val target = appStorageManager.resolveDownloadTarget(
                primaryRomUri = prefs.romRootFolderUri,
                secondaryRomUri = prefs.secondaryRomFolderUri,
                target = prefs.romDownloadTarget
            )
            if (target == null) {
                coordinator.postMessage("Grant storage access in Settings to use /ConsoleFrontEnd/ROMs, or choose a custom ROM folder.")
                coordinator.selectHub(LauncherHub.SETTINGS)
                return@launch
            }
            val (folderUri, storageSource) = target
            coordinator.postMessage("Downloading ${game.displayTitle}...")
            rommClient.downloadRom(rommRef.first, folderUri)
                .onSuccess { localUri ->
                    gameDao.updateRomLocation(
                        gameId = game.id,
                        romUri = localUri,
                        storageSource = storageSource,
                        isStorageOffline = false
                    )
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

    private fun updateFocusIndex(target: Int) {
        val safeTarget = target.coerceIn(0, (_uiState.value.cloudGames.size - 1).coerceAtLeast(0))
        if (safeTarget == _uiState.value.focusedIndex) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { current ->
            current.copy(
                focusedIndex = safeTarget,
                alphabetBar = buildAlphabetBar(
                    games = current.cloudGames,
                    focusedIndex = safeTarget,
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
        _uiState.update { current ->
            current.copy(
                focusedIndex = next.second,
                alphabetBar = buildAlphabetBar(
                    games = current.cloudGames,
                    focusedIndex = next.second,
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
        isBarFocused: Boolean,
        pulseToken: Int
    ): AlphabetBarState = AlphabetIndex.buildState(
        titles = games.map { it.displayTitle },
        focusedIndex = focusedIndex,
        itemsPerPage = ROMM_ITEMS_PER_PAGE,
        isAlphabeticalSort = true,
        isBarFocused = isBarFocused,
        jumpPulseToken = pulseToken
    )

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

    companion object {
        const val ROMM_ITEMS_PER_PAGE = 6
    }
}
