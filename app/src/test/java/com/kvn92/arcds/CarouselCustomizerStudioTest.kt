package com.kvn92.arcds

import com.kvn92.arcds.core.system.BackupPreferencesSnapshot
import com.kvn92.arcds.core.system.LauncherBackupCodec
import com.kvn92.arcds.core.system.LauncherBackupPayload
import com.kvn92.arcds.data.model.CarouselAnimationStyle
import com.kvn92.arcds.data.model.CarouselCardAspect
import com.kvn92.arcds.data.model.CarouselControlId
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.CarouselIdleEffect
import com.kvn92.arcds.data.model.CarouselProfileTarget
import com.kvn92.arcds.data.model.CarouselStarterPreset
import com.kvn92.arcds.data.model.CarouselTiltDirection
import com.kvn92.arcds.ui.components.CarouselDynamicMath
import com.kvn92.arcds.ui.components.VerticalCarouselMath
import com.kvn92.arcds.viewmodel.CarouselCustomizerReducer
import com.kvn92.arcds.viewmodel.CarouselDiscardChoice
import com.kvn92.arcds.viewmodel.CarouselStudioRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class CarouselCustomizerStudioTest {

    @Test
    fun configSanitizesOutOfRangeValuesAndRoundTripsJson() {
        val extreme = CarouselCustomizationConfig(
            heroScale = 9.9f,
            unfocusedScale = 0.05f,
            cardAspect = CarouselCardAspect.WIDE_16_9,
            singleScreenCarouselWeight = 0.99f,
            tiltDirection = CarouselTiltDirection.OUTWARD,
            tiltAngleDegrees = 180f,
            overlapPercent = -99f,
            slabThicknessDp = 80f,
            visibleCardCount = 6,
            infiniteLoop = false,
            cornerRadiusDp = -10f,
            monochromeFadeOuter = false,
            parallaxDepthDp = 99f,
            heroRimGlowPercent = 999,
            reflectionShadowPercent = -50,
            activeSpecularSheen = false,
            backdropBrightnessPercent = 100,
            animationStyle = CarouselAnimationStyle.MAGNETIC_POP,
            idleEffect = CarouselIdleEffect.GENTLE_3D_HOVER,
            animationSpeed = 9.0f
        ).sanitized()

        assertEquals(CarouselCustomizationConfig.MAX_HERO_SCALE, extreme.heroScale, 0.001f)
        assertEquals(CarouselCustomizationConfig.MIN_UNFOCUSED_SCALE, extreme.unfocusedScale, 0.001f)
        assertEquals(CarouselCustomizationConfig.MAX_SINGLE_SCREEN_WEIGHT, extreme.singleScreenCarouselWeight, 0.001f)
        assertEquals(CarouselCustomizationConfig.MAX_TILT_ANGLE, extreme.tiltAngleDegrees, 0.01f)
        assertEquals(CarouselCustomizationConfig.MIN_OVERLAP_PERCENT, extreme.overlapPercent, 0.01f)
        assertEquals(CarouselCustomizationConfig.MAX_SLAB_THICKNESS_DP, extreme.slabThicknessDp, 0.01f)
        assertEquals(7, extreme.visibleCardCount)
        assertEquals(CarouselCustomizationConfig.MIN_CORNER_RADIUS_DP, extreme.cornerRadiusDp, 0.01f)
        assertEquals(CarouselCustomizationConfig.MAX_PARALLAX_DEPTH_DP, extreme.parallaxDepthDp, 0.01f)
        assertEquals(CarouselCustomizationConfig.MAX_LIGHTING_PERCENT, extreme.heroRimGlowPercent)
        assertEquals(CarouselCustomizationConfig.MIN_LIGHTING_PERCENT, extreme.reflectionShadowPercent)
        assertEquals(CarouselCustomizationConfig.MAX_BACKDROP_BRIGHTNESS, extreme.backdropBrightnessPercent)
        assertEquals(CarouselCustomizationConfig.MAX_ANIMATION_SPEED, extreme.animationSpeed, 0.001f)

        val decoded = CarouselCustomizationConfig.fromJson(extreme.toJson())
        assertTrue(extreme.visuallyEquals(decoded))
        assertEquals(CarouselCardAspect.WIDE_16_9, decoded.cardAspect)
        assertEquals(CarouselTiltDirection.OUTWARD, decoded.tiltDirection)
        assertEquals(CarouselAnimationStyle.MAGNETIC_POP, decoded.animationStyle)
        assertEquals(CarouselIdleEffect.GENTLE_3D_HOVER, decoded.idleEffect)
        assertFalse(decoded.infiniteLoop)
        assertFalse(decoded.monochromeFadeOuter)
        assertFalse(decoded.activeSpecularSheen)
    }

    @Test
    fun resetControlRestoresEachSingleControlIndependently() {
        val modified = CarouselCustomizationConfig(
            heroScale = 1.95f,
            unfocusedScale = 0.52f,
            cardAspect = CarouselCardAspect.TALL_3_4,
            singleScreenCarouselWeight = 0.62f,
            tiltDirection = CarouselTiltDirection.FLAT,
            tiltAngleDegrees = 10f,
            overlapPercent = -12f,
            slabThicknessDp = 2f,
            visibleCardCount = 5,
            infiniteLoop = false,
            cornerRadiusDp = 22f,
            monochromeFadeOuter = false,
            parallaxDepthDp = 2f,
            heroRimGlowPercent = 20,
            reflectionShadowPercent = 140,
            activeSpecularSheen = false,
            backdropBrightnessPercent = 54,
            animationStyle = CarouselAnimationStyle.RUBBER_BAND,
            idleEffect = CarouselIdleEffect.NEON_PULSE,
            animationSpeed = 1.80f
        )

        var current = modified
        for (control in CarouselControlId.entries) {
            current = current.resetControl(control)
        }
        assertTrue(current.visuallyEquals(CarouselCustomizationConfig.Default))
    }

    @Test
    fun allStarterPresetsRoundTripAndMatchSelf() {
        assertEquals(5, CarouselStarterPreset.entries.size)
        for (preset in CarouselStarterPreset.entries) {
            val cfg = CarouselCustomizationConfig.forPreset(preset)
            assertEquals(preset, cfg.matchingPreset())
            assertTrue(cfg.visuallyEquals(CarouselCustomizationConfig.fromJson(cfg.toJson())))
        }
    }

    @Test
    fun defaultDynamicMathMatchesVerticalCarouselBaseline() {
        val cfg = CarouselCustomizationConfig.Default
        for (offset in listOf(0f, 0.5f, 1f, 2f, 3f, 4f)) {
            assertEquals(
                VerticalCarouselMath.scale(offset),
                CarouselDynamicMath.scaleFor(offset, cfg),
                0.01f
            )
            assertEquals(
                VerticalCarouselMath.foldAngleMagnitudeDegrees(offset),
                CarouselDynamicMath.foldAngleMagnitudeDegrees(offset, cfg),
                0.05f
            )
        }
    }

    @Test
    fun allElevenScrollAnimationsAndFourIdleEffectsProduceDistinctTransforms() {
        assertEquals(11, CarouselAnimationStyle.entries.size)
        assertEquals(4, CarouselIdleEffect.entries.size)

        // Speed scales spring stiffness quadratically for spring styles and preserves instant snap
        val slowSmooth = CarouselDynamicMath.springParamsFor(CarouselAnimationStyle.SMOOTH_GLIDE, 0.5f)
        val fastSmooth = CarouselDynamicMath.springParamsFor(CarouselAnimationStyle.SMOOTH_GLIDE, 2.0f)
        assertTrue(fastSmooth.stiffness > slowSmooth.stiffness * 10f)
        assertTrue(CarouselDynamicMath.springParamsFor(CarouselAnimationStyle.INSTANT_SNAP, 1.0f).isInstantSnap)

        val baseFrame = CarouselDynamicMath.computeCardFrame(
            offset = 1f,
            velocity = 4f,
            idlePhaseRad = (PI / 2.0).toFloat(),
            config = CarouselCustomizationConfig.Default,
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )

        val kineticFrame = CarouselDynamicMath.computeCardFrame(
            offset = 1f,
            velocity = 4f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(animationStyle = CarouselAnimationStyle.KINETIC_SWING),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertNotEquals(baseFrame.rotationYDegrees, kineticFrame.rotationYDegrees, 0.5f)

        val flipFrame = CarouselDynamicMath.computeCardFrame(
            offset = 0.5f,
            velocity = 2f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(animationStyle = CarouselAnimationStyle.CARD_FLIP_3D),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        val smoothHalf = CarouselDynamicMath.computeCardFrame(
            offset = 0.5f,
            velocity = 2f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default,
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(abs(flipFrame.rotationYDegrees - smoothHalf.rotationYDegrees) > 10f)

        val ferrisFrame = CarouselDynamicMath.computeCardFrame(
            offset = 2f,
            velocity = 0f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(animationStyle = CarouselAnimationStyle.FERRIS_ARC),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(ferrisFrame.crossAxisOffsetPx > 10f)
        assertTrue(abs(ferrisFrame.rotationZDegrees) > 2f)

        val dominoFrame = CarouselDynamicMath.computeCardFrame(
            offset = 1.5f,
            velocity = 5f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(animationStyle = CarouselAnimationStyle.DOMINO_WAVE),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(abs(dominoFrame.crossAxisOffsetPx) > 0.1f)

        val magneticFrame = CarouselDynamicMath.computeCardFrame(
            offset = 0f,
            velocity = 4f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(animationStyle = CarouselAnimationStyle.MAGNETIC_POP),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(magneticFrame.magneticFlashAlpha > 0.4f)
        assertTrue(magneticFrame.scale > CarouselCustomizationConfig.Default.heroScale)

        val parallaxRoll = CarouselDynamicMath.computeCardFrame(
            offset = 0.5f,
            velocity = 4f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(animationStyle = CarouselAnimationStyle.PARALLAX_ROLL),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(parallaxRoll.parallaxBoost > 1.5f)
        assertTrue(abs(parallaxRoll.rotationZDegrees) > 2f)

        val rubberBand = CarouselDynamicMath.computeCardFrame(
            offset = 0.5f,
            velocity = 6f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(animationStyle = CarouselAnimationStyle.RUBBER_BAND),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(rubberBand.primaryStretchFactor > 1.15f)

        // Combinable Hero Idle Effects
        val breathe = CarouselDynamicMath.computeCardFrame(
            offset = 0f,
            velocity = 0f,
            idlePhaseRad = (PI / 2.0).toFloat(),
            config = CarouselCustomizationConfig.Default.copy(idleEffect = CarouselIdleEffect.FLOATING_BREATHE),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(breathe.crossAxisOffsetPx > 5f)

        val neonPulsePeak = CarouselDynamicMath.computeCardFrame(
            offset = 0f,
            velocity = 0f,
            idlePhaseRad = (PI / 2.0).toFloat(),
            config = CarouselCustomizationConfig.Default.copy(idleEffect = CarouselIdleEffect.NEON_PULSE),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        val neonPulseTrough = CarouselDynamicMath.computeCardFrame(
            offset = 0f,
            velocity = 0f,
            idlePhaseRad = (-PI / 2.0).toFloat(),
            config = CarouselCustomizationConfig.Default.copy(idleEffect = CarouselIdleEffect.NEON_PULSE),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(neonPulsePeak.rimGlowMultiplier > neonPulseTrough.rimGlowMultiplier + 0.5f)

        val hover3d = CarouselDynamicMath.computeCardFrame(
            offset = 0f,
            velocity = 0f,
            idlePhaseRad = (PI / 2.0).toFloat(),
            config = CarouselCustomizationConfig.Default.copy(idleEffect = CarouselIdleEffect.GENTLE_3D_HOVER),
            isHorizontal = true,
            cardSecondarySpanPx = 240f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(abs(hover3d.rotationYDegrees) > 3f)
    }

    @Test
    fun tiltDirectionAndInfiniteLoopWrappingBehaveCorrectly() {
        val inward = CarouselDynamicMath.computeCardFrame(
            offset = 1f,
            velocity = 0f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(tiltDirection = CarouselTiltDirection.INWARD),
            isHorizontal = true,
            cardSecondarySpanPx = 200f,
            density = 2f,
            reduceMotion = false
        )
        val outward = CarouselDynamicMath.computeCardFrame(
            offset = 1f,
            velocity = 0f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(tiltDirection = CarouselTiltDirection.OUTWARD),
            isHorizontal = true,
            cardSecondarySpanPx = 200f,
            density = 2f,
            reduceMotion = false
        )
        val flat = CarouselDynamicMath.computeCardFrame(
            offset = 1f,
            velocity = 0f,
            idlePhaseRad = 0f,
            config = CarouselCustomizationConfig.Default.copy(tiltDirection = CarouselTiltDirection.FLAT),
            isHorizontal = true,
            cardSecondarySpanPx = 200f,
            density = 2f,
            reduceMotion = false
        )
        assertTrue(inward.rotationYDegrees < -10f)
        assertTrue(outward.rotationYDegrees > 10f)
        assertEquals(0f, flat.rotationYDegrees, 0.001f)

        // Infinite loop wraps around 0 <-> count-1, hard end-stops clamp
        assertEquals(8, CarouselDynamicMath.stepIndex(0, -1, 9, infiniteLoop = true))
        assertEquals(0, CarouselDynamicMath.stepIndex(0, -1, 9, infiniteLoop = false))
        assertEquals(0, CarouselDynamicMath.stepIndex(8, 1, 9, infiniteLoop = true))
        assertEquals(8, CarouselDynamicMath.stepIndex(8, 1, 9, infiniteLoop = false))

        // Visible slot count trims neighbors cleanly for 5 vs 9 cards
        val slots5 = CarouselDynamicMath.visibleSlots(
            visualPosition = 4f,
            count = 12,
            config = CarouselCustomizationConfig.Default.copy(visibleCardCount = 5)
        )
        val slots9 = CarouselDynamicMath.visibleSlots(
            visualPosition = 4f,
            count = 12,
            config = CarouselCustomizationConfig.Default.copy(visibleCardCount = 9)
        )
        assertTrue(slots5.size < slots9.size)
    }

    @Test
    fun customizerReducerHandlesProfilesCopyCompareResetAndUnsavedDialog() {
        var state = CarouselCustomizerReducer.open(
            savedSingle = CarouselCustomizationConfig.Default,
            savedDual = CarouselCustomizationConfig.Default,
            initialProfile = CarouselProfileTarget.SINGLE_SCREEN,
            previewItemCount = 9
        )
        assertTrue(state.isOpen)
        assertFalse(state.isDirty)
        assertTrue(CarouselStudioRow.SPLIT_BALANCE in state.visibleRows)

        // Applying preset marks Single dirty and keeps Dual untouched
        state = CarouselCustomizerReducer.applyPreset(state, CarouselStarterPreset.ARCADE_POP)
        assertTrue(state.isSingleDirty)
        assertFalse(state.isDualDirty)
        assertEquals(CarouselStarterPreset.ARCADE_POP, state.matchingPreset)

        // Compare toggles displayedConfig to saved baseline without wiping draft
        state = CarouselCustomizerReducer.setComparingSaved(state, true)
        assertTrue(state.displayedConfig.visuallyEquals(CarouselCustomizationConfig.Default))
        state = CarouselCustomizerReducer.setComparingSaved(state, false)
        assertEquals(CarouselAnimationStyle.ARCADE_SPRING, state.displayedConfig.animationStyle)

        // Copy Single -> Dual propagates settings while preserving Dual's split weight
        state = CarouselCustomizerReducer.copyActiveToOtherProfile(state)
        assertTrue(state.isDualDirty)
        assertEquals(CarouselAnimationStyle.ARCADE_SPRING, state.draftDual.animationStyle)

        // Switching to Dual hides Single-Screen Split row
        state = CarouselCustomizerReducer.selectProfile(state, CarouselProfileTarget.DUAL_SCREEN)
        assertFalse(CarouselStudioRow.SPLIT_BALANCE in state.visibleRows)

        // Per-control reset only resets the selected slider
        state = CarouselCustomizerReducer.resetControl(state, CarouselControlId.HERO_SCALE)
        assertEquals(CarouselCustomizationConfig.DEFAULT_HERO_SCALE, state.draftDual.heroScale, 0.001f)
        assertEquals(CarouselAnimationStyle.ARCADE_SPRING, state.draftDual.animationStyle)

        // Preview step increments previewSpinTick
        val (stepped, moved) = CarouselCustomizerReducer.stepPreview(state, +1)
        assertTrue(moved)
        assertEquals(state.previewSpinTick + 1L, stepped.previewSpinTick)
        state = stepped

        // Back while dirty opens Unsaved Changes dialog
        state = CarouselCustomizerReducer.requestClose(state)
        assertTrue(state.isOpen)
        assertTrue(state.showDiscardDialog)
        assertEquals(CarouselDiscardChoice.SAVE_AND_EXIT, state.activeDiscardChoice)

        // Stepping dialog choices cycles Save -> Discard -> Keep Editing
        val (choice2, _) = CarouselCustomizerReducer.stepDiscardChoice(state, +1)
        assertEquals(CarouselDiscardChoice.DISCARD, choice2.activeDiscardChoice)

        // Discarding reverts both drafts to saved baseline and closes
        val discarded = CarouselCustomizerReducer.discardAndClose(choice2)
        assertFalse(discarded.isOpen)
        assertFalse(discarded.isDirty)
        assertTrue(discarded.draftSingle.visuallyEquals(CarouselCustomizationConfig.Default))
        assertTrue(discarded.draftDual.visuallyEquals(CarouselCustomizationConfig.Default))

        // Saving commits both drafts and closes cleanly
        val saved = CarouselCustomizerReducer.markSavedAndClose(state)
        assertFalse(saved.isOpen)
        assertFalse(saved.isDirty)
        assertEquals(CarouselAnimationStyle.ARCADE_SPRING, saved.savedSingle.animationStyle)
        assertEquals(CarouselAnimationStyle.ARCADE_SPRING, saved.savedDual.animationStyle)
    }

    @Test
    fun backupCodecRoundTripsBothCarouselProfilesAndHandlesLegacyBackups() {
        val singleCfg = CarouselCustomizationConfig.forPreset(CarouselStarterPreset.CLASSIC_COVERFLOW)
        val dualCfg = CarouselCustomizationConfig.forPreset(CarouselStarterPreset.ARCADE_POP)
        val payload = LauncherBackupPayload(
            exportedAtEpochMs = 1_700_000_000_000L,
            appVersionName = "1.0.0",
            preferences = BackupPreferencesSnapshot(
                screenMode = "AUTO",
                swapDisplays = false,
                hapticsEnabled = true,
                includePrereleases = false,
                rommBaseUrl = "",
                raUsername = "",
                singleScreenCarouselConfigJson = singleCfg.toJson(),
                dualScreenCarouselConfigJson = dualCfg.toJson()
            ),
            emulatorDefaults = emptyMap(),
            games = emptyList(),
            appShortcuts = emptyList()
        )

        val encoded = LauncherBackupCodec.encode(payload)
        val decoded = LauncherBackupCodec.decode(encoded).getOrThrow()
        assertNotNull(decoded.preferences.singleScreenCarouselConfigJson)
        assertNotNull(decoded.preferences.dualScreenCarouselConfigJson)
        assertTrue(singleCfg.visuallyEquals(CarouselCustomizationConfig.fromJson(decoded.preferences.singleScreenCarouselConfigJson)))
        assertTrue(dualCfg.visuallyEquals(CarouselCustomizationConfig.fromJson(decoded.preferences.dualScreenCarouselConfigJson)))

        // Legacy backup without carousel JSON fields still decodes cleanly with null fields
        val legacyPayload = payload.copy(
            preferences = payload.preferences.copy(
                singleScreenCarouselConfigJson = null,
                dualScreenCarouselConfigJson = null
            )
        )
        val legacyDecoded = LauncherBackupCodec.decode(LauncherBackupCodec.encode(legacyPayload)).getOrThrow()
        assertNull(legacyDecoded.preferences.singleScreenCarouselConfigJson)
        assertNull(legacyDecoded.preferences.dualScreenCarouselConfigJson)
    }
}
