package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.data.model.FullAppStressReport
import com.kvn92.androidfrontend.data.model.FullAppStressScoring
import com.kvn92.androidfrontend.data.model.StressPhaseGrade
import com.kvn92.androidfrontend.data.model.StressPhaseId
import com.kvn92.androidfrontend.data.model.StressPhaseResult
import com.kvn92.androidfrontend.data.model.StressRecordedIssue
import com.kvn92.androidfrontend.data.model.StressTestSafetyGuard
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsRow
import com.kvn92.androidfrontend.viewmodel.SettingsSubSectionId
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FullAppStressTestLogicTest {

    @After
    fun tearDown() {
        StressTestSafetyGuard.deactivate()
    }

    @Test
    fun phaseScheduleSpansExactlyTwoMinutesAcrossTenOrderedPhases() {
        val phases = StressPhaseId.entries
        assertEquals(10, phases.size)
        assertEquals((1..10).toList(), phases.map { it.stepNumber })
        assertEquals(120_000L, StressPhaseId.totalTargetDurationMs)
    }

    @Test
    fun phaseGradingDetectsPassWarnFailSkippedAndAborted() {
        assertEquals(
            StressPhaseGrade.PASS,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 59.4f,
                jankPercent = 2.5f,
                worstFrameMs = 28f,
                ramDeltaMb = 18f,
                errorCount = 0
            )
        )
        assertEquals(
            StressPhaseGrade.WARN,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 44f,
                jankPercent = 8f,
                worstFrameMs = 42f,
                ramDeltaMb = 12f,
                errorCount = 0
            )
        )
        assertEquals(
            StressPhaseGrade.FAIL,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 58f,
                jankPercent = 3f,
                worstFrameMs = 22f,
                ramDeltaMb = 10f,
                errorCount = 1
            )
        )
        assertEquals(
            StressPhaseGrade.FAIL,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 55f,
                jankPercent = 34f,
                worstFrameMs = 40f,
                ramDeltaMb = 20f,
                errorCount = 0
            )
        )
        assertEquals(
            StressPhaseGrade.SKIPPED,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 0f,
                jankPercent = 0f,
                worstFrameMs = 0f,
                ramDeltaMb = 0f,
                errorCount = 0,
                skipped = true
            )
        )
        assertEquals(
            StressPhaseGrade.ABORTED,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 0f,
                jankPercent = 0f,
                worstFrameMs = 0f,
                ramDeltaMb = 0f,
                errorCount = 0,
                aborted = true
            )
        )
    }

    @Test
    fun overallScorePenalizesWarningsFailuresLeaksAndEarlyAbort() {
        val allPass = StressPhaseId.entries.map { phase ->
            StressPhaseResult(
                phase = phase,
                grade = if (phase == StressPhaseId.DUAL_SCREEN_COMPANION) StressPhaseGrade.SKIPPED else StressPhaseGrade.PASS,
                durationMs = phase.targetDurationMs,
                avgFps = 59.8f,
                jankPercent = 1.2f,
                worstFrameMs = 22f,
                peakRamMb = 220f,
                ramDeltaMb = 5f
            )
        }
        val (perfectScore, perfectGrade) = FullAppStressScoring.computeOverallScoreAndGrade(
            phases = allPass,
            leakSuspected = false
        )
        assertEquals(100, perfectScore)
        assertEquals("A+", perfectGrade)

        val (leakScore, leakGrade) = FullAppStressScoring.computeOverallScoreAndGrade(
            phases = allPass,
            leakSuspected = true
        )
        assertEquals(85, leakScore)
        assertEquals("B+", leakGrade)

        val mixed = allPass.map {
            when (it.phase) {
                StressPhaseId.CONSOLE_CAROUSEL -> it.copy(grade = StressPhaseGrade.WARN, issueCount = 1)
                StressPhaseId.GAME_LIST_ART_RAIL -> it.copy(grade = StressPhaseGrade.FAIL, issueCount = 2)
                else -> it
            }
        }
        val (mixedScore, mixedGrade) = FullAppStressScoring.computeOverallScoreAndGrade(
            phases = mixed,
            leakSuspected = false
        )
        // 100 - 7 (WARN) - 2 (1 issue) - 18 (FAIL) - 4 (2 issues) = 69 -> C
        assertEquals(69, mixedScore)
        assertEquals("C", mixedGrade)
    }

    @Test
    fun runDeltaComputesExactSignedDifferencesBetweenRuns() {
        val previous = FullAppStressReport(
            completedAtEpochMs = 1_000L,
            formattedTimestamp = "2026-12-29 12:00:00",
            totalDurationMs = 120_000L,
            wasAborted = false,
            overallScore = 88,
            letterGrade = "B+",
            avgFps = 55.0f,
            avgJankPercent = 6.5f,
            worstFrameMs = 110f,
            baselineRamMb = 180f,
            peakRamMb = 290f,
            finalRamMb = 210f,
            phases = emptyList(),
            issues = listOf(
                StressRecordedIssue(StressPhaseId.CONSOLE_CAROUSEL, "WARN", "Hitch", 10L),
                StressRecordedIssue(StressPhaseId.COIL_AND_MEMORY_TRIM, "WARN", "Spike", 20L)
            )
        )
        val current = previous.copy(
            completedAtEpochMs = 2_000L,
            formattedTimestamp = "2026-12-29 12:15:00",
            overallScore = 96,
            letterGrade = "A+",
            avgFps = 58.5f,
            avgJankPercent = 2.5f,
            worstFrameMs = 45f,
            peakRamMb = 260f,
            issues = emptyList()
        )

        assertNull(FullAppStressScoring.computeRunDelta(current, null))

        val delta = FullAppStressScoring.computeRunDelta(current, previous)
        assertNotNull(delta)
        assertEquals(8, delta!!.scoreDelta)
        assertEquals(3.5f, delta.avgFpsDelta, 0.01f)
        assertEquals(-4.0f, delta.jankPercentDelta, 0.01f)
        assertEquals(-30f, delta.peakRamMbDelta, 0.01f)
        assertEquals(-65f, delta.worstFrameMsDelta, 0.01f)
        assertEquals(-2, delta.issueCountDelta)
    }

    @Test
    fun safetyGuardBlocksExternalActionsOnlyWhileActive() {
        assertFalse(StressTestSafetyGuard.shouldBlock("emulator_launch:Mario"))
        assertEquals(0, StressTestSafetyGuard.blockedAttemptCount)

        StressTestSafetyGuard.activate()
        assertTrue(StressTestSafetyGuard.isActive)
        assertTrue(StressTestSafetyGuard.shouldBlock("emulator_launch:Mario"))
        assertTrue(StressTestSafetyGuard.shouldBlock("rom_download:Zelda"))
        assertEquals(2, StressTestSafetyGuard.blockedAttemptCount)
        assertEquals("rom_download:Zelda", StressTestSafetyGuard.lastBlockedAction)

        StressTestSafetyGuard.deactivate()
        assertFalse(StressTestSafetyGuard.isActive)
        assertFalse(StressTestSafetyGuard.shouldBlock("emulator_launch:Mario"))
    }

    @Test
    fun countdownFormattingAndDeveloperSettingsPlacementAreCorrect() {
        assertEquals("02:00", FullAppStressScoring.formatCountdown(120_000L))
        assertEquals("01:05", FullAppStressScoring.formatCountdown(64_200L))
        assertEquals("00:00", FullAppStressScoring.formatCountdown(0L))
        assertEquals("+3.5", FullAppStressScoring.formatSignedDelta(3.5f, ""))
        assertEquals("-14MB", FullAppStressScoring.formatSignedDelta(-14.2f, "MB", decimals = 0))

        assertEquals(
            SettingsSubSectionId.DEVELOPER_MAINTENANCE,
            SettingsCategory.subSectionForRow(SettingsRow.DEV_FULL_APP_STRESS_TEST).id
        )
    }

    @Test
    fun holdAbortProgress_spansExactly1500msAndClampsSafely() {
        assertEquals(1_500L, FullAppStressScoring.HOLD_ABORT_DURATION_MS)
        assertEquals(0f, FullAppStressScoring.computeHoldAbortProgress(0L), 0.0001f)
        assertEquals(0f, FullAppStressScoring.computeHoldAbortProgress(-100L), 0.0001f)
        assertEquals(0.5f, FullAppStressScoring.computeHoldAbortProgress(750L), 0.0001f)
        assertEquals(1.0f, FullAppStressScoring.computeHoldAbortProgress(1_500L), 0.0001f)
        assertEquals(1.0f, FullAppStressScoring.computeHoldAbortProgress(2_500L), 0.0001f)
    }
}
