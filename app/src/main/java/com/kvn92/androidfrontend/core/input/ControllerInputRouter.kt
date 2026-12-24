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
 * Maps physical AYN Thor / gamepad keys, dual analog sticks, hat axes, analog triggers,
 * system Back, and the portrait 1:1 Virtual Controller deck into one unified stream.
 *
 * Face-button contract (no A/B swap setting):
 * - KEYCODE_BUTTON_A / DPAD_CENTER / ENTER -> CONFIRM
 * - KEYCODE_BUTTON_B / BACK / ESCAPE       -> BACK
 * - KEYCODE_BUTTON_X                       -> ACTION_X
 * - KEYCODE_BUTTON_Y                       -> ACTION_Y
 * - KEYCODE_BUTTON_L1 / R1                 -> PREV_HUB / NEXT_HUB
 * - KEYCODE_BUTTON_L2 / R2 (and triggers)  -> TRIGGER_L2 / TRIGGER_R2
 * - KEYCODE_BUTTON_THUMBL / THUMBR         -> LEFT_STICK_CLICK / RIGHT_STICK_CLICK
 * - KEYCODE_BUTTON_SELECT                  -> SELECT
 * - KEYCODE_BUTTON_START / MENU / MODE     -> TOGGLE_QUICK_PANEL
 * - KEYCODE_HOME                           -> HOME
 */
class ControllerInputRouter(
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val _events = MutableSharedFlow<RoutedInputEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<RoutedInputEvent> = _events.asSharedFlow()

    private var activeLeftStickDirection: ControllerCommand? = null
    private var leftStickRepeatJob: Job? = null

    private var activeRightStickDirection: ControllerCommand? = null
    private var rightStickRepeatJob: Job? = null

    private var l2Latched: Boolean = false
    private var r2Latched: Boolean = false

    private data class LastEmission(val source: InputSource, val timestampMs: Long)
    private val lastHardwareEmission = mutableMapOf<ControllerCommand, LastEmission>()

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

        emitHardware(command, InputSource.HARDWARE_KEY)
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
        updateLeftStick(primaryX, primaryY, scope, InputSource.HARDWARE_AXIS)

        val rightX = event.getAxisValue(MotionEvent.AXIS_Z)
        val rightY = event.getAxisValue(MotionEvent.AXIS_RZ)
        updateRightStick(rightX, rightY, scope, InputSource.HARDWARE_AXIS)

        val l2Value = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        )
        val r2Value = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        )
        handleTriggerAxis(l2Value, r2Value, InputSource.HARDWARE_AXIS)
        return true
    }

    fun updateVirtualLeftStick(x: Float, y: Float, scope: CoroutineScope) {
        updateLeftStick(x, y, scope, InputSource.VIRTUAL_CONTROLLER)
    }

    fun updateVirtualRightStick(x: Float, y: Float, scope: CoroutineScope) {
        updateRightStick(x, y, scope, InputSource.VIRTUAL_CONTROLLER)
    }

    fun emitVirtual(command: ControllerCommand) {
        emit(command, InputSource.VIRTUAL_CONTROLLER)
    }

    fun emitSystemBack() {
        emit(ControllerCommand.BACK, InputSource.SYSTEM_BACK)
    }

    fun cancelAxisRepeat() {
        leftStickRepeatJob?.cancel()
        leftStickRepeatJob = null
        activeLeftStickDirection = null

        rightStickRepeatJob?.cancel()
        rightStickRepeatJob = null
        activeRightStickDirection = null

        l2Latched = false
        r2Latched = false
        lastHardwareEmission.clear()
    }

    private fun updateLeftStick(
        x: Float,
        y: Float,
        scope: CoroutineScope,
        source: InputSource
    ) {
        val resolved = resolveAxisDirection(
            x = x,
            y = y,
            current = activeLeftStickDirection
        )
        if (resolved != activeLeftStickDirection) {
            leftStickRepeatJob?.cancel()
            activeLeftStickDirection = resolved
            if (resolved != null) {
                if (source == InputSource.HARDWARE_AXIS) {
                    emitHardware(resolved, source)
                } else {
                    emit(resolved, source)
                }
                leftStickRepeatJob = scope.launch {
                    delay(AXIS_REPEAT_INITIAL_DELAY_MS)
                    while (activeLeftStickDirection == resolved) {
                        emit(resolved, source)
                        delay(AXIS_REPEAT_INTERVAL_MS)
                    }
                }
            }
        }
    }

    private fun updateRightStick(
        x: Float,
        y: Float,
        scope: CoroutineScope,
        source: InputSource
    ) {
        val resolved = resolveRightStickDirection(
            x = x,
            y = y,
            current = activeRightStickDirection
        )
        if (resolved != activeRightStickDirection) {
            rightStickRepeatJob?.cancel()
            activeRightStickDirection = resolved
            if (resolved != null) {
                if (source == InputSource.HARDWARE_AXIS) {
                    emitHardware(resolved, source)
                } else {
                    emit(resolved, source)
                }
                rightStickRepeatJob = scope.launch {
                    delay(AXIS_REPEAT_INITIAL_DELAY_MS)
                    while (activeRightStickDirection == resolved) {
                        emit(resolved, source)
                        delay(AXIS_REPEAT_INTERVAL_MS)
                    }
                }
            }
        }
    }

    private fun handleTriggerAxis(l2Value: Float, r2Value: Float, source: InputSource) {
        if (!l2Latched && l2Value >= AXIS_ACTIVATE_THRESHOLD) {
            l2Latched = true
            emitHardware(ControllerCommand.TRIGGER_L2, source)
        } else if (l2Latched && l2Value <= AXIS_RELEASE_THRESHOLD) {
            l2Latched = false
        }

        if (!r2Latched && r2Value >= AXIS_ACTIVATE_THRESHOLD) {
            r2Latched = true
            emitHardware(ControllerCommand.TRIGGER_R2, source)
        } else if (r2Latched && r2Value <= AXIS_RELEASE_THRESHOLD) {
            r2Latched = false
        }
    }

    /**
     * Suppresses cross-source duplicate emissions when Android sends BOTH a KeyEvent and
     * a MotionEvent for the same physical trigger (L2/R2) or stick/D-pad direction.
     * Same-source rapid taps and intentional hold-repeats are never suppressed.
     */
    internal fun emitHardware(command: ControllerCommand, source: InputSource): Boolean {
        val now = clockMs()
        val dedupWindow = when (command) {
            ControllerCommand.TRIGGER_L2,
            ControllerCommand.TRIGGER_R2 -> TRIGGER_DEDUP_WINDOW_MS
            ControllerCommand.MOVE_UP,
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.MOVE_RIGHT -> DIRECTION_DEDUP_WINDOW_MS
            else -> 0L
        }
        if (dedupWindow > 0L) {
            val prev = lastHardwareEmission[command]
            if (prev != null && prev.source != source && (now - prev.timestampMs) in 0L until dedupWindow) {
                return false
            }
            lastHardwareEmission[command] = LastEmission(source = source, timestampMs = now)
        }
        emit(command, source)
        return true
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
            this == ControllerCommand.MOVE_RIGHT ||
            this == ControllerCommand.RIGHT_STICK_UP ||
            this == ControllerCommand.RIGHT_STICK_DOWN ||
            this == ControllerCommand.RIGHT_STICK_LEFT ||
            this == ControllerCommand.RIGHT_STICK_RIGHT

    companion object {
        const val AXIS_ACTIVATE_THRESHOLD = 0.55f
        const val AXIS_RELEASE_THRESHOLD = 0.30f
        const val AXIS_REPEAT_INITIAL_DELAY_MS = 320L
        const val AXIS_REPEAT_INTERVAL_MS = 180L
        const val TRIGGER_DEDUP_WINDOW_MS = 280L
        const val DIRECTION_DEDUP_WINDOW_MS = 180L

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
            KeyEvent.KEYCODE_BUTTON_X -> ControllerCommand.ACTION_X
            KeyEvent.KEYCODE_BUTTON_Y -> ControllerCommand.ACTION_Y
            KeyEvent.KEYCODE_BUTTON_L1 -> ControllerCommand.PREV_HUB
            KeyEvent.KEYCODE_BUTTON_R1 -> ControllerCommand.NEXT_HUB
            KeyEvent.KEYCODE_BUTTON_L2 -> ControllerCommand.TRIGGER_L2
            KeyEvent.KEYCODE_BUTTON_R2 -> ControllerCommand.TRIGGER_R2
            KeyEvent.KEYCODE_BUTTON_THUMBL -> ControllerCommand.LEFT_STICK_CLICK
            KeyEvent.KEYCODE_BUTTON_THUMBR -> ControllerCommand.RIGHT_STICK_CLICK
            KeyEvent.KEYCODE_BUTTON_SELECT -> ControllerCommand.SELECT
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

        /**
         * Hysteresis-based right analog stick resolver emitting RIGHT_STICK_* commands.
         */
        fun resolveRightStickDirection(
            x: Float,
            y: Float,
            current: ControllerCommand?
        ): ControllerCommand? {
            val mappedCurrent = when (current) {
                ControllerCommand.RIGHT_STICK_LEFT -> ControllerCommand.MOVE_LEFT
                ControllerCommand.RIGHT_STICK_RIGHT -> ControllerCommand.MOVE_RIGHT
                ControllerCommand.RIGHT_STICK_UP -> ControllerCommand.MOVE_UP
                ControllerCommand.RIGHT_STICK_DOWN -> ControllerCommand.MOVE_DOWN
                else -> null
            }
            return when (resolveAxisDirection(x, y, mappedCurrent)) {
                ControllerCommand.MOVE_LEFT -> ControllerCommand.RIGHT_STICK_LEFT
                ControllerCommand.MOVE_RIGHT -> ControllerCommand.RIGHT_STICK_RIGHT
                ControllerCommand.MOVE_UP -> ControllerCommand.RIGHT_STICK_UP
                ControllerCommand.MOVE_DOWN -> ControllerCommand.RIGHT_STICK_DOWN
                else -> null
            }
        }
    }
}
