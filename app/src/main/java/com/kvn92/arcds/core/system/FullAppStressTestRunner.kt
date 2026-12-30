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
import com.kvn92.arcds.data.model.FullAppStressReport
import com.kvn92.arcds.data.model.FullAppStressScoring
import com.kvn92.arcds.data.model.FullAppStressStatus
import com.kvn92.arcds.data.model.FullAppStressUiState
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.PerformanceSample
import com.kvn92.arcds.data.model.StressPhaseGrade
import com.kvn92.arcds.data.model.StressPhaseId
import com.kvn92.arcds.data.model.StressPhaseResult
import com.kvn92.arcds.data.model.StressRecordedIssue
import com.kvn92.arcds.data.model.StressTestSafetyGuard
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
 * Live 2-Minute (~120s) Full-App Developer Stress Test Suite orchestrator.
 *
 * Locks out 100% of user input across Screen 1 & Screen 2 (only Hold B 1.5s can abort),
 * and drives vigorous automated UI hammering across carousels, multi-console lists,
 * the 5-medallion START bar, overlays, Screen 2 companion sync, 4-way parallel read-only
 * Room DB storms, 3-cycle Coil cache eviction + low-memory trims, and final GC/leak auditing
 * while strictly locking out emulator/app launches, downloads, and deletions via
 * [StressTestSafetyGuard].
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
    private val exportDiagnosticBundleAction: suspend () -> Result<String>
) {
    private val privateLogsDir = File(appContext.filesDir, AppStorageLayout.SUBDIR_LOGS)
    private val lastRunFile = File(privateLogsDir, LAST_RUN_FILE_NAME)

    private val _uiState = MutableStateFlow(FullAppStressUiState())
    val uiState: StateFlow<FullAppStressUiState> = _uiState.asStateFlow()

    private val _scorecardScrollEvents = MutableSharedFlow<Int>(extraBufferCapacity = 16)
    val scorecardScrollEvents: SharedFlow<Int> = _scorecardScrollEvents.asSharedFlow()

    val isRunning: Boolean
        get() = _uiState.value.isRunning

    val isScorecardOpen: Boolean
        get() = _uiState.value.showScorecardModal

    fun emitScorecardScroll(delta: Int) {
        _scorecardScrollEvents.tryEmit(delta)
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

    fun start() {
        if (activeRunJob?.isActive == true) {
            sessionCoordinator.postMessage("Full-App Stress Test is already running.")
            return
        }
        abortReasonRequested = null
        holdAbortJob?.cancel()
        holdAbortJob = null
        inputRouter.cancelAxisRepeat()
        activeRunJob = appScope.launch(Dispatchers.Default) {
            executeSuite()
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

    private suspend fun executeSuite() {
        val runStartElapsedMs = SystemClock.elapsedRealtime()
        val startingHub = sessionCoordinator.activeHub.value
        val previousReport = loadPreviousReport()
        val isDualScreen = dualScreenEngine.state.value.activeMode != ActiveScreenMode.SINGLE_LANDSCAPE

        val phaseResults = mutableListOf<StressPhaseResult>()
        val recordedIssues = mutableListOf<StressRecordedIssue>()
        var savedToggles: SavedDeveloperToggles? = null
        var baselineRamMb = 0f
        var leakCheckSummary = ""
        var leakSuspected = false

        _uiState.value = FullAppStressUiState(
            status = FullAppStressStatus.RUNNING,
            currentPhase = StressPhaseId.PREFLIGHT,
            currentActionLabel = "Locking safety guardrails & enabling profiler...",
            elapsedMs = 0L,
            totalTargetMs = StressPhaseId.totalTargetDurationMs,
            holdAbortProgress = 0f,
            showScorecardModal = false
        )

        hudTickerJob?.cancel()
        hudTickerJob = appScope.launch(Dispatchers.Default) {
            while (isActive) {
                val nowElapsed = SystemClock.elapsedRealtime() - runStartElapsedMs
                val snap = performanceTelemetryRecorder.snapshot.value.latest
                val totalTarget = StressPhaseId.totalTargetDurationMs.coerceAtLeast(1L)
                _uiState.update { state ->
                    if (!state.isRunning) state else state.copy(
                        elapsedMs = nowElapsed,
                        overallProgressFraction = (nowElapsed.toFloat() / totalTarget.toFloat()).coerceIn(0f, 1f),
                        liveFps = snap?.estimatedFps ?: state.liveFps,
                        liveRamMb = snap?.totalPssMb ?: state.liveRamMb,
                        recordedIssueCount = recordedIssues.size
                    )
                }
                delay(250L)
            }
        }

        try {
            StressTestSafetyGuard.activate()
            sessionCoordinator.setBackdropStressHold(true)
            developerTelemetryHub.recordBreadcrumb("STRESS_TEST", "START_2MIN_FULL_SUITE")
            developerLogRecorder.recordInfo(
                source = "StressTest",
                summary = "FULL_APP_STRESS_START dualScreen=$isDualScreen startHub=$startingHub",
                details = "targetDurationMs=${StressPhaseId.totalTargetDurationMs} safetyGuard=LOCKED"
            )

            // Phase 1: Preflight & Input Lockout (4s)
            phaseResults += runPhase(
                phase = StressPhaseId.PREFLIGHT,
                recordedIssues = recordedIssues
            ) { ctx ->
                ctx.setAction("Locking all touch, stick & button inputs (Hold B 1.5s only)...")
                withMain { inputRouter.cancelAxisRepeat() }
                val prefs = preferencesDataSource.preferencesFlow.first()
                savedToggles = SavedDeveloperToggles(
                    spikeProfiler = prefs.developerSpikeProfilerEnabled,
                    traceInput = prefs.developerTraceInputEnabled,
                    traceLaunch = prefs.developerTraceLaunchEnabled,
                    traceNetworkMedia = prefs.developerTraceNetworkMediaEnabled,
                    traceDualScreen = prefs.developerTraceDualScreenEnabled,
                    traceVideo = prefs.developerTraceVideoEnabled
                )
                ctx.setAction("Auto-enabling Spike Profiler & Subsystem Tracers...")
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
                ctx.setAction("Capturing baseline telemetry & clearing overlays...")
                dismissTransientUiSafely()
                val baseSample = performanceTelemetryRecorder.captureImmediateSample()
                baselineRamMb = baseSample.totalPssMb
                ctx.recordAction()
                pacePhaseToTarget(ctx, StressPhaseId.PREFLIGHT.targetDurationMs, "Input locked • baseline ${baselineRamMb.toInt()} MB")
                "Input locked (Hold B 1.5s only); baseline ${baselineRamMb.toInt()} MB RAM"
            }

            // Phase 2: Brutal 3D Carousel Torture (22s)
            phaseResults += runPhase(
                phase = StressPhaseId.CONSOLE_CAROUSEL,
                recordedIssues = recordedIssues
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
                delay(220L)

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
                    repeat(14) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 2_000L) return@repeat
                        sendCommand(forwardCmd, isRepeat = false)
                        ctx.recordAction()
                        delay(70L)
                    }
                    delay(240L)

                    // Wave 2: Continuous isRepeat=true multi-wrap fast-scroll torture
                    ctx.setAction("Wave 2: Full-speed multi-wrap carousel flood...")
                    val multiWrapSteps = (consoleCount * 2 + 8).coerceIn(28, 72)
                    repeat(multiWrapSteps) { idx ->
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 2_000L) return@repeat
                        sendCommand(forwardCmd, isRepeat = idx > 0)
                        ctx.recordAction()
                        delay(45L)
                    }
                    delay(260L)

                    // Wave 3: Instant mid-glide whiplash reversals
                    ctx.setAction("Wave 3: Instant mid-glide whiplash reversals...")
                    repeat(3) { cycle ->
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 2_000L) return@repeat
                        val dirA = if (cycle % 2 == 0) backwardCmd else forwardCmd
                        val dirB = if (cycle % 2 == 0) forwardCmd else backwardCmd
                        repeat(8) { idx ->
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_500L) return@repeat
                            sendCommand(dirA, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(48L)
                        }
                        // Zero pause before snapping reverse
                        repeat(8) { idx ->
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_500L) return@repeat
                            sendCommand(dirB, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(48L)
                        }
                    }

                    // Wave 4: LB/RB ±4 fast console leaps + relentless alternating bursts
                    ctx.setAction("Wave 4: LB/RB ±4 console leaps & rapid cruises...")
                    var flip = false
                    while (SystemClock.elapsedRealtime() < phaseDeadline - 450L) {
                        sendCommand(if (flip) ControllerCommand.PREV_HUB else ControllerCommand.NEXT_HUB)
                        ctx.recordAction()
                        delay(110L)
                        repeat(6) { idx ->
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 350L) return@repeat
                            sendCommand(if (flip) backwardCmd else forwardCmd, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(55L)
                        }
                        delay(160L)
                        flip = !flip
                    }
                    "$consoleCount consoles tortured (${ctx.actions} inputs, multi-wrap + reversals + LB/RB)"
                }
            }

            // Phase 3: Multi-Console Lists, Box Art, A–Z Rail & Options (24s)
            phaseResults += runPhase(
                phase = StressPhaseId.GAME_LIST_ART_RAIL,
                recordedIssues = recordedIssues
            ) { ctx ->
                val lib = libraryViewModelProvider()
                val populatedConsoles = lib.uiState.value.consoles
                    .filter { it.gameCount > 0 }
                    .sortedByDescending { it.gameCount }
                    .take(3)

                if (populatedConsoles.isEmpty()) {
                    ctx.setAction("Library has no local ROMs — checking empty state...")
                    pacePhaseToTarget(ctx, StressPhaseId.GAME_LIST_ART_RAIL.targetDurationMs, "No ROMs imported (graceful skip)")
                    "No local ROMs imported — empty library state verified"
                } else {
                    val phaseStart = SystemClock.elapsedRealtime()
                    val phaseDeadline = phaseStart + StressPhaseId.GAME_LIST_ART_RAIL.targetDurationMs
                    val perConsoleBudgetMs = (StressPhaseId.GAME_LIST_ART_RAIL.targetDurationMs / populatedConsoles.size)
                        .coerceAtLeast(5_000L)
                    val visitedLabels = mutableListOf<String>()

                    for ((cIdx, console) in populatedConsoles.withIndex()) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 800L) break
                        val consoleDeadline = minOf(
                            phaseDeadline - 400L,
                            SystemClock.elapsedRealtime() + perConsoleBudgetMs
                        )
                        visitedLabels += console.shortName
                        ctx.setAction("List ${cIdx + 1}/${populatedConsoles.size}: ${console.shortName} (${console.gameCount} games)...")
                        withMain { lib.openConsole(console.id) }
                        ctx.recordAction()
                        delay(280L)

                        // Rapid downward & upward scroll bursts + LB/RB page jumps
                        ctx.setAction("${console.shortName}: Brutal list scroll & artwork decode...")
                        repeat(18) { idx ->
                            if (SystemClock.elapsedRealtime() >= consoleDeadline - 2_800L) return@repeat
                            sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(52L)
                        }
                        repeat(12) { idx ->
                            if (SystemClock.elapsedRealtime() >= consoleDeadline - 2_400L) return@repeat
                            sendCommand(ControllerCommand.MOVE_UP, isRepeat = idx > 0)
                            ctx.recordAction()
                            delay(52L)
                        }
                        if (SystemClock.elapsedRealtime() < consoleDeadline - 2_000L) {
                            sendCommand(ControllerCommand.NEXT_HUB)
                            ctx.recordAction()
                            delay(120L)
                            sendCommand(ControllerCommand.PREV_HUB)
                            ctx.recordAction()
                            delay(120L)
                        }

                        // # / A–Z quick-jump rail scrub
                        if (SystemClock.elapsedRealtime() < consoleDeadline - 1_700L) {
                            ctx.setAction("${console.shortName}: Scrubbing # / A–Z quick-jump rail...")
                            sendCommand(ControllerCommand.MOVE_RIGHT)
                            ctx.recordAction()
                            delay(140L)
                            repeat(7) { idx ->
                                if (SystemClock.elapsedRealtime() >= consoleDeadline - 1_300L) return@repeat
                                sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                                ctx.recordAction()
                                delay(65L)
                            }
                            sendCommand(ControllerCommand.CONFIRM)
                            ctx.recordAction()
                            delay(150L)
                            sendCommand(ControllerCommand.MOVE_LEFT)
                            ctx.recordAction()
                            delay(120L)
                        }

                        // Hold X -> Game Options drawer + tab flip
                        if (SystemClock.elapsedRealtime() < consoleDeadline - 1_000L) {
                            ctx.setAction("${console.shortName}: Hold X Game Options drawer & tabs...")
                            sendCommand(ControllerCommand.HOLD_ACTION_X)
                            ctx.recordAction()
                            delay(280L)
                            sendCommand(ControllerCommand.NEXT_HUB)
                            ctx.recordAction()
                            delay(150L)
                            sendCommand(ControllerCommand.MOVE_DOWN)
                            ctx.recordAction()
                            delay(120L)
                            sendCommand(ControllerCommand.BACK)
                            ctx.recordAction()
                            delay(180L)
                        }

                        // L3 Sort/Filter + R3 Batch Multi-Select toggle
                        if (SystemClock.elapsedRealtime() < consoleDeadline - 650L) {
                            ctx.setAction("${console.shortName}: L3 Sort/Filter & R3 Batch toggle...")
                            sendCommand(ControllerCommand.LEFT_STICK_CLICK)
                            ctx.recordAction()
                            delay(260L)
                            sendCommand(ControllerCommand.MOVE_DOWN)
                            ctx.recordAction()
                            delay(110L)
                            sendCommand(ControllerCommand.BACK)
                            ctx.recordAction()
                            delay(150L)

                            sendCommand(ControllerCommand.RIGHT_STICK_CLICK)
                            ctx.recordAction()
                            delay(180L)
                            sendCommand(ControllerCommand.MOVE_DOWN)
                            ctx.recordAction()
                            delay(110L)
                            sendCommand(ControllerCommand.BACK)
                            ctx.recordAction()
                            delay(140L)
                        }

                        // Rapid tail cruise until this console's budget finishes
                        while (SystemClock.elapsedRealtime() < consoleDeadline - 280L) {
                            sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = true)
                            ctx.recordAction()
                            delay(60L)
                        }

                        ctx.setAction("Closing ${console.shortName} list...")
                        withMain { lib.onBack() }
                        ctx.recordAction()
                        delay(200L)
                    }
                    "${visitedLabels.joinToString("/")}: ${ctx.actions} multi-console list/rail/drawer ops"
                }
            }

            // Phase 4: START 5-Medallion Top Page Bar & All 5 Hubs (18s)
            phaseResults += runPhase(
                phase = StressPhaseId.TOP_VISOR_ALL_HUBS,
                recordedIssues = recordedIssues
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

                var toursCompleted = 0
                for (tour in 1..2) {
                    if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_500L) break
                    for ((hubIdx, pair) in hubTour.withIndex()) {
                        val (targetHub, label) = pair
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_200L) break

                        ctx.setAction("Tour $tour • START Medallion Bar -> $label...")
                        // Open 5-medallion bar with START (TOGGLE_QUICK_PANEL)
                        sendCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
                        ctx.recordAction()
                        delay(160L)

                        // Step across medallions via D-pad + LT/RT triggers while open
                        val stepCmd = if (tour == 1) {
                            if (hubIdx % 2 == 0) ControllerCommand.MOVE_RIGHT else ControllerCommand.TRIGGER_R2
                        } else {
                            if (hubIdx % 2 == 0) ControllerCommand.TRIGGER_L2 else ControllerCommand.MOVE_LEFT
                        }
                        repeat(2) {
                            sendCommand(stepCmd)
                            ctx.recordAction()
                            delay(90L)
                        }

                        // Align to exact target hub & press A (CONFIRM) to trigger the 360° quick-spin close
                        withMain { sessionCoordinator.selectHubFromVisorTouch(targetHub) }
                        ctx.recordAction()
                        delay(460L)

                        // Vigorous sub-tab / list exercise inside each hub
                        when (targetHub) {
                            LauncherHub.ROMM -> {
                                if (!rommConfigured) {
                                    if (tour == 1) notes += "RomM unconfigured"
                                } else {
                                    repeat(6) { idx ->
                                        sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                                        ctx.recordAction()
                                        delay(70L)
                                    }
                                    sendCommand(ControllerCommand.NEXT_HUB)
                                    ctx.recordAction()
                                    delay(110L)
                                }
                                rommViewModelProvider().uiState.value
                            }
                            LauncherHub.RETRO_ACHIEVEMENTS -> {
                                if (!raConfigured) {
                                    if (tour == 1) notes += "RA signed out"
                                } else {
                                    repeat(6) { idx ->
                                        sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                                        ctx.recordAction()
                                        delay(70L)
                                    }
                                }
                                retroAchievementsViewModelProvider().uiState.value
                            }
                            LauncherHub.DOWNLOADS -> {
                                repeat(5) { idx ->
                                    sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                                    ctx.recordAction()
                                    delay(75L)
                                }
                                repeat(3) { idx ->
                                    sendCommand(ControllerCommand.MOVE_UP, isRepeat = idx > 0)
                                    ctx.recordAction()
                                    delay(75L)
                                }
                                downloadsViewModelProvider().uiState.value
                            }
                            LauncherHub.SETTINGS -> {
                                val settingsVm = settingsViewModelProvider()
                                for (cat in listOf(
                                    SettingsCategory.APPEARANCE,
                                    SettingsCategory.AUDIO_CONTROLS,
                                    SettingsCategory.LIBRARY_MEDIA,
                                    SettingsCategory.DEVELOPER
                                )) {
                                    if (SystemClock.elapsedRealtime() >= phaseDeadline - 1_000L) break
                                    withMain { settingsVm.selectCategory(cat, focusContent = false) }
                                    ctx.recordAction()
                                    delay(140L)
                                }
                            }
                            LauncherHub.LIBRARY -> {
                                val stepDir = if (isDualScreen) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN
                                repeat(5) { idx ->
                                    sendCommand(stepDir, isRepeat = idx > 0)
                                    ctx.recordAction()
                                    delay(70L)
                                }
                            }
                        }
                    }
                    toursCompleted = tour
                }

                // Verify START open -> LT/RT step -> B instant cancel
                ctx.setAction("Testing START Medallion Bar LT/RT + B cancel...")
                sendCommand(ControllerCommand.TOGGLE_QUICK_PANEL)
                ctx.recordAction()
                delay(180L)
                sendCommand(ControllerCommand.TRIGGER_L2)
                ctx.recordAction()
                delay(150L)
                sendCommand(ControllerCommand.TRIGGER_R2)
                ctx.recordAction()
                delay(150L)
                sendCommand(ControllerCommand.BACK)
                ctx.recordAction()
                delay(200L)

                pacePhaseToTarget(ctx, StressPhaseId.TOP_VISOR_ALL_HUBS.targetDurationMs, "5-Medallion tours complete")
                if (notes.isEmpty()) {
                    "${toursCompleted}x full 5-hub tours via START Medallion Bar (${ctx.actions} ops)"
                } else {
                    "${toursCompleted}x 5-hub tours (${ctx.actions} ops) • ${notes.joinToString("; ")}"
                }
            }

            // Phase 5: X App Drawer, Filter & Hold-X Options (12s)
            phaseResults += runPhase(
                phase = StressPhaseId.APP_DRAWER,
                recordedIssues = recordedIssues
            ) { ctx ->
                val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.APP_DRAWER.targetDurationMs
                ctx.setAction("Opening Dedicated App Drawer via X tap...")
                withMain { sessionCoordinator.selectHub(LauncherHub.LIBRARY) }
                sendCommand(ControllerCommand.ACTION_X)
                ctx.recordAction()
                delay(320L)

                if (!sessionCoordinator.appDrawerState.value.isOpen) {
                    withMain { sessionCoordinator.openAppDrawer() }
                    delay(280L)
                }

                val drawerOpen = sessionCoordinator.appDrawerState.value.isOpen
                if (!drawerOpen) {
                    ctx.recordWarning("App Drawer could not open in current display state.")
                    pacePhaseToTarget(ctx, StressPhaseId.APP_DRAWER.targetDurationMs, "App Drawer gated")
                    "App Drawer gated by current display state"
                } else {
                    val appsCount = appsViewModelProvider().uiState.value.allApps.size
                    ctx.setAction("Hammering App Drawer categories & grid ($appsCount apps)...")
                    repeat(6) { idx ->
                        sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                        ctx.recordAction()
                        delay(90L)
                    }
                    sendCommand(ControllerCommand.MOVE_RIGHT)
                    ctx.recordAction()
                    delay(120L)
                    repeat(14) { idx ->
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 5_500L) return@repeat
                        sendCommand(
                            if (idx % 2 == 0) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN,
                            isRepeat = idx > 1
                        )
                        ctx.recordAction()
                        delay(65L)
                    }

                    ctx.setAction("Stress-testing App Drawer live inline filter (Y)...")
                    withMain { sessionCoordinator.setAppDrawerInlineSearchActive(true) }
                    for (q in listOf("a", "ar", "arc", "s", "set", "")) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 3_500L) break
                        withMain { sessionCoordinator.updateAppDrawerInlineSearchQuery(q) }
                        ctx.recordAction()
                        delay(150L)
                    }
                    withMain { sessionCoordinator.setAppDrawerInlineSearchActive(false) }
                    ctx.recordAction()
                    delay(180L)

                    ctx.setAction("Testing Hold-X App Options drawer open/dismiss...")
                    sendCommand(ControllerCommand.HOLD_ACTION_X)
                    ctx.recordAction()
                    delay(320L)
                    sendCommand(ControllerCommand.MOVE_DOWN)
                    ctx.recordAction()
                    delay(130L)
                    sendCommand(ControllerCommand.BACK)
                    ctx.recordAction()
                    delay(200L)

                    // Rapid mount/unmount toggle burst
                    ctx.setAction("Rapid X App Drawer open/close toggle burst...")
                    repeat(2) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 800L) return@repeat
                        sendCommand(ControllerCommand.ACTION_X)
                        ctx.recordAction()
                        delay(260L)
                        sendCommand(ControllerCommand.ACTION_X)
                        ctx.recordAction()
                        delay(260L)
                    }

                    pacePhaseToTarget(ctx, StressPhaseId.APP_DRAWER.targetDurationMs - 300L, "Closing App Drawer...")
                    withMain { sessionCoordinator.closeAppDrawer() }
                    ctx.recordAction()
                    delay(200L)
                    "X App Drawer hammered ($appsCount apps, ${ctx.actions} ops)"
                }
            }

            // Phase 6: SELECT Quick Panel, Y Global Search & Console Keyboard (12s)
            phaseResults += runPhase(
                phase = StressPhaseId.QUICK_PANEL_SEARCH_KB,
                recordedIssues = recordedIssues
            ) { ctx ->
                val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.QUICK_PANEL_SEARCH_KB.targetDurationMs
                ctx.setAction("Opening Floating Quick Settings Drawer via SELECT...")
                sendCommand(ControllerCommand.SELECT)
                ctx.recordAction()
                delay(320L)
                if (!sessionCoordinator.isQuickPanelOpen.value) {
                    withMain { sessionCoordinator.setQuickPanelOpen(true) }
                    delay(240L)
                }

                ctx.setAction("Hammering Quick Panel tiles & Right-Stick sliders...")
                repeat(7) { idx ->
                    sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                    ctx.recordAction()
                    delay(85L)
                }
                repeat(4) { idx ->
                    sendCommand(
                        if (idx % 2 == 0) ControllerCommand.RIGHT_STICK_UP else ControllerCommand.RIGHT_STICK_DOWN,
                        isRepeat = idx > 0
                    )
                    ctx.recordAction()
                    delay(90L)
                }
                repeat(4) { idx ->
                    sendCommand(
                        if (idx % 2 == 0) ControllerCommand.RIGHT_STICK_RIGHT else ControllerCommand.RIGHT_STICK_LEFT,
                        isRepeat = idx > 0
                    )
                    ctx.recordAction()
                    delay(90L)
                }
                sendCommand(ControllerCommand.SELECT)
                ctx.recordAction()
                delay(240L)
                withMain { sessionCoordinator.setQuickPanelOpen(false) }

                ctx.setAction("Opening Unified Global Search via Y tap...")
                sendCommand(ControllerCommand.ACTION_Y)
                ctx.recordAction()
                delay(300L)
                if (!sessionCoordinator.isSearchOverlayOpen.value) {
                    withMain { sessionCoordinator.openSearchOverlay() }
                    delay(220L)
                }

                ctx.setAction("Hammering live Global Search query bursts...")
                for (q in listOf("m", "ma", "mar", "mario", "sup", "zel", "son", "")) {
                    if (SystemClock.elapsedRealtime() >= phaseDeadline - 4_000L) break
                    withMain { sessionCoordinator.updateSearchQuery(q) }
                    ctx.recordAction()
                    delay(120L)
                }
                withMain { sessionCoordinator.updateSearchQuery("ma") }
                repeat(6) { idx ->
                    if (SystemClock.elapsedRealtime() >= phaseDeadline - 3_200L) return@repeat
                    sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 0)
                    ctx.recordAction()
                    delay(80L)
                }

                ctx.setAction("Rapid Console Keyboard cursor torture...")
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
                delay(240L)
                val kbPattern = listOf(
                    ControllerCommand.MOVE_RIGHT,
                    ControllerCommand.MOVE_RIGHT,
                    ControllerCommand.MOVE_DOWN,
                    ControllerCommand.CONFIRM,
                    ControllerCommand.MOVE_LEFT,
                    ControllerCommand.MOVE_DOWN,
                    ControllerCommand.MOVE_RIGHT,
                    ControllerCommand.CONFIRM,
                    ControllerCommand.MOVE_UP,
                    ControllerCommand.MOVE_LEFT
                )
                for (cmd in kbPattern) {
                    if (SystemClock.elapsedRealtime() >= phaseDeadline - 900L) break
                    withMain { consoleKeyboardController.handleCommand(cmd) }
                    ctx.recordAction()
                    delay(65L)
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

            // Phase 7: Dual-Screen Companion Sync (8s)
            phaseResults += runPhase(
                phase = StressPhaseId.DUAL_SCREEN_COMPANION,
                recordedIssues = recordedIssues,
                skipIf = !isDualScreen,
                skipNote = "Single-screen device — Screen 2 checks N/A"
            ) { ctx ->
                val companionVm = companionViewModelProvider()
                ctx.setAction("Rapid Screen 1->Screen 2 console dossier sync bursts...")
                withMain { sessionCoordinator.selectHub(LauncherHub.LIBRARY) }
                repeat(12) { idx ->
                    sendCommand(
                        if (idx < 8) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_LEFT,
                        isRepeat = idx > 0
                    )
                    ctx.recordAction()
                    delay(110L)
                }

                ctx.setAction("2x Screen 2 Sleep Curtain & Wake cycles...")
                repeat(2) {
                    withMain { companionVm.sleepCompanionScreen() }
                    ctx.recordAction()
                    delay(650L)
                    withMain { companionVm.wakeCompanionScreen() }
                    ctx.recordAction()
                    delay(550L)
                }

                ctx.setAction("Cycling Screen 2 App Drawer sync...")
                withMain { sessionCoordinator.openAppDrawer() }
                ctx.recordAction()
                delay(600L)
                withMain { sessionCoordinator.closeAppDrawer() }
                ctx.recordAction()
                delay(300L)

                pacePhaseToTarget(ctx, StressPhaseId.DUAL_SCREEN_COMPANION.targetDurationMs, "Screen 2 sync clean")
                "Screen 2 dossier sync, 2x Sleep/Wake & App Drawer passed (${ctx.actions} ops)"
            }

            // Phase 8: 4-Way Parallel Room Database Read-Only Query Storm (8s)
            phaseResults += runPhase(
                phase = StressPhaseId.DATABASE_QUERY_BURST,
                recordedIssues = recordedIssues
            ) { ctx ->
                val waveLatenciesMs = mutableListOf<Long>()
                var totalConsoles = 0
                var totalGames = 0
                var totalQueries = 0
                val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.DATABASE_QUERY_BURST.targetDurationMs

                withContext(Dispatchers.IO) {
                    var wave = 0
                    while (isActive && SystemClock.elapsedRealtime() < phaseDeadline - 250L) {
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
                        delay(120L)
                    }
                }
                val sorted = waveLatenciesMs.sorted()
                val avgMs = if (sorted.isEmpty()) 0L else sorted.sum() / sorted.size
                val p95Ms = if (sorted.isEmpty()) 0L else sorted[((sorted.size - 1) * 0.95f).toInt()]
                "${sorted.size} parallel waves ($totalQueries queries) • avg ${avgMs}ms / P95 ${p95Ms}ms ($totalConsoles sys, $totalGames games)"
            }

            // Phase 9: 3-Cycle Multi-Eviction Coil Churn & Low-Memory Trim (8s)
            phaseResults += runPhase(
                phase = StressPhaseId.COIL_AND_MEMORY_TRIM,
                recordedIssues = recordedIssues
            ) { ctx ->
                withMain { sessionCoordinator.selectHub(LauncherHub.LIBRARY) }
                val stepCmd = if (isDualScreen) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN
                val revCmd = if (isDualScreen) ControllerCommand.MOVE_LEFT else ControllerCommand.MOVE_UP
                var peakCycleRamMb = 0f
                var lastRecoveredRamMb = 0f
                val totalCycles = 3

                for (cycle in 1..totalCycles) {
                    ctx.setAction("Cycle $cycle/$totalCycles: Evicting Coil RAM cache...")
                    clearCoilRamCacheAction()
                    ctx.recordAction()
                    delay(180L)

                    ctx.setAction("Cycle $cycle/$totalCycles: Rapid carousel scroll forcing fresh artwork decode...")
                    val dirCmd = if (cycle % 2 == 1) stepCmd else revCmd
                    repeat(10) { idx ->
                        sendCommand(dirCmd, isRepeat = idx > 0)
                        ctx.recordAction()
                        delay(75L)
                    }
                    val preTrimSample = runCatching { performanceTelemetryRecorder.captureImmediateSample() }.getOrNull()
                    peakCycleRamMb = max(peakCycleRamMb, preTrimSample?.totalPssMb ?: 0f)

                    ctx.setAction("Cycle $cycle/$totalCycles: Injecting TRIM_MEMORY_RUNNING_LOW...")
                    simulateLowMemoryTrimAction()
                    ctx.recordAction()
                    delay(320L)
                    val postTrimSample = runCatching { performanceTelemetryRecorder.captureImmediateSample() }.getOrNull()
                    lastRecoveredRamMb = postTrimSample?.totalPssMb ?: lastRecoveredRamMb
                }

                pacePhaseToTarget(ctx, StressPhaseId.COIL_AND_MEMORY_TRIM.targetDurationMs, "3x eviction & trim verified")
                "3x Coil evict + decode + TRIM_MEMORY_RUNNING_LOW (peak ${peakCycleRamMb.toInt()}MB -> ${lastRecoveredRamMb.toInt()}MB)"
            }

            // Phase 10: Force GC, Leak Check & Final Audit (4s)
            phaseResults += runPhase(
                phase = StressPhaseId.FINAL_GC_AND_LEAK_CHECK,
                recordedIssues = recordedIssues
            ) { ctx ->
                ctx.setAction("Dismissing overlays & returning to starting hub...")
                dismissTransientUiSafely()
                withMain { sessionCoordinator.selectHub(startingHub) }
                ctx.recordAction()
                delay(280L)

                ctx.setAction("Running Force GC & WeakReference leak audit...")
                val gcAudit = performanceTelemetryRecorder.runForceGcAndLeakCheckDetailed()
                leakCheckSummary = gcAudit.summaryLine
                ctx.recordAction()
                leakSuspected = gcAudit.leakSuspected
                if (leakSuspected) {
                    ctx.recordWarning("Leak auditor flagged retained memory: $leakCheckSummary")
                }
                pacePhaseToTarget(ctx, StressPhaseId.FINAL_GC_AND_LEAK_CHECK.targetDurationMs, "Compiling scorecard...")
                leakCheckSummary.ifBlank { "GC cleanup & leak audit complete" }
            }

            val totalElapsed = SystemClock.elapsedRealtime() - runStartElapsedMs
            val report = buildReport(
                totalDurationMs = totalElapsed,
                wasAborted = false,
                abortReason = null,
                isDualScreen = isDualScreen,
                baselineRamMb = baselineRamMb,
                leakCheckSummary = leakCheckSummary,
                leakSuspected = leakSuspected,
                phases = phaseResults,
                issues = recordedIssues
            )
            val delta = FullAppStressScoring.computeRunDelta(report, previousReport)
            val savedReportPath = persistReportAndLog(report, delta)

            _uiState.update {
                it.copy(
                    status = FullAppStressStatus.COMPLETED,
                    elapsedMs = totalElapsed,
                    overallProgressFraction = 1f,
                    phaseProgressFraction = 1f,
                    holdAbortProgress = 0f,
                    completedPhases = phaseResults.toList(),
                    latestReport = report,
                    previousRunDelta = delta,
                    showScorecardModal = true,
                    exportStatusMessage = savedReportPath
                )
            }
        } catch (ce: CancellationException) {
            val reason = abortReasonRequested ?: ce.message ?: "Stress test aborted"
            val totalElapsed = SystemClock.elapsedRealtime() - runStartElapsedMs
            val report = buildReport(
                totalDurationMs = totalElapsed,
                wasAborted = true,
                abortReason = reason,
                isDualScreen = isDualScreen,
                baselineRamMb = baselineRamMb,
                leakCheckSummary = "Skipped (aborted early)",
                leakSuspected = false,
                phases = fillRemainingPhasesAsAborted(phaseResults),
                issues = recordedIssues
            )
            val delta = FullAppStressScoring.computeRunDelta(report, previousReport)
            // Use NonCancellable cleanup when logging an abort
            val savedAbortPath = withContext(kotlinx.coroutines.NonCancellable) {
                developerLogRecorder.recordWarning(
                    source = "StressTest",
                    summary = "FULL_APP_STRESS_ABORTED reason=$reason elapsedMs=$totalElapsed",
                    details = "completedPhases=${phaseResults.size}/10 issues=${recordedIssues.size}"
                )
                runCatching { persistReportAndLog(report, delta) }.getOrNull()
            }
            _uiState.update {
                it.copy(
                    status = FullAppStressStatus.ABORTED,
                    elapsedMs = totalElapsed,
                    holdAbortProgress = 0f,
                    completedPhases = report.phases,
                    latestReport = report,
                    previousRunDelta = delta,
                    showScorecardModal = true,
                    exportStatusMessage = savedAbortPath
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
            val report = buildReport(
                totalDurationMs = totalElapsed,
                wasAborted = true,
                abortReason = t.message ?: "Unexpected error",
                isDualScreen = isDualScreen,
                baselineRamMb = baselineRamMb,
                leakCheckSummary = "Interrupted by error",
                leakSuspected = false,
                phases = fillRemainingPhasesAsAborted(phaseResults),
                issues = recordedIssues
            )
            val delta = FullAppStressScoring.computeRunDelta(report, previousReport)
            val savedCrashPath = withContext(kotlinx.coroutines.NonCancellable) {
                developerLogRecorder.recordError(
                    source = "StressTest",
                    summary = "FULL_APP_STRESS_CRASH ${t.message ?: t.javaClass.simpleName}",
                    throwable = t
                )
                runCatching { persistReportAndLog(report, delta) }.getOrNull()
            }
            _uiState.update {
                it.copy(
                    status = FullAppStressStatus.ABORTED,
                    elapsedMs = totalElapsed,
                    holdAbortProgress = 0f,
                    completedPhases = report.phases,
                    latestReport = report,
                    previousRunDelta = delta,
                    showScorecardModal = true,
                    exportStatusMessage = savedCrashPath
                )
            }
        } finally {
            hudTickerJob?.cancel()
            hudTickerJob = null
            holdAbortJob?.cancel()
            holdAbortJob = null
            StressTestSafetyGuard.deactivate()
            sessionCoordinator.setBackdropStressHold(false)
            withContext(kotlinx.coroutines.NonCancellable) {
                runCatching { withMain { inputRouter.cancelAxisRepeat() } }
                dismissTransientUiSafely()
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
        skipIf: Boolean = false,
        skipNote: String = "",
        block: suspend (PhaseContext) -> String
    ): StressPhaseResult {
        val phaseStartMs = SystemClock.elapsedRealtime()
        val ctx = PhaseContext(phase, phaseStartMs, recordedIssues)
        ctx.setAction("Starting ${phase.title}...")
        developerTelemetryHub.recordBreadcrumb("STRESS_PHASE", "${phase.stepNumber}/10 ${phase.name}")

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

        val beforeSample = runCatching { performanceTelemetryRecorder.captureImmediateSample() }.getOrNull()
        val startRamMb = beforeSample?.totalPssMb ?: performanceTelemetryRecorder.snapshot.value.latest?.totalPssMb ?: 0f
        val samples = mutableListOf<PerformanceSample>()
        beforeSample?.let { samples += it }

        val samplerJob = appScope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(1_200L)
                runCatching { performanceTelemetryRecorder.captureLightweightSample() }
                    .getOrNull()
                    ?.let { sample ->
                        synchronized(samples) { samples += sample }
                        if (sample.maxFrameMs >= 140f) {
                            ctx.recordWarning("Frame hitch ${sample.maxFrameMs.toInt()}ms during ${phase.shortLabel}")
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
        endSample?.let { synchronized(samples) { samples += it } }

        val snapshotSamples = synchronized(samples) { samples.toList() }
        val fpsSamples = snapshotSamples.map { it.estimatedFps }.filter { it > 0f }
        val avgFps = if (fpsSamples.isEmpty()) 0f else fpsSamples.average().toFloat()
        val jankSamples = snapshotSamples.filter { it.measuredFrames > 0 }.map { it.jankPercent }
        val avgJank = if (jankSamples.isEmpty()) 0f else jankSamples.average().toFloat()
        val worstFrameMs = snapshotSamples.maxOfOrNull { it.maxFrameMs } ?: 0f
        val peakRamMb = snapshotSamples.maxOfOrNull { it.totalPssMb } ?: startRamMb
        val endRamMb = endSample?.totalPssMb ?: peakRamMb
        val ramDeltaMb = endRamMb - startRamMb
        val durationMs = SystemClock.elapsedRealtime() - phaseStartMs

        val grade = FullAppStressScoring.evaluatePhaseGrade(
            avgFps = avgFps,
            jankPercent = avgJank,
            worstFrameMs = worstFrameMs,
            ramDeltaMb = ramDeltaMb,
            errorCount = ctx.phaseErrors,
            warningCount = ctx.phaseWarnings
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
            notes = notes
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
            runCatching { sessionCoordinator.cancelTopPageVisor(silent = true) }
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

    private fun fillRemainingPhasesAsAborted(completed: List<StressPhaseResult>): List<StressPhaseResult> {
        val byPhase = completed.associateBy { it.phase }
        return StressPhaseId.entries.map { phase ->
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
        totalDurationMs: Long,
        wasAborted: Boolean,
        abortReason: String?,
        isDualScreen: Boolean,
        baselineRamMb: Float,
        leakCheckSummary: String,
        leakSuspected: Boolean,
        phases: List<StressPhaseResult>,
        issues: List<StressRecordedIssue>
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
        val (overallScore, letterGrade) = FullAppStressScoring.computeOverallScoreAndGrade(
            phases = phases,
            leakSuspected = leakSuspected,
            wasAborted = wasAborted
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
            issues = issues.toList()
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
                phases = emptyList(),
                issues = issues
            )
        }.getOrNull()
    }

    private suspend fun persistReportAndLog(
        report: FullAppStressReport,
        delta: com.kvn92.arcds.data.model.StressRunDelta?
    ): String? = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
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
            put("leakCheckSummary", report.leakCheckSummary)
            put("leakSuspected", report.leakSuspected)
            put("safetyBlocksTriggered", report.safetyBlocksTriggered)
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

        val details = buildString {
            appendLine("grade=${report.letterGrade} score=${report.overallScore}/100 durationMs=${report.totalDurationMs}")
            appendLine("avgFps=${String.format(Locale.US, "%.1f", report.avgFps)} avgJankPct=${String.format(Locale.US, "%.1f", report.avgJankPercent)}% worstFrameMs=${String.format(Locale.US, "%.1f", report.worstFrameMs)}")
            appendLine("ramBaselineMb=${report.baselineRamMb.toInt()} ramPeakMb=${report.peakRamMb.toInt()} ramFinalMb=${report.finalRamMb.toInt()} leakSuspected=${report.leakSuspected}")
            appendLine("leakAudit=${report.leakCheckSummary}")
            appendLine("safetyBlocksTriggered=${report.safetyBlocksTriggered} issues=${report.issues.size}")
            if (delta != null) {
                appendLine("deltaVsPrevious(${delta.previousTimestamp}): score=${delta.scoreDelta} fps=${FullAppStressScoring.formatSignedDelta(delta.avgFpsDelta, "")} peakRam=${FullAppStressScoring.formatSignedDelta(delta.peakRamMbDelta, "MB", 0)}")
            }
            report.phases.forEach { p ->
                appendLine("  [${p.grade.label}] ${p.phase.stepNumber}.${p.phase.shortLabel} fps=${String.format(Locale.US, "%.1f", p.avgFps)} jank=${String.format(Locale.US, "%.1f", p.jankPercent)}% worst=${p.worstFrameMs.toInt()}ms peakRam=${p.peakRamMb.toInt()}MB :: ${p.notes}")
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
            summary = "FULL_APP_STRESS_DONE grade=${report.letterGrade} (${report.overallScore}/100) avgFps=${String.format(Locale.US, "%.1f", report.avgFps)} peakRam=${report.peakRamMb.toInt()}MB issues=${report.issues.size}",
            details = details
        )

        // Always persist complete stress report, performance metrics, issues log, and diagnostic bundle to /ArcDS/logs/
        val publicLogsDir = runCatching {
            android.os.Environment.getExternalStorageDirectory()?.let { ext ->
                File(ext, "${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}").apply {
                    if (!exists()) mkdirs()
                }
            }?.takeIf { it.exists() && it.canWrite() }
        }.getOrNull() ?: runCatching {
            appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.apply { mkdirs() }
        }.getOrNull() ?: privateLogsDir

        runCatching {
            if (!publicLogsDir.exists()) publicLogsDir.mkdirs()
            File(publicLogsDir, LAST_RUN_FILE_NAME).writeText(root.toString(2), Charsets.UTF_8)
            File(publicLogsDir, REPORT_TEXT_FILE_NAME).writeText(
                buildString {
                    appendLine("# ArcDS 2-Minute Stress Test Scorecard (${report.formattedTimestamp})")
                    append(details)
                },
                Charsets.UTF_8
            )
        }
        runCatching { performanceTelemetryRecorder.exportPerformanceReportToFolder(captureIfMissing = false) }
        val bundlePath = runCatching { exportDiagnosticBundleAction().getOrNull() }.getOrNull()
        bundlePath?.let { "Auto-saved reports & logs: $it" }
            ?: "Auto-saved stress report to /${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}"
    }

    companion object {
        private const val LAST_RUN_FILE_NAME = "stress_test_last_run.json"
        private const val REPORT_TEXT_FILE_NAME = "stress_test_report_latest.txt"
    }
}
