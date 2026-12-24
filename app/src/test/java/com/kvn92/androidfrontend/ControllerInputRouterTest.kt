package com.kvn92.androidfrontend

import android.view.KeyEvent
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.InputSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ControllerInputRouterTest {

    @Test
    fun mapKeyCode_mapsAllAynThorButtonsAndLeavesVolumeUntouched() {
        assertEquals(ControllerCommand.CONFIRM, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(ControllerCommand.BACK, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(ControllerCommand.ACTION_X, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_X))
        assertEquals(ControllerCommand.ACTION_Y, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_Y))
        assertEquals(ControllerCommand.PREV_HUB, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_L1))
        assertEquals(ControllerCommand.NEXT_HUB, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_R1))
        assertEquals(ControllerCommand.TRIGGER_L2, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_L2))
        assertEquals(ControllerCommand.TRIGGER_R2, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_R2))
        assertEquals(ControllerCommand.LEFT_STICK_CLICK, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_THUMBL))
        assertEquals(ControllerCommand.RIGHT_STICK_CLICK, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_THUMBR))
        assertEquals(ControllerCommand.SELECT, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_SELECT))
        assertEquals(ControllerCommand.TOGGLE_QUICK_PANEL, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_START))
        assertEquals(ControllerCommand.TOGGLE_QUICK_PANEL, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_MODE))
        assertEquals(ControllerCommand.HOME, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_HOME))
        assertNull(ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_VOLUME_UP))
    }

    @Test
    fun resolveAxisDirection_appliesHysteresisCorrectly() {
        assertEquals(
            ControllerCommand.MOVE_RIGHT,
            ControllerInputRouter.resolveAxisDirection(x = 0.7f, y = 0.0f, current = null)
        )
        assertNull(
            ControllerInputRouter.resolveAxisDirection(x = 0.4f, y = 0.0f, current = null)
        )
        assertEquals(
            ControllerCommand.MOVE_RIGHT,
            ControllerInputRouter.resolveAxisDirection(x = 0.35f, y = 0.0f, current = ControllerCommand.MOVE_RIGHT)
        )
        assertNull(
            ControllerInputRouter.resolveAxisDirection(x = 0.2f, y = 0.0f, current = ControllerCommand.MOVE_RIGHT)
        )
    }

    @Test
    fun resolveRightStickDirection_appliesHysteresisAndMapsCommands() {
        assertEquals(
            ControllerCommand.RIGHT_STICK_UP,
            ControllerInputRouter.resolveRightStickDirection(x = 0.0f, y = -0.8f, current = null)
        )
        assertEquals(
            ControllerCommand.RIGHT_STICK_UP,
            ControllerInputRouter.resolveRightStickDirection(x = 0.0f, y = -0.35f, current = ControllerCommand.RIGHT_STICK_UP)
        )
        assertNull(
            ControllerInputRouter.resolveRightStickDirection(x = 0.0f, y = -0.2f, current = ControllerCommand.RIGHT_STICK_UP)
        )
    }

    @Test
    fun virtualController_emitsUnifiedRoutedEvent() = runTest {
        val router = ControllerInputRouter(clockMs = { 1234L })
        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            router.events.first()
        }
        router.emitVirtual(ControllerCommand.CONFIRM)
        val event = eventDeferred.await()

        assertEquals(ControllerCommand.CONFIRM, event.command)
        assertEquals(InputSource.VIRTUAL_CONTROLLER, event.source)
    }

    @Test
    fun virtualSticks_emitUnifiedVirtualEvents() = runTest {
        val router = ControllerInputRouter(clockMs = { 2000L })
        val rightDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            router.events.first()
        }
        router.updateVirtualRightStick(x = 0.9f, y = 0.0f, scope = backgroundScope)
        val event = rightDeferred.await()
        router.cancelAxisRepeat()

        assertEquals(ControllerCommand.RIGHT_STICK_RIGHT, event.command)
        assertEquals(InputSource.VIRTUAL_CONTROLLER, event.source)
    }

    @Test
    fun systemBack_emitsBackCommandWithoutFinishing() = runTest {
        val router = ControllerInputRouter(clockMs = { 999L })
        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            router.events.first()
        }
        router.emitSystemBack()
        val event = eventDeferred.await()

        assertEquals(ControllerCommand.BACK, event.command)
        assertEquals(InputSource.SYSTEM_BACK, event.source)
    }

    @Test
    fun hardwareDedup_suppressesCrossSourceTriggerAndDirectionDuplicates() {
        var now = 1000L
        val router = ControllerInputRouter(clockMs = { now })

        // LT pressed: KeyEvent arrives first, MotionEvent axis arrives 20ms later -> suppressed
        assertEquals(true, router.emitHardware(ControllerCommand.TRIGGER_L2, InputSource.HARDWARE_KEY))
        now += 20L
        assertEquals(false, router.emitHardware(ControllerCommand.TRIGGER_L2, InputSource.HARDWARE_AXIS))

        // After dedup window expires, next press emits normally
        now += 300L
        assertEquals(true, router.emitHardware(ControllerCommand.TRIGGER_L2, InputSource.HARDWARE_AXIS))

        // Analog stick move emits AXIS, then synthetic DPAD KEY 15ms later -> suppressed
        now = 2000L
        assertEquals(true, router.emitHardware(ControllerCommand.MOVE_DOWN, InputSource.HARDWARE_AXIS))
        now += 15L
        assertEquals(false, router.emitHardware(ControllerCommand.MOVE_DOWN, InputSource.HARDWARE_KEY))

        // Intentional rapid same-source D-pad taps are NEVER suppressed
        now = 3000L
        assertEquals(true, router.emitHardware(ControllerCommand.MOVE_RIGHT, InputSource.HARDWARE_KEY))
        now += 40L
        assertEquals(true, router.emitHardware(ControllerCommand.MOVE_RIGHT, InputSource.HARDWARE_KEY))
    }

    @Test
    fun hardwareDpadHold_emitsImmediateStepSuppressesOsRepeatAcceleratesAndStopsOnRelease() = runTest {
        val router = ControllerInputRouter(clockMs = { testScheduler.currentTime })
        val received = mutableListOf<com.kvn92.androidfrontend.core.input.RoutedInputEvent>()
        val collectJob = async(start = CoroutineStart.UNDISPATCHED) {
            router.events.collect { received.add(it) }
        }

        // Initial key press emits 1 non-repeat event immediately.
        assertEquals(
            true,
            router.handleKeyCommand(
                command = ControllerCommand.MOVE_DOWN,
                isDown = true,
                isRelease = false,
                repeatCount = 0,
                scope = backgroundScope
            )
        )
        testScheduler.runCurrent()
        assertEquals(1, received.size)
        assertEquals(false, received[0].isRepeat)

        // OS flat auto-repeat (repeatCount > 0) is swallowed when coroutine scope drives acceleration.
        assertEquals(
            true,
            router.handleKeyCommand(
                command = ControllerCommand.MOVE_DOWN,
                isDown = true,
                isRelease = false,
                repeatCount = 1,
                scope = backgroundScope
            )
        )
        testScheduler.runCurrent()
        assertEquals(1, received.size)

        // Advance past initial 300ms delay -> first repeat arrives.
        testScheduler.advanceTimeBy(301L)
        testScheduler.runCurrent()
        assertEquals(2, received.size)
        assertEquals(true, received[1].isRepeat)

        // Advance well into Stage 3 glide -> many rapid repeat events emitted.
        testScheduler.advanceTimeBy(1200L)
        testScheduler.runCurrent()
        val countAtRelease = received.size
        assertTrue("Expected accelerated repeats during hold, got $countAtRelease", countAtRelease >= 10)

        // Releasing stops repeats immediately.
        assertEquals(
            true,
            router.handleKeyCommand(
                command = ControllerCommand.MOVE_DOWN,
                isDown = false,
                isRelease = true,
                repeatCount = 0,
                scope = backgroundScope
            )
        )
        testScheduler.advanceTimeBy(600L)
        testScheduler.runCurrent()
        assertEquals(countAtRelease, received.size)
        collectJob.cancel()
    }

    @Test
    fun virtualButtonHold_acceleratesDpadAndTriggerAndStopsOnRelease() = runTest {
        val router = ControllerInputRouter(clockMs = { testScheduler.currentTime })
        val received = mutableListOf<com.kvn92.androidfrontend.core.input.RoutedInputEvent>()
        val collectJob = async(start = CoroutineStart.UNDISPATCHED) {
            router.events.collect { received.add(it) }
        }

        // Virtual trigger hold (R2)
        router.onVirtualButtonPress(ControllerCommand.TRIGGER_R2, backgroundScope)
        testScheduler.runCurrent()
        assertEquals(1, received.size)
        assertEquals(ControllerCommand.TRIGGER_R2, received[0].command)
        assertEquals(false, received[0].isRepeat)

        testScheduler.advanceTimeBy(321L)
        testScheduler.runCurrent()
        assertEquals(2, received.size)
        assertEquals(true, received[1].isRepeat)

        router.onVirtualButtonRelease(ControllerCommand.TRIGGER_R2)
        testScheduler.advanceTimeBy(500L)
        testScheduler.runCurrent()
        assertEquals(2, received.size)

        // Virtual D-pad hold (MOVE_DOWN)
        router.onVirtualButtonPress(ControllerCommand.MOVE_DOWN, backgroundScope)
        testScheduler.runCurrent()
        assertEquals(3, received.size)
        testScheduler.advanceTimeBy(1500L)
        testScheduler.runCurrent()
        val afterDpadHold = received.size
        assertTrue("Expected accelerated virtual D-pad repeats, got $afterDpadHold", afterDpadHold >= 12)

        router.onVirtualButtonRelease(ControllerCommand.MOVE_DOWN)
        testScheduler.advanceTimeBy(500L)
        testScheduler.runCurrent()
        assertEquals(afterDpadHold, received.size)
        collectJob.cancel()
    }
}
