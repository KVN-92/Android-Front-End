package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.UiSoundPack
import com.kvn92.androidfrontend.ui.audio.ConsoleUiSoundPlayer
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardController
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardInputMode
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardKey
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardKeySet
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardShiftMode
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardState
import kotlin.math.roundToInt

val LocalConsoleKeyboard = staticCompositionLocalOf<ConsoleKeyboardController?> { null }

private enum class KeycapTier {
    LETTER,
    NUMBER,
    UTILITY,
    CONTEXT_SYMBOL,
    PRIMARY
}

private data class PressedTouchKey(
    val row: Int,
    val col: Int,
    val label: String,
    val rect: Rect
)

/**
 * Borderless controller-first QWERTY / Number Pad keyboard panel rendered edge-to-edge on the
 * Secondary/Companion screen in dual-screen mode, or bottom-docked on the Primary screen in
 * single-screen mode. Features 3-tier hardware shading, Standard & Dual-Thumb typing modes,
 * touch slide-to-aim pop-out preview, larger tap-to-place-cursor preview bar, and spread-out legend.
 */
@Composable
fun ConsoleControllerKeyboardPanel(
    state: ConsoleKeyboardState,
    controller: ConsoleKeyboardController,
    accentColor: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    fullScreen: Boolean = false,
    uiSoundPack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE,
    uiSfxVolume: Float = 0.80f,
    systemVolumeStep: Int = 8
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val isNumpad = state.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID
    val effectiveDualThumb = state.dualThumbMode && !isNumpad
    val rightCursorColor = LauncherColors.AccentAmber
    val rows = remember(state.shiftMode, state.keySet, state.singleLine, state.submitRole, state.inputMode) {
        ConsoleKeyboardController.rowsForState(state)
    }

    val soundPlayer = remember { ConsoleUiSoundPlayer() }
    LaunchedEffect(uiSoundPack, uiSfxVolume, systemVolumeStep) {
        soundPlayer.configure(uiSoundPack, uiSfxVolume, systemVolumeStep)
    }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }
    var lastTick by remember { mutableLongStateOf(state.soundTickToken) }
    var lastConfirm by remember { mutableLongStateOf(state.soundConfirmToken) }
    LaunchedEffect(state.soundTickToken) {
        if (state.soundTickToken != lastTick) {
            lastTick = state.soundTickToken
            soundPlayer.playTick()
        }
    }
    LaunchedEffect(state.soundConfirmToken) {
        if (state.soundConfirmToken != lastConfirm) {
            lastConfirm = state.soundConfirmToken
            soundPlayer.playConfirm()
        }
    }

    val panelShape = if (fullScreen) RectangleShape else ConsolePlateShapes.Control
    val panelBg = if (fullScreen) {
        if (isOled) Color(0xFF000000) else theme.background.copy(alpha = 0.99f)
    } else {
        if (isOled) Color(0xFF020408) else theme.backgroundElevated.copy(alpha = 0.98f)
    }
    val wellBg = if (isOled) Color(0xFF080B12) else Color.Black.copy(alpha = 0.48f)
    val safeRow = state.focusedRow.coerceIn(0, rows.lastIndex)
    val safeCol = state.focusedCol.coerceIn(0, rows[safeRow].lastIndex)
    val safeRightRow = state.rightFocusedRow.coerceIn(0, rows.lastIndex)
    val safeRightCol = state.rightFocusedCol.coerceIn(0, rows[safeRightRow].lastIndex)
    val keyGap = if (compact) 4.dp else 5.dp

    val keyBounds = remember { mutableStateMapOf<Pair<Int, Int>, Rect>() }
    var gridOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var pressedTouchKey by remember { mutableStateOf<PressedTouchKey?>(null) }

    LaunchedEffect(state.inputMode, state.singleLine, state.keySet) {
        keyBounds.clear()
        pressedTouchKey = null
    }

    val latestRows by rememberUpdatedState(rows)
    val latestSubmitLabel by rememberUpdatedState(state.submitRole.label)
    val latestShiftMode by rememberUpdatedState(state.shiftMode)
    val latestKeySet by rememberUpdatedState(state.keySet)

    fun resolveKeyLabel(key: ConsoleKeyboardKey): String = when (key) {
        ConsoleKeyboardKey.Shift -> when (latestShiftMode) {
            ConsoleKeyboardShiftMode.CAPS_LOCK -> "⇪"
            else -> "⇧"
        }
        ConsoleKeyboardKey.SymbolsToggle ->
            if (latestKeySet == ConsoleKeyboardKeySet.LETTERS) "#+=" else "ABC"
        ConsoleKeyboardKey.Submit -> latestSubmitLabel
        else -> key.label
    }

    fun findKeyAt(localPoint: Offset): PressedTouchKey? {
        val rootPoint = localPoint + gridOriginInRoot
        for ((coords, rect) in keyBounds) {
            if (rect.contains(rootPoint)) {
                val r = coords.first
                val c = coords.second
                val key = latestRows.getOrNull(r)?.getOrNull(c) ?: return null
                return PressedTouchKey(r, c, resolveKeyLabel(key), rect.translate(-gridOriginInRoot))
            }
        }
        return null
    }

    // No outer border around the whole keyboard panel.
    Column(
        modifier = modifier
            .clip(panelShape)
            .background(panelBg),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(
                    start = if (fullScreen) 8.dp else 10.dp,
                    end = if (fullScreen) 8.dp else 10.dp,
                    top = if (fullScreen) 7.dp else 8.dp,
                    bottom = if (compact) 5.dp else 6.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
        ) {
            // Header: Field title + context/mode badges + Dual-Thumb toggle + Keep & Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = state.title.ifBlank { "Text Input" }.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            fontSize = if (compact) 10.sp else 11.sp
                        ),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    state.inputMode.badgeLabel?.let { badge ->
                        KeyboardModeBadge(
                            text = badge,
                            accent = if (isNumpad) rightCursorColor else accentColor
                        )
                    }
                    if (!isNumpad) {
                        KeyboardModeBadge(
                            text = if (compact) {
                                if (effectiveDualThumb) "SEL • DUAL" else "SEL • STD"
                            } else {
                                if (effectiveDualThumb) "DUAL THUMB" else "STANDARD"
                            },
                            accent = if (effectiveDualThumb) rightCursorColor else LauncherColors.TextSecondary,
                            modifier = Modifier.consoleClickable { controller.toggleDualThumbMode() }
                        )
                    }
                    if (!isNumpad && state.shiftMode != ConsoleKeyboardShiftMode.LOWER) {
                        KeyboardModeBadge(
                            text = if (state.shiftMode == ConsoleKeyboardShiftMode.CAPS_LOCK) "CAPS" else "SHIFT",
                            accent = accentColor
                        )
                    }
                    if (!isNumpad && state.keySet == ConsoleKeyboardKeySet.SYMBOLS) {
                        KeyboardModeBadge(text = "SYM", accent = rightCursorColor)
                    }
                }
                ControllerGlyph(
                    button = "B",
                    actionLabel = "Keep & Close",
                    tint = accentColor,
                    modifier = Modifier.consoleClickable { controller.closeKeepingText() }
                )
            }

            // Larger live preview text box with blinking thick caret & tap-to-place cursor
            val previewScroll = rememberScrollState()
            val safeCursor = state.cursorIndex.coerceIn(0, state.text.length)
            val displayText = if (state.isSecret && !state.isSecretRevealed) {
                "•".repeat(state.text.length)
            } else {
                state.text.replace('\n', '↵')
            }
            var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

            val caretAlpha = if (reduceMotion) {
                1f
            } else {
                val blinkTransition = rememberInfiniteTransition(label = "kbCaretBlink")
                val v by blinkTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        animation = keyframes {
                            durationMillis = 1060
                            1f at 0
                            1f at 500
                            0f at 530
                            0f at 1030
                        },
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "kbCaretAlpha"
                )
                v
            }

            LaunchedEffect(safeCursor, displayText.length, textLayout) {
                val layout = textLayout ?: return@LaunchedEffect
                val rect = runCatching {
                    layout.getCursorRect(safeCursor.coerceIn(0, displayText.length))
                }.getOrNull() ?: return@LaunchedEffect
                val target = (rect.right - with(density) { 48.dp.toPx() }).toInt().coerceAtLeast(0)
                previewScroll.scrollTo(target.coerceIn(0, previewScroll.maxValue))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(ConsolePlateShapes.Control)
                    .background(wellBg)
                    .border(1.25.dp, accentColor.copy(alpha = 0.56f), ConsolePlateShapes.Control)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(previewScroll),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (displayText.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height(22.dp)
                                    .background(accentColor.copy(alpha = caretAlpha))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = state.placeholder.ifBlank { "Type with controller or touch..." },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = if (compact) 17.sp else 18.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = LauncherColors.TextMuted,
                                maxLines = 1
                            )
                        }
                    } else {
                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = if (compact) 18.sp else 19.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LauncherColors.TextPrimary,
                            maxLines = 1,
                            onTextLayout = { textLayout = it },
                            modifier = Modifier
                                .pointerInput(displayText) {
                                    detectTapGestures { offset ->
                                        val layout = textLayout ?: return@detectTapGestures
                                        val idx = layout.getOffsetForPosition(offset)
                                        controller.moveCursorTo(idx)
                                    }
                                }
                                .drawWithContent {
                                    drawContent()
                                    val layout = textLayout ?: return@drawWithContent
                                    val clamped = safeCursor.coerceIn(0, displayText.length)
                                    val rect = runCatching { layout.getCursorRect(clamped) }.getOrNull()
                                        ?: return@drawWithContent
                                    val caretW = 2.5.dp.toPx()
                                    drawRect(
                                        color = accentColor.copy(alpha = caretAlpha),
                                        topLeft = Offset(rect.left - caretW * 0.25f, rect.top + 1f),
                                        size = Size(caretW, (rect.bottom - rect.top - 2f).coerceAtLeast(18.dp.toPx()))
                                    )
                                }
                        )
                    }
                }

                if (state.isSecret) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(ConsolePlateShapes.Badge)
                            .background(theme.surfaceVariant)
                            .border(1.25.dp, Color(0x55C8D8F0), ConsolePlateShapes.Badge)
                            .consoleClickable { controller.toggleSecretRevealed() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isSecretRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (state.isSecretRevealed) "Hide text" else "Show text",
                            tint = if (state.isSecretRevealed) accentColor else LauncherColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Full-height weighted key grid with touch slide-to-aim pop-out preview
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val gridWidthPx = with(density) { maxWidth.toPx() }
                val gridHeightPx = with(density) { maxHeight.toPx() }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { gridOriginInRoot = it.positionInRoot() }
                        .pointerInput(rows.size, state.isOpen, state.inputMode) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val hitDown = findKeyAt(down.position)
                                if (hitDown != null) {
                                    pressedTouchKey = hitDown
                                    controller.notifyTouchHoverTick()
                                }
                                var activeKey = hitDown
                                var completedCleanly = true
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    val hovered = findKeyAt(change.position)
                                    if (hovered?.row != activeKey?.row || hovered?.col != activeKey?.col) {
                                        activeKey = hovered
                                        pressedTouchKey = hovered
                                        if (hovered != null) {
                                            controller.notifyTouchHoverTick()
                                        }
                                    }
                                    if (change.isConsumed) {
                                        completedCleanly = false
                                    }
                                }
                                val released = activeKey
                                pressedTouchKey = null
                                if (completedCleanly && released != null) {
                                    controller.pressKeyAt(released.row, released.col)
                                }
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(keyGap)
                ) {
                    if (isNumpad) {
                        rows.forEachIndexed { rowIdx, rowKeys ->
                            val rowWeight = if (rowIdx == 0) 0.72f else 1.15f
                            Row(
                                modifier = Modifier
                                    .weight(rowWeight)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(keyGap)
                            ) {
                                rowKeys.forEachIndexed { colIdx, key ->
                                    val focusedLeft = safeRow == rowIdx && safeCol == colIdx
                                    val isDigit = key is ConsoleKeyboardKey.Text
                                    val tier = when {
                                        key is ConsoleKeyboardKey.Submit -> KeycapTier.PRIMARY
                                        isDigit -> KeycapTier.NUMBER
                                        else -> KeycapTier.UTILITY
                                    }
                                    val keyWeight = when {
                                        rowIdx == 0 -> 1f
                                        rowIdx == 4 && key is ConsoleKeyboardKey.Text -> 1.35f
                                        rowIdx == 4 && key is ConsoleKeyboardKey.Submit -> 1.45f
                                        else -> 1f
                                    }
                                    val isTouchDown = pressedTouchKey?.row == rowIdx && pressedTouchKey?.col == colIdx
                                    KeyboardKeycap(
                                        label = if (key is ConsoleKeyboardKey.Submit) state.submitRole.label else key.label,
                                        focused = focusedLeft,
                                        focusAccent = accentColor,
                                        tier = tier,
                                        accent = accentColor,
                                        isTouchPressed = isTouchDown,
                                        isNumpadDigit = isDigit,
                                        compact = compact,
                                        onAccessibilityClick = { controller.pressKeyAt(rowIdx, colIdx) },
                                        modifier = Modifier
                                            .weight(keyWeight)
                                            .fillMaxHeight()
                                            .onGloballyPositioned { coords ->
                                                keyBounds[rowIdx to colIdx] = coords.boundsInRoot()
                                            }
                                    )
                                }
                            }
                        }
                    } else {
                        // Row 0: Tailored quick bar
                        val quickRow = rows[0]
                        Row(
                            modifier = Modifier
                                .weight(0.76f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
                        ) {
                            quickRow.forEachIndexed { colIdx, key ->
                                val focusedLeft = safeRow == 0 && safeCol == colIdx
                                val focusedRight = effectiveDualThumb && safeRightRow == 0 && safeRightCol == colIdx
                                val quickKeyWeight = when {
                                    key.label.length >= 7 -> 1.65f
                                    key.label == "http://" -> 1.45f
                                    key.label.length >= 5 -> 1.20f
                                    key.label.length >= 3 -> 1.00f
                                    else -> 0.80f
                                }
                                val isTouchDown = pressedTouchKey?.row == 0 && pressedTouchKey?.col == colIdx
                                KeyboardKeycap(
                                    label = key.label,
                                    focused = focusedLeft || focusedRight,
                                    focusAccent = if (focusedRight && !focusedLeft) rightCursorColor else accentColor,
                                    tier = if (key is ConsoleKeyboardKey.Text) KeycapTier.CONTEXT_SYMBOL else KeycapTier.UTILITY,
                                    accent = accentColor,
                                    isTouchPressed = isTouchDown,
                                    isQuickKey = true,
                                    compact = compact,
                                    onAccessibilityClick = { controller.pressKeyAt(0, colIdx) },
                                    modifier = Modifier
                                        .weight(quickKeyWeight)
                                        .fillMaxHeight()
                                        .onGloballyPositioned { coords ->
                                            keyBounds[0 to colIdx] = coords.boundsInRoot()
                                        }
                                )
                            }
                        }

                        // Rows 1..4: Numbers / Letters / Symbols, Shift & Backspace
                        for (rowIdx in 1..4) {
                            val rowKeys = rows[rowIdx]
                            Row(
                                modifier = Modifier
                                    .weight(1.06f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(keyGap)
                            ) {
                                if (rowIdx == 3) {
                                    Spacer(modifier = Modifier.weight(0.25f))
                                }
                                rowKeys.forEachIndexed { colIdx, key ->
                                    val focusedLeft = safeRow == rowIdx && safeCol == colIdx
                                    val focusedRight = effectiveDualThumb && safeRightRow == rowIdx && safeRightCol == colIdx
                                    val isShiftLit = key is ConsoleKeyboardKey.Shift &&
                                        state.shiftMode != ConsoleKeyboardShiftMode.LOWER
                                    val tier = when {
                                        isShiftLit -> KeycapTier.PRIMARY
                                        key is ConsoleKeyboardKey.Shift || key is ConsoleKeyboardKey.Backspace -> KeycapTier.UTILITY
                                        rowIdx == 1 && state.keySet == ConsoleKeyboardKeySet.LETTERS -> KeycapTier.NUMBER
                                        state.keySet == ConsoleKeyboardKeySet.SYMBOLS -> KeycapTier.CONTEXT_SYMBOL
                                        else -> KeycapTier.LETTER
                                    }
                                    val weight = when (key) {
                                        ConsoleKeyboardKey.Shift,
                                        ConsoleKeyboardKey.Backspace -> 1.55f
                                        else -> 1f
                                    }
                                    val isTouchDown = pressedTouchKey?.row == rowIdx && pressedTouchKey?.col == colIdx
                                    KeyboardKeycap(
                                        label = when (key) {
                                            ConsoleKeyboardKey.Shift -> when (state.shiftMode) {
                                                ConsoleKeyboardShiftMode.CAPS_LOCK -> "⇪"
                                                else -> "⇧"
                                            }
                                            else -> key.label
                                        },
                                        focused = focusedLeft || focusedRight,
                                        focusAccent = if (focusedRight && !focusedLeft) rightCursorColor else accentColor,
                                        tier = tier,
                                        accent = accentColor,
                                        isTouchPressed = isTouchDown,
                                        compact = compact,
                                        onAccessibilityClick = { controller.pressKeyAt(rowIdx, colIdx) },
                                        modifier = Modifier
                                            .weight(weight)
                                            .fillMaxHeight()
                                            .onGloballyPositioned { coords ->
                                                keyBounds[rowIdx to colIdx] = coords.boundsInRoot()
                                            }
                                    )
                                }
                                if (rowIdx == 3) {
                                    Spacer(modifier = Modifier.weight(0.25f))
                                }
                            }
                        }

                        // Row 5: Bottom action bar
                        val bottomRow = rows[5]
                        Row(
                            modifier = Modifier
                                .weight(1.06f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(keyGap)
                        ) {
                            bottomRow.forEachIndexed { colIdx, key ->
                                val focusedLeft = safeRow == 5 && safeCol == colIdx
                                val focusedRight = effectiveDualThumb && safeRightRow == 5 && safeRightCol == colIdx
                                val weight = when (key) {
                                    ConsoleKeyboardKey.SymbolsToggle -> 1.30f
                                    ConsoleKeyboardKey.Space -> if (state.singleLine) 2.55f else 2.15f
                                    ConsoleKeyboardKey.Newline -> 0.85f
                                    ConsoleKeyboardKey.Submit -> if (state.singleLine) 1.85f else 1.70f
                                    is ConsoleKeyboardKey.Text -> 0.85f
                                    else -> 0.90f
                                }
                                val label = when (key) {
                                    ConsoleKeyboardKey.SymbolsToggle ->
                                        if (state.keySet == ConsoleKeyboardKeySet.LETTERS) "#+=" else "ABC"
                                    ConsoleKeyboardKey.Submit -> state.submitRole.label
                                    else -> key.label
                                }
                                val tier = when {
                                    key is ConsoleKeyboardKey.Submit -> KeycapTier.PRIMARY
                                    key is ConsoleKeyboardKey.Text -> KeycapTier.CONTEXT_SYMBOL
                                    else -> KeycapTier.UTILITY
                                }
                                val isTouchDown = pressedTouchKey?.row == 5 && pressedTouchKey?.col == colIdx
                                KeyboardKeycap(
                                    label = label,
                                    focused = focusedLeft || focusedRight,
                                    focusAccent = if (focusedRight && !focusedLeft) rightCursorColor else accentColor,
                                    tier = tier,
                                    accent = accentColor,
                                    isTouchPressed = isTouchDown,
                                    compact = compact,
                                    onAccessibilityClick = { controller.pressKeyAt(5, colIdx) },
                                    modifier = Modifier
                                        .weight(weight)
                                        .fillMaxHeight()
                                        .onGloballyPositioned { coords ->
                                            keyBounds[5 to colIdx] = coords.boundsInRoot()
                                        }
                                )
                            }
                        }
                    }
                }

                // Floating touch pop-out preview tile above pressed key (edge-clamped)
                pressedTouchKey?.let { active ->
                    val popW = with(density) { (maxOf(54.dp, with(density) { active.rect.width.toDp() } + 8.dp)).toPx() }
                    val popH = with(density) { 54.dp.toPx() }
                    val gapPx = with(density) { 10.dp.toPx() }
                    val rawX = active.rect.center.x - popW * 0.5f
                    val clampedX = rawX.coerceIn(
                        with(density) { 4.dp.toPx() },
                        (gridWidthPx - popW - with(density) { 4.dp.toPx() }).coerceAtLeast(with(density) { 4.dp.toPx() })
                    )
                    val aboveY = active.rect.top - popH - gapPx
                    val popY = aboveY.coerceAtLeast(-with(density) { 56.dp.toPx() })
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(clampedX.roundToInt(), popY.roundToInt()) }
                            .zIndex(10f)
                            .sizeIn(minWidth = 54.dp, minHeight = 54.dp)
                            .shadow(10.dp, ConsolePlateShapes.Control)
                            .clip(ConsolePlateShapes.Control)
                            .background(Color(0xFF1E293B))
                            .border(2.dp, accentColor, ConsolePlateShapes.Control)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = active.label,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = CollectorHudMonoFontFamily,
                                fontSize = if (active.label.length > 3) 16.sp else 24.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Spread-out recessed footer legend bar with 1dp top hairline
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isOled) Color(0xFF000000) else Color(0xFF0A0E16))
                .border(0.dp, Color.Transparent)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        color = theme.glassBorder,
                        topLeft = Offset.Zero,
                        size = Size(size.width, 1.dp.toPx())
                    )
                }
                .padding(horizontal = if (compact) 8.dp else 14.dp, vertical = if (compact) 5.dp else 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isNumpad) {
                ControllerGlyph(button = "X", actionLabel = "Del", tint = accentColor)
                ControllerGlyph(button = "LB/RB", actionLabel = "Cursor", tint = accentColor)
                ControllerGlyph(button = "L3/R3", actionLabel = "4/6", tint = accentColor)
                ControllerGlyph(button = "START", actionLabel = "Done", tint = accentColor)
            } else if (effectiveDualThumb && compact) {
                ControllerGlyph(button = "LT/RT", actionLabel = "L/R", tint = rightCursorColor)
                ControllerGlyph(button = "LB/RB", actionLabel = "Cur", tint = accentColor)
                ControllerGlyph(button = "L3/R3", actionLabel = "Shf/Sym", tint = accentColor)
                ControllerGlyph(button = "X", actionLabel = "Del", tint = accentColor)
                ControllerGlyph(button = "START", actionLabel = "Done", tint = accentColor)
            } else if (effectiveDualThumb) {
                ControllerGlyph(button = "LT/RT", actionLabel = "L/R", tint = rightCursorColor)
                ControllerGlyph(button = "LB/RB", actionLabel = "Cursor", tint = accentColor)
                ControllerGlyph(button = "L3/R3", actionLabel = "Shift/Sym", tint = accentColor)
                ControllerGlyph(button = "X", actionLabel = "Del", tint = accentColor)
                ControllerGlyph(button = "SELECT", actionLabel = "Std", tint = rightCursorColor)
                ControllerGlyph(button = "START", actionLabel = "Done", tint = accentColor)
            } else if (compact) {
                ControllerGlyph(button = "X", actionLabel = "Del", tint = accentColor)
                ControllerGlyph(button = "Y", actionLabel = "Space", tint = accentColor)
                ControllerGlyph(button = "LB/RB", actionLabel = "Cur", tint = accentColor)
                ControllerGlyph(button = "LT/RT", actionLabel = "Shf/Sym", tint = accentColor)
                ControllerGlyph(button = "START", actionLabel = "Done", tint = accentColor)
            } else {
                ControllerGlyph(button = "X", actionLabel = "Del", tint = accentColor)
                ControllerGlyph(button = "Y", actionLabel = "Space", tint = accentColor)
                ControllerGlyph(button = "LB/RB", actionLabel = "Cursor", tint = accentColor)
                ControllerGlyph(button = "L3/R3", actionLabel = "F/J", tint = accentColor)
                ControllerGlyph(button = "LT/RT", actionLabel = "Shift/Sym", tint = accentColor)
                ControllerGlyph(button = "SELECT", actionLabel = "Dual", tint = accentColor)
                ControllerGlyph(button = "START", actionLabel = "Done", tint = accentColor)
            }
        }
    }
}

@Composable
private fun KeyboardModeBadge(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(ConsolePlateShapes.Badge)
            .background(accent.copy(alpha = 0.22f))
            .border(1.dp, accent.copy(alpha = 0.78f), ConsolePlateShapes.Badge)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            ),
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun KeyboardKeycap(
    label: String,
    focused: Boolean,
    focusAccent: Color,
    tier: KeycapTier,
    accent: Color,
    onAccessibilityClick: () -> Unit,
    modifier: Modifier = Modifier,
    isTouchPressed: Boolean = false,
    isQuickKey: Boolean = false,
    isNumpadDigit: Boolean = false,
    compact: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK

    val bg = when {
        isTouchPressed -> focusAccent.copy(alpha = 0.56f)
        focused && tier == KeycapTier.PRIMARY -> focusAccent.copy(alpha = 0.62f)
        focused -> focusAccent.copy(alpha = 0.36f)
        tier == KeycapTier.PRIMARY -> accent.copy(alpha = 0.34f)
        tier == KeycapTier.NUMBER -> if (isOled) Color(0xFF142436) else Color(0xFF192B3F)
        tier == KeycapTier.CONTEXT_SYMBOL -> if (isOled) Color(0xFF101724) else Color(0xFF131B29)
        tier == KeycapTier.UTILITY -> if (isOled) Color(0xFF0C1018) else Color(0xFF111620)
        else -> if (isOled) Color(0xFF171D28) else Color(0xFF1D2432)
    }
    val borderColor = when {
        isTouchPressed || focused -> focusAccent
        tier == KeycapTier.PRIMARY -> accent.copy(alpha = 0.88f)
        tier == KeycapTier.NUMBER -> Color(0x7082B7F5)
        tier == KeycapTier.CONTEXT_SYMBOL -> accent.copy(alpha = 0.48f)
        tier == KeycapTier.UTILITY -> Color(0x4CB8C8DF)
        else -> Color(0x66DCE7F7)
    }
    val borderWidth = when {
        isTouchPressed || focused -> 2.5.dp
        tier == KeycapTier.PRIMARY -> 1.75.dp
        else -> 1.35.dp
    }
    val fontSize = when {
        isNumpadDigit -> 22.sp
        isQuickKey && label.length >= 7 -> if (compact) 9.5.sp else 11.sp
        isQuickKey && label.length >= 4 -> if (compact) 10.5.sp else 11.5.sp
        isQuickKey -> if (compact) 13.sp else 14.sp
        label.length >= 5 -> if (compact) 11.5.sp else 12.5.sp
        label.length in 2..4 -> if (compact) 12.5.sp else 13.5.sp
        else -> if (compact) 17.sp else 18.sp
    }
    val fontWeight = when {
        focused || isTouchPressed -> FontWeight.ExtraBold
        isNumpadDigit || tier == KeycapTier.CONTEXT_SYMBOL || tier == KeycapTier.PRIMARY -> FontWeight.Bold
        tier == KeycapTier.NUMBER -> FontWeight.Bold
        else -> FontWeight.SemiBold
    }
    val textColor = when {
        focused || isTouchPressed -> Color.White
        tier == KeycapTier.PRIMARY -> Color(0xFFF6F9FF)
        tier == KeycapTier.NUMBER -> Color(0xFFCDE3FF)
        tier == KeycapTier.CONTEXT_SYMBOL -> Color(0xFFEAF2FF)
        tier == KeycapTier.UTILITY -> Color(0xFFBFCBE0)
        else -> Color(0xFFF4F7FC)
    }

    Box(
        modifier = modifier
            .clip(ConsolePlateShapes.Chip)
            .background(bg)
            .border(borderWidth, borderColor, ConsolePlateShapes.Chip)
            .semantics {
                role = Role.Button
                onClick {
                    onAccessibilityClick()
                    true
                }
            }
            .padding(horizontal = if (isQuickKey) 2.dp else if (compact) 4.dp else 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = CollectorHudMonoFontFamily,
                fontSize = fontSize,
                fontWeight = fontWeight
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}
