package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.ShortcutSlotAction
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalPlatformStyle
import kotlinx.coroutines.flow.SharedFlow

private data class ShortcutGuideRow(
    val buttonToken: String,
    val title: String,
    val detail: String
)

/**
 * Interactive controller-scrollable ArcDS Controller Shortcuts Guide reflecting live
 * dwell timing and customizable L3/R3 bindings.
 */
@Composable
fun ControllerShortcutsGuideDialog(
    shortcutL3: ShortcutSlotAction,
    shortcutR3: ShortcutSlotAction,
    subPageCommands: SharedFlow<ControllerCommand>,
    onHapticTick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val theme = LocalConsoleTheme.current
    val accent = LocalPlatformStyle.current.primaryAccent
    val isOled = theme.isOled
    val rows = remember(shortcutL3, shortcutR3) {
        listOf(
            ShortcutGuideRow(
                buttonToken = "START",
                title = "Left-Side 5-Page Menu",
                detail = "Slide out the 5 cyber-chamfered page slabs (Library, RomM, RetroAchievements, Downloads, Settings). Use D-Pad Up/Down to highlight, A to confirm, or B/START to close."
            ),
            ShortcutGuideRow(
                buttonToken = "SELECT",
                title = "Quick Settings Drawer",
                detail = "Slide out the frosted Quick Settings panel on Screen 1 for Brightness, Volume, Wi-Fi, Bluetooth, Mute, Auto-Brightness, and Haptics."
            ),
            ShortcutGuideRow(
                buttonToken = "X",
                title = "App Drawer • Hold: Options",
                detail = "Tap X to open or close the dedicated App Drawer. Hold X (0.2s + 0.4s with haptic pulse) to open Game Options, RomM Options, App Options, or Manage Collection."
            ),
            ShortcutGuideRow(
                buttonToken = "Y",
                title = "Search • Hold: Favorite / Pin",
                detail = "Tap Y for Unified Search (or inline filter inside App Drawer). Hold Y (0.2s + 0.4s with haptic pulse) to Favorite/Unfavorite the focused game or Pin/Unpin the focused app."
            ),
            ShortcutGuideRow(
                buttonToken = "A",
                title = "Instant Launch / Confirm",
                detail = "Single-press instant launch or open with zero hold delay. Inside the Left Pages Menu, pulses the neon accent glow and switches pages."
            ),
            ShortcutGuideRow(
                buttonToken = "B",
                title = "Back / Cancel Overlay",
                detail = "Close drawers, modals, or game lists. Cancels the Left Pages Menu without leaving your current page. Hold B (1.5s) to abort an active Stress Test."
            ),
            ShortcutGuideRow(
                buttonToken = "LB/RB",
                title = "Fast Jump & Drawer Tabs",
                detail = "Jump A–Z letter (or ±8 games) inside Library & RomM folders, ±4 consoles on 3D carousels, and switch tabs inside drawers, Downloads, Achievements, App Drawer, and Settings."
            ),
            ShortcutGuideRow(
                buttonToken = "L3",
                title = "Left Stick Click — ${shortcutL3.label}",
                detail = shortcutL3.summary
            ),
            ShortcutGuideRow(
                buttonToken = "R3",
                title = "Right Stick Click — ${shortcutR3.label}",
                detail = shortcutR3.summary
            ),
            ShortcutGuideRow(
                buttonToken = "R-STICK",
                title = "Scroll Synopsis / Quick Sliders",
                detail = "Scroll long game descriptions (Single Screen & Screen 2 dossier), or adjust Brightness (Up/Down) & Volume (Left/Right) inside Quick Settings."
            )
        )
    }

    var focusedIndex by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(focusedIndex) {
        listState.animateScrollToItem(focusedIndex.coerceIn(0, rows.lastIndex))
    }

    LaunchedEffect(subPageCommands, rows.size) {
        subPageCommands.collect { command ->
            when (command) {
                ControllerCommand.MOVE_UP -> {
                    if (focusedIndex > 0) {
                        focusedIndex -= 1
                        onHapticTick()
                    }
                }
                ControllerCommand.MOVE_DOWN -> {
                    if (focusedIndex < rows.lastIndex) {
                        focusedIndex += 1
                        onHapticTick()
                    }
                }
                ControllerCommand.PREV_HUB -> {
                    focusedIndex = (focusedIndex - 3).coerceAtLeast(0)
                    onHapticTick()
                }
                ControllerCommand.NEXT_HUB -> {
                    focusedIndex = (focusedIndex + 3).coerceAtMost(rows.lastIndex)
                    onHapticTick()
                }
                ControllerCommand.BACK -> onDismiss()
                else -> Unit
            }
        }
    }

    ConsoleModalFrame(
        title = "Controller Shortcuts",
        subtitle = "Customize L3 & R3 in Settings → Controls",
        accentColor = accent,
        onDismiss = onDismiss,
        maxWidth = 680.dp,
        maxHeight = 460.dp,
        modifier = modifier.testTag("controller_shortcuts_guide_scrim"),
        headerTrailing = {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("controller_shortcuts_guide_close")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close shortcuts guide",
                    tint = theme.textSecondary
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LB / RB jumps 3 rows",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.textMuted
                )
                ControllerGlyph(button = "B", actionLabel = "Close", tint = accent, scale = 0.84f)
            }
        }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag("controller_shortcuts_guide_dialog"),
            contentPadding = PaddingValues(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            itemsIndexed(rows) { index, row ->
                val isFocused = index == focusedIndex
                val washAlpha = if (isFocused) (if (theme.isLight) 0.11f else 0.16f) else 0f
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_guide_row_$index")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (washAlpha > 0f) {
                                    Modifier.background(
                                        Brush.horizontalGradient(
                                            0.0f to accent.copy(alpha = washAlpha),
                                            0.80f to accent.copy(alpha = washAlpha * 0.2f),
                                            1.0f to Color.Transparent
                                        )
                                    )
                                } else Modifier
                            )
                            .clickable { focusedIndex = index },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 3.dp, height = if (isFocused) 44.dp else 0.dp)
                                .background(if (isFocused) accent else Color.Transparent)
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 64.dp)
                                    .padding(top = 2.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (row.buttonToken == "R-STICK") {
                                    Text(
                                        text = "R-STICK",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.6.sp
                                        ),
                                        color = accent
                                    )
                                } else {
                                    ControllerGlyph(
                                        button = row.buttonToken,
                                        tint = accent,
                                        scale = 0.90f
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = row.title,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = CollectorDisplayFontFamily,
                                        fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold
                                    ),
                                    color = if (isFocused) theme.textStrong else theme.textPrimary
                                )
                                Text(
                                    text = row.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = theme.textSecondary,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                    ConsoleHairlineDivider(insetStart = 15.dp)
                }
            }
        }
    }
}
