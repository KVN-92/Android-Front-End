package com.kvn92.androidfrontend.ui.components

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
