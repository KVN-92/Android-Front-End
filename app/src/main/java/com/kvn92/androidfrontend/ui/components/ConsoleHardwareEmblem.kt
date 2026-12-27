package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.kvn92.androidfrontend.data.model.ConsoleHardwareSilhouette

/**
 * Monochrome hardware silhouette emblem for all 52 supported systems (backed by bundled
 * RetroArch XMB Monochrome icons, CC BY 4.0) with refined blueprint drafting fallbacks
 * for built-in smart folders and custom collections.
 */
@Composable
fun ConsoleHardwareEmblem(
    consoleId: String?,
    primaryAccent: Color,
    modifier: Modifier = Modifier,
    secondaryAccent: Color = primaryAccent,
    strokeAlpha: Float = 0.82f
) {
    val badgeRes = ConsoleBundledArtwork.monochromeBadgeRes(consoleId)
    if (badgeRes != null) {
        Image(
            painter = painterResource(id = badgeRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(primaryAccent.copy(alpha = strokeAlpha.coerceIn(0f, 1f))),
            modifier = modifier
        )
    } else {
        ConsoleSilhouetteEmblem(
            silhouette = ConsoleHardwareSilhouette.forConsoleId(consoleId),
            primaryAccent = primaryAccent,
            modifier = modifier,
            secondaryAccent = secondaryAccent,
            strokeAlpha = strokeAlpha
        )
    }
}

@Composable
fun ConsoleSilhouetteEmblem(
    silhouette: ConsoleHardwareSilhouette,
    primaryAccent: Color,
    modifier: Modifier = Modifier,
    secondaryAccent: Color = primaryAccent,
    strokeAlpha: Float = 0.82f
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineW = (size.minDimension * 0.048f).coerceIn(1.2f, 3.0f)
        val main = primaryAccent.copy(alpha = strokeAlpha.coerceIn(0f, 1f))
        val sub = secondaryAccent.copy(alpha = (strokeAlpha * 0.72f).coerceIn(0f, 1f))
        val fill = primaryAccent.copy(alpha = (strokeAlpha * 0.07f).coerceIn(0f, 0.12f))

        when (silhouette) {
            ConsoleHardwareSilhouette.CHRONO_DIAL -> drawChronoDial(w, h, main, sub, fill, lineW)
            ConsoleHardwareSilhouette.FAVOURITE_CREST -> drawFavouriteCrest(w, h, main, sub, fill, lineW)
            ConsoleHardwareSilhouette.COLLECTION_BINDER -> drawCollectionBinder(w, h, main, sub, fill, lineW)
            else -> drawLibraryVault(w, h, main, sub, fill, lineW)
        }
    }
}

private fun DrawScope.drawLibraryVault(w: Float, h: Float, main: Color, sub: Color, fill: Color, lw: Float) {
    // 2x2 architectural vault grid with subtle inner corner ticks representing all games
    val outer = Stroke(width = lw * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val fine = Stroke(width = lw * 0.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val gapX = w * 0.065f
    val gapY = h * 0.09f
    val cellW = w * 0.30f
    val cellH = h * 0.31f
    val startX = (w - cellW * 2 - gapX) / 2f
    val startY = (h - cellH * 2 - gapY) / 2f
    val ink = Color.White.copy(alpha = main.alpha * 0.88f)
    for (r in 0..1) {
        for (c in 0..1) {
            val left = startX + c * (cellW + gapX)
            val top = startY + r * (cellH + gapY)
            drawRoundRect(fill, Offset(left, top), Size(cellW, cellH), CornerRadius(h * 0.04f))
            drawRoundRect(
                if ((r + c) == 0) main else ink,
                Offset(left, top),
                Size(cellW, cellH),
                CornerRadius(h * 0.04f),
                style = outer
            )
            // Mini art box + title bar hairline inside each shelf tile
            drawRoundRect(
                sub,
                Offset(left + cellW * 0.16f, top + cellH * 0.18f),
                Size(cellW * 0.68f, cellH * 0.40f),
                CornerRadius(h * 0.015f),
                style = fine
            )
            drawLine(
                if ((r + c) == 3) main else sub,
                Offset(left + cellW * 0.16f, top + cellH * 0.74f),
                Offset(left + cellW * 0.68f, top + cellH * 0.74f),
                strokeWidth = lw * 0.75f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawChronoDial(w: Float, h: Float, main: Color, sub: Color, fill: Color, lw: Float) {
    val cx = w * 0.50f
    val cy = h * 0.50f
    val radius = h * 0.37f
    val ink = Color.White.copy(alpha = main.alpha * 0.90f)
    drawCircle(fill, radius = radius, center = Offset(cx, cy))
    drawCircle(ink, radius = radius, center = Offset(cx, cy), style = Stroke(width = lw * 1.1f))
    drawCircle(sub, radius = radius * 0.78f, center = Offset(cx, cy), style = Stroke(width = lw * 0.55f))
    // 12 precision radial tick marks
    for (i in 0 until 12) {
        val angle = i * (Math.PI / 6.0)
        val innerR = if (i % 3 == 0) radius * 0.62f else radius * 0.70f
        val outerR = radius * 0.78f
        val sx = cx + (kotlin.math.cos(angle) * innerR).toFloat()
        val sy = cy + (kotlin.math.sin(angle) * innerR).toFloat()
        val ex = cx + (kotlin.math.cos(angle) * outerR).toFloat()
        val ey = cy + (kotlin.math.sin(angle) * outerR).toFloat()
        drawLine(
            color = if (i % 3 == 0) main else sub,
            start = Offset(sx, sy),
            end = Offset(ex, ey),
            strokeWidth = if (i % 3 == 0) lw * 0.85f else lw * 0.5f,
            cap = StrokeCap.Round
        )
    }
    // Crisp clock hands (~10:10) + center pivot ring
    drawLine(ink, Offset(cx, cy), Offset(cx - radius * 0.28f, cy - radius * 0.26f), strokeWidth = lw * 1.05f, cap = StrokeCap.Round)
    drawLine(main, Offset(cx, cy), Offset(cx + radius * 0.42f, cy - radius * 0.24f), strokeWidth = lw * 0.95f, cap = StrokeCap.Round)
    drawCircle(main, radius = lw * 1.1f, center = Offset(cx, cy))
}

private fun DrawScope.drawFavouriteCrest(w: Float, h: Float, main: Color, sub: Color, fill: Color, lw: Float) {
    val cx = w * 0.50f
    val cy = h * 0.52f
    val outer = h * 0.39f
    val inner = outer * 0.44f
    val ink = Color.White.copy(alpha = main.alpha * 0.90f)
    val star = Path().apply {
        for (i in 0 until 10) {
            val angle = -Math.PI / 2.0 + i * (Math.PI / 5.0)
            val r = if (i % 2 == 0) outer else inner
            val x = cx + (kotlin.math.cos(angle) * r).toFloat()
            val y = cy + (kotlin.math.sin(angle) * r).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(star, fill)
    drawPath(star, ink, style = Stroke(width = lw * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Inner faceted star rays
    for (i in 0 until 5) {
        val angle = -Math.PI / 2.0 + i * (2.0 * Math.PI / 5.0)
        val ex = cx + (kotlin.math.cos(angle) * (outer * 0.80f)).toFloat()
        val ey = cy + (kotlin.math.sin(angle) * (outer * 0.80f)).toFloat()
        drawLine(sub.copy(alpha = sub.alpha * 0.65f), Offset(cx, cy), Offset(ex, ey), strokeWidth = lw * 0.55f, cap = StrokeCap.Round)
    }
    drawCircle(main, radius = h * 0.11f, center = Offset(cx, cy), style = Stroke(width = lw * 0.85f))
    drawCircle(main, radius = lw * 0.9f, center = Offset(cx, cy))
}

private fun DrawScope.drawCollectionBinder(w: Float, h: Float, main: Color, sub: Color, fill: Color, lw: Float) {
    // Layered playlist folio with folder tab and hairline index markings
    val ink = Color.White.copy(alpha = main.alpha * 0.88f)
    val fine = Stroke(width = lw * 0.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawRoundRect(sub.copy(alpha = 0.06f), Offset(w * 0.27f, h * 0.15f), Size(w * 0.55f, h * 0.55f), CornerRadius(h * 0.045f))
    drawRoundRect(sub, Offset(w * 0.27f, h * 0.15f), Size(w * 0.55f, h * 0.55f), CornerRadius(h * 0.045f), style = fine)
    val front = Path().apply {
        val l = w * 0.16f
        val r = w * 0.77f
        val t = h * 0.29f
        val b = h * 0.83f
        val tabH = h * 0.07f
        moveTo(l, t - tabH)
        lineTo(l + w * 0.22f, t - tabH)
        lineTo(l + w * 0.28f, t)
        lineTo(r, t)
        lineTo(r, b)
        lineTo(l, b)
        close()
    }
    drawPath(front, fill)
    drawPath(front, ink, style = Stroke(width = lw * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(main, Offset(w * 0.26f, h * 0.45f), Offset(w * 0.66f, h * 0.45f), strokeWidth = lw * 0.95f, cap = StrokeCap.Round)
    drawLine(sub, Offset(w * 0.26f, h * 0.58f), Offset(w * 0.58f, h * 0.58f), strokeWidth = lw * 0.75f, cap = StrokeCap.Round)
    drawLine(sub, Offset(w * 0.26f, h * 0.70f), Offset(w * 0.48f, h * 0.70f), strokeWidth = lw * 0.75f, cap = StrokeCap.Round)
}
