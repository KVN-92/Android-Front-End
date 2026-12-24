package com.kvn92.androidfrontend.core.display

import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.ScreenModePreference

/**
 * Snapshot of current display topology and dual-screen readiness status.
 */
data class DisplayEnvironmentState(
    val preference: ScreenModePreference = ScreenModePreference.AUTO,
    val activeMode: ActiveScreenMode = ActiveScreenMode.SINGLE_LANDSCAPE,
    val displayCount: Int = 1,
    val primaryDisplayId: Int = 0,
    val secondaryDisplayId: Int? = null,
    val secondaryDisplayName: String? = null,
    val isPortrait: Boolean = false,
    val swapDisplays: Boolean = false,
    val companionActivityActive: Boolean = false,
    val presentationFallbackActive: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val needsOverlayPermissionPrompt: Boolean = false,
    val readinessMessage: String? = null,
    val lastRestoreReason: String? = null,
    val externalAppOnSecondaryPackage: String? = null
) {
    val hasSecondaryDisplay: Boolean
        get() = secondaryDisplayId != null
}
