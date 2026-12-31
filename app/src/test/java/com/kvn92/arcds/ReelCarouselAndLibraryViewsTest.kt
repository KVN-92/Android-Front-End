package com.kvn92.arcds

import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.LibraryViewMode
import com.kvn92.arcds.data.model.MetadataPaneSide
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath
import com.kvn92.arcds.ui.components.ReelCarouselMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ReelCarouselAndLibraryViewsTest {

    @Test
    fun reelCarouselShowsElevenUniqueSlotsWithFivePerSideAndWrapsCircularly() {
        assertEquals(5, ReelCarouselMath.FLANKS_PER_SIDE)

        val slots = ReelCarouselMath.visibleSlots(visualPosition = 0f, count = 20, infiniteLoop = true)
        assertEquals(11, slots.size)
        val indices = slots.map { it.index }
        assertEquals(indices.size, indices.toSet().size)
        assertTrue(0 in indices)
        assertTrue(15 in indices && 19 in indices)
        assertTrue(1 in indices && 5 in indices)

        // Mid-scroll includes incoming edge slot cleanly
        val midScroll = ReelCarouselMath.visibleSlots(visualPosition = 3.5f, count = 20, infiniteLoop = true)
        assertTrue(midScroll.size >= 11)
        assertEquals(midScroll.size, midScroll.map { it.index }.toSet().size)

        // Small catalogs (1..10) never duplicate cards
        for (count in 1..10) {
            val small = ReelCarouselMath.visibleSlots(visualPosition = 0f, count = count, infiniteLoop = count > 2)
            assertEquals("count=$count", count, small.size)
            assertEquals("count=$count unique", count, small.map { it.index }.toSet().size)
        }
    }

    @Test
    fun reelCarouselScaleTiltAlphaAndViewportBoundsAreMonotonicAndSafe() {
        // Monotonic hero dominance
        assertEquals(1f, ReelCarouselMath.scaleFor(0f), 0.0001f)
        var prevScale = ReelCarouselMath.scaleFor(0f)
        for (step in 1..5) {
            val s = ReelCarouselMath.scaleFor(step.toFloat())
            assertTrue("scale at $step should be < $prevScale, got $s", s < prevScale)
            assertTrue("scale at $step should be > 0", s > 0f)
            prevScale = s
        }

        // Inward tilt signs & 66 deg cap & reduceMotion
        assertTrue(ReelCarouselMath.tiltAngleDegrees(-2f, isHorizontal = true) > 0f)
        assertTrue(ReelCarouselMath.tiltAngleDegrees(+2f, isHorizontal = true) < 0f)
        assertTrue(ReelCarouselMath.tiltAngleDegrees(-2f, isHorizontal = false) < 0f)
        assertTrue(ReelCarouselMath.tiltAngleDegrees(+2f, isHorizontal = false) > 0f)
        assertTrue(abs(ReelCarouselMath.tiltAngleDegrees(10f, isHorizontal = true)) <= 66f)
        assertTrue(abs(ReelCarouselMath.tiltAngleDegrees(-10f, isHorizontal = false)) <= 66f)
        assertEquals(0f, ReelCarouselMath.tiltAngleDegrees(3f, isHorizontal = true, reduceMotion = true), 0.0001f)

        // Color-preserving opacity fade
        assertEquals(1f, ReelCarouselMath.alphaFor(0f), 0.0001f)
        var prevAlpha = ReelCarouselMath.alphaFor(0f)
        for (step in 1..5) {
            val a = ReelCarouselMath.alphaFor(step.toFloat())
            assertTrue("alpha at $step should be < $prevAlpha, got $a", a < prevAlpha)
            prevAlpha = a
        }
        assertTrue(ReelCarouselMath.alphaFor(5f) > 0.15f)
        assertEquals(0f, ReelCarouselMath.alphaFor(ReelCarouselMath.VISIBLE_CUTOFF), 0.0001f)

        // Viewport containment for horizontal (853x480) and vertical (426x480) across Console & Game aspects
        val cases = listOf(
            Triple(853f, 480f, true to ReelCarouselMath.CONSOLE_CARD_ASPECT),
            Triple(853f, 480f, true to ReelCarouselMath.GAME_CARD_ASPECT),
            Triple(426f, 480f, false to ReelCarouselMath.CONSOLE_CARD_ASPECT),
            Triple(426f, 480f, false to ReelCarouselMath.GAME_CARD_ASPECT)
        )
        for ((w, h, modeAspect) in cases) {
            val (isHoriz, aspect) = modeAspect
            val (heroW, heroH) = ReelCarouselMath.solveHeroCardSizePx(w, h, aspect, isHoriz)
            val heroPrimary = if (isHoriz) heroW else heroH
            val viewportPrimary = if (isHoriz) w else h
            val edgeTranslation = abs(ReelCarouselMath.translationPxFor(5f, heroPrimary, viewportPrimary))
            assertTrue(
                "edgeTranslation=$edgeTranslation exceeded half viewport ${viewportPrimary * 0.5f}",
                edgeTranslation < viewportPrimary * 0.5f
            )
        }
    }

    @Test
    fun exactGridAndListMetricsGuaranteeZeroCutoffAcrossAllFiveDensities() {
        val expectedDual = mapOf(
            LibraryDisplayDensity.XLARGE to (3 to 2),
            LibraryDisplayDensity.LARGE to (4 to 2),
            LibraryDisplayDensity.MEDIUM to (5 to 3),
            LibraryDisplayDensity.SMALL to (6 to 3),
            LibraryDisplayDensity.XSMALL to (8 to 4)
        )
        val expectedSingle = mapOf(
            LibraryDisplayDensity.XLARGE to (2 to 2),
            LibraryDisplayDensity.LARGE to (2 to 3),
            LibraryDisplayDensity.MEDIUM to (3 to 3),
            LibraryDisplayDensity.SMALL to (3 to 4),
            LibraryDisplayDensity.XSMALL to (4 to 5)
        )
        val expectedListRows = mapOf(
            LibraryDisplayDensity.XLARGE to 4,
            LibraryDisplayDensity.LARGE to 6,
            LibraryDisplayDensity.MEDIUM to 8,
            LibraryDisplayDensity.SMALL to 10,
            LibraryDisplayDensity.XSMALL to 13
        )

        for (density in LibraryDisplayDensity.entries) {
            val dual = InterchangeableLibraryLayoutMath.computeExactGridMetrics(
                viewportWidthDp = 853f,
                viewportHeightDp = 480f,
                density = density,
                isSingleScreen = false
            )
            assertEquals(expectedDual[density], dual.columns to dual.visibleRows)
            val dualUsedW = dual.outerPaddingDp * 2f + dual.tileWidthDp * dual.columns + dual.spacingDp * (dual.columns - 1)
            val dualUsedH = dual.outerPaddingDp * 2f + dual.tileHeightDp * dual.visibleRows + dual.spacingDp * (dual.visibleRows - 1)
            assertTrue("dual width cutoff for $density: $dualUsedW > 853", dualUsedW <= 853f)
            assertTrue("dual height cutoff for $density: $dualUsedH > 480", dualUsedH <= 480f)

            val single = InterchangeableLibraryLayoutMath.computeExactGridMetrics(
                viewportWidthDp = 420f,
                viewportHeightDp = 480f,
                density = density,
                isSingleScreen = true
            )
            assertEquals(expectedSingle[density], single.columns to single.visibleRows)
            val singleUsedW = single.outerPaddingDp * 2f + single.tileWidthDp * single.columns + single.spacingDp * (single.columns - 1)
            val singleUsedH = single.outerPaddingDp * 2f + single.tileHeightDp * single.visibleRows + single.spacingDp * (single.visibleRows - 1)
            assertTrue("single width cutoff for $density: $singleUsedW > 420", singleUsedW <= 420f)
            assertTrue("single height cutoff for $density: $singleUsedH > 480", singleUsedH <= 480f)

            val listMetrics = InterchangeableLibraryLayoutMath.computeExactListMetrics(
                viewportHeightDp = 480f,
                density = density
            )
            assertEquals(expectedListRows[density], listMetrics.visibleRows)
            val listUsedH = listMetrics.outerPaddingDp * 2f +
                listMetrics.rowHeightDp * listMetrics.visibleRows +
                listMetrics.spacingDp * (listMetrics.visibleRows - 1)
            assertTrue("list height cutoff for $density: $listUsedH > 480", listUsedH <= 480f)
        }
    }

    @Test
    fun rowAlignedScrollAndViewModeLegacyMappingAndUserSelectionSplitsWork() {
        // Already visible returns null
        assertNull(
            InterchangeableLibraryLayoutMath.targetRowAlignedFirstVisibleIndex(
                focusedIndex = 6,
                firstVisibleIndex = 0,
                columns = 4,
                visibleRows = 3,
                totalCount = 30
            )
        )
        // Stepping below window snaps cleanly to a row start boundary
        val down = InterchangeableLibraryLayoutMath.targetRowAlignedFirstVisibleIndex(
            focusedIndex = 13,
            firstVisibleIndex = 0,
            columns = 4,
            visibleRows = 3,
            totalCount = 30
        )
        assertEquals(4, down)
        assertEquals(0, down!! % 4)

        // Stepping above window snaps to focused row start
        val up = InterchangeableLibraryLayoutMath.targetRowAlignedFirstVisibleIndex(
            focusedIndex = 3,
            firstVisibleIndex = 8,
            columns = 4,
            visibleRows = 3,
            totalCount = 30
        )
        assertEquals(0, up)

        // Legacy view mode mapping
        assertEquals(LibraryViewMode.CAROUSEL, LibraryViewMode.fromStored("CAROUSEL"))
        assertEquals(LibraryViewMode.CAROUSEL, LibraryViewMode.fromStored("CAROUSEL_3D"))
        assertEquals(LibraryViewMode.CAROUSEL, LibraryViewMode.fromStored("COVER_STRIP"))
        assertEquals(LibraryViewMode.GRID, LibraryViewMode.fromStored("GRID"))
        assertEquals(LibraryViewMode.LIST, LibraryViewMode.fromStored("LIST"))

        // Single-Screen 50/50 split placement vs Dual-Screen full primary OFF placement
        val singleConsole = LibraryScreenCustomizationConfig.forUserSelection(
            scope = LibraryScreenScope.CONSOLE_SCREEN,
            isSingleScreen = true,
            viewMode = LibraryViewMode.CAROUSEL,
            gridDensity = LibraryDisplayDensity.LARGE,
            listDensity = LibraryDisplayDensity.SMALL
        )
        assertEquals(LibraryViewEngine.CAROUSEL_3D, singleConsole.viewEngine)
        assertEquals(MetadataPlacement.SIDE_SPLIT, singleConsole.metadataPlacement)
        assertEquals(MetadataPaneSide.RIGHT, singleConsole.metadataPaneSide)
        assertEquals(0.50f, singleConsole.splitLeftPaneWeight, 0.0001f)

        val singleGames = LibraryScreenCustomizationConfig.forUserSelection(
            scope = LibraryScreenScope.GAMES_SCREEN,
            isSingleScreen = true,
            viewMode = LibraryViewMode.GRID,
            gridDensity = LibraryDisplayDensity.XLARGE,
            listDensity = LibraryDisplayDensity.XSMALL
        )
        assertEquals(LibraryViewEngine.GRID, singleGames.viewEngine)
        assertEquals(MetadataPlacement.SIDE_SPLIT, singleGames.metadataPlacement)
        assertEquals(MetadataPaneSide.LEFT, singleGames.metadataPaneSide)
        assertEquals(0.50f, singleGames.splitLeftPaneWeight, 0.0001f)
        assertEquals(LibraryDisplayDensity.XLARGE, singleGames.gridDensity)
        assertEquals(LibraryDisplayDensity.XSMALL, singleGames.listDisplayDensity)

        val dualGames = LibraryScreenCustomizationConfig.forUserSelection(
            scope = LibraryScreenScope.GAMES_SCREEN,
            isSingleScreen = false,
            viewMode = LibraryViewMode.LIST,
            gridDensity = LibraryDisplayDensity.SMALL,
            listDensity = LibraryDisplayDensity.LARGE
        )
        assertEquals(LibraryViewEngine.LIST, dualGames.viewEngine)
        assertEquals(MetadataPlacement.OFF, dualGames.metadataPlacement)
    }
}
