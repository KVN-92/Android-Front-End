package com.kvn92.androidfrontend.core.input

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Maps physical gamepad keys, analog sticks, hat axes, system Back, and the portrait
 * Virtual Controller strip into one unified ControllerCommand stream.
 *
 * Face-button contract (no A/B swap setting):
 * - KEYCODE_BUTTON_A / DPAD_CENTER / ENTER -> CONFIRM
 * - KEYCODE_BUTTON_B / BACK / ESCAPE       -> BACK
 * - KEYCODE_BUTTON_L1 (LB)                 -> PREV_HUB
 * - KEYCODE_BUTTON_R1 (RB)                 -> NEXT_HUB
 * - KEYCODE_BUTTON_START / MENU / MODE     -> TOGGLE_QUICK_PANEL
 */
class ControllerInputRouter(
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val _events = MutableSharedFlow<RoutedInputEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<RoutedInputEvent> = _events.asSharedFlow()

    private var activeAxisDirection: ControllerCommand? = null
    private var axisRepeatJob: Job? = null

    fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false

        // Never swallow OS hardware volume buttons.
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            return false
        }

        val command = mapKeyCodeToCommand(event.keyCode) ?: return false

        // Avoid rapid auto-repeat for non-directional buttons.
        if (event.repeatCount > 0 && !command.isDirectional()) {
            return true
        }

        emit(command, InputSource.HARDWARE_KEY)
        return true
    }

    fun onGenericMotionEvent(event: MotionEvent, scope: CoroutineScope): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick && !isGamepad) return false
        if (event.action != MotionEvent.ACTION_MOVE) return false

        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val stickX = event.getAxisValue(MotionEvent.AXIS_X)
        val stickY = event.getAxisValue(MotionEvent.AXIS_Y)

        val primaryX = if (abs(hatX) > abs(stickX)) hatX else stickX
        val primaryY = if (abs(hatY) > abs(stickY)) hatY else stickY

        val resolved = resolveAxisDirection(
            x = primaryX,
            y = primaryY,
            current = activeAxisDirection
        )

        if (resolved != activeAxisDirection) {
            axisRepeatJob?.cancel()
            activeAxisDirection = resolved
            if (resolved != null) {
                emit(resolved, InputSource.HARDWARE_AXIS)
                axisRepeatJob = scope.launch {
                    delay(AXIS_REPEAT_INITIAL_DELAY_MS)
                    while (activeAxisDirection == resolved) {
                        emit(resolved, InputSource.HARDWARE_AXIS)
                        delay(AXIS_REPEAT_INTERVAL_MS)
                    }
                }
            }
        }
        return true
    }

    fun emitVirtual(command: ControllerCommand) {
        emit(command, InputSource.VIRTUAL_CONTROLLER)
    }

    fun emitSystemBack() {
        emit(ControllerCommand.BACK, InputSource.SYSTEM_BACK)
    }

    fun cancelAxisRepeat() {
        axisRepeatJob?.cancel()
        axisRepeatJob = null
        activeAxisDirection = null
    }

    private fun emit(command: ControllerCommand, source: InputSource) {
        _events.tryEmit(
            RoutedInputEvent(
                command = command,
                source = source,
                timestampMs = clockMs()
            )
        )
    }

    private fun ControllerCommand.isDirectional(): Boolean =
        this == ControllerCommand.MOVE_UP ||
            this == ControllerCommand.MOVE_DOWN ||
            this == ControllerCommand.MOVE_LEFT ||
            this == ControllerCommand.MOVE_RIGHT

    companion object {
        const val AXIS_ACTIVATE_THRESHOLD = 0.55f
        const val AXIS_RELEASE_THRESHOLD = 0.30f
        const val AXIS_REPEAT_INITIAL_DELAY_MS = 320L
        const val AXIS_REPEAT_INTERVAL_MS = 180L

        fun mapKeyCodeToCommand(keyCode: Int): ControllerCommand? = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> ControllerCommand.MOVE_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> ControllerCommand.MOVE_DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> ControllerCommand.MOVE_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> ControllerCommand.MOVE_RIGHT
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER -> ControllerCommand.CONFIRM
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE -> ControllerCommand.BACK
            KeyEvent.KEYCODE_BUTTON_L1 -> ControllerCommand.PREV_HUB
            KeyEvent.KEYCODE_BUTTON_R1 -> ControllerCommand.NEXT_HUB
            KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_BUTTON_MODE -> ControllerCommand.TOGGLE_QUICK_PANEL
            KeyEvent.KEYCODE_HOME -> ControllerCommand.HOME
            else -> null
        }

        /**
         * Hysteresis-based direction resolver preventing analog stick jitter.
         */
        fun resolveAxisDirection(
            x: Float,
            y: Float,
            current: ControllerCommand?
        ): ControllerCommand? {
            if (current != null) {
                val stillHeld = when (current) {
                    ControllerCommand.MOVE_LEFT -> x <= -AXIS_RELEASE_THRESHOLD && abs(x) >= abs(y) * 0.7f
                    ControllerCommand.MOVE_RIGHT -> x >= AXIS_RELEASE_THRESHOLD && abs(x) >= abs(y) * 0.7f
                    ControllerCommand.MOVE_UP -> y <= -AXIS_RELEASE_THRESHOLD && abs(y) >= abs(x) * 0.7f
                    ControllerCommand.MOVE_DOWN -> y >= AXIS_RELEASE_THRESHOLD && abs(y) >= abs(x) * 0.7f
                    else -> false
                }
                if (stillHeld) return current
            }

            val absX = abs(x)
            val absY = abs(y)
            return when {
                absX >= absY && x <= -AXIS_ACTIVATE_THRESHOLD -> ControllerCommand.MOVE_LEFT
                absX >= absY && x >= AXIS_ACTIVATE_THRESHOLD -> ControllerCommand.MOVE_RIGHT
                absY > absX && y <= -AXIS_ACTIVATE_THRESHOLD -> ControllerCommand.MOVE_UP
                absY > absX && y >= AXIS_ACTIVATE_THRESHOLD -> ControllerCommand.MOVE_DOWN
                else -> null
            }
        }
    }
}
