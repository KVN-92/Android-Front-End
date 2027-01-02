package com.kvn92.arcds.core.artwork

import android.content.Context
import coil.Coil
import coil.imageLoader
import coil.request.Disposable
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.kvn92.arcds.data.model.ConsoleLogoVariant
import com.kvn92.arcds.data.model.LibraryDeckItem
import com.kvn92.arcds.ui.components.ConsoleBundledArtwork
import com.kvn92.arcds.ui.components.ConsoleDetailsCardData
import com.kvn92.arcds.ui.components.ConsoleDetailsTransitionLogic
import com.kvn92.arcds.ui.components.ConsoleLogoAspectCache
import com.kvn92.arcds.ui.components.resolveConsoleLogoTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Core artwork prefetch coordinator keeping Coil `ImageRequest` construction,
 * `Dispatchers.IO` pre-warming, and `Disposable` cancellation out of UI Composables.
 */
object ArtworkPrefetchCoordinator {

    const val LOGO_PREWARM_WIDTH_PX = 720
    const val LOGO_PREWARM_HEIGHT_PX = 240
    const val LOGO_PREWARM_INITIAL_DELAY_MS = 600L
    const val LOGO_PREWARM_STAGGER_MS = 35L

    suspend fun prefetchThumbnails(
        context: Context,
        urls: List<String>,
        widthPx: Int,
        heightPx: Int,
        settleDelayMs: Long
    ) {
        val cleanUrls = urls.filter { it.isNotBlank() }
        if (cleanUrls.isEmpty()) return
        if (settleDelayMs > 0L) {
            delay(settleDelayMs)
        }
        val appContext = context.applicationContext ?: context
        val loader = appContext.imageLoader
        val disposables = withContext(Dispatchers.IO) {
            cleanUrls.map { url ->
                loader.enqueue(
                    ImageRequest.Builder(appContext)
                        .data(url)
                        .size(widthPx, heightPx)
                        .scale(Scale.FIT)
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .crossfade(false)
                        .build()
                )
            }
        }
        try {
            awaitCancellation()
        } finally {
            disposables.forEach(Disposable::dispose)
        }
    }

    suspend fun prewarmConsoleLogos(
        context: Context,
        deckItems: List<LibraryDeckItem>,
        centerIndex: Int,
        logoVariant: ConsoleLogoVariant,
        isCloudCollection: Boolean,
        radius: Int = 2,
        themePack: com.kvn92.arcds.data.model.ConsoleThemePack = com.kvn92.arcds.data.model.ConsoleThemePack.DARK,
        initialDelayMs: Long = LOGO_PREWARM_INITIAL_DELAY_MS
    ) {
        if (deckItems.size <= 1) return
        val indices = ConsoleDetailsTransitionLogic.neighborIndices(centerIndex, deckItems.size, radius = radius)
        if (indices.isEmpty()) return
        if (initialDelayMs > 0L) {
            delay(initialDelayMs)
        }
        val appContext = context.applicationContext ?: context
        withContext(Dispatchers.IO) {
            val imageLoader = Coil.imageLoader(appContext)
            indices.forEachIndexed { step, idx ->
                if (step > 0) {
                    delay(LOGO_PREWARM_STAGGER_MS)
                }
                val item = deckItems.getOrNull(idx) ?: return@forEachIndexed
                val card = ConsoleDetailsCardData.fromDeckItem(item, isCloudCollection = isCloudCollection)
                val bundledConsole = ConsoleBundledArtwork.logoRes(card.consoleId, logoVariant, themePack)
                val bundledFolder = ConsoleBundledArtwork.folderLogoRes(card.folderArtKey)
                val bundledRes = bundledConsole ?: bundledFolder
                val customUrl = card.logoUrl?.takeIf { url ->
                    url.isNotBlank() && (
                        bundledRes == null ||
                            (!url.startsWith("http://", ignoreCase = true) &&
                                !url.startsWith("https://", ignoreCase = true))
                        )
                }
                val target: Any = customUrl ?: bundledRes ?: return@forEachIndexed
                val isFolderWordmark = bundledConsole == null && bundledFolder != null
                val (logoTransformation, _) = resolveConsoleLogoTransformation(
                    variant = logoVariant,
                    isFolderWordmark = isFolderWordmark,
                    hasCustomLogo = customUrl != null,
                    accent = card.accent,
                    consoleId = card.consoleId,
                    onLightSurface = themePack == com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT,
                    themePack = themePack
                )
                val cacheKey = ConsoleLogoAspectCache.keyFor(customUrl, bundledRes)
                val request = ImageRequest.Builder(appContext)
                    .data(target)
                    .size(LOGO_PREWARM_WIDTH_PX, LOGO_PREWARM_HEIGHT_PX)
                    .scale(Scale.FIT)
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    .transformations(logoTransformation)
                    .crossfade(false)
                    .target(
                        onSuccess = { drawable ->
                            val w = drawable.intrinsicWidth.toFloat()
                            val h = drawable.intrinsicHeight.toFloat()
                            if (w > 1f && h > 1f) {
                                ConsoleLogoAspectCache.put(cacheKey, w / h)
                            }
                        }
                    )
                    .build()
                imageLoader.enqueue(request)
            }
        }
    }

    /**
     * Pre-warms ±[radius] carousel card images around [centerIndex] using the exact unified
     * `Scale.FIT` decode dimensions rendered by Screen 1 and Screen 2 so fast scrolling hits RAM cache instantly.
     */
    suspend fun prewarmCarouselWindow(
        context: Context,
        urls: List<Any?>,
        centerIndex: Int,
        widthPx: Int,
        heightPx: Int,
        radius: Int = 8,
        allowRgb565: Boolean = true,
        transformations: List<coil.transform.Transformation> = emptyList(),
        settleDelayMs: Long = 220L,
        skipInnerRadius: Int = 0
    ) {
        if (urls.isEmpty() || widthPx <= 0 || heightPx <= 0) return
        if (settleDelayMs > 0L) {
            delay(settleDelayMs)
        }
        val appContext = context.applicationContext ?: context
        val count = urls.size
        val safeCenter = ((centerIndex % count) + count) % count
        val targets = buildList {
            for (delta in -radius..radius) {
                if (delta == 0 || kotlin.math.abs(delta) <= skipInnerRadius) continue
                val idx = ((safeCenter + delta) % count + count) % count
                urls.getOrNull(idx)?.let { item ->
                    if (item is String && item.isBlank()) return@let
                    add(item)
                }
            }
        }.distinct()
        if (targets.isEmpty()) return
        val disposables = withContext(Dispatchers.IO) {
            val loader = Coil.imageLoader(appContext)
            targets.map { data ->
                loader.enqueue(
                    ImageRequest.Builder(appContext)
                        .data(data)
                        .size(widthPx, heightPx)
                        .scale(Scale.FIT)
                        .precision(Precision.INEXACT)
                        .allowRgb565(allowRgb565)
                        .allowHardware(transformations.isEmpty())
                        .apply {
                            if (transformations.isNotEmpty()) {
                                transformations(transformations)
                            }
                        }
                        .crossfade(false)
                        .build()
                )
            }
        }
        try {
            awaitCancellation()
        } finally {
            disposables.forEach(Disposable::dispose)
        }
    }
}
