package com.kvn92.arcds

import android.content.ContextWrapper
import com.kvn92.arcds.core.system.PerformanceTelemetryRecorder
import com.kvn92.arcds.data.local.ARCDS_PREFS_STORE_NAME
import com.kvn92.arcds.data.local.LEGACY_PREFS_STORE_NAME
import com.kvn92.arcds.data.local.LauncherDatabase
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.model.FullAppStressReport
import com.kvn92.arcds.data.model.FullAppStressScoring
import com.kvn92.arcds.data.model.ResourceStatusRating
import com.kvn92.arcds.data.model.StressPhaseGrade
import com.kvn92.arcds.data.model.StressPhaseId
import com.kvn92.arcds.data.model.StressPhaseResult
import com.kvn92.arcds.data.model.StressRecordedIssue
import com.kvn92.arcds.data.model.StressResourceAudit
import com.kvn92.arcds.data.model.StressTestSafetyGuard
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsRow
import com.kvn92.arcds.viewmodel.SettingsSubSectionId
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FullAppStressTestLogicTest {

    @After
    fun tearDown() {
        StressTestSafetyGuard.deactivate()
    }

    @Test
    fun phaseScheduleSpansExactly51SecondsAcrossElevenOrderedPhases() {
        val phases = StressPhaseId.entries
        assertEquals(11, phases.size)
        assertEquals((1..11).toList(), phases.map { it.stepNumber })
        assertEquals(StressPhaseId.IDLE_BASELINE, phases[1])
        assertEquals(51_000L, StressPhaseId.totalTargetDurationMs)
        assertEquals("00:51", FullAppStressScoring.formatCountdown(StressPhaseId.totalTargetDurationMs))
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
    fun phaseGradingFlagsCpuGpuVramJavaHeapAndPssOveruse() {
        // Elevated CPU -> WARN
        assertEquals(
            StressPhaseGrade.WARN,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 59f,
                jankPercent = 2f,
                worstFrameMs = 20f,
                ramDeltaMb = 10f,
                errorCount = 0,
                avgCpuPercent = 96f
            )
        )
        // Over-budget GPU -> FAIL
        assertEquals(
            StressPhaseGrade.FAIL,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 59f,
                jankPercent = 2f,
                worstFrameMs = 20f,
                ramDeltaMb = 10f,
                errorCount = 0,
                gpuBudgetPercent = 108f
            )
        )
        // High VRAM -> WARN, Critical VRAM -> FAIL
        assertEquals(
            StressPhaseGrade.WARN,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 59f,
                jankPercent = 2f,
                worstFrameMs = 20f,
                ramDeltaMb = 10f,
                errorCount = 0,
                peakGraphicsMb = 195f
            )
        )
        assertEquals(
            StressPhaseGrade.FAIL,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 59f,
                jankPercent = 2f,
                worstFrameMs = 20f,
                ramDeltaMb = 10f,
                errorCount = 0,
                peakGraphicsMb = 275f
            )
        )
        // High Java Heap -> WARN, Critical -> FAIL
        assertEquals(
            StressPhaseGrade.WARN,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 59f,
                jankPercent = 2f,
                worstFrameMs = 20f,
                ramDeltaMb = 10f,
                errorCount = 0,
                peakJavaHeapPercent = 78f
            )
        )
        // Device-scaled PSS: 430MB is OPTIMAL on 12GB device, WARN on 8GB device
        assertEquals(
            StressPhaseGrade.PASS,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 59f,
                jankPercent = 2f,
                worstFrameMs = 20f,
                ramDeltaMb = 10f,
                errorCount = 0,
                peakRamMb = 430f,
                deviceTotalRamMb = 12_000f
            )
        )
        assertEquals(
            StressPhaseGrade.WARN,
            FullAppStressScoring.evaluatePhaseGrade(
                avgFps = 59f,
                jankPercent = 2f,
                worstFrameMs = 20f,
                ramDeltaMb = 10f,
                errorCount = 0,
                peakRamMb = 430f,
                deviceTotalRamMb = 8_000f
            )
        )
    }

    @Test
    fun buildResourceAuditIdentifiesOptimalAndHotspotOptimizationHints() {
        val optimalPhases = listOf(
            StressPhaseResult(
                phase = StressPhaseId.CONSOLE_CAROUSEL,
                grade = StressPhaseGrade.PASS,
                durationMs = 8_000L,
                avgFps = 60f,
                jankPercent = 1f,
                worstFrameMs = 20f,
                peakRamMb = 260f,
                ramDeltaMb = 10f,
                avgCpuPercent = 42f,
                peakCpuPercent = 68f,
                avgCpuTotalCapacityPercent = 5.2f,
                peakThreadCount = 44,
                avgGpuMs = 6.2f,
                peakGpuMs = 8.4f,
                gpuBudgetPercent = 37f,
                peakGraphicsMb = 112f,
                peakJavaHeapMb = 90f,
                peakJavaHeapPercent = 34f,
                peakNativeHeapMb = 72f,
                peakCoilCacheMb = 42f
            )
        )
        val optimalAudit = FullAppStressScoring.buildResourceAudit(
            phases = optimalPhases,
            baselineRamMb = 240f,
            finalRamMb = 250f,
            javaHeapMaxMb = 256f,
            cpuCores = 8,
            displayRefreshHz = 60f,
            deviceTotalRamMb = 12_000f,
            minAvailRamMb = 6_200f
        )
        assertEquals(ResourceStatusRating.OPTIMAL, optimalAudit.cpuStatus)
        assertEquals(ResourceStatusRating.OPTIMAL, optimalAudit.gpuStatus)
        assertEquals(ResourceStatusRating.OPTIMAL, optimalAudit.ramStatus)
        assertEquals(StressPhaseId.CONSOLE_CAROUSEL, optimalAudit.heaviestCpuPhase)
        assertTrue(optimalAudit.optimizationHints.first().contains("within target budgets"))

        val heavyPhases = listOf(
            optimalPhases.first(),
            StressPhaseResult(
                phase = StressPhaseId.GAME_LIST_ART_RAIL,
                grade = StressPhaseGrade.FAIL,
                durationMs = 8_000L,
                avgFps = 45f,
                jankPercent = 18f,
                worstFrameMs = 110f,
                peakRamMb = 690f,
                ramDeltaMb = 120f,
                avgCpuPercent = 165f,
                peakCpuPercent = 240f,
                avgCpuTotalCapacityPercent = 20.6f,
                peakThreadCount = 78,
                avgGpuMs = 14.5f,
                peakGpuMs = 24.0f,
                gpuBudgetPercent = 87f,
                peakGraphicsMb = 215f,
                peakJavaHeapMb = 210f,
                peakJavaHeapPercent = 82f,
                peakNativeHeapMb = 180f,
                peakCoilCacheMb = 118f
            )
        )
        val heavyAudit = FullAppStressScoring.buildResourceAudit(
            phases = heavyPhases,
            baselineRamMb = 240f,
            finalRamMb = 520f,
            javaHeapMaxMb = 256f,
            cpuCores = 8,
            displayRefreshHz = 60f,
            deviceTotalRamMb = 12_000f,
            minAvailRamMb = 4_800f
        )
        assertEquals(ResourceStatusRating.CRITICAL, heavyAudit.cpuStatus)
        assertEquals(ResourceStatusRating.CRITICAL, heavyAudit.gpuStatus)
        assertEquals(ResourceStatusRating.CRITICAL, heavyAudit.ramStatus)
        assertEquals(StressPhaseId.GAME_LIST_ART_RAIL, heavyAudit.heaviestCpuPhase)
        assertEquals(StressPhaseId.GAME_LIST_ART_RAIL, heavyAudit.heaviestGpuPhase)
        assertEquals(StressPhaseId.GAME_LIST_ART_RAIL, heavyAudit.heaviestRamPhase)
        assertTrue(heavyAudit.optimizationHints.any { it.contains("CPU") && it.contains("Game Lists") })
        assertTrue(heavyAudit.optimizationHints.any { it.contains("GPU frame time") })
        assertTrue(heavyAudit.optimizationHints.any { it.contains("VRAM") })
        assertTrue(heavyAudit.optimizationHints.any { it.contains("Java heap") })
        assertTrue(heavyAudit.optimizationHints.any { it.contains("PSS") })
        assertTrue(heavyAudit.optimizationHints.any { it.contains("Coil") })
    }

    @Test
    fun pipelineBalanceAndGpuOffloadTelemetryAreClassifiedAndReported() {
        assertEquals(
            "Balanced",
            FullAppStressScoring.classifyPipelineBalance(avgUiDrawMs = 4.2f, avgGpuMs = 5.1f, avgSyncUploadMs = 0.8f)
        )
        assertEquals(
            "CPU UI-Bound",
            FullAppStressScoring.classifyPipelineBalance(avgUiDrawMs = 9.5f, avgGpuMs = 3.2f, avgSyncUploadMs = 0.6f)
        )
        assertEquals(
            "GPU-Bound",
            FullAppStressScoring.classifyPipelineBalance(avgUiDrawMs = 3.5f, avgGpuMs = 12.0f, avgSyncUploadMs = 0.8f)
        )
        assertEquals(
            "Upload-Bound",
            FullAppStressScoring.classifyPipelineBalance(avgUiDrawMs = 4.0f, avgGpuMs = 4.8f, avgSyncUploadMs = 3.2f)
        )

        val offloadFeatures = listOf("AGSL Backdrops", "GPU 3D Relief", "HW Bitmaps", "Cached Reflections")
        val cpuBoundPhases = listOf(
            StressPhaseResult(
                phase = StressPhaseId.CONSOLE_CAROUSEL,
                grade = StressPhaseGrade.PASS,
                durationMs = 8_000L,
                avgFps = 58f,
                jankPercent = 4f,
                worstFrameMs = 24f,
                peakRamMb = 280f,
                ramDeltaMb = 12f,
                avgGpuMs = 3.0f,
                avgSyncUploadMs = 3.0f,
                avgUiDrawMs = 9.0f,
                avgRenderThreadMs = 2.0f
            )
        )
        val audit = FullAppStressScoring.buildResourceAudit(
            phases = cpuBoundPhases,
            baselineRamMb = 260f,
            finalRamMb = 272f,
            javaHeapMaxMb = 256f,
            cpuCores = 8,
            displayRefreshHz = 60f,
            deviceTotalRamMb = 12_000f,
            minAvailRamMb = 6_000f,
            activeGpuOffloadFeatures = offloadFeatures
        )
        assertEquals(9.0f, audit.avgUiDrawMs, 0.01f)
        assertEquals(2.0f, audit.avgRenderThreadMs, 0.01f)
        assertEquals(20.0f, audit.gpuOffloadSharePercent, 0.1f)
        assertEquals("Upload-Bound", audit.bottleneckClassification)
        assertEquals(offloadFeatures, audit.activeGpuOffloadFeatures)
        assertTrue(audit.optimizationHints.any { it.contains("sync/upload") })
        assertTrue(audit.optimizationHints.any { it.contains("CPU UI-bound") })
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
            totalDurationMs = 45_000L,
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
            ),
            resourceAudit = StressResourceAudit(
                peakCpuCorePercent = 140f,
                avgGpuMs = 11.2f,
                peakGraphicsMb = 190f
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
            issues = emptyList(),
            resourceAudit = StressResourceAudit(
                peakCpuCorePercent = 98f,
                avgGpuMs = 7.7f,
                peakGraphicsMb = 145f
            )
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
        assertEquals(-42f, delta.peakCpuPercentDelta, 0.01f)
        assertEquals(-3.5f, delta.avgGpuMsDelta, 0.01f)
        assertEquals(-45f, delta.peakGraphicsMbDelta, 0.01f)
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
        assertEquals("00:45", FullAppStressScoring.formatCountdown(45_000L))
        assertEquals("01:05", FullAppStressScoring.formatCountdown(64_200L))
        assertEquals("00:00", FullAppStressScoring.formatCountdown(0L))
        assertEquals("+3.5", FullAppStressScoring.formatSignedDelta(3.5f, ""))
        assertEquals("-14MB", FullAppStressScoring.formatSignedDelta(-14.2f, "MB", decimals = 0))

        assertEquals(
            SettingsSubSectionId.DEV_MAINTENANCE_VISIBILITY,
            SettingsCategory.subSectionForRow(SettingsRow.DEV_MAINTENANCE_SUITE).id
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

    @Test
    fun gcLeakAuditResultCleanZeroRetainedDoesNotFlagLeak() {
        val cleanResult = PerformanceTelemetryRecorder.GcLeakAuditResult(
            summaryLine = "GC complete: PSS -2.0 MB, Java -4.0 MB, retained refs: 0",
            leakWatchdogLabel = "clean (watchedRefs=5)",
            retainedCount = 0,
            hasLeakSlope = false,
            leakSuspected = false,
            pssDeltaMb = -2.0f,
            javaDeltaMb = -4.0f
        )
        assertFalse(cleanResult.leakSuspected)
        assertEquals(0, cleanResult.retainedCount)
    }

    @Test
    fun legacyDatabaseAndPreferencesAutoMigrateToArcDsNames() {
        val sandbox = Files.createTempDirectory("arcds_db_prefs_mig").toFile()
        try {
            val dbDir = File(sandbox, "databases").apply { mkdirs() }
            val filesDir = File(sandbox, "files").apply { mkdirs() }
            val fakeContext = object : ContextWrapper(null) {
                override fun getApplicationContext() = this
                override fun getDatabasePath(name: String): File = File(dbDir, name)
                override fun getFilesDir(): File = filesDir
            }

            assertEquals("arcds.db", LauncherDatabase.DATABASE_NAME)
            assertEquals("console_frontend.db", LauncherDatabase.LEGACY_DATABASE_NAME)
            assertEquals("arcds_settings", ARCDS_PREFS_STORE_NAME)
            assertEquals("launcher_settings", LEGACY_PREFS_STORE_NAME)

            val legacyDb = File(dbDir, LauncherDatabase.LEGACY_DATABASE_NAME).apply { writeText("sqlite-main") }
            val legacyWal = File(dbDir, "${LauncherDatabase.LEGACY_DATABASE_NAME}-wal").apply { writeText("sqlite-wal") }
            val legacyShm = File(dbDir, "${LauncherDatabase.LEGACY_DATABASE_NAME}-shm").apply { writeText("sqlite-shm") }

            assertTrue(LauncherDatabase.migrateLegacyDatabaseIfNeeded(fakeContext))
            assertFalse(legacyDb.exists())
            assertFalse(legacyWal.exists())
            assertFalse(legacyShm.exists())
            assertEquals("sqlite-main", File(dbDir, LauncherDatabase.DATABASE_NAME).readText())
            assertEquals("sqlite-wal", File(dbDir, "${LauncherDatabase.DATABASE_NAME}-wal").readText())
            assertEquals("sqlite-shm", File(dbDir, "${LauncherDatabase.DATABASE_NAME}-shm").readText())
            assertFalse(LauncherDatabase.migrateLegacyDatabaseIfNeeded(fakeContext))

            val dsDir = File(filesDir, "datastore").apply { mkdirs() }
            val legacyPrefs = File(dsDir, "$LEGACY_PREFS_STORE_NAME.preferences_pb").apply { writeText("prefs-data") }
            assertTrue(LauncherPreferencesDataSource.migrateLegacyPreferencesIfNeeded(fakeContext))
            assertFalse(legacyPrefs.exists())
            assertEquals("prefs-data", File(dsDir, "$ARCDS_PREFS_STORE_NAME.preferences_pb").readText())
            assertFalse(LauncherPreferencesDataSource.migrateLegacyPreferencesIfNeeded(fakeContext))
        } finally {
            sandbox.deleteRecursively()
        }
    }

    @Test
    fun effectiveFpsAccountsForIdlePacingAndRealJank() {
        assertEquals(
            0f,
            PerformanceTelemetryRecorder.computeEffectiveFps(
                refreshHz = 60f,
                measuredFrames = 0,
                missedVsyncSlots = 0,
                sampleWindowMs = 1_000L
            ),
            0.01f
        )
        assertEquals(
            60f,
            PerformanceTelemetryRecorder.computeEffectiveFps(
                refreshHz = 60f,
                measuredFrames = 2,
                missedVsyncSlots = 0,
                sampleWindowMs = 1_000L
            ),
            0.01f
        )
        assertEquals(
            60f,
            PerformanceTelemetryRecorder.computeEffectiveFps(
                refreshHz = 60f,
                measuredFrames = 30,
                missedVsyncSlots = 0,
                sampleWindowMs = 1_000L
            ),
            0.01f
        )
        assertEquals(
            58f,
            PerformanceTelemetryRecorder.computeEffectiveFps(
                refreshHz = 60f,
                measuredFrames = 58,
                missedVsyncSlots = 1,
                sampleWindowMs = 1_000L
            ),
            0.5f
        )
        assertEquals(
            20f,
            PerformanceTelemetryRecorder.computeEffectiveFps(
                refreshHz = 60f,
                measuredFrames = 20,
                missedVsyncSlots = 40,
                sampleWindowMs = 1_000L
            ),
            0.5f
        )
    }
}
