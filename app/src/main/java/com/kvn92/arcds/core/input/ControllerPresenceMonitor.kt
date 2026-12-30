package com.kvn92.arcds.core.input

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * User-configurable input mode preference persisted in DataStore.
 */
enum class InputModePreference(val label: String, val subtitle: String) {
    AUTO(
        label = "Auto Detect",
        subtitle = "Switches between Touch-Only and Controller/Touch Hybrid automatically"
    ),
    HYBRID(
        label = "Controller + Touch Hybrid",
        subtitle = "Always hide touch-only chrome and keep console controls active"
    ),
    TOUCH_ONLY(
        label = "Touch-Only",
        subtitle = "Always show single-screen touch controls even if a gamepad is reported"
    );

    companion object {
        fun fromStored(raw: String?): InputModePreference =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

/**
 * Active runtime input mode for Single Screen surfaces.
 */
enum class EffectiveInputMode {
    HYBRID,
    TOUCH_ONLY
}

/**
 * Snapshot of connected physical gamepad hardware and resolved input mode.
 */
data class ControllerPresenceSnapshot(
    val hasPhysicalController: Boolean = false,
    val connectedControllerName: String? = null,
    val preference: InputModePreference = InputModePreference.AUTO,
    val isSingleScreenMode: Boolean = true,
    val effectiveMode: EffectiveInputMode = ControllerPresenceResolver.resolveEffectiveMode(
        preference = preference,
        isSingleScreenMode = isSingleScreenMode,
        hasPhysicalController = hasPhysicalController
    )
) {
    val isTouchOnlyMode: Boolean
        get() = isSingleScreenMode && effectiveMode == EffectiveInputMode.TOUCH_ONLY

    val isHybridMode: Boolean
        get() = !isTouchOnlyMode

    fun settingsStatusSummary(): String = when (preference) {
        InputModePreference.AUTO -> when {
            !isSingleScreenMode -> "Dual Screen Hybrid"
            hasPhysicalController -> {
                val name = connectedControllerName?.takeIf { it.isNotBlank() }
                if (name != null) "Connected: $name (Hybrid)" else "Controller Connected (Hybrid)"
            }
            else -> "No controller detected (Touch-Only)"
        }
        InputModePreference.HYBRID -> "Forced Controller + Touch Hybrid"
        InputModePreference.TOUCH_ONLY -> if (isSingleScreenMode) {
            "Forced Touch-Only Mode"
        } else {
            "Touch-Only applies in Single Screen mode"
        }
    }
}

/**
 * Pure-Kotlin physical gamepad classification and input mode resolution for direct JVM testing.
 */
object ControllerPresenceResolver {
    const val DISCONNECT_DEBOUNCE_MS: Long = 1_500L

    private const val SOURCE_GAMEPAD_MASK = 0x00000401
    private const val SOURCE_JOYSTICK_MASK = 0x01000010

    private val IGNORED_VIRTUAL_NAME_KEYWORDS = listOf(
        "fingerprint",
        "uinput-fpc",
        "uinput-goodix",
        "gpio-keys",
        "headset",
        "earphone",
        "avr",
        "hdmi",
        "cec",
        "virtual",
        "touchscreen"
    )

    fun isPhysicalGamepadDevice(
        sources: Int,
        isVirtual: Boolean,
        name: String?,
        hasGamepadKeysOrAxes: Boolean
    ): Boolean {
        if (isVirtual) return false
        val isGamepad = (sources and SOURCE_GAMEPAD_MASK) == SOURCE_GAMEPAD_MASK
        val isJoystick = (sources and SOURCE_JOYSTICK_MASK) == SOURCE_JOYSTICK_MASK
        if (!isGamepad && !isJoystick) return false
        val normalized = name?.trim()?.lowercase().orEmpty()
        if (normalized.isNotEmpty() && IGNORED_VIRTUAL_NAME_KEYWORDS.any { normalized.contains(it) }) {
            return false
        }
        return hasGamepadKeysOrAxes
    }

    fun resolveEffectiveMode(
        preference: InputModePreference,
        isSingleScreenMode: Boolean,
        hasPhysicalController: Boolean
    ): EffectiveInputMode {
        // Touch-Only chrome applies strictly in Single Screen mode.
        if (!isSingleScreenMode) return EffectiveInputMode.HYBRID
        return when (preference) {
            InputModePreference.AUTO ->
                if (hasPhysicalController) EffectiveInputMode.HYBRID else EffectiveInputMode.TOUCH_ONLY
            InputModePreference.HYBRID -> EffectiveInputMode.HYBRID
            InputModePreference.TOUCH_ONLY -> EffectiveInputMode.TOUCH_ONLY
        }
    }
}

/**
 * Listens to Android's InputManager for physical gamepads and joysticks, booting dedicated
 * handhelds straight into Controller/Touch Hybrid Mode and debouncing disconnects by 1.5s.
 */
class ControllerPresenceMonitor(
    context: Context,
    private val scope: CoroutineScope,
    private val onControllerHotPlugToast: (String) -> Unit = {}
) {
    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var listenerRegistered = false
    private var disconnectDebounceJob: Job? = null

    private var currentPreference: InputModePreference = InputModePreference.AUTO
    private var currentIsSingleScreen: Boolean = true
    private var currentHasPhysicalController: Boolean = false
    private var currentControllerName: String? = null

    private val _state: MutableStateFlow<ControllerPresenceSnapshot>
    val state: StateFlow<ControllerPresenceSnapshot>

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedControllers(isHotPlugEvent = true)
        override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedControllers(isHotPlugEvent = true)
        override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedControllers(isHotPlugEvent = true)
    }

    init {
        val initialController = scanFirstPhysicalGamepad()
        currentHasPhysicalController = initialController != null
        currentControllerName = initialController
        _state = MutableStateFlow(buildSnapshot())
        state = _state.asStateFlow()
        startListening(refreshImmediately = false)
    }

    fun startListening(refreshImmediately: Boolean = true) {
        if (listenerRegistered) return
        val im = inputManager ?: return
        runCatching {
            im.registerInputDeviceListener(deviceListener, mainHandler)
            listenerRegistered = true
        }
        if (refreshImmediately) {
            refreshConnectedControllers(isHotPlugEvent = false)
        }
    }

    fun stopListening() {
        disconnectDebounceJob?.cancel()
        disconnectDebounceJob = null
        if (listenerRegistered) {
            runCatching { inputManager?.unregisterInputDeviceListener(deviceListener) }
            listenerRegistered = false
        }
    }

    fun updatePreference(preference: InputModePreference) {
        if (currentPreference == preference) return
        currentPreference = preference
        publishSnapshot()
    }

    fun updateSingleScreenMode(isSingleScreen: Boolean) {
        if (currentIsSingleScreen == isSingleScreen) return
        currentIsSingleScreen = isSingleScreen
        publishSnapshot()
    }

    fun refreshNow() {
        refreshConnectedControllers(isHotPlugEvent = false)
    }

    private fun refreshConnectedControllers(isHotPlugEvent: Boolean) {
        val detectedName = scanFirstPhysicalGamepad()
        if (detectedName != null) {
            disconnectDebounceJob?.cancel()
            disconnectDebounceJob = null
            val wasConnected = currentHasPhysicalController
            currentHasPhysicalController = true
            currentControllerName = detectedName
            publishSnapshot()
            if (isHotPlugEvent && !wasConnected && currentIsSingleScreen && currentPreference == InputModePreference.AUTO) {
                val friendly = detectedName.takeIf { it.isNotBlank() }?.take(28) ?: "Controller"
                onControllerHotPlugToast("$friendly connected • Hybrid Mode")
            }
        } else {
            if (!currentHasPhysicalController) {
                currentControllerName = null
                publishSnapshot()
                return
            }
            if (!isHotPlugEvent) {
                disconnectDebounceJob?.cancel()
                disconnectDebounceJob = null
                currentHasPhysicalController = false
                currentControllerName = null
                publishSnapshot()
                return
            }
            if (disconnectDebounceJob?.isActive == true) return
            disconnectDebounceJob = scope.launch {
                delay(ControllerPresenceResolver.DISCONNECT_DEBOUNCE_MS)
                val rechecked = scanFirstPhysicalGamepad()
                if (rechecked != null) {
                    currentHasPhysicalController = true
                    currentControllerName = rechecked
                } else {
                    currentHasPhysicalController = false
                    currentControllerName = null
                }
                publishSnapshot()
            }
        }
    }

    private fun scanFirstPhysicalGamepad(): String? {
        val im = inputManager ?: return null
        val deviceIds = runCatching { im.inputDeviceIds }.getOrNull() ?: return null
        for (id in deviceIds) {
            val device = runCatching { im.getInputDevice(id) }.getOrNull() ?: continue
            val hasGamepadInputs = hasRealGamepadKeysOrAxes(device)
            if (ControllerPresenceResolver.isPhysicalGamepadDevice(
                    sources = device.sources,
                    isVirtual = device.isVirtual,
                    name = device.name,
                    hasGamepadKeysOrAxes = hasGamepadInputs
                )
            ) {
                return device.name?.trim()?.takeIf { it.isNotEmpty() } ?: "Gamepad"
            }
        }
        return null
    }

    private fun hasRealGamepadKeysOrAxes(device: InputDevice): Boolean {
        val hasKeys = runCatching {
            device.hasKeys(
                KeyEvent.KEYCODE_BUTTON_A,
                KeyEvent.KEYCODE_BUTTON_B,
                KeyEvent.KEYCODE_BUTTON_X,
                KeyEvent.KEYCODE_BUTTON_Y,
                KeyEvent.KEYCODE_BUTTON_START,
                KeyEvent.KEYCODE_BUTTON_L1,
                KeyEvent.KEYCODE_BUTTON_R1
            ).any { it }
        }.getOrDefault(false)
        if (hasKeys) return true
        return runCatching {
            device.motionRanges.any { range ->
                (range.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            }
        }.getOrDefault(false)
    }

    private fun buildSnapshot(): ControllerPresenceSnapshot = ControllerPresenceSnapshot(
        hasPhysicalController = currentHasPhysicalController,
        connectedControllerName = currentControllerName,
        preference = currentPreference,
        isSingleScreenMode = currentIsSingleScreen,
        effectiveMode = ControllerPresenceResolver.resolveEffectiveMode(
            preference = currentPreference,
            isSingleScreenMode = currentIsSingleScreen,
            hasPhysicalController = currentHasPhysicalController
        )
    )

    private fun publishSnapshot() {
        _state.update { buildSnapshot() }
    }
}
