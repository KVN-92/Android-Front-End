package com.kvn92.androidfrontend.core.input

/**
 * Hardware-agnostic navigation commands emitted identically by physical gamepads
 * and the portrait-mode Virtual Controller strip.
 */
enum class ControllerCommand {
    MOVE_UP,
    MOVE_DOWN,
    MOVE_LEFT,
    MOVE_RIGHT,
    CONFIRM,
    BACK,
    PREV_HUB,
    NEXT_HUB,
    TOGGLE_QUICK_PANEL,
    HOME
}

enum class InputSource {
    HARDWARE_KEY,
    HARDWARE_AXIS,
    VIRTUAL_CONTROLLER,
    SYSTEM_BACK
}

data class RoutedInputEvent(
    val command: ControllerCommand,
    val source: InputSource,
    val timestampMs: Long
)
