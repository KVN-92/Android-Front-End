package com.kvn92.androidfrontend

import androidx.compose.ui.graphics.Color
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.data.model.BuiltInLibraryFolderKind
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.ConsoleLogoVariant
import com.kvn92.androidfrontend.data.model.LibraryDeckItem
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.ui.components.ConsoleBundledArtwork
import com.kvn92.androidfrontend.ui.components.ConsoleDetailsCardData
import com.kvn92.androidfrontend.ui.components.SingleScreenListLogic
import com.kvn92.androidfrontend.ui.components.SplitRowTapOutcome
import com.kvn92.androidfrontend.ui.components.VerticalCarouselMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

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
    fun visibleSlots_shows3EachSideGlideWindowAndGuardsSmallLists() {
        assertEquals(3, VerticalCarouselMath.MAX_VISIBLE_OFFSET)

        for (count in 1..7) {
            val slots = VerticalCarouselMath.visibleSlots(visualPosition = 0f, count = count)
            val uniqueIndices = slots.map { it.index }.toSet()
            assertEquals("Expected unique slots for count=$count", slots.size, uniqueIndices.size)
            assertEquals("Expected all $count items in active window when count <= 7", count, slots.size)
        }

        val largeSlots = VerticalCarouselMath.visibleSlots(visualPosition = 10f, count = 20)
        assertEquals(7, largeSlots.size)
        assertEquals(7, largeSlots.map { it.index }.toSet().size)
        assertEquals(3, largeSlots.count { it.offset < -0.5f })
        assertEquals(3, largeSlots.count { it.offset > 0.5f })
    }

    @Test
    fun unifiedVerticalAndHorizontalFold3D_collisionFreeCumulativeSpacing_and_1PerSideFraming() {
        assertEquals(16f / 10f, VerticalCarouselMath.CARD_ASPECT_RATIO, 0.001f)
        assertEquals(4f / 3f, VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO, 0.001f)

        // 1. Continuous float zIndex = -abs(offset) (never rounds to integer)
        assertEquals(0f, VerticalCarouselMath.zIndexFor(0f), 0.0001f)
        assertEquals(-0.49f, VerticalCarouselMath.zIndexFor(0.49f), 0.0001f)
        assertEquals(-0.51f, VerticalCarouselMath.zIndexFor(-0.51f), 0.0001f)
        assertTrue(VerticalCarouselMath.zIndexFor(0.49f) > VerticalCarouselMath.zIndexFor(-0.51f))
        assertTrue(VerticalCarouselMath.zIndexFor(2f) > VerticalCarouselMath.zIndexFor(-3f))

        // 2. Tight perspective (~2.08f * primaryCardSpan) & identical ±68° -> ±49° 3D fold in Vertical & Horizontal
        assertEquals(312f, VerticalCarouselMath.cameraDistancePx(150f), 0.001f)
        assertEquals(312f / 72f, VerticalCarouselMath.composeCameraDistance(150f), 0.001f)

        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(0f), 0.001f)
        assertEquals(-68f, VerticalCarouselMath.rotationXDegrees(1f), 0.01f)
        assertEquals(68f, VerticalCarouselMath.rotationXDegrees(-1f), 0.01f)
        val rotX2 = abs(VerticalCarouselMath.rotationXDegrees(2f))
        assertTrue("Expected |rotX(2)| between 49° and 68°, was $rotX2", rotX2 > 49f && rotX2 < 68f)
        assertEquals(-49f, VerticalCarouselMath.rotationXDegrees(3f), 0.01f)
        assertEquals(49f, VerticalCarouselMath.rotationXDegrees(-3f), 0.01f)

        // Dual-Screen Horizontal carousel uses the exact 90°-rotated twin 3D fold profile along rotationY
        assertEquals(0f, VerticalCarouselMath.rotationYDegrees(0f), 0.001f)
        assertEquals(-68f, VerticalCarouselMath.rotationYDegrees(-1f), 0.01f)
        assertEquals(68f, VerticalCarouselMath.rotationYDegrees(1f), 0.01f)
        assertEquals(abs(VerticalCarouselMath.rotationXDegrees(1.6f)), abs(VerticalCarouselMath.rotationYDegrees(1.6f)), 0.001f)
        assertEquals(-49f, VerticalCarouselMath.rotationYDegrees(-3f), 0.01f)
        assertEquals(49f, VerticalCarouselMath.rotationYDegrees(3f), 0.01f)

        // 3. Large hero pop (1.12f) & decisive out-of-focus shrink (0.68f at ±1, 0.52f at ±2) + specular sweep
        assertEquals(1.12f, VerticalCarouselMath.scale(0f), 0.001f)
        assertEquals(0.68f, VerticalCarouselMath.scale(1f), 0.001f)
        assertEquals(0.68f, VerticalCarouselMath.scale(-1f), 0.001f)
        assertEquals(0.52f, VerticalCarouselMath.scale(2f), 0.001f)
        assertTrue(VerticalCarouselMath.specularEdgeAlpha(0.75f) > VerticalCarouselMath.specularEdgeAlpha(0f))
        assertTrue(VerticalCarouselMath.specularSweepFraction(0.8f) > 0.5f)
        assertTrue(VerticalCarouselMath.specularSweepFraction(-0.8f) < 0.5f)

        // 4. Heavy exponential ease-out settle (0.115f per 60Hz frame, snap at 0.0004f, zero overshoot)
        val step1 = VerticalCarouselMath.stepExponentialSettle(currentPos = 0f, targetPos = 1f, dtFrames = 1f)
        assertEquals(0.115f, step1, 0.0001f)
        assertEquals(1f, VerticalCarouselMath.stepExponentialSettle(currentPos = 0.9997f, targetPos = 1f, dtFrames = 1f), 0.0001f)
        var simPos = 0f
        repeat(140) {
            simPos = VerticalCarouselMath.stepExponentialSettle(simPos, 3f, dtFrames = 1f)
            assertTrue("Exponential settle must never overshoot target 3f (was $simPos)", simPos <= 3f)
        }
        assertEquals(3f, simPos, 0.0001f)

        // 5. Collision-free cumulative bounding-box spacing in both Y (Vertical) and X (Horizontal)
        val cardSpan = 140f
        val maxT = 14f
        val zSafe = 10f
        val minGap = 8f
        val maxGap = 24f
        assertEquals(8f, VerticalCarouselMath.progressiveGapPx(0.5f, minGap, maxGap), 0.001f)
        assertTrue(VerticalCarouselMath.progressiveGapPx(1.5f, minGap, maxGap) in 14f..19f)
        assertEquals(24f, VerticalCarouselMath.progressiveGapPx(2.5f, minGap, maxGap), 0.001f)

        for (phaseStep in 0..19) {
            val phase = phaseStep * 0.05f
            for (k in -2..1) {
                val uA = k.toFloat() - phase
                val uB = (k + 1).toFloat() - phase
                val yA = VerticalCarouselMath.cumulativeTranslationYPx(uA, cardSpan, maxT, zSafe, minGap, maxGap)
                val yB = VerticalCarouselMath.cumulativeTranslationYPx(uB, cardSpan, maxT, zSafe, minGap, maxGap)
                val xA = VerticalCarouselMath.cumulativeTranslationXPx(uA, cardSpan, maxT, zSafe, minGap, maxGap)
                val xB = VerticalCarouselMath.cumulativeTranslationXPx(uB, cardSpan, maxT, zSafe, minGap, maxGap)
                assertEquals(yA, xA, 0.0001f)
                assertEquals(yB, xB, 0.0001f)

                val forwardEdgeA = yA + VerticalCarouselMath.projectedReachDownPx(uA, cardSpan, maxT, zSafe)
                val backwardEdgeB = yB - VerticalCarouselMath.projectedReachUpPx(uB, cardSpan, maxT, zSafe)
                val clearGap = backwardEdgeB - forwardEdgeA
                val expectedGap = VerticalCarouselMath.progressiveGapPx(abs(uA + 0.5f), minGap, maxGap)
                assertEquals(
                    "Expected collision-free clear gap at phase=$phase between $uA and $uB",
                    expectedGap,
                    clearGap,
                    0.02f
                )
            }
        }
        val yPos1 = VerticalCarouselMath.cumulativeTranslationYPx(1f, cardSpan, maxT, zSafe, minGap, maxGap)
        assertEquals(-yPos1, VerticalCarouselMath.cumulativeTranslationYPx(-1f, cardSpan, maxT, zSafe, minGap, maxGap), 0.001f)

        // 6. Clean 1-per-side visibility at rest: ±1 at 0.88f alpha, ±2 dissolved cleanly to 0f (zero cut-off), 6%/94% soft edge fade
        assertEquals(0.00f, VerticalCarouselMath.shadeScrimAlpha(0f), 0.001f)
        assertEquals(0.38f, VerticalCarouselMath.shadeScrimAlpha(3f), 0.001f)
        assertEquals(1.00f, VerticalCarouselMath.layerAlpha(0f), 0.001f)
        assertEquals(0.88f, VerticalCarouselMath.layerAlpha(1f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.layerAlpha(1.95f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.layerAlpha(2f), 0.001f)
        assertEquals(0.06f, VerticalCarouselMath.EDGE_FADE_START_STOP, 0.001f)
        assertEquals(0.94f, VerticalCarouselMath.EDGE_FADE_END_STOP, 0.001f)

        // Reduce motion flattens 3D rotation, specular sweep, and slab extrusion
        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.rotationYDegrees(-2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.slabThicknessPx(2f, 14f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.specularEdgeAlpha(1f, reduceMotion = true), 0.001f)
    }

    @Test
    fun consoleLogoHalosRemovedEverywhere_darkInkPixelLift_and_richCollectorSynopsesForAll55Systems() {
        // 1. All background lighting halos behind console logos are permanently disabled everywhere
        for (variant in ConsoleLogoVariant.entries) {
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("nes", variant))
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("gb", variant))
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("gbc", variant))
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("snes", variant))
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("romm_switch", variant))
        }

        // 2. Dark-ink Colored wordmarks get pixel-level brightness/saturation lift; Stealth Black uses dark graphite tint
        assertTrue(ConsoleBundledArtwork.needsDarkInkPixelLift("gb", ConsoleLogoVariant.COLORED))
        assertTrue(ConsoleBundledArtwork.needsDarkInkPixelLift("gbc", ConsoleLogoVariant.COLORED))
        assertTrue(ConsoleBundledArtwork.needsDarkInkPixelLift("3do", ConsoleLogoVariant.COLORED))
        assertTrue(ConsoleBundledArtwork.needsDarkInkPixelLift("c64", ConsoleLogoVariant.COLORED))
        assertTrue(ConsoleBundledArtwork.needsDarkInkPixelLift("romm_switch", ConsoleLogoVariant.COLORED))
        assertFalse(ConsoleBundledArtwork.needsDarkInkPixelLift("nes", ConsoleLogoVariant.COLORED))
        assertFalse(ConsoleBundledArtwork.needsDarkInkPixelLift("psx", ConsoleLogoVariant.COLORED))
        assertFalse(ConsoleBundledArtwork.needsDarkInkPixelLift("gb", ConsoleLogoVariant.WHITE))
        assertFalse(ConsoleBundledArtwork.needsDarkInkPixelLift("gb", ConsoleLogoVariant.BLACK))

        assertEquals(Color(0xFF2A2E39), ConsoleBundledArtwork.STEALTH_GRAPHITE_LOGO_TINT)
        assertNotNull(
            ConsoleBundledArtwork.resolveLogoColorFilter(
                variant = ConsoleLogoVariant.BLACK,
                isFolderWordmark = false,
                hasCustomLogo = false,
                accent = Color.Cyan,
                consoleId = "nes"
            )
        )
        assertNotNull(
            ConsoleBundledArtwork.resolveLogoColorFilter(
                variant = ConsoleLogoVariant.COLORED,
                isFolderWordmark = false,
                hasCustomLogo = false,
                accent = Color.Cyan,
                consoleId = "gbc"
            )
        )
        assertNull(
            ConsoleBundledArtwork.resolveLogoColorFilter(
                variant = ConsoleLogoVariant.COLORED,
                isFolderWordmark = false,
                hasCustomLogo = false,
                accent = Color.Cyan,
                consoleId = "psx"
            )
        )

        // 3. All 55 built-in systems have rich 3-to-4 sentence collector synopses
        val specs = BuiltInConsoleCatalog().allSpecs()
        assertEquals(55, specs.size)
        for (spec in specs) {
            val bio = spec.info.bio.trim()
            val sentenceCount = bio.split(Regex("[.!?]+(\\s|$)")).count { it.isNotBlank() }
            assertTrue(
                "Expected ${spec.info.id} synopsis to be >= 220 chars, was ${bio.length}: $bio",
                bio.length >= 220
            )
            assertTrue(
                "Expected ${spec.info.id} synopsis to contain 3-5 sentences, found $sentenceCount: $bio",
                sentenceCount in 3..5
            )
        }

        // 4. Stale 1-sentence Room bios & generic RomM placeholders auto-upgrade to rich catalog synopses
        val staleSnes = ConsoleInfo(
            id = "snes",
            name = "Super Nintendo",
            shortName = "SNES",
            releaseYear = 1990,
            manufacturer = "Nintendo",
            bio = "16-bit icon with Mode 7 scaling and timeless RPGs.",
            gameCount = 42
        )
        val localData = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.ConsoleDeck(staleSnes),
            isCloudCollection = false
        ).copy(
            defaultEmulatorLabel = "RetroArch (Snes9x)",
            totalPlayTimeMinutes = 135
        )
        assertEquals("Super Nintendo", localData.title)
        assertEquals("Nintendo  •  1990  •  42 Games", localData.metadataLineText)
        assertEquals("Emulator: RetroArch (Snes9x)  •  2h 15m Played", localData.statsLineText)
        assertEquals(BuiltInConsoleCatalog.catalogSynopsisFor("snes"), localData.synopsis)

        val rommSyncedSnes = staleSnes.copy(
            id = "romm_snes",
            gameCount = 1,
            bio = "Platform synced from your RomM server."
        )
        val rommData = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.ConsoleDeck(rommSyncedSnes),
            isCloudCollection = true
        ).copy(
            serverHostLabel = "romm.home.arpa:8080",
            installedCount = 3,
            defaultEmulatorLabel = "Snes9x EX+"
        )
        assertEquals("Nintendo  •  1990  •  1 Cloud ROM", rommData.metadataLineText)
        assertEquals("romm.home.arpa:8080  •  3 On Device  •  Emulator: Snes9x EX+", rommData.statsLineText)
        assertEquals(BuiltInConsoleCatalog.catalogSynopsisFor("snes"), rommData.synopsis)

        val allFolder = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.ALL, gameCount = 120),
            isCloudCollection = false
        )
        assertNull(allFolder.releaseYear)
        assertNull(allFolder.statsLineText)
        assertTrue(allFolder.metadataLineText.endsWith("120 Games"))
        assertFalse(allFolder.metadataLineText.contains("null"))
        assertTrue((allFolder.synopsis?.length ?: 0) >= 140)
    }

    @Test
    fun splitGamesList45_55_locked50_50LeftPane_brightAlphabetRail_and_500msCenterLetterBadge() {
        assertEquals(0.45f, SingleScreenListLogic.LEFT_PANE_WEIGHT, 0.0001f)
        assertEquals(0.55f, SingleScreenListLogic.RIGHT_PANE_WEIGHT, 0.0001f)
        assertEquals(1.0f, SingleScreenListLogic.LEFT_PANE_WEIGHT + SingleScreenListLogic.RIGHT_PANE_WEIGHT, 0.0001f)

        assertEquals(0.50f, SingleScreenListLogic.TOP_ART_WEIGHT, 0.0001f)
        assertEquals(0.50f, SingleScreenListLogic.BOTTOM_METADATA_WEIGHT, 0.0001f)
        assertEquals(1.0f, SingleScreenListLogic.TOP_ART_WEIGHT + SingleScreenListLogic.BOTTOM_METADATA_WEIGHT, 0.0001f)

        assertEquals(1.018f, SingleScreenListLogic.ACTIVE_ROW_POP_SCALE, 0.0001f)
        assertEquals(0.90f, SingleScreenListLogic.RESTING_ALPHABET_RAIL_ALPHA, 0.0001f)
        assertEquals(500L, SingleScreenListLogic.CENTER_LETTER_HOLD_MS)

        // Touch row tap & single-column focus rules preserved
        assertEquals(SplitRowTapOutcome.PREVIEW, SingleScreenListLogic.resolveTouchRowTap(selectedIndex = 0, tappedIndex = 2, isBatchMode = false))
        assertEquals(SplitRowTapOutcome.ACTIVATE, SingleScreenListLogic.resolveTouchRowTap(selectedIndex = 2, tappedIndex = 2, isBatchMode = false))
        assertEquals(SplitRowTapOutcome.TOGGLE_BATCH, SingleScreenListLogic.resolveTouchRowTap(selectedIndex = 2, tappedIndex = 2, isBatchMode = true))

        // Single-Screen 6-row viewport threshold activates Alphabet Rail for 7+ alphabetically sorted games
        val eightTitles = listOf("ActRaiser", "Chrono Trigger", "Contra III", "Donkey Kong Country", "EarthBound", "F-Zero", "Super Metroid", "Zelda")
        val railAtRest = AlphabetIndex.buildState(
            titles = eightTitles,
            focusedIndex = 1,
            itemsPerPage = 6,
            isAlphabeticalSort = true,
            isBarFocused = false
        )
        assertTrue(railAtRest.visible)
        assertTrue(railAtRest.showLetters)
        assertFalse(railAtRest.isFocused)
        assertEquals('C', railAtRest.activeBucket)

        val railFocusedViaDpadRight = AlphabetIndex.buildState(
            titles = eightTitles,
            focusedIndex = 1,
            itemsPerPage = 6,
            isAlphabeticalSort = true,
            isBarFocused = true
        )
        assertTrue(railFocusedViaDpadRight.isFocused)
        assertEquals('D' to 3, AlphabetIndex.nextAvailableBucketIndex(railFocusedViaDpadRight.firstIndexByBucket, 'C', forward = true))
    }
}
