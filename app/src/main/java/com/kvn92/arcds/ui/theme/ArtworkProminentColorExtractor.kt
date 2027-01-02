package com.kvn92.arcds.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * Extracts a vibrant, contrasting prominent hue from game box art so animated backdrops can pair
 * the console's primary color (~60%) with the active game's prominent accent (~40%).
 *
 * Pure-Kotlin HSV math keeps extraction directly testable on the JVM without Robolectric.
 */
object ArtworkProminentColorExtractor {

    private const val MAX_CACHE_ENTRIES = 320
    private const val HUE_BINS = 24
    private const val MIN_CONTRAST_HUE_DELTA_DEG = 28f
    private const val MIN_SECONDARY_WEIGHT_RATIO = 0.14f

    private val cache = ConcurrentHashMap<String, Color>()

    private fun cacheKey(artUrl: String, consolePrimaryAccent: Color): String {
        val rgbHex = consolePrimaryAccent.toArgb().toUInt().toString(16)
        return "$artUrl|#$rgbHex"
    }

    fun peekCached(artUrl: String, consolePrimaryAccent: Color): Color? =
        cache[cacheKey(artUrl, consolePrimaryAccent)]

    fun clearCacheForTests() {
        cache.clear()
    }

    /**
     * Ranks 24 HSV hue bins over interior opaque saturated pixels and returns a normalized
     * vibrant color. If the #1 hue sits within 28 degrees of [consolePrimaryAccent], picks the
     * strongest #2/#3 contrasting bin when it carries at least 14% of #1's weight.
     */
    fun extractContrastingProminentColor(
        pixels: IntArray,
        width: Int,
        height: Int,
        consolePrimaryAccent: Color
    ): Color? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null

        val useMargin = width >= 8 && height >= 8
        val startX = if (useMargin) (width * 0.06f).toInt() else 0
        val endX = if (useMargin) (width * 0.94f).toInt().coerceAtLeast(startX + 1) else width
        val startY = if (useMargin) (height * 0.06f).toInt() else 0
        val endY = if (useMargin) (height * 0.94f).toInt().coerceAtLeast(startY + 1) else height

        val weights = FloatArray(HUE_BINS)
        val sumCos = FloatArray(HUE_BINS)
        val sumSin = FloatArray(HUE_BINS)
        val sumSat = FloatArray(HUE_BINS)
        val sumVal = FloatArray(HUE_BINS)
        val hsv = FloatArray(3)

        for (y in startY until endY) {
            val rowOffset = y * width
            for (x in startX until endX) {
                val argb = pixels[rowOffset + x]
                val alpha = (argb ushr 24) and 0xFF
                if (alpha < 128) continue

                val r = ((argb ushr 16) and 0xFF) / 255f
                val g = ((argb ushr 8) and 0xFF) / 255f
                val b = (argb and 0xFF) / 255f
                rgbToHsv(r, g, b, hsv)

                val hDeg = hsv[0]
                val s = hsv[1]
                val v = hsv[2]

                // Reject near-black shadows, washed-out white glare, and muddy low-chroma greys.
                if (v < 0.16f) continue
                if (v > 0.93f && s < 0.22f) continue
                if (s < 0.18f) continue

                val bin = ((hDeg / 360f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
                val w = s.pow(1.30f) * v.pow(0.85f)
                val hRad = Math.toRadians(hDeg.toDouble())
                weights[bin] += w
                sumCos[bin] += (cos(hRad) * w).toFloat()
                sumSin[bin] += (sin(hRad) * w).toFloat()
                sumSat[bin] += s * w
                sumVal[bin] += v * w
            }
        }

        val rankedBins = (0 until HUE_BINS)
            .filter { weights[it] > 0f }
            .sortedByDescending { weights[it] }
        if (rankedBins.isEmpty()) return null

        val consoleHsv = FloatArray(3)
        rgbToHsv(
            consolePrimaryAccent.red,
            consolePrimaryAccent.green,
            consolePrimaryAccent.blue,
            consoleHsv
        )
        val consoleHue = consoleHsv[0]
        val consoleSat = consoleHsv[1]

        fun binMeanHue(bin: Int): Float {
            val angleDeg = Math.toDegrees(atan2(sumSin[bin].toDouble(), sumCos[bin].toDouble())).toFloat()
            return ((angleDeg % 360f) + 360f) % 360f
        }

        val topBin = rankedBins[0]
        val topWeight = weights[topBin]
        var chosenBin = topBin
        if (consoleSat >= 0.18f && hueDeltaDeg(binMeanHue(topBin), consoleHue) < MIN_CONTRAST_HUE_DELTA_DEG) {
            val limit = minOf(3, rankedBins.size)
            for (rank in 1 until limit) {
                val candidate = rankedBins[rank]
                if (weights[candidate] < topWeight * MIN_SECONDARY_WEIGHT_RATIO) break
                if (hueDeltaDeg(binMeanHue(candidate), consoleHue) >= MIN_CONTRAST_HUE_DELTA_DEG) {
                    chosenBin = candidate
                    break
                }
            }
        }

        val totalW = weights[chosenBin]
        if (totalW <= 0f) return null
        val hue = binMeanHue(chosenBin)
        val normSat = (sumSat[chosenBin] / totalW).coerceIn(0.58f, 0.90f)
        val normVal = (sumVal[chosenBin] / totalW).coerceIn(0.68f, 0.95f)
        return hsvToColor(hue, normSat, normVal)
    }

    suspend fun loadAndExtract(
        context: Context,
        artUrl: String,
        consolePrimaryAccent: Color
    ): Color? {
        if (artUrl.isBlank()) return null
        val key = cacheKey(artUrl, consolePrimaryAccent)
        cache[key]?.let { return it }

        return withContext(Dispatchers.Default) {
            cache[key]?.let { return@withContext it }
            val result = runCatching {
                val req = ImageRequest.Builder(context)
                    .data(artUrl)
                    .size(32, 32)
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    .bitmapConfig(Bitmap.Config.ARGB_8888)
                    .build()
                val res = context.imageLoader.execute(req)
                val bmp = ((res as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                    ?: return@runCatching null
                val sw = bmp.width.coerceAtLeast(1)
                val sh = bmp.height.coerceAtLeast(1)
                val sampleBmp = if (bmp.config == Bitmap.Config.ARGB_8888) {
                    bmp
                } else {
                    bmp.copy(Bitmap.Config.ARGB_8888, false) ?: return@runCatching null
                }
                val pixels = IntArray(sw * sh)
                sampleBmp.getPixels(pixels, 0, sw, 0, 0, sw, sh)
                if (sampleBmp !== bmp) sampleBmp.recycle()
                extractContrastingProminentColor(pixels, sw, sh, consolePrimaryAccent)
            }.getOrNull()

            if (result != null) {
                if (cache.size >= MAX_CACHE_ENTRIES) {
                    val toRemove = cache.keys.take(MAX_CACHE_ENTRIES / 4)
                    toRemove.forEach { cache.remove(it) }
                }
                cache[key] = result
            }
            result
        }
    }

    internal fun hueDeltaDeg(h1: Float, h2: Float): Float {
        val diff = abs((((h1 - h2) % 360f) + 360f) % 360f)
        return if (diff > 180f) 360f - diff else diff
    }

    internal fun rgbToHsv(r: Float, g: Float, b: Float, out: FloatArray) {
        val maxC = maxOf(r, maxOf(g, b))
        val minC = minOf(r, minOf(g, b))
        val delta = maxC - minC

        val h = when {
            delta <= 0.00001f -> 0f
            maxC == r -> 60f * ((((g - b) / delta) % 6f + 6f) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        val s = if (maxC <= 0.00001f) 0f else delta / maxC
        out[0] = ((h % 360f) + 360f) % 360f
        out[1] = s.coerceIn(0f, 1f)
        out[2] = maxC.coerceIn(0f, 1f)
    }

    internal fun hsvToColor(hDeg: Float, s: Float, v: Float): Color {
        val h = (((hDeg % 360f) + 360f) % 360f) / 60f
        val c = v * s
        val x = c * (1f - abs((h % 2f) - 1f))
        val m = v - c
        val sector = floor(h).toInt()
        val (r1, g1, b1) = when (sector) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
}

/**
 * Pairs [baseStyle]'s console primary color (~60%) with a contrasting prominent hue extracted
 * from the active game's box art (~40%), crossfading smoothly across selections.
 */
@Composable
fun rememberConsoleAndGameBackdropStyle(
    baseStyle: PlatformVisualStyle,
    gameArtUrl: String?,
    reduceMotion: Boolean = false
): PlatformVisualStyle {
    val context = LocalContext.current
    val cleanedUrl = gameArtUrl?.takeIf { it.isNotBlank() }
    var extractedSecondary by remember(cleanedUrl, baseStyle.primaryAccent) {
        mutableStateOf(
            cleanedUrl?.let { ArtworkProminentColorExtractor.peekCached(it, baseStyle.primaryAccent) }
        )
    }

    LaunchedEffect(cleanedUrl, baseStyle.primaryAccent, context) {
        if (cleanedUrl == null) {
            extractedSecondary = null
            return@LaunchedEffect
        }
        val cached = ArtworkProminentColorExtractor.peekCached(cleanedUrl, baseStyle.primaryAccent)
        if (cached != null) {
            extractedSecondary = cached
            return@LaunchedEffect
        }
        extractedSecondary = ArtworkProminentColorExtractor.loadAndExtract(
            context = context,
            artUrl = cleanedUrl,
            consolePrimaryAccent = baseStyle.primaryAccent
        )
    }

    val targetSecondary = extractedSecondary ?: baseStyle.secondaryAccent
    val animatedSecondary by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 420),
        label = "consoleGameBackdropSecondary"
    )
    return remember(baseStyle, animatedSecondary) {
        baseStyle.copy(secondaryAccent = animatedSecondary)
    }
}
