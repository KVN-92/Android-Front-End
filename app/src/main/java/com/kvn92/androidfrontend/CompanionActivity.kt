package com.kvn92.androidfrontend

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.ui.theme.ConsoleLauncherTheme
import kotlinx.coroutines.launch

/**
 * Dedicated secondary-display Companion Activity launched in its own taskAffinity
 * so Screen 2 stays visible even when a game or app opens on Screen 1.
 */
class CompanionActivity : ComponentActivity() {
    private val container get() = (application as ConsoleLauncherApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val currentDisplayId = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            display?.displayId ?: Display.DEFAULT_DISPLAY
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay?.displayId ?: Display.DEFAULT_DISPLAY
        }
        container.dualScreenEngine.onCompanionActivityStarted(currentDisplayId)

        lifecycleScope.launch {
            container.dualScreenEngine.state.collect { state ->
                if (state.activeMode != ActiveScreenMode.REAL_DUAL_DISPLAY || !state.hasSecondaryDisplay) {
                    finish()
                }
            }
        }

        setContent {
            val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
            ConsoleLauncherTheme(themePack = settingsState.preferences.themePack) {
                val displayState by container.dualScreenEngine.state.collectAsStateWithLifecycle()

                BackHandler(enabled = true) {
                    container.inputRouter.emitSystemBack()
                }

                if (displayState.swapDisplays) {
                    BoundPrimarySurface(
                        container = container,
                        compact = false,
                        statusBanner = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                    )
                } else {
                    BoundCompanionSurface(
                        container = container,
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        container.dualScreenEngine.onCompanionActivityStopped()
        container.inputRouter.cancelAxisRepeat()
        super.onDestroy()
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (container.inputRouter.onKeyEvent(event)) {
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
