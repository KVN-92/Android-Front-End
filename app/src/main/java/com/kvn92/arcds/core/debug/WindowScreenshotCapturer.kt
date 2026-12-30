package com.kvn92.arcds.core.debug

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Captures a single foreground bitmap of our own Activity window for developer UI inspection.
 * Uses PixelCopy on API 26+ and falls back to Canvas drawing of decorView.
 */
object WindowScreenshotCapturer {
    suspend fun captureOwnActivityWindow(activity: Activity): Bitmap? = withContext(Dispatchers.Main) {
        if (activity.isFinishing || activity.isDestroyed) return@withContext null
        val decorView = activity.window?.decorView ?: return@withContext null
        val width = decorView.width
        val height = decorView.height
        if (width <= 0 || height <= 0) return@withContext null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val copied = suspendCancellableCoroutine { cont ->
                val handler = Handler(Looper.getMainLooper())
                runCatching {
                    PixelCopy.request(
                        activity.window,
                        bitmap,
                        { copyResult ->
                            if (cont.isActive) {
                                cont.resume(copyResult == PixelCopy.SUCCESS)
                            }
                        },
                        handler
                    )
                }.onFailure {
                    if (cont.isActive) cont.resume(false)
                }
            }
            if (copied) {
                return@withContext bitmap
            }
            bitmap.recycle()
        }

        return@withContext runCatching {
            val fallback = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(fallback)
            decorView.draw(canvas)
            fallback
        }.getOrNull()
    }
}
