package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AppStorageManager
import com.kvn92.androidfrontend.core.system.RomDownloadQueueManager
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.ConsoleDao
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.AlphabetBarState
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.RommDownloadState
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
    val cloudGames: List<GameItem> = emptyList(),
    val totalCloudCount: Int = 0,
    val localGamesCount: Int = 0,
    val platformCount: Int = 0,
    val systemFilters: List<RommSystemFilterOption> = emptyList(),
    val selectedConsoleId: String? = null,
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
    val rommLoginAuthMode: com.kvn92.androidfrontend.data.model.RommAuthMode = com.kvn92.androidfrontend.data.model.RommAuthMode.ACCOUNT,
    val rommLoginSlot: RommLoginSlot = RommLoginSlot.SERVER_URL,
    val rommLoginActivationPulse: Long = 0L,
    val rommLoginActivatedSlot: RommLoginSlot? = null
)

class RommViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val consoleDao: ConsoleDao,
    private val gameDao: GameDao,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val appStorageManager: AppStorageManager,
    private val rommClient: HttpRommClient,
    private val romDownloadQueueManager: RomDownloadQueueManager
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
                if (target.startsWith("game:")) {
                    val gameId = target.removePrefix("game:")
                    val game = _uiState.value.cloudGames.firstOrNull { it.id == gameId } ?: return@collect
                    downloadCloudGame(game)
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
                consoleLabels = consoles.associate { it.id to it.shortName },
                platformCount = consoles.size,
                games = games.map { it.toModel() }.filter { !it.isHidden },
                queueItems = queueItems
            )
        }

        viewModelScope.launch {
            var initializedAuthModeFromPrefs = false
            combine(externalSnapshot, _localControls) { ext, controls ->
                val allCloud = ext.games
                    .filter { it.romUri?.startsWith("romm://") == true }
                    .sortedWith(
                        compareBy<GameItem> { AlphabetIndex.sortTitleKey(it.displayTitle) }
                            .thenBy { it.displayTitle.lowercase() }
                    )
                val localCount = ext.games.size - allCloud.size
                val filters = RommFilterHelper.buildFilters(allCloud, ext.consoleLabels)
                val validSelectedConsole = controls.selectedConsoleId?.takeIf { selected ->
                    filters.any { it.consoleId == selected }
                }
                val filteredCloud = RommFilterHelper.applyFilter(allCloud, validSelectedConsole)
                val validBatchIds = controls.selectedGameIds.intersect(allCloud.mapTo(HashSet()) { it.id })

                val queueByGame = ext.queueItems.associateBy { it.gameId }
                val activeQueueCount = ext.queueItems.count { it.status.isActive }
                val activeDownloadItem = ext.queueItems.firstOrNull { it.status == DownloadQueueStatus.DOWNLOADING }

                val current = _uiState.value
                val safeIndex = if (filteredCloud.isNotEmpty()) {
                    controls.focusedIndex.coerceIn(0, filteredCloud.lastIndex)
                } else {
                    0
                }
                val alphabetBar = buildAlphabetBar(
                    games = filteredCloud,
                    focusedIndex = safeIndex,
                    isBarFocused = current.alphabetBar.isFocused && filteredCloud.isNotEmpty(),
                    pulseToken = current.alphabetBar.jumpPulseToken
                )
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
                    cloudGames = filteredCloud,
                    totalCloudCount = allCloud.size,
                    localGamesCount = localCount,
                    platformCount = ext.platformCount,
                    systemFilters = filters,
                    selectedConsoleId = validSelectedConsole,
                    isBatchMode = controls.isBatchMode,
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
        if (state.isBatchMode) {
            _localControls.update { it.copy(isBatchMode = false, selectedGameIds = emptySet()) }
            return true
        }
        if (state.alphabetBar.isFocused) {
            setAlphabetBarFocused(false)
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

        val count = state.cloudGames.size
        when (command) {
            ControllerCommand.PREV_HUB -> cycleSystemFilter(forward = false)
            ControllerCommand.NEXT_HUB -> cycleSystemFilter(forward = true)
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

    fun selectSystemFilter(consoleId: String?) {
        haptics.tick()
        _localControls.update { it.copy(selectedConsoleId = consoleId, focusedIndex = 0) }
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

    fun setRommLoginAuthMode(mode: com.kvn92.androidfrontend.data.model.RommAuthMode) {
        if (_uiState.value.rommLoginAuthMode != mode) {
            _uiState.update { current ->
                val adjustedSlot = if (
                    mode == com.kvn92.androidfrontend.data.model.RommAuthMode.API_TOKEN &&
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
                val queueStatus = state.queueStatusesByGameId[game.id]
                val actionHint = when {
                    state.isBatchMode -> "Press A to select • Y to download ${state.selectedGameIds.size} selected."
                    queueStatus != null -> "Queue status: ${queueStatus.status.label}."
                    else -> "Press A to queue download • X for multi-select."
                }
                FocusedItemPreview(
                    hub = LauncherHub.ROMM,
                    title = game.displayTitle,
                    subtitle = "RomM Cloud ROM • ${game.consoleId.uppercase()}",
                    description = game.description.ifBlank { actionHint },
                    badgeText = queueStatus?.status?.label?.uppercase() ?: "CLOUD",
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
                    title = "RomM Server",
                    subtitle = if (state.isConfigured) state.serverUrl else "Not configured",
                    description = if (state.isConfigured) {
                        "Press Y to sync your server library or configure in Settings."
                    } else {
                        "Connect your self-hosted RomM server and sign in."
                    },
                    badgeText = "ROMM"
                )
            }
        )
    }

    private data class ExternalRommSnapshot(
        val serverUrl: String,
        val username: String,
        val password: String,
        val apiToken: String,
        val authMode: com.kvn92.androidfrontend.data.model.RommAuthMode,
        val effectiveRomFolder: String?,
        val consoleLabels: Map<String, String>,
        val platformCount: Int,
        val games: List<GameItem>,
        val queueItems: List<DownloadQueueItem>
    )

    private data class RommLocalControls(
        val selectedConsoleId: String? = null,
        val isBatchMode: Boolean = false,
        val selectedGameIds: Set<String> = emptySet(),
        val focusedIndex: Int = 0
    )

    companion object {
        const val ROMM_COLUMNS = GamesGridLayoutMath.COLUMNS
        const val ROMM_ITEMS_PER_PAGE = GamesGridLayoutMath.ITEMS_PER_PAGE
    }
}
