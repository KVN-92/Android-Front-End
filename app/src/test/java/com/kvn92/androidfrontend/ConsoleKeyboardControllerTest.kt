package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardController
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardInputMode
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardKey
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardKeySet
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardShiftMode
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardState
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
    fun quickKeysPasteClearAndRevertWorkForServerUrl() {
        var clipboard = "myhost:8080"
        val controller = ConsoleKeyboardController(readClipboardText = { clipboard })
        controller.open(
            fieldId = "romm",
            title = "RomM URL",
            initialText = "initial",
            inputMode = ConsoleKeyboardInputMode.SERVER_URL,
            onTextChanged = {}
        )

        val row0 = ConsoleKeyboardController.rowsForState(controller.state.value).first()
        val clearCol = row0.indexOf(ConsoleKeyboardKey.Clear)
        val httpsCol = row0.indexOf(ConsoleKeyboardKey.Text("https://"))
        val lanCol = row0.indexOf(ConsoleKeyboardKey.Text("192.168."))
        val pasteCol = row0.indexOf(ConsoleKeyboardKey.Paste)
        val localCol = row0.indexOf(ConsoleKeyboardKey.Text(".local"))
        val comCol = row0.indexOf(ConsoleKeyboardKey.Text(".com"))
        val revertCol = row0.indexOf(ConsoleKeyboardKey.Revert)

        assertTrue(lanCol >= 0)
        assertTrue(localCol >= 0)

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
    fun contextModesTailorQuickBarsBottomSymbolsAndDropCursorKeys() {
        val expectedBottomSymbols = mapOf(
            ConsoleKeyboardInputMode.SERVER_URL to listOf(".", ":", "/"),
            ConsoleKeyboardInputMode.USERNAME to listOf("_", "-", "."),
            ConsoleKeyboardInputMode.SECRET_TOKEN to listOf("-", "_", "."),
            ConsoleKeyboardInputMode.NOTES to listOf(".", ",", "-"),
            ConsoleKeyboardInputMode.GENERAL to listOf("-", ":", "'")
        )
        val expectedQuickLabels = mapOf(
            ConsoleKeyboardInputMode.SERVER_URL to listOf("http://", "https://", "192.168.", ".com", ".local", "Paste", "Clips", "Clear", "Revert"),
            ConsoleKeyboardInputMode.USERNAME to listOf("_", "-", ".", "@", "Paste", "Clips", "Clear", "Revert"),
            ConsoleKeyboardInputMode.SECRET_TOKEN to listOf("Paste", "Clips", "-", "_", "!", "@", "#", "Clear", "Revert"),
            ConsoleKeyboardInputMode.NOTES to listOf(":", "?", "!", "/", "#", "Paste", "Clips", "Clear", "Revert"),
            ConsoleKeyboardInputMode.GENERAL to listOf("&", ".", "/", "!", "?", "Paste", "Clips", "Clear", "Revert")
        )

        expectedBottomSymbols.forEach { (mode, symbols) ->
            val rows = ConsoleKeyboardController.rowsForState(
                ConsoleKeyboardState(isOpen = true, inputMode = mode, singleLine = mode != ConsoleKeyboardInputMode.NOTES)
            )
            assertEquals(6, rows.size)
            assertEquals(expectedQuickLabels[mode], rows[0].map { it.label })
            val bottom = rows[5]
            assertFalse(bottom.contains(ConsoleKeyboardKey.CursorLeft))
            assertFalse(bottom.contains(ConsoleKeyboardKey.CursorRight))
            assertEquals(symbols, bottom.filterIsInstance<ConsoleKeyboardKey.Text>().map { it.value })
        }

        val numpadRows = ConsoleKeyboardController.rowsForState(
            ConsoleKeyboardState(isOpen = true, inputMode = ConsoleKeyboardInputMode.NUMERIC_ID)
        )
        assertEquals(5, numpadRows.size)
        assertEquals(listOf("Paste", "Clips", "Revert"), numpadRows[0].map { it.label })
        assertEquals(listOf("7", "8", "9"), numpadRows[1].map { it.label })
        assertEquals(listOf("4", "5", "6"), numpadRows[2].map { it.label })
        assertEquals(listOf("1", "2", "3"), numpadRows[3].map { it.label })
        assertEquals(listOf("Clear", "0", "⌫", "✓ Done"), numpadRows[4].map { it.label })
    }

    @Test
    fun smartInitialFocusAndNumpadEditingGuardShortcuts() {
        var boundaries = 0
        val controller = ConsoleKeyboardController(onBoundary = { boundaries += 1 })

        // Empty SECRET_TOKEN focuses Paste at (0, 0)
        controller.open(
            fieldId = "tok_empty",
            title = "API Token",
            initialText = "",
            isSecret = true,
            inputMode = ConsoleKeyboardInputMode.SECRET_TOKEN,
            onTextChanged = {}
        )
        assertEquals(0, controller.state.value.focusedRow)
        assertEquals(0, controller.state.value.focusedCol)

        // Non-empty SECRET_TOKEN focuses 'q' at (2, 0)
        controller.open(
            fieldId = "tok_filled",
            title = "API Token",
            initialText = "abc",
            isSecret = true,
            inputMode = ConsoleKeyboardInputMode.SECRET_TOKEN,
            onTextChanged = {}
        )
        assertEquals(2, controller.state.value.focusedRow)
        assertEquals(0, controller.state.value.focusedCol)

        // NUMERIC_ID focuses center '5' at (2, 1) and ignores Space, Shift, and Symbols
        controller.open(
            fieldId = "ra_id",
            title = "RA Game ID",
            initialText = "",
            inputMode = ConsoleKeyboardInputMode.NUMERIC_ID,
            onTextChanged = {}
        )
        assertEquals(2, controller.state.value.focusedRow)
        assertEquals(1, controller.state.value.focusedCol)

        controller.handleCommand(ControllerCommand.CONFIRM) // '5'
        assertEquals("5", controller.state.value.text)

        controller.handleCommand(ControllerCommand.ACTION_Y)
        controller.handleCommand(ControllerCommand.TRIGGER_L2)
        controller.handleCommand(ControllerCommand.TRIGGER_R2)
        assertEquals(3, boundaries)
        assertEquals("5", controller.state.value.text)
        assertEquals(ConsoleKeyboardShiftMode.LOWER, controller.state.value.shiftMode)
        assertEquals(ConsoleKeyboardKeySet.LETTERS, controller.state.value.keySet)

        // Move down to '2' and confirm, then X backspaces
        controller.handleCommand(ControllerCommand.MOVE_DOWN)
        controller.handleCommand(ControllerCommand.CONFIRM)
        assertEquals("52", controller.state.value.text)
        controller.handleCommand(ControllerCommand.ACTION_X)
        assertEquals("5", controller.state.value.text)
    }

    @Test
    fun startSavesAndClosesWithoutSubmittingAndSubmitKeyStillSubmits() {
        var submitted: String? = null
        var closedCount = 0
        var latestText = "player"
        val controller = ConsoleKeyboardController()
        controller.open(
            fieldId = "user",
            title = "Username",
            initialText = "player",
            submitRole = ConsoleKeyboardSubmitRole.DONE,
            onTextChanged = { latestText = it },
            onSubmit = { submitted = it },
            onClosed = { closedCount += 1 }
        )

        // Pressing START saves typed text and closes WITHOUT invoking onSubmit
        controller.handleCommand(ControllerCommand.CONFIRM) // 'q'
        controller.handleCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
        assertFalse(controller.state.value.isOpen)
        assertEquals("playerq", latestText)
        assertEquals(null, submitted)
        assertEquals(1, closedCount)

        // Pressing the on-screen Submit key still submits normally
        controller.open(
            fieldId = "user2",
            title = "Username",
            initialText = "player",
            submitRole = ConsoleKeyboardSubmitRole.DONE,
            onTextChanged = {},
            onSubmit = { submitted = it },
            onClosed = { closedCount += 1 }
        )
        val rows = ConsoleKeyboardController.rowsForState(controller.state.value)
        controller.pressKeyAt(rows.lastIndex, rows.last().lastIndex)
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
        assertEquals(2, closedCount)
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

        // Clicking Next submits field_1 and triggers chained open for field_2
        val rows1 = ConsoleKeyboardController.rowsForState(controller.state.value)
        controller.pressKeyAt(rows1.lastIndex, rows1.last().lastIndex)
        assertTrue(controller.state.value.isOpen)
        assertEquals("field_2", controller.state.value.fieldId)
        assertTrue(controller.state.value.isSecret)

        // Typing and clicking Done submits field_2 and invokes secondSubmitted
        controller.handleCommand(ControllerCommand.CONFIRM) // 'q'
        val rows2 = ConsoleKeyboardController.rowsForState(controller.state.value)
        controller.pressKeyAt(rows2.lastIndex, rows2.last().lastIndex)
        assertFalse(controller.state.value.isOpen)
        assertEquals("tokq", secondSubmitted)
    }

    @Test
    fun visualColumnMemoryFourEdgeWrapAndHomeJumpsWorkSmoothly() {
        val controller = ConsoleKeyboardController()
        controller.open(
            fieldId = "nav_test",
            title = "Search",
            initialText = "hello",
            inputMode = ConsoleKeyboardInputMode.GENERAL,
            onTextChanged = {}
        )
        val rows = ConsoleKeyboardController.rowsForState(controller.state.value)

        // Wrap left from col 0 to last col of same row
        assertEquals(2, controller.state.value.focusedRow)
        assertEquals(0, controller.state.value.focusedCol)
        controller.handleCommand(ControllerCommand.MOVE_LEFT)
        assertEquals(2, controller.state.value.focusedRow)
        assertEquals(rows[2].lastIndex, controller.state.value.focusedCol)
        // Wrap right back to col 0
        controller.handleCommand(ControllerCommand.MOVE_RIGHT)
        assertEquals(0, controller.state.value.focusedCol)

        // Wrap up from row 0 to bottom row, and down back to row 0
        controller.handleCommand(ControllerCommand.MOVE_UP) // row 1
        controller.handleCommand(ControllerCommand.MOVE_UP) // row 0
        assertEquals(0, controller.state.value.focusedRow)
        controller.handleCommand(ControllerCommand.MOVE_UP) // wraps to bottom row (5)
        assertEquals(rows.lastIndex, controller.state.value.focusedRow)
        controller.handleCommand(ControllerCommand.MOVE_DOWN) // wraps back to row 0
        assertEquals(0, controller.state.value.focusedRow)

        // Right Stick slides text cursor left/right in Standard mode
        assertEquals(5, controller.state.value.cursorIndex)
        controller.handleCommand(ControllerCommand.RIGHT_STICK_LEFT)
        controller.handleCommand(ControllerCommand.RIGHT_STICK_LEFT)
        assertEquals(3, controller.state.value.cursorIndex)
        controller.handleCommand(ControllerCommand.RIGHT_STICK_RIGHT)
        assertEquals(4, controller.state.value.cursorIndex)

        // L3/R3 jump to F/J on QWERTY
        controller.handleCommand(ControllerCommand.LEFT_STICK_CLICK)
        assertEquals("f", rows[controller.state.value.focusedRow][controller.state.value.focusedCol].label)
        controller.handleCommand(ControllerCommand.RIGHT_STICK_CLICK)
        assertEquals("j", rows[controller.state.value.focusedRow][controller.state.value.focusedCol].label)

        // Visual-column memory across the wide Spacebar row (row 5 -> row 4 -> row 5)
        val r3 = controller.state.value.focusedRow // row 3 ('j')
        val c3 = controller.state.value.focusedCol
        controller.handleCommand(ControllerCommand.MOVE_DOWN) // row 4
        controller.handleCommand(ControllerCommand.MOVE_DOWN) // row 5 (Space)
        controller.handleCommand(ControllerCommand.MOVE_UP) // back to row 4
        controller.handleCommand(ControllerCommand.MOVE_UP) // back near 'j'
        assertEquals(r3, controller.state.value.focusedRow)
        assertTrue(kotlin.math.abs(controller.state.value.focusedCol - c3) <= 1)

        // L3/R3 jump to 4/6 on Numpad
        controller.open(
            fieldId = "num_jump",
            title = "RA Game ID",
            initialText = "",
            inputMode = ConsoleKeyboardInputMode.NUMERIC_ID,
            onTextChanged = {}
        )
        val numRows = ConsoleKeyboardController.rowsForState(controller.state.value)
        controller.handleCommand(ControllerCommand.LEFT_STICK_CLICK)
        assertEquals("4", numRows[controller.state.value.focusedRow][controller.state.value.focusedCol].label)
        controller.handleCommand(ControllerCommand.RIGHT_STICK_CLICK)
        assertEquals("6", numRows[controller.state.value.focusedRow][controller.state.value.focusedCol].label)
    }

    @Test
    fun dualThumbModeSplitsHalvesAndStartSavesWithoutSubmitting() {
        var modeChanged: Boolean? = null
        var submitted: String? = null
        var closedCount = 0
        var latestText = ""
        val controller = ConsoleKeyboardController(
            onDualThumbModeChanged = { modeChanged = it }
        )
        controller.open(
            fieldId = "dual_test",
            title = "Username",
            initialText = "",
            inputMode = ConsoleKeyboardInputMode.USERNAME,
            onTextChanged = { latestText = it },
            onSubmit = { submitted = it },
            onClosed = { closedCount += 1 }
        )
        assertFalse(controller.state.value.dualThumbMode)

        // SELECT toggles Dual-Thumb mode ON
        controller.handleCommand(ControllerCommand.SELECT)
        assertTrue(controller.state.value.dualThumbMode)
        assertEquals(true, modeChanged)

        val rows = ConsoleKeyboardController.rowsForState(controller.state.value)
        // Left cursor preserves its left-half position ('q'), right cursor defaults to row 2 col 6 ('u')
        assertEquals("q", rows[controller.state.value.focusedRow][controller.state.value.focusedCol].label)
        assertEquals("u", rows[controller.state.value.rightFocusedRow][controller.state.value.rightFocusedCol].label)

        // LT and A both type left cursor ('q')
        controller.handleCommand(ControllerCommand.TRIGGER_L2)
        assertEquals("q", controller.state.value.text)
        controller.handleCommand(ControllerCommand.CONFIRM)
        assertEquals("qq", controller.state.value.text)

        // RT types right cursor ('u')
        controller.handleCommand(ControllerCommand.TRIGGER_R2)
        assertEquals("qqu", controller.state.value.text)

        // Moving left cursor right clamps strictly within left half
        repeat(10) { controller.handleCommand(ControllerCommand.MOVE_RIGHT) }
        val leftHalfMax = (rows[controller.state.value.focusedRow].size / 2) - 1
        assertTrue(controller.state.value.focusedCol <= leftHalfMax.coerceAtLeast(0))

        // Moving right cursor left clamps strictly within right half
        repeat(10) { controller.handleCommand(ControllerCommand.RIGHT_STICK_LEFT) }
        val rightHalfMin = rows[controller.state.value.rightFocusedRow].size / 2
        assertTrue(controller.state.value.rightFocusedCol >= rightHalfMin)

        // L3 cycles Shift and R3 toggles Symbols
        controller.handleCommand(ControllerCommand.LEFT_STICK_CLICK)
        assertEquals(ConsoleKeyboardShiftMode.SHIFT_ONCE, controller.state.value.shiftMode)
        controller.handleCommand(ControllerCommand.RIGHT_STICK_CLICK)
        assertEquals(ConsoleKeyboardKeySet.SYMBOLS, controller.state.value.keySet)

        // Single START saves & closes cleanly without invoking onSubmit
        controller.handleCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
        assertFalse(controller.state.value.isOpen)
        assertEquals("qqu", latestText)
        assertEquals(null, submitted)
        assertEquals(1, closedCount)
    }

    @Test
    fun smartIpAutoDotsAndServerUrlNumbersStrip() {
        val controller = ConsoleKeyboardController()

        fun typeSequence(initial: String, seq: String): String {
            controller.open(
                fieldId = "romm_ip",
                title = "RomM IP",
                initialText = initial,
                inputMode = ConsoleKeyboardInputMode.SERVER_URL,
                onTextChanged = {}
            )
            seq.forEach { ch ->
                controller.handleHardwareKey(keyCode = 0, unicodeChar = ch.code, actionDown = true)
            }
            return controller.state.value.text
        }

        // Dedicated . and : strip appended to row 1 in SERVER_URL LETTERS mode
        controller.open(
            fieldId = "romm_row1",
            title = "RomM IP",
            initialText = "",
            inputMode = ConsoleKeyboardInputMode.SERVER_URL,
            onTextChanged = {}
        )
        val row1 = ConsoleKeyboardController.rowsForState(controller.state.value)[1].map { it.label }
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0", ".", ":"), row1)

        // Auto-dots between IPv4 octets, manual dot & port colon supported
        assertEquals("192.168.1.50:8080", typeSequence("", "1921681.50:8080"))
        // Duplicate manual dot after auto-dot is swallowed
        assertEquals("192.168.", typeSequence("", "192.168"))
        // Octet overflow > 255 breaks into next octet cleanly
        assertEquals("192.168.50.1", typeSequence("", "192168501"))
        // Typing a letter strips the pending auto-dot and resumes normal hostname typing
        assertEquals("123abc", typeSequence("", "123abc"))
        // Standard domain names stay completely untouched
        assertEquals("romm.local", typeSequence("", "romm.local"))
        // Numpad START also saves & closes without submitting
        var numpadSubmitted: String? = null
        var numpadClosed = 0
        controller.open(
            fieldId = "num_start",
            title = "RA Game ID",
            initialText = "42",
            inputMode = ConsoleKeyboardInputMode.NUMERIC_ID,
            onTextChanged = {},
            onSubmit = { numpadSubmitted = it },
            onClosed = { numpadClosed += 1 }
        )
        controller.handleCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
        assertFalse(controller.state.value.isOpen)
        assertEquals(null, numpadSubmitted)
        assertEquals(1, numpadClosed)
    }
}
