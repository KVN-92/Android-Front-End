package com.kvn92.arcds.core.display

import android.annotation.SuppressLint
import android.app.Presentation
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Fallback secondary-display window used when OEM restrictions prevent launching
 * CompanionActivity directly onto the secondary display ID.
 *
 * Copies ViewTree owners from the host Activity before mounting ComposeView so
 * Compose lifecycle and saved state operate without crashing.
 */
class CompanionPresentation(
    private val hostActivity: ComponentActivity,
    display: Display,
    private val useOverlayWindowType: Boolean,
    private var immersiveModeEnabled: Boolean = true,
    private val content: @Composable () -> Unit
) : Presentation(hostActivity, display) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (useOverlayWindowType) {
            window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        }
        window?.addFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        )
        window?.let { ImmersiveModeController.applyOnCreate(it, immersiveModeEnabled) }

        val decorView = window?.decorView
        decorView?.setViewTreeLifecycleOwner(hostActivity)
        decorView?.setViewTreeViewModelStoreOwner(hostActivity)
        decorView?.setViewTreeSavedStateRegistryOwner(hostActivity)

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(hostActivity)
            setViewTreeViewModelStoreOwner(hostActivity)
            setViewTreeSavedStateRegistryOwner(hostActivity)
            setContent(content)
        }
        setContentView(composeView)
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (hostActivity.dispatchKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (hostActivity.dispatchGenericMotionEvent(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }

    fun updateImmersiveMode(enabled: Boolean) {
        immersiveModeEnabled = enabled
        window?.let { ImmersiveModeController.apply(it, enabled) }
    }
}
