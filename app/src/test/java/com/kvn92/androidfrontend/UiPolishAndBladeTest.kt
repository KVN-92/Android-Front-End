package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.data.model.AppsGridLayoutMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiPolishAndBladeTest {

    @Test
    fun appsGridLayoutMath_fitsExactlyThreeFullRowsAcrossViewportHeights() {
        val spacing = 8f
        val padding = 4f
        val viewports = listOf(360f, 480f, 720f)

        assertEquals(5, AppsGridLayoutMath.COLUMNS)
        assertEquals(3, AppsGridLayoutMath.VISIBLE_ROWS)

        for (height in viewports) {
            val metrics = AppsGridLayoutMath.computeMetrics(
                viewportHeightDp = height,
                spacingDp = spacing,
                innerPaddingDp = padding
            )
            assertEquals(5, metrics.columns)
            assertEquals(3, metrics.visibleRows)
            val totalUsedHeight =
                metrics.tileHeightDp * metrics.visibleRows +
                    spacing * (metrics.visibleRows - 1) +
                    padding * 2f
            assertEquals(height, totalUsedHeight, 0.01f)
            assertTrue("Icon box should fit inside tile height", metrics.iconBoxDp < metrics.tileHeightDp)
            assertTrue("Icon should fit inside icon box", metrics.iconDp <= metrics.iconBoxDp)
            assertTrue("Icon box stays within bounds", metrics.iconBoxDp in 32f..68f)
        }
    }
}
