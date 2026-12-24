package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.input.NavigationAccelerationCurve
import com.kvn92.androidfrontend.core.system.LibraryQueryEngine
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.LibrarySortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationAndAlphabetBarTest {

    @Test
    fun dpadAccelerationRampsSmoothlyThroughThreeStages() {
        assertEquals(300L, NavigationAccelerationCurve.computeDirectionalInitialDelayMs(isAnalogStick = false))

        val stage2Start = NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
            elapsedHoldMs = 300L,
            isAnalogStick = false
        )
        val stage2Mid = NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
            elapsedHoldMs = 750L,
            isAnalogStick = false
        )
        val stage2End = NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
            elapsedHoldMs = 1199L,
            isAnalogStick = false
        )
        val stage3Glide = NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
            elapsedHoldMs = 1200L,
            isAnalogStick = false
        )
        val stage3Sustained = NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
            elapsedHoldMs = 2500L,
            isAnalogStick = false
        )

        assertEquals(165L, stage2Start)
        assertTrue("Expected stage2Mid ($stage2Mid) between 85 and 165", stage2Mid in 86L..164L)
        assertTrue("Expected monotonic ramp down", stage2Start > stage2Mid && stage2Mid > stage2End)
        assertEquals(55L, stage3Glide)
        assertEquals(55L, stage3Sustained)
    }

    @Test
    fun analogStickTiltScalesSpeedAndCapsGentleTilt() {
        val gentleInitial = NavigationAccelerationCurve.computeDirectionalInitialDelayMs(
            isAnalogStick = true,
            deflection = 0.56f
        )
        val fullInitial = NavigationAccelerationCurve.computeDirectionalInitialDelayMs(
            isAnalogStick = true,
            deflection = 1.0f
        )
        assertTrue("Gentle tilt should wait longer initially", gentleInitial > 300L)
        assertTrue("Full tilt should start faster than D-pad", fullInitial < 300L)

        val gentleGlide = NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
            elapsedHoldMs = 1600L,
            isAnalogStick = true,
            deflection = 0.56f
        )
        val fullGlide = NavigationAccelerationCurve.computeDirectionalRepeatDelayMs(
            elapsedHoldMs = 1600L,
            isAnalogStick = true,
            deflection = 1.0f
        )
        assertTrue("Gentle tilt should remain calm (>= 115ms)", gentleGlide >= 115L)
        assertEquals(48L, fullGlide)
    }

    @Test
    fun triggerAccelerationRampsSmoothlyToFastLetterJump() {
        assertEquals(320L, NavigationAccelerationCurve.TRIGGER_INITIAL_DELAY_MS)
        val start = NavigationAccelerationCurve.computeTriggerRepeatDelayMs(320L)
        val mid = NavigationAccelerationCurve.computeTriggerRepeatDelayMs(760L)
        val glide = NavigationAccelerationCurve.computeTriggerRepeatDelayMs(1200L)

        assertEquals(145L, start)
        assertTrue("Expected mid trigger delay ($mid) between 85 and 145", mid in 86L..144L)
        assertEquals(70L, glide)
    }

    @Test
    fun alphabetIndexIgnoresLeadingTheAndGroupsNonLettersUnderHash() {
        assertEquals("Legend of Zelda", AlphabetIndex.stripLeadingThe("The Legend of Zelda"))
        assertEquals("Witcher", AlphabetIndex.stripLeadingThe("THE   Witcher"))
        assertEquals("The", AlphabetIndex.stripLeadingThe("The"))
        assertEquals("Theatre", AlphabetIndex.stripLeadingThe("Theatre"))

        assertEquals('L', AlphabetIndex.bucketForTitle("The Legend of Zelda"))
        assertEquals('T', AlphabetIndex.bucketForTitle("The"))
        assertEquals('T', AlphabetIndex.bucketForTitle("Theatre"))
        assertEquals('#', AlphabetIndex.bucketForTitle("007 GoldenEye"))
        assertEquals('#', AlphabetIndex.bucketForTitle("[BIOS] PlayStation"))
        assertEquals('E', AlphabetIndex.bucketForTitle("Élixir"))

        val games = listOf(
            GameItem(id = "1", consoleId = "snes", title = "Metroid"),
            GameItem(id = "2", consoleId = "snes", title = "The Legend of Zelda"),
            GameItem(id = "3", consoleId = "snes", title = "Kirby"),
            GameItem(id = "4", consoleId = "snes", title = "007 Agent Under Fire")
        )
        val sortedTitles = LibraryQueryEngine
            .applySortAndFilter(games, LibrarySortOption.TITLE_ASC, LibraryFilterOption.ALL)
            .map { it.displayTitle }
        assertEquals(
            listOf("007 Agent Under Fire", "Kirby", "The Legend of Zelda", "Metroid"),
            sortedTitles
        )
    }

    @Test
    fun alphabetBarStateRespectsPageThresholdAndNonAlphabeticalSort() {
        val twelveTitles = (1..12).map { "Game $it" }
        assertFalse(
            AlphabetIndex.buildState(
                titles = twelveTitles,
                focusedIndex = 0,
                itemsPerPage = 12,
                isAlphabeticalSort = true,
                isBarFocused = true
            ).visible
        )

        val thirteenTitles = listOf(
            "007", "Alpha", "Beta", "Delta", "Echo", "Foxtrot",
            "Golf", "Hotel", "The Legend of Zelda", "Mario", "Nights", "Oscar", "Zeta"
        )
        val alphaState = AlphabetIndex.buildState(
            titles = thirteenTitles,
            focusedIndex = 8,
            itemsPerPage = 12,
            isAlphabeticalSort = true,
            isBarFocused = true
        )
        assertTrue(alphaState.visible)
        assertTrue(alphaState.showLetters)
        assertTrue(alphaState.isFocused)
        assertEquals('L', alphaState.activeBucket)
        assertEquals(8, alphaState.firstIndexByBucket['L'])

        val nonAlphaState = AlphabetIndex.buildState(
            titles = thirteenTitles,
            focusedIndex = 6,
            itemsPerPage = 12,
            isAlphabeticalSort = false,
            isBarFocused = true
        )
        assertTrue(nonAlphaState.visible)
        assertFalse(nonAlphaState.showLetters)
        assertFalse(nonAlphaState.isFocused)
        assertEquals(0.5f, nonAlphaState.scrollProgress, 0.01f)
    }

    @Test
    fun nextAvailableBucketAndTouchScrubSkipEmptyLettersWithoutWrapping() {
        val map = linkedMapOf(
            '#' to 0,
            'A' to 2,
            'D' to 5,
            'M' to 10
        )

        assertEquals('D' to 5, AlphabetIndex.nextAvailableBucketIndex(map, 'A', forward = true))
        assertNull(AlphabetIndex.nextAvailableBucketIndex(map, 'M', forward = true))
        assertEquals('D' to 5, AlphabetIndex.nextAvailableBucketIndex(map, 'M', forward = false))
        assertNull(AlphabetIndex.nextAvailableBucketIndex(map, '#', forward = false))

        // Touching near 'C' (index 3 of 27 -> ~0.13) snaps cleanly to 'D' (index 4).
        assertEquals('D' to 5, AlphabetIndex.resolveTouchBucket(fractionY = 3.2f / 27f, firstIndexByBucket = map))
        // Touching near 'Z' snaps to nearest owned bucket 'M'.
        assertEquals('M' to 10, AlphabetIndex.resolveTouchBucket(fractionY = 0.98f, firstIndexByBucket = map))
    }
}
