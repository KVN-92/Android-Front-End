package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.data.model.BuiltInLibraryFolderKind
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.ui.components.ConsoleDetailsCardData
import com.kvn92.androidfrontend.ui.components.VerticalCarouselMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerticalConsoleCarouselTest {

    @Test
    fun wrapIndex_and_stepIndex_wrapInfinitelyForDpadUpDown() {
        assertEquals(0, VerticalCarouselMath.wrapIndex(0, 5))
        assertEquals(4, VerticalCarouselMath.wrapIndex(-1, 5))
        assertEquals(0, VerticalCarouselMath.wrapIndex(5, 5))
        assertEquals(3, VerticalCarouselMath.wrapIndex(-7, 5))

        // D-Pad Up from first item wraps to last
        assertEquals(4, VerticalCarouselMath.stepIndex(currentIndex = 0, delta = -1, count = 5))
        // D-Pad Down from last item wraps to first
        assertEquals(0, VerticalCarouselMath.stepIndex(currentIndex = 4, delta = +1, count = 5))
        // Single item never leaves index 0
        assertEquals(0, VerticalCarouselMath.stepIndex(currentIndex = 0, delta = -1, count = 1))
        assertEquals(0, VerticalCarouselMath.stepIndex(currentIndex = 0, delta = +1, count = 1))
    }

    @Test
    fun shortestCircularOffset_takesShortestArcAcrossWrapSeam() {
        // 12 items, wheel at 11 -> item 0 is +1 step below center
        assertEquals(1f, VerticalCarouselMath.shortestCircularOffset(0, 11f, 12), 0.001f)
        // 12 items, wheel at 0 -> item 11 is -1 step above center
        assertEquals(-1f, VerticalCarouselMath.shortestCircularOffset(11, 0f, 12), 0.001f)
        // Unwrapped continuous wheelPosition = 12f aligns with item 0 at offset 0
        assertEquals(0f, VerticalCarouselMath.shortestCircularOffset(0, 12f, 12), 0.001f)
        // Negative continuous wheelPosition = -1f aligns with item 11 at offset 0
        assertEquals(0f, VerticalCarouselMath.shortestCircularOffset(11, -1f, 12), 0.001f)
    }

    @Test
    fun visibleSlots_shows4AboveAnd4BelowAndGuardsSmallLists() {
        assertEquals(4, VerticalCarouselMath.MAX_VISIBLE_OFFSET)

        // Libraries with 1..9 items never duplicate cards
        for (count in 1..9) {
            val slots = VerticalCarouselMath.visibleSlots(visualPosition = 0f, count = count)
            val uniqueIndices = slots.map { it.index }.toSet()
            assertEquals("Expected unique slots for count=$count", slots.size, uniqueIndices.size)
            assertEquals("Expected all $count items visible when count <= 9", count, slots.size)
        }

        // Large list mounts 4 above + center + 4 below = 9 unique cards
        val largeSlots = VerticalCarouselMath.visibleSlots(visualPosition = 10f, count = 20)
        assertEquals(9, largeSlots.size)
        assertEquals(9, largeSlots.map { it.index }.toSet().size)
        assertEquals(4, largeSlots.count { it.offset < -0.5f })
        assertEquals(4, largeSlots.count { it.offset > 0.5f })
    }

    @Test
    fun transformCurves_and_thick3DSlabExtrusion_behaveAcross4Slots() {
        // Center card
        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(0f), 0.001f)
        assertEquals(1.00f, VerticalCarouselMath.scale(0f), 0.001f)
        assertEquals(1.00f, VerticalCarouselMath.layerAlpha(0f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.shadeScrimAlpha(0f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.slabThicknessPx(0f, 13f), 0.001f)

        // Adjacent ±1 card
        assertEquals(-22f, VerticalCarouselMath.rotationXDegrees(1f), 0.001f)
        assertEquals(22f, VerticalCarouselMath.rotationXDegrees(-1f), 0.001f)
        assertEquals(0.89f, VerticalCarouselMath.scale(1f), 0.001f)
        assertEquals(0.96f, VerticalCarouselMath.layerAlpha(1f), 0.001f)
        assertEquals(0.18f, VerticalCarouselMath.shadeScrimAlpha(1f), 0.001f)
        assertEquals(13f * 0.76f, VerticalCarouselMath.slabThicknessPx(1f, 13f), 0.01f)
        assertEquals(
            VerticalCarouselMath.slabThicknessPx(1f, 13f),
            VerticalCarouselMath.slabThicknessPx(-1f, 13f),
            0.001f
        )

        // Outer ±4 cards
        assertEquals(-38f, VerticalCarouselMath.rotationXDegrees(4f), 0.001f)
        assertEquals(38f, VerticalCarouselMath.rotationXDegrees(-4f), 0.001f)
        assertEquals(0.62f, VerticalCarouselMath.scale(4f), 0.001f)
        assertEquals(0.72f, VerticalCarouselMath.layerAlpha(4f), 0.001f)
        assertEquals(0.56f, VerticalCarouselMath.shadeScrimAlpha(4f), 0.001f)
        assertEquals(13f, VerticalCarouselMath.slabThicknessPx(4f, 13f), 0.001f)

        // Progressive vertical spacing is monotonic and symmetric
        val step = VerticalCarouselMath.stepYPx(stageHeightPx = 420f, cardHeightPx = 155f)
        val y1 = VerticalCarouselMath.translationYPx(1f, step)
        val y2 = VerticalCarouselMath.translationYPx(2f, step)
        val y3 = VerticalCarouselMath.translationYPx(3f, step)
        val y4 = VerticalCarouselMath.translationYPx(4f, step)
        assertTrue(y1 > 0f && y2 > y1 && y3 > y2 && y4 > y3)
        assertEquals(-y4, VerticalCarouselMath.translationYPx(-4f, step), 0.001f)

        // Reduce motion flattens both 3D rotation and slab thickness
        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.slabThicknessPx(2f, 13f, reduceMotion = true), 0.001f)

        // Closer cards sort above farther cards
        assertTrue(VerticalCarouselMath.zIndexFor(0f) > VerticalCarouselMath.zIndexFor(1f))
        assertTrue(VerticalCarouselMath.zIndexFor(3f) > VerticalCarouselMath.zIndexFor(-4f))
    }

    @Test
    fun consoleDetailsCardData_formatsCleanDotSeparatedMetadataLine() {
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
        )
        assertEquals("Super Nintendo", localData.title)
        assertEquals("Nintendo  •  1990  •  42 Games", localData.metadataLineText)
        assertEquals(snes.bio, localData.synopsis)

        val rommData = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.ConsoleDeck(snes.copy(gameCount = 1)),
            isCloudCollection = true
        )
        assertEquals("Nintendo  •  1990  •  1 Cloud ROM", rommData.metadataLineText)

        val allFolder = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.ALL, gameCount = 120),
            isCloudCollection = false
        )
        assertNull(allFolder.releaseYear)
        assertTrue(allFolder.metadataLineText.endsWith("120 Games"))
        assertTrue(!allFolder.metadataLineText.contains("null"))
    }
}
