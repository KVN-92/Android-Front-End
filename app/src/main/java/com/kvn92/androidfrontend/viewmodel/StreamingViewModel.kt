package com.kvn92.androidfrontend.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.data.model.FocusedItemPreview
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.StreamShortcut
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StreamingUiState(
    val shortcuts: List<StreamShortcut> = emptyList(),
    val focusedIndex: Int = 0,
    val columns: Int = 3
)

class StreamingViewModel(
    private val coordinator: LauncherSessionCoordinator,
    private val haptics: HapticFeedbackController,
    private val systemBridge: AndroidSystemBridge
) : ViewModel(), HubInputHandler {

    private val _uiState = MutableStateFlow(StreamingUiState())
    val uiState: StateFlow<StreamingUiState> = _uiState.asStateFlow()

    init {
        coordinator.registerHandler(LauncherHub.STREAMING, this)
        refreshClients()

        viewModelScope.launch {
            coordinator.launchFocusedEvents.collect { preview ->
                if (preview.hub != LauncherHub.STREAMING) return@collect
                val target = preview.launchTargetId ?: return@collect
                if (target.startsWith("stream:")) {
                    val pkg = target.removePrefix("stream:")
                    systemBridge.launchApp(pkg)
                }
            }
        }
    }

    fun refreshClients() {
        viewModelScope.launch {
            val clients = systemBridge.detectStreamingShortcuts()
            _uiState.update { current ->
                current.copy(
                    shortcuts = clients,
                    focusedIndex = if (clients.isNotEmpty()) current.focusedIndex.coerceIn(0, clients.size - 1) else 0
                )
            }
            if (coordinator.activeHub.value == LauncherHub.STREAMING) {
                publishCurrentFocus()
            }
        }
    }

    override fun onHubActivated() {
        publishCurrentFocus()
    }

    override fun onDirectionOrConfirm(command: ControllerCommand) {
        val state = _uiState.value
        val count = state.shortcuts.size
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
            ControllerCommand.CONFIRM -> activateShortcut(state.shortcuts[idx])
            else -> Unit
        }
    }

    override fun onSecondaryAction(command: ControllerCommand) {
        val state = _uiState.value
        val count = state.shortcuts.size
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
                val shortcut = state.shortcuts.getOrNull(state.focusedIndex) ?: return
                haptics.confirm()
                coordinator.postMessage("${shortcut.providerName}: ${shortcut.packageName ?: "Pass 2 slot"}")
            }
            ControllerCommand.ACTION_Y -> {
                haptics.confirm()
                refreshClients()
                coordinator.postMessage("Refreshed streaming clients.")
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

    fun onShortcutTapped(index: Int) {
        val shortcut = _uiState.value.shortcuts.getOrNull(index) ?: return
        _uiState.update { it.copy(focusedIndex = index) }
        publishCurrentFocus()
        activateShortcut(shortcut)
    }

    private fun activateShortcut(shortcut: StreamShortcut) {
        haptics.confirm()
        val pkg = shortcut.packageName
        if (shortcut.isInstalled && !pkg.isNullOrBlank()) {
            val launched = systemBridge.launchApp(pkg)
            if (!launched) coordinator.postMessage("Could not launch ${shortcut.label}.")
        } else {
            coordinator.postMessage("${shortcut.providerName} is not installed yet (placeholder slot).")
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
        val shortcut = _uiState.value.shortcuts.getOrNull(_uiState.value.focusedIndex)
        coordinator.publishFocusedPreview(
            if (shortcut != null) {
                FocusedItemPreview(
                    hub = LauncherHub.STREAMING,
                    title = shortcut.label,
                    subtitle = if (shortcut.isInstalled) "Installed Streaming Client" else "Placeholder Slot",
                    description = shortcut.hostHint,
                    badgeText = if (shortcut.isInstalled) "READY" else "SLOT",
                    canLaunch = shortcut.isInstalled && shortcut.packageName != null,
                    launchTargetId = shortcut.packageName?.let { "stream:$it" }
                )
            } else {
                FocusedItemPreview(
                    hub = LauncherHub.STREAMING,
                    title = "Streaming",
                    subtitle = "Remote Play Clients",
                    description = "Detected streaming apps (Moonlight, Steam Link, PXPlay, Xbox) appear here automatically.",
                    badgeText = "STREAM"
                )
            }
        )
    }
}
