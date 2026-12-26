package com.kvn92.androidfrontend.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kvn92.androidfrontend.ui.theme.LocalConsoleTheme
import com.kvn92.androidfrontend.ui.theme.LocalPlatformStyle
import com.kvn92.androidfrontend.ui.theme.LocalReduceMotion

private fun buildChamferPath(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    cut: Float
): Path {
    val maxCut = minOf((right - left) / 2f, (bottom - top) / 2f).coerceAtLeast(0f)
    val c = cut.coerceIn(0f, maxCut)
    return Path().apply {
        moveTo(left + c, top)
        lineTo(right - c, top)
        lineTo(right, top + c)
        lineTo(right, bottom - c)
        lineTo(right - c, bottom)
        lineTo(left + c, bottom)
        lineTo(left, bottom - c)
        lineTo(left, top + c)
        close()
    }
}

/**
 * Precision optical console focus container:
 * - Scales and eases sibling alpha smoothly in `graphicsLayer` (zero relayout)
 * - Renders breathing outer halo, crisp contour, and corner reticle ticks strictly OUTSIDE bounds
 * - Automatically scrolls focused items into view with zero Material ripple clutter
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusFrame(
    focused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    chamferSize: Dp? = null,
    accentColor: Color = LocalPlatformStyle.current.primaryAccent,
    surfaceColor: Color = LocalConsoleTheme.current.glassSurface,
    focusedScale: Float = 1.028f,
    unfocusedAlpha: Float = 0.88f,
    content: @Composable BoxScope.() -> Unit
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(focused) {
        if (focused) {
            try {
                bringIntoViewRequester.bringIntoView()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
    }

    val targetScale = if (focused) focusedScale else 1f
    val targetAlpha = if (focused) 1f else unfocusedAlpha
    val scale = if (reduceMotion) {
        targetScale
    } else {
        animateFloatAsState(
            targetValue = targetScale,
            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
            label = "focusScale"
        ).value
    }
    val contentAlpha = if (reduceMotion) {
        targetAlpha
    } else {
        animateFloatAsState(
            targetValue = targetAlpha,
            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
            label = "focusAlpha"
        ).value
    }

    val pulseAlpha = if (focused && !reduceMotion) {
        val pulseTransition = rememberInfiniteTransition(label = "focusPulseTransition")
        val value by pulseTransition.animateFloat(
            initialValue = 0.20f,
            targetValue = 0.38f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "focusPulseAlpha"
        )
        value
    } else if (focused) {
        0.28f
    } else {
        0f
    }

    val shape = if (chamferSize != null) {
        CutCornerShape(chamferSize)
    } else {
        RoundedCornerShape(cornerRadius)
    }
    Box(
        modifier = modifier
            .zIndex(if (focused) 2f else 0f)
            .bringIntoViewRequester(bringIntoViewRequester)
            .padding(5.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
            }
            .drawBehind {
                if (focused) {
                    val outerGlow = 5.5.dp.toPx()
                    val strokeOutset = 2.8.dp.toPx()
                    val strokeWidth = 2.dp.toPx()

                    if (chamferSize != null) {
                        val baseCut = chamferSize.toPx()
                        val outerPath = buildChamferPath(
                            left = -outerGlow,
                            top = -outerGlow,
                            right = size.width + outerGlow,
                            bottom = size.height + outerGlow,
                            cut = baseCut + outerGlow * 0.45f
                        )
                        val rimPath = buildChamferPath(
                            left = -strokeOutset,
                            top = -strokeOutset,
                            right = size.width + strokeOutset,
                            bottom = size.height + strokeOutset,
                            cut = baseCut + strokeOutset * 0.45f
                        )
                        drawPath(
                            path = outerPath,
                            color = accentColor.copy(alpha = pulseAlpha),
                            style = Stroke(width = 4.5.dp.toPx())
                        )
                        drawPath(
                            path = rimPath,
                            color = accentColor,
                            style = Stroke(width = strokeWidth)
                        )
                    } else {
                        // Soft breathing outer halo
                        drawRoundRect(
                            color = accentColor.copy(alpha = pulseAlpha),
                            topLeft = Offset(-outerGlow, -outerGlow),
                            size = Size(size.width + outerGlow * 2, size.height + outerGlow * 2),
                            cornerRadius = CornerRadius((cornerRadius + 5.5.dp).toPx()),
                            style = Stroke(width = 4.5.dp.toPx())
                        )
                        // Crisp optical rim
                        drawRoundRect(
                            color = accentColor,
                            topLeft = Offset(-strokeOutset, -strokeOutset),
                            size = Size(size.width + strokeOutset * 2, size.height + strokeOutset * 2),
                            cornerRadius = CornerRadius((cornerRadius + 2.8.dp).toPx()),
                            style = Stroke(width = strokeWidth)
                        )
                    }

                    // 4 subtle corner reticle ticks outside the border
                    val tickOut = 6.5.dp.toPx()
                    val tickLen = 7.dp.toPx()
                    val tickStroke = 1.6.dp.toPx()
                    val tickColor = Color.White.copy(alpha = (pulseAlpha + 0.35f).coerceAtMost(0.85f))
                    val r = -tickOut
                    val right = size.width + tickOut
                    val b = size.height + tickOut
                    // Top-left
                    drawLine(tickColor, Offset(r, r + tickLen), Offset(r, r), tickStroke, StrokeCap.Round)
                    drawLine(tickColor, Offset(r, r), Offset(r + tickLen, r), tickStroke, StrokeCap.Round)
                    // Top-right
                    drawLine(tickColor, Offset(right - tickLen, r), Offset(right, r), tickStroke, StrokeCap.Round)
                    drawLine(tickColor, Offset(right, r), Offset(right, r + tickLen), tickStroke, StrokeCap.Round)
                    // Bottom-left
                    drawLine(tickColor, Offset(r, b - tickLen), Offset(r, b), tickStroke, StrokeCap.Round)
                    drawLine(tickColor, Offset(r, b), Offset(r + tickLen, b), tickStroke, StrokeCap.Round)
                    // Bottom-right
                    drawLine(tickColor, Offset(right - tickLen, b), Offset(right, b), tickStroke, StrokeCap.Round)
                    drawLine(tickColor, Offset(right, b - tickLen), Offset(right, b), tickStroke, StrokeCap.Round)
                }
            }
            .clip(shape)
            .background(surfaceColor)
            .border(
                width = 1.dp,
                color = if (focused) theme.glassRimLight else theme.glassBorder,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        content = content
    )
}
