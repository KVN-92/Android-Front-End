package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.display.LauncherOrientationPolicy
import com.kvn92.androidfrontend.core.display.ScreenModeResolver
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.ScreenModePreference
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenModeResolverTest {

    @Test
    fun autoMode_selectsRealDualWhenSecondaryDisplayConnected() {
        val result = ScreenModeResolver.resolveActiveMode(
            preference = ScreenModePreference.AUTO,
            hasSecondaryDisplay = true,
            isPortrait = false
        )
        assertEquals(ActiveScreenMode.REAL_DUAL_DISPLAY, result)
    }

    @Test
    fun autoMode_selectsSimulatedPortraitWhenSingleDisplayPortrait() {
        val result = ScreenModeResolver.resolveActiveMode(
            preference = ScreenModePreference.AUTO,
            hasSecondaryDisplay = false,
            isPortrait = true
        )
        assertEquals(ActiveScreenMode.SIMULATED_DUAL_PORTRAIT, result)
    }

    @Test
    fun autoMode_selectsSingleLandscapeWhenSingleDisplayLandscape() {
        val result = ScreenModeResolver.resolveActiveMode(
            preference = ScreenModePreference.AUTO,
            hasSecondaryDisplay = false,
            isPortrait = false
        )
        assertEquals(ActiveScreenMode.SINGLE_LANDSCAPE, result)
    }

    @Test
    fun manualSingleLandscape_overridesDualAndPortrait() {
        val result = ScreenModeResolver.resolveActiveMode(
            preference = ScreenModePreference.SINGLE_LANDSCAPE,
            hasSecondaryDisplay = true,
            isPortrait = true
        )
        assertEquals(ActiveScreenMode.SINGLE_LANDSCAPE, result)
    }

    @Test
    fun manualSimulatedPortrait_locksPortraitOrientation() {
        val mode = ScreenModeResolver.resolveActiveMode(
            preference = ScreenModePreference.SIMULATED_DUAL_PORTRAIT,
            hasSecondaryDisplay = true,
            isPortrait = false
        )
        val orientation = ScreenModeResolver.resolveOrientationPolicy(
            preference = ScreenModePreference.SIMULATED_DUAL_PORTRAIT,
            hasSecondaryDisplay = true
        )
        assertEquals(ActiveScreenMode.SIMULATED_DUAL_PORTRAIT, mode)
        assertEquals(LauncherOrientationPolicy.PORTRAIT, orientation)
    }

    @Test
    fun autoOrientation_locksLandscapeWithSecondaryAndAllowsSensorOnSingle() {
        assertEquals(
            LauncherOrientationPolicy.SENSOR_LANDSCAPE,
            ScreenModeResolver.resolveOrientationPolicy(ScreenModePreference.AUTO, hasSecondaryDisplay = true)
        )
        assertEquals(
            LauncherOrientationPolicy.FREE_USER_SENSOR,
            ScreenModeResolver.resolveOrientationPolicy(ScreenModePreference.AUTO, hasSecondaryDisplay = false)
        )
    }
}
