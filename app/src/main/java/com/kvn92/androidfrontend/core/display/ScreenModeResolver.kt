package com.kvn92.androidfrontend.core.display

import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.ScreenModePreference

/**
 * Pure orientation policy decoupled from Android constants for easy unit testing.
 */
enum class LauncherOrientationPolicy {
    FREE_USER_SENSOR,
    SENSOR_LANDSCAPE,
    PORTRAIT
}

/**
 * Pure, testable resolver computing active display mode and orientation policy.
 */
object ScreenModeResolver {
    fun resolveActiveMode(
        preference: ScreenModePreference,
        hasSecondaryDisplay: Boolean,
        isPortrait: Boolean
    ): ActiveScreenMode = when (preference) {
        ScreenModePreference.AUTO -> when {
            hasSecondaryDisplay -> ActiveScreenMode.REAL_DUAL_DISPLAY
            isPortrait -> ActiveScreenMode.SIMULATED_DUAL_PORTRAIT
            else -> ActiveScreenMode.SINGLE_LANDSCAPE
        }
        ScreenModePreference.REAL_DUAL_DISPLAY -> when {
            hasSecondaryDisplay -> ActiveScreenMode.REAL_DUAL_DISPLAY
            isPortrait -> ActiveScreenMode.SIMULATED_DUAL_PORTRAIT
            else -> ActiveScreenMode.SINGLE_LANDSCAPE
        }
        ScreenModePreference.SINGLE_LANDSCAPE -> ActiveScreenMode.SINGLE_LANDSCAPE
        ScreenModePreference.SIMULATED_DUAL_PORTRAIT -> ActiveScreenMode.SIMULATED_DUAL_PORTRAIT
    }

    fun resolveOrientationPolicy(
        preference: ScreenModePreference,
        hasSecondaryDisplay: Boolean
    ): LauncherOrientationPolicy = when (preference) {
        ScreenModePreference.AUTO ->
            if (hasSecondaryDisplay) LauncherOrientationPolicy.SENSOR_LANDSCAPE
            else LauncherOrientationPolicy.FREE_USER_SENSOR
        ScreenModePreference.REAL_DUAL_DISPLAY ->
            if (hasSecondaryDisplay) LauncherOrientationPolicy.SENSOR_LANDSCAPE
            else LauncherOrientationPolicy.FREE_USER_SENSOR
        ScreenModePreference.SINGLE_LANDSCAPE -> LauncherOrientationPolicy.SENSOR_LANDSCAPE
        ScreenModePreference.SIMULATED_DUAL_PORTRAIT -> LauncherOrientationPolicy.PORTRAIT
    }
}
