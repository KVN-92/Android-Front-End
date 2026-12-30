package com.kvn92.arcds.core.input

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Pure-Kotlin 3-stage hold acceleration curve shared by physical D-pads,
 * analog sticks (tilt-sensitive), LT/RT triggers, and virtual test controls.
 */
object NavigationAccelerationCurve {
    const val DPAD_INITIAL_DELAY_MS = 300L
    const val DPAD_STAGE2_START_MS = 165L
    const val DPAD_STAGE2_END_MS = 85L
    const val DPAD_STAGE3_GLIDE_MS = 55L
    const val RAMP_DURATION_MS = 1200L

    const val TRIGGER_INITIAL_DELAY_MS = 320L
    const val TRIGGER_STAGE2_START_MS = 145L
    const val TRIGGER_STAGE2_END_MS = 85L
    const val TRIGGER_STAGE3_GLIDE_MS = 70L

    const val KB_INITIAL_DELAY_MS = 180L
    const val KB_STAGE2_START_MS = 95L
    const val KB_STAGE2_END_MS = 55L
    const val KB_STAGE3_GLIDE_MS = 42L

    fun computeDirectionalInitialDelayMs(
        isAnalogStick: Boolean,
        deflection: Float = 1f,
        keyboardActive: Boolean = false
    ): Long {
        if (keyboardActive) {
            if (!isAnalogStick) return KB_INITIAL_DELAY_MS
            val norm = normalizeDeflection(deflection)
            val scale = 1.25f - (0.35f * norm)
            return (KB_INITIAL_DELAY_MS * scale).toLong().coerceIn(145L, 240L)
        }
        if (!isAnalogStick) return DPAD_INITIAL_DELAY_MS
        val norm = normalizeDeflection(deflection)
        val scale = 1.45f - (0.60f * norm)
        return (DPAD_INITIAL_DELAY_MS * scale).toLong().coerceIn(240L, 440L)
    }

    fun computeDirectionalRepeatDelayMs(
        elapsedHoldMs: Long,
        isAnalogStick: Boolean,
        deflection: Float = 1f,
        keyboardActive: Boolean = false
    ): Long {
        val initDelay = if (keyboardActive) KB_INITIAL_DELAY_MS else DPAD_INITIAL_DELAY_MS
        val stage2Start = if (keyboardActive) KB_STAGE2_START_MS else DPAD_STAGE2_START_MS
        val stage2End = if (keyboardActive) KB_STAGE2_END_MS else DPAD_STAGE2_END_MS
        val stage3Glide = if (keyboardActive) KB_STAGE3_GLIDE_MS else DPAD_STAGE3_GLIDE_MS

        val base = when {
            elapsedHoldMs >= RAMP_DURATION_MS -> stage3Glide
            elapsedHoldMs <= initDelay -> stage2Start
            else -> {
                val t = ((elapsedHoldMs - initDelay).toFloat() /
                    (RAMP_DURATION_MS - initDelay).toFloat()).coerceIn(0f, 1f)
                (stage2Start - ((stage2Start - stage2End) * t)).toLong()
            }
        }
        if (!isAnalogStick) return base

        val norm = normalizeDeflection(deflection)
        val scale = 1.65f - (0.80f * norm)
        val scaled = (base * scale).toLong()
        val minMs = if (keyboardActive) 38L else 48L
        return if (norm < 0.45f) {
            scaled.coerceIn(if (keyboardActive) 75L else 115L, 260L)
        } else {
            scaled.coerceIn(minMs, 260L)
        }
    }

    fun computeTriggerRepeatDelayMs(elapsedHoldMs: Long): Long = when {
        elapsedHoldMs >= RAMP_DURATION_MS -> TRIGGER_STAGE3_GLIDE_MS
        elapsedHoldMs <= TRIGGER_INITIAL_DELAY_MS -> TRIGGER_STAGE2_START_MS
        else -> {
            val t = ((elapsedHoldMs - TRIGGER_INITIAL_DELAY_MS).toFloat() /
                (RAMP_DURATION_MS - TRIGGER_INITIAL_DELAY_MS).toFloat()).coerceIn(0f, 1f)
            (TRIGGER_STAGE2_START_MS - ((TRIGGER_STAGE2_START_MS - TRIGGER_STAGE2_END_MS) * t)).toLong()
        }
    }

    private fun normalizeDeflection(deflection: Float): Float =
        ((deflection - ControllerInputRouter.AXIS_RELEASE_THRESHOLD) /
            (1f - ControllerInputRouter.AXIS_RELEASE_THRESHOLD)).coerceIn(0f, 1f)
}

enum class FaceButtonReleaseOutcome {
    TAP,
    CANCELLED,
    HOLD_ALREADY_FIRED
}

/**
 * Pure-Kotlin two-stage hold disambiguation for X and Y shortcuts:
 * - Release before [INTENT_DELAY_MS] (200ms) fires the instant tap action.
 * - Holding past [INTENT_DELAY_MS] enters a [CHARGE_DURATION_MS] (400ms) hold charge window.
 * - Reaching [TOTAL_HOLD_MS] (600ms) fires the hold action immediately (with haptic feedback downstream).
 * - Releasing between 200ms and 599ms cancels cleanly without triggering either tap or hold.
 */
object FaceButtonHoldPolicy {
    const val INTENT_DELAY_MS = 200L
    const val CHARGE_DURATION_MS = 400L
    const val TOTAL_HOLD_MS = INTENT_DELAY_MS + CHARGE_DURATION_MS

    fun holdVariantOrNull(command: ControllerCommand): ControllerCommand? = when (command) {
        ControllerCommand.ACTION_X -> ControllerCommand.HOLD_ACTION_X
        ControllerCommand.ACTION_Y -> ControllerCommand.HOLD_ACTION_Y
        else -> null
    }

    fun resolveRelease(
        elapsedMs: Long,
        holdAlreadyFired: Boolean,
        isCanceled: Boolean = false
    ): FaceButtonReleaseOutcome = when {
        holdAlreadyFired -> FaceButtonReleaseOutcome.HOLD_ALREADY_FIRED
        isCanceled -> FaceButtonReleaseOutcome.CANCELLED
        elapsedMs < INTENT_DELAY_MS -> FaceButtonReleaseOutcome.TAP
        else -> FaceButtonReleaseOutcome.CANCELLED
    }
}

/**
 * Maps physical AYN Thor / gamepad keys, dual analog sticks, hat axes, analog triggers,
 * system Back, and the portrait 1:1 Virtual Controller deck into one unified stream
 * with smooth 3-stage hold acceleration.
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

    private val _controllerActivityPulse = MutableStateFlow(0L)
    val controllerActivityPulse: StateFlow<Long> = _controllerActivityPulse.asStateFlow()

    private fun pulseControllerActivity() {
        _controllerActivityPulse.value = _controllerActivityPulse.value + 1L
    }

    @Volatile
    var swapFaceButtons: Boolean = false

    @Volatile
    var keyboardActive: Boolean = false

    /**
     * When true, X and Y use two-stage Tap (<200ms) vs Hold (200ms + 400ms = 600ms)
     * disambiguation. Automatically bypassed inside the Console Keyboard and active local modals.
     */
    @Volatile
    var shouldDisambiguateFaceHold: () -> Boolean = { false }

    @Volatile
    var onInputTrace: ((keyLabel: String, action: String, latencyMs: Float) -> Unit)? = null

    /**
     * When true (Developer Debug Mode enabled and no active game running), SELECT and START
     * use a 120ms chord window so pressing SELECT+START simultaneously emits TOGGLE_DEBUG_INSPECTOR
     * without prematurely firing SELECT or the Quick Panel.
     */
    @Volatile
    var isDebugChordEnabled: () -> Boolean = { false }

    /**
     * True while the transparent Debug Inspector drawer is currently open.
     * Routes L3 hold/release exclusively to Push-to-Talk Voice Journal while keeping
     * all other gamepad navigation live on the target screen.
     */
    @Volatile
    var isDebugInspectorOpen: () -> Boolean = { false }

    @Volatile
    var onDebugVoiceHoldChanged: ((isHeld: Boolean) -> Unit)? = null

    private var isSelectKeyHeld: Boolean = false
    private var isStartKeyHeld: Boolean = false
    private var debugChordConsumedCurrentHold: Boolean = false
    private var pendingDebugChordCommand: ControllerCommand? = null
    private var pendingDebugChordJob: Job? = null
    private var isL3DebugVoiceHeld: Boolean = false

    private var activeLeftStickDirection: ControllerCommand? = null
    private var leftStickRepeatJob: Job? = null
    private var leftStickPeakDeflection: Float = 0f
    private var lastLeftStickAnalogDirection: ControllerCommand? = null
    private var leftStickSnapbackGuardUntilMs: Long = 0L

    @Volatile
    private var leftStickDeflection: Float = 1f

    @Volatile
    private var leftStickIsAnalog: Boolean = true

    private var activeRightStickDirection: ControllerCommand? = null
    private var rightStickRepeatJob: Job? = null
    private var rightStickPeakDeflection: Float = 0f
    private var lastRightStickDirection: ControllerCommand? = null
    private var rightStickSnapbackGuardUntilMs: Long = 0L

    @Volatile
    private var rightStickDeflection: Float = 1f

    private var activeHeldKeyCommand: ControllerCommand? = null
    private var keyHoldRepeatJob: Job? = null

    private val activeHardwareFaceHoldJobs = mutableMapOf<ControllerCommand, Job>()
    private val activeHardwareFacePressStartMs = mutableMapOf<ControllerCommand, Long>()
    private val hardwareFaceHoldFired = mutableSetOf<ControllerCommand>()

    private val activeVirtualFaceHoldJobs = mutableMapOf<ControllerCommand, Job>()
    private val activeVirtualFacePressStartMs = mutableMapOf<ControllerCommand, Long>()
    private val virtualFaceHoldFired = mutableSetOf<ControllerCommand>()

    private var l2Latched: Boolean = false
    private var l2AxisRepeatJob: Job? = null
    private var r2Latched: Boolean = false
    private var r2AxisRepeatJob: Job? = null

    private var activeVirtualHoldCommand: ControllerCommand? = null
    private var virtualHoldRepeatJob: Job? = null

    private data class LastEmission(val source: InputSource, val timestampMs: Long)
    private val lastHardwareEmission = mutableMapOf<ControllerCommand, LastEmission>()

    fun onKeyEvent(event: KeyEvent, scope: CoroutineScope? = null): Boolean {
        // Never swallow OS hardware volume buttons.
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            return false
        }

        val trace = onInputTrace
        val t0 = if (trace != null) System.nanoTime() else 0L
        val command = mapKeyCodeToCommand(event.keyCode, swapFaceButtons = swapFaceButtons) ?: return false
        val isCanceled = (event.flags and KeyEvent.FLAG_CANCELED) != 0
        val isRelease = event.action == KeyEvent.ACTION_UP || isCanceled
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val handled = handleKeyCommand(
            command = command,
            isDown = isDown,
            isRelease = isRelease,
            repeatCount = event.repeatCount,
            scope = scope,
            isCanceled = isCanceled
        )
        if (trace != null && isDown) {
            val latencyMs = (System.nanoTime() - t0) / 1_000_000f
            val keyName = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")
            val actionTag = if (event.repeatCount > 0) "KEY_REPEAT(${command.name})" else "KEY_DOWN(${command.name})"
            trace(keyName, actionTag, latencyMs)
        }
        return handled
    }

    internal fun handleKeyCommand(
        command: ControllerCommand,
        isDown: Boolean,
        isRelease: Boolean,
        repeatCount: Int,
        scope: CoroutineScope? = null,
        isCanceled: Boolean = false
    ): Boolean {
        val holdVariant = FaceButtonHoldPolicy.holdVariantOrNull(command)
        if (isRelease) {
            pulseControllerActivity()
            if (command == ControllerCommand.LEFT_STICK_CLICK && isL3DebugVoiceHeld) {
                isL3DebugVoiceHeld = false
                onDebugVoiceHoldChanged?.invoke(false)
                return true
            }
            if (command == ControllerCommand.SELECT || command == ControllerCommand.TOGGLE_QUICK_PANEL) {
                handleDebugChordRelease(command, InputSource.HARDWARE_KEY)
                return true
            }
            if (holdVariant != null && (
                    activeHardwareFaceHoldJobs.containsKey(command) ||
                        activeHardwareFacePressStartMs.containsKey(command) ||
                        hardwareFaceHoldFired.contains(command)
                    )
            ) {
                activeHardwareFaceHoldJobs.remove(command)?.cancel()
                val alreadyFired = hardwareFaceHoldFired.remove(command)
                val startedAt = activeHardwareFacePressStartMs.remove(command)
                if (startedAt != null || alreadyFired) {
                    val elapsed = if (startedAt != null) (clockMs() - startedAt).coerceAtLeast(0L) else FaceButtonHoldPolicy.TOTAL_HOLD_MS
                    if (FaceButtonHoldPolicy.resolveRelease(elapsed, alreadyFired, isCanceled) == FaceButtonReleaseOutcome.TAP) {
                        emitHardware(command, InputSource.HARDWARE_KEY, isRepeat = false)
                    }
                    return true
                }
            }
            if (activeHeldKeyCommand == command) {
                keyHoldRepeatJob?.cancel()
                keyHoldRepeatJob = null
                activeHeldKeyCommand = null
            }
            // Always consume ACTION_UP / canceled releases for mapped controller commands so
            // deduped or rolled key releases never leak into Android/Compose native focus traversal.
            return true
        }

        if (!isDown) return false

        if (command == ControllerCommand.LEFT_STICK_CLICK && isDebugInspectorOpen()) {
            if (repeatCount > 0) return true
            if (!isL3DebugVoiceHeld) {
                isL3DebugVoiceHeld = true
                pulseControllerActivity()
                onDebugVoiceHoldChanged?.invoke(true)
            }
            return true
        }

        if (command == ControllerCommand.SELECT || command == ControllerCommand.TOGGLE_QUICK_PANEL) {
            if (handleDebugChordDown(command, repeatCount, scope, InputSource.HARDWARE_KEY)) {
                return true
            }
        }

        if (holdVariant != null && scope != null && !keyboardActive && shouldDisambiguateFaceHold()) {
            if (repeatCount > 0) return true
            activeHardwareFaceHoldJobs.remove(command)?.cancel()
            hardwareFaceHoldFired.remove(command)
            activeHardwareFacePressStartMs[command] = clockMs()
            pulseControllerActivity()
            activeHardwareFaceHoldJobs[command] = scope.launch {
                delay(FaceButtonHoldPolicy.INTENT_DELAY_MS)
                delay(FaceButtonHoldPolicy.CHARGE_DURATION_MS)
                hardwareFaceHoldFired.add(command)
                activeHardwareFacePressStartMs.remove(command)
                activeHardwareFaceHoldJobs.remove(command)
                emitHardware(holdVariant, InputSource.HARDWARE_KEY, isRepeat = false)
            }
            return true
        }

        if (repeatCount > 0) {
            if (!command.isRepeatableOnHold()) return true
            if (scope != null) return true // Coroutine hold-acceleration loop handles repeats.
            emitHardware(command, InputSource.HARDWARE_KEY, isRepeat = true)
            return true
        }

        keyHoldRepeatJob?.cancel()
        keyHoldRepeatJob = null
        activeHeldKeyCommand = null

        val emitted = emitHardware(command, InputSource.HARDWARE_KEY, isRepeat = false)
        if (emitted && command.isPrimaryDirectional()) {
            // Mutually exclusive directional repeat ownership: stop any competing axis/hat repeat loop.
            leftStickRepeatJob?.cancel()
            leftStickRepeatJob = null
            activeLeftStickDirection = null
            leftStickPeakDeflection = 0f
        }
        if (emitted && command.isRepeatableOnHold() && scope != null) {
            activeHeldKeyCommand = command
            keyHoldRepeatJob = startCommandHoldLoop(
                scope = scope,
                command = command,
                source = InputSource.HARDWARE_KEY,
                isTrigger = command == ControllerCommand.TRIGGER_L2 || command == ControllerCommand.TRIGGER_R2,
                isActive = { activeHeldKeyCommand == command }
            )
        }
        return true
    }

    fun onGenericMotionEvent(event: MotionEvent, scope: CoroutineScope): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick && !isGamepad) return false
        if (event.action != MotionEvent.ACTION_MOVE) return false

        val hatX = getCenteredAxis(event, MotionEvent.AXIS_HAT_X)
        val hatY = getCenteredAxis(event, MotionEvent.AXIS_HAT_Y)
        val stickX = getCenteredAxis(event, MotionEvent.AXIS_X)
        val stickY = getCenteredAxis(event, MotionEvent.AXIS_Y)

        // Keep D-pad Hat and Left Analog Stick vectors strictly separate so mild stick drift
        // never contaminates crisp D-pad hat presses.
        val hatMag = maxOf(abs(hatX), abs(hatY))
        val stickMag = maxOf(abs(stickX), abs(stickY))
        val usingHat = hatMag >= AXIS_RELEASE_THRESHOLD || (hatMag > 0f && hatMag >= stickMag)
        val primaryX = if (usingHat) hatX else stickX
        val primaryY = if (usingHat) hatY else stickY
        updateLeftStick(
            x = primaryX,
            y = primaryY,
            scope = scope,
            source = InputSource.HARDWARE_AXIS,
            isAnalogStick = !usingHat
        )

        // Only treat AXIS_Z/AXIS_RZ (or fallback AXIS_RX/AXIS_RY) as right-stick axes when they
        // are genuinely centered [-1..1] ranges; ignore unipolar [0..1] trigger axes.
        val useZForRightStick = event.device == null ||
            hasCenteredAxisRange(event, MotionEvent.AXIS_Z) ||
            hasCenteredAxisRange(event, MotionEvent.AXIS_RZ)
        val rightX = if (useZForRightStick) {
            getCenteredAxis(event, MotionEvent.AXIS_Z)
        } else {
            getCenteredAxis(event, MotionEvent.AXIS_RX)
        }
        val rightY = if (useZForRightStick) {
            getCenteredAxis(event, MotionEvent.AXIS_RZ)
        } else {
            getCenteredAxis(event, MotionEvent.AXIS_RY)
        }
        updateRightStick(rightX, rightY, scope, InputSource.HARDWARE_AXIS)

        val l2Value = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        )
        val r2Value = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        )
        handleTriggerAxis(l2Value, r2Value, InputSource.HARDWARE_AXIS, scope)
        return true
    }

    private fun hasCenteredAxisRange(event: MotionEvent, axis: Int): Boolean {
        val range = event.device?.getMotionRange(axis, event.source) ?: return false
        return range.min < -0.05f && range.max > 0.05f
    }

    private fun getCenteredAxis(event: MotionEvent, axis: Int): Float {
        val device = event.device ?: return event.getAxisValue(axis)
        val range = device.getMotionRange(axis, event.source) ?: return 0f
        // Unipolar [0..1] trigger axes are not centered sticks/hats.
        if (range.min >= -0.05f) return 0f
        val raw = event.getAxisValue(axis)
        val center = (range.min + range.max) * 0.5f
        val halfSpan = ((range.max - range.min) * 0.5f).coerceAtLeast(0.001f)
        val normalized = ((raw - center) / halfSpan).coerceIn(-1f, 1f)
        val flatNorm = (range.flat / halfSpan).coerceAtLeast(AXIS_FLAT_FLOOR)
        return if (abs(normalized) <= flatNorm) 0f else normalized
    }

    fun updateVirtualLeftStick(x: Float, y: Float, scope: CoroutineScope) {
        updateLeftStick(x, y, scope, InputSource.VIRTUAL_CONTROLLER, isAnalogStick = true)
    }

    fun updateVirtualRightStick(x: Float, y: Float, scope: CoroutineScope) {
        updateRightStick(x, y, scope, InputSource.VIRTUAL_CONTROLLER)
    }

    fun onVirtualButtonPress(command: ControllerCommand, scope: CoroutineScope) {
        if (command == ControllerCommand.LEFT_STICK_CLICK && isDebugInspectorOpen()) {
            if (!isL3DebugVoiceHeld) {
                isL3DebugVoiceHeld = true
                pulseControllerActivity()
                onDebugVoiceHoldChanged?.invoke(true)
            }
            return
        }
        if (command == ControllerCommand.SELECT || command == ControllerCommand.TOGGLE_QUICK_PANEL) {
            if (handleDebugChordDown(command, repeatCount = 0, scope = scope, source = InputSource.VIRTUAL_CONTROLLER)) {
                return
            }
        }
        val holdVariant = FaceButtonHoldPolicy.holdVariantOrNull(command)
        if (holdVariant != null && !keyboardActive && shouldDisambiguateFaceHold()) {
            activeVirtualFaceHoldJobs.remove(command)?.cancel()
            virtualFaceHoldFired.remove(command)
            activeVirtualFacePressStartMs[command] = clockMs()
            pulseControllerActivity()
            activeVirtualFaceHoldJobs[command] = scope.launch {
                delay(FaceButtonHoldPolicy.INTENT_DELAY_MS)
                delay(FaceButtonHoldPolicy.CHARGE_DURATION_MS)
                virtualFaceHoldFired.add(command)
                activeVirtualFacePressStartMs.remove(command)
                activeVirtualFaceHoldJobs.remove(command)
                emit(holdVariant, InputSource.VIRTUAL_CONTROLLER, isRepeat = false)
            }
            return
        }

        virtualHoldRepeatJob?.cancel()
        virtualHoldRepeatJob = null
        activeVirtualHoldCommand = null

        emit(command, InputSource.VIRTUAL_CONTROLLER, isRepeat = false)
        if (command.isRepeatableOnHold()) {
            activeVirtualHoldCommand = command
            virtualHoldRepeatJob = startCommandHoldLoop(
                scope = scope,
                command = command,
                source = InputSource.VIRTUAL_CONTROLLER,
                isTrigger = command == ControllerCommand.TRIGGER_L2 || command == ControllerCommand.TRIGGER_R2,
                isActive = { activeVirtualHoldCommand == command }
            )
        }
    }

    fun onVirtualButtonRelease(command: ControllerCommand, isCanceled: Boolean = false) {
        pulseControllerActivity()
        if (command == ControllerCommand.LEFT_STICK_CLICK && isL3DebugVoiceHeld) {
            isL3DebugVoiceHeld = false
            onDebugVoiceHoldChanged?.invoke(false)
            return
        }
        if (command == ControllerCommand.SELECT || command == ControllerCommand.TOGGLE_QUICK_PANEL) {
            if (isSelectKeyHeld || isStartKeyHeld || pendingDebugChordCommand != null || debugChordConsumedCurrentHold) {
                handleDebugChordRelease(command, InputSource.VIRTUAL_CONTROLLER)
                return
            }
        }
        if (activeVirtualFaceHoldJobs.containsKey(command) ||
            activeVirtualFacePressStartMs.containsKey(command) ||
            virtualFaceHoldFired.contains(command)
        ) {
            activeVirtualFaceHoldJobs.remove(command)?.cancel()
            val alreadyFired = virtualFaceHoldFired.remove(command)
            val startedAt = activeVirtualFacePressStartMs.remove(command)
            if (startedAt != null && !alreadyFired) {
                val elapsed = (clockMs() - startedAt).coerceAtLeast(0L)
                if (FaceButtonHoldPolicy.resolveRelease(elapsed, alreadyFired, isCanceled) == FaceButtonReleaseOutcome.TAP) {
                    emit(command, InputSource.VIRTUAL_CONTROLLER, isRepeat = false)
                }
            }
            return
        }
        if (activeVirtualHoldCommand == command) {
            virtualHoldRepeatJob?.cancel()
            virtualHoldRepeatJob = null
            activeVirtualHoldCommand = null
        }
    }

    fun emitVirtual(command: ControllerCommand) {
        emit(command, InputSource.VIRTUAL_CONTROLLER, isRepeat = false)
    }

    fun emitToggleDebugInspector() {
        emit(ControllerCommand.TOGGLE_DEBUG_INSPECTOR, InputSource.VIRTUAL_CONTROLLER, isRepeat = false)
    }

    private fun handleDebugChordDown(
        command: ControllerCommand,
        repeatCount: Int,
        scope: CoroutineScope?,
        source: InputSource
    ): Boolean {
        if (!isDebugChordEnabled()) return false
        if (repeatCount > 0) return true

        if (command == ControllerCommand.SELECT) {
            isSelectKeyHeld = true
        } else if (command == ControllerCommand.TOGGLE_QUICK_PANEL) {
            isStartKeyHeld = true
        }

        val partnerHeld = if (command == ControllerCommand.SELECT) isStartKeyHeld else isSelectKeyHeld
        if (partnerHeld) {
            pendingDebugChordJob?.cancel()
            pendingDebugChordJob = null
            pendingDebugChordCommand = null
            if (!debugChordConsumedCurrentHold) {
                debugChordConsumedCurrentHold = true
                if (source == InputSource.HARDWARE_KEY) {
                    emitHardware(ControllerCommand.TOGGLE_DEBUG_INSPECTOR, source, isRepeat = false)
                } else {
                    emit(ControllerCommand.TOGGLE_DEBUG_INSPECTOR, source, isRepeat = false)
                }
            }
            return true
        }

        if (debugChordConsumedCurrentHold) return true
        if (scope == null) {
            // Synchronous fallback when no coroutine scope is available (e.g., unit tests without scope)
            pendingDebugChordCommand = command
            return true
        }
        pendingDebugChordJob?.cancel()
        pendingDebugChordCommand = command
        pendingDebugChordJob = scope.launch {
            delay(DEBUG_CHORD_WINDOW_MS)
            val pending = pendingDebugChordCommand
            pendingDebugChordCommand = null
            pendingDebugChordJob = null
            if (pending != null && !debugChordConsumedCurrentHold) {
                if (source == InputSource.HARDWARE_KEY) {
                    emitHardware(pending, source, isRepeat = false)
                } else {
                    emit(pending, source, isRepeat = false)
                }
            }
        }
        return true
    }

    private fun handleDebugChordRelease(command: ControllerCommand, source: InputSource) {
        if (command == ControllerCommand.SELECT) {
            isSelectKeyHeld = false
        } else if (command == ControllerCommand.TOGGLE_QUICK_PANEL) {
            isStartKeyHeld = false
        }
        if (pendingDebugChordCommand == command && !debugChordConsumedCurrentHold) {
            pendingDebugChordJob?.cancel()
            pendingDebugChordJob = null
            pendingDebugChordCommand = null
            if (source == InputSource.HARDWARE_KEY) {
                emitHardware(command, source, isRepeat = false)
            } else {
                emit(command, source, isRepeat = false)
            }
        }
        if (!isSelectKeyHeld && !isStartKeyHeld) {
            debugChordConsumedCurrentHold = false
        }
    }

    fun emitSystemBack() {
        emit(ControllerCommand.BACK, InputSource.SYSTEM_BACK, isRepeat = false)
    }

    fun cancelAxisRepeat() {
        leftStickRepeatJob?.cancel()
        leftStickRepeatJob = null
        activeLeftStickDirection = null
        leftStickPeakDeflection = 0f
        lastLeftStickAnalogDirection = null
        leftStickSnapbackGuardUntilMs = 0L

        rightStickRepeatJob?.cancel()
        rightStickRepeatJob = null
        activeRightStickDirection = null
        rightStickPeakDeflection = 0f
        lastRightStickDirection = null
        rightStickSnapbackGuardUntilMs = 0L

        keyHoldRepeatJob?.cancel()
        keyHoldRepeatJob = null
        activeHeldKeyCommand = null

        activeHardwareFaceHoldJobs.values.forEach { it.cancel() }
        activeHardwareFaceHoldJobs.clear()
        activeHardwareFacePressStartMs.clear()
        hardwareFaceHoldFired.clear()

        activeVirtualFaceHoldJobs.values.forEach { it.cancel() }
        activeVirtualFaceHoldJobs.clear()
        activeVirtualFacePressStartMs.clear()
        virtualFaceHoldFired.clear()

        l2AxisRepeatJob?.cancel()
        l2AxisRepeatJob = null
        l2Latched = false

        r2AxisRepeatJob?.cancel()
        r2AxisRepeatJob = null
        r2Latched = false

        virtualHoldRepeatJob?.cancel()
        virtualHoldRepeatJob = null
        activeVirtualHoldCommand = null

        pendingDebugChordJob?.cancel()
        pendingDebugChordJob = null
        pendingDebugChordCommand = null
        isSelectKeyHeld = false
        isStartKeyHeld = false
        debugChordConsumedCurrentHold = false
        if (isL3DebugVoiceHeld) {
            isL3DebugVoiceHeld = false
            onDebugVoiceHoldChanged?.invoke(false)
        }

        lastHardwareEmission.clear()
    }

    internal fun updateLeftStick(
        x: Float,
        y: Float,
        scope: CoroutineScope,
        source: InputSource,
        isAnalogStick: Boolean
    ) {
        val deflection = maxOf(abs(x), abs(y)).coerceIn(0f, 1f)
        val wasAnalog = leftStickIsAnalog
        leftStickDeflection = deflection
        leftStickIsAnalog = isAnalogStick
        if (deflection > 0.22f) {
            pulseControllerActivity()
        }
        val previous = activeLeftStickDirection
        val resolved = resolveAxisDirection(
            x = x,
            y = y,
            current = previous
        )
        if (resolved == previous) {
            if (resolved != null && isAnalogStick && deflection > leftStickPeakDeflection) {
                leftStickPeakDeflection = deflection
            }
            return
        }

        val now = clockMs()
        // Suppress spring snapback overshoot when an analog stick snaps back across center
        // after a strong flick. Never applies to digital D-pad / Hat presses.
        if (resolved != null &&
            isAnalogStick &&
            source == InputSource.HARDWARE_AXIS &&
            previous == null &&
            lastLeftStickAnalogDirection?.oppositeDirection() == resolved &&
            now < leftStickSnapbackGuardUntilMs
        ) {
            return
        }

        if (resolved == null && previous != null && wasAnalog &&
            source == InputSource.HARDWARE_AXIS &&
            leftStickPeakDeflection >= SNAPBACK_PEAK_THRESHOLD
        ) {
            lastLeftStickAnalogDirection = previous
            leftStickSnapbackGuardUntilMs = now + ANALOG_SNAPBACK_GUARD_MS
        } else if (resolved != null) {
            lastLeftStickAnalogDirection = null
            leftStickSnapbackGuardUntilMs = 0L
        }

        leftStickRepeatJob?.cancel()
        leftStickRepeatJob = null
        activeLeftStickDirection = resolved
        leftStickPeakDeflection = if (resolved != null && isAnalogStick) deflection else 0f

        if (resolved != null) {
            val emitted = if (source == InputSource.HARDWARE_AXIS) {
                emitHardware(resolved, source, isRepeat = false)
            } else {
                emit(resolved, source, isRepeat = false)
                true
            }
            if (emitted) {
                if (source == InputSource.HARDWARE_AXIS && activeHeldKeyCommand?.isPrimaryDirectional() == true) {
                    // Mutually exclusive directional repeat ownership: cancel any key hold loop.
                    keyHoldRepeatJob?.cancel()
                    keyHoldRepeatJob = null
                    activeHeldKeyCommand = null
                }
                leftStickRepeatJob = scope.launch {
                    val initialDelay = NavigationAccelerationCurve.computeDirectionalInitialDelayMs(
                        isAnalogStick = leftStickIsAnalog,
                        deflection = leftStickDeflection,
                        keyboardActive = keyboardActive
                    )
                    delay(initialDelay)
                    var elapsedMs = initialDelay
                    while (activeLeftStickDirection == resolved) {
                        if (source == InputSource.HARDWARE_AXIS) {
                            lastHardwareEmission[resolved] = LastEmission(source = source, timestampMs = clockMs())
                        }
                        emit(resolved, source, isRepeat = true)
                        val nextDelay = NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
                            elapsedHoldMs = elapsedMs,
                            isAnalogStick = leftStickIsAnalog,
                            deflection = leftStickDeflection,
                            keyboardActive = keyboardActive
                        )
                        delay(nextDelay)
                        elapsedMs += nextDelay
                    }
                }
            }
        }
    }

    internal fun updateRightStick(
        x: Float,
        y: Float,
        scope: CoroutineScope,
        source: InputSource
    ) {
        val deflection = maxOf(abs(x), abs(y)).coerceIn(0f, 1f)
        rightStickDeflection = deflection
        if (deflection > 0.22f) {
            pulseControllerActivity()
        }
        val previous = activeRightStickDirection
        val resolved = resolveRightStickDirection(
            x = x,
            y = y,
            current = previous
        )
        if (resolved == previous) {
            if (resolved != null && deflection > rightStickPeakDeflection) {
                rightStickPeakDeflection = deflection
            }
            return
        }

        val now = clockMs()
        if (resolved != null &&
            source == InputSource.HARDWARE_AXIS &&
            previous == null &&
            lastRightStickDirection?.oppositeDirection() == resolved &&
            now < rightStickSnapbackGuardUntilMs
        ) {
            return
        }

        if (resolved == null && previous != null &&
            source == InputSource.HARDWARE_AXIS &&
            rightStickPeakDeflection >= SNAPBACK_PEAK_THRESHOLD
        ) {
            lastRightStickDirection = previous
            rightStickSnapbackGuardUntilMs = now + ANALOG_SNAPBACK_GUARD_MS
        } else if (resolved != null) {
            lastRightStickDirection = null
            rightStickSnapbackGuardUntilMs = 0L
        }

        rightStickRepeatJob?.cancel()
        rightStickRepeatJob = null
        activeRightStickDirection = resolved
        rightStickPeakDeflection = if (resolved != null) deflection else 0f

        if (resolved != null) {
            val emitted = if (source == InputSource.HARDWARE_AXIS) {
                emitHardware(resolved, source, isRepeat = false)
            } else {
                emit(resolved, source, isRepeat = false)
                true
            }
            if (emitted) {
                rightStickRepeatJob = scope.launch {
                    val initialDelay = NavigationAccelerationCurve.computeDirectionalInitialDelayMs(
                        isAnalogStick = true,
                        deflection = rightStickDeflection,
                        keyboardActive = keyboardActive
                    )
                    delay(initialDelay)
                    var elapsedMs = initialDelay
                    while (activeRightStickDirection == resolved) {
                        emit(resolved, source, isRepeat = true)
                        val nextDelay = NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
                            elapsedHoldMs = elapsedMs,
                            isAnalogStick = true,
                            deflection = rightStickDeflection,
                            keyboardActive = keyboardActive
                        )
                        delay(nextDelay)
                        elapsedMs += nextDelay
                    }
                }
            }
        }
    }

    private fun handleTriggerAxis(
        l2Value: Float,
        r2Value: Float,
        source: InputSource,
        scope: CoroutineScope
    ) {
        if (l2Value > 0.22f || r2Value > 0.22f) {
            pulseControllerActivity()
        }
        if (!l2Latched && l2Value >= AXIS_ACTIVATE_THRESHOLD) {
            l2Latched = true
            if (emitHardware(ControllerCommand.TRIGGER_L2, source, isRepeat = false) && !keyboardActive) {
                l2AxisRepeatJob?.cancel()
                l2AxisRepeatJob = startCommandHoldLoop(
                    scope = scope,
                    command = ControllerCommand.TRIGGER_L2,
                    source = source,
                    isTrigger = true,
                    isActive = { l2Latched }
                )
            }
        } else if (l2Latched && l2Value <= AXIS_RELEASE_THRESHOLD) {
            l2Latched = false
            l2AxisRepeatJob?.cancel()
            l2AxisRepeatJob = null
        }

        if (!r2Latched && r2Value >= AXIS_ACTIVATE_THRESHOLD) {
            r2Latched = true
            if (emitHardware(ControllerCommand.TRIGGER_R2, source, isRepeat = false) && !keyboardActive) {
                r2AxisRepeatJob?.cancel()
                r2AxisRepeatJob = startCommandHoldLoop(
                    scope = scope,
                    command = ControllerCommand.TRIGGER_R2,
                    source = source,
                    isTrigger = true,
                    isActive = { r2Latched }
                )
            }
        } else if (r2Latched && r2Value <= AXIS_RELEASE_THRESHOLD) {
            r2Latched = false
            r2AxisRepeatJob?.cancel()
            r2AxisRepeatJob = null
        }
    }

    private fun startCommandHoldLoop(
        scope: CoroutineScope,
        command: ControllerCommand,
        source: InputSource,
        isTrigger: Boolean,
        isActive: () -> Boolean
    ): Job = scope.launch {
        val initialDelay = if (isTrigger) {
            NavigationAccelerationCurve.TRIGGER_INITIAL_DELAY_MS
        } else {
            NavigationAccelerationCurve.computeDirectionalInitialDelayMs(
                isAnalogStick = false,
                deflection = 1f,
                keyboardActive = keyboardActive
            )
        }
        delay(initialDelay)
        var elapsedMs = initialDelay
        while (isActive()) {
            if (source == InputSource.HARDWARE_KEY || source == InputSource.HARDWARE_AXIS) {
                lastHardwareEmission[command] = LastEmission(source = source, timestampMs = clockMs())
            }
            emit(command, source, isRepeat = true)
            val nextDelay = if (isTrigger) {
                NavigationAccelerationCurve.computeTriggerRepeatDelayMs(elapsedMs)
            } else {
                NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
                    elapsedHoldMs = elapsedMs,
                    isAnalogStick = false,
                    deflection = 1f,
                    keyboardActive = keyboardActive
                )
            }
            delay(nextDelay)
            elapsedMs += nextDelay
        }
    }

    /**
     * Suppresses cross-source duplicate emissions when Android sends BOTH a KeyEvent and
     * a MotionEvent for the same physical trigger (L2/R2) or stick/D-pad direction.
     * Same-source rapid taps and intentional hold-repeats are never suppressed.
     */
    internal fun emitHardware(
        command: ControllerCommand,
        source: InputSource,
        isRepeat: Boolean = false
    ): Boolean {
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
        emit(command, source, isRepeat = isRepeat)
        return true
    }

    private fun emit(
        command: ControllerCommand,
        source: InputSource,
        isRepeat: Boolean = false
    ) {
        val trace = onInputTrace
        val t0 = if (trace != null && source != InputSource.HARDWARE_KEY) System.nanoTime() else 0L
        pulseControllerActivity()
        _events.tryEmit(
            RoutedInputEvent(
                command = command,
                source = source,
                timestampMs = clockMs(),
                isRepeat = isRepeat
            )
        )
        if (trace != null && source != InputSource.HARDWARE_KEY) {
            val latencyMs = (System.nanoTime() - t0) / 1_000_000f
            val actionTag = if (isRepeat) "${source.name}_REPEAT" else source.name
            trace(command.name, actionTag, latencyMs)
        }
    }

    private fun ControllerCommand.isPrimaryDirectional(): Boolean =
        this == ControllerCommand.MOVE_UP ||
            this == ControllerCommand.MOVE_DOWN ||
            this == ControllerCommand.MOVE_LEFT ||
            this == ControllerCommand.MOVE_RIGHT

    private fun ControllerCommand.isDirectional(): Boolean =
        isPrimaryDirectional() ||
            this == ControllerCommand.RIGHT_STICK_UP ||
            this == ControllerCommand.RIGHT_STICK_DOWN ||
            this == ControllerCommand.RIGHT_STICK_LEFT ||
            this == ControllerCommand.RIGHT_STICK_RIGHT

    private fun ControllerCommand.oppositeDirection(): ControllerCommand? = when (this) {
        ControllerCommand.MOVE_UP -> ControllerCommand.MOVE_DOWN
        ControllerCommand.MOVE_DOWN -> ControllerCommand.MOVE_UP
        ControllerCommand.MOVE_LEFT -> ControllerCommand.MOVE_RIGHT
        ControllerCommand.MOVE_RIGHT -> ControllerCommand.MOVE_LEFT
        ControllerCommand.RIGHT_STICK_UP -> ControllerCommand.RIGHT_STICK_DOWN
        ControllerCommand.RIGHT_STICK_DOWN -> ControllerCommand.RIGHT_STICK_UP
        ControllerCommand.RIGHT_STICK_LEFT -> ControllerCommand.RIGHT_STICK_RIGHT
        ControllerCommand.RIGHT_STICK_RIGHT -> ControllerCommand.RIGHT_STICK_LEFT
        else -> null
    }

    private fun ControllerCommand.isRepeatableOnHold(): Boolean =
        isDirectional() ||
            (!keyboardActive && (
                this == ControllerCommand.TRIGGER_L2 ||
                    this == ControllerCommand.TRIGGER_R2
                )) ||
            (keyboardActive && (
                this == ControllerCommand.ACTION_X ||
                    this == ControllerCommand.PREV_HUB ||
                    this == ControllerCommand.NEXT_HUB
                ))

    companion object {
        const val AXIS_ACTIVATE_THRESHOLD = 0.55f
        const val AXIS_RELEASE_THRESHOLD = 0.30f
        const val AXIS_FLAT_FLOOR = 0.08f
        const val SNAPBACK_PEAK_THRESHOLD = 0.72f
        const val ANALOG_SNAPBACK_GUARD_MS = 110L
        const val TRIGGER_DEDUP_WINDOW_MS = 280L
        const val DIRECTION_DEDUP_WINDOW_MS = 180L
        const val DEBUG_CHORD_WINDOW_MS = 120L

        fun mapKeyCodeToCommand(
            keyCode: Int,
            swapFaceButtons: Boolean = false
        ): ControllerCommand? = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> ControllerCommand.MOVE_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> ControllerCommand.MOVE_DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> ControllerCommand.MOVE_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> ControllerCommand.MOVE_RIGHT
            KeyEvent.KEYCODE_BUTTON_A -> if (swapFaceButtons) ControllerCommand.BACK else ControllerCommand.CONFIRM
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER -> ControllerCommand.CONFIRM
            KeyEvent.KEYCODE_BUTTON_B -> if (swapFaceButtons) ControllerCommand.CONFIRM else ControllerCommand.BACK
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_ESCAPE -> ControllerCommand.BACK
            KeyEvent.KEYCODE_BUTTON_X -> if (swapFaceButtons) ControllerCommand.ACTION_Y else ControllerCommand.ACTION_X
            KeyEvent.KEYCODE_BUTTON_Y -> if (swapFaceButtons) ControllerCommand.ACTION_X else ControllerCommand.ACTION_Y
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
