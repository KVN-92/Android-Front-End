package com.kvn92.arcds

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
import com.kvn92.arcds.core.display.DisplayRefreshRateController
import com.kvn92.arcds.core.display.ImmersiveModeController
import com.kvn92.arcds.core.display.LauncherOrientationPolicy
import com.kvn92.arcds.core.system.DeviceOptimizationResolver
import com.kvn92.arcds.core.system.RefreshRateLockMode
import com.kvn92.arcds.data.model.ActiveScreenMode
import com.kvn92.arcds.data.model.CompanionGameDimMode
import com.kvn92.arcds.data.model.LauncherPermissionId
import com.kvn92.arcds.data.model.LocalArtSlot
import com.kvn92.arcds.ui.screens.LauncherRootScaffold
import com.kvn92.arcds.ui.theme.ArcDsTheme
import com.kvn92.arcds.viewmodel.LibraryUiEffect
import com.kvn92.arcds.viewmodel.SettingsUiEffect
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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
    private val container get() = (application as ArcDsApp).container
    private var immersiveModeEnabled: Boolean = true
    private var lastAppliedImmersiveMode: Boolean? = null
    private var pendingGuideGameId: String? = null
    private var pendingLocalArtTarget: Pair<String, LocalArtSlot>? = null
    private var pendingVideoSnapGameId: String? = null
    private var isMediaReceiverRegistered: Boolean = false
    private var homeCompanionWatchdogJob: Job? = null
    @Volatile
    private var lastCompanionReclaimMs: Long = 0L
    @Volatile
    private var isActivityResumedInForeground: Boolean = false
    private var hasCompletedInitialResume: Boolean = false
    @Volatile
    private var activeRefreshRateLockMode: RefreshRateLockMode = RefreshRateLockMode.AUTO_60_PLUS

    private val sdCardStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            container.onStorageAccessRefreshed(force = true)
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
        container.onStorageAccessRefreshed(force = true)
        container.systemBridge.refreshStatus()
        container.sessionCoordinator.postMessage(
            if (granted) {
                "Storage access granted. Created /ArcDS folders."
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (redirectToPrimaryDisplayIfNeeded()) return

        immersiveModeEnabled = true
        ImmersiveModeController.apply(window, true)
        lastAppliedImmersiveMode = true

        container.dualScreenEngine.updateConfiguration(resources.configuration)
        applyOrientationPolicy()
        applyPreferredRefreshRate(activeRefreshRateLockMode)

        lifecycleScope.launch {
            container.preferencesDataSource.preferencesFlow
                .map { it.refreshRateLockMode }
                .distinctUntilChanged()
                .collect { mode ->
                    activeRefreshRateLockMode = mode
                    applyPreferredRefreshRate(mode)
                }
        }

        lifecycleScope.launch {
            container.systemBridge.windowBrightnessOverride.collect { override ->
                    val brightness = override ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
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
                reclaimCompanionIfLauncherForeground("Companion Stopped Reclaim")
            }
        }

        lifecycleScope.launch {
            container.dualScreenEngine.companionReclaimRequests.collect { reason ->
                reclaimCompanionIfLauncherForeground(reason)
            }
        }

        lifecycleScope.launch {
            var lastKey: Pair<ActiveScreenMode, Int?>? = null
            container.dualScreenEngine.state.collect { displayState ->
                applyOrientationPolicy()
                applyPreferredRefreshRate(activeRefreshRateLockMode)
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
            val themePrefsFlow = remember(container) {
                container.preferencesDataSource.preferencesFlow
                    .map { prefs ->
                        RootThemePreferences(
                            themePack = prefs.themePack,
                            swapFaceButtons = prefs.swapFaceButtons,
                            reduceMotion = prefs.reduceMotion,
                            buttonGlyphStyle = prefs.buttonGlyphStyle,
                            batterySaverMode = prefs.batterySaverMode,
                            consoleLogoVariant = prefs.consoleLogoVariant,
                            performanceConfig = DeviceOptimizationResolver.resolveConfig(
                                caps = container.deviceCapabilities,
                                profileMode = prefs.optimizationProfileMode,
                                wallpaperMode = prefs.wallpaperPerformanceMode,
                                batterySaverMode = prefs.batterySaverMode
                            )
                        )
                    }
                    .distinctUntilChanged()
            }
            val themePrefs by themePrefsFlow.collectAsStateWithLifecycle(initialValue = RootThemePreferences())
            ArcDsTheme(
                themePack = themePrefs.themePack,
                swapFaceButtons = themePrefs.swapFaceButtons,
                reduceMotion = themePrefs.reduceMotion,
                buttonGlyphStyle = themePrefs.buttonGlyphStyle,
                batterySaverMode = themePrefs.batterySaverMode,
                consoleLogoVariant = themePrefs.consoleLogoVariant,
                performanceConfig = themePrefs.performanceConfig
            ) {
                val displayState by container.dualScreenEngine.state.collectAsStateWithLifecycle()
                var statusBanner by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(Unit) {
                    container.sessionCoordinator.statusMessage.collectLatest { msg ->
                        statusBanner = msg
                        delay(2800L)
                        statusBanner = null
                    }
                }

                // Never allow Back to finish the Home launcher activity.
                BackHandler(enabled = true) {
                    when {
                        container.fullAppStressTestRunner.isScorecardOpen ->
                            container.fullAppStressTestRunner.dismissScorecard()
                        container.fullAppStressTestRunner.isRunning -> Unit
                        else -> container.inputRouter.emitSystemBack()
                    }
                }

                LauncherRootScaffold(
                    activeMode = displayState.activeMode,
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
                        if (!container.fullAppStressTestRunner.isRunning) {
                            container.inputRouter.emitVirtual(command)
                        }
                    },
                    onVirtualCommandPress = { command ->
                        if (!container.fullAppStressTestRunner.isRunning) {
                            container.inputRouter.onVirtualButtonPress(command, lifecycleScope)
                        }
                    },
                    onVirtualCommandRelease = { command ->
                        if (!container.fullAppStressTestRunner.isRunning) {
                            container.inputRouter.onVirtualButtonRelease(command)
                        }
                    },
                    onLeftStickChange = { x, y ->
                        if (!container.fullAppStressTestRunner.isRunning) {
                            container.inputRouter.updateVirtualLeftStick(x, y, lifecycleScope)
                        }
                    },
                    onRightStickChange = { x, y ->
                        if (!container.fullAppStressTestRunner.isRunning) {
                            container.inputRouter.updateVirtualRightStick(x, y, lifecycleScope)
                        }
                    },
                    swapFaceButtons = themePrefs.swapFaceButtons,
                    modifier = when {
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
        container.fullAppStressTestRunner.onAbortKeyUp()
        if (container.fullAppStressTestRunner.isRunning) {
            container.fullAppStressTestRunner.abort("Auto-stopped: app moved to background")
        }
        if (isMediaReceiverRegistered) {
            runCatching { unregisterReceiver(sdCardStateReceiver) }
            isMediaReceiverRegistered = false
        }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumedInForeground = true
        val isFirstResume = !hasCompletedInitialResume
        hasCompletedInitialResume = true
        container.sessionCoordinator.setLauncherInForeground(true)
        container.sessionCoordinator.recordUserActivity()
        container.emulatorLauncher.setHostResumedChecker { isActivityResumedInForeground }
        container.emulatorLauncher.setForegroundActivityStarter { intent, options -> startActivity(intent, options) }
        container.appUpdater.setForegroundActivityStarter { intent, options -> startActivity(intent, options) }

        if (!isFirstResume) {
            ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
            container.dualScreenEngine.updateConfiguration(resources.configuration)
            applyOrientationPolicy()
        }
        applyPreferredRefreshRate(activeRefreshRateLockMode)

        // Defer non-critical Binder/package/telemetry resume housekeeping until after the first
        // Choreographer draw so MainActivity's SurfaceSyncGroup commits without stalling.
        window.decorView.post {
            if (!isActivityResumedInForeground) return@post
            container.performanceTelemetryRecorder.attachWindow(window)
            container.appUpdater.refreshPermissionState()
            if (!container.emulatorLauncher.isLaunchHandoffInFlight) {
                container.onLauncherResumed()
            }
            container.systemBridge.refreshStatus()
            if (container.resumeRefreshGate.shouldRunStorageRefresh(force = false)) {
                container.onStorageAccessRefreshed(force = false)
            }
            if (container.resumeRefreshGate.shouldRunPackageRefresh(force = false)) {
                container.appsViewModel.refreshInstalledApps()
                container.refreshEmulatorProfiles()
            }
            if (!container.emulatorLauncher.isLaunchHandoffInFlight) {
                lifecycleScope.launch {
                    val minutes = container.playSessionTracker.finishActiveSessionIfAny()
                    if (minutes > 0) {
                        container.sessionCoordinator.postMessage("Saved +${minutes}m play time.")
                    }
                }
            }
            if (container.dualScreenEngine.state.value.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY) {
                ensureCompanion("MainActivity Resume", forceRestore = false)
                schedulePostHomeCompanionVerify("MainActivity Resume")
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val displayId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { display?.displayId }.getOrNull() ?: Display.DEFAULT_DISPLAY
        } else {
            Display.DEFAULT_DISPLAY
        }
        container.developerTelemetryHub.updateDualScreenDebugState(
            event = if (hasFocus) "PRIMARY_FOCUS_GAINED" else "PRIMARY_FOCUS_LOST",
            primaryDisplayId = displayId,
            primaryHasFocus = hasFocus,
            activeModeName = container.dualScreenEngine.state.value.activeMode.name
        )
        if (hasFocus) {
            window.decorView.post {
                if (hasWindowFocus()) {
                    ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
                    applyPreferredRefreshRate(activeRefreshRateLockMode)
                }
            }
        } else {
            container.inputRouter.cancelAxisRepeat()
        }
    }

    override fun onPause() {
        super.onPause()
        isActivityResumedInForeground = false
        container.sessionCoordinator.setLauncherInForeground(false)
        container.performanceTelemetryRecorder.detachWindow(window)
        homeCompanionWatchdogJob?.cancel()
        homeCompanionWatchdogJob = null
        container.fullAppStressTestRunner.onAbortKeyUp()
        container.emulatorLauncher.notifyHostActivityPaused()
        container.emulatorLauncher.setHostResumedChecker { false }
        container.emulatorLauncher.setForegroundActivityStarter(null)
        container.appUpdater.setForegroundActivityStarter(null)
        container.onLauncherPaused()
        container.inputRouter.cancelAxisRepeat()
    }

    override fun onDestroy() {
        container.developerTelemetryHub.watchForLeak(this, "MainActivity")
        super.onDestroy()
    }

    private fun reclaimCompanionIfLauncherForeground(reason: String) {
        val state = container.dualScreenEngine.state.value
        if (!isActivityResumedInForeground ||
            state.activeMode != ActiveScreenMode.REAL_DUAL_DISPLAY ||
            state.externalAppOnSecondaryPackage != null
        ) {
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastCompanionReclaimMs < 350L) return
        lastCompanionReclaimMs = now
        ensureCompanion(reason, forceRestore = true)
        schedulePostHomeCompanionVerify(reason)
    }

    private fun schedulePostHomeCompanionVerify(reason: String) {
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

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (container.fullAppStressTestRunner.isRunning) {
            return true
        }
        val action = ev.actionMasked
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            container.sessionCoordinator.recordUserActivity()
        }
        return super.dispatchTouchEvent(ev)
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val stressRunner = container.fullAppStressTestRunner
        if (stressRunner.isRunning) {
            if (stressRunner.isAbortKeyCode(event.keyCode)) {
                when (event.action) {
                    KeyEvent.ACTION_DOWN -> {
                        if (event.repeatCount == 0) {
                            stressRunner.onAbortKeyDown()
                        }
                    }
                    KeyEvent.ACTION_UP -> {
                        stressRunner.onAbortKeyUp()
                    }
                }
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            container.sessionCoordinator.recordUserActivity()
        }
        if (stressRunner.isScorecardOpen) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                val swapped = container.inputRouter.swapFaceButtons
                val exportKey = if (swapped) KeyEvent.KEYCODE_BUTTON_Y else KeyEvent.KEYCODE_BUTTON_X
                val diagKey = if (swapped) KeyEvent.KEYCODE_BUTTON_X else KeyEvent.KEYCODE_BUTTON_Y
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> stressRunner.emitScorecardScroll(-1)
                    KeyEvent.KEYCODE_DPAD_DOWN -> stressRunner.emitScorecardScroll(1)
                    exportKey -> if (event.repeatCount == 0) stressRunner.exportDiagnosticBundleFromScorecard()
                    diagKey -> if (event.repeatCount == 0) stressRunner.openDiagnosticsFromScorecard()
                    KeyEvent.KEYCODE_BUTTON_A,
                    KeyEvent.KEYCODE_BUTTON_B,
                    KeyEvent.KEYCODE_BACK,
                    KeyEvent.KEYCODE_ESCAPE,
                    KeyEvent.KEYCODE_ENTER -> if (event.repeatCount == 0) stressRunner.dismissScorecard()
                }
            }
            return true
        }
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
        if (container.fullAppStressTestRunner.isRunning) {
            return true
        }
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
                val themePrefsFlow = remember(container) {
                    container.preferencesDataSource.preferencesFlow
                        .map { prefs ->
                            RootThemePreferences(
                                themePack = prefs.themePack,
                                swapFaceButtons = prefs.swapFaceButtons,
                                reduceMotion = prefs.reduceMotion,
                                buttonGlyphStyle = prefs.buttonGlyphStyle,
                                batterySaverMode = prefs.batterySaverMode,
                                consoleLogoVariant = prefs.consoleLogoVariant,
                                performanceConfig = DeviceOptimizationResolver.resolveConfig(
                                    caps = container.deviceCapabilities,
                                    profileMode = prefs.optimizationProfileMode,
                                    wallpaperMode = prefs.wallpaperPerformanceMode,
                                    batterySaverMode = prefs.batterySaverMode
                                )
                            )
                        }
                        .distinctUntilChanged()
                }
                val themePrefs by themePrefsFlow.collectAsStateWithLifecycle(initialValue = RootThemePreferences())
                ArcDsTheme(
                    themePack = themePrefs.themePack,
                    swapFaceButtons = themePrefs.swapFaceButtons,
                    reduceMotion = themePrefs.reduceMotion,
                    buttonGlyphStyle = themePrefs.buttonGlyphStyle,
                    batterySaverMode = themePrefs.batterySaverMode,
                    consoleLogoVariant = themePrefs.consoleLogoVariant,
                    performanceConfig = themePrefs.performanceConfig
                ) {
                    BoundCompanionSurface(container = container)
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

    private fun applyPreferredRefreshRate(lockMode: RefreshRateLockMode) {
        val currentDisplay = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
        }.getOrNull()
        DisplayRefreshRateController.applyToWindow(window, currentDisplay, lockMode)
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
            "com.kvn92.arcds.EXTRA_REDIRECTED_TO_PRIMARY"
    }
}
