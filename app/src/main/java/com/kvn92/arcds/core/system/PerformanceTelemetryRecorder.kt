package com.kvn92.arcds.core.system

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import com.kvn92.arcds.data.model.CompanionWindowFrameStats
import com.kvn92.arcds.data.model.DeveloperLogFormatter
import com.kvn92.arcds.data.model.FrameStageBreakdown
import com.kvn92.arcds.data.model.MemoryLeakSlopeDetector
import com.kvn92.arcds.data.model.PerformanceHealthStatus
import com.kvn92.arcds.data.model.PerformanceSample
import com.kvn92.arcds.data.model.PerformanceTelemetrySnapshot
import com.kvn92.arcds.data.model.PerformanceThresholds
import com.kvn92.arcds.data.model.SpikePulseBadge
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Dual-speed performance & spike telemetry collector:
 * - Standard mode: lightweight 15s foreground sampling (30s in battery saver).
 * - Developer Spike & Leak Profiler mode: 1.5s sampling, instant FrameMetrics hitch/GPU capture
 *   directly on the frame callback, sudden CPU/RAM/GPU/Power/Thermal delta spike triggers,
 *   monotonic memory-leak slope + WeakReference watcher, and automatic pause during gameplay.
 * All logged entries are strictly technical engineering diagnostics with breadcrumbs and stacks.
 */
class PerformanceTelemetryRecorder(
    context: Context,
    private val storageManager: AppStorageManager,
    private val developerLogRecorder: DeveloperLogRecorder,
    private val telemetryHub: DeveloperTelemetryHub? = null,
    private val contextSummaryProvider: () -> String = { "" },
    private val coilCacheStatsProvider: () -> Pair<Long, Long> = { 0L to 0L },
    private val activeDisplayCountProvider: () -> Int = { 1 }
) {
    private val appContext = context.applicationContext
    private val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val privateLogsDir = File(appContext.filesDir, AppStorageLayout.SUBDIR_LOGS)
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> }
    )

    private val _snapshot = MutableStateFlow(PerformanceTelemetrySnapshot())
    val snapshot: StateFlow<PerformanceTelemetrySnapshot> = _snapshot.asStateFlow()

    private val stateLock = Any()
    private val frameLock = Any()
    private val companionFrameLock = Any()
    private var frameThread: HandlerThread? = null
    private var frameHandler: Handler? = null
    private var attachedWindowRef: WeakReference<Window>? = null
    private var attachedCompanionWindowRef: WeakReference<Window>? = null
    private var currentRefreshHz: Float = 60f
    private var companionRefreshHz: Float = 60f

    // Pre-allocated Screen 2 companion FrameMetrics accumulators (zero per-frame heap allocs)
    private val companionFrameBuf = FloatArray(FRAME_BUF_CAPACITY)
    private var compBufCount: Int = 0
    private var compBufWriteIdx: Int = 0
    private var compFrames: Int = 0
    private var compJanky: Int = 0
    private var compSumTotalMs: Double = 0.0
    private var compSumGpuMs: Double = 0.0
    private var compMaxFrameMs: Float = 0f

    // Pre-allocated frame accumulator arrays for zero-allocation FrameMetrics ingestion.
    private val totalFrameBuf = FloatArray(FRAME_BUF_CAPACITY)
    private var bufCount: Int = 0
    private var bufWriteIdx: Int = 0
    private var winFrames: Int = 0
    private var winJanky: Int = 0
    private var winMissedVsyncs: Int = 0
    private var winSumTotalMs: Double = 0.0
    private var winSumInputMs: Double = 0.0
    private var winSumAnimMs: Double = 0.0
    private var winSumLayoutMs: Double = 0.0
    private var winSumDrawMs: Double = 0.0
    private var winSumSyncMs: Double = 0.0
    private var winSumCmdMs: Double = 0.0
    private var winSumSwapMs: Double = 0.0
    private var winSumGpuMs: Double = 0.0
    private var winMaxFrameMs: Float = 0f
    private var winWorstBreakdown: FrameStageBreakdown? = null

    private var samplingJob: Job? = null
    private var lastCpuTimeMs: Long = -1L
    private var lastWallTimeMs: Long = -1L
    private var lastSampleEpochMs: Long = 0L
    private var consecutiveElevatedCount: Int = 0
    private val lastAlertTimeByBucket = HashMap<String, Long>()
    private var lastInstantHitchAlertMs: Long = 0L

    // Battery drain slope anchor (unplugged)
    private var drainAnchorLevelPct: Int = -1
    private var drainAnchorEpochMs: Long = 0L

    @Volatile
    private var batterySaverMode: Boolean = false
    @Volatile
    private var spikeProfilerEnabled: Boolean = false
    @Volatile
    private var isForegroundActive: Boolean = false
    @Volatile
    private var isGameplaySessionActive: Boolean = false
    @Volatile
    private var deferredDiskFlush: Boolean = false
    @Volatile
    private var deferredPerfLogDirty: Boolean = false

    private var sampleCounter: Int = 0
    private var cachedTotalPssMb: Float = 0f
    private var cachedGraphicsMb: Float = 0f
    private var cachedNativeHeapMb: Float = 0f

    private val companionFrameListener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        try {
            if (metrics == null) return@OnFrameMetricsAvailableListener
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val totalNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (totalNs <= 0L) return@OnFrameMetricsAvailableListener
            val totalMs = totalNs / 1_000_000f
            val cmdNs = metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION).coerceAtLeast(0L)
            val swapNs = metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION).coerceAtLeast(0L)
            val gpuNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                metrics.getMetric(FrameMetrics.GPU_DURATION).coerceAtLeast(0L)
            } else {
                cmdNs + swapNs
            }
            val gpuMs = gpuNs / 1_000_000f
            val deadlineMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val deadlineNs = metrics.getMetric(FrameMetrics.DEADLINE)
                if (deadlineNs > 0L) deadlineNs / 1_000_000f else 1000f / companionRefreshHz.coerceIn(30f, 240f)
            } else {
                1000f / companionRefreshHz.coerceIn(30f, 240f)
            }
            val isJanky = totalMs > deadlineMs * 1.1f
            synchronized(companionFrameLock) {
                companionFrameBuf[compBufWriteIdx] = totalMs
                compBufWriteIdx = (compBufWriteIdx + 1) % FRAME_BUF_CAPACITY
                if (compBufCount < FRAME_BUF_CAPACITY) compBufCount++
                compFrames++
                if (isJanky) compJanky++
                compSumTotalMs += totalMs
                compSumGpuMs += gpuMs
                if (totalMs > compMaxFrameMs) compMaxFrameMs = totalMs
            }
        } catch (_: Throwable) {
            // OEM secondary-display FrameMetrics implementations can throw unexpectedly.
        }
    }

    private val frameListener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        try {
            if (metrics == null) return@OnFrameMetricsAvailableListener
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val totalNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (totalNs <= 0L) return@OnFrameMetricsAvailableListener

            val inputNs = metrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION).coerceAtLeast(0L)
            val animNs = metrics.getMetric(FrameMetrics.ANIMATION_DURATION).coerceAtLeast(0L)
            val layoutNs = metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION).coerceAtLeast(0L)
            val drawNs = metrics.getMetric(FrameMetrics.DRAW_DURATION).coerceAtLeast(0L)
            val syncNs = metrics.getMetric(FrameMetrics.SYNC_DURATION).coerceAtLeast(0L)
            val cmdNs = metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION).coerceAtLeast(0L)
            val swapNs = metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION).coerceAtLeast(0L)
            val gpuNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                metrics.getMetric(FrameMetrics.GPU_DURATION).coerceAtLeast(0L)
            } else {
                cmdNs + swapNs
            }

            val totalMs = totalNs / 1_000_000f
            val inputMs = inputNs / 1_000_000f
            val animMs = animNs / 1_000_000f
            val layoutMs = layoutNs / 1_000_000f
            val drawMs = drawNs / 1_000_000f
            val syncMs = syncNs / 1_000_000f
            val cmdMs = cmdNs / 1_000_000f
            val swapMs = swapNs / 1_000_000f
            val gpuMs = gpuNs / 1_000_000f

            val deadlineMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val deadlineNs = metrics.getMetric(FrameMetrics.DEADLINE)
                if (deadlineNs > 0L) deadlineNs / 1_000_000f else 1000f / currentRefreshHz.coerceIn(30f, 240f)
            } else {
                1000f / currentRefreshHz.coerceIn(30f, 240f)
            }
            val isJankyFrame = totalMs > deadlineMs * 1.1f

            var instantHitchToReport: FrameStageBreakdown? = null
            synchronized(frameLock) {
                totalFrameBuf[bufWriteIdx] = totalMs
                bufWriteIdx = (bufWriteIdx + 1) % FRAME_BUF_CAPACITY
                if (bufCount < FRAME_BUF_CAPACITY) bufCount++

                winFrames++
                if (isJankyFrame) {
                    winJanky++
                    val frameBudgetMs = 1000f / currentRefreshHz.coerceIn(30f, 240f)
                    winMissedVsyncs += kotlin.math.ceil(
                        ((totalMs - deadlineMs).coerceAtLeast(frameBudgetMs) / frameBudgetMs).toDouble()
                    ).toInt().coerceAtLeast(1)
                }
                winSumTotalMs += totalMs
                winSumInputMs += inputMs
                winSumAnimMs += animMs
                winSumLayoutMs += layoutMs
                winSumDrawMs += drawMs
                winSumSyncMs += syncMs
                winSumCmdMs += cmdMs
                winSumSwapMs += swapMs
                winSumGpuMs += gpuMs

                if (totalMs > winMaxFrameMs) {
                    winMaxFrameMs = totalMs
                    winWorstBreakdown = FrameStageBreakdown(
                        totalMs = totalMs,
                        deadlineMs = deadlineMs,
                        inputMs = inputMs,
                        animMs = animMs,
                        layoutMeasureMs = layoutMs,
                        drawMs = drawMs,
                        syncMs = syncMs,
                        commandIssueMs = cmdMs,
                        swapBuffersMs = swapMs,
                        gpuMs = gpuMs
                    )
                }

                // Real-time instant hitch detection when Developer Spike Profiler is active.
                if (spikeProfilerEnabled &&
                    !isGameplaySessionActive &&
                    (totalMs >= PerformanceThresholds.INSTANT_HITCH_TOTAL_MS ||
                        gpuMs >= PerformanceThresholds.INSTANT_HITCH_STAGE_MS ||
                        syncMs >= PerformanceThresholds.INSTANT_HITCH_STAGE_MS)
                ) {
                    val now = System.currentTimeMillis()
                    if (now - lastInstantHitchAlertMs >= DEV_ALERT_COOLDOWN_MS) {
                        lastInstantHitchAlertMs = now
                        instantHitchToReport = FrameStageBreakdown(
                            totalMs = totalMs,
                            deadlineMs = deadlineMs,
                            inputMs = inputMs,
                            animMs = animMs,
                            layoutMeasureMs = layoutMs,
                            drawMs = drawMs,
                            syncMs = syncMs,
                            commandIssueMs = cmdMs,
                            swapBuffersMs = swapMs,
                            gpuMs = gpuMs
                        )
                    }
                }
            }

            instantHitchToReport?.let { breakdown ->
                scope.launch {
                    recordInstantFrameHitch(breakdown)
                }
            }
        } catch (_: Throwable) {
            // OEM FrameMetrics implementations can throw unexpectedly on background HandlerThread.
        }
    }

    private fun recordInstantFrameHitch(breakdown: FrameStageBreakdown) {
        val now = System.currentTimeMillis()
        val ctx = resolveCombinedContext()
        val breadcrumbs = telemetryHub?.snapshotBreadcrumbs(12).orEmpty()
        val stacks = telemetryHub?.captureActiveAppThreadStacks(maxThreads = 4, maxFramesPerThread = 14).orEmpty()
        val summary = "FRAME_HITCH ${breakdown.dominantStage} total=${fmt1(breakdown.totalMs)}ms gpu=${fmt1(breakdown.gpuMs)}ms sync=${fmt1(breakdown.syncMs)}ms"
        val details = buildString {
            appendLine(breakdown.formatTechnical())
            appendLine("refreshHz=${fmt0(currentRefreshHz)} context=$ctx")
            appendLine(DeveloperLogFormatter.formatBreadcrumbs(breadcrumbs))
            if (stacks.isNotBlank()) {
                appendLine()
                appendLine(stacks)
            }
        }.trimEnd()
        val isCritical = breakdown.totalMs >= 200f || breakdown.gpuMs >= 50f
        if (isCritical) {
            developerLogRecorder.recordError(
                source = "Spike:GPU",
                summary = summary,
                extraDetails = details
            )
        } else {
            developerLogRecorder.recordWarning(
                source = "Spike:GPU",
                summary = summary,
                details = details
            )
        }
        emitSpikePulse(
            SpikePulseBadge(
                category = "GPU",
                label = "GPU ${fmt0(breakdown.totalMs)}ms",
                isCritical = isCritical,
                timestampEpochMs = now
            )
        )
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

    fun attachCompanionWindow(window: Window) {
        synchronized(stateLock) {
            val existing = attachedCompanionWindowRef?.get()
            if (existing === window) {
                updateCompanionRefreshRateLocked(window)
                return
            }
            detachCompanionWindowLocked()
            val thread = frameThread ?: HandlerThread("cfe-frame-metrics", Process.THREAD_PRIORITY_BACKGROUND).apply {
                start()
            }.also { frameThread = it }
            val handler = frameHandler ?: Handler(thread.looper).also { frameHandler = it }
            updateCompanionRefreshRateLocked(window)
            val attached = runCatching {
                window.addOnFrameMetricsAvailableListener(companionFrameListener, handler)
                true
            }.getOrDefault(false)
            if (attached) {
                attachedCompanionWindowRef = WeakReference(window)
            }
        }
    }

    fun detachCompanionWindow(window: Window? = null) {
        synchronized(stateLock) {
            val existing = attachedCompanionWindowRef?.get()
            if (window == null || existing === window) {
                detachCompanionWindowLocked()
            }
        }
    }

    private fun detachCompanionWindowLocked() {
        val existing = attachedCompanionWindowRef?.get()
        if (existing != null) {
            runCatching { existing.removeOnFrameMetricsAvailableListener(companionFrameListener) }
        }
        attachedCompanionWindowRef = null
    }

    fun resetCompanionWindowStats() {
        synchronized(companionFrameLock) {
            compBufCount = 0
            compBufWriteIdx = 0
            compFrames = 0
            compJanky = 0
            compSumTotalMs = 0.0
            compSumGpuMs = 0.0
            compMaxFrameMs = 0f
        }
    }

    fun consumeCompanionWindowStats(): CompanionWindowFrameStats {
        synchronized(companionFrameLock) {
            val frames = compFrames
            val janky = compJanky
            val maxMs = compMaxFrameMs
            val avgMs = if (frames > 0) (compSumTotalMs / frames).toFloat() else 0f
            val avgGpu = if (frames > 0) (compSumGpuMs / frames).toFloat() else 0f
            val jankPct = if (frames > 0) (janky.toFloat() / frames.toFloat()) * 100f else 0f
            val p95Ms = if (compBufCount > 0) {
                val sorted = companionFrameBuf.copyOf(compBufCount)
                sorted.sort()
                val idx95 = ((sorted.size - 1) * 0.95f).roundToInt().coerceIn(0, sorted.lastIndex)
                sorted[idx95]
            } else {
                0f
            }
            compBufCount = 0
            compBufWriteIdx = 0
            compFrames = 0
            compJanky = 0
            compSumTotalMs = 0.0
            compSumGpuMs = 0.0
            compMaxFrameMs = 0f
            return CompanionWindowFrameStats(
                frames = frames,
                avgFrameMs = avgMs,
                p95FrameMs = p95Ms,
                maxFrameMs = maxMs,
                jankPercent = jankPct,
                avgGpuMs = avgGpu
            )
        }
    }

    fun setDeferredDiskFlush(enabled: Boolean) {
        deferredDiskFlush = enabled
        if (!enabled && deferredPerfLogDirty) {
            deferredPerfLogDirty = false
            val snap = _snapshot.value
            scope.launch(Dispatchers.IO) {
                writePerformanceLogSync(snap)
            }
        }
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

    private fun updateCompanionRefreshRateLocked(window: Window) {
        val rate = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.context.display?.refreshRate
            } else {
                @Suppress("DEPRECATION")
                window.windowManager.defaultDisplay?.refreshRate
            }
        }.getOrNull() ?: 60f
        companionRefreshHz = if (rate.isFinite() && rate in 30f..240f) rate else 60f
    }

    fun setBatterySaverMode(enabled: Boolean) {
        batterySaverMode = enabled
    }

    fun setSpikeProfilerEnabled(enabled: Boolean) {
        val changed = synchronized(stateLock) {
            val prev = spikeProfilerEnabled
            spikeProfilerEnabled = enabled
            prev != enabled
        }
        _snapshot.value = _snapshot.value.copy(
            profilerActive = enabled && isForegroundActive && !isGameplaySessionActive,
            profilerPausedForGameplay = enabled && isGameplaySessionActive
        )
        if (changed && isForegroundActive && !isGameplaySessionActive) {
            restartSamplingLoop()
        }
    }

    /**
     * Auto-pauses high-frequency profiling whenever an emulator/game session is active so games
     * keep 100% CPU/GPU headroom, and automatically resumes when returning to the launcher.
     */
    fun setGameplaySessionActive(active: Boolean) {
        val changed = synchronized(stateLock) {
            val prev = isGameplaySessionActive
            isGameplaySessionActive = active
            prev != active
        }
        _snapshot.value = _snapshot.value.copy(
            profilerActive = spikeProfilerEnabled && isForegroundActive && !active,
            profilerPausedForGameplay = spikeProfilerEnabled && active
        )
        if (changed) {
            if (active) {
                synchronized(stateLock) {
                    samplingJob?.cancel()
                    samplingJob = null
                }
            } else if (isForegroundActive) {
                restartSamplingLoop()
            }
        }
    }

    fun setForegroundActive(active: Boolean) {
        synchronized(stateLock) {
            isForegroundActive = active
            if (active && !isGameplaySessionActive) {
                if (samplingJob?.isActive != true) {
                    startSamplingLoopLocked()
                }
            } else {
                samplingJob?.cancel()
                samplingJob = null
            }
        }
        _snapshot.value = _snapshot.value.copy(
            profilerActive = spikeProfilerEnabled && active && !isGameplaySessionActive,
            profilerPausedForGameplay = spikeProfilerEnabled && isGameplaySessionActive
        )
    }

    private fun restartSamplingLoop() {
        synchronized(stateLock) {
            samplingJob?.cancel()
            samplingJob = null
            if (isForegroundActive && !isGameplaySessionActive) {
                startSamplingLoopLocked()
            }
        }
    }

    private fun startSamplingLoopLocked() {
        lastCpuTimeMs = Process.getElapsedCpuTime()
        lastWallTimeMs = SystemClock.elapsedRealtime()
        samplingJob = scope.launch {
            delay(if (spikeProfilerEnabled) DEV_INITIAL_SAMPLE_DELAY_MS else INITIAL_SAMPLE_DELAY_MS)
            while (isActive) {
                captureSampleInternal(forceAlertOnElevated = false)
                val intervalMs = when {
                    spikeProfilerEnabled -> DEV_SAMPLE_INTERVAL_MS
                    batterySaverMode -> BATTERY_SAVER_SAMPLE_INTERVAL_MS
                    else -> SAMPLE_INTERVAL_MS
                }
                delay(intervalMs)
            }
        }
    }

    @Suppress("DEPRECATION")
    fun recordTrimMemory(level: Int, captureAndWriteReport: Boolean = true) {
        val isPressureLevel = level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        if (!isPressureLevel || !captureAndWriteReport) return
        val levelName = when (level) {
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> "TRIM_MEMORY_RUNNING_LOW"
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> "TRIM_MEMORY_RUNNING_CRITICAL"
            ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> "TRIM_MEMORY_COMPLETE"
            else -> "TRIM_LEVEL_$level"
        }
        scope.launch {
            val sample = captureSampleInternal(forceAlertOnElevated = true, forceDetailedMemory = true)
            val breadcrumbs = telemetryHub?.snapshotBreadcrumbs(12).orEmpty()
            developerLogRecorder.recordWarning(
                source = "MemoryPressure",
                summary = "ON_TRIM_MEMORY level=$levelName($level) pss=${fmt1(sample.totalPssMb)}MB availRam=${fmt1(sample.deviceAvailRamMb)}MB",
                details = buildString {
                    appendLine("trimLevel=$levelName($level) totalPssMb=${fmt1(sample.totalPssMb)} javaHeapMb=${fmt1(sample.javaHeapUsedMb)}/${fmt1(sample.javaHeapMaxMb)} nativeHeapMb=${fmt1(sample.nativeHeapMb)} graphicsMb=${fmt1(sample.graphicsMemoryMb)} coilMemMb=${fmt1(sample.coilMemCacheMb)}")
                    appendLine(DeveloperLogFormatter.formatBreadcrumbs(breadcrumbs))
                    appendLine()
                    append(
                        DeveloperLogFormatter.formatPerformanceReport(
                            _snapshot.value,
                            developerLogRecorder.preferredLogFolderDisplay()
                        )
                    )
                }
            )
            writePerformanceLogSync(_snapshot.value)
        }
    }

    data class GcLeakAuditResult(
        val summaryLine: String,
        val leakWatchdogLabel: String,
        val retainedCount: Int,
        val hasLeakSlope: Boolean,
        val leakSuspected: Boolean,
        val pssDeltaMb: Float,
        val javaDeltaMb: Float
    )

    /**
     * One-tap stress/maintenance action: snapshots memory before & after System.gc() + weak-ref
     * leak sweep and logs exact technical reclamation & retained-instance counts.
     */
    suspend fun runForceGcAndLeakCheckDetailed(): GcLeakAuditResult = withContext(Dispatchers.Default) {
        val before = captureMemoryProbeSample()
        System.gc()
        runCatching { System.runFinalization() }
        delay(220L)
        System.gc()
        delay(120L)
        val after = captureMemoryProbeSample()
        val retained = telemetryHub?.sweepRetainedObjects(minRetentionAgeMs = 3_000L, onlyNewAlerts = false).orEmpty()
        val slope = MemoryLeakSlopeDetector.detect(_snapshot.value.history)
        val pssDelta = after.totalPssMb - before.totalPssMb
        val javaDelta = after.javaHeapUsedMb - before.javaHeapUsedMb
        val leakSuspected = retained.isNotEmpty() || slope != null
        val leakWatchdogLabel = when {
            retained.isNotEmpty() -> "retainedRefs=${retained.size} (${retained.first().tag})"
            slope != null -> slope.formatTechnical()
            else -> "clean (watchedRefs=${telemetryHub?.watchedRefCount() ?: 0})"
        }
        _snapshot.value = _snapshot.value.copy(
            latest = after.copy(suspectedLeakSummary = if (leakSuspected) leakWatchdogLabel else null),
            leakCheckSummary = leakWatchdogLabel
        )
        val summary = "GC_LEAK_CHECK pssDelta=${signed1(pssDelta)}MB javaDelta=${signed1(javaDelta)}MB retainedRefs=${retained.size}"
        val details = buildString {
            appendLine("before: pss=${fmt1(before.totalPssMb)}MB java=${fmt1(before.javaHeapUsedMb)}MB native=${fmt1(before.nativeHeapMb)}MB gfx=${fmt1(before.graphicsMemoryMb)}MB coil=${fmt1(before.coilMemCacheMb)}MB")
            appendLine("after:  pss=${fmt1(after.totalPssMb)}MB java=${fmt1(after.javaHeapUsedMb)}MB native=${fmt1(after.nativeHeapMb)}MB gfx=${fmt1(after.graphicsMemoryMb)}MB coil=${fmt1(after.coilMemCacheMb)}MB")
            appendLine("delta:  pss=${signed1(pssDelta)}MB java=${signed1(javaDelta)}MB native=${signed1(after.nativeHeapMb - before.nativeHeapMb)}MB gfx=${signed1(after.graphicsMemoryMb - before.graphicsMemoryMb)}MB")
            appendLine("slopeDetector=${slope?.formatTechnical() ?: "NONE"}")
            appendLine("watchedRefs=${telemetryHub?.watchedRefCount() ?: 0} retainedCount=${retained.size}")
            retained.forEach { appendLine("  ${it.formatTechnical()}") }
            appendLine("context=${resolveCombinedContext()}")
        }.trimEnd()
        if (leakSuspected) {
            developerLogRecorder.recordWarning("MemoryLeak", summary, details)
        } else {
            developerLogRecorder.recordInfo("StressTest", summary, details)
        }
        val line = "GC complete: PSS ${signed1(pssDelta)} MB, Java ${signed1(javaDelta)} MB, retained refs: ${retained.size}"
        GcLeakAuditResult(
            summaryLine = line,
            leakWatchdogLabel = leakWatchdogLabel,
            retainedCount = retained.size,
            hasLeakSlope = slope != null,
            leakSuspected = leakSuspected,
            pssDeltaMb = pssDelta,
            javaDeltaMb = javaDelta
        )
    }

    suspend fun runForceGcAndLeakCheck(): String = runForceGcAndLeakCheckDetailed().summaryLine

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
            winMissedVsyncs = 0
            winSumTotalMs = 0.0
            winSumInputMs = 0.0
            winSumAnimMs = 0.0
            winSumLayoutMs = 0.0
            winSumDrawMs = 0.0
            winSumSyncMs = 0.0
            winSumCmdMs = 0.0
            winSumSwapMs = 0.0
            winSumGpuMs = 0.0
            winMaxFrameMs = 0f
            winWorstBreakdown = null
        }
        synchronized(stateLock) {
            consecutiveElevatedCount = 0
            lastAlertTimeByBucket.clear()
            lastInstantHitchAlertMs = 0L
            drainAnchorLevelPct = -1
            drainAnchorEpochMs = 0L
            lastCpuTimeMs = Process.getElapsedCpuTime()
            lastWallTimeMs = SystemClock.elapsedRealtime()
        }
        _snapshot.value = PerformanceTelemetrySnapshot(
            profilerActive = spikeProfilerEnabled && isForegroundActive && !isGameplaySessionActive,
            profilerPausedForGameplay = spikeProfilerEnabled && isGameplaySessionActive
        )
    }

    fun captureImmediateSample(): PerformanceSample =
        captureSampleInternal(forceAlertOnElevated = false, forceDetailedMemory = true)

    /**
     * Captures live FrameMetrics, CPU, Java Heap, Coil RAM cache, and Power/Thermal metrics
     * without walking `/proc/self/smaps` (`Debug.getMemoryInfo`), reusing cached PSS/Graphics/Native
     * values once initialized so rapid mid-phase stress-test ticks never introduce kernel read stalls.
     */
    fun captureLightweightSample(): PerformanceSample =
        captureSampleInternal(
            forceAlertOnElevated = false,
            forceDetailedMemory = false,
            skipDetailedMemory = true
        )

    private fun captureMemoryProbeSample(): PerformanceSample =
        captureSampleInternal(
            forceAlertOnElevated = false,
            forceDetailedMemory = true,
            skipDetailedMemory = false,
            commitToSnapshot = false
        )

    private fun captureSampleInternal(
        forceAlertOnElevated: Boolean,
        forceDetailedMemory: Boolean = false,
        skipDetailedMemory: Boolean = false,
        commitToSnapshot: Boolean = true
    ): PerformanceSample {
        val nowEpoch = System.currentTimeMillis()
        val nowWall = SystemClock.elapsedRealtime()
        val nowCpu = Process.getElapsedCpuTime()
        val devProfilerOn = spikeProfilerEnabled
        val currentSnap = _snapshot.value
        val previousSample = currentSnap.latest

        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cpuCorePct: Float
        val cpuTotalPct: Float
        val sampleWindowMs: Long
        val shouldConsumeWindow: Boolean
        synchronized(stateLock) {
            val wallDelta = (nowWall - lastWallTimeMs).coerceAtLeast(0L)
            val cpuDelta = (nowCpu - lastCpuTimeMs).coerceAtLeast(0L)
            sampleWindowMs = if (lastWallTimeMs > 0L) wallDelta else 0L
            shouldConsumeWindow = commitToSnapshot && (lastWallTimeMs <= 0L || wallDelta >= MIN_SAMPLE_WINDOW_MS)
            if (shouldConsumeWindow) {
                if (lastWallTimeMs > 0L && wallDelta >= MIN_SAMPLE_WINDOW_MS) {
                    cpuCorePct = ((cpuDelta.toFloat() / wallDelta.toFloat()) * 100f).coerceIn(0f, cpuCores * 100f)
                    cpuTotalPct = (cpuCorePct / cpuCores.toFloat()).coerceIn(0f, 100f)
                } else {
                    cpuCorePct = previousSample?.cpuCoreUsagePercent ?: 0f
                    cpuTotalPct = previousSample?.cpuTotalCapacityPercent ?: 0f
                }
                lastWallTimeMs = nowWall
                lastCpuTimeMs = nowCpu
            } else {
                // Coalesce sub-500ms callers without resetting CPU/frame accumulators (eliminates prev=0% bursts).
                cpuCorePct = previousSample?.cpuCoreUsagePercent ?: 0f
                cpuTotalPct = previousSample?.cpuTotalCapacityPercent ?: 0f
            }
        }

        val rt = Runtime.getRuntime()
        val javaMaxMb = (rt.maxMemory().toFloat() / MB_BYTES).coerceAtLeast(1f)
        val javaUsedMb = ((rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L).toFloat() / MB_BYTES)
        val javaPct = ((javaUsedMb / javaMaxMb) * 100f).coerceIn(0f, 100f)
        val allocatorNativeMb = Debug.getNativeHeapAllocatedSize().coerceAtLeast(0L).toFloat() / MB_BYTES

        val shouldReadDetailedMem = synchronized(stateLock) {
            if (skipDetailedMemory && cachedTotalPssMb > 0.1f) {
                false
            } else {
                val idx = sampleCounter++
                forceAlertOnElevated || forceDetailedMemory || idx == 0 ||
                    (devProfilerOn && idx % 4 == 0) ||
                    (!devProfilerOn && idx % 2 == 0)
            }
        }
        val totalPssMb: Float
        val graphicsMb: Float
        val nativeMb: Float
        if (shouldReadDetailedMem) {
            val debugMem = Debug.MemoryInfo()
            runCatching { Debug.getMemoryInfo(debugMem) }
            totalPssMb = (debugMem.totalPss.coerceAtLeast(0) / 1024f)
            graphicsMb = runCatching {
                (debugMem.getMemoryStat("summary.graphics")?.toIntOrNull() ?: 0).coerceAtLeast(0) / 1024f
            }.getOrDefault(0f)
            val summaryNativeKb = runCatching {
                (debugMem.getMemoryStat("summary.native-heap")?.toIntOrNull() ?: 0).coerceAtLeast(0)
            }.getOrDefault(0)
            val debugNativeMb = when {
                summaryNativeKb > 0 -> summaryNativeKb / 1024f
                debugMem.nativePss > 0 -> debugMem.nativePss / 1024f
                else -> 0f
            }
            nativeMb = max(allocatorNativeMb, debugNativeMb)
            synchronized(stateLock) {
                cachedTotalPssMb = totalPssMb
                cachedGraphicsMb = graphicsMb
                cachedNativeHeapMb = nativeMb
            }
        } else {
            synchronized(stateLock) {
                totalPssMb = cachedTotalPssMb
                graphicsMb = cachedGraphicsMb
                nativeMb = max(allocatorNativeMb, cachedNativeHeapMb)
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

        // Power & Thermal telemetry (zero extra permissions)
        val powerReading = readPowerAndThermal(nowEpoch)
        val activeDisplays = runCatching { activeDisplayCountProvider().coerceIn(1, 2) }.getOrDefault(1)

        val refreshHz: Float
        val measuredFrames: Int
        val jankyFrames: Int
        var missedVsyncs = 0
        val avgFrameMs: Float
        val p95FrameMs: Float
        val maxFrameMs: Float
        val avgInputMs: Float
        val avgAnimMs: Float
        val avgLayoutMs: Float
        val avgDrawMs: Float
        val avgSyncMs: Float
        val avgCmdMs: Float
        val avgSwapMs: Float
        val avgGpuMs: Float
        val worstBreakdown: FrameStageBreakdown?
        synchronized(frameLock) {
            refreshHz = currentRefreshHz
            if (shouldConsumeWindow) {
                measuredFrames = winFrames
                jankyFrames = winJanky
                missedVsyncs = winMissedVsyncs
                maxFrameMs = winMaxFrameMs
                worstBreakdown = winWorstBreakdown
                if (winFrames > 0) {
                    avgFrameMs = (winSumTotalMs / winFrames).toFloat()
                    avgInputMs = (winSumInputMs / winFrames).toFloat()
                    avgAnimMs = (winSumAnimMs / winFrames).toFloat()
                    avgLayoutMs = (winSumLayoutMs / winFrames).toFloat()
                    avgDrawMs = (winSumDrawMs / winFrames).toFloat()
                    avgSyncMs = (winSumSyncMs / winFrames).toFloat()
                    avgCmdMs = (winSumCmdMs / winFrames).toFloat()
                    avgSwapMs = (winSumSwapMs / winFrames).toFloat()
                    avgGpuMs = (winSumGpuMs / winFrames).toFloat()
                    val sorted = totalFrameBuf.copyOf(bufCount)
                    sorted.sort()
                    val idx95 = ((sorted.size - 1) * 0.95f).roundToInt().coerceIn(0, (sorted.size - 1).coerceAtLeast(0))
                    p95FrameMs = if (sorted.isNotEmpty()) sorted[idx95] else 0f
                } else {
                    avgFrameMs = 0f
                    avgInputMs = 0f
                    avgAnimMs = 0f
                    avgLayoutMs = 0f
                    avgDrawMs = 0f
                    avgSyncMs = 0f
                    avgCmdMs = 0f
                    avgSwapMs = 0f
                    avgGpuMs = 0f
                    p95FrameMs = 0f
                }
                bufCount = 0
                bufWriteIdx = 0
                winFrames = 0
                winJanky = 0
                winMissedVsyncs = 0
                winSumTotalMs = 0.0
                winSumInputMs = 0.0
                winSumAnimMs = 0.0
                winSumLayoutMs = 0.0
                winSumDrawMs = 0.0
                winSumSyncMs = 0.0
                winSumCmdMs = 0.0
                winSumSwapMs = 0.0
                winSumGpuMs = 0.0
                winMaxFrameMs = 0f
                winWorstBreakdown = null
            } else {
                // Non-destructive peek when sampled inside < 500ms window
                measuredFrames = previousSample?.measuredFrames ?: 0
                jankyFrames = previousSample?.jankyFrames ?: 0
                maxFrameMs = previousSample?.maxFrameMs ?: 0f
                worstBreakdown = previousSample?.worstFrameBreakdown
                avgFrameMs = previousSample?.avgFrameMs ?: 0f
                avgInputMs = previousSample?.avgInputMs ?: 0f
                avgAnimMs = previousSample?.avgAnimMs ?: 0f
                avgLayoutMs = previousSample?.avgLayoutMeasureMs ?: 0f
                avgDrawMs = previousSample?.avgDrawMs ?: 0f
                avgSyncMs = previousSample?.avgSyncUploadMs ?: 0f
                avgCmdMs = previousSample?.avgCommandIssueMs ?: 0f
                avgSwapMs = previousSample?.avgSwapBuffersMs ?: 0f
                avgGpuMs = previousSample?.avgGpuMs ?: 0f
                p95FrameMs = previousSample?.p95FrameMs ?: 0f
            }
        }

        val frameBudgetMs = 1000f / refreshHz.coerceIn(30f, 240f)
        val jankPct = if (measuredFrames > 0) (jankyFrames.toFloat() / measuredFrames.toFloat()) * 100f else 0f
        val estimatedFps = when {
            !shouldConsumeWindow -> previousSample?.estimatedFps ?: 0f
            measuredFrames > 0 ->
                computeEffectiveFps(
                    refreshHz = refreshHz,
                    measuredFrames = measuredFrames,
                    missedVsyncSlots = missedVsyncs,
                    sampleWindowMs = sampleWindowMs
                )
            avgFrameMs > 0.1f ->
                (1000f / avgFrameMs).coerceIn(0f, refreshHz)
            else -> 0f
        }
        val timeLabel = synchronized(TIME_FORMAT_LOCK) { TIME_FORMAT.format(Date(nowEpoch)) }
        val activeCtx = resolveCombinedContext()

        val baseSample = PerformanceSample(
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
            estimatedFps = estimatedFps,
            avgInputMs = avgInputMs,
            avgAnimMs = avgAnimMs,
            avgLayoutMeasureMs = avgLayoutMs,
            avgDrawMs = avgDrawMs,
            avgCommandIssueMs = avgCmdMs,
            avgSwapBuffersMs = avgSwapMs,
            worstFrameBreakdown = worstBreakdown,
            batteryCurrentMa = powerReading.currentMa,
            batteryVoltageMv = powerReading.voltageMv,
            powerDrawWatts = powerReading.powerWatts,
            batteryTempC = powerReading.tempC,
            batteryLevelPct = powerReading.levelPct,
            drainRatePctPerHr = powerReading.drainPctPerHr,
            isCharging = powerReading.isCharging,
            thermalStatusCode = powerReading.thermalCode,
            thermalStatusLabel = powerReading.thermalLabel,
            activeDisplayCount = activeDisplays
        )

        if (!commitToSnapshot) {
            return baseSample
        }

        // Evaluate leak slope & retained weak references when Developer Spike Profiler is enabled.
        val provisionalHistory = if (shouldConsumeWindow) {
            (listOf(baseSample) + currentSnap.history).take(MAX_HISTORY_SAMPLES)
        } else {
            currentSnap.history
        }
        val leakSlope = if (devProfilerOn && shouldConsumeWindow) MemoryLeakSlopeDetector.detect(provisionalHistory) else null
        val retainedObjects = if (devProfilerOn && shouldConsumeWindow) {
            telemetryHub?.sweepRetainedObjects(minRetentionAgeMs = 10_000L, onlyNewAlerts = true).orEmpty()
        } else {
            emptyList()
        }
        val suspectedLeakSummary = when {
            retainedObjects.isNotEmpty() -> retainedObjects.first().formatTechnical()
            leakSlope != null -> leakSlope.formatTechnical()
            else -> null
        }

        val sampleWithLeak = baseSample.copy(suspectedLeakSummary = suspectedLeakSummary)
        val (health, warnings) = PerformanceThresholds.evaluate(sampleWithLeak)
        val sample = sampleWithLeak.copy(health = health, activeWarnings = warnings)
        val deltaSpikes = if (devProfilerOn && shouldConsumeWindow) {
            PerformanceThresholds.evaluateDeltaSpikes(previousSample, sample)
        } else {
            emptyList()
        }

        val cooldownMs = if (devProfilerOn) DEV_ALERT_COOLDOWN_MS else ALERT_COOLDOWN_MS
        var emittedCount = 0
        var latestBadge: SpikePulseBadge? = currentSnap.lastSpikeBadge

        // 1) Fire sudden delta spikes immediately in Developer Spike Profiler mode
        for (spike in deltaSpikes) {
            val allowed = synchronized(stateLock) {
                val lastMs = lastAlertTimeByBucket[spike.bucket] ?: 0L
                if (nowEpoch - lastMs >= cooldownMs) {
                    lastAlertTimeByBucket[spike.bucket] = nowEpoch
                    true
                } else {
                    false
                }
            }
            if (allowed) {
                emittedCount++
                latestBadge = SpikePulseBadge(
                    category = spike.bucket.uppercase(Locale.US),
                    label = spike.badgeLabel,
                    isCritical = spike.isCritical,
                    timestampEpochMs = nowEpoch
                )
                val includeStacks = spike.bucket == "cpu" || spike.bucket == "ram" || spike.bucket == "power"
                val detailBody = buildTechnicalSpikeBody(
                    bucket = spike.bucket,
                    sample = sample,
                    headline = spike.technicalSummary,
                    includeStacks = includeStacks,
                    extraLines = emptyList()
                )
                if (spike.isCritical) {
                    developerLogRecorder.recordError(spike.source, spike.technicalSummary, extraDetails = detailBody)
                } else {
                    developerLogRecorder.recordWarning(spike.source, spike.technicalSummary, details = detailBody)
                }
            }
        }

        // 2) Fire retained-object or monotonic slope memory leak alert immediately
        if (devProfilerOn && suspectedLeakSummary != null) {
            val leakAllowed = synchronized(stateLock) {
                val lastMs = lastAlertTimeByBucket["leak"] ?: 0L
                if (nowEpoch - lastMs >= LEAK_ALERT_COOLDOWN_MS || retainedObjects.isNotEmpty()) {
                    lastAlertTimeByBucket["leak"] = nowEpoch
                    true
                } else {
                    false
                }
            }
            if (leakAllowed) {
                emittedCount++
                val badgeText = if (retainedObjects.isNotEmpty()) {
                    "LEAK ${retainedObjects.size}REF"
                } else {
                    "LEAK +${fmt0(leakSlope?.deltaMb ?: 0f)}M"
                }
                latestBadge = SpikePulseBadge("LEAK", badgeText, isCritical = true, timestampEpochMs = nowEpoch)
                val extra = retainedObjects.map { it.formatTechnical() }
                val detailBody = buildTechnicalSpikeBody(
                    bucket = "leak",
                    sample = sample,
                    headline = suspectedLeakSummary,
                    includeStacks = true,
                    extraLines = extra
                )
                developerLogRecorder.recordError("MemoryLeak", suspectedLeakSummary, extraDetails = detailBody)
            }
        }

        // 3) Standard threshold alert (immediate on HIGH or in Dev Profiler; 2 consecutive in standard mode)
        val shouldEmitThresholdAlert: Boolean
        val alertBucket: String
        val alertSource: String
        val alertBadgeText: String
        synchronized(stateLock) {
            lastSampleEpochMs = nowEpoch
            consecutiveElevatedCount = when (health) {
                PerformanceHealthStatus.HIGH,
                PerformanceHealthStatus.ELEVATED -> consecutiveElevatedCount + 1
                PerformanceHealthStatus.OPTIMAL -> 0
            }
            val trigger = health == PerformanceHealthStatus.HIGH ||
                (health == PerformanceHealthStatus.ELEVATED && (devProfilerOn || consecutiveElevatedCount >= 2 || forceAlertOnElevated))
            val (pssWarnMb, _) = PerformanceThresholds.pssThresholdsForDevice(sample.deviceTotalRamMb)
            val (powerWarnWatts, _) = PerformanceThresholds.powerThresholdsForDisplayCount(sample.activeDisplayCount)
            when {
                sample.isLowMemory || sample.javaHeapPercent >= PerformanceThresholds.JAVA_HEAP_WARN_PCT ||
                    sample.totalPssMb >= pssWarnMb -> {
                    alertBucket = "ram"
                    alertSource = "Spike:RAM"
                    alertBadgeText = "RAM ${fmt0(sample.totalPssMb)}M"
                }
                sample.graphicsMemoryMb >= PerformanceThresholds.GRAPHICS_MEM_WARN_MB -> {
                    alertBucket = "gpu_mem"
                    alertSource = "Spike:GPU"
                    alertBadgeText = "VRAM ${fmt0(sample.graphicsMemoryMb)}M"
                }
                sample.cpuCoreUsagePercent >= PerformanceThresholds.CPU_CORE_WARN_PCT -> {
                    alertBucket = "cpu"
                    alertSource = "Spike:CPU"
                    alertBadgeText = "CPU ${fmt0(sample.cpuCoreUsagePercent)}%"
                }
                (!sample.isCharging && (sample.powerDrawWatts >= powerWarnWatts ||
                    sample.drainRatePctPerHr >= PerformanceThresholds.DRAIN_WARN_PCT_PER_HR)) ||
                    sample.batteryTempC >= PerformanceThresholds.BATTERY_TEMP_WARN_C ||
                    sample.thermalStatusCode >= PerformanceThresholds.THERMAL_STATUS_MODERATE -> {
                    alertBucket = "power"
                    alertSource = "Spike:Power"
                    alertBadgeText = if (sample.thermalStatusCode >= PerformanceThresholds.THERMAL_STATUS_MODERATE) {
                        sample.thermalStatusLabel.removePrefix("THERMAL_STATUS_")
                    } else {
                        "PWR ${fmt1(sample.powerDrawWatts)}W"
                    }
                }
                else -> {
                    alertBucket = "jank"
                    alertSource = "Spike:GPU"
                    alertBadgeText = "JANK ${fmt0(sample.jankPercent)}%"
                }
            }
            val lastAlertMs = lastAlertTimeByBucket[alertBucket] ?: 0L
            shouldEmitThresholdAlert = trigger && (nowEpoch - lastAlertMs >= cooldownMs)
            if (shouldEmitThresholdAlert) {
                lastAlertTimeByBucket[alertBucket] = nowEpoch
            }
        }

        val nextHistory = if (shouldConsumeWindow) {
            (listOf(sample) + currentSnap.history).take(MAX_HISTORY_SAMPLES)
        } else {
            currentSnap.history
        }
        val worstThermalLabel = if (sample.thermalStatusCode >= thermalCodeFromLabel(currentSnap.worstThermalStatusLabel)) {
            sample.thermalStatusLabel
        } else {
            currentSnap.worstThermalStatusLabel
        }

        if (shouldEmitThresholdAlert && sample.activeWarnings.isNotEmpty()) {
            emittedCount++
            latestBadge = SpikePulseBadge(
                category = alertBucket.uppercase(Locale.US),
                label = alertBadgeText,
                isCritical = sample.health == PerformanceHealthStatus.HIGH,
                timestampEpochMs = nowEpoch
            )
        }

        val clearedStaleLeakSlope = currentSnap.leakCheckSummary?.startsWith("LEAK_SLOPE") == true &&
            suspectedLeakSummary == null &&
            sample.javaHeapPercent < MemoryLeakSlopeDetector.MIN_JAVA_UTILIZATION_PCT_FOR_LEAK
        val nextLeakSummary = when {
            suspectedLeakSummary != null -> suspectedLeakSummary
            clearedStaleLeakSlope -> null
            else -> currentSnap.leakCheckSummary
        }

        val frameDeltaMeasured = if (shouldConsumeWindow) sample.measuredFrames else 0
        val frameDeltaJanky = if (shouldConsumeWindow) sample.jankyFrames else 0

        val nextSnapshot = PerformanceTelemetrySnapshot(
            latest = sample,
            history = nextHistory,
            peakTotalPssMb = max(currentSnap.peakTotalPssMb, sample.totalPssMb),
            peakGraphicsMemoryMb = max(currentSnap.peakGraphicsMemoryMb, sample.graphicsMemoryMb),
            peakJavaHeapPercent = max(currentSnap.peakJavaHeapPercent, sample.javaHeapPercent),
            peakCpuCorePercent = max(currentSnap.peakCpuCorePercent, sample.cpuCoreUsagePercent),
            worstFrameMs = max(currentSnap.worstFrameMs, sample.maxFrameMs),
            worstJankPercent = max(currentSnap.worstJankPercent, sample.jankPercent),
            totalFramesMeasured = currentSnap.totalFramesMeasured + frameDeltaMeasured,
            totalJankyFrames = currentSnap.totalJankyFrames + frameDeltaJanky,
            alertCount = currentSnap.alertCount + emittedCount,
            peakPowerDrawWatts = max(currentSnap.peakPowerDrawWatts, sample.powerDrawWatts),
            peakBatteryTempC = max(currentSnap.peakBatteryTempC, sample.batteryTempC),
            worstThermalStatusLabel = worstThermalLabel,
            lastSpikeBadge = latestBadge,
            leakCheckSummary = nextLeakSummary,
            profilerActive = spikeProfilerEnabled && isForegroundActive && !isGameplaySessionActive,
            profilerPausedForGameplay = spikeProfilerEnabled && isGameplaySessionActive
        )
        _snapshot.value = nextSnapshot

        if (shouldEmitThresholdAlert && sample.activeWarnings.isNotEmpty()) {
            val topWarning = sample.activeWarnings.first()
            val detailBody = buildTechnicalSpikeBody(
                bucket = alertBucket,
                sample = sample,
                headline = topWarning,
                includeStacks = devProfilerOn && (alertBucket == "cpu" || alertBucket == "jank" || alertBucket == "ram"),
                extraLines = sample.activeWarnings,
                snapshotForReport = nextSnapshot
            )
            if (sample.health == PerformanceHealthStatus.HIGH) {
                developerLogRecorder.recordError(alertSource, topWarning, extraDetails = detailBody)
            } else {
                developerLogRecorder.recordWarning(alertSource, topWarning, details = detailBody)
            }
            writePerformanceLogSync(nextSnapshot)
        } else if (emittedCount > 0) {
            writePerformanceLogSync(nextSnapshot)
        }
        return sample
    }

    private fun buildTechnicalSpikeBody(
        bucket: String,
        sample: PerformanceSample,
        headline: String,
        includeStacks: Boolean,
        extraLines: List<String>,
        snapshotForReport: PerformanceTelemetrySnapshot? = null
    ): String = buildString {
        appendLine("bucket=$bucket health=${sample.health.name} context=${sample.activeContext}")
        appendLine("trigger=$headline")
        if (extraLines.isNotEmpty()) {
            appendLine("violations:")
            extraLines.forEach { appendLine("  - $it") }
        }
        appendLine(
            "mem: pss=${fmt1(sample.totalPssMb)}MB java=${fmt1(sample.javaHeapUsedMb)}/${fmt1(sample.javaHeapMaxMb)}MB(${fmt0(sample.javaHeapPercent)}%) " +
                "native=${fmt1(sample.nativeHeapMb)}MB gfx=${fmt1(sample.graphicsMemoryMb)}MB coil=${fmt1(sample.coilMemCacheMb)}/${fmt1(sample.coilMemCacheMaxMb)}MB availSys=${fmt1(sample.deviceAvailRamMb)}MB"
        )
        appendLine(
            "cpu: corePct=${fmt0(sample.cpuCoreUsagePercent)}% totalPct=${fmt0(sample.cpuTotalCapacityPercent)}% cores=${sample.cpuCores} threads=${sample.activeThreadCount}"
        )
        appendLine(
            "gpu: hz=${fmt0(sample.displayRefreshHz)} frames=${sample.measuredFrames} avg=${fmt1(sample.avgFrameMs)}ms p95=${fmt1(sample.p95FrameMs)}ms max=${fmt1(sample.maxFrameMs)}ms " +
                "jank=${fmt1(sample.jankPercent)}% stages[in=${fmt1(sample.avgInputMs)} anim=${fmt1(sample.avgAnimMs)} lay=${fmt1(sample.avgLayoutMeasureMs)} drw=${fmt1(sample.avgDrawMs)} sync=${fmt1(sample.avgSyncUploadMs)} cmd=${fmt1(sample.avgCommandIssueMs)} swp=${fmt1(sample.avgSwapBuffersMs)} gpu=${fmt1(sample.avgGpuMs)}]"
        )
        sample.worstFrameBreakdown?.let { appendLine("worstFrame: ${it.formatTechnical()}") }
        appendLine(
            "pwr: watts=${fmt2(sample.powerDrawWatts)}W currentMa=${fmt0(sample.batteryCurrentMa)}mA voltageMv=${sample.batteryVoltageMv}mV " +
                "tempC=${fmt1(sample.batteryTempC)}C level=${sample.batteryLevelPct}% drain=${fmt1(sample.drainRatePctPerHr)}%/hr charging=${sample.isCharging} thermal=${sample.thermalStatusLabel}(${sample.thermalStatusCode})"
        )
        val breadcrumbs = telemetryHub?.snapshotBreadcrumbs(12).orEmpty()
        if (breadcrumbs.isNotEmpty()) {
            appendLine()
            appendLine(DeveloperLogFormatter.formatBreadcrumbs(breadcrumbs))
        }
        if (includeStacks) {
            val stacks = telemetryHub?.captureActiveAppThreadStacks().orEmpty()
            if (stacks.isNotBlank()) {
                appendLine()
                appendLine(stacks)
            }
        }
        if (snapshotForReport != null) {
            appendLine()
            append(
                DeveloperLogFormatter.formatPerformanceReport(
                    snapshotForReport,
                    developerLogRecorder.preferredLogFolderDisplay()
                )
            )
        }
    }.trimEnd()

    private data class PowerThermalReading(
        val currentMa: Float,
        val voltageMv: Int,
        val powerWatts: Float,
        val tempC: Float,
        val levelPct: Int,
        val drainPctPerHr: Float,
        val isCharging: Boolean,
        val thermalCode: Int,
        val thermalLabel: String
    )

    private fun readPowerAndThermal(nowEpochMs: Long): PowerThermalReading {
        val batteryIntent = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isCharging = plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val voltageMv = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0).coerceAtLeast(0)
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = (tempTenths / 10f).coerceIn(0f, 100f)
        val levelRaw = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scaleRaw = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val levelPct = if (levelRaw >= 0 && scaleRaw > 0) ((levelRaw * 100) / scaleRaw).coerceIn(0, 100) else -1

        val currentNowUa = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Int.MIN_VALUE
        }.getOrDefault(Int.MIN_VALUE)
        val currentAvgUa = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE) ?: Int.MIN_VALUE
        }.getOrDefault(Int.MIN_VALUE)

        val chosenUa = when {
            currentNowUa != Int.MIN_VALUE && currentNowUa != 0 -> currentNowUa
            currentAvgUa != Int.MIN_VALUE && currentAvgUa != 0 -> currentAvgUa
            else -> 0
        }
        // OEMs differ on sign convention (negative vs positive while discharging) and occasionally report mA instead of µA.
        val absRaw = abs(chosenUa).toFloat()
        val currentMa = if (absRaw > 20_000f) absRaw / 1000f else if (absRaw > 0f) absRaw / 1000f else 0f
        // Note: on devices that return mA directly (e.g., 850 instead of 850000), absRaw/1000 would be 0.85 mA; normalize realistically.
        val normalizedMa = when {
            absRaw <= 0f -> 0f
            absRaw < 10_000f -> absRaw // Already in mA on some Qualcomm/MediaTek kernels
            else -> absRaw / 1000f     // Standard Android µA -> mA
        }
        val effectiveVoltageV = if (voltageMv in 2500..15000) voltageMv / 1000f else 3.85f
        val powerWatts = if (normalizedMa > 0f) (normalizedMa * effectiveVoltageV) / 1000f else 0f

        var drainPctPerHr = 0f
        synchronized(stateLock) {
            if (isCharging || levelPct < 0) {
                drainAnchorLevelPct = levelPct
                drainAnchorEpochMs = nowEpochMs
            } else if (drainAnchorLevelPct < 0 || drainAnchorEpochMs <= 0L || levelPct > drainAnchorLevelPct) {
                drainAnchorLevelPct = levelPct
                drainAnchorEpochMs = nowEpochMs
            } else {
                val elapsedMs = nowEpochMs - drainAnchorEpochMs
                val dropPct = drainAnchorLevelPct - levelPct
                if (dropPct >= 2 && elapsedMs >= 60_000L) {
                    drainPctPerHr = (dropPct.toFloat() * 3_600_000f) / elapsedMs.toFloat()
                }
            }
        }

        val thermalCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE }
                .getOrDefault(PowerManager.THERMAL_STATUS_NONE)
        } else {
            0
        }
        val thermalLabel = thermalStatusName(thermalCode)

        return PowerThermalReading(
            currentMa = normalizedMa,
            voltageMv = voltageMv,
            powerWatts = powerWatts,
            tempC = tempC,
            levelPct = levelPct,
            drainPctPerHr = drainPctPerHr,
            isCharging = isCharging,
            thermalCode = thermalCode,
            thermalLabel = thermalLabel
        )
    }

    private fun thermalStatusName(code: Int): String = when (code) {
        PowerManager.THERMAL_STATUS_NONE -> "THERMAL_STATUS_NONE"
        PowerManager.THERMAL_STATUS_LIGHT -> "THERMAL_STATUS_LIGHT"
        PowerManager.THERMAL_STATUS_MODERATE -> "THERMAL_STATUS_MODERATE"
        PowerManager.THERMAL_STATUS_SEVERE -> "THERMAL_STATUS_SEVERE"
        PowerManager.THERMAL_STATUS_CRITICAL -> "THERMAL_STATUS_CRITICAL"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "THERMAL_STATUS_EMERGENCY"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "THERMAL_STATUS_SHUTDOWN"
        else -> "THERMAL_STATUS_$code"
    }

    private fun thermalCodeFromLabel(label: String): Int = when (label) {
        "THERMAL_STATUS_NONE" -> 0
        "THERMAL_STATUS_LIGHT" -> 1
        "THERMAL_STATUS_MODERATE" -> 2
        "THERMAL_STATUS_SEVERE" -> 3
        "THERMAL_STATUS_CRITICAL" -> 4
        "THERMAL_STATUS_EMERGENCY" -> 5
        "THERMAL_STATUS_SHUTDOWN" -> 6
        else -> 0
    }

    private fun resolveCombinedContext(): String {
        val base = runCatching { contextSummaryProvider() }.getOrDefault("")
        val hubCtx = telemetryHub?.currentContextSummary().orEmpty()
        return when {
            hubCtx.isNotBlank() && base.isNotBlank() && !hubCtx.contains(base) -> "$base | $hubCtx"
            hubCtx.isNotBlank() -> hubCtx
            else -> base
        }
    }

    private fun emitSpikePulse(badge: SpikePulseBadge) {
        _snapshot.value = _snapshot.value.copy(
            alertCount = _snapshot.value.alertCount + 1,
            lastSpikeBadge = badge
        )
    }

    fun writePerformanceLogToFile(
        targetFile: File,
        displayDir: String
    ): Boolean = runCatching {
        targetFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
        targetFile.writeText(
            DeveloperLogFormatter.formatPerformanceReport(
                _snapshot.value,
                displayDir
            ),
            Charsets.UTF_8
        )
        true
    }.getOrDefault(false)

    private fun writePerformanceLogSync(snapshot: PerformanceTelemetrySnapshot) {
        if (deferredDiskFlush) {
            deferredPerfLogDirty = true
            return
        }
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

    private fun fmt0(v: Float): String = String.format(Locale.US, "%.0f", v)
    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)
    private fun fmt2(v: Float): String = String.format(Locale.US, "%.2f", v)
    private fun signed1(v: Float): String = if (v >= 0f) "+${fmt1(v)}" else fmt1(v)

    companion object {
        private const val PUBLIC_PERF_LOG_FILE_NAME = "performance_metrics.log"
        private const val MIN_SAMPLE_WINDOW_MS = 500L
        private const val FRAME_BUF_CAPACITY = 180
        private const val MAX_HISTORY_SAMPLES = 60
        private const val INITIAL_SAMPLE_DELAY_MS = 10_000L
        private const val DEV_INITIAL_SAMPLE_DELAY_MS = 1_200L
        private const val SAMPLE_INTERVAL_MS = 15_000L
        private const val DEV_SAMPLE_INTERVAL_MS = 1_500L
        private const val BATTERY_SAVER_SAMPLE_INTERVAL_MS = 30_000L
        private const val ALERT_COOLDOWN_MS = 30_000L
        private const val DEV_ALERT_COOLDOWN_MS = 6_000L
        private const val LEAK_ALERT_COOLDOWN_MS = 30_000L
        private const val MB_BYTES = 1024f * 1024f
        private val TIME_FORMAT_LOCK = Any()
        private val TIME_FORMAT = SimpleDateFormat("HH:mm:ss", Locale.US)

        fun computeEffectiveFps(
            refreshHz: Float,
            measuredFrames: Int,
            missedVsyncSlots: Int,
            sampleWindowMs: Long
        ): Float {
            if (measuredFrames <= 0) return 0f
            val safeHz = refreshHz.coerceIn(30f, 240f)
            val smoothFps = (
                safeHz * measuredFrames.toFloat() /
                    (measuredFrames + missedVsyncSlots.coerceAtLeast(0)).coerceAtLeast(1).toFloat()
                ).coerceIn(0f, safeHz)
            return if (sampleWindowMs >= MIN_SAMPLE_WINDOW_MS) {
                val submittedFps = ((measuredFrames * 1000f) / sampleWindowMs.toFloat()).coerceIn(0f, safeHz)
                if (submittedFps >= safeHz * 0.78f) minOf(submittedFps, smoothFps) else smoothFps
            } else {
                smoothFps
            }
        }
    }
}
