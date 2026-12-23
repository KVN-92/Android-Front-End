package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.data.model.AynThorSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AynThorSpecsTest {

    @Test
    fun panelSpecs_matchExactAynThorHardwareRatios() {
        assertEquals(16f / 9f, AynThorSpecs.TOP_ASPECT_RATIO, 0.0001f)
        assertEquals(1240f / 1080f, AynThorSpecs.BOTTOM_ASPECT_RATIO, 0.0001f)
        assertEquals(0.565258f, AynThorSpecs.BOTTOM_TO_TOP_PHYSICAL_WIDTH_RATIO, 0.001f)
    }

    @Test
    fun solvePortraitSimulatorLayout_preservesRatiosOnTallPhone() {
        val dims = AynThorSpecs.solvePortraitSimulatorLayout(
            availableWidthDp = 384f,
            availableHeightDp = 832f
        )

        assertEquals(16f / 9f, dims.topWidthDp / dims.topHeightDp, 0.001f)
        assertEquals(31f / 27f, dims.bottomWidthDp / dims.bottomHeightDp, 0.001f)
        assertEquals(
            AynThorSpecs.BOTTOM_TO_TOP_PHYSICAL_WIDTH_RATIO,
            dims.bottomWidthDp / dims.topWidthDp,
            0.001f
        )
        assertTrue(dims.controllerHeightDp >= AynThorSpecs.MIN_CONTROLLER_DECK_HEIGHT_DP)
    }

    @Test
    fun solvePortraitSimulatorLayout_scalesBothScreensUniformlyOnCompactPhone() {
        val dims = AynThorSpecs.solvePortraitSimulatorLayout(
            availableWidthDp = 360f,
            availableHeightDp = 560f
        )

        assertEquals(16f / 9f, dims.topWidthDp / dims.topHeightDp, 0.001f)
        assertEquals(31f / 27f, dims.bottomWidthDp / dims.bottomHeightDp, 0.001f)
        assertEquals(
            AynThorSpecs.BOTTOM_TO_TOP_PHYSICAL_WIDTH_RATIO,
            dims.bottomWidthDp / dims.topWidthDp,
            0.001f
        )
        assertTrue(dims.topWidthDp < 360f)
        assertTrue(dims.controllerHeightDp >= AynThorSpecs.MIN_CONTROLLER_DECK_HEIGHT_DP - 1f)
    }
}
