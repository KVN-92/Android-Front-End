package com.kvn92.androidfrontend

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.kvn92.androidfrontend.core.di.AppContainer
import com.kvn92.androidfrontend.core.system.DeveloperLogRecorder

class ConsoleLauncherApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        DeveloperLogRecorder.installBootstrapCrashHandler(this)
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
        val builder = ImageLoader.Builder(this)
            .bitmapFactoryMaxParallelism(2)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.16)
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
            builder
                .okHttpClient { container.coilHttpClient }
                .components {
                    add(container.gridThumbnailInterceptor)
                }
        }
        return builder.build()
    }
}
