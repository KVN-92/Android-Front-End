package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.os.SystemClock
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.data.local.LauncherDatabase
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.FullAppStressReport
import com.kvn92.androidfrontend.data.model.FullAppStressScoring
import com.kvn92.androidfrontend.data.model.FullAppStressStatus
import com.kvn92.androidfrontend.data.model.FullAppStressUiState
import com.kvn92.androidfrontend.data.model.LauncherHub
import com.kvn92.androidfrontend.data.model.PerformanceSample
import com.kvn92.androidfrontend.data.model.StressPhaseGrade
import com.kvn92.androidfrontend.data.model.StressPhaseId
import com.kvn92.androidfrontend.data.model.StressPhaseResult
import com.kvn92.androidfrontend.data.model.StressRecordedIssue
import com.kvn92.androidfrontend.data.model.StressTestSafetyGuard
import com.kvn92.androidfrontend.viewmodel.AppsViewModel
import com.kvn92.androidfrontend.viewmodel.CompanionViewModel
import com.kvn92.androidfrontend.viewmodel.ConsoleKeyboardController
import com.kvn92.androidfrontend.viewmodel.DownloadsViewModel
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator
import com.kvn92.androidfrontend.viewmodel.LibraryViewModel
import com.kvn92.androidfrontend.viewmodel.RetroAchievementsViewModel
import com.kvn92.androidfrontend.viewmodel.RommViewModel
import com.kvn92.androidfrontend.viewmodel.SettingsCategory
import com.kvn92.androidfrontend.viewmodel.SettingsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
 * Drives real UI navigation, carousels, game lists, overlays, Screen 2 companion sync,
 * read-only Room DB bursts, Coil cache churn, low-memory trim simulation, and final GC/leak
 * auditing while strictly locking out emulator launches, app launches, ROM downloads,
 * and destructive actions via [StressTestSafetyGuard].
 */
class FullAppStressTestRunner(
    private val appContext: Context,
    private val appScope: CoroutineScope,
    private val sessionCoordinator: LauncherSessionCoordinator,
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
        activeRunJob = appScope.launch {
            executeSuite()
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
        appScope.launch {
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
        hudTickerJob = appScope.launch {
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
            developerTelemetryHub.recordBreadcrumb("STRESS_TEST", "START_2MIN_FULL_SUITE")
            developerLogRecorder.recordInfo(
                source = "StressTest",
                summary = "FULL_APP_STRESS_START dualScreen=$isDualScreen startHub=$startingHub",
                details = "targetDurationMs=${StressPhaseId.totalTargetDurationMs} safetyGuard=LOCKED"
            )

            // Phase 1: Preflight & Profiler Lock (5s)
            phaseResults += runPhase(
                phase = StressPhaseId.PREFLIGHT,
                recordedIssues = recordedIssues
            ) { ctx ->
                ctx.setAction("Saving your current Developer Mode toggles...")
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
                ctx.setAction("Capturing baseline telemetry & closing dialogs...")
                dismissTransientUiSafely()
                val baseSample = performanceTelemetryRecorder.captureImmediateSample()
                baselineRamMb = baseSample.totalPssMb
                ctx.recordAction()
                pacePhaseToTarget(ctx, StressPhaseId.PREFLIGHT.targetDurationMs, "Baseline locked (${baselineRamMb.toInt()} MB)")
                "Profiler auto-enabled; baseline ${baselineRamMb.toInt()} MB RAM"
            }

            // Phase 2: 3D Console Carousel Soak (20s)
            phaseResults += runPhase(
                phase = StressPhaseId.CONSOLE_CAROUSEL,
                recordedIssues = recordedIssues
            ) { ctx ->
                ctx.setAction("Switching to Library Console Carousel...")
                dismissTransientUiSafely()
                withMain {
                    sessionCoordinator.selectHub(LauncherHub.LIBRARY)
                    val lib = libraryViewModelProvider()
                    if (lib.uiState.value.selectedConsole != null) {
                        lib.onBack()
                    }
                }
                delay(350L)

                val consoleCount = libraryViewModelProvider().uiState.value.consoles.size
                if (consoleCount == 0) {
                    ctx.recordWarning("No consoles populated; exercised empty Library landing.")
                    pacePhaseToTarget(ctx, StressPhaseId.CONSOLE_CAROUSEL.targetDurationMs, "Empty carousel check")
                    "0 consoles present — landing stable"
                } else {
                    val forwardCmd = if (isDualScreen) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN
                    val backwardCmd = if (isDualScreen) ControllerCommand.MOVE_LEFT else ControllerCommand.MOVE_UP
                    val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.CONSOLE_CAROUSEL.targetDurationMs

                    ctx.setAction("Rapid single taps across console carousel...")
                    repeat(8) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline) return@repeat
                        sendCommand(forwardCmd)
                        ctx.recordAction()
                        delay(160L)
                    }
                    delay(450L) // Let deceleration settle smoothly

                    ctx.setAction("Held fast-scroll & circular wraparound soak...")
                    repeat(consoleCount + 6) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline) return@repeat
                        sendCommand(forwardCmd, isRepeat = true)
                        ctx.recordAction()
                        delay(80L)
                    }
                    delay(500L)

                    ctx.setAction("Reverse fast-scroll & LB/RB wrap jump...")
                    repeat((consoleCount + 4).coerceAtMost(18)) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline) return@repeat
                        sendCommand(backwardCmd, isRepeat = true)
                        ctx.recordAction()
                        delay(85L)
                    }
                    delay(450L)

                    // Continue brisk alternating cruise until phase target finishes
                    var flip = false
                    while (SystemClock.elapsedRealtime() < phaseDeadline - 500L) {
                        ctx.setAction(if (flip) "Cruise reverse settle check..." else "Cruise forward settle check...")
                        repeat(5) {
                            if (SystemClock.elapsedRealtime() >= phaseDeadline - 350L) return@repeat
                            sendCommand(if (flip) backwardCmd else forwardCmd, isRepeat = it > 0)
                            ctx.recordAction()
                            delay(105L)
                        }
                        delay(380L)
                        flip = !flip
                    }
                    "$consoleCount consoles soaked (${ctx.actions} inputs, wrap & settle)"
                }
            }

            // Phase 3: Game List, Multi-Aspect Box Art & A–Z Rail (20s)
            phaseResults += runPhase(
                phase = StressPhaseId.GAME_LIST_ART_RAIL,
                recordedIssues = recordedIssues
            ) { ctx ->
                val lib = libraryViewModelProvider()
                val consoles = lib.uiState.value.consoles
                val targetConsole = consoles.maxByOrNull { it.gameCount }

                if (targetConsole == null || targetConsole.gameCount == 0) {
                    ctx.setAction("Library has no local ROMs — checking empty state...")
                    pacePhaseToTarget(ctx, StressPhaseId.GAME_LIST_ART_RAIL.targetDurationMs, "No ROMs imported (graceful skip)")
                    "No local ROMs imported — empty library state verified"
                } else {
                    ctx.setAction("Opening ${targetConsole.shortName} (${targetConsole.gameCount} games)...")
                    withMain {
                        lib.openConsole(targetConsole.id)
                    }
                    delay(450L)
                    val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.GAME_LIST_ART_RAIL.targetDurationMs

                    ctx.setAction("Rapid game list scroll & multi-aspect box art swap...")
                    repeat(16) { idx ->
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 5_000L) return@repeat
                        sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = idx > 1)
                        ctx.recordAction()
                        delay(115L)
                    }
                    delay(300L)

                    ctx.setAction("Scrolling back up across box art covers...")
                    repeat(10) { idx ->
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 4_500L) return@repeat
                        sendCommand(ControllerCommand.MOVE_UP, isRepeat = idx > 1)
                        ctx.recordAction()
                        delay(110L)
                    }

                    ctx.setAction("Exercising # / A–Z quick-jump rail...")
                    sendCommand(ControllerCommand.MOVE_RIGHT)
                    ctx.recordAction()
                    delay(240L)
                    repeat(6) {
                        if (SystemClock.elapsedRealtime() >= phaseDeadline - 3_500L) return@repeat
                        sendCommand(ControllerCommand.MOVE_DOWN)
                        ctx.recordAction()
                        delay(180L)
                    }
                    sendCommand(ControllerCommand.CONFIRM)
                    ctx.recordAction()
                    delay(280L)
                    sendCommand(ControllerCommand.MOVE_LEFT)
                    ctx.recordAction()
                    delay(220L)

                    ctx.setAction("Opening & dismissing Game Options drawer (X)...")
                    sendCommand(ControllerCommand.ACTION_X)
                    ctx.recordAction()
                    delay(500L)
                    sendCommand(ControllerCommand.MOVE_DOWN)
                    ctx.recordAction()
                    delay(220L)
                    sendCommand(ControllerCommand.BACK)
                    ctx.recordAction()
                    delay(300L)

                    ctx.setAction("Opening & dismissing Sort / Filter modal (L3)...")
                    sendCommand(ControllerCommand.LEFT_STICK_CLICK)
                    ctx.recordAction()
                    delay(500L)
                    sendCommand(ControllerCommand.MOVE_DOWN)
                    ctx.recordAction()
                    delay(220L)
                    sendCommand(ControllerCommand.BACK)
                    ctx.recordAction()
                    delay(300L)

                    // Extra scroll polish until phase deadline
                    while (SystemClock.elapsedRealtime() < phaseDeadline - 700L) {
                        sendCommand(ControllerCommand.MOVE_DOWN, isRepeat = true)
                        ctx.recordAction()
                        delay(140L)
                    }

                    ctx.setAction("Exiting game list back to console carousel...")
                    withMain { lib.onBack() }
                    delay(300L)
                    "${targetConsole.shortName}: ${ctx.actions} list/rail/drawer ops"
                }
            }

            // Phase 4: Top Page Visor & All 5 Hubs (18s)
            phaseResults += runPhase(
                phase = StressPhaseId.TOP_VISOR_ALL_HUBS,
                recordedIssues = recordedIssues
            ) { ctx ->
                val prefs = preferencesDataSource.preferencesFlow.first()
                val notes = mutableListOf<String>()
                val rommConfigured = prefs.rommBaseUrl.isNotBlank()
                val raConfigured = prefs.raUsername.isNotBlank() && prefs.raApiKey.isNotBlank()

                val hubTour = listOf(
                    LauncherHub.ROMM to "RomM Cloud Hub",
                    LauncherHub.RETRO_ACHIEVEMENTS to "RetroAchievements Hub",
                    LauncherHub.DOWNLOADS to "Downloads Hub",
                    LauncherHub.SETTINGS to "Settings Hub",
                    LauncherHub.LIBRARY to "Library Hub"
                )

                for ((targetHub, label) in hubTour) {
                    ctx.setAction("Top Page Visor (RT) -> $label...")
                    // Step visor visibly with RT, then commit cleanly
                    sendCommand(ControllerCommand.TRIGGER_R2)
                    ctx.recordAction()
                    delay(320L)
                    sendCommand(ControllerCommand.TRIGGER_R2)
                    ctx.recordAction()
                    delay(260L)
                    withMain { sessionCoordinator.selectHubFromVisorTouch(targetHub) }
                    ctx.recordAction()
                    delay(650L)

                    // Exercise sub-tabs / scrolling inside each hub safely
                    when (targetHub) {
                        LauncherHub.ROMM -> {
                            if (!rommConfigured) {
                                notes += "RomM not configured (graceful)"
                            } else {
                                repeat(4) {
                                    sendCommand(ControllerCommand.MOVE_DOWN)
                                    ctx.recordAction()
                                    delay(160L)
                                }
                            }
                            // Also touch provider state to ensure initialized
                            rommViewModelProvider().uiState.value
                        }
                        LauncherHub.RETRO_ACHIEVEMENTS -> {
                            if (!raConfigured) {
                                notes += "RA not signed in (graceful)"
                            } else {
                                repeat(4) {
                                    sendCommand(ControllerCommand.MOVE_DOWN)
                                    ctx.recordAction()
                                    delay(160L)
                                }
                            }
                            retroAchievementsViewModelProvider().uiState.value
                        }
                        LauncherHub.DOWNLOADS -> {
                            repeat(3) {
                                sendCommand(ControllerCommand.MOVE_DOWN)
                                ctx.recordAction()
                                delay(180L)
                            }
                            repeat(2) {
                                sendCommand(ControllerCommand.MOVE_UP)
                                ctx.recordAction()
                                delay(160L)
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
                                withMain { settingsVm.selectCategory(cat, focusContent = false) }
                                ctx.recordAction()
                                delay(280L)
                            }
                        }
                        LauncherHub.LIBRARY -> {
                            repeat(3) {
                                sendCommand(ControllerCommand.MOVE_RIGHT)
                                ctx.recordAction()
                                delay(180L)
                            }
                        }
                    }
                    delay(450L)
                }

                // Also test LT Visor step + B cancel path
                ctx.setAction("Testing LT Visor cancel with B...")
                sendCommand(ControllerCommand.TRIGGER_L2)
                ctx.recordAction()
                delay(420L)
                sendCommand(ControllerCommand.BACK)
                ctx.recordAction()
                delay(300L)

                pacePhaseToTarget(ctx, StressPhaseId.TOP_VISOR_ALL_HUBS.targetDurationMs, "All 5 hubs toured")
                if (notes.isEmpty()) {
                    "All 5 hubs & Top Page Visor cycled cleanly"
                } else {
                    "5 hubs toured • ${notes.joinToString("; ")}"
                }
            }

            // Phase 5: Dedicated App Drawer (SELECT) (12s)
            phaseResults += runPhase(
                phase = StressPhaseId.APP_DRAWER,
                recordedIssues = recordedIssues
            ) { ctx ->
                ctx.setAction("Opening Dedicated App Drawer (SELECT)...")
                withMain {
                    sessionCoordinator.selectHub(LauncherHub.LIBRARY)
                    sessionCoordinator.openAppDrawer()
                }
                ctx.recordAction()
                delay(550L)

                val drawerOpen = sessionCoordinator.appDrawerState.value.isOpen
                if (!drawerOpen) {
                    ctx.recordWarning("App Drawer could not open in current display state.")
                    pacePhaseToTarget(ctx, StressPhaseId.APP_DRAWER.targetDurationMs, "App Drawer gated")
                    "App Drawer gated by current display state"
                } else {
                    val appsCount = appsViewModelProvider().uiState.value.allApps.size
                    ctx.setAction("Cycling App Drawer categories & grid ($appsCount apps)...")
                    repeat(4) {
                        sendCommand(ControllerCommand.MOVE_DOWN)
                        ctx.recordAction()
                        delay(260L)
                    }
                    sendCommand(ControllerCommand.MOVE_RIGHT)
                    ctx.recordAction()
                    delay(260L)
                    repeat(6) {
                        sendCommand(ControllerCommand.MOVE_RIGHT)
                        ctx.recordAction()
                        delay(150L)
                    }

                    ctx.setAction("Toggling inline App Drawer live filter (Y)...")
                    withMain {
                        sessionCoordinator.setAppDrawerInlineSearchActive(true)
                        sessionCoordinator.updateAppDrawerInlineSearchQuery("set")
                    }
                    ctx.recordAction()
                    delay(650L)
                    withMain {
                        sessionCoordinator.updateAppDrawerInlineSearchQuery("")
                        sessionCoordinator.setAppDrawerInlineSearchActive(false)
                    }
                    ctx.recordAction()
                    delay(350L)

                    ctx.setAction("Opening & dismissing App Options drawer (X)...")
                    sendCommand(ControllerCommand.ACTION_X)
                    ctx.recordAction()
                    delay(500L)
                    sendCommand(ControllerCommand.BACK)
                    ctx.recordAction()
                    delay(350L)

                    pacePhaseToTarget(ctx, StressPhaseId.APP_DRAWER.targetDurationMs - 600L, "Closing App Drawer...")
                    withMain { sessionCoordinator.closeAppDrawer() }
                    ctx.recordAction()
                    delay(350L)
                    "App Drawer cycled ($appsCount apps, filter + options)"
                }
            }

            // Phase 6: Quick Panel, Unified Search & On-Screen Keyboard (12s)
            phaseResults += runPhase(
                phase = StressPhaseId.QUICK_PANEL_SEARCH_KB,
                recordedIssues = recordedIssues
            ) { ctx ->
                ctx.setAction("Opening Floating Quick Settings Drawer (START)...")
                withMain { sessionCoordinator.setQuickPanelOpen(true) }
                ctx.recordAction()
                delay(500L)

                ctx.setAction("Stepping through Quick Panel controls...")
                repeat(5) {
                    sendCommand(ControllerCommand.MOVE_DOWN)
                    ctx.recordAction()
                    delay(200L)
                }
                sendCommand(ControllerCommand.MOVE_RIGHT)
                ctx.recordAction()
                delay(220L)
                withMain { sessionCoordinator.setQuickPanelOpen(false) }
                ctx.recordAction()
                delay(380L)

                ctx.setAction("Opening Unified Global Search (Y)...")
                withMain { sessionCoordinator.openSearchOverlay() }
                ctx.recordAction()
                delay(450L)

                ctx.setAction("Typing live search query & navigating results...")
                for (q in listOf("m", "ma", "mar", "mari", "mario")) {
                    withMain { sessionCoordinator.updateSearchQuery(q) }
                    ctx.recordAction()
                    delay(220L)
                }
                repeat(3) {
                    sendCommand(ControllerCommand.MOVE_DOWN)
                    ctx.recordAction()
                    delay(180L)
                }

                ctx.setAction("Stress-testing On-Screen Console Keyboard...")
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
                delay(450L)
                repeat(5) {
                    withMain { consoleKeyboardController.handleCommand(ControllerCommand.MOVE_RIGHT) }
                    ctx.recordAction()
                    delay(130L)
                }
                withMain { consoleKeyboardController.handleCommand(ControllerCommand.CONFIRM) }
                ctx.recordAction()
                delay(200L)
                withMain { consoleKeyboardController.closeKeepingText() }
                ctx.recordAction()
                delay(300L)

                withMain {
                    sessionCoordinator.updateSearchQuery("")
                    sessionCoordinator.closeSearchOverlay()
                }
                ctx.recordAction()
                pacePhaseToTarget(ctx, StressPhaseId.QUICK_PANEL_SEARCH_KB.targetDurationMs, "Overlays & Keyboard clean")
                "Quick Panel, Search & Console Keyboard verified"
            }

            // Phase 7: Dual-Screen Companion Stress (10s)
            phaseResults += runPhase(
                phase = StressPhaseId.DUAL_SCREEN_COMPANION,
                recordedIssues = recordedIssues,
                skipIf = !isDualScreen,
                skipNote = "Single-screen device — Screen 2 checks N/A"
            ) { ctx ->
                val companionVm = companionViewModelProvider()
                ctx.setAction("Syncing Screen 2 console dossiers during rapid browsing...")
                withMain { sessionCoordinator.selectHub(LauncherHub.LIBRARY) }
                repeat(6) {
                    sendCommand(ControllerCommand.MOVE_RIGHT)
                    ctx.recordAction()
                    delay(260L)
                }

                ctx.setAction("Testing Screen 2 Sleep Curtain & Wake cycle...")
                withMain { companionVm.sleepCompanionScreen() }
                ctx.recordAction()
                delay(1_100L)
                withMain { companionVm.wakeCompanionScreen() }
                ctx.recordAction()
                delay(900L)

                ctx.setAction("Cycling Screen 2 touch App Drawer...")
                withMain { sessionCoordinator.openAppDrawer() }
                ctx.recordAction()
                delay(1_000L)
                withMain { sessionCoordinator.closeAppDrawer() }
                ctx.recordAction()
                delay(500L)

                pacePhaseToTarget(ctx, StressPhaseId.DUAL_SCREEN_COMPANION.targetDurationMs, "Screen 2 sync clean")
                "Screen 2 dossier sync, Sleep/Wake & App Drawer passed"
            }

            // Phase 8: Room Database & Read-Only Query Burst (10s)
            phaseResults += runPhase(
                phase = StressPhaseId.DATABASE_QUERY_BURST,
                recordedIssues = recordedIssues
            ) { ctx ->
                val latenciesMs = mutableListOf<Long>()
                var totalConsoles = 0
                var totalGames = 0
                var totalProfiles = 0
                val phaseDeadline = SystemClock.elapsedRealtime() + StressPhaseId.DATABASE_QUERY_BURST.targetDurationMs

                withContext(Dispatchers.IO) {
                    var iteration = 0
                    while (isActive && SystemClock.elapsedRealtime() < phaseDeadline - 400L) {
                        iteration++
                        ctx.setAction("Running Room DAO read-only burst #$iteration...")
                        val startNs = System.nanoTime()
                        val consoles = database.consoleDao().getAllOnce()
                        val localGames = database.gameDao().getLocalOnlyOnce()
                        val allGames = database.gameDao().getAllOnce()
                        val profiles = database.emulatorProfileDao().getAllOnce()
                        val downloads = database.downloadQueueDao().getAllOnce()
                        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

                        latenciesMs += elapsedMs
                        totalConsoles = consoles.size
                        totalGames = allGames.size
                        totalProfiles = profiles.size + downloads.size + localGames.size
                        ctx.recordAction()
                        if (elapsedMs > 250L) {
                            ctx.recordWarning("Slow Room DAO batch #$iteration: ${elapsedMs}ms")
                        }
                        delay(220L)
                    }
                }
                val sorted = latenciesMs.sorted()
                val avgMs = if (sorted.isEmpty()) 0L else sorted.sum() / sorted.size
                val p95Ms = if (sorted.isEmpty()) 0L else sorted[((sorted.size - 1) * 0.95f).toInt()]
                "${sorted.size} read-only bursts • avg ${avgMs}ms / P95 ${p95Ms}ms ($totalConsoles sys, $totalGames games)"
            }

            // Phase 9: Coil Cache Churn & Low-Memory Trim Simulation (8s)
            phaseResults += runPhase(
                phase = StressPhaseId.COIL_AND_MEMORY_TRIM,
                recordedIssues = recordedIssues
            ) { ctx ->
                ctx.setAction("Evicting Coil RAM cache (disk cache untouched)...")
                val coilMsg = clearCoilRamCacheAction()
                ctx.recordAction()
                delay(500L)

                ctx.setAction("Scrolling Library to trigger fresh artwork re-decode...")
                withMain { sessionCoordinator.selectHub(LauncherHub.LIBRARY) }
                val stepCmd = if (isDualScreen) ControllerCommand.MOVE_RIGHT else ControllerCommand.MOVE_DOWN
                repeat(8) {
                    sendCommand(stepCmd)
                    ctx.recordAction()
                    delay(200L)
                }

                ctx.setAction("Injecting TRIM_MEMORY_RUNNING_LOW recovery test...")
                val trimMsg = simulateLowMemoryTrimAction()
                ctx.recordAction()
                delay(700L)

                pacePhaseToTarget(ctx, StressPhaseId.COIL_AND_MEMORY_TRIM.targetDurationMs, "Recovery verified")
                "$coilMsg | $trimMsg"
            }

            // Phase 10: Force GC, Leak Check & Final Audit (5s)
            phaseResults += runPhase(
                phase = StressPhaseId.FINAL_GC_AND_LEAK_CHECK,
                recordedIssues = recordedIssues
            ) { ctx ->
                ctx.setAction("Dismissing overlays & returning to starting hub...")
                dismissTransientUiSafely()
                withMain { sessionCoordinator.selectHub(startingHub) }
                ctx.recordAction()
                delay(400L)

                ctx.setAction("Running Force GC & WeakReference leak audit...")
                leakCheckSummary = runForceGcAndLeakCheckAction()
                ctx.recordAction()
                val latestSample = performanceTelemetryRecorder.captureImmediateSample()
                leakSuspected = !latestSample.suspectedLeakSummary.isNullOrBlank() ||
                    leakCheckSummary.contains("retained", ignoreCase = true) ||
                    leakCheckSummary.contains("leak", ignoreCase = true) && !leakCheckSummary.contains("no ", ignoreCase = true) && !leakCheckSummary.contains("0 ", ignoreCase = true)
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
            persistReportAndLog(report, delta)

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
                    exportStatusMessage = null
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
            withContext(kotlinx.coroutines.NonCancellable) {
                developerLogRecorder.recordWarning(
                    source = "StressTest",
                    summary = "FULL_APP_STRESS_ABORTED reason=$reason elapsedMs=$totalElapsed",
                    details = "completedPhases=${phaseResults.size}/10 issues=${recordedIssues.size}"
                )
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
                    exportStatusMessage = null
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
            withContext(kotlinx.coroutines.NonCancellable) {
                developerLogRecorder.recordError(
                    source = "StressTest",
                    summary = "FULL_APP_STRESS_CRASH ${t.message ?: t.javaClass.simpleName}",
                    throwable = t
                )
            }
            _uiState.update {
                it.copy(
                    status = FullAppStressStatus.ABORTED,
                    elapsedMs = totalElapsed,
                    holdAbortProgress = 0f,
                    completedPhases = report.phases,
                    latestReport = report,
                    previousRunDelta = FullAppStressScoring.computeRunDelta(report, previousReport),
                    showScorecardModal = true,
                    exportStatusMessage = null
                )
            }
        } finally {
            hudTickerJob?.cancel()
            hudTickerJob = null
            StressTestSafetyGuard.deactivate()
            withContext(kotlinx.coroutines.NonCancellable) {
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

        val samplerJob = appScope.launch {
            while (isActive) {
                delay(1_200L)
                runCatching { performanceTelemetryRecorder.captureImmediateSample() }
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
            if (isRepeat) {
                sessionCoordinator.dispatchCommand(command)
            } else {
                sessionCoordinator.dispatchCommand(command)
            }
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
        delta: com.kvn92.androidfrontend.data.model.StressRunDelta?
    ) = withContext(Dispatchers.IO) {
        runCatching {
            if (!privateLogsDir.exists()) privateLogsDir.mkdirs()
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
            lastRunFile.writeText(root.toString(2))
        }
        val details = buildString {
            appendLine("grade=${report.letterGrade} score=${report.overallScore}/100 durationMs=${report.totalDurationMs}")
            appendLine("avgFps=${String.format(Locale.US, "%.1f", report.avgFps)} avgJankPct=${String.format(Locale.US, "%.1f", report.avgJankPercent)}% worstFrameMs=${String.format(Locale.US, "%.1f", report.worstFrameMs)}")
            appendLine("ramBaselineMb=${report.baselineRamMb.toInt()} ramPeakMb=${report.peakRamMb.toInt()} ramFinalMb=${report.finalRamMb.toInt()} leakSuspected=${report.leakSuspected}")
            appendLine("safetyBlocksTriggered=${report.safetyBlocksTriggered} issues=${report.issues.size}")
            if (delta != null) {
                appendLine("deltaVsPrevious(${delta.previousTimestamp}): score=${delta.scoreDelta} fps=${FullAppStressScoring.formatSignedDelta(delta.avgFpsDelta, "")} peakRam=${FullAppStressScoring.formatSignedDelta(delta.peakRamMbDelta, "MB", 0)}")
            }
            report.phases.forEach { p ->
                appendLine("  [${p.grade.label}] ${p.phase.stepNumber}.${p.phase.shortLabel} fps=${String.format(Locale.US, "%.1f", p.avgFps)} jank=${String.format(Locale.US, "%.1f", p.jankPercent)}% worst=${p.worstFrameMs.toInt()}ms peakRam=${p.peakRamMb.toInt()}MB :: ${p.notes}")
            }
        }.trimEnd()

        developerLogRecorder.recordInfo(
            source = "StressTest",
            summary = "FULL_APP_STRESS_DONE grade=${report.letterGrade} (${report.overallScore}/100) avgFps=${String.format(Locale.US, "%.1f", report.avgFps)} peakRam=${report.peakRamMb.toInt()}MB issues=${report.issues.size}",
            details = details
        )
    }

    companion object {
        private const val LAST_RUN_FILE_NAME = "stress_test_last_run.json"
    }
}
