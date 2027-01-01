package com.kvn92.arcds.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.data.model.ActionDrawerTab
import com.kvn92.arcds.ui.theme.CollectorDisplayFontFamily
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalReduceMotion

/**
 * Reusable symmetrical right-side 35% full-height curved twin blade with open underline tabs
 * (`LB`/`RB`: Quick / Details) and box-free hairline-divided rows. Mirrors [LeftPagesMenuOverlay].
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
    val reduceMotion = LocalReduceMotion.current
    val isOled = theme.isOled
    val isLight = theme.isLight
    val bladeBow = SIDE_BLADE_CURVE_BOW_DP
    val bladeShape = remember { RightCurvedGuideBladeShape(bladeBow) }
    val bladeBgTop = when {
        isOled -> Color(0xF505070C)
        isLight -> Color(0xF7F8FAFC)
        else -> Color(0xF20C111C)
    }
    val bladeBgBottom = when {
        isOled -> Color(0xF7020306)
        isLight -> Color(0xF7EEF2F8)
        else -> Color(0xF4080C15)
    }
    val slideAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit, reduceMotion) {
        if (reduceMotion) {
            slideAnim.snapTo(1f)
        } else {
            slideAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        }
    }

    val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End)

    val outerModifier = if (showScrim) {
        val scrimAlpha = (if (isLight) 0.24f else 0.50f) * slideAnim.value
        modifier
            .fillMaxSize()
            .background((if (isLight) Color(0xFF0F172A) else Color.Black).copy(alpha = scrimAlpha))
            .consoleClickable(onClick = onDismiss)
    } else {
        modifier.fillMaxSize()
    }

    Box(modifier = outerModifier) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(SIDE_BLADE_OPEN_WIDTH_FRACTION)
                .graphicsLayer {
                    translationX = size.width * (1f - slideAnim.value)
                }
                .clip(bladeShape)
                .background(Brush.verticalGradient(listOf(bladeBgTop, bladeBgBottom)))
                .drawWithContent {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = if (isLight) 0.12f else 0.18f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.72f, size.height * 0.50f),
                            radius = maxOf(size.width, size.height) * 0.72f
                        )
                    )
                    drawContent()
                    drawRightGuideBladeRim(
                        bowDp = bladeBow,
                        accentColor = accentColor,
                        isLight = isLight
                    )
                }
                .pointerInput(onDismiss) {
                    var dragAccum = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum > 64f) onDismiss()
                        }
                    )
                }
                .consoleClickable(onClick = {})
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(safeInsets)
                    .padding(start = 40.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = CollectorDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = theme.textStrong,
                            maxLines = 2,
                            overflow = TextOverflow.Clip
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Clip
                        )
                    }
                    if (showTouchCloseButton) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("right_drawer_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close drawer",
                                tint = theme.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        ControllerGlyph(button = "B", actionLabel = "Close", tint = accentColor, scale = 0.78f)
                    }
                }

                // Unboxed underline tab strip (LB / RB)
                ConsoleUnderlineTabStrip(
                    tabs = ActionDrawerTab.entries.map { it.label.uppercase() },
                    selectedIndex = ActionDrawerTab.entries.indexOf(activeTab).coerceAtLeast(0),
                    accentColor = accentColor,
                    onSelect = { idx -> onSelectTab(ActionDrawerTab.entries[idx]) },
                    prevGlyph = if (showTouchCloseButton) null else "LB",
                    nextGlyph = if (showTouchCloseButton) null else "RB"
                )

                // Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    content = content
                )

                // Unboxed bottom controller hint row
                if (!showTouchCloseButton) {
                    ConsoleHairlineDivider()
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ControllerGlyph(button = "A", actionLabel = "Select", tint = accentColor, scale = 0.76f)
                        ControllerGlyph(button = "◀▶", actionLabel = "Change", tint = accentColor, scale = 0.76f)
                    }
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
    ConsoleOpenOptionRow(
        title = title,
        description = subtitle,
        alwaysShowSecondary = !subtitle.isNullOrBlank(),
        accentColor = rowAccent,
        isFocused = focused,
        onClick = onClick,
        modifier = modifier,
        trailing = if (!valuePill.isNullOrBlank()) {
            {
                Text(
                    text = valuePill,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = if (focused || highlighted) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = when {
                        destructive -> LauncherColors.StatusRed
                        focused || highlighted -> rowAccent
                        else -> theme.textSecondary
                    },
                    maxLines = 1
                )
            }
        } else {
            null
        }
    )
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
    ConsoleOpenOptionRow(
        title = title,
        description = subtitle,
        alwaysShowSecondary = !subtitle.isNullOrBlank(),
        accentColor = accentColor,
        isFocused = focused,
        onClick = onToggle,
        modifier = modifier,
        trailing = {
            ConsoleMechanicalSwitch(
                checked = checked,
                accentColor = accentColor,
                onLabel = onLabel,
                offLabel = offLabel,
                compact = true
            )
        }
    )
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
    ConsoleOpenOptionRow(
        title = title,
        description = subtitle,
        alwaysShowSecondary = !subtitle.isNullOrBlank(),
        accentColor = accentColor,
        isFocused = focused,
        onClick = onClick,
        modifier = modifier,
        trailing = {
            ConsoleValueStepper(
                valueText = valueText,
                focused = focused,
                accentColor = accentColor,
                onStepPrev = onStepPrev,
                onStepNext = onStepNext
            )
        }
    )
}
