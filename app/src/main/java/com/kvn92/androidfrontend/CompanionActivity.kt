package com.kvn92.androidfrontend

import android.annotation.SuppressLint
import android.os.Bundle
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
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.kvn92.androidfrontend.core.display.ImmersiveModeController
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.ui.theme.ConsoleLauncherTheme
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Dedicated secondary-display Companion Activity launched in its own taskAffinity
 * so Screen 2 stays visible even when a game or app opens on Screen 1.
 */
class CompanionActivity : ComponentActivity() {
    private val container get() = (application as ConsoleLauncherApp).container
    private var immersiveModeEnabled: Boolean = true
    private var lastAppliedImmersiveMode: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        immersiveModeEnabled = container.settingsViewModel.uiState.value.preferences.immersiveModeEnabled
        ImmersiveModeController.apply(window, immersiveModeEnabled)
        lastAppliedImmersiveMode = immersiveModeEnabled

        val currentDisplayId = resolveCurrentDisplayId()
        if (currentDisplayId == Display.DEFAULT_DISPLAY) {
            finish()
            return
        }
        container.dualScreenEngine.onCompanionActivityStarted(currentDisplayId)

        lifecycleScope.launch {
            container.settingsViewModel.uiState
                .map { it.preferences.immersiveModeEnabled }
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
            combine(
                container.companionViewModel.uiState,
                container.dualScreenEngine.state,
                container.systemBridge.windowBrightnessOverride
            ) { companionState, displayState, override ->
                if (!displayState.swapDisplays && companionState.isCompanionSleeping) {
                    if (companionState.companionDimMode == CompanionGameDimMode.BLACKOUT) 0.01f else 0.04f
                } else {
                    override ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }.distinctUntilChanged().collect { brightness ->
                val attrs = window.attributes
                if (attrs.screenBrightness != brightness) {
                    attrs.screenBrightness = brightness
                    window.attributes = attrs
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
            val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
            ConsoleLauncherTheme(
                themePack = settingsState.preferences.themePack,
                swapFaceButtons = settingsState.preferences.swapFaceButtons,
                reduceMotion = settingsState.preferences.reduceMotion,
                buttonGlyphStyle = settingsState.preferences.buttonGlyphStyle
            ) {
                val displayState by container.dualScreenEngine.state.collectAsStateWithLifecycle()
                val rootModifier = if (settingsState.preferences.immersiveModeEnabled) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                }

                BackHandler(enabled = true) {
                    container.inputRouter.emitSystemBack()
                }

                if (displayState.swapDisplays) {
                    BoundPrimarySurface(
                        container = container,
                        compact = false,
                        statusBanner = null,
                        modifier = rootModifier
                    )
                } else {
                    BoundCompanionSurface(
                        container = container,
                        modifier = rootModifier
                    )
                }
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

    override fun onStart() {
        super.onStart()
        container.dualScreenEngine.onCompanionActivityResumed(resolveCurrentDisplayId())
    }

    override fun onResume() {
        super.onResume()
        ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
        container.dualScreenEngine.onCompanionActivityResumed(resolveCurrentDisplayId())
    }

    override fun onPause() {
        container.dualScreenEngine.onCompanionActivityPaused(resolveCurrentDisplayId())
        super.onPause()
    }

    override fun onStop() {
        container.dualScreenEngine.onCompanionActivityStopped(resolveCurrentDisplayId())
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
        }
    }

    override fun onDestroy() {
        container.dualScreenEngine.onCompanionActivityStopped(resolveCurrentDisplayId())
        container.inputRouter.cancelAxisRepeat()
        super.onDestroy()
    }

    private fun resolveCurrentDisplayId(): Int = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            display?.displayId ?: Display.DEFAULT_DISPLAY
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay?.displayId ?: Display.DEFAULT_DISPLAY
        }
    }.getOrDefault(Display.DEFAULT_DISPLAY)

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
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
        if (container.inputRouter.onGenericMotionEvent(event, lifecycleScope)) {
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
}
