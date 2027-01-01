package com.kvn92.arcds.data.remote.impl

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.kvn92.arcds.core.cache.ArtworkDiskCache
import java.io.File
import java.io.FileOutputStream

/**
 * Pure-Kotlin crop coordinates (in pixels) sliced from a LaunchBox `Box - Full` wrap cover
 * ordered `[Back | Spine | Front]`. Zero Android dependencies for fast JVM unit testing.
 */
data class FullWrapCropRect(val x: Int, val y: Int, val width: Int, val height: Int)

data class FullWrapSlicePlan(
    val backRect: FullWrapCropRect,
    val spineRect: FullWrapCropRect,
    val frontRect: FullWrapCropRect
)

object LaunchBoxFullWrapMath {
    /**
     * Computes `[Back | Spine | Front]` slice rectangles for a horizontal retail wrap cover
     * whose proportions follow `frontAspectRatio : spineDepthRatio : frontAspectRatio`.
     * Returns `null` if the image is not wide enough to represent a full wrap (`width/height < 1.35`).
     */
    fun computeWrapRegions(
        imageWidth: Int,
        imageHeight: Int,
        boxAspectRatio: Float,
        depthToHeightRatio: Float
    ): FullWrapSlicePlan? {
        if (imageWidth < 90 || imageHeight < 40) return null
        val imgAspect = imageWidth.toFloat() / imageHeight.toFloat()
        if (imgAspect < 1.35f) return null

        val safeFront = boxAspectRatio.coerceIn(0.55f, 1.50f)
        val safeSpine = depthToHeightRatio.coerceIn(0.03f, 0.24f)
        val total = safeFront + safeSpine + safeFront
        val backFrac = safeFront / total
        val spineFrac = safeSpine / total

        val backW = (imageWidth * backFrac).toInt().coerceIn(1, imageWidth - 2)
        val spineW = (imageWidth * spineFrac).toInt().coerceIn(1, imageWidth - backW - 1)
        val frontX = backW + spineW
        val frontW = (imageWidth - frontX).coerceAtLeast(1)

        return FullWrapSlicePlan(
            backRect = FullWrapCropRect(0, 0, backW, imageHeight),
            spineRect = FullWrapCropRect(backW, 0, spineW, imageHeight),
            frontRect = FullWrapCropRect(frontX, 0, frontW, imageHeight)
        )
    }
}

/**
 * Slices a downloaded LaunchBox `Box - Full` wrap image into local cached back-cover and spine
 * files inside [ArtworkDiskCache] whenever standalone `Box - Back` or `Box - Spine` art is absent.
 */
object LaunchBoxFullWrapSlicer {
    data class SlicedWrapResult(
        val backUri: String? = null,
        val spineUri: String? = null
    )

    suspend fun sliceWrapIntoCache(
        fullWrapFile: File,
        diskCache: ArtworkDiskCache,
        backCacheKey: String,
        spineCacheKey: String,
        boxAspectRatio: Float,
        depthToHeightRatio: Float,
        needBack: Boolean,
        needSpine: Boolean
    ): SlicedWrapResult {
        if (!fullWrapFile.exists() || (!needBack && !needSpine)) return SlicedWrapResult()
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(fullWrapFile.absolutePath, bounds)
            val plan = LaunchBoxFullWrapMath.computeWrapRegions(
                imageWidth = bounds.outWidth,
                imageHeight = bounds.outHeight,
                boxAspectRatio = boxAspectRatio,
                depthToHeightRatio = depthToHeightRatio
            ) ?: return@runCatching SlicedWrapResult()

            val decoded = BitmapFactory.decodeFile(fullWrapFile.absolutePath)
                ?: return@runCatching SlicedWrapResult()
            try {
                var backUri: String? = null
                var spineUri: String? = null
                if (needBack) {
                    val r = plan.backRect
                    val crop = Bitmap.createBitmap(decoded, r.x, r.y, r.width, r.height)
                    try {
                        backUri = writePngToCache(diskCache, backCacheKey, crop)
                    } finally {
                        if (crop !== decoded) crop.recycle()
                    }
                }
                if (needSpine) {
                    val r = plan.spineRect
                    val crop = Bitmap.createBitmap(decoded, r.x, r.y, r.width, r.height)
                    try {
                        spineUri = writePngToCache(diskCache, spineCacheKey, crop)
                    } finally {
                        if (crop !== decoded) crop.recycle()
                    }
                }
                SlicedWrapResult(backUri = backUri, spineUri = spineUri)
            } finally {
                decoded.recycle()
            }
        }.getOrDefault(SlicedWrapResult())
    }

    private suspend fun writePngToCache(
        diskCache: ArtworkDiskCache,
        cacheKey: String,
        bitmap: Bitmap
    ): String? {
        val temp = File.createTempFile("arcds_wrap_", ".png")
        return try {
            FileOutputStream(temp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
            val bytes = temp.readBytes()
            diskCache.putBytes(cacheKey, bytes)
        } finally {
            runCatching { temp.delete() }
        }
    }
}
