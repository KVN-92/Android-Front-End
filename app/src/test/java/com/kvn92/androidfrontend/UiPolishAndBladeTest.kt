package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.data.model.AppsGridLayoutMath
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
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
            assertTrue("Icon box stays within bounds", metrics.iconBoxDp in 30f..64f)
        }
    }

    @Test
    fun appsGridLayoutMath_paginatesInGroupsOfThreeRows() {
        assertEquals(15, AppsGridLayoutMath.ITEMS_PER_PAGE)
        assertEquals(1, AppsGridLayoutMath.pageCount(0))
        assertEquals(1, AppsGridLayoutMath.pageCount(15))
        assertEquals(2, AppsGridLayoutMath.pageCount(16))
        assertEquals(3, AppsGridLayoutMath.pageCount(35))

        assertEquals(0, AppsGridLayoutMath.pageForIndex(0))
        assertEquals(0, AppsGridLayoutMath.pageForIndex(14))
        assertEquals(1, AppsGridLayoutMath.pageForIndex(15))
        assertEquals(1, AppsGridLayoutMath.pageForIndex(29))
        assertEquals(2, AppsGridLayoutMath.pageForIndex(30))

        assertEquals(0, AppsGridLayoutMath.pageStartIndex(0))
        assertEquals(15, AppsGridLayoutMath.pageStartIndex(1))
        assertEquals(30, AppsGridLayoutMath.pageStartIndex(2))
    }

    @Test
    fun gamesGridLayoutMath_fitsExactly4x3AndPaginatesByTwelve() {
        val spacing = 8f
        val padding = 6f
        val viewports = listOf(360f, 480f, 720f)

        assertEquals(4, GamesGridLayoutMath.COLUMNS)
        assertEquals(3, GamesGridLayoutMath.VISIBLE_ROWS)
        assertEquals(12, GamesGridLayoutMath.ITEMS_PER_PAGE)

        for (height in viewports) {
            val metrics = GamesGridLayoutMath.computeMetrics(
                viewportHeightDp = height,
                spacingDp = spacing,
                innerPaddingDp = padding
            )
            assertEquals(4, metrics.columns)
            assertEquals(3, metrics.visibleRows)
            val totalUsedHeight =
                metrics.tileHeightDp * metrics.visibleRows +
                    spacing * (metrics.visibleRows - 1) +
                    padding * 2f
            assertEquals(height, totalUsedHeight, 0.01f)
            assertEquals(metrics.tileHeightDp, metrics.artHeightDp + metrics.footerHeightDp, 0.01f)
        }

        assertEquals(1, GamesGridLayoutMath.pageCount(0))
        assertEquals(1, GamesGridLayoutMath.pageCount(12))
        assertEquals(2, GamesGridLayoutMath.pageCount(13))
        assertEquals(0, GamesGridLayoutMath.pageForIndex(11))
        assertEquals(1, GamesGridLayoutMath.pageForIndex(12))
        assertEquals(12, GamesGridLayoutMath.pageStartIndex(1))
    }
}
