package com.kvn92.arcds.ui.components

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Pure-Kotlin snapshot of realistic lighting intensities and positions for one 3D card face.
 * Free of Android/Compose runtime dependencies so JVM unit tests run directly.
 */
@Immutable
data class CardLightSample(
    val spotlightCenterX: Float,
    val spotlightCenterY: Float,
    val spotlightAlpha: Float,
    val sheenPosition: Float,
    val sheenAlpha: Float,
    val rimEdgeAlpha: Float,
    val creaseShadeAlpha: Float,
    val tiltSign: Float
)

/**
 * Pure-Kotlin math for scroll-synced spotlights, angle-responsive specular sheen, rim highlights,
 * capped ambient crease shading, and integer-only visible window culling.
 */
object CardSurfaceLightingMath {
    const val MAX_CREASE_SHADE_ALPHA = 0.34f
    const val MAX_TILT_REFERENCE_DEG = 65f

    fun sampleFor(
        offset: Float,
        tiltAngleDeg: Float,
        isHorizontal: Boolean,
        isLightTheme: Boolean,
        reduceMotion: Boolean = false
    ): CardLightSample {
        val absOffset = abs(offset)
        val focusRaw = (1f - (absOffset / 1.25f)).coerceIn(0f, 1f)
        val focus = focusRaw * focusRaw * (3f - 2f * focusRaw)

        val nearFade = (1f - ((absOffset - 1.25f).coerceAtLeast(0f) / 1.25f)).coerceIn(0f, 1f)
        val peakSpot = if (isLightTheme) 0.17f else 0.24f
        val baseWingSpot = if (absOffset >= 2.5f) 0f else 0.02f * nearFade
        val spotlightAlpha = (peakSpot * focus + baseWingSpot * (1f - focus)).coerceIn(0f, 0.30f)

        val spotCenterX: Float
        val spotCenterY: Float
        if (reduceMotion) {
            spotCenterX = 0.50f
            spotCenterY = 0.32f
        } else if (isHorizontal) {
            spotCenterX = (0.50f - offset.coerceIn(-1.2f, 1.2f) * 0.24f).coerceIn(0.18f, 0.82f)
            spotCenterY = 0.28f
        } else {
            spotCenterX = 0.46f
            spotCenterY = (0.44f - offset.coerceIn(-1.2f, 1.2f) * 0.24f).coerceIn(0.16f, 0.84f)
        }

        val normTilt = (abs(tiltAngleDeg) / MAX_TILT_REFERENCE_DEG).coerceIn(0f, 1f)
        val signedTilt = (tiltAngleDeg / MAX_TILT_REFERENCE_DEG).coerceIn(-1f, 1f)
        val wingFade = (1f - ((absOffset - 1f).coerceAtLeast(0f) / 4.2f)).coerceIn(0.18f, 1f)

        val sheenPosition = if (reduceMotion) {
            0.36f
        } else {
            (0.50f - offset.coerceIn(-2.5f, 2.5f) * 0.16f + signedTilt * 0.14f).coerceIn(0.12f, 0.88f)
        }
        val sheenScale = if (isLightTheme) 0.85f else 1f
        val sheenAlpha = ((0.05f * focus + 0.14f * normTilt) * wingFade * sheenScale).coerceIn(0f, 0.22f)

        val rimScale = if (isLightTheme) 0.80f else 1f
        val rimEdgeAlpha = ((0.14f + 0.18f * focus + 0.08f * normTilt) * wingFade * rimScale).coerceIn(0f, 0.34f)

        val creaseShadeAlpha = ((0.08f + 0.24f * normTilt) * (0.55f + 0.45f * (1f - focus)))
            .coerceIn(0f, MAX_CREASE_SHADE_ALPHA)

        val tiltSign = when {
            absOffset < 0.001f -> 0f
            offset < 0f -> -1f
            else -> 1f
        }

        return CardLightSample(
            spotlightCenterX = spotCenterX,
            spotlightCenterY = spotCenterY,
            spotlightAlpha = spotlightAlpha,
            sheenPosition = sheenPosition,
            sheenAlpha = sheenAlpha,
            rimEdgeAlpha = rimEdgeAlpha,
            creaseShadeAlpha = creaseShadeAlpha,
            tiltSign = tiltSign
        )
    }

    /**
     * Pure integer-window index generator so Compose `derivedStateOf` only invalidates when
     * crossing a `.5` center midpoint instead of every animation frame.
     */
    fun visibleWindowIndices(
        centerIndex: Int,
        count: Int,
        halfWindow: Int,
        infiniteLoop: Boolean
    ): List<Int> {
        if (count <= 0) return emptyList()
        val safeHalf = halfWindow.coerceAtLeast(0)
        if (!infiniteLoop) {
            val safeCenter = centerIndex.coerceIn(0, count - 1)
            val start = (safeCenter - safeHalf).coerceAtLeast(0)
            val end = (safeCenter + safeHalf).coerceAtMost(count - 1)
            val out = ArrayList<Int>(end - start + 1)
            for (i in start..end) out += i
            return out
        }
        if (count <= safeHalf * 2 + 1) {
            val out = ArrayList<Int>(count)
            for (i in 0 until count) out += i
            return out
        }
        val wrappedCenter = VerticalCarouselMath.wrapIndex(centerIndex, count)
        val seen = LinkedHashSet<Int>(safeHalf * 2 + 1)
        for (delta in -safeHalf..safeHalf) {
            seen.add(VerticalCarouselMath.wrapIndex(wrappedCenter + delta, count))
        }
        return seen.toList()
    }

    /**
     * Computes signed offset relative to [visualPosition] matching the stage's wrap mode.
     */
    fun offsetForIndex(
        index: Int,
        visualPosition: Float,
        count: Int,
        infiniteLoop: Boolean
    ): Float = if (infiniteLoop) {
        VerticalCarouselMath.shortestCircularOffset(index, visualPosition, count)
    } else {
        index.toFloat() - visualPosition
    }
}

private const val CARD_SURFACE_LIGHTING_AGSL = """
    uniform float2 uSize;
    uniform float2 uSpotCenter;
    uniform float uSpotAlpha;
    uniform float uSheenPos;
    uniform float uSheenAlpha;
    uniform float uTiltSign;
    uniform float uCreaseAlpha;
    uniform float uShadeAlpha;
    uniform float uIsHorizontal;
    uniform float uIsLight;
    uniform float3 uAccent;
    uniform float3 uDimColor;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float2 uv = fragCoord / uSize;

        // 1. Elliptical studio radial spotlight directly across the card face
        float2 sd = (uv - uSpotCenter) * float2(1.08, 1.32);
        float spotDist2 = dot(sd, sd);
        float spot = exp(-spotDist2 * 3.1) * uSpotAlpha;

        // 2. Angle-responsive directional specular sheen ribbon
        float sheenCoord = uIsHorizontal > 0.5
            ? (uv.x * 0.86 + uv.y * 0.24)
            : (uv.y * 0.86 + uv.x * 0.24);
        float d = sheenCoord - uSheenPos;
        float sheenCore = exp(-d * d * 22.0);
        float sheenSoft = exp(-d * d * 4.5);
        float sheen = (sheenCore * 0.68 + sheenSoft * 0.32) * uSheenAlpha;

        // 3. Natural ambient crease darkening on receding angled-away side + subtle bottom lip
        float axisCoord = uIsHorizontal > 0.5 ? uv.x : uv.y;
        float sideGrad = 0.0;
        if (uTiltSign < -0.01) {
            sideGrad = smoothstep(0.28, 1.0, axisCoord);
        } else if (uTiltSign > 0.01) {
            sideGrad = smoothstep(0.72, 0.0, axisCoord);
        }
        float bottomLip = smoothstep(0.78, 1.0, uv.y) * 0.28;
        float crease = clamp((sideGrad * 0.88 + bottomLip) * uCreaseAlpha, 0.0, 0.34);

        // Unified premultiplied SrcOver composite: bright highlight over dark crease + depth scrim
        float darkAlpha = clamp(uShadeAlpha + crease * (1.0 - uShadeAlpha * 0.45), 0.0, 0.92);
        float lightScale = uIsLight > 0.5 ? 0.88 : 1.0;
        float lightAlpha = clamp((spot + sheen) * lightScale, 0.0, 0.42);
        float3 lightCol = mix(float3(1.0), uAccent, 0.16);
        float3 darkCol = uDimColor;

        float3 outRgb = lightCol * lightAlpha + darkCol * darkAlpha * (1.0 - lightAlpha);
        float outA = lightAlpha + darkAlpha * (1.0 - lightAlpha);
        return half4(half3(outRgb), half(outA));
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AgslCardLightingBackend(
    accent: Color,
    isLightTheme: Boolean
) {
    private val shader = RuntimeShader(CARD_SURFACE_LIGHTING_AGSL)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accentR = accent.red
    private val accentG = accent.green
    private val accentB = accent.blue
    private val isLightFlag = if (isLightTheme) 1f else 0f

    fun draw(
        scope: DrawScope,
        sample: CardLightSample,
        shadeAlpha: Float,
        isHorizontal: Boolean,
        dimColor: Color
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 1f || h < 1f) return
        shader.setFloatUniform("uSize", w, h)
        shader.setFloatUniform("uSpotCenter", sample.spotlightCenterX, sample.spotlightCenterY)
        shader.setFloatUniform("uSpotAlpha", sample.spotlightAlpha)
        shader.setFloatUniform("uSheenPos", sample.sheenPosition)
        shader.setFloatUniform("uSheenAlpha", sample.sheenAlpha)
        shader.setFloatUniform("uTiltSign", sample.tiltSign)
        shader.setFloatUniform("uCreaseAlpha", sample.creaseShadeAlpha)
        shader.setFloatUniform("uShadeAlpha", shadeAlpha.coerceIn(0f, 0.92f))
        shader.setFloatUniform("uIsHorizontal", if (isHorizontal) 1f else 0f)
        shader.setFloatUniform("uIsLight", isLightFlag)
        shader.setFloatUniform("uAccent", accentR, accentG, accentB)
        shader.setFloatUniform("uDimColor", dimColor.red, dimColor.green, dimColor.blue)
        paint.shader = shader
        scope.drawContext.canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
    }
}

/**
 * Reusable per-card lighting & bevel renderer with zero per-frame allocations.
 * Uses a single-pass AGSL `RuntimeShader` on Android 13+ (API 33+) and pre-allocated unit-space
 * `Brush` transforms on Android 10–12 or if shader compilation fails.
 */
@Immutable
class CardSurfaceLightingRenderer internal constructor(
    private val accent: Color,
    private val isLightTheme: Boolean,
    private val bevelStrokePx: Float,
    private val accentStrokePx: Float,
    private val rimLineStrokePx: Float,
    private val agslBackend: Any?
) {
    private val spotColor = lerp(Color.White, accent, 0.16f)
    private val unitSpotlightBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to spotColor,
            0.52f to spotColor.copy(alpha = 0.35f),
            1.0f to Color.Transparent
        ),
        center = Offset.Zero,
        radius = 1f
    )
    private val unitSheenBrushHorizontal = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.40f to Color.White.copy(alpha = 0.24f),
            0.50f to Color.White,
            0.60f to Color.White.copy(alpha = 0.24f),
            1.00f to Color.Transparent
        ),
        start = Offset(-0.48f, -0.18f),
        end = Offset(0.48f, 0.18f)
    )
    private val unitSheenBrushVertical = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.40f to Color.White.copy(alpha = 0.24f),
            0.50f to Color.White,
            0.60f to Color.White.copy(alpha = 0.24f),
            1.00f to Color.Transparent
        ),
        start = Offset(-0.18f, -0.48f),
        end = Offset(0.18f, 0.48f)
    )
    private val leftToRightCreaseBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.28f to Color.Transparent,
            1.00f to Color.Black
        ),
        startX = 0f,
        endX = 1f
    )
    private val rightToLeftCreaseBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to Color.Black,
            0.72f to Color.Transparent,
            1.00f to Color.Transparent
        ),
        startX = 0f,
        endX = 1f
    )
    private val topToBottomCreaseBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.28f to Color.Transparent,
            1.00f to Color.Black
        ),
        startY = 0f,
        endY = 1f
    )
    private val bottomToTopCreaseBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Black,
            0.72f to Color.Transparent,
            1.00f to Color.Transparent
        ),
        startY = 0f,
        endY = 1f
    )
    private val bottomLipCreaseBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.78f to Color.Transparent,
            1.00f to Color.Black
        ),
        startY = 0f,
        endY = 1f
    )
    private val bevelStroke = Stroke(width = bevelStrokePx)
    private val accentStroke = Stroke(width = accentStrokePx)
    private val animatedBorderStrokes = Array(6) { idx ->
        val dpVal = 1.0f + idx * 0.25f
        Stroke(width = (dpVal * (bevelStrokePx / 1.0f)).coerceAtLeast(1f))
    }
    private val rimHighlightColor = lerp(Color.White, accent, 0.22f)
    private val lightRimTint = lerp(Color.White, accent, 0.14f)

    fun drawSurfaceLighting(
        scope: DrawScope,
        sample: CardLightSample,
        shadeAlpha: Float,
        isHorizontal: Boolean,
        dimColor: Color = Color.Black
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 1f || h < 1f) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslBackend is AgslCardLightingBackend) {
            agslBackend.draw(scope, sample, shadeAlpha, isHorizontal, dimColor)
            return
        }

        // Zero-allocation gradient fallback (API 29–32)
        if (sample.creaseShadeAlpha > 0.005f) {
            val creaseBrush = when {
                isHorizontal && sample.tiltSign < -0.01f -> leftToRightCreaseBrush
                isHorizontal && sample.tiltSign > 0.01f -> rightToLeftCreaseBrush
                !isHorizontal && sample.tiltSign < -0.01f -> topToBottomCreaseBrush
                !isHorizontal && sample.tiltSign > 0.01f -> bottomToTopCreaseBrush
                else -> null
            }
            if (creaseBrush != null) {
                scope.withTransform({ scale(scaleX = w, scaleY = h, pivot = Offset.Zero) }) {
                    drawRect(
                        brush = creaseBrush,
                        size = Size(1f, 1f),
                        alpha = (sample.creaseShadeAlpha * 0.88f).coerceIn(0f, CardSurfaceLightingMath.MAX_CREASE_SHADE_ALPHA)
                    )
                }
            }
            scope.withTransform({ scale(scaleX = w, scaleY = h, pivot = Offset.Zero) }) {
                drawRect(
                    brush = bottomLipCreaseBrush,
                    size = Size(1f, 1f),
                    alpha = (sample.creaseShadeAlpha * 0.28f).coerceIn(0f, 0.12f)
                )
            }
        }

        val clampedShade = shadeAlpha.coerceIn(0f, 0.92f)
        if (clampedShade > 0.005f) {
            scope.drawRect(color = dimColor.copy(alpha = clampedShade))
        }

        val lightScale = if (isLightTheme) 0.88f else 1f
        if (sample.spotlightAlpha > 0.005f) {
            val rx = (w * 0.86f).coerceAtLeast(1f)
            val ry = (h * 0.72f).coerceAtLeast(1f)
            scope.withTransform({
                translate(left = w * sample.spotlightCenterX, top = h * sample.spotlightCenterY)
                scale(scaleX = rx, scaleY = ry, pivot = Offset.Zero)
            }) {
                drawCircle(
                    brush = unitSpotlightBrush,
                    radius = 1f,
                    center = Offset.Zero,
                    alpha = (sample.spotlightAlpha * lightScale).coerceIn(0f, 0.30f)
                )
            }
        }

        if (sample.sheenAlpha > 0.005f) {
            val sx = if (isHorizontal) w * 1.15f else w * 1.6f
            val sy = if (isHorizontal) h * 1.6f else h * 1.15f
            val cx = if (isHorizontal) w * sample.sheenPosition else w * 0.5f
            val cy = if (isHorizontal) h * 0.5f else h * sample.sheenPosition
            scope.withTransform({
                translate(left = cx, top = cy)
                scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero)
            }) {
                drawRect(
                    brush = if (isHorizontal) unitSheenBrushHorizontal else unitSheenBrushVertical,
                    topLeft = Offset(-0.5f, -0.5f),
                    size = Size(1f, 1f),
                    alpha = (sample.sheenAlpha * lightScale).coerceIn(0f, 0.24f)
                )
            }
        }
    }

    fun drawCardBevelAndRim(
        scope: DrawScope,
        sample: CardLightSample,
        focusWeight: Float,
        cornerRadiusPx: Float,
        isHorizontal: Boolean
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 2f || h < 2f) return
        val cr = CornerRadius(cornerRadiusPx, cornerRadiusPx)
        val inset = bevelStrokePx * 0.5f

        // Crisp matte inner bevel contour
        val bevelAlpha = if (isLightTheme) 0.28f else 0.14f
        scope.drawRoundRect(
            color = (if (isLightTheme) Color.White else lightRimTint).copy(alpha = bevelAlpha + sample.rimEdgeAlpha * 0.22f),
            topLeft = Offset(inset, inset),
            size = Size(w - bevelStrokePx, h - bevelStrokePx),
            cornerRadius = cr,
            style = bevelStroke
        )

        // Subtle grounded bottom edge shadow lip
        val lipInset = cornerRadiusPx.coerceAtMost(w * 0.25f)
        scope.drawLine(
            color = Color.Black.copy(alpha = if (isLightTheme) 0.14f else 0.34f),
            start = Offset(lipInset, h - inset),
            end = Offset(w - lipInset, h - inset),
            strokeWidth = bevelStrokePx
        )

        // Angle-responsive specular rim highlight along the exposed light-catching edge
        if (sample.rimEdgeAlpha > 0.01f) {
            val rimCol = rimHighlightColor.copy(alpha = sample.rimEdgeAlpha)
            val rimOffset = rimLineStrokePx * 0.6f
            if (isHorizontal) {
                val edgeX = when {
                    sample.tiltSign < -0.01f -> rimOffset
                    sample.tiltSign > 0.01f -> w - rimOffset
                    else -> null
                }
                if (edgeX != null) {
                    val vPad = cornerRadiusPx.coerceAtMost(h * 0.22f)
                    scope.drawLine(
                        color = rimCol,
                        start = Offset(edgeX, vPad),
                        end = Offset(edgeX, h - vPad),
                        strokeWidth = rimLineStrokePx
                    )
                }
            } else {
                val edgeY = when {
                    sample.tiltSign < -0.01f -> rimOffset
                    sample.tiltSign > 0.01f -> h - rimOffset
                    else -> null
                }
                if (edgeY != null) {
                    val hPad = cornerRadiusPx.coerceAtMost(w * 0.22f)
                    scope.drawLine(
                        color = rimCol,
                        start = Offset(hPad, edgeY),
                        end = Offset(w - hPad, edgeY),
                        strokeWidth = rimLineStrokePx
                    )
                }
            }
            // Delicate top specular crest across center & tilted cards
            val topCrestAlpha = (sample.rimEdgeAlpha * (0.55f + 0.45f * focusWeight)).coerceIn(0f, 0.34f)
            scope.drawLine(
                color = Color.White.copy(alpha = topCrestAlpha),
                start = Offset(lipInset, rimOffset),
                end = Offset(w - lipInset, rimOffset),
                strokeWidth = rimLineStrokePx * 0.85f
            )
        }

        // Focused platform accent rim
        if (focusWeight > 0.05f) {
            val aInset = accentStrokePx * 0.5f
            scope.drawRoundRect(
                color = accent.copy(alpha = 0.92f * focusWeight.coerceIn(0f, 1f)),
                topLeft = Offset(aInset, aInset),
                size = Size(w - accentStrokePx, h - accentStrokePx),
                cornerRadius = cr,
                style = accentStroke
            )
        }
    }

    fun drawAnimatedBorderAndBevel(
        scope: DrawScope,
        sample: CardLightSample,
        cornerRadiusPx: Float,
        borderColor: Color,
        borderWidthPx: Float
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 2f || h < 2f) return
        val cr = CornerRadius(cornerRadiusPx, cornerRadiusPx)

        // Subtle top specular crest for cylinder row depth
        if (sample.rimEdgeAlpha > 0.01f) {
            val hPad = cornerRadiusPx.coerceAtMost(w * 0.2f)
            scope.drawLine(
                color = Color.White.copy(alpha = (sample.rimEdgeAlpha * 0.72f).coerceIn(0f, 0.26f)),
                start = Offset(hPad, borderWidthPx + 0.5f),
                end = Offset(w - hPad, borderWidthPx + 0.5f),
                strokeWidth = rimLineStrokePx * 0.85f
            )
        }

        val strokeBucket = (((focusWeightToDpStep(borderWidthPx, bevelStrokePx))).toInt()).coerceIn(0, animatedBorderStrokes.lastIndex)
        val cachedStroke = animatedBorderStrokes[strokeBucket]
        val wVal = cachedStroke.width
        val strokeInset = (wVal * 0.5f).coerceAtLeast(0.5f)
        scope.drawRoundRect(
            color = borderColor,
            topLeft = Offset(strokeInset, strokeInset),
            size = Size(w - wVal, h - wVal),
            cornerRadius = cr,
            style = cachedStroke
        )
    }

    private fun focusWeightToDpStep(borderWidthPx: Float, unitDpPx: Float): Float {
        if (unitDpPx <= 0.01f) return 0f
        val dpWidth = borderWidthPx / unitDpPx
        return ((dpWidth - 1.0f) / 0.25f)
    }
}

@Composable
fun rememberCardSurfaceLightingRenderer(
    accent: Color,
    isLightTheme: Boolean
): CardSurfaceLightingRenderer {
    val density = LocalDensity.current.density
    return remember(accent, isLightTheme, density) {
        val backend = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { AgslCardLightingBackend(accent = accent, isLightTheme = isLightTheme) }.getOrNull()
        } else {
            null
        }
        CardSurfaceLightingRenderer(
            accent = accent,
            isLightTheme = isLightTheme,
            bevelStrokePx = 1.dp.value * density,
            accentStrokePx = 1.5.dp.value * density,
            rimLineStrokePx = 1.25.dp.value * density,
            agslBackend = backend
        )
    }
}
