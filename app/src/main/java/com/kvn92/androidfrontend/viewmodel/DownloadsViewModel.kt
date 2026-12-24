package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.data.local.dao.GameDao
import com.kvn92.androidfrontend.data.model.BulkScrapeQueueState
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
    val rommDownloadState: RommDownloadState = RommDownloadState.Idle,
    val updateState: UpdateFlowState = UpdateFlowState.Idle,
    val artworkQueueState: BulkScrapeQueueState = BulkScrapeQueueState(),
    val localGamesCount: Int = 0,
    val cloudGamesCount: Int = 0,
    val focusedIndex: Int = 0
)

class DownloadsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val gameDao: GameDao,
    private val rommClient: HttpRommClient,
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
                rommClient.downloadState,
                appUpdateFlow,
                artworkScraper.queueState,
                gameDao.observeAll()
            ) { rommDl, update, artQueue, games ->
                val cloudCount = games.count { !it.isHidden && it.romUri?.startsWith("romm://") == true }
                val localCount = games.count { !it.isHidden } - cloudCount
                _uiState.value.copy(
                    rommDownloadState = rommDl,
                    updateState = update,
                    artworkQueueState = artQueue,
                    localGamesCount = localCount,
                    cloudGamesCount = cloudCount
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
        val idx = _uiState.value.focusedIndex
        when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                if (idx <= 0) haptics.boundaryThud() else {
                    _uiState.update { it.copy(focusedIndex = idx - 1) }
                    haptics.tick()
                }
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (idx >= CARD_COUNT - 1) haptics.boundaryThud() else {
                    _uiState.update { it.copy(focusedIndex = idx + 1) }
                    haptics.tick()
                }
            }
            ControllerCommand.CONFIRM -> {
                haptics.confirm()
                when (idx) {
                    CARD_ROMM -> coordinator.selectHub(LauncherHub.ROMM)
                    CARD_UPDATE -> onTriggerAppUpdate()
                    CARD_ARTWORK -> {
                        if (_uiState.value.artworkQueueState.isRunning) {
                            artworkScraper.cancelBulkQueue()
                        } else {
                            coordinator.selectHub(LauncherHub.SETTINGS)
                        }
                    }
                }
            }
            else -> Unit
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
        val activeTransfers = listOf(
            state.rommDownloadState is RommDownloadState.Downloading,
            state.updateState is UpdateFlowState.Downloading || state.updateState is UpdateFlowState.Verifying,
            state.artworkQueueState.isRunning
        ).count { it }
        coordinator.publishFocusedPreview(
            FocusedItemPreview(
                hub = LauncherHub.DOWNLOADS,
                title = "Downloads & Transfers",
                subtitle = if (activeTransfers > 0) "$activeTransfers active" else "Idle • ${state.localGamesCount} local ROMs",
                description = "Track RomM ROM downloads, app updates, and offline artwork scraping.",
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
