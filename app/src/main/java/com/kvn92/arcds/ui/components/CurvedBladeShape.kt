package com.kvn92.arcds.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kvn92.arcds.ui.theme.ConsoleThemeTokens
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import com.kvn92.arcds.ui.theme.LocalReduceMotion

internal const val SIDE_BLADE_OPEN_WIDTH_FRACTION: Float = 0.34f
internal val SIDE_BLADE_MIN_WIDTH_DP: Dp = 256.dp
internal val SIDE_BLADE_CURVE_BOW_DP: Dp = 30.dp
internal val RIGHT_FLOATING_BLADE_CORNER_DP: Dp = 26.dp
internal val RIGHT_FLOATING_BLADE_BOW_DP: Dp = 14.dp
internal const val RIGHT_FLOATING_BLADE_VERTICAL_INSET_FRAC: Float = 0.08f

/**
 * Theme-tuned frosted glass palette tokens shared by the concave left Pages blade
 * and the floating rounded curved right drawers (Light, Dark, OLED).
 */
@Immutable
internal data class FrostedBladeVisualTokens(
    val fillTop: Color,
    val fillBottom: Color,
    val scrimColor: Color,
    val scrimAlpha: Float,
    val specularEdge: Color,
    val outerGlow: Color,
    val accentRimAlpha: Float,
    val rowWashAlpha: Float,
    val dividerColor: Color,
    val ambientShadowAlpha: Float,
    val isLight: Boolean
) {
    companion object {
        fun forTheme(theme: ConsoleThemeTokens, accent: Color): FrostedBladeVisualTokens = when {
            theme.isLight -> FrostedBladeVisualTokens(
                fillTop = Color(0xEAF8FBFF),
                fillBottom = Color(0xE2EDF3FB),
                scrimColor = Color(0xFF0F172A),
                scrimAlpha = 0.16f,
                specularEdge = Color.White.copy(alpha = 0.90f),
                outerGlow = accent.copy(alpha = 0.18f),
                accentRimAlpha = 0.42f,
                rowWashAlpha = 0.14f,
                dividerColor = Color(0x1F0F172A),
                ambientShadowAlpha = 0.14f,
                isLight = true
            )
            theme.isOled -> FrostedBladeVisualTokens(
                fillTop = Color(0xEC05070B),
                fillBottom = Color(0xE8020306),
                scrimColor = Color.Black,
                scrimAlpha = 0.56f,
                specularEdge = Color.White.copy(alpha = 0.24f),
                outerGlow = accent.copy(alpha = 0.28f),
                accentRimAlpha = 0.68f,
                rowWashAlpha = 0.22f,
                dividerColor = Color(0x1FFFFFFF),
                ambientShadowAlpha = 0.42f,
                isLight = false
            )
            else -> FrostedBladeVisualTokens(
                fillTop = Color(0xE4121926),
                fillBottom = Color(0xDE0B101A),
                scrimColor = Color.Black,
                scrimAlpha = 0.44f,
                specularEdge = Color.White.copy(alpha = 0.30f),
                outerGlow = accent.copy(alpha = 0.24f),
                accentRimAlpha = 0.58f,
                rowWashAlpha = 0.20f,
                dividerColor = Color(0x24FFFFFF),
                ambientShadowAlpha = 0.34f,
                isLight = false
            )
        }
    }
}

/**
 * Convex curved spine shape shared by category rails in Settings, Downloads,
 * Emulator Profiles, and the App Drawer.
 */
internal class XboxCurvedBladeShape(
    private val rightCurveDepthDp: Dp = 14.dp,
    private val leftCurveDepthDp: Dp = 0.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val rc = with(density) { rightCurveDepthDp.toPx() }.coerceAtMost(size.width * 0.14f)
        val lc = with(density) { leftCurveDepthDp.toPx() }.coerceAtMost(size.width * 0.14f)
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width - rc, 0f)
            quadraticTo(size.width + rc * 0.35f, size.height * 0.5f, size.width - rc, size.height)
            lineTo(0f, size.height)
            if (lc > 0.5f) {
                quadraticTo(lc * 0.9f, size.height * 0.5f, 0f, 0f)
            } else {
                close()
            }
        }
        return Outline.Generic(path)
    }
}

internal fun ContentDrawScope.drawRightCurvedHighlight(
    curveDepthPx: Float,
    color: Color,
    strokeWidthPx: Float
) {
    val rc = curveDepthPx.coerceAtMost(size.width * 0.14f)
    val path = Path().apply {
        moveTo(size.width - rc, 0f)
        quadraticTo(size.width + rc * 0.35f, size.height * 0.5f, size.width - rc, size.height)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
    )
}

/**
 * Pure-Kotlin arc geometry helpers for the concave left blade and floating curved right blades.
 * Free of Android/Compose imports for JVM unit testing.
 */
internal object SideBladeCurveMath {
    private const val MAX_BOW_WIDTH_RATIO = 0.28f

    /**
     * Midpoint X of the left blade's inward concave arc (endpoints at `width`,
     * control point at `width - 2 * bow`, so `B(0.5) = width - bow`).
     */
    fun leftCurveMidpointX(width: Float, bowPx: Float): Float {
        val clampedBow = bowPx.coerceAtLeast(0f).coerceAtMost(width * MAX_BOW_WIDTH_RATIO)
        return width - clampedBow
    }

    /**
     * Midpoint X of a right blade's outward convex left arc (endpoints at `bow`,
     * control point at `-bow`, so `B(0.5) = 0f`).
     */
    fun rightCurveMidpointX(width: Float, bowPx: Float): Float = 0f

    fun floatingRightLeftEdgeMidpointX(width: Float, bowPx: Float): Float = 0f

    fun floatingRightCornerRadiusPx(height: Float, requestedCornerPx: Float): Float =
        requestedCornerPx.coerceIn(0f, (height * 0.22f).coerceAtLeast(0f))

    fun floatingRightVerticalInsetPx(viewportHeightPx: Float): Float =
        (viewportHeightPx * RIGHT_FLOATING_BLADE_VERTICAL_INSET_FRAC).coerceAtLeast(16f)
}

/**
 * Full-height left guide blade with a sweeping inward concave right edge bounded strictly inside
 * `(width-bow)..width`: endpoints at `width`, quadratic control point at `width - bow * 2`,
 * midpoint `B(0.5) = width - bow`.
 */
internal class LeftCurvedGuideBladeShape(
    private val bowDp: Dp = SIDE_BLADE_CURVE_BOW_DP
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val bow = with(density) { bowDp.toPx() }.coerceAtMost(size.width * 0.28f)
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            quadraticTo(size.width - bow * 2f, size.height * 0.5f, size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Floating rounded right frosted-glass blade with generous top-left/bottom-left corner radii,
 * a subtle convex curved left edge, and a flush right edge anchored to the screen bezel.
 */
internal class FloatingRightCurvedBladeShape(
    private val cornerRadiusDp: Dp = RIGHT_FLOATING_BLADE_CORNER_DP,
    private val bowDp: Dp = RIGHT_FLOATING_BLADE_BOW_DP
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val bow = with(density) { bowDp.toPx() }.coerceAtMost(size.width * 0.12f)
        val r = SideBladeCurveMath.floatingRightCornerRadiusPx(
            height = size.height,
            requestedCornerPx = with(density) { cornerRadiusDp.toPx() }
        ).coerceAtMost((size.width - bow) * 0.4f)
        val path = buildFloatingRightBladePath(size, r, bow)
        return Outline.Generic(path)
    }
}

private fun buildFloatingRightBladePath(size: Size, r: Float, bow: Float): Path {
    val startX = bow + r
    return Path().apply {
        moveTo(size.width, 0f)
        lineTo(startX, 0f)
        quadraticTo(bow, 0f, bow, r)
        quadraticTo(-bow * 0.55f, size.height * 0.5f, bow, size.height - r)
        quadraticTo(bow, size.height, startX, size.height)
        lineTo(size.width, size.height)
        close()
    }
}

/**
 * Symmetrical full-height right guide blade retained for compatibility with existing callers.
 */
internal class RightCurvedGuideBladeShape(
    private val bowDp: Dp = SIDE_BLADE_CURVE_BOW_DP
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val bow = with(density) { bowDp.toPx() }.coerceAtMost(size.width * 0.28f)
        val path = Path().apply {
            moveTo(size.width, 0f)
            lineTo(bow, 0f)
            quadraticTo(-bow, size.height * 0.5f, bow, size.height)
            lineTo(size.width, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Draws a frosted-glass specular edge + soft accent rim along the sweeping inward concave right
 * arc of a [LeftCurvedGuideBladeShape] blade.
 */
internal fun DrawScope.drawLeftGuideBladeRim(
    bowDp: Dp = SIDE_BLADE_CURVE_BOW_DP,
    accentColor: Color,
    isLight: Boolean,
    confirmFlash: Float = 0f,
    tokens: FrostedBladeVisualTokens? = null
) {
    val bow = bowDp.toPx().coerceAtMost(size.width * 0.28f)
    val edgePath = Path().apply {
        moveTo(size.width, 0f)
        quadraticTo(size.width - bow * 2f, size.height * 0.5f, size.width, size.height)
    }
    val flash = confirmFlash.coerceIn(0f, 1f)
    val rimAlpha = tokens?.accentRimAlpha ?: if (isLight) 0.42f else 0.62f
    val glowAlpha = ((if (isLight) 0.14f else 0.24f) + flash * 0.34f).coerceAtMost(0.75f)
    val specEdge = tokens?.specularEdge ?: Color.White.copy(alpha = if (isLight) 0.85f else 0.28f)

    // Wide frosted aura / shadow kiss
    drawPath(
        path = edgePath,
        color = accentColor.copy(alpha = glowAlpha),
        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
    )
    // Crisp frosted specular highlight inside the curve
    drawPath(
        path = edgePath,
        brush = Brush.verticalGradient(
            0.00f to specEdge.copy(alpha = specEdge.alpha * 0.55f),
            0.50f to lerp(specEdge, accentColor, if (isLight) 0.18f else 0.42f),
            1.00f to specEdge.copy(alpha = specEdge.alpha * 0.55f)
        ),
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
    )
    // Fine luminous accent edge
    val rimBrush = Brush.verticalGradient(
        0.00f to accentColor.copy(alpha = (rimAlpha * 0.45f + flash * 0.45f).coerceAtMost(1f)),
        0.50f to lerp(
            accentColor,
            Color.White,
            if (isLight) 0.10f else (0.36f + flash * 0.48f)
        ).copy(alpha = (rimAlpha + flash * 0.32f).coerceAtMost(0.95f)),
        1.00f to accentColor.copy(alpha = (rimAlpha * 0.45f + flash * 0.45f).coerceAtMost(1f))
    )
    drawPath(
        path = edgePath,
        brush = rimBrush,
        style = Stroke(width = (1.3f + flash * 1.1f).dp.toPx(), cap = StrokeCap.Round)
    )
}

/**
 * Draws the subtle frosted-glass specular rim along the top, rounded corners, curved left arc,
 * and bottom edges of a [FloatingRightCurvedBladeShape] panel.
 */
internal fun DrawScope.drawFloatingRightBladeRim(
    cornerRadiusDp: Dp = RIGHT_FLOATING_BLADE_CORNER_DP,
    bowDp: Dp = RIGHT_FLOATING_BLADE_BOW_DP,
    tokens: FrostedBladeVisualTokens,
    accentColor: Color
) {
    val bow = bowDp.toPx().coerceAtMost(size.width * 0.12f)
    val r = SideBladeCurveMath.floatingRightCornerRadiusPx(
        height = size.height,
        requestedCornerPx = cornerRadiusDp.toPx()
    ).coerceAtMost((size.width - bow) * 0.4f)
    val borderPath = Path().apply {
        val startX = bow + r
        moveTo(size.width, 0f)
        lineTo(startX, 0f)
        quadraticTo(bow, 0f, bow, r)
        quadraticTo(-bow * 0.55f, size.height * 0.5f, bow, size.height - r)
        quadraticTo(bow, size.height, startX, size.height)
        lineTo(size.width, size.height)
    }
    drawPath(
        path = borderPath,
        color = accentColor.copy(alpha = if (tokens.isLight) 0.10f else 0.18f),
        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = borderPath,
        brush = Brush.verticalGradient(
            0.00f to tokens.specularEdge,
            0.48f to lerp(tokens.specularEdge, accentColor, if (tokens.isLight) 0.16f else 0.36f),
            1.00f to tokens.specularEdge.copy(alpha = tokens.specularEdge.alpha * 0.65f)
        ),
        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Soft vertical specular sheen inside the bowed left edge
    val leftArcPath = Path().apply {
        moveTo(bow, r)
        quadraticTo(-bow * 0.55f, size.height * 0.5f, bow, size.height - r)
    }
    drawPath(
        path = leftArcPath,
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.5f to accentColor.copy(alpha = if (tokens.isLight) 0.24f else 0.40f),
            1f to Color.Transparent
        ),
        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
    )
}

/**
 * Draws a soft neon outer bloom + crisp specular rim along the sweeping left arc of a
 * [RightCurvedGuideBladeShape] blade.
 */
internal fun DrawScope.drawRightGuideBladeRim(
    bowDp: Dp = SIDE_BLADE_CURVE_BOW_DP,
    accentColor: Color,
    isLight: Boolean,
    confirmFlash: Float = 0f
) {
    val bow = bowDp.toPx().coerceAtMost(size.width * 0.28f)
    val edgePath = Path().apply {
        moveTo(bow, 0f)
        quadraticTo(-bow, size.height * 0.5f, bow, size.height)
    }
    val flash = confirmFlash.coerceIn(0f, 1f)
    val rimBrush = Brush.verticalGradient(
        0.00f to accentColor.copy(alpha = (if (isLight) 0.22f else 0.34f) + flash * 0.45f),
        0.50f to lerp(
            accentColor,
            Color.White,
            if (isLight) 0.08f else (0.34f + flash * 0.50f)
        ).copy(alpha = (if (isLight) 0.72f else 0.92f)),
        1.00f to accentColor.copy(alpha = (if (isLight) 0.22f else 0.34f) + flash * 0.45f)
    )
    drawPath(
        path = edgePath,
        color = accentColor.copy(alpha = ((if (isLight) 0.16f else 0.26f) + flash * 0.36f).coerceAtMost(0.75f)),
        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
    )
    drawPath(
        path = edgePath,
        brush = rimBrush,
        style = Stroke(width = (1.8f + flash * 1.4f).dp.toPx(), cap = StrokeCap.Round)
    )
}

/**
 * Clean frosted-glass pill toggle switch matching the curved right-blade reference design
 * across Light, Dark, and OLED themes.
 */
@Composable
internal fun ConsolePillSwitch(
    checked: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val reduceMotion = LocalReduceMotion.current
    val offTrack = when {
        theme.isLight -> Color(0xFFCBD5E1)
        theme.isOled -> Color(0xFF27272A)
        else -> Color(0xFF334155)
    }
    val trackColor by animateColorAsState(
        targetValue = if (checked) accentColor else offTrack,
        animationSpec = if (reduceMotion) snap() else tween(160, easing = FastOutSlowInEasing),
        label = "pillSwitchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = if (reduceMotion) snap() else tween(160, easing = FastOutSlowInEasing),
        label = "pillSwitchThumb"
    )
    Box(
        modifier = modifier
            .size(width = 42.dp, height = 24.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 0.8.dp,
                color = if (checked) Color.White.copy(alpha = 0.24f) else theme.hairlineBorder,
                shape = CircleShape
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .shadow(elevation = 2.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * Reference-styled right-aligned value + up/down chevron stepper for frosted curved right blades.
 * Supports tap-to-advance cleanly alongside controller Left/Right stepping.
 */
@Composable
internal fun ConsoleChevronStepper(
    valueText: String,
    focused: Boolean,
    accentColor: Color,
    onStepPrev: () -> Unit,
    onStepNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalConsoleTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onStepNext
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (focused) accentColor else theme.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Rounded.UnfoldMore,
            contentDescription = "Cycle value",
            tint = if (focused) accentColor else theme.textMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}

