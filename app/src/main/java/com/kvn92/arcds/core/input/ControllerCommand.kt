package com.kvn92.arcds.core.input

/**
 * Hardware-agnostic navigation commands emitted identically by physical AYN Thor /
 * gamepad controls and the portrait-mode 1:1 Virtual Controller deck.
 */
enum class ControllerCommand {
    MOVE_UP,
    MOVE_DOWN,
    MOVE_LEFT,
    MOVE_RIGHT,
    RIGHT_STICK_UP,
    RIGHT_STICK_DOWN,
    RIGHT_STICK_LEFT,
    RIGHT_STICK_RIGHT,
    CONFIRM,
    BACK,
    ACTION_X,
    ACTION_Y,
    HOLD_ACTION_X,
    HOLD_ACTION_Y,
    PREV_HUB,
    NEXT_HUB,
    TRIGGER_L2,
    TRIGGER_R2,
    LEFT_STICK_CLICK,
    RIGHT_STICK_CLICK,
    SELECT,
    TOGGLE_QUICK_PANEL,
    TOGGLE_DEBUG_INSPECTOR,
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
    val timestampMs: Long,
    val isRepeat: Boolean = false
)
