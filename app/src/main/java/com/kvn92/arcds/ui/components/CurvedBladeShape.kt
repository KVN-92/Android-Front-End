package com.kvn92.arcds.ui.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal const val SIDE_BLADE_OPEN_WIDTH_FRACTION: Float = 0.45f
internal val SIDE_BLADE_CURVE_BOW_DP: Dp = 15.dp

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
 * Pure-Kotlin arc geometry helpers for full-height side guide blades.
 * Free of Android/Compose imports for JVM unit testing.
 */
internal object SideBladeCurveMath {
    private const val MAX_BOW_WIDTH_RATIO = 0.28f

    /**
     * Midpoint X of the reversed left blade's inward concave arc (endpoints at `width`,
     * control point at `width - 2 * bow`, so `B(0.5) = width - bow`).
     */
    fun leftCurveMidpointX(width: Float, bowPx: Float): Float {
        val clampedBow = bowPx.coerceAtLeast(0f).coerceAtMost(width * MAX_BOW_WIDTH_RATIO)
        return width - clampedBow
    }

    /**
     * Midpoint X of the unchanged right blade's outward convex arc (endpoints at `bow`,
     * control point at `-bow`, so `B(0.5) = 0f`).
     */
    fun rightCurveMidpointX(width: Float, bowPx: Float): Float = 0f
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
 * Exact mirror twin blade docked on the right edge with a sweeping convex left curve bounded
 * strictly inside `0..width`: quadratic midpoint B(0.5) = 0.25*bow + 0.5*(-bow) + 0.25*bow = 0.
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
 * Draws a soft neon outer bloom + crisp specular rim along the sweeping inward concave right arc
 * of a [LeftCurvedGuideBladeShape] blade.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLeftGuideBladeRim(
    bowDp: Dp = SIDE_BLADE_CURVE_BOW_DP,
    accentColor: Color,
    isLight: Boolean,
    confirmFlash: Float = 0f
) {
    val bow = bowDp.toPx().coerceAtMost(size.width * 0.28f)
    val edgePath = Path().apply {
        moveTo(size.width, 0f)
        quadraticTo(size.width - bow * 2f, size.height * 0.5f, size.width, size.height)
    }
    val flash = confirmFlash.coerceIn(0f, 1f)
    val rimBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
        0.00f to accentColor.copy(alpha = (if (isLight) 0.22f else 0.34f) + flash * 0.45f),
        0.50f to androidx.compose.ui.graphics.lerp(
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
 * Draws a soft neon outer bloom + crisp specular rim along the sweeping left arc of a
 * [RightCurvedGuideBladeShape] blade.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRightGuideBladeRim(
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
    val rimBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
        0.00f to accentColor.copy(alpha = (if (isLight) 0.22f else 0.34f) + flash * 0.45f),
        0.50f to androidx.compose.ui.graphics.lerp(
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

