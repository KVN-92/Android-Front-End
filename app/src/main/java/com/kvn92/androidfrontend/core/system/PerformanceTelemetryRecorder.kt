package com.kvn92.androidfrontend.core.system

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import com.kvn92.androidfrontend.data.model.DeveloperLogFormatter
import com.kvn92.androidfrontend.data.model.PerformanceHealthStatus
import com.kvn92.androidfrontend.data.model.PerformanceSample
import com.kvn92.androidfrontend.data.model.PerformanceTelemetrySnapshot
import com.kvn92.androidfrontend.data.model.PerformanceThresholds
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Lightweight foreground-only performance telemetry collector tracking app RAM/PSS, Java & native
 * heaps, GPU graphics memory, Coil RAM cache, CPU usage, active threads, and real FrameMetrics
 * GPU/sync/jank timings. Emits debounced warnings into [DeveloperLogRecorder] and writes
 * `/ConsoleFrontEnd/logs/performance_metrics.log` when thresholds are exceeded or exported.
 */
class PerformanceTelemetryRecorder(
    context: Context,
    private val storageManager: AppStorageManager,
    private val developerLogRecorder: DeveloperLogRecorder,
    private val contextSummaryProvider: () -> String = { "" },
    private val coilCacheStatsProvider: () -> Pair<Long, Long> = { 0L to 0L }
) {
    private val appContext = context.applicationContext
    private val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val privateLogsDir = File(appContext.filesDir, AppStorageLayout.SUBDIR_LOGS).apply { mkdirs() }
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> }
    )

    private val _snapshot = MutableStateFlow(PerformanceTelemetrySnapshot())
    val snapshot: StateFlow<PerformanceTelemetrySnapshot> = _snapshot.asStateFlow()

    private val stateLock = Any()
    private val frameLock = Any()
    private var frameThread: HandlerThread? = null
    private var frameHandler: Handler? = null
    private var attachedWindowRef: WeakReference<Window>? = null
    private var currentRefreshHz: Float = 60f

    // Pre-allocated frame accumulator arrays for zero-allocation FrameMetrics ingestion.
    private val totalFrameBuf = FloatArray(FRAME_BUF_CAPACITY)
    private var bufCount: Int = 0
    private var bufWriteIdx: Int = 0
    private var winFrames: Int = 0
    private var winJanky: Int = 0
    private var winSumTotalMs: Double = 0.0
    private var winSumGpuMs: Double = 0.0
    private var winSumSyncMs: Double = 0.0
    private var winMaxFrameMs: Float = 0f

    private var samplingJob: Job? = null
    private var lastCpuTimeMs: Long = -1L
    private var lastWallTimeMs: Long = -1L
    private var lastSampleEpochMs: Long = 0L
    private var consecutiveElevatedCount: Int = 0
    private val lastAlertTimeByBucket = HashMap<String, Long>()
    @Volatile
    private var batterySaverMode: Boolean = false
    private var sampleCounter: Int = 0
    private var cachedTotalPssMb: Float = 0f
    private var cachedGraphicsMb: Float = 0f

    private val frameListener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        try {
            if (metrics == null) return@OnFrameMetricsAvailableListener
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val totalNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (totalNs <= 0L) return@OnFrameMetricsAvailableListener
            val syncNs = metrics.getMetric(FrameMetrics.SYNC_DURATION).coerceAtLeast(0L)
            val gpuNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                metrics.getMetric(FrameMetrics.GPU_DURATION).coerceAtLeast(0L)
            } else {
                (metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION).coerceAtLeast(0L) +
                    metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION).coerceAtLeast(0L))
            }

            val totalMs = totalNs / 1_000_000f
            val syncMs = syncNs / 1_000_000f
            val gpuMs = gpuNs / 1_000_000f

            val isJankyFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val deadlineNs = metrics.getMetric(FrameMetrics.DEADLINE)
                if (deadlineNs > 0L) {
                    totalNs > deadlineNs
                } else {
                    totalMs > (1000f / currentRefreshHz.coerceIn(30f, 240f)) * 1.1f
                }
            } else {
                totalMs > (1000f / currentRefreshHz.coerceIn(30f, 240f)) * 1.1f
            }

            synchronized(frameLock) {
                totalFrameBuf[bufWriteIdx] = totalMs
                bufWriteIdx = (bufWriteIdx + 1) % FRAME_BUF_CAPACITY
                if (bufCount < FRAME_BUF_CAPACITY) bufCount++

                winFrames++
                if (isJankyFrame) {
                    winJanky++
                }
                winSumTotalMs += totalMs
                winSumGpuMs += gpuMs
                winSumSyncMs += syncMs
                if (totalMs > winMaxFrameMs) {
                    winMaxFrameMs = totalMs
                }
            }
        } catch (_: Throwable) {
            // OEM FrameMetrics implementations can throw unexpectedly on background HandlerThread.
        }
    }

    fun attachWindow(window: Window) {
        synchronized(stateLock) {
            val existing = attachedWindowRef?.get()
            if (existing === window) {
                updateRefreshRateLocked(window)
                return
            }
            detachWindowLocked()
            val thread = frameThread ?: HandlerThread("cfe-frame-metrics", Process.THREAD_PRIORITY_BACKGROUND).apply {
                start()
            }.also { frameThread = it }
            val handler = frameHandler ?: Handler(thread.looper).also { frameHandler = it }
            updateRefreshRateLocked(window)
            val attached = runCatching {
                window.addOnFrameMetricsAvailableListener(frameListener, handler)
                true
            }.getOrDefault(false)
            if (attached) {
                attachedWindowRef = WeakReference(window)
            }
        }
    }

    fun detachWindow(window: Window? = null) {
        synchronized(stateLock) {
            val existing = attachedWindowRef?.get()
            if (window == null || existing === window) {
                detachWindowLocked()
            }
        }
    }

    private fun detachWindowLocked() {
        val existing = attachedWindowRef?.get()
        if (existing != null) {
            runCatching { existing.removeOnFrameMetricsAvailableListener(frameListener) }
        }
        attachedWindowRef = null
    }

    private fun updateRefreshRateLocked(window: Window) {
        val rate = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.context.display?.refreshRate
            } else {
                @Suppress("DEPRECATION")
                window.windowManager.defaultDisplay?.refreshRate
            }
        }.getOrNull() ?: 60f
        currentRefreshHz = if (rate.isFinite() && rate in 30f..240f) rate else 60f
    }

    fun setBatterySaverMode(enabled: Boolean) {
        batterySaverMode = enabled
    }

    fun setForegroundActive(active: Boolean) {
        synchronized(stateLock) {
            if (active) {
                if (samplingJob?.isActive == true) return
                lastCpuTimeMs = Process.getElapsedCpuTime()
                lastWallTimeMs = SystemClock.elapsedRealtime()
                samplingJob = scope.launch {
                    delay(INITIAL_SAMPLE_DELAY_MS)
                    while (isActive) {
                        captureSampleInternal(forceAlertOnElevated = false)
                        delay(if (batterySaverMode) BATTERY_SAVER_SAMPLE_INTERVAL_MS else SAMPLE_INTERVAL_MS)
                    }
                }
            } else {
                samplingJob?.cancel()
                samplingJob = null
            }
        }
    }

    @Suppress("DEPRECATION")
    fun recordTrimMemory(level: Int) {
        val isPressureLevel = level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        if (!isPressureLevel) return
        val levelName = when (level) {
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> "RUNNING_LOW"
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> "RUNNING_CRITICAL"
            ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> "COMPLETE"
            else -> "LEVEL_$level"
        }
        scope.launch {
            val sample = captureSampleInternal(forceAlertOnElevated = true)
            developerLogRecorder.recordWarning(
                source = "MemoryPressure",
                summary = "Android requested trimMemory ($levelName) — PSS ${fmt1(sample.totalPssMb)} MB",
                details = DeveloperLogFormatter.formatPerformanceReport(
                    _snapshot.value,
                    developerLogRecorder.preferredLogFolderDisplay()
                )
            )
            writePerformanceLogSync(_snapshot.value)
        }
    }

    suspend fun exportPerformanceReportToFolder(
        captureIfMissing: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            if (captureIfMissing && (_snapshot.value.latest == null || now - lastSampleEpochMs > 2_000L)) {
                captureSampleInternal(forceAlertOnElevated = false, forceDetailedMemory = true)
            }
            val targetDir = runCatching { storageManager.defaultLogsDir() }.getOrNull()
                ?: runCatching { appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.apply { mkdirs() } }.getOrNull()
                ?: privateLogsDir.apply { mkdirs() }
            val outFile = File(targetDir, PUBLIC_PERF_LOG_FILE_NAME)
            val displayDir = if (targetDir.absolutePath.endsWith("/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}")) {
                "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}"
            } else {
                targetDir.absolutePath
            }
            outFile.writeText(
                DeveloperLogFormatter.formatPerformanceReport(_snapshot.value, displayDir),
                Charsets.UTF_8
            )
            "$displayDir/$PUBLIC_PERF_LOG_FILE_NAME"
        }
    }

    fun resetSessionStats() {
        synchronized(frameLock) {
            bufCount = 0
            bufWriteIdx = 0
            winFrames = 0
            winJanky = 0
            winSumTotalMs = 0.0
            winSumGpuMs = 0.0
            winSumSyncMs = 0.0
            winMaxFrameMs = 0f
        }
        synchronized(stateLock) {
            consecutiveElevatedCount = 0
            lastAlertTimeByBucket.clear()
            lastCpuTimeMs = Process.getElapsedCpuTime()
            lastWallTimeMs = SystemClock.elapsedRealtime()
        }
        _snapshot.value = PerformanceTelemetrySnapshot()
    }

    private fun captureSampleInternal(
        forceAlertOnElevated: Boolean,
        forceDetailedMemory: Boolean = false
    ): PerformanceSample {
        val nowEpoch = System.currentTimeMillis()
        val nowWall = SystemClock.elapsedRealtime()
        val nowCpu = Process.getElapsedCpuTime()

        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cpuCorePct: Float
        val cpuTotalPct: Float
        val sampleWindowMs: Long
        synchronized(stateLock) {
            val wallDelta = (nowWall - lastWallTimeMs).coerceAtLeast(0L)
            val cpuDelta = (nowCpu - lastCpuTimeMs).coerceAtLeast(0L)
            sampleWindowMs = if (lastWallTimeMs > 0L) wallDelta else 0L
            if (lastWallTimeMs > 0L && wallDelta >= 200L) {
                cpuCorePct = ((cpuDelta.toFloat() / wallDelta.toFloat()) * 100f).coerceIn(0f, cpuCores * 100f)
                cpuTotalPct = (cpuCorePct / cpuCores.toFloat()).coerceIn(0f, 100f)
            } else {
                cpuCorePct = 0f
                cpuTotalPct = 0f
            }
            lastWallTimeMs = nowWall
            lastCpuTimeMs = nowCpu
        }

        val rt = Runtime.getRuntime()
        val javaMaxMb = (rt.maxMemory().toFloat() / MB_BYTES).coerceAtLeast(1f)
        val javaUsedMb = ((rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L).toFloat() / MB_BYTES)
        val javaPct = ((javaUsedMb / javaMaxMb) * 100f).coerceIn(0f, 100f)
        val nativeMb = Debug.getNativeHeapAllocatedSize().coerceAtLeast(0L).toFloat() / MB_BYTES

        val shouldReadDetailedMem = synchronized(stateLock) {
            val idx = sampleCounter++
            forceAlertOnElevated || forceDetailedMemory || idx == 0 || (idx % 2 == 0)
        }
        val totalPssMb: Float
        val graphicsMb: Float
        if (shouldReadDetailedMem) {
            val debugMem = Debug.MemoryInfo()
            runCatching { Debug.getMemoryInfo(debugMem) }
            totalPssMb = (debugMem.totalPss.coerceAtLeast(0) / 1024f)
            graphicsMb = runCatching {
                (debugMem.getMemoryStat("summary.graphics")?.toIntOrNull() ?: 0).coerceAtLeast(0) / 1024f
            }.getOrDefault(0f)
            synchronized(stateLock) {
                cachedTotalPssMb = totalPssMb
                cachedGraphicsMb = graphicsMb
            }
        } else {
            synchronized(stateLock) {
                totalPssMb = cachedTotalPssMb
                graphicsMb = cachedGraphicsMb
            }
        }

        val sysMemInfo = ActivityManager.MemoryInfo()
        val hasSysMem = runCatching {
            activityManager?.getMemoryInfo(sysMemInfo)
            activityManager != null
        }.getOrDefault(false)
        val availRamMb = if (hasSysMem) sysMemInfo.availMem / MB_BYTES else 0f
        val totalRamMb = if (hasSysMem) sysMemInfo.totalMem / MB_BYTES else 0f
        val isLowMem = hasSysMem && sysMemInfo.lowMemory

        val (coilUsedBytes, coilMaxBytes) = runCatching { coilCacheStatsProvider() }.getOrDefault(0L to 0L)
        val coilUsedMb = coilUsedBytes.coerceAtLeast(0L) / MB_BYTES
        val coilMaxMb = coilMaxBytes.coerceAtLeast(0L) / MB_BYTES

        val refreshHz: Float
        val measuredFrames: Int
        val jankyFrames: Int
        val avgFrameMs: Float
        val p95FrameMs: Float
        val maxFrameMs: Float
        val avgGpuMs: Float
        val avgSyncMs: Float
        synchronized(frameLock) {
            refreshHz = currentRefreshHz
            measuredFrames = winFrames
            jankyFrames = winJanky
            maxFrameMs = winMaxFrameMs
            if (winFrames > 0) {
                avgFrameMs = (winSumTotalMs / winFrames).toFloat()
                avgGpuMs = (winSumGpuMs / winFrames).toFloat()
                avgSyncMs = (winSumSyncMs / winFrames).toFloat()
                val sorted = totalFrameBuf.copyOf(bufCount)
                sorted.sort()
                val idx95 = ((sorted.size - 1) * 0.95f).roundToInt().coerceIn(0, (sorted.size - 1).coerceAtLeast(0))
                p95FrameMs = if (sorted.isNotEmpty()) sorted[idx95] else 0f
            } else {
                avgFrameMs = 0f
                avgGpuMs = 0f
                avgSyncMs = 0f
                p95FrameMs = 0f
            }
            bufCount = 0
            bufWriteIdx = 0
            winFrames = 0
            winJanky = 0
            winSumTotalMs = 0.0
            winSumGpuMs = 0.0
            winSumSyncMs = 0.0
            winMaxFrameMs = 0f
        }

        val frameBudgetMs = 1000f / refreshHz.coerceIn(30f, 240f)
        val jankPct = if (measuredFrames > 0) (jankyFrames.toFloat() / measuredFrames.toFloat()) * 100f else 0f
        val estimatedFps = when {
            measuredFrames > 0 && sampleWindowMs >= 500L ->
                ((measuredFrames * 1000f) / sampleWindowMs.toFloat()).coerceIn(0f, refreshHz)
            avgFrameMs > 0.1f ->
                (1000f / avgFrameMs).coerceIn(0f, refreshHz)
            else -> 0f
        }
        val timeLabel = synchronized(TIME_FORMAT_LOCK) { TIME_FORMAT.format(Date(nowEpoch)) }
        val activeCtx = runCatching { contextSummaryProvider() }.getOrDefault("")

        val rawSample = PerformanceSample(
            timestampEpochMs = nowEpoch,
            formattedTime = timeLabel,
            activeContext = activeCtx,
            javaHeapUsedMb = javaUsedMb,
            javaHeapMaxMb = javaMaxMb,
            javaHeapPercent = javaPct,
            nativeHeapMb = nativeMb,
            totalPssMb = totalPssMb,
            graphicsMemoryMb = graphicsMb,
            coilMemCacheMb = coilUsedMb,
            coilMemCacheMaxMb = coilMaxMb,
            deviceAvailRamMb = availRamMb,
            deviceTotalRamMb = totalRamMb,
            isLowMemory = isLowMem,
            cpuCoreUsagePercent = cpuCorePct,
            cpuTotalCapacityPercent = cpuTotalPct,
            cpuCores = cpuCores,
            activeThreadCount = Thread.activeCount(),
            displayRefreshHz = refreshHz,
            frameBudgetMs = frameBudgetMs,
            measuredFrames = measuredFrames,
            avgFrameMs = avgFrameMs,
            p95FrameMs = p95FrameMs,
            maxFrameMs = maxFrameMs,
            avgGpuMs = avgGpuMs,
            avgSyncUploadMs = avgSyncMs,
            jankyFrames = jankyFrames,
            jankPercent = jankPct,
            estimatedFps = estimatedFps
        )
        val (health, warnings) = PerformanceThresholds.evaluate(rawSample)
        val sample = rawSample.copy(health = health, activeWarnings = warnings)

        val shouldEmitAlert: Boolean
        val alertBucket: String
        synchronized(stateLock) {
            lastSampleEpochMs = nowEpoch
            consecutiveElevatedCount = when (health) {
                PerformanceHealthStatus.HIGH -> consecutiveElevatedCount + 1
                PerformanceHealthStatus.ELEVATED -> consecutiveElevatedCount + 1
                PerformanceHealthStatus.OPTIMAL -> 0
            }
            val trigger = health == PerformanceHealthStatus.HIGH ||
                (health == PerformanceHealthStatus.ELEVATED && (consecutiveElevatedCount >= 2 || forceAlertOnElevated))
            alertBucket = when {
                sample.isLowMemory || sample.javaHeapPercent >= PerformanceThresholds.JAVA_HEAP_WARN_PCT ||
                    sample.totalPssMb >= PerformanceThresholds.TOTAL_PSS_WARN_MB -> "ram"
                sample.graphicsMemoryMb >= PerformanceThresholds.GRAPHICS_MEM_WARN_MB -> "gpu_mem"
                sample.cpuCoreUsagePercent >= PerformanceThresholds.CPU_CORE_WARN_PCT -> "cpu"
                else -> "jank"
            }
            val lastAlertMs = lastAlertTimeByBucket[alertBucket] ?: 0L
            shouldEmitAlert = trigger && (nowEpoch - lastAlertMs >= ALERT_COOLDOWN_MS)
            if (shouldEmitAlert) {
                lastAlertTimeByBucket[alertBucket] = nowEpoch
            }
        }

        val currentSnap = _snapshot.value
        val nextHistory = (listOf(sample) + currentSnap.history).take(MAX_HISTORY_SAMPLES)
        val nextSnapshot = PerformanceTelemetrySnapshot(
            latest = sample,
            history = nextHistory,
            peakTotalPssMb = max(currentSnap.peakTotalPssMb, sample.totalPssMb),
            peakGraphicsMemoryMb = max(currentSnap.peakGraphicsMemoryMb, sample.graphicsMemoryMb),
            peakJavaHeapPercent = max(currentSnap.peakJavaHeapPercent, sample.javaHeapPercent),
            peakCpuCorePercent = max(currentSnap.peakCpuCorePercent, sample.cpuCoreUsagePercent),
            worstFrameMs = max(currentSnap.worstFrameMs, sample.maxFrameMs),
            worstJankPercent = max(currentSnap.worstJankPercent, sample.jankPercent),
            totalFramesMeasured = currentSnap.totalFramesMeasured + sample.measuredFrames,
            totalJankyFrames = currentSnap.totalJankyFrames + sample.jankyFrames,
            alertCount = currentSnap.alertCount + if (shouldEmitAlert) 1 else 0
        )
        _snapshot.value = nextSnapshot

        if (shouldEmitAlert && sample.activeWarnings.isNotEmpty()) {
            val topWarning = sample.activeWarnings.first()
            developerLogRecorder.recordWarning(
                source = "Performance",
                summary = topWarning,
                details = buildString {
                    appendLine("Alert bucket: $alertBucket (${sample.health.label})")
                    sample.activeWarnings.forEach { appendLine("- $it") }
                    appendLine()
                    append(
                        DeveloperLogFormatter.formatPerformanceReport(
                            nextSnapshot,
                            developerLogRecorder.preferredLogFolderDisplay()
                        )
                    )
                }
            )
            writePerformanceLogSync(nextSnapshot)
        }
        return sample
    }

    private fun writePerformanceLogSync(snapshot: PerformanceTelemetrySnapshot) {
        runCatching {
            val targetDir = runCatching { storageManager.defaultLogsDir() }.getOrNull()
                ?: runCatching { appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.apply { mkdirs() } }.getOrNull()
                ?: return@runCatching
            val displayDir = if (targetDir.absolutePath.endsWith("/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}")) {
                "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}"
            } else {
                targetDir.absolutePath
            }
            val outFile = File(targetDir, PUBLIC_PERF_LOG_FILE_NAME)
            outFile.writeText(
                DeveloperLogFormatter.formatPerformanceReport(
                    snapshot,
                    displayDir
                ),
                Charsets.UTF_8
            )
        }
    }

    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)

    companion object {
        private const val PUBLIC_PERF_LOG_FILE_NAME = "performance_metrics.log"
        private const val FRAME_BUF_CAPACITY = 180
        private const val MAX_HISTORY_SAMPLES = 60
        private const val INITIAL_SAMPLE_DELAY_MS = 10_000L
        private const val SAMPLE_INTERVAL_MS = 15_000L
        private const val BATTERY_SAVER_SAMPLE_INTERVAL_MS = 30_000L
        private const val ALERT_COOLDOWN_MS = 30_000L
        private const val MB_BYTES = 1024f * 1024f
        private val TIME_FORMAT_LOCK = Any()
        private val TIME_FORMAT = SimpleDateFormat("HH:mm:ss", Locale.US)
    }
}
