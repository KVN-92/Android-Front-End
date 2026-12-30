package com.kvn92.androidfrontend.core.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.request.SuccessResult
import coil.size.Dimension
import com.kvn92.androidfrontend.core.system.StorageUriUtils
import com.kvn92.androidfrontend.data.model.GameItem
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin cache key and size-range helpers for the internal 280x360 WebP grid thumbnail cache.
 * Zero Android imports for direct JVM unit testing.
 */
object GridThumbnailKeyHelper {
    const val TARGET_WIDTH = 280
    const val TARGET_HEIGHT = 360
    const val MIN_GRID_WIDTH = 160
    const val MAX_GRID_WIDTH = 340
    const val MIN_GRID_HEIGHT = 200
    const val MAX_GRID_HEIGHT = 420
    const val WEBP_QUALITY = 82

    fun keyForLocalFile(absPath: String, lastModified: Long, length: Long): String =
        sha256Hex("v1:file:$absPath:$lastModified:$length")

    fun keyForUri(uri: String): String =
        sha256Hex("v1:uri:$uri")

    /**
     * Matches grid thumbnail decode requests (e.g. `280x360`) while bypassing ultra-low-res
     * Stage-1 progressive fetches (`104x136`) and large backdrop/hero requests (`960x540`).
     */
    fun isGridThumbnailSize(widthPx: Int?, heightPx: Int?): Boolean =
        widthPx != null &&
            heightPx != null &&
            widthPx in MIN_GRID_WIDTH..MAX_GRID_WIDTH &&
            heightPx in MIN_GRID_HEIGHT..MAX_GRID_HEIGHT

    fun computeInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Fast internal flash cache storing downscaled `280x360` WebP grid thumbnails (~15 KB each)
 * inside `cacheDir/grid_thumb_cache/` so 5x4 pages pop in almost instantly without ever
 * touching or overwriting original high-res files in `downloaded_media/` or SD/SAF folders.
 */
class GridThumbnailCache(
    context: Context,
    private val maxCacheBytes: Long = DEFAULT_MAX_CACHE_BYTES
) {
    private val appContext = context.applicationContext
    private val cacheDir = File(appContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
    private val index = ConcurrentHashMap<String, File>()
    private val indexInitialized = AtomicBoolean(false)
    private val keyMutexes = ConcurrentHashMap<String, Mutex>()
    private val prebakeLock = Any()
    private var activePrebakeJob: Job? = null
    @Volatile
    private var batterySaverMode: Boolean = false
    @Volatile
    private var prebakeYieldDelayMs: Long = DEFAULT_PREBAKE_YIELD_DELAY_MS
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val prebakeDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val cacheWriteScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, throwable ->
            if (throwable is VirtualMachineError) throw throwable
        }
    )

    private fun ensureIndexLoaded() {
        if (indexInitialized.compareAndSet(false, true)) {
            runCatching {
                cacheDir.listFiles()?.forEach { file ->
                    if (file.isFile && file.name.endsWith(".webp") && file.length() > 0L) {
                        val key = file.name.removeSuffix(".webp")
                        index[key] = file
                    }
                }
            }
        }
    }

    private fun keyForSource(sourceUri: String): String? {
        if (sourceUri.startsWith("file://", ignoreCase = true)) {
            val file = StorageUriUtils.fileFromUriString(sourceUri) ?: return null
            if (!file.exists() || !file.isFile) return null
            return GridThumbnailKeyHelper.keyForLocalFile(
                absPath = file.absolutePath,
                lastModified = file.lastModified(),
                length = file.length()
            )
        }
        return GridThumbnailKeyHelper.keyForUri(sourceUri)
    }

    fun getCachedFile(sourceUri: String): File? {
        if (sourceUri.isBlank()) return null
        ensureIndexLoaded()
        val key = keyForSource(sourceUri) ?: return null
        val cached = index[key] ?: return null
        return if (cached.exists() && cached.length() > 0L) {
            cached
        } else {
            index.remove(key)
            null
        }
    }

    suspend fun getOrBakeLocalUri(sourceUri: String): File? = withContext(Dispatchers.IO) {
        if (!sourceUri.startsWith("file://", ignoreCase = true) &&
            !sourceUri.startsWith("content://", ignoreCase = true)
        ) {
            return@withContext null
        }
        ensureIndexLoaded()
        val key = keyForSource(sourceUri) ?: return@withContext null
        index[key]?.takeIf { it.exists() && it.length() > 0L }?.let { return@withContext it }

        val mutex = keyMutexes.computeIfAbsent(key) { Mutex() }
        try {
            mutex.withLock {
                index[key]?.takeIf { it.exists() && it.length() > 0L }?.let { return@withLock it }
                bakeLocalUriInternal(sourceUri, key)
            }
        } finally {
            keyMutexes.remove(key, mutex)
        }
    }

    private fun bakeLocalUriInternal(sourceUri: String, key: String): File? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            } ?: return null
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            val sampleSize = GridThumbnailKeyHelper.computeInSampleSize(
                srcW = boundsOpts.outWidth,
                srcH = boundsOpts.outHeight,
                reqW = GridThumbnailKeyHelper.TARGET_WIDTH,
                reqH = GridThumbnailKeyHelper.TARGET_HEIGHT
            )
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
                inDither = true
            }
            val decoded = openStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return null

            val scaled = scaleDownIfNeeded(
                source = decoded,
                maxW = GridThumbnailKeyHelper.TARGET_WIDTH,
                maxH = GridThumbnailKeyHelper.TARGET_HEIGHT
            )
            val written = writeWebpAtomic(key, scaled)
            if (scaled !== decoded) {
                scaled.recycle()
            }
            decoded.recycle()
            written
        }.getOrNull()
    }

    fun cacheDecodedBitmapAsync(sourceUri: String, bitmap: Bitmap, scope: CoroutineScope) {
        if (sourceUri.isBlank() || bitmap.isRecycled) return
        cacheWriteScope.launch {
            if (getCachedFile(sourceUri) != null) return@launch
            val key = GridThumbnailKeyHelper.keyForUri(sourceUri)
            val snapshot = runCatching {
                if (bitmap.isRecycled) return@runCatching null
                val softwareSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    bitmap.config == Bitmap.Config.HARDWARE
                ) {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return@runCatching null
                } else {
                    bitmap
                }
                val scaled = scaleDownIfNeeded(
                    source = softwareSource,
                    maxW = GridThumbnailKeyHelper.TARGET_WIDTH,
                    maxH = GridThumbnailKeyHelper.TARGET_HEIGHT
                )
                when {
                    scaled !== softwareSource -> {
                        if (softwareSource !== bitmap && !softwareSource.isRecycled) {
                            softwareSource.recycle()
                        }
                        scaled
                    }
                    softwareSource !== bitmap -> softwareSource
                    else -> bitmap.copy(Bitmap.Config.ARGB_8888, false)
                }
            }.getOrNull() ?: return@launch

            try {
                if (index[key]?.exists() != true) {
                    writeWebpAtomic(key, snapshot)
                }
            } finally {
                if (!snapshot.isRecycled) snapshot.recycle()
            }
        }
    }

    fun setBatterySaverMode(enabled: Boolean) {
        batterySaverMode = enabled
        if (enabled) {
            synchronized(prebakeLock) {
                activePrebakeJob?.cancel()
                activePrebakeJob = null
            }
        }
    }

    fun setPrebakeYieldDelayMs(delayMs: Long) {
        prebakeYieldDelayMs = delayMs.coerceIn(2L, 50L)
    }

    fun schedulePrebake(games: List<GameItem>, scope: CoroutineScope) {
        if (games.isEmpty() || batterySaverMode) return
        synchronized(prebakeLock) {
            activePrebakeJob?.cancel()
            activePrebakeJob = scope.launch(prebakeDispatcher) {
                ensureIndexLoaded()
                val localWithArt = games.filter { game ->
                    val romUri = game.romUri.orEmpty()
                    val art = game.boxArtUrl.orEmpty()
                    !romUri.startsWith("romm://", ignoreCase = true) &&
                        (art.startsWith("file://", ignoreCase = true) || art.startsWith("content://", ignoreCase = true))
                }
                if (localWithArt.isEmpty()) return@launch

                val priorityIds = LinkedHashSet<String>()
                // Priority 1: recently played or favorites
                localWithArt.filter { it.lastPlayedEpochMs != null || it.isFavorite }
                    .forEach { priorityIds.add(it.id) }
                // Priority 2: Page 1 (first 20 alphabetical) of every console
                localWithArt.groupBy { it.consoleId }.values.forEach { consoleGames ->
                    consoleGames
                        .sortedBy { it.displayTitle.lowercase() }
                        .take(20)
                        .forEach { priorityIds.add(it.id) }
                }

                val ordered = buildList {
                    val byId = localWithArt.associateBy { it.id }
                    priorityIds.forEach { id -> byId[id]?.let(::add) }
                    localWithArt.forEach { game ->
                        if (game.id !in priorityIds) add(game)
                    }
                }

                var bakedSinceTrim = 0
                for (game in ordered) {
                    ensureActive()
                    if (batterySaverMode) break
                    val art = game.boxArtUrl ?: continue
                    if (getCachedFile(art) != null) continue
                    getOrBakeLocalUri(art)
                    bakedSinceTrim++
                    if (bakedSinceTrim >= 40) {
                        bakedSinceTrim = 0
                        trimIfNeeded()
                    }
                    delay(prebakeYieldDelayMs)
                }
                if (bakedSinceTrim > 0) {
                    trimIfNeeded()
                }
            }
        }
    }

    private fun openStream(sourceUri: String) = runCatching {
        if (sourceUri.startsWith("file://", ignoreCase = true)) {
            StorageUriUtils.fileFromUriString(sourceUri)?.inputStream()
        } else {
            appContext.contentResolver.openInputStream(Uri.parse(sourceUri))
        }
    }.getOrNull()

    private fun scaleDownIfNeeded(source: Bitmap, maxW: Int, maxH: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxW && h <= maxH) return source
        val factor = min(maxW.toFloat() / w.toFloat(), maxH.toFloat() / h.toFloat())
        val targetW = (w * factor).roundToInt().coerceAtLeast(1)
        val targetH = (h * factor).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun writeWebpAtomic(key: String, bitmap: Bitmap): File? = runCatching {
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val tmp = File(cacheDir, "$key.tmp")
        val target = File(cacheDir, "$key.webp")
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        FileOutputStream(tmp).use { out ->
            bitmap.compress(format, GridThumbnailKeyHelper.WEBP_QUALITY, out)
            out.flush()
        }
        if (tmp.length() <= 0L) {
            tmp.delete()
            return@runCatching null
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        index[key] = target
        target
    }.getOrNull()

    private fun trimIfNeeded() {
        runCatching {
            val files = cacheDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".webp") }
                ?: return
            var total = files.sumOf { it.length() }
            if (total <= maxCacheBytes) return
            val sortedOldestFirst = files.sortedBy { it.lastModified() }
            val targetMax = (maxCacheBytes * 0.85).toLong()
            for (file in sortedOldestFirst) {
                if (total <= targetMax) break
                val len = file.length()
                val key = file.name.removeSuffix(".webp")
                if (file.delete()) {
                    index.remove(key)
                    total -= len
                }
            }
        }
    }

    fun clearAll() {
        synchronized(prebakeLock) {
            activePrebakeJob?.cancel()
            activePrebakeJob = null
        }
        index.clear()
        runCatching {
            cacheDir.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".webp") || file.name.endsWith(".tmp"))) {
                    file.delete()
                }
            }
        }
    }

    companion object {
        private const val CACHE_DIR_NAME = "grid_thumb_cache"
        private const val DEFAULT_MAX_CACHE_BYTES = 240L * 1024L * 1024L
        private const val DEFAULT_PREBAKE_YIELD_DELAY_MS = 8L
    }
}

/**
 * Coil interceptor redirecting grid thumbnail requests (`280x360`) to the internal WebP cache
 * and saving decoded remote HTTP covers asynchronously for instant cold-boot reloads.
 */
class GridThumbnailCoilInterceptor(
    private val cache: GridThumbnailCache,
    private val scope: CoroutineScope
) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val rawData = chain.request.data
        val dataStr = when (rawData) {
            is String -> rawData
            is Uri -> rawData.toString()
            else -> return chain.proceed(chain.request)
        }
        val widthPx = (chain.size.width as? Dimension.Pixels)?.px
        val heightPx = (chain.size.height as? Dimension.Pixels)?.px
        if (!GridThumbnailKeyHelper.isGridThumbnailSize(widthPx, heightPx)) {
            return chain.proceed(chain.request)
        }

        val cachedWebp = withContext(Dispatchers.IO) {
            cache.getCachedFile(dataStr)
        }
        cachedWebp?.let { webp ->
            return chain.proceed(
                chain.request.newBuilder()
                    .data(webp)
                    .crossfade(false)
                    .build()
            )
        }

        if (dataStr.startsWith("file://", ignoreCase = true) ||
            dataStr.startsWith("content://", ignoreCase = true)
        ) {
            cache.getOrBakeLocalUri(dataStr)?.let { webp ->
                return chain.proceed(
                    chain.request.newBuilder()
                        .data(webp)
                        .crossfade(false)
                        .build()
                )
            }
        }

        val result = chain.proceed(chain.request)
        if (result is SuccessResult &&
            (dataStr.startsWith("http://", ignoreCase = true) || dataStr.startsWith("https://", ignoreCase = true))
        ) {
            val bmp = (result.drawable as? BitmapDrawable)?.bitmap
            if (bmp != null) {
                cache.cacheDecodedBitmapAsync(dataStr, bmp, scope)
            }
        }
        return result
    }
}

/**
 * Cancels stale queued Coil HTTP image requests from previously viewed consoles/pages
 * so the 20 visible cards on the active screen always win network concurrency.
 */
class CoverLoadPrioritizer(
    private val coilHttpClient: OkHttpClient
) {
    fun prioritizeActiveUrls(keepUrls: Set<String>) {
        val dispatcher = coilHttpClient.dispatcher
        for (call in dispatcher.queuedCalls()) {
            val url = call.request().url.toString()
            if (url !in keepUrls) {
                call.cancel()
            }
        }
        if (dispatcher.runningCallsCount() > 12) {
            for (call in dispatcher.runningCalls()) {
                val url = call.request().url.toString()
                if (url !in keepUrls) {
                    call.cancel()
                }
            }
        }
    }
}
