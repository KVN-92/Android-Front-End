package com.kvn92.arcds.core.display

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import com.kvn92.arcds.CompanionActivity
import com.kvn92.arcds.core.system.DeveloperTelemetryHub
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.AppLaunchScreen
import com.kvn92.arcds.data.model.ScreenModePreference
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure-Kotlin policy preventing Dual-Screen -> Single-Screen flashes during sleep/wake
 * transitions while Display 1 briefly enters STATE_OFF/DOZE or re-enumerates.
 */
object DualScreenWakeHoldPolicy {
    const val WAKE_GRACE_HOLD_MS: Long = 1_800L

    fun isAttachedSecondaryDisplay(
        displayId: Int,
        defaultDisplayId: Int,
        isValid: Boolean,
        isPrivate: Boolean
    ): Boolean = displayId != defaultDisplayId && isValid && !isPrivate

    fun isDisplayPoweredOn(displayState: Int): Boolean =
        displayState == Display.STATE_ON || displayState == Display.STATE_UNKNOWN

    fun isDisplaySleeping(displayState: Int): Boolean =
        displayState == Display.STATE_OFF ||
            displayState == Display.STATE_DOZE ||
            displayState == Display.STATE_DOZE_SUSPEND

    fun shouldHoldDualScreenDuringWake(
        previouslyHadRealDualScreen: Boolean,
        secondaryDisplayStillAttached: Boolean,
        elapsedSinceSleepOrWakeMs: Long,
        graceWindowMs: Long = WAKE_GRACE_HOLD_MS
    ): Boolean {
        if (!previouslyHadRealDualScreen) return false
        if (secondaryDisplayStillAttached) return true
        return elapsedSinceSleepOrWakeMs in 0L..graceWindowMs
    }
}

/**
 * Core dual-screen engine listening to DisplayManager, resolving ActiveScreenMode,
 * and launching/restoring CompanionActivity (with CompanionPresentation fallback)
 * onto the secondary display whenever the launcher starts, resumes, or handles Home.
 */
class DualScreenEngine(
    private val context: Context,
    private val telemetryHub: DeveloperTelemetryHub? = null
) {
    private val displayManager =
        context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentPreference: ScreenModePreference = ScreenModePreference.AUTO
    private var overlayPromptDismissed: Boolean = false
    private var currentIsPortrait: Boolean =
        context.resources?.configuration?.orientation == Configuration.ORIENTATION_PORTRAIT

    private var activePresentation: CompanionPresentation? = null
    private var presentationDisplayId: Int? = null
    private var immersiveModeEnabled: Boolean = true
    private var companionActivityDisplayId: Int? = null
    @Volatile
    private var companionWindowFocused: Boolean = false
    @Volatile
    private var lastSleepOrWakeTransitionMs: Long = Long.MIN_VALUE / 4
    private var hadRealDualScreenBeforeSleep: Boolean = false
    private var lastSecondaryDisplayStates: MutableMap<Int, Int> = mutableMapOf()
    private val wakeGraceRecheckRunnable = Runnable { refreshDisplayState() }

    fun setImmersiveModeEnabled(enabled: Boolean) {
        if (immersiveModeEnabled == enabled) return
        immersiveModeEnabled = enabled
        activePresentation?.updateImmersiveMode(enabled)
    }

    fun isCompanionWindowFocused(): Boolean = companionWindowFocused

    fun isWithinRecentWakeWindow(windowMs: Long = 5_000L): Boolean =
        (android.os.SystemClock.elapsedRealtime() - lastSleepOrWakeTransitionMs) in 0L..windowMs

    fun onCompanionWindowFocusChanged(hasFocus: Boolean) {
        companionWindowFocused = hasFocus
    }

    fun notifySleepOrWakeTransition() {
        if (_state.value.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY && _state.value.hasSecondaryDisplay) {
            hadRealDualScreenBeforeSleep = true
        }
        lastSleepOrWakeTransitionMs = android.os.SystemClock.elapsedRealtime()
        mainHandler.removeCallbacks(wakeGraceRecheckRunnable)
        mainHandler.postDelayed(wakeGraceRecheckRunnable, DualScreenWakeHoldPolicy.WAKE_GRACE_HOLD_MS + 120L)
    }

    @Volatile
    private var companionActivityResumedDisplayId: Int? = null
    private var externalAppOnSecondaryPackage: String? = null
    private var listenerRegistered: Boolean = false

    private val _state = MutableStateFlow(DisplayEnvironmentState())
    val state: StateFlow<DisplayEnvironmentState> = _state.asStateFlow()

    private val _companionStoppedEvents = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val companionStoppedEvents: SharedFlow<Int> = _companionStoppedEvents.asSharedFlow()

    private val _companionReclaimRequests = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val companionReclaimRequests: SharedFlow<String> = _companionReclaimRequests.asSharedFlow()

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshDisplayState()
        override fun onDisplayRemoved(displayId: Int) {
            lastSecondaryDisplayStates.remove(displayId)
            if (presentationDisplayId == displayId) {
                dismissPresentation()
            }
            if (companionActivityDisplayId == displayId) {
                companionActivityDisplayId = null
            }
            if (_state.value.secondaryDisplayId == displayId) {
                externalAppOnSecondaryPackage = null
            }
            refreshDisplayState()
        }

        override fun onDisplayChanged(displayId: Int) {
            val prevState = lastSecondaryDisplayStates[displayId]
            val currentDisplay = runCatching { displayManager?.getDisplay(displayId) }.getOrNull()
            val newState = currentDisplay?.state
            if (displayId != Display.DEFAULT_DISPLAY && newState != null) {
                lastSecondaryDisplayStates[displayId] = newState
                if (prevState != null &&
                    DualScreenWakeHoldPolicy.isDisplaySleeping(prevState) &&
                    DualScreenWakeHoldPolicy.isDisplayPoweredOn(newState)
                ) {
                    notifySleepOrWakeTransition()
                    refreshDisplayState()
                    if (_state.value.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY &&
                        externalAppOnSecondaryPackage == null
                    ) {
                        _companionReclaimRequests.tryEmit("Secondary Display Wake")
                    }
                    return
                }
            }
            refreshDisplayState()
        }
    }

    fun startListening() {
        if (listenerRegistered) return
        val dm = displayManager ?: return
        runCatching {
            dm.registerDisplayListener(displayListener, mainHandler)
            listenerRegistered = true
        }
        refreshDisplayState()
    }

    fun stopListening() {
        mainHandler.removeCallbacks(wakeGraceRecheckRunnable)
        if (listenerRegistered) {
            runCatching { displayManager?.unregisterDisplayListener(displayListener) }
            listenerRegistered = false
        }
        dismissPresentation()
    }

    fun updatePreferences(preferences: LauncherPreferences) {
        val changed = currentPreference != preferences.screenModePreference ||
            overlayPromptDismissed != preferences.overlayPromptDismissed
        currentPreference = preferences.screenModePreference
        overlayPromptDismissed = preferences.overlayPromptDismissed
        if (changed) {
            refreshDisplayState()
        }
        if (_state.value.activeMode != ActiveScreenMode.REAL_DUAL_DISPLAY) {
            dismissPresentation()
        }
    }

    fun updateConfiguration(configuration: Configuration) {
        currentIsPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        refreshDisplayState()
    }

    fun refreshOverlayPermission() {
        refreshDisplayState()
    }

    fun markExternalAppOnSecondaryDisplay(packageName: String?) {
        externalAppOnSecondaryPackage = packageName
        _state.update { it.copy(externalAppOnSecondaryPackage = packageName) }
    }

    fun resolveAppLaunchDisplayId(targetScreen: AppLaunchScreen): Int? {
        val current = _state.value
        return resolveTargetDisplayId(
            targetScreen = targetScreen,
            activeMode = current.activeMode,
            primaryDisplayId = current.primaryDisplayId,
            secondaryDisplayId = current.secondaryDisplayId
        )
    }

    fun resolvePrimaryTopDisplayId(): Int? {
        val current = _state.value
        if (!current.hasSecondaryDisplay) return null
        return resolveTargetDisplayId(
            targetScreen = AppLaunchScreen.TOP_PRIMARY,
            activeMode = current.activeMode,
            primaryDisplayId = current.primaryDisplayId,
            secondaryDisplayId = current.secondaryDisplayId
        ) ?: current.primaryDisplayId
    }

    fun onCompanionActivityStarted(displayId: Int) {
        companionActivityDisplayId = displayId
        dismissPresentation()
        _state.update {
            it.copy(
                companionActivityActive = true,
                presentationFallbackActive = false,
                needsOverlayPermissionPrompt = false,
                readinessMessage = null
            )
        }
        telemetryHub?.updateDualScreenDebugState(
            event = "COMPANION_STARTED",
            companionDisplayId = displayId,
            activeModeName = _state.value.activeMode.name
        )
    }

    fun onCompanionActivityResumed(displayId: Int) {
        companionActivityDisplayId = displayId
        companionActivityResumedDisplayId = displayId
        dismissPresentation()
        _state.update {
            it.copy(
                companionActivityActive = true,
                presentationFallbackActive = false,
                needsOverlayPermissionPrompt = false,
                readinessMessage = null
            )
        }
        telemetryHub?.updateDualScreenDebugState(
            event = "COMPANION_RESUMED",
            companionDisplayId = displayId,
            activeModeName = _state.value.activeMode.name
        )
    }

    fun onCompanionActivityPaused(displayId: Int) {
        if (companionActivityResumedDisplayId == displayId) {
            companionActivityResumedDisplayId = null
        }
        telemetryHub?.updateDualScreenDebugState(
            event = "COMPANION_PAUSED",
            companionDisplayId = displayId,
            companionHasFocus = false
        )
    }

    fun onCompanionActivityStopped(displayId: Int? = null) {
        if (displayId == null || companionActivityResumedDisplayId == displayId) {
            companionActivityResumedDisplayId = null
        }
        if (displayId == null || companionActivityDisplayId == displayId) {
            companionActivityDisplayId = null
        }
        _state.update { it.copy(companionActivityActive = companionActivityDisplayId != null) }
        _companionStoppedEvents.tryEmit(displayId ?: -1)
        telemetryHub?.updateDualScreenDebugState(
            event = "COMPANION_STOPPED",
            companionHasFocus = false,
            detail = "stoppedDisplayId=${displayId ?: -1}"
        )
    }

    /**
     * Called when CompanionActivity receives onUserLeaveHint (e.g., user tapped Screen 2
     * then pressed Home, causing Android to route Home to Display 1 and surface stock Home).
     */
    fun notifyCompanionHomeLeft(displayId: Int) {
        if (companionActivityResumedDisplayId == displayId) {
            companionActivityResumedDisplayId = null
        }
        if (_state.value.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY &&
            externalAppOnSecondaryPackage == null
        ) {
            telemetryHub?.updateDualScreenDebugState(
                event = "COMPANION_HOME_RECLAIM_REQ",
                companionDisplayId = displayId,
                detail = "userLeaveHint_on_secondary"
            )
            _companionReclaimRequests.tryEmit("Secondary Display Home Reclaim")
        }
    }

    fun isCompanionResumedOn(displayId: Int?): Boolean =
        displayId != null && companionActivityResumedDisplayId == displayId

    fun activeDisplayCount(): Int {
        val current = _state.value
        val dualRendering = current.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY &&
            (current.companionActivityActive || current.presentationFallbackActive || companionActivityResumedDisplayId != null)
        return if (dualRendering) 2 else 1
    }

    fun resolveOrientationPolicy(): LauncherOrientationPolicy =
        ScreenModeResolver.resolveOrientationPolicy(
            preference = currentPreference,
            hasSecondaryDisplay = _state.value.hasSecondaryDisplay
        )

    fun refreshDisplayState() {
        val displays = runCatching { displayManager?.displays.orEmpty() }.getOrDefault(emptyArray())
        val attachedSecondary = displays.firstOrNull { display ->
            DualScreenWakeHoldPolicy.isAttachedSecondaryDisplay(
                displayId = display.displayId,
                defaultDisplayId = Display.DEFAULT_DISPLAY,
                isValid = display.isValid,
                isPrivate = (display.flags and Display.FLAG_PRIVATE) != 0
            )
        }
        if (attachedSecondary != null) {
            lastSecondaryDisplayStates[attachedSecondary.displayId] = attachedSecondary.state
        }
        val previousState = _state.value
        val prevMode = previousState.activeMode
        val prevSecId = previousState.secondaryDisplayId
        val elapsedSinceTransition = android.os.SystemClock.elapsedRealtime() - lastSleepOrWakeTransitionMs
        val holdDuringWake = DualScreenWakeHoldPolicy.shouldHoldDualScreenDuringWake(
            previouslyHadRealDualScreen = hadRealDualScreenBeforeSleep || prevMode == ActiveScreenMode.REAL_DUAL_DISPLAY,
            secondaryDisplayStillAttached = attachedSecondary != null,
            elapsedSinceSleepOrWakeMs = elapsedSinceTransition
        )
        val effectiveSecondaryId = attachedSecondary?.displayId ?: if (holdDuringWake) prevSecId else null
        val effectiveSecondaryName = attachedSecondary?.name ?: if (holdDuringWake) previousState.secondaryDisplayName else null
        val canDrawOverlays = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        val hasSecondary = effectiveSecondaryId != null
        if (!hasSecondary) {
            externalAppOnSecondaryPackage = null
            hadRealDualScreenBeforeSleep = false
        }
        val activeMode = if (holdDuringWake && attachedSecondary == null && effectiveSecondaryId != null) {
            ActiveScreenMode.REAL_DUAL_DISPLAY
        } else {
            ScreenModeResolver.resolveActiveMode(
                preference = currentPreference,
                hasSecondaryDisplay = hasSecondary,
                isPortrait = currentIsPortrait
            )
        }
        if (activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY && attachedSecondary != null) {
            hadRealDualScreenBeforeSleep = true
        }

        val readinessMessage = when {
            currentPreference == ScreenModePreference.REAL_DUAL_DISPLAY && !hasSecondary ->
                "No secondary display is detected right now. Using single/simulated view until a second screen connects."
            hasSecondary && !canDrawOverlays && !overlayPromptDismissed && previousState.needsOverlayPermissionPrompt ->
                "Allow Draw Over Other Apps if your device blocks launching the Companion window on the second screen."
            else -> null
        }

        _state.update { previous ->
            previous.copy(
                preference = currentPreference,
                activeMode = activeMode,
                displayCount = displays.size.coerceAtLeast(1),
                primaryDisplayId = Display.DEFAULT_DISPLAY,
                secondaryDisplayId = effectiveSecondaryId,
                secondaryDisplayName = effectiveSecondaryName,
                isPortrait = currentIsPortrait,
                swapDisplays = false,
                companionActivityActive = companionActivityDisplayId != null &&
                    companionActivityDisplayId == effectiveSecondaryId,
                presentationFallbackActive = activePresentation?.isShowing == true &&
                    presentationDisplayId == effectiveSecondaryId,
                canDrawOverlays = canDrawOverlays,
                readinessMessage = readinessMessage,
                needsOverlayPermissionPrompt = previous.needsOverlayPermissionPrompt &&
                    hasSecondary && !canDrawOverlays && !overlayPromptDismissed,
                externalAppOnSecondaryPackage = if (hasSecondary) externalAppOnSecondaryPackage else null
            )
        }
        if (prevMode != activeMode || prevSecId != effectiveSecondaryId) {
            telemetryHub?.updateDualScreenDebugState(
                event = "DISPLAY_TOPOLOGY_CHANGE",
                primaryDisplayId = Display.DEFAULT_DISPLAY,
                companionDisplayId = effectiveSecondaryId,
                clearCompanionDisplay = effectiveSecondaryId == null,
                activeModeName = activeMode.name,
                detail = "displays=${displays.size} secName=${effectiveSecondaryName ?: "none"} portrait=$currentIsPortrait hold=$holdDuringWake"
            )
        }
    }

    /**
     * Ensures the Companion screen is visible on the secondary display.
     * Attempts dedicated CompanionActivity launch first so Screen 2 stays alive
     * when games open on Screen 1, then falls back to CompanionPresentation.
     */
    fun ensureCompanionOnSecondaryDisplay(
        hostActivity: ComponentActivity,
        reason: String,
        forceRestore: Boolean = false,
        fallbackContent: @Composable () -> Unit
    ) {
        if (forceRestore) {
            externalAppOnSecondaryPackage = null
        }
        refreshDisplayState()
        val current = _state.value
        val secondaryDisplayId = current.secondaryDisplayId

        if (current.activeMode != ActiveScreenMode.REAL_DUAL_DISPLAY || secondaryDisplayId == null) {
            dismissPresentation()
            return
        }

        if (!forceRestore && externalAppOnSecondaryPackage != null) {
            return
        }

        val secondaryDisplay = runCatching { displayManager?.getDisplay(secondaryDisplayId) }.getOrNull()
        if (secondaryDisplay == null || !DualScreenWakeHoldPolicy.isDisplayPoweredOn(secondaryDisplay.state)) {
            return
        }

        _state.update { it.copy(lastRestoreReason = reason) }

        // Avoid redundant relaunch when CompanionActivity is already resumed on the target screen.
        if (isCompanionResumedOn(secondaryDisplayId)) {
            return
        }

        val launchedActivity = tryLaunchCompanionActivity(hostActivity, secondaryDisplay)
        if (launchedActivity) {
            dismissPresentation()
            _state.update {
                it.copy(
                    needsOverlayPermissionPrompt = false,
                    readinessMessage = null
                )
            }
            return
        }

        // Fall back to Android Presentation when OEM restricts secondary Activity launches.
        showPresentationFallback(hostActivity, secondaryDisplay, fallbackContent)
    }

    private fun tryLaunchCompanionActivity(
        hostActivity: ComponentActivity,
        secondaryDisplay: Display
    ): Boolean {
        val intent = Intent(hostActivity, CompanionActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
        }

        return runCatching {
            val options = ActivityOptions.makeBasic()
            options.setLaunchDisplayId(secondaryDisplay.displayId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                options.setLaunchBounds(null)
            }
            hostActivity.startActivity(intent, options.toBundle())
            true
        }.getOrElse {
            false
        }
    }

    private fun showPresentationFallback(
        hostActivity: ComponentActivity,
        secondaryDisplay: Display,
        fallbackContent: @Composable () -> Unit
    ) {
        if (activePresentation?.isShowing == true && presentationDisplayId == secondaryDisplay.displayId) {
            return
        }
        dismissPresentation()

        val canDrawOverlays = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        val shown = runCatching {
            val presentation = CompanionPresentation(
                hostActivity = hostActivity,
                display = secondaryDisplay,
                useOverlayWindowType = false,
                immersiveModeEnabled = immersiveModeEnabled,
                content = fallbackContent
            )
            presentation.show()
            activePresentation = presentation
            presentationDisplayId = secondaryDisplay.displayId
            true
        }.recoverCatching {
            if (!canDrawOverlays) throw it
            val overlayPresentation = CompanionPresentation(
                hostActivity = hostActivity,
                display = secondaryDisplay,
                useOverlayWindowType = true,
                immersiveModeEnabled = immersiveModeEnabled,
                content = fallbackContent
            )
            overlayPresentation.show()
            activePresentation = overlayPresentation
            presentationDisplayId = secondaryDisplay.displayId
            true
        }.getOrDefault(false)

        _state.update {
            it.copy(
                presentationFallbackActive = shown,
                canDrawOverlays = canDrawOverlays,
                needsOverlayPermissionPrompt = !shown && !canDrawOverlays && !overlayPromptDismissed,
                readinessMessage = when {
                    shown -> "Companion screen is running in fallback display mode."
                    !canDrawOverlays && !overlayPromptDismissed ->
                        "Your device blocked opening the second screen directly. Allow Draw Over Other Apps so the Companion screen can stay visible."
                    else ->
                        "Unable to open the second screen on this display. Check Android display settings."
                }
            )
        }
    }

    fun dismissPresentation() {
        runCatching { activePresentation?.dismiss() }
        activePresentation = null
        presentationDisplayId = null
        _state.update { it.copy(presentationFallbackActive = false) }
    }

    companion object {
        /**
         * Resolves target display ID for per-app / per-emulator launch routing.
         * Screen swapping is permanently removed: TOP_PRIMARY always maps to primaryDisplayId
         * and BOTTOM_SECONDARY always maps to secondaryDisplayId.
         */
        fun resolveTargetDisplayId(
            targetScreen: AppLaunchScreen,
            activeMode: ActiveScreenMode,
            primaryDisplayId: Int,
            secondaryDisplayId: Int?,
            @Suppress("UNUSED_PARAMETER") swapDisplays: Boolean = false
        ): Int? {
            if (activeMode != ActiveScreenMode.REAL_DUAL_DISPLAY || secondaryDisplayId == null) {
                return null
            }
            return when (targetScreen) {
                AppLaunchScreen.TOP_PRIMARY -> primaryDisplayId
                AppLaunchScreen.BOTTOM_SECONDARY -> secondaryDisplayId
            }
        }
    }
}
