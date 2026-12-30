package com.kvn92.androidfrontend.core.shizuku

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.system.DeveloperLogRecorder
import com.kvn92.androidfrontend.core.system.ObtainiumPackParser
import com.kvn92.androidfrontend.data.local.LauncherPreferences
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Passive, 100%-optional Shizuku integration controller.
 *
 * - Never prompts or nags users who have not installed or opted into Shizuku.
 * - Listens silently to Shizuku binder/permission callbacks so UI status stays live.
 * - Manages the bound [IEmulatorControlService] UserService, tracked emulator lifecycle,
 *   cancellable 5-second return grace timer, and one-time post-reboot reminder.
 */
class ShizukuController(
    private val context: Context,
    private val preferencesDataSource: LauncherPreferencesDataSource,
    private val devLogs: DeveloperLogRecorder? = null,
    private val onStatusMessage: (String) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val serviceMutex = Mutex()
    private val listenersRegistered = AtomicBoolean(false)
    private val rebootReminderShownThisBoot = AtomicBoolean(false)

    private val _status = MutableStateFlow(ShizukuStatusSnapshot())
    val status: StateFlow<ShizukuStatusSnapshot> = _status.asStateFlow()

    private val _activeSessions = MutableStateFlow<List<TrackedEmulatorSession>>(emptyList())
    val activeSessions: StateFlow<List<TrackedEmulatorSession>> = _activeSessions.asStateFlow()

    private val _trackedEmulator = MutableStateFlow<TrackedEmulatorSession?>(null)
    val trackedEmulator: StateFlow<TrackedEmulatorSession?> = _trackedEmulator.asStateFlow()

    private val _pendingReturnClose = MutableStateFlow<PendingAutoCloseCountdown?>(null)
    val pendingReturnClose: StateFlow<PendingAutoCloseCountdown?> = _pendingReturnClose.asStateFlow()

    private val _rebootReminder = MutableStateFlow<ShizukuRebootReminder?>(null)
    val rebootReminder: StateFlow<ShizukuRebootReminder?> = _rebootReminder.asStateFlow()

    @Volatile
    private var latestPreferences: LauncherPreferences = LauncherPreferences()

    @Volatile
    private var remoteService: IEmulatorControlService? = null

    @Volatile
    private var pendingServiceDeferred: CompletableDeferred<IEmulatorControlService?>? = null

    private var returnCountdownJob: Job? = null

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, ShizukuEmulatorControlService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_emu_ctrl")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val stub = service?.takeIf { it.pingBinder() }?.let {
                IEmulatorControlService.Stub.asInterface(it)
            }
            remoteService = stub
            pendingServiceDeferred?.complete(stub)
            pendingServiceDeferred = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            remoteService = null
            pendingServiceDeferred?.complete(null)
            pendingServiceDeferred = null
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        scope.launch { refreshStatus(allowPermissionMark = true) }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        remoteService = null
        pendingServiceDeferred?.complete(null)
        pendingServiceDeferred = null
        scope.launch { refreshStatus(allowPermissionMark = false) }
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            if (granted) {
                scope.launch {
                    preferencesDataSource.setShizukuWasEverAuthorized(true)
                    preferencesDataSource.setShizukuEnabled(true)
                    refreshStatus(allowPermissionMark = true)
                }
                onStatusMessage("Shizuku authorized. Background emulator controls are active.")
            } else {
                onStatusMessage("Shizuku permission was denied. Standard mode remains active.")
                scope.launch { refreshStatus(allowPermissionMark = false) }
            }
        }
    }

    init {
        scope.launch {
            preferencesDataSource.preferencesFlow.collect { prefs ->
                latestPreferences = prefs
            }
        }
        scope.launch {
            registerShizukuListenersSafely()
            refreshStatus(allowPermissionMark = true)
        }
    }

    private fun registerShizukuListenersSafely() {
        if (!listenersRegistered.compareAndSet(false, true)) return
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }.onFailure { err ->
            Log.w(TAG, "Unable to register Shizuku listeners (safe in JVM/test env)", err)
        }
    }

    fun isShizukuAppInstalled(): Boolean = isPackageInstalled(ShizukuEmulatorControlService.SHIZUKU_PACKAGE)

    fun refreshStatus(allowPermissionMark: Boolean = true): ShizukuStatusSnapshot {
        val installed = isShizukuAppInstalled()
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val version = if (binderAlive) runCatching { Shizuku.getVersion() }.getOrNull() else null
        val uid = if (binderAlive) runCatching { Shizuku.getUid() }.getOrNull() else null
        val hasPermission = if (binderAlive) {
            runCatching {
                !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            false
        }

        val state = when {
            !installed && !binderAlive -> ShizukuInstallState.NOT_INSTALLED
            !binderAlive -> ShizukuInstallState.INSTALLED_STOPPED
            !hasPermission -> ShizukuInstallState.RUNNING_NO_PERMISSION
            else -> ShizukuInstallState.READY
        }

        if (state == ShizukuInstallState.READY) {
            _rebootReminder.value = null
            if (allowPermissionMark && !latestPreferences.shizukuWasEverAuthorized) {
                scope.launch { preferencesDataSource.setShizukuWasEverAuthorized(true) }
            }
        }

        val updated = _status.value.copy(
            installState = state,
            shizukuVersion = version,
            privilegeUid = uid
        )
        _status.value = updated
        return updated
    }

    fun requestPermission(): Boolean {
        val current = refreshStatus(allowPermissionMark = false)
        if (!current.isServiceRunning) {
            onStatusMessage("Start the Shizuku service in the Shizuku app first.")
            return false
        }
        if (current.isReady) {
            onStatusMessage("Shizuku permission is already granted.")
            return true
        }
        return runCatching {
            if (Shizuku.isPreV11()) {
                onStatusMessage("Please update Shizuku to v11 or newer.")
                false
            } else {
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                true
            }
        }.onFailure { err ->
            Log.w(TAG, "Shizuku.requestPermission failed", err)
            onStatusMessage("Couldn't request Shizuku permission. Open Shizuku to authorize manually.")
        }.getOrDefault(false)
    }

    suspend fun testConnection(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        _status.update { it.copy(isTestingConnection = true) }
        try {
            val refreshed = refreshStatus(allowPermissionMark = true)
            if (!refreshed.isReady) {
                val msg = when (refreshed.installState) {
                    ShizukuInstallState.NOT_INSTALLED -> "Shizuku is not installed."
                    ShizukuInstallState.INSTALLED_STOPPED -> "Shizuku is installed but its service is stopped."
                    ShizukuInstallState.RUNNING_NO_PERMISSION -> "Shizuku is running — grant permission first."
                    ShizukuInstallState.READY -> "Ready"
                }
                _status.update { it.copy(isTestingConnection = false, lastActionSummary = msg) }
                return@withContext false to msg
            }

            val startMs = SystemClock.elapsedRealtime()
            val svc = obtainRemoteService(timeoutMs = 3_500L)
            val reply = svc?.let { runCatching { it.ping() }.getOrNull() }
            val elapsedMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)

            if (reply != null && reply.startsWith("OK:")) {
                val uid = reply.removePrefix("OK:").toIntOrNull() ?: refreshed.privilegeUid
                val modeLabel = if (uid == 0) "Root (UID 0)" else "ADB Shell (UID ${uid ?: 2000})"
                val msg = "Connected via $modeLabel (${elapsedMs}ms)"
                _status.update {
                    it.copy(
                        isTestingConnection = false,
                        privilegeUid = uid,
                        lastPingMs = elapsedMs,
                        lastActionSummary = msg
                    )
                }
                Log.i(TAG, msg)
                true to msg
            } else {
                val msg = "Couldn't reach Shizuku UserService. Try restarting Shizuku."
                _status.update { it.copy(isTestingConnection = false, lastActionSummary = msg) }
                devLogs?.recordWarning("Shizuku", msg)
                false to msg
            }
        } finally {
            _status.update { it.copy(isTestingConnection = false) }
        }
    }

    fun isOperational(prefs: LauncherPreferences = latestPreferences): Boolean =
        ShizukuClosePolicy.isOperational(_status.value, prefs)

    fun currentPreferences(): LauncherPreferences = latestPreferences

    fun recordTrackedEmulatorLaunch(
        packageName: String,
        displayName: String,
        gameTitle: String,
        consoleId: String,
        romKey: String,
        launchedDisplayId: Int?,
        launchedOnBottomScreen: Boolean,
        gameId: String = ""
    ) {
        cancelPendingReturnAutoClose()
        val session = TrackedEmulatorSession(
            packageName = packageName,
            displayName = displayName,
            gameTitle = gameTitle,
            consoleId = consoleId,
            romKey = romKey,
            launchedDisplayId = launchedDisplayId,
            launchedOnBottomScreen = launchedOnBottomScreen,
            launchedAtMs = System.currentTimeMillis(),
            verifiedAlive = true,
            gameId = gameId
        )
        val updated = _activeSessions.value
            .filterNot { it.packageName.equals(packageName, ignoreCase = true) } + session
        _activeSessions.value = updated
        _trackedEmulator.value = session
    }

    fun clearTrackedEmulatorIfMatching(packageName: String? = null) {
        if (packageName == null) {
            _activeSessions.value = emptyList()
            _trackedEmulator.value = null
            return
        }
        val remaining = _activeSessions.value.filterNot {
            it.packageName.equals(packageName, ignoreCase = true)
        }
        _activeSessions.value = remaining
        _trackedEmulator.value = remaining.lastOrNull()
    }

    fun cancelPendingReturnAutoClose(notifyUser: Boolean = false) {
        val hadPending = _pendingReturnClose.value != null
        returnCountdownJob?.cancel()
        returnCountdownJob = null
        _pendingReturnClose.value = null
        if (hadPending && notifyUser) {
            onStatusMessage("Kept emulator running in background.")
        }
    }

    fun dismissRebootReminder() {
        _rebootReminder.value = null
    }

    /**
     * Called from MainActivity.onResume when no launch handoff is in flight.
     * - Checks one-time post-reboot reminder ONLY if user previously authorized Shizuku.
     * - Keeps emulators running in the background (never auto-closes on return).
     * - Verifies live process state via `pidof` (if enabled) so RUNNING badges and Stop actions
     *   reflect only genuinely active emulators.
     */
    fun onLauncherResumed(@Suppress("UNUSED_PARAMETER") externalAppOnSecondaryPackage: String?) {
        scope.launch {
            val prefs = runCatching { preferencesDataSource.preferencesFlow.first() }
                .getOrDefault(latestPreferences)
            latestPreferences = prefs
            val currentStatus = refreshStatus(allowPermissionMark = true)

            if (ShizukuClosePolicy.shouldShowPostRebootReminder(
                    status = currentStatus,
                    prefs = prefs,
                    alreadyShownThisBoot = rebootReminderShownThisBoot.get()
                )
            ) {
                if (rebootReminderShownThisBoot.compareAndSet(false, true)) {
                    _rebootReminder.value = ShizukuRebootReminder()
                }
                return@launch
            }

            refreshActiveSessionsAliveState()
        }
    }

    fun onLauncherPaused() {
        cancelPendingReturnAutoClose(notifyUser = false)
    }

    /**
     * Refreshes which tracked background emulator sessions are still genuinely alive.
     * Returns the current live session list.
     */
    suspend fun refreshActiveSessionsAliveState(): List<TrackedEmulatorSession> = withContext(Dispatchers.IO) {
        val currentList = _activeSessions.value
        if (currentList.isEmpty()) {
            _trackedEmulator.value = null
            return@withContext emptyList()
        }
        val prefs = latestPreferences
        if (!ShizukuClosePolicy.isOperational(_status.value, prefs) || !prefs.shizukuLiveProcessCheck) {
            return@withContext currentList
        }
        val stillAlive = mutableListOf<TrackedEmulatorSession>()
        for (session in currentList) {
            val alive = isPackageRunning(session.packageName) ?: session.verifiedAlive
            if (alive) {
                stillAlive.add(session.copy(verifiedAlive = true))
            }
        }
        _activeSessions.value = stillAlive
        _trackedEmulator.value = stillAlive.lastOrNull()
        stillAlive
    }

    /**
     * Stops the specified background emulator sessions when the player explicitly chooses
     * "Close Other Emulators & Play" or "Restart & Play" in the switch prompt.
     * Always skips any Screen 2 session.
     */
    suspend fun closeSessionsForGameSwitch(
        sessions: List<TrackedEmulatorSession>,
        externalAppOnSecondaryPackage: String?,
        reason: String = "user_confirmed_game_switch"
    ): Int = withContext(Dispatchers.IO) {
        var closed = 0
        for (session in sessions) {
            if (ShizukuClosePolicy.isProtectedSecondaryScreenSession(session, externalAppOnSecondaryPackage)) {
                continue
            }
            val stopped = forceStopPackage(
                packageName = session.packageName,
                displayName = session.displayName,
                reason = reason
            )
            if (stopped) {
                clearTrackedEmulatorIfMatching(session.packageName)
                closed += 1
            }
        }
        closed
    }

    /**
     * Seamlessly closes background emulator sessions during automatic game switching:
     * uses Shizuku `forceStopPackage` when operational, or standard Android
     * `ActivityManager.killBackgroundProcesses` fallback when Shizuku is absent.
     * Strictly skips Screen 2 sessions and non-emulator packages.
     */
    suspend fun closeSessionsSeamlessOrFallback(
        sessions: List<TrackedEmulatorSession>,
        externalAppOnSecondaryPackage: String?,
        useShizukuForceStop: Boolean
    ): Int = withContext(Dispatchers.IO) {
        if (useShizukuForceStop && isOperational()) {
            return@withContext closeSessionsForGameSwitch(
                sessions = sessions,
                externalAppOnSecondaryPackage = externalAppOnSecondaryPackage,
                reason = "seamless_auto_switch"
            )
        }
        val am = appContext.getSystemService(ActivityManager::class.java)
        var closed = 0
        for (session in sessions) {
            if (ShizukuClosePolicy.isProtectedSecondaryScreenSession(session, externalAppOnSecondaryPackage)) {
                continue
            }
            if (!ShizukuEmulatorControlService.isSafeTargetPackage(session.packageName)) {
                continue
            }
            val killed = runCatching {
                am?.killBackgroundProcesses(session.packageName)
                true
            }.getOrDefault(false)
            clearTrackedEmulatorIfMatching(session.packageName)
            if (killed) {
                closed += 1
            }
        }
        if (closed > 0) {
            _status.update {
                it.copy(lastActionSummary = "Reclaimed background RAM for $closed emulator(s)")
            }
        }
        closed
    }

    /**
     * Explicit user Stop action from Companion Live Strip (two-tap) or Game Action Menu (instant).
     * Bypasses auto-close exclusion list because the player asked for it directly.
     */
    suspend fun manualCloseTrackedEmulator(targetPackage: String? = null, displayNameOverride: String? = null): Boolean {
        cancelPendingReturnAutoClose(notifyUser = false)
        val tracked = _trackedEmulator.value
        val pkg = targetPackage?.takeIf { it.isNotBlank() } ?: tracked?.packageName ?: return false
        val label = displayNameOverride?.takeIf { it.isNotBlank() }
            ?: _activeSessions.value.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }?.displayName
            ?: tracked?.takeIf { it.packageName.equals(pkg, ignoreCase = true) }?.displayName
            ?: pkg
        val stopped = forceStopPackage(pkg, label, reason = "manual_stop")
        if (stopped) {
            clearTrackedEmulatorIfMatching(pkg)
            onStatusMessage("Closed $label via Shizuku.")
        } else {
            onStatusMessage("Couldn't close $label — check Shizuku status in Settings.")
        }
        return stopped
    }

    suspend fun forceStopPackage(
        packageName: String,
        displayName: String = packageName,
        reason: String = "unspecified"
    ): Boolean = withContext(Dispatchers.IO) {
        if (!ShizukuEmulatorControlService.isSafeTargetPackage(packageName)) return@withContext false
        if (!isOperational()) return@withContext false

        val svc = obtainRemoteService(timeoutMs = 2_500L) ?: return@withContext false
        val ok = runCatching { svc.forceStopPackage(packageName) }.getOrDefault(false)
        if (ok) {
            _status.update {
                it.copy(
                    lastClosedPackage = packageName,
                    lastActionSummary = "Closed $displayName ($reason)"
                )
            }
            Log.i(TAG, "Force-stopped $displayName ($packageName) [$reason]")
        } else {
            devLogs?.recordWarning("Shizuku", "Force-stop failed for $packageName [$reason]")
        }
        ok
    }

    suspend fun isPackageRunning(packageName: String): Boolean? = withContext(Dispatchers.IO) {
        if (!isOperational()) return@withContext null
        val svc = obtainRemoteService(timeoutMs = 2_000L) ?: return@withContext null
        runCatching { svc.isPackageRunning(packageName) }.getOrNull()
    }

    suspend fun refreshTrackedEmulatorAliveState(): Boolean? = withContext(Dispatchers.IO) {
        val current = _trackedEmulator.value ?: return@withContext null
        val live = refreshActiveSessionsAliveState()
        live.any { it.packageName.equals(current.packageName, ignoreCase = true) }
    }

    suspend fun applyGameModePerformanceIfEnabled(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val prefs = latestPreferences
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@withContext false
        if (!ShizukuClosePolicy.isOperational(_status.value, prefs) || !prefs.shizukuGameModePerformance) {
            return@withContext false
        }
        if (!ShizukuEmulatorControlService.isSafeTargetPackage(packageName)) return@withContext false
        val svc = obtainRemoteService(timeoutMs = 1_500L) ?: return@withContext false
        val ok = runCatching { svc.setGameModePerformance(packageName) }.getOrDefault(false)
        if (ok) {
            Log.i(TAG, "Applied Game Mode Performance to $packageName")
        }
        ok
    }

    suspend fun clearOtherEmulatorsBeforeHeavy3dIfEnabled(
        nextConsoleId: String,
        nextPackageName: String,
        installedEmulatorPackages: Collection<String>,
        externalAppOnSecondaryPackage: String?
    ): Int = withContext(Dispatchers.IO) {
        val prefs = latestPreferences
        val candidates = ShizukuClosePolicy.heavy3dCandidatesToClear(
            nextConsoleId = nextConsoleId,
            nextPackageName = nextPackageName,
            installedEmulatorPackages = installedEmulatorPackages,
            externalAppOnSecondaryPackage = externalAppOnSecondaryPackage,
            status = _status.value,
            prefs = prefs
        )
        if (candidates.isEmpty()) return@withContext 0
        val svc = obtainRemoteService(timeoutMs = 2_000L) ?: return@withContext 0
        var closedCount = 0
        for (pkg in candidates) {
            val running = runCatching { svc.isPackageRunning(pkg) }.getOrDefault(false)
            if (running) {
                val stopped = runCatching { svc.forceStopPackage(pkg) }.getOrDefault(false)
                if (stopped) closedCount += 1
            }
        }
        if (closedCount > 0) {
            _status.update {
                it.copy(lastActionSummary = "Cleared $closedCount background emulator(s) for ${nextConsoleId.uppercase()}")
            }
            Log.i(TAG, "Heavy-3D RAM clean stopped $closedCount lingering emulator(s) before $nextConsoleId")
        }
        closedCount
    }

    suspend fun startActivityOnDisplayIfEnabled(
        intent: Intent,
        targetDisplayId: Int
    ): Boolean = withContext(Dispatchers.IO) {
        val prefs = latestPreferences
        if (!ShizukuClosePolicy.isOperational(_status.value, prefs) || !prefs.shizukuDualScreenForceLaunch) {
            return@withContext false
        }
        val pkg = intent.component?.packageName ?: intent.`package` ?: return@withContext false
        val activity = intent.component?.className
        val action = intent.action ?: Intent.ACTION_VIEW
        val dataUri = intent.data?.toString()
        val mimeType = intent.type
        val keys = mutableListOf<String>()
        val values = mutableListOf<String>()
        val bundle = intent.extras
        if (bundle != null) {
            for (key in bundle.keySet()) {
                @Suppress("DEPRECATION")
                val raw = bundle.get(key) ?: continue
                when (raw) {
                    is String -> {
                        keys.add(key)
                        values.add(raw)
                    }
                    is Int -> {
                        keys.add("int:$key")
                        values.add(raw.toString())
                    }
                    is Boolean -> {
                        keys.add("bool:$key")
                        values.add(raw.toString())
                    }
                    else -> {
                        // Unsupported extra type (Parcelable/Uri extra etc.) -> fall back to standard startActivity
                        return@withContext false
                    }
                }
            }
        }
        val svc = obtainRemoteService(timeoutMs = 2_000L) ?: return@withContext false
        val launched = runCatching {
            svc.startActivityOnDisplay(
                pkg,
                activity,
                action,
                dataUri,
                mimeType,
                keys.toTypedArray(),
                values.toTypedArray(),
                targetDisplayId
            )
        }.getOrDefault(false)
        if (launched) {
            Log.i(TAG, "Force-launched $pkg on display $targetDisplayId")
        }
        launched
    }

    suspend fun autoGrantLauncherPermissions(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val current = refreshStatus(allowPermissionMark = true)
        if (!current.isReady) {
            return@withContext false to "Shizuku is not active yet."
        }
        val svc = obtainRemoteService(timeoutMs = 3_000L)
            ?: return@withContext false to "Couldn't bind Shizuku service."
        val count = runCatching { svc.autoGrantSelfPermissions(appContext.packageName) }.getOrDefault(0)
        val ok = count > 0
        val msg = if (ok) {
            "Granted $count launcher permissions via Shizuku."
        } else {
            "No additional permissions could be auto-granted."
        }
        _status.update { it.copy(lastActionSummary = msg) }
        Log.i(TAG, msg)
        ok to msg
    }

    suspend fun installStagedUpdateApkIfEnabled(apkPath: String): Boolean = withContext(Dispatchers.IO) {
        val prefs = latestPreferences
        if (!ShizukuClosePolicy.isOperational(_status.value, prefs) || !prefs.shizukuSilentSelfUpdate) {
            return@withContext false
        }
        val svc = obtainRemoteService(timeoutMs = 3_000L) ?: return@withContext false
        val ok = runCatching { svc.installStagedApk(apkPath) }.getOrDefault(false)
        if (ok) {
            _status.update { it.copy(lastActionSummary = "Installed update silently via Shizuku") }
            Log.i(TAG, "Silent APK update succeeded")
        }
        ok
    }

    suspend fun setWifiEnabledIfEnabled(enable: Boolean): Boolean = withContext(Dispatchers.IO) {
        val prefs = latestPreferences
        if (!ShizukuClosePolicy.isOperational(_status.value, prefs) || !prefs.shizukuDirectWifiToggle) {
            return@withContext false
        }
        val svc = obtainRemoteService(timeoutMs = 2_000L) ?: return@withContext false
        val ok = runCatching { svc.setWifiEnabled(enable) }.getOrDefault(false)
        if (ok) {
            val label = if (enable) "Wi-Fi turned ON via Shizuku" else "Wi-Fi turned OFF via Shizuku"
            _status.update { it.copy(lastActionSummary = label) }
        }
        ok
    }

    fun openShizukuApp(): Boolean {
        val launchIntent = appContext.packageManager
            .getLaunchIntentForPackage(ShizukuEmulatorControlService.SHIZUKU_PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (launchIntent != null) {
            return runCatching {
                appContext.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }
        return false
    }

    fun openGetShizukuPage(): Boolean {
        val obtainiumInstalled = isPackageInstalled(ObtainiumPackParser.OBTAINIUM_PACKAGE_PRIMARY) ||
            isPackageInstalled(ObtainiumPackParser.OBTAINIUM_PACKAGE_FDROID)
        val targetUri = ObtainiumPackParser.buildGetTargetUri(
            downloadUrl = SHIZUKU_GITHUB_URL,
            packageId = ShizukuEmulatorControlService.SHIZUKU_PACKAGE,
            displayName = "Shizuku",
            obtainiumAppJson = null,
            isObtainiumInstalled = obtainiumInstalled
        ) ?: SHIZUKU_GITHUB_URL
        return openUrlWithFallback(targetUri, SHIZUKU_GITHUB_URL)
    }

    fun openDeveloperOptions(): Boolean {
        val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val openedDev = runCatching {
            appContext.startActivity(devIntent)
            true
        }.getOrDefault(false)
        if (openedDev) return true
        val fallback = Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            appContext.startActivity(fallback)
            true
        }.getOrElse {
            runCatching {
                appContext.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
        }
    }

    fun openAboutPhoneSettings(): Boolean {
        val aboutIntent = Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            appContext.startActivity(aboutIntent)
            true
        }.getOrElse {
            runCatching {
                appContext.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
        }
    }

    private fun openUrlWithFallback(primaryUrl: String, fallbackUrl: String): Boolean {
        val primaryOk = runCatching {
            appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(primaryUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
        if (primaryOk || primaryUrl == fallbackUrl) return primaryOk
        return runCatching {
            appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    private suspend fun obtainRemoteService(timeoutMs: Long): IEmulatorControlService? = serviceMutex.withLock {
        val existing = remoteService
        if (existing != null && runCatching { existing.asBinder().pingBinder() }.getOrDefault(false)) {
            return@withLock existing
        }
        remoteService = null
        if (!refreshStatus(allowPermissionMark = false).isReady) return@withLock null

        val deferred = CompletableDeferred<IEmulatorControlService?>()
        pendingServiceDeferred = deferred
        val bindRequested = runCatching {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
            true
        }.onFailure { err ->
            Log.w(TAG, "Shizuku.bindUserService failed", err)
            deferred.complete(null)
            pendingServiceDeferred = null
        }.getOrDefault(false)
        if (!bindRequested) return@withLock null

        val bound = withTimeoutOrNull(timeoutMs) { deferred.await() }
        if (bound == null) {
            pendingServiceDeferred = null
        }
        bound
    }

    private fun isPackageInstalled(packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            appContext.packageManager.getPackageInfo(packageName, 0)
        }
        true
    }.getOrDefault(false)

    companion object {
        private const val TAG = "ShizukuController"
        const val SHIZUKU_PERMISSION_REQUEST_CODE = 4092
        const val SHIZUKU_GITHUB_URL = "https://github.com/RikkaApps/Shizuku/releases"
        const val SHIZUKU_ADB_COMMAND = "adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh"
    }
}
