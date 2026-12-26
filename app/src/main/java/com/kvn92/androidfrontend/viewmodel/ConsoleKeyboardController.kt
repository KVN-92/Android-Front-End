package com.kvn92.androidfrontend.viewmodel

import com.kvn92.androidfrontend.core.input.ControllerCommand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt

enum class ConsoleKeyboardShiftMode {
    LOWER,
    SHIFT_ONCE,
    CAPS_LOCK
}

enum class ConsoleKeyboardKeySet {
    LETTERS,
    SYMBOLS
}

enum class ConsoleKeyboardSubmitRole(val label: String) {
    DONE("✓ Done"),
    NEXT("Next ►"),
    SEARCH("Search")
}

enum class ConsoleKeyboardInputMode(val badgeLabel: String?) {
    GENERAL(null),
    SERVER_URL("SERVER / IP"),
    USERNAME("USERNAME"),
    SECRET_TOKEN("TOKEN / KEY"),
    NOTES("NOTES"),
    NUMERIC_ID("NUMPAD")
}

sealed interface ConsoleKeyboardKey {
    val label: String

    data class Text(
        val value: String,
        override val label: String = value
    ) : ConsoleKeyboardKey

    data object Shift : ConsoleKeyboardKey {
        override val label: String = "⇧"
    }

    data object Backspace : ConsoleKeyboardKey {
        override val label: String = "⌫"
    }

    data object SymbolsToggle : ConsoleKeyboardKey {
        override val label: String = "#+="
    }

    data object CursorLeft : ConsoleKeyboardKey {
        override val label: String = "◄"
    }

    data object Space : ConsoleKeyboardKey {
        override val label: String = "Space"
    }

    data object Newline : ConsoleKeyboardKey {
        override val label: String = "↵"
    }

    data object CursorRight : ConsoleKeyboardKey {
        override val label: String = "►"
    }

    data object Submit : ConsoleKeyboardKey {
        override val label: String = "✓ Done"
    }

    data object Paste : ConsoleKeyboardKey {
        override val label: String = "Paste"
    }

    data object Clear : ConsoleKeyboardKey {
        override val label: String = "Clear"
    }

    data object Revert : ConsoleKeyboardKey {
        override val label: String = "Revert"
    }
}

data class ConsoleKeyboardState(
    val isOpen: Boolean = false,
    val fieldId: String = "",
    val title: String = "",
    val placeholder: String = "",
    val text: String = "",
    val initialText: String = "",
    val cursorIndex: Int = 0,
    val singleLine: Boolean = true,
    val isSecret: Boolean = false,
    val isSecretRevealed: Boolean = false,
    val submitRole: ConsoleKeyboardSubmitRole = ConsoleKeyboardSubmitRole.DONE,
    val inputMode: ConsoleKeyboardInputMode = ConsoleKeyboardInputMode.GENERAL,
    val shiftMode: ConsoleKeyboardShiftMode = ConsoleKeyboardShiftMode.LOWER,
    val keySet: ConsoleKeyboardKeySet = ConsoleKeyboardKeySet.LETTERS,
    val focusedRow: Int = 2,
    val focusedCol: Int = 0,
    val soundTickToken: Long = 0L,
    val soundConfirmToken: Long = 0L
)

/**
 * Pure-Kotlin controller-driven QWERTY keyboard engine with URL quick-keys, live caret editing,
 * clipboard paste, revert, and chained Next/Done submit handling.
 */
class ConsoleKeyboardController(
    private val onTick: () -> Unit = {},
    private val onConfirm: () -> Unit = {},
    private val onBack: () -> Unit = {},
    private val onBoundary: () -> Unit = {},
    private val readClipboardText: () -> String = { "" },
    private val onKeyboardOpened: () -> Unit = {}
) {
    private val _state = MutableStateFlow(ConsoleKeyboardState())
    val state: StateFlow<ConsoleKeyboardState> = _state.asStateFlow()

    private var activeOnTextChanged: ((String) -> Unit)? = null
    private var activeOnSubmit: ((String) -> Unit)? = null
    private var activeOnClosed: (() -> Unit)? = null

    fun open(
        fieldId: String,
        title: String,
        initialText: String,
        placeholder: String = "",
        singleLine: Boolean = true,
        isSecret: Boolean = false,
        submitRole: ConsoleKeyboardSubmitRole = ConsoleKeyboardSubmitRole.DONE,
        inputMode: ConsoleKeyboardInputMode = ConsoleKeyboardInputMode.GENERAL,
        onTextChanged: (String) -> Unit,
        onSubmit: (String) -> Unit = {},
        onClosed: () -> Unit = {}
    ) {
        activeOnTextChanged = onTextChanged
        activeOnSubmit = onSubmit
        activeOnClosed = onClosed
        val startRow = when {
            inputMode == ConsoleKeyboardInputMode.NUMERIC_ID -> 2
            inputMode == ConsoleKeyboardInputMode.SECRET_TOKEN && initialText.isEmpty() -> 0
            else -> 2
        }
        val startCol = when {
            inputMode == ConsoleKeyboardInputMode.NUMERIC_ID -> 1
            inputMode == ConsoleKeyboardInputMode.SECRET_TOKEN && initialText.isEmpty() -> 0
            else -> 0
        }
        _state.update { prev ->
            ConsoleKeyboardState(
                isOpen = true,
                fieldId = fieldId,
                title = title,
                placeholder = placeholder,
                text = initialText,
                initialText = initialText,
                cursorIndex = initialText.length,
                singleLine = singleLine,
                isSecret = isSecret,
                isSecretRevealed = false,
                submitRole = submitRole,
                inputMode = inputMode,
                shiftMode = ConsoleKeyboardShiftMode.LOWER,
                keySet = ConsoleKeyboardKeySet.LETTERS,
                focusedRow = startRow,
                focusedCol = startCol,
                soundTickToken = prev.soundTickToken,
                soundConfirmToken = prev.soundConfirmToken + 1L
            )
        }
        onConfirm()
        onKeyboardOpened()
    }

    fun syncExternalValue(fieldId: String, externalText: String) {
        _state.update { current ->
            if (!current.isOpen || current.fieldId != fieldId || current.text == externalText) {
                current
            } else {
                current.copy(
                    text = externalText,
                    cursorIndex = current.cursorIndex.coerceIn(0, externalText.length)
                )
            }
        }
    }

    fun toggleSecretRevealed() {
        _state.update { current ->
            if (!current.isOpen || !current.isSecret) current
            else current.copy(
                isSecretRevealed = !current.isSecretRevealed,
                soundTickToken = current.soundTickToken + 1L
            )
        }
        onTick()
    }

    fun closeKeepingText() {
        val current = _state.value
        if (!current.isOpen) return
        val closedCb = activeOnClosed
        activeOnTextChanged = null
        activeOnSubmit = null
        activeOnClosed = null
        _state.update { it.copy(isOpen = false) }
        onBack()
        closedCb?.invoke()
    }

    fun moveCursorTo(index: Int) {
        _state.update { current ->
            if (!current.isOpen) current
            else current.copy(
                cursorIndex = index.coerceIn(0, current.text.length),
                soundTickToken = current.soundTickToken + 1L
            )
        }
        onTick()
    }

    fun pressKeyAt(row: Int, col: Int) {
        val current = _state.value
        if (!current.isOpen) return
        val rows = rowsForState(current)
        val safeRow = row.coerceIn(0, rows.lastIndex)
        val safeCol = col.coerceIn(0, rows[safeRow].lastIndex)
        _state.update { it.copy(focusedRow = safeRow, focusedCol = safeCol) }
        pressKey(rows[safeRow][safeCol])
    }

    fun handleCommand(command: ControllerCommand): Boolean {
        val current = _state.value
        if (!current.isOpen) return false

        val rows = rowsForState(current)
        val row = current.focusedRow.coerceIn(0, rows.lastIndex)
        val col = current.focusedCol.coerceIn(0, rows[row].lastIndex)

        return when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                if (row <= 0) {
                    onBoundary()
                } else {
                    val targetRow = row - 1
                    val mappedCol = mapColumn(col, rows[row].lastIndex, rows[targetRow].lastIndex)
                    _state.update {
                        it.copy(
                            focusedRow = targetRow,
                            focusedCol = mappedCol,
                            soundTickToken = it.soundTickToken + 1L
                        )
                    }
                    onTick()
                }
                true
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (row >= rows.lastIndex) {
                    onBoundary()
                } else {
                    val targetRow = row + 1
                    val mappedCol = mapColumn(col, rows[row].lastIndex, rows[targetRow].lastIndex)
                    _state.update {
                        it.copy(
                            focusedRow = targetRow,
                            focusedCol = mappedCol,
                            soundTickToken = it.soundTickToken + 1L
                        )
                    }
                    onTick()
                }
                true
            }
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> {
                val size = rows[row].size
                val nextCol = (col - 1 + size) % size
                _state.update {
                    it.copy(
                        focusedRow = row,
                        focusedCol = nextCol,
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onTick()
                true
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                val size = rows[row].size
                val nextCol = (col + 1) % size
                _state.update {
                    it.copy(
                        focusedRow = row,
                        focusedCol = nextCol,
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onTick()
                true
            }
            ControllerCommand.CONFIRM -> {
                pressKey(rows[row][col])
                true
            }
            ControllerCommand.ACTION_X -> {
                backspace()
                true
            }
            ControllerCommand.ACTION_Y -> {
                if (current.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID) {
                    onBoundary()
                } else {
                    insertText(" ")
                }
                true
            }
            ControllerCommand.PREV_HUB -> {
                moveCursorBy(-1)
                true
            }
            ControllerCommand.NEXT_HUB -> {
                moveCursorBy(1)
                true
            }
            ControllerCommand.TRIGGER_L2 -> {
                if (current.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID) {
                    onBoundary()
                } else {
                    cycleShiftMode()
                }
                true
            }
            ControllerCommand.TRIGGER_R2 -> {
                if (current.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID) {
                    onBoundary()
                } else {
                    toggleKeySet()
                }
                true
            }
            ControllerCommand.TOGGLE_QUICK_PANEL -> {
                val submitRow = rows.lastIndex
                val submitCol = rows[submitRow].lastIndex
                if (row == submitRow && col == submitCol) {
                    submit()
                } else {
                    _state.update {
                        it.copy(
                            focusedRow = submitRow,
                            focusedCol = submitCol,
                            soundTickToken = it.soundTickToken + 1L
                        )
                    }
                    onTick()
                }
                true
            }
            ControllerCommand.BACK -> {
                closeKeepingText()
                true
            }
            ControllerCommand.HOME -> {
                closeKeepingText()
                false
            }
            else -> true
        }
    }

    /**
     * Handles physical USB/Bluetooth keyboard events while the console keyboard is open.
     * Constants match Android KeyEvent values without importing Android classes.
     */
    fun handleHardwareKey(keyCode: Int, unicodeChar: Int, actionDown: Boolean): Boolean {
        val current = _state.value
        if (!current.isOpen) return false
        if (!actionDown) return false

        return when {
            keyCode == KEYCODE_DEL -> {
                backspace()
                true
            }
            keyCode == KEYCODE_FORWARD_DEL -> {
                deleteForward()
                true
            }
            keyCode == KEYCODE_ENTER || keyCode == KEYCODE_NUMPAD_ENTER -> {
                if (current.singleLine) {
                    submit()
                } else {
                    insertText("\n")
                }
                true
            }
            unicodeChar >= 32 -> {
                insertText(unicodeChar.toChar().toString())
                true
            }
            else -> false
        }
    }

    private fun pressKey(key: ConsoleKeyboardKey) {
        when (key) {
            is ConsoleKeyboardKey.Text -> insertText(key.value)
            ConsoleKeyboardKey.Shift -> cycleShiftMode()
            ConsoleKeyboardKey.Backspace -> backspace()
            ConsoleKeyboardKey.SymbolsToggle -> toggleKeySet()
            ConsoleKeyboardKey.CursorLeft -> moveCursorBy(-1)
            ConsoleKeyboardKey.Space -> insertText(" ")
            ConsoleKeyboardKey.Newline -> if (!_state.value.singleLine) insertText("\n") else submit()
            ConsoleKeyboardKey.CursorRight -> moveCursorBy(1)
            ConsoleKeyboardKey.Submit -> submit()
            ConsoleKeyboardKey.Paste -> {
                val clip = readClipboardText()
                if (clip.isNotEmpty()) {
                    val sanitized = if (_state.value.singleLine) {
                        clip.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
                    } else {
                        clip
                    }
                    insertText(sanitized)
                } else {
                    onBoundary()
                }
            }
            ConsoleKeyboardKey.Clear -> replaceAll("")
            ConsoleKeyboardKey.Revert -> replaceAll(_state.value.initialText)
        }
    }

    private fun insertText(snippet: String) {
        val current = _state.value
        if (!current.isOpen || snippet.isEmpty()) return
        val safeCursor = current.cursorIndex.coerceIn(0, current.text.length)
        val updatedText = current.text.substring(0, safeCursor) + snippet + current.text.substring(safeCursor)
        val nextCursor = safeCursor + snippet.length
        val nextShift = if (
            current.keySet == ConsoleKeyboardKeySet.LETTERS &&
            current.shiftMode == ConsoleKeyboardShiftMode.SHIFT_ONCE &&
            snippet.length == 1 &&
            snippet[0].isLetter()
        ) {
            ConsoleKeyboardShiftMode.LOWER
        } else {
            current.shiftMode
        }
        _state.update {
            it.copy(
                text = updatedText,
                cursorIndex = nextCursor,
                shiftMode = nextShift,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onTick()
        activeOnTextChanged?.invoke(updatedText)
    }

    private fun replaceAll(newValue: String) {
        val current = _state.value
        if (!current.isOpen) return
        _state.update {
            it.copy(
                text = newValue,
                cursorIndex = newValue.length,
                soundConfirmToken = it.soundConfirmToken + 1L
            )
        }
        onConfirm()
        activeOnTextChanged?.invoke(newValue)
    }

    private fun backspace() {
        val current = _state.value
        if (!current.isOpen) return
        val safeCursor = current.cursorIndex.coerceIn(0, current.text.length)
        if (safeCursor <= 0) {
            onBoundary()
            return
        }
        val updatedText = current.text.removeRange(safeCursor - 1, safeCursor)
        _state.update {
            it.copy(
                text = updatedText,
                cursorIndex = safeCursor - 1,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onTick()
        activeOnTextChanged?.invoke(updatedText)
    }

    private fun deleteForward() {
        val current = _state.value
        if (!current.isOpen) return
        val safeCursor = current.cursorIndex.coerceIn(0, current.text.length)
        if (safeCursor >= current.text.length) {
            onBoundary()
            return
        }
        val updatedText = current.text.removeRange(safeCursor, safeCursor + 1)
        _state.update {
            it.copy(
                text = updatedText,
                cursorIndex = safeCursor,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onTick()
        activeOnTextChanged?.invoke(updatedText)
    }

    private fun moveCursorBy(delta: Int) {
        val current = _state.value
        if (!current.isOpen) return
        val next = (current.cursorIndex + delta).coerceIn(0, current.text.length)
        if (next == current.cursorIndex) {
            onBoundary()
            return
        }
        _state.update {
            it.copy(
                cursorIndex = next,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onTick()
    }

    private fun cycleShiftMode() {
        _state.update { current ->
            val nextShift = when (current.shiftMode) {
                ConsoleKeyboardShiftMode.LOWER -> ConsoleKeyboardShiftMode.SHIFT_ONCE
                ConsoleKeyboardShiftMode.SHIFT_ONCE -> ConsoleKeyboardShiftMode.CAPS_LOCK
                ConsoleKeyboardShiftMode.CAPS_LOCK -> ConsoleKeyboardShiftMode.LOWER
            }
            current.copy(
                shiftMode = nextShift,
                soundTickToken = current.soundTickToken + 1L
            )
        }
        onTick()
    }

    private fun toggleKeySet() {
        _state.update { current ->
            val nextSet = if (current.keySet == ConsoleKeyboardKeySet.LETTERS) {
                ConsoleKeyboardKeySet.SYMBOLS
            } else {
                ConsoleKeyboardKeySet.LETTERS
            }
            val nextRows = rowsForState(current.copy(keySet = nextSet))
            val safeRow = current.focusedRow.coerceIn(0, nextRows.lastIndex)
            val safeCol = current.focusedCol.coerceIn(0, nextRows[safeRow].lastIndex)
            current.copy(
                keySet = nextSet,
                focusedRow = safeRow,
                focusedCol = safeCol,
                soundTickToken = current.soundTickToken + 1L
            )
        }
        onTick()
    }

    private fun submit() {
        val current = _state.value
        if (!current.isOpen) return
        // Capture callback and close BEFORE invoking so chained Next -> open() sessions survive.
        val submitCb = activeOnSubmit
        val finalText = current.text
        activeOnTextChanged = null
        activeOnSubmit = null
        activeOnClosed = null
        _state.update {
            it.copy(
                isOpen = false,
                soundConfirmToken = it.soundConfirmToken + 1L
            )
        }
        onConfirm()
        submitCb?.invoke(finalText)
    }

    companion object {
        private const val KEYCODE_DEL = 67
        private const val KEYCODE_FORWARD_DEL = 112
        private const val KEYCODE_ENTER = 66
        private const val KEYCODE_NUMPAD_ENTER = 160

        fun mapColumn(col: Int, prevLastCol: Int, nextLastCol: Int): Int {
            if (prevLastCol <= 0 || nextLastCol <= 0) return 0
            val fraction = col.toFloat() / prevLastCol.toFloat()
            return (fraction * nextLastCol.toFloat()).roundToInt().coerceIn(0, nextLastCol)
        }

        fun rowsForState(state: ConsoleKeyboardState): List<List<ConsoleKeyboardKey>> {
            if (state.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID) {
                return listOf(
                    listOf(ConsoleKeyboardKey.Paste, ConsoleKeyboardKey.Revert),
                    listOf(ConsoleKeyboardKey.Text("7"), ConsoleKeyboardKey.Text("8"), ConsoleKeyboardKey.Text("9")),
                    listOf(ConsoleKeyboardKey.Text("4"), ConsoleKeyboardKey.Text("5"), ConsoleKeyboardKey.Text("6")),
                    listOf(ConsoleKeyboardKey.Text("1"), ConsoleKeyboardKey.Text("2"), ConsoleKeyboardKey.Text("3")),
                    listOf(
                        ConsoleKeyboardKey.Clear,
                        ConsoleKeyboardKey.Text("0"),
                        ConsoleKeyboardKey.Backspace,
                        ConsoleKeyboardKey.Submit
                    )
                )
            }

            val upper = state.shiftMode != ConsoleKeyboardShiftMode.LOWER
            val row0: List<ConsoleKeyboardKey> = when (state.inputMode) {
                ConsoleKeyboardInputMode.SERVER_URL -> listOf(
                    ConsoleKeyboardKey.Text("http://"),
                    ConsoleKeyboardKey.Text("https://"),
                    ConsoleKeyboardKey.Text("192.168."),
                    ConsoleKeyboardKey.Text(".com"),
                    ConsoleKeyboardKey.Text(".local"),
                    ConsoleKeyboardKey.Paste,
                    ConsoleKeyboardKey.Clear,
                    ConsoleKeyboardKey.Revert
                )
                ConsoleKeyboardInputMode.USERNAME -> listOf(
                    ConsoleKeyboardKey.Text("_"),
                    ConsoleKeyboardKey.Text("-"),
                    ConsoleKeyboardKey.Text("."),
                    ConsoleKeyboardKey.Text("@"),
                    ConsoleKeyboardKey.Paste,
                    ConsoleKeyboardKey.Clear,
                    ConsoleKeyboardKey.Revert
                )
                ConsoleKeyboardInputMode.SECRET_TOKEN -> listOf(
                    ConsoleKeyboardKey.Paste,
                    ConsoleKeyboardKey.Text("-"),
                    ConsoleKeyboardKey.Text("_"),
                    ConsoleKeyboardKey.Text("!"),
                    ConsoleKeyboardKey.Text("@"),
                    ConsoleKeyboardKey.Text("#"),
                    ConsoleKeyboardKey.Clear,
                    ConsoleKeyboardKey.Revert
                )
                ConsoleKeyboardInputMode.NOTES -> listOf(
                    ConsoleKeyboardKey.Text(":"),
                    ConsoleKeyboardKey.Text("?"),
                    ConsoleKeyboardKey.Text("!"),
                    ConsoleKeyboardKey.Text("/"),
                    ConsoleKeyboardKey.Text("#"),
                    ConsoleKeyboardKey.Paste,
                    ConsoleKeyboardKey.Clear,
                    ConsoleKeyboardKey.Revert
                )
                ConsoleKeyboardInputMode.GENERAL,
                ConsoleKeyboardInputMode.NUMERIC_ID -> listOf(
                    ConsoleKeyboardKey.Text("&"),
                    ConsoleKeyboardKey.Text("."),
                    ConsoleKeyboardKey.Text("/"),
                    ConsoleKeyboardKey.Text("!"),
                    ConsoleKeyboardKey.Text("?"),
                    ConsoleKeyboardKey.Paste,
                    ConsoleKeyboardKey.Clear,
                    ConsoleKeyboardKey.Revert
                )
            }
            val row1: List<ConsoleKeyboardKey> = if (state.keySet == ConsoleKeyboardKeySet.LETTERS) {
                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { ConsoleKeyboardKey.Text(it) }
            } else {
                listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")").map { ConsoleKeyboardKey.Text(it) }
            }
            val row2: List<ConsoleKeyboardKey> = if (state.keySet == ConsoleKeyboardKeySet.LETTERS) {
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
                    .map { ch -> ConsoleKeyboardKey.Text(if (upper) ch.uppercase() else ch) }
            } else {
                listOf("-", "_", "=", "+", "[", "]", "{", "}", "\\", "|").map { ConsoleKeyboardKey.Text(it) }
            }
            val row3: List<ConsoleKeyboardKey> = if (state.keySet == ConsoleKeyboardKeySet.LETTERS) {
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
                    .map { ch -> ConsoleKeyboardKey.Text(if (upper) ch.uppercase() else ch) }
            } else {
                listOf(";", ":", "'", "\"", ",", ".", "<", ">", "/").map { ConsoleKeyboardKey.Text(it) }
            }
            val row4: List<ConsoleKeyboardKey> = buildList {
                add(ConsoleKeyboardKey.Shift)
                if (state.keySet == ConsoleKeyboardKeySet.LETTERS) {
                    listOf("z", "x", "c", "v", "b", "n", "m").forEach { ch ->
                        add(ConsoleKeyboardKey.Text(if (upper) ch.uppercase() else ch))
                    }
                } else {
                    listOf("`", "~", "?", "+", "%", "^", "&").forEach { sym ->
                        add(ConsoleKeyboardKey.Text(sym))
                    }
                }
                add(ConsoleKeyboardKey.Backspace)
            }
            val (sym1, sym2, sym3) = when (state.inputMode) {
                ConsoleKeyboardInputMode.SERVER_URL -> Triple(".", ":", "/")
                ConsoleKeyboardInputMode.USERNAME -> Triple("_", "-", ".")
                ConsoleKeyboardInputMode.SECRET_TOKEN -> Triple("-", "_", ".")
                ConsoleKeyboardInputMode.NOTES -> Triple(".", ",", "-")
                ConsoleKeyboardInputMode.GENERAL,
                ConsoleKeyboardInputMode.NUMERIC_ID -> Triple("-", ":", "'")
            }
            val row5: List<ConsoleKeyboardKey> = buildList {
                add(ConsoleKeyboardKey.SymbolsToggle)
                add(ConsoleKeyboardKey.Text(sym1))
                add(ConsoleKeyboardKey.Text(sym2))
                add(ConsoleKeyboardKey.Space)
                add(ConsoleKeyboardKey.Text(sym3))
                if (!state.singleLine) {
                    add(ConsoleKeyboardKey.Newline)
                }
                add(ConsoleKeyboardKey.Submit)
            }
            return listOf(row0, row1, row2, row3, row4, row5)
        }
    }
}
