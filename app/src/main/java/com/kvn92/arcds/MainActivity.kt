package com.kvn92.arcds

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import android.view.Choreographer
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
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
import com.kvn92.arcds.core.system.AllFilesAccessFallbackPolicy
import com.kvn92.arcds.core.system.AllFilesSettingsStep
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin policy governing debounced Display 0 input-focus recovery after sleep/wake
 * when Android leaves the visible launcher window without gamepad focus.
 */
object WakeFocusRecoveryPolicy {
    const val RECLAIM_COOLDOWN_MS: Long = 1500L
    val RECOVERY_CHECK_DELAYS_MS: LongArray = longArrayOf(120L, 350L, 750L, 1350L, 2200L)

    fun shouldAttemptWindowFocusReclaim(
        isResumed: Boolean,
        hasWindowFocus: Boolean,
        isKeyguardLocked: Boolean,
        isLaunchHandoffInFlight: Boolean,
        hasPendingSettingsStep: Boolean,
        elapsedSinceLastReclaimMs: Long,
        companionHasWindowFocus: Boolean = false
    ): Boolean {
        if (!isResumed || hasWindowFocus || companionHasWindowFocus || isKeyguardLocked) return false
        if (isLaunchHandoffInFlight || hasPendingSettingsStep) return false
        return elapsedSinceLastReclaimMs >= RECLAIM_COOLDOWN_MS
    }
}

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
    private var isWakeReceiverRegistered: Boolean = false
    private var isWakeDisplayListenerRegistered: Boolean = false
    private var isInputDeviceListenerRegistered: Boolean = false
    private var lastPrimaryDisplayState: Int = Display.STATE_UNKNOWN
    private var homeCompanionWatchdogJob: Job? = null
    private var wakeFocusRecoveryJob: Job? = null
    private var allFilesNoPauseWatchdogJob: Job? = null
    private var pendingAllFilesSettingsStep: AllFilesSettingsStep? = null
    private var allFilesLaunchElapsedMs: Long = 0L
    private var allFilesLaunchSawPause: Boolean = false
    @Volatile
    private var lastCompanionReclaimMs: Long = 0L
    @Volatile
    private var lastWakeFocusReclaimElapsedMs: Long = -WakeFocusRecoveryPolicy.RECLAIM_COOLDOWN_MS
    @Volatile
    private var isActivityResumedInForeground: Boolean = false
    private var hasCompletedInitialResume: Boolean = false
    private var hasCommittedFirstFrame: Boolean = false
    private val firstFrameCommittedFlow = MutableStateFlow(false)
    @Volatile
    private var activeRefreshRateLockMode: RefreshRateLockMode = RefreshRateLockMode.AUTO_60_PLUS

    private val sdCardStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            container.onStorageAccessRefreshed(force = true)
        }
    }

    private val screenWakeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_SCREEN_OFF -> {
                    container.dualScreenEngine.notifySleepOrWakeTransition()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    container.dualScreenEngine.notifySleepOrWakeTransition()
                    recoverInputFocusAfterWake("Broadcast:$action")
                }
            }
        }
    }

    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            container.controllerPresenceMonitor.refreshNow()
            if (isActivityResumedInForeground) {
                recoverInputFocusAfterWake("InputDeviceAdded:$deviceId")
            }
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            container.controllerPresenceMonitor.refreshNow()
        }

        override fun onInputDeviceChanged(deviceId: Int) {
            container.controllerPresenceMonitor.refreshNow()
            if (isActivityResumedInForeground) {
                recoverInputFocusAfterWake("InputDeviceChanged:$deviceId")
            }
        }
    }

    private val primaryWakeDisplayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
            val state = runCatching { dm.getDisplay(Display.DEFAULT_DISPLAY)?.state }.getOrNull()
                ?: return
            val prev = lastPrimaryDisplayState
            lastPrimaryDisplayState = state
            val wokeFromSleep = (prev == Display.STATE_OFF || prev == Display.STATE_DOZE || prev == Display.STATE_DOZE_SUSPEND) &&
                state == Display.STATE_ON
            if (wokeFromSleep) {
                container.dualScreenEngine.notifySleepOrWakeTransition()
                recoverInputFocusAfterWake("Primary Display Wake")
            }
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
            val resolver = applicationContext.contentResolver
            container.libraryViewModel.importLocalArtworkFromProvider(target.first, target.second) {
                resolver.openInputStream(uri)
            }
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

    private val backupExportPickerLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            container.settingsViewModel.exportLauncherBackupToUri(uri)
        }
    }

    private val backupRestorePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            container.settingsViewModel.inspectLauncherBackupFromUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (redirectToPrimaryDisplayIfNeeded()) return

        immersiveModeEnabled = true
        ImmersiveModeController.applyOnCreate(window, true)
        lastAppliedImmersiveMode = true

        container.dualScreenEngine.updateConfiguration(resources.configuration)
        applyOrientationPolicy()

        if (!isWakeReceiverRegistered) {
            val wakeFilter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            runCatching {
                ContextCompat.registerReceiver(
                    this,
                    screenWakeReceiver,
                    wakeFilter,
                    ContextCompat.RECEIVER_EXPORTED
                )
                isWakeReceiverRegistered = true
            }
        }
        if (!isWakeDisplayListenerRegistered) {
            val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            lastPrimaryDisplayState = runCatching { dm?.getDisplay(Display.DEFAULT_DISPLAY)?.state }
                .getOrNull() ?: Display.STATE_UNKNOWN
            runCatching {
                dm?.registerDisplayListener(primaryWakeDisplayListener, Handler(Looper.getMainLooper()))
                isWakeDisplayListenerRegistered = dm != null
            }
        }
        if (!isInputDeviceListenerRegistered) {
            val im = getSystemService(Context.INPUT_SERVICE) as? InputManager
            runCatching {
                im?.registerInputDeviceListener(inputDeviceListener, Handler(Looper.getMainLooper()))
                isInputDeviceListenerRegistered = im != null
            }
        }

        lifecycleScope.launch {
            container.preferencesDataSource.preferencesFlow
                .map { it.immersiveModeEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    immersiveModeEnabled = enabled
                    container.dualScreenEngine.setImmersiveModeEnabled(enabled)
                    if (lastAppliedImmersiveMode != enabled) {
                        lastAppliedImmersiveMode = enabled
                        ImmersiveModeController.apply(window, enabled)
                    }
                }
        }

        lifecycleScope.launch {
            container.preferencesDataSource.preferencesFlow
                .map { it.refreshRateLockMode }
                .distinctUntilChanged()
                .collect { mode ->
                    activeRefreshRateLockMode = mode
                    if (hasCommittedFirstFrame) {
                        applyPreferredRefreshRate(mode)
                    }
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
            firstFrameCommittedFlow.first { it }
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
                            launchAllFilesAccessSettingsFlow()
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
                    is SettingsUiEffect.LaunchBackupExportPicker -> {
                        runCatching { backupExportPickerLauncher.launch(effect.suggestedFileName) }
                            .onFailure { container.sessionCoordinator.postMessage("Backup picker unavailable on this device.") }
                    }
                    SettingsUiEffect.LaunchBackupRestorePicker -> {
                        runCatching {
                            backupRestorePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }.onFailure {
                            container.sessionCoordinator.postMessage("Restore picker unavailable on this device.")
                        }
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
                val key = displayState.activeMode to displayState.secondaryDisplayId
                if (key != lastKey) {
                    val hadPrevious = lastKey != null
                    lastKey = key
                    if (hadPrevious && hasCommittedFirstFrame) {
                        applyPreferredRefreshRate(activeRefreshRateLockMode)
                    }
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
            container.sessionCoordinator.shizukuAutoGrantRequests.collect {
                container.settingsViewModel.autoGrantPermissionsViaShizuku()
            }
        }

        lifecycleScope.launch {
            container.consoleKeyboardController.state
                .map { it.isOpen }
                .distinctUntilChanged()
                .collect { isOpen ->
                    val displayState = container.dualScreenEngine.state.value
                    if (isOpen &&
                        displayState.activeMode == ActiveScreenMode.REAL_DUAL_DISPLAY &&
                        !container.dualScreenEngine.isCompanionResumedOn(displayState.secondaryDisplayId)
                    ) {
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
                            performanceConfig = DeviceOptimizationResolver.resolveConfig(
                                caps = container.deviceCapabilities,
                                profileMode = prefs.optimizationProfileMode,
                                wallpaperMode = prefs.wallpaperPerformanceMode,
                                batterySaverMode = prefs.batterySaverMode
                            ),
                            directVideosOnlyLowRam = prefs.launchBoxScraperConfig.directVideosOnlyLowRam
                        )
                    }
                    .distinctUntilChanged()
            }
            val themePrefs by themePrefsFlow.collectAsStateWithLifecycle(initialValue = RootThemePreferences())
            LaunchedEffect(themePrefs.themePack) {
                ImmersiveModeController.applySystemBarAppearance(
                    window = window,
                    lightBars = themePrefs.themePack == com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT
                )
            }
            ArcDsTheme(
                themePack = themePrefs.themePack,
                swapFaceButtons = themePrefs.swapFaceButtons,
                reduceMotion = themePrefs.reduceMotion,
                buttonGlyphStyle = themePrefs.buttonGlyphStyle,
                batterySaverMode = themePrefs.batterySaverMode,
                consoleLogoVariant = themePrefs.consoleLogoVariant,
                performanceConfig = themePrefs.performanceConfig,
                directVideosOnlyLowRam = themePrefs.directVideosOnlyLowRam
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
                        container.isStressTestScorecardOpen ->
                            container.fullAppStressTestRunner.dismissScorecard()
                        container.isStressTestRunning -> Unit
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
                        if (!container.isStressTestRunning) {
                            container.inputRouter.emitVirtual(command)
                        }
                    },
                    onVirtualCommandPress = { command ->
                        if (!container.isStressTestRunning) {
                            container.inputRouter.onVirtualButtonPress(command, lifecycleScope)
                        }
                    },
                    onVirtualCommandRelease = { command ->
                        if (!container.isStressTestRunning) {
                            container.inputRouter.onVirtualButtonRelease(command)
                        }
                    },
                    onLeftStickChange = { x, y ->
                        if (!container.isStressTestRunning) {
                            container.inputRouter.updateVirtualLeftStick(x, y, lifecycleScope)
                        }
                    },
                    onRightStickChange = { x, y ->
                        if (!container.isStressTestRunning) {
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
        if (intent.getBooleanExtra(EXTRA_WAKE_FOCUS_RECLAIM, false)) {
            requestDecorInputFocus()
            return
        }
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
        if (container.isStressTestRunning) {
            container.fullAppStressTestRunner.onAbortKeyUp()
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
        container.systemBridge.setForegroundActivityStarter { intent -> startActivity(intent) }

        val returnedAllFilesStep = pendingAllFilesSettingsStep
        if (returnedAllFilesStep != null && allFilesLaunchSawPause) {
            pendingAllFilesSettingsStep = null
            allFilesLaunchSawPause = false
            allFilesNoPauseWatchdogJob?.cancel()
            allFilesNoPauseWatchdogJob = null
            val elapsedMs = SystemClock.elapsedRealtime() - allFilesLaunchElapsedMs
            val hasAccessNow = container.appStorageManager.hasAllFilesAccess()
            container.onStorageAccessRefreshed(force = true)
            container.systemBridge.refreshStatus()
            val nextFallbackStep = AllFilesAccessFallbackPolicy.nextStepAfterReturn(
                currentStep = returnedAllFilesStep,
                sdkInt = Build.VERSION.SDK_INT,
                elapsedMs = elapsedMs,
                hasAllFilesAccess = hasAccessNow
            )
            if (nextFallbackStep != null) {
                window.decorView.post {
                    if (isActivityResumedInForeground && !isFinishing && !isDestroyed) {
                        launchAllFilesAccessStep(nextFallbackStep)
                    }
                }
            }
        }

        if (!isFirstResume) {
            if (hasWindowFocus()) {
                ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
            }
            container.dualScreenEngine.updateConfiguration(resources.configuration)
            applyOrientationPolicy()
            applyPreferredRefreshRate(activeRefreshRateLockMode)
            recoverInputFocusAfterWake("MainActivity Resume")
        }

        val runPostDrawResumeWork = {
            if (isActivityResumedInForeground && !isFinishing && !isDestroyed) {
                if (!hasCommittedFirstFrame) {
                    hasCommittedFirstFrame = true
                    firstFrameCommittedFlow.value = true
                    container.onFirstFrameCommitted()
                    if (hasWindowFocus()) {
                        ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
                    }
                    applyPreferredRefreshRate(activeRefreshRateLockMode)
                }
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

        // On initial cold resume, wait until after the first Choreographer frame draws before
        // running Binder/package/window-sync housekeeping so SurfaceSyncGroup commits immediately.
        if (isFirstResume) {
            Choreographer.getInstance().postFrameCallback {
                window.decorView.post(runPostDrawResumeWork)
            }
        } else {
            window.decorView.post(runPostDrawResumeWork)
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
            requestDecorInputFocus()
            if (hasCommittedFirstFrame) {
                window.decorView.post {
                    if (hasWindowFocus()) {
                        ImmersiveModeController.reapplySystemBarsIfNeeded(window, immersiveModeEnabled)
                        applyPreferredRefreshRate(activeRefreshRateLockMode)
                    }
                }
            }
        } else {
            container.inputRouter.cancelAxisRepeat()
            if (isActivityResumedInForeground &&
                !isFinishing &&
                !isDestroyed &&
                !container.emulatorLauncher.isLaunchHandoffInFlight &&
                pendingAllFilesSettingsStep == null &&
                !container.dualScreenEngine.isCompanionWindowFocused() &&
                (container.dualScreenEngine.isWithinRecentWakeWindow(5_000L) ||
                    (System.currentTimeMillis() - lastCompanionReclaimMs) in 0L..3_000L)
            ) {
                recoverInputFocusAfterWake("PrimaryFocusLostWhileResumed")
            }
        }
    }

    override fun onPause() {
        super.onPause()
        isActivityResumedInForeground = false
        wakeFocusRecoveryJob?.cancel()
        wakeFocusRecoveryJob = null
        if (pendingAllFilesSettingsStep != null) {
            allFilesLaunchSawPause = true
            allFilesNoPauseWatchdogJob?.cancel()
            allFilesNoPauseWatchdogJob = null
        }
        container.sessionCoordinator.setLauncherInForeground(false)
        container.performanceTelemetryRecorder.detachWindow(window)
        homeCompanionWatchdogJob?.cancel()
        homeCompanionWatchdogJob = null
        if (container.isStressTestRunning) {
            container.fullAppStressTestRunner.onAbortKeyUp()
        }
        container.emulatorLauncher.notifyHostActivityPaused()
        container.emulatorLauncher.setHostResumedChecker { false }
        container.emulatorLauncher.setForegroundActivityStarter(null)
        container.appUpdater.setForegroundActivityStarter(null)
        container.systemBridge.setForegroundActivityStarter(null)
        container.onLauncherPaused()
        container.inputRouter.cancelAxisRepeat()
    }

    override fun onDestroy() {
        wakeFocusRecoveryJob?.cancel()
        wakeFocusRecoveryJob = null
        if (isWakeReceiverRegistered) {
            runCatching { unregisterReceiver(screenWakeReceiver) }
            isWakeReceiverRegistered = false
        }
        if (isWakeDisplayListenerRegistered) {
            val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            runCatching { dm?.unregisterDisplayListener(primaryWakeDisplayListener) }
            isWakeDisplayListenerRegistered = false
        }
        if (isInputDeviceListenerRegistered) {
            val im = getSystemService(Context.INPUT_SERVICE) as? InputManager
            runCatching { im?.unregisterInputDeviceListener(inputDeviceListener) }
            isInputDeviceListenerRegistered = false
        }
        container.developerTelemetryHub.watchForLeak(this, "MainActivity")
        super.onDestroy()
    }

    private fun requestDecorInputFocus() {
        runCatching {
            val decor = window?.decorView ?: return
            decor.isFocusable = true
            decor.isFocusableInTouchMode = true
            if (!decor.hasFocus()) {
                decor.requestFocus()
            }
            val rootContentChild = (findViewById<ViewGroup>(android.R.id.content))?.getChildAt(0)
            if (rootContentChild != null) {
                rootContentChild.isFocusable = true
                rootContentChild.isFocusableInTouchMode = true
                if (!rootContentChild.hasFocus()) {
                    rootContentChild.requestFocus()
                    if (!rootContentChild.hasFocus()) {
                        rootContentChild.requestFocusFromTouch()
                    }
                }
            }
        }
    }

    private fun recoverInputFocusAfterWake(reason: String) {
        wakeFocusRecoveryJob?.cancel()
        container.inputRouter.cancelAxisRepeat()
        container.controllerPresenceMonitor.refreshNow()
        requestDecorInputFocus()
        wakeFocusRecoveryJob = lifecycleScope.launch {
            var lastDelay = 0L
            for (targetMs in WakeFocusRecoveryPolicy.RECOVERY_CHECK_DELAYS_MS) {
                delay((targetMs - lastDelay).coerceAtLeast(1L))
                lastDelay = targetMs
                if (isFinishing || isDestroyed) {
                    return@launch
                }
                if (!isActivityResumedInForeground) {
                    continue
                }
                container.controllerPresenceMonitor.refreshNow()
                requestDecorInputFocus()
                val keyguardLocked = runCatching {
                    (getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true
                }.getOrDefault(false)
                val nowElapsed = SystemClock.elapsedRealtime()
                val shouldReclaim = WakeFocusRecoveryPolicy.shouldAttemptWindowFocusReclaim(
                    isResumed = isActivityResumedInForeground,
                    hasWindowFocus = hasWindowFocus(),
                    isKeyguardLocked = keyguardLocked,
                    isLaunchHandoffInFlight = container.emulatorLauncher.isLaunchHandoffInFlight,
                    hasPendingSettingsStep = pendingAllFilesSettingsStep != null,
                    elapsedSinceLastReclaimMs = nowElapsed - lastWakeFocusReclaimElapsedMs,
                    companionHasWindowFocus = container.dualScreenEngine.isCompanionWindowFocused()
                )
                if (shouldReclaim) {
                    lastWakeFocusReclaimElapsedMs = nowElapsed
                    container.developerTelemetryHub.updateDualScreenDebugState(
                        event = "WAKE_FOCUS_RECLAIM",
                        primaryDisplayId = Display.DEFAULT_DISPLAY,
                        primaryHasFocus = false,
                        activeModeName = container.dualScreenEngine.state.value.activeMode.name,
                        detail = reason
                    )
                    runCatching {
                        val reclaimIntent = Intent(this@MainActivity, MainActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                            )
                            putExtra(EXTRA_WAKE_FOCUS_RECLAIM, true)
                        }
                        val options = ActivityOptions.makeBasic().apply {
                            setLaunchDisplayId(Display.DEFAULT_DISPLAY)
                        }
                        startActivity(reclaimIntent, options.toBundle())
                    }
                }
            }
        }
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
        if (container.isStressTestRunning) {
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
        if (container.isStressTestRunning) {
            val stressRunner = container.fullAppStressTestRunner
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
        if (container.isStressTestScorecardOpen) {
            val stressRunner = container.fullAppStressTestRunner
            if (event.action == KeyEvent.ACTION_DOWN) {
                val swapped = container.inputRouter.swapFaceButtons
                val exportKey = if (swapped) KeyEvent.KEYCODE_BUTTON_Y else KeyEvent.KEYCODE_BUTTON_X
                val diagKey = if (swapped) KeyEvent.KEYCODE_BUTTON_X else KeyEvent.KEYCODE_BUTTON_Y
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> stressRunner.emitScorecardScroll(-1)
                    KeyEvent.KEYCODE_DPAD_DOWN -> stressRunner.emitScorecardScroll(1)
                    KeyEvent.KEYCODE_BUTTON_L1,
                    KeyEvent.KEYCODE_DPAD_LEFT -> if (event.repeatCount == 0) stressRunner.selectScorecardTab(0)
                    KeyEvent.KEYCODE_BUTTON_R1,
                    KeyEvent.KEYCODE_DPAD_RIGHT -> if (event.repeatCount == 0) stressRunner.selectScorecardTab(1)
                    KeyEvent.KEYCODE_BUTTON_START -> if (event.repeatCount == 0) stressRunner.retestWorstPhase()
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
        if (container.isStressTestRunning) {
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
                                performanceConfig = DeviceOptimizationResolver.resolveConfig(
                                    caps = container.deviceCapabilities,
                                    profileMode = prefs.optimizationProfileMode,
                                    wallpaperMode = prefs.wallpaperPerformanceMode,
                                    batterySaverMode = prefs.batterySaverMode
                                ),
                                directVideosOnlyLowRam = prefs.launchBoxScraperConfig.directVideosOnlyLowRam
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
                    performanceConfig = themePrefs.performanceConfig,
                    directVideosOnlyLowRam = themePrefs.directVideosOnlyLowRam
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
                    launchAllFilesAccessSettingsFlow()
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

    private fun launchAllFilesAccessSettingsFlow() {
        val initialStep = AllFilesAccessFallbackPolicy.stepsForSdk(Build.VERSION.SDK_INT).firstOrNull()
            ?: AllFilesSettingsStep.APP_INFO
        launchAllFilesAccessStep(initialStep)
    }

    private fun launchAllFilesAccessStep(startStep: AllFilesSettingsStep) {
        allFilesNoPauseWatchdogJob?.cancel()
        allFilesNoPauseWatchdogJob = null
        var step: AllFilesSettingsStep? = startStep
        while (step != null) {
            val currentStep = step
            val intent = container.appStorageManager.buildAllFilesAccessIntent(currentStep)
            pendingAllFilesSettingsStep = currentStep
            allFilesLaunchElapsedMs = SystemClock.elapsedRealtime()
            allFilesLaunchSawPause = false
            val launched = runCatching {
                startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) {
                when (currentStep) {
                    AllFilesSettingsStep.GENERAL_ALL_FILES ->
                        container.sessionCoordinator.postMessage("Select ArcDS in All files access, then allow.")
                    AllFilesSettingsStep.APP_INFO ->
                        container.sessionCoordinator.postMessage("Open Permissions or All files access for ArcDS.")
                    AllFilesSettingsStep.PER_APP_ALL_FILES -> Unit
                }
                allFilesNoPauseWatchdogJob = lifecycleScope.launch {
                    delay(450L)
                    if (pendingAllFilesSettingsStep == currentStep &&
                        !allFilesLaunchSawPause &&
                        isActivityResumedInForeground &&
                        !isFinishing &&
                        !isDestroyed &&
                        !container.appStorageManager.hasAllFilesAccess()
                    ) {
                        val next = AllFilesAccessFallbackPolicy.nextStepAfterLaunchFailure(
                            currentStep = currentStep,
                            sdkInt = Build.VERSION.SDK_INT
                        )
                        if (next != null) {
                            launchAllFilesAccessStep(next)
                        } else {
                            pendingAllFilesSettingsStep = null
                        }
                    }
                }
                return
            }
            step = AllFilesAccessFallbackPolicy.nextStepAfterLaunchFailure(
                currentStep = currentStep,
                sdkInt = Build.VERSION.SDK_INT
            )
        }
        pendingAllFilesSettingsStep = null
        allFilesLaunchSawPause = false
        container.sessionCoordinator.postMessage("Storage access settings unavailable on this device.")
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
        private const val EXTRA_WAKE_FOCUS_RECLAIM =
            "com.kvn92.arcds.EXTRA_WAKE_FOCUS_RECLAIM"
    }
}
