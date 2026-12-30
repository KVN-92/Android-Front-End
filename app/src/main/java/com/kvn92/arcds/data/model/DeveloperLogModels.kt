package com.kvn92.arcds.data.model

import java.util.Locale

/**
 * Severity levels for recorded developer crash, error, spike, and trace logs.
 * Pure Kotlin (zero Android or java.io.File imports) for JVM testing and ui/ purity.
 */
enum class DeveloperLogSeverity(val label: String) {
    CRASH("CRASH"),
    ERROR("ERROR"),
    WARNING("WARN"),
    INFO("INFO")
}

/**
 * Standardized filter categories for the Developer Diagnostics Issues viewer.
 */
enum class DeveloperLogFilterCategory(val label: String) {
    ALL("All"),
    CRASH("Crash"),
    CPU("CPU"),
    GPU("GPU"),
    RAM_LEAK("RAM/Leak"),
    POWER("Power"),
    TRACES("Traces")
}

object DeveloperLogCategoryClassifier {
    fun matches(entry: DeveloperLogEntry, category: DeveloperLogFilterCategory): Boolean {
        if (category == DeveloperLogFilterCategory.ALL) return true
        val src = entry.source.lowercase(Locale.US)
        val sum = entry.summary.lowercase(Locale.US)
        return when (category) {
            DeveloperLogFilterCategory.ALL -> true
            DeveloperLogFilterCategory.CRASH ->
                entry.severity == DeveloperLogSeverity.CRASH ||
                    src.contains("crash") ||
                    src.contains("anr") ||
                    src.contains("processexit") ||
                    src.contains("uncaught")
            DeveloperLogFilterCategory.CPU ->
                src.contains("spike:cpu") ||
                    (src == "performance" && sum.contains("cpu"))
            DeveloperLogFilterCategory.GPU ->
                src.contains("spike:gpu") ||
                    (src == "performance" && (sum.contains("gpu") || sum.contains("jank") || sum.contains("frame") || sum.contains("hitch")))
            DeveloperLogFilterCategory.RAM_LEAK ->
                src.contains("spike:ram") ||
                    src.contains("memoryleak") ||
                    src.contains("memorypressure") ||
                    src.contains("stresstest") ||
                    (src == "performance" && (sum.contains("ram") || sum.contains("heap") || sum.contains("pss") || sum.contains("leak")))
            DeveloperLogFilterCategory.POWER ->
                src.contains("spike:power") ||
                    src.contains("thermal") ||
                    sum.contains("thermal") ||
                    sum.contains("power") ||
                    sum.contains("battery")
            DeveloperLogFilterCategory.TRACES ->
                src.startsWith("trace:")
        }
    }
}

/**
 * Immutable recorded crash, spike, leak, trace, or warning entry displayed in Settings -> Developer.
 */
data class DeveloperLogEntry(
    val id: String,
    val timestampEpochMs: Long,
    val formattedTime: String,
    val severity: DeveloperLogSeverity,
    val source: String,
    val summary: String,
    val details: String,
    val appVersion: String,
    val deviceInfo: String
)

/**
 * Resource health classification computed from live RAM, CPU, GPU/frame, and power/thermal telemetry.
 */
enum class PerformanceHealthStatus(val label: String) {
    OPTIMAL("Optimal"),
    ELEVATED("Elevated"),
    HIGH("High Usage")
}

/**
 * Timestamped action/state breadcrumb captured in a bounded ring for root-cause attribution.
 */
data class DeveloperBreadcrumb(
    val timestampEpochMs: Long,
    val formattedTime: String,
    val category: String,
    val detail: String
)

/**
 * Thread-safe bounded ring buffer holding the most recent launcher breadcrumbs.
 */
class DeveloperBreadcrumbRing(private val capacity: Int = 24) {
    private val lock = Any()
    private val items = ArrayDeque<DeveloperBreadcrumb>(capacity)

    fun record(
        timestampEpochMs: Long,
        formattedTime: String,
        category: String,
        detail: String
    ) {
        val cleanCat = category.trim().ifBlank { "APP" }.take(24)
        val cleanDetail = DeveloperLogSanitizer.redact(detail.trim()).take(180)
        if (cleanDetail.isEmpty()) return
        synchronized(lock) {
            if (items.size >= capacity) {
                items.removeFirst()
            }
            items.addLast(
                DeveloperBreadcrumb(
                    timestampEpochMs = timestampEpochMs,
                    formattedTime = formattedTime,
                    category = cleanCat,
                    detail = cleanDetail
                )
            )
        }
    }

    fun snapshot(limit: Int = capacity): List<DeveloperBreadcrumb> = synchronized(lock) {
        if (items.isEmpty()) emptyList() else items.takeLast(limit.coerceAtLeast(1))
    }

    fun clear() = synchronized(lock) { items.clear() }
}

/**
 * Exact Android FrameMetrics pipeline stage breakdown for a slow/janky frame.
 */
data class FrameStageBreakdown(
    val totalMs: Float,
    val deadlineMs: Float,
    val inputMs: Float,
    val animMs: Float,
    val layoutMeasureMs: Float,
    val drawMs: Float,
    val syncMs: Float,
    val commandIssueMs: Float,
    val swapBuffersMs: Float,
    val gpuMs: Float
) {
    val dominantStage: String
        get() {
            val stages = listOf(
                "GPU_DURATION" to gpuMs,
                "SYNC_DURATION" to syncMs,
                "DRAW_DURATION" to drawMs,
                "LAYOUT_MEASURE_DURATION" to layoutMeasureMs,
                "COMMAND_ISSUE_DURATION" to commandIssueMs,
                "SWAP_BUFFERS_DURATION" to swapBuffersMs,
                "ANIMATION_DURATION" to animMs,
                "INPUT_HANDLING_DURATION" to inputMs
            )
            return stages.maxByOrNull { it.second }?.takeIf { it.second > 0.1f }?.first ?: "TOTAL_DURATION"
        }

    fun formatTechnical(): String =
        "dominant=$dominantStage total=${f1(totalMs)}ms deadline=${f1(deadlineMs)}ms " +
            "[input=${f1(inputMs)} anim=${f1(animMs)} layout=${f1(layoutMeasureMs)} " +
            "draw=${f1(drawMs)} sync=${f1(syncMs)} cmd=${f1(commandIssueMs)} " +
            "swap=${f1(swapBuffersMs)} gpu=${f1(gpuMs)}]"

    private fun f1(v: Float): String = String.format(Locale.US, "%.1f", v)
}

/**
 * Brief HUD spike pulse indicator emitted whenever a spike or leak is recorded.
 */
data class SpikePulseBadge(
    val category: String,
    val label: String,
    val isCritical: Boolean,
    val timestampEpochMs: Long
)

/**
 * Monotonic growth slope detector flagging sustained Java Heap, Native Heap, or GPU Graphics
 * memory leaks across consecutive profiler windows without reclamation.
 */
object MemoryLeakSlopeDetector {
    const val MIN_CONSECUTIVE_WINDOWS = 5
    const val MIN_JAVA_GROWTH_MB = 35f
    const val MIN_JAVA_UTILIZATION_PCT_FOR_LEAK = 45f
    const val MIN_NATIVE_GROWTH_MB = 35f
    const val MIN_GRAPHICS_GROWTH_MB = 30f
    const val MIN_PSS_GROWTH_MB = 45f

    data class LeakSignal(
        val metricName: String,
        val startMb: Float,
        val endMb: Float,
        val deltaMb: Float,
        val windowCount: Int,
        val slopeMbPerWindow: Float
    ) {
        fun formatTechnical(): String =
            "LEAK_SLOPE metric=$metricName windows=$windowCount start=${f1(startMb)}MB " +
                "end=${f1(endMb)}MB delta=+${f1(deltaMb)}MB slope=+${f1(slopeMbPerWindow)}MB/win"

        private fun f1(v: Float): String = String.format(Locale.US, "%.1f", v)
    }

    /**
     * Evaluates newest-first history samples and returns the strongest monotonic leak signal if
     * at least [MIN_CONSECUTIVE_WINDOWS] samples rise steadily with a net delta above threshold.
     */
    fun detect(historyNewestFirst: List<PerformanceSample>): LeakSignal? {
        if (historyNewestFirst.size < MIN_CONSECUTIVE_WINDOWS) return null
        val chronological = historyNewestFirst.take(MIN_CONSECUTIVE_WINDOWS).asReversed()

        fun checkSeries(name: String, minDelta: Float, extractor: (PerformanceSample) -> Float): LeakSignal? {
            val values = chronological.map(extractor)
            val first = values.first()
            val last = values.last()
            if (first <= 0.1f || last <= first) return null
            val delta = last - first
            if (delta < minDelta) return null
            // Require strictly non-decreasing (allowing <= 1.0 MB measurement noise) with >= 3 rising steps.
            var risingSteps = 0
            for (i in 1 until values.size) {
                val step = values[i] - values[i - 1]
                if (step < -1.0f) return null
                if (step >= 1.5f) risingSteps++
            }
            if (risingSteps < 3) return null
            return LeakSignal(
                metricName = name,
                startMb = first,
                endMb = last,
                deltaMb = delta,
                windowCount = chronological.size,
                slopeMbPerWindow = delta / (chronological.size - 1).toFloat()
            )
        }

        // Ignore normal low-utilization ART Eden/young-gen pre-GC ramps (< 45% heap)
        val javaSlope = if (chronological.last().javaHeapPercent >= MIN_JAVA_UTILIZATION_PCT_FOR_LEAK) {
            checkSeries("javaHeapUsedMb", MIN_JAVA_GROWTH_MB) { it.javaHeapUsedMb }
        } else {
            null
        }

        return checkSeries("totalPssMb", MIN_PSS_GROWTH_MB) { it.totalPssMb }
            ?: checkSeries("graphicsMemoryMb", MIN_GRAPHICS_GROWTH_MB) { it.graphicsMemoryMb }
            ?: javaSlope
            ?: checkSeries("nativeHeapMb", MIN_NATIVE_GROWTH_MB) { it.nativeHeapMb }
    }
}

/**
 * Single foreground resource snapshot capturing app RAM/heap, GPU graphics memory,
 * CPU usage, FrameMetrics stage timings, and Battery/Thermal power telemetry.
 */
data class PerformanceSample(
    val timestampEpochMs: Long,
    val formattedTime: String,
    val activeContext: String,
    val javaHeapUsedMb: Float,
    val javaHeapMaxMb: Float,
    val javaHeapPercent: Float,
    val nativeHeapMb: Float,
    val totalPssMb: Float,
    val graphicsMemoryMb: Float,
    val coilMemCacheMb: Float,
    val coilMemCacheMaxMb: Float,
    val deviceAvailRamMb: Float,
    val deviceTotalRamMb: Float,
    val isLowMemory: Boolean,
    val cpuCoreUsagePercent: Float,
    val cpuTotalCapacityPercent: Float,
    val cpuCores: Int,
    val activeThreadCount: Int,
    val displayRefreshHz: Float,
    val frameBudgetMs: Float,
    val measuredFrames: Int,
    val avgFrameMs: Float,
    val p95FrameMs: Float,
    val maxFrameMs: Float,
    val avgGpuMs: Float,
    val avgSyncUploadMs: Float,
    val jankyFrames: Int,
    val jankPercent: Float,
    val estimatedFps: Float,
    val health: PerformanceHealthStatus = PerformanceHealthStatus.OPTIMAL,
    val activeWarnings: List<String> = emptyList(),
    val avgInputMs: Float = 0f,
    val avgAnimMs: Float = 0f,
    val avgLayoutMeasureMs: Float = 0f,
    val avgDrawMs: Float = 0f,
    val avgCommandIssueMs: Float = 0f,
    val avgSwapBuffersMs: Float = 0f,
    val worstFrameBreakdown: FrameStageBreakdown? = null,
    val batteryCurrentMa: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val powerDrawWatts: Float = 0f,
    val batteryTempC: Float = 0f,
    val batteryLevelPct: Int = -1,
    val drainRatePctPerHr: Float = 0f,
    val isCharging: Boolean = false,
    val thermalStatusCode: Int = 0,
    val thermalStatusLabel: String = "THERMAL_STATUS_NONE",
    val suspectedLeakSummary: String? = null,
    val activeDisplayCount: Int = 1
)

/**
 * Rolling session performance snapshot shown in Settings -> Developer -> Live Performance & HUD.
 */
data class PerformanceTelemetrySnapshot(
    val latest: PerformanceSample? = null,
    val history: List<PerformanceSample> = emptyList(),
    val peakTotalPssMb: Float = 0f,
    val peakGraphicsMemoryMb: Float = 0f,
    val peakJavaHeapPercent: Float = 0f,
    val peakCpuCorePercent: Float = 0f,
    val worstFrameMs: Float = 0f,
    val worstJankPercent: Float = 0f,
    val totalFramesMeasured: Long = 0L,
    val totalJankyFrames: Long = 0L,
    val alertCount: Int = 0,
    val peakPowerDrawWatts: Float = 0f,
    val peakBatteryTempC: Float = 0f,
    val worstThermalStatusLabel: String = "THERMAL_STATUS_NONE",
    val lastSpikeBadge: SpikePulseBadge? = null,
    val leakCheckSummary: String? = null,
    val profilerActive: Boolean = false,
    val profilerPausedForGameplay: Boolean = false
)

/**
 * Pure-Kotlin technical threshold & sudden-delta evaluator flagging CPU, GPU/FrameMetrics,
 * RAM, Power/Thermal, and Memory-Leak anomalies with exact diagnostic strings.
 */
object PerformanceThresholds {
    const val JAVA_HEAP_WARN_PCT = 75f
    const val JAVA_HEAP_HIGH_PCT = 88f
    const val TOTAL_PSS_WARN_MB = 380f
    const val TOTAL_PSS_HIGH_MB = 520f
    const val TOTAL_PSS_WARN_HIGH_RAM_MB = 490f
    const val TOTAL_PSS_HIGH_HIGH_RAM_MB = 660f

    /**
     * Scales PSS warning/high thresholds for 12–16 GB+ multi-display flagship handhelds (whose
     * normal dual-window ART + GPU composition baseline is ~385–425 MB) so idle operation evaluates
     * as OPTIMAL while preserving strict 380 / 520 MB ceilings on <= 8 GB devices.
     */
    fun pssThresholdsForDevice(deviceTotalRamMb: Float): Pair<Float, Float> =
        if (deviceTotalRamMb >= 10_000f) {
            TOTAL_PSS_WARN_HIGH_RAM_MB to TOTAL_PSS_HIGH_HIGH_RAM_MB
        } else {
            TOTAL_PSS_WARN_MB to TOTAL_PSS_HIGH_MB
        }
    const val GRAPHICS_MEM_WARN_MB = 180f
    const val GRAPHICS_MEM_HIGH_MB = 260f
    const val CPU_CORE_WARN_PCT = 85f
    const val CPU_CORE_HIGH_PCT = 140f
    const val JANK_WARN_PCT = 18f
    const val JANK_HIGH_PCT = 35f
    const val MIN_FRAMES_FOR_JANK = 10
    const val FROZEN_FRAME_MS = 150f

    // Fast Developer Spike Profiler thresholds & single-window delta triggers
    const val INSTANT_HITCH_TOTAL_MS = 100f
    const val INSTANT_HITCH_STAGE_MS = 32f
    const val CPU_DELTA_SPIKE_PCT = 75f
    const val PSS_DELTA_SPIKE_MB = 40f
    const val GRAPHICS_DELTA_SPIKE_MB = 25f
    const val POWER_WARN_WATTS = 3.5f
    const val POWER_HIGH_WATTS = 4.5f
    const val POWER_WARN_DUAL_DISPLAY_WATTS = 4.8f
    const val POWER_HIGH_DUAL_DISPLAY_WATTS = 6.0f
    const val POWER_DELTA_SPIKE_WATTS = 2.0f
    const val DRAIN_WARN_PCT_PER_HR = 18f
    const val BATTERY_TEMP_WARN_C = 41f
    const val BATTERY_TEMP_HIGH_C = 45f
    const val THERMAL_STATUS_MODERATE = 2
    const val THERMAL_STATUS_SEVERE = 3

    /**
     * Dual-OLED handhelds naturally draw ~3.6–4.3W at 25C when both screens are actively
     * driven simultaneously, so scale continuous wattage ceilings cleanly when 2 displays render.
     */
    fun powerThresholdsForDisplayCount(activeDisplayCount: Int): Pair<Float, Float> =
        if (activeDisplayCount >= 2) {
            POWER_WARN_DUAL_DISPLAY_WATTS to POWER_HIGH_DUAL_DISPLAY_WATTS
        } else {
            POWER_WARN_WATTS to POWER_HIGH_WATTS
        }

    data class DeltaSpike(
        val bucket: String,
        val source: String,
        val badgeLabel: String,
        val isCritical: Boolean,
        val technicalSummary: String
    )

    fun evaluate(sample: PerformanceSample): Pair<PerformanceHealthStatus, List<String>> {
        var severity = PerformanceHealthStatus.OPTIMAL
        val warnings = mutableListOf<String>()

        fun bump(target: PerformanceHealthStatus, message: String) {
            warnings.add(message)
            if (target.ordinal > severity.ordinal) {
                severity = target
            }
        }

        if (sample.isLowMemory) {
            bump(
                PerformanceHealthStatus.HIGH,
                "MEM_LOW_FLAG availRamMb=${fmt1(sample.deviceAvailRamMb)} totalRamMb=${fmt1(sample.deviceTotalRamMb)}"
            )
        }
        when {
            sample.javaHeapPercent >= JAVA_HEAP_HIGH_PCT ->
                bump(
                    PerformanceHealthStatus.HIGH,
                    "JAVA_HEAP_CRITICAL pct=${fmt0(sample.javaHeapPercent)}% used=${fmt1(sample.javaHeapUsedMb)}MB max=${fmt1(sample.javaHeapMaxMb)}MB"
                )
            sample.javaHeapPercent >= JAVA_HEAP_WARN_PCT ->
                bump(
                    PerformanceHealthStatus.ELEVATED,
                    "JAVA_HEAP_ELEVATED pct=${fmt0(sample.javaHeapPercent)}% used=${fmt1(sample.javaHeapUsedMb)}MB max=${fmt1(sample.javaHeapMaxMb)}MB"
                )
        }
        val (pssWarnMb, pssHighMb) = pssThresholdsForDevice(sample.deviceTotalRamMb)
        when {
            sample.totalPssMb >= pssHighMb ->
                bump(PerformanceHealthStatus.HIGH, "RAM_PSS_HIGH totalPssMb=${fmt1(sample.totalPssMb)} nativeHeapMb=${fmt1(sample.nativeHeapMb)}")
            sample.totalPssMb >= pssWarnMb ->
                bump(PerformanceHealthStatus.ELEVATED, "RAM_PSS_ELEVATED totalPssMb=${fmt1(sample.totalPssMb)} nativeHeapMb=${fmt1(sample.nativeHeapMb)}")
        }
        when {
            sample.graphicsMemoryMb >= GRAPHICS_MEM_HIGH_MB ->
                bump(PerformanceHealthStatus.HIGH, "GPU_MEM_HIGH summary.graphics=${fmt1(sample.graphicsMemoryMb)}MB coilMem=${fmt1(sample.coilMemCacheMb)}MB")
            sample.graphicsMemoryMb >= GRAPHICS_MEM_WARN_MB ->
                bump(PerformanceHealthStatus.ELEVATED, "GPU_MEM_ELEVATED summary.graphics=${fmt1(sample.graphicsMemoryMb)}MB coilMem=${fmt1(sample.coilMemCacheMb)}MB")
        }
        when {
            sample.cpuCoreUsagePercent >= CPU_CORE_HIGH_PCT ->
                bump(
                    PerformanceHealthStatus.HIGH,
                    "CPU_HIGH corePct=${fmt0(sample.cpuCoreUsagePercent)}% totalPct=${fmt0(sample.cpuTotalCapacityPercent)}% cores=${sample.cpuCores} threads=${sample.activeThreadCount}"
                )
            sample.cpuCoreUsagePercent >= CPU_CORE_WARN_PCT ->
                bump(
                    PerformanceHealthStatus.ELEVATED,
                    "CPU_ELEVATED corePct=${fmt0(sample.cpuCoreUsagePercent)}% totalPct=${fmt0(sample.cpuTotalCapacityPercent)}% threads=${sample.activeThreadCount}"
                )
        }
        if (sample.measuredFrames >= MIN_FRAMES_FOR_JANK) {
            when {
                sample.jankPercent >= JANK_HIGH_PCT ->
                    bump(
                        PerformanceHealthStatus.HIGH,
                        "JANK_HIGH pct=${fmt0(sample.jankPercent)}% frames=${sample.jankyFrames}/${sample.measuredFrames} p95=${fmt1(sample.p95FrameMs)}ms budget=${fmt1(sample.frameBudgetMs)}ms"
                    )
                sample.jankPercent >= JANK_WARN_PCT ->
                    bump(
                        PerformanceHealthStatus.ELEVATED,
                        "JANK_ELEVATED pct=${fmt0(sample.jankPercent)}% p95=${fmt1(sample.p95FrameMs)}ms budget=${fmt1(sample.frameBudgetMs)}ms"
                    )
            }
            if (sample.avgGpuMs > sample.frameBudgetMs * 1.15f) {
                bump(
                    PerformanceHealthStatus.HIGH,
                    "GPU_BUDGET_EXCEEDED avgGpuMs=${fmt1(sample.avgGpuMs)} avgSyncMs=${fmt1(sample.avgSyncUploadMs)} budgetMs=${fmt1(sample.frameBudgetMs)}"
                )
            } else if ((sample.jankPercent >= 4.0f && sample.p95FrameMs > sample.frameBudgetMs * 1.8f) ||
                sample.p95FrameMs > sample.frameBudgetMs * 2.35f
            ) {
                bump(
                    PerformanceHealthStatus.ELEVATED,
                    "P95_FRAME_SPIKE p95Ms=${fmt1(sample.p95FrameMs)} budgetMs=${fmt1(sample.frameBudgetMs)} jankPct=${fmt1(sample.jankPercent)}%"
                )
            }
        }
        if (sample.maxFrameMs >= FROZEN_FRAME_MS) {
            val stageSuffix = sample.worstFrameBreakdown?.let { " ${it.formatTechnical()}" }.orEmpty()
            bump(
                if (sample.maxFrameMs >= 300f) PerformanceHealthStatus.HIGH else PerformanceHealthStatus.ELEVATED,
                "FROZEN_FRAME maxMs=${fmt1(sample.maxFrameMs)}$stageSuffix"
            )
        }
        if (!sample.isCharging) {
            val (powerWarnWatts, powerHighWatts) = powerThresholdsForDisplayCount(sample.activeDisplayCount)
            when {
                sample.powerDrawWatts >= powerHighWatts ->
                    bump(
                        PerformanceHealthStatus.HIGH,
                        "POWER_DRAW_HIGH powerW=${fmt2(sample.powerDrawWatts)}W displays=${sample.activeDisplayCount} currentMa=${fmt0(sample.batteryCurrentMa)}mA voltageMv=${sample.batteryVoltageMv}mV"
                    )
                sample.powerDrawWatts >= powerWarnWatts ->
                    bump(
                        PerformanceHealthStatus.ELEVATED,
                        "POWER_DRAW_ELEVATED powerW=${fmt2(sample.powerDrawWatts)}W displays=${sample.activeDisplayCount} currentMa=${fmt0(sample.batteryCurrentMa)}mA"
                    )
            }
            if (sample.drainRatePctPerHr >= DRAIN_WARN_PCT_PER_HR) {
                bump(
                    PerformanceHealthStatus.ELEVATED,
                    "BATTERY_DRAIN_FAST rate=${fmt1(sample.drainRatePctPerHr)}%/hr level=${sample.batteryLevelPct}%"
                )
            }
        }
        when {
            sample.batteryTempC >= BATTERY_TEMP_HIGH_C ->
                bump(PerformanceHealthStatus.HIGH, "BATTERY_TEMP_HIGH tempC=${fmt1(sample.batteryTempC)}C thermal=${sample.thermalStatusLabel}")
            sample.batteryTempC >= BATTERY_TEMP_WARN_C ->
                bump(PerformanceHealthStatus.ELEVATED, "BATTERY_TEMP_ELEVATED tempC=${fmt1(sample.batteryTempC)}C thermal=${sample.thermalStatusLabel}")
        }
        if (sample.thermalStatusCode >= THERMAL_STATUS_SEVERE) {
            bump(PerformanceHealthStatus.HIGH, "THERMAL_THROTTLE status=${sample.thermalStatusLabel} code=${sample.thermalStatusCode} tempC=${fmt1(sample.batteryTempC)}C")
        } else if (sample.thermalStatusCode >= THERMAL_STATUS_MODERATE) {
            bump(PerformanceHealthStatus.ELEVATED, "THERMAL_THROTTLE status=${sample.thermalStatusLabel} code=${sample.thermalStatusCode} tempC=${fmt1(sample.batteryTempC)}C")
        }
        if (!sample.suspectedLeakSummary.isNullOrBlank()) {
            bump(PerformanceHealthStatus.HIGH, sample.suspectedLeakSummary)
        }
        return severity to warnings
    }

    /**
     * Detects sudden single-interval resource surges compared to the previous sample.
     */
    fun evaluateDeltaSpikes(previous: PerformanceSample?, current: PerformanceSample): List<DeltaSpike> {
        if (previous == null) return emptyList()
        val spikes = mutableListOf<DeltaSpike>()

        val cpuDelta = current.cpuCoreUsagePercent - previous.cpuCoreUsagePercent
        if (cpuDelta >= CPU_DELTA_SPIKE_PCT && current.cpuCoreUsagePercent >= CPU_CORE_WARN_PCT) {
            spikes.add(
                DeltaSpike(
                    bucket = "cpu",
                    source = "Spike:CPU",
                    badgeLabel = "CPU ${fmt0(current.cpuCoreUsagePercent)}%",
                    isCritical = current.cpuCoreUsagePercent >= CPU_CORE_HIGH_PCT,
                    technicalSummary = "CPU_BURST_DELTA prev=${fmt0(previous.cpuCoreUsagePercent)}% curr=${fmt0(current.cpuCoreUsagePercent)}% delta=+${fmt0(cpuDelta)}% totalPct=${fmt0(current.cpuTotalCapacityPercent)}% threads=${current.activeThreadCount}"
                )
            )
        }

        val (_, pssHighMb) = pssThresholdsForDevice(current.deviceTotalRamMb)
        val pssDelta = current.totalPssMb - previous.totalPssMb
        if (previous.totalPssMb > 1f && pssDelta >= PSS_DELTA_SPIKE_MB) {
            spikes.add(
                DeltaSpike(
                    bucket = "ram",
                    source = "Spike:RAM",
                    badgeLabel = "RAM +${fmt0(pssDelta)}M",
                    isCritical = current.totalPssMb >= pssHighMb || pssDelta >= 80f,
                    technicalSummary = "RAM_PSS_JUMP prev=${fmt1(previous.totalPssMb)}MB curr=${fmt1(current.totalPssMb)}MB delta=+${fmt1(pssDelta)}MB java=${fmt1(current.javaHeapUsedMb)}MB native=${fmt1(current.nativeHeapMb)}MB graphics=${fmt1(current.graphicsMemoryMb)}MB"
                )
            )
        }

        val gfxDelta = current.graphicsMemoryMb - previous.graphicsMemoryMb
        if (previous.graphicsMemoryMb > 1f && gfxDelta >= GRAPHICS_DELTA_SPIKE_MB) {
            spikes.add(
                DeltaSpike(
                    bucket = "gpu_mem",
                    source = "Spike:GPU",
                    badgeLabel = "VRAM +${fmt0(gfxDelta)}M",
                    isCritical = current.graphicsMemoryMb >= GRAPHICS_MEM_HIGH_MB,
                    technicalSummary = "GPU_MEM_JUMP prev=${fmt1(previous.graphicsMemoryMb)}MB curr=${fmt1(current.graphicsMemoryMb)}MB delta=+${fmt1(gfxDelta)}MB coilMem=${fmt1(current.coilMemCacheMb)}MB"
                )
            )
        }

        if (!current.isCharging && previous.powerDrawWatts > 0.05f) {
            val (powerWarnWatts, powerHighWatts) = powerThresholdsForDisplayCount(current.activeDisplayCount)
            val powerDelta = current.powerDrawWatts - previous.powerDrawWatts
            if (powerDelta >= POWER_DELTA_SPIKE_WATTS && current.powerDrawWatts >= powerWarnWatts) {
                spikes.add(
                    DeltaSpike(
                        bucket = "power",
                        source = "Spike:Power",
                        badgeLabel = "PWR ${fmt1(current.powerDrawWatts)}W",
                        isCritical = current.powerDrawWatts >= powerHighWatts,
                        technicalSummary = "POWER_SURGE_DELTA prev=${fmt2(previous.powerDrawWatts)}W curr=${fmt2(current.powerDrawWatts)}W delta=+${fmt2(powerDelta)}W displays=${current.activeDisplayCount} currentMa=${fmt0(current.batteryCurrentMa)}mA voltageMv=${current.batteryVoltageMv}mV tempC=${fmt1(current.batteryTempC)}C"
                    )
                )
            }
        }

        if (current.thermalStatusCode > previous.thermalStatusCode && current.thermalStatusCode >= THERMAL_STATUS_MODERATE) {
            spikes.add(
                DeltaSpike(
                    bucket = "thermal",
                    source = "Spike:Power",
                    badgeLabel = current.thermalStatusLabel.removePrefix("THERMAL_STATUS_"),
                    isCritical = current.thermalStatusCode >= THERMAL_STATUS_SEVERE,
                    technicalSummary = "THERMAL_TRANSITION prev=${previous.thermalStatusLabel}(${previous.thermalStatusCode}) curr=${current.thermalStatusLabel}(${current.thermalStatusCode}) tempC=${fmt1(current.batteryTempC)}C powerW=${fmt2(current.powerDrawWatts)}W"
                )
            )
        }

        return spikes
    }

    private fun fmt0(v: Float): String = String.format(Locale.US, "%.0f", v)
    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)
    private fun fmt2(v: Float): String = String.format(Locale.US, "%.2f", v)
}

/**
 * Redacts credentials, API tokens, and auth headers before any diagnostic entry hits disk or clipboard.
 */
object DeveloperLogSanitizer {
    private val BEARER_REGEX = Regex("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+")
    private val BASIC_REGEX = Regex("(?i)Basic\\s+[A-Za-z0-9+/=]+")
    private val RMM_TOKEN_REGEX = Regex("\\brmm_[A-Za-z0-9_-]+")
    private val URL_CREDS_REGEX = Regex("(https?://)([^/@\\s:]+):([^/@\\s]+)@")
    private val KEY_VALUE_SECRET_REGEX = Regex(
        "(?i)(\"?(?:password|devpassword|ssid|api_key|apiToken|access_token|refresh_token|authorization)\"?\\s*[=:]\\s*\"?)([^\"&\\s,\\}]+)(\"?)"
    )
    private val RA_QUERY_KEY_REGEX = Regex("([?&]y=)[^&\\s]+", RegexOption.IGNORE_CASE)

    fun redact(raw: String): String {
        if (raw.isEmpty()) return raw
        return runCatching {
            var out = raw
            out = BEARER_REGEX.replace(out, "Bearer [REDACTED]")
            out = BASIC_REGEX.replace(out, "Basic [REDACTED]")
            out = RMM_TOKEN_REGEX.replace(out, "rmm_[REDACTED]")
            out = URL_CREDS_REGEX.replace(out, "$1[REDACTED]:[REDACTED]@")
            out = KEY_VALUE_SECRET_REGEX.replace(out, "$1[REDACTED]$3")
            out = RA_QUERY_KEY_REGEX.replace(out, "$1[REDACTED]")
            out
        }.getOrDefault(raw)
    }
}

/**
 * Formats recorded crash, spike, leak, trace, and performance telemetry in strictly technical
 * engineering syntax for one-press clipboard copy and diagnostic bundle files.
 */
object DeveloperLogFormatter {
    private const val MAX_CLIPBOARD_CHARS = 64_000

    fun formatSingleForClipboard(entry: DeveloperLogEntry): String = buildString {
        appendLine("### [${entry.severity.label}] ${entry.source} — ${entry.summary}")
        appendLine("- time=${entry.formattedTime} epochMs=${entry.timestampEpochMs}")
        appendLine("- app=${entry.appVersion}")
        appendLine("- device=${entry.deviceInfo}")
        if (entry.details.isNotBlank()) {
            appendLine()
            appendLine("```text")
            appendLine(DeveloperLogSanitizer.redact(entry.details).trimEnd())
            append("```")
        }
    }.trimEnd()

    fun formatBreadcrumbs(breadcrumbs: List<DeveloperBreadcrumb>): String {
        if (breadcrumbs.isEmpty()) return "breadcrumbs=[]"
        return buildString {
            appendLine("breadcrumbs(count=${breadcrumbs.size}, oldest->newest):")
            breadcrumbs.forEach { b ->
                appendLine("  [${b.formattedTime}] ${b.category}: ${b.detail}")
            }
        }.trimEnd()
    }

    fun formatPerformanceReport(
        snapshot: PerformanceTelemetrySnapshot,
        logPathDisplay: String
    ): String {
        val latest = snapshot.latest ?: return buildString {
            appendLine("# ArcDS Performance Report")
            appendLine("- logDir=`$logPathDisplay`")
            appendLine("- status=INITIALIZING profilerActive=${snapshot.profilerActive} pausedForGameplay=${snapshot.profilerPausedForGameplay}")
        }.trimEnd()

        return buildString {
            appendLine("# ArcDS Performance Report")
            appendLine("- logDir=`$logPathDisplay`")
            appendLine("- health=${latest.health.label} (${latest.health.name}) alerts=${snapshot.alertCount} profilerActive=${snapshot.profilerActive} pausedForGameplay=${snapshot.profilerPausedForGameplay}")
            appendLine("- sampleTime=${latest.formattedTime} context=${latest.activeContext.ifBlank { "launcher" }}")
            if (latest.activeWarnings.isNotEmpty()) {
                appendLine()
                appendLine("## Active Warnings")
                latest.activeWarnings.forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("## Memory & RAM")
            appendLine("- totalPssMb=${f1(latest.totalPssMb)} peakPssMb=${f1(snapshot.peakTotalPssMb)}")
            appendLine("- javaHeapMb=${f1(latest.javaHeapUsedMb)}/${f1(latest.javaHeapMaxMb)} (${f0(latest.javaHeapPercent)}%, peak=${f0(snapshot.peakJavaHeapPercent)}%)")
            appendLine("- nativeHeapMb=${f1(latest.nativeHeapMb)}")
            appendLine("- summary.graphicsMb=${f1(latest.graphicsMemoryMb)} peakGraphicsMb=${f1(snapshot.peakGraphicsMemoryMb)}")
            appendLine("- coilMemCacheMb=${f1(latest.coilMemCacheMb)}/${f1(latest.coilMemCacheMaxMb)}")
            appendLine("- sysAvailRamMb=${f1(latest.deviceAvailRamMb)}/${f1(latest.deviceTotalRamMb)} lowMemory=${latest.isLowMemory}")
            snapshot.leakCheckSummary?.let { appendLine("- leakWatchdog=$it") }
            appendLine()
            appendLine("## CPU & Threads")
            appendLine("- cpuCorePct=${f0(latest.cpuCoreUsagePercent)}% cpuTotalPct=${f0(latest.cpuTotalCapacityPercent)}% cores=${latest.cpuCores} peakCorePct=${f0(snapshot.peakCpuCorePercent)}%")
            appendLine("- activeThreads=${latest.activeThreadCount}")
            appendLine()
            appendLine("## GPU & FrameMetrics Pipeline")
            appendLine("- refreshHz=${f0(latest.displayRefreshHz)} budgetMs=${f1(latest.frameBudgetMs)} frames=${latest.measuredFrames}/${snapshot.totalFramesMeasured}")
            appendLine("- frameMs avg=${f1(latest.avgFrameMs)} p95=${f1(latest.p95FrameMs)} max=${f1(latest.maxFrameMs)} worstSession=${f1(snapshot.worstFrameMs)}")
            appendLine("- stagesAvgMs input=${f1(latest.avgInputMs)} anim=${f1(latest.avgAnimMs)} layout=${f1(latest.avgLayoutMeasureMs)} draw=${f1(latest.avgDrawMs)} sync=${f1(latest.avgSyncUploadMs)} cmd=${f1(latest.avgCommandIssueMs)} swap=${f1(latest.avgSwapBuffersMs)} gpu=${f1(latest.avgGpuMs)}")
            latest.worstFrameBreakdown?.let { appendLine("- worstFrame=${it.formatTechnical()}") }
            appendLine("- jankPct=${f1(latest.jankPercent)}% (${latest.jankyFrames}/${latest.measuredFrames}, worst=${f1(snapshot.worstJankPercent)}%, totalJanky=${snapshot.totalJankyFrames}) estFps=${f1(latest.estimatedFps)}")
            appendLine()
            appendLine("## Power & Thermal")
            appendLine("- powerW=${f2(latest.powerDrawWatts)}W peakW=${f2(snapshot.peakPowerDrawWatts)}W displays=${latest.activeDisplayCount} currentMa=${f0(latest.batteryCurrentMa)}mA voltageMv=${latest.batteryVoltageMv}mV charging=${latest.isCharging}")
            appendLine("- batteryLevelPct=${latest.batteryLevelPct}% drainRatePctPerHr=${f1(latest.drainRatePctPerHr)}%/hr tempC=${f1(latest.batteryTempC)}C peakTempC=${f1(snapshot.peakBatteryTempC)}C")
            appendLine("- thermalStatus=${latest.thermalStatusLabel} worstThermal=${snapshot.worstThermalStatusLabel}")

            val recent = snapshot.history.take(15)
            if (recent.isNotEmpty()) {
                appendLine()
                appendLine("## Recent Samples (newest first)")
                recent.forEach { s ->
                    appendLine(
                        "- `${s.formattedTime}` [${s.health.name}] pss=${f1(s.totalPssMb)}M heap=${f0(s.javaHeapPercent)}% gfx=${f1(s.graphicsMemoryMb)}M cpu=${f0(s.cpuCoreUsagePercent)}% frame=${f1(s.avgFrameMs)}/${f1(s.p95FrameMs)}ms jank=${f0(s.jankPercent)}% pwr=${f2(s.powerDrawWatts)}W temp=${f1(s.batteryTempC)}C ${s.thermalStatusLabel} | ${s.activeContext}"
                    )
                }
            }
        }.trimEnd()
    }

    fun formatAllForClipboard(
        entries: List<DeveloperLogEntry>,
        logPathDisplay: String,
        performanceSnapshot: PerformanceTelemetrySnapshot? = null
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# ArcDS Diagnostics")
        sb.appendLine("- logDir=`$logPathDisplay`")
        val crashes = entries.filter { it.severity == DeveloperLogSeverity.CRASH }
        sb.appendLine("- entryCount=${entries.size} crashCount=${crashes.size}")

        val perfLatest = performanceSnapshot?.latest
        if (perfLatest != null) {
            sb.appendLine()
            sb.appendLine("## Performance Snapshot (${perfLatest.health.name})")
            sb.appendLine(
                "- pss=${f1(perfLatest.totalPssMb)}MB (peak=${f1(performanceSnapshot.peakTotalPssMb)}MB) heap=${f0(perfLatest.javaHeapPercent)}% native=${f1(perfLatest.nativeHeapMb)}MB gfx=${f1(perfLatest.graphicsMemoryMb)}MB coil=${f1(perfLatest.coilMemCacheMb)}/${f1(perfLatest.coilMemCacheMaxMb)}MB"
            )
            sb.appendLine(
                "- cpuCore=${f0(perfLatest.cpuCoreUsagePercent)}% (peak=${f0(performanceSnapshot.peakCpuCorePercent)}%) threads=${perfLatest.activeThreadCount} pwr=${f2(perfLatest.powerDrawWatts)}W temp=${f1(perfLatest.batteryTempC)}C thermal=${perfLatest.thermalStatusLabel}"
            )
            sb.appendLine(
                "- frameAvg=${f1(perfLatest.avgFrameMs)}ms p95=${f1(perfLatest.p95FrameMs)}ms gpu=${f1(perfLatest.avgGpuMs)}ms sync=${f1(perfLatest.avgSyncUploadMs)}ms jank=${f0(perfLatest.jankPercent)}% fps=${f1(perfLatest.estimatedFps)}"
            )
        }

        if (entries.isNotEmpty()) {
            val others = entries.filter { it.severity != DeveloperLogSeverity.CRASH }
            val ordered = crashes + others
            for (entry in ordered) {
                val block = "\n\n" + formatSingleForClipboard(entry)
                if (sb.length + block.length > MAX_CLIPBOARD_CHARS) {
                    sb.appendLine("\n\n...(truncated at clipboard limit; full bundle written to $logPathDisplay)")
                    break
                }
                sb.append(block)
            }
        }
        return sb.toString().trimEnd()
    }

    fun formatFullDiagnosticBundle(
        appVersion: String,
        deviceInfo: String,
        logPathDisplay: String,
        activeFlagsSummary: String,
        preferencesSummary: String,
        breadcrumbs: List<DeveloperBreadcrumb>,
        performanceSnapshot: PerformanceTelemetrySnapshot,
        entries: List<DeveloperLogEntry>
    ): String = buildString {
        appendLine("# ArcDS Full Diagnostic Bundle")
        appendLine("- app=$appVersion")
        appendLine("- device=$deviceInfo")
        appendLine("- logDir=`$logPathDisplay`")
        appendLine("- entryCount=${entries.size}")
        appendLine()
        appendLine("## Active Developer Flags")
        appendLine(DeveloperLogSanitizer.redact(activeFlagsSummary).trim())
        appendLine()
        appendLine("## Redacted Launcher Configuration")
        appendLine(DeveloperLogSanitizer.redact(preferencesSummary).trim())
        appendLine()
        appendLine("## Recent Breadcrumb Trail")
        appendLine(formatBreadcrumbs(breadcrumbs))
        appendLine()
        appendLine(formatPerformanceReport(performanceSnapshot, logPathDisplay))
        appendLine()
        appendLine("## Recorded Diagnostic Entries (${entries.size})")
        if (entries.isEmpty()) {
            appendLine("(none)")
        } else {
            entries.forEach { entry ->
                appendLine()
                appendLine(formatSingleForClipboard(entry))
            }
        }
    }.trimEnd()

    private fun f0(v: Float): String = String.format(Locale.US, "%.0f", v)
    private fun f1(v: Float): String = String.format(Locale.US, "%.1f", v)
    private fun f2(v: Float): String = String.format(Locale.US, "%.2f", v)
}
