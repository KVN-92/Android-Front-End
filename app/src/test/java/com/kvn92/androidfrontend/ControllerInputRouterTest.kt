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
}
