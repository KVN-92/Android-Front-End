package com.kvn92.arcds.viewmodel

import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.core.json.boolVal
import com.kvn92.arcds.core.json.longVal
import com.kvn92.arcds.core.json.str
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.math.roundToInt

data class KeyboardClipboardItem(
    val id: String,
    val text: String,
    val pinned: Boolean = false,
    val updatedAtEpochMs: Long = 0L
)

/**
 * Pure-Kotlin persistent clipboard history helper supporting exact deduplication,
 * pinned favourites sorted first, a 25-item unpinned cap, and JSON round-tripping.
 */
object KeyboardClipboardStore {
    const val MAX_UNPINNED_ITEMS = 25
    const val MAX_ITEM_LENGTH = 16_384

    fun normalize(items: List<KeyboardClipboardItem>): List<KeyboardClipboardItem> {
        val deduped = linkedMapOf<String, KeyboardClipboardItem>()
        for (raw in items) {
            if (raw.text.isBlank()) continue
            val sanitizedText = if (raw.text.length > MAX_ITEM_LENGTH) raw.text.take(MAX_ITEM_LENGTH) else raw.text
            val item = if (sanitizedText == raw.text) raw else raw.copy(text = sanitizedText)
            val existing = deduped[sanitizedText]
            if (existing == null) {
                deduped[sanitizedText] = item
            } else {
                val keepPinned = existing.pinned || item.pinned
                val newer = if (item.updatedAtEpochMs >= existing.updatedAtEpochMs) item else existing
                deduped[sanitizedText] = newer.copy(
                    id = existing.id,
                    pinned = keepPinned
                )
            }
        }
        val pinned = deduped.values
            .filter { it.pinned }
            .sortedByDescending { it.updatedAtEpochMs }
        val unpinned = deduped.values
            .filter { !it.pinned }
            .sortedByDescending { it.updatedAtEpochMs }
            .take(MAX_UNPINNED_ITEMS)
        return pinned + unpinned
    }

    fun upsert(
        items: List<KeyboardClipboardItem>,
        text: String,
        nowEpochMs: Long
    ): List<KeyboardClipboardItem> {
        if (text.isBlank()) return normalize(items)
        val clipped = if (text.length > MAX_ITEM_LENGTH) text.take(MAX_ITEM_LENGTH) else text
        val existing = items.firstOrNull { it.text == clipped }
        val updated = if (existing != null) {
            items.map { if (it.id == existing.id) it.copy(updatedAtEpochMs = nowEpochMs) else it }
        } else {
            val fresh = KeyboardClipboardItem(
                id = UUID.randomUUID().toString(),
                text = clipped,
                pinned = false,
                updatedAtEpochMs = nowEpochMs
            )
            listOf(fresh) + items
        }
        return normalize(updated)
    }

    fun togglePin(
        items: List<KeyboardClipboardItem>,
        id: String,
        nowEpochMs: Long
    ): List<KeyboardClipboardItem> {
        val next = items.map { item ->
            if (item.id == id) {
                item.copy(pinned = !item.pinned, updatedAtEpochMs = nowEpochMs)
            } else {
                item
            }
        }
        return normalize(next)
    }

    fun remove(items: List<KeyboardClipboardItem>, id: String): List<KeyboardClipboardItem> =
        items.filterNot { it.id == id }

    fun clearUnpinnedOrAll(items: List<KeyboardClipboardItem>): List<KeyboardClipboardItem> =
        if (items.any { !it.pinned }) {
            items.filter { it.pinned }
        } else {
            emptyList()
        }

    fun encode(items: List<KeyboardClipboardItem>): String {
        val normalized = normalize(items)
        val payload = normalized.map { item ->
            linkedMapOf<String, Any?>(
                "id" to item.id,
                "text" to item.text,
                "pinned" to item.pinned,
                "updatedAtEpochMs" to item.updatedAtEpochMs
            )
        }
        return SimpleJson.stringify(payload, pretty = false)
    }

    @Suppress("UNCHECKED_CAST")
    fun decode(raw: String): List<KeyboardClipboardItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val list = SimpleJson.parse(raw) as? List<Any?> ?: return@runCatching emptyList()
            val parsed = list.mapNotNull { entry ->
                val map = entry as? Map<String, Any?> ?: return@mapNotNull null
                val text = map.str("text")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val id = map.str("id")?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                KeyboardClipboardItem(
                    id = id,
                    text = text,
                    pinned = map.boolVal("pinned") ?: false,
                    updatedAtEpochMs = map.longVal("updatedAtEpochMs") ?: 0L
                )
            }
            normalize(parsed)
        }.getOrDefault(emptyList())
    }
}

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

    data object Clipboard : ConsoleKeyboardKey {
        override val label: String = "Clips"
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
    val selectionStart: Int? = null,
    val selectionEnd: Int? = null,
    val isPreviewMenuOpen: Boolean = false,
    val isClipboardOpen: Boolean = false,
    val clipboardItems: List<KeyboardClipboardItem> = emptyList(),
    val clipboardFocusedIndex: Int = 0,
    val singleLine: Boolean = true,
    val isSecret: Boolean = false,
    val isSecretRevealed: Boolean = false,
    val submitRole: ConsoleKeyboardSubmitRole = ConsoleKeyboardSubmitRole.DONE,
    val inputMode: ConsoleKeyboardInputMode = ConsoleKeyboardInputMode.GENERAL,
    val shiftMode: ConsoleKeyboardShiftMode = ConsoleKeyboardShiftMode.LOWER,
    val keySet: ConsoleKeyboardKeySet = ConsoleKeyboardKeySet.LETTERS,
    val focusedRow: Int = 2,
    val focusedCol: Int = 0,
    val anchorX: Float = 0.05f,
    val dualThumbMode: Boolean = false,
    val rightFocusedRow: Int = 2,
    val rightFocusedCol: Int = 6,
    val rightAnchorX: Float = 0.65f,
    val soundTickToken: Long = 0L,
    val soundConfirmToken: Long = 0L
) {
    val selectionRange: IntRange?
        get() {
            val s = selectionStart ?: return null
            val e = selectionEnd ?: return null
            val lo = minOf(s, e).coerceIn(0, text.length)
            val hi = maxOf(s, e).coerceIn(0, text.length)
            return if (lo < hi) lo until hi else null
        }

    val hasSelection: Boolean
        get() = selectionRange != null

    val isAllSelected: Boolean
        get() = text.isNotEmpty() && selectionStart == 0 && selectionEnd == text.length
}

/**
 * Pure-Kotlin controller-driven QWERTY keyboard engine with visual-column memory,
 * 4-edge wrap-around, Right Stick cursor sliding, L3/R3 home-row jumps, Dual-Thumb mode,
 * URL quick-keys, live caret & selection editing, preview shortcut bar, persistent clipboard
 * history tray, revert, and chained Next/Done submit handling.
 */
class ConsoleKeyboardController(
    private val onTick: () -> Unit = {},
    private val onConfirm: () -> Unit = {},
    private val onBack: () -> Unit = {},
    private val onBoundary: () -> Unit = {},
    private val readClipboardText: () -> String = { "" },
    private val writeClipboardText: (String) -> Unit = {},
    private val onClipboardHistoryChanged: (List<KeyboardClipboardItem>) -> Unit = {},
    private val clockEpochMs: () -> Long = { System.currentTimeMillis() },
    private val onKeyboardOpened: () -> Unit = {},
    private val onKeyMove: () -> Unit = onTick,
    private val onKeyPress: () -> Unit = onConfirm,
    private val onKeyAction: () -> Unit = onConfirm,
    private val onDualThumbModeChanged: (Boolean) -> Unit = {}
) {
    data class NativeImeSwapRequest(val fieldId: String, val pulse: Long)

    private val _state = MutableStateFlow(ConsoleKeyboardState())
    val state: StateFlow<ConsoleKeyboardState> = _state.asStateFlow()

    private val _nativeImeSwapRequest = MutableStateFlow<NativeImeSwapRequest?>(null)
    val nativeImeSwapRequest: StateFlow<NativeImeSwapRequest?> = _nativeImeSwapRequest.asStateFlow()

    private val _isNativeImeOpen = MutableStateFlow(false)
    val isNativeImeOpen: StateFlow<Boolean> = _isNativeImeOpen.asStateFlow()

    private var activeNativeImeFieldId: String? = null
    private var activeNativeImeClose: (() -> Unit)? = null
    private var activeNativeImeSwapToConsole: (() -> Unit)? = null

    private var activeOnTextChanged: ((String) -> Unit)? = null
    private var activeOnSubmit: ((String) -> Unit)? = null
    private var activeOnClosed: (() -> Unit)? = null
    private var activeOnCanceled: (() -> Unit)? = null
    private var activeOnSaveAndClose: ((String) -> Unit)? = null
    private var lastAutoInsertedDot: Boolean = false
    private var lastSecretSystemClip: String? = null
    private var lastSyncedClipboardJson: String? = null

    fun registerNativeImeSession(
        fieldId: String,
        onCloseNativeIme: () -> Unit,
        onSwapToConsoleKeyboard: () -> Unit
    ) {
        activeNativeImeFieldId = fieldId
        activeNativeImeClose = onCloseNativeIme
        activeNativeImeSwapToConsole = onSwapToConsoleKeyboard
        _isNativeImeOpen.value = true
    }

    fun unregisterNativeImeSession(fieldId: String) {
        if (activeNativeImeFieldId == fieldId) {
            activeNativeImeFieldId = null
            activeNativeImeClose = null
            activeNativeImeSwapToConsole = null
            _isNativeImeOpen.value = false
        }
    }

    fun setDualThumbMode(enabled: Boolean) {
        _state.update { current ->
            if (current.dualThumbMode == enabled) current
            else normalizeDualThumbCursors(current.copy(dualThumbMode = enabled))
        }
    }

    fun toggleDualThumbMode() {
        val current = _state.value
        if (current.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID) {
            onBoundary()
            return
        }
        val nextEnabled = !current.dualThumbMode
        _state.update { state ->
            val updated = normalizeDualThumbCursors(
                state.copy(
                    dualThumbMode = nextEnabled,
                    soundConfirmToken = state.soundConfirmToken + 1L
                )
            )
            updated
        }
        onKeyAction()
        onDualThumbModeChanged(nextEnabled)
    }

    fun notifyTouchHoverTick() {
        onKeyMove()
    }

    fun syncStoredClipboardJson(json: String) {
        if (json == lastSyncedClipboardJson) return
        lastSyncedClipboardJson = json
        val decoded = KeyboardClipboardStore.decode(json)
        _state.update { current ->
            val maxIdx = (decoded.size - 1).coerceAtLeast(0)
            current.copy(
                clipboardItems = decoded,
                clipboardFocusedIndex = current.clipboardFocusedIndex.coerceIn(0, maxIdx)
            )
        }
    }

    private fun commitClipboardItems(items: List<KeyboardClipboardItem>) {
        val normalized = KeyboardClipboardStore.normalize(items)
        lastSyncedClipboardJson = KeyboardClipboardStore.encode(normalized)
        _state.update { current ->
            val maxIdx = (normalized.size - 1).coerceAtLeast(0)
            current.copy(
                clipboardItems = normalized,
                clipboardFocusedIndex = current.clipboardFocusedIndex.coerceIn(0, maxIdx)
            )
        }
        onClipboardHistoryChanged(normalized)
    }

    fun hasPasteableText(): Boolean {
        if (_state.value.clipboardItems.isNotEmpty()) return true
        return readClipboardText().isNotBlank()
    }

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
        onClosed: () -> Unit = {},
        onCanceled: () -> Unit = {},
        onSaveAndClose: ((String) -> Unit)? = null
    ) {
        activeNativeImeFieldId = null
        activeNativeImeClose = null
        activeNativeImeSwapToConsole = null
        _isNativeImeOpen.value = false
        activeOnTextChanged = onTextChanged
        activeOnSubmit = onSubmit
        activeOnClosed = onClosed
        activeOnCanceled = onCanceled
        activeOnSaveAndClose = onSaveAndClose
        lastAutoInsertedDot = false
        val importedSystemClip = readClipboardText()
        val prevClips = _state.value.clipboardItems
        val shouldImportClip = importedSystemClip.isNotBlank() && importedSystemClip != lastSecretSystemClip
        val updatedClips = if (shouldImportClip) {
            KeyboardClipboardStore.upsert(prevClips, importedSystemClip, clockEpochMs())
        } else {
            prevClips
        }
        val clipsChanged = updatedClips != prevClips
        if (clipsChanged) {
            lastSyncedClipboardJson = KeyboardClipboardStore.encode(updatedClips)
        }
        val isNumpad = inputMode == ConsoleKeyboardInputMode.NUMERIC_ID
        val startRow = when {
            isNumpad -> 2
            inputMode == ConsoleKeyboardInputMode.SECRET_TOKEN && initialText.isEmpty() -> 0
            else -> 2
        }
        val startCol = when {
            isNumpad -> 1
            inputMode == ConsoleKeyboardInputMode.SECRET_TOKEN && initialText.isEmpty() -> 0
            else -> 0
        }
        _state.update { prev ->
            val base = ConsoleKeyboardState(
                isOpen = true,
                fieldId = fieldId,
                title = title,
                placeholder = placeholder,
                text = initialText,
                initialText = initialText,
                cursorIndex = initialText.length,
                selectionStart = null,
                selectionEnd = null,
                isPreviewMenuOpen = false,
                isClipboardOpen = false,
                clipboardItems = updatedClips,
                clipboardFocusedIndex = 0,
                singleLine = singleLine,
                isSecret = isSecret,
                isSecretRevealed = false,
                submitRole = submitRole,
                inputMode = inputMode,
                shiftMode = ConsoleKeyboardShiftMode.LOWER,
                keySet = ConsoleKeyboardKeySet.LETTERS,
                focusedRow = startRow,
                focusedCol = startCol,
                dualThumbMode = prev.dualThumbMode,
                rightFocusedRow = 2,
                rightFocusedCol = if (isNumpad) 2 else 6,
                soundTickToken = prev.soundTickToken,
                soundConfirmToken = prev.soundConfirmToken + 1L
            )
            val rows = rowsForState(base)
            val safeRow = startRow.coerceIn(0, rows.lastIndex)
            val safeCol = startCol.coerceIn(0, rows[safeRow].lastIndex)
            val rightRow = 2.coerceIn(0, rows.lastIndex)
            val rightMin = if (isNumpad) 0 else splitIndexForRow(rows[rightRow].size)
            val rightCol = (rightMin + 1).coerceIn(rightMin, rows[rightRow].lastIndex)
            base.copy(
                focusedRow = safeRow,
                focusedCol = safeCol,
                anchorX = keyCenterX(base, safeRow, safeCol),
                rightFocusedRow = rightRow,
                rightFocusedCol = rightCol,
                rightAnchorX = keyCenterX(base, rightRow, rightCol)
            )
        }
        if (clipsChanged) {
            onClipboardHistoryChanged(updatedClips)
        }
        onKeyAction()
        onKeyboardOpened()
    }

    fun syncExternalValue(fieldId: String, externalText: String) {
        _state.update { current ->
            if (!current.isOpen || current.fieldId != fieldId || current.text == externalText) {
                current
            } else {
                current.copy(
                    text = externalText,
                    cursorIndex = current.cursorIndex.coerceIn(0, externalText.length),
                    selectionStart = null,
                    selectionEnd = null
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
        onKeyAction()
    }

    fun closeKeepingText() {
        val current = _state.value
        if (!current.isOpen) return
        val closedCb = activeOnClosed
        activeOnTextChanged = null
        activeOnSubmit = null
        activeOnClosed = null
        activeOnCanceled = null
        activeOnSaveAndClose = null
        lastAutoInsertedDot = false
        _state.update {
            it.copy(
                isOpen = false,
                selectionStart = null,
                selectionEnd = null,
                isPreviewMenuOpen = false,
                isClipboardOpen = false
            )
        }
        onBack()
        closedCb?.invoke()
    }

    private fun cancelFromBack() {
        val current = _state.value
        if (!current.isOpen) return
        val closedCb = activeOnClosed
        val canceledCb = activeOnCanceled
        activeOnTextChanged = null
        activeOnSubmit = null
        activeOnClosed = null
        activeOnCanceled = null
        activeOnSaveAndClose = null
        lastAutoInsertedDot = false
        _state.update {
            it.copy(
                isOpen = false,
                selectionStart = null,
                selectionEnd = null,
                isPreviewMenuOpen = false,
                isClipboardOpen = false
            )
        }
        onBack()
        closedCb?.invoke()
        canceledCb?.invoke()
    }

    /**
     * Swaps cleanly from the on-screen Console Controller Keyboard to Android's native IME
     * (e.g. Gboard) while preserving all typed text for the active field.
     */
    fun requestSwapToNativeImeKeepingText() {
        val current = _state.value
        if (!current.isOpen) return
        val targetFieldId = current.fieldId
        activeOnCanceled = null
        activeOnSaveAndClose = null
        closeKeepingText()
        if (targetFieldId.isNotBlank()) {
            val nextPulse = (_nativeImeSwapRequest.value?.pulse ?: 0L) + 1L
            _nativeImeSwapRequest.value = NativeImeSwapRequest(
                fieldId = targetFieldId,
                pulse = nextPulse
            )
        }
    }

    /**
     * Closes the keyboard while keeping all live-saved text without triggering form submission.
     */
    fun saveAndClose() {
        val current = _state.value
        if (!current.isOpen) return
        val closedCb = activeOnClosed
        val saveCloseCb = activeOnSaveAndClose
        val finalText = current.text
        activeOnTextChanged = null
        activeOnSubmit = null
        activeOnClosed = null
        activeOnCanceled = null
        activeOnSaveAndClose = null
        lastAutoInsertedDot = false
        _state.update {
            it.copy(
                isOpen = false,
                selectionStart = null,
                selectionEnd = null,
                isPreviewMenuOpen = false,
                isClipboardOpen = false,
                soundConfirmToken = it.soundConfirmToken + 1L
            )
        }
        onConfirm()
        closedCb?.invoke()
        saveCloseCb?.invoke(finalText)
    }

    fun stepCursor(delta: Int) {
        moveCursorBy(delta)
    }

    fun moveCursorTo(index: Int) {
        lastAutoInsertedDot = false
        _state.update { current ->
            if (!current.isOpen) current
            else current.copy(
                cursorIndex = index.coerceIn(0, current.text.length),
                selectionStart = null,
                selectionEnd = null,
                isPreviewMenuOpen = false,
                soundTickToken = current.soundTickToken + 1L
            )
        }
        onKeyMove()
    }

    fun openPreviewMenu() {
        val current = _state.value
        if (!current.isOpen) return
        _state.update {
            it.copy(
                isPreviewMenuOpen = true,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onKeyAction()
    }

    fun dismissPreviewMenu() {
        val current = _state.value
        if (!current.isPreviewMenuOpen) return
        _state.update {
            it.copy(
                isPreviewMenuOpen = false,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onBack()
    }

    fun selectAll() {
        val current = _state.value
        if (!current.isOpen || current.text.isEmpty()) {
            onBoundary()
            return
        }
        lastAutoInsertedDot = false
        _state.update {
            it.copy(
                selectionStart = 0,
                selectionEnd = it.text.length,
                cursorIndex = it.text.length,
                isPreviewMenuOpen = true,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onKeyAction()
    }

    fun copySelectionOrAll() {
        val current = _state.value
        if (!current.isOpen || current.text.isEmpty()) {
            onBoundary()
            return
        }
        val range = current.selectionRange
        val copied = if (range != null) {
            current.text.substring(range.first, range.last + 1)
        } else {
            current.text
        }
        if (copied.isEmpty()) {
            onBoundary()
            return
        }
        writeClipboardText(copied)
        if (current.isSecret) {
            lastSecretSystemClip = copied
        } else {
            val nextClips = KeyboardClipboardStore.upsert(current.clipboardItems, copied, clockEpochMs())
            commitClipboardItems(nextClips)
        }
        _state.update {
            it.copy(
                selectionStart = null,
                selectionEnd = null,
                isPreviewMenuOpen = false,
                soundConfirmToken = it.soundConfirmToken + 1L
            )
        }
        onKeyAction()
    }

    fun cutSelectionOrAll() {
        val current = _state.value
        if (!current.isOpen || current.text.isEmpty()) {
            onBoundary()
            return
        }
        val range = current.selectionRange
        val cutStart = range?.first ?: 0
        val cutEndExclusive = range?.let { it.last + 1 } ?: current.text.length
        val cutText = current.text.substring(cutStart, cutEndExclusive)
        if (cutText.isEmpty()) {
            onBoundary()
            return
        }
        writeClipboardText(cutText)
        if (current.isSecret) {
            lastSecretSystemClip = cutText
        } else {
            val nextClips = KeyboardClipboardStore.upsert(current.clipboardItems, cutText, clockEpochMs())
            commitClipboardItems(nextClips)
        }
        lastAutoInsertedDot = false
        val updatedText = current.text.removeRange(cutStart, cutEndExclusive)
        _state.update {
            it.copy(
                text = updatedText,
                cursorIndex = cutStart.coerceIn(0, updatedText.length),
                selectionStart = null,
                selectionEnd = null,
                isPreviewMenuOpen = false,
                soundConfirmToken = it.soundConfirmToken + 1L
            )
        }
        onKeyAction()
        activeOnTextChanged?.invoke(updatedText)
    }

    fun pasteFromClipboard() {
        val current = _state.value
        if (!current.isOpen) return
        val systemClip = readClipboardText()
        val clip = systemClip.ifEmpty { current.clipboardItems.firstOrNull()?.text.orEmpty() }
        if (clip.isEmpty()) {
            onBoundary()
            return
        }
        if (systemClip.isNotBlank() && systemClip != lastSecretSystemClip) {
            val nextClips = KeyboardClipboardStore.upsert(current.clipboardItems, systemClip, clockEpochMs())
            if (nextClips != current.clipboardItems) {
                commitClipboardItems(nextClips)
            }
        }
        val sanitized = sanitizeForSingleLine(clip, current.singleLine)
        insertText(sanitized)
    }

    fun toggleClipboardTray() {
        val current = _state.value
        if (!current.isOpen) return
        if (current.isClipboardOpen) {
            closeClipboardTray()
        } else {
            val systemClip = readClipboardText()
            if (systemClip.isNotBlank() && systemClip != lastSecretSystemClip) {
                val nextClips = KeyboardClipboardStore.upsert(current.clipboardItems, systemClip, clockEpochMs())
                if (nextClips != current.clipboardItems) {
                    commitClipboardItems(nextClips)
                }
            }
            _state.update {
                it.copy(
                    isClipboardOpen = true,
                    isPreviewMenuOpen = false,
                    clipboardFocusedIndex = 0,
                    soundTickToken = it.soundTickToken + 1L
                )
            }
            onKeyAction()
        }
    }

    fun closeClipboardTray() {
        val current = _state.value
        if (!current.isClipboardOpen) return
        _state.update {
            it.copy(
                isClipboardOpen = false,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onBack()
    }

    fun pasteClipboardItem(id: String) {
        val current = _state.value
        if (!current.isOpen) return
        val item = current.clipboardItems.firstOrNull { it.id == id } ?: run {
            onBoundary()
            return
        }
        val sanitized = sanitizeForSingleLine(item.text, current.singleLine)
        _state.update {
            it.copy(
                isClipboardOpen = false,
                isPreviewMenuOpen = false
            )
        }
        insertText(sanitized)
    }

    fun togglePinClipboardItem(id: String) {
        val current = _state.value
        if (current.clipboardItems.none { it.id == id }) {
            onBoundary()
            return
        }
        val nextClips = KeyboardClipboardStore.togglePin(current.clipboardItems, id, clockEpochMs())
        val trackedIndex = nextClips.indexOfFirst { it.id == id }.coerceAtLeast(0)
        lastSyncedClipboardJson = KeyboardClipboardStore.encode(nextClips)
        _state.update {
            it.copy(
                clipboardItems = nextClips,
                clipboardFocusedIndex = trackedIndex,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onClipboardHistoryChanged(nextClips)
        onKeyAction()
    }

    fun deleteClipboardItem(id: String) {
        val current = _state.value
        val nextClips = KeyboardClipboardStore.remove(current.clipboardItems, id)
        if (nextClips.size == current.clipboardItems.size) {
            onBoundary()
            return
        }
        commitClipboardItems(nextClips)
        onKeyAction()
    }

    fun clearClipboardHistory() {
        val current = _state.value
        if (current.clipboardItems.isEmpty()) {
            onBoundary()
            return
        }
        val nextClips = KeyboardClipboardStore.clearUnpinnedOrAll(current.clipboardItems)
        commitClipboardItems(nextClips)
        onKeyAction()
    }

    private fun sanitizeForSingleLine(text: String, singleLine: Boolean): String =
        if (singleLine) {
            text.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        } else {
            text
        }

    fun pressKeyAt(row: Int, col: Int) {
        val current = _state.value
        if (!current.isOpen) return
        val rows = rowsForState(current)
        val safeRow = row.coerceIn(0, rows.lastIndex)
        val safeCol = col.coerceIn(0, rows[safeRow].lastIndex)
        val center = keyCenterX(current, safeRow, safeCol)
        val split = splitIndexForRow(rows[safeRow].size)
        _state.update { state ->
            if (state.dualThumbMode && state.inputMode != ConsoleKeyboardInputMode.NUMERIC_ID && safeCol >= split) {
                state.copy(
                    rightFocusedRow = safeRow,
                    rightFocusedCol = safeCol,
                    rightAnchorX = center
                )
            } else {
                state.copy(
                    focusedRow = safeRow,
                    focusedCol = safeCol,
                    anchorX = center
                )
            }
        }
        pressKey(rows[safeRow][safeCol])
    }

    fun handleCommand(command: ControllerCommand): Boolean {
        val current = _state.value
        if (!current.isOpen) {
            if (activeNativeImeFieldId != null) {
                return when (command) {
                    ControllerCommand.BACK -> {
                        val closeCb = activeNativeImeClose
                        closeCb?.invoke()
                        onBack()
                        true
                    }
                    ControllerCommand.HOME -> {
                        activeNativeImeClose?.invoke()
                        false
                    }
                    ControllerCommand.MOVE_UP,
                    ControllerCommand.MOVE_DOWN,
                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.MOVE_RIGHT,
                    ControllerCommand.RIGHT_STICK_UP,
                    ControllerCommand.RIGHT_STICK_DOWN,
                    ControllerCommand.RIGHT_STICK_LEFT,
                    ControllerCommand.RIGHT_STICK_RIGHT,
                    ControllerCommand.CONFIRM,
                    ControllerCommand.ACTION_X,
                    ControllerCommand.ACTION_Y,
                    ControllerCommand.TRIGGER_L2,
                    ControllerCommand.TRIGGER_R2,
                    ControllerCommand.SELECT -> {
                        val swapCb = activeNativeImeSwapToConsole
                        if (swapCb != null) {
                            swapCb.invoke()
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            return false
        }

        if (command == ControllerCommand.HOME) {
            closeKeepingText()
            return false
        }

        if (current.isClipboardOpen) {
            return handleClipboardTrayCommand(current, command)
        }

        val isNumpad = current.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID
        val effectiveDualThumb = current.dualThumbMode && !isNumpad
        val rows = rowsForState(current)
        val row = current.focusedRow.coerceIn(0, rows.lastIndex)
        val col = current.focusedCol.coerceIn(0, rows[row].lastIndex)

        if (command == ControllerCommand.SELECT) {
            toggleDualThumbMode()
            return true
        }

        if (command == ControllerCommand.BACK) {
            if (current.isPreviewMenuOpen) {
                dismissPreviewMenu()
            } else {
                cancelFromBack()
            }
            return true
        }

        if (command == ControllerCommand.HOME) {
            closeKeepingText()
            return false
        }

        if (effectiveDualThumb) {
            return handleDualThumbCommand(current, rows, row, col, command)
        }

        return when (command) {
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                val targetRow = (row - 1 + rows.size) % rows.size
                val mappedCol = nearestColForX(current, targetRow, current.anchorX)
                _state.update {
                    it.copy(
                        focusedRow = targetRow,
                        focusedCol = mappedCol,
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                val targetRow = (row + 1) % rows.size
                val mappedCol = nearestColForX(current, targetRow, current.anchorX)
                _state.update {
                    it.copy(
                        focusedRow = targetRow,
                        focusedCol = mappedCol,
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.MOVE_LEFT -> {
                val size = rows[row].size
                val nextCol = (col - 1 + size) % size
                _state.update {
                    it.copy(
                        focusedRow = row,
                        focusedCol = nextCol,
                        anchorX = keyCenterX(current, row, nextCol),
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.MOVE_RIGHT -> {
                val size = rows[row].size
                val nextCol = (col + 1) % size
                _state.update {
                    it.copy(
                        focusedRow = row,
                        focusedCol = nextCol,
                        anchorX = keyCenterX(current, row, nextCol),
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.RIGHT_STICK_LEFT -> {
                moveCursorBy(-1)
                true
            }
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                moveCursorBy(1)
                true
            }
            ControllerCommand.LEFT_STICK_CLICK -> {
                val (jumpRow, jumpCol) = if (isNumpad) 2 to 0 else 3 to 3 // '4' or 'f'
                val safeR = jumpRow.coerceIn(0, rows.lastIndex)
                val safeC = jumpCol.coerceIn(0, rows[safeR].lastIndex)
                _state.update {
                    it.copy(
                        focusedRow = safeR,
                        focusedCol = safeC,
                        anchorX = keyCenterX(current, safeR, safeC),
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.RIGHT_STICK_CLICK -> {
                val (jumpRow, jumpCol) = if (isNumpad) 2 to 2 else 3 to 6 // '6' or 'j'
                val safeR = jumpRow.coerceIn(0, rows.lastIndex)
                val safeC = jumpCol.coerceIn(0, rows[safeR].lastIndex)
                _state.update {
                    it.copy(
                        focusedRow = safeR,
                        focusedCol = safeC,
                        anchorX = keyCenterX(current, safeR, safeC),
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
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
                if (isNumpad) {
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
                if (isNumpad) {
                    onBoundary()
                } else {
                    cycleShiftMode()
                }
                true
            }
            ControllerCommand.TRIGGER_R2 -> {
                if (isNumpad) {
                    onBoundary()
                } else {
                    toggleKeySet()
                }
                true
            }
            ControllerCommand.TOGGLE_QUICK_PANEL -> {
                saveAndClose()
                true
            }
            else -> true
        }
    }

    private fun handleClipboardTrayCommand(
        current: ConsoleKeyboardState,
        command: ControllerCommand
    ): Boolean {
        val items = current.clipboardItems
        val maxIdx = (items.size - 1).coerceAtLeast(0)
        val idx = current.clipboardFocusedIndex.coerceIn(0, maxIdx)
        return when (command) {
            ControllerCommand.MOVE_LEFT,
            ControllerCommand.RIGHT_STICK_LEFT -> {
                if (items.isEmpty()) {
                    onBoundary()
                } else {
                    val next = (idx - 1).coerceAtLeast(0)
                    if (next == idx) onBoundary() else onKeyMove()
                    _state.update { it.copy(clipboardFocusedIndex = next, soundTickToken = it.soundTickToken + 1L) }
                }
                true
            }
            ControllerCommand.MOVE_RIGHT,
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                if (items.isEmpty()) {
                    onBoundary()
                } else {
                    val next = (idx + 1).coerceAtMost(maxIdx)
                    if (next == idx) onBoundary() else onKeyMove()
                    _state.update { it.copy(clipboardFocusedIndex = next, soundTickToken = it.soundTickToken + 1L) }
                }
                true
            }
            ControllerCommand.MOVE_UP,
            ControllerCommand.RIGHT_STICK_UP -> {
                if (items.isEmpty()) {
                    onBoundary()
                } else {
                    val next = (idx - 2).coerceAtLeast(0)
                    if (next == idx) onBoundary() else onKeyMove()
                    _state.update { it.copy(clipboardFocusedIndex = next, soundTickToken = it.soundTickToken + 1L) }
                }
                true
            }
            ControllerCommand.MOVE_DOWN,
            ControllerCommand.RIGHT_STICK_DOWN -> {
                if (items.isEmpty()) {
                    onBoundary()
                } else {
                    val next = (idx + 2).coerceAtMost(maxIdx)
                    if (next == idx) onBoundary() else onKeyMove()
                    _state.update { it.copy(clipboardFocusedIndex = next, soundTickToken = it.soundTickToken + 1L) }
                }
                true
            }
            ControllerCommand.CONFIRM -> {
                val item = items.getOrNull(idx)
                if (item != null) pasteClipboardItem(item.id) else onBoundary()
                true
            }
            ControllerCommand.ACTION_Y -> {
                val item = items.getOrNull(idx)
                if (item != null) togglePinClipboardItem(item.id) else onBoundary()
                true
            }
            ControllerCommand.ACTION_X -> {
                val item = items.getOrNull(idx)
                if (item != null) deleteClipboardItem(item.id) else onBoundary()
                true
            }
            ControllerCommand.BACK -> {
                closeClipboardTray()
                true
            }
            ControllerCommand.TOGGLE_QUICK_PANEL -> {
                saveAndClose()
                true
            }
            else -> true
        }
    }

    private fun handleDualThumbCommand(
        current: ConsoleKeyboardState,
        rows: List<List<ConsoleKeyboardKey>>,
        leftRow: Int,
        leftColRaw: Int,
        command: ControllerCommand
    ): Boolean {
        val leftMax = (splitIndexForRow(rows[leftRow].size) - 1).coerceAtLeast(0)
        val leftCol = leftColRaw.coerceIn(0, leftMax)

        val rightRow = current.rightFocusedRow.coerceIn(0, rows.lastIndex)
        val rightMin = splitIndexForRow(rows[rightRow].size).coerceAtMost(rows[rightRow].lastIndex)
        val rightMax = rows[rightRow].lastIndex
        val rightCol = current.rightFocusedCol.coerceIn(rightMin, rightMax)

        return when (command) {
            ControllerCommand.MOVE_UP -> {
                val nextRow = (leftRow - 1 + rows.size) % rows.size
                val nextMax = (splitIndexForRow(rows[nextRow].size) - 1).coerceAtLeast(0)
                val nextCol = nearestColForX(current, nextRow, current.anchorX, minCol = 0, maxCol = nextMax)
                _state.update {
                    it.copy(
                        focusedRow = nextRow,
                        focusedCol = nextCol,
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.MOVE_DOWN -> {
                val nextRow = (leftRow + 1) % rows.size
                val nextMax = (splitIndexForRow(rows[nextRow].size) - 1).coerceAtLeast(0)
                val nextCol = nearestColForX(current, nextRow, current.anchorX, minCol = 0, maxCol = nextMax)
                _state.update {
                    it.copy(
                        focusedRow = nextRow,
                        focusedCol = nextCol,
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.MOVE_LEFT -> {
                val width = leftMax + 1
                val nextCol = (leftCol - 1 + width) % width
                _state.update {
                    it.copy(
                        focusedRow = leftRow,
                        focusedCol = nextCol,
                        anchorX = keyCenterX(current, leftRow, nextCol),
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.MOVE_RIGHT -> {
                val width = leftMax + 1
                val nextCol = (leftCol + 1) % width
                _state.update {
                    it.copy(
                        focusedRow = leftRow,
                        focusedCol = nextCol,
                        anchorX = keyCenterX(current, leftRow, nextCol),
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.RIGHT_STICK_UP -> {
                val nextRow = (rightRow - 1 + rows.size) % rows.size
                val nextMin = splitIndexForRow(rows[nextRow].size).coerceAtMost(rows[nextRow].lastIndex)
                val nextCol = nearestColForX(
                    current,
                    nextRow,
                    current.rightAnchorX,
                    minCol = nextMin,
                    maxCol = rows[nextRow].lastIndex
                )
                _state.update {
                    it.copy(
                        rightFocusedRow = nextRow,
                        rightFocusedCol = nextCol,
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.RIGHT_STICK_DOWN -> {
                val nextRow = (rightRow + 1) % rows.size
                val nextMin = splitIndexForRow(rows[nextRow].size).coerceAtMost(rows[nextRow].lastIndex)
                val nextCol = nearestColForX(
                    current,
                    nextRow,
                    current.rightAnchorX,
                    minCol = nextMin,
                    maxCol = rows[nextRow].lastIndex
                )
                _state.update {
                    it.copy(
                        rightFocusedRow = nextRow,
                        rightFocusedCol = nextCol,
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.RIGHT_STICK_LEFT -> {
                val width = (rightMax - rightMin + 1).coerceAtLeast(1)
                val nextCol = rightMin + ((rightCol - rightMin - 1 + width) % width)
                _state.update {
                    it.copy(
                        rightFocusedRow = rightRow,
                        rightFocusedCol = nextCol,
                        rightAnchorX = keyCenterX(current, rightRow, nextCol),
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.RIGHT_STICK_RIGHT -> {
                val width = (rightMax - rightMin + 1).coerceAtLeast(1)
                val nextCol = rightMin + ((rightCol - rightMin + 1) % width)
                _state.update {
                    it.copy(
                        rightFocusedRow = rightRow,
                        rightFocusedCol = nextCol,
                        rightAnchorX = keyCenterX(current, rightRow, nextCol),
                        soundTickToken = it.soundTickToken + 1L
                    )
                }
                onKeyMove()
                true
            }
            ControllerCommand.TRIGGER_L2,
            ControllerCommand.CONFIRM -> {
                pressKey(rows[leftRow][leftCol])
                true
            }
            ControllerCommand.TRIGGER_R2 -> {
                pressKey(rows[rightRow][rightCol])
                true
            }
            ControllerCommand.LEFT_STICK_CLICK -> {
                cycleShiftMode()
                true
            }
            ControllerCommand.RIGHT_STICK_CLICK -> {
                toggleKeySet()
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
            ControllerCommand.ACTION_X -> {
                backspace()
                true
            }
            ControllerCommand.ACTION_Y -> {
                insertText(" ")
                true
            }
            ControllerCommand.TOGGLE_QUICK_PANEL -> {
                saveAndClose()
                true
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
            ConsoleKeyboardKey.Paste -> pasteFromClipboard()
            ConsoleKeyboardKey.Clipboard -> toggleClipboardTray()
            ConsoleKeyboardKey.Clear -> replaceAll("")
            ConsoleKeyboardKey.Revert -> replaceAll(_state.value.initialText)
        }
    }

    private fun insertText(snippet: String) {
        val current = _state.value
        if (!current.isOpen || snippet.isEmpty()) return
        val selection = current.selectionRange
        val safeCursor = current.cursorIndex.coerceIn(0, current.text.length)

        var baseText = current.text
        var effectiveCursor = safeCursor
        var effectiveEndExclusive = safeCursor
        var effectiveSnippet = snippet

        if (selection != null) {
            effectiveCursor = selection.first
            effectiveEndExclusive = selection.last + 1
            lastAutoInsertedDot = false
        } else if (current.inputMode == ConsoleKeyboardInputMode.SERVER_URL &&
            safeCursor == current.text.length &&
            snippet.length == 1
        ) {
            val ch = snippet[0]
            val host = stripHttpScheme(current.text)
            when {
                lastAutoInsertedDot && current.text.endsWith(".") && (ch.isLetter() || ch == ':' || ch == '/') -> {
                    baseText = current.text.dropLast(1)
                    effectiveCursor = baseText.length
                    effectiveEndExclusive = effectiveCursor
                    lastAutoInsertedDot = false
                }
                ch == '.' && current.text.endsWith(".") && isPureIpv4Prefix(host) -> {
                    lastAutoInsertedDot = false
                    _state.update { it.copy(soundTickToken = it.soundTickToken + 1L, isPreviewMenuOpen = false) }
                    onKeyPress()
                    return
                }
                ch.isDigit() && isPureIpv4Prefix(host) -> {
                    val octets = host.split('.')
                    val dotCount = octets.size - 1
                    val curOctet = octets.last()
                    if (dotCount < 3) {
                        when {
                            curOctet == "0" -> {
                                effectiveSnippet = ".$ch"
                                lastAutoInsertedDot = false
                            }
                            curOctet.length == 2 && (curOctet + ch).toInt() > 255 -> {
                                effectiveSnippet = ".$ch"
                                lastAutoInsertedDot = false
                            }
                            curOctet.length == 3 -> {
                                effectiveSnippet = ".$ch"
                                lastAutoInsertedDot = false
                            }
                            curOctet.length == 2 && (curOctet + ch).toInt() <= 255 -> {
                                effectiveSnippet = "$ch."
                                lastAutoInsertedDot = true
                            }
                            else -> lastAutoInsertedDot = false
                        }
                    } else {
                        lastAutoInsertedDot = false
                    }
                }
                else -> lastAutoInsertedDot = false
            }
        } else {
            lastAutoInsertedDot = false
        }

        val updatedText = baseText.substring(0, effectiveCursor) +
            effectiveSnippet +
            baseText.substring(effectiveEndExclusive.coerceAtMost(baseText.length))
        val nextCursor = effectiveCursor + effectiveSnippet.length
        val nextShift = if (
            current.keySet == ConsoleKeyboardKeySet.LETTERS &&
            current.shiftMode == ConsoleKeyboardShiftMode.SHIFT_ONCE &&
            effectiveSnippet.length == 1 &&
            effectiveSnippet[0].isLetter()
        ) {
            ConsoleKeyboardShiftMode.LOWER
        } else {
            current.shiftMode
        }
        _state.update {
            it.copy(
                text = updatedText,
                cursorIndex = nextCursor,
                selectionStart = null,
                selectionEnd = null,
                isPreviewMenuOpen = false,
                shiftMode = nextShift,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onKeyPress()
        activeOnTextChanged?.invoke(updatedText)
    }

    private fun replaceAll(newValue: String) {
        val current = _state.value
        if (!current.isOpen) return
        lastAutoInsertedDot = false
        _state.update {
            it.copy(
                text = newValue,
                cursorIndex = newValue.length,
                selectionStart = null,
                selectionEnd = null,
                isPreviewMenuOpen = false,
                soundConfirmToken = it.soundConfirmToken + 1L
            )
        }
        onKeyAction()
        activeOnTextChanged?.invoke(newValue)
    }

    private fun backspace() {
        val current = _state.value
        if (!current.isOpen) return
        lastAutoInsertedDot = false
        val selection = current.selectionRange
        if (selection != null) {
            val updatedText = current.text.removeRange(selection.first, selection.last + 1)
            _state.update {
                it.copy(
                    text = updatedText,
                    cursorIndex = selection.first.coerceIn(0, updatedText.length),
                    selectionStart = null,
                    selectionEnd = null,
                    isPreviewMenuOpen = false,
                    soundTickToken = it.soundTickToken + 1L
                )
            }
            onKeyAction()
            activeOnTextChanged?.invoke(updatedText)
            return
        }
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
                isPreviewMenuOpen = false,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onKeyAction()
        activeOnTextChanged?.invoke(updatedText)
    }

    private fun deleteForward() {
        val current = _state.value
        if (!current.isOpen) return
        lastAutoInsertedDot = false
        val selection = current.selectionRange
        if (selection != null) {
            val updatedText = current.text.removeRange(selection.first, selection.last + 1)
            _state.update {
                it.copy(
                    text = updatedText,
                    cursorIndex = selection.first.coerceIn(0, updatedText.length),
                    selectionStart = null,
                    selectionEnd = null,
                    isPreviewMenuOpen = false,
                    soundTickToken = it.soundTickToken + 1L
                )
            }
            onKeyAction()
            activeOnTextChanged?.invoke(updatedText)
            return
        }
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
                isPreviewMenuOpen = false,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onKeyAction()
        activeOnTextChanged?.invoke(updatedText)
    }

    private fun moveCursorBy(delta: Int) {
        val current = _state.value
        if (!current.isOpen) return
        lastAutoInsertedDot = false
        val selection = current.selectionRange
        if (selection != null) {
            val collapseTo = if (delta < 0) selection.first else selection.last + 1
            _state.update {
                it.copy(
                    cursorIndex = collapseTo.coerceIn(0, it.text.length),
                    selectionStart = null,
                    selectionEnd = null,
                    isPreviewMenuOpen = false,
                    soundTickToken = it.soundTickToken + 1L
                )
            }
            onKeyMove()
            return
        }
        val next = (current.cursorIndex + delta).coerceIn(0, current.text.length)
        if (next == current.cursorIndex) {
            onBoundary()
            return
        }
        _state.update {
            it.copy(
                cursorIndex = next,
                isPreviewMenuOpen = false,
                soundTickToken = it.soundTickToken + 1L
            )
        }
        onKeyMove()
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
        onKeyAction()
    }

    private fun toggleKeySet() {
        _state.update { current ->
            val nextSet = if (current.keySet == ConsoleKeyboardKeySet.LETTERS) {
                ConsoleKeyboardKeySet.SYMBOLS
            } else {
                ConsoleKeyboardKeySet.LETTERS
            }
            val updated = normalizeDualThumbCursors(
                current.copy(
                    keySet = nextSet,
                    soundTickToken = current.soundTickToken + 1L
                )
            )
            updated
        }
        onKeyAction()
    }

    private fun normalizeDualThumbCursors(state: ConsoleKeyboardState): ConsoleKeyboardState {
        val rows = rowsForState(state)
        val isNumpad = state.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID
        val safeRow = state.focusedRow.coerceIn(0, rows.lastIndex)
        val safeRightRow = state.rightFocusedRow.coerceIn(0, rows.lastIndex)
        return if (state.dualThumbMode && !isNumpad) {
            val leftMax = (splitIndexForRow(rows[safeRow].size) - 1).coerceAtLeast(0)
            val leftCol = state.focusedCol.coerceIn(0, leftMax)
            val rightMin = splitIndexForRow(rows[safeRightRow].size).coerceAtMost(rows[safeRightRow].lastIndex)
            val rightCol = state.rightFocusedCol.coerceIn(rightMin, rows[safeRightRow].lastIndex)
            state.copy(
                focusedRow = safeRow,
                focusedCol = leftCol,
                anchorX = keyCenterX(state, safeRow, leftCol),
                rightFocusedRow = safeRightRow,
                rightFocusedCol = rightCol,
                rightAnchorX = keyCenterX(state, safeRightRow, rightCol)
            )
        } else {
            val safeCol = state.focusedCol.coerceIn(0, rows[safeRow].lastIndex)
            state.copy(
                focusedRow = safeRow,
                focusedCol = safeCol,
                anchorX = keyCenterX(state, safeRow, safeCol)
            )
        }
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
        activeOnCanceled = null
        activeOnSaveAndClose = null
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

        internal fun stripHttpScheme(text: String): String = when {
            text.startsWith("https://", ignoreCase = true) -> text.substring(8)
            text.startsWith("http://", ignoreCase = true) -> text.substring(7)
            else -> text
        }

        internal fun isPureIpv4Prefix(host: String): Boolean =
            host.all { it.isDigit() || it == '.' }

        fun splitIndexForRow(rowSize: Int): Int =
            ((rowSize + 1) / 2).coerceIn(1, rowSize.coerceAtLeast(1))

        fun mapColumn(col: Int, prevLastCol: Int, nextLastCol: Int): Int {
            if (prevLastCol <= 0 || nextLastCol <= 0) return 0
            val fraction = col.toFloat() / prevLastCol.toFloat()
            return (fraction * nextLastCol.toFloat()).roundToInt().coerceIn(0, nextLastCol)
        }

        fun keyHorizontalSpans(state: ConsoleKeyboardState, rowIdx: Int): List<Pair<Float, Float>> {
            val rows = rowsForState(state)
            val safeRow = rowIdx.coerceIn(0, rows.lastIndex)
            val rowKeys = rows[safeRow]
            val isNumpad = state.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID
            val leadingPad = if (!isNumpad && safeRow == 3) 0.25f else 0f
            val trailingPad = if (!isNumpad && safeRow == 3) 0.25f else 0f
            val weights = rowKeys.map { key ->
                when {
                    isNumpad && safeRow == 4 && key is ConsoleKeyboardKey.Text -> 1.35f
                    isNumpad && safeRow == 4 && key is ConsoleKeyboardKey.Submit -> 1.45f
                    isNumpad -> 1f
                    safeRow == 0 -> when {
                        key.label.length >= 7 -> 1.65f
                        key.label == "http://" -> 1.45f
                        key.label.length >= 5 -> 1.20f
                        key.label.length >= 3 -> 1.00f
                        else -> 0.80f
                    }
                    safeRow in 1..3 -> 1f
                    safeRow == 4 -> when (key) {
                        ConsoleKeyboardKey.Shift, ConsoleKeyboardKey.Backspace -> 1.55f
                        else -> 1f
                    }
                    else -> when (key) {
                        ConsoleKeyboardKey.SymbolsToggle -> 1.30f
                        ConsoleKeyboardKey.Space -> if (state.singleLine) 2.55f else 2.15f
                        ConsoleKeyboardKey.Newline -> 0.85f
                        ConsoleKeyboardKey.Submit -> if (state.singleLine) 1.85f else 1.70f
                        is ConsoleKeyboardKey.Text -> 0.85f
                        else -> 0.90f
                    }
                }
            }
            val total = (leadingPad + trailingPad + weights.sum()).coerceAtLeast(0.001f)
            var cursor = leadingPad / total
            return weights.map { w ->
                val start = cursor
                val end = start + (w / total)
                cursor = end
                start to end
            }
        }

        fun keyCenterX(state: ConsoleKeyboardState, rowIdx: Int, colIdx: Int): Float {
            val spans = keyHorizontalSpans(state, rowIdx)
            val safeCol = colIdx.coerceIn(0, spans.lastIndex)
            val (start, end) = spans[safeCol]
            return (start + end) * 0.5f
        }

        fun nearestColForX(
            state: ConsoleKeyboardState,
            rowIdx: Int,
            targetX: Float,
            minCol: Int = 0,
            maxCol: Int = Int.MAX_VALUE
        ): Int {
            val spans = keyHorizontalSpans(state, rowIdx)
            if (spans.isEmpty()) return 0
            val lo = minCol.coerceIn(0, spans.lastIndex)
            val hi = maxCol.coerceIn(lo, spans.lastIndex)
            var bestCol = lo
            var bestDist = Float.MAX_VALUE
            for (c in lo..hi) {
                val center = (spans[c].first + spans[c].second) * 0.5f
                val dist = kotlin.math.abs(center - targetX)
                if (dist < bestDist) {
                    bestDist = dist
                    bestCol = c
                }
            }
            return bestCol
        }

        fun rowsForState(state: ConsoleKeyboardState): List<List<ConsoleKeyboardKey>> {
            if (state.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID) {
                return listOf(
                    listOf(ConsoleKeyboardKey.Paste, ConsoleKeyboardKey.Clipboard, ConsoleKeyboardKey.Revert),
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
                    ConsoleKeyboardKey.Clipboard,
                    ConsoleKeyboardKey.Clear,
                    ConsoleKeyboardKey.Revert
                )
                ConsoleKeyboardInputMode.USERNAME -> listOf(
                    ConsoleKeyboardKey.Text("_"),
                    ConsoleKeyboardKey.Text("-"),
                    ConsoleKeyboardKey.Text("."),
                    ConsoleKeyboardKey.Text("@"),
                    ConsoleKeyboardKey.Paste,
                    ConsoleKeyboardKey.Clipboard,
                    ConsoleKeyboardKey.Clear,
                    ConsoleKeyboardKey.Revert
                )
                ConsoleKeyboardInputMode.SECRET_TOKEN -> listOf(
                    ConsoleKeyboardKey.Paste,
                    ConsoleKeyboardKey.Clipboard,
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
                    ConsoleKeyboardKey.Clipboard,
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
                    ConsoleKeyboardKey.Clipboard,
                    ConsoleKeyboardKey.Clear,
                    ConsoleKeyboardKey.Revert
                )
            }
            val row1: List<ConsoleKeyboardKey> = if (state.keySet == ConsoleKeyboardKeySet.LETTERS) {
                val baseDigits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
                val rowKeys = if (state.inputMode == ConsoleKeyboardInputMode.SERVER_URL) {
                    baseDigits + listOf(".", ":")
                } else {
                    baseDigits
                }
                rowKeys.map { ConsoleKeyboardKey.Text(it) }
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
