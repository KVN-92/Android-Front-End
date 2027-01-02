package com.kvn92.arcds.core.di

import android.content.ComponentCallbacks2
import android.content.Context
import android.os.SystemClock
import coil.imageLoader
import com.kvn92.arcds.BuildConfig
import com.kvn92.arcds.core.audio.AmbientBgmController
import com.kvn92.arcds.core.cache.ArtworkDiskCache
import com.kvn92.arcds.core.cache.CoverLoadPrioritizer
import com.kvn92.arcds.core.cache.GridThumbnailCache
import com.kvn92.arcds.core.cache.GridThumbnailCoilInterceptor
import com.kvn92.arcds.core.display.DualScreenEngine
import com.kvn92.arcds.core.input.ControllerInputRouter
import com.kvn92.arcds.core.input.ControllerPresenceMonitor
import com.kvn92.arcds.core.input.EffectiveInputMode
import com.kvn92.arcds.core.input.HapticFeedbackController
import com.kvn92.arcds.core.shizuku.ShizukuController
import com.kvn92.arcds.core.system.AndroidSystemBridge
import com.kvn92.arcds.core.system.AppStorageManager
import com.kvn92.arcds.core.system.ChangelogParser
import com.kvn92.arcds.core.system.DeveloperLogRecorder
import com.kvn92.arcds.core.system.DeveloperTelemetryHub
import com.kvn92.arcds.core.system.DeviceHardwareCapabilities
import com.kvn92.arcds.core.system.DeviceOptimizationResolver
import com.kvn92.arcds.core.system.EmulatorLauncher
import com.kvn92.arcds.core.system.EmulatorPresetCatalog
import com.kvn92.arcds.core.system.FullAppStressTestRunner
import com.kvn92.arcds.core.system.GuideDocumentLoader
import com.kvn92.arcds.core.system.LargeLibraryRamOptimizer
import com.kvn92.arcds.core.system.LauncherBackupManager
import com.kvn92.arcds.core.system.ObtainiumPackParser
import com.kvn92.arcds.core.system.ObtainiumPackSyncService
import com.kvn92.arcds.core.system.PerformanceTelemetryRecorder
import com.kvn92.arcds.core.system.PlaySessionTracker
import com.kvn92.arcds.core.system.ResumeRefreshGate
import com.kvn92.arcds.core.system.RomDownloadQueueManager
import com.kvn92.arcds.core.system.RomHashCalculator
import com.kvn92.arcds.ui.components.FloatingControllerVectors
import com.kvn92.arcds.core.system.SafRomScanner
import com.kvn92.arcds.core.system.SaveSnapshotManager
import com.kvn92.arcds.core.system.TransferNotificationService
import com.kvn92.arcds.core.system.VideoSnapResolver
import com.kvn92.arcds.data.local.LauncherDatabase
import com.kvn92.arcds.data.local.LauncherPreferencesDataSource
import com.kvn92.arcds.data.local.entity.toModel
import com.kvn92.arcds.data.model.DownloadQueueStatus
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.data.remote.impl.GitHubAppUpdater
import com.kvn92.arcds.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.arcds.data.remote.impl.HttpRommClient
import com.kvn92.arcds.data.remote.impl.LayeredArtworkScraper
import com.kvn92.arcds.data.remote.impl.UpdateFlowState
import com.kvn92.arcds.viewmodel.AppsViewModel
import com.kvn92.arcds.viewmodel.CompanionViewModel
import com.kvn92.arcds.viewmodel.DownloadsViewModel
import com.kvn92.arcds.viewmodel.LauncherSessionCoordinator
import com.kvn92.arcds.viewmodel.LibraryViewModel
import com.kvn92.arcds.viewmodel.RetroAchievementsViewModel
import com.kvn92.arcds.viewmodel.RommViewModel
import com.kvn92.arcds.viewmodel.SettingsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight manual dependency injection container for single-:app modular MVVM.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    private var logRecorderForScope: DeveloperLogRecorder? = null
    private var storageRefreshJob: Job? = null
    private val didInitialStartupScan = AtomicBoolean(false)
    private val libraryVmInitialized = AtomicBoolean(false)
    private val stressTestInitialized = AtomicBoolean(false)
    private val perfRecorderInitialized = AtomicBoolean(false)
    private val shizukuInitialized = AtomicBoolean(false)
    private val ambientBgmInitialized = AtomicBoolean(false)
    private val rommClientInitialized = AtomicBoolean(false)
    private val raClientInitialized = AtomicBoolean(false)
    private val artworkScraperInitialized = AtomicBoolean(false)
    private val gridThumbInitialized = AtomicBoolean(false)
    private val emulatorLauncherInitialized = AtomicBoolean(false)
    private val romDownloadQueueInitialized = AtomicBoolean(false)
    private val coldBootGate = ColdBootDeferralGate()
    private val _stressTestActive = kotlinx.coroutines.flow.MutableStateFlow(false)
    val stressTestActive: kotlinx.coroutines.flow.StateFlow<Boolean> = _stressTestActive
    val deviceCapabilities: DeviceHardwareCapabilities = DeviceOptimizationResolver.probeCapabilities(appContext)
    private val appExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is VirtualMachineError) throw throwable
        if (throwable !is CancellationException) {
            runCatching {
                logRecorderForScope?.recordError(
                    source = "AppScope",
                    summary = throwable.message ?: throwable.javaClass.simpleName,
                    throwable = throwable
                )
            }
        }
    }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + appExceptionHandler)

    val database = LauncherDatabase.create(appContext)
    val preferencesDataSource = LauncherPreferencesDataSource(appContext)

    val consoleCatalog = BuiltInConsoleCatalog()
    val resumeRefreshGate = ResumeRefreshGate()
    val appStorageManager = AppStorageManager(appContext, consoleCatalog)
    val developerLogRecorder: DeveloperLogRecorder = DeveloperLogRecorder(
        context = appContext,
        storageManager = appStorageManager,
        contextSummaryProvider = {
            runCatching {
                val live = developerTelemetryHub.currentContextSummary()
                if (live.isNotBlank()) live else "hub=${sessionCoordinator.activeHub.value.name}"
            }.getOrDefault("")
        }
    ).also { logRecorderForScope = it }
    val developerTelemetryHub: DeveloperTelemetryHub = DeveloperTelemetryHub(developerLogRecorder)

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request()
                if (!developerTelemetryHub.traceNetworkMediaEnabled && !developerTelemetryHub.spikeProfilerEnabled) {
                    return@addInterceptor chain.proceed(request)
                }
                val startMs = SystemClock.elapsedRealtime()
                val host = request.url.host.lowercase()
                val subsystem = when {
                    host.contains("github") -> "GitHub"
                    host.contains("retroachievements") -> "RetroAchievements"
                    host.contains("screenscraper") -> "ScreenScraper"
                    host.contains("steamgriddb") -> "SteamGridDB"
                    host.contains("thegamesdb") -> "TheGamesDB"
                    else -> "RomM/HTTP"
                }
                val endpoint = "${request.url.host}${request.url.encodedPath}"
                try {
                    val response = chain.proceed(request)
                    val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                    developerTelemetryHub.traceNetworkCall(
                        subsystem = subsystem,
                        method = request.method,
                        endpoint = endpoint,
                        httpCode = response.code,
                        durationMs = elapsed,
                        responseBytes = response.body?.contentLength() ?: -1L
                    )
                    response
                } catch (t: Throwable) {
                    val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                    developerTelemetryHub.traceNetworkCall(
                        subsystem = subsystem,
                        method = request.method,
                        endpoint = endpoint,
                        httpCode = -1,
                        durationMs = elapsed,
                        errorDetail = "${t.javaClass.simpleName}: ${t.message}"
                    )
                    throw t
                }
            }
            .build()
    }

    val dualScreenEngine = DualScreenEngine(appContext, telemetryHub = developerTelemetryHub)
    val performanceTelemetryRecorder: PerformanceTelemetryRecorder by lazy {
        perfRecorderInitialized.set(true)
        PerformanceTelemetryRecorder(
            context = appContext,
            storageManager = appStorageManager,
            developerLogRecorder = developerLogRecorder,
            telemetryHub = developerTelemetryHub,
            contextSummaryProvider = {
                runCatching {
                    val live = developerTelemetryHub.currentContextSummary()
                    if (live.isNotBlank()) live else "hub=${sessionCoordinator.activeHub.value.name}"
                }.getOrDefault("")
            },
            coilCacheStatsProvider = {
                val mc = appContext.imageLoader.memoryCache
                (mc?.size?.toLong() ?: 0L) to (mc?.maxSize?.toLong() ?: 0L)
            },
            activeDisplayCountProvider = { dualScreenEngine.activeDisplayCount() }
        )
    }
    val artworkDiskCache: ArtworkDiskCache by lazy {
        ArtworkDiskCache(
            context = appContext,
            storageManager = appStorageManager,
            preferencesDataSource = preferencesDataSource
        )
    }
    val romHashCalculator: RomHashCalculator by lazy { RomHashCalculator(appContext) }
    val launchBoxCatalogIndexer: com.kvn92.arcds.data.remote.impl.LaunchBoxCatalogIndexer by lazy {
        com.kvn92.arcds.data.remote.impl.LaunchBoxCatalogIndexer(
            indexDir = java.io.File(appContext.filesDir, "launchbox_index/v1"),
            httpClient = httpClient
        )
    }
    val artworkScraper: LayeredArtworkScraper by lazy {
        artworkScraperInitialized.set(true)
        LayeredArtworkScraper(
            httpClient = httpClient,
            diskCache = artworkDiskCache,
            consoleCatalog = consoleCatalog,
            preferencesDataSource = preferencesDataSource,
            romHashCalculator = romHashCalculator,
            onRomHashComputed = { gameId, md5 -> database.gameDao().setRomMd5Hash(gameId, md5) },
            launchBoxIndexer = launchBoxCatalogIndexer
        )
    }
    val shizukuController: ShizukuController by lazy {
        shizukuInitialized.set(true)
        ShizukuController(
            context = appContext,
            preferencesDataSource = preferencesDataSource,
            devLogs = developerLogRecorder,
            onStatusMessage = { msg -> sessionCoordinator.postMessage(msg) }
        )
    }
    val appUpdater: GitHubAppUpdater by lazy {
        GitHubAppUpdater(
            context = appContext,
            httpClient = httpClient,
            preferencesDataSource = preferencesDataSource,
            appStorageManager = appStorageManager,
            targetDisplayIdProvider = { dualScreenEngine.resolvePrimaryTopDisplayId() },
            shizukuController = shizukuController,
            telemetryHub = developerTelemetryHub
        )
    }
    val rommClient: HttpRommClient by lazy {
        rommClientInitialized.set(true)
        HttpRommClient(
            context = appContext,
            httpClient = httpClient,
            diskCache = artworkDiskCache,
            consoleCatalog = consoleCatalog,
            preferencesDataSource = preferencesDataSource
        )
    }
    val coilHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = 24
                    maxRequestsPerHost = 8
                }
            )
            .addInterceptor { chain ->
                val req = chain.request()
                val urlStr = req.url.toString()
                if (!rommClient.isRommHostUrl(urlStr) || req.header("Authorization") != null) {
                    return@addInterceptor chain.proceed(req)
                }
                val authedReq = req.newBuilder().apply {
                    rommClient.applyImageAuthHeaders(this)
                }.build()
                val firstResponse = chain.proceed(authedReq)
                if (firstResponse.code == 401 && rommClient.refreshAuthForInterceptor()) {
                    firstResponse.close()
                    val retryReq = req.newBuilder().apply {
                        rommClient.applyImageAuthHeaders(this)
                    }.build()
                    return@addInterceptor chain.proceed(retryReq)
                }
                firstResponse
            }
            .build()
    }
    val gridThumbnailCache: GridThumbnailCache by lazy {
        gridThumbInitialized.set(true)
        GridThumbnailCache(appContext)
    }
    val gridThumbnailInterceptor: GridThumbnailCoilInterceptor by lazy {
        GridThumbnailCoilInterceptor(gridThumbnailCache, appScope)
    }
    val coverLoadPrioritizer: CoverLoadPrioritizer by lazy {
        CoverLoadPrioritizer(coilHttpClient)
    }
    val retroAchievementsClient: HttpRetroAchievementsClient by lazy {
        raClientInitialized.set(true)
        HttpRetroAchievementsClient(
            httpClient = httpClient,
            preferencesDataSource = preferencesDataSource,
            raCacheDao = database.raCacheDao(),
            romHashCalculator = romHashCalculator
        )
    }
    val obtainiumPackSyncService: ObtainiumPackSyncService by lazy {
        ObtainiumPackSyncService(okHttpClient = httpClient)
    }

    // Pass 2B completes all 5/5 remote service integrations.
    val remoteServicesRegistry: RemoteServicesRegistry by lazy {
        RemoteServicesRegistry(
            rommClient = rommClient,
            retroAchievementsClient = retroAchievementsClient,
            artworkScraper = artworkScraper,
            consoleCatalog = consoleCatalog,
            appUpdater = appUpdater
        )
    }

    val haptics = HapticFeedbackController(appContext)
    val inputRouter = ControllerInputRouter()
    val controllerPresenceMonitor = ControllerPresenceMonitor(appContext, appScope)
    val systemBridge: AndroidSystemBridge by lazy {
        AndroidSystemBridge(
            context = appContext,
            shizukuController = shizukuController,
            telemetryHub = developerTelemetryHub
        )
    }
    val guideDocumentLoader: GuideDocumentLoader by lazy {
        GuideDocumentLoader(appContext, appStorageManager, preferencesDataSource)
    }
    val videoSnapResolver: VideoSnapResolver by lazy {
        VideoSnapResolver(appContext, appStorageManager, preferencesDataSource)
    }
    val ambientBgmController: AmbientBgmController by lazy {
        ambientBgmInitialized.set(true)
        AmbientBgmController(
            context = appContext,
            defaultMusicDirProvider = { appStorageManager.defaultMusicDir() }
        )
    }

    val safRomScanner: SafRomScanner by lazy {
        SafRomScanner(
            context = appContext,
            consoleCatalog = consoleCatalog,
            consoleDao = database.consoleDao(),
            gameDao = database.gameDao(),
            preferencesDataSource = preferencesDataSource,
            appStorageManager = appStorageManager,
            artworkDiskCache = artworkDiskCache
        )
    }
    val emulatorLauncher: EmulatorLauncher by lazy {
        emulatorLauncherInitialized.set(true)
        EmulatorLauncher(
            context = appContext,
            emulatorProfileDao = database.emulatorProfileDao(),
            consoleCatalog = consoleCatalog,
            shizukuController = shizukuController,
            preferencesDataSource = preferencesDataSource,
            externalAppOnSecondaryProvider = { dualScreenEngine.state.value.externalAppOnSecondaryPackage },
            secondaryDisplayIdProvider = { dualScreenEngine.state.value.secondaryDisplayId },
            telemetryHub = developerTelemetryHub
        )
    }
    val playSessionTracker: PlaySessionTracker by lazy {
        PlaySessionTracker(
            gameDao = database.gameDao(),
            shortcutDao = database.shortcutDao()
        )
    }
    val backupManager: LauncherBackupManager by lazy {
        LauncherBackupManager(
            context = appContext,
            preferencesDataSource = preferencesDataSource,
            gameDao = database.gameDao(),
            emulatorProfileDao = database.emulatorProfileDao(),
            shortcutDao = database.shortcutDao(),
            collectionDao = database.collectionDao()
        )
    }
    val saveSnapshotManager: SaveSnapshotManager by lazy {
        SaveSnapshotManager(
            context = appContext,
            preferencesDataSource = preferencesDataSource,
            backupManager = backupManager
        )
    }

    val consoleKeyboardController = com.kvn92.arcds.viewmodel.ConsoleKeyboardController(
        onTick = haptics::keyMove,
        onConfirm = haptics::keySubmit,
        onBack = haptics::back,
        onBoundary = haptics::boundaryThud,
        readClipboardText = { systemBridge.readClipboardText() },
        writeClipboardText = { text -> systemBridge.copyToClipboard("ArcDS", text) },
        onClipboardHistoryChanged = { items ->
            val encoded = com.kvn92.arcds.viewmodel.KeyboardClipboardStore.encode(items)
            appScope.launch { preferencesDataSource.setKeyboardClipboardJson(encoded) }
        },
        onKeyboardOpened = { companionViewModel.wakeCompanionScreen() },
        onKeyMove = haptics::keyMove,
        onKeyPress = haptics::keyPress,
        onKeyAction = haptics::keyAction,
        onDualThumbModeChanged = { enabled ->
            appScope.launch { preferencesDataSource.setKeyboardDualThumbMode(enabled) }
        }
    )

    val sessionCoordinator: LauncherSessionCoordinator = LauncherSessionCoordinator(
        inputRouter = inputRouter,
        haptics = haptics,
        systemBridge = systemBridge,
        scope = appScope,
        keyboardController = consoleKeyboardController
    )

    val romDownloadQueueManager: RomDownloadQueueManager by lazy {
        romDownloadQueueInitialized.set(true)
        RomDownloadQueueManager(
            context = appContext,
            scope = appScope,
            downloadQueueDao = database.downloadQueueDao(),
            consoleDao = database.consoleDao(),
            gameDao = database.gameDao(),
            consoleCatalog = consoleCatalog,
            preferencesDataSource = preferencesDataSource,
            appStorageManager = appStorageManager,
            rommClient = rommClient,
            onStatusMessage = { msg -> sessionCoordinator.postMessage(msg) }
        )
    }

    val libraryViewModel: LibraryViewModel by lazy {
        LibraryViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            consoleDao = database.consoleDao(),
            gameDao = database.gameDao(),
            emulatorProfileDao = database.emulatorProfileDao(),
            collectionDao = database.collectionDao(),
            shortcutDao = database.shortcutDao(),
            systemBridge = systemBridge,
            dualScreenEngine = dualScreenEngine,
            preferencesDataSource = preferencesDataSource,
            appStorageManager = appStorageManager,
            emulatorLauncher = emulatorLauncher,
            playSessionTracker = playSessionTracker,
            artworkScraper = artworkScraper,
            artworkDiskCache = artworkDiskCache,
            rommClient = rommClient,
            romDownloadQueueManager = romDownloadQueueManager,
            retroAchievementsClient = retroAchievementsClient,
            consoleCatalog = consoleCatalog,
            coverLoadPrioritizer = coverLoadPrioritizer,
            developerLogRecorder = developerLogRecorder,
            shizukuController = shizukuController
        ).also { libraryVmInitialized.set(true) }
    }

    val rommViewModel: RommViewModel by lazy {
        RommViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            consoleDao = database.consoleDao(),
            gameDao = database.gameDao(),
            preferencesDataSource = preferencesDataSource,
            appStorageManager = appStorageManager,
            rommClient = rommClient,
            romDownloadQueueManager = romDownloadQueueManager,
            consoleCatalog = consoleCatalog,
            coverLoadPrioritizer = coverLoadPrioritizer,
            gridThumbnailCache = gridThumbnailCache,
            developerLogRecorder = developerLogRecorder,
            dualScreenEngine = dualScreenEngine,
            onLaunchDownloadedGame = { cloudGame, queueItem ->
                libraryViewModel.launchOrIndexRommDownload(cloudGame, queueItem)
            }
        )
    }

    val retroAchievementsViewModel: RetroAchievementsViewModel by lazy {
        RetroAchievementsViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            preferencesDataSource = preferencesDataSource,
            retroAchievementsClient = retroAchievementsClient,
            gameDao = database.gameDao(),
            onLaunchLocalGame = { gameId -> libraryViewModel.launchGameById(gameId) },
            onOpenGuideForGame = { gameId -> companionViewModel.openGuideForGameId(gameId) }
        )
    }

    val downloadsViewModel: DownloadsViewModel by lazy {
        DownloadsViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            gameDao = database.gameDao(),
            rommClient = rommClient,
            romDownloadQueueManager = romDownloadQueueManager,
            artworkScraper = artworkScraper,
            appUpdateFlow = appUpdater.flowState,
            onTriggerAppUpdate = { settingsViewModel.handleCheckOrInstallUpdate() },
            onOpenWhatsNew = { settingsViewModel.openWhatsNew() },
            onStartArtworkScrape = { mode -> settingsViewModel.startScrapeQueue(mode) },
            currentVersionName = BuildConfig.VERSION_NAME
        )
    }

    val appsViewModel: AppsViewModel by lazy {
        AppsViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            systemBridge = systemBridge,
            dualScreenEngine = dualScreenEngine,
            shortcutDao = database.shortcutDao(),
            collectionDao = database.collectionDao(),
            preferencesDataSource = preferencesDataSource,
            playSessionTracker = playSessionTracker,
            emulatorProfileDao = database.emulatorProfileDao()
        )
    }

    val companionViewModel: CompanionViewModel by lazy {
        CompanionViewModel(
            coordinator = sessionCoordinator,
            systemBridge = systemBridge,
            dualScreenEngine = dualScreenEngine,
            playSessionTracker = playSessionTracker,
            preferencesDataSource = preferencesDataSource,
            consoleDao = database.consoleDao(),
            gameDao = database.gameDao(),
            shortcutDao = database.shortcutDao(),
            consoleCatalog = consoleCatalog,
            shizukuController = shizukuController,
            retroAchievementsClient = retroAchievementsClient,
            haptics = haptics
        )
    }

    val settingsViewModel: SettingsViewModel by lazy {
        SettingsViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            systemBridge = systemBridge,
            dualScreenEngine = dualScreenEngine,
            preferencesDataSource = preferencesDataSource,
            appStorageManager = appStorageManager,
            remoteServices = remoteServicesRegistry,
            consoleCatalog = consoleCatalog,
            safRomScanner = safRomScanner,
            emulatorLauncher = emulatorLauncher,
            emulatorProfileDao = database.emulatorProfileDao(),
            consoleDao = database.consoleDao(),
            gameDao = database.gameDao(),
            artworkScraper = artworkScraper,
            artworkDiskCache = artworkDiskCache,
            videoSnapResolver = videoSnapResolver,
            appUpdater = appUpdater,
            rommClient = rommClient,
            retroAchievementsClient = retroAchievementsClient,
            backupManager = backupManager,
            saveSnapshotManager = saveSnapshotManager,
            obtainiumPackSyncService = obtainiumPackSyncService,
            gridThumbnailCache = gridThumbnailCache,
            developerLogRecorder = developerLogRecorder,
            performanceTelemetryRecorder = performanceTelemetryRecorder,
            shortcutDao = database.shortcutDao(),
            shizukuController = shizukuController,
            controllerPresenceMonitor = controllerPresenceMonitor,
            deviceCapabilities = deviceCapabilities,
            changelogProvider = { ChangelogParser.readBundledChangelog(appContext) },
            onExportFullDiagnosticBundle = { exportFullDiagnosticBundle() },
            onForceGcAndLeakCheck = { runForceGcAndLeakCheck() },
            onSimulateLowMemoryTrim = { simulateLowMemoryTrim() },
            onClearCoilRamCacheAndDumpStats = { clearCoilRamCacheAndDumpStats() },
            onStartFullAppStressTest = { target ->
                _stressTestActive.value = true
                fullAppStressTestRunner.start(target)
            }
        )
    }

    val isStressTestRunning: Boolean
        get() = stressTestInitialized.get() && fullAppStressTestRunner.isRunning

    val isStressTestScorecardOpen: Boolean
        get() = stressTestInitialized.get() && fullAppStressTestRunner.isScorecardOpen

    val fullAppStressTestRunner: FullAppStressTestRunner by lazy {
        stressTestInitialized.set(true)
        FullAppStressTestRunner(
            appContext = appContext,
            appScope = appScope,
            sessionCoordinator = sessionCoordinator,
            inputRouter = inputRouter,
            preferencesDataSource = preferencesDataSource,
            database = database,
            dualScreenEngine = dualScreenEngine,
            performanceTelemetryRecorder = performanceTelemetryRecorder,
            developerLogRecorder = developerLogRecorder,
            developerTelemetryHub = developerTelemetryHub,
            consoleKeyboardController = consoleKeyboardController,
            libraryViewModelProvider = { libraryViewModel },
            rommViewModelProvider = { rommViewModel },
            retroAchievementsViewModelProvider = { retroAchievementsViewModel },
            downloadsViewModelProvider = { downloadsViewModel },
            appsViewModelProvider = { appsViewModel },
            companionViewModelProvider = { companionViewModel },
            settingsViewModelProvider = { settingsViewModel },
            simulateLowMemoryTrimAction = { simulateLowMemoryTrim() },
            clearCoilRamCacheAction = { clearCoilRamCacheAndDumpStats() },
            runForceGcAndLeakCheckAction = { runForceGcAndLeakCheck() },
            exportDiagnosticBundleAction = { exportFullDiagnosticBundle() },
            exportDiagnosticBundleToFileAction = { targetFile, displayDir ->
                exportFullDiagnosticBundleToFile(targetFile, displayDir)
            }
        )
    }

    fun onLauncherResumed() {
        if (ambientBgmInitialized.get()) {
            ambientBgmController.setLauncherResumed(true)
        }
        if (perfRecorderInitialized.get()) {
            performanceTelemetryRecorder.setGameplaySessionActive(false)
            performanceTelemetryRecorder.setForegroundActive(true)
        }
        controllerPresenceMonitor.refreshNow()
        if (shizukuInitialized.get()) {
            shizukuController.onLauncherResumed(dualScreenEngine.state.value.externalAppOnSecondaryPackage)
        }
    }

    fun onLauncherPaused() {
        if (isStressTestRunning) {
            fullAppStressTestRunner.abort("Auto-stopped: app moved to background")
        }
        if (ambientBgmInitialized.get()) {
            ambientBgmController.setLauncherResumed(false)
        }
        if (perfRecorderInitialized.get()) {
            performanceTelemetryRecorder.setForegroundActive(false)
        }
        if (shizukuInitialized.get()) {
            shizukuController.onLauncherPaused()
        }
    }

    fun onTrimMemory(level: Int) {
        if (MemoryTrimPolicy.shouldTrimMemory(level)) {
            trimMemoryForBackgroundOrEmulator(
                aggressive = MemoryTrimPolicy.isAggressiveTrim(level)
            )
        }
    }

    fun trimMemoryForBackgroundOrEmulator(aggressive: Boolean) {
        runCatching {
            val memoryCache = appContext.imageLoader.memoryCache
            if (aggressive) {
                memoryCache?.clear()
            } else {
                memoryCache?.trimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
            }
        }
        runCatching { FloatingControllerVectors.clearSpriteCache() }
        if (libraryVmInitialized.get()) {
            runCatching { libraryViewModel.clearDetailHydrationCache() }
        }
        if (aggressive) {
            runCatching { LargeLibraryRamOptimizer.clearStringPool() }
            runCatching { systemBridge.trimCaches() }
        }
    }

    suspend fun exportFullDiagnosticBundle(): Result<String> {
        val prefs = preferencesDataSource.preferencesFlow.first()
        performanceTelemetryRecorder.captureImmediateSample()
        val perf = performanceTelemetryRecorder.snapshot.value
        val prefsSummary = com.kvn92.arcds.data.model.DeveloperLogSanitizer.redact(
            "screenMode=${prefs.screenModePreference} theme=${prefs.themePack} " +
                "batterySaver=${prefs.batterySaverMode} reduceMotion=${prefs.reduceMotion} " +
                "rommConfigured=${prefs.rommBaseUrl.isNotBlank()} raConfigured=${prefs.raUsername.isNotBlank()} " +
                "dualScreenMode=${dualScreenEngine.state.value.activeMode}"
        )
        return developerLogRecorder.exportFullDiagnosticBundle(
            activeFlagsSummary = developerTelemetryHub.activeFlagsSummary(),
            preferencesSummary = prefsSummary,
            breadcrumbs = developerTelemetryHub.snapshotBreadcrumbs(24),
            performanceSnapshot = perf
        )
    }

    suspend fun exportFullDiagnosticBundleToFile(
        targetFile: java.io.File,
        displayDir: String
    ): Result<String> {
        val prefs = preferencesDataSource.preferencesFlow.first()
        val perf = performanceTelemetryRecorder.snapshot.value
        val prefsSummary = com.kvn92.arcds.data.model.DeveloperLogSanitizer.redact(
            "screenMode=${prefs.screenModePreference} theme=${prefs.themePack} " +
                "batterySaver=${prefs.batterySaverMode} reduceMotion=${prefs.reduceMotion} " +
                "rommConfigured=${prefs.rommBaseUrl.isNotBlank()} raConfigured=${prefs.raUsername.isNotBlank()} " +
                "dualScreenMode=${dualScreenEngine.state.value.activeMode}"
        )
        return developerLogRecorder.exportFullDiagnosticBundleToFile(
            targetFile = targetFile,
            displayDir = displayDir,
            activeFlagsSummary = developerTelemetryHub.activeFlagsSummary(),
            preferencesSummary = prefsSummary,
            breadcrumbs = developerTelemetryHub.snapshotBreadcrumbs(24),
            performanceSnapshot = perf
        )
    }

    suspend fun runForceGcAndLeakCheck(): String =
        performanceTelemetryRecorder.runForceGcAndLeakCheck()

    suspend fun simulateLowMemoryTrim(): String = withContext(Dispatchers.Default) {
        val before = performanceTelemetryRecorder.captureImmediateSample()
        val beforeMem = appContext.imageLoader.memoryCache?.size ?: 0
        withContext(Dispatchers.Main.immediate) {
            onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
            performanceTelemetryRecorder.recordTrimMemory(
                level = ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW,
                captureAndWriteReport = false
            )
        }
        delay(120L)
        val after = performanceTelemetryRecorder.captureImmediateSample()
        val afterMem = appContext.imageLoader.memoryCache?.size ?: 0
        val freedPss = (before.totalPssMb - after.totalPssMb).coerceAtLeast(0f)
        val summary = "STRESS_TRIM_LOW pss=${before.totalPssMb.toInt()}->${after.totalPssMb.toInt()}MB coilRam=${beforeMem / 1024}->${afterMem / 1024}KB"
        val details = buildString {
            appendLine("trimLevel=TRIM_MEMORY_RUNNING_LOW(${ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW})")
            appendLine("before.pssMb=${before.totalPssMb} after.pssMb=${after.totalPssMb} deltaFreedMb=$freedPss")
            appendLine("before.javaHeapMb=${before.javaHeapUsedMb} after.javaHeapMb=${after.javaHeapUsedMb}")
            appendLine("before.coilMemBytes=$beforeMem after.coilMemBytes=$afterMem")
            appendLine("context=${developerTelemetryHub.currentContextSummary()}")
        }.trimEnd()
        developerLogRecorder.recordInfo("StressTest", summary, details)
        "Low-memory test ran: RAM ${before.totalPssMb.toInt()} -> ${after.totalPssMb.toInt()} MB."
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    suspend fun clearCoilRamCacheAndDumpStats(): String = withContext(Dispatchers.Default) {
        val mc = appContext.imageLoader.memoryCache
        val dc = appContext.imageLoader.diskCache
        val beforeMemBytes = mc?.size?.toLong() ?: 0L
        val maxMemBytes = mc?.maxSize?.toLong() ?: 0L
        val diskBytes = runCatching { dc?.size ?: 0L }.getOrDefault(0L)
        val diskMaxBytes = runCatching { dc?.maxSize ?: 0L }.getOrDefault(0L)
        mc?.clear()
        val afterMemBytes = mc?.size?.toLong() ?: 0L
        val freedMb = (beforeMemBytes - afterMemBytes).coerceAtLeast(0L) / (1024f * 1024f)
        val summary = "COIL_RAM_CLEAR freed=${String.format(java.util.Locale.US, "%.1f", freedMb)}MB mem=${beforeMemBytes / 1024}KB->${afterMemBytes / 1024}KB disk=${diskBytes / (1024 * 1024)}MB"
        val details = buildString {
            appendLine("coil.memoryCache.beforeBytes=$beforeMemBytes maxBytes=$maxMemBytes afterBytes=$afterMemBytes")
            appendLine("coil.diskCache.usedBytes=$diskBytes maxBytes=$diskMaxBytes (untouched)")
            appendLine("context=${developerTelemetryHub.currentContextSummary()}")
        }.trimEnd()
        developerLogRecorder.recordInfo("StressTest", summary, details)
        "Cleared ${String.format(java.util.Locale.US, "%.1f", freedMb)} MB of in-memory artwork (disk cache untouched)."
    }

    fun onStorageAccessRefreshed(force: Boolean = false) {
        if (force) {
            resumeRefreshGate.invalidateStorageRefresh()
        }
        if (storageRefreshJob?.isActive == true) return
        val isInitialRun = didInitialStartupScan.compareAndSet(false, true)
        storageRefreshJob = appScope.launch(Dispatchers.IO) {
            if (isInitialRun) {
                delay(2_200L)
            }
            runCatching { appStorageManager.ensureAppFoldersCreated() }
            runCatching { developerLogRecorder.exportToPublicFolder() }
            runCatching { performanceTelemetryRecorder.exportPerformanceReportToFolder(captureIfMissing = false) }
            runSilentStartupScan(isInitialRun = isInitialRun)
        }
    }

    private suspend fun runSilentStartupScan(isInitialRun: Boolean = false) {
        runCatching {
            delay(if (isInitialRun) 1_200L else 400L)
            val prefs = preferencesDataSource.preferencesFlow.first()
            val roots = appStorageManager.resolveAllScanRoots(
                primaryRomUri = prefs.romRootFolderUri,
                secondaryRomUri = prefs.secondaryRomFolderUri
            )
            if (roots.isNotEmpty()) {
                safRomScanner.scanConfiguredFolder()
                    .onFailure { err ->
                        developerLogRecorder.recordError(
                            source = "StartupScan",
                            summary = err.message ?: "Startup ROM scan failed",
                            throwable = err
                        )
                    }
            }
            if (!prefs.batterySaverMode) {
                val localGames = database.gameDao().getLocalOnlyOnce().map { it.toModel() }
                if (localGames.isNotEmpty()) {
                    gridThumbnailCache.schedulePrebake(localGames, appScope)
                }
            }
        }.onFailure { err ->
            if (err is VirtualMachineError) throw err
            developerLogRecorder.recordError(
                source = "StartupScan",
                summary = err.message ?: "Startup ROM scan crashed",
                throwable = err
            )
        }
    }

    fun refreshEmulatorProfiles() {
        appScope.launch(Dispatchers.IO) {
            runCatching {
                val prefs = preferencesDataSource.preferencesFlow.first()
                val cachedEntries = ObtainiumPackParser.parsePackJson(prefs.obtainiumPackSnapshotJson)
                val allPkgs = buildSet {
                    addAll(EmulatorPresetCatalog.allPackageNames())
                    cachedEntries.forEach { add(it.packageId) }
                }
                emulatorLauncher.invalidateInstalledPackageCache()
                val installed = emulatorLauncher.getInstalledPackages(allPkgs)
                EmulatorPresetCatalog.syncProfilesToDatabase(
                    installedPackages = installed,
                    emulatorProfileDao = database.emulatorProfileDao(),
                    optimizationMode = prefs.emulatorOptimizationMode,
                    obtainiumEntries = cachedEntries
                )
            }
        }
    }

    fun dismissWhatsNew() {
        sessionCoordinator.dismissWhatsNew()
    }

    private val coldBootPrewarmStarted = AtomicBoolean(false)

    /**
     * Concurrently warms DataStore preferences, Room SQLite handle, and the Coil ImageLoader
     * instance off the main thread during cold launch without decoding mismatched untransformed assets.
     */
    fun prewarmColdBootAsync() {
        if (!coldBootPrewarmStarted.compareAndSet(false, true)) return
        appScope.launch(Dispatchers.IO) {
            runCatching { preferencesDataSource.preferencesFlow.first() }
            runCatching { database.consoleDao().getAllOnce() }
            runCatching { appContext.imageLoader }
        }
    }

    /**
     * Runs non-Frame-1 startup housekeeping safely after the first Choreographer frame commits.
     */
    fun onFirstFrameCommitted() {
        if (!coldBootGate.markFirstFrameCommitted()) return
        systemBridge.startMonitoring()
        appScope.launch(Dispatchers.IO) {
            runCatching { developerLogRecorder.importHistoricalProcessExitReasons() }
            runCatching { appStorageManager.ensureAppFoldersCreated() }
        }
        appScope.launch {
            delay(180L)
            romDownloadQueueManager.initialize()
            startTransferNotificationObserver()
            performanceTelemetryRecorder.setForegroundActive(true)
            shizukuController.onLauncherResumed(dualScreenEngine.state.value.externalAppOnSecondaryPackage)
        }
    }

    private fun startTransferNotificationObserver() {
        appScope.launch {
            var wasDownloading = false
            var wasScraping = false
            combine(
                romDownloadQueueManager.queueItems,
                artworkScraper.queueState
            ) { queueItems, scrape ->
                queueItems to scrape
            }.collect { (queueItems, scrape) ->
                val isDownloading = queueItems.any {
                    it.status == DownloadQueueStatus.DOWNLOADING || it.status == DownloadQueueStatus.QUEUED
                }
                val isScraping = scrape.isRunning
                if (isDownloading || isScraping) {
                    TransferNotificationService.sync(appContext)
                } else {
                    if (wasDownloading) {
                        val completedCount = queueItems.count { it.status == DownloadQueueStatus.COMPLETED }
                        val pausedCount = queueItems.count { it.status == DownloadQueueStatus.PAUSED }
                        TransferNotificationService.stop(appContext)
                        if (completedCount > 0 && pausedCount == 0) {
                            val label = if (completedCount == 1) "1 game ready to play." else "$completedCount games ready to play."
                            TransferNotificationService.postCompletionSummary(
                                appContext,
                                "Downloads Complete",
                                label
                            )
                        }
                    } else if (wasScraping) {
                        TransferNotificationService.stop(appContext)
                        launch(Dispatchers.IO) {
                            runCatching {
                                val allGames = database.gameDao().getAllOnce().map { it.toModel() }
                                if (allGames.isNotEmpty()) {
                                    gridThumbnailCache.schedulePrebake(allGames, appScope)
                                }
                            }
                        }
                        if (!scrape.wasCancelled && scrape.completed > 0) {
                            TransferNotificationService.postCompletionSummary(
                                appContext,
                                "Artwork Fetch Complete",
                                "Updated artwork for ${scrape.updated} of ${scrape.completed} games."
                            )
                        }
                    }
                }
                wasDownloading = isDownloading
                wasScraping = isScraping
            }
        }
    }

    init {
        developerLogRecorder.setBreadcrumbsProvider { developerTelemetryHub.snapshotBreadcrumbs(12) }

        appScope.launch {
            combine(
                sessionCoordinator.activeHub,
                sessionCoordinator.focusedPreview
            ) { hub, preview ->
                hub.name to (preview?.title ?: "")
            }.distinctUntilChanged().collect { (hubName, title) ->
                developerTelemetryHub.updateLiveContext(
                    screenSummary = "hub=$hubName",
                    focusSummary = if (title.isNotBlank()) "focus=${title.take(48)}" else ""
                )
            }
        }

        appScope.launch {
            consoleKeyboardController.state
                .map { it.isOpen }
                .distinctUntilChanged()
                .collect { isOpen ->
                    inputRouter.keyboardActive = isOpen
                }
        }

        appScope.launch {
            preferencesDataSource.applyOledControllersDefaultIfNeeded()
            var didAttemptInitialRaSync = false
            var lastBatterySaver = false
            preferencesDataSource.preferencesFlow.collect { prefs ->
                haptics.enabled = prefs.hapticsEnabled
                haptics.intensity = prefs.hapticsIntensity
                inputRouter.swapFaceButtons = prefs.swapFaceButtons
                sessionCoordinator.updateNavigationPreferences(
                    l3Action = prefs.shortcutL3Action,
                    r3Action = prefs.shortcutR3Action,
                    reduceMotion = prefs.reduceMotion
                )
                controllerPresenceMonitor.updatePreference(prefs.inputModePreference)
                consoleKeyboardController.setDualThumbMode(prefs.keyboardDualThumbMode)
                consoleKeyboardController.syncStoredClipboardJson(prefs.keyboardClipboardJson)
                dualScreenEngine.updatePreferences(prefs)
                artworkDiskCache.setCustomArtworkFolderUri(prefs.artworkFolderUri)
                val optConfig = DeviceOptimizationResolver.resolveConfig(
                    caps = deviceCapabilities,
                    profileMode = prefs.optimizationProfileMode,
                    wallpaperMode = prefs.wallpaperPerformanceMode,
                    batterySaverMode = prefs.batterySaverMode
                )
                if (artworkScraperInitialized.get()) {
                    artworkScraper.setParallelWorkers(optConfig.scraperParallelWorkers)
                }
                if (gridThumbInitialized.get()) {
                    gridThumbnailCache.setPrebakeYieldDelayMs(optConfig.thumbnailPrebakeYieldMs)
                    gridThumbnailCache.setBatterySaverMode(prefs.batterySaverMode)
                }
                if (perfRecorderInitialized.get()) {
                    performanceTelemetryRecorder.setBatterySaverMode(prefs.batterySaverMode)
                    performanceTelemetryRecorder.setSpikeProfilerEnabled(prefs.developerSpikeProfilerEnabled)
                }
                developerTelemetryHub.applyPreferences(prefs)
                inputRouter.onInputTrace = if (
                    prefs.developerTraceInputEnabled ||
                    prefs.developerOverlayInputFocusEnabled ||
                    prefs.developerSpikeProfilerEnabled
                ) {
                    { keyLabel, action, latencyMs ->
                        val hubName = sessionCoordinator.activeHub.value.name
                        val focusTitle = sessionCoordinator.focusedPreview.value?.title.orEmpty()
                        developerTelemetryHub.recordInputEvent(
                            keyLabel = keyLabel,
                            action = action,
                            dispatchLatencyMs = latencyMs,
                            hub = hubName,
                            focusTarget = focusTitle
                        )
                    }
                } else {
                    null
                }
                if (prefs.batterySaverMode && !lastBatterySaver) {
                    trimMemoryForBackgroundOrEmulator(aggressive = false)
                }
                lastBatterySaver = prefs.batterySaverMode
                if (ambientBgmInitialized.get() || prefs.ambientBgmEnabled) {
                    ambientBgmController.updateSettings(
                        enabled = prefs.ambientBgmEnabled,
                        volume = prefs.ambientBgmVolume,
                        folderUri = null
                    )
                }
                if (rommClientInitialized.get() || prefs.rommBaseUrl.isNotBlank()) {
                    rommClient.configure(
                        baseUrl = prefs.rommBaseUrl,
                        username = prefs.rommUsername,
                        password = prefs.rommPassword,
                        readOnlyApiToken = prefs.rommApiToken,
                        authMode = prefs.rommAuthMode
                    )
                }
                if (raClientInitialized.get() || prefs.raUsername.isNotBlank() || prefs.raApiKey.isNotBlank()) {
                    retroAchievementsClient.configure(prefs.raUsername, prefs.raApiKey)
                }

                if (!didAttemptInitialRaSync &&
                    prefs.raUsername.isNotBlank() &&
                    prefs.raApiKey.isNotBlank()
                ) {
                    didAttemptInitialRaSync = true
                    launch {
                        delay(2_500L)
                        retroAchievementsClient.fetchUserSummary()
                    }
                }
            }
        }

        appScope.launch {
            playSessionTracker.activeSession.collect { session ->
                val isPlaying = session != null
                ambientBgmController.setPlaySessionActive(isPlaying)
                performanceTelemetryRecorder.setGameplaySessionActive(isPlaying)
            }
        }

        appScope.launch {
            systemBridge.systemStatus
                .map { it.isMediaMuted }
                .distinctUntilChanged()
                .collect { isMuted ->
                    ambientBgmController.setSystemMuted(isMuted)
                }
        }

        appScope.launch {
            appUpdater.flowState.collect { state ->
                if (state is UpdateFlowState.Error) {
                    developerLogRecorder.recordError(
                        source = "AppUpdater",
                        summary = state.message
                    )
                }
            }
        }

        appScope.launch {
            sessionCoordinator.launchIgnition.collect { ignition ->
                if (ignition != null) {
                    performanceTelemetryRecorder.setGameplaySessionActive(true)
                    developerTelemetryHub.recordBreadcrumb("LAUNCH", "ignition=${ignition.title}")
                    ambientBgmController.fadeOutAndPause(durationMs = 320L)
                    trimMemoryForBackgroundOrEmulator(aggressive = false)
                }
            }
        }

        appScope.launch {
            sessionCoordinator.whatsNewDismissedEvents.collect {
                preferencesDataSource.markVersionSeen(
                    versionCode = BuildConfig.VERSION_CODE,
                    versionName = BuildConfig.VERSION_NAME
                )
            }
        }

        appScope.launch {
            sessionCoordinator.permissionsChecklistDismissedEvents.collect { wasFirstRun ->
                if (wasFirstRun) {
                    preferencesDataSource.setPermissionsSetupCompleted(true)
                }
            }
        }

        sessionCoordinator.isOnboardingAuthModalOpenProvider = {
            val s = settingsViewModel.uiState.value
            s.showRommDialog || s.showRaDialog
        }
        sessionCoordinator.onboardingAuthModalCommandHandler = { cmd ->
            settingsViewModel.dispatchOnboardingSubPageCommand(cmd)
        }
        sessionCoordinator.onboardingAuthModalBackHandler = {
            settingsViewModel.dismissOnboardingAuthModal()
        }

        appScope.launch {
            sessionCoordinator.onboardingFinishedEvents.collect { event ->
                preferencesDataSource.setOnboardingCompleted(true)
                if (!event.skipped && event.autoScrapeOnFinish) {
                    val hasRomFolder = !settingsViewModel.uiState.value.preferences.romRootFolderUri.isNullOrBlank()
                    val hasGames = libraryViewModel.uiState.value.gamesInConsole.isNotEmpty() ||
                        libraryViewModel.uiState.value.consoles.isNotEmpty()
                    if (hasRomFolder) {
                        if (!hasGames) {
                            settingsViewModel.scanRomFolder()
                        } else if (!settingsViewModel.uiState.value.scrapeQueueState.isRunning) {
                            settingsViewModel.startScrapeQueue(com.kvn92.arcds.data.model.ScrapeQueueMode.MISSING_ONLY)
                        }
                    }
                }
            }
        }

        appScope.launch {
            sessionCoordinator.onboardingActionRequests.collect { action ->
                when (action) {
                    is com.kvn92.arcds.data.model.OnboardingAction.RequestPermission ->
                        sessionCoordinator.requestPermissionAction(action.id)
                    com.kvn92.arcds.data.model.OnboardingAction.RequestShizukuAutoGrant ->
                        settingsViewModel.autoGrantPermissionsViaShizuku()
                    com.kvn92.arcds.data.model.OnboardingAction.PickPrimaryRomFolder ->
                        settingsViewModel.pickPrimaryRomFolder()
                    com.kvn92.arcds.data.model.OnboardingAction.PickSecondaryRomFolder ->
                        settingsViewModel.pickSecondaryRomFolder()
                    com.kvn92.arcds.data.model.OnboardingAction.ScanRomFolder ->
                        settingsViewModel.scanRomFolder()
                    com.kvn92.arcds.data.model.OnboardingAction.OpenRommLogin ->
                        settingsViewModel.openRommDialogFromOnboarding()
                    com.kvn92.arcds.data.model.OnboardingAction.OpenRaLogin ->
                        settingsViewModel.openRaDialogFromOnboarding()
                }
            }
        }

        appScope.launch {
            sessionCoordinator.onboardingStepDeltaRequests.collect { (step, rowAndForward) ->
                settingsViewModel.handleOnboardingStepDelta(
                    step = step,
                    rowIndex = rowAndForward.first,
                    forward = rowAndForward.second
                )
            }
        }

        appScope.launch {
            sessionCoordinator.onboardingRowConfirmRequests.collect { (step, rowIndex) ->
                settingsViewModel.handleOnboardingRowConfirm(
                    step = step,
                    rowIndex = rowIndex
                )
            }
        }

        sessionCoordinator.setCanOpenCompanionAppDrawer {
            val mode = companionViewModel.uiState.value.surfaceMode
            mode == com.kvn92.arcds.data.model.CompanionSurfaceMode.BROWSING_HUB ||
                mode == com.kvn92.arcds.data.model.CompanionSurfaceMode.APP_DRAWER
        }

        appScope.launch {
            dualScreenEngine.state
                .map { it.activeMode != com.kvn92.arcds.data.model.ActiveScreenMode.SINGLE_LANDSCAPE }
                .distinctUntilChanged()
                .collect { hasDualOrSim ->
                    sessionCoordinator.setHasDualScreen(hasDualOrSim)
                    controllerPresenceMonitor.updateSingleScreenMode(!hasDualOrSim)
                }
        }

        appScope.launch {
            var initializedMode = false
            var lastEffectiveMode: EffectiveInputMode? = null
            var lastHadController = controllerPresenceMonitor.state.value.hasPhysicalController
            controllerPresenceMonitor.state.collect { snap ->
                if (!initializedMode) {
                    initializedMode = true
                    lastEffectiveMode = snap.effectiveMode
                    lastHadController = snap.hasPhysicalController
                    return@collect
                }
                val prevMode = lastEffectiveMode
                val prevHadController = lastHadController
                lastEffectiveMode = snap.effectiveMode
                lastHadController = snap.hasPhysicalController

                if (prevMode == EffectiveInputMode.TOUCH_ONLY && snap.effectiveMode == EffectiveInputMode.HYBRID) {
                    val controllerName = snap.connectedControllerName?.takeIf { it.isNotBlank() }
                    val msg = if (controllerName != null && snap.hasPhysicalController && !prevHadController) {
                        "Controller connected ($controllerName) — Hybrid Mode"
                    } else {
                        "Controller + Touch Hybrid Mode"
                    }
                    sessionCoordinator.postMessage(msg)
                } else if (prevMode == EffectiveInputMode.HYBRID && snap.effectiveMode == EffectiveInputMode.TOUCH_ONLY) {
                    if (consoleKeyboardController.state.value.isOpen) {
                        consoleKeyboardController.requestSwapToNativeImeKeepingText()
                    }
                }
            }
        }

        appScope.launch {
            sessionCoordinator.toggleHapticsRequests.collect {
                settingsViewModel.toggleHaptics()
            }
        }

        appScope.launch {
            sessionCoordinator.toggleDevShowAllConsolesRequests.collect {
                settingsViewModel.toggleDevShowAllConsoles()
            }
        }

        appScope.launch {
            sessionCoordinator.cycleQuickViewRequests.collect { forward ->
                val hub = sessionCoordinator.activeHub.value
                val inDetail = when (hub) {
                    LauncherHub.LIBRARY -> libraryViewModel.uiState.value.isInDetailView
                    LauncherHub.ROMM -> rommViewModel.uiState.value.isInDetailView
                    else -> false
                }
                if (inDetail) {
                    settingsViewModel.cycleGamesViewMode(forward)
                } else {
                    settingsViewModel.cycleConsoleViewMode(forward)
                }
            }
        }

        appScope.launch {
            sessionCoordinator.cycleQuickDensityRequests.collect { forward ->
                val hub = sessionCoordinator.activeHub.value
                val inDetail = when (hub) {
                    LauncherHub.LIBRARY -> libraryViewModel.uiState.value.isInDetailView
                    LauncherHub.ROMM -> rommViewModel.uiState.value.isInDetailView
                    else -> false
                }
                if (inDetail) {
                    settingsViewModel.cycleGamesDensity(forward)
                } else {
                    settingsViewModel.cycleConsoleDensity(forward)
                }
            }
        }

        appScope.launch {
            sessionCoordinator.cycleQuickThemeRequests.collect { forward ->
                settingsViewModel.cycleThemePack(forward)
            }
        }

        appScope.launch {
            sessionCoordinator.cycleQuickSortRequests.collect { forward ->
                when (sessionCoordinator.activeHub.value) {
                    LauncherHub.LIBRARY -> {
                        if (libraryViewModel.uiState.value.isInDetailView) {
                            libraryViewModel.cycleSort(forward)
                        } else {
                            settingsViewModel.cycleConsoleSortOrder(forward)
                        }
                    }
                    LauncherHub.ROMM -> {
                        if (rommViewModel.uiState.value.isInDetailView) {
                            rommViewModel.cycleSort(forward)
                        } else {
                            settingsViewModel.cycleConsoleSortOrder(forward)
                        }
                    }
                    else -> Unit
                }
            }
        }

        appScope.launch {
            sessionCoordinator.toggleMenuSoundsRequests.collect {
                settingsViewModel.toggleMenuSoundsQuick()
            }
        }

        appScope.launch {
            delay(1_800L)
            refreshEmulatorProfiles()
        }

        appScope.launch {
            val prefs = preferencesDataSource.preferencesFlow.first()
            if (!prefs.onboardingCompleted) {
                val hasSecondary = dualScreenEngine.state.value.hasSecondaryDisplay
                sessionCoordinator.openOnboardingWizard(
                    firstRun = true,
                    initialFocusedDisplayChoice = if (hasSecondary) {
                        com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.DISPLAY_DUAL_INDEX
                    } else {
                        com.kvn92.arcds.data.model.ConsoleOnboardingNavigator.DISPLAY_SINGLE_INDEX
                    }
                )
            }
            val versionAdvanced = prefs.lastSeenVersionCode > 0 && (
                prefs.lastSeenVersionCode < BuildConfig.VERSION_CODE ||
                    (prefs.lastSeenChangelogVersion.isNotBlank() &&
                        !prefs.lastSeenChangelogVersion.equals(BuildConfig.VERSION_NAME, ignoreCase = true))
                )
            if (DeviceOptimizationResolver.shouldApplyStartupOptimizationPatch(
                    lastAppliedPatchVersion = prefs.lastAppliedOptimizationPatchVersion,
                    lastSeenVersionCode = prefs.lastSeenVersionCode,
                    currentVersionCode = BuildConfig.VERSION_CODE
                )
            ) {
                val appliedCfg = DeviceOptimizationResolver.resolveConfig(
                    caps = deviceCapabilities,
                    profileMode = prefs.optimizationProfileMode,
                    wallpaperMode = prefs.wallpaperPerformanceMode,
                    batterySaverMode = prefs.batterySaverMode
                )
                preferencesDataSource.markOptimizationPatchApplied(
                    DeviceOptimizationResolver.CURRENT_OPTIMIZATION_PATCH_VERSION
                )
                developerLogRecorder.recordInfo(
                    source = "OptimizationProfile",
                    summary = "OPTIMIZATION_PATCH_APPLIED v${DeviceOptimizationResolver.CURRENT_OPTIMIZATION_PATCH_VERSION} tier=${appliedCfg.resolvedTier.name}",
                    details = "device=${deviceCapabilities.displayLabel}\nbadge=${appliedCfg.summaryBadge}\nscraperWorkers=${appliedCfg.scraperParallelWorkers}"
                )
                if (versionAdvanced) {
                    sessionCoordinator.postMessage(
                        "Applied ${appliedCfg.resolvedTier.shortBadge} 60 FPS optimization patch for ${deviceCapabilities.model.ifBlank { "handheld" }}."
                    )
                }
            }
            if (prefs.lastSeenVersionCode == 0) {
                preferencesDataSource.markVersionSeen(
                    versionCode = BuildConfig.VERSION_CODE,
                    versionName = BuildConfig.VERSION_NAME
                )
            } else if (versionAdvanced) {
                val markdown = withContext(Dispatchers.IO) {
                    ChangelogParser.readBundledChangelog(appContext)
                }
                val digest = ChangelogParser.buildSummaryDigest(
                    markdown = markdown,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    previousVersionName = prefs.lastSeenChangelogVersion,
                    isPostUpdate = true
                )
                if (digest != null) {
                    sessionCoordinator.showWhatsNew(
                        digest = digest,
                        initialTab = com.kvn92.arcds.viewmodel.WhatsNewTab.SUMMARY
                    )
                } else {
                    preferencesDataSource.markVersionSeen(
                        versionCode = BuildConfig.VERSION_CODE,
                        versionName = BuildConfig.VERSION_NAME
                    )
                }
            }
            launch(Dispatchers.IO) {
                delay(3_000L)
                val release = appUpdater.checkForUpdateSilentlyIfDue(
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    autoCheckEnabled = true,
                    lastCheckEpochMs = prefs.lastUpdateCheckEpochMs
                )
                if (release != null) {
                    sessionCoordinator.postMessage(
                        "Update v${release.versionName} available — open Settings or Downloads to install."
                    )
                }
            }
        }
    }
}

/**
 * Pure-Kotlin classifier for Android [ComponentCallbacks2] trim levels.
 * Note that foreground running pressure constants (`5`, `10`, `15`) are numerically smaller than
 * `TRIM_MEMORY_UI_HIDDEN` (`20`), so a naive `level >= TRIM_MEMORY_UI_HIDDEN` check would skip
 * critical foreground low-memory signals.
 */
object MemoryTrimPolicy {
    @Suppress("DEPRECATION")
    fun shouldTrimMemory(level: Int): Boolean =
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN

    @Suppress("DEPRECATION")
    fun isAggressiveTrim(level: Int): Boolean =
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE
}

/**
 * Pure-Kotlin one-shot gate ensuring non-essential cold-boot work runs exactly once
 * after the first frame commits.
 */
class ColdBootDeferralGate {
    private val committed = AtomicBoolean(false)

    val isFirstFrameCommitted: Boolean
        get() = committed.get()

    fun markFirstFrameCommitted(): Boolean = committed.compareAndSet(false, true)
}
