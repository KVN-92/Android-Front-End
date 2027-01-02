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
 * Pure-Kotlin snapshot of the 3-layer light-steered directional shadows for one 3D card:
 * 1. Directional floor/drop cast shadow (tight contact + diffused penumbra pushed away from light)
 * 2. Card-on-card overlap occlusion cast by overlapping inner neighbor cards onto tucked wings
 * 3. Directional 3D face & extruded spine/edge self-shadowing on surfaces angled away from light
 */
@Immutable
data class CardShadowSample(
    val shadowDirX: Float,
    val shadowDirY: Float,
    val castOffsetXFraction: Float,
    val castOffsetYFraction: Float,
    val contactShadowAlpha: Float,
    val castPenumbraAlpha: Float,
    val castSpreadScale: Float,
    val neighborOcclusionAlpha: Float,
    val neighborOcclusionWidthFraction: Float,
    val selfShadowAlpha: Float,
    val spineShadowBoost: Float
)

/**
 * Pure-Kotlin math for focused overhead spotlights, angle-responsive specular sheen, rim highlights,
 * 3-layer directional shadows, capped ambient crease shading, and integer-only visible window culling.
 */
object CardSurfaceLightingMath {
    const val MAX_CREASE_SHADE_ALPHA = 0.36f
    const val MAX_TILT_REFERENCE_DEG = 68f

    val WARM_STAGE_WHITE = Color(0xFFFFF4E6)
    const val STAGE_ACCENT_MIX_CARD_SPOT = 0.72f
    const val STAGE_ACCENT_MIX_SHEEN = 0.74f
    const val STAGE_ACCENT_MIX_BEAM = 0.64f
    const val STAGE_ACCENT_MIX_POOL = 0.68f
    const val STAGE_ACCENT_MIX_RIM = 0.68f

    // Balanced wider theatrical stage spotlight (~1.38x focused card width with smooth penumbra)
    const val STAGE_BEAM_TOP_HALF_FRAC = 0.32f
    const val STAGE_BEAM_BOTTOM_HALF_FRAC = 0.70f
    const val STAGE_POOL_RADIUS_X_FRAC = 0.74f
    const val STAGE_EDGE_INNER_STOP = 0.56f
    const val STAGE_EDGE_OUTER_STOP = 1.05f
    const val GRID_CONE_TOP_HALF_FRAC = 0.31f
    const val GRID_CONE_BOTTOM_HALF_FRAC = 0.68f
    const val GRID_POOL_RADIUS_X_FRAC = 0.70f

    fun computeStageLightTint(accent: Color, accentWeight: Float): Color =
        lerp(WARM_STAGE_WHITE, accent, accentWeight.coerceIn(0f, 1f))

    fun sampleFor(
        offset: Float,
        tiltAngleDeg: Float,
        isHorizontal: Boolean,
        isLightTheme: Boolean,
        reduceMotion: Boolean = false,
        focusSpotlightIntensity: Float = 1f,
        lightLeanX: Float = 0f,
        lightLeanY: Float = 0f
    ): CardLightSample {
        val absOffset = abs(offset)
        val focusRaw = (1f - (absOffset / 1.15f)).coerceIn(0f, 1f)
        val focus = focusRaw * focusRaw * (3f - 2f * focusRaw)

        // Hero-centered light cone with subtle inner-edge grazing spill into ±1
        val centerRaw = (1f - (absOffset / 0.92f)).coerceIn(0f, 1f)
        val centerFocus = centerRaw * centerRaw * (3f - 2f * centerRaw)

        val spotPower = if (isLightTheme) 0f else focusSpotlightIntensity.coerceIn(0f, 1f)
        val peakSpot = if (isLightTheme) 0f else 0.042f
        val spotlightAlpha = (peakSpot * centerFocus * spotPower).coerceIn(0f, 0.050f)

        val spotCenterX: Float
        val spotCenterY: Float
        if (reduceMotion) {
            spotCenterX = 0.50f
            spotCenterY = 0.08f
        } else if (isHorizontal) {
            val innerLean = offset.coerceIn(-1.0f, 1.0f) * -0.22f
            spotCenterX = (0.50f + innerLean - lightLeanX * 0.04f).coerceIn(0.18f, 0.82f)
            spotCenterY = (0.10f - lightLeanY * 0.02f).coerceIn(0.04f, 0.22f)
        } else {
            val innerLean = offset.coerceIn(-1.0f, 1.0f) * -0.20f
            spotCenterX = (0.50f - lightLeanX * 0.04f).coerceIn(0.28f, 0.72f)
            spotCenterY = (0.18f + innerLean - lightLeanY * 0.02f).coerceIn(0.06f, 0.86f)
        }

        val normTilt = (abs(tiltAngleDeg) / MAX_TILT_REFERENCE_DEG).coerceIn(0f, 1f)
        val signedTilt = (tiltAngleDeg / MAX_TILT_REFERENCE_DEG).coerceIn(-1f, 1f)

        val sheenPosition = if (reduceMotion) {
            0.36f
        } else {
            (0.50f - offset.coerceIn(-2.0f, 2.0f) * 0.14f + signedTilt * 0.14f).coerceIn(0.14f, 0.86f)
        }
        val sheenScale = if (isLightTheme) 0.75f else 1f
        // ~60% softer specular sheen so cards keep rich saturated artwork without chalky glare
        val sheenAlpha = (0.026f * centerFocus * spotPower * sheenScale)
            .coerceIn(0f, 0.032f)

        val rimScale = if (isLightTheme) 0.70f else 1f
        val rimEdgeAlpha = ((0.03f + 0.19f * centerFocus * spotPower) * rimScale)
            .coerceIn(0f, 0.26f)

        val creaseShadeAlpha = ((0.08f + 0.26f * normTilt) * (0.55f + 0.45f * (1f - focus)))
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
     * Computes 3-layer directional shadows steered downward and outward away from the center
     * overhead spotlight, blended with a subtle live lean away from the slow-drifting background
     * Dual Spotlights. Soft ambient depth persists while spinning and deepens sharply when stopped.
     */
    fun computeShadowSample(
        offset: Float,
        tiltAngleDeg: Float,
        isHorizontal: Boolean,
        focusSpotlightIntensity: Float,
        cardNormX: Float = 0.5f,
        cardNormY: Float = 0.5f,
        dualSpotlights: DualSpotlightPositions? = null,
        isLightTheme: Boolean = false
    ): CardShadowSample {
        val spot = focusSpotlightIntensity.coerceIn(0f, 1f)
        val absOffset = abs(offset)

        val centerOutX: Float
        val centerOutY: Float
        if (isHorizontal) {
            centerOutX = (offset / 3.0f).coerceIn(-1f, 1f)
            centerOutY = (0.68f + 0.32f * (1f - (absOffset / 7f).coerceIn(0f, 1f)))
        } else {
            centerOutX = 0.26f
            centerOutY = if (absOffset < 0.15f) 0.36f else (offset / 2.8f).coerceIn(-1f, 1f)
        }

        val bgLeanX = if (dualSpotlights != null) {
            (((cardNormX - dualSpotlights.x1) * 0.6f + (cardNormX - dualSpotlights.x2) * 0.4f) * 1.35f)
                .coerceIn(-1f, 1f)
        } else {
            0f
        }
        val bgLeanY = if (dualSpotlights != null) {
            (((cardNormY - dualSpotlights.y1) * 0.6f + (cardNormY - dualSpotlights.y2) * 0.4f) * 1.15f)
                .coerceIn(-1f, 1f)
        } else {
            0f
        }

        val dirScale = 0.38f + 0.62f * spot
        val shadowDirX = (centerOutX * dirScale + bgLeanX * 0.26f).coerceIn(-1.15f, 1.15f)
        val shadowDirY = (centerOutY * dirScale + bgLeanY * 0.22f).coerceIn(-1.15f, 1.15f)

        val castOffsetXFraction = (shadowDirX * 0.20f).coerceIn(-0.26f, 0.26f)
        val castOffsetYFraction = (shadowDirY * 0.18f).coerceIn(-0.22f, 0.24f)

        val themeScale = if (isLightTheme) 0.52f else 1.0f
        val wingAtten = (1f - (absOffset / 11f).coerceIn(0f, 0.65f))
        val contactShadowAlpha = ((0.36f + 0.42f * spot) * wingAtten * themeScale).coerceIn(0f, 0.80f)
        val castPenumbraAlpha = ((0.18f + 0.48f * spot) * wingAtten * themeScale).coerceIn(0f, 0.68f)
        val castSpreadScale = 1.10f + 0.28f * spot + 0.08f * abs(shadowDirX)

        // Reduced occlusion so ±1 inner edges facing the spotlight stay warmly illuminated.
        val overlapPresence = ((absOffset - 0.25f) / 0.75f).coerceIn(0f, 1f)
        val neighborOcclusionAlpha = (
            overlapPresence * (0.12f + 0.16f * spot) * (if (isLightTheme) 0.58f else 1f)
            ).coerceIn(0f, 0.28f)
        val neighborOcclusionWidthFraction = (0.24f + 0.10f * spot).coerceIn(0.20f, 0.36f)

        val normTilt = (abs(tiltAngleDeg) / MAX_TILT_REFERENCE_DEG).coerceIn(0f, 1f)
        val selfShadowAlpha = (
            (0.06f + 0.16f * normTilt) * (0.62f + 0.38f * spot) * (if (isLightTheme) 0.65f else 1f)
            ).coerceIn(0f, MAX_CREASE_SHADE_ALPHA)
        val spineShadowBoost = ((0.12f + 0.24f * spot) * normTilt).coerceIn(0f, 0.38f)

        return CardShadowSample(
            shadowDirX = shadowDirX,
            shadowDirY = shadowDirY,
            castOffsetXFraction = castOffsetXFraction,
            castOffsetYFraction = castOffsetYFraction,
            contactShadowAlpha = contactShadowAlpha,
            castPenumbraAlpha = castPenumbraAlpha,
            castSpreadScale = castSpreadScale,
            neighborOcclusionAlpha = neighborOcclusionAlpha,
            neighborOcclusionWidthFraction = neighborOcclusionWidthFraction,
            selfShadowAlpha = selfShadowAlpha,
            spineShadowBoost = spineShadowBoost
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
    uniform float uOverlapAlpha;
    uniform float uOverlapWidth;
    uniform float uSelfShadowAlpha;
    uniform float2 uShadowDir;
    uniform float uIsHorizontal;
    uniform float uIsLight;
    uniform float3 uAccent;
    uniform float3 uDimColor;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float2 uv = fragCoord / uSize;

        // 1. Wide, ultra-soft grazing top-edge shoulder wash directly on the focused card (zero hotspot)
        float2 sd = (uv - uSpotCenter) * float2(0.70, 1.72);
        float spotDist2 = dot(sd, sd);
        float spot = exp(-spotDist2 * 1.85) * uSpotAlpha;

        // 2. Angle-responsive directional specular sheen ribbon (softened Gaussian feather)
        float sheenCoord = uIsHorizontal > 0.5
            ? (uv.x * 0.86 + uv.y * 0.24)
            : (uv.y * 0.86 + uv.x * 0.24);
        float d = sheenCoord - uSheenPos;
        float sheenCore = exp(-d * d * 8.5);
        float sheenSoft = exp(-d * d * 3.5);
        float sheen = (sheenCore * 0.56 + sheenSoft * 0.44) * uSheenAlpha;

        // 3. Card-on-card overlap occlusion along the tucked inner edge of neighbor wings
        float axisCoord = uIsHorizontal > 0.5 ? uv.x : uv.y;
        float overlapMask = 0.0;
        if (uOverlapAlpha > 0.001 && uTiltSign < -0.01) {
            overlapMask = smoothstep(1.0 - uOverlapWidth, 1.0, axisCoord);
        } else if (uOverlapAlpha > 0.001 && uTiltSign > 0.01) {
            overlapMask = smoothstep(uOverlapWidth, 0.0, axisCoord);
        }
        float overlap = overlapMask * uOverlapAlpha;

        // 4. Directional face self-shadow + natural ambient crease darkening the outer edge away from center
        float dirProj = dot(uv - float2(0.5), normalize(uShadowDir + float2(0.0001, 0.0001)));
        float selfDir = smoothstep(-0.12, 0.58, dirProj) * uSelfShadowAlpha;
        float sideGrad = 0.0;
        if (uTiltSign < -0.01) {
            sideGrad = smoothstep(0.78, 0.0, axisCoord);
        } else if (uTiltSign > 0.01) {
            sideGrad = smoothstep(0.22, 1.0, axisCoord);
        }
        float bottomLip = smoothstep(0.78, 1.0, uv.y) * 0.28;
        float crease = clamp((sideGrad * 0.84 + bottomLip) * uCreaseAlpha + selfDir, 0.0, 0.42);

        // Unified premultiplied SrcOver composite: attenuate highlight over dark shadow so shadowed wings stay rich black (zero grey fog)
        float shadeCombined = clamp(uShadeAlpha + overlap * (1.0 - uShadeAlpha * 0.55), 0.0, 0.94);
        float darkAlpha = clamp(shadeCombined + crease * (1.0 - shadeCombined * 0.45), 0.0, 0.95);
        float lightScale = uIsLight > 0.5 ? 0.88 : 1.0;
        float lightShadowAtten = 1.0 - darkAlpha * 0.88;
        float lightAlpha = clamp((spot + sheen) * lightScale * lightShadowAtten, 0.0, 0.12);
        float3 warmWhite = float3(1.0, 0.957, 0.902);
        float3 lightCol = mix(warmWhite, uAccent, 0.72);
        float3 darkCol = uDimColor;

        float3 outRgb = lightCol * lightAlpha + darkCol * darkAlpha * (1.0 - lightAlpha);
        float outA = lightAlpha + darkAlpha * (1.0 - lightAlpha);
        return half4(half3(outRgb), half(outA));
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object SharedAgslShaders {
    val cardSurfaceShader: RuntimeShader? by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        runCatching { RuntimeShader(CARD_SURFACE_LIGHTING_AGSL) }.getOrNull()
    }
    val cardSurfacePaint: Paint by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Paint(Paint.ANTI_ALIAS_FLAG)
    }
    val stageSpotlightShader: RuntimeShader? by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        runCatching { RuntimeShader(STAGE_SPOTLIGHT_BEAM_AGSL) }.getOrNull()
    }
    val stageSpotlightPaint: Paint by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Paint(Paint.ANTI_ALIAS_FLAG)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AgslCardLightingBackend(
    accent: Color,
    isLightTheme: Boolean
) {
    private val shader: RuntimeShader? = runCatching { RuntimeShader(CARD_SURFACE_LIGHTING_AGSL) }.getOrNull()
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
        dimColor: Color,
        shadow: CardShadowSample?
    ) {
        val activeShader = shader ?: return
        val w = scope.size.width
        val h = scope.size.height
        if (w < 1f || h < 1f) return
        val overlapAlpha = shadow?.neighborOcclusionAlpha ?: 0f
        val selfShadowAlpha = shadow?.selfShadowAlpha ?: 0f
        // Fast single-rect path for dark shadowed wings & spinning cards (zero shader uniform bind).
        if (sample.spotlightAlpha <= 0.002f &&
            sample.sheenAlpha <= 0.002f &&
            overlapAlpha <= 0.002f &&
            selfShadowAlpha <= 0.01f
        ) {
            val combinedDark = (shadeAlpha.coerceIn(0f, 0.94f) + sample.creaseShadeAlpha * 0.25f)
                .coerceIn(0f, 0.95f)
            if (combinedDark > 0.005f) {
                scope.drawRect(color = dimColor.copy(alpha = combinedDark))
            }
            return
        }
        activeShader.setFloatUniform("uSize", w, h)
        activeShader.setFloatUniform("uSpotCenter", sample.spotlightCenterX, sample.spotlightCenterY)
        activeShader.setFloatUniform("uSpotAlpha", sample.spotlightAlpha)
        activeShader.setFloatUniform("uSheenPos", sample.sheenPosition)
        activeShader.setFloatUniform("uSheenAlpha", sample.sheenAlpha)
        activeShader.setFloatUniform("uTiltSign", sample.tiltSign)
        activeShader.setFloatUniform("uCreaseAlpha", sample.creaseShadeAlpha)
        activeShader.setFloatUniform("uShadeAlpha", shadeAlpha.coerceIn(0f, 0.95f))
        activeShader.setFloatUniform("uOverlapAlpha", overlapAlpha)
        activeShader.setFloatUniform("uOverlapWidth", shadow?.neighborOcclusionWidthFraction ?: 0.32f)
        activeShader.setFloatUniform("uSelfShadowAlpha", selfShadowAlpha)
        activeShader.setFloatUniform("uShadowDir", shadow?.shadowDirX ?: 0f, shadow?.shadowDirY ?: 0.6f)
        activeShader.setFloatUniform("uIsHorizontal", if (isHorizontal) 1f else 0f)
        activeShader.setFloatUniform("uIsLight", isLightFlag)
        activeShader.setFloatUniform("uAccent", accentR, accentG, accentB)
        activeShader.setFloatUniform("uDimColor", dimColor.red, dimColor.green, dimColor.blue)
        paint.shader = activeShader
        scope.drawContext.canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
    }
}

/**
 * Reusable per-card lighting, bevel, and 3-layer directional shadow renderer with zero per-frame
 * allocations. Uses a single-pass AGSL `RuntimeShader` on Android 13+ (API 33+) and pre-allocated
 * unit-space `Brush` transforms on Android 10–12 or if shader compilation fails.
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
    private val shadowInk = if (isLightTheme) Color(0xFF0F172A) else Color.Black
    private val spotColor = CardSurfaceLightingMath.computeStageLightTint(accent, CardSurfaceLightingMath.STAGE_ACCENT_MIX_CARD_SPOT)
    private val sheenTint = CardSurfaceLightingMath.computeStageLightTint(accent, CardSurfaceLightingMath.STAGE_ACCENT_MIX_SHEEN)
    private val unitSpotlightBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to spotColor,
            0.48f to spotColor.copy(alpha = 0.38f),
            1.0f to Color.Transparent
        ),
        center = Offset.Zero,
        radius = 1f
    )
    private val unitContactShadowBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.00f to shadowInk,
            0.52f to shadowInk.copy(alpha = 0.62f),
            1.00f to Color.Transparent
        ),
        center = Offset.Zero,
        radius = 1f
    )
    private val unitDirectionalPenumbraBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.00f to shadowInk.copy(alpha = 0.85f),
            0.45f to shadowInk.copy(alpha = 0.38f),
            0.78f to shadowInk.copy(alpha = 0.10f),
            1.00f to Color.Transparent
        ),
        center = Offset.Zero,
        radius = 1f
    )
    private val unitSheenBrushHorizontal = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.40f to sheenTint.copy(alpha = 0.24f),
            0.50f to sheenTint,
            0.60f to sheenTint.copy(alpha = 0.24f),
            1.00f to Color.Transparent
        ),
        start = Offset(-0.48f, -0.18f),
        end = Offset(0.48f, 0.18f)
    )
    private val unitSheenBrushVertical = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.40f to sheenTint.copy(alpha = 0.24f),
            0.50f to sheenTint,
            0.60f to sheenTint.copy(alpha = 0.24f),
            1.00f to Color.Transparent
        ),
        start = Offset(-0.18f, -0.48f),
        end = Offset(0.18f, 0.48f)
    )
    private val leftToRightCreaseBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.28f to Color.Transparent,
            1.00f to shadowInk
        ),
        startX = 0f,
        endX = 1f
    )
    private val rightToLeftCreaseBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to shadowInk,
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
            1.00f to shadowInk
        ),
        startY = 0f,
        endY = 1f
    )
    private val bottomToTopCreaseBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to shadowInk,
            0.72f to Color.Transparent,
            1.00f to Color.Transparent
        ),
        startY = 0f,
        endY = 1f
    )
    private val overlapLeftWingBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.58f to Color.Transparent,
            1.00f to shadowInk
        ),
        startX = 0f,
        endX = 1f
    )
    private val overlapRightWingBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to shadowInk,
            0.42f to Color.Transparent,
            1.00f to Color.Transparent
        ),
        startX = 0f,
        endX = 1f
    )
    private val overlapTopWingBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.58f to Color.Transparent,
            1.00f to shadowInk
        ),
        startY = 0f,
        endY = 1f
    )
    private val overlapBottomWingBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to shadowInk,
            0.42f to Color.Transparent,
            1.00f to Color.Transparent
        ),
        startY = 0f,
        endY = 1f
    )
    private val bottomLipCreaseBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.78f to Color.Transparent,
            1.00f to shadowInk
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
    private val rimHighlightColor = CardSurfaceLightingMath.computeStageLightTint(accent, CardSurfaceLightingMath.STAGE_ACCENT_MIX_RIM)
    private val lightRimTint = CardSurfaceLightingMath.computeStageLightTint(accent, 0.45f)

    /**
     * Layer 1: Draws tight contact shadow + diffused directional cast penumbra leaning away from light.
     * Zero per-frame Brush allocations.
     */
    fun drawDirectionalCastShadow(
        scope: DrawScope,
        shadow: CardShadowSample,
        isHorizontal: Boolean,
        cornerRadiusPx: Float = 0f
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 2f || h < 2f) return

        val shiftX = w * shadow.castOffsetXFraction
        val shiftY = h * shadow.castOffsetYFraction
        val safeCorner = cornerRadiusPx.coerceIn(0f, minOf(w, h) * 0.45f)

        if (isHorizontal) {
            if (shadow.castPenumbraAlpha > 0.06f) {
                val rx = w * 0.68f * shadow.castSpreadScale
                val ry = h * 0.165f * shadow.castSpreadScale
                scope.withTransform({
                    translate(left = w * 0.5f + shiftX, top = h * 1.05f + shiftY * 0.44f)
                    scale(scaleX = rx, scaleY = ry, pivot = Offset.Zero)
                }) {
                    drawCircle(
                        brush = unitDirectionalPenumbraBrush,
                        radius = 1f,
                        center = Offset.Zero,
                        alpha = shadow.castPenumbraAlpha * 0.92f
                    )
                }
            }
            if (shadow.contactShadowAlpha > 0.005f) {
                // Smooth corner-matched multi-step feathered contact shadow hugging the rounded base
                val baseInset = (safeCorner * 0.38f).coerceAtMost(w * 0.14f)
                if (shadow.contactShadowAlpha > 0.25f) {
                    val bandH = (h * 0.048f).coerceAtLeast(6f)
                    val outerExpand = (safeCorner * 0.24f).coerceAtLeast(3f)
                    scope.drawRoundRect(
                        color = shadowInk.copy(alpha = (shadow.contactShadowAlpha * 0.24f).coerceIn(0f, 0.28f)),
                        topLeft = Offset(baseInset - outerExpand + shiftX * 0.25f, h - bandH * 0.55f),
                        size = Size((w - (baseInset - outerExpand) * 2f).coerceAtLeast(2f), bandH * 1.55f),
                        cornerRadius = CornerRadius(safeCorner + outerExpand * 0.5f, bandH * 0.85f)
                    )
                }
                val rx = (w * 0.49f - baseInset * 0.35f).coerceAtLeast(4f)
                val ry = h * 0.072f
                scope.withTransform({
                    translate(left = w * 0.5f + shiftX * 0.32f, top = h * 1.018f)
                    scale(scaleX = rx, scaleY = ry, pivot = Offset.Zero)
                }) {
                    drawCircle(
                        brush = unitContactShadowBrush,
                        radius = 1f,
                        center = Offset.Zero,
                        alpha = shadow.contactShadowAlpha * 0.92f
                    )
                }
            }
        } else {
            if (shadow.castPenumbraAlpha > 0.005f) {
                val expand = maxOf(w, h) * 0.08f * shadow.castSpreadScale
                val rrCorner = safeCorner + expand * 0.55f
                scope.drawRoundRect(
                    color = shadowInk.copy(alpha = (shadow.castPenumbraAlpha * 0.20f).coerceIn(0f, 0.24f)),
                    topLeft = Offset(-expand + shiftX * 0.82f, -expand + shiftY * 0.86f),
                    size = Size(w + expand * 2f, h + expand * 2f),
                    cornerRadius = CornerRadius(rrCorner, rrCorner)
                )
                val rx = w * 0.64f * shadow.castSpreadScale
                val ry = h * 0.62f * shadow.castSpreadScale
                scope.withTransform({
                    translate(left = w * 0.5f + shiftX * 0.85f, top = h * 0.5f + shiftY * 0.90f)
                    scale(scaleX = rx, scaleY = ry, pivot = Offset.Zero)
                }) {
                    drawCircle(
                        brush = unitDirectionalPenumbraBrush,
                        radius = 1f,
                        center = Offset.Zero,
                        alpha = shadow.castPenumbraAlpha * 0.88f
                    )
                }
            }
            if (shadow.contactShadowAlpha > 0.005f) {
                val pad = (safeCorner * 0.14f).coerceAtLeast(2f)
                val rrCorner = safeCorner + pad * 0.4f
                scope.drawRoundRect(
                    color = shadowInk.copy(alpha = (shadow.contactShadowAlpha * 0.28f).coerceIn(0f, 0.30f)),
                    topLeft = Offset(-pad + shiftX * 0.26f, -pad + shiftY * 0.28f),
                    size = Size(w + pad * 2f, h + pad * 2f),
                    cornerRadius = CornerRadius(rrCorner, rrCorner)
                )
                val rx = w * 0.54f
                val ry = h * 0.48f
                scope.withTransform({
                    translate(left = w * 0.5f + shiftX * 0.30f, top = h * 0.52f + shiftY * 0.30f)
                    scale(scaleX = rx, scaleY = ry, pivot = Offset.Zero)
                }) {
                    drawCircle(
                        brush = unitContactShadowBrush,
                        radius = 1f,
                        center = Offset.Zero,
                        alpha = (shadow.contactShadowAlpha * 0.72f).coerceIn(0f, 0.44f)
                    )
                }
            }
        }
    }

    fun drawSurfaceLighting(
        scope: DrawScope,
        sample: CardLightSample,
        shadeAlpha: Float,
        isHorizontal: Boolean,
        dimColor: Color = Color.Black,
        shadow: CardShadowSample? = null
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 1f || h < 1f) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            agslBackend is AgslCardLightingBackend &&
            scope.drawContext.canvas.nativeCanvas.isHardwareAccelerated &&
            (sample.spotlightAlpha > 0.004f || sample.sheenAlpha > 0.004f)
        ) {
            agslBackend.draw(scope, sample, shadeAlpha, isHorizontal, dimColor, shadow)
            return
        }

        // Zero-allocation gradient fallback (API 29–32)
        val combinedCrease = (sample.creaseShadeAlpha + (shadow?.selfShadowAlpha ?: 0f) * 0.45f)
            .coerceIn(0f, 0.40f)
        if (combinedCrease > 0.005f) {
            // Darken outer edges away from center spotlight so inner edges facing center stay warmly lit.
            val creaseBrush = when {
                isHorizontal && sample.tiltSign < -0.01f -> rightToLeftCreaseBrush
                isHorizontal && sample.tiltSign > 0.01f -> leftToRightCreaseBrush
                !isHorizontal && sample.tiltSign < -0.01f -> bottomToTopCreaseBrush
                !isHorizontal && sample.tiltSign > 0.01f -> topToBottomCreaseBrush
                else -> null
            }
            if (creaseBrush != null) {
                scope.withTransform({ scale(scaleX = w, scaleY = h, pivot = Offset.Zero) }) {
                    drawRect(
                        brush = creaseBrush,
                        size = Size(1f, 1f),
                        alpha = (combinedCrease * 0.88f).coerceIn(0f, 0.40f)
                    )
                }
            }
            scope.withTransform({ scale(scaleX = w, scaleY = h, pivot = Offset.Zero) }) {
                drawRect(
                    brush = bottomLipCreaseBrush,
                    size = Size(1f, 1f),
                    alpha = (combinedCrease * 0.28f).coerceIn(0f, 0.14f)
                )
            }
        }

        // Layer 2: Card-on-card overlap occlusion on tucked wing edges
        val overlapAlpha = shadow?.neighborOcclusionAlpha ?: 0f
        if (overlapAlpha > 0.005f && abs(sample.tiltSign) > 0.01f) {
            val overlapBrush = when {
                isHorizontal && sample.tiltSign < -0.01f -> overlapLeftWingBrush
                isHorizontal && sample.tiltSign > 0.01f -> overlapRightWingBrush
                !isHorizontal && sample.tiltSign < -0.01f -> overlapTopWingBrush
                else -> overlapBottomWingBrush
            }
            scope.withTransform({ scale(scaleX = w, scaleY = h, pivot = Offset.Zero) }) {
                drawRect(
                    brush = overlapBrush,
                    size = Size(1f, 1f),
                    alpha = overlapAlpha
                )
            }
        }

        val clampedShade = shadeAlpha.coerceIn(0f, 0.94f)
        if (clampedShade > 0.005f) {
            scope.drawRect(color = dimColor.copy(alpha = clampedShade))
        }

        val lightScale = if (isLightTheme) 0.88f else 1f
        val lightShadowAtten = 1f - clampedShade * 0.88f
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
                    alpha = (sample.spotlightAlpha * lightScale * lightShadowAtten).coerceIn(0f, 0.34f)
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
                    alpha = (sample.sheenAlpha * lightScale * lightShadowAtten).coerceIn(0f, 0.24f)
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
            // Crisp specular top crest across center & tilted cards catching overhead stage beam
            val topCrestAlpha = (sample.rimEdgeAlpha * (0.48f + 0.50f * focusWeight)).coerceIn(0f, 0.42f)
            scope.drawLine(
                color = rimHighlightColor.copy(alpha = topCrestAlpha),
                start = Offset(lipInset, rimOffset),
                end = Offset(w - lipInset, rimOffset),
                strokeWidth = rimLineStrokePx * (0.9f + 0.7f * focusWeight)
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

        val strokeBucket = focusWeightToDpStep(borderWidthPx, bevelStrokePx).toInt().coerceIn(0, animatedBorderStrokes.lastIndex)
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

    private val gridConePath = androidx.compose.ui.graphics.Path()
    private val gridConeBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.16f to spotColor.copy(alpha = 0.72f),
            0.68f to spotColor.copy(alpha = 0.42f),
            1.00f to Color.Transparent
        ),
        startY = 0f,
        endY = 1f
    )
    private val gridPoolBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.00f to spotColor,
            0.68f to spotColor.copy(alpha = 0.80f),
            0.88f to spotColor.copy(alpha = 0.22f),
            1.00f to Color.Transparent
        ),
        center = Offset.Zero,
        radius = 1f
    )

    /**
     * Draws Grid card stage lighting behind the card art: tight overhead stage spotlight cone +
     * crisp lit elliptical pool strictly framing the popped-out card (zero bleed onto neighbors),
     * plus 2-layer 3D cast drop shadow cutting across the pool.
     */
    fun drawGridStageHaloAndShadow(
        scope: DrawScope,
        focusProgress: Float,
        restBoost: Float,
        cornerRadiusPx: Float,
        isFrameless3dBox: Boolean
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 2f || h < 2f) return
        val fp = focusProgress.coerceIn(0f, 1f)
        val rb = restBoost.coerceIn(0f, 1f)
        val lit = fp * (0.65f + 0.35f * rb)
        val themeScale = if (isLightTheme) 0.52f else 1.0f

        if (!isLightTheme && lit > 0.01f) {
            // 1. Tight overhead theatrical stage cone locked within the popped tile footprint (~1.06x width)
            val cx = w * 0.5f
            val topHalfW = w * CardSurfaceLightingMath.GRID_CONE_TOP_HALF_FRAC
            val botHalfW = w * CardSurfaceLightingMath.GRID_CONE_BOTTOM_HALF_FRAC
            val coneTopY = -h * 0.24f
            val coneBotY = h * 1.04f
            val coneHeight = (coneBotY - coneTopY).coerceAtLeast(1f)
            gridConePath.rewind()
            gridConePath.moveTo(cx - topHalfW, 0f)
            gridConePath.lineTo(cx + topHalfW, 0f)
            gridConePath.lineTo(cx + botHalfW, 1f)
            gridConePath.lineTo(cx - botHalfW, 1f)
            gridConePath.close()
            scope.withTransform({
                translate(left = 0f, top = coneTopY)
                scale(scaleX = 1f, scaleY = coneHeight, pivot = Offset.Zero)
            }) {
                drawPath(
                    path = gridConePath,
                    brush = gridConeBrush,
                    alpha = 0.26f * lit
                )
            }

            // 2. Crisp lit elliptical stage pool hugging the tile base (no foggy outer wash)
            scope.withTransform({
                translate(left = cx, top = h * 0.99f)
                scale(
                    scaleX = w * CardSurfaceLightingMath.GRID_POOL_RADIUS_X_FRAC,
                    scaleY = (h * 0.145f).coerceAtLeast(10f),
                    pivot = Offset.Zero
                )
            }) {
                drawCircle(
                    brush = gridPoolBrush,
                    radius = 1f,
                    center = Offset.Zero,
                    alpha = 0.36f * lit
                )
            }
        }

        // Layer 1a: deep, crisp 3D elevation drop shadow beneath popped focused tile
        val dropShiftY = (7f + 10f * rb) * fp * (bevelStrokePx.coerceAtLeast(1f))
        scope.withTransform({
            translate(
                left = w * 0.5f,
                top = h * (if (isFrameless3dBox) 0.96f else 0.55f) + dropShiftY
            )
            scale(
                scaleX = w * (if (isFrameless3dBox) 0.58f else 0.66f) * (1.0f + 0.12f * lit),
                scaleY = if (isFrameless3dBox) (h * 0.15f).coerceAtLeast(10f) else h * 0.64f * (1.0f + 0.08f * lit),
                pivot = Offset.Zero
            )
        }) {
            drawCircle(
                brush = unitDirectionalPenumbraBrush,
                radius = 1f,
                center = Offset.Zero,
                alpha = ((if (isFrameless3dBox) 0.22f else 0.18f) + 0.52f * lit) * themeScale
            )
        }

        // Layer 1b: soft corner-matched contact shadow hugging the tile base
        val safeCorner = cornerRadiusPx.coerceIn(0f, minOf(w, h) * 0.45f)
        if (!isFrameless3dBox && safeCorner > 1f) {
            val pad = (safeCorner * 0.2f + 2f * lit).coerceAtMost(8f)
            scope.drawRoundRect(
                color = shadowInk.copy(alpha = (0.20f + 0.26f * lit) * themeScale),
                topLeft = Offset(-pad, h * 0.04f + dropShiftY * 0.45f),
                size = Size(w + pad * 2f, h),
                cornerRadius = CornerRadius(safeCorner + pad * 0.5f, safeCorner + pad * 0.5f)
            )
        }
        scope.withTransform({
            translate(left = w * 0.5f, top = h * 1.02f)
            scale(
                scaleX = w * (if (isFrameless3dBox) 0.48f else 0.54f),
                scaleY = (h * 0.075f).coerceAtLeast(6f),
                pivot = Offset.Zero
            )
        }) {
            drawCircle(
                brush = unitContactShadowBrush,
                radius = 1f,
                center = Offset.Zero,
                alpha = (0.28f + 0.42f * lit) * themeScale
            )
        }
    }

    /**
     * Keeps focused Grid tiles crisp at full vivid brightness with only a whisper-soft upper
     * rim catchlight (diagonal glare streak and harsh white top edge removed).
     */
    fun drawGridCardFaceSheenAndRim(
        scope: DrawScope,
        focusProgress: Float,
        restBoost: Float,
        cornerRadiusPx: Float
    ) {
        val w = scope.size.width
        val h = scope.size.height
        val lit = focusProgress.coerceIn(0f, 1f) * (0.65f + 0.35f * restBoost.coerceIn(0f, 1f))
        if (w < 2f || h < 2f || lit <= 0.01f) return

        // Whisper-soft top rim catchlight (no harsh white bar or diagonal glare ribbon)
        val lipInset = cornerRadiusPx.coerceAtMost(w * 0.28f)
        val rimY = rimLineStrokePx * 0.7f
        scope.drawLine(
            color = rimHighlightColor.copy(alpha = (0.06f * lit).coerceIn(0f, 0.08f)),
            start = Offset(lipInset, rimY),
            end = Offset(w - lipInset, rimY),
            strokeWidth = rimLineStrokePx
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
        val backend = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && SharedAgslShaders.cardSurfaceShader != null) {
            AgslCardLightingBackend(accent = accent, isLightTheme = isLightTheme)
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

private const val STAGE_SPOTLIGHT_BEAM_AGSL = """
    uniform float2 uSize;
    uniform float uHeroCenterX;
    uniform float uHeroTopY;
    uniform float uHeroBottomY;
    uniform float uHeroWidth;
    uniform float uIntensity;
    uniform float uIsHorizontal;
    uniform float uIsLight;
    uniform float3 uTint;

    half4 main(float2 fragCoord) {
        if (uSize.x < 2.0 || uSize.y < 2.0 || uIntensity <= 0.004) {
            return half4(0.0);
        }
        float2 p = fragCoord;
        float intensity = clamp(uIntensity, 0.0, 1.0);
        float beamPeak = uIsLight > 0.5 ? 0.16 : 0.28;
        float poolPeak = uIsLight > 0.5 ? 0.22 : 0.42;

        // 1. Balanced wider overhead theater cone (~1.38x card width with smooth penumbra)
        float sourceY = -uSize.y * 0.08;
        float targetY = max(uHeroBottomY + uSize.y * 0.04, uSize.y * 0.44);
        float ty = clamp((p.y - sourceY) / max(targetY - sourceY, 1.0), 0.0, 1.20);
        float halfBeamW = mix(max(uHeroWidth * 0.32, 32.0), max(uHeroWidth * 0.70, 68.0), clamp(ty, 0.0, 1.05));
        float absDx = abs(p.x - uHeroCenterX) / halfBeamW;
        float edgeMask = 1.0 - smoothstep(0.56, 1.05, absDx);
        float coreFill = 0.80 + 0.20 * (1.0 - smoothstep(0.0, 0.68, absDx));
        float angularFalloff = edgeMask * coreFill;
        float vertFadeIn = smoothstep(-0.02, 0.16, ty);
        float vertFadeOut = 1.0 - smoothstep(0.84, 1.12, ty);
        float beam = angularFalloff * vertFadeIn * vertFadeOut * beamPeak * intensity;

        // 2. Wider smooth stage floor pool (~1.44x hero width)
        float pool = 0.0;
        if (uIsHorizontal > 0.5) {
            float poolCy = uHeroBottomY + uSize.y * 0.024;
            float rx = max(uHeroWidth * 0.74, 62.0);
            float ry = max(uSize.y * 0.074, 24.0);
            float2 d = float2((p.x - uHeroCenterX) / rx, (p.y - poolCy) / ry);
            float r = length(d);
            float poolEdge = 1.0 - smoothstep(0.52, 1.05, r);
            float poolCore = 0.82 + 0.18 * (1.0 - min(r, 1.0));
            pool = poolEdge * poolCore * poolPeak * intensity;
        } else {
            float haloCy = (uHeroTopY + uHeroBottomY) * 0.5;
            float rx = max(uHeroWidth * 0.74, 66.0);
            float ry = max((uHeroBottomY - uHeroTopY) * 0.68, 62.0);
            float2 d = float2((p.x - uHeroCenterX) / rx, (p.y - haloCy) / ry);
            float r = length(d);
            float poolEdge = 1.0 - smoothstep(0.54, 1.05, r);
            pool = poolEdge * (poolPeak * 0.76) * intensity;
        }

        float totalAlpha = clamp(beam + pool - beam * pool, 0.0, 0.48);
        return half4(half3(uTint * totalAlpha), half(totalAlpha));
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AgslStageSpotlightBackend(
    accent: Color,
    isLightTheme: Boolean
) {
    private val shader: RuntimeShader? = runCatching { RuntimeShader(STAGE_SPOTLIGHT_BEAM_AGSL) }.getOrNull()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beamTint = CardSurfaceLightingMath.computeStageLightTint(accent, CardSurfaceLightingMath.STAGE_ACCENT_MIX_BEAM)
    private val isLightFlag = if (isLightTheme) 1f else 0f

    fun draw(
        scope: DrawScope,
        heroCenterX: Float,
        heroTopY: Float,
        heroBottomY: Float,
        heroWidth: Float,
        intensity: Float,
        isHorizontal: Boolean
    ) {
        val activeShader = shader ?: return
        val w = scope.size.width
        val h = scope.size.height
        if (w < 2f || h < 2f || intensity <= 0.004f) return
        activeShader.setFloatUniform("uSize", w, h)
        activeShader.setFloatUniform("uHeroCenterX", heroCenterX)
        activeShader.setFloatUniform("uHeroTopY", heroTopY)
        activeShader.setFloatUniform("uHeroBottomY", heroBottomY)
        activeShader.setFloatUniform("uHeroWidth", heroWidth)
        activeShader.setFloatUniform("uIntensity", intensity.coerceIn(0f, 1f))
        activeShader.setFloatUniform("uIsHorizontal", if (isHorizontal) 1f else 0f)
        activeShader.setFloatUniform("uIsLight", isLightFlag)
        activeShader.setFloatUniform("uTint", beamTint.red, beamTint.green, beamTint.blue)
        paint.shader = activeShader
        // Bounds match the wider ~1.38x stage cone & floor pool cleanly without clipping penumbra
        val maxHalfW = (heroWidth * 1.04f).coerceAtLeast(116f)
        val drawLeft = (heroCenterX - maxHalfW).coerceAtLeast(0f)
        val drawRight = (heroCenterX + maxHalfW).coerceAtMost(w)
        val drawBottom = (heroBottomY + h * 0.16f).coerceAtMost(h)
        scope.drawContext.canvas.nativeCanvas.drawRect(drawLeft, 0f, drawRight, drawBottom, paint)
    }
}

/**
 * Zero-allocation theater stage spotlight renderer drawing a balanced wider volumetric overhead
 * beam (~1.38x card width) and smooth elliptical floor pool strictly behind the focused Carousel
 * card, Bookshelf box, or Cylinder row.
 */
@Immutable
class StageSpotlightBackdropRenderer internal constructor(
    accent: Color,
    private val isLightTheme: Boolean,
    private val agslBackend: Any?
) {
    private val beamTint = CardSurfaceLightingMath.computeStageLightTint(accent, CardSurfaceLightingMath.STAGE_ACCENT_MIX_BEAM)
    private val poolTint = CardSurfaceLightingMath.computeStageLightTint(accent, CardSurfaceLightingMath.STAGE_ACCENT_MIX_POOL)
    private val fallbackConePath = androidx.compose.ui.graphics.Path()
    private val fallbackConeBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.16f to beamTint.copy(alpha = 0.84f),
            0.80f to beamTint.copy(alpha = 0.48f),
            1.00f to Color.Transparent
        ),
        startY = 0f,
        endY = 1f
    )
    private val unitPoolBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.00f to poolTint,
            0.54f to poolTint.copy(alpha = 0.72f),
            0.84f to poolTint.copy(alpha = 0.22f),
            1.00f to Color.Transparent
        ),
        center = Offset.Zero,
        radius = 1f
    )

    fun drawStageBeamAndPool(
        scope: DrawScope,
        heroCenterX: Float,
        heroTopY: Float,
        heroBottomY: Float,
        heroWidth: Float,
        intensity: Float,
        isHorizontal: Boolean
    ) {
        val safeIntensity = intensity.coerceIn(0f, 1f)
        val w = scope.size.width
        val h = scope.size.height
        if (w < 2f || h < 2f || safeIntensity <= 0.004f) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            agslBackend is AgslStageSpotlightBackend &&
            scope.drawContext.canvas.nativeCanvas.isHardwareAccelerated
        ) {
            agslBackend.draw(scope, heroCenterX, heroTopY, heroBottomY, heroWidth, safeIntensity, isHorizontal)
            return
        }

        // Zero-allocation wider cone + smooth floor pool fallback (API 29–32 & software canvas)
        val beamAlpha = (if (isLightTheme) 0.14f else 0.26f) * safeIntensity
        val poolAlpha = (if (isLightTheme) 0.20f else 0.38f) * safeIntensity

        val topHalfW = (heroWidth * CardSurfaceLightingMath.STAGE_BEAM_TOP_HALF_FRAC).coerceAtLeast(32f)
        val botHalfW = (heroWidth * CardSurfaceLightingMath.STAGE_BEAM_BOTTOM_HALF_FRAC).coerceAtLeast(68f)
        val coneHeight = (heroBottomY + h * 0.06f).coerceAtLeast(64f)
        fallbackConePath.rewind()
        fallbackConePath.moveTo(heroCenterX - topHalfW, 0f)
        fallbackConePath.lineTo(heroCenterX + topHalfW, 0f)
        fallbackConePath.lineTo(heroCenterX + botHalfW, 1f)
        fallbackConePath.lineTo(heroCenterX - botHalfW, 1f)
        fallbackConePath.close()
        scope.withTransform({
            scale(scaleX = 1f, scaleY = coneHeight, pivot = Offset.Zero)
        }) {
            drawPath(
                path = fallbackConePath,
                brush = fallbackConeBrush,
                alpha = beamAlpha
            )
        }

        if (isHorizontal) {
            scope.withTransform({
                translate(left = heroCenterX, top = heroBottomY + h * 0.024f)
                scale(
                    scaleX = (heroWidth * CardSurfaceLightingMath.STAGE_POOL_RADIUS_X_FRAC).coerceAtLeast(62f),
                    scaleY = (h * 0.074f).coerceAtLeast(24f),
                    pivot = Offset.Zero
                )
            }) {
                drawCircle(
                    brush = unitPoolBrush,
                    radius = 1f,
                    center = Offset.Zero,
                    alpha = poolAlpha
                )
            }
        } else {
            scope.withTransform({
                translate(left = heroCenterX, top = (heroTopY + heroBottomY) * 0.5f)
                scale(
                    scaleX = (heroWidth * CardSurfaceLightingMath.STAGE_POOL_RADIUS_X_FRAC).coerceAtLeast(66f),
                    scaleY = ((heroBottomY - heroTopY) * 0.68f).coerceAtLeast(62f),
                    pivot = Offset.Zero
                )
            }) {
                drawCircle(
                    brush = unitPoolBrush,
                    radius = 1f,
                    center = Offset.Zero,
                    alpha = poolAlpha * 0.76f
                )
            }
        }
    }
}

@Composable
fun rememberStageSpotlightRenderer(
    accent: Color,
    isLightTheme: Boolean
): StageSpotlightBackdropRenderer {
    return remember(accent, isLightTheme) {
        val backend = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && SharedAgslShaders.stageSpotlightShader != null) {
            AgslStageSpotlightBackend(accent = accent, isLightTheme = isLightTheme)
        } else {
            null
        }
        StageSpotlightBackdropRenderer(
            accent = accent,
            isLightTheme = isLightTheme,
            agslBackend = backend
        )
    }
}

/**
 * Clean, uncomplicated console card background finish: a smooth console-color tint fade
 * (richer center fading softly to darker-tinted edges) paired with a barely-there cached
 * `64x64` fine matte grain — zero lines, weaves, patterns, or extra inner frames.
 */
object ConsoleSimpleCardFinish {
    private val grainPaint: Paint by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val size = 64
        val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        var seed = 0x5A17C3D1
        for (i in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val n = (seed ushr 24) and 0xFF
            // Subtle monochrome matte grain (±5 luminance, low alpha)
            val shade = if (n > 127) 255 else 0
            val alpha = ((kotlin.math.abs(n - 128) * 14) / 128).coerceIn(0, 14)
            pixels[i] = (alpha shl 24) or (shade shl 16) or (shade shl 8) or shade
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.BitmapShader(
                bmp,
                android.graphics.Shader.TileMode.REPEAT,
                android.graphics.Shader.TileMode.REPEAT
            )
            alpha = 200
        }
    }

    fun buildTintBrush(
        baseColor: Color,
        width: Float,
        height: Float,
        isLightTheme: Boolean
    ): Brush {
        val centerTint = if (isLightTheme) {
            lerp(baseColor, Color.White, 0.14f)
        } else {
            lerp(baseColor, Color.White, 0.06f)
        }
        val edgeTint = if (isLightTheme) {
            lerp(baseColor, Color(0xFF0A0C10), 0.24f)
        } else {
            lerp(baseColor, Color(0xFF05070B), 0.44f)
        }
        return Brush.radialGradient(
            0.00f to centerTint,
            0.62f to baseColor,
            1.00f to edgeTint,
            center = Offset(width * 0.50f, height * 0.44f),
            radius = (maxOf(width, height) * 0.78f).coerceAtLeast(1f)
        )
    }

    fun drawGrainOverlay(scope: DrawScope) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 2f || h < 2f) return
        scope.drawContext.canvas.nativeCanvas.drawRect(0f, 0f, w, h, grainPaint)
    }
}
