package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.androidfrontend.data.model.ActionDrawerTab
import com.kvn92.androidfrontend.ui.theme.LauncherColors
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme

/**
 * Reusable right-hand 2-tab (`LB`/`RB`: Quick / Details) slide-in console action drawer.
 * Designed strictly for passive rendering with full controller + touch operability.
 */
@Composable
fun ConsoleRightActionDrawer(
    title: String,
    subtitle: String,
    accentColor: Color,
    activeTab: ActionDrawerTab,
    onSelectTab: (ActionDrawerTab) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showScrim: Boolean = true,
    showTouchCloseButton: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalConsoleTheme.current
    val outerModifier = if (showScrim) {
        modifier
            .fillMaxSize()
            .background(theme.scrim)
            .consoleClickable(onClick = onDismiss)
    } else {
        modifier.fillMaxSize()
    }
    Box(modifier = outerModifier) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.46f)
                .widthIn(min = 310.dp, max = 392.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            theme.glassSurfaceStrong,
                            theme.backgroundElevated
                        )
                    )
                )
                .border(1.5.dp, accentColor.copy(alpha = 0.72f))
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                .pointerInput(onDismiss) {
                    var dragAccum = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum > 64f) {
                                onDismiss()
                            }
                        }
                    )
                }
                .consoleClickable(onClick = {})
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Drawer Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = LauncherColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showTouchCloseButton) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("right_drawer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close drawer",
                            tint = LauncherColors.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    ControllerGlyph(button = "B", actionLabel = "Close", tint = accentColor)
                }
            }

            // 2-Tab Bar (LB / RB)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ConsolePlateShapes.Control)
                    .background(Color.Black.copy(alpha = 0.34f))
                    .border(1.dp, theme.glassBorder, ConsolePlateShapes.Control)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!showTouchCloseButton) {
                    ControllerGlyph(button = "LB", actionLabel = "", tint = accentColor)
                }
                ActionDrawerTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(ConsolePlateShapes.Chip)
                            .background(if (selected) accentColor.copy(alpha = 0.20f) else Color.Transparent)
                            .consoleClickable { onSelectTab(tab) }
                            .padding(top = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tab.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextMuted,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(2.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) accentColor else Color.Transparent)
                        )
                    }
                }
                if (!showTouchCloseButton) {
                    ControllerGlyph(button = "RB", actionLabel = "", tint = accentColor)
                }
            }

            // Tab Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                content = content
            )

            // Bottom Hint Strip (hidden in Touch-Only Mode)
            if (!showTouchCloseButton) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, theme.glassBorder, ConsolePlateShapes.Control)
                        .background(Color.Black.copy(alpha = 0.28f), ConsolePlateShapes.Control)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControllerGlyph(button = "A", actionLabel = "Select", tint = accentColor)
                    ControllerGlyph(button = "◀▶", actionLabel = "Change", tint = accentColor)
                    ControllerGlyph(button = "LB/RB", actionLabel = "Tab", tint = accentColor)
                }
            }
        }
    }
}

@Composable
fun DrawerActionRow(
    title: String,
    accentColor: Color,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valuePill: String? = null,
    highlighted: Boolean = false,
    destructive: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val rowAccent = if (destructive) LauncherColors.StatusRed else accentColor
    FocusFrame(
        focused = focused,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 10.dp,
        accentColor = rowAccent,
        surfaceColor = if (highlighted) rowAccent.copy(alpha = 0.16f) else theme.glassSurface,
        focusedScale = 1.015f,
        unfocusedAlpha = 0.92f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (highlighted || focused) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (destructive) LauncherColors.StatusRed else LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!valuePill.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(ConsolePlateShapes.Badge)
                        .background(rowAccent.copy(alpha = 0.16f))
                        .border(0.8.dp, rowAccent.copy(alpha = 0.56f), ConsolePlateShapes.Badge)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = valuePill,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = rowAccent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun DrawerSwitchRow(
    title: String,
    checked: Boolean,
    accentColor: Color,
    focused: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onLabel: String = "ON",
    offLabel: String = "OFF"
) {
    val theme = LocalConsoleTheme.current
    FocusFrame(
        focused = focused,
        onClick = onToggle,
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 10.dp,
        accentColor = accentColor,
        surfaceColor = theme.glassSurface,
        focusedScale = 1.015f,
        unfocusedAlpha = 0.92f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            ConsoleMechanicalSwitch(
                checked = checked,
                accentColor = accentColor,
                onLabel = onLabel,
                offLabel = offLabel
            )
        }
    }
}

@Composable
fun DrawerStepperRow(
    title: String,
    valueText: String,
    accentColor: Color,
    focused: Boolean,
    onStepPrev: () -> Unit,
    onStepNext: () -> Unit,
    onClick: () -> Unit = onStepNext,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val theme = LocalConsoleTheme.current
    FocusFrame(
        focused = focused,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 10.dp,
        accentColor = accentColor,
        surfaceColor = theme.glassSurface,
        focusedScale = 1.015f,
        unfocusedAlpha = 0.92f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LauncherColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = LauncherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            ConsoleValueStepper(
                valueText = valueText,
                focused = focused,
                accentColor = accentColor,
                onStepPrev = onStepPrev,
                onStepNext = onStepNext
            )
        }
    }
}
