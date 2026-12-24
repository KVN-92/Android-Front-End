package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.RomDownloadQueueManager
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.model.BulkScrapeQueueState
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.LayeredArtworkScraper
import com.kvn92.androidfrontend.data.remote.impl.RommDownloadState
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DownloadsUiState(
    val queueItems: List<DownloadQueueItem> = emptyList(),
    val activeCount: Int = 0,
    val pausedCount: Int = 0,
    val completedCount: Int = 0,
    val rommDownloadState: RommDownloadState = RommDownloadState.Idle,
    val updateState: UpdateFlowState = UpdateFlowState.Idle,
    val artworkQueueState: BulkScrapeQueueState = BulkScrapeQueueState(),
    val localGamesCount: Int = 0,
    val cloudGamesCount: Int = 0,
    val gameArtByGameId: Map<String, String> = emptyMap(),
    val focusedIndex: Int = 0
)

class DownloadsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val gameDao: GameDao,
    private val rommClient: HttpRommClient,
    private val romDownloadQueueManager: RomDownloadQueueManager,
    private val artworkScraper: LayeredArtworkScraper,
    private val appUpdateFlow: StateFlow<UpdateFlowState>,
    private val onTriggerAppUpdate: () -> Unit
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(DownloadsUiState())
    val uiState: StateFlow<DownloadsUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.DOWNLOADS, this)

        viewModelScope.launch {
            combine(
                romDownloadQueueManager.queueItems,
                rommClient.downloadState,
                appUpdateFlow,
                artworkScraper.queueState,
                gameDao.observeAll()
            ) { queueItems, rommDl, update, artQueue, games ->
                val cloudCount = games.count { !it.isHidden && it.romUri?.startsWith("romm://") == true }
                val localCount = games.count { !it.isHidden } - cloudCount
                val artMap = LinkedHashMap<String, String>(games.size)
                for (game in games) {
                    val art = game.boxArtUrl?.takeIf { it.isNotBlank() }
                        ?: game.heroArtUrl?.takeIf { it.isNotBlank() }
                    if (art != null) {
                        artMap[game.id] = art
                    }
                }
                val totalRows = queueItems.size + CARD_COUNT
                val safeFocus = _uiState.value.focusedIndex.coerceIn(0, (totalRows - 1).coerceAtLeast(0))
                _uiState.value.copy(
                    queueItems = queueItems,
                    activeCount = queueItems.count { it.status.isActive },
                    pausedCount = queueItems.count { it.status == DownloadQueueStatus.PAUSED || it.status == DownloadQueueStatus.FAILED },
                    completedCount = queueItems.count { it.status.isFinished },
                    rommDownloadState = rommDl,
                    updateState = update,
                    artworkQueueState = artQueue,
                    localGamesCount = localCount,
                    cloudGamesCount = cloudCount,
                    gameArtByGameId = artMap,
                    focusedIndex = safeFocus
                )
            }.collect { updated ->
                _uiState.value = updated
                if (coordinator.activeHub.value == LauncherHub.DOWNLOADS) {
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
        val maxIdx = (state.queueItems.size + CARD_COUNT - 1).coerceAtLeast(0)
        val idx = state.focusedIndex.coerceIn(0, maxIdx)

        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                if (idx <= 0) haptics.boundaryThud() else {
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
            ControllerCommand.CONFIRM -> {
                haptics.confirm()
                if (idx < state.queueItems.size) {
                    val item = state.queueItems[idx]
                    if (item.status == DownloadQueueStatus.COMPLETED) {
                        coordinator.selectHub(LauncherHub.ROMM)
                    } else {
                        togglePauseResumeOrRetry(item.id)
                    }
                } else {
                    when (idx - state.queueItems.size) {
                        CARD_ROMM -> coordinator.selectHub(LauncherHub.ROMM)
                        CARD_UPDATE -> onTriggerAppUpdate()
                        CARD_ARTWORK -> {
                            if (state.artworkQueueState.isRunning) {
                                artworkScraper.cancelBulkQueue()
                            } else {
                                coordinator.selectHub(LauncherHub.SETTINGS)
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        when (command) {
            ControllerCommand.ACTION_X -> {
                val item = state.queueItems.getOrNull(state.focusedIndex)
                if (item != null) {
                    cancelItem(item.id)
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.ACTION_Y -> {
                when {
                    state.completedCount > 0 -> clearFinished()
                    state.activeCount > 0 -> pauseAll()
                    state.pausedCount > 0 -> resumeAll()
                    else -> haptics.boundaryThud()
                }
            }
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            else -> Unit
        }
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

    fun cancelArtworkQueue() {
        artworkScraper.cancelBulkQueue()
        coordinator.postMessage("Cancelling artwork queue...")
    }

    fun openSettings() {
        coordinator.selectHub(LauncherHub.SETTINGS)
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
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

        val activeTransfers = state.activeCount + listOf(
            state.updateState is UpdateFlowState.Downloading || state.updateState is UpdateFlowState.Verifying,
            state.artworkQueueState.isRunning
        ).count { it }
        coordinator.publishFocusedPreview(
            FocusedItemPreview(
                hub = LauncherHub.DOWNLOADS,
                title = "Downloads & Transfers",
                subtitle = if (activeTransfers > 0) "$activeTransfers active" else "Idle • ${state.localGamesCount} local ROMs",
                description = "Track, pause, resume, or retry RomM downloads, app updates, and artwork scraping.",
                badgeText = "DL"
            )
        )
    }

    companion object {
        const val CARD_ROMM = 0
        const val CARD_UPDATE = 1
        const val CARD_ARTWORK = 2
        const val CARD_COUNT = 3
    }
}
