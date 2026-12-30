package com.kvn92.arcds

import android.app.Application
import android.os.SystemClock
import coil.EventListener
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.DataSource
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.kvn92.arcds.core.di.AppContainer
import com.kvn92.arcds.core.system.DeveloperLogRecorder
import com.kvn92.arcds.data.local.LauncherDatabase
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource

class ArcDsApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        DeveloperLogRecorder.installBootstrapCrashHandler(this)
        LauncherDatabase.migrateLegacyDatabaseIfNeeded(this)
        LauncherPreferencesDataSource.migrateLegacyPreferencesIfNeeded(this)
        container = AppContainer(this)
        container.developerLogRecorder.installUncaughtExceptionHandler()
        container.systemBridge.startMonitoring()
        container.dualScreenEngine.startListening()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::container.isInitialized) {
            container.onTrimMemory(level)
            container.performanceTelemetryRecorder.recordTrimMemory(level)
        }
    }

    override fun newImageLoader(): ImageLoader {
        val hwConfig = runCatching {
            val caps = if (::container.isInitialized) {
                container.deviceCapabilities
            } else {
                com.kvn92.arcds.core.system.DeviceOptimizationResolver.probeCapabilities(this)
            }
            com.kvn92.arcds.core.system.DeviceOptimizationResolver.resolveConfig(
                caps = caps,
                profileMode = com.kvn92.arcds.core.system.OptimizationProfileMode.AUTO,
                wallpaperMode = com.kvn92.arcds.core.system.WallpaperPerformanceMode.AUTO,
                batterySaverMode = false
            )
        }.getOrNull()
        val memPercent = hwConfig?.coilMemoryCachePercent ?: 0.16
        val decodeParallelism = hwConfig?.coilDecodeParallelism ?: 2

        val builder = ImageLoader.Builder(this)
            .bitmapFactoryMaxParallelism(decodeParallelism)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(memPercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(200L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(false)
        if (::container.isInitialized) {
            val telemetryHub = container.developerTelemetryHub
            builder
                .okHttpClient { container.coilHttpClient }
                .eventListenerFactory {
                    if (!telemetryHub.overlayArtworkInfoEnabled && !telemetryHub.traceNetworkMediaEnabled) {
                        EventListener.NONE
                    } else {
                        object : EventListener {
                            private var startElapsedMs: Long = 0L

                            override fun onStart(request: ImageRequest) {
                                startElapsedMs = SystemClock.elapsedRealtime()
                            }

                            override fun onSuccess(request: ImageRequest, result: SuccessResult) {
                                if (!telemetryHub.overlayArtworkInfoEnabled && !telemetryHub.traceNetworkMediaEnabled) return
                                val key = request.data.toString()
                                val sourceTag = when (result.dataSource) {
                                    DataSource.MEMORY_CACHE, DataSource.MEMORY -> "MEM"
                                    DataSource.DISK -> "DISK"
                                    DataSource.NETWORK -> "NET"
                                }
                                val drawable = result.drawable
                                val w = drawable.intrinsicWidth.coerceAtLeast(0)
                                val h = drawable.intrinsicHeight.coerceAtLeast(0)
                                val elapsed = if (startElapsedMs > 0L) {
                                    (SystemClock.elapsedRealtime() - startElapsedMs).coerceAtLeast(0L)
                                } else {
                                    0L
                                }
                                telemetryHub.recordArtworkDecode(
                                    key = key,
                                    sourceTag = sourceTag,
                                    widthPx = w,
                                    heightPx = h,
                                    decodeMs = elapsed
                                )
                            }
                        }
                    }
                }
                .components {
                    add(container.gridThumbnailInterceptor)
                }
        }
        return builder.build()
    }
}
