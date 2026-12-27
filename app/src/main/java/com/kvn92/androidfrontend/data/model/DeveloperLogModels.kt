package com.kvn92.androidfrontend.data.model

import java.util.Locale

/**
 * Severity levels for recorded developer crash and error logs.
 * Pure Kotlin (zero Android or java.io.File imports) for JVM testing and ui/ purity.
 */
enum class DeveloperLogSeverity(val label: String) {
    CRASH("CRASH"),
    ERROR("ERROR"),
    WARNING("WARN"),
    INFO("INFO")
}

/**
 * Immutable recorded crash, error, or warning entry displayed in Settings -> Developer.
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
 * Resource health classification computed from live RAM, CPU, and GPU/frame telemetry.
 */
enum class PerformanceHealthStatus(val label: String) {
    OPTIMAL("Optimal"),
    ELEVATED("Elevated"),
    HIGH("High Usage")
}

/**
 * Single foreground resource snapshot capturing app RAM/heap, GPU graphics memory,
 * CPU usage, and frame rendering timings. Pure Kotlin for JVM testing and ui/ purity.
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
    val activeWarnings: List<String> = emptyList()
)

/**
 * Rolling session performance snapshot shown in Settings -> Developer -> Live Performance.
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
    val alertCount: Int = 0
)

/**
 * Pure-Kotlin threshold evaluator flagging excessive RAM, GPU graphics memory, CPU, or frame jank.
 */
object PerformanceThresholds {
    const val JAVA_HEAP_WARN_PCT = 75f
    const val JAVA_HEAP_HIGH_PCT = 88f
    const val TOTAL_PSS_WARN_MB = 380f
    const val TOTAL_PSS_HIGH_MB = 520f
    const val GRAPHICS_MEM_WARN_MB = 180f
    const val GRAPHICS_MEM_HIGH_MB = 260f
    const val CPU_CORE_WARN_PCT = 85f
    const val CPU_CORE_HIGH_PCT = 140f
    const val JANK_WARN_PCT = 18f
    const val JANK_HIGH_PCT = 35f
    const val MIN_FRAMES_FOR_JANK = 10
    const val FROZEN_FRAME_MS = 150f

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
            bump(PerformanceHealthStatus.HIGH, "System low-memory flag active (${fmt1(sample.deviceAvailRamMb)} MB free)")
        }
        when {
            sample.javaHeapPercent >= JAVA_HEAP_HIGH_PCT ->
                bump(PerformanceHealthStatus.HIGH, "Java heap critical: ${fmt0(sample.javaHeapPercent)}% (${fmt1(sample.javaHeapUsedMb)}/${fmt1(sample.javaHeapMaxMb)} MB)")
            sample.javaHeapPercent >= JAVA_HEAP_WARN_PCT ->
                bump(PerformanceHealthStatus.ELEVATED, "Java heap elevated: ${fmt0(sample.javaHeapPercent)}% (${fmt1(sample.javaHeapUsedMb)}/${fmt1(sample.javaHeapMaxMb)} MB)")
        }
        when {
            sample.totalPssMb >= TOTAL_PSS_HIGH_MB ->
                bump(PerformanceHealthStatus.HIGH, "App RAM (PSS) high: ${fmt1(sample.totalPssMb)} MB")
            sample.totalPssMb >= TOTAL_PSS_WARN_MB ->
                bump(PerformanceHealthStatus.ELEVATED, "App RAM (PSS) elevated: ${fmt1(sample.totalPssMb)} MB")
        }
        when {
            sample.graphicsMemoryMb >= GRAPHICS_MEM_HIGH_MB ->
                bump(PerformanceHealthStatus.HIGH, "GPU graphics RAM high: ${fmt1(sample.graphicsMemoryMb)} MB")
            sample.graphicsMemoryMb >= GRAPHICS_MEM_WARN_MB ->
                bump(PerformanceHealthStatus.ELEVATED, "GPU graphics RAM elevated: ${fmt1(sample.graphicsMemoryMb)} MB")
        }
        when {
            sample.cpuCoreUsagePercent >= CPU_CORE_HIGH_PCT ->
                bump(PerformanceHealthStatus.HIGH, "CPU usage high: ${fmt0(sample.cpuCoreUsagePercent)}% of 1 core (${fmt0(sample.cpuTotalCapacityPercent)}% total)")
            sample.cpuCoreUsagePercent >= CPU_CORE_WARN_PCT ->
                bump(PerformanceHealthStatus.ELEVATED, "CPU usage elevated: ${fmt0(sample.cpuCoreUsagePercent)}% of 1 core")
        }
        if (sample.measuredFrames >= MIN_FRAMES_FOR_JANK) {
            when {
                sample.jankPercent >= JANK_HIGH_PCT ->
                    bump(PerformanceHealthStatus.HIGH, "Frame jank high: ${fmt0(sample.jankPercent)}% (${sample.jankyFrames}/${sample.measuredFrames} slow frames, P95 ${fmt1(sample.p95FrameMs)} ms)")
                sample.jankPercent >= JANK_WARN_PCT ->
                    bump(PerformanceHealthStatus.ELEVATED, "Frame jank elevated: ${fmt0(sample.jankPercent)}% (P95 ${fmt1(sample.p95FrameMs)} ms vs ${fmt1(sample.frameBudgetMs)} ms budget)")
            }
            if (sample.avgGpuMs > sample.frameBudgetMs * 1.15f) {
                bump(PerformanceHealthStatus.HIGH, "GPU render time exceeds budget: avg ${fmt1(sample.avgGpuMs)} ms vs ${fmt1(sample.frameBudgetMs)} ms")
            } else if (sample.p95FrameMs > sample.frameBudgetMs * 1.8f && sample.jankPercent < JANK_WARN_PCT) {
                bump(PerformanceHealthStatus.ELEVATED, "P95 frame spike: ${fmt1(sample.p95FrameMs)} ms vs ${fmt1(sample.frameBudgetMs)} ms budget")
            }
        }
        if (sample.maxFrameMs >= FROZEN_FRAME_MS) {
            bump(
                if (sample.maxFrameMs >= 300f) PerformanceHealthStatus.HIGH else PerformanceHealthStatus.ELEVATED,
                "Hitch / frozen frame spike: ${fmt1(sample.maxFrameMs)} ms max"
            )
        }
        return severity to warnings
    }

    private fun fmt0(v: Float): String = String.format(Locale.US, "%.0f", v)
    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)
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
 * Formats recorded crash, error, and performance telemetry cleanly for one-press clipboard copy
 * and plain-text root log files.
 */
object DeveloperLogFormatter {
    private const val MAX_CLIPBOARD_CHARS = 48_000

    fun formatSingleForClipboard(entry: DeveloperLogEntry): String = buildString {
        appendLine("### [${entry.severity.label}] ${entry.source} — ${entry.summary}")
        appendLine("- Time: ${entry.formattedTime}")
        appendLine("- App: ${entry.appVersion}")
        appendLine("- Device: ${entry.deviceInfo}")
        if (entry.details.isNotBlank()) {
            appendLine()
            appendLine("```text")
            appendLine(DeveloperLogSanitizer.redact(entry.details).trimEnd())
            append("```")
        }
    }.trimEnd()

    fun formatPerformanceReport(
        snapshot: PerformanceTelemetrySnapshot,
        logPathDisplay: String
    ): String {
        val latest = snapshot.latest ?: return buildString {
            appendLine("# Console Front-End Performance Report")
            appendLine("- Log folder: `$logPathDisplay`")
            appendLine("- Status: Collecting initial foreground samples...")
        }.trimEnd()

        return buildString {
            appendLine("# Console Front-End Performance Report")
            appendLine("- Log folder: `$logPathDisplay`")
            appendLine("- Health: **${latest.health.label}** (Alerts this session: ${snapshot.alertCount})")
            appendLine("- Latest sample: ${latest.formattedTime} (${latest.activeContext.ifBlank { "launcher" }})")
            if (latest.activeWarnings.isNotEmpty()) {
                appendLine()
                appendLine("## Active Warnings")
                latest.activeWarnings.forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("## Memory & RAM")
            appendLine("- Total App RAM (PSS): ${f1(latest.totalPssMb)} MB (peak ${f1(snapshot.peakTotalPssMb)} MB)")
            appendLine("- Java Heap: ${f1(latest.javaHeapUsedMb)} / ${f1(latest.javaHeapMaxMb)} MB (${f0(latest.javaHeapPercent)}%, peak ${f0(snapshot.peakJavaHeapPercent)}%)")
            appendLine("- Native Heap: ${f1(latest.nativeHeapMb)} MB")
            appendLine("- GPU Graphics Memory: ${f1(latest.graphicsMemoryMb)} MB (peak ${f1(snapshot.peakGraphicsMemoryMb)} MB)")
            appendLine("- Coil Art RAM Cache: ${f1(latest.coilMemCacheMb)} / ${f1(latest.coilMemCacheMaxMb)} MB")
            appendLine("- System RAM Free: ${f1(latest.deviceAvailRamMb)} / ${f1(latest.deviceTotalRamMb)} MB (lowMemory=${latest.isLowMemory})")
            appendLine()
            appendLine("## CPU & Threads")
            appendLine("- App CPU: ${f0(latest.cpuCoreUsagePercent)}% of 1 core (${f0(latest.cpuTotalCapacityPercent)}% of ${latest.cpuCores} cores, peak ${f0(snapshot.peakCpuCorePercent)}%)")
            appendLine("- Active Threads: ${latest.activeThreadCount}")
            appendLine()
            appendLine("## GPU & Frame Rendering")
            appendLine("- Display Refresh: ${f0(latest.displayRefreshHz)} Hz (budget ${f1(latest.frameBudgetMs)} ms)")
            appendLine("- Measured Frames (window / total): ${latest.measuredFrames} / ${snapshot.totalFramesMeasured}")
            appendLine("- Frame Time (avg / P95 / max): ${f1(latest.avgFrameMs)} / ${f1(latest.p95FrameMs)} / ${f1(latest.maxFrameMs)} ms (worst ${f1(snapshot.worstFrameMs)} ms)")
            appendLine("- GPU / Texture Upload (avg): ${f1(latest.avgGpuMs)} ms GPU / ${f1(latest.avgSyncUploadMs)} ms sync")
            appendLine("- Jank: ${f1(latest.jankPercent)}% (${latest.jankyFrames}/${latest.measuredFrames}, worst ${f1(snapshot.worstJankPercent)}%, total janky ${snapshot.totalJankyFrames})")
            appendLine("- Estimated FPS: ${f1(latest.estimatedFps)}")

            val recent = snapshot.history.take(12)
            if (recent.isNotEmpty()) {
                appendLine()
                appendLine("## Recent Samples (newest first)")
                recent.forEach { s ->
                    appendLine(
                        "- `${s.formattedTime}` [${s.health.label}] PSS ${f1(s.totalPssMb)} MB | Heap ${f0(s.javaHeapPercent)}% | GPU Mem ${f1(s.graphicsMemoryMb)} MB | CPU ${f0(s.cpuCoreUsagePercent)}% | Avg ${f1(s.avgFrameMs)} ms | Jank ${f0(s.jankPercent)}% | ${s.activeContext}"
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
        sb.appendLine("# Console Front-End Diagnostics")
        sb.appendLine("- Log folder: `$logPathDisplay`")
        if (entries.isEmpty()) {
            sb.appendLine("- Recorded entries: 0 (no crashes or errors recorded)")
        } else {
            val crashes = entries.filter { it.severity == DeveloperLogSeverity.CRASH }
            sb.appendLine("- Recorded entries: ${entries.size} (${crashes.size} crashes)")
        }

        val perfLatest = performanceSnapshot?.latest
        if (perfLatest != null) {
            sb.appendLine()
            sb.appendLine("## Performance Snapshot (${perfLatest.health.label})")
            sb.appendLine(
                "- RAM PSS: ${f1(perfLatest.totalPssMb)} MB (peak ${f1(performanceSnapshot.peakTotalPssMb)}) | Java Heap: ${f0(perfLatest.javaHeapPercent)}% | GPU Mem: ${f1(perfLatest.graphicsMemoryMb)} MB"
            )
            sb.appendLine(
                "- CPU: ${f0(perfLatest.cpuCoreUsagePercent)}% of 1 core (peak ${f0(performanceSnapshot.peakCpuCorePercent)}%) | Threads: ${perfLatest.activeThreadCount}"
            )
            sb.appendLine(
                "- Frames: avg ${f1(perfLatest.avgFrameMs)} ms, P95 ${f1(perfLatest.p95FrameMs)} ms, GPU ${f1(perfLatest.avgGpuMs)} ms, Jank ${f0(perfLatest.jankPercent)}%, FPS ${f1(perfLatest.estimatedFps)}"
            )
        }

        if (entries.isNotEmpty()) {
            val crashes = entries.filter { it.severity == DeveloperLogSeverity.CRASH }
            val others = entries.filter { it.severity != DeveloperLogSeverity.CRASH }
            val ordered = crashes + others
            for (entry in ordered) {
                val block = "\n\n" + formatSingleForClipboard(entry)
                if (sb.length + block.length > MAX_CLIPBOARD_CHARS) {
                    sb.appendLine("\n\n...(truncated for clipboard size limit — full log saved in $logPathDisplay)")
                    break
                }
                sb.append(block)
            }
        }
        return sb.toString().trimEnd()
    }

    private fun f0(v: Float): String = String.format(Locale.US, "%.0f", v)
    private fun f1(v: Float): String = String.format(Locale.US, "%.1f", v)
}
