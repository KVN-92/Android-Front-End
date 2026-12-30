package com.kvn92.arcds.core.display

import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Applies immersive full-screen system bar and display cutout behavior cleanly across API 29+.
 */
object ImmersiveModeController {
    /**
     * Configures edge-to-edge window bounds and display cutout mode prior to `setContent`
     * without triggering an unattached `WindowInsetsController.hide()` sync transaction.
     */
    fun prepareEdgeToEdge(window: Window, enabled: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, !enabled)

        val attributes = window.attributes
        val targetCutoutMode = if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        } else {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
        }
        if (attributes.layoutInDisplayCutoutMode != targetCutoutMode) {
            attributes.layoutInDisplayCutoutMode = targetCutoutMode
            window.attributes = attributes
        }
    }

    fun apply(window: Window, enabled: Boolean) {
        prepareEdgeToEdge(window, enabled)
        if (window.decorView.isAttachedToWindow) {
            applySystemBarsVisibility(window, enabled)
        }
    }

    /**
     * Re-hides transient system bars (e.g. after returning from another app or regaining window focus)
     * without re-running setDecorFitsSystemWindows or mutating window attributes, and skips no-op
     * hide calls when the bars are already hidden to avoid unnecessary SurfaceSyncGroup waits.
     */
    fun reapplySystemBarsIfNeeded(window: Window, enabled: Boolean) {
        if (!enabled) return
        val decor = window.decorView
        if (!decor.isAttachedToWindow) return
        val rootInsets = ViewCompat.getRootWindowInsets(decor)
        if (rootInsets != null && !rootInsets.isVisible(WindowInsetsCompat.Type.systemBars())) {
            return
        }
        applySystemBarsVisibility(window, enabled = true)
    }

    private fun applySystemBarsVisibility(window: Window, enabled: Boolean) {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (enabled) {
            if (controller.systemBarsBehavior !=
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
