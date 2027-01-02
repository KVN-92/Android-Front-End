package com.kvn92.arcds.data.model

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Global atomic safety lock active while the 2-Minute Full-App Developer Stress Test
 * is driving the UI. Guarantees zero external app/emulator launches, zero ROM downloads,
 * and zero destructive file or collection deletions.
 */
object StressTestSafetyGuard {
    @Volatile
    var isActive: Boolean = false

    @Volatile
    var blockedAttemptCount: Int = 0
        private set

    @Volatile
    var lastBlockedAction: String? = null
        private set

    fun activate() {
        blockedAttemptCount = 0
        lastBlockedAction = null
        isActive = true
    }

    fun deactivate() {
        isActive = false
    }

    /**
     * Returns true when the stress test safety lock is active and the caller MUST abort
     * its external or destructive side effect.
     */
    fun shouldBlock(actionName: String): Boolean {
        if (!isActive) return false
        blockedAttemptCount++
        lastBlockedAction = actionName
        return true
    }
}

/**
 * Selectable run target for the Surgical Stress Test & Pinpoint Profiler.
 * Allows running the full ~50s 11-phase soak or an 6–8s targeted probe on one suspect subsystem.
 */
enum class StressTestTarget(
    val displayLabel: String,
    val badgeLabel: String,
    val folderSlug: String,
    val estimatedDurationMs: Long
) {
    FULL_SUITE("Full Suite (~50s)", "Full ~50s", "full", 51_000L),
    PROBE_IDLE_BASELINE("Idle Baseline (6s)", "Idle 6s", "idle", 8_000L),
    PROBE_CAROUSEL("3D Carousel Probe (8s)", "Carousel 8s", "carousel", 10_000L),
    PROBE_GAME_LISTS("Game Lists & Bookshelf (8s)", "Lists 8s", "gamelists", 10_000L),
    PROBE_APP_DRAWER("App Drawer Probe (6s)", "Apps 6s", "apps", 8_000L),
    PROBE_SCREEN_2("Screen 2 Companion (6s)", "Screen2 6s", "screen2", 8_000L);

    fun isFullSuite(): Boolean = this == FULL_SUITE

    companion object {
        fun next(current: StressTestTarget, forward: Boolean = true): StressTestTarget {
            val all = entries
            val idx = all.indexOf(current).coerceAtLeast(0)
            val nextIdx = if (forward) (idx + 1) % all.size else (idx - 1 + all.size) % all.size
            return all[nextIdx]
        }

        fun probeForPhase(phase: StressPhaseId): StressTestTarget = when (phase) {
            StressPhaseId.IDLE_BASELINE -> PROBE_IDLE_BASELINE
            StressPhaseId.CONSOLE_CAROUSEL -> PROBE_CAROUSEL
            StressPhaseId.GAME_LIST_ART_RAIL -> PROBE_GAME_LISTS
            StressPhaseId.APP_DRAWER -> PROBE_APP_DRAWER
            StressPhaseId.DUAL_SCREEN_COMPANION -> PROBE_SCREEN_2
            else -> FULL_SUITE
        }
    }
}

/**
 * The 11 timed phases of the Full-App & Pinpoint Resource Stress Test.
 */
enum class StressPhaseId(
    val stepNumber: Int,
    val title: String,
    val shortLabel: String,
    val targetDurationMs: Long
) {
    PREFLIGHT(1, "Preflight & Input Lockout", "Preflight", 2_000L),
    IDLE_BASELINE(2, "Hands-Off Idle Baseline", "Idle", 6_000L),
    CONSOLE_CAROUSEL(3, "Brutal 3D Carousel Torture", "Carousel", 8_000L),
    GAME_LIST_ART_RAIL(4, "Game Lists, Bookshelf & Rail", "Game Lists", 8_000L),
    TOP_VISOR_ALL_HUBS(5, "START Left Pages Menu & All 5 Hubs", "5 Hubs", 6_000L),
    APP_DRAWER(6, "X App Drawer, Filter & Options", "Apps", 4_000L),
    QUICK_PANEL_SEARCH_KB(7, "SELECT Quick Panel & Y Search", "Overlays", 4_000L),
    DUAL_SCREEN_COMPANION(8, "Dual-Screen Companion Sync", "Screen 2", 3_500L),
    DATABASE_QUERY_BURST(9, "Parallel Room DB Query Storm", "Room DB", 3_500L),
    COIL_AND_MEMORY_TRIM(10, "Multi-Cycle Coil & Low-RAM Trim", "RAM Trim", 4_000L),
    FINAL_GC_AND_LEAK_CHECK(11, "Force GC, Leak Check & Audit", "GC Audit", 2_000L);

    companion object {
        val totalTargetDurationMs: Long
            get() = entries.sumOf { it.targetDurationMs }

        fun targetDurationFor(target: StressTestTarget): Long = when (target) {
            StressTestTarget.FULL_SUITE -> totalTargetDurationMs
            StressTestTarget.PROBE_IDLE_BASELINE -> PREFLIGHT.targetDurationMs + IDLE_BASELINE.targetDurationMs
            StressTestTarget.PROBE_CAROUSEL -> PREFLIGHT.targetDurationMs + CONSOLE_CAROUSEL.targetDurationMs
            StressTestTarget.PROBE_GAME_LISTS -> PREFLIGHT.targetDurationMs + GAME_LIST_ART_RAIL.targetDurationMs
            StressTestTarget.PROBE_APP_DRAWER -> PREFLIGHT.targetDurationMs + APP_DRAWER.targetDurationMs
            StressTestTarget.PROBE_SCREEN_2 -> PREFLIGHT.targetDurationMs + DUAL_SCREEN_COMPANION.targetDurationMs
        }
    }
}

enum class StressPhaseGrade(val label: String) {
    PASS("PASS"),
    WARN("WARN"),
    FAIL("FAIL"),
    SKIPPED("N/A"),
    ABORTED("STOP")
}

enum class ResourceStatusRating(val label: String) {
    OPTIMAL("OK"),
    ELEVATED("HIGH"),
    CRITICAL("OVER")
}

data class CpuThreadUsage(
    val tid: Int,
    val threadName: String,
    val cpuCorePercent: Float,
    val cpuTimeMs: Float
)

data class NativeRamBreakdown(
    val label: String = "",
    val totalPssMb: Float = 0f,
    val webViewChromiumMb: Float = 0f,
    val gpuGrallocKgslMb: Float = 0f,
    val skiaHwuiNativeHeapMb: Float = 0f,
    val bitmapsAshmemMb: Float = 0f,
    val artDexCodeMb: Float = 0f,
    val sqliteRoomMb: Float = 0f,
    val otherMb: Float = 0f,
    val summaryJavaHeapMb: Float = 0f,
    val summaryNativeHeapMb: Float = 0f,
    val summaryGraphicsMb: Float = 0f,
    val summaryCodeMb: Float = 0f,
    val summaryPrivateOtherMb: Float = 0f,
    val parsedFromSmaps: Boolean = false
)

data class ArtworkDecodeOffender(
    val key: String,
    val reason: String, // "SLOW", "OVERSIZED", "DUPLICATE"
    val detail: String,
    val decodeMs: Long = 0L,
    val widthPx: Int = 0,
    val heightPx: Int = 0
)

data class RecompositionHotspot(
    val componentName: String,
    val count: Long
)

data class PinpointCulprit(
    val rank: Int,
    val category: String, // "RAM", "GPU", "CPU", "UI", "ARTWORK", "SCREEN2"
    val severity: String, // "HIGH", "WARN", "INFO"
    val title: String,
    val evidence: String,
    val actionHint: String
)

data class CompanionWindowFrameStats(
    val frames: Int = 0,
    val avgFrameMs: Float = 0f,
    val p95FrameMs: Float = 0f,
    val maxFrameMs: Float = 0f,
    val jankPercent: Float = 0f,
    val avgGpuMs: Float = 0f
)

data class PhaseRunDiff(
    val phase: StressPhaseId,
    val fpsDelta: Float,
    val jankDelta: Float,
    val worstMsDelta: Float,
    val cpuDelta: Float,
    val gpuMsDelta: Float,
    val ramDeltaMb: Float
)

data class StressResourceAudit(
    val avgCpuCorePercent: Float = 0f,
    val peakCpuCorePercent: Float = 0f,
    val avgCpuTotalCapacityPercent: Float = 0f,
    val peakCpuTotalCapacityPercent: Float = 0f,
    val cpuCores: Int = 1,
    val peakThreadCount: Int = 0,
    val cpuStatus: ResourceStatusRating = ResourceStatusRating.OPTIMAL,
    val heaviestCpuPhase: StressPhaseId? = null,
    val avgGpuMs: Float = 0f,
    val peakGpuMs: Float = 0f,
    val avgGpuBudgetPercent: Float = 0f,
    val peakGpuBudgetPercent: Float = 0f,
    val avgGraphicsMb: Float = 0f,
    val peakGraphicsMb: Float = 0f,
    val avgSyncUploadMs: Float = 0f,
    val displayRefreshHz: Float = 60f,
    val gpuStatus: ResourceStatusRating = ResourceStatusRating.OPTIMAL,
    val heaviestGpuPhase: StressPhaseId? = null,
    val baselineRamMb: Float = 0f,
    val peakRamMb: Float = 0f,
    val finalRamMb: Float = 0f,
    val peakJavaHeapMb: Float = 0f,
    val javaHeapMaxMb: Float = 0f,
    val peakJavaHeapPercent: Float = 0f,
    val peakNativeHeapMb: Float = 0f,
    val peakCoilCacheMb: Float = 0f,
    val deviceTotalRamMb: Float = 0f,
    val minAvailRamMb: Float = 0f,
    val ramStatus: ResourceStatusRating = ResourceStatusRating.OPTIMAL,
    val heaviestRamPhase: StressPhaseId? = null,
    val optimizationHints: List<String> = emptyList(),
    val avgUiDrawMs: Float = 0f,
    val peakUiDrawMs: Float = 0f,
    val avgRenderThreadMs: Float = 0f,
    val gpuOffloadSharePercent: Float = 0f,
    val bottleneckClassification: String = "Balanced",
    val activeGpuOffloadFeatures: List<String> = emptyList()
)

data class StressRecordedIssue(
    val phase: StressPhaseId,
    val severity: String, // "WARN" or "ERROR"
    val summary: String,
    val timestampMs: Long = 0L
)

data class StressPhaseResult(
    val phase: StressPhaseId,
    val grade: StressPhaseGrade,
    val durationMs: Long,
    val avgFps: Float,
    val jankPercent: Float,
    val worstFrameMs: Float,
    val peakRamMb: Float,
    val ramDeltaMb: Float,
    val actionsExecuted: Int = 0,
    val issueCount: Int = 0,
    val notes: String = "",
    val avgCpuPercent: Float = 0f,
    val peakCpuPercent: Float = 0f,
    val avgCpuTotalCapacityPercent: Float = 0f,
    val peakThreadCount: Int = 0,
    val avgGpuMs: Float = 0f,
    val peakGpuMs: Float = 0f,
    val gpuBudgetPercent: Float = 0f,
    val peakGraphicsMb: Float = 0f,
    val avgSyncUploadMs: Float = 0f,
    val peakJavaHeapMb: Float = 0f,
    val peakJavaHeapPercent: Float = 0f,
    val peakNativeHeapMb: Float = 0f,
    val peakCoilCacheMb: Float = 0f,
    val avgUiDrawMs: Float = 0f,
    val avgRenderThreadMs: Float = 0f,
    val avgAnimMs: Float = 0f,
    val avgLayoutMs: Float = 0f,
    val avgDrawMs: Float = 0f,
    val avgCmdIssueMs: Float = 0f,
    val companionAvgFrameMs: Float = 0f,
    val companionJankPercent: Float = 0f,
    val companionWorstFrameMs: Float = 0f,
    val topCpuThreads: List<CpuThreadUsage> = emptyList(),
    val topRecompositions: List<RecompositionHotspot> = emptyList()
)

data class FullAppStressReport(
    val completedAtEpochMs: Long,
    val formattedTimestamp: String,
    val totalDurationMs: Long,
    val wasAborted: Boolean,
    val abortReason: String? = null,
    val isDualScreenDevice: Boolean = false,
    val overallScore: Int,
    val letterGrade: String,
    val avgFps: Float,
    val avgJankPercent: Float,
    val worstFrameMs: Float,
    val baselineRamMb: Float,
    val peakRamMb: Float,
    val finalRamMb: Float,
    val leakCheckSummary: String = "",
    val leakSuspected: Boolean = false,
    val safetyBlocksTriggered: Int = 0,
    val phases: List<StressPhaseResult>,
    val issues: List<StressRecordedIssue> = emptyList(),
    val resourceAudit: StressResourceAudit = StressResourceAudit(),
    val target: StressTestTarget = StressTestTarget.FULL_SUITE,
    val runFolderPath: String = "",
    val baselineContaminated: Boolean = false,
    val baselineContaminationNote: String? = null,
    val nativeRamPreflight: NativeRamBreakdown? = null,
    val nativeRamPeak: NativeRamBreakdown? = null,
    val nativeRamPostGc: NativeRamBreakdown? = null,
    val sessionTopCpuThreads: List<CpuThreadUsage> = emptyList(),
    val artworkOffenders: List<ArtworkDecodeOffender> = emptyList(),
    val recompositionHotspots: List<RecompositionHotspot> = emptyList(),
    val qualityInvariants: List<String> = emptyList(),
    val culprits: List<PinpointCulprit> = emptyList(),
    val totalArtworkDecodes: Int = 0,
    val artworkDiskDecodes: Int = 0,
    val artworkMemoryHits: Int = 0
)

data class StressRunDelta(
    val previousTimestamp: String,
    val scoreDelta: Int,
    val avgFpsDelta: Float,
    val jankPercentDelta: Float,
    val peakRamMbDelta: Float,
    val worstFrameMsDelta: Float,
    val issueCountDelta: Int,
    val peakCpuPercentDelta: Float = 0f,
    val avgGpuMsDelta: Float = 0f,
    val peakGraphicsMbDelta: Float = 0f,
    val phaseDiffs: List<PhaseRunDiff> = emptyList()
)

enum class FullAppStressStatus {
    IDLE,
    RUNNING,
    COMPLETED,
    ABORTED
}

data class FullAppStressUiState(
    val status: FullAppStressStatus = FullAppStressStatus.IDLE,
    val selectedTarget: StressTestTarget = StressTestTarget.FULL_SUITE,
    val currentPhase: StressPhaseId = StressPhaseId.PREFLIGHT,
    val currentActionLabel: String = "",
    val elapsedMs: Long = 0L,
    val totalTargetMs: Long = StressPhaseId.totalTargetDurationMs,
    val phaseProgressFraction: Float = 0f,
    val overallProgressFraction: Float = 0f,
    val liveFps: Float = 0f,
    val liveRamMb: Float = 0f,
    val recordedIssueCount: Int = 0,
    val holdAbortProgress: Float = 0f,
    val completedPhases: List<StressPhaseResult> = emptyList(),
    val latestReport: FullAppStressReport? = null,
    val previousRunDelta: StressRunDelta? = null,
    val showScorecardModal: Boolean = false,
    val exportStatusMessage: String? = null,
    val liveCpuPercent: Float = 0f,
    val liveGpuMs: Float = 0f,
    val liveGraphicsMb: Float = 0f
) {
    val isRunning: Boolean
        get() = status == FullAppStressStatus.RUNNING

    val remainingMs: Long
        get() = (totalTargetMs - elapsedMs).coerceAtLeast(0L)
}

/**
 * Pure-Kotlin scoring, phase grading, CPU/GPU/RAM resource audit, 5-layer pinpoint culprit ranking,
 * delta comparison, and formatting engine for the Surgical Stress Test & Pinpoint Profiler.
 */
object FullAppStressScoring {
    const val HOLD_ABORT_DURATION_MS = 1_500L
    const val FPS_WARN_THRESHOLD = 48f
    const val FPS_FAIL_THRESHOLD = 32f
    const val JANK_WARN_PERCENT = 15f
    const val JANK_FAIL_PERCENT = 30f
    const val WORST_FRAME_WARN_MS = 90f
    const val WORST_FRAME_FAIL_MS = 180f
    const val RAM_DELTA_WARN_MB = 85f
    const val RAM_DELTA_FAIL_MB = 170f

    // Resource grading thresholds aligned with PerformanceThresholds
    const val CPU_CORE_WARN_PCT = 85f
    const val CPU_CORE_FAIL_PCT = 155f
    const val CPU_PEAK_WARN_PCT = 135f
    const val CPU_PEAK_FAIL_PCT = 220f
    const val GPU_BUDGET_WARN_PCT = 65f
    const val GPU_BUDGET_FAIL_PCT = 100f
    const val GPU_FRAME_WARN_MS = 12f
    const val GPU_FRAME_FAIL_MS = 22f
    const val GRAPHICS_MEM_WARN_MB = 180f
    const val GRAPHICS_MEM_FAIL_MB = 260f
    const val JAVA_HEAP_WARN_PCT = 75f
    const val JAVA_HEAP_FAIL_PCT = 88f
    private const val COIL_CACHE_HINT_MB = 96f

    fun computeHoldAbortProgress(
        heldMs: Long,
        durationMs: Long = HOLD_ABORT_DURATION_MS
    ): Float {
        if (heldMs <= 0L || durationMs <= 0L) return 0f
        return (heldMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Evaluates a single phase grade.
     *
     * When [baselineRamMb] already started at or above the device PSS warn ceiling (e.g. a
     * prior WebView/Chromium session left 600+ MB resident before the test started), individual
     * phases are judged by their own [ramDeltaMb] rather than failing every innocent phase for
     * inherited pre-run PSS. Session-level [FullAppStressReport.baselineContaminated] flags
     * the inherited PSS clearly instead.
     */
    fun evaluatePhaseGrade(
        avgFps: Float,
        jankPercent: Float,
        worstFrameMs: Float,
        ramDeltaMb: Float,
        errorCount: Int,
        warningCount: Int = 0,
        skipped: Boolean = false,
        aborted: Boolean = false,
        avgCpuPercent: Float = 0f,
        gpuBudgetPercent: Float = 0f,
        peakGraphicsMb: Float = 0f,
        peakJavaHeapPercent: Float = 0f,
        peakRamMb: Float = 0f,
        deviceTotalRamMb: Float = 0f,
        baselineRamMb: Float = 0f
    ): StressPhaseGrade {
        if (skipped) return StressPhaseGrade.SKIPPED
        if (aborted) return StressPhaseGrade.ABORTED

        val hasPssWindow = peakRamMb > 0f && deviceTotalRamMb > 0f
        val (pssWarnThreshold, pssHighThreshold) = if (hasPssWindow) {
            PerformanceThresholds.pssThresholdsForDevice(deviceTotalRamMb)
        } else {
            0f to 0f
        }
        val baselineAlreadyElevated = hasPssWindow && baselineRamMb > 0f && baselineRamMb >= pssWarnThreshold

        val failAbsolutePss = hasPssWindow && !baselineAlreadyElevated && peakRamMb >= pssHighThreshold
        val warnAbsolutePss = hasPssWindow && !baselineAlreadyElevated && peakRamMb >= pssWarnThreshold

        val hasFail = errorCount > 0 ||
            (avgFps > 0f && avgFps < FPS_FAIL_THRESHOLD) ||
            jankPercent >= JANK_FAIL_PERCENT ||
            worstFrameMs >= WORST_FRAME_FAIL_MS ||
            ramDeltaMb >= RAM_DELTA_FAIL_MB ||
            avgCpuPercent >= CPU_CORE_FAIL_PCT ||
            gpuBudgetPercent >= GPU_BUDGET_FAIL_PCT ||
            peakGraphicsMb >= GRAPHICS_MEM_FAIL_MB ||
            peakJavaHeapPercent >= JAVA_HEAP_FAIL_PCT ||
            failAbsolutePss

        if (hasFail) return StressPhaseGrade.FAIL

        val hasWarn = warningCount > 0 ||
            (avgFps > 0f && avgFps < FPS_WARN_THRESHOLD) ||
            jankPercent >= JANK_WARN_PERCENT ||
            worstFrameMs >= WORST_FRAME_WARN_MS ||
            ramDeltaMb >= RAM_DELTA_WARN_MB ||
            avgCpuPercent >= CPU_CORE_WARN_PCT ||
            gpuBudgetPercent >= GPU_BUDGET_WARN_PCT ||
            peakGraphicsMb >= GRAPHICS_MEM_WARN_MB ||
            peakJavaHeapPercent >= JAVA_HEAP_WARN_PCT ||
            warnAbsolutePss

        return if (hasWarn) StressPhaseGrade.WARN else StressPhaseGrade.PASS
    }

    fun isBaselineRamContaminated(
        baselineRamMb: Float,
        deviceTotalRamMb: Float
    ): Boolean {
        if (baselineRamMb <= 0f || deviceTotalRamMb <= 0f) return false
        val (pssWarnThreshold, _) = PerformanceThresholds.pssThresholdsForDevice(deviceTotalRamMb)
        return baselineRamMb >= pssWarnThreshold
    }

    fun classifyPipelineBalance(
        avgUiDrawMs: Float,
        avgGpuMs: Float,
        avgSyncUploadMs: Float
    ): String = when {
        avgSyncUploadMs >= 2.5f && avgSyncUploadMs >= avgGpuMs * 0.45f -> "Upload-Bound"
        avgUiDrawMs >= 7.5f && avgUiDrawMs > avgGpuMs * 1.45f -> "CPU UI-Bound"
        avgGpuMs >= 10.0f && avgGpuMs > avgUiDrawMs * 1.45f -> "GPU-Bound"
        else -> "Balanced"
    }

    fun findWorstEvaluatedPhase(phases: List<StressPhaseResult>): StressPhaseId? {
        val candidates = phases.filter {
            it.grade != StressPhaseGrade.SKIPPED &&
                it.grade != StressPhaseGrade.ABORTED &&
                it.phase != StressPhaseId.PREFLIGHT &&
                it.phase != StressPhaseId.FINAL_GC_AND_LEAK_CHECK
        }
        if (candidates.isEmpty()) return null
        return candidates.maxByOrNull { p ->
            val gradeWeight = when (p.grade) {
                StressPhaseGrade.FAIL -> 1_000f
                StressPhaseGrade.WARN -> 300f
                else -> 0f
            }
            gradeWeight + p.jankPercent * 8f + p.avgGpuMs * 10f + p.avgCpuPercent * 1.5f + p.worstFrameMs * 0.4f
        }?.phase
    }

    /**
     * Automatically ranks the top actionable root causes across all 5 pinpoint telemetry layers
     * so both humans and AI tools see exact #1/#2/#3 culprits immediately.
     */
    fun buildPinpointCulprits(
        phases: List<StressPhaseResult>,
        audit: StressResourceAudit,
        nativeRamPreflight: NativeRamBreakdown?,
        nativeRamPeak: NativeRamBreakdown?,
        sessionTopCpuThreads: List<CpuThreadUsage>,
        artworkOffenders: List<ArtworkDecodeOffender>,
        recompositionHotspots: List<RecompositionHotspot>,
        baselineContaminated: Boolean
    ): List<PinpointCulprit> {
        data class Scored(val score: Float, val culprit: PinpointCulprit)
        val found = mutableListOf<Scored>()
        val evaluated = phases.filter {
            it.grade != StressPhaseGrade.SKIPPED && it.grade != StressPhaseGrade.ABORTED
        }

        // 1. Native RAM subsystem attribution (WebView/Chromium vs GPU/Gralloc vs Skia/HWUI)
        val ramMap = nativeRamPeak ?: nativeRamPreflight
        if (ramMap != null && ramMap.webViewChromiumMb >= 90f) {
            val high = ramMap.webViewChromiumMb >= 160f
            found += Scored(
                score = if (high) 98f else 74f,
                culprit = PinpointCulprit(
                    rank = 0,
                    category = "RAM",
                    severity = if (high) "HIGH" else "WARN",
                    title = "WebView / Chromium Native Memory (${ramMap.webViewChromiumMb.roundToInt()} MB PSS)",
                    evidence = "smaps shows ${ramMap.webViewChromiumMb.roundToInt()} MB in Chromium/WebView mappings out of ${ramMap.totalPssMb.roundToInt()} MB total PSS" +
                        if (baselineContaminated) " (already resident before stress test started)." else ".",
                    actionHint = "Enable 'Direct Videos Only (Low-RAM)' in LaunchBox Scraper Options or keep YouTube singleton lazy until idle preview triggers."
                )
            )
        }
        if (ramMap != null && ramMap.gpuGrallocKgslMb >= 140f) {
            val high = ramMap.gpuGrallocKgslMb >= 220f
            found += Scored(
                score = if (high) 92f else 70f,
                culprit = PinpointCulprit(
                    rank = 0,
                    category = "GPU",
                    severity = if (high) "HIGH" else "WARN",
                    title = "GPU / Gralloc Surface Memory (${ramMap.gpuGrallocKgslMb.roundToInt()} MB)",
                    evidence = "Graphics/dmabuf/kgsl mappings peaked at ${ramMap.gpuGrallocKgslMb.roundToInt()} MB (MemoryInfo graphics=${audit.peakGraphicsMb.roundToInt()} MB).",
                    actionHint = "Keep offscreen reflection layers bounded to center ±2 cards and avoid unnecessary GraphicsLayer allocations on off-center items."
                )
            )
        }
        if (ramMap != null && ramMap.skiaHwuiNativeHeapMb >= 140f) {
            found += Scored(
                score = 68f,
                culprit = PinpointCulprit(
                    rank = 0,
                    category = "RAM",
                    severity = "WARN",
                    title = "Skia / HWUI Native Heap (${ramMap.skiaHwuiNativeHeapMb.roundToInt()} MB)",
                    evidence = "Native heap/Skia/scudo allocations reached ${ramMap.skiaHwuiNativeHeapMb.roundToInt()} MB (peak native=${audit.peakNativeHeapMb.roundToInt()} MB).",
                    actionHint = "Verify software bitmaps in 3D box textures are recycled on dispose and decoded with Scale.FIT bounds."
                )
            )
        }

        // 2. Idle baseline contamination (doing work when hands are off!)
        val idlePhase = evaluated.firstOrNull { it.phase == StressPhaseId.IDLE_BASELINE }
        if (idlePhase != null && (idlePhase.avgCpuPercent >= 25f || idlePhase.jankPercent >= 8f || idlePhase.avgGpuMs >= 8f)) {
            val high = idlePhase.avgCpuPercent >= 50f || idlePhase.jankPercent >= 18f
            val topThread = idlePhase.topCpuThreads.firstOrNull()
            val threadNote = topThread?.let { " Top thread: '${it.threadName}' (${it.cpuCorePercent.roundToInt()}%)." } ?: ""
            found += Scored(
                score = if (high) 95f else 78f,
                culprit = PinpointCulprit(
                    rank = 0,
                    category = "CPU",
                    severity = if (high) "HIGH" else "WARN",
                    title = "Idle Loop Overhead (CPU ${idlePhase.avgCpuPercent.roundToInt()}%, GPU ${fmt1(idlePhase.avgGpuMs)}ms)",
                    evidence = "During hands-off idle, CPU averaged ${idlePhase.avgCpuPercent.roundToInt()}% with ${fmt1(idlePhase.jankPercent)}% jank.$threadNote",
                    actionHint = "Throttle animated backdrop FPS or pause idle infinite transitions when no user input is active."
                )
            )
        }

        // 3. Worst jank / frame-stage bottleneck across active phases
        val worstJankPhase = evaluated
            .filter { it.jankPercent >= JANK_WARN_PERCENT || it.worstFrameMs >= WORST_FRAME_WARN_MS }
            .maxByOrNull { it.jankPercent * 2f + it.worstFrameMs * 0.25f }
        if (worstJankPhase != null) {
            val stageLabel = when {
                worstJankPhase.avgLayoutMs >= 3.5f && worstJankPhase.avgLayoutMs >= worstJankPhase.avgDrawMs ->
                    "Layout/Measure (${fmt1(worstJankPhase.avgLayoutMs)}ms)"
                worstJankPhase.avgDrawMs >= 4.0f && worstJankPhase.avgDrawMs >= worstJankPhase.avgGpuMs ->
                    "Compose Draw (${fmt1(worstJankPhase.avgDrawMs)}ms)"
                worstJankPhase.avgSyncUploadMs >= 2.5f ->
                    "Texture Sync/Upload (${fmt1(worstJankPhase.avgSyncUploadMs)}ms)"
                worstJankPhase.avgGpuMs >= GPU_FRAME_WARN_MS ->
                    "GPU Execution (${fmt1(worstJankPhase.avgGpuMs)}ms)"
                else -> "Frame Hitch (worst ${worstJankPhase.worstFrameMs.roundToInt()}ms)"
            }
            val high = worstJankPhase.jankPercent >= JANK_FAIL_PERCENT || worstJankPhase.worstFrameMs >= WORST_FRAME_FAIL_MS
            found += Scored(
                score = if (high) 94f else 76f,
                culprit = PinpointCulprit(
                    rank = 0,
                    category = if (worstJankPhase.avgGpuMs >= GPU_FRAME_WARN_MS) "GPU" else "UI",
                    severity = if (high) "HIGH" else "WARN",
                    title = "${worstJankPhase.phase.shortLabel}: $stageLabel",
                    evidence = "Jank ${fmt1(worstJankPhase.jankPercent)}%, worst ${worstJankPhase.worstFrameMs.roundToInt()}ms, " +
                        "stages[anim=${fmt1(worstJankPhase.avgAnimMs)} lay=${fmt1(worstJankPhase.avgLayoutMs)} drw=${fmt1(worstJankPhase.avgDrawMs)} sync=${fmt1(worstJankPhase.avgSyncUploadMs)} cmd=${fmt1(worstJankPhase.avgCmdIssueMs)} gpu=${fmt1(worstJankPhase.avgGpuMs)}ms].",
                    actionHint = when {
                        worstJankPhase.avgLayoutMs >= 3.5f -> "Eliminate animated width/padding layout passes; translate overlays with graphicsLayer only."
                        worstJankPhase.avgSyncUploadMs >= 2.5f -> "Prefer Hardware Bitmaps and unified Coil Scale.FIT decode sizes across Screen 1 & Screen 2."
                        worstJankPhase.avgGpuMs >= GPU_FRAME_WARN_MS -> "Reduce per-frame AGSL shader passes, offscreen FBO re-records, or full-screen overdraw."
                        else -> "Inspect top CPU threads and recomposition counts in ${worstJankPhase.phase.shortLabel}."
                    }
                )
            )
        }

        // 4. Screen 2 companion jank / GPU contention
        val worstScreen2Phase = evaluated
            .filter { it.companionJankPercent >= JANK_WARN_PERCENT || it.companionWorstFrameMs >= WORST_FRAME_WARN_MS }
            .maxByOrNull { it.companionJankPercent + it.companionWorstFrameMs * 0.15f }
        if (worstScreen2Phase != null) {
            found += Scored(
                score = 82f,
                culprit = PinpointCulprit(
                    rank = 0,
                    category = "SCREEN2",
                    severity = if (worstScreen2Phase.companionJankPercent >= JANK_FAIL_PERCENT) "HIGH" else "WARN",
                    title = "Screen 2 Frame Contention in ${worstScreen2Phase.phase.shortLabel}",
                    evidence = "Companion window avg ${fmt1(worstScreen2Phase.companionAvgFrameMs)}ms, worst ${worstScreen2Phase.companionWorstFrameMs.roundToInt()}ms, jank ${fmt1(worstScreen2Phase.companionJankPercent)}%.",
                    actionHint = "Pause Screen 2 ambient backdrop motion during Screen 1 fast scrolls and share Coil memory cache size buckets."
                )
            )
        }

        // 5. Artwork decode offenders (oversized / duplicate multi-size / slow disk decodes)
        val oversized = artworkOffenders.filter { it.reason == "OVERSIZED" }
        val duplicates = artworkOffenders.filter { it.reason == "DUPLICATE" }
        val slow = artworkOffenders.filter { it.reason == "SLOW" }
        if (oversized.isNotEmpty() || duplicates.isNotEmpty() || slow.size >= 3) {
            val high = oversized.size >= 2 || duplicates.size >= 3
            val sample = (oversized.firstOrNull() ?: duplicates.firstOrNull() ?: slow.first())
            found += Scored(
                score = if (high) 85f else 66f,
                culprit = PinpointCulprit(
                    rank = 0,
                    category = "ARTWORK",
                    severity = if (high) "HIGH" else "WARN",
                    title = "Artwork Decode Waste (${oversized.size} oversized, ${duplicates.size} dup-size, ${slow.size} slow)",
                    evidence = "Top offender: ${sample.key} — ${sample.detail}.",
                    actionHint = "Enforce Scale.FIT and unify Coil width/height keys between prefetch, carousel, grid, and Screen 2."
                )
            )
        }

        // 6. Recomposition storm hotspot
        val topRecomp = recompositionHotspots.firstOrNull()
        if (topRecomp != null && topRecomp.count >= 180L) {
            val high = topRecomp.count >= 450L
            found += Scored(
                score = if (high) 84f else 64f,
                culprit = PinpointCulprit(
                    rank = 0,
                    category = "UI",
                    severity = if (high) "HIGH" else "WARN",
                    title = "Recomposition Hotspot: ${topRecomp.componentName} (${topRecomp.count}x)",
                    evidence = "${topRecomp.componentName} recomposed ${topRecomp.count} times during the run.",
                    actionHint = "Defer high-frequency scroll/animation state reads to graphicsLayer/drawBehind lambdas and stabilize state inputs."
                )
            )
        }

        // 7. Top runaway CPU thread
        val topThread = sessionTopCpuThreads.firstOrNull()
        if (topThread != null && topThread.cpuCorePercent >= 45f) {
            found += Scored(
                score = if (topThread.cpuCorePercent >= 75f) 86f else 62f,
                culprit = PinpointCulprit(
                    rank = 0,
                    category = "CPU",
                    severity = if (topThread.cpuCorePercent >= 75f) "HIGH" else "WARN",
                    title = "Heavy CPU Thread: ${topThread.threadName} (${topThread.cpuCorePercent.roundToInt()}% 1-core)",
                    evidence = "Thread '${topThread.threadName}' (tid=${topThread.tid}) consumed ${topThread.cpuTimeMs.roundToInt()}ms CPU time.",
                    actionHint = "Profile work running on '${topThread.threadName}' (RenderThread = GPU/shader commands, main = Compose layout/draw, pool = decode/DB)."
                )
            )
        }

        if (found.isEmpty()) {
            return listOf(
                PinpointCulprit(
                    rank = 1,
                    category = "OK",
                    severity = "INFO",
                    title = "No Major Bottlenecks Detected",
                    evidence = "All 5 pinpoint layers (Frame Stages, Threads, Native RAM, Artwork Decodes, Recompositions) stayed within healthy budgets.",
                    actionHint = "Zero visual quality compromises required — keep current configuration."
                )
            )
        }

        return found
            .sortedByDescending { it.score }
            .take(5)
            .mapIndexed { idx, item -> item.culprit.copy(rank = idx + 1) }
    }

    fun buildResourceAudit(
        phases: List<StressPhaseResult>,
        baselineRamMb: Float,
        finalRamMb: Float,
        javaHeapMaxMb: Float,
        cpuCores: Int,
        displayRefreshHz: Float,
        deviceTotalRamMb: Float,
        minAvailRamMb: Float,
        activeGpuOffloadFeatures: List<String> = emptyList()
    ): StressResourceAudit {
        val evaluated = phases.filter {
            it.grade != StressPhaseGrade.SKIPPED && it.grade != StressPhaseGrade.ABORTED
        }
        val safeCores = cpuCores.coerceAtLeast(1)
        val safeRefreshHz = if (displayRefreshHz.isFinite() && displayRefreshHz >= 30f) displayRefreshHz else 60f

        val cpuPhases = evaluated.filter { it.avgCpuPercent > 0f || it.peakCpuPercent > 0f }
        val avgCpuCore = if (cpuPhases.isEmpty()) 0f else cpuPhases.map { it.avgCpuPercent }.average().toFloat()
        val peakCpuCore = evaluated.maxOfOrNull { it.peakCpuPercent } ?: 0f
        val avgCpuTotal = if (cpuPhases.isEmpty()) 0f else cpuPhases.map { it.avgCpuTotalCapacityPercent }.average().toFloat()
        val peakCpuTotal = (peakCpuCore / safeCores.toFloat()).coerceIn(0f, 100f)
        val peakThreads = evaluated.maxOfOrNull { it.peakThreadCount } ?: 0
        val heaviestCpuPhase = evaluated
            .filter { it.peakCpuPercent > 0f || it.avgCpuPercent > 0f }
            .maxByOrNull { maxOf(it.peakCpuPercent, it.avgCpuPercent) }
            ?.phase

        val gpuTimePhases = evaluated.filter { it.avgGpuMs > 0f || it.peakGpuMs > 0f }
        val avgGpuMs = if (gpuTimePhases.isEmpty()) 0f else gpuTimePhases.map { it.avgGpuMs }.average().toFloat()
        val peakGpuMs = evaluated.maxOfOrNull { it.peakGpuMs } ?: 0f
        val frameBudgetMs = 1000f / safeRefreshHz
        val avgGpuBudget = if (avgGpuMs > 0f) (avgGpuMs / frameBudgetMs) * 100f else 0f
        val rawPeakGpuBudget = evaluated.maxOfOrNull { it.gpuBudgetPercent } ?: 0f
        val peakGpuBudget = if (rawPeakGpuBudget > 0f) {
            rawPeakGpuBudget
        } else if (peakGpuMs > 0f) {
            (peakGpuMs / frameBudgetMs) * 100f
        } else {
            0f
        }
        val gfxMemPhases = evaluated.filter { it.peakGraphicsMb > 0f }
        val avgGraphicsMb = if (gfxMemPhases.isEmpty()) 0f else gfxMemPhases.map { it.peakGraphicsMb }.average().toFloat()
        val peakGraphicsMb = evaluated.maxOfOrNull { it.peakGraphicsMb } ?: 0f
        val syncPhases = evaluated.filter { it.avgSyncUploadMs > 0f }
        val avgSyncUploadMs = if (syncPhases.isEmpty()) 0f else syncPhases.map { it.avgSyncUploadMs }.average().toFloat()
        val uiDrawPhases = evaluated.filter { it.avgUiDrawMs > 0f }
        val avgUiDrawMs = if (uiDrawPhases.isEmpty()) 0f else uiDrawPhases.map { it.avgUiDrawMs }.average().toFloat()
        val peakUiDrawMs = uiDrawPhases.maxOfOrNull { it.avgUiDrawMs } ?: 0f
        val rtPhases = evaluated.filter { it.avgRenderThreadMs > 0f }
        val avgRenderThreadMs = if (rtPhases.isEmpty()) 0f else rtPhases.map { it.avgRenderThreadMs }.average().toFloat()
        val pipelineTotalMs = avgUiDrawMs + avgGpuMs + avgSyncUploadMs
        val gpuOffloadSharePercent = if (pipelineTotalMs > 0.01f) {
            ((avgGpuMs / pipelineTotalMs) * 100f).coerceIn(0f, 100f)
        } else {
            0f
        }
        val bottleneckClassification = classifyPipelineBalance(
            avgUiDrawMs = avgUiDrawMs,
            avgGpuMs = avgGpuMs,
            avgSyncUploadMs = avgSyncUploadMs
        )
        val heaviestGpuPhase = evaluated
            .filter { it.gpuBudgetPercent > 0f || it.peakGraphicsMb > 0f || it.peakGpuMs > 0f }
            .maxByOrNull { maxOf(it.gpuBudgetPercent, it.peakGraphicsMb * 0.4f, it.peakGpuMs * 4f) }
            ?.phase

        val peakRamMb = maxOf(baselineRamMb, finalRamMb, evaluated.maxOfOrNull { it.peakRamMb } ?: 0f)
        val peakJavaHeapMb = evaluated.maxOfOrNull { it.peakJavaHeapMb } ?: 0f
        val peakJavaHeapPct = evaluated.maxOfOrNull { it.peakJavaHeapPercent } ?: 0f
        val peakNativeHeapMb = evaluated.maxOfOrNull { it.peakNativeHeapMb } ?: 0f
        val peakCoilCacheMb = evaluated.maxOfOrNull { it.peakCoilCacheMb } ?: 0f
        val heaviestRamPhase = evaluated
            .filter { it.peakRamMb > 0f }
            .maxByOrNull { it.peakRamMb }
            ?.phase

        val cpuStatus = when {
            avgCpuCore >= CPU_CORE_FAIL_PCT || peakCpuCore >= CPU_PEAK_FAIL_PCT -> ResourceStatusRating.CRITICAL
            avgCpuCore >= CPU_CORE_WARN_PCT || peakCpuCore >= CPU_PEAK_WARN_PCT -> ResourceStatusRating.ELEVATED
            else -> ResourceStatusRating.OPTIMAL
        }
        val gpuStatus = when {
            avgGpuBudget >= GPU_BUDGET_FAIL_PCT ||
                peakGpuMs >= GPU_FRAME_FAIL_MS ||
                peakGraphicsMb >= GRAPHICS_MEM_FAIL_MB -> ResourceStatusRating.CRITICAL
            avgGpuBudget >= GPU_BUDGET_WARN_PCT ||
                peakGpuMs >= GPU_FRAME_WARN_MS ||
                peakGraphicsMb >= GRAPHICS_MEM_WARN_MB -> ResourceStatusRating.ELEVATED
            else -> ResourceStatusRating.OPTIMAL
        }

        val hasPssWindow = peakRamMb > 0f && deviceTotalRamMb > 0f
        val (pssWarnThreshold, pssHighThreshold) = if (hasPssWindow) {
            PerformanceThresholds.pssThresholdsForDevice(deviceTotalRamMb)
        } else {
            PerformanceThresholds.TOTAL_PSS_WARN_MB to PerformanceThresholds.TOTAL_PSS_HIGH_MB
        }
        val ramStatus = when {
            peakJavaHeapPct >= JAVA_HEAP_FAIL_PCT ||
                (hasPssWindow && peakRamMb >= pssHighThreshold) -> ResourceStatusRating.CRITICAL
            peakJavaHeapPct >= JAVA_HEAP_WARN_PCT ||
                (hasPssWindow && peakRamMb >= pssWarnThreshold) -> ResourceStatusRating.ELEVATED
            else -> ResourceStatusRating.OPTIMAL
        }

        val hints = mutableListOf<String>()
        if (cpuStatus != ResourceStatusRating.OPTIMAL) {
            val phaseTag = heaviestCpuPhase?.shortLabel ?: "UI"
            hints += String.format(
                Locale.US,
                "CPU %s (avg %.0f%% / peak %.0f%% 1-core in %s): trim recompositions, heavy animations, or main-thread work.",
                cpuStatus.label,
                avgCpuCore,
                peakCpuCore,
                phaseTag
            )
        }
        if (avgGpuBudget >= GPU_BUDGET_WARN_PCT || peakGpuMs >= GPU_FRAME_WARN_MS) {
            val phaseTag = heaviestGpuPhase?.shortLabel ?: "UI"
            hints += String.format(
                Locale.US,
                "GPU frame time high (avg %.1fms / peak %.1fms, %.0f%% of %.0fHz budget in %s): simplify blur, offscreen layers, or shadows.",
                avgGpuMs,
                peakGpuMs,
                avgGpuBudget,
                safeRefreshHz,
                phaseTag
            )
        }
        if (avgSyncUploadMs >= 2.5f) {
            hints += String.format(
                Locale.US,
                "Texture sync/upload elevated (avg %.1fms): favor Hardware Bitmaps and skip CPU bitmap transformations.",
                avgSyncUploadMs
            )
        }
        if (avgUiDrawMs >= 8.0f && avgGpuMs < 5.0f) {
            hints += String.format(
                Locale.US,
                "Pipeline CPU UI-bound (UI %.1fms vs GPU %.1fms): offload repeated canvas paths and software effects to GPU shaders.",
                avgUiDrawMs,
                avgGpuMs
            )
        }
        if (peakGraphicsMb >= GRAPHICS_MEM_WARN_MB) {
            val phaseTag = heaviestGpuPhase?.shortLabel ?: "Media"
            hints += String.format(
                Locale.US,
                "GPU VRAM elevated (peak %.0f MB in %s): lower offscreen hardware texture decode sizes or Coil cache footprint.",
                peakGraphicsMb,
                phaseTag
            )
        }
        if (peakJavaHeapPct >= JAVA_HEAP_WARN_PCT) {
            val phaseTag = heaviestRamPhase?.shortLabel ?: "Library"
            hints += String.format(
                Locale.US,
                "Java heap pressure (peak %.0f%% in %s): check retained references, large lists, or unrecycled allocations.",
                peakJavaHeapPct,
                phaseTag
            )
        }
        if (hasPssWindow && peakRamMb >= pssWarnThreshold) {
            val phaseTag = heaviestRamPhase?.shortLabel ?: "Library"
            hints += String.format(
                Locale.US,
                "Total RAM PSS high (peak %.0f MB vs %.0f MB ceiling in %s): inspect Native RAM map (WebView/GPU/Skia).",
                peakRamMb,
                pssWarnThreshold,
                phaseTag
            )
        }
        if (peakCoilCacheMb >= COIL_CACHE_HINT_MB &&
            (ramStatus != ResourceStatusRating.OPTIMAL || peakGraphicsMb >= GRAPHICS_MEM_WARN_MB)
        ) {
            hints += String.format(
                Locale.US,
                "Coil RAM cache peaked at %.0f MB: reducing in-memory image cache cap will relieve RAM/VRAM pressure.",
                peakCoilCacheMb
            )
        }
        if (hints.isEmpty()) {
            hints += "CPU, GPU, and RAM stayed well within target budgets across all tested phases."
        }

        return StressResourceAudit(
            avgCpuCorePercent = avgCpuCore,
            peakCpuCorePercent = peakCpuCore,
            avgCpuTotalCapacityPercent = avgCpuTotal,
            peakCpuTotalCapacityPercent = peakCpuTotal,
            cpuCores = safeCores,
            peakThreadCount = peakThreads,
            cpuStatus = cpuStatus,
            heaviestCpuPhase = heaviestCpuPhase,
            avgGpuMs = avgGpuMs,
            peakGpuMs = peakGpuMs,
            avgGpuBudgetPercent = avgGpuBudget,
            peakGpuBudgetPercent = peakGpuBudget,
            avgGraphicsMb = avgGraphicsMb,
            peakGraphicsMb = peakGraphicsMb,
            avgSyncUploadMs = avgSyncUploadMs,
            displayRefreshHz = safeRefreshHz,
            gpuStatus = gpuStatus,
            heaviestGpuPhase = heaviestGpuPhase,
            baselineRamMb = baselineRamMb,
            peakRamMb = peakRamMb,
            finalRamMb = finalRamMb,
            peakJavaHeapMb = peakJavaHeapMb,
            javaHeapMaxMb = javaHeapMaxMb,
            peakJavaHeapPercent = peakJavaHeapPct,
            peakNativeHeapMb = peakNativeHeapMb,
            peakCoilCacheMb = peakCoilCacheMb,
            deviceTotalRamMb = deviceTotalRamMb,
            minAvailRamMb = minAvailRamMb,
            ramStatus = ramStatus,
            heaviestRamPhase = heaviestRamPhase,
            optimizationHints = hints,
            avgUiDrawMs = avgUiDrawMs,
            peakUiDrawMs = peakUiDrawMs,
            avgRenderThreadMs = avgRenderThreadMs,
            gpuOffloadSharePercent = gpuOffloadSharePercent,
            bottleneckClassification = bottleneckClassification,
            activeGpuOffloadFeatures = activeGpuOffloadFeatures
        )
    }

    fun computeOverallScoreAndGrade(
        phases: List<StressPhaseResult>,
        leakSuspected: Boolean,
        wasAborted: Boolean = false
    ): Pair<Int, String> {
        val evaluated = phases.filter {
            it.grade != StressPhaseGrade.SKIPPED && it.grade != StressPhaseGrade.ABORTED
        }
        if (evaluated.isEmpty()) {
            return if (wasAborted) 0 to "STOP" else 100 to "A+"
        }

        var score = 100
        for (phase in evaluated) {
            when (phase.grade) {
                StressPhaseGrade.PASS -> Unit
                StressPhaseGrade.WARN -> score -= 7
                StressPhaseGrade.FAIL -> score -= 18
                StressPhaseGrade.SKIPPED,
                StressPhaseGrade.ABORTED -> Unit
            }
            if (phase.issueCount > 0) {
                score -= (phase.issueCount * 2).coerceAtMost(8)
            }
        }
        if (leakSuspected) {
            score -= 15
        }
        if (wasAborted) {
            score = (score - 10).coerceAtMost(85)
        }
        val clamped = score.coerceIn(0, 100)
        val letter = when {
            clamped >= 96 -> "A+"
            clamped >= 90 -> "A"
            clamped >= 82 -> "B+"
            clamped >= 74 -> "B"
            clamped >= 64 -> "C"
            clamped >= 50 -> "D"
            else -> "F"
        }
        return clamped to letter
    }

    fun computeRunDelta(
        current: FullAppStressReport,
        previous: FullAppStressReport?
    ): StressRunDelta? {
        if (previous == null) return null
        val prevByPhase = previous.phases.associateBy { it.phase }
        val phaseDiffs = current.phases.mapNotNull { cur ->
            if (cur.grade == StressPhaseGrade.SKIPPED || cur.grade == StressPhaseGrade.ABORTED) return@mapNotNull null
            val prev = prevByPhase[cur.phase] ?: return@mapNotNull null
            if (prev.grade == StressPhaseGrade.SKIPPED || prev.grade == StressPhaseGrade.ABORTED) return@mapNotNull null
            PhaseRunDiff(
                phase = cur.phase,
                fpsDelta = cur.avgFps - prev.avgFps,
                jankDelta = cur.jankPercent - prev.jankPercent,
                worstMsDelta = cur.worstFrameMs - prev.worstFrameMs,
                cpuDelta = cur.avgCpuPercent - prev.avgCpuPercent,
                gpuMsDelta = cur.avgGpuMs - prev.avgGpuMs,
                ramDeltaMb = cur.peakRamMb - prev.peakRamMb
            )
        }
        return StressRunDelta(
            previousTimestamp = previous.formattedTimestamp,
            scoreDelta = current.overallScore - previous.overallScore,
            avgFpsDelta = current.avgFps - previous.avgFps,
            jankPercentDelta = current.avgJankPercent - previous.avgJankPercent,
            peakRamMbDelta = current.peakRamMb - previous.peakRamMb,
            worstFrameMsDelta = current.worstFrameMs - previous.worstFrameMs,
            issueCountDelta = current.issues.size - previous.issues.size,
            peakCpuPercentDelta = current.resourceAudit.peakCpuCorePercent - previous.resourceAudit.peakCpuCorePercent,
            avgGpuMsDelta = current.resourceAudit.avgGpuMs - previous.resourceAudit.avgGpuMs,
            peakGraphicsMbDelta = current.resourceAudit.peakGraphicsMb - previous.resourceAudit.peakGraphicsMb,
            phaseDiffs = phaseDiffs
        )
    }

    /**
     * Produces the compact, scannable, single-file `stress_pinpoint_report.txt` saved inside
     * each dated/timed stress run folder so both humans and AI assistants can diagnose root
     * causes in seconds without opening 5 separate files.
     */
    fun formatPinpointReport(
        report: FullAppStressReport,
        delta: StressRunDelta?
    ): String = buildString {
        val audit = report.resourceAudit
        appendLine("========================================================================")
        appendLine("ArcDS SURGICAL PINPOINT STRESS REPORT (${report.formattedTimestamp})")
        appendLine("========================================================================")
        appendLine("Target: ${report.target.displayLabel} | Grade: ${report.letterGrade} (${report.overallScore}/100) | Duration: ${formatCountdown(report.totalDurationMs)} | DualScreen: ${report.isDualScreenDevice}")
        if (report.runFolderPath.isNotBlank()) {
            appendLine("Run Folder: ${report.runFolderPath}")
        }
        appendLine("Summary: avgFPS=${fmt1(report.avgFps)} | jank=${fmt1(report.avgJankPercent)}% | worst=${report.worstFrameMs.roundToInt()}ms | CPU=${audit.avgCpuCorePercent.roundToInt()}% (pk ${audit.peakCpuCorePercent.roundToInt()}%) | GPU=${fmt1(audit.avgGpuMs)}ms (pk ${fmt1(audit.peakGpuMs)}ms) | RAM=${report.baselineRamMb.roundToInt()}->${report.peakRamMb.roundToInt()}->${report.finalRamMb.roundToInt()} MB")
        if (report.baselineContaminated) {
            appendLine("BASELINE CONTAMINATION WARNING: ${report.baselineContaminationNote ?: "Pre-run RAM already exceeded device PSS warn threshold; phase grades judged on phase RAM delta."}")
        }
        if (report.qualityInvariants.isNotEmpty()) {
            appendLine("Quality Invariants Active: ${report.qualityInvariants.joinToString(" | ")}")
        }
        appendLine()

        appendLine("--- #1-#5 RANKED PINPOINT CULPRITS ---")
        if (report.culprits.isEmpty()) {
            appendLine("  (none)")
        } else {
            report.culprits.forEach { c ->
                appendLine("  #${c.rank} [${c.severity}/${c.category}] ${c.title}")
                appendLine("      Evidence: ${c.evidence}")
                appendLine("      Fix Hint: ${c.actionHint}")
            }
        }
        appendLine()

        appendLine("--- NATIVE RAM SUBSYSTEM MAP (PSS MB) ---")
        val ramSnapshots = listOfNotNull(report.nativeRamPreflight, report.nativeRamPeak, report.nativeRamPostGc)
        if (ramSnapshots.isEmpty()) {
            appendLine("  (no smaps/MemoryInfo snapshot captured)")
        } else {
            ramSnapshots.forEach { snap ->
                val src = if (snap.parsedFromSmaps) "smaps" else "meminfo"
                appendLine(
                    "  %-10s [%s] total=%4.0fMB | WebView=%4.0fMB | GPU/Gralloc=%4.0fMB | Skia/Native=%4.0fMB | Bitmaps=%4.0fMB | ART/DEX=%4.0fMB | SQLite=%3.0fMB | Other=%4.0fMB".format(
                        Locale.US,
                        snap.label.ifBlank { "Snap" },
                        src,
                        snap.totalPssMb,
                        snap.webViewChromiumMb,
                        snap.gpuGrallocKgslMb,
                        snap.skiaHwuiNativeHeapMb,
                        snap.bitmapsAshmemMb,
                        snap.artDexCodeMb,
                        snap.sqliteRoomMb,
                        snap.otherMb
                    )
                )
            }
        }
        appendLine()

        appendLine("--- TOP CPU THREADS (SESSION) ---")
        if (report.sessionTopCpuThreads.isEmpty()) {
            appendLine("  (no per-thread /proc/self/task deltas captured)")
        } else {
            report.sessionTopCpuThreads.forEachIndexed { idx, t ->
                appendLine(
                    "  %d. %-24s tid=%-6d cpu=%5.1f%% (1-core)  time=%6.0fms".format(
                        Locale.US,
                        idx + 1,
                        t.threadName.take(24),
                        t.tid,
                        t.cpuCorePercent,
                        t.cpuTimeMs
                    )
                )
            }
        }
        appendLine()

        appendLine("--- ARTWORK DECODE AUDIT ---")
        appendLine("  Total=${report.totalArtworkDecodes} | MemHits=${report.artworkMemoryHits} | Disk/Net=${report.artworkDiskDecodes} | Offenders=${report.artworkOffenders.size}")
        report.artworkOffenders.take(10).forEach { off ->
            appendLine("  [${off.reason}] ${off.key} -> ${off.detail}")
        }
        appendLine()

        appendLine("--- TOP COMPOSE RECOMPOSITIONS ---")
        if (report.recompositionHotspots.isEmpty()) {
            appendLine("  (no recomposition counts recorded)")
        } else {
            report.recompositionHotspots.forEach { r ->
                appendLine("  %-30s : %d".format(Locale.US, r.componentName, r.count))
            }
        }
        appendLine()

        appendLine("--- PER-PHASE STAGE BREAKDOWN (SCREEN 1 + SCREEN 2) ---")
        report.phases.forEach { p ->
            val s2 = if (p.companionAvgFrameMs > 0f || p.companionJankPercent > 0f) {
                " | S2[avg=${fmt1(p.companionAvgFrameMs)}ms jank=${fmt1(p.companionJankPercent)}% worst=${p.companionWorstFrameMs.roundToInt()}ms]"
            } else {
                ""
            }
            val topThr = p.topCpuThreads.firstOrNull()?.let { " | topThr=${it.threadName}(${it.cpuCorePercent.roundToInt()}%)" } ?: ""
            appendLine(
                "  [%4s] %2d.%-10s fps=%4.1f jank=%4.1f%% worst=%4dms cpu=%3d/%3d%% ram=%4dMB(%+dMB) | stages[anim=%3.1f lay=%3.1f drw=%3.1f sync=%3.1f cmd=%3.1f gpu=%4.1fms]%s%s".format(
                    Locale.US,
                    p.grade.label,
                    p.phase.stepNumber,
                    p.phase.shortLabel,
                    p.avgFps,
                    p.jankPercent,
                    p.worstFrameMs.roundToInt(),
                    p.avgCpuPercent.roundToInt(),
                    p.peakCpuPercent.roundToInt(),
                    p.peakRamMb.roundToInt(),
                    p.ramDeltaMb.roundToInt(),
                    p.avgAnimMs,
                    p.avgLayoutMs,
                    p.avgDrawMs,
                    p.avgSyncUploadMs,
                    p.avgCmdIssueMs,
                    p.avgGpuMs,
                    s2,
                    topThr
                )
            )
        }
        if (delta != null) {
            appendLine()
            appendLine("--- BEFORE / AFTER DIFF VS PREVIOUS RUN (${delta.previousTimestamp}) ---")
            appendLine(
                "  Overall: score=${if (delta.scoreDelta >= 0) "+" else ""}${delta.scoreDelta} fps=${formatSignedDelta(delta.avgFpsDelta, "")} jank=${formatSignedDelta(delta.jankPercentDelta, "%")} worst=${formatSignedDelta(delta.worstFrameMsDelta, "ms", 0)} cpuPk=${formatSignedDelta(delta.peakCpuPercentDelta, "%", 0)} gpuAvg=${formatSignedDelta(delta.avgGpuMsDelta, "ms")} ramPk=${formatSignedDelta(delta.peakRamMbDelta, "MB", 0)}"
            )
            delta.phaseDiffs.forEach { d ->
                appendLine(
                    "  %-12s fps=%s jank=%s worst=%s cpu=%s gpu=%s ram=%s".format(
                        Locale.US,
                        d.phase.shortLabel,
                        formatSignedDelta(d.fpsDelta, ""),
                        formatSignedDelta(d.jankDelta, "%"),
                        formatSignedDelta(d.worstMsDelta, "ms", 0),
                        formatSignedDelta(d.cpuDelta, "%", 0),
                        formatSignedDelta(d.gpuMsDelta, "ms"),
                        formatSignedDelta(d.ramDeltaMb, "MB", 0)
                    )
                )
            }
        }
        if (report.issues.isNotEmpty()) {
            appendLine()
            appendLine("--- RECORDED ISSUES (${report.issues.size}) ---")
            report.issues.forEach { issue ->
                appendLine("  [${issue.severity}] ${issue.phase.shortLabel}: ${issue.summary}")
            }
        }
    }.trimEnd()

    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)

    fun formatCountdown(remainingMs: Long): String {
        val totalSeconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val mStr = if (minutes < 10L) "0$minutes" else minutes.toString()
        val sStr = if (seconds < 10L) "0$seconds" else seconds.toString()
        return "$mStr:$sStr"
    }

    fun formatSignedDelta(value: Float, unit: String, decimals: Int = 1): String {
        val sign = if (value >= 0f) "+" else ""
        val formatted = if (decimals == 0) {
            value.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.${decimals}f", value)
        }
        return "$sign$formatted$unit"
    }
}
