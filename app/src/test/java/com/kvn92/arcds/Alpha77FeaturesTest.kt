package com.kvn92.arcds

import android.content.ContextWrapper
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.ControllerInputRouter
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.input.InputSource
import com.kvn92.arcds.core.system.AndroidSystemBridge
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.ui.components.PhysicalBox3DMath
import com.kvn92.arcds.ui.components.ReelCarouselMath
import com.kvn92.arcds.viewmodel.HubInputHandler
import com.kvn92.arcds.viewmodel.LauncherSessionCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Alpha77FeaturesTest {

    @Test
    fun spotlightFadeTimingsAndWeightedSpringMatchSpec() {
        assertEquals(135, ReelCarouselMath.SPOTLIGHT_FADE_OUT_MS)
        assertEquals(850, ReelCarouselMath.SPOTLIGHT_FADE_IN_MS)
        assertEquals(0.62f, ReelCarouselMath.COVER_FLOW_SPRING_DAMPING, 0.0001f)
        assertEquals(195f, ReelCarouselMath.COVER_FLOW_SPRING_STIFFNESS, 0.0001f)
        assertEquals(0f, ReelCarouselMath.DESATURATION_MAX, 0.0001f)
    }

    @Test
    fun physicalBox3DZoomAndNonStickingInspectionLoopWork() {
        // RT zooms smoothly up to MAX_ZOOM (2.0x)
        var zoom = PhysicalBox3DMath.MIN_ZOOM
        repeat(40) {
            zoom = PhysicalBox3DMath.stepInspectionZoom(zoom, netTriggerInput = 1f, dtSec = 0.04f)
        }
        assertEquals(PhysicalBox3DMath.MAX_ZOOM, zoom, 0.0001f)

        // Deadzone input does not drift zoom
        val unchanged = PhysicalBox3DMath.stepInspectionZoom(1.42f, netTriggerInput = 0.05f, dtSec = 0.04f)
        assertEquals(1.42f, unchanged, 0.0001f)

        // LT zooms back down to MIN_ZOOM (1.0x)
        repeat(40) {
            zoom = PhysicalBox3DMath.stepInspectionZoom(zoom, netTriggerInput = -1f, dtSec = 0.04f)
        }
        assertEquals(PhysicalBox3DMath.MIN_ZOOM, zoom, 0.0001f)

        // Inspecting flag covers both rotation and zoom close-up
        assertFalse(PhysicalBox3DMath.isInspecting(0f, 0f, 1.0f))
        assertTrue(PhysicalBox3DMath.isInspecting(12f, 0f, 1.0f))
        assertTrue(PhysicalBox3DMath.isInspecting(0f, 0f, 1.25f))

        // At 180° back cover detent with idle stick/triggers, loop stops cleanly (no wasted frames)
        assertFalse(
            PhysicalBox3DMath.shouldContinueInspectionLoop(
                yawDeg = 180f,
                pitchDeg = 0f,
                zoom = 1.0f,
                stickActive = false,
                triggerActive = false
            )
        )
        // Moving stick OR pulling LT/RT from 180°/90° detent immediately resumes inspection loop
        assertTrue(
            PhysicalBox3DMath.shouldContinueInspectionLoop(
                yawDeg = 180f,
                pitchDeg = 0f,
                zoom = 1.0f,
                stickActive = true,
                triggerActive = false
            )
        )
        assertTrue(
            PhysicalBox3DMath.shouldContinueInspectionLoop(
                yawDeg = 90f,
                pitchDeg = 0f,
                zoom = 1.5f,
                stickActive = false,
                triggerActive = true
            )
        )
        // Easing toward detent stays running until settled
        assertTrue(
            PhysicalBox3DMath.shouldContinueInspectionLoop(
                yawDeg = 172f,
                pitchDeg = 0f,
                zoom = 1.0f,
                stickActive = false,
                triggerActive = false
            )
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun controllerInputRouterCapturesAnalogAndDigitalTriggerZoomAndSuppressesDiscreteEmits() = runTest {
        val router = ControllerInputRouter()
        val emitted = mutableListOf<ControllerCommand>()
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            router.events.collect { emitted += it.command }
        }
        router.captureRightStickFor3dBox = { true }

        // Analog RT zooms in with zero discrete TRIGGER_R2 event
        router.handleTriggerAxis(l2Value = 0f, r2Value = 0.78f, source = InputSource.HARDWARE_AXIS, scope = backgroundScope)
        assertEquals(0.78f, router.triggerZoomVector.value.rightTrigger, 0.001f)
        assertEquals(0f, router.triggerZoomVector.value.leftTrigger, 0.001f)
        assertEquals(0.78f, router.triggerZoomVector.value.netZoomInput, 0.001f)
        assertTrue(router.triggerZoomVector.value.isActive)
        assertTrue(emitted.isEmpty())

        // Digital LT key press overrides left trigger to 1.0f
        router.handleKeyCommand(
            command = ControllerCommand.TRIGGER_L2,
            isDown = true,
            isRelease = false,
            repeatCount = 0,
            scope = backgroundScope
        )
        assertEquals(1f, router.triggerZoomVector.value.leftTrigger, 0.001f)
        assertEquals(-0.22f, router.triggerZoomVector.value.netZoomInput, 0.001f)
        assertTrue(emitted.isEmpty())

        // Releasing LT clears digital left trigger
        router.handleKeyCommand(
            command = ControllerCommand.TRIGGER_L2,
            isDown = false,
            isRelease = true,
            repeatCount = 0,
            scope = backgroundScope
        )
        assertEquals(0f, router.triggerZoomVector.value.leftTrigger, 0.001f)

        // cancelAxisRepeat resets both analog & digital trigger zoom state
        router.cancelAxisRepeat()
        assertEquals(0f, router.triggerZoomVector.value.leftTrigger, 0.0001f)
        assertEquals(0f, router.triggerZoomVector.value.rightTrigger, 0.0001f)
        assertFalse(router.triggerZoomVector.value.isActive)

        // Outside 3D box carousel, discrete trigger events fire normally
        router.captureRightStickFor3dBox = { false }
        router.handleTriggerAxis(l2Value = 0.9f, r2Value = 0f, source = InputSource.HARDWARE_AXIS, scope = backgroundScope)
        runCurrent()
        assertTrue(ControllerCommand.TRIGGER_L2 in emitted)
        router.cancelAxisRepeat()
        collectJob.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun backResetsActive3dBoxInspectionBeforeExitingGamesToConsoles() = runTest {
        val router = ControllerInputRouter()
        var backToConsolesCalls = 0
        val context = ContextWrapper(null)
        val haptics = HapticFeedbackController(context)
        val bridge = AndroidSystemBridge(context)
        val coordScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            val coordinator = LauncherSessionCoordinator(
                inputRouter = router,
                haptics = haptics,
                systemBridge = bridge,
                scope = coordScope
            )
            coordinator.registerHandler(
                LauncherHub.LIBRARY,
                object : HubInputHandler {
                    override fun onDirectionOrConfirm(command: ControllerCommand) = Unit
                    override fun onSecondaryAction(command: ControllerCommand, isRepeat: Boolean) = Unit
                    override fun onBack(): Boolean {
                        backToConsolesCalls++
                        return true
                    }
                }
            )
            coordinator.is3dBoxCarouselActiveProvider = { true }
            coordinator.set3dBoxRotatedFromFront(true)

            val initialPulse = coordinator.box3dResetPulse.value
            coordinator.dispatchCommand(ControllerCommand.BACK, isRepeat = false)
            assertEquals(initialPulse + 1L, coordinator.box3dResetPulse.value)
            assertEquals("First B should reset 3D box without exiting to Consoles", 0, backToConsolesCalls)

            // Once box reports back at resting front / 1x zoom, second B exits to Consoles normally
            coordinator.set3dBoxRotatedFromFront(false)
            coordinator.dispatchCommand(ControllerCommand.BACK, isRepeat = false)
            assertEquals(1, backToConsolesCalls)
        } finally {
            coordScope.cancel()
        }
    }

    @Test
    fun wakeFocusRecoveryPolicyGatesReclaimCorrectly() {
        assertTrue(
            WakeFocusRecoveryPolicy.shouldAttemptWindowFocusReclaim(
                isResumed = true,
                hasWindowFocus = false,
                isKeyguardLocked = false,
                isLaunchHandoffInFlight = false,
                hasPendingSettingsStep = false,
                elapsedSinceLastReclaimMs = 1500L
            )
        )
        assertFalse(
            WakeFocusRecoveryPolicy.shouldAttemptWindowFocusReclaim(
                isResumed = true,
                hasWindowFocus = true,
                isKeyguardLocked = false,
                isLaunchHandoffInFlight = false,
                hasPendingSettingsStep = false,
                elapsedSinceLastReclaimMs = 5000L
            )
        )
        assertFalse(
            WakeFocusRecoveryPolicy.shouldAttemptWindowFocusReclaim(
                isResumed = true,
                hasWindowFocus = false,
                isKeyguardLocked = true,
                isLaunchHandoffInFlight = false,
                hasPendingSettingsStep = false,
                elapsedSinceLastReclaimMs = 5000L
            )
        )
        assertFalse(
            WakeFocusRecoveryPolicy.shouldAttemptWindowFocusReclaim(
                isResumed = true,
                hasWindowFocus = false,
                isKeyguardLocked = false,
                isLaunchHandoffInFlight = true,
                hasPendingSettingsStep = false,
                elapsedSinceLastReclaimMs = 5000L
            )
        )
        assertFalse(
            WakeFocusRecoveryPolicy.shouldAttemptWindowFocusReclaim(
                isResumed = true,
                hasWindowFocus = false,
                isKeyguardLocked = false,
                isLaunchHandoffInFlight = false,
                hasPendingSettingsStep = false,
                elapsedSinceLastReclaimMs = 600L
            )
        )
    }
}
