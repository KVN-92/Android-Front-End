package com.kvn92.arcds.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.arcds.BuildConfig
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.system.RomDownloadQueueManager
import com.kvn92.arcds.data.local.dao.GameDao
import com.kvn92.arcds.data.model.BulkScrapeQueueState
import com.kvn92.arcds.data.model.DownloadQueueItem
import com.kvn92.arcds.data.model.DownloadQueueStatus
import com.kvn92.arcds.data.model.FocusedItemPreview
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.ScrapeQueueMode
import com.kvn92.arcds.data.remote.impl.HttpRommClient
import com.kvn92.arcds.data.remote.impl.LayeredArtworkScraper
import com.kvn92.arcds.data.remote.impl.RommDownloadState
import com.kvn92.arcds.data.remote.impl.UpdateFlowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DownloadsCategory(val label: String) {
    QUEUE("ROM Queue"),
    UPDATES("App Updates"),
    ARTWORK("Artwork Scrape")
}

enum class DownloadsPaneFocus {
    RAIL,
    CONTENT
}

enum class DownloadsBulkAction {
    PAUSE_ALL,
    RESUME_ALL,
    CLEAR_DONE
}

/**
 * Pure Kotlin helper keeping active downloading transfers pinned at index 0 for display
 * followed by queued, paused, failed, and finished items in stable relative order.
 */
object DownloadsQueueOrderer {
    private fun statusRank(status: DownloadQueueStatus): Int = when (status) {
        DownloadQueueStatus.DOWNLOADING -> 0
        DownloadQueueStatus.QUEUED -> 1
        DownloadQueueStatus.PAUSED -> 2
        DownloadQueueStatus.FAILED -> 3
        DownloadQueueStatus.COMPLETED,
        DownloadQueueStatus.CANCELLED -> 4
    }

    fun orderForDisplay(items: List<DownloadQueueItem>): List<DownloadQueueItem> =
        items.withIndex()
            .sortedWith(compareBy<IndexedValue<DownloadQueueItem>> { statusRank(it.value.status) }.thenBy { it.index })
            .map { it.value }
}

data class DownloadsUiState(
    val selectedCategory: DownloadsCategory = DownloadsCategory.QUEUE,
    val paneFocus: DownloadsPaneFocus = DownloadsPaneFocus.CONTENT,
    val queueItems: List<DownloadQueueItem> = emptyList(),
    val activeCount: Int = 0,
    val pausedCount: Int = 0,
    val completedCount: Int = 0,
    val rommDownloadState: RommDownloadState = RommDownloadState.Idle,
    val updateState: UpdateFlowState = UpdateFlowState.Idle,
    val artworkQueueState: BulkScrapeQueueState = BulkScrapeQueueState(),
    val localGamesCount: Int = 0,
    val cloudGamesCount: Int = 0,
    val currentVersionName: String = "",
    val gameArtByGameId: Map<String, String> = emptyMap(),
    val focusedIndex: Int = 0,
    val isBulkToolbarFocused: Boolean = false,
    val bulkActionIndex: Int = 0
) {
    val availableBulkActions: List<DownloadsBulkAction>
        get() = buildList {
            if (activeCount > 0) add(DownloadsBulkAction.PAUSE_ALL)
            if (pausedCount > 0) add(DownloadsBulkAction.RESUME_ALL)
            if (completedCount > 0) add(DownloadsBulkAction.CLEAR_DONE)
        }
}

class DownloadsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val gameDao: GameDao,
    private val rommClient: HttpRommClient,
    private val romDownloadQueueManager: RomDownloadQueueManager,
    private val artworkScraper: LayeredArtworkScraper,
    private val appUpdateFlow: StateFlow<UpdateFlowState>,
    private val onTriggerAppUpdate: () -> Unit,
    private val onOpenWhatsNew: () -> Unit = {},
    private val onStartArtworkScrape: (ScrapeQueueMode) -> Unit = {},
    private val currentVersionName: String = BuildConfig.VERSION_NAME
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(DownloadsUiState(currentVersionName = currentVersionName))
    val uiState: StateFlow<DownloadsUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.DOWNLOADS, this)

        val countsFlow = combine(
            gameDao.observeVisibleLocalCount(),
            gameDao.observeVisibleCloudCount()
        ) { localCount, cloudCount -> localCount to cloudCount }

        viewModelScope.launch {
            combine(
                romDownloadQueueManager.queueItems,
                rommClient.downloadState,
                appUpdateFlow,
                artworkScraper.queueState,
                countsFlow
            ) { rawQueueItems, rommDl, update, artQueue, (localCount, cloudCount) ->
                val orderedQueue = DownloadsQueueOrderer.orderForDisplay(rawQueueItems)
                val queueGameIds = orderedQueue.map { it.gameId }.distinct()
                val artMap = LinkedHashMap<String, String>(queueGameIds.size)
                if (queueGameIds.isNotEmpty()) {
                    val queueGames = gameDao.getByIdsOnce(queueGameIds.take(200))
                    for (game in queueGames) {
                        val art = game.boxArtUrl?.takeIf { it.isNotBlank() }
                            ?: game.heroArtUrl?.takeIf { it.isNotBlank() }
                        if (art != null) {
                            artMap[game.id] = art
                        }
                    }
                }
                val activeCount = orderedQueue.count { it.status.isActive }
                val pausedCount = orderedQueue.count {
                    it.status == DownloadQueueStatus.PAUSED || it.status == DownloadQueueStatus.FAILED
                }
                val completedCount = orderedQueue.count { it.status.isFinished }
                DownloadsComputedSnapshot(
                    queueItems = orderedQueue,
                    activeCount = activeCount,
                    pausedCount = pausedCount,
                    completedCount = completedCount,
                    rommDownloadState = rommDl,
                    updateState = update,
                    artworkQueueState = artQueue,
                    localGamesCount = localCount,
                    cloudGamesCount = cloudCount,
                    gameArtByGameId = artMap
                )
            }
                .flowOn(Dispatchers.Default)
                .collect { snap ->
                    _uiState.update { current ->
                        val maxRowCount = rowCountForCategory(
                            category = current.selectedCategory,
                            queueSize = snap.queueItems.size,
                            isArtworkRunning = snap.artworkQueueState.isRunning
                        )
                        val safeFocus = current.focusedIndex.coerceIn(0, (maxRowCount - 1).coerceAtLeast(0))
                        val nextBulkActions = buildList {
                            if (snap.activeCount > 0) add(DownloadsBulkAction.PAUSE_ALL)
                            if (snap.pausedCount > 0) add(DownloadsBulkAction.RESUME_ALL)
                            if (snap.completedCount > 0) add(DownloadsBulkAction.CLEAR_DONE)
                        }
                        val keepBulkFocus = current.isBulkToolbarFocused &&
                            current.selectedCategory == DownloadsCategory.QUEUE &&
                            nextBulkActions.isNotEmpty()
                        current.copy(
                            queueItems = snap.queueItems,
                            activeCount = snap.activeCount,
                            pausedCount = snap.pausedCount,
                            completedCount = snap.completedCount,
                            rommDownloadState = snap.rommDownloadState,
                            updateState = snap.updateState,
                            artworkQueueState = snap.artworkQueueState,
                            localGamesCount = snap.localGamesCount,
                            cloudGamesCount = snap.cloudGamesCount,
                            currentVersionName = currentVersionName,
                            gameArtByGameId = snap.gameArtByGameId,
                            focusedIndex = safeFocus,
                            isBulkToolbarFocused = keepBulkFocus,
                            bulkActionIndex = if (keepBulkFocus) current.bulkActionIndex.coerceIn(0, nextBulkActions.lastIndex) else 0
                        )
                    }
                    if (coordinator.activeHub.value == LauncherHub.DOWNLOADS) {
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
        if (state.isBulkToolbarFocused) {
            _uiState.update { it.copy(isBulkToolbarFocused = false, focusedIndex = 0) }
            haptics.tick()
            return true
        }
        if (state.paneFocus == DownloadsPaneFocus.CONTENT) {
            _uiState.update { it.copy(paneFocus = DownloadsPaneFocus.RAIL) }
            haptics.tick()
            return true
        }
        return false
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        if (state.paneFocus == DownloadsPaneFocus.RAIL) {
            handleRailInput(state, command)
            return
        }

        if (state.isBulkToolbarFocused && state.selectedCategory == DownloadsCategory.QUEUE) {
            handleBulkToolbarInput(state, command)
            return
        }

        val maxRowCount = rowCountForCategory(
            category = state.selectedCategory,
            queueSize = state.queueItems.size,
            isArtworkRunning = state.artworkQueueState.isRunning
        )
        val maxIdx = (maxRowCount - 1).coerceAtLeast(0)
        val idx = state.focusedIndex.coerceIn(0, maxIdx)

        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                if (idx <= 0) {
                    if (state.selectedCategory == DownloadsCategory.QUEUE && state.availableBulkActions.isNotEmpty()) {
                        _uiState.update { it.copy(isBulkToolbarFocused = true, bulkActionIndex = 0) }
                        haptics.tick()
                    } else {
                        haptics.boundaryThud()
                    }
                } else {
                    _uiState.update { it.copy(focusedIndex = idx - 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (idx >= maxIdx) haptics.boundaryThud() else {
                    _uiState.update { it.copy(focusedIndex = idx + 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> {
                _uiState.update { it.copy(paneFocus = DownloadsPaneFocus.RAIL, isBulkToolbarFocused = false) }
                haptics.tick()
            }
            ControllerCommand.CONFIRM -> activateContentRow(state, idx)
            else -> Unit
        }
    }

    private fun handleBulkToolbarInput(state: DownloadsUiState, command: ControllerCommand) {
        val actions = state.availableBulkActions
        if (actions.isEmpty()) {
            _uiState.update { it.copy(isBulkToolbarFocused = false, focusedIndex = 0) }
            return
        }
        val idx = state.bulkActionIndex.coerceIn(0, actions.lastIndex)
        when (command) {
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> {
                if (idx <= 0) {
                    _uiState.update { it.copy(paneFocus = DownloadsPaneFocus.RAIL, isBulkToolbarFocused = false) }
                } else {
                    _uiState.update { it.copy(bulkActionIndex = idx - 1) }
                }
                haptics.tick()
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                if (idx >= actions.lastIndex) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(bulkActionIndex = idx + 1) }
                    haptics.tick()
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                _uiState.update { it.copy(isBulkToolbarFocused = false, focusedIndex = 0) }
                haptics.tick()
                publishCurrentFocus()
            }
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> haptics.boundaryThud()
            ControllerCommand.CONFIRM -> {
                when (actions[idx]) {
                    DownloadsBulkAction.PAUSE_ALL -> pauseAll()
                    DownloadsBulkAction.RESUME_ALL -> resumeAll()
                    DownloadsBulkAction.CLEAR_DONE -> clearFinished()
                }
            }
            else -> Unit
        }
    }

    private fun handleRailInput(state: DownloadsUiState, command: ControllerCommand) {
        val categories = DownloadsCategory.entries
        val curIdx = categories.indexOf(state.selectedCategory).coerceAtLeast(0)
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                if (curIdx <= 0) haptics.boundaryThud() else {
                    selectCategory(categories[curIdx - 1], enterContent = false)
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (curIdx >= categories.lastIndex) haptics.boundaryThud() else {
                    selectCategory(categories[curIdx + 1], enterContent = false)
                }
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT,
            ControllerCommand.CONFIRM -> {
                haptics.confirm()
                _uiState.update { it.copy(paneFocus = DownloadsPaneFocus.CONTENT, focusedIndex = 0, isBulkToolbarFocused = false) }
                publishCurrentFocus()
            }
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> haptics.boundaryThud()
            else -> Unit
        }
    }

    private fun activateContentRow(state: DownloadsUiState, idx: Int) {
        when (state.selectedCategory) {
            DownloadsCategory.QUEUE -> {
                if (state.queueItems.isEmpty()) {
                    haptics.confirm()
                    openRomm()
                } else {
                    val item = state.queueItems.getOrNull(idx) ?: return
                    if (item.status == DownloadQueueStatus.COMPLETED) {
                        haptics.confirm()
                        coordinator.selectHub(LauncherHub.ROMM)
                    } else {
                        togglePauseResumeOrRetry(item.id)
                    }
                }
            }
            DownloadsCategory.UPDATES -> {
                haptics.confirm()
                when (idx) {
                    0 -> triggerAppUpdate()
                    1 -> openWhatsNew()
                }
            }
            DownloadsCategory.ARTWORK -> {
                haptics.confirm()
                if (state.artworkQueueState.isRunning) {
                    cancelArtworkQueue()
                } else {
                    when (idx) {
                        0 -> startArtworkScrape(ScrapeQueueMode.MISSING_ONLY)
                        1 -> startArtworkScrape(ScrapeQueueMode.REFRESH_ALL)
                        2 -> openSettings()
                    }
                }
            }
        }
    }

    override fun onShortcutSlotAction(action: com.kvn92.arcds.data.model.ShortcutSlotAction): Boolean {
        if (action != com.kvn92.arcds.data.model.ShortcutSlotAction.SMART_CONTEXT) {
            return false
        }
        runActiveTabPrimaryAction()
        return true
    }

    fun runActiveTabPrimaryAction() {
        val state = _uiState.value
        when (state.selectedCategory) {
            DownloadsCategory.QUEUE -> when {
                state.queueItems.isEmpty() -> {
                    haptics.confirm()
                    openRomm()
                }
                state.completedCount > 0 -> clearFinished()
                state.activeCount > 0 -> pauseAll()
                state.pausedCount > 0 -> resumeAll()
                else -> haptics.boundaryThud()
            }
            DownloadsCategory.UPDATES -> {
                haptics.confirm()
                triggerAppUpdate()
            }
            DownloadsCategory.ARTWORK -> {
                haptics.confirm()
                if (state.artworkQueueState.isRunning) {
                    cancelArtworkQueue()
                } else {
                    startArtworkScrape(ScrapeQueueMode.MISSING_ONLY)
                }
            }
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        when (command) {
            ControllerCommand.PREV_HUB -> cycleCategory(forward = false)
            ControllerCommand.NEXT_HUB -> cycleCategory(forward = true)
            ControllerCommand.ACTION_Y -> runActiveTabPrimaryAction()
            ControllerCommand.ACTION_X,
            ControllerCommand.HOLD_ACTION_X -> {
                if (state.paneFocus == DownloadsPaneFocus.CONTENT &&
                    state.selectedCategory == DownloadsCategory.QUEUE
                ) {
                    val item = state.queueItems.getOrNull(state.focusedIndex)
                    if (item != null) {
                        cancelItem(item.id)
                    } else {
                        haptics.boundaryThud()
                    }
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            else -> Unit
        }
    }

    private fun cycleCategory(forward: Boolean) {
        val entries = DownloadsCategory.entries
        val cur = entries.indexOf(_uiState.value.selectedCategory).coerceAtLeast(0)
        val next = entries[(cur + if (forward) 1 else -1 + entries.size) % entries.size]
        _uiState.update { it.copy(selectedCategory = next, focusedIndex = 0, isBulkToolbarFocused = false) }
        haptics.tick()
        publishCurrentFocus()
    }

    fun selectCategory(category: DownloadsCategory, enterContent: Boolean) {
        if (enterContent) haptics.confirm() else haptics.tick()
        _uiState.update {
            it.copy(
                selectedCategory = category,
                paneFocus = if (enterContent) DownloadsPaneFocus.CONTENT else DownloadsPaneFocus.RAIL,
                focusedIndex = 0,
                isBulkToolbarFocused = false
            )
        }
        publishCurrentFocus()
    }

    fun togglePauseResumeOrRetry(itemId: String) {
        val item = _uiState.value.queueItems.firstOrNull { it.id == itemId } ?: return
        haptics.confirm()
        viewModelScope.launch {
            when {
                item.status.canPause -> romDownloadQueueManager.pause(itemId)
                item.status.canResume -> romDownloadQueueManager.resume(itemId)
                item.status.canRetry -> romDownloadQueueManager.retry(itemId)
            }
        }
    }

    fun cancelItem(itemId: String) {
        haptics.back()
        viewModelScope.launch {
            romDownloadQueueManager.cancel(itemId)
        }
    }

    fun pauseAll() {
        haptics.tick()
        viewModelScope.launch {
            romDownloadQueueManager.pauseAll()
        }
    }

    fun resumeAll() {
        haptics.confirm()
        viewModelScope.launch {
            romDownloadQueueManager.resumeAll()
        }
    }

    fun clearFinished() {
        haptics.tick()
        viewModelScope.launch {
            romDownloadQueueManager.clearFinished()
        }
    }

    fun openRomm() {
        coordinator.selectHub(LauncherHub.ROMM)
    }

    fun triggerAppUpdate() {
        onTriggerAppUpdate()
    }

    fun openWhatsNew() {
        onOpenWhatsNew()
    }

    fun startArtworkScrape(mode: ScrapeQueueMode) {
        onStartArtworkScrape(mode)
    }

    fun cancelArtworkQueue() {
        artworkScraper.cancelBulkQueue()
        coordinator.postMessage("Cancelling artwork queue...")
    }

    fun openSettings() {
        coordinator.selectHub(LauncherHub.SETTINGS)
    }

    private fun rowCountForCategory(
        category: DownloadsCategory,
        queueSize: Int,
        isArtworkRunning: Boolean
    ): Int = when (category) {
        DownloadsCategory.QUEUE -> if (queueSize > 0) queueSize else 1
        DownloadsCategory.UPDATES -> UPDATE_ROW_COUNT
        DownloadsCategory.ARTWORK -> if (isArtworkRunning) 1 else ARTWORK_IDLE_ROW_COUNT
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        if (state.selectedCategory == DownloadsCategory.QUEUE) {
            val focusedQueueItem = state.queueItems.getOrNull(state.focusedIndex)
            if (focusedQueueItem != null) {
                val hint = when {
                    focusedQueueItem.status.canPause -> "Press A to pause • X to cancel."
                    focusedQueueItem.status.canResume -> "Press A to resume • X to remove."
                    focusedQueueItem.status.canRetry -> "Press A to retry • X to remove."
                    else -> "Press Y to clear completed downloads."
                }
                coordinator.publishFocusedPreview(
                    FocusedItemPreview(
                        hub = LauncherHub.DOWNLOADS,
                        title = focusedQueueItem.title,
                        subtitle = "${focusedQueueItem.status.label} • ${focusedQueueItem.progressDetailLabel}",
                        description = focusedQueueItem.errorMessage ?: hint,
                        badgeText = focusedQueueItem.status.label.uppercase(),
                        artUrl = state.gameArtByGameId[focusedQueueItem.gameId],
                        gameId = focusedQueueItem.gameId,
                        consoleId = focusedQueueItem.consoleId
                    )
                )
                return
            }
        }

        val activeTransfers = state.activeCount + listOf(
            state.updateState is UpdateFlowState.Downloading || state.updateState is UpdateFlowState.Verifying,
            state.artworkQueueState.isRunning
        ).count { it }
        coordinator.publishFocusedPreview(
            FocusedItemPreview(
                hub = LauncherHub.DOWNLOADS,
                title = "Downloads & Transfers",
                subtitle = if (activeTransfers > 0) "$activeTransfers active" else "Idle • ${state.localGamesCount} local ROMs",
                description = "Manage RomM downloads, app updates, and offline artwork scraping.",
                badgeText = "DL"
            )
        )
    }

    private data class DownloadsComputedSnapshot(
        val queueItems: List<DownloadQueueItem>,
        val activeCount: Int,
        val pausedCount: Int,
        val completedCount: Int,
        val rommDownloadState: RommDownloadState,
        val updateState: UpdateFlowState,
        val artworkQueueState: BulkScrapeQueueState,
        val localGamesCount: Int,
        val cloudGamesCount: Int,
        val gameArtByGameId: Map<String, String>
    )

    companion object {
        const val CARD_ROMM = 0
        const val CARD_UPDATE = 1
        const val CARD_ARTWORK = 2
        const val CARD_COUNT = 3
        const val UPDATE_ROW_COUNT = 2
        const val ARTWORK_IDLE_ROW_COUNT = 3
    }
}
