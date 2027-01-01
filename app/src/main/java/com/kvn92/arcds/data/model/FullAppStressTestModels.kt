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
 * The 10 timed phases of the 45-Second Full-App & Resource Stress Test.
 */
enum class StressPhaseId(
    val stepNumber: Int,
    val title: String,
    val shortLabel: String,
    val targetDurationMs: Long
) {
    PREFLIGHT(1, "Preflight & Input Lockout", "Preflight", 2_000L),
    CONSOLE_CAROUSEL(2, "Brutal 3D Carousel Torture", "Carousel", 8_000L),
    GAME_LIST_ART_RAIL(3, "Multi-Console Lists, Rail & Options", "Game Lists", 8_000L),
    TOP_VISOR_ALL_HUBS(4, "START Left Pages Menu & All 5 Hubs", "5 Hubs", 6_000L),
    APP_DRAWER(5, "X App Drawer, Filter & Options", "Apps", 4_000L),
    QUICK_PANEL_SEARCH_KB(6, "SELECT Quick Panel & Y Search", "Overlays", 4_000L),
    DUAL_SCREEN_COMPANION(7, "Dual-Screen Companion Sync", "Screen 2", 3_500L),
    DATABASE_QUERY_BURST(8, "Parallel Room DB Query Storm", "Room DB", 3_500L),
    COIL_AND_MEMORY_TRIM(9, "Multi-Cycle Coil & Low-RAM Trim", "RAM Trim", 4_000L),
    FINAL_GC_AND_LEAK_CHECK(10, "Force GC, Leak Check & Audit", "GC Audit", 2_000L);

    companion object {
        val totalTargetDurationMs: Long
            get() = entries.sumOf { it.targetDurationMs }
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
    val avgRenderThreadMs: Float = 0f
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
    val resourceAudit: StressResourceAudit = StressResourceAudit()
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
    val peakGraphicsMbDelta: Float = 0f
)

enum class FullAppStressStatus {
    IDLE,
    RUNNING,
    COMPLETED,
    ABORTED
}

data class FullAppStressUiState(
    val status: FullAppStressStatus = FullAppStressStatus.IDLE,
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
 * Pure-Kotlin scoring, phase grading, CPU/GPU/RAM resource audit, delta comparison,
 * and formatting engine for the 45-Second Full-App & Resource Stress Test.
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
        deviceTotalRamMb: Float = 0f
    ): StressPhaseGrade {
        if (skipped) return StressPhaseGrade.SKIPPED
        if (aborted) return StressPhaseGrade.ABORTED

        val hasPssWindow = peakRamMb > 0f && deviceTotalRamMb > 0f
        val (pssWarnThreshold, pssHighThreshold) = if (hasPssWindow) {
            PerformanceThresholds.pssThresholdsForDevice(deviceTotalRamMb)
        } else {
            0f to 0f
        }

        val hasFail = errorCount > 0 ||
            (avgFps > 0f && avgFps < FPS_FAIL_THRESHOLD) ||
            jankPercent >= JANK_FAIL_PERCENT ||
            worstFrameMs >= WORST_FRAME_FAIL_MS ||
            ramDeltaMb >= RAM_DELTA_FAIL_MB ||
            avgCpuPercent >= CPU_CORE_FAIL_PCT ||
            gpuBudgetPercent >= GPU_BUDGET_FAIL_PCT ||
            peakGraphicsMb >= GRAPHICS_MEM_FAIL_MB ||
            peakJavaHeapPercent >= JAVA_HEAP_FAIL_PCT ||
            (hasPssWindow && peakRamMb >= pssHighThreshold)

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
            (hasPssWindow && peakRamMb >= pssWarnThreshold)

        return if (hasWarn) StressPhaseGrade.WARN else StressPhaseGrade.PASS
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
                "Total RAM PSS high (peak %.0f MB vs %.0f MB ceiling in %s): tighten bitmap decode bounds or evict unused caches.",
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
            peakGraphicsMbDelta = current.resourceAudit.peakGraphicsMb - previous.resourceAudit.peakGraphicsMb
        )
    }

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
