package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.UiSoundPack
import com.kvn92.androidfrontend.ui.audio.ConsoleUiSoundPlayer
import com.kvn92.androidfrontend.ui.theme.CollectorHudMonoFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardController
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardInputMode
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardKey
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardKeySet
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardShiftMode
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardState

val LocalConsoleKeyboard = staticCompositionLocalOf<ConsoleKeyboardController?> { null }

/**
 * Chamfered, controller-first QWERTY / Number Pad keyboard panel rendered edge-to-edge on the
 * Secondary/Companion screen in dual-screen mode, or bottom-docked on the Primary screen in
 * single-screen mode.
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
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val isNumpad = state.inputMode == ConsoleKeyboardInputMode.NUMERIC_ID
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
        if (isOled) Color(0xFF030508) else theme.background.copy(alpha = 0.99f)
    } else {
        if (isOled) Color(0xFF04060A) else theme.backgroundElevated.copy(alpha = 0.98f)
    }
    val wellBg = if (isOled) Color(0xFF0A0D14) else Color.Black.copy(alpha = 0.44f)
    val safeRow = state.focusedRow.coerceIn(0, rows.lastIndex)
    val safeCol = state.focusedCol.coerceIn(0, rows[safeRow].lastIndex)
    val keyGap = if (compact) 4.dp else 5.dp

    Column(
        modifier = modifier
            .clip(panelShape)
            .background(panelBg)
            .border(1.5.dp, accentColor.copy(alpha = 0.65f), panelShape)
            .padding(
                horizontal = if (fullScreen) 6.dp else 10.dp,
                vertical = if (fullScreen) 6.dp else 8.dp
            ),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        // Slim Header: Field title + context/mode badges + Keep & Close prompt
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
                        accent = if (isNumpad) LauncherColors.AccentAmber else accentColor
                    )
                }
                if (!isNumpad && state.shiftMode != ConsoleKeyboardShiftMode.LOWER) {
                    KeyboardModeBadge(
                        text = if (state.shiftMode == ConsoleKeyboardShiftMode.CAPS_LOCK) "CAPS" else "SHIFT",
                        accent = accentColor
                    )
                }
                if (!isNumpad && state.keySet == ConsoleKeyboardKeySet.SYMBOLS) {
                    KeyboardModeBadge(text = "SYM", accent = LauncherColors.AccentAmber)
                }
            }
            ControllerGlyph(
                button = "B",
                actionLabel = "Keep & Close",
                tint = accentColor,
                modifier = Modifier.consoleClickable { controller.closeKeepingText() }
            )
        }

        // Slim live preview bar with caret and optional secret toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ConsolePlateShapes.Control)
                .background(wellBg)
                .border(1.25.dp, accentColor.copy(alpha = 0.52f), ConsolePlateShapes.Control)
                .padding(horizontal = 10.dp, vertical = if (compact) 5.dp else 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val previewScroll = rememberScrollState()
            val safeCursor = state.cursorIndex.coerceIn(0, state.text.length)
            val displayText = if (state.isSecret && !state.isSecretRevealed) {
                "•".repeat(state.text.length)
            } else {
                state.text.replace('\n', '↵')
            }
            val beforeCaret = displayText.substring(0, safeCursor)
            val afterCaret = displayText.substring(safeCursor)

            LaunchedEffect(safeCursor, displayText.length) {
                previewScroll.scrollTo(previewScroll.maxValue)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(previewScroll),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.text.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(15.dp)
                            .background(accentColor)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = state.placeholder.ifBlank { "Type with controller or touch..." },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 13.sp
                        ),
                        color = LauncherColors.TextMuted,
                        maxLines = 1
                    )
                } else {
                    Text(
                        text = beforeCaret,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 13.sp
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(15.dp)
                            .background(accentColor)
                    )
                    Text(
                        text = afterCaret,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = CollectorHudMonoFontFamily,
                            fontSize = 13.sp
                        ),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1
                    )
                }
            }

            if (state.isSecret) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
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
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Full-height weighted key grid filling 100% of remaining height
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(keyGap)
        ) {
            if (isNumpad) {
                // Branch A: 5-row Number Pad (Row 0: Paste/Revert, Rows 1..3: 7-9 / 4-6 / 1-3, Row 4: Clear / 0 / Del / Submit)
                rows.forEachIndexed { rowIdx, rowKeys ->
                    val rowWeight = if (rowIdx == 0) 0.70f else 1.15f
                    Row(
                        modifier = Modifier
                            .weight(rowWeight)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(keyGap)
                    ) {
                        rowKeys.forEachIndexed { colIdx, key ->
                            val focused = safeRow == rowIdx && safeCol == colIdx
                            val isDigit = key is ConsoleKeyboardKey.Text
                            val keyWeight = when {
                                rowIdx == 0 -> 1f
                                rowIdx == 4 && key is ConsoleKeyboardKey.Text -> 1.35f
                                rowIdx == 4 && key is ConsoleKeyboardKey.Submit -> 1.45f
                                else -> 1f
                            }
                            KeyboardKeycap(
                                label = if (key is ConsoleKeyboardKey.Submit) state.submitRole.label else key.label,
                                focused = focused,
                                accent = accentColor,
                                isPrimary = key is ConsoleKeyboardKey.Submit,
                                isUtility = key !is ConsoleKeyboardKey.Text && key !is ConsoleKeyboardKey.Submit,
                                isNumpadDigit = isDigit,
                                compact = compact,
                                onClick = { controller.pressKeyAt(rowIdx, colIdx) },
                                modifier = Modifier
                                    .weight(keyWeight)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            } else {
                // Branch B: 6-row context-aware QWERTY keyboard
                val quickRow = rows[0]
                Row(
                    modifier = Modifier
                        .weight(0.76f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
                ) {
                    quickRow.forEachIndexed { colIdx, key ->
                        val focused = safeRow == 0 && safeCol == colIdx
                        val quickKeyWeight = when {
                            key.label.length >= 7 -> 1.65f
                            key.label == "http://" -> 1.45f
                            key.label.length >= 5 -> 1.20f
                            key.label.length >= 3 -> 1.00f
                            else -> 0.80f
                        }
                        KeyboardKeycap(
                            label = key.label,
                            focused = focused,
                            accent = accentColor,
                            isUtility = key !is ConsoleKeyboardKey.Text,
                            isContextSymbol = key is ConsoleKeyboardKey.Text,
                            isQuickKey = true,
                            compact = compact,
                            onClick = { controller.pressKeyAt(0, colIdx) },
                            modifier = Modifier
                                .weight(quickKeyWeight)
                                .fillMaxHeight()
                        )
                    }
                }

                // Rows 1..4: Digits, QWERTY/Symbols, Shift + Backspace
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
                            val focused = safeRow == rowIdx && safeCol == colIdx
                            val isShiftLit = key is ConsoleKeyboardKey.Shift &&
                                state.shiftMode != ConsoleKeyboardShiftMode.LOWER
                            val weight = when (key) {
                                ConsoleKeyboardKey.Shift,
                                ConsoleKeyboardKey.Backspace -> 1.55f
                                else -> 1f
                            }
                            KeyboardKeycap(
                                label = when (key) {
                                    ConsoleKeyboardKey.Shift -> when (state.shiftMode) {
                                        ConsoleKeyboardShiftMode.CAPS_LOCK -> "⇪"
                                        ConsoleKeyboardShiftMode.SHIFT_ONCE -> "⇧"
                                        ConsoleKeyboardShiftMode.LOWER -> "⇧"
                                    }
                                    else -> key.label
                                },
                                focused = focused,
                                accent = accentColor,
                                isPrimary = isShiftLit,
                                isUtility = key is ConsoleKeyboardKey.Shift || key is ConsoleKeyboardKey.Backspace,
                                compact = compact,
                                onClick = { controller.pressKeyAt(rowIdx, colIdx) },
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                            )
                        }
                        if (rowIdx == 3) {
                            Spacer(modifier = Modifier.weight(0.25f))
                        }
                    }
                }

                // Row 5: Bottom action bar with top 3 context symbols beside Spacebar
                val bottomRow = rows[5]
                Row(
                    modifier = Modifier
                        .weight(1.06f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(keyGap)
                ) {
                    bottomRow.forEachIndexed { colIdx, key ->
                        val focused = safeRow == 5 && safeCol == colIdx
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
                        KeyboardKeycap(
                            label = label,
                            focused = focused,
                            accent = accentColor,
                            isPrimary = key is ConsoleKeyboardKey.Submit,
                            isContextSymbol = key is ConsoleKeyboardKey.Text,
                            isUtility = key !is ConsoleKeyboardKey.Space &&
                                key !is ConsoleKeyboardKey.Submit &&
                                key !is ConsoleKeyboardKey.Text,
                            compact = compact,
                            onClick = { controller.pressKeyAt(5, colIdx) },
                            modifier = Modifier
                                .weight(weight)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        // Compact controller shortcut legend (always includes Start Done)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 1.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControllerGlyph(button = "X", actionLabel = "Del", tint = accentColor)
            if (!isNumpad) {
                ControllerGlyph(button = "Y", actionLabel = "Space", tint = accentColor)
            }
            ControllerGlyph(button = "LB/RB", actionLabel = "Cursor", tint = accentColor)
            if (!isNumpad) {
                ControllerGlyph(button = "LT", actionLabel = "Shift", tint = accentColor)
                ControllerGlyph(button = "RT", actionLabel = "Sym", tint = accentColor)
            }
            ControllerGlyph(button = "START", actionLabel = "Done", tint = accentColor)
        }
    }
}

@Composable
private fun KeyboardModeBadge(
    text: String,
    accent: Color
) {
    Box(
        modifier = Modifier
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
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp? = null,
    isPrimary: Boolean = false,
    isUtility: Boolean = false,
    isContextSymbol: Boolean = false,
    isQuickKey: Boolean = false,
    isNumpadDigit: Boolean = false,
    compact: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK

    val bg = when {
        focused && isPrimary -> accent.copy(alpha = 0.50f)
        focused -> accent.copy(alpha = 0.34f)
        isPrimary -> accent.copy(alpha = 0.28f)
        isContextSymbol -> if (isOled) Color(0xFF131A26) else theme.surfaceVariant.copy(alpha = 0.94f)
        isUtility -> if (isOled) Color(0xFF0D1119) else theme.surface.copy(alpha = 0.95f)
        else -> if (isOled) Color(0xFF151B26) else theme.surfaceVariant.copy(alpha = 0.94f)
    }
    val borderColor = when {
        focused -> accent
        isPrimary -> accent.copy(alpha = 0.82f)
        isContextSymbol -> accent.copy(alpha = 0.52f)
        isUtility -> Color(0x56C8D8F0)
        else -> Color(0x70E4EEFF)
    }
    val borderWidth = when {
        focused -> 2.5.dp
        isPrimary -> 1.75.dp
        else -> 1.5.dp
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
        focused -> FontWeight.ExtraBold
        isNumpadDigit || isContextSymbol -> FontWeight.Bold
        isPrimary -> FontWeight.Bold
        else -> FontWeight.SemiBold
    }
    val textColor = when {
        focused -> Color.White
        isPrimary -> Color(0xFFF6F9FF)
        isContextSymbol -> Color(0xFFF6F9FF)
        isUtility -> Color(0xFFD6E0F0)
        else -> Color(0xFFF4F7FC)
    }

    Box(
        modifier = modifier
            .then(if (height != null) Modifier.height(height) else Modifier)
            .clip(ConsolePlateShapes.Chip)
            .background(bg)
            .border(borderWidth, borderColor, ConsolePlateShapes.Chip)
            .consoleClickable(onClick = onClick)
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
