package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardController
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardKey
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardKeySet
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardShiftMode
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardSubmitRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsoleKeyboardControllerTest {

    @Test
    fun openNavigatesWrapsTypesBackspacesAndSpaces() {
        val updates = mutableListOf<String>()
        var ticks = 0
        var confirms = 0
        val controller = ConsoleKeyboardController(
            onTick = { ticks += 1 },
            onConfirm = { confirms += 1 }
        )

        controller.open(
            fieldId = "search",
            title = "Search",
            initialText = "ab",
            submitRole = ConsoleKeyboardSubmitRole.SEARCH,
            onTextChanged = { updates += it }
        )
        assertTrue(controller.state.value.isOpen)
        assertEquals(2, controller.state.value.cursorIndex)
        assertEquals(2, controller.state.value.focusedRow)
        assertEquals(0, controller.state.value.focusedCol)
        assertEquals(1, confirms)

        // Left wrap on row 2 ("q" -> "p")
        controller.handleCommand(ControllerCommand.MOVE_LEFT)
        assertEquals(9, controller.state.value.focusedCol)
        controller.handleCommand(ControllerCommand.CONFIRM)
        assertEquals("abp", controller.state.value.text)

        // Right wrap back to "q"
        controller.handleCommand(ControllerCommand.MOVE_RIGHT)
        assertEquals(0, controller.state.value.focusedCol)
        controller.handleCommand(ControllerCommand.CONFIRM)
        assertEquals("abpq", controller.state.value.text)

        // Y inserts space, X backspaces
        controller.handleCommand(ControllerCommand.ACTION_Y)
        assertEquals("abpq ", controller.state.value.text)
        controller.handleCommand(ControllerCommand.ACTION_X)
        assertEquals("abpq", controller.state.value.text)
        assertTrue(ticks > 0)
        assertEquals("abpq", updates.last())
    }

    @Test
    fun cursorMovementAllowsMidStringInsertAndShiftSymbolsCycle() {
        val controller = ConsoleKeyboardController()
        controller.open(
            fieldId = "url",
            title = "Server URL",
            initialText = "hd",
            onTextChanged = {}
        )

        // Move cursor left once (between 'h' and 'd'), then cycle LT -> SHIFT_ONCE
        controller.handleCommand(ControllerCommand.PREV_HUB)
        assertEquals(1, controller.state.value.cursorIndex)
        controller.handleCommand(ControllerCommand.TRIGGER_L2)
        assertEquals(ConsoleKeyboardShiftMode.SHIFT_ONCE, controller.state.value.shiftMode)

        // Focused key at (2, 0) is now "Q"; pressing CONFIRM inserts 'Q' mid-string and drops back to LOWER
        controller.handleCommand(ControllerCommand.CONFIRM)
        assertEquals("hQd", controller.state.value.text)
        assertEquals(2, controller.state.value.cursorIndex)
        assertEquals(ConsoleKeyboardShiftMode.LOWER, controller.state.value.shiftMode)

        // Move cursor right to end
        controller.handleCommand(ControllerCommand.NEXT_HUB)
        assertEquals(3, controller.state.value.cursorIndex)

        // Cycle to CAPS_LOCK and confirm it stays sticky
        controller.handleCommand(ControllerCommand.TRIGGER_L2)
        controller.handleCommand(ControllerCommand.TRIGGER_L2)
        assertEquals(ConsoleKeyboardShiftMode.CAPS_LOCK, controller.state.value.shiftMode)
        controller.handleCommand(ControllerCommand.CONFIRM)
        assertEquals("hQdQ", controller.state.value.text)
        assertEquals(ConsoleKeyboardShiftMode.CAPS_LOCK, controller.state.value.shiftMode)

        // RT toggles symbols
        controller.handleCommand(ControllerCommand.TRIGGER_R2)
        assertEquals(ConsoleKeyboardKeySet.SYMBOLS, controller.state.value.keySet)
        controller.handleCommand(ControllerCommand.CONFIRM)
        assertEquals("hQdQ-", controller.state.value.text)
        controller.handleCommand(ControllerCommand.TRIGGER_R2)
        assertEquals(ConsoleKeyboardKeySet.LETTERS, controller.state.value.keySet)
    }

    @Test
    fun quickKeysPasteClearAndRevertWork() {
        var clipboard = "myhost:8080"
        val controller = ConsoleKeyboardController(readClipboardText = { clipboard })
        controller.open(
            fieldId = "romm",
            title = "RomM URL",
            initialText = "initial",
            onTextChanged = {}
        )

        val row0 = ConsoleKeyboardController.rowsForState(controller.state.value).first()
        val clearCol = row0.indexOf(ConsoleKeyboardKey.Clear)
        val httpsCol = row0.indexOf(ConsoleKeyboardKey.Text("https://"))
        val pasteCol = row0.indexOf(ConsoleKeyboardKey.Paste)
        val comCol = row0.indexOf(ConsoleKeyboardKey.Text(".com"))
        val revertCol = row0.indexOf(ConsoleKeyboardKey.Revert)

        controller.pressKeyAt(0, clearCol)
        assertEquals("", controller.state.value.text)

        controller.pressKeyAt(0, httpsCol)
        controller.pressKeyAt(0, pasteCol)
        assertEquals("https://myhost:8080", controller.state.value.text)

        controller.pressKeyAt(0, comCol)
        assertEquals("https://myhost:8080.com", controller.state.value.text)

        clipboard = "other"
        controller.pressKeyAt(0, revertCol)
        assertEquals("initial", controller.state.value.text)
        assertEquals("initial".length, controller.state.value.cursorIndex)
    }

    @Test
    fun startJumpsToSubmitThenSubmitsAndBClosesKeepingText() {
        var submitted: String? = null
        var closedCount = 0
        val controller = ConsoleKeyboardController()
        controller.open(
            fieldId = "user",
            title = "Username",
            initialText = "player",
            submitRole = ConsoleKeyboardSubmitRole.DONE,
            onTextChanged = {},
            onSubmit = { submitted = it },
            onClosed = { closedCount += 1 }
        )

        // First Start jumps to Submit key (bottom-right)
        controller.handleCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
        val rows = ConsoleKeyboardController.rowsForState(controller.state.value)
        assertTrue(controller.state.value.isOpen)
        assertEquals(rows.lastIndex, controller.state.value.focusedRow)
        assertEquals(rows.last().lastIndex, controller.state.value.focusedCol)

        // Second Start submits
        controller.handleCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
        assertFalse(controller.state.value.isOpen)
        assertEquals("player", submitted)

        // B closes and preserves typed text
        var keptText = "old"
        controller.open(
            fieldId = "note",
            title = "Note",
            initialText = "old",
            onTextChanged = { keptText = it },
            onClosed = { closedCount += 1 }
        )
        controller.handleCommand(ControllerCommand.CONFIRM) // 'q'
        controller.handleCommand(ControllerCommand.BACK)
        assertFalse(controller.state.value.isOpen)
        assertEquals("oldq", keptText)
        assertEquals(1, closedCount)
    }

    @Test
    fun chainedNextOpenSurvivesSubmitCleanup() {
        var secondSubmitted: String? = null
        val controller = ConsoleKeyboardController()
        controller.open(
            fieldId = "field_1",
            title = "Server URL",
            initialText = "https://romm.local",
            submitRole = ConsoleKeyboardSubmitRole.NEXT,
            onTextChanged = {},
            onSubmit = {
                controller.open(
                    fieldId = "field_2",
                    title = "API Token",
                    initialText = "tok",
                    isSecret = true,
                    submitRole = ConsoleKeyboardSubmitRole.DONE,
                    onTextChanged = {},
                    onSubmit = { secondSubmitted = it }
                )
            }
        )

        // Double Start submits field_1 and triggers chained open for field_2
        controller.handleCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
        controller.handleCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
        assertTrue(controller.state.value.isOpen)
        assertEquals("field_2", controller.state.value.fieldId)
        assertTrue(controller.state.value.isSecret)

        // Typing and submitting field_2 must invoke secondSubmitted
        controller.handleCommand(ControllerCommand.CONFIRM) // 'q'
        controller.handleCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
        controller.handleCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
        assertFalse(controller.state.value.isOpen)
        assertEquals("tokq", secondSubmitted)
    }
}
