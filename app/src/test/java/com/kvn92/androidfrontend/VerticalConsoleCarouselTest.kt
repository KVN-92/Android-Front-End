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
    fun oversizedHero_desaturation_deeperDim_widerSpread_and_concaveHorizontalArc() {
        assertEquals(16f / 10f, VerticalCarouselMath.CARD_ASPECT_RATIO, 0.001f)
        assertEquals(4f / 3f, VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO, 0.001f)

        // Center oversized hero card (1.18x, full color, zero dim)
        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(0f), 0.001f)
        assertEquals(0f, VerticalCarouselMath.rotationYDegrees(0f), 0.001f)
        assertEquals(1.18f, VerticalCarouselMath.scale(0f), 0.001f)
        assertEquals(1.00f, VerticalCarouselMath.saturation(0f), 0.001f)
        assertEquals(1.00f, VerticalCarouselMath.layerAlpha(0f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.shadeScrimAlpha(0f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.slabThicknessPx(0f, 14f), 0.001f)

        // Adjacent ±1 card
        assertEquals(-20f, VerticalCarouselMath.rotationXDegrees(1f), 0.001f)
        assertEquals(20f, VerticalCarouselMath.rotationXDegrees(-1f), 0.001f)
        // Concave horizontal wraparound: left (-1) has positive rotationY, right (+1) has negative rotationY
        assertEquals(21f, VerticalCarouselMath.rotationYDegrees(-1f), 0.001f)
        assertEquals(-21f, VerticalCarouselMath.rotationYDegrees(1f), 0.001f)
        assertEquals(0.84f, VerticalCarouselMath.scale(1f), 0.001f)
        assertEquals(0.42f, VerticalCarouselMath.saturation(1f), 0.001f)
        assertEquals(0.96f, VerticalCarouselMath.layerAlpha(1f), 0.001f)
        assertEquals(0.28f, VerticalCarouselMath.shadeScrimAlpha(1f), 0.001f)
        assertEquals(14f * 0.76f, VerticalCarouselMath.slabThicknessPx(1f, 14f), 0.01f)

        // Progressive grayscale desaturation & deeper dimming across ±2, ±3, ±4
        assertEquals(0.14f, VerticalCarouselMath.saturation(2f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.saturation(3f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.saturation(4f), 0.001f)
        assertEquals(0.46f, VerticalCarouselMath.shadeScrimAlpha(2f), 0.001f)
        assertEquals(0.60f, VerticalCarouselMath.shadeScrimAlpha(3f), 0.001f)
        assertEquals(0.72f, VerticalCarouselMath.shadeScrimAlpha(4f), 0.001f)

        // Outer ±4 cards
        assertEquals(-36f, VerticalCarouselMath.rotationXDegrees(4f), 0.001f)
        assertEquals(36f, VerticalCarouselMath.rotationXDegrees(-4f), 0.001f)
        assertEquals(36f, VerticalCarouselMath.rotationYDegrees(-4f), 0.001f)
        assertEquals(-36f, VerticalCarouselMath.rotationYDegrees(4f), 0.001f)
        assertEquals(0.54f, VerticalCarouselMath.scale(4f), 0.001f)
        assertEquals(0.66f, VerticalCarouselMath.layerAlpha(4f), 0.001f)
        assertEquals(14f, VerticalCarouselMath.slabThicknessPx(4f, 14f), 0.001f)

        // Wider vertical spread lets ±4 softly bleed past top/bottom half-height
        val stageH = 420f
        val stepY = VerticalCarouselMath.stepYPx(stageHeightPx = stageH, cardHeightPx = 155f)
        val y1 = VerticalCarouselMath.translationYPx(1f, stepY)
        val y2 = VerticalCarouselMath.translationYPx(2f, stepY)
        val y3 = VerticalCarouselMath.translationYPx(3f, stepY)
        val y4 = VerticalCarouselMath.translationYPx(4f, stepY)
        assertTrue(y1 > 0f && y2 > y1 && y3 > y2 && y4 > y3)
        assertTrue("Expected ±4 card center + half-card to bleed softly past viewport edge", y4 > stageH * 0.5f)
        assertEquals(-y4, VerticalCarouselMath.translationYPx(-4f, stepY), 0.001f)

        // Wider horizontal spread lets ±4 softly bleed past left/right half-width
        val stageW = 800f
        val stepX = VerticalCarouselMath.stepXPx(stageWidthPx = stageW, cardWidthPx = 250f)
        val x1 = VerticalCarouselMath.translationXPx(1f, stepX)
        val x2 = VerticalCarouselMath.translationXPx(2f, stepX)
        val x3 = VerticalCarouselMath.translationXPx(3f, stepX)
        val x4 = VerticalCarouselMath.translationXPx(4f, stepX)
        assertTrue(x1 > 0f && x2 > x1 && x3 > x2 && x4 > x3)
        assertTrue("Expected ±4 horizontal card to bleed softly past viewport edge", x4 > stageW * 0.5f)
        assertEquals(-x4, VerticalCarouselMath.translationXPx(-4f, stepX), 0.001f)

        // Reduce motion flattens 3D rotation and slab extrusion
        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.rotationYDegrees(-2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.slabThicknessPx(2f, 14f, reduceMotion = true), 0.001f)

        assertTrue(VerticalCarouselMath.zIndexFor(0f) > VerticalCarouselMath.zIndexFor(1f))
        assertTrue(VerticalCarouselMath.zIndexFor(3f) > VerticalCarouselMath.zIndexFor(-4f))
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
