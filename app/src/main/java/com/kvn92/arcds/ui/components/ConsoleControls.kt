package com.kvn92.arcds.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.ui.theme.LauncherColors
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalReduceMotion
import kotlin.math.roundToInt

/**
 * Shared squared hardware-plate shapes with slightly rounded corners used across UI
 * controls, switches, steppers, chips, badges, and buttons (no pill boxes or chamfer cuts).
 */
object ConsolePlateShapes {
    val Badge = RoundedCornerShape(4.dp)
    val Chip = RoundedCornerShape(6.dp)
    val Control = RoundedCornerShape(7.dp)
    val Banner = RoundedCornerShape(8.dp)
}

/**
 * Ripple-free tactile click modifier used across every console UI surface.
 */
fun Modifier.consoleClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    this.clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        onClick = onClick
    )
}

/**
 * Machined hardware LED segmented bar for progress, downloads, trophies, and sliders.
 */
@Composable
fun ConsoleSegmentedBar(
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    segments: Int = 14,
    height: Dp = 7.dp,
    trackColor: Color = LocalConsoleTheme.current.subtleFillColor()
) {
    val safeSegments = segments.coerceAtLeast(4)
    val clamped = progress.coerceIn(0f, 1f)
    val litFloat = clamped * safeSegments
    val litCount = if (clamped <= 0.001f) 0 else litFloat.roundToInt().coerceIn(1, safeSegments)

    Row(
        modifier = modifier.height(height),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until safeSegments) {
            val isLit = i < litCount
            val isLeading = isLit && i == litCount - 1 && clamped < 0.999f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(
                        when {
                            isLeading -> accentColor
                            isLit -> accentColor.copy(alpha = 0.86f)
                            else -> trackColor
                        }
                    )
                    .border(
                        width = if (isLeading) 0.8.dp else 0.5.dp,
                        color = when {
                            isLeading -> Color.White.copy(alpha = 0.65f)
                            isLit -> accentColor.copy(alpha = 0.5f)
                            else -> LocalConsoleTheme.current.hairlineBorder
                        },
                        shape = RoundedCornerShape(1.5.dp)
                    )
            )
        }
    }
}

/**
 * Interactive touch-draggable and tap-to-set machined LED track replacing Material Slider.
 */
@Composable
fun ConsoleMechanicalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    segments: Int = 14,
    enabled: Boolean = true,
    barHeight: Dp = 11.dp,
    touchHeight: Dp = 26.dp
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val clamped = value.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(touchHeight)
            .then(
                if (enabled) {
                    Modifier.pointerInput(segments) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val widthPx = size.width.coerceAtLeast(1).toFloat()
                            fun emitAt(x: Float) {
                                currentOnValueChange((x / widthPx).coerceIn(0f, 1f))
                            }
                            emitAt(down.position.x)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                emitAt(change.position.x)
                                change.consume()
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        ConsoleSegmentedBar(
            progress = clamped,
            accentColor = if (enabled) accentColor else LauncherColors.TextMuted,
            segments = segments,
            height = barHeight,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Sculpted mechanical pill switch with glowing LED status dot and aligned HUD label.
 */
@Composable
fun ConsoleMechanicalSwitch(
    checked: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onLabel: String = "ON",
    offLabel: String = "OFF",
    compact: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val activeColor = if (checked) accentColor else theme.textMuted
    val offTrack = when {
        theme.isOled -> Color(0xFF0A0D12)
        theme.isLight -> Color(0xFFE2E8F0)
        else -> Color(0xFF090D15)
    }
    Row(
        modifier = modifier
            .clip(ConsolePlateShapes.Chip)
            .background(if (checked) activeColor.copy(alpha = if (theme.isLight) 0.14f else 0.18f) else offTrack)
            .border(
                width = 1.dp,
                color = if (checked) activeColor.copy(alpha = 0.72f) else theme.hairlineBorder,
                shape = ConsolePlateShapes.Chip
            )
            .padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 2.dp else 4.dp
            ),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 5.5.dp else 7.dp)
                .clip(CircleShape)
                .background(if (checked) activeColor else theme.textMuted.copy(alpha = 0.45f))
        )
        Text(
            text = if (checked) onLabel else offLabel,
            style = if (compact) {
                MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
            },
            color = if (checked) activeColor else theme.textMuted,
            maxLines = 1
        )
    }
}

internal fun computeGlidingRailMainX(
    containerWidth: Int,
    mainWidth: Int,
    trailingWidth: Int,
    trailingGapPx: Int,
    centerProgress: Float
): Int {
    val reservedTrailing = if (trailingWidth > 0) trailingWidth + trailingGapPx else 0
    val maxSafeX = (containerWidth - reservedTrailing - mainWidth).coerceAtLeast(0)
    val centeredX = ((containerWidth - mainWidth) / 2).coerceIn(0, maxSafeX)
    return (centeredX * centerProgress.coerceIn(0f, 1f)).roundToInt()
}

/**
 * Places [mainContent] flush-left when [centerProgress] is 0f and smoothly glides it to horizontal
 * center as [centerProgress] reaches 1f, keeping [trailingContent] pinned on the right without overlap.
 */
@Composable
fun SlidingCenterRailRowLayout(
    centerProgress: Float,
    modifier: Modifier = Modifier,
    trailingGap: Dp = 8.dp,
    mainContent: @Composable () -> Unit,
    trailingContent: @Composable () -> Unit = {}
) {
    Layout(
        contents = listOf(mainContent, trailingContent),
        modifier = modifier
    ) { (mainMeasurables, trailingMeasurables), constraints ->
        val gapPx = trailingGap.roundToPx()
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val trailingPlaceable = trailingMeasurables.firstOrNull()?.measure(looseConstraints)
        val trailingWidth = trailingPlaceable?.width ?: 0
        val trailingHeight = trailingPlaceable?.height ?: 0

        val reservedTrailing = if (trailingWidth > 0) trailingWidth + gapPx else 0
        val maxMainWidth = if (constraints.hasBoundedWidth) {
            (constraints.maxWidth - reservedTrailing).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
        val mainPlaceable = mainMeasurables.firstOrNull()?.measure(
            looseConstraints.copy(maxWidth = maxMainWidth)
        )
        val mainWidth = mainPlaceable?.width ?: 0
        val mainHeight = mainPlaceable?.height ?: 0

        val layoutWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            (mainWidth + reservedTrailing).coerceAtLeast(constraints.minWidth)
        }
        val layoutHeight = maxOf(mainHeight, trailingHeight, constraints.minHeight)

        val mainX = computeGlidingRailMainX(
            containerWidth = layoutWidth,
            mainWidth = mainWidth,
            trailingWidth = trailingWidth,
            trailingGapPx = gapPx,
            centerProgress = centerProgress
        )

        layout(layoutWidth, layoutHeight) {
            mainPlaceable?.placeRelative(
                x = mainX,
                y = (layoutHeight - mainHeight) / 2
            )
            trailingPlaceable?.placeRelative(
                x = (layoutWidth - trailingWidth).coerceAtLeast(0),
                y = (layoutHeight - trailingHeight) / 2
            )
        }
    }
}

/**
 * Machined `◄ Value ►` controller stepper capsule.
 */
@Composable
fun ConsoleValueStepper(
    valueText: String,
    focused: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onStepPrev: (() -> Unit)? = null,
    onStepNext: (() -> Unit)? = null
) {
    val theme = LocalConsoleTheme.current
    val arrowColor = if (focused) accentColor else theme.textMuted.copy(alpha = 0.65f)
    Row(
        modifier = modifier
            .clip(ConsolePlateShapes.Chip)
            .background(if (focused) accentColor.copy(alpha = if (theme.isLight) 0.14f else 0.16f) else Color.Transparent)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "◄",
            style = MaterialTheme.typography.labelSmall,
            color = arrowColor,
            modifier = if (onStepPrev != null) Modifier.consoleClickable(onClick = onStepPrev) else Modifier
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (focused) theme.textStrong else theme.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
        Text(
            text = "►",
            style = MaterialTheme.typography.labelSmall,
            color = arrowColor,
            modifier = if (onStepNext != null) Modifier.consoleClickable(onClick = onStepNext) else Modifier
        )
    }
}

/**
 * 3-bar vertical machined console emblem loader replacing stock CircularProgressIndicator.
 */
@Composable
fun ConsolePulsingLoader(
    accentColor: Color,
    modifier: Modifier = Modifier,
    label: String? = null,
    compact: Boolean = false
) {
    val reduceMotion = LocalReduceMotion.current
    val barHeightMax = if (compact) 12.dp else 22.dp
    val barWidth = if (compact) 3.dp else 4.dp

    val heights = if (reduceMotion) {
        listOf(0.55f, 0.90f, 0.65f)
    } else {
        val transition = rememberInfiniteTransition(label = "consolePulseLoader")
        val h1 by transition.animateFloat(
            initialValue = 0.30f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "bar1"
        )
        val h2 by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(520, delayMillis = 120, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "bar2"
        )
        val h3 by transition.animateFloat(
            initialValue = 0.32f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(480, delayMillis = 240, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "bar3"
        )
        listOf(h1, h2, h3)
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.height(barHeightMax),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            heights.forEachIndexed { idx, frac ->
                Box(
                    modifier = Modifier
                        .width(barWidth)
                        .height(barHeightMax * frac)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (idx == 1) accentColor else accentColor.copy(alpha = 0.72f))
                )
            }
        }
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = LauncherColors.TextSecondary,
                maxLines = 1
            )
        }
    }
}

/**
 * Borderless standalone theme-accented controller glyphs anchored in the far bottom-left
 * and far bottom-right corners over localized corner-only feathered gradients (100% clear middle).
 * Honors LocalSwapFaceButtons via ControllerGlyph.
 */
@Composable
fun ConsoleFloatingPromptBar(
    leftPrompts: List<Pair<String, String>>,
    rightPrompts: List<Pair<String, String>>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onPromptClick: ((String) -> Unit)? = null
) {
    Box(
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(
                    top = 20.dp,
                    bottom = 8.dp
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            if (leftPrompts.isNotEmpty()) {
                StandalonePromptGroup(
                    prompts = leftPrompts,
                    accentColor = accentColor,
                    alignLeft = true,
                    onPromptClick = onPromptClick
                )
            } else {
                Box(modifier = Modifier.size(1.dp))
            }
            if (rightPrompts.isNotEmpty()) {
                StandalonePromptGroup(
                    prompts = rightPrompts,
                    accentColor = accentColor,
                    alignLeft = false,
                    onPromptClick = onPromptClick
                )
            }
        }
    }
}

@Composable
private fun StandalonePromptGroup(
    prompts: List<Pair<String, String>>,
    accentColor: Color,
    alignLeft: Boolean,
    onPromptClick: ((String) -> Unit)? = null
) {
    val theme = LocalConsoleTheme.current
    val scrimColor = if (theme.isLight) theme.background else Color.Black
    val baseAlpha = if (theme.isLight) 0.68f else 0.76f
    Row(
        modifier = Modifier
            .drawWithCache {
                val cornerBrush = Brush.radialGradient(
                    0.00f to scrimColor.copy(alpha = baseAlpha),
                    0.42f to scrimColor.copy(alpha = baseAlpha * 0.58f),
                    0.72f to scrimColor.copy(alpha = baseAlpha * 0.18f),
                    1.00f to Color.Transparent,
                    center = Offset.Zero,
                    radius = 1f
                )
                onDrawBehind {
                    if (size.width <= 1f || size.height <= 1f) return@onDrawBehind
                    val anchorX = if (alignLeft) 0f else size.width
                    val rx = (size.width * 1.24f).coerceAtLeast(1f)
                    val ry = (size.height * 2.15f).coerceAtLeast(1f)
                    withTransform({
                        translate(left = anchorX, top = size.height)
                        scale(scaleX = rx, scaleY = ry, pivot = Offset.Zero)
                    }) {
                        drawCircle(
                            brush = cornerBrush,
                            radius = 1f,
                            center = Offset.Zero
                        )
                    }
                }
            }
            .padding(
                start = if (alignLeft) 14.dp else 10.dp,
                end = if (alignLeft) 10.dp else 14.dp
            ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        prompts.forEach { (button, label) ->
            Box(
                modifier = if (onPromptClick != null) {
                    Modifier.consoleClickable { onPromptClick(button) }
                } else {
                    Modifier
                }
            ) {
                ControllerGlyph(
                    button = button,
                    actionLabel = label,
                    tint = accentColor,
                    uniformThemeAccent = false,
                    dropShadow = true,
                    scale = 0.82f
                )
            }
        }
    }
}

/**
 * Whisper-quiet clock and battery readout tucked in the top-right corner of the primary display.
 */
@Composable
fun WhisperSystemVitals(
    clockText: String,
    batteryPercent: Int,
    isCharging: Boolean,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val batteryColor = when {
        isCharging -> LauncherColors.StatusGreen
        batteryPercent <= 15 -> LauncherColors.StatusRed
        batteryPercent <= 25 -> LauncherColors.AccentAmber
        else -> LauncherColors.TextSecondary
    }
    Row(
        modifier = modifier
            .clip(ConsolePlateShapes.Chip)
            .background(theme.background.copy(alpha = 0.56f))
            .border(0.6.dp, theme.glassBorder, ConsolePlateShapes.Chip)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = clockText,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = LauncherColors.TextPrimary.copy(alpha = 0.78f),
            maxLines = 1
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                contentDescription = "Battery",
                tint = batteryColor.copy(alpha = 0.82f),
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = if (batteryPercent > 0) "$batteryPercent%" else "--%",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = batteryColor.copy(alpha = 0.82f),
                maxLines = 1
            )
        }
    }
}

/**
 * Sculpted dark collector modal frame replacing stock centered AlertDialogs.
 */
@Composable
fun ConsoleModalFrame(
    title: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    headerThumbnail: (@Composable () -> Unit)? = null,
    headerTrailing: (@Composable () -> Unit)? = null,
    maxWidth: Dp = 560.dp,
    maxHeight: Dp = 430.dp,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    var entered by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { entered = true }
    val entranceAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 150, easing = FastOutSlowInEasing),
        label = "modalAlpha"
    )
    val entranceScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.96f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 150, easing = FastOutSlowInEasing),
        label = "modalScale"
    )
    val theme = LocalConsoleTheme.current
    val cardShape = RoundedCornerShape(12.dp)
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val scrimColor = if (theme.isLight) {
        Color(0xFF0F172A).copy(alpha = 0.44f * entranceAlpha)
    } else {
        Color.Black.copy(alpha = 0.62f * entranceAlpha)
    }
    val modalGradient = when {
        theme.isOled -> listOf(Color(0xFA04060A), Color(0xFC000000))
        theme.isLight -> listOf(Color(0xFCFFFFFF), Color(0xFAF1F5F9))
        else -> listOf(Color(0xF50B0F18), Color(0xF505070C))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scrimColor)
            .consoleClickable(onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .imePadding()
            .padding(
                horizontal = 18.dp,
                vertical = if (isImeVisible) 6.dp else 14.dp
            ),
        contentAlignment = if (isImeVisible) Alignment.TopCenter else Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth)
                .heightIn(max = maxHeight)
                .graphicsLayer {
                    alpha = entranceAlpha
                    scaleX = entranceScale
                    scaleY = entranceScale
                }
                .clip(cardShape)
                .background(Brush.verticalGradient(colors = modalGradient))
                .border(1.dp, accentColor.copy(alpha = if (theme.isLight) 0.52f else 0.42f), cardShape)
                .consoleClickable(onClick = {})
        ) {
            // Top luminous console hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentColor.copy(alpha = 0.95f),
                                accentColor.copy(alpha = 0.55f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    headerThumbnail?.invoke()
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = LauncherColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Clip
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = LauncherColors.TextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                    headerTrailing?.invoke()
                }
                content()
                footer?.invoke()
            }
        }
    }
}

/**
 * Sculpted OLED hardware action plate with left-anchored physical controller glyph cap.
 */
@Composable
fun ConsoleModalActionButton(
    glyphButton: String,
    label: String,
    accentColor: Color,
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    secondaryText: String? = null
) {
    val theme = LocalConsoleTheme.current
    val shape = RoundedCornerShape(8.dp)
    val bgColor = if (focused) {
        accentColor.copy(alpha = if (theme.isLight) 0.16f else 0.24f)
    } else {
        theme.subtleFillColor()
    }
    val borderColor = if (focused) {
        accentColor
    } else {
        theme.hairlineBorder
    }
    val isTouchOnlyMode = LocalIsTouchOnlyMode.current
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .consoleClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isTouchOnlyMode) {
            ControllerGlyph(
                button = glyphButton,
                tint = accentColor,
                scale = 0.88f
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused) theme.textStrong else accentColor,
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = if (focused) theme.textStrong else LauncherColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Clip,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (!secondaryText.isNullOrBlank()) {
            Text(
                text = secondaryText,
                style = MaterialTheme.typography.labelSmall,
                color = LauncherColors.TextSecondary,
                maxLines = 1
            )
        }
    }
}

/**
 * Custom sculpted dark-glass input supporting both Android's native Gboard (with no fullscreen
 * extract UI in landscape) and the built-in Console Controller Keyboard in Hybrid/Dual-Screen mode.
 *
 * - Tapping directly on the text box opens Android Gboard (even in Hybrid Mode, smoothly swapping
 *   from Console Keyboard while keeping all typed text).
 * - Controller activation (`openKeyboardPulse`) opens Console Keyboard in Hybrid Mode or Gboard in
 *   Touch-Only Mode.
 * - If a controller disconnects while editing on Console Keyboard, `nativeImeSwapRequest` swaps
 *   this field smoothly to native Gboard preserving typed text.
 */
@Composable
fun ConsoleDarkTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.bodySmall.copy(color = LauncherColors.TextPrimary),
    visualTransformation: VisualTransformation = VisualTransformation.None,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    clearable: Boolean = false,
    controllerFocused: Boolean = false,
    focusRequester: FocusRequester? = null,
    onInputFocusChanged: (Boolean) -> Unit = {},
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    keyboardTitle: String? = null,
    keyboardMode: com.kvn92.arcds.viewmodel.ConsoleKeyboardInputMode =
        com.kvn92.arcds.viewmodel.ConsoleKeyboardInputMode.GENERAL,
    autoOpenOnMount: Boolean = false,
    openKeyboardPulse: Long = 0L,
    isError: Boolean = false
) {
    val theme = LocalConsoleTheme.current
    val keyboardController = LocalConsoleKeyboard.current
    val isTouchOnlyMode = LocalIsTouchOnlyMode.current
    val isDualScreenMode = LocalIsDualScreenMode.current
    val softwareKeyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val kbState = keyboardController?.state?.collectAsState()?.value
    val swapRequest = keyboardController?.nativeImeSwapRequest?.collectAsState()?.value
    val fieldId = remember { "field_${java.util.UUID.randomUUID()}" }
    // Always bind BasicTextField to an internal FocusRequester owned exclusively by this composable
    // so an unmounted/external FocusRequester can never trigger Compose focus crashes.
    val nativeTextFieldFocusRequester = remember { FocusRequester() }

    var nativeImeActive by remember { mutableStateOf(false) }
    var nativeHasFocus by remember { mutableStateOf(false) }
    var nativeHasSeenFocus by remember { mutableStateOf(false) }
    var nativeDeactivateRequested by remember { mutableStateOf(false) }
    var sawSystemImeVisible by remember { mutableStateOf(false) }
    var nativeFocusPulse by remember { mutableLongStateOf(0L) }
    var lastHandledSwapPulse by remember { mutableLongStateOf(0L) }
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }

    LaunchedEffect(value) {
        if (textFieldValue.text != value) {
            textFieldValue = TextFieldValue(text = value, selection = TextRange(value.length))
        }
    }

    val isEditingOnConsoleKb = kbState?.isOpen == true && kbState.fieldId == fieldId
    val isEditingThisField = isEditingOnConsoleKb || (nativeImeActive && nativeHasFocus)
    val isHighlighted = isEditingThisField || controllerFocused

    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestKeyboardActions by rememberUpdatedState(keyboardActions)
    val latestOnInputFocusChanged by rememberUpdatedState(onInputFocusChanged)
    val latestImeAction by rememberUpdatedState(keyboardOptions.imeAction)
    val latestTitle by rememberUpdatedState(keyboardTitle ?: placeholder.ifBlank { "Text Input" })
    val latestKeyboardMode by rememberUpdatedState(keyboardMode)
    val latestIsTouchOnly by rememberUpdatedState(isTouchOnlyMode)
    val latestIsDualScreen by rememberUpdatedState(isDualScreenMode)
    val latestIsSecret by rememberUpdatedState(
        visualTransformation is androidx.compose.ui.text.input.PasswordVisualTransformation
    )

    val noopActionScope = remember {
        object : androidx.compose.foundation.text.KeyboardActionScope {
            override fun defaultKeyboardAction(imeAction: androidx.compose.ui.text.input.ImeAction) = Unit
        }
    }

    fun closeNativeGboardCleanly() {
        keyboardController?.unregisterNativeImeSession(fieldId)
        softwareKeyboard?.hide()
        if (nativeHasFocus) {
            runCatching { focusManager.clearFocus(force = true) }
        }
        nativeDeactivateRequested = true
    }

    lateinit var openConsoleKeyboardRef: () -> Unit

    fun openNativeGboard() {
        if (keyboardController?.state?.value?.isOpen == true) {
            keyboardController.closeKeepingText()
        }
        nativeDeactivateRequested = false
        nativeHasSeenFocus = false
        sawSystemImeVisible = false
        textFieldValue = TextFieldValue(text = latestValue, selection = TextRange(latestValue.length))
        nativeImeActive = true
        nativeFocusPulse += 1L
        keyboardController?.registerNativeImeSession(
            fieldId = fieldId,
            onCloseNativeIme = { closeNativeGboardCleanly() },
            onSwapToConsoleKeyboard = { openConsoleKeyboardRef() }
        )
    }

    fun openConsoleKeyboard() {
        val kb = keyboardController
        if (kb == null || (latestIsTouchOnly && !latestIsDualScreen)) {
            openNativeGboard()
            return
        }
        kb.unregisterNativeImeSession(fieldId)
        if (nativeImeActive) {
            softwareKeyboard?.hide()
            if (nativeHasFocus) {
                runCatching { focusManager.clearFocus(force = true) }
            }
            nativeDeactivateRequested = true
        }
        val role = when (latestImeAction) {
            androidx.compose.ui.text.input.ImeAction.Next ->
                com.kvn92.arcds.viewmodel.ConsoleKeyboardSubmitRole.NEXT
            androidx.compose.ui.text.input.ImeAction.Search ->
                com.kvn92.arcds.viewmodel.ConsoleKeyboardSubmitRole.SEARCH
            else -> com.kvn92.arcds.viewmodel.ConsoleKeyboardSubmitRole.DONE
        }
        latestOnInputFocusChanged(true)
        kb.open(
            fieldId = fieldId,
            title = latestTitle,
            initialText = latestValue,
            placeholder = placeholder,
            singleLine = singleLine,
            isSecret = latestIsSecret,
            submitRole = role,
            inputMode = latestKeyboardMode,
            onTextChanged = { updated -> latestOnValueChange(updated) },
            onSubmit = {
                latestOnInputFocusChanged(false)
                when (role) {
                    com.kvn92.arcds.viewmodel.ConsoleKeyboardSubmitRole.NEXT ->
                        latestKeyboardActions.onNext?.invoke(noopActionScope)
                    com.kvn92.arcds.viewmodel.ConsoleKeyboardSubmitRole.SEARCH ->
                        latestKeyboardActions.onSearch?.invoke(noopActionScope)
                    com.kvn92.arcds.viewmodel.ConsoleKeyboardSubmitRole.DONE ->
                        latestKeyboardActions.onDone?.invoke(noopActionScope)
                }
            },
            onClosed = { latestOnInputFocusChanged(false) }
        )
    }
    openConsoleKeyboardRef = ::openConsoleKeyboard

    BackHandler(enabled = nativeImeActive) {
        closeNativeGboardCleanly()
    }

    DisposableEffect(fieldId, keyboardController) {
        onDispose {
            keyboardController?.unregisterNativeImeSession(fieldId)
            if (keyboardController?.state?.value?.let { it.isOpen && it.fieldId == fieldId } == true) {
                keyboardController.closeKeepingText()
            }
        }
    }

    LaunchedEffect(nativeFocusPulse) {
        if (nativeFocusPulse > 0L && nativeImeActive) {
            withFrameNanos {}
            if (nativeImeActive) {
                try {
                    nativeTextFieldFocusRequester.requestFocus()
                    softwareKeyboard?.show()
                } catch (_: Throwable) {
                }
            }
        }
    }

    // Defer BasicTextField unmount until after Compose finishes committing its focus transaction
    // so switching directly between fields never triggers FocusInvalidationManager crashes.
    LaunchedEffect(nativeImeActive, nativeDeactivateRequested, nativeHasFocus) {
        if (nativeImeActive && nativeDeactivateRequested && !nativeHasFocus) {
            withFrameNanos {}
            if (nativeDeactivateRequested && !nativeHasFocus) {
                keyboardController?.unregisterNativeImeSession(fieldId)
                nativeImeActive = false
                nativeHasSeenFocus = false
                nativeDeactivateRequested = false
                sawSystemImeVisible = false
                latestOnInputFocusChanged(false)
            }
        }
    }

    // When Android's edge back-swipe dismisses the soft keyboard, release native field focus cleanly.
    val isSystemImeVisible = WindowInsets.ime.getBottom(density) > 0
    LaunchedEffect(nativeImeActive, nativeFocusPulse, isSystemImeVisible) {
        if (!nativeImeActive) {
            sawSystemImeVisible = false
            return@LaunchedEffect
        }
        if (isSystemImeVisible) {
            sawSystemImeVisible = true
        } else if (sawSystemImeVisible && nativeHasFocus) {
            sawSystemImeVisible = false
            closeNativeGboardCleanly()
        }
    }

    LaunchedEffect(swapRequest?.pulse) {
        val req = swapRequest ?: return@LaunchedEffect
        if (req.fieldId == fieldId && req.pulse > lastHandledSwapPulse) {
            lastHandledSwapPulse = req.pulse
            openNativeGboard()
        }
    }

    LaunchedEffect(Unit) {
        if (autoOpenOnMount) {
            if (isTouchOnlyMode) {
                openNativeGboard()
            } else {
                openConsoleKeyboard()
            }
        }
    }
    LaunchedEffect(openKeyboardPulse) {
        if (openKeyboardPulse > 0L) {
            openConsoleKeyboard()
        }
    }
    LaunchedEffect(value, isEditingOnConsoleKb) {
        if (isEditingOnConsoleKb) {
            keyboardController?.syncExternalValue(fieldId, value)
        }
    }

    val wellBg = when {
        isError -> LauncherColors.StatusRed.copy(alpha = 0.08f)
        controllerFocused && !isEditingThisField -> accentColor.copy(alpha = 0.10f)
        theme.isOled -> Color(0xFF07090D)
        else -> theme.backgroundElevated.copy(alpha = 0.92f)
    }

    val displayText = if (latestIsSecret && !(isEditingOnConsoleKb && kbState?.isSecretRevealed == true)) {
        "•".repeat(value.length)
    } else {
        value
    }

    val wrappedNativeActions = remember(latestKeyboardActions, softwareKeyboard) {
        KeyboardActions(
            onDone = {
                softwareKeyboard?.hide()
                latestKeyboardActions.onDone?.invoke(this)
            },
            onGo = {
                softwareKeyboard?.hide()
                latestKeyboardActions.onGo?.invoke(this)
            },
            onNext = {
                latestKeyboardActions.onNext?.invoke(this)
            },
            onPrevious = {
                latestKeyboardActions.onPrevious?.invoke(this)
            },
            onSearch = {
                softwareKeyboard?.hide()
                latestKeyboardActions.onSearch?.invoke(this)
            },
            onSend = {
                softwareKeyboard?.hide()
                latestKeyboardActions.onSend?.invoke(this)
            }
        )
    }

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(ConsolePlateShapes.Control)
            .background(wellBg)
            .border(
                width = if (isHighlighted || isError) 2.dp else 1.dp,
                color = when {
                    isError -> LauncherColors.StatusRed
                    isHighlighted -> accentColor
                    else -> theme.glassBorder
                },
                shape = ConsolePlateShapes.Control
            )
            .consoleClickable {
                if (!latestIsTouchOnly && keyboardController != null) {
                    openConsoleKeyboard()
                } else {
                    openNativeGboard()
                }
            }
            .padding(horizontal = 10.dp, vertical = if (singleLine) 7.dp else 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
    ) {
        if (leading != null) {
            leading()
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .then(if (!singleLine) Modifier.fillMaxHeight() else Modifier),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
        ) {
            if (nativeImeActive) {
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { updated ->
                        textFieldValue = updated
                        if (updated.text != latestValue) {
                            latestOnValueChange(updated.text)
                        }
                    },
                    singleLine = singleLine,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(accentColor),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = wrappedNativeActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(nativeTextFieldFocusRequester)
                        .onFocusChanged { focusState ->
                            val focused = focusState.isFocused
                            if (focused) {
                                nativeHasSeenFocus = true
                                nativeDeactivateRequested = false
                                if (!nativeHasFocus) {
                                    nativeHasFocus = true
                                    latestOnInputFocusChanged(true)
                                }
                            } else if (nativeHasFocus) {
                                nativeHasFocus = false
                                if (nativeHasSeenFocus) {
                                    nativeDeactivateRequested = true
                                }
                            }
                        },
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
                        ) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = textStyle.copy(color = LauncherColors.TextMuted),
                                    maxLines = if (singleLine) 1 else 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            } else if (value.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isEditingOnConsoleKb) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(14.dp)
                                .background(accentColor)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text = placeholder,
                        style = textStyle.copy(color = LauncherColors.TextMuted),
                        maxLines = if (singleLine) 1 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (isEditingOnConsoleKb) {
                val safeCursor = (kbState?.cursorIndex ?: value.length).coerceIn(0, displayText.length)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayText.substring(0, safeCursor),
                        style = textStyle,
                        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(14.dp)
                            .background(accentColor)
                    )
                    Text(
                        text = displayText.substring(safeCursor),
                        style = textStyle,
                        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = displayText,
                    style = textStyle,
                    maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isEditingOnConsoleKb) {
            Box(
                modifier = Modifier
                    .clip(ConsolePlateShapes.Badge)
                    .background(accentColor.copy(alpha = 0.22f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.72f), ConsolePlateShapes.Badge)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "EDITING",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                    color = accentColor,
                    maxLines = 1
                )
            }
        }
        if (clearable && value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .clip(ConsolePlateShapes.Badge)
                    .background(theme.surfaceVariant)
                    .border(0.8.dp, theme.glassBorder, ConsolePlateShapes.Badge)
                    .consoleClickable { onValueChange("") }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Clear",
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherColors.TextSecondary,
                    maxLines = 1
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Ripple-free tactile console pill button replacing stock Material TextButton in modals and hubs.
 */
@Composable
fun ConsoleActionPillButton(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val theme = LocalConsoleTheme.current
    val resolvedAccent = if (danger) Color(0xFFFF6E6E) else accentColor
    val bgColor = when {
        !enabled -> theme.surfaceVariant.copy(alpha = 0.35f)
        primary -> resolvedAccent.copy(alpha = 0.24f)
        danger -> resolvedAccent.copy(alpha = 0.14f)
        else -> theme.surfaceVariant.copy(alpha = 0.72f)
    }
    val borderColor = when {
        !enabled -> theme.glassBorder.copy(alpha = 0.35f)
        primary -> resolvedAccent.copy(alpha = 0.85f)
        danger -> resolvedAccent.copy(alpha = 0.55f)
        else -> theme.glassBorder
    }
    val textColor = when {
        !enabled -> LauncherColors.TextMuted
        primary -> LauncherColors.TextPrimary
        danger -> Color(0xFFFF9696)
        else -> LauncherColors.TextSecondary
    }
    Box(
        modifier = modifier
            .clip(ConsolePlateShapes.Control)
            .background(bgColor)
            .border(1.dp, borderColor, ConsolePlateShapes.Control)
            .consoleClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Crisp 1dp theme-aware horizontal divider for open box-free lists, twin blades, and modals.
 */
@Composable
fun ConsoleHairlineDivider(
    modifier: Modifier = Modifier,
    insetStart: Dp = 0.dp,
    insetEnd: Dp = 0.dp,
    color: Color? = null
) {
    val theme = LocalConsoleTheme.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = insetStart, end = insetEnd)
            .height(1.dp)
            .background(color ?: theme.hairlineBorder)
    )
}

/**
 * Unboxed horizontal tab strip with an animated accent underline and optional controller glyphs
 * (`LB`/`RB` or `LT`/`RT`). Replaces pill-box tab chips across twin blades, hubs, and modals.
 */
@Composable
fun ConsoleUnderlineTabStrip(
    tabs: List<String>,
    selectedIndex: Int,
    accentColor: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    prevGlyph: String? = "LB",
    nextGlyph: String? = "RB"
) {
    val theme = LocalConsoleTheme.current
    val isTouchOnlyMode = LocalIsTouchOnlyMode.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isTouchOnlyMode && !prevGlyph.isNullOrBlank()) {
                ControllerGlyph(
                    button = prevGlyph,
                    tint = accentColor,
                    scale = 0.78f
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, label ->
                    val active = idx == selectedIndex
                    Column(
                        modifier = Modifier
                            .consoleClickable { onSelect(idx) }
                            .padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.4.sp
                            ),
                            color = if (active) theme.textStrong else theme.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .height(2.5.dp)
                                .width(if (active) 36.dp else 0.dp)
                                .background(if (active) accentColor else Color.Transparent)
                        )
                    }
                }
            }
            if (!isTouchOnlyMode && !nextGlyph.isNullOrBlank()) {
                ControllerGlyph(
                    button = nextGlyph,
                    tint = accentColor,
                    scale = 0.78f
                )
            }
        }
        ConsoleHairlineDivider()
    }
}

/**
 * Box-free, zero-cutoff row shared by Settings, Right Twin Blades, sub-pages, and modals:
 * - Zero outer 4-sided card border, zero icon box, zero fixed-width value capsule.
 * - Focused state draws a crisp 3dp left vertical accent bar + smooth horizontal accent wash
 *   and reveals the full uncut multi-line [description] inline right beneath the wrapping [title].
 */
@Composable
fun ConsoleOpenOptionRow(
    title: String,
    accentColor: Color,
    isFocused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    description: String? = null,
    alwaysShowSecondary: Boolean = false,
    enabled: Boolean = true,
    showDivider: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val theme = LocalConsoleTheme.current
    val washAlpha = when {
        !isFocused -> 0f
        theme.isLight -> 0.11f
        else -> 0.17f
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .then(
                    if (isFocused) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                0.0f to accentColor.copy(alpha = washAlpha),
                                0.78f to accentColor.copy(alpha = washAlpha * 0.25f),
                                1.0f to Color.Transparent
                            )
                        )
                    } else {
                        Modifier
                    }
                )
                .consoleClickable(enabled = enabled, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(if (isFocused) 34.dp else 0.dp)
                    .background(if (isFocused) accentColor else Color.Transparent)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = when {
                            !enabled -> theme.textMuted.copy(alpha = 0.45f)
                            isFocused -> accentColor
                            else -> theme.textSecondary
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = when {
                            !enabled -> theme.textMuted.copy(alpha = 0.55f)
                            isFocused -> theme.textStrong
                            else -> theme.textPrimary
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                    if (!description.isNullOrBlank() && (isFocused || alwaysShowSecondary)) {
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.textSecondary,
                            maxLines = 5,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
                if (trailing != null) {
                    trailing()
                }
            }
        }
        if (showDivider) {
            ConsoleHairlineDivider(insetStart = if (icon != null) 47.dp else 15.dp)
        }
    }
}



