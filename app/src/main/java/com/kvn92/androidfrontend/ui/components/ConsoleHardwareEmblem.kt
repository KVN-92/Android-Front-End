package com.kvn92.androidfrontend.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.kvn92.androidfrontend.data.model.ConsoleHardwareSilhouette

/**
 * Etched line-art hardware silhouette emblem drawn procedurally for all 52 supported systems.
 */
@Composable
fun ConsoleHardwareEmblem(
    consoleId: String?,
    primaryAccent: Color,
    modifier: Modifier = Modifier,
    secondaryAccent: Color = primaryAccent,
    strokeAlpha: Float = 0.82f
) {
    ConsoleSilhouetteEmblem(
        silhouette = ConsoleHardwareSilhouette.forConsoleId(consoleId),
        primaryAccent = primaryAccent,
        modifier = modifier,
        secondaryAccent = secondaryAccent,
        strokeAlpha = strokeAlpha
    )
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
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val main = primaryAccent.copy(alpha = strokeAlpha.coerceIn(0f, 1f))
        val sub = secondaryAccent.copy(alpha = (strokeAlpha * 0.72f).coerceIn(0f, 1f))
        val fill = primaryAccent.copy(alpha = (strokeAlpha * 0.14f).coerceIn(0f, 0.25f))

        when (silhouette) {
            ConsoleHardwareSilhouette.FRONT_LOADER_DECK -> drawFrontLoaderDeck(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.TOP_SLOT_CART_DECK -> drawTopSlotCartDeck(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.SWEPT_ANALOG_DECK -> drawSweptAnalogDeck(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.COMPACT_CUBE_DECK -> drawCompactCubeDeck(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.TOP_LID_DISC_DECK -> drawTopLidDiscDeck(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.MONOLITH_SLOT_DECK -> drawMonolithSlotDeck(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.HYBRID_TABLET_DOCK -> drawHybridTabletDock(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.VERTICAL_POCKET_HANDHELD -> drawVerticalPocketHandheld(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.HORIZONTAL_POCKET_HANDHELD -> drawHorizontalPocketHandheld(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.DUAL_SCREEN_CLAMSHELL -> drawDualScreenClamshell(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.OVAL_WIDESCREEN_PORTABLE -> drawOvalWidescreenPortable(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.ARCADE_CABINET -> drawArcadeCabinet(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.RETRO_HOME_COMPUTER -> drawRetroHomeComputer(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.STEREO_VISOR -> drawStereoVisor(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.LIBRARY_VAULT -> drawLibraryVault(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.CHRONO_DIAL -> drawChronoDial(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.FAVOURITE_CREST -> drawFavouriteCrest(w, h, main, sub, fill, stroke, lineW)
            ConsoleHardwareSilhouette.COLLECTION_BINDER -> drawCollectionBinder(w, h, main, sub, fill, stroke, lineW)
        }
    }
}

private fun DrawScope.drawFrontLoaderDeck(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val tl = Offset(w * 0.08f, h * 0.28f)
    val sz = Size(w * 0.84f, h * 0.44f)
    drawRoundRect(fill, tl, sz, CornerRadius(h * 0.06f))
    drawRoundRect(main, tl, sz, CornerRadius(h * 0.06f), style = stroke)
    // Cartridge flap + side vents
    drawLine(main, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), strokeWidth = lw * 0.8f)
    drawRoundRect(sub, Offset(w * 0.18f, h * 0.36f), Size(w * 0.42f, h * 0.18f), CornerRadius(h * 0.02f), style = stroke)
    // Dark stripe & power/reset buttons
    drawLine(sub, Offset(w * 0.68f, h * 0.29f), Offset(w * 0.68f, h * 0.71f), strokeWidth = lw * 0.9f)
    drawCircle(main, radius = lw * 0.95f, center = Offset(w * 0.22f, h * 0.62f))
    drawCircle(sub, radius = lw * 0.8f, center = Offset(w * 0.32f, h * 0.62f))
    // Two controller port squares
    drawRoundRect(sub, Offset(w * 0.74f, h * 0.56f), Size(w * 0.05f, h * 0.10f), CornerRadius(2f), style = stroke)
    drawRoundRect(sub, Offset(w * 0.82f, h * 0.56f), Size(w * 0.05f, h * 0.10f), CornerRadius(2f), style = stroke)
}

private fun DrawScope.drawTopSlotCartDeck(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val body = Path().apply {
        moveTo(w * 0.10f, h * 0.72f)
        lineTo(w * 0.18f, h * 0.32f)
        lineTo(w * 0.82f, h * 0.32f)
        lineTo(w * 0.90f, h * 0.72f)
        close()
    }
    drawPath(body, fill)
    drawPath(body, main, style = stroke)
    // Cartridge slot recess
    drawRoundRect(sub, Offset(w * 0.30f, h * 0.22f), Size(w * 0.40f, h * 0.14f), CornerRadius(h * 0.03f), style = stroke)
    // Deck accent ribs & power sliders
    drawLine(sub, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), strokeWidth = lw * 0.75f)
    drawRoundRect(main, Offset(w * 0.24f, h * 0.57f), Size(w * 0.14f, h * 0.07f), CornerRadius(2f), style = stroke)
    drawRoundRect(main, Offset(w * 0.62f, h * 0.57f), Size(w * 0.14f, h * 0.07f), CornerRadius(2f), style = stroke)
}

private fun DrawScope.drawSweptAnalogDeck(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val body = Path().apply {
        moveTo(w * 0.08f, h * 0.72f)
        quadraticTo(w * 0.16f, h * 0.28f, w * 0.34f, h * 0.28f)
        lineTo(w * 0.66f, h * 0.28f)
        quadraticTo(w * 0.84f, h * 0.28f, w * 0.92f, h * 0.72f)
        close()
    }
    drawPath(body, fill)
    drawPath(body, main, style = stroke)
    drawRoundRect(sub, Offset(w * 0.34f, h * 0.20f), Size(w * 0.32f, h * 0.12f), CornerRadius(h * 0.04f), style = stroke)
    // 4 front controller ports
    val portY = h * 0.60f
    for (i in 0 until 4) {
        val px = w * (0.28f + i * 0.145f)
        drawCircle(sub, radius = lw * 1.15f, center = Offset(px, portY), style = stroke)
    }
}

private fun DrawScope.drawCompactCubeDeck(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val left = w * 0.26f
    val top = h * 0.18f
    val cubeW = w * 0.48f
    val cubeH = h * 0.62f
    drawRoundRect(fill, Offset(left, top), Size(cubeW, cubeH), CornerRadius(h * 0.07f))
    drawRoundRect(main, Offset(left, top), Size(cubeW, cubeH), CornerRadius(h * 0.07f), style = stroke)
    // Top mini-disc jewel lid
    drawRoundRect(sub, Offset(w * 0.32f, h * 0.24f), Size(w * 0.36f, h * 0.22f), CornerRadius(h * 0.04f), style = stroke)
    drawLine(main, Offset(left, h * 0.56f), Offset(left + cubeW, h * 0.56f), strokeWidth = lw * 0.8f)
    for (i in 0 until 4) {
        val px = w * (0.33f + i * 0.112f)
        drawCircle(main, radius = lw * 0.9f, center = Offset(px, h * 0.68f), style = stroke)
    }
}

private fun DrawScope.drawTopLidDiscDeck(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val tl = Offset(w * 0.12f, h * 0.24f)
    val sz = Size(w * 0.76f, h * 0.54f)
    drawRoundRect(fill, tl, sz, CornerRadius(h * 0.09f))
    drawRoundRect(main, tl, sz, CornerRadius(h * 0.09f), style = stroke)
    // Circular optical lid + spindle ring
    val cx = w * 0.50f
    val cy = h * 0.51f
    drawCircle(sub, radius = h * 0.22f, center = Offset(cx, cy), style = stroke)
    drawCircle(main, radius = h * 0.06f, center = Offset(cx, cy), style = stroke)
    // Power & open buttons
    drawCircle(main, radius = lw * 1.1f, center = Offset(w * 0.23f, h * 0.63f))
    drawCircle(sub, radius = lw * 1.1f, center = Offset(w * 0.77f, h * 0.63f))
}

private fun DrawScope.drawMonolithSlotDeck(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val tl = Offset(w * 0.18f, h * 0.16f)
    val sz = Size(w * 0.64f, h * 0.68f)
    drawRoundRect(fill, tl, sz, CornerRadius(h * 0.06f))
    drawRoundRect(main, tl, sz, CornerRadius(h * 0.06f), style = stroke)
    // Layered vertical monolith ribs
    drawLine(sub, Offset(w * 0.34f, h * 0.16f), Offset(w * 0.34f, h * 0.84f), strokeWidth = lw * 0.8f)
    drawLine(main, Offset(w * 0.56f, h * 0.24f), Offset(w * 0.56f, h * 0.76f), strokeWidth = lw * 1.0f)
    // Slot-load indicator glow pip
    drawCircle(main, radius = lw * 1.15f, center = Offset(w * 0.72f, h * 0.30f))
    drawRoundRect(sub, Offset(w * 0.67f, h * 0.62f), Size(w * 0.09f, h * 0.12f), CornerRadius(2f), style = stroke)
}

private fun DrawScope.drawHybridTabletDock(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    // Full horizontal tablet with left & right rails
    val tl = Offset(w * 0.07f, h * 0.22f)
    val sz = Size(w * 0.86f, h * 0.56f)
    drawRoundRect(fill, tl, sz, CornerRadius(h * 0.15f))
    drawRoundRect(main, tl, sz, CornerRadius(h * 0.15f), style = stroke)
    // Inner screen bezel
    drawRoundRect(sub, Offset(w * 0.22f, h * 0.29f), Size(w * 0.56f, h * 0.42f), CornerRadius(h * 0.04f), style = stroke)
    // Left/Right side controller dividers + analog circles
    drawLine(main, Offset(w * 0.20f, h * 0.22f), Offset(w * 0.20f, h * 0.78f), strokeWidth = lw * 0.8f)
    drawLine(main, Offset(w * 0.80f, h * 0.22f), Offset(w * 0.80f, h * 0.78f), strokeWidth = lw * 0.8f)
    drawCircle(main, radius = h * 0.065f, center = Offset(w * 0.135f, h * 0.40f), style = stroke)
    drawCircle(sub, radius = h * 0.065f, center = Offset(w * 0.865f, h * 0.58f), style = stroke)
}

private fun DrawScope.drawVerticalPocketHandheld(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val left = w * 0.30f
    val bodyW = w * 0.40f
    val top = h * 0.08f
    val bodyH = h * 0.84f
    drawRoundRect(fill, Offset(left, top), Size(bodyW, bodyH), CornerRadius(h * 0.08f))
    drawRoundRect(main, Offset(left, top), Size(bodyW, bodyH), CornerRadius(h * 0.08f), style = stroke)
    // Dot-matrix screen
    drawRoundRect(sub, Offset(left + bodyW * 0.14f, top + bodyH * 0.10f), Size(bodyW * 0.72f, bodyH * 0.38f), CornerRadius(h * 0.03f), style = stroke)
    // Cross D-pad
    val dx = left + bodyW * 0.28f
    val dy = top + bodyH * 0.68f
    val arm = bodyW * 0.11f
    drawLine(main, Offset(dx - arm, dy), Offset(dx + arm, dy), strokeWidth = lw * 1.15f)
    drawLine(main, Offset(dx, dy - arm), Offset(dx, dy + arm), strokeWidth = lw * 1.15f)
    // A/B diagonal buttons
    drawCircle(sub, radius = lw * 1.1f, center = Offset(left + bodyW * 0.67f, top + bodyH * 0.72f))
    drawCircle(main, radius = lw * 1.1f, center = Offset(left + bodyW * 0.80f, top + bodyH * 0.64f))
}

private fun DrawScope.drawHorizontalPocketHandheld(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val tl = Offset(w * 0.08f, h * 0.22f)
    val sz = Size(w * 0.84f, h * 0.56f)
    drawRoundRect(fill, tl, sz, CornerRadius(h * 0.18f))
    drawRoundRect(main, tl, sz, CornerRadius(h * 0.18f), style = stroke)
    // Centered screen
    drawRoundRect(sub, Offset(w * 0.27f, h * 0.30f), Size(w * 0.46f, h * 0.40f), CornerRadius(h * 0.04f), style = stroke)
    // D-pad left
    val dx = w * 0.175f
    val dy = h * 0.50f
    val arm = h * 0.08f
    drawLine(main, Offset(dx - arm, dy), Offset(dx + arm, dy), strokeWidth = lw * 1.1f)
    drawLine(main, Offset(dx, dy - arm), Offset(dx, dy + arm), strokeWidth = lw * 1.1f)
    // Two buttons right
    drawCircle(sub, radius = lw * 1.15f, center = Offset(w * 0.80f, h * 0.54f))
    drawCircle(main, radius = lw * 1.15f, center = Offset(w * 0.86f, h * 0.46f))
}

private fun DrawScope.drawDualScreenClamshell(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    // Upper display lid
    drawRoundRect(fill, Offset(w * 0.20f, h * 0.08f), Size(w * 0.60f, h * 0.38f), CornerRadius(h * 0.07f))
    drawRoundRect(main, Offset(w * 0.20f, h * 0.08f), Size(w * 0.60f, h * 0.38f), CornerRadius(h * 0.07f), style = stroke)
    drawRoundRect(sub, Offset(w * 0.28f, h * 0.14f), Size(w * 0.44f, h * 0.26f), CornerRadius(h * 0.02f), style = stroke)
    // Center hinge cylinder
    drawRoundRect(main, Offset(w * 0.18f, h * 0.46f), Size(w * 0.64f, h * 0.08f), CornerRadius(h * 0.04f), style = stroke)
    // Lower touch deck
    drawRoundRect(fill, Offset(w * 0.20f, h * 0.54f), Size(w * 0.60f, h * 0.38f), CornerRadius(h * 0.07f))
    drawRoundRect(main, Offset(w * 0.20f, h * 0.54f), Size(w * 0.60f, h * 0.38f), CornerRadius(h * 0.07f), style = stroke)
    drawRoundRect(sub, Offset(w * 0.34f, h * 0.60f), Size(w * 0.32f, h * 0.26f), CornerRadius(h * 0.02f), style = stroke)
    // Micro D-pad + buttons
    val dx = w * 0.27f
    val dy = h * 0.72f
    drawLine(main, Offset(dx - h * 0.05f, dy), Offset(dx + h * 0.05f, dy), strokeWidth = lw)
    drawLine(main, Offset(dx, dy - h * 0.05f), Offset(dx, dy + h * 0.05f), strokeWidth = lw)
    drawCircle(main, radius = lw * 0.85f, center = Offset(w * 0.73f, h * 0.70f))
    drawCircle(sub, radius = lw * 0.85f, center = Offset(w * 0.73f, h * 0.77f))
}

private fun DrawScope.drawOvalWidescreenPortable(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val tl = Offset(w * 0.06f, h * 0.20f)
    val sz = Size(w * 0.88f, h * 0.60f)
    drawRoundRect(fill, tl, sz, CornerRadius(h * 0.30f))
    drawRoundRect(main, tl, sz, CornerRadius(h * 0.30f), style = stroke)
    drawRoundRect(sub, Offset(w * 0.24f, h * 0.29f), Size(w * 0.52f, h * 0.42f), CornerRadius(h * 0.03f), style = stroke)
    drawCircle(main, radius = h * 0.065f, center = Offset(w * 0.16f, h * 0.58f), style = stroke)
    drawCircle(main, radius = lw * 0.85f, center = Offset(w * 0.84f, h * 0.43f))
    drawCircle(sub, radius = lw * 0.85f, center = Offset(w * 0.88f, h * 0.50f))
    drawCircle(main, radius = lw * 0.85f, center = Offset(w * 0.84f, h * 0.57f))
    drawCircle(sub, radius = lw * 0.85f, center = Offset(w * 0.80f, h * 0.50f))
}

private fun DrawScope.drawArcadeCabinet(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val cab = Path().apply {
        moveTo(w * 0.28f, h * 0.90f)
        lineTo(w * 0.28f, h * 0.54f)
        lineTo(w * 0.22f, h * 0.46f)
        lineTo(w * 0.30f, h * 0.22f)
        lineTo(w * 0.26f, h * 0.10f)
        lineTo(w * 0.74f, h * 0.10f)
        lineTo(w * 0.70f, h * 0.22f)
        lineTo(w * 0.72f, h * 0.48f)
        lineTo(w * 0.72f, h * 0.90f)
        close()
    }
    drawPath(cab, fill)
    drawPath(cab, main, style = stroke)
    // Marquee & CRT screen
    drawRoundRect(sub, Offset(w * 0.32f, h * 0.13f), Size(w * 0.36f, h * 0.08f), CornerRadius(2f), style = stroke)
    drawRoundRect(sub, Offset(w * 0.33f, h * 0.26f), Size(w * 0.34f, h * 0.22f), CornerRadius(3f), style = stroke)
    // Joystick & coin door
    drawLine(main, Offset(w * 0.40f, h * 0.58f), Offset(w * 0.40f, h * 0.51f), strokeWidth = lw)
    drawCircle(main, radius = lw * 1.1f, center = Offset(w * 0.40f, h * 0.50f))
    drawRoundRect(sub, Offset(w * 0.42f, h * 0.66f), Size(w * 0.16f, h * 0.18f), CornerRadius(2f), style = stroke)
}

private fun DrawScope.drawRetroHomeComputer(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    // CRT monitor on top
    drawRoundRect(fill, Offset(w * 0.26f, h * 0.12f), Size(w * 0.48f, h * 0.44f), CornerRadius(h * 0.06f))
    drawRoundRect(main, Offset(w * 0.26f, h * 0.12f), Size(w * 0.48f, h * 0.44f), CornerRadius(h * 0.06f), style = stroke)
    drawRoundRect(sub, Offset(w * 0.32f, h * 0.18f), Size(w * 0.36f, h * 0.30f), CornerRadius(h * 0.03f), style = stroke)
    // Low mechanical keyboard deck
    val kb = Path().apply {
        moveTo(w * 0.14f, h * 0.84f)
        lineTo(w * 0.22f, h * 0.64f)
        lineTo(w * 0.78f, h * 0.64f)
        lineTo(w * 0.86f, h * 0.84f)
        close()
    }
    drawPath(kb, fill)
    drawPath(kb, main, style = stroke)
    drawLine(sub, Offset(w * 0.24f, h * 0.72f), Offset(w * 0.76f, h * 0.72f), strokeWidth = lw * 0.7f)
    drawLine(sub, Offset(w * 0.20f, h * 0.78f), Offset(w * 0.80f, h * 0.78f), strokeWidth = lw * 0.7f)
}

private fun DrawScope.drawStereoVisor(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    // Wide red-visor head unit
    drawRoundRect(fill, Offset(w * 0.16f, h * 0.20f), Size(w * 0.68f, h * 0.34f), CornerRadius(h * 0.10f))
    drawRoundRect(main, Offset(w * 0.16f, h * 0.20f), Size(w * 0.68f, h * 0.34f), CornerRadius(h * 0.10f), style = stroke)
    // Dual eyepiece lenses
    drawCircle(sub, radius = h * 0.08f, center = Offset(w * 0.38f, h * 0.37f), style = stroke)
    drawCircle(sub, radius = h * 0.08f, center = Offset(w * 0.62f, h * 0.37f), style = stroke)
    // Bipod stand legs
    drawLine(main, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.50f, h * 0.74f), strokeWidth = lw * 1.1f)
    drawLine(main, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.30f, h * 0.88f), strokeWidth = lw * 1.0f)
    drawLine(main, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.70f, h * 0.88f), strokeWidth = lw * 1.0f)
}

private fun DrawScope.drawLibraryVault(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    // 2x2 chamfered vault grid representing all games in one shelf
    val gapX = w * 0.06f
    val gapY = h * 0.10f
    val cellW = w * 0.30f
    val cellH = h * 0.30f
    val startX = (w - cellW * 2 - gapX) / 2f
    val startY = (h - cellH * 2 - gapY) / 2f
    for (r in 0..1) {
        for (c in 0..1) {
            val left = startX + c * (cellW + gapX)
            val top = startY + r * (cellH + gapY)
            drawRoundRect(fill, Offset(left, top), Size(cellW, cellH), CornerRadius(h * 0.04f))
            drawRoundRect(if ((r + c) % 2 == 0) main else sub, Offset(left, top), Size(cellW, cellH), CornerRadius(h * 0.04f), style = stroke)
            drawLine(sub, Offset(left + cellW * 0.22f, top + cellH * 0.68f), Offset(left + cellW * 0.78f, top + cellH * 0.68f), strokeWidth = lw * 0.75f)
        }
    }
}

private fun DrawScope.drawChronoDial(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val cx = w * 0.50f
    val cy = h * 0.50f
    val radius = h * 0.36f
    drawCircle(fill, radius = radius, center = Offset(cx, cy))
    drawCircle(main, radius = radius, center = Offset(cx, cy), style = stroke)
    // Inner arc tick marks
    drawCircle(sub, radius = radius * 0.72f, center = Offset(cx, cy), style = Stroke(width = lw * 0.7f))
    // Clock hands pointing to ~10:10
    drawLine(main, Offset(cx, cy), Offset(cx, cy - radius * 0.52f), strokeWidth = lw * 1.05f, cap = StrokeCap.Round)
    drawLine(sub, Offset(cx, cy), Offset(cx + radius * 0.42f, cy + radius * 0.20f), strokeWidth = lw * 0.95f, cap = StrokeCap.Round)
    drawCircle(main, radius = lw * 1.05f, center = Offset(cx, cy))
}

private fun DrawScope.drawFavouriteCrest(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    val cx = w * 0.50f
    val cy = h * 0.52f
    val outer = h * 0.38f
    val inner = outer * 0.46f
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
    drawPath(star, main, style = stroke)
    drawCircle(sub, radius = lw * 1.15f, center = Offset(cx, cy), style = stroke)
}

private fun DrawScope.drawCollectionBinder(w: Float, h: Float, main: Color, sub: Color, fill: Color, stroke: Stroke, lw: Float) {
    // Stacked playlist plates with front bookmark tab
    drawRoundRect(sub.copy(alpha = 0.08f), Offset(w * 0.24f, h * 0.16f), Size(w * 0.56f, h * 0.56f), CornerRadius(h * 0.05f))
    drawRoundRect(sub, Offset(w * 0.24f, h * 0.16f), Size(w * 0.56f, h * 0.56f), CornerRadius(h * 0.05f), style = stroke)
    drawRoundRect(fill, Offset(w * 0.16f, h * 0.28f), Size(w * 0.62f, h * 0.54f), CornerRadius(h * 0.05f))
    drawRoundRect(main, Offset(w * 0.16f, h * 0.28f), Size(w * 0.62f, h * 0.54f), CornerRadius(h * 0.05f), style = stroke)
    // Tab lines
    drawLine(main, Offset(w * 0.28f, h * 0.45f), Offset(w * 0.66f, h * 0.45f), strokeWidth = lw * 0.9f)
    drawLine(sub, Offset(w * 0.28f, h * 0.58f), Offset(w * 0.58f, h * 0.58f), strokeWidth = lw * 0.8f)
    drawLine(sub, Offset(w * 0.28f, h * 0.70f), Offset(w * 0.48f, h * 0.70f), strokeWidth = lw * 0.8f)
}
