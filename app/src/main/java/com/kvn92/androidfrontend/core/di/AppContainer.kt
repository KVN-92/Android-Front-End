package com.kvn92.androidfrontend.core.di

import android.content.Context
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.cache.ArtworkDiskCache
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.core.system.ChangelogParser
import com.kvn92.androidfrontend.core.system.EmulatorLauncher
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.core.system.SafRomScanner
import com.kvn92.androidfrontend.data.local.LauncherDatabase
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.data.remote.impl.GitHubAppUpdater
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

    // Pass 2A connects ConsoleCatalog, ArtworkScraper, and AppUpdater (3/5).
    // RommClient and RetroAchievementsClient stay null until Pass 2B.
    val remoteServicesRegistry = RemoteServicesRegistry(
        artworkScraper = artworkScraper,
        consoleCatalog = consoleCatalog,
        appUpdater = appUpdater
    )

    val haptics = HapticFeedbackController(appContext)
    val inputRouter = ControllerInputRouter()
    val systemBridge = AndroidSystemBridge(appContext)
    val dualScreenEngine = DualScreenEngine(appContext)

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
        gameDao = database.gameDao()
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
            preferencesDataSource = preferencesDataSource,
            emulatorLauncher = emulatorLauncher,
            playSessionTracker = playSessionTracker,
            artworkScraper = artworkScraper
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
            preferencesDataSource = preferencesDataSource,
            emulatorLauncher = emulatorLauncher,
            playSessionTracker = playSessionTracker,
            onOpenConsoleInLibrary = { consoleId -> libraryViewModel.openConsole(consoleId) }
        )
    }

    val appsViewModel: AppsViewModel by lazy {
        AppsViewModel(
            coordinator = sessionCoordinator,
            haptics = haptics,
            systemBridge = systemBridge,
            shortcutDao = database.shortcutDao()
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
            dualScreenEngine = dualScreenEngine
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
            gameDao = database.gameDao(),
            artworkScraper = artworkScraper,
            appUpdater = appUpdater,
            changelogProvider = { ChangelogParser.readBundledChangelog(appContext) }
        )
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
            preferencesDataSource.preferencesFlow.collect { prefs ->
                haptics.enabled = prefs.hapticsEnabled
                dualScreenEngine.updatePreferences(prefs)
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
                // Fresh install: silently record current version without popping an upgrade dialog.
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
