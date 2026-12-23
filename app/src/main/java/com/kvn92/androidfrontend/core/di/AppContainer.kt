package com.kvn92.androidfrontend.core.di

import android.content.Context
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.input.HapticFeedbackController
import com.kvn92.androidfrontend.core.system.AndroidSystemBridge
import com.kvn92.androidfrontend.data.local.LauncherDatabase
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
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

/**
 * Lightweight manual dependency injection container for single-:app modular MVVM.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database = LauncherDatabase.create(appContext)
    val preferencesDataSource = LauncherPreferencesDataSource(appContext)

    // Pass 2 remote service slots remain null in Pass 1 (no fake implementations).
    val remoteServicesRegistry = RemoteServicesRegistry()

    val haptics = HapticFeedbackController(appContext)
    val inputRouter = ControllerInputRouter()
    val systemBridge = AndroidSystemBridge(appContext)
    val dualScreenEngine = DualScreenEngine(appContext)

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
            preferencesDataSource = preferencesDataSource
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
            preferencesDataSource = preferencesDataSource,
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
            remoteServices = remoteServicesRegistry
        )
    }

    init {
        appScope.launch {
            preferencesDataSource.preferencesFlow.collect { prefs ->
                haptics.enabled = prefs.hapticsEnabled
                dualScreenEngine.updatePreferences(prefs)
            }
        }
        appScope.launch {
            val prefs = preferencesDataSource.preferencesFlow.first()
            if (prefs.lastSeenVersionCode < BuildConfig.VERSION_CODE) {
                preferencesDataSource.markVersionSeen(
                    versionCode = BuildConfig.VERSION_CODE,
                    versionName = BuildConfig.VERSION_NAME
                )
            }
        }
    }
}
