package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.display.DisplayEnvironmentState
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.RetroAchievementsProfileFeed
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class CompanionUiState(
    val activeHub: LauncherHub = LauncherHub.HOME,
    val focusedPreview: FocusedItemPreview? = null,
    val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
    val displayState: DisplayEnvironmentState = DisplayEnvironmentState(),
    val isQuickPanelOpen: Boolean = false,
    val raProfileFeed: RetroAchievementsProfileFeed? = null
)

/**
 * Shared reactive state holder for Screen 2 (both real secondary display
 * and portrait simulator middle pane). Touch-interactive while gamepad focus stays on Screen 1.
 */
class CompanionViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val systemBridge: AndroidSystemBridge,
    private val dualScreenEngine: DualScreenEngine,
    retroAchievementsClient: HttpRetroAchievementsClient
) : ViewModel() {

    private val coreState = combine(
        coordinator.activeHub,
        coordinator.focusedPreview,
        systemBridge.systemStatus,
        dualScreenEngine.state,
        coordinator.isQuickPanelOpen
    ) { hub, preview, system, display, quickPanelOpen ->
        CompanionUiState(
            activeHub = hub,
            focusedPreview = preview,
            systemStatus = system,
            displayState = display,
            isQuickPanelOpen = quickPanelOpen
        )
    }

    val uiState: StateFlow<CompanionUiState> = combine(
        coreState,
        retroAchievementsClient.profileFeed
    ) { core, feed ->
        core.copy(raProfileFeed = feed)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CompanionUiState()
    )

    fun selectHub(hub: LauncherHub) = coordinator.selectHub(hub)
    fun toggleQuickPanel() = coordinator.toggleQuickPanel()
    fun launchFocused() = coordinator.requestLaunchFocused()
    fun openWifiPanel() {
        systemBridge.openWifiPanel()
    }
    fun openBluetoothSettings() {
        systemBridge.openBluetoothSettings()
    }
    fun openSystemSettings() {
        systemBridge.openSystemSettings()
    }
    fun setVolume(fraction: Float) = systemBridge.setMediaVolumeFraction(fraction)
    fun setBrightness(fraction: Float) = systemBridge.setBrightnessFraction(fraction)
}
