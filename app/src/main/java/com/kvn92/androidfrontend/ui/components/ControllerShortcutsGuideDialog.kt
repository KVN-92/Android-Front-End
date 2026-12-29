package com.kvn92.androidfrontend.ui.components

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
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.model.ConsoleThemePack
import com.kvn92.androidfrontend.data.model.ShortcutSlotAction
import com.kvn92.androidfrontend.data.model.TopPageVisorLogic
import com.kvn92.androidfrontend.ui.theme.CollectorDisplayFontFamily
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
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
    topBarDwellMs: Long,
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
    val isOled = theme.pack == ConsoleThemePack.OLED_PITCH_BLACK
    val rows = remember(shortcutL3, shortcutR3) {
        listOf(
            ShortcutGuideRow(
                buttonToken = "START",
                title = "Top Page Bar (5 Spinning Medallions)",
                detail = "Drop down the 5 obsidian-metal medallions (Library, RomM, Achievements, Downloads, Settings). Use Left/Right or LT/RT to highlight, A to quick-spin & select, or B/START to close."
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
                detail = "Single-press instant launch or open with zero hold delay. Inside the Top Page Bar, spins the selected medallion around and switches pages."
            ),
            ShortcutGuideRow(
                buttonToken = "B",
                title = "Back / Cancel Overlay",
                detail = "Close drawers, modals, or game lists. Cancels the Top Page Bar without leaving your current page. Hold B (1.5s) to abort an active Stress Test."
            ),
            ShortcutGuideRow(
                buttonToken = "LB/RB",
                title = "Fast Jump & Drawer Tabs",
                detail = "Jump A–Z letter (or ±8 games) inside Library & RomM folders, ±4 consoles on 3D carousels, and switch tabs inside drawers, Downloads, Achievements, App Drawer, and Settings."
            ),
            ShortcutGuideRow(
                buttonToken = "LT/RT",
                title = "Top Page Bar Step (While Open)",
                detail = "Steps Left and Right across the 5 spinning page medallions while the START Top Page Bar is open. Inactive when the bar is closed."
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

    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(18.dp)
            .testTag("controller_shortcuts_guide_scrim"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        if (isOled) {
                            listOf(Color(0xFF050810), Color(0xFF0B1220))
                        } else {
                            listOf(
                                theme.glassSurfaceStrong.copy(alpha = 0.98f),
                                theme.glassSurface.copy(alpha = 0.96f)
                            )
                        }
                    )
                )
                .border(1.2.dp, accent.copy(alpha = 0.45f), shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .testTag("controller_shortcuts_guide_dialog")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArcDsWordmark(
                        showTagline = true,
                        emblemSize = 30.dp,
                        titleSize = 18.sp
                    )
                    Text(
                        text = "•  Controller Shortcuts",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = CollectorDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("controller_shortcuts_guide_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close shortcuts guide",
                        tint = LauncherColors.TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(rows) { index, row ->
                    val isFocused = index == focusedIndex
                    val rowShape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(
                                if (isFocused) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f)
                            )
                            .border(
                                width = if (isFocused) 1.4.dp else 1.dp,
                                color = if (isFocused) accent else Color.White.copy(alpha = 0.08f),
                                shape = rowShape
                            )
                            .clickable { focusedIndex = index }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("shortcut_guide_row_$index"),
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
                                    color = accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accent.copy(alpha = 0.18f))
                                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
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
                                    fontWeight = FontWeight.Bold
                                ),
                                color = LauncherColors.TextPrimary
                            )
                            Text(
                                text = row.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = LauncherColors.TextSecondary,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Customize L3 & R3 in Settings → Controls",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextMuted
                )
                ControllerGlyph(button = "B", actionLabel = "Close", tint = accent, scale = 0.84f)
            }
        }
    }
}
