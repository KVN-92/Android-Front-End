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
import androidx.compose.foundation.shape.RoundedCornerShape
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
    SPACE,
    BACKSPACE,
    SHIFT,
    SHIFT_ACTIVE,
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
    val keyGap = 0.dp

    val keyBounds = remember { mutableStateMapOf<Pair<Int, Int>, Rect>() }
    var gridOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var pressedTouchKey by remember { mutableStateOf<PressedTouchKey?>(null) }

    LaunchedEffect(state.inputMode, state.singleLine, state.keySet) {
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
            .background(panelBg)
            .consoleClickable { /* absorb taps on keyboard panel chrome */ },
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
                    bottom = if (fullScreen) 8.dp else 9.dp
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
                        Row(
                            modifier = Modifier
                                .clip(ConsolePlateShapes.Badge)
                                .background(
                                    (if (effectiveDualThumb) rightCursorColor else LauncherColors.TextSecondary)
                                        .copy(alpha = 0.20f)
                                )
                                .border(
                                    1.dp,
                                    (if (effectiveDualThumb) rightCursorColor else LauncherColors.TextSecondary)
                                        .copy(alpha = 0.72f),
                                    ConsolePlateShapes.Badge
                                )
                                .consoleClickable { controller.toggleDualThumbMode() }
                                .padding(horizontal = 5.dp, vertical = 1.5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ControllerGlyph(button = "SELECT", scale = 0.56f)
                            Text(
                                text = if (effectiveDualThumb) "DUAL" else "STD",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = CollectorHudMonoFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (effectiveDualThumb) rightCursorColor else LauncherColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                    if (!isNumpad && state.shiftMode != ConsoleKeyboardShiftMode.LOWER) {
                        KeyboardModeBadge(
                            text = if (state.shiftMode == ConsoleKeyboardShiftMode.CAPS_LOCK) "CAPS" else "SHIFT",
                            accent = LauncherColors.AccentAmber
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

            // Larger live preview text box with blinking thick caret, tap-to-place cursor & LB/RB steppers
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
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Badge)
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), ConsolePlateShapes.Badge)
                        .consoleClickable { controller.stepCursor(-1) }
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControllerGlyph(button = "LB", scale = 0.58f)
                    Text(
                        text = "◄",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                }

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

                Row(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Badge)
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), ConsolePlateShapes.Badge)
                        .consoleClickable { controller.stepCursor(1) }
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "►",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1
                    )
                    ControllerGlyph(button = "RB", scale = 0.58f)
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

            // Full-height weighted gapless key grid with outer-edge corner rounding and touch pop-out preview
            val gridOuterShape = remember { RoundedCornerShape(8.dp) }
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val gridWidthPx = with(density) { maxWidth.toPx() }
                val rowFillerColor = if (isOled) Color(0xFF06090F) else Color(0xFF0C111A)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(gridOuterShape)
                        .border(1.dp, theme.glassBorder.copy(alpha = 0.60f), gridOuterShape)
                        .onGloballyPositioned { gridOriginInRoot = it.positionInRoot() }
                        .pointerInput(rows.size, state.isOpen, state.inputMode) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                val hitDown = findKeyAt(down.position)
                                if (hitDown != null) {
                                    pressedTouchKey = hitDown
                                    controller.notifyTouchHoverTick()
                                }
                                var activeKey = hitDown
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    change.consume()
                                    if (!change.pressed) {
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
                                }
                                val released = activeKey
                                pressedTouchKey = null
                                if (released != null) {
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
                                        key is ConsoleKeyboardKey.Backspace -> KeycapTier.BACKSPACE
                                        isDigit -> KeycapTier.NUMBER
                                        else -> KeycapTier.UTILITY
                                    }
                                    val keyWeight = when {
                                        rowIdx == 0 -> 1f
                                        rowIdx == 4 && key is ConsoleKeyboardKey.Text -> 1.35f
                                        rowIdx == 4 && key is ConsoleKeyboardKey.Submit -> 1.45f
                                        else -> 1f
                                    }
                                    val shortcutButton = when (key) {
                                        ConsoleKeyboardKey.Backspace -> "X"
                                        ConsoleKeyboardKey.Submit -> "START"
                                        else -> null
                                    }
                                    val shortcutInline = key is ConsoleKeyboardKey.Submit
                                    val isTouchDown = pressedTouchKey?.row == rowIdx && pressedTouchKey?.col == colIdx
                                    DisposableEffect(rowIdx, colIdx) {
                                        onDispose { keyBounds.remove(rowIdx to colIdx) }
                                    }
                                    KeyboardKeycap(
                                        label = if (key is ConsoleKeyboardKey.Submit) state.submitRole.label else key.label,
                                        focused = focusedLeft,
                                        focusAccent = accentColor,
                                        tier = tier,
                                        accent = accentColor,
                                        isTouchPressed = isTouchDown,
                                        isNumpadDigit = isDigit,
                                        shortcutButton = shortcutButton,
                                        shortcutInline = shortcutInline,
                                        shortcutAlignEnd = key is ConsoleKeyboardKey.Backspace,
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
                            horizontalArrangement = Arrangement.spacedBy(keyGap)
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
                                DisposableEffect(0, colIdx) {
                                    onDispose { keyBounds.remove(0 to colIdx) }
                                }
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

                        // Rows 1..4: Numbers (+ . : strip in SERVER_URL), Letters / Symbols, Shift & Backspace
                        for (rowIdx in 1..4) {
                            val rowKeys = rows[rowIdx]
                            Row(
                                modifier = Modifier
                                    .weight(1.06f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(keyGap)
                            ) {
                                if (rowIdx == 3) {
                                    Box(
                                        modifier = Modifier
                                            .weight(0.25f)
                                            .fillMaxHeight()
                                            .background(rowFillerColor)
                                            .drawWithContent {
                                                drawContent()
                                                drawRect(
                                                    color = Color(0xB8000000),
                                                    topLeft = Offset.Zero,
                                                    size = Size(size.width, 0.5.dp.toPx())
                                                )
                                                drawRect(
                                                    color = Color(0xB8000000),
                                                    topLeft = Offset(0f, size.height - 0.5.dp.toPx()),
                                                    size = Size(size.width, 0.5.dp.toPx())
                                                )
                                            }
                                    )
                                }
                                rowKeys.forEachIndexed { colIdx, key ->
                                    val focusedLeft = safeRow == rowIdx && safeCol == colIdx
                                    val focusedRight = effectiveDualThumb && safeRightRow == rowIdx && safeRightCol == colIdx
                                    val isShiftLit = key is ConsoleKeyboardKey.Shift &&
                                        state.shiftMode != ConsoleKeyboardShiftMode.LOWER
                                    val isUrlStripSymbol = rowIdx == 1 &&
                                        state.inputMode == ConsoleKeyboardInputMode.SERVER_URL &&
                                        state.keySet == ConsoleKeyboardKeySet.LETTERS &&
                                        key is ConsoleKeyboardKey.Text &&
                                        (key.value == "." || key.value == ":")
                                    val tier = when {
                                        isShiftLit -> KeycapTier.SHIFT_ACTIVE
                                        key is ConsoleKeyboardKey.Shift -> KeycapTier.SHIFT
                                        key is ConsoleKeyboardKey.Backspace -> KeycapTier.BACKSPACE
                                        isUrlStripSymbol -> KeycapTier.CONTEXT_SYMBOL
                                        rowIdx == 1 && state.keySet == ConsoleKeyboardKeySet.LETTERS -> KeycapTier.NUMBER
                                        state.keySet == ConsoleKeyboardKeySet.SYMBOLS -> KeycapTier.CONTEXT_SYMBOL
                                        else -> KeycapTier.LETTER
                                    }
                                    val weight = when (key) {
                                        ConsoleKeyboardKey.Shift,
                                        ConsoleKeyboardKey.Backspace -> 1.55f
                                        else -> 1f
                                    }
                                    val shortcutButton = when (key) {
                                        ConsoleKeyboardKey.Backspace -> "X"
                                        ConsoleKeyboardKey.Shift -> if (effectiveDualThumb) "L3" else "LT"
                                        ConsoleKeyboardKey.CursorLeft -> "LB"
                                        ConsoleKeyboardKey.CursorRight -> "RB"
                                        else -> null
                                    }
                                    val isTouchDown = pressedTouchKey?.row == rowIdx && pressedTouchKey?.col == colIdx
                                    DisposableEffect(rowIdx, colIdx) {
                                        onDispose { keyBounds.remove(rowIdx to colIdx) }
                                    }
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
                                        shortcutButton = shortcutButton,
                                        shortcutInline = false,
                                        shortcutAlignEnd = key is ConsoleKeyboardKey.Backspace,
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
                                    Box(
                                        modifier = Modifier
                                            .weight(0.25f)
                                            .fillMaxHeight()
                                            .background(rowFillerColor)
                                            .drawWithContent {
                                                drawContent()
                                                drawRect(
                                                    color = Color(0xB8000000),
                                                    topLeft = Offset.Zero,
                                                    size = Size(size.width, 0.5.dp.toPx())
                                                )
                                                drawRect(
                                                    color = Color(0xB8000000),
                                                    topLeft = Offset(0f, size.height - 0.5.dp.toPx()),
                                                    size = Size(size.width, 0.5.dp.toPx())
                                                )
                                            }
                                    )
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
                                val tier = when (key) {
                                    ConsoleKeyboardKey.Submit -> KeycapTier.PRIMARY
                                    ConsoleKeyboardKey.Space -> KeycapTier.SPACE
                                    is ConsoleKeyboardKey.Text -> KeycapTier.CONTEXT_SYMBOL
                                    else -> KeycapTier.UTILITY
                                }
                                val shortcutButton = when (key) {
                                    ConsoleKeyboardKey.SymbolsToggle -> if (effectiveDualThumb) "R3" else "RT"
                                    ConsoleKeyboardKey.Space -> "Y"
                                    ConsoleKeyboardKey.Submit -> "START"
                                    ConsoleKeyboardKey.CursorLeft -> "LB"
                                    ConsoleKeyboardKey.CursorRight -> "RB"
                                    else -> null
                                }
                                val shortcutInline = key is ConsoleKeyboardKey.Space || key is ConsoleKeyboardKey.Submit
                                val isTouchDown = pressedTouchKey?.row == 5 && pressedTouchKey?.col == colIdx
                                DisposableEffect(5, colIdx) {
                                    onDispose { keyBounds.remove(5 to colIdx) }
                                }
                                KeyboardKeycap(
                                    label = label,
                                    focused = focusedLeft || focusedRight,
                                    focusAccent = if (focusedRight && !focusedLeft) rightCursorColor else accentColor,
                                    tier = tier,
                                    accent = accentColor,
                                    isTouchPressed = isTouchDown,
                                    shortcutButton = shortcutButton,
                                    shortcutInline = shortcutInline,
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
    shortcutButton: String? = null,
    shortcutInline: Boolean = false,
    shortcutAlignEnd: Boolean = false,
    compact: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK

    val bg = when {
        isTouchPressed -> focusAccent.copy(alpha = 0.60f)
        focused && tier == KeycapTier.PRIMARY -> focusAccent.copy(alpha = 0.72f)
        focused && tier == KeycapTier.SHIFT_ACTIVE -> LauncherColors.AccentAmber.copy(alpha = 0.64f)
        focused -> focusAccent.copy(alpha = 0.36f)
        tier == KeycapTier.PRIMARY -> accent.copy(alpha = 0.42f)
        tier == KeycapTier.SHIFT_ACTIVE -> LauncherColors.AccentAmber.copy(alpha = 0.48f)
        tier == KeycapTier.SHIFT -> if (isOled) Color(0xFF281F0E) else Color(0xFF332712)
        tier == KeycapTier.BACKSPACE -> if (isOled) Color(0xFF2C141A) else Color(0xFF381921)
        tier == KeycapTier.SPACE -> if (isOled) Color(0xFF10151F) else Color(0xFF161C28)
        tier == KeycapTier.NUMBER -> if (isOled) Color(0xFF13253B) else Color(0xFF19304B)
        tier == KeycapTier.CONTEXT_SYMBOL -> if (isOled) Color(0xFF101D29) else Color(0xFF152534)
        tier == KeycapTier.UTILITY -> if (isOled) Color(0xFF0B0F17) else Color(0xFF101622)
        else -> if (isOled) Color(0xFF161B24) else Color(0xFF1C2230)
    }
    val innerRimColor = when {
        tier == KeycapTier.PRIMARY -> accent.copy(alpha = 0.52f)
        tier == KeycapTier.SHIFT_ACTIVE -> Color(0xCCFDE68A)
        tier == KeycapTier.BACKSPACE -> Color(0x55FB7185)
        tier == KeycapTier.SHIFT -> Color(0x44FCD34D)
        else -> Color.White.copy(alpha = 0.055f)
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
        isNumpadDigit || tier == KeycapTier.CONTEXT_SYMBOL || tier == KeycapTier.PRIMARY ||
            tier == KeycapTier.SHIFT_ACTIVE || tier == KeycapTier.NUMBER -> FontWeight.Bold
        else -> FontWeight.SemiBold
    }
    val textColor = when {
        focused || isTouchPressed || tier == KeycapTier.PRIMARY || tier == KeycapTier.SHIFT_ACTIVE -> Color.White
        tier == KeycapTier.SHIFT -> Color(0xFFFCD34D)
        tier == KeycapTier.BACKSPACE -> Color(0xFFFDA4AF)
        tier == KeycapTier.SPACE -> Color(0xFFCBD5E1)
        tier == KeycapTier.NUMBER -> Color(0xFFBDE0FF)
        tier == KeycapTier.CONTEXT_SYMBOL -> Color(0xFFCBE8FF)
        tier == KeycapTier.UTILITY -> Color(0xFFA9B8CF)
        else -> Color(0xFFF4F7FC)
    }

    Box(
        modifier = modifier
            .zIndex(if (focused || isTouchPressed) 4f else 0f)
            .clip(RectangleShape)
            .background(bg)
            .drawWithContent {
                drawContent()
                val hairline = 0.5.dp.toPx()
                // Crisp flush internal grid dividers + subtle top/left bevel highlight
                drawRect(
                    color = innerRimColor,
                    topLeft = Offset(hairline, hairline),
                    size = Size((size.width - hairline * 2f).coerceAtLeast(1f), hairline)
                )
                drawRect(
                    color = innerRimColor,
                    topLeft = Offset(hairline, hairline),
                    size = Size(hairline, (size.height - hairline * 2f).coerceAtLeast(1f))
                )
                drawRect(
                    color = Color(0xB8000000),
                    topLeft = Offset.Zero,
                    size = Size(size.width, hairline)
                )
                drawRect(
                    color = Color(0xB8000000),
                    topLeft = Offset(0f, size.height - hairline),
                    size = Size(size.width, hairline)
                )
                drawRect(
                    color = Color(0xB8000000),
                    topLeft = Offset.Zero,
                    size = Size(hairline, size.height)
                )
                drawRect(
                    color = Color(0xB8000000),
                    topLeft = Offset(size.width - hairline, 0f),
                    size = Size(hairline, size.height)
                )
                if (focused || isTouchPressed) {
                    val stroke = 2.25.dp.toPx()
                    val half = stroke * 0.5f
                    drawRect(
                        color = focusAccent,
                        topLeft = Offset(half, half),
                        size = Size((size.width - stroke).coerceAtLeast(1f), (size.height - stroke).coerceAtLeast(1f)),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
                    )
                }
            }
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
        if (!shortcutButton.isNullOrBlank() && !shortcutInline) {
            ControllerGlyph(
                button = shortcutButton,
                scale = if (shortcutButton == "X") 0.54f else 0.52f,
                modifier = Modifier
                    .align(if (shortcutAlignEnd) Alignment.TopEnd else Alignment.TopStart)
                    .padding(top = 3.dp, start = 1.dp, end = 1.dp)
            )
        }

        if (!shortcutButton.isNullOrBlank() && shortcutInline) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (tier == KeycapTier.SPACE) 2.dp else 0.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControllerGlyph(
                        button = shortcutButton,
                        scale = if (tier == KeycapTier.SPACE) 0.62f else 0.58f
                    )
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
                if (tier == KeycapTier.SPACE) {
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(Color.White.copy(alpha = if (focused || isTouchPressed) 0.62f else 0.28f))
                    )
                }
            }
        } else {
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
}
