package com.kvn92.arcds.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Precision
import java.util.concurrent.ConcurrentHashMap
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
        targetAreaDp2 = 12_800f,
        minHeightDp = 42f,
        maxHeightDp = 74f,
        maxWidthDp = 360f,
        slotHeightDp = 74f
    ),
    CAROUSEL_TOP_VERTICAL(
        targetAreaDp2 = 6_800f,
        minHeightDp = 32f,
        maxHeightDp = 54f,
        maxWidthDp = 250f,
        slotHeightDp = 54f
    ),
    COMPANION_DOSSIER(
        targetAreaDp2 = 5_600f,
        minHeightDp = 28f,
        maxHeightDp = 50f,
        maxWidthDp = 260f,
        slotHeightDp = 50f
    ),
    SPLIT_PANE_HEADER(
        targetAreaDp2 = 4_200f,
        minHeightDp = 24f,
        maxHeightDp = 44f,
        maxWidthDp = 232f,
        slotHeightDp = 44f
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
 * Shared alpha-trimmed, equal-area Game Clear Logo renderer.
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
    var loadFailed by remember(cleanUrl) { mutableStateOf(false) }
    val cachedAspect = remember(cleanUrl) { GameLogoAspectCache.get(cleanUrl) }

    val request = remember(cleanUrl, context) {
        ImageRequest.Builder(context)
            .data(cleanUrl)
            .size(960, 360)
            .precision(Precision.INEXACT)
            .allowRgb565(false)
            .transformations(AlphaTrimTransformation)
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
        if (painterState is AsyncImagePainter.State.Success || cachedAspect != null) {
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
