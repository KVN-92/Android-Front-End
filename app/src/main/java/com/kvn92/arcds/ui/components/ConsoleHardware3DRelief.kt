package com.kvn92.arcds.ui.components

import android.graphics.Bitmap
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import coil.size.Size
import coil.transform.Transformation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin snapshot describing the spotlight-reactive 3D relief stack rendered on console
 * hardware cutouts inside both Carousel and Grid cards.
 * Free of Android/Compose runtime imports for JVM unit testing.
 */
@Immutable
data class HardwareReliefSample(
    val shadowOffsetXDp: Float,
    val shadowOffsetYDp: Float,
    val shadowAlpha: Float,
    val depthRimOffsetXDp: Float,
    val depthRimOffsetYDp: Float,
    val depthRimAlpha: Float,
    val specularRimOffsetXDp: Float,
    val specularRimOffsetYDp: Float,
    val specularRimAlpha: Float,
    val parallaxXDp: Float,
    val parallaxYDp: Float,
    val foregroundScale: Float
)

/**
 * Pure-Kotlin math for seamless ~14dp 3D extruded console blocks (with cos(tilt) foreshortening
 * compensation so on-screen projected wall depth stays consistent) and spotlight-reactive 3D
 * hardware icon relief across Carousel and Grid views.
 */
object ConsoleHardware3DReliefMath {
    const val CONSOLE_3D_DEPTH_DP = 14f
    const val MAX_LOCAL_EXTRUSION_DP = 22f
    const val GRID_FOCUSED_3D_LIP_DP = 3.6f
    const val GRID_UNFOCUSED_3D_LIP_DP = 1.8f

    /**
     * Always bakes 3D hardware relief once during Coil IO decode (`ConsoleHardware3DReliefTransformation`)
     * instead of attaching per-frame API 33 `RenderEffect` FBOs to every visible card, eliminating
     * mid-frame Adreno GMEM resolves and ~50 MB of excess offscreen VRAM without any visual quality loss.
     */
    fun shouldUseGpuHardwareRelief(sdkInt: Int): Boolean = false

    fun solveProjected3dDepthDp(
        tiltDeg: Float,
        depthDp: Float = CONSOLE_3D_DEPTH_DP
    ): Float {
        val absTilt = abs(tiltDeg).coerceIn(0f, 85f)
        if (absTilt < 1.2f || depthDp <= 0f) return 0f
        val sinT = sin(absTilt * (PI.toFloat() / 180f))
        return (depthDp * sinT).coerceIn(0f, depthDp)
    }

    /**
     * Converts desired projected screen-space wall thickness into local card-plane extrusion px
     * compensating for `graphicsLayer` `cos(tilt)` foreshortening.
     */
    fun solveLocalPlaneExtrusionPx(
        tiltDeg: Float,
        density: Float,
        depthDp: Float = CONSOLE_3D_DEPTH_DP
    ): Float {
        if (density <= 0f || depthDp <= 0f) return 0f
        val projectedDp = solveProjected3dDepthDp(tiltDeg, depthDp)
        if (projectedDp <= 0f) return 0f
        val absTiltRad = abs(tiltDeg).coerceIn(0f, 75f) * (PI.toFloat() / 180f)
        val cosT = cos(absTiltRad).coerceAtLeast(0.2588f)
        val localDp = (projectedDp / cosT).coerceIn(0f, MAX_LOCAL_EXTRUSION_DP)
        return localDp * density
    }

    fun sampleForCarousel(
        offset: Float,
        tiltDeg: Float,
        spotlightIntensity: Float,
        isHorizontal: Boolean,
        isLightTheme: Boolean,
        reduceMotion: Boolean
    ): HardwareReliefSample {
        val absOffset = abs(offset)
        val spot = if (isLightTheme) 0f else spotlightIntensity.coerceIn(0f, 1f)
        val centerRaw = (1f - (absOffset / 0.90f)).coerceIn(0f, 1f)
        val centerFocus = centerRaw * centerRaw * (3f - 2f * centerRaw)
        val spillRaw = (1f - (absOffset / 1.55f)).coerceIn(0f, 1f)
        val spillFocus = spillRaw * spillRaw * (3f - 2f * spillRaw)

        val normTilt = (abs(tiltDeg) / 50f).coerceIn(0f, 1f)
        val tiltRad = tiltDeg.coerceIn(-60f, 60f) * (PI.toFloat() / 180f)
        val sinTilt = if (reduceMotion) 0f else sin(tiltRad)

        val dirOutX = if (isHorizontal) (offset / 2.2f).coerceIn(-1f, 1f) else 0.15f
        val shadowOffsetXDp = if (reduceMotion) 1.5f else (1.2f + dirOutX * 3.0f - sinTilt * 1.4f)
        val shadowOffsetYDp = if (reduceMotion) 4.0f else (4.2f + 1.8f * centerFocus + abs(sinTilt) * 1.0f)
        val shadowAlpha = if (isLightTheme) {
            (0.16f + 0.08f * centerFocus).coerceIn(0f, 0.28f)
        } else {
            (0.30f + 0.22f * centerFocus * spot + 0.06f * spillFocus).coerceIn(0f, 0.56f)
        }

        val depthRimOffsetXDp = if (reduceMotion) {
            0.9f
        } else if (isHorizontal) {
            (-sinTilt * 2.1f).coerceIn(-2.2f, 2.2f)
        } else {
            0.45f
        }
        val depthRimOffsetYDp = if (reduceMotion) {
            1.6f
        } else if (isHorizontal) {
            1.65f + 0.35f * centerFocus
        } else {
            (1.3f + sinTilt * 1.4f).coerceIn(0.6f, 2.8f)
        }
        val depthRimAlpha = if (isLightTheme) {
            0.22f
        } else {
            (0.36f + 0.16f * centerFocus + 0.08f * normTilt).coerceIn(0f, 0.62f)
        }

        // Gate specular catchlight rim strictly under spotlight & ±1 inner spill so outer wings stay zero-grey.
        val litFactor = (centerFocus + 0.42f * spillFocus * (1f - centerFocus)) * spot
        val specularRimAlpha = if (isLightTheme) {
            (0.14f + 0.18f * centerFocus).coerceIn(0f, 0.36f)
        } else {
            (0.46f * litFactor).coerceIn(0f, 0.48f)
        }
        val specularRimOffsetXDp = if (reduceMotion) {
            -0.6f
        } else if (isHorizontal) {
            (-offset.coerceIn(-1.2f, 1.2f) * 0.9f + sinTilt * 0.55f).coerceIn(-1.4f, 1.4f)
        } else {
            -0.45f
        }
        val specularRimOffsetYDp = if (reduceMotion) -0.9f else -1.15f

        val parallaxXDp = if (reduceMotion) {
            0f
        } else if (isHorizontal) {
            (sinTilt * 3.8f).coerceIn(-4.2f, 4.2f)
        } else {
            0f
        }
        val parallaxYDp = if (reduceMotion) {
            0f
        } else if (isHorizontal) {
            -1.4f * centerFocus
        } else {
            (sinTilt * 2.6f - 1.0f * centerFocus).coerceIn(-3.2f, 3.2f)
        }
        val foregroundScale = if (reduceMotion) 1f else 1f + 0.04f * centerFocus

        return HardwareReliefSample(
            shadowOffsetXDp = shadowOffsetXDp,
            shadowOffsetYDp = shadowOffsetYDp,
            shadowAlpha = shadowAlpha,
            depthRimOffsetXDp = depthRimOffsetXDp,
            depthRimOffsetYDp = depthRimOffsetYDp,
            depthRimAlpha = depthRimAlpha,
            specularRimOffsetXDp = specularRimOffsetXDp,
            specularRimOffsetYDp = specularRimOffsetYDp,
            specularRimAlpha = specularRimAlpha,
            parallaxXDp = parallaxXDp,
            parallaxYDp = parallaxYDp,
            foregroundScale = foregroundScale
        )
    }

    fun sampleForGrid(
        focusProgress: Float,
        spotlightIntensity: Float,
        isLightTheme: Boolean,
        reduceMotion: Boolean
    ): HardwareReliefSample {
        val fp = focusProgress.coerceIn(0f, 1f)
        val spot = if (isLightTheme) 0f else spotlightIntensity.coerceIn(0f, 1f)
        val lit = fp * spot
        return HardwareReliefSample(
            shadowOffsetXDp = 1.4f,
            shadowOffsetYDp = 3.2f + 1.8f * fp,
            shadowAlpha = if (isLightTheme) {
                (0.14f + 0.08f * fp).coerceIn(0f, 0.24f)
            } else {
                (0.28f + 0.22f * fp).coerceIn(0f, 0.52f)
            },
            depthRimOffsetXDp = 0.35f,
            depthRimOffsetYDp = 1.35f + 0.55f * fp,
            depthRimAlpha = if (isLightTheme) 0.18f else (0.34f + 0.14f * fp).coerceIn(0f, 0.50f),
            specularRimOffsetXDp = -0.55f,
            specularRimOffsetYDp = -0.95f,
            specularRimAlpha = if (isLightTheme) {
                (0.10f + 0.16f * fp).coerceIn(0f, 0.28f)
            } else {
                (0.42f * lit).coerceIn(0f, 0.44f)
            },
            parallaxXDp = 0f,
            parallaxYDp = if (reduceMotion) 0f else -1.1f * fp,
            foregroundScale = if (reduceMotion) 1f else 1f + 0.035f * fp
        )
    }
}

/**
 * One-time Coil worker-thread 3D relief & normal-shading pass over transparent console hardware
 * cutouts. Builds a blended height map from a 3-pixel edge bevel dome (so curved shells, grips,
 * and wires catch studio overhead light) plus local luminance micro-detail (so vents, buttons,
 * cartridge slots, and D-pads gain subtle embossed relief while preserving true hue and alpha).
 */
object ConsoleHardware3DReliefTransformation : Transformation {
    override val cacheKey: String = "arcds_console_hw_3d_relief_v1"

    private const val LIGHT_X = -0.22f
    private const val LIGHT_Y = -0.68f
    private const val LIGHT_Z = 0.70f

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        if (w < 8 || h < 8) return input

        val src = if (input.config == Bitmap.Config.ARGB_8888) {
            input
        } else {
            input.copy(Bitmap.Config.ARGB_8888, false) ?: return input
        }
        val total = w * h
        val pixels = IntArray(total)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        if (src !== input) src.recycle()

        // 1. Alpha mask (edge distance seed) + luminance buffer (3 arrays total instead of 6)
        val edgeDist = ByteArray(total)
        val heightMap = FloatArray(total)
        var anyOpaque = false
        for (i in 0 until total) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            if (a > 12) {
                edgeDist[i] = 3
                anyOpaque = true
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                heightMap[i] = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            }
        }
        if (!anyOpaque) return input

        // 2. Bounded 3-pixel integer chamfer bevel distance map
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val idx = row + x
                var d = edgeDist[idx].toInt()
                if (d == 0) continue
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    d = 1
                } else {
                    val left = edgeDist[idx - 1].toInt() + 1
                    if (left < d) d = left
                    val up = edgeDist[idx - w].toInt() + 1
                    if (up < d) d = up
                }
                edgeDist[idx] = d.toByte()
            }
        }
        for (y in h - 1 downTo 0) {
            val row = y * w
            for (x in w - 1 downTo 0) {
                val idx = row + x
                var d = edgeDist[idx].toInt()
                if (d == 0) continue
                if (x < w - 1) {
                    val right = edgeDist[idx + 1].toInt() + 1
                    if (right < d) d = right
                }
                if (y < h - 1) {
                    val down = edgeDist[idx + w].toInt() + 1
                    if (down < d) d = down
                }
                edgeDist[idx] = d.toByte()
            }
        }

        // 3. Height map blending smooth edge dome (0..0.60) + local luminance micro-detail (0..0.40) in-place
        val domeScale = 0.60f / 3f
        for (i in 0 until total) {
            val ed = edgeDist[i].toInt()
            if (ed == 0) continue
            heightMap[i] = (ed * domeScale) + heightMap[i] * 0.40f
        }

        // 4. Sobel normal shading written in-place into pixels[] (no neighbor reads from pixels[])
        val lightMag = sqrt(LIGHT_X * LIGHT_X + LIGHT_Y * LIGHT_Y + LIGHT_Z * LIGHT_Z)
        val lx = LIGHT_X / lightMag
        val ly = LIGHT_Y / lightMag
        val lz = LIGHT_Z / lightMag

        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val ed = edgeDist[idx].toInt()
                if (ed == 0) continue
                val tl = heightMap[idx - w - 1]
                val tc = heightMap[idx - w]
                val tr = heightMap[idx - w + 1]
                val ml = heightMap[idx - 1]
                val mr = heightMap[idx + 1]
                val bl = heightMap[idx + w - 1]
                val bc = heightMap[idx + w]
                val br = heightMap[idx + w + 1]

                val gx = (tr + 2f * mr + br) - (tl + 2f * ml + bl)
                val gy = (bl + 2f * bc + br) - (tl + 2f * tc + tr)

                // Scale slope moderately so micro-textures feel crisp without harsh plastic banding
                val nx = -gx * 1.15f
                val ny = -gy * 1.15f
                val nz = 1.0f
                val invLen = 1f / sqrt(nx * nx + ny * ny + nz * nz)
                val ndotl = (nx * lx + ny * ly + nz * lz) * invLen
                val delta = ndotl - lz

                val shadeGain = when {
                    delta >= 0f -> 1f + (delta * 0.34f).coerceAtMost(0.13f)
                    else -> 1f + (delta * 0.28f).coerceAtLeast(-0.12f)
                }

                // Subtle extra ambient occlusion along underside chamfer facing away from overhead light
                val bevelAo = if (ed <= 2 && ny > 0.12f) {
                    (1f - (ny * 0.08f).coerceAtMost(0.06f))
                } else {
                    1f
                }
                val factor = shadeGain * bevelAo
                val c = pixels[idx]
                val a = (c ushr 24) and 0xFF
                var r = ((c ushr 16) and 0xFF) * factor
                var g = ((c ushr 8) and 0xFF) * factor
                var b = (c and 0xFF) * factor

                // Gentle specular crest lift on strong upward-facing ridges (preserves hue cleanly)
                if (delta > 0.08f) {
                    val specLift = ((delta - 0.08f) * 28f).coerceAtMost(14f)
                    r += specLift
                    g += specLift
                    b += specLift
                }

                val ri = max(0, min(255, r.roundToInt()))
                val gi = max(0, min(255, g.roundToInt()))
                val bi = max(0, min(255, b.roundToInt()))
                pixels[idx] = (a shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        }

        return if (input.isMutable && input.config == Bitmap.Config.ARGB_8888) {
            input.setPixels(pixels, 0, w, 0, 0, w, h)
            input
        } else {
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        }
    }
}

private const val CONSOLE_HARDWARE_3D_RELIEF_AGSL = """
    uniform shader uContent;
    uniform float2 uShadowOffset;
    uniform float uShadowAlpha;
    uniform float2 uDepthOffset;
    uniform float uDepthAlpha;
    uniform float3 uDepthColor;
    uniform float2 uSpecOffset;
    uniform float uSpecAlpha;
    uniform float3 uSpecColor;
    uniform float uStepPx;

    half4 main(float2 fragCoord) {
        half4 fg = uContent.eval(fragCoord);

        // 1. Single-pass GPU 4-tap bevel & luminance micro-relief lighting on opaque hardware pixels
        if (fg.a > 0.04) {
            half4 cL = uContent.eval(fragCoord + float2(-uStepPx, 0.0));
            half4 cR = uContent.eval(fragCoord + float2(uStepPx, 0.0));
            half4 cU = uContent.eval(fragCoord + float2(0.0, -uStepPx));
            half4 cD = uContent.eval(fragCoord + float2(0.0, uStepPx));

            float aL = float(cL.a);
            float aR = float(cR.a);
            float aU = float(cU.a);
            float aD = float(cD.a);

            float lL = dot(float3(cL.rgb), float3(0.299, 0.587, 0.114));
            float lR = dot(float3(cR.rgb), float3(0.299, 0.587, 0.114));
            float lU = dot(float3(cU.rgb), float3(0.299, 0.587, 0.114));
            float lD = dot(float3(cD.rgb), float3(0.299, 0.587, 0.114));

            float hL = aL * 0.60 + lL * 0.40;
            float hR = aR * 0.60 + lR * 0.40;
            float hU = aU * 0.60 + lU * 0.40;
            float hD = aD * 0.60 + lD * 0.40;

            float nx = -(hR - hL) * 1.15;
            float ny = -(hD - hU) * 1.15;
            float nz = 1.0;
            float invLen = 1.0 / sqrt(nx * nx + ny * ny + nz * nz);
            float ndotl = (nx * -0.22 + ny * -0.68 + nz * 0.70) * invLen;
            float delta = ndotl - 0.70;

            float gain = delta >= 0.0
                ? (1.0 + min(delta * 0.34, 0.13))
                : (1.0 + max(delta * 0.28, -0.12));
            float bevelAo = (ny > 0.12 && (aL + aR + aU + aD) < 3.8)
                ? (1.0 - min(ny * 0.08, 0.06))
                : 1.0;
            float factor = gain * bevelAo;
            float3 litRgb = float3(fg.rgb) * factor;
            if (delta > 0.08) {
                float specLift = min((delta - 0.08) * 0.11, 0.055) * float(fg.a);
                litRgb += uSpecColor * specLift;
            }
            fg = half4(half3(min(litRgb, float3(fg.a))), fg.a);
        }

        // 2. Back-to-front premultiplied composite: drop shadow -> depth rim -> specular rim -> foreground
        float3 accRgb = float3(0.0);
        float accA = 0.0;

        if (uShadowAlpha > 0.005) {
            float sa = float(uContent.eval(fragCoord - uShadowOffset).a) * uShadowAlpha;
            accA = sa;
        }
        if (uDepthAlpha > 0.005) {
            float da = float(uContent.eval(fragCoord - uDepthOffset).a) * uDepthAlpha;
            accRgb = uDepthColor * da + accRgb * (1.0 - da);
            accA = da + accA * (1.0 - da);
        }
        if (uSpecAlpha > 0.005) {
            float pa = float(uContent.eval(fragCoord - uSpecOffset).a) * uSpecAlpha;
            accRgb = uSpecColor * pa + accRgb * (1.0 - pa);
            accA = pa + accA * (1.0 - pa);
        }

        float3 outRgb = float3(fg.rgb) + accRgb * (1.0 - float(fg.a));
        float outA = float(fg.a) + accA * (1.0 - float(fg.a));
        return half4(half3(clamp(outRgb, 0.0, 1.0)), half(clamp(outA, 0.0, 1.0)));
    }
"""

/**
 * Per-slot cache wrapping the API 33+ GPU 3D hardware relief `RenderEffect`. Quantizes shader
 * uniforms so settled cards reuse the exact native `RenderEffect` with zero per-frame allocations.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class HardwareReliefGpuEffectCache {
    private val shader = runCatching { RuntimeShader(CONSOLE_HARDWARE_3D_RELIEF_AGSL) }.getOrNull()
    private var lastKey: Long = Long.MIN_VALUE
    private var lastColorsKey: Long = Long.MIN_VALUE
    private var cachedEffect: RenderEffect? = null

    fun resolve(
        sample: HardwareReliefSample,
        depthTint: Color,
        specTint: Color,
        density: Float
    ): RenderEffect? {
        val activeShader = shader ?: return null
        val shX = qPx(sample.shadowOffsetXDp * density)
        val shY = qPx(sample.shadowOffsetYDp * density)
        val shA = qAlpha(sample.shadowAlpha)
        val dpX = qPx(sample.depthRimOffsetXDp * density)
        val dpY = qPx(sample.depthRimOffsetYDp * density)
        val dpA = qAlpha(sample.depthRimAlpha)
        val spX = qPx(sample.specularRimOffsetXDp * density)
        val spY = qPx(sample.specularRimOffsetYDp * density)
        val spA = qAlpha(sample.specularRimAlpha)
        val stepPx = (1.35f * density).coerceIn(1f, 3.5f)

        var key = 17L
        key = key * 31L + (shX * 4f).roundToInt()
        key = key * 31L + (shY * 4f).roundToInt()
        key = key * 31L + (shA * 50f).roundToInt()
        key = key * 31L + (dpX * 4f).roundToInt()
        key = key * 31L + (dpY * 4f).roundToInt()
        key = key * 31L + (dpA * 50f).roundToInt()
        key = key * 31L + (spX * 4f).roundToInt()
        key = key * 31L + (spY * 4f).roundToInt()
        key = key * 31L + (spA * 50f).roundToInt()
        val colorsKey = (depthTint.value.toLong() * 31L) + specTint.value.toLong()

        val existing = cachedEffect
        if (existing != null && key == lastKey && colorsKey == lastColorsKey) {
            return existing
        }

        val built = runCatching {
            activeShader.setFloatUniform("uShadowOffset", shX, shY)
            activeShader.setFloatUniform("uShadowAlpha", shA)
            activeShader.setFloatUniform("uDepthOffset", dpX, dpY)
            activeShader.setFloatUniform("uDepthAlpha", dpA)
            activeShader.setFloatUniform("uDepthColor", depthTint.red, depthTint.green, depthTint.blue)
            activeShader.setFloatUniform("uSpecOffset", spX, spY)
            activeShader.setFloatUniform("uSpecAlpha", spA)
            activeShader.setFloatUniform("uSpecColor", specTint.red, specTint.green, specTint.blue)
            activeShader.setFloatUniform("uStepPx", stepPx)
            AndroidRenderEffect.createRuntimeShaderEffect(activeShader, "uContent").asComposeRenderEffect()
        }.getOrNull() ?: return null

        lastKey = key
        lastColorsKey = colorsKey
        cachedEffect = built
        return built
    }

    private fun qPx(value: Float): Float = (value * 4f).roundToInt() / 4f
    private fun qAlpha(value: Float): Float = ((value.coerceIn(0f, 1f) * 50f).roundToInt() / 50f)
}

