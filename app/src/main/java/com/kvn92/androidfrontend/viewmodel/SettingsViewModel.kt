package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.di.RemoteServicesRegistry
import com.kvn92.androidfrontend.core.display.DisplayEnvironmentState
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.SystemStatusSnapshot
import com.kvn92.androidfrontend.data.local.LauncherPreferences
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.ScreenModePreference
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SettingsRow(val title: String) {
    SCREEN_MODE("Display Mode"),
    SWAP_DISPLAYS("Swap Primary & Companion Displays"),
    DEFAULT_HOME("Set as Default Home Launcher"),
    OVERLAY_PERMISSION("Second-Screen Overlay Permission"),
    BRIGHTNESS_PERMISSION("System Brightness Permission"),
    ROM_FOLDER("ROM Root Folder (SAF)"),
    PREVIEW_CARDS("Show Layout Preview Placeholders"),
    HAPTICS("Controller Haptic Detents")
}

sealed interface SettingsUiEffect {
    data object RequestDefaultHomeRole : SettingsUiEffect
    data object LaunchSafFolderPicker : SettingsUiEffect
}

data class SettingsUiState(
    val preferences: LauncherPreferences = LauncherPreferences(),
    val displayState: DisplayEnvironmentState = DisplayEnvironmentState(),
    val systemStatus: SystemStatusSnapshot = SystemStatusSnapshot(),
    val focusedIndex: Int = 0,
    val versionName: String = BuildConfig.VERSION_NAME,
    val versionCode: Int = BuildConfig.VERSION_CODE,
    val pass2ServicesConnected: Int = 0
)

class SettingsViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge,
    private val dualScreenEngine: DualScreenEngine,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val remoteServices: RemoteServicesRegistry
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(
        SettingsUiState(pass2ServicesConnected = remoteServices.connectedCount)
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SettingsUiEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<SettingsUiEffect> = _effects.asSharedFlow()

    init {
        coordinator.registerHandler(LauncherHub.SETTINGS, this)

        viewModelScope.launch {
            combine(
                preferencesDataSource.preferencesFlow,
                dualScreenEngine.state,
                systemBridge.systemStatus
            ) { prefs, display, status ->
                Triple(prefs, display, status)
            }.collect { (prefs, display, status) ->
                _uiState.update {
                    it.copy(
                        preferences = prefs,
                        displayState = display,
                        systemStatus = status,
                        pass2ServicesConnected = remoteServices.connectedCount
                    )
                }
                if (coordinator.activeHub.value == LauncherHub.SETTINGS) {
                    publishCurrentFocus()
                }
            }
        }
    }

    override fun onHubActivated() {
        systemBridge.refreshStatus()
        dualScreenEngine.refreshOverlayPermission()
        publishCurrentFocus()
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val rows = SettingsRow.entries
        val idx = _uiState.value.focusedIndex
        when (command) {
            ControllerCommand.MOVE_UP -> {
                if (idx <= 0) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(focusedIndex = idx - 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_DOWN -> {
                if (idx >= rows.lastIndex) {
                    haptics.boundaryThud()
                } else {
                    _uiState.update { it.copy(focusedIndex = idx + 1) }
                    haptics.tick()
                    publishCurrentFocus()
                }
            }
            ControllerCommand.MOVE_LEFT -> {
                if (rows[idx] == SettingsRow.SCREEN_MODE) {
                    cycleScreenMode(forward = false)
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.MOVE_RIGHT -> {
                if (rows[idx] == SettingsRow.SCREEN_MODE) {
                    cycleScreenMode(forward = true)
                } else {
                    haptics.boundaryThud()
                }
            }
            ControllerCommand.CONFIRM -> activateRow(rows[idx])
            else -> Unit
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val rows = SettingsRow.entries
        val idx = _uiState.value.focusedIndex
        when (command) {
            ControllerCommand.RIGHT_STICK_UP -> onDirectionOrConfirm(ControllerCommand.MOVE_UP)
            ControllerCommand.RIGHT_STICK_DOWN -> onDirectionOrConfirm(ControllerCommand.MOVE_DOWN)
            ControllerCommand.RIGHT_STICK_LEFT -> onDirectionOrConfirm(ControllerCommand.MOVE_LEFT)
            ControllerCommand.RIGHT_STICK_RIGHT -> onDirectionOrConfirm(ControllerCommand.MOVE_RIGHT)
            ControllerCommand.LEFT_STICK_CLICK -> jumpTo(0)
            ControllerCommand.RIGHT_STICK_CLICK -> jumpTo(rows.lastIndex)
            ControllerCommand.TRIGGER_L2 -> jumpTo((idx - 3).coerceAtLeast(0))
            ControllerCommand.TRIGGER_R2 -> jumpTo((idx + 3).coerceAtMost(rows.lastIndex))
            ControllerCommand.ACTION_X -> cycleScreenMode(forward = true)
            ControllerCommand.ACTION_Y -> {
                haptics.confirm()
                togglePreviewPlaceholders()
                coordinator.postMessage("Toggled layout preview placeholders.")
            }
            else -> Unit
        }
    }

    private fun jumpTo(target: Int) {
        if (target == _uiState.value.focusedIndex) {
            haptics.boundaryThud()
            return
        }
        _uiState.update { it.copy(focusedIndex = target) }
        haptics.tick()
        publishCurrentFocus()
    }

    fun activateRow(row: SettingsRow) {
        _uiState.update { it.copy(focusedIndex = row.ordinal) }
        haptics.confirm()
        when (row) {
            SettingsRow.SCREEN_MODE -> cycleScreenMode(forward = true)
            SettingsRow.SWAP_DISPLAYS -> toggleSwapDisplays()
            SettingsRow.DEFAULT_HOME -> _effects.tryEmit(SettingsUiEffect.RequestDefaultHomeRole)
            SettingsRow.OVERLAY_PERMISSION -> {
                systemBridge.openOverlayPermissionSettings()
            }
            SettingsRow.BRIGHTNESS_PERMISSION -> {
                systemBridge.openWriteSettingsPermission()
            }
            SettingsRow.ROM_FOLDER -> _effects.tryEmit(SettingsUiEffect.LaunchSafFolderPicker)
            SettingsRow.PREVIEW_CARDS -> togglePreviewPlaceholders()
            SettingsRow.HAPTICS -> toggleHaptics()
        }
        publishCurrentFocus()
    }

    fun setScreenMode(mode: ScreenModePreference) {
        viewModelScope.launch {
            preferencesDataSource.setScreenModePreference(mode)
        }
        haptics.confirm()
    }

    fun toggleSwapDisplays() {
        val next = !_uiState.value.preferences.swapDisplays
        viewModelScope.launch {
            preferencesDataSource.setSwapDisplays(next)
        }
    }

    fun togglePreviewPlaceholders() {
        val next = !_uiState.value.preferences.showLayoutPreviewPlaceholders
        viewModelScope.launch {
            preferencesDataSource.setShowLayoutPreviewPlaceholders(next)
        }
    }

    fun toggleHaptics() {
        val next = !_uiState.value.preferences.hapticsEnabled
        viewModelScope.launch {
            preferencesDataSource.setHapticsEnabled(next)
        }
    }

    fun onRomFolderSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        viewModelScope.launch {
            preferencesDataSource.setRomRootFolderUri(uriString)
        }
        coordinator.postMessage("Saved ROM root folder for Pass 2.")
    }

    fun dismissOverlayPrompt() {
        viewModelScope.launch {
            preferencesDataSource.setOverlayPromptDismissed(true)
        }
    }

    private fun cycleScreenMode(forward: Boolean) {
        val modes = ScreenModePreference.entries
        val currentIdx = modes.indexOf(_uiState.value.preferences.screenModePreference).coerceAtLeast(0)
        val nextIdx = if (forward) (currentIdx + 1) % modes.size else (currentIdx - 1 + modes.size) % modes.size
        setScreenMode(modes[nextIdx])
    }

    private fun publishCurrentFocus() {
        val state = _uiState.value
        val row = SettingsRow.entries.getOrNull(state.focusedIndex) ?: SettingsRow.SCREEN_MODE
        val description = when (row) {
            SettingsRow.SCREEN_MODE -> state.preferences.screenModePreference.subtitle
            SettingsRow.SWAP_DISPLAYS -> "Swaps which physical display hosts the Primary launcher and Companion desk."
            SettingsRow.DEFAULT_HOME -> if (state.systemStatus.isDefaultHomeLauncher) {
                "Console Front-End is currently your default Android Home launcher."
            } else {
                "Set this app as your Home launcher so pressing Home always restores both screens."
            }
            SettingsRow.OVERLAY_PERMISSION -> "Only needed if your device blocks launching the Companion window on the second screen."
            SettingsRow.BRIGHTNESS_PERMISSION -> "Allows Quick Panel to adjust system-wide brightness instead of window-only brightness."
            SettingsRow.ROM_FOLDER -> state.preferences.romRootFolderUri ?: "Not selected yet. Pick a folder now to prepare for Pass 2."
            SettingsRow.PREVIEW_CARDS -> "Toggle local UI layout-preview Console and Game slots on Home and Library."
            SettingsRow.HAPTICS -> "Subtle controller micro-detents on D-pad movement and button presses."
        }

        coordinator.publishFocusedPreview(
            FocusedItemPreview(
                hub = LauncherHub.SETTINGS,
                title = row.title,
                subtitle = "Active mode: ${state.displayState.activeMode.name}",
                description = description,
                badgeText = "v${state.versionName}"
            )
        )
    }
}
