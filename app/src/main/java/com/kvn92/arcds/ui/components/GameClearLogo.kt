package com.kvn92.arcds.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Precision
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.os.Build
import coil.size.Size as CoilSize
import coil.transform.Transformation
import com.kvn92.arcds.ui.theme.LocalConsoleTheme
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Equal-area optical sizing presets for scraped Game Clear Logos so square crests,
 * standard wordmarks, and ultra-wide banners all render at one balanced visual weight.
 */
enum class GameClearLogoPreset(
    val targetAreaDp2: Float,
    val minHeightDp: Float,
    val maxHeightDp: Float,
    val maxWidthDp: Float,
    val slotHeightDp: Float
) {
    CAROUSEL_TOP_HORIZONTAL(
        targetAreaDp2 = 16_800f,
        minHeightDp = 48f,
        maxHeightDp = 86f,
        maxWidthDp = 420f,
        slotHeightDp = 86f
    ),
    CAROUSEL_TOP_VERTICAL(
        targetAreaDp2 = 8_200f,
        minHeightDp = 36f,
        maxHeightDp = 62f,
        maxWidthDp = 276f,
        slotHeightDp = 62f
    ),
    COMPANION_DOSSIER(
        targetAreaDp2 = 16_200f,
        minHeightDp = 52f,
        maxHeightDp = 98f,
        maxWidthDp = 420f,
        slotHeightDp = 94f
    ),
    SPLIT_PANE_HEADER(
        targetAreaDp2 = 7_400f,
        minHeightDp = 34f,
        maxHeightDp = 58f,
        maxWidthDp = 280f,
        slotHeightDp = 58f
    ),
    TILE_OVERLAY(
        targetAreaDp2 = 2_100f,
        minHeightDp = 18f,
        maxHeightDp = 28f,
        maxWidthDp = 140f,
        slotHeightDp = 28f
    ),
    COMPACT_HUD(
        targetAreaDp2 = 1_850f,
        minHeightDp = 18f,
        maxHeightDp = 26f,
        maxWidthDp = 168f,
        slotHeightDp = 26f
    )
}

/**
 * Pure-Kotlin equal-area Game Clear Logo box sizing math.
 * Free of Android/Compose imports for JVM unit testing.
 */
object GameClearLogoSizing {
    const val DEFAULT_ASPECT_RATIO: Float = 3.2f
    const val MIN_ASPECT_RATIO: Float = 0.65f
    const val MAX_ASPECT_RATIO: Float = 12.0f

    fun computeBoxDp(
        aspectRatio: Float,
        preset: GameClearLogoPreset,
        maxWidthOverrideDp: Float? = null,
        maxHeightOverrideDp: Float? = null
    ): Pair<Float, Float> {
        val safeAr = if (aspectRatio.isFinite() && aspectRatio > 0f) {
            aspectRatio.coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
        } else {
            DEFAULT_ASPECT_RATIO
        }
        val effMaxW = if (maxWidthOverrideDp != null && maxWidthOverrideDp.isFinite() && maxWidthOverrideDp > 24f) {
            minOf(preset.maxWidthDp, maxWidthOverrideDp)
        } else {
            preset.maxWidthDp
        }
        val effMaxH = if (maxHeightOverrideDp != null && maxHeightOverrideDp.isFinite() && maxHeightOverrideDp > 14f) {
            minOf(preset.maxHeightDp, maxHeightOverrideDp)
        } else {
            preset.maxHeightDp
        }
        val effMinH = preset.minHeightDp.coerceAtMost(effMaxH)
        val capScale = minOf(effMaxW / preset.maxWidthDp, effMaxH / preset.maxHeightDp).coerceIn(0.35f, 1f)
        val scaledArea = preset.targetAreaDp2 * (capScale * capScale)
        var h = sqrt(scaledArea / safeAr).coerceIn(effMinH, effMaxH)
        var w = h * safeAr
        if (w > effMaxW) {
            w = effMaxW
            h = (w / safeAr).coerceAtLeast(effMinH * 0.65f)
        }
        return w to h
    }
}

/**
 * Thread-safe cache of alpha-trimmed Game Clear Logo aspect ratios keyed by logo URL.
 */
object GameLogoAspectCache {
    private const val MAX_ENTRIES = 512
    private val cache = ConcurrentHashMap<String, Float>()

    fun get(logoUrl: String?): Float? {
        val key = logoUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return cache[key]
    }

    fun put(logoUrl: String?, aspectRatio: Float) {
        val key = logoUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (!aspectRatio.isFinite() || aspectRatio <= 0.1f || aspectRatio >= 20f) return
        if (cache.size >= MAX_ENTRIES && !cache.containsKey(key)) {
            cache.clear()
        }
        cache[key] = aspectRatio
    }

    fun clear() {
        cache.clear()
    }
}

/**
 * Pure-Kotlin smart logo contrast analyzer: skips outlining logos that are already 100% pure
 * high-contrast white (on Dark/OLED) or 100% pure black (on Light), and outlines all colored,
 * dark-ink, light-ink, or multi-tone logos with a razor-thin ~1px opposite-contrast border.
 */
object GameLogoOutlinePolicy {
    fun needsThinContrastOutline(
        minOpaqueLuma: Float,
        maxOpaqueLuma: Float,
        isLightSurface: Boolean
    ): Boolean = if (isLightSurface) {
        // Pure dark/black wordmarks on Light stay sharp & unbloated; anything lighter gets a thin black edge.
        maxOpaqueLuma > 0.16f
    } else {
        // Pure white wordmarks on Dark/OLED stay sharp & unbloated; anything darker/colored gets a thin white edge.
        minOpaqueLuma < 0.88f
    }
}

internal class GameLogoSmartTrimAndOutlineTransformation(
    private val isLightSurface: Boolean
) : Transformation {
    override val cacheKey: String = "arcds_game_logo_smart_outline_v1_light=$isLightSurface"

    override suspend fun transform(input: Bitmap, size: CoilSize): Bitmap {
        val trimmed = AlphaTrimTransformation.transform(input, size)
        val w = trimmed.width
        val h = trimmed.height
        if (w <= 4 || h <= 4) return trimmed

        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            trimmed.config == Bitmap.Config.HARDWARE
        val needsSoftwareCopy = isHardware || trimmed.config != Bitmap.Config.ARGB_8888
        val src = if (needsSoftwareCopy) {
            trimmed.copy(Bitmap.Config.ARGB_8888, false) ?: return trimmed
        } else {
            trimmed
        }

        return try {
            // Fast stride-sampled luminance range check across opaque pixels
            val stepX = (w / 48).coerceAtLeast(1)
            val stepY = (h / 24).coerceAtLeast(1)
            val rowBuf = IntArray(w)
            var minLuma = 1f
            var maxLuma = 0f
            var sawOpaque = false
            var y = 0
            while (y < h) {
                src.getPixels(rowBuf, 0, w, 0, y, w, 1)
                var x = 0
                while (x < w) {
                    val c = rowBuf[x]
                    val a = (c ushr 24) and 0xFF
                    if (a >= 140) {
                        sawOpaque = true
                        val r = ((c ushr 16) and 0xFF) / 255f
                        val g = ((c ushr 8) and 0xFF) / 255f
                        val b = (c and 0xFF) / 255f
                        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                        if (luma < minLuma) minLuma = luma
                        if (luma > maxLuma) maxLuma = luma
                    }
                    x += stepX
                }
                y += stepY
            }
            if (!sawOpaque || !GameLogoOutlinePolicy.needsThinContrastOutline(minLuma, maxLuma, isLightSurface)) {
                return if (needsSoftwareCopy && src !== trimmed) src.copy(Bitmap.Config.ARGB_8888, false) ?: trimmed else trimmed
            }

            val outlineColorArgb = if (isLightSurface) 0xDC0B0F19.toInt() else 0xDCFFFFFF.toInt()
            val radiusPx = (h * 0.013f).coerceIn(1.3f, 2.3f)
            val pad = radiusPx.roundToInt() + 2
            val outW = w + pad * 2
            val outH = h + pad * 2
            val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(output)

            val outlinePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(outlineColorArgb, PorterDuff.Mode.SRC_IN)
                alpha = AndroidColor.alpha(outlineColorArgb)
            }
            val sampleCount = 12
            val stepRad = (2.0 * PI) / sampleCount
            for (i in 0 until sampleCount) {
                val angle = i * stepRad
                val dx = (cos(angle) * radiusPx).toFloat()
                val dy = (sin(angle) * radiusPx).toFloat()
                canvas.drawBitmap(src, pad + dx, pad + dy, outlinePaint)
            }
            val fgPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(src, pad.toFloat(), pad.toFloat(), fgPaint)
            output
        } finally {
            if (needsSoftwareCopy && src !== trimmed) {
                src.recycle()
            }
            if (trimmed !== input) {
                trimmed.recycle()
            }
        }
    }
}

/**
 * Shared alpha-trimmed, equal-area Game Clear Logo renderer with smart ultra-thin 1px contrast borders.
 * Reads the trimmed intrinsic size synchronously on `Success` so the first drawn frame
 * immediately renders at the normalized `(widthDp, heightDp)` with zero 1-frame size pop.
 */
@Composable
fun NormalizedGameClearLogo(
    logoUrl: String?,
    contentDescription: String?,
    preset: GameClearLogoPreset,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    fillSlotWidth: Boolean = false,
    reserveSlotHeight: Boolean = true,
    maxWidthCapDp: Float? = null,
    maxHeightCapDp: Float? = null,
    imageTestTag: String? = null,
    fallback: (@Composable () -> Unit)? = null
) {
    val cleanUrl = logoUrl?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanUrl == null) {
        fallback?.invoke()
        return
    }

    val context = LocalContext.current
    val isLightTheme = LocalConsoleTheme.current.isLight
    var loadFailed by remember(cleanUrl) { mutableStateOf(false) }
    val cachedAspect = remember(cleanUrl) { GameLogoAspectCache.get(cleanUrl) }

    val (decodeW, decodeH) = when (preset) {
        GameClearLogoPreset.CAROUSEL_TOP_HORIZONTAL -> 720 to 270
        GameClearLogoPreset.CAROUSEL_TOP_VERTICAL -> 576 to 216
        GameClearLogoPreset.COMPANION_DOSSIER -> 640 to 260
        GameClearLogoPreset.SPLIT_PANE_HEADER -> 512 to 200
        GameClearLogoPreset.TILE_OVERLAY,
        GameClearLogoPreset.COMPACT_HUD -> 320 to 128
    }

    val request = remember(cleanUrl, context, decodeW, decodeH, isLightTheme) {
        ImageRequest.Builder(context)
            .data(cleanUrl)
            .size(decodeW, decodeH)
            .precision(Precision.INEXACT)
            .allowRgb565(false)
            .allowHardware(false)
            .transformations(GameLogoSmartTrimAndOutlineTransformation(isLightSurface = isLightTheme))
            .crossfade(false)
            .build()
    }

    val painter = rememberAsyncImagePainter(
        model = request,
        onSuccess = { state ->
            val sz = state.painter.intrinsicSize
            if (sz.width.isFinite() && sz.height.isFinite() && sz.width > 1f && sz.height > 1f) {
                GameLogoAspectCache.put(cleanUrl, sz.width / sz.height)
            }
        },
        onError = {
            loadFailed = true
        }
    )

    val painterState = painter.state
    if (loadFailed || painterState is AsyncImagePainter.State.Error) {
        fallback?.invoke()
        return
    }

    val liveAspect = if (painterState is AsyncImagePainter.State.Success) {
        val sz = painterState.painter.intrinsicSize
        if (sz.width.isFinite() && sz.height.isFinite() && sz.width > 1f && sz.height > 1f) {
            sz.width / sz.height
        } else {
            null
        }
    } else {
        null
    }
    val effectiveAspect = liveAspect ?: cachedAspect ?: GameClearLogoSizing.DEFAULT_ASPECT_RATIO
    val (logoW, logoH) = GameClearLogoSizing.computeBoxDp(
        aspectRatio = effectiveAspect,
        preset = preset,
        maxWidthOverrideDp = maxWidthCapDp,
        maxHeightOverrideDp = maxHeightCapDp
    )

    val slotHeightDp = if (maxHeightCapDp != null && maxHeightCapDp.isFinite() && maxHeightCapDp > 14f) {
        minOf(preset.slotHeightDp, maxHeightCapDp)
    } else {
        preset.slotHeightDp
    }
    val containerModifier = modifier
        .then(if (fillSlotWidth) Modifier.fillMaxWidth() else Modifier)
        .then(if (reserveSlotHeight) Modifier.height(slotHeightDp.dp) else Modifier)

    Box(
        modifier = containerModifier,
        contentAlignment = alignment
    ) {
        if (painterState is AsyncImagePainter.State.Success) {
            Image(
                painter = painter,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                alignment = alignment,
                modifier = Modifier
                    .size(width = logoW.dp, height = logoH.dp)
                    .then(if (!imageTestTag.isNullOrBlank()) Modifier.testTag(imageTestTag) else Modifier)
            )
        }
    }
}

/**
 * Pure-Kotlin timing and interruption-safe opacity math for smooth top carousel logo crossfades
 * (zero wipe mask, zero scan-line band, and zero alpha flash when scrolling rapidly across items).
 */
object LogoCrossfadeMath {
    const val EXIT_DURATION_MS: Int = 220
    const val ENTER_DURATION_MS: Int = 300

    fun outgoingAlpha(capturedAlpha: Float, exitProgress: Float): Float =
        (capturedAlpha.coerceIn(0f, 1f) * (1f - exitProgress.coerceIn(0f, 1f))).coerceIn(0f, 1f)

    fun incomingAlpha(enterProgress: Float): Float = enterProgress.coerceIn(0f, 1f)

    /**
     * Decides whether a rapid focus change should replace the outgoing logo with the displaced
     * active logo (starting from its live opacity, never snapping back to 1f) or keep fading the
     * brighter outgoing logo down cleanly so rapid scrolling never flickers.
     */
    fun resolveOutgoingReplacement(
        currentOutgoingAlpha: Float,
        displacedActiveAlpha: Float
    ): Pair<Boolean, Float> {
        val safeOut = currentOutgoingAlpha.coerceIn(0f, 1f)
        val safeAct = displacedActiveAlpha.coerceIn(0f, 1f)
        return if (safeAct >= safeOut || safeOut <= 0.02f) {
            true to safeAct
        } else {
            false to safeOut
        }
    }
}

/**
 * Renders a top carousel logo transitioning between items with a pure interruption-safe smooth
 * opacity crossfade isolated from the 3D card stage so logo animation never recomposes cards.
 */
@Composable
fun <T> SmoothLogoCrossfadeTransition(
    targetKey: String,
    targetState: T,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable (T) -> Unit
) {
    if (reduceMotion) {
        Box(modifier = modifier, contentAlignment = contentAlignment) {
            content(targetState)
        }
        return
    }

    var outgoingState by remember { mutableStateOf<Pair<String, T>?>(null) }
    var outgoingStartAlpha by remember { mutableStateOf(0f) }
    var activeState by remember { mutableStateOf(targetKey to targetState) }
    val exitProgress = remember { Animatable(1f) }
    val enterProgress = remember { Animatable(1f) }

    LaunchedEffect(targetKey) {
        if (targetKey == activeState.first) {
            activeState = targetKey to targetState
            return@LaunchedEffect
        }
        val liveOutgoing = if (outgoingState != null) {
            LogoCrossfadeMath.outgoingAlpha(outgoingStartAlpha, exitProgress.value)
        } else {
            0f
        }
        val liveActive = LogoCrossfadeMath.incomingAlpha(enterProgress.value)
        val (replaceOutgoing, startAlpha) = LogoCrossfadeMath.resolveOutgoingReplacement(
            currentOutgoingAlpha = liveOutgoing,
            displacedActiveAlpha = liveActive
        )
        if (replaceOutgoing) {
            outgoingState = if (startAlpha > 0.01f) activeState else null
        }
        outgoingStartAlpha = if (outgoingState != null) startAlpha else 0f
        activeState = targetKey to targetState
        exitProgress.snapTo(0f)
        enterProgress.snapTo(0f)

        val exitJob = launch {
            if (outgoingState != null && outgoingStartAlpha > 0.01f) {
                exitProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = LogoCrossfadeMath.EXIT_DURATION_MS,
                        easing = FastOutSlowInEasing
                    )
                )
            } else {
                exitProgress.snapTo(1f)
            }
            outgoingState = null
            outgoingStartAlpha = 0f
        }
        val enterJob = launch {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = LogoCrossfadeMath.ENTER_DURATION_MS,
                    easing = FastOutSlowInEasing
                )
            )
        }
        exitJob.join()
        enterJob.join()
    }

    // Keep active content updated when metadata changes under the same key.
    if (targetKey == activeState.first && activeState.second !== targetState) {
        activeState = targetKey to targetState
    }

    Box(modifier = modifier, contentAlignment = contentAlignment) {
        val outgoing = outgoingState
        if (outgoing != null && outgoingStartAlpha > 0.01f && exitProgress.value < 0.999f) {
            Box(
                contentAlignment = contentAlignment,
                modifier = Modifier.graphicsLayer {
                    alpha = LogoCrossfadeMath.outgoingAlpha(outgoingStartAlpha, exitProgress.value)
                }
            ) {
                content(outgoing.second)
            }
        }

        Box(
            contentAlignment = contentAlignment,
            modifier = Modifier.graphicsLayer {
                alpha = LogoCrossfadeMath.incomingAlpha(enterProgress.value)
            }
        ) {
            content(activeState.second)
        }
    }
}
