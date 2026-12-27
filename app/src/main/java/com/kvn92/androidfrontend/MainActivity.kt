package com.kvn92.androidfrontend

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.kvn92.androidfrontend.core.display.ImmersiveModeController
import com.kvn92.androidfrontend.core.display.LauncherOrientationPolicy
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.LauncherPermissionId
import com.kvn92.androidfrontend.data.model.LocalArtSlot
import com.kvn92.androidfrontend.ui.screens.LauncherRootScaffold
import com.kvn92.androidfrontend.ui.theme.ConsoleLauncherTheme
import com.kvn92.androidfrontend.viewmodel.LibraryUiEffect
import com.kvn92.androidfrontend.viewmodel.SettingsUiEffect
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Primary display HOME launcher activity.
 * Restores Companion screen on secondary display during start, resume, hot-plug,
 * and every Home button press (onNewIntent / CATEGORY_HOME).
 */
class MainActivity : ComponentActivity() {
    private val container get() = (application as ConsoleLauncherApp).container
    private var immersiveModeEnabled: Boolean = true
    private var lastAppliedImmersiveMode: Boolean? = null
    private var pendingGuideGameId: String? = null
    private var pendingLocalArtTarget: Pair<String, LocalArtSlot>? = null
    private var pendingVideoSnapGameId: String? = null
    private var isMediaReceiverRegistered: Boolean = false
    private var homeCompanionWatchdogJob: Job? = null
    @Volatile
    private var homeRestoreGuardUntilMs: Long = 0L
    @Volatile
    private var isActivityResumedInForeground: Boolean = false

    private val sdCardStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            container.onStorageAccessRefreshed()
        }
    }

    private val defaultHomeLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        container.systemBridge.refreshStatus()
    }

    private val safFolderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            container.systemBridge.persistSafFolderPermission(uri)
            container.settingsViewModel.onRomFolderSelected(uri.toString())
        }
    }

    private val secondaryRomFolderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            container.systemBridge.persistSafFolderPermission(uri)
            container.settingsViewModel.onSecondaryRomFolderSelected(uri.toString())
        }
    }

    private val artworkFolderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            container.systemBridge.persistSafFolderPermission(uri)
            container.settingsViewModel.onArtworkFolderSelected(uri.toString())
        }
    }

    private val legacyStoragePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        container.onStorageAccessRefreshed()
        container.systemBridge.refreshStatus()
        container.sessionCoordinator.postMessage(
            if (granted) {
                "Storage access granted. Created /ConsoleFrontEnd folders."
            } else {
                "Storage permission denied. You can still pick custom SAF folders in Settings."
            }
        )
    }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        container.systemBridge.refreshStatus()
        container.sessionCoordinator.postMessage(
            if (granted) "Bluetooth status enabled." else "Nearby Devices permission skipped."
        )
    }

    private val notificationsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        container.systemBridge.refreshStatus()
        container.sessionCoordinator.postMessage(
            if (granted) "Download progress notifications enabled." else "Notifications skipped."
        )
    }

    private val backupExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            container.settingsViewModel.onExportBackupUriSelected(uri.toString())
        }
    }

    private val backupImportLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            container.settingsViewModel.onRestoreBackupUriSelected(uri.toString())
        }
    }

    private val guideFilePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetGameId = pendingGuideGameId
        pendingGuideGameId = null
        if (uri != null && !targetGameId.isNullOrBlank()) {
            container.systemBridge.persistSafDocumentReadPermission(uri)
            container.libraryViewModel.attachLocalGuide(targetGameId, uri.toString())
        }
    }

    private val localArtPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = pendingLocalArtTarget
        pendingLocalArtTarget = null
        if (uri != null && target != null) {
            val stream = runCatching { contentResolver.openInputStream(uri) }.getOrNull()
            container.libraryViewModel.importLocalArtwork(target.first, target.second, stream)
        }
    }

    private val videoSnapPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetGameId = pendingVideoSnapGameId
        pendingVideoSnapGameId = null
        if (uri != null && !targetGameId.isNullOrBlank()) {
            container.systemBridge.persistSafDocumentReadPermission(uri)
            container.libraryViewModel.attachVideoSnap(targetGameId, uri.toString())
        }
    }

    private val saveFolderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            container.systemBridge.persistSafFolderPermission(uri)
            container.settingsViewModel.onSaveFolderSelected(uri.toString())
        }
    }

    private val saveSnapshotExportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            container.settingsViewModel.onExportSaveSnapshotUriSelected(uri.toString())
        }
    }

    private val saveSnapshotRestoreLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            container.settingsViewModel.onRestoreSaveSnapshotUriSelected(uri.toString())
        }
    }

    private val customWallpaperPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val stream = runCatching { contentResolver.openInputStream(uri) }.getOrNull()
            container.settingsViewModel.importCustomWallpaper(stream)
        }
    }

    private val ambientBgmFolderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            container.systemBridge.persistSafFolderPermission(uri)
            container.settingsViewModel.onAmbientBgmFolderSelected(uri.toString())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (redirectToPrimaryDisplayIfNeeded()) return

        immersiveModeEnabled = container.settingsViewModel.uiState.value.preferences.immersiveModeEnabled
        ImmersiveModeController.apply(window, immersiveModeEnabled)
        lastAppliedImmersiveMode = immersiveModeEnabled

        container.dualScreenEngine.updateConfiguration(resources.configuration)
        applyOrientationPolicy()

        lifecycleScope.launch {
            container.settingsViewModel.uiState
                .map { it.preferences.immersiveModeEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    immersiveModeEnabled = enabled
                    if (lastAppliedImmersiveMode != enabled) {
                        lastAppliedImmersiveMode = enabled
                        ImmersiveModeController.apply(window, enabled)
                    }
                }
        }

        lifecycleScope.launch {
            combine(
                container.systemBridge.windowBrightnessOverride,
                container.dualScreenEngine.state,
                container.companionViewModel.uiState
            ) { override, displayState, companionState ->
                val dimThisWindow = displayState.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY &&
                    displayState.swapDisplays &&
                    companionState.isCompanionSleeping
                if (dimThisWindow) {
                    if (companionState.companionDimMode == CompanionGameDimMode.BLACKOUT) 0.01f else 0.04f
                } else {
                    override ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }.distinctUntilChanged().collect { brightness ->
                val attrs = window.attributes
                if (attrs.screenBrightness != brightness) {
                    attrs.screenBrightness = brightness
                    window.attributes = attrs
                }
            }
        }

        lifecycleScope.launch {
            container.libraryViewModel.effects.collect { effect ->
                when (effect) {
                    is LibraryUiEffect.LaunchGuideFilePicker -> {
                        pendingGuideGameId = effect.gameId
                        runCatching {
                            guideFilePickerLauncher.launch(arrayOf("application/pdf", "text/plain", "text/markdown", "*/*"))
                        }.onFailure {
                            pendingGuideGameId = null
                            container.sessionCoordinator.postMessage("Document picker unavailable on this device.")
                        }
                    }
                    is LibraryUiEffect.LaunchLocalImagePicker -> {
                        pendingLocalArtTarget = effect.gameId to effect.slot
                        runCatching {
                            localArtPickerLauncher.launch(arrayOf("image/*"))
                        }.onFailure {
                            pendingLocalArtTarget = null
                            container.sessionCoordinator.postMessage("Image picker unavailable on this device.")
                        }
                    }
                    is LibraryUiEffect.LaunchVideoSnapPicker -> {
                        pendingVideoSnapGameId = effect.gameId
                        runCatching {
                            videoSnapPickerLauncher.launch(arrayOf("video/*"))
                        }.onFailure {
                            pendingVideoSnapGameId = null
                            container.sessionCoordinator.postMessage("Video picker unavailable on this device.")
                        }
                    }
                }
            }
        }

        lifecycleScope.launch {
            container.settingsViewModel.effects.collect { effect ->
                when (effect) {
                    SettingsUiEffect.RequestDefaultHomeRole -> {
                        val roleIntent = container.systemBridge.createDefaultHomeRoleIntent()
                        if (roleIntent != null) {
                            runCatching { defaultHomeLauncher.launch(roleIntent) }
                                .onFailure { container.systemBridge.openHomeSettingsFallback() }
                        } else {
                            container.systemBridge.openHomeSettingsFallback()
                        }
                    }
                    SettingsUiEffect.RequestAllFilesStorageAccess -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            if (!container.appStorageManager.openAllFilesAccessSettings()) {
                                container.sessionCoordinator.postMessage("Storage access settings unavailable on this device.")
                            }
                        } else {
                            runCatching {
                                legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            }.onFailure {
                                container.sessionCoordinator.postMessage("Storage permission dialog unavailable on this device.")
                            }
                        }
                    }
                    is SettingsUiEffect.LaunchSafFolderPicker -> {
                        val initial = effect.initialUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                        runCatching { safFolderPickerLauncher.launch(initial) }
                            .onFailure { container.sessionCoordinator.postMessage("Folder picker unavailable on this device.") }
                    }
                    is SettingsUiEffect.LaunchSecondaryRomFolderPicker -> {
                        val initial = effect.initialUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                        runCatching { secondaryRomFolderPickerLauncher.launch(initial) }
                            .onFailure { container.sessionCoordinator.postMessage("Folder picker unavailable on this device.") }
                    }
                    SettingsUiEffect.LaunchArtworkFolderPicker -> {
                        runCatching { artworkFolderPickerLauncher.launch(null) }
                            .onFailure { container.sessionCoordinator.postMessage("Folder picker unavailable on this device.") }
                    }
                    SettingsUiEffect.OpenUnknownSourcesSettings -> {
                        container.appUpdater.openUnknownAppSourcesSettings()
                    }
                    is SettingsUiEffect.LaunchBackupExport -> {
                        runCatching { backupExportLauncher.launch(effect.suggestedFileName) }
                            .onFailure { container.sessionCoordinator.postMessage("Backup file picker unavailable.") }
                    }
                    SettingsUiEffect.LaunchBackupImport -> {
                        runCatching { backupImportLauncher.launch(arrayOf("application/json", "*/*")) }
                            .onFailure { container.sessionCoordinator.postMessage("Backup file picker unavailable.") }
                    }
                    SettingsUiEffect.LaunchSaveFolderPicker -> {
                        runCatching { saveFolderPickerLauncher.launch(null) }
                            .onFailure { container.sessionCoordinator.postMessage("Folder picker unavailable on this device.") }
                    }
                    is SettingsUiEffect.LaunchSaveSnapshotExport -> {
                        runCatching { saveSnapshotExportLauncher.launch(effect.suggestedFileName) }
                            .onFailure { container.sessionCoordinator.postMessage("Snapshot file picker unavailable.") }
                    }
                    SettingsUiEffect.LaunchSaveSnapshotRestore -> {
                        runCatching { saveSnapshotRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
                            .onFailure { container.sessionCoordinator.postMessage("Snapshot file picker unavailable.") }
                    }
                    SettingsUiEffect.LaunchCustomWallpaperPicker -> {
                        runCatching { customWallpaperPickerLauncher.launch(arrayOf("image/*")) }
                            .onFailure { container.sessionCoordinator.postMessage("Image picker unavailable on this device.") }
                    }
                    SettingsUiEffect.LaunchAmbientBgmFolderPicker -> {
                        runCatching { ambientBgmFolderPickerLauncher.launch(null) }
                            .onFailure { container.sessionCoordinator.postMessage("Folder picker unavailable on this device.") }
                    }
                }
            }
        }

        lifecycleScope.launch {
            container.sessionCoordinator.homeRestoreEvents.collect { reason ->
                schedulePostHomeCompanionVerify(reason)
                ensureCompanion(reason, forceRestore = true)
            }
        }

        lifecycleScope.launch {
            container.dualScreenEngine.companionStoppedEvents.collect {
                val state = container.dualScreenEngine.state.value
                if (isActivityResumedInForeground &&
                    System.currentTimeMillis() <= homeRestoreGuardUntilMs &&
                    state.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY &&
                    state.externalAppOnSecondaryPackage == null
                ) {
                    ensureCompanion("Post-Home Companion Reclaim", forceRestore = true)
                }
            }
        }

        lifecycleScope.launch {
            var lastKey: Pair<ActiveScreenMode, Int?>? = null
            container.dualScreenEngine.state.collect { displayState ->
                applyOrientationPolicy()
                val key = displayState.activeMode to displayState.secondaryDisplayId
                if (key != lastKey) {
                    lastKey = key
                    if (displayState.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY) {
                        ensureCompanion("Display Topology Update", forceRestore = true)
                    }
                }
            }
        }

        lifecycleScope.launch {
            container.sessionCoordinator.permissionActionRequests.collect { id ->
                handlePermissionAction(id)
            }
        }

        lifecycleScope.launch {
            container.consoleKeyboardController.state
                .map { it.isOpen }
                .distinctUntilChanged()
                .collect { isOpen ->
                    if (isOpen && container.dualScreenEngine.state.value.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY) {
                        ensureCompanion("Console Keyboard Opened", forceRestore = true)
                    }
                }
        }

        setContent {
            val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
            ConsoleLauncherTheme(
                themePack = settingsState.preferences.themePack,
                swapFaceButtons = settingsState.preferences.swapFaceButtons,
                reduceMotion = settingsState.preferences.reduceMotion,
                buttonGlyphStyle = settingsState.preferences.buttonGlyphStyle
            ) {
                val displayState by container.dualScreenEngine.state.collectAsStateWithLifecycle()
                var statusBanner by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(Unit) {
                    container.sessionCoordinator.statusMessage.collect { msg ->
                        statusBanner = msg
                        delay(2800L)
                        if (statusBanner == msg) statusBanner = null
                    }
                }

                // Never allow Back to finish the Home launcher activity.
                BackHandler(enabled = true) {
                    container.inputRouter.emitSystemBack()
                }

                LauncherRootScaffold(
                    activeMode = displayState.activeMode,
                    swapDisplays = displayState.swapDisplays,
                    primaryContent = { compact, mod ->
                        BoundPrimarySurface(
                            container = container,
                            compact = compact,
                            statusBanner = statusBanner,
                            modifier = mod
                        )
                    },
                    companionContent = { mod ->
                        BoundCompanionSurface(
                            container = container,
                            modifier = mod
                        )
                    },
                    onVirtualCommand = { command ->
                        container.inputRouter.emitVirtual(command)
                    },
                    onVirtualCommandPress = { command ->
                        container.inputRouter.onVirtualButtonPress(command, lifecycleScope)
                    },
                    onVirtualCommandRelease = { command ->
                        container.inputRouter.onVirtualButtonRelease(command)
                    },
                    onLeftStickChange = { x, y ->
                        container.inputRouter.updateVirtualLeftStick(x, y, lifecycleScope)
                    },
                    onRightStickChange = { x, y ->
                        container.inputRouter.updateVirtualRightStick(x, y, lifecycleScope)
                    },
                    swapFaceButtons = settingsState.preferences.swapFaceButtons,
                    modifier = when {
                        !settingsState.preferences.immersiveModeEnabled ->
                            Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                        displayState.activeMode == ActiveScreenMode.SIMULATED_DUAL_PORTRAIT ->
                            Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                        else -> Modifier.fillMaxSize()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val isHomeIntent = intent.hasCategory(Intent.CATEGORY_HOME)
        if (isHomeIntent) {
            container.sessionCoordinator.requestHomeRestore("Hardware Home Intent")
            schedulePostHomeCompanionVerify("Hardware Home Intent")
        } else {
            ensureCompanion("Activity NewIntent", forceRestore = false)
        }
    }

    override fun onStart() {
        super.onStart()
        if (!isMediaReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_MEDIA_MOUNTED)
                addAction(Intent.ACTION_MEDIA_UNMOUNTED)
                addAction(Intent.ACTION_MEDIA_EJECT)
                addAction(Intent.ACTION_MEDIA_REMOVED)
                addDataScheme("file")
            }
            runCatching {
                ContextCompat.registerReceiver(
                    this,
                    sdCardStateReceiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
                isMediaReceiverRegistered = true
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (isMediaReceiverRegistered) {
            runCatching { unregisterReceiver(sdCardStateReceiver) }
            isMediaReceiverRegistered = false
        }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumedInForeground = true
        window.decorView.post {
            if (isActivityResumedInForeground) {
                container.performanceTelemetryRecorder.attachWindow(window)
            }
        }
        container.emulatorLauncher.setHostResumedChecker { isActivityResumedInForeground }
        container.emulatorLauncher.setForegroundActivityStarter { intent -> startActivity(intent) }
        container.appUpdater.setForegroundActivityStarter { intent, options -> startActivity(intent, options) }
        ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
        if (!container.emulatorLauncher.isLaunchHandoffInFlight) {
            container.onLauncherResumed()
        }
        container.systemBridge.refreshStatus()
        container.dualScreenEngine.updateConfiguration(resources.configuration)
        container.onStorageAccessRefreshed()
        container.appsViewModel.refreshInstalledApps()
        container.refreshEmulatorProfiles()
        if (!container.emulatorLauncher.isLaunchHandoffInFlight) {
            lifecycleScope.launch {
                val minutes = container.playSessionTracker.finishActiveSessionIfAny()
                if (minutes > 0) {
                    container.sessionCoordinator.postMessage("Saved +${minutes}m play time.")
                }
            }
        }
        applyOrientationPolicy()
        if (container.dualScreenEngine.state.value.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY) {
            ensureCompanion("MainActivity Resume", forceRestore = false)
            schedulePostHomeCompanionVerify("MainActivity Resume")
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
        } else {
            container.inputRouter.cancelAxisRepeat()
        }
    }

    override fun onPause() {
        super.onPause()
        isActivityResumedInForeground = false
        container.performanceTelemetryRecorder.detachWindow(window)
        homeCompanionWatchdogJob?.cancel()
        homeCompanionWatchdogJob = null
        container.emulatorLauncher.notifyHostActivityPaused()
        container.emulatorLauncher.setHostResumedChecker { false }
        container.emulatorLauncher.setForegroundActivityStarter(null)
        container.appUpdater.setForegroundActivityStarter(null)
        container.onLauncherPaused()
        container.inputRouter.cancelAxisRepeat()
    }

    private fun schedulePostHomeCompanionVerify(reason: String) {
        homeRestoreGuardUntilMs = System.currentTimeMillis() + 1_000L
        homeCompanionWatchdogJob?.cancel()
        homeCompanionWatchdogJob = lifecycleScope.launch {
            for (delayMs in longArrayOf(160L, 450L)) {
                delay(delayMs)
                val state = container.dualScreenEngine.state.value
                if (isActivityResumedInForeground &&
                    state.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY &&
                    state.externalAppOnSecondaryPackage == null &&
                    !container.dualScreenEngine.isCompanionResumedOn(state.secondaryDisplayId)
                ) {
                    ensureCompanion("$reason (Watchdog)", forceRestore = true)
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        container.dualScreenEngine.updateConfiguration(newConfig)
        applyOrientationPolicy()
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (container.inputRouter.onKeyEvent(event, lifecycleScope)) {
            return true
        }
        if (container.consoleKeyboardController.handleHardwareKey(
                keyCode = event.keyCode,
                unicodeChar = event.unicodeChar,
                actionDown = event.action == KeyEvent.ACTION_DOWN
            )
        ) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (container.inputRouter.onGenericMotionEvent(event, lifecycleScope)) {
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    private fun ensureCompanion(reason: String, forceRestore: Boolean = false) {
        container.dualScreenEngine.ensureCompanionOnSecondaryDisplay(
            hostActivity = this,
            reason = reason,
            forceRestore = forceRestore,
            fallbackContent = {
                val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
                ConsoleLauncherTheme(
                    themePack = settingsState.preferences.themePack,
                    swapFaceButtons = settingsState.preferences.swapFaceButtons,
                    reduceMotion = settingsState.preferences.reduceMotion,
                    buttonGlyphStyle = settingsState.preferences.buttonGlyphStyle
                ) {
                    val state by container.dualScreenEngine.state.collectAsStateWithLifecycle()
                    if (state.swapDisplays) {
                        BoundPrimarySurface(
                            container = container,
                            compact = false,
                            statusBanner = null
                        )
                    } else {
                        BoundCompanionSurface(container = container)
                    }
                }
            }
        )
    }

    private fun handlePermissionAction(id: LauncherPermissionId) {
        when (id) {
            LauncherPermissionId.ALL_FILES_ACCESS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    if (!container.appStorageManager.openAllFilesAccessSettings()) {
                        container.sessionCoordinator.postMessage("Storage access settings unavailable on this device.")
                    }
                } else {
                    runCatching {
                        legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    }.onFailure {
                        container.sessionCoordinator.postMessage("Storage permission dialog unavailable on this device.")
                    }
                }
            }
            LauncherPermissionId.DEFAULT_HOME -> {
                val roleIntent = container.systemBridge.createDefaultHomeRoleIntent()
                if (roleIntent != null) {
                    runCatching { defaultHomeLauncher.launch(roleIntent) }
                        .onFailure { container.systemBridge.openHomeSettingsFallback() }
                } else {
                    container.systemBridge.openHomeSettingsFallback()
                }
            }
            LauncherPermissionId.BLUETOOTH_CONNECT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    lifecycleScope.launch {
                        val prefs = container.preferencesDataSource.preferencesFlow.first()
                        val permanentlyDenied = prefs.bluetoothPermissionAsked &&
                            !shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT)
                        if (permanentlyDenied) {
                            container.systemBridge.openAppInfoSettings()
                        } else {
                            container.preferencesDataSource.setBluetoothPermissionAsked(true)
                            runCatching {
                                bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }.onFailure {
                                container.systemBridge.openAppInfoSettings()
                            }
                        }
                    }
                }
            }
            LauncherPermissionId.SYSTEM_BRIGHTNESS -> {
                container.systemBridge.openWriteSettingsPermission()
            }
            LauncherPermissionId.INSTALL_UNKNOWN_APPS -> {
                container.systemBridge.openUnknownAppSourcesSettings()
            }
            LauncherPermissionId.UNRESTRICTED_BATTERY -> {
                container.systemBridge.openBatteryOptimizationSettings()
            }
            LauncherPermissionId.POST_NOTIFICATIONS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    lifecycleScope.launch {
                        val prefs = container.preferencesDataSource.preferencesFlow.first()
                        val permanentlyDenied = prefs.notificationsPermissionAsked &&
                            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                        if (permanentlyDenied) {
                            container.systemBridge.openAppInfoSettings()
                        } else {
                            container.preferencesDataSource.setNotificationsPermissionAsked(true)
                            runCatching {
                                notificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }.onFailure {
                                container.systemBridge.openAppInfoSettings()
                            }
                        }
                    }
                }
            }
            LauncherPermissionId.OVERLAY_FALLBACK -> {
                container.systemBridge.openOverlayPermissionSettings()
            }
        }
    }

    private fun applyOrientationPolicy() {
        val desired = when (container.dualScreenEngine.resolveOrientationPolicy()) {
            LauncherOrientationPolicy.SENSOR_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            LauncherOrientationPolicy.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            LauncherOrientationPolicy.FREE_USER_SENSOR -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        }
        runCatching {
            if (requestedOrientation != desired) {
                requestedOrientation = desired
            }
        }
    }

    private fun redirectToPrimaryDisplayIfNeeded(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        if (intent?.getBooleanExtra(EXTRA_REDIRECTED_TO_PRIMARY, false) == true) return false
        val currentDisplayId = runCatching { display?.displayId }.getOrNull() ?: return false
        if (currentDisplayId == Display.DEFAULT_DISPLAY) return false

        val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return false
        val defaultDisplay = runCatching { dm.getDisplay(Display.DEFAULT_DISPLAY) }.getOrNull() ?: return false
        if (defaultDisplay.state == Display.STATE_OFF) return false

        val relaunchIntent = Intent(intent ?: Intent(this, MainActivity::class.java)).apply {
            setClass(this@MainActivity, MainActivity::class.java)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(EXTRA_REDIRECTED_TO_PRIMARY, true)
        }
        val redirected = runCatching {
            val options = ActivityOptions.makeBasic().apply {
                setLaunchDisplayId(Display.DEFAULT_DISPLAY)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    setLaunchBounds(null)
                }
            }
            startActivity(relaunchIntent, options.toBundle())
            true
        }.getOrDefault(false)
        if (redirected) {
            finish()
        }
        return redirected
    }

    companion object {
        private const val EXTRA_REDIRECTED_TO_PRIMARY =
            "com.kvn92.androidfrontend.EXTRA_REDIRECTED_TO_PRIMARY"
    }
}
