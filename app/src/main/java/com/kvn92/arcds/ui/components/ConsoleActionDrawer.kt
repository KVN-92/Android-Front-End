package com.kvn92.arcds.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.shadow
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
 * Reusable floating rounded right-side 34% frosted curved blade with open underline tabs
 * (`LB`/`RB`: Quick / Details) and box-free hairline-divided rows. Pairs with [LeftPagesMenuOverlay].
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
    val bladeShape = remember { FloatingRightCurvedBladeShape() }
    val tokens = remember(theme.themePack, accentColor) {
        FrostedBladeVisualTokens.forTheme(theme, accentColor)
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
        .only(WindowInsetsSides.End)

    val outerModifier = if (showScrim) {
        val scrimAlpha = tokens.scrimAlpha * slideAnim.value
        modifier
            .fillMaxSize()
            .background(tokens.scrimColor.copy(alpha = scrimAlpha))
            .consoleClickable(onClick = onDismiss)
    } else {
        modifier.fillMaxSize()
    }

    BoxWithConstraints(modifier = outerModifier) {
        val verticalInsetDp = (maxHeight * RIGHT_FLOATING_BLADE_VERTICAL_INSET_FRAC).coerceIn(14.dp, 40.dp)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(vertical = verticalInsetDp)
                .fillMaxHeight()
                .fillMaxWidth(SIDE_BLADE_OPEN_WIDTH_FRACTION)
                .widthIn(min = SIDE_BLADE_MIN_WIDTH_DP)
                .graphicsLayer {
                    translationX = size.width * (1f - slideAnim.value)
                }
                .shadow(
                    elevation = 16.dp,
                    shape = bladeShape,
                    ambientColor = tokens.scrimColor.copy(alpha = tokens.ambientShadowAlpha),
                    spotColor = tokens.scrimColor.copy(alpha = tokens.ambientShadowAlpha)
                )
                .clip(bladeShape)
                .background(Brush.verticalGradient(listOf(tokens.fillTop, tokens.fillBottom)))
                .drawWithContent {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(tokens.outerGlow, Color.Transparent),
                            center = Offset(size.width * 0.72f, size.height * 0.50f),
                            radius = maxOf(size.width, size.height) * 0.72f
                        )
                    )
                    drawContent()
                    drawFloatingRightBladeRim(
                        tokens = tokens,
                        accentColor = accentColor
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
                    .padding(start = 28.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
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
                    ConsoleHairlineDivider(color = tokens.dividerColor)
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
    @Suppress("UNUSED_PARAMETER") onLabel: String = "ON",
    @Suppress("UNUSED_PARAMETER") offLabel: String = "OFF"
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
            ConsolePillSwitch(
                checked = checked,
                accentColor = accentColor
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
            ConsoleChevronStepper(
                valueText = valueText,
                focused = focused,
                accentColor = accentColor,
                onStepPrev = onStepPrev,
                onStepNext = onStepNext
            )
        }
    )
}
