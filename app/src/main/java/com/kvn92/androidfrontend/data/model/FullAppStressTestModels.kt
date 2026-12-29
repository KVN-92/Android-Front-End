package com.kvn92.androidfrontend.data.model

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
 * The 10 timed phases of the 2-Minute (~120s) Full-App Developer Stress Test.
 */
enum class StressPhaseId(
    val stepNumber: Int,
    val title: String,
    val shortLabel: String,
    val targetDurationMs: Long
) {
    PREFLIGHT(1, "Preflight & Input Lockout", "Preflight", 4_000L),
    CONSOLE_CAROUSEL(2, "Brutal 3D Carousel Torture", "Carousel", 22_000L),
    GAME_LIST_ART_RAIL(3, "Multi-Console Lists, Rail & Options", "Game Lists", 24_000L),
    TOP_VISOR_ALL_HUBS(4, "START Medallion Bar & All 5 Hubs", "5 Hubs", 18_000L),
    APP_DRAWER(5, "X App Drawer, Filter & Options", "Apps", 12_000L),
    QUICK_PANEL_SEARCH_KB(6, "SELECT Quick Panel & Y Search", "Overlays", 12_000L),
    DUAL_SCREEN_COMPANION(7, "Dual-Screen Companion Sync", "Screen 2", 8_000L),
    DATABASE_QUERY_BURST(8, "Parallel Room DB Query Storm", "Room DB", 8_000L),
    COIL_AND_MEMORY_TRIM(9, "Multi-Cycle Coil & Low-RAM Trim", "RAM Trim", 8_000L),
    FINAL_GC_AND_LEAK_CHECK(10, "Force GC, Leak Check & Audit", "GC Audit", 4_000L);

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
    val notes: String = ""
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
    val issues: List<StressRecordedIssue> = emptyList()
)

data class StressRunDelta(
    val previousTimestamp: String,
    val scoreDelta: Int,
    val avgFpsDelta: Float,
    val jankPercentDelta: Float,
    val peakRamMbDelta: Float,
    val worstFrameMsDelta: Float,
    val issueCountDelta: Int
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
    val exportStatusMessage: String? = null
) {
    val isRunning: Boolean
        get() = status == FullAppStressStatus.RUNNING

    val remainingMs: Long
        get() = (totalTargetMs - elapsedMs).coerceAtLeast(0L)
}

/**
 * Pure-Kotlin scoring, phase grading, delta comparison, and formatting engine
 * for the 2-Minute Full-App Developer Stress Test.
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
        aborted: Boolean = false
    ): StressPhaseGrade {
        if (skipped) return StressPhaseGrade.SKIPPED
        if (aborted) return StressPhaseGrade.ABORTED

        val hasFail = errorCount > 0 ||
            (avgFps > 0f && avgFps < FPS_FAIL_THRESHOLD) ||
            jankPercent >= JANK_FAIL_PERCENT ||
            worstFrameMs >= WORST_FRAME_FAIL_MS ||
            ramDeltaMb >= RAM_DELTA_FAIL_MB

        if (hasFail) return StressPhaseGrade.FAIL

        val hasWarn = warningCount > 0 ||
            (avgFps > 0f && avgFps < FPS_WARN_THRESHOLD) ||
            jankPercent >= JANK_WARN_PERCENT ||
            worstFrameMs >= WORST_FRAME_WARN_MS ||
            ramDeltaMb >= RAM_DELTA_WARN_MB

        return if (hasWarn) StressPhaseGrade.WARN else StressPhaseGrade.PASS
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
            issueCountDelta = current.issues.size - previous.issues.size
        )
    }

    fun formatCountdown(remainingMs: Long): String {
        val totalSeconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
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
