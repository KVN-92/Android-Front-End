package com.kvn92.androidfrontend

import android.view.KeyEvent
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.InputSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ControllerInputRouterTest {

    @Test
    fun mapKeyCode_mapsFaceButtonsShouldersAndStart() {
        assertEquals(ControllerCommand.CONFIRM, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(ControllerCommand.BACK, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(ControllerCommand.PREV_HUB, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_L1))
        assertEquals(ControllerCommand.NEXT_HUB, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_R1))
        assertEquals(ControllerCommand.TOGGLE_QUICK_PANEL, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_START))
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
