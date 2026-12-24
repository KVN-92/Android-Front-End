package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.RetroAchievementsProfileFeed
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RetroAchievementsUiState(
    val isConfigured: Boolean = false,
    val username: String = "",
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val profileFeed: RetroAchievementsProfileFeed? = null,
    val focusedIndex: Int = 0
)

class RetroAchievementsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val retroAchievementsClient: HttpRetroAchievementsClient
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(RetroAchievementsUiState())
    val uiState: StateFlow<RetroAchievementsUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.RETRO_ACHIEVEMENTS, this)

        viewModelScope.launch {
            combine(
                preferencesDataSource.preferencesFlow,
                retroAchievementsClient.profileFeed
            ) { prefs, feed ->
                val configured = prefs.raUsername.isNotBlank() && prefs.raApiKey.isNotBlank()
                val current = _uiState.value
                val maxIdx = ((feed?.recentGames?.size ?: 0) - 1).coerceAtLeast(0)
                current.copy(
                    isConfigured = configured,
                    username = prefs.raUsername,
                    profileFeed = feed,
                    focusedIndex = current.focusedIndex.coerceIn(0, maxIdx)
                )
            }.collect { updated ->
                _uiState.value = updated
                if (coordinator.activeHub.value == LauncherHub.RETRO_ACHIEVEMENTS) {
                    publishCurrentFocus()
                }
            }
        }
    }

    override fun onHubActivated() {
        val state = _uiState.value
        if (state.isConfigured && state.profileFeed == null && !state.isRefreshing) {
            refreshProfile()
        }
        publishCurrentFocus()
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        val count = state.profileFeed?.recentGames?.size ?: 0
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
                if (state.isConfigured) refreshProfile() else openSettings()
            }
            else -> Unit
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        when (command) {
            ControllerCommand.ACTION_Y -> refreshProfile()
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            else -> Unit
        }
    }

    fun refreshProfile() {
        val state = _uiState.value
        if (state.isRefreshing) return
        if (!state.isConfigured) {
            coordinator.postMessage("Connect your RetroAchievements account in Settings first.")
            openSettings()
            return
        }
        _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
        viewModelScope.launch {
            retroAchievementsClient.fetchUserSummary()
                .onSuccess {
                    _uiState.update { it.copy(isRefreshing = false, errorMessage = null) }
                    coordinator.postMessage("Refreshed RetroAchievements profile.")
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not load RetroAchievements profile."
                    _uiState.update { it.copy(isRefreshing = false, errorMessage = msg) }
                    coordinator.postMessage(msg)
                }
        }
    }

    fun openSettings() {
        coordinator.selectHub(LauncherHub.SETTINGS)
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val feed = state.profileFeed
        val recentGame = feed?.recentGames?.getOrNull(state.focusedIndex)
        coordinator.publishFocusedPreview(
            when {
                recentGame != null -> FocusedItemPreview(
                    hub = LauncherHub.RETRO_ACHIEVEMENTS,
                    title = recentGame.title,
                    subtitle = "${recentGame.consoleName} • ${recentGame.unlockedCount}/${recentGame.totalCount} unlocked",
                    description = "Tracked via RetroAchievements for ${feed.username}.",
                    badgeText = "TROPHY"
                )
                feed != null -> FocusedItemPreview(
                    hub = LauncherHub.RETRO_ACHIEVEMENTS,
                    title = feed.username,
                    subtitle = "${feed.totalPoints} pts" + (feed.rank?.let { " • Rank #$it" } ?: ""),
                    description = feed.motto.ifBlank { "Press Y to refresh your RetroAchievements feed." },
                    badgeText = "RA"
                )
                else -> FocusedItemPreview(
                    hub = LauncherHub.RETRO_ACHIEVEMENTS,
                    title = "RetroAchievements",
                    subtitle = if (state.isConfigured) "Ready to sync" else "Not connected",
                    description = "Sign in via Settings to view points, rank, and recently played trophies.",
                    badgeText = "RA"
                )
            }
        )
    }
}
