package com.kvn92.arcds.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.kvn92.arcds.data.model.ConsoleThemePack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin theme-aware color derivation for every procedural background style.
 * Guarantees crisp visibility across pitch-black OLED, matte Dark, and warm alabaster Light.
 */
data class BackdropThemePalette(
    val themePack: ConsoleThemePack,
    val primaryDrawColor: Color,
    val secondaryDrawColor: Color,
    val highlightColor: Color,
    val washMultiplier: Float,
    val elementIntensity: Float
) {
    val isOled: Boolean get() = themePack == ConsoleThemePack.OLED
    val isLight: Boolean get() = themePack == ConsoleThemePack.LIGHT

    companion object {
        private val LIGHT_INK_ANCHOR = Color(0xFF0F172A)
        private val OLED_HIGHLIGHT = Color(0xFFE2E8F0)

        fun resolve(
            themePack: ConsoleThemePack,
            primaryAccent: Color,
            secondaryAccent: Color
        ): BackdropThemePalette = when (themePack) {
            ConsoleThemePack.OLED -> BackdropThemePalette(
                themePack = themePack,
                primaryDrawColor = primaryAccent,
                secondaryDrawColor = secondaryAccent,
                highlightColor = OLED_HIGHLIGHT,
                washMultiplier = 0f,
                elementIntensity = 1.18f
            )
            ConsoleThemePack.DARK -> BackdropThemePalette(
                themePack = themePack,
                primaryDrawColor = primaryAccent,
                secondaryDrawColor = secondaryAccent,
                highlightColor = Color.White,
                washMultiplier = 1.0f,
                elementIntensity = 1.38f
            )
            ConsoleThemePack.LIGHT -> {
                val primaryInk = deepenForLightCanvas(primaryAccent)
                val secondaryInk = deepenForLightCanvas(secondaryAccent)
                BackdropThemePalette(
                    themePack = themePack,
                    primaryDrawColor = primaryInk,
                    secondaryDrawColor = secondaryInk,
                    highlightColor = LIGHT_INK_ANCHOR,
                    washMultiplier = 0.58f,
                    elementIntensity = 1.50f
                )
            }
        }

        private fun deepenForLightCanvas(color: Color): Color {
            val lum = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
            val factor = when {
                lum > 0.72f -> 0.56f
                lum > 0.45f -> 0.42f
                else -> 0.24f
            }
            return lerp(color, LIGHT_INK_ANCHOR, factor)
        }
    }
}

/**
 * Reusable pre-allocated scratch buffers for zero-allocation 3D prism cube projection.
 */
internal class PrismCubeScratch {
    val vx = FloatArray(8)
    val vy = FloatArray(8)
    val vz = FloatArray(8)
    val px = FloatArray(8)
    val py = FloatArray(8)
}

private val CUBE_CORNERS_X = floatArrayOf(-1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f)
private val CUBE_CORNERS_Y = floatArrayOf(-1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f)
private val CUBE_CORNERS_Z = floatArrayOf(-1f, -1f, -1f, -1f, 1f, 1f, 1f, 1f)
private val CUBE_EDGES = intArrayOf(
    0, 1, 1, 2, 2, 3, 3, 0,
    4, 5, 5, 6, 6, 7, 7, 4,
    0, 4, 1, 5, 2, 6, 3, 7
)

/**
 * 1. Monolith Towers — PS2-inspired translucent isometric 3D glass pillars breathing gently in depth.
 */
internal fun DrawScope.drawMonolithTowers(
    phase: Float,
    primaryColor: Color,
    secondaryColor: Color,
    highlightColor: Color,
    isLight: Boolean,
    safeScale: Float,
    reusablePath: Path
) {
    val w = size.width
    val h = size.height
    val twoPi = (2.0 * PI).toFloat()
    val count = 14
    val baseFillAlpha = (if (isLight) 0.22f else 0.12f) * safeScale
    val strokeW = 1.dp.toPx()

    for (i in 0 until count) {
        val depth = (i.toFloat() / (count - 1).coerceAtLeast(1)) // 0 = far, 1 = near
        val seed = (i + 1) * 0.371f
        val sway = sin(phase * twoPi * (0.6f + depth * 0.25f) + seed * 5f) * 0.018f
        val cx = w * ((0.08f + ((i * 0.197f + 0.11f) % 0.84f)) + sway)
        val pillarW = w * (0.026f + depth * 0.024f)
        val halfW = pillarW * 0.5f
        val isoH = pillarW * 0.32f
        val breathe = 0.5f + 0.5f * sin(phase * twoPi * (0.9f + (i % 3) * 0.2f) + seed * 6f)
        val pillarH = h * (0.18f + (i % 4) * 0.085f + depth * 0.16f + breathe * 0.06f)
        val baseY = h * (0.96f - (1f - depth) * 0.10f)
        val topY = baseY - pillarH
        val baseColor = if (i % 3 == 0) secondaryColor else primaryColor
        val alpha = (baseFillAlpha * (0.55f + depth * 0.55f)).coerceIn(0.05f, if (isLight) 0.38f else 0.26f)

        // Left shaded wall
        reusablePath.reset()
        reusablePath.moveTo(cx - halfW, topY)
        reusablePath.lineTo(cx, topY + isoH)
        reusablePath.lineTo(cx, baseY + isoH)
        reusablePath.lineTo(cx - halfW, baseY)
        reusablePath.close()
        drawPath(
            path = reusablePath,
            color = baseColor.copy(alpha = alpha * (if (isLight) 1.05f else 0.72f))
        )

        // Right deeper wall
        reusablePath.reset()
        reusablePath.moveTo(cx, topY + isoH)
        reusablePath.lineTo(cx + halfW, topY)
        reusablePath.lineTo(cx + halfW, baseY)
        reusablePath.lineTo(cx, baseY + isoH)
        reusablePath.close()
        drawPath(
            path = reusablePath,
            color = baseColor.copy(alpha = alpha * (if (isLight) 0.78f else 0.42f))
        )

        // Illuminated top diamond face
        reusablePath.reset()
        reusablePath.moveTo(cx, topY - isoH)
        reusablePath.lineTo(cx + halfW, topY)
        reusablePath.lineTo(cx, topY + isoH)
        reusablePath.lineTo(cx - halfW, topY)
        reusablePath.close()
        drawPath(
            path = reusablePath,
            color = lerp(baseColor, highlightColor, if (isLight) 0.28f else 0.42f).copy(
                alpha = (alpha * 1.45f).coerceAtMost(if (isLight) 0.42f else 0.32f)
            )
        )
        drawPath(
            path = reusablePath,
            color = highlightColor.copy(alpha = (alpha * 1.25f).coerceAtMost(if (isLight) 0.40f else 0.28f)),
            style = Stroke(width = strokeW, join = StrokeJoin.Round)
        )
    }
}

/**
 * 2. Liquid Mesh — PS4/modern OS silky multi-hue organic plasma ribbons and drifting gradient swells.
 */
internal fun DrawScope.drawLiquidMesh(
    phase: Float,
    primaryColor: Color,
    secondaryColor: Color,
    orbPrimaryUnitBrush: Brush,
    orbSecondaryUnitBrush: Brush,
    isLight: Boolean,
    safeScale: Float,
    reusablePath: Path
) {
    val w = size.width
    val h = size.height
    val twoPi = (2.0 * PI).toFloat()
    val minDim = minOf(w, h)

    // 3 counter-drifting unit radial plasma swells (zero per-frame Brush allocations)
    val swellAlpha = (if (isLight) 0.32f else 0.22f) * safeScale
    for (i in 0 until 3) {
        val ang = phase * twoPi * (0.7f + i * 0.2f) + i * 2.09f
        val cx = w * (0.28f + i * 0.22f + cos(ang) * 0.12f)
        val cy = h * (0.35f + (i % 2) * 0.28f + sin(ang * 0.8f) * 0.14f)
        val radius = minDim * (0.52f + i * 0.08f)
        withTransform({
            translate(left = cx, top = cy)
            scale(scaleX = radius, scaleY = radius, pivot = Offset.Zero)
        }) {
            drawCircle(
                brush = if (i % 2 == 0) orbPrimaryUnitBrush else orbSecondaryUnitBrush,
                radius = 1f,
                center = Offset.Zero,
                alpha = swellAlpha.coerceAtMost(if (isLight) 0.44f else 0.32f)
            )
        }
    }

    // 5 smooth filled organic plasma wave bands
    val bands = 5
    val steps = 20
    for (b in 0 until bands) {
        val baseY = h * (0.18f + b * 0.15f)
        val thickness = h * (0.10f + (b % 2) * 0.045f)
        val shift = phase * twoPi * (0.9f + b * 0.14f) + b * 1.15f
        reusablePath.reset()
        for (s in 0..steps) {
            val xf = s.toFloat() / steps
            val x = xf * w
            val yTop = baseY +
                sin(xf * twoPi * 1.1f + shift) * h * 0.055f +
                cos(xf * twoPi * 0.55f - shift * 0.6f) * h * 0.032f
            if (s == 0) reusablePath.moveTo(x, yTop) else reusablePath.lineTo(x, yTop)
        }
        for (s in steps downTo 0) {
            val xf = s.toFloat() / steps
            val x = xf * w
            val yBot = baseY + thickness +
                sin(xf * twoPi * 0.9f - shift * 0.75f + 0.8f) * h * 0.048f
            reusablePath.lineTo(x, yBot)
        }
        reusablePath.close()
        val mix = b.toFloat() / (bands - 1).coerceAtLeast(1)
        val bandColor = lerp(primaryColor, secondaryColor, mix)
        drawPath(
            path = reusablePath,
            color = bandColor.copy(alpha = ((if (isLight) 0.19f else 0.10f) * safeScale).coerceAtMost(if (isLight) 0.30f else 0.20f))
        )
    }
}

/**
 * 3. Sonic Ripple Rings — Dual off-center harmonic emitters radiating concentric pulse rings.
 */
internal fun DrawScope.drawSonicRippleRings(
    phase: Float,
    primaryColor: Color,
    secondaryColor: Color,
    highlightColor: Color,
    safeScale: Float
) {
    val w = size.width
    val h = size.height
    val maxR = maxOf(w, h) * 0.72f
    val emitters = 2
    val ringsPerEmitter = 6
    val twoPi = (2.0 * PI).toFloat()

    for (e in 0 until emitters) {
        val drift = phase * twoPi * (if (e == 0) 0.5f else -0.4f)
        val cx = w * (if (e == 0) 0.28f else 0.74f) + cos(drift) * w * 0.04f
        val cy = h * (if (e == 0) 0.58f else 0.38f) + sin(drift) * h * 0.05f
        val color = if (e == 0) primaryColor else secondaryColor

        // Faint emitter core dot
        drawCircle(
            color = highlightColor.copy(alpha = (0.18f * safeScale).coerceAtMost(0.28f)),
            radius = 3.5.dp.toPx(),
            center = Offset(cx, cy)
        )

        for (r in 0 until ringsPerEmitter) {
            val t = ((phase * 1.4f + r.toFloat() / ringsPerEmitter + e * 0.25f) % 1f)
            val radius = (12.dp.toPx() + t * maxR)
            val fade = sin(t * PI.toFloat()).coerceIn(0f, 1f)
            val strokePx = ((2.4f - t * 1.6f).coerceAtLeast(0.8f)).dp.toPx()
            drawCircle(
                color = color.copy(alpha = (0.24f * fade * safeScale).coerceAtMost(0.36f)),
                radius = radius,
                center = Offset(cx, cy),
                style = Stroke(width = strokePx)
            )
        }
    }
}

/**
 * 4. Prism Cubes — GameCube-inspired slow-tumbling translucent 3D wireframe & glass cubes.
 */
internal fun DrawScope.drawPrismCubes(
    phase: Float,
    primaryColor: Color,
    secondaryColor: Color,
    highlightColor: Color,
    particleScale: Float,
    safeScale: Float,
    reusablePath: Path,
    scratch: PrismCubeScratch
) {
    val w = size.width
    val h = size.height
    val twoPi = (2.0 * PI).toFloat()
    val count = (10f * particleScale).toInt().coerceIn(5, 10)
    val baseStroke = 1.25.dp.toPx()

    for (i in 0 until count) {
        val seed = (i + 1) * 0.431f
        val cx = ((seed * 2.7f + sin(phase * twoPi + i * 1.3f) * 0.055f + 1f) % 1f) * w
        val cy = ((seed * 3.9f - phase * (0.06f + (i % 3) * 0.025f) + 2f) % 1f) * h
        val halfSize = (18f + (i % 4) * 10f).dp.toPx()
        val rx = phase * twoPi * (0.85f + (i % 3) * 0.25f) + i * 0.9f
        val ry = phase * twoPi * (1.0f + (i % 2) * 0.35f) + i * 1.4f
        val cosX = cos(rx)
        val sinX = sin(rx)
        val cosY = cos(ry)
        val sinY = sin(ry)

        for (v in 0 until 8) {
            val ox = CUBE_CORNERS_X[v] * halfSize
            val oy = CUBE_CORNERS_Y[v] * halfSize
            val oz = CUBE_CORNERS_Z[v] * halfSize
            // Rotate Y then X
            val tx = ox * cosY + oz * sinY
            val tz1 = -ox * sinY + oz * cosY
            val ty = oy * cosX - tz1 * sinX
            val tz = oy * sinX + tz1 * cosX
            val persp = (halfSize * 4.2f) / (halfSize * 4.2f - tz).coerceAtLeast(halfSize)
            scratch.vx[v] = tx
            scratch.vy[v] = ty
            scratch.vz[v] = tz
            scratch.px[v] = cx + tx * persp
            scratch.py[v] = cy + ty * persp
        }

        val tint = if (i % 2 == 0) primaryColor else secondaryColor
        val fillAlpha = (0.06f * safeScale).coerceAtMost(0.11f)
        val edgeAlpha = (0.24f * safeScale).coerceAtMost(0.36f)

        // Subtle front translucent face fill (indices 4..7)
        reusablePath.reset()
        reusablePath.moveTo(scratch.px[4], scratch.py[4])
        reusablePath.lineTo(scratch.px[5], scratch.py[5])
        reusablePath.lineTo(scratch.px[6], scratch.py[6])
        reusablePath.lineTo(scratch.px[7], scratch.py[7])
        reusablePath.close()
        drawPath(path = reusablePath, color = tint.copy(alpha = fillAlpha))

        // Crisp 12-edge wireframe cube
        var e = 0
        while (e < CUBE_EDGES.size) {
            val a = CUBE_EDGES[e]
            val b = CUBE_EDGES[e + 1]
            val depthBright = ((scratch.vz[a] + scratch.vz[b]) * 0.5f / (halfSize * 1.4f)).coerceIn(-0.4f, 0.6f)
            val edgeColor = if (depthBright > 0.25f) lerp(tint, highlightColor, 0.28f) else tint
            drawLine(
                color = edgeColor.copy(alpha = (edgeAlpha * (0.72f + depthBright * 0.45f)).coerceIn(0.08f, 0.42f)),
                start = Offset(scratch.px[a], scratch.py[a]),
                end = Offset(scratch.px[b], scratch.py[b]),
                strokeWidth = baseStroke,
                cap = StrokeCap.Round
            )
            e += 2
        }
    }
}

/**
 * 5. Retro Pixel Cascade — Subtle 8-bit/16-bit drifting pixel tiles with trailing echo blocks and `+` glints.
 */
internal fun DrawScope.drawRetroPixelCascade(
    phase: Float,
    primaryColor: Color,
    secondaryColor: Color,
    highlightColor: Color,
    particleScale: Float,
    safeScale: Float
) {
    val w = size.width
    val h = size.height
    val cell = 18.dp.toPx()
    val cols = (w / cell).toInt().coerceIn(8, 56)
    val tileCount = (18f * particleScale).toInt().coerceIn(8, 18)
    val gap = 2.5.dp.toPx()
    val tileDrawSize = (cell - gap).coerceAtLeast(4f)
    val twoPi = (2.0 * PI).toFloat()

    for (i in 0 until tileCount) {
        val col = ((i * 7 + 3) % cols)
        val x = col * cell + gap * 0.5f
        val speed = 0.35f + (i % 4) * 0.14f
        val yHead = ((phase * speed + i * 0.217f) % 1.25f) * h - h * 0.12f
        val snappedY = (yHead / cell).toInt() * cell
        val baseColor = when {
            i % 3 == 0 -> secondaryColor
            i % 5 == 0 -> highlightColor
            else -> primaryColor
        }
        for (trail in 0 until 4) {
            val ty = snappedY - trail * cell
            if (ty < -cell || ty > h) continue
            val tAlpha = ((0.22f - trail * 0.05f) * safeScale).coerceIn(0.03f, 0.28f)
            drawRect(
                color = baseColor.copy(alpha = tAlpha),
                topLeft = Offset(x, ty),
                size = Size(tileDrawSize, tileDrawSize)
            )
        }
    }

    // Soft twinkling 4-point `+` arcade pixel glints
    for (g in 0 until 8) {
        val seed = (g + 1) * 0.313f
        val gx = (((seed * 5.7f) % 0.9f) + 0.05f) * w
        val gy = (((seed * 3.9f) % 0.85f) + 0.07f) * h
        val twinkle = abs(sin(phase * twoPi * (1.2f + (g % 3) * 0.4f) + g * 1.9f))
        val arm = (4f + (g % 2) * 2.5f).dp.toPx() * (0.5f + twinkle * 0.5f)
        val stroke = 1.6.dp.toPx()
        val gColor = highlightColor.copy(alpha = (0.28f * twinkle * safeScale).coerceAtMost(0.38f))
        drawLine(gColor, Offset(gx - arm, gy), Offset(gx + arm, gy), strokeWidth = stroke, cap = StrokeCap.Square)
        drawLine(gColor, Offset(gx, gy - arm), Offset(gx, gy + arm), strokeWidth = stroke, cap = StrokeCap.Square)
    }
}

/**
 * 6. Topographic Contours — Sleek handheld cyber-deck shifting elevation contour loops around dual peaks.
 */
internal fun DrawScope.drawTopographicContours(
    phase: Float,
    primaryColor: Color,
    secondaryColor: Color,
    safeScale: Float,
    reusablePath: Path
) {
    val w = size.width
    val h = size.height
    val twoPi = (2.0 * PI).toFloat()
    val strokeW = 1.15.dp.toPx()
    val segments = 32
    val peak1X = w * (0.30f + cos(phase * twoPi) * 0.03f)
    val peak1Y = h * (0.44f + sin(phase * twoPi) * 0.025f)
    val peak2X = w * (0.72f - cos(phase * twoPi * 0.8f) * 0.035f)
    val peak2Y = h * (0.60f + sin(phase * twoPi * 0.9f) * 0.03f)

    // 5 loops around peak 1 + 4 loops around peak 2 = 9 elevation contours
    for (p in 0 until 2) {
        val cx = if (p == 0) peak1X else peak2X
        val cy = if (p == 0) peak1Y else peak2Y
        val loopCount = if (p == 0) 5 else 4
        val color = if (p == 0) primaryColor else secondaryColor
        val baseR = minOf(w, h) * (if (p == 0) 0.14f else 0.12f)
        val stepR = minOf(w, h) * 0.088f

        for (l in 0 until loopCount) {
            val radius = baseR + l * stepR + sin(phase * twoPi + l * 0.7f + p * 1.4f) * minOf(w, h) * 0.012f
            reusablePath.reset()
            for (s in 0..segments) {
                val theta = (s.toFloat() / segments) * twoPi
                val warp = 1f +
                    0.18f * sin(theta * 2f + phase * twoPi + l * 0.55f + p * 1.2f) +
                    0.10f * cos(theta * 3f - phase * twoPi * 0.75f + l * 0.8f) +
                    0.05f * sin(theta * 5f + l)
                val x = cx + cos(theta) * radius * warp * 1.18f
                val y = cy + sin(theta) * radius * warp * 0.86f
                if (s == 0) reusablePath.moveTo(x, y) else reusablePath.lineTo(x, y)
            }
            reusablePath.close()
            val alpha = ((0.24f - l * 0.032f) * safeScale).coerceIn(0.06f, 0.30f)
            drawPath(
                path = reusablePath,
                color = color.copy(alpha = alpha),
                style = Stroke(width = strokeW, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Normalized screen-space coordinates `(0..1)` for the two slow-drifting background spotlights.
 */
data class DualSpotlightPositions(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float
)

/**
 * Pure-Kotlin harmonic trajectory shared between the moving background Dual Spotlights and
 * the 3D carousel's live directional shadow lean so both stay synchronized at 60/120 FPS.
 */
object DualSpotlightTrajectory {
    const val CYCLE_DURATION_MS = 10_000L
    const val STATIC_PHASE = 0.24f

    fun phaseForUptimeMs(uptimeMs: Long): Float =
        ((uptimeMs % CYCLE_DURATION_MS).coerceAtLeast(0L).toFloat() / CYCLE_DURATION_MS.toFloat())

    fun sample(phase: Float): DualSpotlightPositions {
        val p = ((phase % 1f) + 1f) % 1f
        val twoPi = (2.0 * PI).toFloat()
        val x1 = (0.21f + 0.13f * cos(twoPi * p) + 0.025f * sin(twoPi * 2f * p)).coerceIn(0.05f, 0.37f)
        val y1 = (0.42f + 0.25f * sin(twoPi * p + 0.6f)).coerceIn(0.12f, 0.74f)
        val x2 = (0.79f + 0.13f * cos(twoPi * p + PI.toFloat()) - 0.025f * sin(twoPi * 2f * p)).coerceIn(0.63f, 0.95f)
        val y2 = (0.58f + 0.25f * cos(twoPi * p + 0.4f)).coerceIn(0.26f, 0.88f)
        return DualSpotlightPositions(x1 = x1, y1 = y1, x2 = x2, y2 = y2)
    }
}

/**
 * Draws two soft dim Gaussian pools of light drifting smoothly across a clean theme canvas
 * with zero per-frame allocations (reusing pre-cached unit radial brushes).
 */
internal fun DrawScope.drawDualSpotlights(
    phase: Float,
    spot1UnitBrush: Brush,
    spot2UnitBrush: Brush,
    isOled: Boolean,
    isLight: Boolean,
    safeScale: Float
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val pos = DualSpotlightTrajectory.sample(phase)
    val twoPi = (2.0 * PI).toFloat()
    val breath = 0.5f + 0.5f * sin(phase * twoPi)
    val maxDim = maxOf(w, h)
    val r1 = maxDim * (0.48f + 0.035f * breath)
    val r2 = maxDim * (0.42f + 0.035f * (1f - breath))
    val alpha1 = (when {
        isOled -> 0.27f
        isLight -> 0.44f
        else -> 0.34f
    } * safeScale).coerceIn(0.14f, if (isLight) 0.56f else 0.42f)
    val alpha2 = (when {
        isOled -> 0.21f
        isLight -> 0.36f
        else -> 0.26f
    } * safeScale).coerceIn(0.11f, if (isLight) 0.48f else 0.34f)

    withTransform({
        translate(left = w * pos.x1, top = h * pos.y1)
        scale(scaleX = r1, scaleY = r1, pivot = Offset.Zero)
    }) {
        drawCircle(
            brush = spot1UnitBrush,
            radius = 1f,
            center = Offset.Zero,
            alpha = alpha1
        )
    }
    withTransform({
        translate(left = w * pos.x2, top = h * pos.y2)
        scale(scaleX = r2, scaleY = r2, pivot = Offset.Zero)
    }) {
        drawCircle(
            brush = spot2UnitBrush,
            radius = 1f,
            center = Offset.Zero,
            alpha = alpha2
        )
    }
}

