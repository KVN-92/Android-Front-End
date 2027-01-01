package com.kvn92.arcds

import androidx.compose.ui.graphics.Color
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.data.model.AlphabetIndex
import com.kvn92.arcds.data.model.BuiltInLibraryFolderKind
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.ui.components.BoxArtFitMath
import com.kvn92.arcds.ui.components.CarouselKinematicsState
import com.kvn92.arcds.ui.components.ConsoleBundledArtwork
import com.kvn92.arcds.ui.components.ConsoleDetailsCardData
import com.kvn92.arcds.ui.components.ConsoleDetailsTransitionLogic
import com.kvn92.arcds.ui.components.ConsoleLogoAspectCache
import com.kvn92.arcds.ui.components.SingleScreenListLogic
import com.kvn92.arcds.ui.components.SplitRowTapOutcome
import com.kvn92.arcds.ui.components.VerticalCarouselMath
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
    fun visibleSlots_shows4EachSide9CardConvexCarouselAtRest_andGuardsSmallCatalogsWithoutDuplicates() {
        assertEquals(5, VerticalCarouselMath.MAX_VISIBLE_OFFSET)

        // Small catalogs (1..9, including 1..3) emit ONLY unique consoles with open space (never duplicates)
        for (count in 1..9) {
            val slots = VerticalCarouselMath.visibleSlots(visualPosition = 0f, count = count)
            val uniqueIndices = slots.map { it.index }.toSet()
            assertEquals("Expected unique slots for count=$count", slots.size, uniqueIndices.size)
            assertEquals("Expected all $count unique items in active window when count <= 9", count, slots.size)
        }

        // At integer rest, 4.88f cutoff emits exact 9 resting cards: -4, -3, -2, -1, 0, +1, +2, +3, +4 (4 per side)
        val restingSlots = VerticalCarouselMath.visibleSlots(visualPosition = 10f, count = 20)
        assertEquals(9, restingSlots.size)
        assertEquals(9, restingSlots.map { it.index }.toSet().size)
        assertEquals(4, restingSlots.count { it.offset < -0.5f })
        assertEquals(4, restingSlots.count { it.offset > 0.5f })

        // Mid-scroll fractional position smoothly includes the incoming/outgoing 5th transition card behind ±4
        val midScrollSlots = VerticalCarouselMath.visibleSlots(visualPosition = 10.25f, count = 20)
        assertEquals(10, midScrollSlots.size)
        assertEquals(10, midScrollSlots.map { it.index }.toSet().size)
    }

    @Test
    fun overlapping9Card3DBoxSlabCarousel_132xHero068xNeighbors_28To48Tilt_10dpCorners_16dpBoxSlab_and18To20PercentOverlap() {
        // 1. Unified 4:3 aspect ratio & tighter 10.dp hardware-slab corners across Horizontal and Vertical modes
        assertEquals(4f / 3f, VerticalCarouselMath.CARD_ASPECT_RATIO, 0.001f)
        assertEquals(4f / 3f, VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO, 0.001f)
        assertEquals(10f, VerticalCarouselMath.CARD_CORNER_RADIUS_DP, 0.001f)

        // Continuous float zIndex = -abs(offset) guarantees outer tucked slabs draw strictly behind inner cards
        assertEquals(0f, VerticalCarouselMath.zIndexFor(0f), 0.0001f)
        assertTrue(VerticalCarouselMath.zIndexFor(0.49f) > VerticalCarouselMath.zIndexFor(-0.51f))
        assertTrue(VerticalCarouselMath.zIndexFor(1f) > VerticalCarouselMath.zIndexFor(2f))
        assertTrue(VerticalCarouselMath.zIndexFor(2f) > VerticalCarouselMath.zIndexFor(-3f))
        assertTrue(VerticalCarouselMath.zIndexFor(3f) > VerticalCarouselMath.zIndexFor(4f))

        // 2. Locked front-on camera (18f * density) & inner-edge TransformOrigin pivots inside padded container
        assertEquals(36f, VerticalCarouselMath.composeCameraDistance(2f), 0.001f)
        val leftInnerPivot = VerticalCarouselMath.innerEdgePivotFraction(offset = 1f, cardSpanPx = 240f, bleedPx = 80f)
        val rightInnerPivot = VerticalCarouselMath.innerEdgePivotFraction(offset = -1f, cardSpanPx = 240f, bleedPx = 80f)
        assertEquals(80f / 400f, leftInnerPivot, 0.0001f)
        assertEquals(320f / 400f, rightInnerPivot, 0.0001f)
        assertEquals(0.5f, VerticalCarouselMath.innerEdgePivotFraction(offset = 0f, cardSpanPx = 240f, bleedPx = 80f), 0.0001f)

        // 3. Crisp 32° to 48° inward CoverFlow-style 3D tilt progression (0° -> 32° -> 38° -> 44° -> 48°)
        // Vertical: bottom cards (+offset) tilt top-inward (+angle); top cards (-offset) tilt bottom-inward (-angle)
        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(0f), 0.001f)
        assertEquals(32f, VerticalCarouselMath.rotationXDegrees(1f), 0.01f)
        assertEquals(-32f, VerticalCarouselMath.rotationXDegrees(-1f), 0.01f)
        assertEquals(38f, VerticalCarouselMath.rotationXDegrees(2f), 0.01f)
        assertEquals(-38f, VerticalCarouselMath.rotationXDegrees(-2f), 0.01f)
        assertEquals(44f, VerticalCarouselMath.rotationXDegrees(3f), 0.01f)
        assertEquals(-44f, VerticalCarouselMath.rotationXDegrees(-3f), 0.01f)
        assertEquals(48f, VerticalCarouselMath.rotationXDegrees(4f), 0.01f)
        assertEquals(-48f, VerticalCarouselMath.rotationXDegrees(-4f), 0.01f)

        // Horizontal: left cards (-offset) rotate inward (+angle); right cards (+offset) rotate inward (-angle)
        assertEquals(0f, VerticalCarouselMath.rotationYDegrees(0f), 0.001f)
        assertEquals(32f, VerticalCarouselMath.rotationYDegrees(-1f), 0.01f)
        assertEquals(-32f, VerticalCarouselMath.rotationYDegrees(1f), 0.01f)
        assertEquals(38f, VerticalCarouselMath.rotationYDegrees(-2f), 0.01f)
        assertEquals(-38f, VerticalCarouselMath.rotationYDegrees(2f), 0.01f)
        assertEquals(44f, VerticalCarouselMath.rotationYDegrees(-3f), 0.01f)
        assertEquals(-44f, VerticalCarouselMath.rotationYDegrees(3f), 0.01f)
        assertEquals(48f, VerticalCarouselMath.rotationYDegrees(-4f), 0.01f)
        assertEquals(-48f, VerticalCarouselMath.rotationYDegrees(4f), 0.01f)
        assertEquals(abs(VerticalCarouselMath.rotationXDegrees(2.4f)), abs(VerticalCarouselMath.rotationYDegrees(2.4f)), 0.001f)

        // 4. Massive popped-out hero scale (1.72x -> 0.68x -> 0.58x -> 0.49x -> 0.42x) & 16.dp 3D box slab
        assertEquals(1.72f, VerticalCarouselMath.scale(0f), 0.001f)
        assertEquals(0.68f, VerticalCarouselMath.scale(1f), 0.001f)
        assertEquals(0.68f, VerticalCarouselMath.scale(-1f), 0.001f)
        assertEquals(0.58f, VerticalCarouselMath.scale(2f), 0.001f)
        assertEquals(0.49f, VerticalCarouselMath.scale(3f), 0.001f)
        assertEquals(0.42f, VerticalCarouselMath.scale(4f), 0.001f)
        assertEquals(16.0f, VerticalCarouselMath.MAX_SLAB_THICKNESS_DP, 0.001f)
        assertEquals(5.5f, VerticalCarouselMath.RESTING_HERO_SLAB_DP, 0.001f)
        assertEquals(5.0f, VerticalCarouselMath.SECONDARY_BOX_DEPTH_DP, 0.001f)

        val maxT = 32f // 16dp @ 2x density
        assertEquals(0f, VerticalCarouselMath.slabThicknessPx(0f, maxT), 0.001f)
        assertEquals(maxT, VerticalCarouselMath.slabThicknessPx(1f, maxT), 0.001f)
        assertTrue(VerticalCarouselMath.slabThicknessPx(1f, maxT) > VerticalCarouselMath.slabThicknessPx(2f, maxT))
        assertTrue(VerticalCarouselMath.slabThicknessPx(2f, maxT) > VerticalCarouselMath.slabThicknessPx(3f, maxT))
        assertTrue(VerticalCarouselMath.slabThicknessPx(3f, maxT) > VerticalCarouselMath.slabThicknessPx(4f, maxT))

        // 5. 9-card viewport solver: inner 7 cards <= 90% viewport, all 9 cards <= 106% soft outer-edge bleed
        val zSafe = 8f // 4dp @ 2x density
        val centerGap = 10f
        val outerGap = 12f

        val solvedVerticalHeight = VerticalCarouselMath.solvePrimaryCardSpanPx(
            viewportPrimarySpanPx = 1080f,
            viewportSecondarySpanPx = 1190f,
            secondaryPerPrimaryRatio = VerticalCarouselMath.CARD_ASPECT_RATIO,
            maxPrimaryCapPx = 456f,
            minPrimaryFloorPx = 156f,
            maxThicknessPx = maxT,
            zSafetyMarginPx = zSafe,
            centerGapPx = centerGap,
            outerGapPx = outerGap
        )
        val verticalSevenSpan = VerticalCarouselMath.sevenCardTotalSpanPx(
            solvedVerticalHeight, maxT, zSafe, centerGap, outerGap
        )
        val verticalNineSpan = VerticalCarouselMath.nineCardTotalSpanPx(
            solvedVerticalHeight, maxT, zSafe, centerGap, outerGap
        )
        assertTrue(
            "Expected inner 7 vertical cards ($verticalSevenSpan px) <= 90% of 1080px",
            verticalSevenSpan <= 1080f * VerticalCarouselMath.MAX_SEVEN_CARD_INNER_SPAN_FRACTION + 0.5f
        )
        assertTrue(
            "Expected all 9 vertical cards ($verticalNineSpan px) <= 106% of 1080px",
            verticalNineSpan <= 1080f * VerticalCarouselMath.TARGET_NINE_CARD_BLEED_SPAN_FRACTION + 0.5f
        )

        val solvedHorizontalWidth = VerticalCarouselMath.solvePrimaryCardSpanPx(
            viewportPrimarySpanPx = 1920f,
            viewportSecondarySpanPx = 1080f,
            secondaryPerPrimaryRatio = 1f / VerticalCarouselMath.HORIZONTAL_CARD_ASPECT_RATIO,
            maxPrimaryCapPx = 680f,
            minPrimaryFloorPx = 216f,
            maxThicknessPx = maxT,
            zSafetyMarginPx = zSafe,
            centerGapPx = centerGap,
            outerGapPx = outerGap
        )
        val horizontalSevenSpan = VerticalCarouselMath.sevenCardTotalSpanPx(
            solvedHorizontalWidth, maxT, zSafe, centerGap, outerGap
        )
        val horizontalNineSpan = VerticalCarouselMath.nineCardTotalSpanPx(
            solvedHorizontalWidth, maxT, zSafe, centerGap, outerGap
        )
        assertTrue(
            "Expected inner 7 horizontal cards ($horizontalSevenSpan px) <= 90% of 1920px",
            horizontalSevenSpan <= 1920f * VerticalCarouselMath.MAX_SEVEN_CARD_INNER_SPAN_FRACTION + 0.5f
        )
        assertTrue(
            "Expected all 9 horizontal cards ($horizontalNineSpan px) <= 106% of 1920px",
            horizontalNineSpan <= 1920f * VerticalCarouselMath.TARGET_NINE_CARD_BLEED_SPAN_FRACTION + 0.5f
        )

        // 6. 18%..20% overlapping tuck behind every inner neighbor (0->1, 1->2, 2->3, 3->4) across both axes
        for (slot in 0..3) {
            val uInner = slot.toFloat()
            val uOuter = (slot + 1).toFloat()
            val posInnerY = VerticalCarouselMath.cumulativeTranslationYPx(uInner, solvedVerticalHeight, maxT, zSafe, centerGap, outerGap)
            val posOuterY = VerticalCarouselMath.cumulativeTranslationYPx(uOuter, solvedVerticalHeight, maxT, zSafe, centerGap, outerGap)
            val posInnerX = VerticalCarouselMath.cumulativeTranslationXPx(uInner, solvedVerticalHeight, maxT, zSafe, centerGap, outerGap)
            val posOuterX = VerticalCarouselMath.cumulativeTranslationXPx(uOuter, solvedVerticalHeight, maxT, zSafe, centerGap, outerGap)
            assertEquals(posInnerY, posInnerX, 0.0001f)
            assertEquals(posOuterY, posOuterX, 0.0001f)

            val outerEdgeInner = posInnerY + VerticalCarouselMath.projectedReachDownPx(uInner, solvedVerticalHeight, maxT, zSafe)
            val innerReachOuter = VerticalCarouselMath.projectedReachUpPx(uOuter, solvedVerticalHeight, maxT, zSafe)
            val outerReachOuter = VerticalCarouselMath.projectedReachDownPx(uOuter, solvedVerticalHeight, maxT, zSafe)
            val innerEdgeOuter = posOuterY - innerReachOuter
            val fullSpanOuter = innerReachOuter + outerReachOuter
            val tuckedOverlapPx = outerEdgeInner - innerEdgeOuter
            val overlapFraction = tuckedOverlapPx / fullSpanOuter
            assertTrue(
                "Expected card +${slot + 1} to tuck 15%..25% behind card +$slot, was ${overlapFraction * 100f}%",
                overlapFraction in 0.15f..0.25f
            )
        }

        // 7. 100% solid opaque slabs across all 9 resting slots (-4..+4) + progressive dark surface shading
        for (slot in 0..4) {
            assertEquals(1.00f, VerticalCarouselMath.layerAlpha(slot.toFloat()), 0.001f)
            assertEquals(1.00f, VerticalCarouselMath.layerAlpha(-slot.toFloat()), 0.001f)
        }
        assertEquals(0.00f, VerticalCarouselMath.layerAlpha(4.85f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.layerAlpha(5f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.shadeScrimAlpha(0f), 0.001f)
        assertTrue(VerticalCarouselMath.shadeScrimAlpha(4f) > VerticalCarouselMath.shadeScrimAlpha(2f))

        // 8. Strong fold-linked floating hardware parallax & smooth slot-2 pure monochrome fade (1.0 -> 0.5 -> 0.0)
        assertEquals(16.0f, VerticalCarouselMath.MAX_INNER_PARALLAX_DP, 0.001f)
        assertEquals(0f, VerticalCarouselMath.innerParallaxOffsetPx(0f, 32f), 0.001f)
        assertTrue(VerticalCarouselMath.innerParallaxOffsetPx(1f, 32f) < -18f)
        assertTrue(VerticalCarouselMath.innerParallaxOffsetPx(-1f, 32f) > 18f)

        assertEquals(1.00f, VerticalCarouselMath.cardSaturation(0f), 0.001f)
        assertEquals(0.50f, VerticalCarouselMath.cardSaturation(1f), 0.001f)
        assertEquals(0.50f, VerticalCarouselMath.cardSaturation(-1f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.cardSaturation(2f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.cardSaturation(-2f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.cardSaturation(3f), 0.001f)
        assertEquals(0.00f, VerticalCarouselMath.cardSaturation(4f), 0.001f)

        val monoAcrylic = VerticalCarouselMath.computeJewelBevelBaseColor(Color.Cyan, Color.Magenta, saturation = 0f)
        assertEquals(monoAcrylic.red, monoAcrylic.green, 0.0005f)
        assertEquals(monoAcrylic.green, monoAcrylic.blue, 0.0005f)

        // 9. LocalReduceMotion flattens 3D rotation, acrylic extrusion, specular motion, and parallax
        assertEquals(0f, VerticalCarouselMath.rotationXDegrees(2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.rotationYDegrees(-2f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.slabThicknessPx(2f, maxT, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.specularEdgeAlpha(1f, reduceMotion = true), 0.001f)
        assertEquals(0f, VerticalCarouselMath.innerParallaxOffsetPx(1f, 32f, reduceMotion = true), 0.001f)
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
        assertEquals(
            null,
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
                variant = ConsoleLogoVariant.BLACK,
                isFolderWordmark = false,
                hasCustomLogo = false,
                accent = Color.Cyan,
                consoleId = "nes",
                onLightSurface = true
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
        assertEquals("Nintendo • 1990 • 42 Games", localData.metadataLineText)
        assertEquals("2h 15m Played", localData.statsLineText)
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
        assertEquals("Nintendo • 1990 • 1 Cloud ROM", rommData.metadataLineText)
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
    fun heroCarouselCard_matches172xCenterTo068xOverlappingScaleProfile() {
        assertEquals(1.72f, VerticalCarouselMath.HERO_SCALE, 0.0001f)
        assertEquals(0.68f, VerticalCarouselMath.NEIGHBOR_SCALE, 0.0001f)
        assertEquals(0.58f, VerticalCarouselMath.OUTER_2_SCALE, 0.0001f)
        assertEquals(0.49f, VerticalCarouselMath.OUTER_3_SCALE, 0.0001f)
        assertEquals(0.42f, VerticalCarouselMath.OUTER_4_SCALE, 0.0001f)
        assertEquals(1.72f, VerticalCarouselMath.scale(0f), 0.0001f)
        assertEquals(0.68f, VerticalCarouselMath.scale(1f), 0.0001f)
        assertTrue(
            "Hero scale (1.72f) must dramatically outsize neighbor scale (0.68f) by > 2.5x",
            VerticalCarouselMath.scale(0f) / VerticalCarouselMath.scale(1f) > 2.50f
        )
    }

    @Test
    fun curvedArcadeWheelList_fishEyeAlphabetRail_and_lingering1200msHoldSlow850msDissolveBadge() {
        assertEquals(0.45f, SingleScreenListLogic.LEFT_PANE_WEIGHT, 0.0001f)
        assertEquals(0.55f, SingleScreenListLogic.RIGHT_PANE_WEIGHT, 0.0001f)
        assertEquals(0.50f, SingleScreenListLogic.TOP_ART_WEIGHT, 0.0001f)
        assertEquals(0.50f, SingleScreenListLogic.BOTTOM_METADATA_WEIGHT, 0.0001f)

        assertEquals(64, SingleScreenListLogic.UNIFORM_ROW_HEIGHT_DP)
        assertEquals(1.028f, SingleScreenListLogic.ACTIVE_ROW_POP_SCALE, 0.0001f)
        assertEquals(95L, SingleScreenListLogic.PREVIEW_DEBOUNCE_MS)
        assertEquals(1200L, SingleScreenListLogic.CENTER_LETTER_HOLD_MS)
        assertEquals(140, SingleScreenListLogic.CENTER_LETTER_FADE_IN_MS)
        assertEquals(850, SingleScreenListLogic.CENTER_LETTER_FADE_OUT_MS)
        assertEquals(110, SingleScreenListLogic.CENTER_LETTER_MORPH_MS)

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

    @Test
    fun carouselSettleContinuity_zeroStepJumpsAcrossAllSlots_and_criticallyDampedZeroOvershoot() {
        val cardSpan = 340f
        val maxT = 17f
        val zSafe = 12f
        val centerGap = 28f
        val outerGap = 36f

        // 1. Dense sweep across -3.5..+3.5 (especially across ±1.0, ±2.0, ±3.0 where neighbors settle)
        // must have ZERO step discontinuities on both vertical and horizontal carousels.
        val step = 0.002f
        var prevY = VerticalCarouselMath.cumulativeTranslationYPx(-3.5f, cardSpan, maxT, zSafe, centerGap, outerGap)
        var prevX = VerticalCarouselMath.cumulativeTranslationXPx(-3.5f, cardSpan, maxT, zSafe, centerGap, outerGap)
        var u = -3.5f + step
        while (u <= 3.5001f) {
            val curY = VerticalCarouselMath.cumulativeTranslationYPx(u, cardSpan, maxT, zSafe, centerGap, outerGap)
            val curX = VerticalCarouselMath.cumulativeTranslationXPx(u, cardSpan, maxT, zSafe, centerGap, outerGap)
            val dy = abs(curY - prevY)
            val dx = abs(curX - prevX)
            assertTrue("Vertical carousel jumped by $dy px at offset=$u", dy < 2.2f)
            assertTrue("Horizontal carousel jumped by $dx px at offset=$u", dx < 2.2f)
            assertEquals("Horizontal & vertical physics must match identically at offset=$u", curY, curX, 0.0001f)
            prevY = curY
            prevX = curX
            u += step
        }

        // 2. Slab thickness smoothly reaches 0 at offset = 0 with zero threshold cliff near 0.01f.
        assertEquals(0f, VerticalCarouselMath.slabThicknessPx(0f, maxT), 0.0001f)
        val tLow = VerticalCarouselMath.slabThicknessPx(0.008f, maxT)
        val tHigh = VerticalCarouselMath.slabThicknessPx(0.012f, maxT)
        assertTrue("Expected smooth slab thickness across 0.01f (delta=${abs(tHigh - tLow)})", abs(tHigh - tLow) < 0.35f)

        // 3. Critically-damped glide from rest settles cleanly to target with zero overshoot.
        var state = CarouselKinematicsState(position = 0f, velocity = 0f)
        val dt = 1f / 60f
        repeat(120) {
            state = VerticalCarouselMath.stepCriticallyDampedSettle(
                currentPos = state.position,
                currentVelocity = state.velocity,
                targetPos = 2f,
                dtSec = dt
            )
            assertTrue("Critically-damped glide must never overshoot target 2f (was ${state.position})", state.position <= 2.0001f)
        }
        assertEquals(2f, state.position, 0.0005f)
        assertEquals(0f, state.velocity, 0.0005f)

        // 4. Touch-fling release preserving velocity decelerates seamlessly onto the target slot.
        var flingState = CarouselKinematicsState(position = 0.25f, velocity = 4.2f)
        repeat(140) {
            flingState = VerticalCarouselMath.stepCriticallyDampedSettle(
                currentPos = flingState.position,
                currentVelocity = flingState.velocity,
                targetPos = 1f,
                dtSec = dt
            )
        }
        assertEquals(1f, flingState.position, 0.0005f)
        assertEquals(0f, flingState.velocity, 0.0005f)
    }

    @Test
    fun multiAspectBoxArtFitMath_keepsEveryCoverShapeStrictlyInsideLeftPane() {
        assertEquals(12, BoxArtFitMath.SPLIT_PANE_GUTTER_DP)

        val stages = listOf(
            340f to 240f, // Single-Screen 45% left pane, top 50% art stage
            340f to 430f, // Dual-Screen 45% left pane, full box art stage above fixed title slot
            260f to 200f  // Compact handheld split pane
        )
        val ratios = listOf(
            0.68f, // Tall portrait (PS2 / Switch / DVD)
            1.00f, // Square CD / Game Boy
            1.42f, // Wide horizontal (SNES / N64)
            2.10f  // Ultrawide horizontal cartridge box
        )

        for ((availW, availH) in stages) {
            for (ratio in ratios) {
                val bounds = BoxArtFitMath.computeFittedBounds(availW, availH, ratio)
                assertTrue("Width ${bounds.width} overflowed $availW for ratio=$ratio", bounds.width <= availW + 0.01f)
                assertTrue("Height ${bounds.height} overflowed $availH for ratio=$ratio", bounds.height <= availH + 0.01f)
                assertEquals("Aspect ratio must be preserved", ratio, bounds.width / bounds.height, 0.001f)
                val touchesEdge = abs(bounds.width - availW) < 0.01f || abs(bounds.height - availH) < 0.01f
                assertTrue("Fitted cover should maximize available stage without clipping", touchesEdge)
            }
        }

        // Invalid & extreme aspect ratios clamp safely without NaN or overflow
        val nanBounds = BoxArtFitMath.computeFittedBounds(300f, 220f, Float.NaN)
        assertEquals(BoxArtFitMath.DEFAULT_FALLBACK_RATIO, nanBounds.width / nanBounds.height, 0.001f)
        val extremeWide = BoxArtFitMath.computeFittedBounds(300f, 220f, 8.0f)
        assertEquals(BoxArtFitMath.MAX_ASPECT_RATIO, extremeWide.width / extremeWide.height, 0.001f)
        assertTrue(extremeWide.width <= 300.01f)
    }

    @Test
    fun consoleDetailsTransitionLogic_directionWrapDebounceNeighborPrewarm_and_logoAspectCache() {
        // Wrap-aware circular step direction
        assertEquals(+1, ConsoleDetailsTransitionLogic.shortestArcDirection(2, 3, 12))
        assertEquals(-1, ConsoleDetailsTransitionLogic.shortestArcDirection(3, 2, 12))
        assertEquals(+1, ConsoleDetailsTransitionLogic.shortestArcDirection(11, 0, 12))
        assertEquals(-1, ConsoleDetailsTransitionLogic.shortestArcDirection(0, 11, 12))
        assertEquals(0, ConsoleDetailsTransitionLogic.shortestArcDirection(4, 4, 12))
        assertEquals(0, ConsoleDetailsTransitionLogic.shortestArcDirection(0, 0, 1))

        // Adaptive cadence: isolated single taps respond immediately; rapid holds debounce briefly
        assertTrue(ConsoleDetailsTransitionLogic.shouldDebounceTransition(0L))
        assertTrue(ConsoleDetailsTransitionLogic.shouldDebounceTransition(60L))
        assertTrue(ConsoleDetailsTransitionLogic.shouldDebounceTransition(ConsoleDetailsTransitionLogic.RAPID_STEP_THRESHOLD_MS - 1L))
        assertFalse(ConsoleDetailsTransitionLogic.shouldDebounceTransition(ConsoleDetailsTransitionLogic.RAPID_STEP_THRESHOLD_MS))
        assertFalse(ConsoleDetailsTransitionLogic.shouldDebounceTransition(400L))
        assertFalse(ConsoleDetailsTransitionLogic.shouldDebounceTransition(Long.MAX_VALUE))

        // ±2 wrapped neighbor indices for Coil memory pre-warming
        assertEquals(listOf(1, 9, 2, 8), ConsoleDetailsTransitionLogic.neighborIndices(centerIndex = 0, totalCount = 10, radius = 2))
        assertEquals(listOf(1), ConsoleDetailsTransitionLogic.neighborIndices(centerIndex = 0, totalCount = 2, radius = 2))
        assertTrue(ConsoleDetailsTransitionLogic.neighborIndices(centerIndex = 0, totalCount = 1, radius = 2).isEmpty())

        // Logo aspect-ratio cache stores valid ratios and ignores invalid values
        ConsoleLogoAspectCache.clear()
        val resKey = ConsoleLogoAspectCache.keyFor(customLogoUrl = null, bundledLogoRes = 42)
        assertEquals("res:42", resKey)
        ConsoleLogoAspectCache.put(resKey, 3.25f)
        assertEquals(3.25f, ConsoleLogoAspectCache.get(resKey)!!, 0.0001f)
        ConsoleLogoAspectCache.put("bad:nan", Float.NaN)
        ConsoleLogoAspectCache.put("bad:zero", 0f)
        assertNull(ConsoleLogoAspectCache.get("bad:nan"))
        assertNull(ConsoleLogoAspectCache.get("bad:zero"))
    }
}
