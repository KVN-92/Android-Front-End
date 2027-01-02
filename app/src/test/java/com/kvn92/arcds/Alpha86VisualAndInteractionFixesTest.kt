package com.kvn92.arcds

import androidx.compose.ui.graphics.Color
import com.kvn92.arcds.core.input.RightStickVector
import com.kvn92.arcds.data.model.BoxCaseMaterial
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.ConsolePhysicalCatalog
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.ui.components.CardSurfaceLightingMath
import com.kvn92.arcds.ui.components.CompanionShowcaseLogic
import com.kvn92.arcds.ui.components.ConsoleBundledArtwork
import com.kvn92.arcds.ui.components.ConsoleDetailsViewportBudget
import com.kvn92.arcds.ui.components.ConsoleLogoGpuOffloadPolicy
import com.kvn92.arcds.ui.components.GameClearLogoPreset
import com.kvn92.arcds.ui.components.GameLogoOutlinePolicy
import com.kvn92.arcds.ui.components.PhysicalBox3DMath
import com.kvn92.arcds.ui.components.ReelCarouselMath
import com.kvn92.arcds.ui.theme.ArtworkProminentColorExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class Alpha86VisualAndInteractionFixesTest {

    @Test
    fun progressiveInwardTiltAndDeepDistanceFalloffAreMonotonic() {
        val h1 = abs(ReelCarouselMath.tiltAngleDegrees(1f, isHorizontal = true))
        val h2 = abs(ReelCarouselMath.tiltAngleDegrees(2f, isHorizontal = true))
        val h3 = abs(ReelCarouselMath.tiltAngleDegrees(3f, isHorizontal = true))
        val h4 = abs(ReelCarouselMath.tiltAngleDegrees(4f, isHorizontal = true))
        assertEquals(0f, ReelCarouselMath.tiltAngleDegrees(0f, isHorizontal = true), 0.001f)
        assertTrue("Expected 0 < h1 < h2 < h3 < h4 == 68, got $h1/$h2/$h3/$h4", h1 in 35f..42f && h1 < h2 && h2 < h3 && h3 < h4)
        assertEquals(68f, h4, 0.001f)
        assertEquals(-h2, ReelCarouselMath.tiltAngleDegrees(2f, isHorizontal = true), 0.001f)
        assertEquals(h2, ReelCarouselMath.tiltAngleDegrees(-2f, isHorizontal = true), 0.001f)

        val v1 = abs(ReelCarouselMath.tiltAngleDegrees(1f, isHorizontal = false))
        val v3 = abs(ReelCarouselMath.tiltAngleDegrees(3f, isHorizontal = false))
        val v4 = abs(ReelCarouselMath.tiltAngleDegrees(4f, isHorizontal = false))
        assertTrue(v1 < v3 && v3 < v4)

        assertTrue(ReelCarouselMath.shadeAlphaFor(1f) >= 0.55f)
        assertTrue(ReelCarouselMath.shadeAlphaFor(2f) >= 0.75f)
        assertTrue(ReelCarouselMath.shadeAlphaFor(3f) >= 0.85f)
        assertTrue(ReelCarouselMath.shadeAlphaFor(4f) >= 0.90f)
    }

    @Test
    fun widerStageSpotlightAndLowerWhiteSheenAreApplied() {
        assertTrue(CardSurfaceLightingMath.STAGE_BEAM_BOTTOM_HALF_FRAC >= 0.68f)
        assertTrue(CardSurfaceLightingMath.STAGE_POOL_RADIUS_X_FRAC >= 0.72f)

        val sample = CardSurfaceLightingMath.sampleFor(
            offset = 0f,
            tiltAngleDeg = 0f,
            isHorizontal = true,
            isLightTheme = false,
            focusSpotlightIntensity = 1f
        )
        assertTrue("Expected soft spotlightAlpha <= 0.05, got ${sample.spotlightAlpha}", sample.spotlightAlpha <= 0.05f)
        assertTrue("Expected soft sheenAlpha <= 0.03, got ${sample.sheenAlpha}", sample.sheenAlpha <= 0.03f)
    }

    @Test
    fun rightStickDeadzoneAndCubicResponseRampSmoothlyWithoutJump() {
        assertEquals(0.14f, RightStickVector.STICK_DEADZONE, 0.0001f)
        assertEquals(0.14f, PhysicalBox3DMath.STICK_DEADZONE, 0.0001f)
        assertEquals(0f, PhysicalBox3DMath.applyCubicStickResponse(0f), 0.0001f)
        assertEquals(0f, PhysicalBox3DMath.applyCubicStickResponse(0.14f), 0.0001f)
        assertEquals(0f, PhysicalBox3DMath.applyCubicStickResponse(-0.139f), 0.0001f)

        val justPast = PhysicalBox3DMath.applyCubicStickResponse(0.145f)
        assertTrue("Expected gentle micro-response just past deadzone, got $justPast", justPast in 0f..0.01f)
        assertEquals(1f, PhysicalBox3DMath.applyCubicStickResponse(1f), 0.0001f)
        assertEquals(-1f, PhysicalBox3DMath.applyCubicStickResponse(-1f), 0.0001f)

        val mid = PhysicalBox3DMath.applyCubicStickResponse(0.57f)
        assertTrue("Cubic response at midpoint should be softer than linear 0.5, got $mid", mid in 0.20f..0.30f)
    }

    @Test
    fun morphedBoxAspectAndAuthenticPlasticShellLipsMatchRealHardware() {
        val ps1Spec = ConsolePhysicalCatalog.boxSpecFor("ps1")
        val jpSquareAr = ConsolePhysicalCatalog.resolveMorphedBoxAspect(ps1Spec, imageAspectRatio = 1.0f)
        val naLongboxAr = ConsolePhysicalCatalog.resolveMorphedBoxAspect(ps1Spec, imageAspectRatio = 0.71f)
        assertEquals(1.0f, jpSquareAr, 0.03f)
        assertEquals(0.71f, naLongboxAr, 0.03f)
        assertEquals(ps1Spec.aspectRatio, ConsolePhysicalCatalog.resolveMorphedBoxAspect(ps1Spec, null), 0.0001f)

        assertTrue(ConsolePhysicalCatalog.shouldUseCropSmartFit(1.40f, 1.40f))
        assertFalse(ConsolePhysicalCatalog.shouldUseCropSmartFit(1.25f, 1.40f))
        assertFalse(ConsolePhysicalCatalog.shouldUseCropSmartFit(null, 1.40f))

        assertFalse(ConsolePhysicalCatalog.hasOuterPlasticCaseLip(BoxCaseMaterial.CARDBOARD))
        assertFalse(ConsolePhysicalCatalog.hasOuterPlasticCaseLip(BoxCaseMaterial.LONGBOX_CARDBOARD))
        assertTrue(ConsolePhysicalCatalog.hasOuterPlasticCaseLip(BoxCaseMaterial.DVD_KEEP_CASE))
        assertTrue(ConsolePhysicalCatalog.hasOuterPlasticCaseLip(BoxCaseMaterial.SWITCH_CASE))
        assertTrue(ConsolePhysicalCatalog.hasOuterPlasticCaseLip(BoxCaseMaterial.JEWEL_CASE))
        assertTrue(ConsolePhysicalCatalog.hasOuterPlasticCaseLip(BoxCaseMaterial.UMD_CASE))

        val xboxPlastic = ConsolePhysicalCatalog.authenticCasePlasticArgb("xbox", BoxCaseMaterial.DVD_KEEP_CASE)
        val ps4Plastic = ConsolePhysicalCatalog.authenticCasePlasticArgb("ps4", BoxCaseMaterial.BLU_RAY_CASE)
        val switchPlastic = ConsolePhysicalCatalog.authenticCasePlasticArgb("switch", BoxCaseMaterial.SWITCH_CASE)
        val wiiPlastic = ConsolePhysicalCatalog.authenticCasePlasticArgb("wii", BoxCaseMaterial.DVD_KEEP_CASE)
        val gcPlastic = ConsolePhysicalCatalog.authenticCasePlasticArgb("gc", BoxCaseMaterial.DVD_KEEP_CASE)
        assertNotEquals(xboxPlastic, ps4Plastic)
        assertNotEquals(ps4Plastic, switchPlastic)
        assertNotEquals(switchPlastic, wiiPlastic)
        assertNotEquals(wiiPlastic, gcPlastic)
    }

    @Test
    fun smartLogoOutlinesAndZeroGpuFboPolicyMatchContrastRules() {
        assertFalse(ConsoleLogoGpuOffloadPolicy.shouldUseGpuOutline(33))
        assertFalse(ConsoleLogoGpuOffloadPolicy.shouldUseGpuOutline(30))

        // Pure white on OLED and pure black on Light stay crisp without outline bloat.
        assertEquals(
            ConsoleBundledArtwork.LogoContrastOutline.NONE,
            ConsoleBundledArtwork.resolveLogoRenderSpec(ConsoleLogoVariant.WHITE, ConsoleThemePack.OLED, "snes").outline
        )
        assertEquals(
            ConsoleBundledArtwork.LogoContrastOutline.NONE,
            ConsoleBundledArtwork.resolveLogoRenderSpec(ConsoleLogoVariant.BLACK, ConsoleThemePack.LIGHT, "snes").outline
        )
        // Colored console logos always receive a thin opposite-contrast border.
        assertEquals(
            ConsoleBundledArtwork.LogoContrastOutline.THIN_WHITE,
            ConsoleBundledArtwork.resolveLogoRenderSpec(ConsoleLogoVariant.COLORED, ConsoleThemePack.DARK, "nes").outline
        )
        assertEquals(
            ConsoleBundledArtwork.LogoContrastOutline.THIN_BLACK,
            ConsoleBundledArtwork.resolveLogoRenderSpec(ConsoleLogoVariant.COLORED, ConsoleThemePack.LIGHT, "nes").outline
        )

        // Game Clear Logo smart luminance check.
        assertFalse(GameLogoOutlinePolicy.needsThinContrastOutline(minOpaqueLuma = 0.96f, maxOpaqueLuma = 1.0f, isLightSurface = false))
        assertTrue(GameLogoOutlinePolicy.needsThinContrastOutline(minOpaqueLuma = 0.25f, maxOpaqueLuma = 0.95f, isLightSurface = false))
        assertFalse(GameLogoOutlinePolicy.needsThinContrastOutline(minOpaqueLuma = 0.0f, maxOpaqueLuma = 0.08f, isLightSurface = true))
        assertTrue(GameLogoOutlinePolicy.needsThinContrastOutline(minOpaqueLuma = 0.05f, maxOpaqueLuma = 0.72f, isLightSurface = true))
    }

    @Test
    fun screen2DossierConstantsAndConsoleFramelessTelemetryBudgetFitOnOneScreen() {
        assertEquals(8_000L, CompanionShowcaseLogic.TOUCH_RESUME_PAUSE_MS)
        assertTrue(CompanionShowcaseLogic.YOUTUBE_MIN_ADVANCE_SEC >= 0.60)
        assertTrue(GameClearLogoPreset.COMPANION_DOSSIER.maxHeightDp >= 95f)

        val viewports = listOf(
            Triple(1280f, 720f, true),
            Triple(960f, 540f, true),
            Triple(854f, 480f, true),
            Triple(640f, 360f, false)
        )
        for ((w, h, fullScreen) in viewports) {
            val budget = ConsoleDetailsViewportBudget.solve(
                availWidthDp = w,
                availHeightDp = h,
                isFullScreenShowcase = fullScreen,
                hasStatsLine = fullScreen,
                bestGamesCount = 4,
                hideLogoHeader = false
            )
            assertTrue(
                "ConsoleDetailsViewportBudget overflowed at ${w}x$h (full=$fullScreen): used=${budget.totalUsedHeightDp}",
                budget.totalUsedHeightDp <= h + 0.5f
            )
        }
    }

    @Test
    fun artworkProminentColorExtractorIgnoresNeutralsAndPicksContrastingSecondaryHue() {
        // Pure neutral frame returns null.
        val neutral = IntArray(16 * 16) { i ->
            when (i % 3) {
                0 -> 0xFF050505.toInt()
                1 -> 0xFFFBFBFB.toInt()
                else -> 0xFF808080.toInt()
            }
        }
        assertNull(
            ArtworkProminentColorExtractor.extractContrastingProminentColor(
                neutral, 16, 16, Color(0xFF38BDF8)
            )
        )

        // Frame dominated by cobalt blue (matching PlayStation blue) with 25% vibrant amber-gold.
        val w = 20
        val h = 20
        val pixels = IntArray(w * h) { idx ->
            val y = idx / w
            if (y < 14) 0xFF1E56FF.toInt() else 0xFFFFB010.toInt()
        }
        val consoleBlue = Color(0xFF2563EB)
        val extracted = ArtworkProminentColorExtractor.extractContrastingProminentColor(
            pixels, w, h, consoleBlue
        )
        assertNotNull(extracted)
        val result = extracted!!
        // Should pick the contrasting warm amber-gold hue instead of duplicating console blue.
        assertTrue(
            "Expected warm contrasting secondary (r > b), got r=${result.red}, g=${result.green}, b=${result.blue}",
            result.red > result.blue + 0.35f
        )
    }
}
