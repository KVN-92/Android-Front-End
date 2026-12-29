package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.model.BuiltInLibraryFolderKind
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.ConsoleLogoVariant
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.components.ConsoleBundledArtwork
import com.kvn92.androidfrontend.ui.components.ConsoleDetailsCardData
import com.kvn92.androidfrontend.ui.components.VerticalCarouselMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalConsoleCarouselTest {

    @Test
    fun wrapIndex_stepIndex_and_modeAwareDpadNavigation() {
        assertEquals(0, VerticalCarouselMath.wrapIndex(0, 5))
        assertEquals(4, VerticalCarouselMath.wrapIndex(-1, 5))
        assertEquals(0, VerticalCarouselMath.wrapIndex(5, 5))
        assertEquals(3, VerticalCarouselMath.wrapIndex(-7, 5))

        // Infinite circular wrap from first <-> last
        assertEquals(4, VerticalCarouselMath.stepIndex(currentIndex = 0, delta = -1, count = 5))
        assertEquals(0, VerticalCarouselMath.stepIndex(currentIndex = 4, delta = +1, count = 5))
        assertEquals(0, VerticalCarouselMath.stepIndex(currentIndex = 0, delta = -1, count = 1))
        assertEquals(0, VerticalCarouselMath.stepIndex(currentIndex = 0, delta = +1, count = 1))

        // Single Screen Mode (Vertical carousel): Up = -1, Down = +1; Left/Right ignored
        assertEquals(-1, VerticalCarouselMath.landingStepDelta(ControllerCommand.MOVE_UP, isSingleScreenMode = true))
        assertEquals(+1, VerticalCarouselMath.landingStepDelta(ControllerCommand.MOVE_DOWN, isSingleScreenMode = true))
        assertEquals(-1, VerticalCarouselMath.landingStepDelta(ControllerCommand.RIGHT_STICK_UP, isSingleScreenMode = true))
        assertEquals(+1, VerticalCarouselMath.landingStepDelta(ControllerCommand.RIGHT_STICK_DOWN, isSingleScreenMode = true))
        assertNull(VerticalCarouselMath.landingStepDelta(ControllerCommand.MOVE_LEFT, isSingleScreenMode = true))
        assertNull(VerticalCarouselMath.landingStepDelta(ControllerCommand.MOVE_RIGHT, isSingleScreenMode = true))

        // Dual Screen Mode (Horizontal carousel): Left = -1, Right = +1; Up/Down ignored
        assertEquals(-1, VerticalCarouselMath.landingStepDelta(ControllerCommand.MOVE_LEFT, isSingleScreenMode = false))
        assertEquals(+1, VerticalCarouselMath.landingStepDelta(ControllerCommand.MOVE_RIGHT, isSingleScreenMode = false))
        assertEquals(-1, VerticalCarouselMath.landingStepDelta(ControllerCommand.RIGHT_STICK_LEFT, isSingleScreenMode = false))
        assertEquals(+1, VerticalCarouselMath.landingStepDelta(ControllerCommand.RIGHT_STICK_RIGHT, isSingleScreenMode = false))
        assertNull(VerticalCarouselMath.landingStepDelta(ControllerCommand.MOVE_UP, isSingleScreenMode = false))
        assertNull(VerticalCarouselMath.landingStepDelta(ControllerCommand.MOVE_DOWN, isSingleScreenMode = false))
    }

    @Test
    fun shortestCircularOffset_takesShortestArcAcrossWrapSeam() {
        assertEquals(1f, VerticalCarouselMath.shortestCircularOffset(0, 11f, 12), 0.001f)
        assertEquals(-1f, VerticalCarouselMath.shortestCircularOffset(11, 0f, 12), 0.001f)
        assertEquals(0f, VerticalCarouselMath.shortestCircularOffset(0, 12f, 12), 0.001f)
        assertEquals(0f, VerticalCarouselMath.shortestCircularOffset(11, -1f, 12), 0.001f)
    }

    @Test
    fun visibleSlots_shows4EachSideAndGuardsSmallLists() {
        assertEquals(4, VerticalCarouselMath.MAX_VISIBLE_OFFSET)

        for (count in 1..9) {
            val slots = VerticalCarouselMath.visibleSlots(visualPosition = 0f, count = count)
            val uniqueIndices = slots.map { it.index }.toSet()
            assertEquals("Expected unique slots for count=$count", slots.size, uniqueIndices.size)
            assertEquals("Expected all $count items visible when count <= 9", count, slots.size)
        }

        val largeSlots = VerticalCarouselMath.visibleSlots(visualPosition = 10f, count = 20)
        assertEquals(9, largeSlots.size)
        assertEquals(9, largeSlots.map { it.index }.toSet().size)
        assertEquals(4, largeSlots.count { it.offset < -0.5f })
        assertEquals(4, largeSlots.count { it.offset > 0.5f })
    }

    @Test
    fun verticalFold3D_collisionFreeCumulativeSpacing_exponentialSettle_and_readability() {
        assertEquals(16f / 10f, VerticalCarouselMath.CARD_ASPECT_RATIO, 0.001f)
        assertEquals(4f / 3f, VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO, 0.001f)

        // 1. Continuous float zIndex = -abs(offset) (never rounds to integer)
        assertEquals(0f, VerticalCarouselMath.zIndexFor(0f), 0.0001f)
        assertEquals(-0.49f, VerticalCarouselMath.zIndexFor(0.49f), 0.0001f)
        assertEquals(-0.51f, VerticalCarouselMath.zIndexFor(-0.51f), 0.0001f)
        assertTrue(VerticalCarouselMath.zIndexFor(0.49f) > VerticalCarouselMath.zIndexFor(-0.51f))
        assertTrue(VerticalCarouselMath.zIndexFor(3f) > VerticalCarouselMath.zIndexFor(-4f))

        // 2. Tight perspective (~2.08f * cardHeight) & 3D inward/outward fold angles (±68° -> ±49°)
        assertEquals(312f, VerticalCarouselMath.cameraDistancePx(150f), 0.001f)
        assertEquals(312f / 72f, VerticalCarouselMath.composeCameraDistance(150f), 0.001f)

        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(0f), 0.001f)
        assertEquals(-68f, VerticalCarouselMath.rotationXDegrees(1f), 0.01f)
        assertEquals(68f, VerticalCarouselMath.rotationXDegrees(-1f), 0.01f)
        // Outer ±2 / ±3 ease back toward ±49° so upcoming consoles stay recognizable
        val rot2 = kotlin.math.abs(VerticalCarouselMath.rotationXDegrees(2f))
        val rot3 = kotlin.math.abs(VerticalCarouselMath.rotationXDegrees(3f))
        assertTrue("Expected |rotX(2)| between 49° and 68°, was $rot2", rot2 > 49f && rot2 < 68f)
        assertEquals(-49f, VerticalCarouselMath.rotationXDegrees(3f), 0.01f)
        assertEquals(49f, VerticalCarouselMath.rotationXDegrees(-3f), 0.01f)

        // Concave horizontal wraparound preserved for Dual Screen Top Screen
        assertEquals(21f, VerticalCarouselMath.rotationYDegrees(-1f), 0.001f)
        assertEquals(-21f, VerticalCarouselMath.rotationYDegrees(1f), 0.001f)

        // Scale pop (1.04f center -> 0.87f neighbors) & dynamic specular edge sweep
        assertEquals(1.04f, VerticalCarouselMath.scale(0f), 0.001f)
        assertEquals(0.87f, VerticalCarouselMath.scale(1f), 0.001f)
        assertEquals(0.87f, VerticalCarouselMath.scale(-1f), 0.001f)
        assertTrue(VerticalCarouselMath.specularEdgeAlpha(0.75f) > VerticalCarouselMath.specularEdgeAlpha(0f))
        assertTrue(VerticalCarouselMath.specularSweepFraction(0.8f) > 0.5f)
        assertTrue(VerticalCarouselMath.specularSweepFraction(-0.8f) < 0.5f)

        // Heavy exponential ease-out settle (0.115f per 60Hz frame, snap at 0.0004f, zero overshoot)
        val step1 = VerticalCarouselMath.stepExponentialSettle(currentPos = 0f, targetPos = 1f, dtFrames = 1f)
        assertEquals(0.115f, step1, 0.0001f)
        assertEquals(1f, VerticalCarouselMath.stepExponentialSettle(currentPos = 0.9997f, targetPos = 1f, dtFrames = 1f), 0.0001f)
        var simPos = 0f
        repeat(140) {
            simPos = VerticalCarouselMath.stepExponentialSettle(simPos, 3f, dtFrames = 1f)
            assertTrue("Exponential settle must never overshoot target 3f (was $simPos)", simPos <= 3f)
        }
        assertEquals(3f, simPos, 0.0001f)

        // 3. Collision-free cumulative bounding-box spacing across rest, dragging, and mid-fold (±0.5)
        val cardH = 140f
        val maxT = 14f
        val zSafe = 10f
        val minGap = 7f
        val maxGap = 26f
        assertEquals(7f, VerticalCarouselMath.progressiveGapPx(0.5f, minGap, maxGap), 0.001f)
        assertTrue(VerticalCarouselMath.progressiveGapPx(1.5f, minGap, maxGap) in 14f..19f)
        assertEquals(26f, VerticalCarouselMath.progressiveGapPx(2.5f, minGap, maxGap), 0.001f)

        for (phaseStep in 0..19) {
            val phase = phaseStep * 0.05f
            for (k in -3..2) {
                val uA = k.toFloat() - phase
                val uB = (k + 1).toFloat() - phase
                val yA = VerticalCarouselMath.cumulativeTranslationYPx(uA, cardH, maxT, zSafe, minGap, maxGap)
                val yB = VerticalCarouselMath.cumulativeTranslationYPx(uB, cardH, maxT, zSafe, minGap, maxGap)
                val bottomA = yA + VerticalCarouselMath.projectedReachDownPx(uA, cardH, maxT, zSafe)
                val topB = yB - VerticalCarouselMath.projectedReachUpPx(uB, cardH, maxT, zSafe)
                val clearGap = topB - bottomA
                val expectedGap = VerticalCarouselMath.progressiveGapPx(kotlin.math.abs(uA + 0.5f), minGap, maxGap)
                assertEquals(
                    "Expected collision-free clear gap at phase=$phase between $uA and $uB",
                    expectedGap,
                    clearGap,
                    0.02f
                )
            }
        }
        val yPos2 = VerticalCarouselMath.cumulativeTranslationYPx(2f, cardH, maxT, zSafe, minGap, maxGap)
        assertEquals(-yPos2, VerticalCarouselMath.cumulativeTranslationYPx(-2f, cardH, maxT, zSafe, minGap, maxGap), 0.001f)

        // Readability: lightened scrim cap (0.38f), readable outer opacity floor (0.32f past 2.35), 8%/92% fade mask
        assertEquals(0.00f, VerticalCarouselMath.shadeScrimAlpha(0f), 0.001f)
        assertEquals(0.38f, VerticalCarouselMath.shadeScrimAlpha(3f), 0.001f)
        assertEquals(0.38f, VerticalCarouselMath.shadeScrimAlpha(4f), 0.001f)
        assertEquals(1.00f, VerticalCarouselMath.layerAlpha(0f), 0.001f)
        assertEquals(0.32f, VerticalCarouselMath.layerAlpha(2.35f), 0.001f)
        assertEquals(0.32f, VerticalCarouselMath.layerAlpha(4f), 0.001f)
        assertEquals(0.08f, VerticalCarouselMath.VERTICAL_FADE_TOP_STOP, 0.001f)
        assertEquals(0.92f, VerticalCarouselMath.VERTICAL_FADE_BOTTOM_STOP, 0.001f)

        // Reduce motion flattens 3D rotation, specular sweep, and slab extrusion
        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.rotationYDegrees(-2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.slabThicknessPx(2f, 14f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.specularEdgeAlpha(1f, reduceMotion = true), 0.001f)
    }

    @Test
    fun consoleLogoVariantHalo_and_consoleDetailsCardStatsForLibraryAndRomm() {
        // Black variant always gets OLED contrast halo; White never needs halo; Dark-ink Colored IDs get halo
        assertTrue(ConsoleBundledArtwork.needsDarkInkContrastHalo("nes", ConsoleLogoVariant.BLACK))
        assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("snes", ConsoleLogoVariant.WHITE))
        assertTrue(ConsoleBundledArtwork.needsDarkInkContrastHalo("snes", ConsoleLogoVariant.COLORED))
        assertTrue(ConsoleBundledArtwork.needsDarkInkContrastHalo("romm_switch", ConsoleLogoVariant.COLORED))
        assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("nes", ConsoleLogoVariant.COLORED))

        val snes = ConsoleInfo(
            id = "snes",
            name = "Super Nintendo",
            shortName = "SNES",
            releaseYear = 1990,
            manufacturer = "Nintendo",
            bio = "16-bit icon with Mode 7 scaling and timeless RPGs.",
            gameCount = 42
        )
        val localData = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.ConsoleDeck(snes),
            isCloudCollection = false
        ).copy(
            defaultEmulatorLabel = "RetroArch (Snes9x)",
            totalPlayTimeMinutes = 135
        )
        assertEquals("Super Nintendo", localData.title)
        assertEquals("Nintendo  •  1990  •  42 Games", localData.metadataLineText)
        assertEquals("Emulator: RetroArch (Snes9x)  •  2h 15m Played", localData.statsLineText)
        assertEquals(snes.bio, localData.synopsis)

        val rommData = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.ConsoleDeck(snes.copy(gameCount = 1)),
            isCloudCollection = true
        ).copy(
            serverHostLabel = "romm.home.arpa:8080",
            installedCount = 3,
            defaultEmulatorLabel = "Snes9x EX+"
        )
        assertEquals("Nintendo  •  1990  •  1 Cloud ROM", rommData.metadataLineText)
        assertEquals("romm.home.arpa:8080  •  3 On Device  •  Emulator: Snes9x EX+", rommData.statsLineText)

        val allFolder = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.ALL, gameCount = 120),
            isCloudCollection = false
        )
        assertNull(allFolder.releaseYear)
        assertNull(allFolder.statsLineText)
        assertTrue(allFolder.metadataLineText.endsWith("120 Games"))
        assertFalse(allFolder.metadataLineText.contains("null"))
    }
}
