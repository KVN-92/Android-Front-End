package com.kvn92.arcds.core.system

import android.content.Context
import android.os.SystemClock
import android.view.KeyEvent
import com.kvn92.arcds.core.display.DualScreenEngine
import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.input.ControllerInputRouter
import com.kvn92.arcds.data.local.LauncherDatabase
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.ArtworkDecodeOffender
import com.kvn92.arcds.data.model.CpuThreadUsage
import com.kvn92.arcds.data.model.FullAppStressReport
import com.kvn92.arcds.data.model.FullAppStressScoring
import com.kvn92.arcds.data.model.FullAppStressStatus
import com.kvn92.arcds.data.model.FullAppStressUiState
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.LibraryViewMode
import com.kvn92.arcds.data.model.NativeRamBreakdown
import com.kvn92.arcds.data.model.PerformanceSample
import com.kvn92.arcds.data.model.RecompositionHotspot
import com.kvn92.arcds.data.model.StressPhaseGrade
import com.kvn92.arcds.data.model.StressPhaseId
import com.kvn92.arcds.data.model.StressPhaseResult
import com.kvn92.arcds.data.model.StressRecordedIssue
import com.kvn92.arcds.data.model.StressTestSafetyGuard
import com.kvn92.arcds.data.model.StressTestTarget
import com.kvn92.arcds.viewmodel.AppsViewModel
import com.kvn92.arcds.viewmodel.CompanionViewModel
import com.kvn92.arcds.viewmodel.ConsoleKeyboardController
import com.kvn92.arcds.viewmodel.DownloadsViewModel
import com.kvn92.arcds.viewmodel.LauncherSessionCoordinator
import com.kvn92.arcds.viewmodel.LibraryViewModel
import com.kvn92.arcds.viewmodel.RetroAchievementsViewModel
import com.kvn92.arcds.viewmodel.RommViewModel
import com.kvn92.arcds.viewmodel.SettingsCategory
import com.kvn92.arcds.viewmodel.SettingsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/**
 * Live Surgical Stress Test & 5-Layer Pinpoint Profiler orchestrator.
 *
 * Locks out 100% of user input across Screen 1 & Screen 2 (only Hold B 1.5s can abort),
 * runs zero-I/O in-memory profiling across frame stages (Screen 1 & Screen 2), per-thread
 * `/proc/self/task` CPU deltas, `/proc/self/smaps` native RAM buckets, Coil artwork decode
 * offenders, and R8-safe Compose recomposition counters, and saves every run into a dedicated
 * dated & timed folder under `/ArcDS/logs/stress_test_YYYY-MM-DD_HH-mm-ss[_probe]/`.
 */
class FullAppStressTestRunner(
    private val appContext: Context,
    private val appScope: CoroutineScope,
    private val sessionCoordinator: LauncherSessionCoordinator,
    private val inputRouter: ControllerInputRouter,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val database: LauncherDatabase,
    private val dualScreenEngine: DualScreenEngine,
    private val performanceTelemetryRecorder: PerformanceTelemetryRecorder,
    private val developerLogRecorder: DeveloperLogRecorder,
    private val developerTelemetryHub: DeveloperTelemetryHub,
    private val consoleKeyboardController: ConsoleKeyboardController,
    private val libraryViewModelProvider: () -> LibraryViewModel,
    private val rommViewModelProvider: () -> RommViewModel,
    private val retroAchievementsViewModelProvider: () -> RetroAchievementsViewModel,
    private val downloadsViewModelProvider: () -> DownloadsViewModel,
    private val appsViewModelProvider: () -> AppsViewModel,
    private val companionViewModelProvider: () -> CompanionViewModel,
    private val settingsViewModelProvider: () -> SettingsViewModel,
    private val simulateLowMemoryTrimAction: suspend () -> String,
    private val clearCoilRamCacheAction: suspend () -> String,
    private val runForceGcAndLeakCheckAction: suspend () -> String,
    private val exportDiagnosticBundleAction: suspend () -> Result<String>,
    private val exportDiagnosticBundleToFileAction: suspend (File, String) -> Result<String> = { _, _ ->
        exportDiagnosticBundleAction()
    }
) {
    private val privateLogsDir = File(appContext.filesDir, AppStorageLayout.SUBDIR_LOGS)
    private val lastRunFile = File(privateLogsDir, LAST_RUN_FILE_NAME)

    private val _uiState = MutableStateFlow(FullAppStressUiState())
    val uiState: StateFlow<FullAppStressUiState> = _uiState.asStateFlow()

    private val _scorecardScrollEvents = MutableSharedFlow<Int>(extraBufferCapacity = 16)
    val scorecardScrollEvents: SharedFlow<Int> = _scorecardScrollEvents.asSharedFlow()

    private val _scorecardTabIndex = MutableStateFlow(0)
    val scorecardTabIndex: StateFlow<Int> = _scorecardTabIndex.asStateFlow()

    val isRunning: Boolean
        get() = _uiState.value.isRunning

    val isScorecardOpen: Boolean
        get() = _uiState.value.showScorecardModal

    fun emitScorecardScroll(delta: Int) {
        _scorecardScrollEvents.tryEmit(delta)
    }

    fun selectScorecardTab(index: Int) {
        _scorecardTabIndex.value = index.coerceIn(0, 1)
    }

    fun toggleScorecardTab() {
        _scorecardTabIndex.value = if (_scorecardTabIndex.value == 0) 1 else 0
    }

    fun selectTarget(target: StressTestTarget) {
        if (isRunning) return
        _uiState.update {
            it.copy(
                selectedTarget = target,
                totalTargetMs = StressPhaseId.targetDurationFor(target)
            )
        }
    }

    fun cycleTarget(forward: Boolean = true) {
        selectTarget(StressTestTarget.next(_uiState.value.selectedTarget, forward))
    }

    fun retestWorstPhase() {
        if (isRunning) return
        val report = _uiState.value.latestReport
        val worstPhase = report?.let { FullAppStressScoring.findWorstEvaluatedPhase(it.phases) }
        val target = worstPhase?.let { StressTestTarget.probeForPhase(it) } ?: StressTestTarget.FULL_SUITE
        dismissScorecard()
        start(target)
    }

    fun openDiagnosticsFromScorecard() {
        dismissScorecard()
        appScope.launch(Dispatchers.Main.immediate) {
            sessionCoordinator.selectHub(LauncherHub.SETTINGS)
            settingsViewModelProvider().openDeveloperDiagnosticsModal()
        }
    }

    private var activeRunJob: Job? = null
    private var hudTickerJob: Job? = null
    private var holdAbortJob: Job? = null

    @Volatile
    private var abortReasonRequested: String? = null

    private data class SavedDeveloperToggles(
        val spikeProfiler: Boolean,
        val traceInput: Boolean,
        val traceLaunch: Boolean,
        val traceNetworkMedia: Boolean,
        val traceDualScreen: Boolean,
        val traceVideo: Boolean
    )

    fun start(target: StressTestTarget = _uiState.value.selectedTarget) {
        if (activeRunJob?.isActive == true) {
            sessionCoordinator.postMessage("Stress Test is already running.")
            return
        }
        abortReasonRequested = null
        holdAbortJob?.cancel()
        holdAbortJob = null
        inputRouter.cancelAxisRepeat()
        _scorecardTabIndex.value = 0
        activeRunJob = appScope.launch(Dispatchers.Default) {
            executeSuite(target)
        }
    }

    /**
     * Returns true for the sole permitted manual abort keys (`B`, `BACK`, `ESCAPE`, plus physical
     * `A` when Nintendo-style `swapFaceButtons` remaps B to A).
     */
    fun isAbortKeyCode(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_BUTTON_B ||
            keyCode == KeyEvent.KEYCODE_BACK ||
            keyCode == KeyEvent.KEYCODE_ESCAPE ||
            (inputRouter.swapFaceButtons && keyCode == KeyEvent.KEYCODE_BUTTON_A)

    fun onAbortKeyDown() {
        if (!isRunning || holdAbortJob?.isActive == true) return
        val startedAtMs = SystemClock.elapsedRealtime()
        holdAbortJob = appScope.launch {
            val holdMs = FullAppStressScoring.HOLD_ABORT_DURATION_MS
            while (isActive && isRunning) {
                val heldMs = (SystemClock.elapsedRealtime() - startedAtMs).coerceAtLeast(0L)
                val progress = FullAppStressScoring.computeHoldAbortProgress(heldMs, holdMs)
                updateHoldAbortProgress(progress)
                if (heldMs >= holdMs) {
                    abort("Aborted by user (Hold B 1.5s)")
                    return@launch
                }
                delay(25L)
            }
        }
    }

    fun onAbortKeyUp() {
        holdAbortJob?.cancel()
        holdAbortJob = null
        if (isRunning) {
            updateHoldAbortProgress(0f)
        }
    }

    fun updateHoldAbortProgress(progress: Float) {
        if (!_uiState.value.isRunning) return
        _uiState.update { it.copy(holdAbortProgress = progress.coerceIn(0f, 1f)) }
    }

    fun abort(reason: String = "Aborted by user") {
        if (!_uiState.value.isRunning) return
        if (abortReasonRequested == null) {
            abortReasonRequested = reason
        }
        holdAbortJob?.cancel()
        holdAbortJob = null
        inputRouter.cancelAxisRepeat()
        _uiState.update {
            it.copy(
                currentActionLabel = "Stopping safely...",
                holdAbortProgress = 0f
            )
        }
        activeRunJob?.cancel(CancellationException(reason))
    }

    fun dismissScorecard() {
        _scorecardTabIndex.value = 0
        _uiState.update {
            it.copy(
                showScorecardModal = false,
                exportStatusMessage = null
            )
        }
    }

    fun exportDiagnosticBundleFromScorecard() {
        appScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(exportStatusMessage = "Exporting diagnostic bundle...") }
            val result = exportDiagnosticBundleAction()
            val message = result.fold(
                onSuccess = { path -> "Bundle exported: $path" },
                onFailure = { err -> err.message ?: "Export failed" }
            )
            _uiState.update { it.copy(exportStatusMessage = message) }
            sessionCoordinator.postMessage(message)
        }
    }

    private class DeviceTelemetryTracker {
        @Volatile var javaHeapMaxMb: Float = 0f
        @Volatile var deviceTotalRamMb: Float = 0f
        @Volatile var minAvailRamMb: Float = Float.MAX_VALUE
        @Volatile var cpuCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        @Volatile var displayRefreshHz: Float = 60f

        fun observe(sample: PerformanceSample?) {
            if (sample == null) return
            if (sample.javaHeapMaxMb > javaHeapMaxMb) javaHeapMaxMb = sample.javaHeapMaxMb
            if (sample.deviceTotalRamMb > deviceTotalRamMb) deviceTotalRamMb = sample.deviceTotalRamMb
            if (sample.deviceAvailRamMb > 0f && sample.deviceAvailRamMb < minAvailRamMb) {
                minAvailRamMb = sample.deviceAvailRamMb
            }
            if (sample.cpuCores > cpuCores) cpuCores = sample.cpuCores
            if (sample.displayRefreshHz.isFinite() && sample.displayRefreshHz >= 30f) {
                displayRefreshHz = sample.displayRefreshHz
            }
        }

        fun resolvedMinAvailRamMb(): Float =
            if (minAvailRamMb == Float.MAX_VALUE) 0f else minAvailRamMb
    }

    private fun shouldRunPhase(target: StressTestTarget, phase: StressPhaseId): Boolean = when (target) {
        StressTestTarget.FULL_SUITE -> true
        StressTestTarget.PROBE_IDLE_BASELINE -> phase == StressPhaseId.PREFLIGHT || phase == StressPhaseId.IDLE_BASELINE
        StressTestTarget.PROBE_CAROUSEL -> phase == StressPhaseId.PREFLIGHT || phase == StressPhaseId.CONSOLE_CAROUSEL
        StressTestTarget.PROBE_GAME_LISTS -> phase == StressPhaseId.PREFLIGHT || phase == StressPhaseId.GAME_LIST_ART_RAIL
        StressTestTarget.PROBE_APP_DRAWER -> phase == StressPhaseId.PREFLIGHT || phase == StressPhaseId.APP_DRAWER
        StressTestTarget.PROBE_SCREEN_2 -> phase == StressPhaseId.PREFLIGHT || phase == StressPhaseId.DUAL_SCREEN_COMPANION
    }

    private suspend fun executeSuite(target: StressTestTarget = StressTestTarget.FULL_SUITE) {
        val runStartElapsedMs = SystemClock.elapsedRealtime()
        val startingHub = sessionCoordinator.activeHub.value
        val previousReport = loadPreviousReport()
        val isDualScreen = dualScreenEngine.state.value.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE
        val totalTargetDurationMs = StressPhaseId.targetDurationFor(target).coerceAtLeast(1L)

        val phaseResults = mutableListOf<StressPhaseResult>()
        val recordedIssues = mutableListOf<StressRecordedIssue>()
        val telemetryTracker = DeviceTelemetryTracker()
        var savedToggles: SavedDeveloperToggles? = null
        var savedGamesViewMode: LibraryViewMode? = null
        var baselineRamMb = 0f
        var leakCheckSummary = ""
        var leakSuspected = false
        var nativeRamPreflight: NativeRamBreakdown? = null
        var nativeRamPeak: NativeRamBreakdown? = null
        var nativeRamPostGc: NativeRamBreakdown? = null
        val clockTicksPerSec = NativeSystemProbes.readClockTicksPerSec()
        val sessionStartThreads = NativeSystemProbes.captureThreadCpuSnapshot()

        _uiState.value = FullAppStressUiState(
            status = FullAppStressStatus.RUNNING,
            selectedTarget = target,
            currentPhase = StressPhaseId.PREFLIGHT,
            currentActionLabel = "Locking safety guardrails & starting pinpoint profiler...",
            elapsedMs = 0L,
            totalTargetMs = totalTargetDurationMs,
            holdAbortProgress = 0f,
            showScorecardModal = false
        )

        hudTickerJob?.cancel()
        hudTickerJob = appScope.launch(Dispatchers.Default) {
            while (isActive) {
                val nowElapsed = SystemClock.elapsedRealtime() - runStartElapsedMs
                val snap = performanceTelemetryRecorder.snapshot.value.latest
                telemetryTracker.observe(snap)
                _uiState.update { state ->
                    if (!state.isRunning) state else state.copy(
                        elapsedMs = nowElapsed,
                        overallProgressFraction = (nowElapsed.toFloat() / totalTargetDurationMs.toFloat()).coerceIn(0f, 1f),
                        liveFps = snap?.estimatedFps ?: state.liveFps,
                        liveRamMb = snap?.totalPssMb ?: state.liveRamMb,
                        liveCpuPercent = snap?.cpuCoreUsagePercent ?: state.liveCpuPercent,
                        liveGpuMs = snap?.avgGpuMs ?: state.liveGpuMs,
                        liveGraphicsMb = snap?.graphicsMemoryMb ?: state.liveGraphicsMb,
                        recordedIssueCount = recordedIssues.size
                    )
                }
                delay(500L)
            }
        }

        try {
            StressTestSafetyGuard.activate()
            sessionCoordinator.setBackdropStressHold(true)
            // Zero-I/O mode while stress phases run so logging never causes observer-effect frame hitches
            performanceTelemetryRecorder.setDeferredDiskFlush(true)
            developerLogRecorder.setDeferredDiskFlush(true)
            PinpointTelemetry.beginSession()
            developerTelemetryHub.recordBreadcrumb("STRESS_TEST", "START_${target.name}")
            developerLogRecorder.recordInfo(
                source = "StressTest",
                summary = "FULL_APP_STRESS_START target=${target.name} dualScreen=$isDualScreen startHub=$startingHub",
                details = "targetDurationMs=$totalTargetDurationMs safetyGuard=LOCKED zeroIoMode=true"
            )

            // Phase 1: Preflight & Input Lockout (2s)
            phaseResults += runPhase(
                phase = StressPhaseId.PREFLIGHT,
                recordedIssues = recordedIssues,
                tracker = telemetryTracker,
                baselineRamMb = 0f,
                clockTicksPerSec = clockTicksPerSec
            ) { ctx ->
                ctx.setAction("Locking all touch, stick & button inputs (Hold B 1.5s only)...")
                withMain { inputRouter.cancelAxisRepeat() }
                val prefs = preferencesDataSource.preferencesFlow.first()
                savedGamesViewMode = prefs.gamesViewMode
                savedToggles = SavedDeveloperToggles(
                    spikeProfiler = prefs.developerSpikeProfilerEnabled,
                    traceInput = prefs.developerTraceInputEnabled,
                    traceLaunch = prefs.developerTraceLaunchEnabled,
                    traceNetworkMedia = prefs.developerTraceNetworkMediaEnabled,
                    traceDualScreen = prefs.developerTraceDualScreenEnabled,
                    traceVideo = prefs.developerTraceVideoEnabled
                )
                ctx.setAction("Auto-enabling Spike Profiler & Subsystem Tracers (zero-I/O)...")
                applyDeveloperToggles(
                    SavedDeveloperToggles(
                        spikeProfiler = true,
                        traceInput = true,
                        traceLaunch = true,
                        traceNetworkMedia = true,
                        traceDualScreen = true,
                        traceVideo = true
                    )
                )
                ctx.recordAction()
                ctx.setAction("Capturing baseline CPU/GPU/RAM & native smaps snapshot...")
                dismissTransientUiSafely()
                val baseSample = performanceTelemetryRecorder.captureImmediateSample()
                telemetryTracker.observe(baseSample)
                baselineRamMb = baseSample.totalPssMb
                nativeRamPreflight = withContext(Dispatchers.IO) {
                    NativeSystemProbes.captureNativeRamBreakdown("Preflight")
                }
                ctx.recordAction()
                pacePhaseToTarget(ctx, StressPhaseId.PREFLIGHT.targetDurationMs, "Input locked • baseline ${baselineRamMb.toInt()} MB")
                val wvNote = nativeRamPreflight?.webViewChromiumMb?.takeIf { it >= 50f }
                    ?.let { " • WebView ${it.toInt()} MB" } ?: ""
                "Input locked (Hold B 1.5s only); baseline ${baselineRamMb.toInt()} MB RAM$wvNote"
            }

            // Phase 2: Hands-Off Idle Baseline (6s) — exposes background/idle loop cost with zero input
            if (shouldRunPhase(target, StressPhaseId.IDLE_BASELINE)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.IDLE_BASELINE,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec
                ) { ctx ->
                    ctx.setAction("Settling on Library landing (hands-off idle check)...")
                    dismissTransientUiSafely()
                    withMain {
                        sessionCoordinator.selectHub(LauncherHub.LIBRARY)
                        val lib = libraryViewModelProvider()
                        if (lib.uiState.value.selectedConsole != null) {
                            lib.onBack()
                        }
                    }
                    delay(450L)
                    pacePhaseToTarget(ctx, StressPhaseId.IDLE_BASELINE.targetDurationMs, "Hands-off idle measurement (0 inputs)...")
                    "6s hands-off idle measurement complete (0 synthetic inputs)"
                }
            }

            // Phase 3: Brutal 3D Carousel Torture (8s)
            if (shouldRunPhase(target, StressPhaseId.CONSOLE_CAROUSEL)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.CONSOLE_CAROUSEL,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec
                ) { ctx ->
                    ctx.setAction("Entering Library 3D Console Carousel...")
                    dismissTransientUiSafely()
                    withMain {
                        sessionCoordinator.selectHub(LauncherHub.LIBRARY)
                        val lib = libraryViewModelProvider()
                        if (lib.uiState.value.selectedConsole != null) {
                            lib.onBack()
                        }
                    }
                    delay(180L)

                val consoleCount = libraryViewModelProvider().uiState.value.consoles.size
                if (consoleCount == 0) {
                    ctx.recordWarning("No consoles populated; exercised empty Library landing.")
                    pacePhaseToTarget(ctx, StressPhaseId.CONSOLE_CAROUSEL.targetDurationMs, "Empty carousel check")
                    "0 consoles present — landing stable"
                } else {
                    val forwardCmd = if (isDualScreen) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN
                    val backwardCmd = if (isDualScreen) ControllerCommand.MOVE_LEFT else ControllerCommand.MOVE_UP
                    val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.CONSOLE_CAROUSEL.targetDurationMs

                    // Wave 1: Rapid staccato taps
                    ctx.setAction("Wave 1: High-cadence staccato carousel taps...")
                    repeat(8) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_200L) return@repeat
                        sendCommand(forwardCmd, isRepeat = false)
                        ctx.recordAction()
                        delay(55L)
                    }
                    delay(140L)

                    // Wave 2: Continuous isRepeat=true multi-wrap fast-scroll torture
                    ctx.setAction("Wave 2: Full-speed multi-wrap carousel flood...")
                    val multiWrapSteps = (consoleCount + 10).coerceIn(18, 40)
                    repeat(multiWrapSteps) { idx ->
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_200L) return@repeat
                        sendCommand(forwardCmd, isRepeat = idx > 0)
                        ctx.recordAction()
                        delay(40L)
                    }
                    delay(160L)

                    // Wave 3: Instant mid-glide whiplash reversals
                    ctx.setAction("Wave 3: Instant mid-glide whiplash reversals...")
                    repeat(2) { cycle ->
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_000L) return@repeat
                        val dirA = if (cycle % 2 == 0) backwardCmd else forwardCmd
                        val dirB = if (cycle % 2 == 0) forwardCmd else backwardCmd
                        repeat(6) { idx ->
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 800L) return@repeat
                            sendCommand(dirA, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(42L)
                        }
                        repeat(6) { idx ->
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 800L) return@repeat
                            sendCommand(dirB, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(42L)
                        }
                    }

                    // Wave 4: LB/RB ±4 fast console leaps + relentless alternating bursts
                    ctx.setAction("Wave 4: LB/RB ±4 console leaps & rapid cruises...")
                    var flip = false
                    while (SystemClock.elapsedRealtime() < phaseDeadline - 350L) {
                        sendCommand(if (flip) ControllerCommand.PREV_HUB else ControllerCommand.NEXT_HUB)
                        ctx.recordAction()
                        delay(90L)
                        repeat(4) { idx ->
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 300L) return@repeat
                            sendCommand(if (flip) backwardCmd else forwardCmd, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(45L)
                        }
                        delay(100L)
                        flip = !flip
                    }
                    "$consoleCount consoles tortured (${ctx.actions} inputs, multi-wrap + reversals + LB/RB)"
                }
            }
            }

            // Phase 4: Multi-Console Lists, Bookshelf, Box Art, A–Z Rail & Options (8s)
            if (shouldRunPhase(target, StressPhaseId.GAME_LIST_ART_RAIL)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.GAME_LIST_ART_RAIL,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec
                ) { ctx ->
                    val lib = libraryViewModelProvider()
                    val populatedConsoles = lib.uiState.value.consoles
                        .filter { it.gameCount > 0 }
                        .sortedByDescending { it.gameCount }
                        .take(2)

                    if (populatedConsoles.isEmpty()) {
                        ctx.setAction("Library has no local ROMs — checking empty state...")
                        pacePhaseToTarget(ctx, StressPhaseId.GAME_LIST_ART_RAIL.targetDurationMs, "No ROMs imported (graceful skip)")
                        "No local ROMs imported — empty library state verified"
                    } else {
                        val phaseStart = SystemClock.elapsedRealtime()
                        val phaseDeadline = phaseStart + StressPhaseId.GAME_LIST_ART_RAIL.targetDurationMs
                        val perConsoleBudgetMs = (StressPhaseId.GAME_LIST_ART_RAIL.targetDurationMs / populatedConsoles.size)
                            .coerceAtLeast(3_400L)
                        val visitedLabels = mutableListOf<String>()

                        for ((cIdx, console) in populatedConsoles.withIndex()) {
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 500L) break
                            val consoleDeadline = minOf(
                                phaseDeadline - 250L,
                                SystemClock.elapsedRealtime() + perConsoleBudgetMs
                            )
                            visitedLabels += console.shortName
                            ctx.setAction("List ${cIdx + 1}/${populatedConsoles.size}: ${console.shortName} (${console.gameCount} games)...")
                            withMain { lib.openConsole(console.id) }
                            ctx.recordAction()
                            delay(200L)

                            // Rapid downward & upward scroll bursts + LB/RB page jumps
                            ctx.setAction("${console.shortName}: Rapid list scroll & artwork decode...")
                            repeat(10) { idx ->
                                if (SystemClock.elapsedRealtime() >= consoleDeadline - 1_900L) return@repeat
                                sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                                ctx.recordAction()
                                delay(45L)
                            }
                            repeat(6) { idx ->
                                if (SystemClock.elapsedRealtime() >= consoleDeadline - 1_650L) return@repeat
                                sendCommand(ControllerCommand.MOVE_UP, isRepeat = idx > 0)
                                ctx.recordAction()
                                delay(45L)
                            }
                            if (SystemClock.elapsedRealtime() < consoleDeadline - 1_450L) {
                                sendCommand(ControllerCommand.NEXT_HUB)
                                ctx.recordAction()
                                delay(90L)
                                sendCommand(ControllerCommand.PREV_HUB)
                                ctx.recordAction()
                                delay(90L)
                            }

                            // On the first console, also torture the alphabetical Bookshelf view & 2-step pull-out 3D box
                            if (cIdx == 0 && SystemClock.elapsedRealtime() < consoleDeadline - 1_050L) {
                                val prevMode = savedGamesViewMode ?: LibraryViewMode.CAROUSEL
                                ctx.setAction("${console.shortName}: Bookshelf spine shelves & A pull-out 3D box...")
                                runCatching { preferencesDataSource.setGamesViewMode(LibraryViewMode.BOOKSHELF) }
                                delay(180L)
                                repeat(4) { idx ->
                                    if (SystemClock.elapsedRealtime() >= consoleDeadline - 850L) return@repeat
                                    sendCommand(
                                        if (idx % 2 == 0) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN,
                                        isRepeat = false
                                    )
                                    ctx.recordAction()
                                    delay(65L)
                                }
                                // Press A once to pull box off shelf (never presses A twice, and SafetyGuard blocks launch anyway)
                                sendCommand(ControllerCommand.CONFIRM)
                                ctx.recordAction()
                                delay(220L)
                                sendCommand(ControllerCommand.BACK)
                                ctx.recordAction()
                                delay(120L)
                                runCatching { preferencesDataSource.setGamesViewMode(prevMode) }
                                delay(100L)
                            }

                            // # / A–Z quick-jump rail scrub
                            if (SystemClock.elapsedRealtime() < consoleDeadline - 950L) {
                                ctx.setAction("${console.shortName}: Scrubbing # / A–Z quick-jump rail...")
                                sendCommand(ControllerCommand.MOVE_RIGHT)
                                ctx.recordAction()
                                delay(100L)
                                repeat(4) { idx ->
                                    if (SystemClock.elapsedRealtime() >= consoleDeadline - 750L) return@repeat
                                    sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                                    ctx.recordAction()
                                    delay(55L)
                                }
                                sendCommand(ControllerCommand.CONFIRM)
                                ctx.recordAction()
                                delay(100L)
                                sendCommand(ControllerCommand.MOVE_LEFT)
                                ctx.recordAction()
                                delay(90L)
                            }

                            // Hold X -> Game Options drawer + tab flip
                            if (SystemClock.elapsedRealtime() < consoleDeadline - 600L) {
                                ctx.setAction("${console.shortName}: Hold X Game Options drawer...")
                                sendCommand(ControllerCommand.HOLD_ACTION_X)
                                ctx.recordAction()
                                delay(200L)
                                sendCommand(ControllerCommand.NEXT_HUB)
                                ctx.recordAction()
                                delay(100L)
                                sendCommand(ControllerCommand.BACK)
                                ctx.recordAction()
                                delay(120L)
                            }

                            // L3 Sort/Filter + R3 Batch Multi-Select toggle
                            if (SystemClock.elapsedRealtime() < consoleDeadline - 380L) {
                                ctx.setAction("${console.shortName}: L3 Sort/Filter & R3 Batch toggle...")
                                sendCommand(ControllerCommand.LEFT_STICK_CLICK)
                                ctx.recordAction()
                                delay(150L)
                                sendCommand(ControllerCommand.BACK)
                                ctx.recordAction()
                                delay(90L)
                                sendCommand(ControllerCommand.RIGHT_STICK_CLICK)
                                ctx.recordAction()
                                delay(110L)
                                sendCommand(ControllerCommand.BACK)
                                ctx.recordAction()
                                delay(90L)
                            }

                            ctx.setAction("Closing ${console.shortName} list...")
                            withMain { lib.onBack() }
                            ctx.recordAction()
                            delay(140L)
                        }
                        "${visitedLabels.joinToString("/")}: ${ctx.actions} multi-console list/bookshelf/rail ops"
                    }
                }
            }

            // Capture Peak smaps right after the heaviest carousel + game-list/bookshelf phases
            if (target == StressTestTarget.FULL_SUITE ||
                target == StressTestTarget.PROBE_CAROUSEL ||
                target == StressTestTarget.PROBE_GAME_LISTS
            ) {
                nativeRamPeak = withContext(Dispatchers.IO) {
                    NativeSystemProbes.captureNativeRamBreakdown("Peak")
                }
            }

            // Phase 5: START Left Pages Blade & All 5 Hubs (6s)
            if (shouldRunPhase(target, StressPhaseId.TOP_VISOR_ALL_HUBS)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.TOP_VISOR_ALL_HUBS,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec
                ) { ctx ->
                    val prefs = preferencesDataSource.preferencesFlow.first()
                    val notes = mutableListOf<String>()
                    val rommConfigured = prefs.rommBaseUrl.isNotBlank()
                    val raConfigured = prefs.raUsername.isNotBlank() && prefs.raApiKey.isNotBlank()
                    val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.TOP_VISOR_ALL_HUBS.targetDurationMs

                    val hubTour = listOf(
                        LauncherHub.ROMM to "RomM Cloud Hub",
                        LauncherHub.RETRO_ACHIEVEMENTS to "RetroAchievements Hub",
                        LauncherHub.DOWNLOADS to "Downloads Hub",
                        LauncherHub.SETTINGS to "Settings Hub",
                        LauncherHub.LIBRARY to "Library Hub"
                    )

                    for ((hubIdx, pair) in hubTour.withIndex()) {
                        val (targetHub, label) = pair
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 850L) break

                        ctx.setAction("START Left Blade Menu -> $label...")
                        sendCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
                        ctx.recordAction()
                        delay(120L)

                        val stepCmd = if (hubIdx % 2 == 0) ControllerCommand.MOVE_DOWN else ControllerCommand.MOVE_UP
                        sendCommand(stepCmd)
                        ctx.recordAction()
                        delay(70L)

                        withMain { sessionCoordinator.selectHubFromLeftPagesMenuTouch(targetHub) }
                        ctx.recordAction()
                        delay(220L)

                        when (targetHub) {
                            LauncherHub.ROMM -> {
                                if (!rommConfigured) {
                                    notes += "RomM unconfigured"
                                } else {
                                    repeat(4) { idx ->
                                        sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                                        ctx.recordAction()
                                        delay(55L)
                                    }
                                }
                                rommViewModelProvider().uiState.value
                            }
                            LauncherHub.RETRO_ACHIEVEMENTS -> {
                                if (!raConfigured) {
                                    notes += "RA signed out"
                                } else {
                                    repeat(4) { idx ->
                                        sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                                        ctx.recordAction()
                                        delay(55L)
                                    }
                                }
                                retroAchievementsViewModelProvider().uiState.value
                            }
                            LauncherHub.DOWNLOADS -> {
                                repeat(4) { idx ->
                                    sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                                    ctx.recordAction()
                                    delay(55L)
                                }
                                downloadsViewModelProvider().uiState.value
                            }
                            LauncherHub.SETTINGS -> {
                                val settingsVm = settingsViewModelProvider()
                                for (cat in listOf(
                                    SettingsCategory.APPEARANCE,
                                    SettingsCategory.CONTROLS,
                                    SettingsCategory.SYSTEM
                                )) {
                                    if (SystemClock.elapsedRealtime() >= phaseDeadline - 850L) break
                                    withMain { settingsVm.selectCategory(cat, focusContent = false) }
                                    ctx.recordAction()
                                    delay(100L)
                                }
                            }
                            LauncherHub.LIBRARY -> {
                                val stepDir = if (isDualScreen) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN
                                repeat(4) { idx ->
                                    sendCommand(stepDir, isRepeat = idx > 0)
                                    ctx.recordAction()
                                    delay(55L)
                                }
                            }
                        }
                    }

                    // Verify START open -> LT/RT step -> B instant cancel
                    ctx.setAction("Testing START Left Blade LT/RT + B cancel...")
                    sendCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
                    ctx.recordAction()
                    delay(140L)
                    sendCommand(ControllerCommand.TRIGGER_L2)
                    ctx.recordAction()
                    delay(110L)
                    sendCommand(ControllerCommand.TRIGGER_R2)
                    ctx.recordAction()
                    delay(110L)
                    sendCommand(ControllerCommand.BACK)
                    ctx.recordAction()
                    delay(140L)

                    pacePhaseToTarget(ctx, StressPhaseId.TOP_VISOR_ALL_HUBS.targetDurationMs, "5-hub blade tour complete")
                    if (notes.isEmpty()) {
                        "5-hub tour via Left Blade Menu (${ctx.actions} ops)"
                    } else {
                        "5-hub tour (${ctx.actions} ops) • ${notes.joinToString("; ")}"
                    }
                }
            }

            // Phase 6: X App Drawer, Filter & Hold-X Options (4s)
            if (shouldRunPhase(target, StressPhaseId.APP_DRAWER)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.APP_DRAWER,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec
                ) { ctx ->
                    val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.APP_DRAWER.targetDurationMs
                    ctx.setAction("Opening Dedicated App Drawer via X tap...")
                    withMain { sessionCoordinator.selectHub(LauncherHub.LIBRARY) }
                    sendCommand(ControllerCommand.ACTION_X)
                    ctx.recordAction()
                    delay(220L)

                    if (!sessionCoordinator.appDrawerState.value.isOpen) {
                        withMain { sessionCoordinator.openAppDrawer() }
                        delay(180L)
                    }

                    val drawerOpen = sessionCoordinator.appDrawerState.value.isOpen
                    if (!drawerOpen) {
                        ctx.recordWarning("App Drawer could not open in current display state.")
                        pacePhaseToTarget(ctx, StressPhaseId.APP_DRAWER.targetDurationMs, "App Drawer gated")
                        "App Drawer gated by current display state"
                    } else {
                        val appsCount = appsViewModelProvider().uiState.value.allApps.size
                        ctx.setAction("Hammering App Drawer categories & grid ($appsCount apps)...")
                        repeat(4) { idx ->
                            sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(65L)
                        }
                        repeat(8) { idx ->
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 2_000L) return@repeat
                            sendCommand(
                                if (idx % 2 == 0) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN,
                                isRepeat = idx > 1
                            )
                            ctx.recordAction()
                            delay(50L)
                        }

                        ctx.setAction("Testing App Drawer live inline filter (Y)...")
                        withMain { sessionCoordinator.setAppDrawerInlineSearchActive(true) }
                        for (q in listOf("a", "ar", "s", "")) {
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_200L) break
                            withMain { sessionCoordinator.updateAppDrawerInlineSearchQuery(q) }
                            ctx.recordAction()
                            delay(95L)
                        }
                        withMain { sessionCoordinator.setAppDrawerInlineSearchActive(false) }
                        ctx.recordAction()
                        delay(110L)

                        ctx.setAction("Testing Hold-X App Options & toggle burst...")
                        sendCommand(ControllerCommand.HOLD_ACTION_X)
                        ctx.recordAction()
                        delay(200L)
                        sendCommand(ControllerCommand.BACK)
                        ctx.recordAction()
                        delay(120L)

                        if (SystemClock.elapsedRealtime() < phaseDeadline - 550L) {
                            sendCommand(ControllerCommand.ACTION_X)
                            ctx.recordAction()
                            delay(180L)
                            sendCommand(ControllerCommand.ACTION_X)
                            ctx.recordAction()
                            delay(180L)
                        }

                        pacePhaseToTarget(ctx, StressPhaseId.APP_DRAWER.targetDurationMs - 200L, "Closing App Drawer...")
                        withMain { sessionCoordinator.closeAppDrawer() }
                        ctx.recordAction()
                        delay(120L)
                        "X App Drawer hammered ($appsCount apps, ${ctx.actions} ops)"
                    }
                }
            }

            // Phase 7: SELECT Quick Panel, Y Global Search & Console Keyboard (4s)
            if (shouldRunPhase(target, StressPhaseId.QUICK_PANEL_SEARCH_KB)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.QUICK_PANEL_SEARCH_KB,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec
                ) { ctx ->
                    val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.QUICK_PANEL_SEARCH_KB.targetDurationMs
                    ctx.setAction("Opening Right Quick Settings Blade via SELECT...")
                    sendCommand(ControllerCommand.SELECT)
                    ctx.recordAction()
                    delay(200L)
                    if (!sessionCoordinator.isQuickPanelOpen.value) {
                        withMain { sessionCoordinator.setQuickPanelOpen(true) }
                        delay(160L)
                    }

                    ctx.setAction("Hammering Quick Panel rows & Right-Stick steppers...")
                    repeat(4) { idx ->
                        sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                        ctx.recordAction()
                        delay(65L)
                    }
                    repeat(2) { idx ->
                        sendCommand(
                            if (idx % 2 == 0) ControllerCommand.RIGHT_STICK_UP else ControllerCommand.RIGHT_STICK_DOWN,
                            isRepeat = idx > 0
                        )
                        ctx.recordAction()
                        delay(70L)
                    }
                    repeat(2) { idx ->
                        sendCommand(
                            if (idx % 2 == 0) ControllerCommand.RIGHT_STICK_RIGHT else ControllerCommand.RIGHT_STICK_LEFT,
                            isRepeat = idx > 0
                        )
                        ctx.recordAction()
                        delay(70L)
                    }
                    sendCommand(ControllerCommand.SELECT)
                    ctx.recordAction()
                    delay(150L)
                    withMain { sessionCoordinator.setQuickPanelOpen(false) }

                    ctx.setAction("Opening Unified Global Search via Y tap...")
                    sendCommand(ControllerCommand.ACTION_Y)
                    ctx.recordAction()
                    delay(180L)
                    if (!sessionCoordinator.isSearchOverlayOpen.value) {
                        withMain { sessionCoordinator.openSearchOverlay() }
                        delay(140L)
                    }

                    ctx.setAction("Hammering live Global Search query bursts...")
                    for (q in listOf("m", "ma", "zel", "")) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_450L) break
                        withMain { sessionCoordinator.updateSearchQuery(q) }
                        ctx.recordAction()
                        delay(85L)
                    }
                    withMain { sessionCoordinator.updateSearchQuery("ma") }
                    repeat(3) { idx ->
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_150L) return@repeat
                        sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                        ctx.recordAction()
                        delay(60L)
                    }

                    ctx.setAction("Console Keyboard cursor torture...")
                    withMain {
                        consoleKeyboardController.open(
                            fieldId = "stress_test_keyboard",
                            title = "Stress Test Keyboard",
                            initialText = "ArcDS",
                            onTextChanged = {},
                            onSubmit = {}
                        )
                    }
                    ctx.recordAction()
                    delay(150L)
                    val kbPattern = listOf(
                        ControllerCommand.MOVE_RIGHT,
                        ControllerCommand.MOVE_DOWN,
                        ControllerCommand.CONFIRM,
                        ControllerCommand.MOVE_LEFT,
                        ControllerCommand.MOVE_UP,
                        ControllerCommand.CONFIRM
                    )
                    for (cmd in kbPattern) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 450L) break
                        withMain { consoleKeyboardController.handleCommand(cmd) }
                        ctx.recordAction()
                        delay(55L)
                    }
                    withMain {
                        consoleKeyboardController.closeKeepingText()
                        sessionCoordinator.updateSearchQuery("")
                        sessionCoordinator.closeSearchOverlay()
                    }
                    ctx.recordAction()
                    pacePhaseToTarget(ctx, StressPhaseId.QUICK_PANEL_SEARCH_KB.targetDurationMs, "Overlays & Keyboard clean")
                    "SELECT Quick Panel, Y Search & Keyboard tortured (${ctx.actions} ops)"
                }
            }

            // Phase 8: Dual-Screen Companion Sync (3.5s)
            if (shouldRunPhase(target, StressPhaseId.DUAL_SCREEN_COMPANION)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.DUAL_SCREEN_COMPANION,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec,
                    skipIf = !isDualScreen,
                    skipNote = "Single-screen device — Screen 2 checks N/A"
                ) { ctx ->
                    val companionVm = companionViewModelProvider()
                    ctx.setAction("Rapid Screen 1->Screen 2 console dossier sync bursts...")
                    withMain { sessionCoordinator.selectHub(LauncherHub.LIBRARY) }
                    repeat(8) { idx ->
                        sendCommand(
                            if (idx < 5) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_LEFT,
                            isRepeat = idx > 0
                        )
                        ctx.recordAction()
                        delay(80L)
                    }

                    ctx.setAction("Screen 2 Sleep Curtain & Wake cycle...")
                    withMain { companionVm.sleepCompanionScreen() }
                    ctx.recordAction()
                    delay(380L)
                    withMain { companionVm.wakeCompanionScreen() }
                    ctx.recordAction()
                    delay(320L)

                    ctx.setAction("Cycling Screen 2 App Drawer sync...")
                    withMain { sessionCoordinator.openAppDrawer() }
                    ctx.recordAction()
                    delay(350L)
                    withMain { sessionCoordinator.closeAppDrawer() }
                    ctx.recordAction()
                    delay(180L)

                    pacePhaseToTarget(ctx, StressPhaseId.DUAL_SCREEN_COMPANION.targetDurationMs, "Screen 2 sync clean")
                    "Screen 2 dossier sync, Sleep/Wake & App Drawer passed (${ctx.actions} ops)"
                }
            }

            // Phase 9: 4-Way Parallel Room Database Read-Only Query Storm (3.5s)
            if (shouldRunPhase(target, StressPhaseId.DATABASE_QUERY_BURST)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.DATABASE_QUERY_BURST,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec
                ) { ctx ->
                    val waveLatenciesMs = mutableListOf<Long>()
                    var totalConsoles = 0
                    var totalGames = 0
                    var totalQueries = 0
                    val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.DATABASE_QUERY_BURST.targetDurationMs

                    withContext(Dispatchers.IO) {
                        var wave = 0
                        while (isActive && SystemClock.elapsedRealtime() < phaseDeadline - 200L) {
                            wave++
                            ctx.setAction("4-way parallel Room DB query storm • wave #$wave...")
                            val startNs = System.nanoTime()
                            val results = coroutineScope {
                                listOf(
                                    async(Dispatchers.IO) {
                                        val consoles = database.consoleDao().getAllOnce()
                                        val localGames = database.gameDao().getLocalCatalogSlimOnce()
                                        consoles.size to localGames.size
                                    },
                                    async(Dispatchers.IO) {
                                        val allGamesCount = database.gameDao().countAllGamesOnce()
                                        val cloudIds = database.gameDao().getAllCloudGameIds()
                                        allGamesCount to cloudIds.size
                                    },
                                    async(Dispatchers.IO) {
                                        val profiles = database.emulatorProfileDao().getAllOnce()
                                        val customProfiles = database.emulatorProfileDao().getCustomProfilesOnce()
                                        val downloads = database.downloadQueueDao().getAllOnce()
                                        profiles.size + customProfiles.size to downloads.size
                                    },
                                    async(Dispatchers.IO) {
                                        val shortcuts = database.shortcutDao().getAppShortcutsOnce()
                                        val collections = database.collectionDao().getCollectionsOnce()
                                        val collectionItems = database.collectionDao().getAllItemsOnce()
                                        shortcuts.size to (collections.size + collectionItems.size)
                                    }
                                ).awaitAll()
                            }
                            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

                            waveLatenciesMs += elapsedMs
                            totalConsoles = results[0].first
                            totalGames = results[1].first
                            totalQueries += 10
                            ctx.recordAction()
                            if (elapsedMs > 300L) {
                                ctx.recordWarning("Slow 4-way parallel Room wave #$wave: ${elapsedMs}ms")
                            }
                            delay(90L)
                        }
                    }
                    val sorted = waveLatenciesMs.sorted()
                    val avgMs = if (sorted.isEmpty()) 0L else sorted.sum() / sorted.size
                    val p95Ms = if (sorted.isEmpty()) 0L else sorted[((sorted.size - 1) * 0.95f).toInt()]
                    "${sorted.size} parallel waves ($totalQueries queries) • avg ${avgMs}ms / P95 ${p95Ms}ms ($totalConsoles sys, $totalGames games)"
                }
            }

            // Phase 10: 2-Cycle Coil Churn & Low-Memory Trim (4s)
            if (shouldRunPhase(target, StressPhaseId.COIL_AND_MEMORY_TRIM)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.COIL_AND_MEMORY_TRIM,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec
                ) { ctx ->
                    withMain { sessionCoordinator.selectHub(LauncherHub.LIBRARY) }
                    val stepCmd = if (isDualScreen) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN
                    val revCmd = if (isDualScreen) ControllerCommand.MOVE_LEFT else ControllerCommand.MOVE_UP
                    var peakCycleRamMb = 0f
                    var lastRecoveredRamMb = 0f
                    val totalCycles = 2

                    for (cycle in 1..totalCycles) {
                        ctx.setAction("Cycle $cycle/$totalCycles: Evicting Coil RAM cache...")
                        clearCoilRamCacheAction()
                        ctx.recordAction()
                        delay(140L)

                        ctx.setAction("Cycle $cycle/$totalCycles: Rapid carousel scroll forcing fresh artwork decode...")
                        val dirCmd = if (cycle % 2 == 1) stepCmd else revCmd
                        repeat(6) { idx ->
                            sendCommand(dirCmd, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(65L)
                        }
                        val preTrimSample = runCatching { performanceTelemetryRecorder.captureImmediateSample() }.getOrNull()
                        telemetryTracker.observe(preTrimSample)
                        peakCycleRamMb = max(peakCycleRamMb, preTrimSample?.totalPssMb ?: 0f)

                        ctx.setAction("Cycle $cycle/$totalCycles: Injecting TRIM_MEMORY_RUNNING_LOW...")
                        simulateLowMemoryTrimAction()
                        ctx.recordAction()
                        delay(260L)
                        val postTrimSample = runCatching { performanceTelemetryRecorder.captureImmediateSample() }.getOrNull()
                        telemetryTracker.observe(postTrimSample)
                        lastRecoveredRamMb = postTrimSample?.totalPssMb ?: lastRecoveredRamMb
                    }

                    pacePhaseToTarget(ctx, StressPhaseId.COIL_AND_MEMORY_TRIM.targetDurationMs, "2x eviction & trim verified")
                    "2x Coil evict + decode + TRIM_MEMORY_RUNNING_LOW (peak ${peakCycleRamMb.toInt()}MB -> ${lastRecoveredRamMb.toInt()}MB)"
                }
            }

            // Phase 11: Force GC, Leak Check & Final Audit (2s)
            if (shouldRunPhase(target, StressPhaseId.FINAL_GC_AND_LEAK_CHECK)) {
                phaseResults += runPhase(
                    phase = StressPhaseId.FINAL_GC_AND_LEAK_CHECK,
                    recordedIssues = recordedIssues,
                    tracker = telemetryTracker,
                    baselineRamMb = baselineRamMb,
                    clockTicksPerSec = clockTicksPerSec
                ) { ctx ->
                    ctx.setAction("Dismissing overlays & returning to starting hub...")
                    dismissTransientUiSafely()
                    withMain { sessionCoordinator.selectHub(startingHub) }
                    ctx.recordAction()
                    delay(180L)

                    ctx.setAction("Running Force GC & WeakReference leak audit...")
                    val gcAudit = performanceTelemetryRecorder.runForceGcAndLeakCheckDetailed()
                    leakCheckSummary = gcAudit.summaryLine
                    ctx.recordAction()
                    leakSuspected = gcAudit.leakSuspected
                    if (leakSuspected) {
                        ctx.recordWarning("Leak auditor flagged retained memory: $leakCheckSummary")
                    }
                    nativeRamPostGc = withContext(Dispatchers.IO) {
                        NativeSystemProbes.captureNativeRamBreakdown("Post-GC")
                    }
                    pacePhaseToTarget(ctx, StressPhaseId.FINAL_GC_AND_LEAK_CHECK.targetDurationMs, "Compiling pinpoint scorecard...")
                    leakCheckSummary.ifBlank { "GC cleanup & leak audit complete" }
                }
            } else {
                // Targeted probe: capture end smaps snapshot cleanly without waiting for full GC phase
                if (nativeRamPeak == null) {
                    nativeRamPeak = withContext(Dispatchers.IO) {
                        NativeSystemProbes.captureNativeRamBreakdown("Peak")
                    }
                }
                leakCheckSummary = "Skipped (targeted ${target.badgeLabel} probe)"
            }

            val totalElapsed = SystemClock.elapsedRealtime() - runStartElapsedMs
            val sessionEndThreads = NativeSystemProbes.captureThreadCpuSnapshot()
            val sessionTopCpuThreads = NativeSystemProbes.computeTopCpuThreads(
                before = sessionStartThreads,
                after = sessionEndThreads,
                wallMs = totalElapsed,
                clockTicksPerSec = clockTicksPerSec,
                limit = 8
            )
            // End zero-I/O mode before persisting the dated run folder
            performanceTelemetryRecorder.setDeferredDiskFlush(false)
            developerLogRecorder.setDeferredDiskFlush(false)

            val rawReport = buildReport(
                target = target,
                totalDurationMs = totalElapsed,
                wasAborted = false,
                abortReason = null,
                isDualScreen = isDualScreen,
                baselineRamMb = baselineRamMb,
                leakCheckSummary = leakCheckSummary,
                leakSuspected = leakSuspected,
                phases = phaseResults,
                issues = recordedIssues,
                tracker = telemetryTracker,
                nativeRamPreflight = nativeRamPreflight,
                nativeRamPeak = nativeRamPeak,
                nativeRamPostGc = nativeRamPostGc,
                sessionTopCpuThreads = sessionTopCpuThreads
            )
            val delta = FullAppStressScoring.computeRunDelta(rawReport, previousReport)
            val (savedReport, savedMessage) = persistReportAndLog(rawReport, delta)

            _uiState.update {
                it.copy(
                    status = FullAppStressStatus.COMPLETED,
                    selectedTarget = target,
                    elapsedMs = totalElapsed,
                    overallProgressFraction = 1f,
                    phaseProgressFraction = 1f,
                    holdAbortProgress = 0f,
                    completedPhases = phaseResults.toList(),
                    latestReport = savedReport,
                    previousRunDelta = delta,
                    showScorecardModal = true,
                    exportStatusMessage = savedMessage
                )
            }
        } catch (ce: CancellationException) {
            val reason = abortReasonRequested ?: ce.message ?: "Stress test aborted"
            val totalElapsed = SystemClock.elapsedRealtime() - runStartElapsedMs
            val sessionEndThreads = NativeSystemProbes.captureThreadCpuSnapshot()
            val sessionTopCpuThreads = NativeSystemProbes.computeTopCpuThreads(
                before = sessionStartThreads,
                after = sessionEndThreads,
                wallMs = totalElapsed.coerceAtLeast(1L),
                clockTicksPerSec = clockTicksPerSec,
                limit = 8
            )
            val rawReport = buildReport(
                target = target,
                totalDurationMs = totalElapsed,
                wasAborted = true,
                abortReason = reason,
                isDualScreen = isDualScreen,
                baselineRamMb = baselineRamMb,
                leakCheckSummary = "Skipped (aborted early)",
                leakSuspected = false,
                phases = fillRemainingPhasesAsAborted(target, phaseResults),
                issues = recordedIssues,
                tracker = telemetryTracker,
                nativeRamPreflight = nativeRamPreflight,
                nativeRamPeak = nativeRamPeak,
                nativeRamPostGc = nativeRamPostGc,
                sessionTopCpuThreads = sessionTopCpuThreads
            )
            val delta = FullAppStressScoring.computeRunDelta(rawReport, previousReport)
            val (savedReport, savedAbortMsg) = withContext(kotlinx.coroutines.NonCancellable) {
                performanceTelemetryRecorder.setDeferredDiskFlush(false)
                developerLogRecorder.setDeferredDiskFlush(false)
                developerLogRecorder.recordWarning(
                    source = "StressTest",
                    summary = "FULL_APP_STRESS_ABORTED target=${target.name} reason=$reason elapsedMs=$totalElapsed",
                    details = "completedPhases=${phaseResults.size} issues=${recordedIssues.size}"
                )
                runCatching { persistReportAndLog(rawReport, delta) }.getOrElse { rawReport to null }
            }
            _uiState.update {
                it.copy(
                    status = FullAppStressStatus.ABORTED,
                    selectedTarget = target,
                    elapsedMs = totalElapsed,
                    holdAbortProgress = 0f,
                    completedPhases = savedReport.phases,
                    latestReport = savedReport,
                    previousRunDelta = delta,
                    showScorecardModal = true,
                    exportStatusMessage = savedAbortMsg
                )
            }
            sessionCoordinator.postMessage("Stress test stopped: $reason")
        } catch (t: Throwable) {
            if (t is VirtualMachineError) throw t
            val totalElapsed = SystemClock.elapsedRealtime() - runStartElapsedMs
            recordedIssues += StressRecordedIssue(
                phase = _uiState.value.currentPhase,
                severity = "ERROR",
                summary = "Runner error: ${t.message ?: t.javaClass.simpleName}",
                timestampMs = System.currentTimeMillis()
            )
            val sessionEndThreads = NativeSystemProbes.captureThreadCpuSnapshot()
            val sessionTopCpuThreads = NativeSystemProbes.computeTopCpuThreads(
                before = sessionStartThreads,
                after = sessionEndThreads,
                wallMs = totalElapsed.coerceAtLeast(1L),
                clockTicksPerSec = clockTicksPerSec,
                limit = 8
            )
            val rawReport = buildReport(
                target = target,
                totalDurationMs = totalElapsed,
                wasAborted = true,
                abortReason = t.message ?: "Unexpected error",
                isDualScreen = isDualScreen,
                baselineRamMb = baselineRamMb,
                leakCheckSummary = "Interrupted by error",
                leakSuspected = false,
                phases = fillRemainingPhasesAsAborted(target, phaseResults),
                issues = recordedIssues,
                tracker = telemetryTracker,
                nativeRamPreflight = nativeRamPreflight,
                nativeRamPeak = nativeRamPeak,
                nativeRamPostGc = nativeRamPostGc,
                sessionTopCpuThreads = sessionTopCpuThreads
            )
            val delta = FullAppStressScoring.computeRunDelta(rawReport, previousReport)
            val (savedReport, savedCrashMsg) = withContext(kotlinx.coroutines.NonCancellable) {
                performanceTelemetryRecorder.setDeferredDiskFlush(false)
                developerLogRecorder.setDeferredDiskFlush(false)
                developerLogRecorder.recordError(
                    source = "StressTest",
                    summary = "FULL_APP_STRESS_CRASH ${t.message ?: t.javaClass.simpleName}",
                    throwable = t
                )
                runCatching { persistReportAndLog(rawReport, delta) }.getOrElse { rawReport to null }
            }
            _uiState.update {
                it.copy(
                    status = FullAppStressStatus.ABORTED,
                    selectedTarget = target,
                    elapsedMs = totalElapsed,
                    holdAbortProgress = 0f,
                    completedPhases = savedReport.phases,
                    latestReport = savedReport,
                    previousRunDelta = delta,
                    showScorecardModal = true,
                    exportStatusMessage = savedCrashMsg
                )
            }
        } finally {
            hudTickerJob?.cancel()
            hudTickerJob = null
            holdAbortJob?.cancel()
            holdAbortJob = null
            PinpointTelemetry.endSession()
            performanceTelemetryRecorder.setDeferredDiskFlush(false)
            developerLogRecorder.setDeferredDiskFlush(false)
            StressTestSafetyGuard.deactivate()
            sessionCoordinator.setBackdropStressHold(false)
            withContext(kotlinx.coroutines.NonCancellable) {
                runCatching { withMain { inputRouter.cancelAxisRepeat() } }
                dismissTransientUiSafely()
                savedGamesViewMode?.let { origMode ->
                    runCatching { preferencesDataSource.setGamesViewMode(origMode) }
                }
                runCatching {
                    withMain { sessionCoordinator.selectHub(startingHub) }
                }
                savedToggles?.let { original ->
                    runCatching { applyDeveloperToggles(original) }
                }
                developerTelemetryHub.recordBreadcrumb("STRESS_TEST", "END_RESTORED_STATE")
            }
            activeRunJob = null
            abortReasonRequested = null
        }
    }

    private inner class PhaseContext(
        private val phase: StressPhaseId,
        val startElapsedMs: Long,
        private val issuesOut: MutableList<StressRecordedIssue>
    ) {
        var actions: Int = 0
            private set
        var phaseErrors: Int = 0
            private set
        var phaseWarnings: Int = 0
            private set

        fun setAction(label: String) {
            val phaseElapsed = (SystemClock.elapsedRealtime() - startElapsedMs).coerceAtLeast(0L)
            val progress = (phaseElapsed.toFloat() / phase.targetDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
            _uiState.update {
                it.copy(
                    currentPhase = phase,
                    currentActionLabel = label,
                    phaseProgressFraction = progress
                )
            }
        }

        fun recordAction() {
            actions++
        }

        fun recordWarning(summary: String) {
            phaseWarnings++
            issuesOut += StressRecordedIssue(
                phase = phase,
                severity = "WARN",
                summary = summary,
                timestampMs = System.currentTimeMillis()
            )
            developerLogRecorder.recordWarning("StressTest", "[${phase.shortLabel}] $summary")
        }

        fun recordError(summary: String, t: Throwable? = null) {
            phaseErrors++
            issuesOut += StressRecordedIssue(
                phase = phase,
                severity = "ERROR",
                summary = summary,
                timestampMs = System.currentTimeMillis()
            )
            developerLogRecorder.recordError("StressTest", "[${phase.shortLabel}] $summary", throwable = t)
        }
    }

    private suspend fun runPhase(
        phase: StressPhaseId,
        recordedIssues: MutableList<StressRecordedIssue>,
        tracker: DeviceTelemetryTracker,
        baselineRamMb: Float = 0f,
        clockTicksPerSec: Long = 100L,
        skipIf: Boolean = false,
        skipNote: String = "",
        block: suspend (PhaseContext) -> String
    ): StressPhaseResult {
        val phaseStartMs = SystemClock.elapsedRealtime()
        val ctx = PhaseContext(phase, phaseStartMs, recordedIssues)
        ctx.setAction("Starting ${phase.title}...")
        developerTelemetryHub.recordBreadcrumb("STRESS_PHASE", "${phase.stepNumber}/${StressPhaseId.entries.size} ${phase.name}")

        if (skipIf) {
            val snap = performanceTelemetryRecorder.snapshot.value.latest
            val skippedResult = StressPhaseResult(
                phase = phase,
                grade = StressPhaseGrade.SKIPPED,
                durationMs = 0L,
                avgFps = snap?.estimatedFps ?: 0f,
                jankPercent = 0f,
                worstFrameMs = 0f,
                peakRamMb = snap?.totalPssMb ?: 0f,
                ramDeltaMb = 0f,
                actionsExecuted = 0,
                issueCount = 0,
                notes = skipNote
            )
            _uiState.update { it.copy(completedPhases = it.completedPhases + skippedResult) }
            return skippedResult
        }

        PinpointTelemetry.markPhaseStart()
        performanceTelemetryRecorder.resetCompanionWindowStats()
        val phaseStartThreads = NativeSystemProbes.captureThreadCpuSnapshot()

        val beforeSample = runCatching { performanceTelemetryRecorder.captureImmediateSample() }.getOrNull()
        tracker.observe(beforeSample)
        val startRamMb = beforeSample?.totalPssMb ?: performanceTelemetryRecorder.snapshot.value.latest?.totalPssMb ?: 0f
        val samples = mutableListOf<PerformanceSample>()
        beforeSample?.let { samples += it }
        var warnedCpuSpike = false
        var warnedGpuSpike = false
        var warnedVramSpike = false

        val samplerJob = appScope.launch(Dispatchers.Default) {
            var tick = 0
            while (isActive) {
                delay(850L)
                tick++
                val sample = runCatching {
                    if (tick % 5 == 0) {
                        performanceTelemetryRecorder.captureImmediateSample()
                    } else {
                        performanceTelemetryRecorder.captureLightweightSample()
                    }
                }.getOrNull()
                if (sample != null) {
                    tracker.observe(sample)
                    synchronized(samples) { samples += sample }
                    if (sample.maxFrameMs >= 140f) {
                        ctx.recordWarning("Frame hitch ${sample.maxFrameMs.toInt()}ms during ${phase.shortLabel}")
                    }
                    if (!warnedCpuSpike && sample.cpuCoreUsagePercent >= FullAppStressScoring.CPU_CORE_FAIL_PCT) {
                        warnedCpuSpike = true
                        ctx.recordWarning("High CPU spike ${sample.cpuCoreUsagePercent.toInt()}% (1-core) during ${phase.shortLabel}")
                    }
                    if (!warnedGpuSpike && sample.avgGpuMs >= FullAppStressScoring.GPU_FRAME_FAIL_MS) {
                        warnedGpuSpike = true
                        ctx.recordWarning("High GPU time ${String.format(Locale.US, "%.1f", sample.avgGpuMs)}ms during ${phase.shortLabel}")
                    }
                    if (!warnedVramSpike && sample.graphicsMemoryMb >= FullAppStressScoring.GRAPHICS_MEM_WARN_MB) {
                        warnedVramSpike = true
                        ctx.recordWarning("Elevated GPU VRAM ${sample.graphicsMemoryMb.toInt()} MB during ${phase.shortLabel}")
                    }
                }
            }
        }

        val notes = try {
            block(ctx)
        } catch (ce: CancellationException) {
            samplerJob.cancel()
            throw ce
        } catch (t: Throwable) {
            if (t is VirtualMachineError) {
                samplerJob.cancel()
                throw t
            }
            ctx.recordError("Non-fatal exception: ${t.message ?: t.javaClass.simpleName}", t)
            "Recovered from error: ${t.message ?: t.javaClass.simpleName}"
        } finally {
            samplerJob.cancel()
        }

        val endSample = runCatching { performanceTelemetryRecorder.captureImmediateSample() }.getOrNull()
        tracker.observe(endSample)
        endSample?.let { synchronized(samples) { samples += it } }

        val durationMs = (SystemClock.elapsedRealtime() - phaseStartMs).coerceAtLeast(1L)
        val companionStats = performanceTelemetryRecorder.consumeCompanionWindowStats()
        val phaseEndThreads = NativeSystemProbes.captureThreadCpuSnapshot()
        val phaseTopThreads = NativeSystemProbes.computeTopCpuThreads(
            before = phaseStartThreads,
            after = phaseEndThreads,
            wallMs = durationMs,
            clockTicksPerSec = clockTicksPerSec,
            limit = 5
        )
        val phaseTopRecomps = PinpointTelemetry.collectPhaseRecompDeltas(limit = 5)
            .map { RecompositionHotspot(it.first, it.second) }

        val snapshotSamples = synchronized(samples) { samples.toList() }
        val fpsSamples = snapshotSamples.map { it.estimatedFps }.filter { it > 0f }
        val avgFps = if (fpsSamples.isEmpty()) 0f else fpsSamples.average().toFloat()
        val jankSamples = snapshotSamples.filter { it.measuredFrames > 0 }.map { it.jankPercent }
        val avgJank = if (jankSamples.isEmpty()) 0f else jankSamples.average().toFloat()
        val worstFrameMs = snapshotSamples.maxOfOrNull { it.maxFrameMs } ?: 0f
        val peakRamMb = snapshotSamples.maxOfOrNull { it.totalPssMb } ?: startRamMb
        val endRamMb = endSample?.totalPssMb ?: peakRamMb
        val ramDeltaMb = endRamMb - startRamMb

        val cpuSamples = snapshotSamples.filter { it.cpuCoreUsagePercent > 0f }
        val avgCpuPercent = if (cpuSamples.isEmpty()) 0f else cpuSamples.map { it.cpuCoreUsagePercent }.average().toFloat()
        val peakCpuPercent = cpuSamples.maxOfOrNull { it.cpuCoreUsagePercent } ?: 0f
        val avgCpuTotalCapacityPercent = if (cpuSamples.isEmpty()) 0f else cpuSamples.map { it.cpuTotalCapacityPercent }.average().toFloat()
        val peakThreadCount = snapshotSamples.maxOfOrNull { it.activeThreadCount } ?: 0

        val framedSamples = snapshotSamples.filter { it.measuredFrames > 0 }
        val gpuSamples = framedSamples.filter { it.avgGpuMs > 0f }
        val avgGpuMs = if (gpuSamples.isEmpty()) 0f else gpuSamples.map { it.avgGpuMs }.average().toFloat()
        val peakGpuMs = gpuSamples.maxOfOrNull { it.avgGpuMs } ?: 0f
        val refreshHz = tracker.displayRefreshHz.coerceAtLeast(30f)
        val frameBudgetMs = 1000f / refreshHz
        val gpuBudgetPercent = if (avgGpuMs > 0f) (avgGpuMs / frameBudgetMs) * 100f else 0f
        val peakGraphicsMb = snapshotSamples.maxOfOrNull { it.graphicsMemoryMb } ?: 0f
        val syncSamples = framedSamples.filter { it.avgSyncUploadMs > 0f }
        val avgSyncUploadMs = if (syncSamples.isEmpty()) 0f else syncSamples.map { it.avgSyncUploadMs }.average().toFloat()
        val avgAnimMs = if (framedSamples.isEmpty()) 0f else framedSamples.map { it.avgAnimMs }.average().toFloat()
        val avgLayoutMs = if (framedSamples.isEmpty()) 0f else framedSamples.map { it.avgLayoutMeasureMs }.average().toFloat()
        val avgDrawMs = if (framedSamples.isEmpty()) 0f else framedSamples.map { it.avgDrawMs }.average().toFloat()
        val avgCmdIssueMs = if (framedSamples.isEmpty()) 0f else framedSamples.map { it.avgCommandIssueMs }.average().toFloat()
        val uiDrawSamples = framedSamples.map {
            (it.avgInputMs + it.avgAnimMs + it.avgLayoutMeasureMs + it.avgDrawMs).coerceAtLeast(0f)
        }.filter { it > 0f }
        val avgUiDrawMs = if (uiDrawSamples.isEmpty()) 0f else uiDrawSamples.average().toFloat()
        val rtSamples = framedSamples.map {
            (it.avgCommandIssueMs + it.avgSwapBuffersMs).coerceAtLeast(0f)
        }.filter { it > 0f }
        val avgRenderThreadMs = if (rtSamples.isEmpty()) 0f else rtSamples.average().toFloat()

        val peakJavaHeapMb = snapshotSamples.maxOfOrNull { it.javaHeapUsedMb } ?: 0f
        val peakJavaHeapPercent = snapshotSamples.maxOfOrNull { it.javaHeapPercent } ?: 0f
        val peakNativeHeapMb = snapshotSamples.maxOfOrNull { it.nativeHeapMb } ?: 0f
        val peakCoilCacheMb = snapshotSamples.maxOfOrNull { it.coilMemCacheMb } ?: 0f

        val grade = FullAppStressScoring.evaluatePhaseGrade(
            avgFps = avgFps,
            jankPercent = avgJank,
            worstFrameMs = worstFrameMs,
            ramDeltaMb = ramDeltaMb,
            errorCount = ctx.phaseErrors,
            warningCount = ctx.phaseWarnings,
            avgCpuPercent = avgCpuPercent,
            gpuBudgetPercent = gpuBudgetPercent,
            peakGraphicsMb = peakGraphicsMb,
            peakJavaHeapPercent = peakJavaHeapPercent,
            peakRamMb = peakRamMb,
            deviceTotalRamMb = tracker.deviceTotalRamMb,
            baselineRamMb = baselineRamMb
        )

        val result = StressPhaseResult(
            phase = phase,
            grade = grade,
            durationMs = durationMs,
            avgFps = avgFps,
            jankPercent = avgJank,
            worstFrameMs = worstFrameMs,
            peakRamMb = peakRamMb,
            ramDeltaMb = ramDeltaMb,
            actionsExecuted = ctx.actions,
            issueCount = ctx.phaseErrors + ctx.phaseWarnings,
            notes = notes,
            avgCpuPercent = avgCpuPercent,
            peakCpuPercent = peakCpuPercent,
            avgCpuTotalCapacityPercent = avgCpuTotalCapacityPercent,
            peakThreadCount = peakThreadCount,
            avgGpuMs = avgGpuMs,
            peakGpuMs = peakGpuMs,
            gpuBudgetPercent = gpuBudgetPercent,
            peakGraphicsMb = peakGraphicsMb,
            avgSyncUploadMs = avgSyncUploadMs,
            peakJavaHeapMb = peakJavaHeapMb,
            peakJavaHeapPercent = peakJavaHeapPercent,
            peakNativeHeapMb = peakNativeHeapMb,
            peakCoilCacheMb = peakCoilCacheMb,
            avgUiDrawMs = avgUiDrawMs,
            avgRenderThreadMs = avgRenderThreadMs,
            avgAnimMs = avgAnimMs,
            avgLayoutMs = avgLayoutMs,
            avgDrawMs = avgDrawMs,
            avgCmdIssueMs = avgCmdIssueMs,
            companionAvgFrameMs = companionStats.avgFrameMs,
            companionJankPercent = companionStats.jankPercent,
            companionWorstFrameMs = companionStats.maxFrameMs,
            topCpuThreads = phaseTopThreads,
            topRecompositions = phaseTopRecomps
        )
        _uiState.update { it.copy(completedPhases = it.completedPhases + result) }
        return result
    }

    private suspend fun pacePhaseToTarget(ctx: PhaseContext, targetMs: Long, waitingLabel: String) {
        val remaining = (ctx.startElapsedMs + targetMs) - SystemClock.elapsedRealtime()
        if (remaining <= 0L) return
        ctx.setAction(waitingLabel)
        var left = remaining
        while (left > 0L) {
            val step = left.coerceAtMost(250L)
            delay(step)
            left -= step
            ctx.setAction(waitingLabel)
        }
    }

    private suspend fun sendCommand(command: ControllerCommand, isRepeat: Boolean = false) {
        withMain {
            sessionCoordinator.dispatchCommand(command, isRepeat = isRepeat)
        }
    }

    private suspend fun <T> withMain(block: () -> T): T =
        withContext(Dispatchers.Main.immediate) { block() }

    private suspend fun dismissTransientUiSafely() {
        withMain {
            runCatching { consoleKeyboardController.closeKeepingText() }
            runCatching { sessionCoordinator.cancelLeftPagesMenu(silent = true) }
            runCatching { sessionCoordinator.setQuickPanelOpen(false) }
            runCatching { sessionCoordinator.closeSearchOverlay() }
            runCatching { sessionCoordinator.closeAppDrawer(silent = true) }
            runCatching { companionViewModelProvider().wakeCompanionScreen() }
        }
    }

    private suspend fun applyDeveloperToggles(toggles: SavedDeveloperToggles) {
        preferencesDataSource.setDeveloperSpikeProfilerEnabled(toggles.spikeProfiler)
        preferencesDataSource.setDeveloperTraceInputEnabled(toggles.traceInput)
        preferencesDataSource.setDeveloperTraceLaunchEnabled(toggles.traceLaunch)
        preferencesDataSource.setDeveloperTraceNetworkMediaEnabled(toggles.traceNetworkMedia)
        preferencesDataSource.setDeveloperTraceDualScreenEnabled(toggles.traceDualScreen)
        preferencesDataSource.setDeveloperTraceVideoEnabled(toggles.traceVideo)
    }

    private fun fillRemainingPhasesAsAborted(
        target: StressTestTarget,
        completed: List<StressPhaseResult>
    ): List<StressPhaseResult> {
        val byPhase = completed.associateBy { it.phase }
        return StressPhaseId.entries
            .filter { shouldRunPhase(target, it) }
            .map { phase ->
                byPhase[phase] ?: StressPhaseResult(
                    phase = phase,
                    grade = StressPhaseGrade.ABORTED,
                    durationMs = 0L,
                    avgFps = 0f,
                    jankPercent = 0f,
                    worstFrameMs = 0f,
                    peakRamMb = 0f,
                    ramDeltaMb = 0f,
                    notes = "Not reached (stopped early)"
                )
            }
    }

    private fun buildReport(
        target: StressTestTarget,
        totalDurationMs: Long,
        wasAborted: Boolean,
        abortReason: String?,
        isDualScreen: Boolean,
        baselineRamMb: Float,
        leakCheckSummary: String,
        leakSuspected: Boolean,
        phases: List<StressPhaseResult>,
        issues: List<StressRecordedIssue>,
        tracker: DeviceTelemetryTracker,
        nativeRamPreflight: NativeRamBreakdown?,
        nativeRamPeak: NativeRamBreakdown?,
        nativeRamPostGc: NativeRamBreakdown?,
        sessionTopCpuThreads: List<CpuThreadUsage>
    ): FullAppStressReport {
        val evaluated = phases.filter {
            it.grade != StressPhaseGrade.SKIPPED && it.grade != StressPhaseGrade.ABORTED
        }
        val fpsValues = evaluated.map { it.avgFps }.filter { it > 0f }
        val avgFps = if (fpsValues.isEmpty()) 0f else fpsValues.average().toFloat()
        val avgJank = if (evaluated.isEmpty()) 0f else evaluated.map { it.jankPercent }.average().toFloat()
        val worstFrameMs = evaluated.maxOfOrNull { it.worstFrameMs } ?: 0f
        val peakRamMb = max(baselineRamMb, evaluated.maxOfOrNull { it.peakRamMb } ?: baselineRamMb)
        val finalRamMb = performanceTelemetryRecorder.snapshot.value.latest?.totalPssMb ?: peakRamMb
        val activeGpuOffloadFeatures = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            listOf(
                "AGSL Backdrops",
                "AGSL Card Lighting",
                "Baked 3D Relief",
                "GPU Logo Outlines",
                "HW Bitmaps",
                "Center ±2 Reflections"
            )
        } else {
            listOf(
                "Baked 3D Relief",
                "Center ±2 Reflections",
                "Unit Brushes"
            )
        }
        val resourceAudit = FullAppStressScoring.buildResourceAudit(
            phases = phases,
            baselineRamMb = baselineRamMb,
            finalRamMb = finalRamMb,
            javaHeapMaxMb = tracker.javaHeapMaxMb,
            cpuCores = tracker.cpuCores,
            displayRefreshHz = tracker.displayRefreshHz,
            deviceTotalRamMb = tracker.deviceTotalRamMb,
            minAvailRamMb = tracker.resolvedMinAvailRamMb(),
            activeGpuOffloadFeatures = activeGpuOffloadFeatures
        )
        val (overallScore, letterGrade) = FullAppStressScoring.computeOverallScoreAndGrade(
            phases = phases,
            leakSuspected = leakSuspected,
            wasAborted = wasAborted
        )
        val artworkAudit = PinpointTelemetry.collectArtworkAudit(limit = 5)
        val artworkOffenders = buildList {
            artworkAudit.topOversizedDecodes.forEach { rec ->
                add(
                    ArtworkDecodeOffender(
                        key = rec.key,
                        reason = "OVERSIZED",
                        detail = "${rec.widthPx}x${rec.heightPx} (${rec.sourceTag}, ${rec.decodeMs}ms)",
                        decodeMs = rec.decodeMs,
                        widthPx = rec.widthPx,
                        heightPx = rec.heightPx
                    )
                )
            }
            artworkAudit.topDuplicates.forEach { dup ->
                add(
                    ArtworkDecodeOffender(
                        key = dup.key,
                        reason = "DUPLICATE",
                        detail = "decoded at ${dup.sizes.size} sizes: ${dup.sizes.joinToString(", ")}"
                    )
                )
            }
            artworkAudit.topSlowDecodes.forEach { rec ->
                add(
                    ArtworkDecodeOffender(
                        key = rec.key,
                        reason = "SLOW",
                        detail = "${rec.decodeMs}ms (${rec.sourceTag}, ${rec.widthPx}x${rec.heightPx})",
                        decodeMs = rec.decodeMs,
                        widthPx = rec.widthPx,
                        heightPx = rec.heightPx
                    )
                )
            }
        }
        val recompositionHotspots = PinpointTelemetry.collectSessionRecompLeaderboard(limit = 8)
            .map { RecompositionHotspot(it.first, it.second) }
        val qualityInvariants = PinpointTelemetry.snapshotQualityInvariants().summaryBadges()
        val baselineContaminated = FullAppStressScoring.isBaselineRamContaminated(
            baselineRamMb = baselineRamMb,
            deviceTotalRamMb = tracker.deviceTotalRamMb
        )
        val baselineContaminationNote = if (baselineContaminated) {
            val wv = nativeRamPreflight?.webViewChromiumMb?.toInt() ?: 0
            val wvText = if (wv >= 40) " (includes ~${wv} MB WebView/Chromium)" else ""
            "Pre-run RAM started at ${baselineRamMb.toInt()} MB$wvText — phases graded on phase RAM delta."
        } else {
            null
        }
        val culprits = FullAppStressScoring.buildPinpointCulprits(
            phases = phases,
            audit = resourceAudit,
            nativeRamPreflight = nativeRamPreflight,
            nativeRamPeak = nativeRamPeak,
            sessionTopCpuThreads = sessionTopCpuThreads,
            artworkOffenders = artworkOffenders,
            recompositionHotspots = recompositionHotspots,
            baselineContaminated = baselineContaminated
        )
        val nowMs = System.currentTimeMillis()
        val formattedTs = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(nowMs))

        return FullAppStressReport(
            completedAtEpochMs = nowMs,
            formattedTimestamp = formattedTs,
            totalDurationMs = totalDurationMs,
            wasAborted = wasAborted,
            abortReason = abortReason,
            isDualScreenDevice = isDualScreen,
            overallScore = overallScore,
            letterGrade = letterGrade,
            avgFps = avgFps,
            avgJankPercent = avgJank,
            worstFrameMs = worstFrameMs,
            baselineRamMb = baselineRamMb,
            peakRamMb = peakRamMb,
            finalRamMb = finalRamMb,
            leakCheckSummary = leakCheckSummary,
            leakSuspected = leakSuspected,
            safetyBlocksTriggered = StressTestSafetyGuard.blockedAttemptCount,
            phases = phases,
            issues = issues.toList(),
            resourceAudit = resourceAudit,
            target = target,
            baselineContaminated = baselineContaminated,
            baselineContaminationNote = baselineContaminationNote,
            nativeRamPreflight = nativeRamPreflight,
            nativeRamPeak = nativeRamPeak,
            nativeRamPostGc = nativeRamPostGc,
            sessionTopCpuThreads = sessionTopCpuThreads,
            artworkOffenders = artworkOffenders,
            recompositionHotspots = recompositionHotspots,
            qualityInvariants = qualityInvariants,
            culprits = culprits,
            totalArtworkDecodes = artworkAudit.totalDecodes,
            artworkDiskDecodes = artworkAudit.diskDecodes,
            artworkMemoryHits = artworkAudit.memoryHits
        )
    }

    private suspend fun loadPreviousReport(): FullAppStressReport? = withContext(Dispatchers.IO) {
        runCatching {
            if (!lastRunFile.exists()) return@withContext null
            val obj = JSONObject(lastRunFile.readText())
            val issuesArr = obj.optJSONArray("issues") ?: JSONArray()
            val issues = buildList {
                for (i in 0 until issuesArr.length()) {
                    val item = issuesArr.optJSONObject(i) ?: continue
                    val phase = StressPhaseId.entries.firstOrNull { it.name == item.optString("phase") }
                        ?: StressPhaseId.PREFLIGHT
                    add(
                        StressRecordedIssue(
                            phase = phase,
                            severity = item.optString("severity", "WARN"),
                            summary = item.optString("summary", ""),
                            timestampMs = item.optLong("timestampMs", 0L)
                        )
                    )
                }
            }
            val phasesArr = obj.optJSONArray("phases") ?: JSONArray()
            val phases = buildList {
                for (i in 0 until phasesArr.length()) {
                    val p = phasesArr.optJSONObject(i) ?: continue
                    val phaseId = StressPhaseId.entries.firstOrNull { it.name == p.optString("phase") } ?: continue
                    val grade = StressPhaseGrade.entries.firstOrNull { it.name == p.optString("grade") }
                        ?: StressPhaseGrade.PASS
                    add(
                        StressPhaseResult(
                            phase = phaseId,
                            grade = grade,
                            durationMs = p.optLong("durationMs", 0L),
                            avgFps = p.optDouble("avgFps", 0.0).toFloat(),
                            jankPercent = p.optDouble("jankPercent", 0.0).toFloat(),
                            worstFrameMs = p.optDouble("worstFrameMs", 0.0).toFloat(),
                            peakRamMb = p.optDouble("peakRamMb", 0.0).toFloat(),
                            ramDeltaMb = p.optDouble("ramDeltaMb", 0.0).toFloat(),
                            avgCpuPercent = p.optDouble("avgCpuPercent", 0.0).toFloat(),
                            peakCpuPercent = p.optDouble("peakCpuPercent", 0.0).toFloat(),
                            avgGpuMs = p.optDouble("avgGpuMs", 0.0).toFloat(),
                            peakGpuMs = p.optDouble("peakGpuMs", 0.0).toFloat(),
                            peakGraphicsMb = p.optDouble("peakGraphicsMb", 0.0).toFloat()
                        )
                    )
                }
            }
            val auditObj = obj.optJSONObject("resourceAudit")
            val offloadArr = auditObj?.optJSONArray("activeGpuOffloadFeatures")
            val offloadFeatures = buildList {
                if (offloadArr != null) {
                    for (i in 0 until offloadArr.length()) {
                        offloadArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            val resourceAudit = com.kvn92.arcds.data.model.StressResourceAudit(
                avgCpuCorePercent = auditObj?.optDouble("avgCpuCorePercent", 0.0)?.toFloat() ?: 0f,
                peakCpuCorePercent = auditObj?.optDouble("peakCpuCorePercent", 0.0)?.toFloat() ?: 0f,
                avgCpuTotalCapacityPercent = auditObj?.optDouble("avgCpuTotalCapacityPercent", 0.0)?.toFloat() ?: 0f,
                peakCpuTotalCapacityPercent = auditObj?.optDouble("peakCpuTotalCapacityPercent", 0.0)?.toFloat() ?: 0f,
                cpuCores = auditObj?.optInt("cpuCores", 1) ?: 1,
                peakThreadCount = auditObj?.optInt("peakThreadCount", 0) ?: 0,
                avgGpuMs = auditObj?.optDouble("avgGpuMs", 0.0)?.toFloat() ?: 0f,
                peakGpuMs = auditObj?.optDouble("peakGpuMs", 0.0)?.toFloat() ?: 0f,
                avgGpuBudgetPercent = auditObj?.optDouble("avgGpuBudgetPercent", 0.0)?.toFloat() ?: 0f,
                peakGpuBudgetPercent = auditObj?.optDouble("peakGpuBudgetPercent", 0.0)?.toFloat() ?: 0f,
                avgGraphicsMb = auditObj?.optDouble("avgGraphicsMb", 0.0)?.toFloat() ?: 0f,
                peakGraphicsMb = auditObj?.optDouble("peakGraphicsMb", 0.0)?.toFloat() ?: 0f,
                avgSyncUploadMs = auditObj?.optDouble("avgSyncUploadMs", 0.0)?.toFloat() ?: 0f,
                displayRefreshHz = auditObj?.optDouble("displayRefreshHz", 60.0)?.toFloat() ?: 60f,
                baselineRamMb = obj.optDouble("baselineRamMb", 0.0).toFloat(),
                peakRamMb = obj.optDouble("peakRamMb", 0.0).toFloat(),
                finalRamMb = obj.optDouble("finalRamMb", 0.0).toFloat(),
                peakJavaHeapMb = auditObj?.optDouble("peakJavaHeapMb", 0.0)?.toFloat() ?: 0f,
                javaHeapMaxMb = auditObj?.optDouble("javaHeapMaxMb", 0.0)?.toFloat() ?: 0f,
                peakJavaHeapPercent = auditObj?.optDouble("peakJavaHeapPercent", 0.0)?.toFloat() ?: 0f,
                peakNativeHeapMb = auditObj?.optDouble("peakNativeHeapMb", 0.0)?.toFloat() ?: 0f,
                peakCoilCacheMb = auditObj?.optDouble("peakCoilCacheMb", 0.0)?.toFloat() ?: 0f,
                deviceTotalRamMb = auditObj?.optDouble("deviceTotalRamMb", 0.0)?.toFloat() ?: 0f,
                minAvailRamMb = auditObj?.optDouble("minAvailRamMb", 0.0)?.toFloat() ?: 0f,
                avgUiDrawMs = auditObj?.optDouble("avgUiDrawMs", 0.0)?.toFloat() ?: 0f,
                peakUiDrawMs = auditObj?.optDouble("peakUiDrawMs", 0.0)?.toFloat() ?: 0f,
                avgRenderThreadMs = auditObj?.optDouble("avgRenderThreadMs", 0.0)?.toFloat() ?: 0f,
                gpuOffloadSharePercent = auditObj?.optDouble("gpuOffloadSharePercent", 0.0)?.toFloat() ?: 0f,
                bottleneckClassification = auditObj?.optString("bottleneckClassification", "Balanced") ?: "Balanced",
                activeGpuOffloadFeatures = offloadFeatures
            )
            val savedTarget = StressTestTarget.entries.firstOrNull { it.name == obj.optString("target") }
                ?: StressTestTarget.FULL_SUITE
            FullAppStressReport(
                completedAtEpochMs = obj.optLong("completedAtEpochMs", 0L),
                formattedTimestamp = obj.optString("formattedTimestamp", ""),
                totalDurationMs = obj.optLong("totalDurationMs", 0L),
                wasAborted = obj.optBoolean("wasAborted", false),
                abortReason = obj.optString("abortReason", "").ifBlank { null },
                isDualScreenDevice = obj.optBoolean("isDualScreenDevice", false),
                overallScore = obj.optInt("overallScore", 0),
                letterGrade = obj.optString("letterGrade", "C"),
                avgFps = obj.optDouble("avgFps", 0.0).toFloat(),
                avgJankPercent = obj.optDouble("avgJankPercent", 0.0).toFloat(),
                worstFrameMs = obj.optDouble("worstFrameMs", 0.0).toFloat(),
                baselineRamMb = obj.optDouble("baselineRamMb", 0.0).toFloat(),
                peakRamMb = obj.optDouble("peakRamMb", 0.0).toFloat(),
                finalRamMb = obj.optDouble("finalRamMb", 0.0).toFloat(),
                leakCheckSummary = obj.optString("leakCheckSummary", ""),
                leakSuspected = obj.optBoolean("leakSuspected", false),
                safetyBlocksTriggered = obj.optInt("safetyBlocksTriggered", 0),
                phases = phases,
                issues = issues,
                resourceAudit = resourceAudit,
                target = savedTarget
            )
        }.getOrNull()
    }

    private fun serializeRamBreakdown(snap: NativeRamBreakdown?): JSONObject? {
        if (snap == null) return null
        return JSONObject().apply {
            put("label", snap.label)
            put("totalPssMb", snap.totalPssMb.toDouble())
            put("webViewChromiumMb", snap.webViewChromiumMb.toDouble())
            put("gpuGrallocKgslMb", snap.gpuGrallocKgslMb.toDouble())
            put("skiaHwuiNativeHeapMb", snap.skiaHwuiNativeHeapMb.toDouble())
            put("bitmapsAshmemMb", snap.bitmapsAshmemMb.toDouble())
            put("artDexCodeMb", snap.artDexCodeMb.toDouble())
            put("sqliteRoomMb", snap.sqliteRoomMb.toDouble())
            put("otherMb", snap.otherMb.toDouble())
            put("parsedFromSmaps", snap.parsedFromSmaps)
        }
    }

    private suspend fun persistReportAndLog(
        rawReport: FullAppStressReport,
        delta: com.kvn92.arcds.data.model.StressRunDelta?
    ): Pair<FullAppStressReport, String?> = withContext(Dispatchers.IO) {
        val publicLogsDir = runCatching {
            android.os.Environment.getExternalStorageDirectory()?.let { ext ->
                File(ext, "${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}").apply {
                    if (!exists()) mkdirs()
                }
            }?.takeIf { it.exists() && it.canWrite() }
        }.getOrNull() ?: runCatching {
            appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.apply { mkdirs() }
        }.getOrNull() ?: privateLogsDir

        val folderName = NativeSystemProbes.formatDatedStressFolderName(
            epochMs = rawReport.completedAtEpochMs,
            targetSlug = rawReport.target.folderSlug
        )
        val runFolder = File(publicLogsDir, folderName).apply {
            runCatching { if (!exists()) mkdirs() }
        }
        val runDisplayDir = if (publicLogsDir.absolutePath.endsWith("/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}")) {
            "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}/$folderName"
        } else {
            runFolder.absolutePath
        }
        val report = rawReport.copy(runFolderPath = runDisplayDir)
        val audit = report.resourceAudit

        val root = JSONObject().apply {
            put("target", report.target.name)
            put("runFolderPath", report.runFolderPath)
            put("completedAtEpochMs", report.completedAtEpochMs)
            put("formattedTimestamp", report.formattedTimestamp)
            put("totalDurationMs", report.totalDurationMs)
            put("wasAborted", report.wasAborted)
            put("abortReason", report.abortReason ?: "")
            put("isDualScreenDevice", report.isDualScreenDevice)
            put("overallScore", report.overallScore)
            put("letterGrade", report.letterGrade)
            put("avgFps", report.avgFps.toDouble())
            put("avgJankPercent", report.avgJankPercent.toDouble())
            put("worstFrameMs", report.worstFrameMs.toDouble())
            put("baselineRamMb", report.baselineRamMb.toDouble())
            put("peakRamMb", report.peakRamMb.toDouble())
            put("finalRamMb", report.finalRamMb.toDouble())
            put("baselineContaminated", report.baselineContaminated)
            put("baselineContaminationNote", report.baselineContaminationNote ?: "")
            put("leakCheckSummary", report.leakCheckSummary)
            put("leakSuspected", report.leakSuspected)
            put("safetyBlocksTriggered", report.safetyBlocksTriggered)
            put(
                "resourceAudit",
                JSONObject().apply {
                    put("avgCpuCorePercent", audit.avgCpuCorePercent.toDouble())
                    put("peakCpuCorePercent", audit.peakCpuCorePercent.toDouble())
                    put("avgCpuTotalCapacityPercent", audit.avgCpuTotalCapacityPercent.toDouble())
                    put("peakCpuTotalCapacityPercent", audit.peakCpuTotalCapacityPercent.toDouble())
                    put("cpuCores", audit.cpuCores)
                    put("peakThreadCount", audit.peakThreadCount)
                    put("cpuStatus", audit.cpuStatus.name)
                    put("heaviestCpuPhase", audit.heaviestCpuPhase?.name ?: "")
                    put("avgGpuMs", audit.avgGpuMs.toDouble())
                    put("peakGpuMs", audit.peakGpuMs.toDouble())
                    put("avgGpuBudgetPercent", audit.avgGpuBudgetPercent.toDouble())
                    put("peakGpuBudgetPercent", audit.peakGpuBudgetPercent.toDouble())
                    put("avgGraphicsMb", audit.avgGraphicsMb.toDouble())
                    put("peakGraphicsMb", audit.peakGraphicsMb.toDouble())
                    put("avgSyncUploadMs", audit.avgSyncUploadMs.toDouble())
                    put("displayRefreshHz", audit.displayRefreshHz.toDouble())
                    put("gpuStatus", audit.gpuStatus.name)
                    put("heaviestGpuPhase", audit.heaviestGpuPhase?.name ?: "")
                    put("peakJavaHeapMb", audit.peakJavaHeapMb.toDouble())
                    put("javaHeapMaxMb", audit.javaHeapMaxMb.toDouble())
                    put("peakJavaHeapPercent", audit.peakJavaHeapPercent.toDouble())
                    put("peakNativeHeapMb", audit.peakNativeHeapMb.toDouble())
                    put("peakCoilCacheMb", audit.peakCoilCacheMb.toDouble())
                    put("deviceTotalRamMb", audit.deviceTotalRamMb.toDouble())
                    put("minAvailRamMb", audit.minAvailRamMb.toDouble())
                    put("ramStatus", audit.ramStatus.name)
                    put("heaviestRamPhase", audit.heaviestRamPhase?.name ?: "")
                    put("avgUiDrawMs", audit.avgUiDrawMs.toDouble())
                    put("peakUiDrawMs", audit.peakUiDrawMs.toDouble())
                    put("avgRenderThreadMs", audit.avgRenderThreadMs.toDouble())
                    put("gpuOffloadSharePercent", audit.gpuOffloadSharePercent.toDouble())
                    put("bottleneckClassification", audit.bottleneckClassification)
                    val offloadJsonArr = JSONArray()
                    audit.activeGpuOffloadFeatures.forEach { offloadJsonArr.put(it) }
                    put("activeGpuOffloadFeatures", offloadJsonArr)
                    val hintsArr = JSONArray()
                    audit.optimizationHints.forEach { hintsArr.put(it) }
                    put("optimizationHints", hintsArr)
                }
            )
            val phasesJson = JSONArray()
            report.phases.forEach { p ->
                phasesJson.put(
                    JSONObject().apply {
                        put("phase", p.phase.name)
                        put("grade", p.grade.name)
                        put("durationMs", p.durationMs)
                        put("avgFps", p.avgFps.toDouble())
                        put("jankPercent", p.jankPercent.toDouble())
                        put("worstFrameMs", p.worstFrameMs.toDouble())
                        put("peakRamMb", p.peakRamMb.toDouble())
                        put("ramDeltaMb", p.ramDeltaMb.toDouble())
                        put("avgCpuPercent", p.avgCpuPercent.toDouble())
                        put("peakCpuPercent", p.peakCpuPercent.toDouble())
                        put("avgGpuMs", p.avgGpuMs.toDouble())
                        put("peakGpuMs", p.peakGpuMs.toDouble())
                        put("peakGraphicsMb", p.peakGraphicsMb.toDouble())
                        put("avgAnimMs", p.avgAnimMs.toDouble())
                        put("avgLayoutMs", p.avgLayoutMs.toDouble())
                        put("avgDrawMs", p.avgDrawMs.toDouble())
                        put("avgSyncUploadMs", p.avgSyncUploadMs.toDouble())
                        put("avgCmdIssueMs", p.avgCmdIssueMs.toDouble())
                        put("companionAvgFrameMs", p.companionAvgFrameMs.toDouble())
                        put("companionJankPercent", p.companionJankPercent.toDouble())
                        put("companionWorstFrameMs", p.companionWorstFrameMs.toDouble())
                        put("notes", p.notes)
                    }
                )
            }
            put("phases", phasesJson)

            val culpritsJson = JSONArray()
            report.culprits.forEach { c ->
                culpritsJson.put(
                    JSONObject().apply {
                        put("rank", c.rank)
                        put("category", c.category)
                        put("severity", c.severity)
                        put("title", c.title)
                        put("evidence", c.evidence)
                        put("actionHint", c.actionHint)
                    }
                )
            }
            put("culprits", culpritsJson)

            val nativeRamJson = JSONObject().apply {
                serializeRamBreakdown(report.nativeRamPreflight)?.let { put("preflight", it) }
                serializeRamBreakdown(report.nativeRamPeak)?.let { put("peak", it) }
                serializeRamBreakdown(report.nativeRamPostGc)?.let { put("postGc", it) }
            }
            put("nativeRamMap", nativeRamJson)

            val threadsJson = JSONArray()
            report.sessionTopCpuThreads.forEach { t ->
                threadsJson.put(
                    JSONObject().apply {
                        put("tid", t.tid)
                        put("threadName", t.threadName)
                        put("cpuCorePercent", t.cpuCorePercent.toDouble())
                        put("cpuTimeMs", t.cpuTimeMs.toDouble())
                    }
                )
            }
            put("topCpuThreads", threadsJson)

            val offendersJson = JSONArray()
            report.artworkOffenders.forEach { o ->
                offendersJson.put(
                    JSONObject().apply {
                        put("key", o.key)
                        put("reason", o.reason)
                        put("detail", o.detail)
                    }
                )
            }
            put("artworkOffenders", offendersJson)

            val recompJson = JSONArray()
            report.recompositionHotspots.forEach { r ->
                recompJson.put(
                    JSONObject().apply {
                        put("componentName", r.componentName)
                        put("count", r.count)
                    }
                )
            }
            put("recompositionHotspots", recompJson)

            val issuesJson = JSONArray()
            report.issues.forEach { issue ->
                issuesJson.put(
                    JSONObject().apply {
                        put("phase", issue.phase.name)
                        put("severity", issue.severity)
                        put("summary", issue.summary)
                        put("timestampMs", issue.timestampMs)
                    }
                )
            }
            put("issues", issuesJson)
        }
        runCatching {
            if (!privateLogsDir.exists()) privateLogsDir.mkdirs()
            lastRunFile.writeText(root.toString(2))
        }

        val pinpointText = FullAppStressScoring.formatPinpointReport(report, delta)
        val details = buildString {
            appendLine("target=${report.target.displayLabel} grade=${report.letterGrade} score=${report.overallScore}/100 durationMs=${report.totalDurationMs}")
            appendLine("runFolder=$runDisplayDir")
            appendLine("avgFps=${String.format(Locale.US, "%.1f", report.avgFps)} avgJankPct=${String.format(Locale.US, "%.1f", report.avgJankPercent)}% worstFrameMs=${String.format(Locale.US, "%.1f", report.worstFrameMs)}")
            appendLine("ramBaselineMb=${report.baselineRamMb.toInt()} ramPeakMb=${report.peakRamMb.toInt()} ramFinalMb=${report.finalRamMb.toInt()} leakSuspected=${report.leakSuspected}")
            appendLine("CPU [${audit.cpuStatus.label}]: avg=${String.format(Locale.US, "%.1f", audit.avgCpuCorePercent)}% peak=${String.format(Locale.US, "%.1f", audit.peakCpuCorePercent)}% (1-core) | totalAvg=${String.format(Locale.US, "%.1f", audit.avgCpuTotalCapacityPercent)}% (${audit.cpuCores} cores) peakThreads=${audit.peakThreadCount} hotspot=${audit.heaviestCpuPhase?.shortLabel ?: "N/A"}")
            appendLine("GPU [${audit.gpuStatus.label}]: avg=${String.format(Locale.US, "%.2f", audit.avgGpuMs)}ms peak=${String.format(Locale.US, "%.2f", audit.peakGpuMs)}ms budget=${String.format(Locale.US, "%.0f", audit.avgGpuBudgetPercent)}%@${audit.displayRefreshHz.toInt()}Hz | vramAvg=${audit.avgGraphicsMb.toInt()}MB vramPeak=${audit.peakGraphicsMb.toInt()}MB syncAvg=${String.format(Locale.US, "%.2f", audit.avgSyncUploadMs)}ms hotspot=${audit.heaviestGpuPhase?.shortLabel ?: "N/A"}")
            appendLine("PIPELINE [${audit.bottleneckClassification}]: uiAvg=${String.format(Locale.US, "%.2f", audit.avgUiDrawMs)}ms uiPeak=${String.format(Locale.US, "%.2f", audit.peakUiDrawMs)}ms syncAvg=${String.format(Locale.US, "%.2f", audit.avgSyncUploadMs)}ms rtAvg=${String.format(Locale.US, "%.2f", audit.avgRenderThreadMs)}ms gpuShare=${String.format(Locale.US, "%.0f", audit.gpuOffloadSharePercent)}% offloads=[${audit.activeGpuOffloadFeatures.joinToString(", ")}]")
            appendLine("RAM [${audit.ramStatus.label}]: pssPeak=${audit.peakRamMb.toInt()}MB/${audit.deviceTotalRamMb.toInt()}MB minAvail=${audit.minAvailRamMb.toInt()}MB | javaPeak=${audit.peakJavaHeapMb.toInt()}MB (${String.format(Locale.US, "%.0f", audit.peakJavaHeapPercent)}%) nativePeak=${audit.peakNativeHeapMb.toInt()}MB coilPeak=${audit.peakCoilCacheMb.toInt()}MB hotspot=${audit.heaviestRamPhase?.shortLabel ?: "N/A"}")
            appendLine("leakAudit=${report.leakCheckSummary}")
            appendLine("safetyBlocksTriggered=${report.safetyBlocksTriggered} issues=${report.issues.size}")
            if (delta != null) {
                appendLine("deltaVsPrevious(${delta.previousTimestamp}): score=${delta.scoreDelta} fps=${FullAppStressScoring.formatSignedDelta(delta.avgFpsDelta, "")} cpuPeak=${FullAppStressScoring.formatSignedDelta(delta.peakCpuPercentDelta, "%", 0)} gpuAvg=${FullAppStressScoring.formatSignedDelta(delta.avgGpuMsDelta, "ms")} vramPeak=${FullAppStressScoring.formatSignedDelta(delta.peakGraphicsMbDelta, "MB", 0)} peakRam=${FullAppStressScoring.formatSignedDelta(delta.peakRamMbDelta, "MB", 0)}")
            }
            if (audit.optimizationHints.isNotEmpty()) {
                appendLine()
                appendLine("Optimization Hints:")
                audit.optimizationHints.forEach { hint -> appendLine("  * $hint") }
            }
            appendLine()
            report.phases.forEach { p ->
                appendLine("  [${p.grade.label}] ${p.phase.stepNumber}.${p.phase.shortLabel} fps=${String.format(Locale.US, "%.1f", p.avgFps)} jank=${String.format(Locale.US, "%.1f", p.jankPercent)}% worst=${p.worstFrameMs.toInt()}ms cpu=${p.avgCpuPercent.toInt()}/${p.peakCpuPercent.toInt()}% gpu=${String.format(Locale.US, "%.1f", p.avgGpuMs)}ms(${p.gpuBudgetPercent.toInt()}%) vram=${p.peakGraphicsMb.toInt()}MB ram=${p.peakRamMb.toInt()}MB java=${p.peakJavaHeapPercent.toInt()}% native=${p.peakNativeHeapMb.toInt()}MB :: ${p.notes}")
            }
            if (report.issues.isNotEmpty()) {
                appendLine()
                appendLine("Recorded Issues (${report.issues.size}):")
                report.issues.forEach { issue ->
                    appendLine("  - [${issue.severity}] ${issue.phase.shortLabel}: ${issue.summary}")
                }
            }
        }.trimEnd()

        developerLogRecorder.recordInfo(
            source = "StressTest",
            summary = "FULL_APP_STRESS_DONE target=${report.target.folderSlug} grade=${report.letterGrade} (${report.overallScore}/100) avgFps=${String.format(Locale.US, "%.1f", report.avgFps)} cpu=${audit.avgCpuCorePercent.toInt()}% gpu=${String.format(Locale.US, "%.1f", audit.avgGpuMs)}ms vram=${audit.peakGraphicsMb.toInt()}MB peakRam=${report.peakRamMb.toInt()}MB folder=$folderName",
            details = pinpointText
        )

        // Write ALL stress test artifacts into the dated & timed subfolder inside /ArcDS/logs/
        runCatching {
            if (!runFolder.exists()) runFolder.mkdirs()
            File(runFolder, PINPOINT_REPORT_FILE_NAME).writeText(pinpointText, Charsets.UTF_8)
            File(runFolder, RUN_JSON_FILE_NAME).writeText(root.toString(2), Charsets.UTF_8)
            File(runFolder, RUN_REPORT_TEXT_FILE_NAME).writeText(
                buildString {
                    appendLine("# ArcDS Surgical Stress Test Scorecard (${report.formattedTimestamp})")
                    append(details)
                },
                Charsets.UTF_8
            )
        }
        runCatching {
            performanceTelemetryRecorder.writePerformanceLogToFile(
                targetFile = File(runFolder, PERF_LOG_FILE_NAME),
                displayDir = runDisplayDir
            )
        }
        runCatching {
            exportDiagnosticBundleToFileAction(
                File(runFolder, DIAGNOSTICS_BUNDLE_FILE_NAME),
                runDisplayDir
            )
        }
        report to "Saved to $runDisplayDir/"
    }

    companion object {
        private const val LAST_RUN_FILE_NAME = "stress_test_last_run.json"
        private const val PINPOINT_REPORT_FILE_NAME = "stress_pinpoint_report.txt"
        private const val RUN_JSON_FILE_NAME = "stress_test_run.json"
        private const val RUN_REPORT_TEXT_FILE_NAME = "stress_test_report.txt"
        private const val PERF_LOG_FILE_NAME = "performance_metrics.log"
        private const val DIAGNOSTICS_BUNDLE_FILE_NAME = "diagnostics_bundle.txt"
    }
}
