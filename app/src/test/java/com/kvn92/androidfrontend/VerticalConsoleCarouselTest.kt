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
    fun visibleSlots_shows2EachSideGlideWindowAndGuardsSmallLists() {
        assertEquals(2, VerticalCarouselMath.MAX_VISIBLE_OFFSET)

        for (count in 1..5) {
            val slots = VerticalCarouselMath.visibleSlots(visualPosition = 0f, count = count)
            val uniqueIndices = slots.map { it.index }.toSet()
            assertEquals("Expected unique slots for count=$count", slots.size, uniqueIndices.size)
            assertEquals("Expected all $count items in active window when count <= 5", count, slots.size)
        }

        val largeSlots = VerticalCarouselMath.visibleSlots(visualPosition = 10f, count = 20)
        assertEquals(5, largeSlots.size)
        assertEquals(5, largeSlots.map { it.index }.toSet().size)
        assertEquals(2, largeSlots.count { it.offset < -0.5f })
        assertEquals(2, largeSlots.count { it.offset > 0.5f })
    }

    @Test
    fun unclippedVerticalAndHorizontalFold3D_88PercentViewportSolver_18dpClearGap_parallaxAndBloom() {
        assertEquals(16f / 10f, VerticalCarouselMath.CARD_ASPECT_RATIO, 0.001f)
        assertEquals(4f / 3f, VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO, 0.001f)

        // 1. Continuous float zIndex = -abs(offset) (never rounds to integer)
        assertEquals(0f, VerticalCarouselMath.zIndexFor(0f), 0.0001f)
        assertEquals(-0.49f, VerticalCarouselMath.zIndexFor(0.49f), 0.0001f)
        assertEquals(-0.51f, VerticalCarouselMath.zIndexFor(-0.51f), 0.0001f)
        assertTrue(VerticalCarouselMath.zIndexFor(0.49f) > VerticalCarouselMath.zIndexFor(-0.51f))
        assertTrue(VerticalCarouselMath.zIndexFor(2f) > VerticalCarouselMath.zIndexFor(-3f))

        // 2. Calibrated 2.40x perspective & crisp ±55° -> ±44° 3D fold in both Vertical & Horizontal
        assertEquals(360f, VerticalCarouselMath.cameraDistancePx(150f), 0.001f)
        assertEquals(360f / 72f, VerticalCarouselMath.composeCameraDistance(150f), 0.001f)

        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(0f), 0.001f)
        assertEquals(-55f, VerticalCarouselMath.rotationXDegrees(1f), 0.01f)
        assertEquals(55f, VerticalCarouselMath.rotationXDegrees(-1f), 0.01f)
        val rotX2 = abs(VerticalCarouselMath.rotationXDegrees(2f))
        assertTrue("Expected |rotX(2)| between 44° and 55°, was $rotX2", rotX2 > 44f && rotX2 < 55f)
        assertEquals(-44f, VerticalCarouselMath.rotationXDegrees(3f), 0.01f)
        assertEquals(44f, VerticalCarouselMath.rotationXDegrees(-3f), 0.01f)

        // Dual-Screen Horizontal carousel uses the exact 90°-rotated twin 3D fold profile along rotationY
        assertEquals(0f, VerticalCarouselMath.rotationYDegrees(0f), 0.001f)
        assertEquals(-55f, VerticalCarouselMath.rotationYDegrees(-1f), 0.01f)
        assertEquals(55f, VerticalCarouselMath.rotationYDegrees(1f), 0.01f)
        assertEquals(abs(VerticalCarouselMath.rotationXDegrees(1.4f)), abs(VerticalCarouselMath.rotationYDegrees(1.4f)), 0.001f)
        assertEquals(-44f, VerticalCarouselMath.rotationYDegrees(-3f), 0.01f)
        assertEquals(44f, VerticalCarouselMath.rotationYDegrees(3f), 0.01f)

        // 3. Compact unclipped hero (1.06f) & neighbor shrink (0.64f at ±1, 0.48f at ±2) + specular sweep
        assertEquals(1.06f, VerticalCarouselMath.scale(0f), 0.001f)
        assertEquals(0.64f, VerticalCarouselMath.scale(1f), 0.001f)
        assertEquals(0.64f, VerticalCarouselMath.scale(-1f), 0.001f)
        assertEquals(0.48f, VerticalCarouselMath.scale(2f), 0.001f)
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

        // 5. Generous 18dp clear gap & collision-free cumulative bounding-box spacing in both Y and X
        val maxT = 26f
        val zSafe = 20f
        val minGap = 36f // 18dp @ 2x density
        val maxGap = 52f // 26dp @ 2x density
        assertEquals(36f, VerticalCarouselMath.progressiveGapPx(0.5f, minGap, maxGap), 0.001f)
        assertTrue(VerticalCarouselMath.progressiveGapPx(1.5f, minGap, maxGap) in 42f..47f)
        assertEquals(52f, VerticalCarouselMath.progressiveGapPx(2.5f, minGap, maxGap), 0.001f)

        // Verify 88% 3-card safe viewport span solver for both Vertical (1080px tall) and Horizontal (1920px wide)
        val solvedVerticalHeight = VerticalCarouselMath.solvePrimaryCardSpanPx(
            viewportPrimarySpanPx = 1080f,
            viewportSecondarySpanPx = 1056f,
            secondaryPerPrimaryRatio = VerticalCarouselMath.CARD_ASPECT_RATIO,
            maxPrimaryCapPx = 560f,
            minPrimaryFloorPx = 180f,
            maxThicknessPx = maxT,
            zSafetyMarginPx = zSafe,
            centerGapPx = minGap,
            outerGapPx = maxGap
        )
        val verticalThreeSpan = VerticalCarouselMath.threeCardTotalSpanPx(
            solvedVerticalHeight, maxT, zSafe, minGap, maxGap
        )
        assertTrue(
            "Expected 3 vertical cards ($verticalThreeSpan px) <= 88% of 1080px (950.4px)",
            verticalThreeSpan <= 1080f * VerticalCarouselMath.SAFE_VIEWPORT_SPAN_FRACTION + 0.5f
        )

        val solvedHorizontalWidth = VerticalCarouselMath.solvePrimaryCardSpanPx(
            viewportPrimarySpanPx = 1920f,
            viewportSecondarySpanPx = 1080f,
            secondaryPerPrimaryRatio = 1f / VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO,
            maxPrimaryCapPx = 680f,
            minPrimaryFloorPx = 220f,
            maxThicknessPx = maxT,
            zSafetyMarginPx = zSafe,
            centerGapPx = minGap,
            outerGapPx = maxGap
        )
        val horizontalThreeSpan = VerticalCarouselMath.threeCardTotalSpanPx(
            solvedHorizontalWidth, maxT, zSafe, minGap, maxGap
        )
        assertTrue(
            "Expected 3 horizontal cards ($horizontalThreeSpan px) <= 88% of 1920px (1689.6px)",
            horizontalThreeSpan <= 1920f * VerticalCarouselMath.SAFE_VIEWPORT_SPAN_FRACTION + 0.5f
        )

        for (phaseStep in 0..19) {
            val phase = phaseStep * 0.05f
            for (k in -2..1) {
                val uA = k.toFloat() - phase
                val uB = (k + 1).toFloat() - phase
                val yA = VerticalCarouselMath.cumulativeTranslationYPx(uA, solvedVerticalHeight, maxT, zSafe, minGap, maxGap)
                val yB = VerticalCarouselMath.cumulativeTranslationYPx(uB, solvedVerticalHeight, maxT, zSafe, minGap, maxGap)
                val xA = VerticalCarouselMath.cumulativeTranslationXPx(uA, solvedVerticalHeight, maxT, zSafe, minGap, maxGap)
                val xB = VerticalCarouselMath.cumulativeTranslationXPx(uB, solvedVerticalHeight, maxT, zSafe, minGap, maxGap)
                assertEquals(yA, xA, 0.0001f)
                assertEquals(yB, xB, 0.0001f)

                val forwardEdgeA = yA + VerticalCarouselMath.projectedReachDownPx(uA, solvedVerticalHeight, maxT, zSafe)
                val backwardEdgeB = yB - VerticalCarouselMath.projectedReachUpPx(uB, solvedVerticalHeight, maxT, zSafe)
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

        // 6. Zero-slice outer dissolve before screen edges (0f by |offset| = 1.55f) & minimal 1.5%/98.5% bezel feather
        assertEquals(0.00f, VerticalCarouselMath.shadeScrimAlpha(0f), 0.001f)
        assertEquals(0.36f, VerticalCarouselMath.shadeScrimAlpha(3f), 0.001f)
        assertEquals(1.00f, VerticalCarouselMath.layerAlpha(0f), 0.001f)
        assertEquals(0.88f, VerticalCarouselMath.layerAlpha(1f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.layerAlpha(1.55f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.layerAlpha(2f), 0.001f)
        assertEquals(0.015f, VerticalCarouselMath.EDGE_FADE_START_STOP, 0.001f)
        assertEquals(0.985f, VerticalCarouselMath.EDGE_FADE_END_STOP, 0.001f)

        // 7. Shadowbox inner hardware parallax & neighbor-to-center color saturation bloom
        assertEquals(0f, VerticalCarouselMath.innerParallaxOffsetPx(0f, 14f), 0.001f)
        assertEquals(-14f, VerticalCarouselMath.innerParallaxOffsetPx(1f, 14f), 0.01f)
        assertEquals(14f, VerticalCarouselMath.innerParallaxOffsetPx(-1f, 14f), 0.01f)
        assertEquals(1.0f, VerticalCarouselMath.cardSaturation(0f), 0.001f)
        assertEquals(0.50f, VerticalCarouselMath.cardSaturation(1f), 0.001f)
        assertEquals(0.50f, VerticalCarouselMath.cardSaturation(-1f), 0.001f)

        // Reduce motion flattens 3D rotation, specular sweep, slab extrusion, parallax, and desaturation
        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.rotationYDegrees(-2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.slabThicknessPx(2f, 14f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.specularEdgeAlpha(1f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.innerParallaxOffsetPx(1f, 14f, reduceMotion = true), 0.001f)
        assertEquals(1f, VerticalCarouselMath.cardSaturation(1f, reduceMotion = true), 0.001f)
    }

    @Test
    fun consoleLogosHaloFree_and_concise3SentenceCollectorSynopsesForAll55Systems() {
        for (variant in ConsoleLogoVariant.entries) {
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("nes", variant))
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("gb", variant))
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("gbc", variant))
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("snes", variant))
            assertFalse(ConsoleBundledArtwork.needsDarkInkContrastHalo("romm_switch", variant))
        }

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

        // All 55 built-in systems have concise 3-sentence (~45-word) collector synopses
        val specs = BuiltInConsoleCatalog().allSpecs()
        assertEquals(55, specs.size)
        for (spec in specs) {
            val bio = spec.info.bio.trim()
            val normalizedForSentences = bio
                .replace("Bros.", "Bros")
                .replace("vs.", "vs")
                .replace("Shodown!", "Shodown")
                .replace("Dr.", "Dr")
                .replace("Mr.", "Mr")
                .replace("Jr.", "Jr")
            val sentenceCount = normalizedForSentences.split(Regex("[.!?]+(\\s|$)")).count { it.isNotBlank() }
            val wordCount = bio.split(Regex("\\s+")).count { it.isNotBlank() }
            assertEquals(
                "Expected ${spec.info.id} synopsis to have 3 concise sentences, found $sentenceCount: $bio",
                3,
                sentenceCount
            )
            assertTrue(
                "Expected ${spec.info.id} synopsis word count in 30..62 (~45 words), was $wordCount: $bio",
                wordCount in 30..62
            )
            assertTrue(
                "Expected ${spec.info.id} synopsis length in 180..380 chars, was ${bio.length}: $bio",
                bio.length in 180..380
            )
        }

        // Stale 1-sentence Room bios, RomM placeholders, and old >345-char 4-sentence cached bios auto-upgrade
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

        val verboseCachedNds = ConsoleInfo(
            id = "nds",
            name = "Nintendo DS",
            shortName = "NDS",
            releaseYear = 2004,
            manufacturer = "Nintendo",
            bio = "Arriving in 2004 with dual ARM processors and compact flash game cards, Nintendo DS became the best-selling handheld in gaming history. Its hinged clamshell paired twin backlit LCDs, a resistive stylus touchscreen, built-in microphone, and local PictoChat wireless play. Mario Kart DS, Pokémon HeartGold, Chrono Trigger, and Ace Attorney reimagined portable genres across stacked screens. Its vertical dual-display layout feels right at home on modern clamshell handhelds.",
            gameCount = 368
        )
        assertEquals(
            BuiltInConsoleCatalog.catalogSynopsisFor("nds"),
            ConsoleDetailsCardData.fromDeckItem(LibraryDeckItem.ConsoleDeck(verboseCachedNds), isCloudCollection = false).synopsis
        )

        val rommSyncedSnes = staleSnes.copy(
            id = "romm_snes",
            gameCount = 1,
            bio = "Platform synced from your RomM server."
        )
        val rommData = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.ConsoleDeck(rommSyncedSnes),
            isCloudCollection = true
        )
        assertEquals("Nintendo  •  1990  •  1 Cloud ROM", rommData.metadataLineText)
        assertEquals(BuiltInConsoleCatalog.catalogSynopsisFor("snes"), rommData.synopsis)

        val allFolder = ConsoleDetailsCardData.fromDeckItem(
            LibraryDeckItem.BuiltInFolder(BuiltInLibraryFolderKind.ALL, gameCount = 120),
            isCloudCollection = false
        )
        assertNull(allFolder.releaseYear)
        assertNull(allFolder.statsLineText)
        assertTrue(allFolder.metadataLineText.endsWith("120 Games"))
        assertTrue((allFolder.synopsis?.length ?: 0) in 150..320)
    }

    @Test
    fun curvedArcadeWheelList_fishEyeAlphabetRail_and_railExclusive400msLetterCountBadge() {
        assertEquals(0.45f, SingleScreenListLogic.LEFT_PANE_WEIGHT, 0.0001f)
        assertEquals(0.55f, SingleScreenListLogic.RIGHT_PANE_WEIGHT, 0.0001f)
        assertEquals(0.50f, SingleScreenListLogic.TOP_ART_WEIGHT, 0.0001f)
        assertEquals(0.50f, SingleScreenListLogic.BOTTOM_METADATA_WEIGHT, 0.0001f)

        assertEquals(64, SingleScreenListLogic.UNIFORM_ROW_HEIGHT_DP)
        assertEquals(1.028f, SingleScreenListLogic.ACTIVE_ROW_POP_SCALE, 0.0001f)
        assertEquals(95L, SingleScreenListLogic.PREVIEW_DEBOUNCE_MS)
        assertEquals(400L, SingleScreenListLogic.CENTER_LETTER_HOLD_MS)

        // Single-tap boundary wrap vs held-repeat boundary stop
        assertEquals(7, SingleScreenListLogic.stepSingleColumnFocus(currentIndex = 0, totalCount = 8, delta = -1, allowWrap = true))
        assertEquals(0, SingleScreenListLogic.stepSingleColumnFocus(currentIndex = 7, totalCount = 8, delta = +1, allowWrap = true))
        assertEquals(0, SingleScreenListLogic.stepSingleColumnFocus(currentIndex = 0, totalCount = 8, delta = -1, allowWrap = false))
        assertEquals(7, SingleScreenListLogic.stepSingleColumnFocus(currentIndex = 7, totalCount = 8, delta = +1, allowWrap = false))
        assertTrue(SingleScreenListLogic.isBoundaryWrapStep(previousIndex = 0, currentIndex = 7, totalCount = 8))
        assertTrue(SingleScreenListLogic.isBoundaryWrapStep(previousIndex = 7, currentIndex = 0, totalCount = 8))
        assertFalse(SingleScreenListLogic.isBoundaryWrapStep(previousIndex = 2, currentIndex = 3, totalCount = 8))

        // Left-bowing '(' C-curve wheel geometry & short-list attenuation
        assertTrue(SingleScreenListLogic.wheelCurveStrength(3) < SingleScreenListLogic.wheelCurveStrength(10))
        assertEquals(-6.0f, SingleScreenListLogic.wheelArcOffsetDp(normalizedY = 0f, isSelected = true, isRailFocused = false), 0.001f)
        assertEquals(-2.5f, SingleScreenListLogic.wheelArcOffsetDp(normalizedY = 0f, isSelected = true, isRailFocused = true), 0.001f)
        assertEquals(22.0f, SingleScreenListLogic.wheelArcOffsetDp(normalizedY = 1f, isSelected = false, isRailFocused = false), 0.001f)
        assertEquals(22.0f, SingleScreenListLogic.wheelArcOffsetDp(normalizedY = -1f, isSelected = false, isRailFocused = false), 0.001f)
        assertTrue(SingleScreenListLogic.wheelRowScale(0f, isSelected = true, isRailFocused = false) > 1.02f)
        assertTrue(SingleScreenListLogic.wheelRowScale(1f, isSelected = false, isRailFocused = false) < 0.93f)
        assertTrue(SingleScreenListLogic.wheelRowAlpha(1f, isSelected = false) < 0.55f)
        assertEquals(6.5f, SingleScreenListLogic.wheelVelocityTiltDegrees(30f), 0.001f)
        assertEquals(-6.5f, SingleScreenListLogic.wheelVelocityTiltDegrees(-30f), 0.001f)

        // Rail-exclusive center letter + game count badge & optional non-default sort/filter chip
        assertFalse(SingleScreenListLogic.shouldTriggerCenterLetterBadge(isRailFocused = false, isRailTouchScrub = false))
        assertTrue(SingleScreenListLogic.shouldTriggerCenterLetterBadge(isRailFocused = true, isRailTouchScrub = false))
        assertTrue(SingleScreenListLogic.shouldTriggerCenterLetterBadge(isRailFocused = false, isRailTouchScrub = true))
        assertEquals("1 Game", SingleScreenListLogic.formatCenterBadgeCount(1))
        assertEquals("42 Games", SingleScreenListLogic.formatCenterBadgeCount(42))
        assertFalse(SingleScreenListLogic.shouldShowSortFilterChip(isDefaultSort = true, isDefaultFilter = true))
        assertTrue(SingleScreenListLogic.shouldShowSortFilterChip(isDefaultSort = false, isDefaultFilter = true))
        assertTrue(SingleScreenListLogic.shouldShowSortFilterChip(isDefaultSort = true, isDefaultFilter = false))
        assertEquals("NDS", SingleScreenListLogic.resolveConsoleShortPill("romm_nds"))
        assertEquals("PS1", SingleScreenListLogic.resolveConsoleShortPill("psx"))

        // Touch row tap rules
        assertEquals(SplitRowTapOutcome.PREVIEW, SingleScreenListLogic.resolveTouchRowTap(selectedIndex = 0, tappedIndex = 2, isBatchMode = false))
        assertEquals(SplitRowTapOutcome.ACTIVATE, SingleScreenListLogic.resolveTouchRowTap(selectedIndex = 2, tappedIndex = 2, isBatchMode = false))
        assertEquals(SplitRowTapOutcome.TOGGLE_BATCH, SingleScreenListLogic.resolveTouchRowTap(selectedIndex = 2, tappedIndex = 2, isBatchMode = true))

        // Alphabet rail per-letter counts & fish-eye wave magnification
        val eightTitles = listOf("ActRaiser", "Chrono Trigger", "Contra III", "Donkey Kong Country", "EarthBound", "F-Zero", "Super Metroid", "Zelda")
        val railState = AlphabetIndex.buildState(
            titles = eightTitles,
            focusedIndex = 1,
            itemsPerPage = 6,
            isAlphabeticalSort = true,
            isBarFocused = true
        )
        assertTrue(railState.visible)
        assertTrue(railState.isFocused)
        assertEquals('C', railState.activeBucket)
        assertEquals(2, railState.countByBucket['C'])
        assertEquals(1, railState.countByBucket['A'])
        val updatedRail = AlphabetIndex.withUpdatedFocus(railState, focusedTitle = "ActRaiser", focusedIndex = 0, totalCount = eightTitles.size)
        assertEquals(2, updatedRail.countByBucket['C'])

        assertEquals(1.0f, AlphabetIndex.fishEyeScale(0, isHighlighted = false), 0.001f)
        assertEquals(1.36f, AlphabetIndex.fishEyeScale(0, isHighlighted = true), 0.001f)
        assertEquals(1.18f, AlphabetIndex.fishEyeScale(1, isHighlighted = true), 0.001f)
        assertEquals(1.06f, AlphabetIndex.fishEyeScale(2, isHighlighted = true), 0.001f)
        assertEquals(1.00f, AlphabetIndex.fishEyeScale(3, isHighlighted = true), 0.001f)
        assertEquals(-3.5f, AlphabetIndex.fishEyeShiftDp(0, isHighlighted = true), 0.001f)
        assertEquals(-1.8f, AlphabetIndex.fishEyeShiftDp(1, isHighlighted = true), 0.001f)
        assertEquals(0.0f, AlphabetIndex.fishEyeShiftDp(3, isHighlighted = true), 0.001f)
    }
}
