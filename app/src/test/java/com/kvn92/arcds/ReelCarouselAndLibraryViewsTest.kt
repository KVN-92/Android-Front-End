package com.kvn92.arcds

import androidx.compose.ui.graphics.Color
import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.LibraryViewMode
import com.kvn92.arcds.data.model.MetadataPaneSide
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.ui.components.CylinderListMath
import com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath
import com.kvn92.arcds.ui.components.ReelCarouselMath
import com.kvn92.arcds.ui.components.sampleCylinderGames
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ReelCarouselAndLibraryViewsTest {

    @Test
    fun solidConsoleCardColorsAreOpaqueDarkTintedAndDistinct() {
        val ids = listOf("nes", "snes", "n64", "gc", "wii", "switch", "psx", "ps2", "dreamcast", "xbox")
        val solidColors = mutableSetOf<Color>()
        for (id in ids) {
            val style = ConsolePlatformPalette.forConsoleId(id)
            val solid = ConsolePlatformPalette.solidCardColor(id)
            assertEquals("opaque alpha for $id", 1f, solid.alpha, 0.0001f)
            val accentLuma = 0.299f * style.primaryAccent.red + 0.587f * style.primaryAccent.green + 0.114f * style.primaryAccent.blue
            val solidLuma = 0.299f * solid.red + 0.587f * solid.green + 0.114f * solid.blue
            assertTrue("solid color should be darker than accent for $id ($solidLuma vs $accentLuma)", solidLuma < accentLuma)
            solidColors += solid
        }
        assertTrue("distinct console palettes should yield distinct solid colors", solidColors.size >= 8)
    }

    @Test
    fun coverFlowShowsElevenUniqueSlotsWithFivePerSideAndWrapsCircularly() {
        assertEquals(5, ReelCarouselMath.FLANKS_PER_SIDE)
        assertEquals(65f, ReelCarouselMath.MAX_TILT_DEG, 0.0001f)
        assertEquals(0.80f, ReelCarouselMath.GAME_CARD_ASPECT, 0.0001f)
        assertEquals(0.68f, ReelCarouselMath.COVER_FLOW_SPRING_DAMPING, 0.0001f)

        val slots = ReelCarouselMath.visibleSlots(visualPosition = 0f, count = 20, infiniteLoop = true)
        assertEquals(11, slots.size)
        val indices = slots.map { it.index }
        assertEquals(indices.size, indices.toSet().size)
        assertTrue(0 in indices)
        assertTrue(15 in indices && 19 in indices)
        assertTrue(1 in indices && 5 in indices)

        val midScroll = ReelCarouselMath.visibleSlots(visualPosition = 3.5f, count = 20, infiniteLoop = true)
        assertTrue(midScroll.size >= 11)
        assertEquals(midScroll.size, midScroll.map { it.index }.toSet().size)

        for (count in 1..10) {
            val small = ReelCarouselMath.visibleSlots(visualPosition = 0f, count = count, infiniteLoop = count > 2)
            assertEquals("count=$count", count, small.size)
            assertEquals("count=$count unique", count, small.map { it.index }.toSet().size)
        }
    }

    @Test
    fun coverFlowPerspectiveScaleTiltShadeDesaturationAndContainmentHold() {
        assertEquals(1f, ReelCarouselMath.scaleFor(0f), 0.0001f)
        var prevScale = ReelCarouselMath.scaleFor(0f)
        for (step in 1..5) {
            val s = ReelCarouselMath.scaleFor(step.toFloat())
            assertTrue("scale at $step should be < $prevScale, got $s", s < prevScale)
            assertTrue("scale at $step should be >= 0.60, got $s", s >= 0.60f)
            prevScale = s
        }

        // Uniform steeper +-65 deg wing tilt
        assertEquals(65f, ReelCarouselMath.tiltAngleDegrees(-1f, isHorizontal = true), 0.0001f)
        assertEquals(-65f, ReelCarouselMath.tiltAngleDegrees(+1f, isHorizontal = true), 0.0001f)
        assertEquals(-65f, ReelCarouselMath.tiltAngleDegrees(+4f, isHorizontal = true), 0.0001f)
        assertEquals(-65f, ReelCarouselMath.tiltAngleDegrees(-1f, isHorizontal = false), 0.0001f)
        assertEquals(65f, ReelCarouselMath.tiltAngleDegrees(+3f, isHorizontal = false), 0.0001f)
        assertEquals(0f, ReelCarouselMath.tiltAngleDegrees(3f, isHorizontal = true, reduceMotion = true), 0.0001f)

        // Shade & gentle desaturation falloffs
        assertEquals(0f, ReelCarouselMath.shadeAlphaFor(0f), 0.0001f)
        assertEquals(0.55f, ReelCarouselMath.shadeAlphaFor(1f), 0.0001f)
        assertEquals(0.88f, ReelCarouselMath.shadeAlphaFor(5f), 0.001f)
        assertEquals(0f, ReelCarouselMath.desaturationFor(0f), 0.0001f)
        assertEquals(0.35f, ReelCarouselMath.desaturationFor(1f), 0.0001f)
        assertEquals(0.35f, ReelCarouselMath.desaturationFor(5f), 0.0001f)

        // Edge opacity stays vivid inside -5..+5 and fades out by VISIBLE_CUTOFF
        assertEquals(1f, ReelCarouselMath.alphaFor(0f), 0.0001f)
        assertEquals(1f, ReelCarouselMath.alphaFor(5f), 0.0001f)
        assertEquals(0f, ReelCarouselMath.alphaFor(ReelCarouselMath.VISIBLE_CUTOFF), 0.0001f)

        val viewports = listOf(
            854f to 480f,
            600f to 480f,
            880f to 396f,
            680f to 510f,
            420f to 480f
        )
        for ((w, h) in viewports) {
            for (isHoriz in listOf(true, false)) {
                for (aspect in listOf(ReelCarouselMath.CONSOLE_CARD_ASPECT, ReelCarouselMath.GAME_CARD_ASPECT)) {
                    val (heroW, heroH) = ReelCarouselMath.solveHeroCardSizePx(w, h, aspect, isHoriz)
                    val heroPrimary = if (isHoriz) heroW else heroH
                    val viewportPrimary = if (isHoriz) w else h
                    val edgeTranslation = abs(ReelCarouselMath.translationPxFor(5f, heroPrimary, viewportPrimary))
                    assertTrue(
                        "edgeTranslation=$edgeTranslation exceeded half viewport ${viewportPrimary * 0.5f} for ${w}x$h horiz=$isHoriz aspect=$aspect",
                        edgeTranslation < viewportPrimary * 0.5f
                    )
                }
            }
        }
    }

    @Test
    fun densityRostersAndLegacyMigrationsAreEnforced() {
        assertEquals(
            listOf(
                LibraryDisplayDensity.XLARGE,
                LibraryDisplayDensity.LARGE,
                LibraryDisplayDensity.MEDIUM,
                LibraryDisplayDensity.SMALL
            ),
            LibraryDisplayDensity.gridEntries
        )
        assertEquals(
            listOf(
                LibraryDisplayDensity.XLARGE,
                LibraryDisplayDensity.LARGE,
                LibraryDisplayDensity.MEDIUM,
                LibraryDisplayDensity.CYLINDER
            ),
            LibraryDisplayDensity.listEntries
        )

        // Legacy string migrations
        assertEquals(LibraryDisplayDensity.SMALL, LibraryDisplayDensity.fromStored("XSMALL"))
        assertEquals(LibraryDisplayDensity.SMALL, LibraryDisplayDensity.fromStoredForGrid("XSMALL"))
        assertEquals(LibraryDisplayDensity.MEDIUM, LibraryDisplayDensity.fromStoredForGrid("CYLINDER"))
        assertEquals(LibraryDisplayDensity.MEDIUM, LibraryDisplayDensity.fromStoredForList("XSMALL"))
        assertEquals(LibraryDisplayDensity.MEDIUM, LibraryDisplayDensity.fromStoredForList("SMALL"))
        assertEquals(LibraryDisplayDensity.CYLINDER, LibraryDisplayDensity.fromStoredForList("CYLINDER"))
        assertEquals(LibraryDisplayDensity.MEDIUM, LibraryDisplayDensity.fromStoredForList("UNKNOWN"))

        // forUserSelection coerces invalid cross-view densities safely
        val coerced = LibraryScreenCustomizationConfig.forUserSelection(
            scope = LibraryScreenScope.GAMES_SCREEN,
            isSingleScreen = true,
            viewMode = LibraryViewMode.GRID,
            gridDensity = LibraryDisplayDensity.CYLINDER,
            listDensity = LibraryDisplayDensity.SMALL
        )
        assertEquals(LibraryDisplayDensity.MEDIUM, coerced.gridDensity)
        assertEquals(LibraryDisplayDensity.MEDIUM, coerced.listDisplayDensity)
    }

    @Test
    fun adaptiveGridAndListMetricsLockZeroBleedAcrossScreenSizes() {
        val viewports = listOf(
            854f to 480f,
            600f to 480f,
            880f to 396f,
            680f to 510f,
            420f to 480f
        )

        for ((vpW, vpH) in viewports) {
            val isSingle = vpW < 500f
            for (density in LibraryDisplayDensity.gridEntries) {
                for (isGames in listOf(false, true)) {
                    val m = InterchangeableLibraryLayoutMath.computeExactGridMetrics(
                        viewportWidthDp = vpW,
                        viewportHeightDp = vpH,
                        density = density,
                        isSingleScreen = isSingle,
                        isGames = isGames
                    )
                    assertTrue("lockedW <= vpW (${m.lockedWidthDp} <= $vpW) for $density ${vpW}x$vpH", m.lockedWidthDp <= vpW)
                    assertTrue("lockedH <= vpH (${m.lockedHeightDp} <= $vpH) for $density ${vpW}x$vpH", m.lockedHeightDp <= vpH)
                    assertTrue("popPadding < spacing (${m.popPaddingDp} < ${m.spacingDp})", m.popPaddingDp < m.spacingDp)
                    assertTrue("focusPopScale > 1.05 (${m.focusPopScale})", m.focusPopScale > 1.05f)
                    assertTrue("columns >= 2", m.columns >= 2)
                    assertTrue("visibleRows >= 1", m.visibleRows >= 1)
                }
            }

            for (density in listOf(
                LibraryDisplayDensity.XLARGE,
                LibraryDisplayDensity.LARGE,
                LibraryDisplayDensity.MEDIUM
            )) {
                val listM = InterchangeableLibraryLayoutMath.computeExactListMetrics(
                    viewportHeightDp = vpH,
                    density = density
                )
                assertTrue("list lockedH <= vpH (${listM.lockedHeightDp} <= $vpH) for $density", listM.lockedHeightDp <= vpH)
                assertTrue("list visibleRows >= 2", listM.visibleRows >= 2)
            }
        }
    }

    @Test
    fun windowTopRowFixesScrollUpCursorDriftAndHandlesTouchResync() {
        val cols = 5
        val visibleRows = 3
        val total = 32 // rows 0..6 (7 rows), maxTopRow = 4

        // Step down row by row to bottom item
        var topRow = 0
        for (row in 0..6) {
            val idx = (row * cols).coerceAtMost(total - 1)
            topRow = InterchangeableLibraryLayoutMath.resolveWindowTopRow(idx, topRow, cols, visibleRows, total)
            assertTrue("row=$row visible on way down (topRow=$topRow)", row in topRow until (topRow + visibleRows))
        }
        assertEquals(4, topRow)

        // Step back up row by row to row 0: cursor must never escape above topRow
        for (row in 6 downTo 0) {
            val idx = (row * cols).coerceAtMost(total - 1)
            topRow = InterchangeableLibraryLayoutMath.resolveWindowTopRow(idx, topRow, cols, visibleRows, total)
            assertTrue("row=$row visible on way up (topRow=$topRow)", row in topRow until (topRow + visibleRows))
        }
        assertEquals(0, topRow)

        // Touch drag offset > 35% of row stride advances topRow by 1 cleanly
        assertEquals(
            2,
            InterchangeableLibraryLayoutMath.resolveVisibleTopRowAfterTouchScroll(
                firstVisibleIndex = 5, // row 1
                firstVisibleItemScrollOffsetPx = 50,
                rowStridePx = 100f,
                columns = cols,
                totalCount = total,
                visibleRows = visibleRows
            )
        )
        assertEquals(
            1,
            InterchangeableLibraryLayoutMath.resolveVisibleTopRowAfterTouchScroll(
                firstVisibleIndex = 5, // row 1
                firstVisibleItemScrollOffsetPx = 20,
                rowStridePx = 100f,
                columns = cols,
                totalCount = total,
                visibleRows = visibleRows
            )
        )

        // Legacy row-aligned scroll helper remains intact
        assertNull(
            InterchangeableLibraryLayoutMath.targetRowAlignedFirstVisibleIndex(
                focusedIndex = 6,
                firstVisibleIndex = 0,
                columns = 4,
                visibleRows = 3,
                totalCount = 30
            )
        )
        assertEquals(
            4,
            InterchangeableLibraryLayoutMath.targetRowAlignedFirstVisibleIndex(
                focusedIndex = 13,
                firstVisibleIndex = 0,
                columns = 4,
                visibleRows = 3,
                totalCount = 30
            )
        )
    }

    @Test
    fun cylinderGameListMathPreservesStraightOnPitchCullingPopOutAndDimming() {
        assertEquals(13.5f, CylinderListMath.ANGULAR_STEP_DEG, 0.0001f)
        assertEquals(12, sampleCylinderGames.size)
        assertEquals(12, sampleCylinderGames.map { it.accentColor }.toSet().size)

        val radiusPx = 640f
        val popZPx = 72f
        val center = CylinderListMath.computeRowTransform(
            index = 3,
            visualPosition = 3f,
            radiusPx = radiusPx,
            centerPopZPx = popZPx
        )
        assertNotNull(center)
        center!!
        assertEquals(0f, center.rotationXDeg, 0.0001f)
        assertEquals(0f, center.rotationYDeg, 0.0001f)
        assertEquals(0f, center.rotationZDeg, 0.0001f)
        assertEquals(popZPx, center.translationZPx, 0.001f)
        assertTrue("center scale should pop >= 1.09, got ${center.scale}", center.scale >= CylinderListMath.CENTER_SCALE)
        assertEquals(0f, center.dimOverlayAlpha, 0.0001f)
        assertEquals(1f, center.alpha, 0.0001f)

        var prevScale = center.scale
        var prevAlpha = center.alpha
        var prevDim = center.dimOverlayAlpha
        for (step in 1..6) {
            val row = CylinderListMath.computeRowTransform(
                index = 3 + step,
                visualPosition = 3f,
                radiusPx = radiusPx,
                centerPopZPx = popZPx
            )
            assertNotNull("step $step (angle ${step * 13.5f}) should remain visible", row)
            row!!
            assertEquals("rotationY locked at 0", 0f, row.rotationYDeg, 0.0001f)
            assertEquals("rotationZ locked at 0", 0f, row.rotationZDeg, 0.0001f)
            assertNotEquals("pitch X must rotate off center", 0f, row.rotationXDeg, 0.001f)
            assertTrue("scale decreases monotonically at $step", row.scale < prevScale)
            assertTrue("alpha decreases monotonically at $step", row.alpha < prevAlpha)
            assertTrue("dim overlay increases monotonically at $step", row.dimOverlayAlpha > prevDim)
            prevScale = row.scale
            prevAlpha = row.alpha
            prevDim = row.dimOverlayAlpha
        }

        // Step 7 is 94.5 deg > 82 deg -> culled
        val culled = CylinderListMath.computeRowTransform(
            index = 10,
            visualPosition = 3f,
            radiusPx = radiusPx,
            centerPopZPx = popZPx
        )
        assertNull(culled)
        assertTrue(10 !in CylinderListMath.visibleIndices(visualPosition = 3f, count = 12))
    }

    @Test
    fun legacyViewModeMappingAndUserSelectionSplitsWork() {
        assertEquals(LibraryViewMode.CAROUSEL, LibraryViewMode.fromStored("CAROUSEL"))
        assertEquals(LibraryViewMode.CAROUSEL, LibraryViewMode.fromStored("CAROUSEL_3D"))
        assertEquals(LibraryViewMode.CAROUSEL, LibraryViewMode.fromStored("COVER_STRIP"))
        assertEquals(LibraryViewMode.GRID, LibraryViewMode.fromStored("GRID"))
        assertEquals(LibraryViewMode.LIST, LibraryViewMode.fromStored("LIST"))

        val singleConsole = LibraryScreenCustomizationConfig.forUserSelection(
            scope = LibraryScreenScope.CONSOLE_SCREEN,
            isSingleScreen = true,
            viewMode = LibraryViewMode.CAROUSEL,
            gridDensity = LibraryDisplayDensity.LARGE,
            listDensity = LibraryDisplayDensity.CYLINDER
        )
        assertEquals(LibraryViewEngine.CAROUSEL_3D, singleConsole.viewEngine)
        assertEquals(MetadataPlacement.SIDE_SPLIT, singleConsole.metadataPlacement)
        assertEquals(MetadataPaneSide.RIGHT, singleConsole.metadataPaneSide)
        assertEquals(0.50f, singleConsole.splitLeftPaneWeight, 0.0001f)
        assertEquals(LibraryDisplayDensity.CYLINDER, singleConsole.listDisplayDensity)

        val dualGames = LibraryScreenCustomizationConfig.forUserSelection(
            scope = LibraryScreenScope.GAMES_SCREEN,
            isSingleScreen = false,
            viewMode = LibraryViewMode.LIST,
            gridDensity = LibraryDisplayDensity.SMALL,
            listDensity = LibraryDisplayDensity.LARGE
        )
        assertEquals(LibraryViewEngine.LIST, dualGames.viewEngine)
        assertEquals(MetadataPlacement.OFF, dualGames.metadataPlacement)
        assertEquals(LibraryDisplayDensity.SMALL, dualGames.gridDensity)
        assertEquals(LibraryDisplayDensity.LARGE, dualGames.listDisplayDensity)
    }
}
