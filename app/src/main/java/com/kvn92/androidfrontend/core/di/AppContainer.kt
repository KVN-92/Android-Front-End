package com.kvn92.androidfrontend.core.di

import android.content.Context
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.audio.AmbientBgmController
import com.kvn92.androidfrontend.core.cache.ArtworkDiskCache
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.ChangelogParser
import com.kvn92.androidfrontend.core.system.EmulatorLauncher
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.GuideDocumentLoader
import com.kvn92.androidfrontend.core.system.LauncherBackupManager
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.core.system.SafRomScanner
import com.kvn92.androidfrontend.core.system.SaveSnapshotManager
import com.kvn92.androidfrontend.core.system.VideoSnapResolver
import com.kvn92.androidfrontend.data.local.LauncherDatabase
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.data.remote.impl.GitHubAppUpdater
import com.kvn92.androidfrontend.data.remote.impl.HttpRetroAchievementsClient
import com.kvn92.androidfrontend.data.remote.impl.HttpRommClient
import com.kvn92.androidfrontend.data.remote.impl.LayeredArtworkScraper
import com.kvn92.androidfrontend.viewmodel.AppsViewModel
import com.kvn92.androidfrontend.viewmodel.CompanionViewModel
import com.kvn92.androidfrontend.viewmodel.HomeViewModel
import com.kvn92.androidfrontend.viewmodel.LauncherSessionCoordinator
import com.kvn92.androidfrontend.viewmodel.LibraryViewModel
import com.kvn92.androidfrontend.viewmodel.SettingsViewModel
import com.kvn92.androidfrontend.viewmodel.StreamingViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Lightweight manual dependency injection container for single-:app modular MVVM.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database = LauncherDatabase.create(appContext)
    val preferencesDataSource = LauncherPreferencesDataSource(appContext)

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val artworkDiskCache = ArtworkDiskCache(appContext)
    val consoleCatalog = BuiltInConsoleCatalog()
    val artworkScraper = LayeredArtworkScraper(
        httpClient = httpClient,
        diskCache = artworkDiskCache,
        consoleCatalog = consoleCatalog,
        preferencesDataSource = preferencesDataSource
    )
    val appUpdater = GitHubAppUpdater(
        context = appContext,
        httpClient = httpClient,
        preferencesDataSource = preferencesDataSource
    )
    val rommClient = HttpRommClient(
        context = appContext,
        httpClient = httpClient,
        diskCache = artworkDiskCache,
        consoleCatalog = consoleCatalog,
        preferencesDataSource = preferencesDataSource
    )
    val retroAchievementsClient = HttpRetroAchievementsClient(
        httpClient = httpClient,
        preferencesDataSource = preferencesDataSource
    )

    // Pass 2B completes all 5/5 remote service integrations.
    val remoteServicesRegistry = RemoteServicesRegistry(
        rommClient = rommClient,
        retroAchievementsClient = retroAchievementsClient,
        artworkScraper = artworkScraper,
        consoleCatalog = consoleCatalog,
        appUpdater = appUpdater
    )

    val haptics = HapticFeedbackController(appContext)
    val inputRouter = ControllerInputRouter()
    val systemBridge = AndroidSystemBridge(appContext)
    val dualScreenEngine = DualScreenEngine(appContext)
    val guideDocumentLoader = GuideDocumentLoader(appContext)
    val videoSnapResolver = VideoSnapResolver(appContext)
    val ambientBgmController = AmbientBgmController(appContext)

    val safRomScanner = SafRomScanner(
        context = appContext,
        consoleCatalog = consoleCatalog,
        consoleDao = database.consoleDao(),
        gameDao = database.gameDao(),
        preferencesDataSource = preferencesDataSource
    )
    val emulatorLauncher = EmulatorLauncher(
        context = appContext,
        emulatorProfileDao = database.emulatorProfileDao(),
        consoleCatalog = consoleCatalog
    )
    val playSessionTracker = PlaySessionTracker(
        gameDao = database.gameDao(),
        shortcutDao = database.shortcutDao()
    )
    val backupManager = LauncherBackupManager(
        context = appContext,
        preferencesDataSource = preferencesDataSource,
        gameDao = database.gameDao(),
        emulatorProfileDao = database.emulatorProfileDao(),
        shortcutDao = database.shortcutDao(),
        collectionDao = database.collectionDao()
    )
    val saveSnapshotManager = SaveSnapshotManager(
        context = appContext,
        preferencesDataSource = preferencesDataSource,
        backupManager = backupManager
    )

    val sessionCoordinator = LauncherSessionCoordinator(
        inputRouter = inputRouter,
        haptics = haptics,
        systemBridge = systemBridge,
        scope = appScope
    )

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
            preferencesDataSource = preferencesDataSource,
            emulatorLauncher = emulatorLauncher,
            playSessionTracker = playSessionTracker,
            artworkScraper = artworkScraper,
            artworkDiskCache = artworkDiskCache,
            rommClient = rommClient,
            retroAchievementsClient = retroAchievementsClient
        )
    }

    val homeViewModel: HomeViewModel by lazy {
        HomeViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            systemBridge = systemBridge,
            consoleDao = database.consoleDao(),
            gameDao = database.gameDao(),
            shortcutDao = database.shortcutDao(),
            emulatorProfileDao = database.emulatorProfileDao(),
            collectionDao = database.collectionDao(),
            preferencesDataSource = preferencesDataSource,
            emulatorLauncher = emulatorLauncher,
            playSessionTracker = playSessionTracker,
            rommClient = rommClient,
            retroAchievementsClient = retroAchievementsClient,
            videoSnapResolver = videoSnapResolver,
            onOpenConsoleInLibrary = { consoleId -> libraryViewModel.openConsole(consoleId) },
            onOpenCollectionInLibrary = { collectionId -> libraryViewModel.openCustomCollection(collectionId) }
        )
    }

    val appsViewModel: AppsViewModel by lazy {
        AppsViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            systemBridge = systemBridge,
            shortcutDao = database.shortcutDao(),
            collectionDao = database.collectionDao(),
            preferencesDataSource = preferencesDataSource,
            playSessionTracker = playSessionTracker
        )
    }

    val streamingViewModel: StreamingViewModel by lazy {
        StreamingViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            systemBridge = systemBridge
        )
    }

    val companionViewModel: CompanionViewModel by lazy {
        CompanionViewModel(
            coordinator = sessionCoordinator,
            systemBridge = systemBridge,
            dualScreenEngine = dualScreenEngine,
            retroAchievementsClient = retroAchievementsClient,
            playSessionTracker = playSessionTracker,
            guideDocumentLoader = guideDocumentLoader,
            preferencesDataSource = preferencesDataSource,
            consoleDao = database.consoleDao(),
            gameDao = database.gameDao(),
            shortcutDao = database.shortcutDao()
        )
    }

    val settingsViewModel: SettingsViewModel by lazy {
        SettingsViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            systemBridge = systemBridge,
            dualScreenEngine = dualScreenEngine,
            preferencesDataSource = preferencesDataSource,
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
            changelogProvider = { ChangelogParser.readBundledChangelog(appContext) }
        )
    }

    fun onLauncherResumed() {
        ambientBgmController.setLauncherResumed(true)
    }

    fun onLauncherPaused() {
        ambientBgmController.setLauncherResumed(false)
    }

    fun refreshEmulatorProfiles() {
        appScope.launch(Dispatchers.IO) {
            runCatching {
                val installed = emulatorLauncher.getInstalledPackages(EmulatorPresetCatalog.allPackageNames())
                EmulatorPresetCatalog.syncProfilesToDatabase(installed, database.emulatorProfileDao())
            }
        }
    }

    fun dismissWhatsNew() {
        sessionCoordinator.dismissWhatsNew()
    }

    init {
        appScope.launch {
            var didAttemptInitialRaSync = false
            preferencesDataSource.preferencesFlow.collect { prefs ->
                haptics.enabled = prefs.hapticsEnabled
                dualScreenEngine.updatePreferences(prefs)
                ambientBgmController.updateSettings(
                    enabled = prefs.ambientBgmEnabled,
                    volume = prefs.ambientBgmVolume,
                    folderUri = prefs.ambientBgmFolderUri
                )
                rommClient.configure(prefs.rommBaseUrl, prefs.rommApiToken)
                retroAchievementsClient.configure(prefs.raUsername, prefs.raApiKey)

                if (!didAttemptInitialRaSync &&
                    prefs.raUsername.isNotBlank() &&
                    prefs.raApiKey.isNotBlank()
                ) {
                    didAttemptInitialRaSync = true
                    launch { retroAchievementsClient.fetchUserSummary() }
                }
            }
        }

        appScope.launch {
            playSessionTracker.activeSession.collect { session ->
                ambientBgmController.setPlaySessionActive(session != null)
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

        refreshEmulatorProfiles()

        appScope.launch {
            val prefs = preferencesDataSource.preferencesFlow.first()
            if (prefs.lastSeenVersionCode == 0) {
                preferencesDataSource.markVersionSeen(
                    versionCode = BuildConfig.VERSION_CODE,
                    versionName = BuildConfig.VERSION_NAME
                )
            } else if (prefs.lastSeenVersionCode < BuildConfig.VERSION_CODE) {
                val markdown = ChangelogParser.readBundledChangelog(appContext)
                val section = ChangelogParser.findSectionForVersion(markdown, BuildConfig.VERSION_NAME)
                if (section != null) {
                    sessionCoordinator.showWhatsNew(section)
                } else {
                    preferencesDataSource.markVersionSeen(
                        versionCode = BuildConfig.VERSION_CODE,
                        versionName = BuildConfig.VERSION_NAME
                    )
                }
            }
        }
    }
}
