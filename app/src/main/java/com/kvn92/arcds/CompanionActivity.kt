package com.kvn92.arcds

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.Choreographer
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.kvn92.arcds.core.display.DisplayRefreshRateController
import com.kvn92.arcds.core.display.ImmersiveModeController
import com.kvn92.arcds.core.system.DeviceOptimizationResolver
import com.kvn92.arcds.core.system.RefreshRateLockMode
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.ui.theme.ArcDsTheme
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin policy governing when Display 1 keeps FLAG_NOT_FOCUSABLE.
 * While the launcher is foreground (including when the console keyboard is open on Display 1),
 * keeping Display 1 focusable lets CompanionActivity forward gamepad events directly to the
 * launcher's input router and keyboard controller instead of stranding Android's top-focused
 * display with no focusable window. External emulator gameplay keeps FLAG_NOT_FOCUSABLE enabled.
 */
object CompanionFocusabilityPolicy {
    fun shouldSetNotFocusableFlag(
        isLauncherInForeground: Boolean,
        @Suppress("UNUSED_PARAMETER") isConsoleKeyboardOpen: Boolean = false
    ): Boolean = !isLauncherInForeground
}

/**
 * Dedicated secondary-display Companion Activity launched in its own taskAffinity
 * so Screen 2 stays visible even when a game or app opens on Screen 1.
 */
class CompanionActivity : ComponentActivity() {
    private val container get() = (application as ArcDsApp).container
    private var hasCommittedFirstFrame: Boolean = false
    @Volatile
    private var activeRefreshRateLockMode: RefreshRateLockMode = RefreshRateLockMode.AUTO_60_PLUS
    @Volatile
    private var immersiveModeEnabled: Boolean = true
    private var lastAppliedImmersiveMode: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        immersiveModeEnabled = true
        ImmersiveModeController.applyOnCreate(window, true)
        lastAppliedImmersiveMode = true

        val currentDisplayId = resolveCurrentDisplayId()
        if (currentDisplayId == Display.DEFAULT_DISPLAY) {
            finish()
            return
        }
        container.dualScreenEngine.onCompanionActivityStarted(currentDisplayId)

        lifecycleScope.launch {
            container.preferencesDataSource.preferencesFlow
                .map { it.immersiveModeEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    immersiveModeEnabled = enabled
                    if (lastAppliedImmersiveMode != enabled) {
                        lastAppliedImmersiveMode = enabled
                        ImmersiveModeController.apply(window, enabled)
                    }
                }
        }

        lifecycleScope.launch {
            container.preferencesDataSource.preferencesFlow
                .map { it.refreshRateLockMode }
                .distinctUntilChanged()
                .collect { mode ->
                    activeRefreshRateLockMode = mode
                    if (hasCommittedFirstFrame) {
                        applyPreferredRefreshRate(mode)
                    }
                }
        }

        lifecycleScope.launch {
            combine(
                container.companionViewModel.uiState,
                container.systemBridge.windowBrightnessOverride
            ) { companionState, override ->
                when {
                    companionState.countdownAlarmPulseActive ->
                        override ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    companionState.isCompanionSleeping -> 0.01f
                    else -> override ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }.distinctUntilChanged().collect { brightness ->
                val attrs = window.attributes
                if (attrs.screenBrightness != brightness) {
                    attrs.screenBrightness = brightness
                    window.attributes = attrs
                }
            }
        }

        // Dynamically toggle FLAG_NOT_FOCUSABLE so Display 1 can still forward gamepad events
        // when the launcher is active and the keyboard is closed, while staying non-focusable
        // during external games or touch-keyboard entry.
        lifecycleScope.launch {
            combine(
                container.sessionCoordinator.isLauncherInForeground,
                container.consoleKeyboardController.state
                    .map { it.isOpen }
                    .distinctUntilChanged()
            ) { isLauncherForeground, isKeyboardOpen ->
                CompanionFocusabilityPolicy.shouldSetNotFocusableFlag(
                    isLauncherInForeground = isLauncherForeground,
                    isConsoleKeyboardOpen = isKeyboardOpen
                )
            }.distinctUntilChanged().collect { setNotFocusable ->
                runCatching {
                    val currentlySet = (window.attributes.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0
                    if (setNotFocusable && !currentlySet) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                    } else if (!setNotFocusable && currentlySet) {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                    }
                }
            }
        }

        lifecycleScope.launch {
            container.dualScreenEngine.state.collect { state ->
                if (state.activeMode != ActiveScreenMode.REAL_DUAL_DISPLAY || !state.hasSecondaryDisplay) {
                    finish()
                }
            }
        }

        setContent {
            val themePrefsFlow = remember(container) {
                container.preferencesDataSource.preferencesFlow
                    .map { prefs ->
                        RootThemePreferences(
                            themePack = prefs.themePack,
                            swapFaceButtons = prefs.swapFaceButtons,
                            reduceMotion = prefs.reduceMotion,
                            buttonGlyphStyle = prefs.buttonGlyphStyle,
                            batterySaverMode = prefs.batterySaverMode,
                            performanceConfig = DeviceOptimizationResolver.resolveConfig(
                                caps = container.deviceCapabilities,
                                profileMode = prefs.optimizationProfileMode,
                                wallpaperMode = prefs.wallpaperPerformanceMode,
                                batterySaverMode = prefs.batterySaverMode
                            ),
                            directVideosOnlyLowRam = prefs.launchBoxScraperConfig.directVideosOnlyLowRam
                        )
                    }
                    .distinctUntilChanged()
            }
            val themePrefs by themePrefsFlow.collectAsStateWithLifecycle(initialValue = RootThemePreferences())
            androidx.compose.runtime.LaunchedEffect(themePrefs.themePack) {
                ImmersiveModeController.applySystemBarAppearance(
                    window = window,
                    lightBars = themePrefs.themePack == com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT
                )
            }
            ArcDsTheme(
                themePack = themePrefs.themePack,
                swapFaceButtons = themePrefs.swapFaceButtons,
                reduceMotion = themePrefs.reduceMotion,
                buttonGlyphStyle = themePrefs.buttonGlyphStyle,
                batterySaverMode = themePrefs.batterySaverMode,
                consoleLogoVariant = themePrefs.consoleLogoVariant,
                performanceConfig = themePrefs.performanceConfig,
                directVideosOnlyLowRam = themePrefs.directVideosOnlyLowRam
            ) {
                BackHandler(enabled = true) {
                    if (!container.isStressTestRunning) {
                        container.inputRouter.emitSystemBack()
                    }
                }

                BoundCompanionSurface(
                    container = container,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
        container.dualScreenEngine.onCompanionActivityResumed(resolveCurrentDisplayId())
        val isHome = intent.hasCategory(android.content.Intent.CATEGORY_SECONDARY_HOME) ||
            intent.hasCategory(android.content.Intent.CATEGORY_HOME)
        if (isHome) {
            container.sessionCoordinator.requestHomeRestore("Secondary Display Home Intent")
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // If user tapped Screen 2 then hit Home, Android routes Home to Display 1 and tries to
        // replace CompanionActivity with stock secondary Home. Immediately request reclaim.
        container.dualScreenEngine.notifyCompanionHomeLeft(resolveCurrentDisplayId())
    }

    override fun onStart() {
        super.onStart()
        container.dualScreenEngine.onCompanionActivityResumed(resolveCurrentDisplayId())
    }

    override fun onResume() {
        super.onResume()
        if (hasCommittedFirstFrame) {
            ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
            applyPreferredRefreshRate(activeRefreshRateLockMode)
            container.performanceTelemetryRecorder.attachCompanionWindow(window)
        } else {
            Choreographer.getInstance().postFrameCallback {
                window.decorView.post {
                    if (!isFinishing && !isDestroyed && !hasCommittedFirstFrame) {
                        hasCommittedFirstFrame = true
                        ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
                        applyPreferredRefreshRate(activeRefreshRateLockMode)
                        container.performanceTelemetryRecorder.attachCompanionWindow(window)
                    }
                }
            }
        }
        container.dualScreenEngine.onCompanionActivityResumed(resolveCurrentDisplayId())
        container.sessionCoordinator.recordUserActivity()
        container.appUpdater.setSecondaryActivityStarter { intent, options -> startActivity(intent, options) }
    }

    override fun onPause() {
        container.performanceTelemetryRecorder.detachCompanionWindow(window)
        container.appUpdater.setSecondaryActivityStarter(null)
        container.dualScreenEngine.onCompanionActivityPaused(resolveCurrentDisplayId())
        super.onPause()
    }

    override fun onStop() {
        container.dualScreenEngine.onCompanionActivityStopped(resolveCurrentDisplayId())
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        container.dualScreenEngine.onCompanionWindowFocusChanged(hasFocus)
        container.developerTelemetryHub.updateDualScreenDebugState(
            event = if (hasFocus) "COMPANION_FOCUS_GAINED" else "COMPANION_FOCUS_LOST",
            companionDisplayId = resolveCurrentDisplayId(),
            companionHasFocus = hasFocus,
            activeModeName = container.dualScreenEngine.state.value.activeMode.name
        )
        if (hasFocus && hasCommittedFirstFrame) {
            ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
            applyPreferredRefreshRate(activeRefreshRateLockMode)
        }
    }

    override fun onDestroy() {
        container.performanceTelemetryRecorder.detachCompanionWindow(window)
        container.dualScreenEngine.onCompanionWindowFocusChanged(false)
        container.developerTelemetryHub.watchForLeak(this, "CompanionActivity")
        container.dualScreenEngine.onCompanionActivityStopped(resolveCurrentDisplayId())
        container.inputRouter.cancelAxisRepeat()
        super.onDestroy()
    }

    private fun applyPreferredRefreshRate(lockMode: RefreshRateLockMode) {
        val currentDisplay = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
        }.getOrNull()
        DisplayRefreshRateController.applyToWindow(window, currentDisplay, lockMode)
    }

    private fun resolveCurrentDisplayId(): Int = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            display?.displayId ?: Display.DEFAULT_DISPLAY
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay?.displayId ?: Display.DEFAULT_DISPLAY
        }
    }.getOrDefault(Display.DEFAULT_DISPLAY)

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (container.isStressTestRunning) {
            return true
        }
        val action = ev.actionMasked
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            container.sessionCoordinator.recordUserActivity()
        }
        return super.dispatchTouchEvent(ev)
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (container.isStressTestRunning) {
            val stressRunner = container.fullAppStressTestRunner
            if (stressRunner.isAbortKeyCode(event.keyCode)) {
                when (event.action) {
                    KeyEvent.ACTION_DOWN -> {
                        if (event.repeatCount == 0) {
                            stressRunner.onAbortKeyDown()
                        }
                    }
                    KeyEvent.ACTION_UP -> {
                        stressRunner.onAbortKeyUp()
                    }
                }
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            container.sessionCoordinator.recordUserActivity()
        }
        if (container.inputRouter.onKeyEvent(event, lifecycleScope)) {
            return true
        }
        if (container.consoleKeyboardController.handleHardwareKey(
                keyCode = event.keyCode,
                unicodeChar = event.unicodeChar,
                actionDown = event.action == KeyEvent.ACTION_DOWN
            )
        ) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (container.isStressTestRunning) {
            return true
        }
        if (container.inputRouter.onGenericMotionEvent(event, lifecycleScope)) {
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
}
