package com.kvn92.arcds

import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.DeveloperBreadcrumb
import com.kvn92.arcds.data.model.DeveloperBreadcrumbRing
import com.kvn92.arcds.data.model.DeveloperLogCategoryClassifier
import com.kvn92.arcds.data.model.DeveloperLogEntry
import com.kvn92.arcds.data.model.DeveloperLogFilterCategory
import com.kvn92.arcds.data.model.DeveloperLogFormatter
import com.kvn92.arcds.data.model.DeveloperLogSeverity
import com.kvn92.arcds.data.model.FrameStageBreakdown
import com.kvn92.arcds.data.model.MemoryLeakSlopeDetector
import com.kvn92.arcds.data.model.PerformanceHealthStatus
import com.kvn92.arcds.data.model.PerformanceSample
import com.kvn92.arcds.data.model.PerformanceTelemetrySnapshot
import com.kvn92.arcds.data.model.PerformanceThresholds
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsRow
import com.kvn92.arcds.viewmodel.SettingsSubSectionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeveloperSpikeProfilerTest {

    private fun baseSample(
        totalPssMb: Float = 160f,
        javaHeapUsedMb: Float = 60f,
        javaHeapMaxMb: Float = 256f,
        nativeHeapMb: Float = 40f,
        graphicsMemoryMb: Float = 55f,
        cpuCoreUsagePercent: Float = 18f,
        powerDrawWatts: Float = 1.4f,
        batteryTempC: Float = 32f,
        drainRatePctPerHr: Float = 6f,
        isCharging: Boolean = false,
        thermalStatusCode: Int = 0,
        thermalStatusLabel: String = "THERMAL_STATUS_NONE",
        maxFrameMs: Float = 14f,
        worstFrameBreakdown: FrameStageBreakdown? = null
    ): PerformanceSample = PerformanceSample(
        timestampEpochMs = 1_700_000_000_000L,
        formattedTime = "12:00:00",
        activeContext = "hub=LIBRARY",
        javaHeapUsedMb = javaHeapUsedMb,
        javaHeapMaxMb = javaHeapMaxMb,
        javaHeapPercent = (javaHeapUsedMb / javaHeapMaxMb) * 100f,
        nativeHeapMb = nativeHeapMb,
        totalPssMb = totalPssMb,
        graphicsMemoryMb = graphicsMemoryMb,
        coilMemCacheMb = 18f,
        coilMemCacheMaxMb = 64f,
        deviceAvailRamMb = 4096f,
        deviceTotalRamMb = 8192f,
        isLowMemory = false,
        cpuCoreUsagePercent = cpuCoreUsagePercent,
        cpuTotalCapacityPercent = cpuCoreUsagePercent / 8f,
        cpuCores = 8,
        activeThreadCount = 42,
        displayRefreshHz = 60f,
        frameBudgetMs = 16.67f,
        measuredFrames = 60,
        avgFrameMs = 8.4f,
        p95FrameMs = 12.1f,
        maxFrameMs = maxFrameMs,
        avgGpuMs = 3.2f,
        avgSyncUploadMs = 1.1f,
        jankyFrames = 1,
        jankPercent = 1.7f,
        estimatedFps = 60f,
        worstFrameBreakdown = worstFrameBreakdown,
        batteryCurrentMa = powerDrawWatts * 1000f / 3.9f,
        batteryVoltageMv = 3900,
        powerDrawWatts = powerDrawWatts,
        batteryTempC = batteryTempC,
        batteryLevelPct = 78,
        drainRatePctPerHr = drainRatePctPerHr,
        isCharging = isCharging,
        thermalStatusCode = thermalStatusCode,
        thermalStatusLabel = thermalStatusLabel
    )

    @Test
    fun allDeveloperModeTogglesDefaultToFalse() {
        val prefs = LauncherPreferences()
        assertFalse(prefs.developerSpikeProfilerEnabled)
        assertFalse(prefs.developerTraceInputEnabled)
        assertFalse(prefs.developerTraceLaunchEnabled)
        assertFalse(prefs.developerTraceNetworkMediaEnabled)
        assertFalse(prefs.developerTraceDualScreenEnabled)
        assertFalse(prefs.developerTraceVideoEnabled)
        assertFalse(prefs.developerOverlayHudEnabled)
        assertFalse(prefs.developerOverlayInputFocusEnabled)
        assertFalse(prefs.developerOverlayArtworkInfoEnabled)
        assertFalse(prefs.developerOverlayDisplayFocusEnabled)
    }

    @Test
    fun frameStageBreakdownIdentifiesDominantStageAndFormatsTechnically() {
        val breakdown = FrameStageBreakdown(
            totalMs = 124.5f,
            deadlineMs = 16.7f,
            inputMs = 1.2f,
            animMs = 2.0f,
            layoutMeasureMs = 9.4f,
            drawMs = 11.3f,
            syncMs = 46.8f,
            commandIssueMs = 8.1f,
            swapBuffersMs = 3.0f,
            gpuMs = 39.2f
        )
        assertEquals("SYNC_DURATION", breakdown.dominantStage)
        val formatted = breakdown.formatTechnical()
        assertTrue(formatted.contains("dominant=SYNC_DURATION"))
        assertTrue(formatted.contains("total=124.5ms"))
        assertTrue(formatted.contains("sync=46.8"))
        assertTrue(formatted.contains("gpu=39.2"))
    }

    @Test
    fun evaluateDeltaSpikesDetectsCpuRamVramPowerAndThermalTransitions() {
        val prev = baseSample(
            cpuCoreUsagePercent = 20f,
            totalPssMb = 160f,
            graphicsMemoryMb = 50f,
            powerDrawWatts = 1.5f,
            thermalStatusCode = 0,
            thermalStatusLabel = "THERMAL_STATUS_NONE"
        )
        val curr = baseSample(
            cpuCoreUsagePercent = 148f,
            totalPssMb = 225f,
            graphicsMemoryMb = 92f,
            powerDrawWatts = 4.8f,
            batteryTempC = 43.2f,
            thermalStatusCode = 3,
            thermalStatusLabel = "THERMAL_STATUS_SEVERE"
        )

        val spikes = PerformanceThresholds.evaluateDeltaSpikes(prev, curr)
        val buckets = spikes.map { it.bucket }.toSet()
        assertTrue("cpu" in buckets)
        assertTrue("ram" in buckets)
        assertTrue("gpu_mem" in buckets)
        assertTrue("power" in buckets)
        assertTrue("thermal" in buckets)

        val powerSpike = spikes.first { it.bucket == "power" }
        assertEquals("Spike:Power", powerSpike.source)
        assertTrue(powerSpike.isCritical)
        assertTrue(powerSpike.technicalSummary.contains("POWER_SURGE_DELTA"))
    }

    @Test
    fun evaluateFlagsPowerAndThermalOnlyWhenUnpluggedOrHot() {
        val unpluggedHighPower = baseSample(
            powerDrawWatts = 5.1f,
            drainRatePctPerHr = 24f,
            batteryTempC = 45.5f,
            thermalStatusCode = 3,
            thermalStatusLabel = "THERMAL_STATUS_SEVERE",
            isCharging = false
        )
        val (status, warnings) = PerformanceThresholds.evaluate(unpluggedHighPower)
        assertEquals(PerformanceHealthStatus.HIGH, status)
        assertTrue(warnings.any { it.startsWith("POWER_DRAW_HIGH") })
        assertTrue(warnings.any { it.startsWith("BATTERY_DRAIN_FAST") })
        assertTrue(warnings.any { it.startsWith("BATTERY_TEMP_HIGH") })
        assertTrue(warnings.any { it.startsWith("THERMAL_THROTTLE") })

        val chargingNormalTemp = baseSample(
            powerDrawWatts = 8.0f,
            drainRatePctPerHr = 25f,
            batteryTempC = 34f,
            isCharging = true
        )
        val (chargingStatus, chargingWarnings) = PerformanceThresholds.evaluate(chargingNormalTemp)
        assertEquals(PerformanceHealthStatus.OPTIMAL, chargingStatus)
        assertTrue(chargingWarnings.isEmpty())
    }

    @Test
    fun memoryLeakSlopeDetectorFlagsMonotonicGrowthAndIgnoresFluctuations() {
        // Newest-first monotonic growth across 5 samples: 150 -> 165 -> 182 -> 198 -> 218 (+68 MB PSS)
        val leakingNewestFirst = listOf(
            baseSample(totalPssMb = 218f),
            baseSample(totalPssMb = 198f),
            baseSample(totalPssMb = 182f),
            baseSample(totalPssMb = 165f),
            baseSample(totalPssMb = 150f)
        )
        val signal = MemoryLeakSlopeDetector.detect(leakingNewestFirst)
        assertNotNull(signal)
        assertEquals("totalPssMb", signal!!.metricName)
        assertTrue(signal.deltaMb >= 67.9f)
        assertTrue(signal.formatTechnical().contains("LEAK_SLOPE"))

        // Fluctuating memory (GC reclaimed in middle) should NOT trigger false leak
        val fluctuatingNewestFirst = listOf(
            baseSample(totalPssMb = 210f),
            baseSample(totalPssMb = 170f),
            baseSample(totalPssMb = 195f),
            baseSample(totalPssMb = 160f),
            baseSample(totalPssMb = 150f)
        )
        assertNull(MemoryLeakSlopeDetector.detect(fluctuatingNewestFirst))
    }

    @Test
    fun breadcrumbRingEnforcesCapacityOrderAndSecretRedaction() {
        val ring = DeveloperBreadcrumbRing(capacity = 3)
        ring.record(1L, "00:00:01", "NET", "Bearer super_secret_token_123")
        ring.record(2L, "00:00:02", "INPUT", "key=DPAD_DOWN")
        ring.record(3L, "00:00:03", "DISPLAY", "mode=DUAL_ACTIVITY")
        ring.record(4L, "00:00:04", "LAUNCH", "https://user:pass123@romm.local/api")

        val snap = ring.snapshot()
        assertEquals(3, snap.size)
        assertEquals("INPUT", snap[0].category)
        assertEquals("DISPLAY", snap[1].category)
        assertEquals("LAUNCH", snap[2].category)
        assertFalse(snap[2].detail.contains("pass123"))
        assertTrue(snap[2].detail.contains("[REDACTED]"))
    }

    @Test
    fun categoryClassifierMatchesAllSevenDiagnosticFilterCategories() {
        fun entry(source: String, summary: String, sev: DeveloperLogSeverity = DeveloperLogSeverity.WARNING) =
            DeveloperLogEntry(
                id = "id-$source",
                timestampEpochMs = 1L,
                formattedTime = "12:00:00",
                severity = sev,
                source = source,
                summary = summary,
                details = "",
                appVersion = "v1",
                deviceInfo = "test"
            )

        val crashEntry = entry("ProcessExit", "APP_EXIT reason=LOW_MEMORY", DeveloperLogSeverity.CRASH)
        val cpuEntry = entry("Spike:CPU", "CPU_BURST_DELTA prev=20% curr=140%")
        val gpuEntry = entry("Spike:GPU", "FRAME_HITCH dominant=GPU_DURATION total=118.0ms")
        val leakEntry = entry("MemoryLeak", "LEAK_SLOPE metric=totalPssMb delta=+62.0MB")
        val powerEntry = entry("Spike:Power", "POWER_SURGE_DELTA curr=4.90W")
        val traceEntry = entry("Trace:Video", "VIDEO event=FIRST_FRAME prepareMs=120", DeveloperLogSeverity.INFO)

        assertTrue(DeveloperLogCategoryClassifier.matches(crashEntry, DeveloperLogFilterCategory.CRASH))
        assertTrue(DeveloperLogCategoryClassifier.matches(cpuEntry, DeveloperLogFilterCategory.CPU))
        assertTrue(DeveloperLogCategoryClassifier.matches(gpuEntry, DeveloperLogFilterCategory.GPU))
        assertTrue(DeveloperLogCategoryClassifier.matches(leakEntry, DeveloperLogFilterCategory.RAM_LEAK))
        assertTrue(DeveloperLogCategoryClassifier.matches(powerEntry, DeveloperLogFilterCategory.POWER))
        assertTrue(DeveloperLogCategoryClassifier.matches(traceEntry, DeveloperLogFilterCategory.TRACES))

        assertFalse(DeveloperLogCategoryClassifier.matches(traceEntry, DeveloperLogFilterCategory.CRASH))
        assertFalse(DeveloperLogCategoryClassifier.matches(powerEntry, DeveloperLogFilterCategory.CPU))
        assertTrue(DeveloperLogCategoryClassifier.matches(traceEntry, DeveloperLogFilterCategory.ALL))
    }

    @Test
    fun fullDiagnosticBundleIncludesAllSectionsAndRedactsSecrets() {
        val sample = baseSample(powerDrawWatts = 3.9f, batteryTempC = 42.1f)
        val snapshot = PerformanceTelemetrySnapshot(
            latest = sample,
            history = listOf(sample),
            peakTotalPssMb = 160f,
            peakPowerDrawWatts = 3.9f,
            peakBatteryTempC = 42.1f,
            profilerActive = true
        )
        val bundle = DeveloperLogFormatter.formatFullDiagnosticBundle(
            appVersion = "0.1.0-alpha.43",
            deviceInfo = "AYN Thor (API 34)",
            logPathDisplay = "Android/data/logs",
            activeFlagsSummary = "spikeProfiler=true traceInput=true",
            preferencesSummary = "rommToken=rmm_secret999 api_key=abc12345",
            breadcrumbs = listOf(DeveloperBreadcrumb(1L, "12:00:00", "INPUT", "key=A")),
            performanceSnapshot = snapshot,
            entries = emptyList()
        )
        assertTrue(bundle.contains("# ArcDS Full Diagnostic Bundle"))
        assertTrue(bundle.contains("## Active Developer Flags"))
        assertTrue(bundle.contains("## Redacted Launcher Configuration"))
        assertTrue(bundle.contains("## Recent Breadcrumb Trail"))
        assertTrue(bundle.contains("## Power & Thermal"))
        assertFalse(bundle.contains("rmm_secret999"))
        assertFalse(bundle.contains("abc12345"))
        assertTrue(bundle.contains("rmm_[REDACTED]"))
    }

    @Test
    fun developerSettingsCategoryExposesCondensedEightRowsAndGroupedDiagnosticSheets() {
        assertEquals(
            SettingsSubSectionId.DEV_DIAGNOSTICS_SIMULATION,
            SettingsCategory.subSectionForRow(SettingsRow.DEVELOPER_VIEW_LOGS).id
        )
        val allDevRows = SettingsCategory.DEVELOPER.visibleSections(
            hasRemovableSdCard = true,
            hasDualScreen = true
        ).flatMap { it.rows }

        val expectedRows = listOf(
            SettingsRow.DEVELOPER_VIEW_LOGS,
            SettingsRow.DEV_SPIKE_PROFILER,
            SettingsRow.DEV_DUAL_SCREEN_SIMULATOR,
            SettingsRow.DEVELOPER_SHOW_ALL_CONSOLES,
            SettingsRow.DEV_SUBSYSTEM_TRACERS,
            SettingsRow.DEV_DEBUG_OVERLAYS,
            SettingsRow.DEV_MAINTENANCE_SUITE,
            SettingsRow.DEV_HIDE_OPTIONS
        )
        assertEquals(expectedRows, allDevRows)

        val baseState = com.kvn92.arcds.viewmodel.SettingsUiState()
        assertEquals(
            5,
            com.kvn92.arcds.viewmodel.SettingsPresentationBuilder.buildDeveloperSheetItems(
                com.kvn92.arcds.viewmodel.DeveloperGroupSheet.SUBSYSTEM_TRACERS,
                baseState
            ).size
        )
        assertEquals(
            4,
            com.kvn92.arcds.viewmodel.SettingsPresentationBuilder.buildDeveloperSheetItems(
                com.kvn92.arcds.viewmodel.DeveloperGroupSheet.DEBUG_OVERLAYS,
                baseState
            ).size
        )
        assertEquals(
            5,
            com.kvn92.arcds.viewmodel.SettingsPresentationBuilder.buildDeveloperSheetItems(
                com.kvn92.arcds.viewmodel.DeveloperGroupSheet.MAINTENANCE_SUITE,
                baseState
            ).size
        )
    }

    @Suppress("DEPRECATION")
    @Test
    fun memoryTrimPolicyHandlesForegroundRunningLowPressureAndBackgroundLevels() {
        // Foreground running pressure constants (5, 10, 15) are numerically below TRIM_MEMORY_UI_HIDDEN (20)
        assertTrue(com.kvn92.arcds.core.di.MemoryTrimPolicy.shouldTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE))
        assertFalse(com.kvn92.arcds.core.di.MemoryTrimPolicy.isAggressiveTrim(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE))

        assertTrue(com.kvn92.arcds.core.di.MemoryTrimPolicy.shouldTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW))
        assertTrue(com.kvn92.arcds.core.di.MemoryTrimPolicy.isAggressiveTrim(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW))

        assertTrue(com.kvn92.arcds.core.di.MemoryTrimPolicy.shouldTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL))
        assertTrue(com.kvn92.arcds.core.di.MemoryTrimPolicy.isAggressiveTrim(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL))

        assertTrue(com.kvn92.arcds.core.di.MemoryTrimPolicy.shouldTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN))
        assertFalse(com.kvn92.arcds.core.di.MemoryTrimPolicy.isAggressiveTrim(android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN))

        assertTrue(com.kvn92.arcds.core.di.MemoryTrimPolicy.shouldTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE))
        assertTrue(com.kvn92.arcds.core.di.MemoryTrimPolicy.isAggressiveTrim(android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE))

        assertFalse(com.kvn92.arcds.core.di.MemoryTrimPolicy.shouldTrimMemory(0))
    }

    @Test
    fun pssThresholdsScaleByDeviceRamTierWhilePreservingBudgetLimits() {
        // 16 GB dual-screen flagship (e.g. AYN Thor 15,255 MB): ~412.6 MB idle baseline is OPTIMAL
        val highRamIdle = baseSample(totalPssMb = 412.6f).copy(deviceTotalRamMb = 15_255f)
        val (highRamStatus, highRamWarnings) = PerformanceThresholds.evaluate(highRamIdle)
        assertEquals(PerformanceHealthStatus.OPTIMAL, highRamStatus)
        assertTrue(highRamWarnings.isEmpty())

        // 16 GB flagship above 490 MB triggers RAM_PSS_ELEVATED
        val highRamElevated = baseSample(totalPssMb = 505f).copy(deviceTotalRamMb = 15_255f)
        val (highRamElevStatus, highRamElevWarnings) = PerformanceThresholds.evaluate(highRamElevated)
        assertEquals(PerformanceHealthStatus.ELEVATED, highRamElevStatus)
        assertTrue(highRamElevWarnings.any { it.startsWith("RAM_PSS_ELEVATED") })

        // <= 8 GB handhelds preserve strict 380 / 520 MB thresholds
        val stdWarn = baseSample(totalPssMb = 385f).copy(deviceTotalRamMb = 8_192f)
        val (stdWarnStatus, _) = PerformanceThresholds.evaluate(stdWarn)
        assertEquals(PerformanceHealthStatus.ELEVATED, stdWarnStatus)

        val budgetHigh = baseSample(totalPssMb = 525f).copy(deviceTotalRamMb = 4_096f)
        val (budgetHighStatus, budgetHighWarnings) = PerformanceThresholds.evaluate(budgetHigh)
        assertEquals(PerformanceHealthStatus.HIGH, budgetHighStatus)
        assertTrue(budgetHighWarnings.any { it.startsWith("RAM_PSS_HIGH") })
    }

    @Test
    fun powerThresholdsAutoScaleForDualDisplayHandheldsWithoutTriggeringSingleScreenAlerts() {
        // 3.6W and 4.3W on a dual-OLED handheld (activeDisplayCount = 2) are OPTIMAL
        val dualNormal = baseSample(powerDrawWatts = 4.3f, isCharging = false).copy(activeDisplayCount = 2)
        val (dualOkStatus, dualOkWarnings) = PerformanceThresholds.evaluate(dualNormal)
        assertEquals(PerformanceHealthStatus.OPTIMAL, dualOkStatus)
        assertTrue(dualOkWarnings.isEmpty())

        // Dual-display above 4.8W triggers ELEVATED, above 6.0W triggers HIGH
        val dualElevated = baseSample(powerDrawWatts = 4.95f, isCharging = false).copy(activeDisplayCount = 2)
        val (dualElevStatus, dualElevWarnings) = PerformanceThresholds.evaluate(dualElevated)
        assertEquals(PerformanceHealthStatus.ELEVATED, dualElevStatus)
        assertTrue(dualElevWarnings.any { it.startsWith("POWER_DRAW_ELEVATED") && it.contains("displays=2") })

        val dualHigh = baseSample(powerDrawWatts = 6.1f, isCharging = false).copy(activeDisplayCount = 2)
        val (dualHighStatus, dualHighWarnings) = PerformanceThresholds.evaluate(dualHigh)
        assertEquals(PerformanceHealthStatus.HIGH, dualHighStatus)
        assertTrue(dualHighWarnings.any { it.startsWith("POWER_DRAW_HIGH") && it.contains("displays=2") })

        // Single display keeps strict 3.5W / 4.5W thresholds
        val singleElevated = baseSample(powerDrawWatts = 3.65f, isCharging = false).copy(activeDisplayCount = 1)
        val (singleElevStatus, singleElevWarnings) = PerformanceThresholds.evaluate(singleElevated)
        assertEquals(PerformanceHealthStatus.ELEVATED, singleElevStatus)
        assertTrue(singleElevWarnings.any { it.startsWith("POWER_DRAW_ELEVATED") && it.contains("displays=1") })
    }

    @Test
    fun memoryLeakSlopeDetectorIgnoresArtYoungGenRampsBelow45PercentHeap() {
        // Java heap climbing +42 MB (from 42 MB to 84 MB out of 256 MB -> 32.8% < 45%)
        val lowHeapSawtooth = listOf(
            baseSample(javaHeapUsedMb = 84f, javaHeapMaxMb = 256f, totalPssMb = 180f),
            baseSample(javaHeapUsedMb = 74f, javaHeapMaxMb = 256f, totalPssMb = 178f),
            baseSample(javaHeapUsedMb = 63f, javaHeapMaxMb = 256f, totalPssMb = 177f),
            baseSample(javaHeapUsedMb = 52f, javaHeapMaxMb = 256f, totalPssMb = 176f),
            baseSample(javaHeapUsedMb = 42f, javaHeapMaxMb = 256f, totalPssMb = 175f)
        )
        assertNull(MemoryLeakSlopeDetector.detect(lowHeapSawtooth))

        // Java heap climbing +42 MB while at >= 45% utilization (130 -> 172 MB / 256 = 67%) flags leak
        val highHeapLeak = listOf(
            baseSample(javaHeapUsedMb = 172f, javaHeapMaxMb = 256f, totalPssMb = 190f),
            baseSample(javaHeapUsedMb = 161f, javaHeapMaxMb = 256f, totalPssMb = 188f),
            baseSample(javaHeapUsedMb = 150f, javaHeapMaxMb = 256f, totalPssMb = 186f),
            baseSample(javaHeapUsedMb = 140f, javaHeapMaxMb = 256f, totalPssMb = 184f),
            baseSample(javaHeapUsedMb = 130f, javaHeapMaxMb = 256f, totalPssMb = 182f)
        )
        val signal = MemoryLeakSlopeDetector.detect(highHeapLeak)
        assertNotNull(signal)
        assertEquals("javaHeapUsedMb", signal?.metricName)
    }

    @Test
    fun p95FrameSpikeRequiresSustainedJankOrExtremeTailSpike() {
        // Isolated 1-2 frame blip: p95 = 31ms (>1.8x 16.67ms) but jankPercent = 1.5% (<4%) -> OPTIMAL
        val isolatedBlip = baseSample().copy(
            measuredFrames = 60,
            jankyFrames = 1,
            jankPercent = 1.5f,
            p95FrameMs = 31f,
            maxFrameMs = 32f
        )
        val (blipStatus, blipWarnings) = PerformanceThresholds.evaluate(isolatedBlip)
        assertEquals(PerformanceHealthStatus.OPTIMAL, blipStatus)
        assertTrue(blipWarnings.isEmpty())

        // Sustained tail jank (jank >= 4.0% and p95 > 1.8x) -> ELEVATED P95_FRAME_SPIKE
        val sustainedTail = baseSample().copy(
            measuredFrames = 60,
            jankyFrames = 3,
            jankPercent = 5.0f,
            p95FrameMs = 31f,
            maxFrameMs = 35f
        )
        val (tailStatus, tailWarnings) = PerformanceThresholds.evaluate(sustainedTail)
        assertEquals(PerformanceHealthStatus.ELEVATED, tailStatus)
        assertTrue(tailWarnings.any { it.startsWith("P95_FRAME_SPIKE") })
    }
}
