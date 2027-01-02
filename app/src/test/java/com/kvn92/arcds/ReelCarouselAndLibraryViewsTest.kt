package com.kvn92.arcds

import androidx.compose.ui.graphics.Color
import com.kvn92.arcds.data.model.ConsoleSortOrder
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.LibraryViewMode
import com.kvn92.arcds.data.model.MetadataPaneSide
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.ui.components.CylinderListMath
import com.kvn92.arcds.ui.components.GameClearLogoPreset
import com.kvn92.arcds.ui.components.GameClearLogoSizing
import com.kvn92.arcds.ui.components.InterchangeableLibraryLayoutMath
import com.kvn92.arcds.ui.components.ReelCarouselMath
import com.kvn92.arcds.ui.components.sampleCylinderGames
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun coverFlowShowsNineVisibleSlotsWithFourPerSideAndWrapsCircularly() {
        assertEquals(4, ReelCarouselMath.FLANKS_PER_SIDE)
        assertEquals(6, ReelCarouselMath.MAX_RENDER_OFFSET)
        assertEquals(68f, ReelCarouselMath.MAX_TILT_DEG, 0.0001f)
        assertEquals(0.80f, ReelCarouselMath.GAME_CARD_ASPECT, 0.0001f)
        assertEquals(0.62f, ReelCarouselMath.COVER_FLOW_SPRING_DAMPING, 0.0001f)
        assertEquals(195f, ReelCarouselMath.COVER_FLOW_SPRING_STIFFNESS, 0.0001f)
        assertEquals(135, ReelCarouselMath.SPOTLIGHT_FADE_OUT_MS)
        assertEquals(850, ReelCarouselMath.SPOTLIGHT_FADE_IN_MS)

        val slots = ReelCarouselMath.visibleSlots(visualPosition = 0f, count = 30, infiniteLoop = true)
        assertEquals(13, slots.size)
        val visibleAtRest = slots.filter { abs(it.offset) <= 4.01f }
        assertEquals(9, visibleAtRest.size)
        val indices = slots.map { it.index }
        assertEquals(indices.size, indices.toSet().size)
        assertTrue(0 in indices)
        assertTrue(26 in indices && 29 in indices)
        assertTrue(1 in indices && 4 in indices)
        assertTrue(24 in indices && 6 in indices)

        val midScroll = ReelCarouselMath.visibleSlots(visualPosition = 3.5f, count = 30, infiniteLoop = true)
        assertTrue(midScroll.size >= 12)
        assertEquals(midScroll.size, midScroll.map { it.index }.toSet().size)

        for (count in 1..12) {
            val small = ReelCarouselMath.visibleSlots(visualPosition = 0f, count = count, infiniteLoop = count > 2)
            assertEquals("count=$count", count, small.size)
            assertEquals("count=$count unique", count, small.map { it.index }.toSet().size)
        }
    }

    @Test
    fun coverFlowPerspectiveScaleTiltShadeDesaturationAndEdgeToEdgeHold() {
        assertEquals(1f, ReelCarouselMath.scaleFor(0f), 0.0001f)
        var prevScale = ReelCarouselMath.scaleFor(0f)
        for (step in 1..4) {
            val s = ReelCarouselMath.scaleFor(step.toFloat())
            assertTrue("scale at $step should be < $prevScale, got $s", s < prevScale)
            assertTrue("scale at $step should be >= 0.35, got $s", s >= 0.35f)
            prevScale = s
        }
        assertTrue("scale at wing 1 should be ~0.48 (Z_STEP_FIRST_RATIO=2.15f), got ${ReelCarouselMath.scaleFor(1f)}", ReelCarouselMath.scaleFor(1f) in 0.46f..0.51f)
        assertTrue("scale at wing 4 should be ~0.36, got ${ReelCarouselMath.scaleFor(4f)}", ReelCarouselMath.scaleFor(4f) in 0.34f..0.39f)

        // Progressive inward amphitheater tilt facing center (0 -> 38 -> 50 -> 60 -> 68 deg)
        assertEquals(38f, ReelCarouselMath.tiltAngleDegrees(-1f, isHorizontal = true), 0.001f)
        assertEquals(-38f, ReelCarouselMath.tiltAngleDegrees(+1f, isHorizontal = true), 0.001f)
        assertEquals(-50f, ReelCarouselMath.tiltAngleDegrees(+2f, isHorizontal = true), 0.001f)
        assertEquals(-60f, ReelCarouselMath.tiltAngleDegrees(+3f, isHorizontal = true), 0.001f)
        assertEquals(-68f, ReelCarouselMath.tiltAngleDegrees(+4f, isHorizontal = true), 0.001f)
        assertEquals(-38f, ReelCarouselMath.tiltAngleDegrees(-1f, isHorizontal = false), 0.001f)
        assertEquals(60f, ReelCarouselMath.tiltAngleDegrees(+3f, isHorizontal = false), 0.001f)
        assertEquals(0f, ReelCarouselMath.tiltAngleDegrees(3f, isHorizontal = true, reduceMotion = true), 0.0001f)

        // Zero-grey real-life distance spotlight falloff & deeper scroll dimming
        assertEquals(0f, ReelCarouselMath.shadeAlphaFor(0f), 0.0001f)
        assertEquals(0.58f, ReelCarouselMath.shadeAlphaFor(1f), 0.001f)
        assertEquals(0.78f, ReelCarouselMath.shadeAlphaFor(2f), 0.001f)
        assertEquals(0.87f, ReelCarouselMath.shadeAlphaFor(3f), 0.001f)
        assertTrue(ReelCarouselMath.shadeAlphaFor(4f) > 0.90f)
        assertEquals(0.52f, ReelCarouselMath.stageShadeAlphaFor(0f, 0f), 0.001f)
        assertEquals(0f, ReelCarouselMath.stageShadeAlphaFor(0f, 1f), 0.0001f)
        assertTrue(ReelCarouselMath.stageShadeAlphaFor(2f, 0f) > ReelCarouselMath.stageShadeAlphaFor(2f, 1f))
        assertEquals(0f, ReelCarouselMath.desaturationFor(0f), 0.0001f)
        assertEquals(0f, ReelCarouselMath.desaturationFor(1f), 0.0001f)
        assertEquals(0f, ReelCarouselMath.desaturationFor(4f), 0.0001f)

        // Edge opacity stays solid through buffer 5 and feathers to 0 strictly off-screen by VISIBLE_CUTOFF
        assertEquals(1f, ReelCarouselMath.alphaFor(0f), 0.0001f)
        assertEquals(1f, ReelCarouselMath.alphaFor(4f), 0.0001f)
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
                    for (reserveLogo in listOf(false, true)) {
                        val (heroW, heroH) = ReelCarouselMath.solveHeroCardSizePx(w, h, aspect, isHoriz, reserveTopLogo = reserveLogo)
                        val heroPrimary = if (isHoriz) heroW else heroH
                        val viewportPrimary = if (isHoriz) w else h
                        val wing3 = abs(ReelCarouselMath.translationPxFor(3f, heroPrimary, viewportPrimary))
                        val wing4 = abs(ReelCarouselMath.translationPxFor(4f, heroPrimary, viewportPrimary))
                        val buffer6 = abs(ReelCarouselMath.translationPxFor(6f, heroPrimary, viewportPrimary))
                        assertTrue(
                            "wing3=$wing3 must fit inside half viewport ${viewportPrimary * 0.5f} for ${w}x$h horiz=$isHoriz aspect=$aspect logo=$reserveLogo",
                            wing3 < viewportPrimary * 0.5f
                        )
                        assertTrue(
                            "wing4=$wing4 must reach viewport edge (>= ${viewportPrimary * 0.49f}) for ${w}x$h horiz=$isHoriz aspect=$aspect logo=$reserveLogo",
                            wing4 >= viewportPrimary * 0.49f
                        )
                        assertTrue(
                            "buffer6=$buffer6 must stay off-screen (> ${viewportPrimary * 0.5f}) for ${w}x$h horiz=$isHoriz aspect=$aspect logo=$reserveLogo",
                            buffer6 > viewportPrimary * 0.5f
                        )
                    }
                }
            }
        }
    }

    @Test
    fun consoleHardwarePopoutMetricsAndCylinderThumbWidthMatchSpec() {
        assertEquals(4f / 3f, ReelCarouselMath.CONSOLE_CARD_ASPECT, 0.0001f)
        val cardW = 240f
        val cardH = cardW / ReelCarouselMath.CONSOLE_CARD_ASPECT

        val horizConsole = ReelCarouselMath.solveConsolePopoutMetrics(
            cardWidthPx = cardW,
            cardHeightPx = cardH,
            isHorizontal = true,
            isFolder = false
        )
        assertTrue(
            "Horizontal console pop-out width (${horizConsole.popoutWidthPx}) must exceed 1.4x cardW ($cardW)",
            horizConsole.popoutWidthPx > cardW * 1.4f
        )
        assertTrue(
            "Composite width (${horizConsole.compositeWidthPx}) must exceed pop-out width (${horizConsole.popoutWidthPx})",
            horizConsole.compositeWidthPx > horizConsole.popoutWidthPx
        )

        val vertConsole = ReelCarouselMath.solveConsolePopoutMetrics(
            cardWidthPx = cardW,
            cardHeightPx = cardH,
            isHorizontal = false,
            isFolder = false
        )
        assertTrue(
            "Vertical console pop-out width (${vertConsole.popoutWidthPx}) must exceed 1.2x cardW ($cardW)",
            vertConsole.popoutWidthPx > cardW * 1.2f
        )
        assertTrue(
            "Vertical composite width (${vertConsole.compositeWidthPx}) must exceed pop-out width (${vertConsole.popoutWidthPx})",
            vertConsole.compositeWidthPx > vertConsole.popoutWidthPx
        )

        val folder = ReelCarouselMath.solveConsolePopoutMetrics(
            cardWidthPx = cardW,
            cardHeightPx = cardH,
            isHorizontal = true,
            isFolder = true
        )
        assertTrue(
            "Folder pop-out width (${folder.popoutWidthPx}) must stay smaller than console pop-out width (${horizConsole.popoutWidthPx})",
            folder.popoutWidthPx < horizConsole.popoutWidthPx
        )

        assertTrue(
            "Cylinder console thumbnail width (${CylinderListMath.CONSOLE_THUMB_WIDTH_DP}) must exceed game thumbnail width (${CylinderListMath.THUMB_WIDTH_DP})",
            CylinderListMath.CONSOLE_THUMB_WIDTH_DP > CylinderListMath.THUMB_WIDTH_DP
        )
    }

    @Test
    fun consoleCarouselUnifiesToNineCardsWithFourFlanksPerSide() {
        assertEquals(4, ReelCarouselMath.flanksPerSide(isConsoleDeck = true))
        assertEquals(6, ReelCarouselMath.maxRenderOffset(isConsoleDeck = true))
        assertEquals(6.45f, ReelCarouselMath.visibleCutoff(isConsoleDeck = true), 0.0001f)
        assertEquals(4, ReelCarouselMath.flanksPerSide(isConsoleDeck = false))
        assertEquals(6, ReelCarouselMath.maxRenderOffset(isConsoleDeck = false))

        val consoleSlots = ReelCarouselMath.visibleSlots(
            visualPosition = 0f,
            count = 30,
            infiniteLoop = true,
            isConsoleDeck = true
        )
        assertEquals(13, consoleSlots.size)
        val visibleAtRest = consoleSlots.filter { abs(it.offset) <= 4.01f }
        assertEquals(9, visibleAtRest.size)
        assertEquals(consoleSlots.size, consoleSlots.map { it.index }.toSet().size)

        val window = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.visibleWindowIndices(
            centerIndex = 0,
            count = 30,
            halfWindow = ReelCarouselMath.maxRenderOffset(isConsoleDeck = true),
            infiniteLoop = true
        )
        for (slot in consoleSlots) {
            assertTrue("Console window must contain slot ${slot.index}", slot.index in window)
        }

        // Padded 4:3 Console hero sizing (50% height horizontal, capped cleanly at 38% width)
        val (_, consoleHeroH) = ReelCarouselMath.solveHeroCardSizePx(
            854f, 480f, ReelCarouselMath.CONSOLE_CARD_ASPECT, isHorizontal = true, isConsoleDeck = true
        )
        val (_, gameHeroH) = ReelCarouselMath.solveHeroCardSizePx(
            854f, 480f, ReelCarouselMath.CONSOLE_CARD_ASPECT, isHorizontal = true, isConsoleDeck = false
        )
        assertEquals(240f, consoleHeroH, 0.01f)
        assertTrue("Console heroH ($consoleHeroH) must stay <= $gameHeroH", consoleHeroH <= gameHeroH)

        // Unified strong focus-to-flank scale contrast (Z_STEP_FIRST_RATIO = 2.15f -> ~2.075x)
        val consoleRatio = 1f / ReelCarouselMath.scaleFor(1f, isConsoleDeck = true)
        val gamesRatio = 1f / ReelCarouselMath.scaleFor(1f, isConsoleDeck = false)
        assertEquals(gamesRatio, consoleRatio, 0.0001f)
        assertTrue("Focus-to-flank ratio should be > 2.0x, got $consoleRatio", consoleRatio in 2.02f..2.12f)
        var prevScale = ReelCarouselMath.scaleFor(0f, isConsoleDeck = true)
        for (step in 1..6) {
            val s = ReelCarouselMath.scaleFor(step.toFloat(), isConsoleDeck = true)
            assertTrue("Console scale at $step ($s) must strictly decrease from $prevScale", s < prevScale)
            prevScale = s
        }

        // Edge-to-edge packing across all 5 viewports and both orientations
        val viewports = listOf(854f to 480f, 600f to 480f, 880f to 396f, 680f to 510f, 420f to 480f)
        for ((w, h) in viewports) {
            for (isHoriz in listOf(true, false)) {
                val (heroW, heroH) = ReelCarouselMath.solveHeroCardSizePx(
                    w, h, ReelCarouselMath.CONSOLE_CARD_ASPECT, isHoriz, isConsoleDeck = true
                )
                val heroPrimary = if (isHoriz) heroW else heroH
                val vpPrimary = if (isHoriz) w else h
                val wing3 = abs(ReelCarouselMath.translationPxFor(3f, heroPrimary, vpPrimary, isConsoleDeck = true))
                val wing4 = abs(ReelCarouselMath.translationPxFor(4f, heroPrimary, vpPrimary, isConsoleDeck = true))
                val buf6 = abs(ReelCarouselMath.translationPxFor(6f, heroPrimary, vpPrimary, isConsoleDeck = true))
                assertTrue("Console wing3=$wing3 must fit inside half vp ${vpPrimary * 0.5f} (${w}x$h h=$isHoriz)", wing3 < vpPrimary * 0.50f)
                assertTrue("Console wing4=$wing4 must kiss bezel (${w}x$h h=$isHoriz)", wing4 in (vpPrimary * 0.49f)..(vpPrimary * 0.52f))
                assertTrue("Console buffer6=$buf6 must stay off-screen (${w}x$h h=$isHoriz)", buf6 > vpPrimary * 0.55f)
            }
        }

        // Unified 4-wing monotonic shade falloff (0f in Light mode)
        val s0 = ReelCarouselMath.shadeAlphaFor(0f, isConsoleDeck = true)
        val s1 = ReelCarouselMath.shadeAlphaFor(1f, isConsoleDeck = true)
        val s2 = ReelCarouselMath.shadeAlphaFor(2f, isConsoleDeck = true)
        val s3 = ReelCarouselMath.shadeAlphaFor(3f, isConsoleDeck = true)
        val s4 = ReelCarouselMath.shadeAlphaFor(4f, isConsoleDeck = true)
        assertTrue(s0 == 0f && s0 < s1 && s1 < s2 && s2 < s3 && s3 < s4)
        assertEquals(0.93f, s4, 0.001f)
        assertEquals(0f, ReelCarouselMath.shadeAlphaFor(4f, isLightTheme = true, isConsoleDeck = true), 0.0001f)
        assertEquals(1f, ReelCarouselMath.alphaFor(5f, isConsoleDeck = true), 0.0001f)
        assertEquals(0f, ReelCarouselMath.alphaFor(ReelCarouselMath.CONSOLE_VISIBLE_CUTOFF, isConsoleDeck = true), 0.0001f)
    }

    @Test
    fun gamesCarouselVerticalPlacementLiftsTrackAndDropsTopLogo() {
        val gameShiftFrac = ReelCarouselMath.verticalTrackShiftFraction(isHorizontal = true, showTopGameLogo = true)
        val consoleShiftFrac = ReelCarouselMath.verticalTrackShiftFraction(isHorizontal = true, showTopGameLogo = false)
        assertEquals(0.085f, gameShiftFrac, 0.0001f)
        assertEquals(0.085f, consoleShiftFrac, 0.0001f)
        assertEquals(0f, ReelCarouselMath.verticalTrackShiftFraction(isHorizontal = false, showTopGameLogo = true), 0.0001f)

        for (isConsole in listOf(false, true)) {
            val aspect = if (isConsole) ReelCarouselMath.CONSOLE_CARD_ASPECT else ReelCarouselMath.GAME_CARD_ASPECT
            val shiftFrac = if (isConsole) consoleShiftFrac else gameShiftFrac
            for (vpH in listOf(396f, 480f, 600f, 720f)) {
                val vpW = vpH * (16f / 9f)
                val (_, heroH) = ReelCarouselMath.solveHeroCardSizePx(
                    vpW, vpH, aspect, isHorizontal = true, reserveTopLogo = true, isConsoleDeck = isConsole
                )
                val shiftPx = vpH * shiftFrac
                val boxTopY = (vpH - heroH) * 0.5f + shiftPx
                val boxBottomY = (vpH + heroH) * 0.5f + shiftPx
                val bandH = ReelCarouselMath.solveTopLogoBandHeightDp(vpH, heroH, shiftPx)
                assertEquals(boxTopY, bandH, 0.01f)
                val logoSlotH = minOf(
                    GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL.maxHeightDp,
                    minOf(vpH * 0.18f, (bandH - 16f).coerceAtLeast(20f))
                )
                val solvedPad = ReelCarouselMath.solveTopLogoPlacementDp(
                    viewportHeightDp = vpH,
                    heroHeightDp = heroH,
                    verticalTrackShiftDp = shiftPx,
                    isHorizontal = true,
                    logoSlotHeightDp = logoSlotH
                )
                val topLogoBottomY = solvedPad + logoSlotH
                val reflectionBottomY = boxBottomY + ReelCarouselMath.REFLECTION_GAP_DP + heroH * ReelCarouselMath.REFLECTION_HEIGHT_FRACTION
                val reflectionCoreBottomY = boxBottomY + ReelCarouselMath.REFLECTION_GAP_DP + heroH * ReelCarouselMath.REFLECTION_HEIGHT_FRACTION * 0.72f

                if (bandH >= logoSlotH + 16f) {
                    assertEquals(
                        "Logo midpoint should be centered in [0, boxTopY=$boxTopY] at h=$vpH console=$isConsole",
                        boxTopY * 0.5f,
                        solvedPad + logoSlotH * 0.5f,
                        0.01f
                    )
                }
                assertTrue("Top logo bottom ($topLogoBottomY) must clear focused box top ($boxTopY) at h=$vpH console=$isConsole", topLogoBottomY < boxTopY)
                assertTrue("Reflection core bottom ($reflectionCoreBottomY) must fit inside viewport height ($vpH) console=$isConsole", reflectionCoreBottomY <= vpH)
                if (isConsole && vpH >= 480f) {
                    assertTrue("Full console reflection bottom ($reflectionBottomY) must fit inside viewport height ($vpH)", reflectionBottomY <= vpH)
                }
            }
        }
    }

    @Test
    fun gameClearLogoEqualAreaSizingUnifiesSquareTallAndWideLogosAcrossAllViews() {
        val aspects = listOf(0.8f, 1.0f, 1.8f, 3.2f, 5.5f, 9.0f)
        for (preset in GameClearLogoPreset.entries) {
            for (ar in aspects) {
                val (w, h) = GameClearLogoSizing.computeBoxDp(ar, preset)
                assertTrue("width $w <= maxWidth ${preset.maxWidthDp} for $preset ar=$ar", w <= preset.maxWidthDp + 0.01f)
                assertTrue("height $h <= maxHeight ${preset.maxHeightDp} for $preset ar=$ar", h <= preset.maxHeightDp + 0.01f)
                assertEquals("aspect ratio preserved for $preset ar=$ar", ar, w / h, 0.02f)
            }
        }

        // Square crest tamed cleanly to 86x86dp cap
        val (sqW, sqH) = GameClearLogoSizing.computeBoxDp(1.0f, GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL)
        assertEquals(86f, sqH, 0.01f)
        assertEquals(86f, sqW, 0.01f)

        // Mid-range 2.4:1..5.5:1 logos share balanced equal visual area (16,800 dp^2)
        val (w24, h24) = GameClearLogoSizing.computeBoxDp(2.4f, GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL)
        val (w40, h40) = GameClearLogoSizing.computeBoxDp(4.0f, GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL)
        val (w55, h55) = GameClearLogoSizing.computeBoxDp(5.5f, GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL)
        assertEquals(16_800f, w24 * h24, 150f)
        assertEquals(16_800f, w40 * h40, 150f)
        assertEquals(16_800f, w55 * h55, 150f)

        // Wide wordmark stays clearly readable (48dp minHeight -> 360dp wide at 7.5:1; 420dp cap at 9.0:1)
        val (wideW, wideH) = GameClearLogoSizing.computeBoxDp(7.5f, GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL)
        assertEquals(360f, wideW, 0.01f)
        assertTrue("7.5:1 wide wordmark height ($wideH) must stay >= 48dp", wideH >= 48f)

        val (ultraW, ultraH) = GameClearLogoSizing.computeBoxDp(9.0f, GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL)
        assertEquals(420f, ultraW, 0.01f)
        assertEquals(46.67f, ultraH, 0.05f)
    }

    @Test
    fun densityRostersAndLegacyMigrationsAreEnforced() {
        assertEquals(
            listOf(
                LibraryDisplayDensity.LARGE,
                LibraryDisplayDensity.MEDIUM,
                LibraryDisplayDensity.SMALL
            ),
            LibraryDisplayDensity.gridEntries
        )
        assertEquals(
            listOf(
                LibraryDisplayDensity.LARGE,
                LibraryDisplayDensity.MEDIUM,
                LibraryDisplayDensity.CYLINDER
            ),
            LibraryDisplayDensity.listEntries
        )

        // Legacy string migrations (XLARGE falls back cleanly to MEDIUM, NOT LARGE)
        assertEquals(LibraryDisplayDensity.MEDIUM, LibraryDisplayDensity.fromStored("XLARGE"))
        assertEquals(LibraryDisplayDensity.MEDIUM, LibraryDisplayDensity.fromStoredForGrid("XLARGE"))
        assertEquals(LibraryDisplayDensity.MEDIUM, LibraryDisplayDensity.fromStoredForList("XLARGE"))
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
            for (isGames in listOf(false, true)) {
                val perDensity = LibraryDisplayDensity.gridEntries.map { density ->
                    InterchangeableLibraryLayoutMath.computeExactGridMetrics(
                        viewportWidthDp = vpW,
                        viewportHeightDp = vpH,
                        density = density,
                        isSingleScreen = isSingle,
                        isGames = isGames
                    )
                }
                for (i in perDensity.indices) {
                    val m = perDensity[i]
                    val density = LibraryDisplayDensity.gridEntries[i]
                    assertTrue("lockedW <= vpW (${m.lockedWidthDp} <= $vpW) for $density ${vpW}x$vpH", m.lockedWidthDp <= vpW)
                    assertTrue("lockedH <= vpH (${m.lockedHeightDp} <= $vpH) for $density ${vpW}x$vpH", m.lockedHeightDp <= vpH)
                    assertTrue("popPadding < spacing (${m.popPaddingDp} < ${m.spacingDp})", m.popPaddingDp < m.spacingDp)
                    assertTrue("focusPopScale >= 1.11 (${m.focusPopScale})", m.focusPopScale >= 1.11f)
                    assertTrue("columns >= 2", m.columns >= 2)
                    assertTrue("visibleRows >= 1", m.visibleRows >= 1)
                    val nextRowTop = m.popPaddingDp + m.visibleRows * (m.tileHeightDp + m.verticalSpacingDp)
                    assertTrue(
                        "nextRowTop ($nextRowTop) must be >= lockedHeightDp (${m.lockedHeightDp}) for zero bottom cutoff ($density ${vpW}x$vpH isGames=$isGames)",
                        nextRowTop >= m.lockedHeightDp
                    )
                }
                if (vpW == 854f && vpH == 480f) {
                    assertEquals(2, perDensity[0].visibleRows) // LARGE
                    assertEquals(3, perDensity[1].visibleRows) // MEDIUM
                    assertEquals(4, perDensity[2].visibleRows) // SMALL
                }
                for (i in 0 until perDensity.lastIndex) {
                    assertTrue(
                        "cols strictly increase for ${vpW}x$vpH isGames=$isGames: ${perDensity[i].columns} vs ${perDensity[i + 1].columns}",
                        perDensity[i].columns < perDensity[i + 1].columns
                    )
                    assertTrue(
                        "tileWidth strictly decreases for ${vpW}x$vpH isGames=$isGames: ${perDensity[i].tileWidthDp} vs ${perDensity[i + 1].tileWidthDp}",
                        perDensity[i].tileWidthDp > perDensity[i + 1].tileWidthDp
                    )
                }
            }

            for (density in listOf(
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
    fun cardSurfaceLightingMathTracksFocusTiltAndCapsCreaseShading() {
        val centerDark = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.sampleFor(
            offset = 0f,
            tiltAngleDeg = 0f,
            isHorizontal = true,
            isLightTheme = false,
            focusSpotlightIntensity = 1f
        )
        val centerSpinning = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.sampleFor(
            offset = 0f,
            tiltAngleDeg = 0f,
            isHorizontal = true,
            isLightTheme = false,
            focusSpotlightIntensity = 0f
        )
        val centerLight = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.sampleFor(
            offset = 0f,
            tiltAngleDeg = 0f,
            isHorizontal = true,
            isLightTheme = true,
            focusSpotlightIntensity = 1f
        )
        val leftWing = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.sampleFor(
            offset = -2f,
            tiltAngleDeg = 65f,
            isHorizontal = true,
            isLightTheme = false,
            focusSpotlightIntensity = 1f,
            lightLeanX = -0.6f,
            lightLeanY = 0.7f
        )
        val rightWing = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.sampleFor(
            offset = 2f,
            tiltAngleDeg = -65f,
            isHorizontal = true,
            isLightTheme = false,
            focusSpotlightIntensity = 1f,
            lightLeanX = 0.6f,
            lightLeanY = 0.7f
        )
        val vertTop = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.sampleFor(
            offset = -1.5f,
            tiltAngleDeg = -65f,
            isHorizontal = false,
            isLightTheme = false,
            focusSpotlightIntensity = 1f,
            lightLeanX = 0.2f,
            lightLeanY = -0.5f
        )
        val reduced = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.sampleFor(
            offset = 1f,
            tiltAngleDeg = 0f,
            isHorizontal = true,
            isLightTheme = false,
            reduceMotion = true,
            focusSpotlightIntensity = 1f
        )

        val innerLeft = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.sampleFor(
            offset = -1f,
            tiltAngleDeg = 32f,
            isHorizontal = true,
            isLightTheme = false,
            focusSpotlightIntensity = 1f
        )

        // Softened overhead spotlight lights ONLY the center focused card (0.042f) with zero neighbor spill
        // onto ±1..±4 cards, while remaining off in Light mode and while spinning.
        assertEquals(0.042f, centerDark.spotlightAlpha, 0.001f)
        assertEquals(0f, centerLight.spotlightAlpha, 0.001f)
        assertEquals(0f, centerSpinning.spotlightAlpha, 0.0001f)
        assertEquals("±1 neighbor should have zero spotlight spill", 0f, innerLeft.spotlightAlpha, 0.0001f)
        assertTrue("±1 spotlight anchor still leans toward inner edge facing center", innerLeft.spotlightCenterX > centerDark.spotlightCenterX)
        assertEquals(0f, leftWing.spotlightAlpha, 0.0001f)
        assertEquals(0f, rightWing.spotlightAlpha, 0.0001f)
        assertEquals(0f, leftWing.sheenAlpha, 0.0001f)
        assertEquals(0f, rightWing.sheenAlpha, 0.0001f)
        assertEquals(0.50f, centerDark.spotlightCenterX, 0.001f)
        assertEquals(0f, centerDark.tiltSign, 0.001f)
        assertEquals(-1f, leftWing.tiltSign, 0.001f)
        assertEquals(1f, rightWing.tiltSign, 0.001f)

        // Spotlight center shifts gently opposite the directional light lean
        assertTrue(leftWing.spotlightCenterX > centerDark.spotlightCenterX)
        assertTrue(rightWing.spotlightCenterX < centerDark.spotlightCenterX)
        assertTrue(vertTop.spotlightCenterY > centerDark.spotlightCenterY)

        // Reduce motion locks spotlight center calmly near the top edge
        assertEquals(0.50f, reduced.spotlightCenterX, 0.001f)
        assertEquals(0.08f, reduced.spotlightCenterY, 0.001f)

        // Specular sheen responds strictly under the focused stage spotlight (zero spill on ±1..±4 wings)
        assertEquals(0f, innerLeft.sheenAlpha, 0.0001f)
        assertTrue(centerDark.sheenAlpha > centerSpinning.sheenAlpha)
        for (sample in listOf(centerDark, centerSpinning, centerLight, innerLeft, leftWing, rightWing, vertTop, reduced)) {
            assertTrue(sample.spotlightAlpha in 0f..0.125f)
            assertTrue(sample.sheenAlpha in 0f..0.12f)
            assertTrue(sample.rimEdgeAlpha in 0f..0.44f)
            assertTrue(
                "creaseShadeAlpha ${sample.creaseShadeAlpha} exceeded cap",
                sample.creaseShadeAlpha in 0f..com.kvn92.arcds.ui.components.CardSurfaceLightingMath.MAX_CREASE_SHADE_ALPHA
            )
            assertTrue(sample.spotlightCenterX in 0f..1f)
            assertTrue(sample.spotlightCenterY in 0f..1f)
            assertTrue(sample.sheenPosition in 0f..1f)
        }
    }

    @Test
    fun warmStageLightTintAndReflectionFalloffMatchSpec() {
        val pureBlue = Color(0xFF0000FF)
        val warmBase = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.computeStageLightTint(pureBlue, 0f)
        assertTrue("Expected warm white base (red > green > blue)", warmBase.red > warmBase.green && warmBase.green > warmBase.blue)
        val tint = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.computeStageLightTint(
            accent = pureBlue,
            accentWeight = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.STAGE_ACCENT_MIX_CARD_SPOT
        )
        assertTrue("Expected heavy console-accent tint (blue > red)", tint.blue > tint.red + 0.35f)
        assertTrue("Expected heavily toned-down red channel vs pure white", tint.red < 0.65f)

        assertEquals(0.30f, ReelCarouselMath.REFLECTION_HEIGHT_FRACTION, 0.0001f)
        assertEquals(0.70f, ReelCarouselMath.REFLECTION_TOP_ALPHA, 0.0001f)
        assertEquals(1.00f, ReelCarouselMath.reflectionDistanceWeight(0f), 0.001f)
        assertEquals(0.55f, ReelCarouselMath.reflectionDistanceWeight(1f), 0.001f)
        assertEquals(0.24f, ReelCarouselMath.reflectionDistanceWeight(2f), 0.001f)
        assertEquals(0.00f, ReelCarouselMath.reflectionDistanceWeight(2.5f), 0.001f)
        assertEquals(0.00f, ReelCarouselMath.reflectionDistanceWeight(3f), 0.001f)
        assertEquals(0.00f, ReelCarouselMath.reflectionDistanceWeight(4f), 0.001f)

        assertEquals(1.00f, ReelCarouselMath.reflectionIntensityFor(0f, 1f, isLightTheme = false), 0.001f)
        assertEquals(0.55f, ReelCarouselMath.reflectionIntensityFor(0f, 0f, isLightTheme = false), 0.001f)
        assertEquals(
            0.45f / 0.70f,
            ReelCarouselMath.reflectionIntensityFor(0f, 1f, isLightTheme = true),
            0.001f
        )
        assertEquals(0.00f, ReelCarouselMath.reflectionIntensityFor(4f, 1f, isLightTheme = false), 0.001f)
    }

    @Test
    fun dualSpotlightTrajectoryAndDirectionalShadowsRespondToSpinStopAndLightPosition() {
        val cycleMs = com.kvn92.arcds.ui.components.DualSpotlightTrajectory.CYCLE_DURATION_MS
        assertEquals(10_000L, cycleMs)
        assertEquals(0f, com.kvn92.arcds.ui.components.DualSpotlightTrajectory.phaseForUptimeMs(0L), 0.0001f)
        assertEquals(0f, com.kvn92.arcds.ui.components.DualSpotlightTrajectory.phaseForUptimeMs(cycleMs), 0.0001f)
        assertEquals(0.5f, com.kvn92.arcds.ui.components.DualSpotlightTrajectory.phaseForUptimeMs(cycleMs / 2L), 0.001f)

        for (step in 0..10) {
            val phase = step / 10f
            val spots = com.kvn92.arcds.ui.components.DualSpotlightTrajectory.sample(phase)
            assertTrue("x1 out of bounds at $phase: ${spots.x1}", spots.x1 in 0f..1f)
            assertTrue("y1 out of bounds at $phase: ${spots.y1}", spots.y1 in 0f..1f)
            assertTrue("x2 out of bounds at $phase: ${spots.x2}", spots.x2 in 0f..1f)
            assertTrue("y2 out of bounds at $phase: ${spots.y2}", spots.y2 in 0f..1f)
            val dx = spots.x1 - spots.x2
            val dy = spots.y1 - spots.y2
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            assertTrue("dual spotlights should stay separated at phase=$phase (dist=$dist)", dist > 0.25f)
        }

        val spotsStatic = com.kvn92.arcds.ui.components.DualSpotlightTrajectory.sample(
            com.kvn92.arcds.ui.components.DualSpotlightTrajectory.STATIC_PHASE
        )
        val wingSpin = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.computeShadowSample(
            offset = 2f,
            tiltAngleDeg = -65f,
            isHorizontal = true,
            focusSpotlightIntensity = 0f,
            cardNormX = 0.72f,
            cardNormY = 0.45f,
            dualSpotlights = spotsStatic,
            isLightTheme = false
        )
        val wingStop = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.computeShadowSample(
            offset = 2f,
            tiltAngleDeg = -65f,
            isHorizontal = true,
            focusSpotlightIntensity = 1f,
            cardNormX = 0.72f,
            cardNormY = 0.45f,
            dualSpotlights = spotsStatic,
            isLightTheme = false
        )
        val leftStop = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.computeShadowSample(
            offset = -2f,
            tiltAngleDeg = 65f,
            isHorizontal = true,
            focusSpotlightIntensity = 1f,
            cardNormX = 0.28f,
            cardNormY = 0.45f,
            dualSpotlights = spotsStatic,
            isLightTheme = false
        )

        // Spinning retains soft ambient depth; stopping with spotlight on deepens all 3 layers outward
        assertTrue(wingSpin.contactShadowAlpha > 0f)
        assertTrue(wingSpin.castPenumbraAlpha > 0f)
        assertTrue(wingSpin.neighborOcclusionAlpha > 0f)
        assertTrue(wingSpin.selfShadowAlpha > 0f)
        assertTrue(wingStop.contactShadowAlpha > wingSpin.contactShadowAlpha)
        assertTrue(wingStop.castPenumbraAlpha > wingSpin.castPenumbraAlpha)
        assertTrue(wingStop.neighborOcclusionAlpha > wingSpin.neighborOcclusionAlpha)
        assertTrue(wingStop.selfShadowAlpha > wingSpin.selfShadowAlpha)
        assertTrue(wingStop.spineShadowBoost > wingSpin.spineShadowBoost)
        assertTrue(abs(wingStop.castOffsetXFraction) > abs(wingSpin.castOffsetXFraction))

        // Outward directional cast direction: left wings cast left, right wings cast right
        assertTrue(leftStop.castOffsetXFraction < 0f)
        assertTrue(wingStop.castOffsetXFraction > 0f)

        // Background Dual Spotlights nudge cast shadow direction away from the light source
        val centerLeftLight = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.computeShadowSample(
            offset = 0f,
            tiltAngleDeg = 0f,
            isHorizontal = true,
            focusSpotlightIntensity = 1f,
            cardNormX = 0.5f,
            cardNormY = 0.5f,
            dualSpotlights = com.kvn92.arcds.ui.components.DualSpotlightPositions(0.1f, 0.3f, 0.2f, 0.7f)
        )
        val centerRightLight = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.computeShadowSample(
            offset = 0f,
            tiltAngleDeg = 0f,
            isHorizontal = true,
            focusSpotlightIntensity = 1f,
            cardNormX = 0.5f,
            cardNormY = 0.5f,
            dualSpotlights = com.kvn92.arcds.ui.components.DualSpotlightPositions(0.9f, 0.3f, 0.8f, 0.7f)
        )
        assertTrue(centerLeftLight.shadowDirX > 0f)
        assertTrue(centerRightLight.shadowDirX < 0f)
    }

    @Test
    fun visibleWindowIndicesCoverEveryCarouselAndCylinderSlotAcrossFractionalPositions() {
        val positions = listOf(0f, 0.49f, 0.51f, 3.5f, 29.49f)
        for (pos in positions) {
            val center = kotlin.math.round(pos).toInt().coerceIn(0, 29)
            val window = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.visibleWindowIndices(
                centerIndex = center,
                count = 30,
                halfWindow = ReelCarouselMath.MAX_RENDER_OFFSET,
                infiniteLoop = true
            )
            assertEquals(ReelCarouselMath.MAX_RENDER_OFFSET * 2 + 1, window.size)
            val reelSlots = ReelCarouselMath.visibleSlots(pos, count = 30, infiniteLoop = true).map { it.index }
            for (idx in reelSlots) {
                assertTrue("pos=$pos missing reel slot $idx from $window", idx in window)
            }
            assertEquals(window.size, window.toSet().size)
        }
        for (count in 1..13) {
            val window = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.visibleWindowIndices(
                centerIndex = 0,
                count = count,
                halfWindow = ReelCarouselMath.MAX_RENDER_OFFSET,
                infiniteLoop = count > 2
            )
            assertEquals((0 until count).toList(), window)
        }
        for (pos in listOf(0f, 0.49f, 0.51f, 5.5f, 11.49f)) {
            val center = kotlin.math.round(pos).toInt().coerceIn(0, 11)
            val cylWindow = com.kvn92.arcds.ui.components.CardSurfaceLightingMath.visibleWindowIndices(
                centerIndex = center,
                count = 12,
                halfWindow = 6,
                infiniteLoop = false
            )
            val cylSlots = CylinderListMath.visibleIndices(pos, count = 12)
            for (idx in cylSlots) {
                assertTrue("pos=$pos missing cylinder slot $idx from $cylWindow", idx in cylWindow)
            }
        }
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

    @Test
    fun consolePhysicalCatalog_coversAll55SystemsAndAccurateRatios() {
        val catalog = com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog()
        val allIds = catalog.allSpecs().map { it.info.id }
        assertEquals(55, allIds.size)
        assertEquals(55, com.kvn92.arcds.data.model.ConsolePhysicalCatalog.allSpecs().size)

        // Check representative North American retail box shapes
        val n64 = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("n64")
        val snes = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("snes")
        val xbox = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("xbox")
        val switchSpec = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("switch")
        val gba = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("gba")
        val saturn = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("saturn")
        val psx = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("psx")

        assertTrue("N64 must be wide landscape", n64.aspectRatio > 1.35f && n64.isLandscape)
        assertTrue("SNES must be wide landscape", snes.aspectRatio > 1.35f && snes.isLandscape)
        assertEquals(0.71f, xbox.aspectRatio, 0.02f)
        assertEquals(0.62f, switchSpec.aspectRatio, 0.02f)
        assertEquals(1.0f, gba.aspectRatio, 0.01f)
        assertEquals(0.66f, saturn.aspectRatio, 0.02f)
        assertTrue("PS1 jewel case must be wider than tall", psx.aspectRatio > 1.1f)
        assertEquals(3f, n64.cornerRadiusDp, 0.01f)
        assertEquals(5f, xbox.cornerRadiusDp, 0.01f)

        // Relative scale factor clamped safely for handhelds vs tall longboxes
        assertTrue(com.kvn92.arcds.data.model.ConsolePhysicalCatalog.relativeBoxScaleFactor(xbox) == 1.0f)
        assertTrue(com.kvn92.arcds.data.model.ConsolePhysicalCatalog.relativeBoxScaleFactor(saturn) > 1.0f)
        assertTrue(com.kvn92.arcds.data.model.ConsolePhysicalCatalog.relativeBoxScaleFactor(n64) in 0.65f..0.75f)
        assertTrue(com.kvn92.arcds.data.model.ConsolePhysicalCatalog.relativeBoxScaleFactor(gba) in 0.65f..0.75f)

        // Smart Fit +-15% boundary
        assertTrue(com.kvn92.arcds.data.model.ConsolePhysicalCatalog.shouldUseCropSmartFit(1.40f, 1.40f))
        assertFalse(com.kvn92.arcds.data.model.ConsolePhysicalCatalog.shouldUseCropSmartFit(1.25f, 1.40f))
        assertFalse(com.kvn92.arcds.data.model.ConsolePhysicalCatalog.shouldUseCropSmartFit(null, 1.40f))
        assertFalse(com.kvn92.arcds.data.model.ConsolePhysicalCatalog.shouldUseCropSmartFit(0.70f, 1.40f))
    }

    @Test
    fun sortAndOrderConsoleDeck_supportsAlphabeticalReleaseYearBrandAndType() {
        val items = listOf(
            LibraryDeckItem.BuiltInFolder(com.kvn92.arcds.data.model.BuiltInLibraryFolderKind.ALL, 10),
            LibraryDeckItem.ConsoleDeck(com.kvn92.arcds.data.model.ConsoleInfo("xbox", "Xbox", "XBOX", 2001, "Microsoft", "")),
            LibraryDeckItem.ConsoleDeck(com.kvn92.arcds.data.model.ConsoleInfo("switch", "Switch", "NSW", 2017, "Nintendo", "")),
            LibraryDeckItem.ConsoleDeck(com.kvn92.arcds.data.model.ConsoleInfo("arcade", "Arcade", "ARC", 1978, "Various", "")),
            LibraryDeckItem.ConsoleDeck(com.kvn92.arcds.data.model.ConsoleInfo("gba", "Game Boy Advance", "GBA", 2001, "Nintendo", "")),
            LibraryDeckItem.ConsoleDeck(com.kvn92.arcds.data.model.ConsoleInfo("ps2", "PlayStation 2", "PS2", 2000, "Sony", "")),
            LibraryDeckItem.ConsoleDeck(com.kvn92.arcds.data.model.ConsoleInfo("dreamcast", "Dreamcast", "DC", 1998, "Sega", ""))
        )

        val byBrand = InterchangeableLibraryLayoutMath.sortAndOrderConsoleDeck(items, ConsoleSortOrder.BRAND)
        assertTrue(byBrand.first() is LibraryDeckItem.BuiltInFolder)
        assertEquals(
            listOf("gba", "switch", "ps2", "dreamcast", "xbox", "arcade"),
            byBrand.filterIsInstance<LibraryDeckItem.ConsoleDeck>().map { it.console.id }
        )

        val byType = InterchangeableLibraryLayoutMath.sortAndOrderConsoleDeck(items, ConsoleSortOrder.CONSOLE_TYPE)
        assertTrue(byType.first() is LibraryDeckItem.BuiltInFolder)
        assertEquals(
            listOf("gba", "switch", "dreamcast", "ps2", "xbox", "arcade"),
            byType.filterIsInstance<LibraryDeckItem.ConsoleDeck>().map { it.console.id }
        )

        val byYear = InterchangeableLibraryLayoutMath.sortAndOrderConsoleDeck(items, ConsoleSortOrder.RELEASE_YEAR)
        assertEquals(
            listOf("arcade", "dreamcast", "ps2", "gba", "xbox", "switch"),
            byYear.filterIsInstance<LibraryDeckItem.ConsoleDeck>().map { it.console.id }
        )
    }

    @Test
    fun librarySortOption_consoleSortingAndPreferredBoxArtAndScreenScraperSplitWork() {
        assertTrue(com.kvn92.arcds.data.model.LibrarySortOption.CONSOLE in com.kvn92.arcds.data.model.LibrarySortOption.optionsFor(true))
        assertFalse(com.kvn92.arcds.data.model.LibrarySortOption.CONSOLE in com.kvn92.arcds.data.model.LibrarySortOption.optionsFor(false))
        assertTrue(com.kvn92.arcds.data.model.LibrarySortOption.CONSOLE in com.kvn92.arcds.data.model.LibrarySortOption.rommOptionsFor(true))
        assertFalse(com.kvn92.arcds.data.model.LibrarySortOption.CONSOLE in com.kvn92.arcds.data.model.LibrarySortOption.rommOptionsFor(false))

        val games = listOf(
            com.kvn92.arcds.data.model.GameItem("1", "xbox", "Halo", boxArtUrl = "2d.png", box3dArtUrl = "3d.png"),
            com.kvn92.arcds.data.model.GameItem("2", "gba", "Metroid", boxArtUrl = "2d_gba.png", box3dArtUrl = null)
        )
        val sortedByConsole = com.kvn92.arcds.core.system.LibraryQueryEngine.applySortAndFilter(
            games = games,
            sort = com.kvn92.arcds.data.model.LibrarySortOption.CONSOLE,
            filter = com.kvn92.arcds.data.model.LibraryFilterOption.ALL
        )
        assertEquals(listOf("gba", "xbox"), sortedByConsole.map { it.consoleId })

        assertEquals("3d.png", games[0].preferredBoxArt(prefer3dBoxArt = true))
        assertEquals("2d.png", games[0].preferredBoxArt(prefer3dBoxArt = false))
        assertEquals("2d_gba.png", games[1].preferredBoxArt(prefer3dBoxArt = true))

        val ssJson = """
            {"response":{"jeu":{"medias":[
              {"type":"box-2D","region":"us","url":"https://example.com/2d.png"},
              {"type":"box-3D","region":"us","url":"https://example.com/3d.png"},
              {"type":"box-2D-side","region":"us","url":"https://example.com/spine.png"}
            ]}}}
        """.trimIndent()
        val parsed = com.kvn92.arcds.data.remote.impl.ScreenScraperJsonParser.parseGameInfo(ssJson)
        assertNotNull(parsed)
        assertEquals("https://example.com/2d.png", parsed!!.boxArtUrl)
        assertEquals("https://example.com/3d.png", parsed.box3dArtUrl)
        assertEquals("https://example.com/spine.png", parsed.spineArtUrl)
    }

    @Test
    fun computeExactGridMetrics_autoSizesByConsoleBoxAspectWithoutCutoff() {
        val n64 = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("n64")
        val xbox = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("xbox")
        val sw = com.kvn92.arcds.data.model.ConsolePhysicalCatalog.boxSpecFor("switch")
        for (density in LibraryDisplayDensity.gridEntries) {
            val wideM = InterchangeableLibraryLayoutMath.computeExactGridMetrics(
                viewportWidthDp = 960f,
                viewportHeightDp = 500f,
                density = density,
                isSingleScreen = false,
                isGames = true,
                boxAspectOverride = n64.aspectRatio
            )
            val tallM = InterchangeableLibraryLayoutMath.computeExactGridMetrics(
                viewportWidthDp = 960f,
                viewportHeightDp = 500f,
                density = density,
                isSingleScreen = false,
                isGames = true,
                boxAspectOverride = xbox.aspectRatio
            )
            val slimM = InterchangeableLibraryLayoutMath.computeExactGridMetrics(
                viewportWidthDp = 960f,
                viewportHeightDp = 500f,
                density = density,
                isSingleScreen = false,
                isGames = true,
                boxAspectOverride = sw.aspectRatio
            )
            assertTrue("wide N64 tiles wider than tall Xbox tiles for $density", wideM.tileWidthDp > tallM.tileWidthDp)
            assertTrue("wide N64 fits fewer or equal cols than slim Switch for $density", wideM.columns <= slimM.columns)
            for (m in listOf(wideM, tallM, slimM)) {
                assertTrue(m.lockedWidthDp <= 960.01f)
                assertTrue(m.lockedHeightDp <= 500.01f)
                assertTrue(m.visibleRows >= 1)
            }
        }
    }

    @Test
    fun cylinderHeroPopOutAndNeighborPartingWork() {
        assertEquals(1.34f, CylinderListMath.CENTER_SCALE, 0.0001f)
        assertEquals(56f, CylinderListMath.CENTER_POP_Z_DP, 0.0001f)
        val radiusPx = 960f
        val popZPx = 168f
        val center = CylinderListMath.computeRowTransform(3, 3f, radiusPx, popZPx)!!
        val next = CylinderListMath.computeRowTransform(4, 3f, radiusPx, popZPx)!!
        val prev = CylinderListMath.computeRowTransform(2, 3f, radiusPx, popZPx)!!
        assertTrue("center scale ${center.scale} should exceed 1.34", center.scale > 1.34f)
        val rawSinY = radiusPx * kotlin.math.sin(Math.toRadians(CylinderListMath.ANGULAR_STEP_DEG.toDouble())).toFloat()
        assertTrue("neighbor +1 should part vertically past raw sinY ($rawSinY), got ${next.translationYPx}", next.translationYPx > rawSinY)
        assertTrue("neighbor -1 should part vertically past -raw sinY (-$rawSinY), got ${prev.translationYPx}", prev.translationYPx < -rawSinY)

        val outer = CylinderListMath.computeRowTransform(9, 3f, radiusPx, popZPx, spotlightIntensity = 1f)!!
        val centerScrolling = CylinderListMath.computeRowTransform(3, 3f, radiusPx, popZPx, spotlightIntensity = 0f)!!
        assertEquals(0f, center.dimOverlayAlpha, 0.0001f)
        assertTrue("±1 neighbor dim ${next.dimOverlayAlpha} should be >= 0.54", next.dimOverlayAlpha >= 0.54f)
        assertTrue("±1 neighbor dim ${prev.dimOverlayAlpha} should be >= 0.54", prev.dimOverlayAlpha >= 0.54f)
        assertTrue("step 6 outer dim ${outer.dimOverlayAlpha} should be >= 0.88", outer.dimOverlayAlpha >= 0.88f)
        assertEquals(0.48f, centerScrolling.dimOverlayAlpha, 0.001f)
    }

    @Test
    fun allFiftyFiveConsolesHaveCuratedBestGamesAndResolverMatchesOwnedRoms() {
        val allSpecs = com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog().allSpecs()
        assertEquals(55, allSpecs.size)
        for (spec in allSpecs) {
            val games = com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog.bestGamesFor(spec.info.id)
            assertTrue("console ${spec.info.id} must have >= 10 curated best games, got ${games.size}", games.size >= 10)
            for (g in games) {
                assertTrue("blank title for ${spec.info.id}", g.title.isNotBlank())
                assertTrue("invalid year for ${spec.info.id} ${g.title}", g.releaseYear >= 1970)
                assertTrue("blank genre for ${spec.info.id} ${g.title}", g.genre.isNotBlank())
            }
        }
        assertTrue(com.kvn92.arcds.ui.components.ConsoleBestGamesResolver.resolveForConsole(null).isEmpty())
        assertTrue(com.kvn92.arcds.ui.components.ConsoleBestGamesResolver.resolveForConsole("  ").isEmpty())

        val snesTop = com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog.bestGamesFor("snes").first()
        val owned = com.kvn92.arcds.data.model.GameItem(
            id = "owned-1",
            consoleId = "snes",
            title = "${snesTop.title} (USA) [!]",
            boxArtUrl = "2d_snes.png",
            box3dArtUrl = "3d_snes.png"
        )
        val resolved3d = com.kvn92.arcds.ui.components.ConsoleBestGamesResolver.resolveForConsole(
            consoleId = "snes",
            ownedGamesInConsole = listOf(owned),
            prefer3dBoxArt = true
        )
        assertTrue("Expected >= 10 resolved entries for snes, got ${resolved3d.size}", resolved3d.size >= 10)
        assertEquals("3d_snes.png", resolved3d.first().boxArtUrl)
        assertEquals(owned, resolved3d.first().ownedGame)
        assertNull(resolved3d[1].ownedGame)

        val resolved2d = com.kvn92.arcds.ui.components.ConsoleBestGamesResolver.resolveForConsole(
            consoleId = "snes",
            ownedGamesInConsole = listOf(owned),
            prefer3dBoxArt = false
        )
        assertEquals("2d_snes.png", resolved2d.first().boxArtUrl)
    }

    @Test
    fun lightThemeDisablesCardDarkeningDesaturationAndCylinderDimming() {
        assertEquals(0f, ReelCarouselMath.shadeAlphaFor(0f, isLightTheme = true), 0.0001f)
        assertEquals(0f, ReelCarouselMath.shadeAlphaFor(1f, isLightTheme = true), 0.0001f)
        assertEquals(0f, ReelCarouselMath.shadeAlphaFor(4f, isLightTheme = true), 0.0001f)

        assertEquals(0f, ReelCarouselMath.stageShadeAlphaFor(0f, spotlightIntensity = 0f, isLightTheme = true), 0.0001f)
        assertEquals(0f, ReelCarouselMath.stageShadeAlphaFor(2f, spotlightIntensity = 0f, isLightTheme = true), 0.0001f)
        assertEquals(0f, ReelCarouselMath.stageShadeAlphaFor(3f, spotlightIntensity = 1f, isLightTheme = true), 0.0001f)

        assertEquals(0f, ReelCarouselMath.desaturationFor(1f, isLightTheme = true), 0.0001f)
        assertEquals(0f, ReelCarouselMath.desaturationFor(4f, isLightTheme = true), 0.0001f)

        val centerScrolling = CylinderListMath.computeRowTransform(
            index = 3,
            visualPosition = 3f,
            radiusPx = 960f,
            centerPopZPx = 168f,
            spotlightIntensity = 0f,
            isLightTheme = true
        )!!
        val outerResting = CylinderListMath.computeRowTransform(
            index = 7,
            visualPosition = 3f,
            radiusPx = 960f,
            centerPopZPx = 168f,
            spotlightIntensity = 1f,
            isLightTheme = true
        )!!
        assertEquals(0f, centerScrolling.dimOverlayAlpha, 0.0001f)
        assertEquals(0f, outerResting.dimOverlayAlpha, 0.0001f)
    }
}
