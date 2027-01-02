package com.kvn92.arcds.ui.components

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pure-Kotlin registry identifying animated backdrops offloaded to single-pass GPU AGSL shaders
 * on Android 13+ (API 33+) with automatic Canvas fallback on older devices.
 */
object BackdropGpuOffloadRegistry {
    /**
     * `DUAL_SPOTLIGHTS` intentionally renders via pre-cached unit `Brush.radialGradient` canvas
     * transforms instead of a full-screen 3.4M-pixel AGSL `sqrt` fragment shader, slashing dual-screen
     * idle GPU/command-issue cost while keeping identical smooth visual glow.
     */
    val AGSL_SUPPORTED_STYLES: Set<AnimatedBackgroundStyle> = setOf(
        AnimatedBackgroundStyle.OBSIDIAN_MIST,
        AnimatedBackgroundStyle.SILK_WAVES,
        AnimatedBackgroundStyle.AMBIENT_ORBS,
        AnimatedBackgroundStyle.AURORA_CURTAINS,
        AnimatedBackgroundStyle.HORIZON_GRID,
        AnimatedBackgroundStyle.LIQUID_MESH,
        AnimatedBackgroundStyle.SONIC_RIPPLE_RINGS
    )

    fun supportsAgslGpuShader(style: AnimatedBackgroundStyle): Boolean =
        style in AGSL_SUPPORTED_STYLES

    fun isAgslAvailable(sdkInt: Int): Boolean =
        sdkInt >= Build.VERSION_CODES.TIRAMISU
}

private const val DUAL_SPOTLIGHTS_AGSL = """
    uniform float2 uSize;
    uniform float2 uSpot1;
    uniform float2 uSpot2;
    uniform float uRadius1;
    uniform float uRadius2;
    uniform float uAlpha1;
    uniform float uAlpha2;
    uniform float3 uColor1;
    uniform float3 uColor2;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float2 d1 = (fragCoord - uSpot1) / max(uRadius1, 1.0);
        float t1 = clamp(sqrt(dot(d1, d1)), 0.0, 1.0);
        float f1 = max(1.0 - t1, 0.0);
        float g1 = f1 * f1 * sqrt(f1 * 0.1 + 0.9) * uAlpha1;

        float2 d2 = (fragCoord - uSpot2) / max(uRadius2, 1.0);
        float t2 = clamp(sqrt(dot(d2, d2)), 0.0, 1.0);
        float f2 = max(1.0 - t2, 0.0);
        float g2 = f2 * f2 * sqrt(f2 * 0.1 + 0.9) * uAlpha2;

        float3 rgb = uColor1 * g1;
        float a = g1;
        rgb = uColor2 * g2 + rgb * (1.0 - g2);
        a = g2 + a * (1.0 - g2);
        return half4(half3(rgb), half(clamp(a, 0.0, 1.0)));
    }
"""

private const val OBSIDIAN_MIST_AGSL = """
    uniform float2 uSize;
    uniform float uPhase;
    uniform float uScale;
    uniform float uIsOled;
    uniform float uIsLight;
    uniform float3 uPrimary;
    uniform float3 uSecondary;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float twoPi = 6.2831853;
        float maxDim = max(uSize.x, uSize.y);
        float breath = 0.5 + 0.5 * sin(uPhase * twoPi);
        float driftX = cos(uPhase * twoPi) * 0.045;
        float driftY = sin(uPhase * twoPi * 0.75) * 0.032;

        float3 rgb = float3(0.0);
        float a = 0.0;

        if (uIsOled > 0.5) {
            float2 c0 = float2(uSize.x * (0.50 + driftX * 0.4), uSize.y * (0.48 + driftY * 0.4));
            float r0 = maxDim * 0.78;
            float t0 = clamp(length(fragCoord - c0) / max(r0, 1.0), 0.0, 1.0);
            float f0 = max(1.0 - t0, 0.0);
            float coreA = clamp(0.34 * uScale, 0.0, 0.42) * f0 * f0;
            float3 coreCol = float3(0.047, 0.063, 0.094);
            rgb = coreCol * coreA;
            a = coreA;
        }

        float pAlphaBase = uIsOled > 0.5
            ? clamp((0.088 + 0.030 * breath) * uScale, 0.03, 0.14)
            : (uIsLight > 0.5
                ? clamp((0.28 + 0.08 * breath) * uScale, 0.18, 0.42)
                : clamp((0.22 + 0.07 * breath) * uScale, 0.14, 0.36));
        float2 c1 = float2(uSize.x * (0.46 + driftX), uSize.y * (0.44 + driftY));
        float r1 = maxDim * (0.68 + 0.05 * breath);
        float t1 = clamp(length(fragCoord - c1) / max(r1, 1.0), 0.0, 1.0);
        float f1 = max(1.0 - t1, 0.0);
        float a1 = pAlphaBase * f1 * f1;
        rgb = uPrimary * a1 + rgb * (1.0 - a1);
        a = a1 + a * (1.0 - a1);

        float vAlphaBase = uIsOled > 0.5
            ? clamp((0.042 + 0.016 * (1.0 - breath)) * uScale, 0.015, 0.075)
            : (uIsLight > 0.5
                ? clamp((0.24 + 0.07 * (1.0 - breath)) * uScale, 0.14, 0.38)
                : clamp((0.15 + 0.05 * (1.0 - breath)) * uScale, 0.08, 0.26));
        float2 c2 = float2(uSize.x * (0.62 - driftX * 0.85), uSize.y * (0.64 - driftY * 0.85));
        float r2 = maxDim * (0.58 + 0.04 * (1.0 - breath));
        float t2 = clamp(length(fragCoord - c2) / max(r2, 1.0), 0.0, 1.0);
        float f2 = max(1.0 - t2, 0.0);
        float a2 = vAlphaBase * f2 * f2;
        float3 col2 = uIsOled > 0.5 ? uPrimary : uSecondary;
        rgb = col2 * a2 + rgb * (1.0 - a2);
        a = a2 + a * (1.0 - a2);

        return half4(half3(rgb), half(clamp(a, 0.0, 1.0)));
    }
"""

private const val AMBIENT_ORBS_AGSL = """
    uniform float2 uSize;
    uniform float uPhase;
    uniform float uScale;
    uniform float uIsLight;
    uniform float3 uPrimary;
    uniform float3 uSecondary;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float twoPi = 6.2831853;
        float minDim = min(uSize.x, uSize.y);
        float maxA = uIsLight > 0.5 ? 0.46 : 0.32;
        float baseA = clamp((uIsLight > 0.5 ? 0.34 : 0.22) * uScale, 0.0, maxA);

        float3 rgb = float3(0.0);
        float a = 0.0;
        for (int i = 0; i < 4; i++) {
            float fi = float(i);
            float odd = mod(fi, 2.0);
            float speed = 1.0 + odd * 0.4;
            float angle = uPhase * twoPi * speed + fi * 1.57;
            float cx = uSize.x * (0.28 + 0.44 * odd + cos(angle) * 0.16);
            float cy = uSize.y * (0.26 + 0.42 * floor(fi * 0.5) + sin(angle * 0.85) * 0.14);
            float radius = minDim * (0.42 + mod(fi, 3.0) * 0.09);
            float t = clamp(length(fragCoord - float2(cx, cy)) / max(radius, 1.0), 0.0, 1.0);
            float oa = baseA * (1.0 - t);
            float3 col = odd < 0.5 ? uPrimary : uSecondary;
            rgb = col * oa + rgb * (1.0 - oa);
            a = oa + a * (1.0 - oa);
        }
        return half4(half3(rgb), half(clamp(a, 0.0, 1.0)));
    }
"""

private const val SILK_WAVES_AGSL = """
    uniform float2 uSize;
    uniform float uPhase;
    uniform float uScale;
    uniform float uDensity;
    uniform float3 uPrimary;
    uniform float3 uSecondary;
    uniform float3 uHighlight;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float twoPi = 6.2831853;
        float xFrac = fragCoord.x / uSize.x;
        float waveStrength = 1.15 * uScale;
        float3 rgb = float3(0.0);
        float a = 0.0;

        for (int w = 0; w < 4; w++) {
            float fw = float(w);
            float baseY = uSize.y * (0.30 + fw * 0.15);
            float amp = uSize.y * (0.045 + fw * 0.011);
            float shift = uPhase * twoPi * (1.0 + fw * 0.16) + fw * 1.4;
            float wy = baseY +
                sin(xFrac * twoPi * 1.25 + shift) * amp +
                cos(xFrac * twoPi * 0.65 - shift * 0.7) * (amp * 0.45);
            float strokeHalf = max(1.3, 3.6 - fw * 0.35) * 0.5 * uDensity;
            float dist = abs(fragCoord.y - wy);
            float mask = 1.0 - smoothstep(strokeHalf * 0.6, strokeHalf * 1.45 + 1.0, dist);
            float wa = clamp((0.12 - fw * 0.012) * waveStrength, 0.02, 0.28) * mask;
            float3 col = mod(fw, 2.0) < 0.5 ? uPrimary : uSecondary;
            rgb = col * wa + rgb * (1.0 - wa);
            a = wa + a * (1.0 - wa);
        }

        for (int i = 0; i < 8; i++) {
            float fi = float(i);
            float seed = (fi + 1.0) * 0.173;
            float mx = fract(seed * 3.7 + uPhase * (0.14 + mod(fi, 3.0) * 0.05)) * uSize.x;
            float myBase = fract(seed * 5.3);
            float my = fract(myBase + sin(uPhase * twoPi + fi) * 0.03 + 1.0) * uSize.y;
            float mr = (1.6 + mod(fi, 3.0) * 1.1) * uDensity;
            float md = length(fragCoord - float2(mx, my));
            float mm = 1.0 - smoothstep(mr * 0.55, mr + 0.9, md);
            float ma = min(0.24, (0.09 + mod(fi, 3.0) * 0.025) * uScale) * mm;
            float3 mCol = mod(fi, 2.0) < 0.5 ? uPrimary : uHighlight;
            rgb = mCol * ma + rgb * (1.0 - ma);
            a = ma + a * (1.0 - ma);
        }
        return half4(half3(rgb), half(clamp(a, 0.0, 1.0)));
    }
"""

private const val AURORA_CURTAINS_AGSL = """
    uniform float2 uSize;
    uniform float uPhase;
    uniform float uScale;
    uniform float uIsLight;
    uniform float3 uPrimary;
    uniform float3 uSecondary;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float twoPi = 6.2831853;
        float xf = fragCoord.x / uSize.x;
        float peakA = min(uIsLight > 0.5 ? 0.36 : 0.24, (uIsLight > 0.5 ? 0.24 : 0.14) * uScale);
        float3 rgb = float3(0.0);
        float a = 0.0;

        for (int i = 0; i < 4; i++) {
            float fi = float(i);
            float baseY = uSize.y * (0.14 + fi * 0.16);
            float curtainH = uSize.y * 0.24;
            float shift = uPhase * twoPi * (1.0 + fi * 0.15) + fi * 1.2;
            float topY = baseY +
                sin(xf * twoPi * 1.4 + shift) * uSize.y * 0.055 +
                cos(xf * twoPi * 0.7 - shift * 0.6) * uSize.y * 0.03;
            float botY = baseY + curtainH;
            if (fragCoord.y >= topY && fragCoord.y <= botY) {
                float gradStart = baseY - uSize.y * 0.06;
                float t = clamp((fragCoord.y - gradStart) / max(botY - gradStart, 1.0), 0.0, 1.0);
                float env = t < 0.45
                    ? (t / 0.45)
                    : (1.0 - (t - 0.45) / 0.55);
                float softEdge = smoothstep(0.0, 3.0, fragCoord.y - topY);
                float ba = peakA * env * softEdge;
                float3 col = mod(fi, 2.0) < 0.5 ? uPrimary : uSecondary;
                rgb = col * ba + rgb * (1.0 - ba);
                a = ba + a * (1.0 - ba);
            }
        }
        return half4(half3(rgb), half(clamp(a, 0.0, 1.0)));
    }
"""

private const val HORIZON_GRID_AGSL = """
    uniform float2 uSize;
    uniform float uPhase;
    uniform float uScale;
    uniform float uDensity;
    uniform float uIsLight;
    uniform float3 uPrimary;
    uniform float3 uSecondary;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float horizonY = uSize.y * 0.56;
        float glowStart = horizonY - uSize.y * 0.14;
        float glowEnd = horizonY + uSize.y * 0.18;
        float glowMax = min(uIsLight > 0.5 ? 0.34 : 0.24, (uIsLight > 0.5 ? 0.24 : 0.16) * uScale);
        float gt = clamp((fragCoord.y - glowStart) / max(glowEnd - glowStart, 1.0), 0.0, 1.0);
        float glowEnv = gt < 0.5 ? (gt * 2.0) : ((1.0 - gt) * 2.0);
        float3 rgb = uPrimary * (glowMax * glowEnv);
        float a = glowMax * glowEnv;

        float gridAlpha = min(uIsLight > 0.5 ? 0.42 : 0.32, (uIsLight > 0.5 ? 0.30 : 0.24) * uScale);
        float halfStroke = 0.55 * uDensity;

        // Horizontal receding lines
        float scroll = fract(uPhase * 4.0);
        for (int r = 0; r < 10; r++) {
            float t = pow(max((float(r) + scroll) / 10.0, 0.0001), 1.9);
            float ly = horizonY + t * (uSize.y - horizonY);
            float d = abs(fragCoord.y - ly);
            float m = 1.0 - smoothstep(halfStroke * 0.5, halfStroke + 0.9, d);
            float la = gridAlpha * (0.25 + t * 0.75) * m;
            rgb = uPrimary * la + rgb * (1.0 - la);
            a = la + a * (1.0 - la);
        }

        // Perspective vertical rays
        float vanishX = uSize.x * 0.5;
        float vanishY = horizonY - uSize.y * 0.04;
        if (fragCoord.y >= vanishY) {
            float tRay = clamp((fragCoord.y - vanishY) / max(uSize.y - vanishY, 1.0), 0.001, 1.0);
            for (int c = 0; c <= 12; c++) {
                float frac = float(c) / 12.0;
                float bottomX = uSize.x * (-0.35 + frac * 1.7);
                float rx = mix(vanishX, bottomX, tRay);
                float dx = abs(fragCoord.x - rx);
                float m = 1.0 - smoothstep(halfStroke * 0.5, halfStroke + 0.9, dx);
                float ra = gridAlpha * 0.72 * m * smoothstep(0.0, 0.06, tRay);
                rgb = uSecondary * ra + rgb * (1.0 - ra);
                a = ra + a * (1.0 - ra);
            }
        }
        return half4(half3(rgb), half(clamp(a, 0.0, 1.0)));
    }
"""

private const val LIQUID_MESH_AGSL = """
    uniform float2 uSize;
    uniform float uPhase;
    uniform float uScale;
    uniform float uIsLight;
    uniform float3 uPrimary;
    uniform float3 uSecondary;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float twoPi = 6.2831853;
        float minDim = min(uSize.x, uSize.y);
        float swellMax = uIsLight > 0.5 ? 0.44 : 0.32;
        float swellA = min(swellMax, (uIsLight > 0.5 ? 0.32 : 0.22) * uScale);
        float3 rgb = float3(0.0);
        float a = 0.0;

        for (int i = 0; i < 3; i++) {
            float fi = float(i);
            float ang = uPhase * twoPi * (0.7 + fi * 0.2) + fi * 2.09;
            float cx = uSize.x * (0.28 + fi * 0.22 + cos(ang) * 0.12);
            float cy = uSize.y * (0.35 + mod(fi, 2.0) * 0.28 + sin(ang * 0.8) * 0.14);
            float rad = minDim * (0.52 + fi * 0.08);
            float t = clamp(length(fragCoord - float2(cx, cy)) / max(rad, 1.0), 0.0, 1.0);
            float sa = swellA * (1.0 - t);
            float3 col = mod(fi, 2.0) < 0.5 ? uPrimary : uSecondary;
            rgb = col * sa + rgb * (1.0 - sa);
            a = sa + a * (1.0 - sa);
        }

        float xf = fragCoord.x / uSize.x;
        float bandMax = uIsLight > 0.5 ? 0.30 : 0.20;
        float bandA = min(bandMax, (uIsLight > 0.5 ? 0.19 : 0.10) * uScale);
        for (int b = 0; b < 5; b++) {
            float fb = float(b);
            float baseY = uSize.y * (0.18 + fb * 0.15);
            float thickness = uSize.y * (0.10 + mod(fb, 2.0) * 0.045);
            float shift = uPhase * twoPi * (0.9 + fb * 0.14) + fb * 1.15;
            float yTop = baseY +
                sin(xf * twoPi * 1.1 + shift) * uSize.y * 0.055 +
                cos(xf * twoPi * 0.55 - shift * 0.6) * uSize.y * 0.032;
            float yBot = baseY + thickness +
                sin(xf * twoPi * 0.9 - shift * 0.75 + 0.8) * uSize.y * 0.048;
            float mTop = smoothstep(yTop - 1.5, yTop + 1.5, fragCoord.y);
            float mBot = 1.0 - smoothstep(yBot - 1.5, yBot + 1.5, fragCoord.y);
            float mask = mTop * mBot;
            float ba = bandA * mask;
            float3 col = mix(uPrimary, uSecondary, fb / 4.0);
            rgb = col * ba + rgb * (1.0 - ba);
            a = ba + a * (1.0 - ba);
        }
        return half4(half3(rgb), half(clamp(a, 0.0, 1.0)));
    }
"""

private const val SONIC_RIPPLE_RINGS_AGSL = """
    uniform float2 uSize;
    uniform float uPhase;
    uniform float uScale;
    uniform float uDensity;
    uniform float3 uPrimary;
    uniform float3 uSecondary;
    uniform float3 uHighlight;

    half4 main(float2 fragCoord) {
        if (uSize.x < 1.0 || uSize.y < 1.0) {
            return half4(0.0);
        }
        float twoPi = 6.2831853;
        float pi = 3.14159265;
        float maxR = max(uSize.x, uSize.y) * 0.72;
        float dotR = 3.5 * uDensity;
        float dotAlpha = min(0.28, 0.18 * uScale);
        float3 rgb = float3(0.0);
        float a = 0.0;

        for (int e = 0; e < 2; e++) {
            float fe = float(e);
            float drift = uPhase * twoPi * (e == 0 ? 0.5 : -0.4);
            float cx = uSize.x * (e == 0 ? 0.28 : 0.74) + cos(drift) * uSize.x * 0.04;
            float cy = uSize.y * (e == 0 ? 0.58 : 0.38) + sin(drift) * uSize.y * 0.05;
            float dist = length(fragCoord - float2(cx, cy));
            float3 col = e == 0 ? uPrimary : uSecondary;

            float dm = 1.0 - smoothstep(dotR * 0.5, dotR + 0.9, dist);
            float da = dotAlpha * dm;
            rgb = uHighlight * da + rgb * (1.0 - da);
            a = da + a * (1.0 - da);

            for (int r = 0; r < 6; r++) {
                float fr = float(r);
                float t = fract(uPhase * 1.4 + fr / 6.0 + fe * 0.25);
                float radius = 12.0 * uDensity + t * maxR;
                float fade = clamp(sin(t * pi), 0.0, 1.0);
                float halfStroke = max(0.8, 2.4 - t * 1.6) * 0.5 * uDensity;
                float rm = 1.0 - smoothstep(halfStroke * 0.5, halfStroke + 1.0, abs(dist - radius));
                float ra = min(0.36, 0.24 * fade * uScale) * rm;
                rgb = col * ra + rgb * (1.0 - ra);
                a = ra + a * (1.0 - ra);
            }
        }
        return half4(half3(rgb), half(clamp(a, 0.0, 1.0)));
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class AgslBackdropShaderBackend(
    private val style: AnimatedBackgroundStyle
) {
    private val shader: RuntimeShader = RuntimeShader(
        when (style) {
            AnimatedBackgroundStyle.DUAL_SPOTLIGHTS -> DUAL_SPOTLIGHTS_AGSL
            AnimatedBackgroundStyle.OBSIDIAN_MIST -> OBSIDIAN_MIST_AGSL
            AnimatedBackgroundStyle.AMBIENT_ORBS -> AMBIENT_ORBS_AGSL
            AnimatedBackgroundStyle.SILK_WAVES -> SILK_WAVES_AGSL
            AnimatedBackgroundStyle.AURORA_CURTAINS -> AURORA_CURTAINS_AGSL
            AnimatedBackgroundStyle.HORIZON_GRID -> HORIZON_GRID_AGSL
            AnimatedBackgroundStyle.LIQUID_MESH -> LIQUID_MESH_AGSL
            AnimatedBackgroundStyle.SONIC_RIPPLE_RINGS -> SONIC_RIPPLE_RINGS_AGSL
            else -> error("Unsupported AGSL backdrop style: $style")
        }
    )
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(
        scope: DrawScope,
        phase: Float,
        primaryColor: Color,
        secondaryColor: Color,
        highlightColor: Color,
        isOled: Boolean,
        isLight: Boolean,
        safeScale: Float,
        density: Float
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 1f || h < 1f) return
        shader.setFloatUniform("uSize", w, h)
        when (style) {
            AnimatedBackgroundStyle.DUAL_SPOTLIGHTS -> {
                val pos = DualSpotlightTrajectory.sample(phase)
                val twoPi = (2.0 * PI).toFloat()
                val breath = 0.5f + 0.5f * sin(phase * twoPi)
                val maxDim = maxOf(w, h)
                val r1 = maxDim * (0.44f + 0.03f * breath)
                val r2 = maxDim * (0.40f + 0.03f * (1f - breath))
                val alpha1 = (when {
                    isOled -> 0.17f
                    isLight -> 0.34f
                    else -> 0.22f
                } * safeScale).coerceIn(0.08f, if (isLight) 0.44f else 0.27f)
                val alpha2 = (when {
                    isOled -> 0.14f
                    isLight -> 0.28f
                    else -> 0.18f
                } * safeScale).coerceIn(0.06f, if (isLight) 0.38f else 0.23f)
                val col2 = lerp(primaryColor, secondaryColor, 0.38f)
                shader.setFloatUniform("uSpot1", w * pos.x1, h * pos.y1)
                shader.setFloatUniform("uSpot2", w * pos.x2, h * pos.y2)
                shader.setFloatUniform("uRadius1", r1)
                shader.setFloatUniform("uRadius2", r2)
                shader.setFloatUniform("uAlpha1", alpha1)
                shader.setFloatUniform("uAlpha2", alpha2)
                shader.setFloatUniform("uColor1", primaryColor.red, primaryColor.green, primaryColor.blue)
                shader.setFloatUniform("uColor2", col2.red, col2.green, col2.blue)
            }
            AnimatedBackgroundStyle.OBSIDIAN_MIST -> {
                shader.setFloatUniform("uPhase", phase)
                shader.setFloatUniform("uScale", safeScale)
                shader.setFloatUniform("uIsOled", if (isOled) 1f else 0f)
                shader.setFloatUniform("uIsLight", if (isLight) 1f else 0f)
                shader.setFloatUniform("uPrimary", primaryColor.red, primaryColor.green, primaryColor.blue)
                shader.setFloatUniform("uSecondary", secondaryColor.red, secondaryColor.green, secondaryColor.blue)
            }
            AnimatedBackgroundStyle.AMBIENT_ORBS,
            AnimatedBackgroundStyle.AURORA_CURTAINS,
            AnimatedBackgroundStyle.LIQUID_MESH -> {
                shader.setFloatUniform("uPhase", phase)
                shader.setFloatUniform("uScale", safeScale)
                shader.setFloatUniform("uIsLight", if (isLight) 1f else 0f)
                shader.setFloatUniform("uPrimary", primaryColor.red, primaryColor.green, primaryColor.blue)
                shader.setFloatUniform("uSecondary", secondaryColor.red, secondaryColor.green, secondaryColor.blue)
            }
            AnimatedBackgroundStyle.SILK_WAVES,
            AnimatedBackgroundStyle.SONIC_RIPPLE_RINGS -> {
                shader.setFloatUniform("uPhase", phase)
                shader.setFloatUniform("uScale", safeScale)
                shader.setFloatUniform("uDensity", density)
                shader.setFloatUniform("uPrimary", primaryColor.red, primaryColor.green, primaryColor.blue)
                shader.setFloatUniform("uSecondary", secondaryColor.red, secondaryColor.green, secondaryColor.blue)
                shader.setFloatUniform("uHighlight", highlightColor.red, highlightColor.green, highlightColor.blue)
            }
            AnimatedBackgroundStyle.HORIZON_GRID -> {
                shader.setFloatUniform("uPhase", phase)
                shader.setFloatUniform("uScale", safeScale)
                shader.setFloatUniform("uDensity", density)
                shader.setFloatUniform("uIsLight", if (isLight) 1f else 0f)
                shader.setFloatUniform("uPrimary", primaryColor.red, primaryColor.green, primaryColor.blue)
                shader.setFloatUniform("uSecondary", secondaryColor.red, secondaryColor.green, secondaryColor.blue)
            }
            else -> return
        }
        paint.shader = shader
        scope.drawContext.canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
    }
}
