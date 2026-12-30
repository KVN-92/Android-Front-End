package com.kvn92.arcds.core.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.role.RoleManager
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.kvn92.arcds.data.model.AlphabetIndex
import com.kvn92.arcds.data.model.AppShortcut
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Isolates all Android OS system reads/writes: PackageManager app discovery and launching,
 * battery/Wi-Fi/Bluetooth/clock, volume, brightness,
 * system settings intents, and persistable SAF folder URI grants.
 */
class AndroidSystemBridge(
    private val context: Context,
    private val shizukuController: com.kvn92.arcds.core.shizuku.ShizukuController? = null,
    private val telemetryHub: DeveloperTelemetryHub? = null
) {
    private val packageManager = context.packageManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val wifiManager =
        context.applicationContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val iconCache = LruCache<String, ImageBitmap>(160)
    private val bannerCache = LruCache<String, ImageBitmap>(48)
    private val bannerCheckedPackages = ConcurrentHashMap.newKeySet<String>()
    private var receiverRegistered = false
    private var settingsObserverRegistered = false

    private val bridgeScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )
    private val refreshInFlight = AtomicBoolean(false)
    private val refreshPending = AtomicBoolean(false)
    private var lastNonZeroMediaVolumeStep: Int? = null
    @Volatile
    private var softMutedOverride: Boolean = false
    @Volatile
    private var foregroundActivityStarter: ((Intent) -> Unit)? = null

    fun setForegroundActivityStarter(starter: ((Intent) -> Unit)?) {
        foregroundActivityStarter = starter
    }

    // Must be initialized BEFORE _systemStatus because readSnapshot() reads its value.
    private val _windowBrightnessOverride = MutableStateFlow<Float?>(null)
    val windowBrightnessOverride: StateFlow<Float?> = _windowBrightnessOverride.asStateFlow()

    private val _systemStatus = MutableStateFlow(SystemStatusSnapshot())
    val systemStatus: StateFlow<SystemStatusSnapshot> = _systemStatus.asStateFlow()

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshStatus()
        }
    }

    private val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refreshStatus()
        }
    }

    fun startMonitoring() {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            receiverRegistered = runCatching {
                ContextCompat.registerReceiver(
                    context,
                    statusReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                true
            }.getOrDefault(false)
        }

        if (!settingsObserverRegistered) {
            settingsObserverRegistered = runCatching {
                context.contentResolver.registerContentObserver(
                    Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
                    false,
                    settingsObserver
                )
                context.contentResolver.registerContentObserver(
                    Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE),
                    false,
                    settingsObserver
                )
                true
            }.getOrDefault(false)
        }

        refreshStatus()
    }

    fun stopMonitoring() {
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(statusReceiver) }
            receiverRegistered = false
        }
        if (settingsObserverRegistered) {
            runCatching { context.contentResolver.unregisterContentObserver(settingsObserver) }
            settingsObserverRegistered = false
        }
    }

    fun trimCaches() {
        iconCache.evictAll()
        bannerCache.evictAll()
        bannerCheckedPackages.clear()
    }

    fun refreshStatus() {
        refreshPending.set(true)
        if (!refreshInFlight.compareAndSet(false, true)) return
        bridgeScope.launch {
            try {
                while (refreshPending.getAndSet(false)) {
                    _systemStatus.value = readSnapshotSafely()
                }
            } finally {
                refreshInFlight.set(false)
                if (refreshPending.get()) {
                    refreshStatus()
                }
            }
        }
    }

    suspend fun loadInstalledApps(
        recentLaunchMap: Map<String, Long> = emptyMap(),
        pinnedPackages: Set<String> = emptySet(),
        playTimeMap: Map<String, Int> = emptyMap(),
        preferredScreenMap: Map<String, String?> = emptyMap(),
        customCategoryMap: Map<String, String?> = emptyMap()
    ): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = packageManager.queryIntentActivities(intent, 0)
        val seenPackages = HashSet<String>()

        resolveInfos
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .filter { seenPackages.add(it.activityInfo.packageName) }
            .map { info ->
                val pkg = info.activityInfo.packageName
                val appInfo = info.activityInfo.applicationInfo
                val label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                    .ifEmpty { pkg }
                val isGame = isGameApplication(appInfo)
                val androidCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appInfo.category
                } else {
                    -1
                }
                val icon = iconCache.get(pkg) ?: runCatching {
                    info.loadIcon(packageManager).toBitmap(width = 96, height = 96).asImageBitmap()
                }.getOrNull()?.also { bitmap ->
                    iconCache.put(pkg, bitmap)
                }
                val banner = bannerCache.get(pkg) ?: if (bannerCheckedPackages.add(pkg)) {
                    runCatching {
                        val drawable = info.activityInfo.loadBanner(packageManager)
                            ?: appInfo.loadBanner(packageManager)
                        drawable?.toBitmap(width = 320, height = 180)?.asImageBitmap()
                    }.getOrNull()?.also { bitmap ->
                        bannerCache.put(pkg, bitmap)
                    }
                } else {
                    null
                }

                InstalledAppInfo(
                    shortcut = AppShortcut(
                        packageName = pkg,
                        activityName = info.activityInfo.name,
                        label = label,
                        isGame = isGame,
                        isPinnedToHome = pkg in pinnedPackages,
                        lastLaunchedEpochMs = recentLaunchMap[pkg],
                        playTimeMinutes = playTimeMap[pkg] ?: 0,
                        preferredLaunchScreen = preferredScreenMap[pkg],
                        customCategory = customCategoryMap[pkg]
                    ),
                    icon = icon,
                    banner = banner,
                    androidCategory = androidCategory
                )
            }
            .sortedWith(
                compareBy<InstalledAppInfo> { AlphabetIndex.sortTitleKey(it.shortcut.label) }
                    .thenBy { it.shortcut.label.lowercase() }
            )
            .toList()
    }

    fun launchApp(
        packageName: String,
        activityName: String? = null,
        targetDisplayId: Int? = null
    ): Boolean {
        if (com.kvn92.arcds.data.model.StressTestSafetyGuard.shouldBlock("app_launch:$packageName")) {
            return false
        }
        val intent = if (!activityName.isNullOrBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(packageName, activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        if (intent == null) {
            telemetryHub?.traceLaunchIntent(
                kind = "ANDROID_APP",
                targetTitle = packageName,
                packageName = packageName,
                action = Intent.ACTION_MAIN,
                component = activityName,
                uriScheme = null,
                uriSummary = null,
                flagsHex = "0x0",
                extrasKeys = emptyList(),
                targetDisplayId = targetDisplayId,
                launchPath = "getLaunchIntentForPackage",
                succeeded = false,
                errorDetail = "null_launch_intent"
            )
            return false
        }

        if (targetDisplayId != null) {
            val launchedOnTarget = runCatching {
                val options = ActivityOptions.makeBasic()
                options.setLaunchDisplayId(targetDisplayId)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    options.setLaunchBounds(null)
                }
                context.startActivity(intent, options.toBundle())
                true
            }.getOrDefault(false)
            if (launchedOnTarget) {
                telemetryHub?.traceLaunchIntent(
                    kind = "ANDROID_APP",
                    targetTitle = packageName,
                    packageName = packageName,
                    action = intent.action,
                    component = intent.component?.flattenToShortString(),
                    uriScheme = intent.data?.scheme,
                    uriSummary = intent.dataString,
                    flagsHex = "0x${Integer.toHexString(intent.flags)}",
                    extrasKeys = intent.extras?.keySet()?.toList().orEmpty(),
                    targetDisplayId = targetDisplayId,
                    launchPath = "ActivityOptions.launchDisplayId",
                    succeeded = true
                )
                return true
            }
        }

        val fallback = runCatching {
            context.startActivity(intent)
        }
        telemetryHub?.traceLaunchIntent(
            kind = "ANDROID_APP",
            targetTitle = packageName,
            packageName = packageName,
            action = intent.action,
            component = intent.component?.flattenToShortString(),
            uriScheme = intent.data?.scheme,
            uriSummary = intent.dataString,
            flagsHex = "0x${Integer.toHexString(intent.flags)}",
            extrasKeys = intent.extras?.keySet()?.toList().orEmpty(),
            targetDisplayId = targetDisplayId,
            launchPath = "context.startActivity",
            succeeded = fallback.isSuccess,
            errorDetail = fallback.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" }
        )
        return fallback.isSuccess
    }

    fun setMediaVolumeFraction(fraction: Float) {
        val manager = audioManager ?: return
        val clamped = fraction.coerceIn(0f, 1f)
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetStep = (clamped * max).roundToInt().coerceIn(0, max)
        softMutedOverride = (targetStep == 0)
        if (targetStep > 0) {
            lastNonZeroMediaVolumeStep = targetStep
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && manager.isStreamMute(AudioManager.STREAM_MUSIC)) {
                runCatching { manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0) }
            }
        }
        runCatching {
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
        }
        _systemStatus.update {
            it.copy(
                mediaVolumeFraction = targetStep.toFloat() / max.toFloat(),
                mediaVolumeStep = targetStep,
                mediaVolumeMax = max,
                isMediaMuted = targetStep == 0
            )
        }
        refreshStatus()
    }

    fun adjustMediaVolumeStep(delta: Int) {
        val manager = audioManager ?: return
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = if (softMutedOverride) 0 else manager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val target = (current + delta).coerceIn(0, max)
        softMutedOverride = (target == 0)
        if (target > 0) {
            lastNonZeroMediaVolumeStep = target
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && manager.isStreamMute(AudioManager.STREAM_MUSIC)) {
                runCatching { manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0) }
            }
        }
        runCatching {
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
        _systemStatus.update {
            it.copy(
                mediaVolumeFraction = target.toFloat() / max.toFloat(),
                mediaVolumeStep = target,
                mediaVolumeMax = max,
                isMediaMuted = target == 0
            )
        }
        refreshStatus()
    }

    /**
     * Mutes media audio while remembering the prior non-zero step, or restores it on unmute.
     */
    fun toggleMediaMute(): Boolean {
        val manager = audioManager ?: return false
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        val isCurrentlyMuted = softMutedOverride || current == 0 ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && runCatching {
                manager.isStreamMute(AudioManager.STREAM_MUSIC)
            }.getOrDefault(false))
        return if (isCurrentlyMuted) {
            softMutedOverride = false
            val restoreStep = (lastNonZeroMediaVolumeStep ?: (max / 2).coerceAtLeast(1)).coerceIn(1, max)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
                }
                manager.setStreamVolume(AudioManager.STREAM_MUSIC, restoreStep, 0)
            }
            _systemStatus.update {
                it.copy(
                    mediaVolumeFraction = restoreStep.toFloat() / max.toFloat(),
                    mediaVolumeStep = restoreStep,
                    mediaVolumeMax = max,
                    isMediaMuted = false
                )
            }
            refreshStatus()
            false
        } else {
            softMutedOverride = true
            if (current > 0) {
                lastNonZeroMediaVolumeStep = current
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
                }
            }
            runCatching {
                manager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
            }
            _systemStatus.update {
                it.copy(
                    mediaVolumeFraction = 0f,
                    mediaVolumeStep = 0,
                    mediaVolumeMax = max,
                    isMediaMuted = true
                )
            }
            refreshStatus()
            true
        }
    }

    /**
     * Writes global system brightness when WRITE_SETTINGS is granted;
     * otherwise updates window brightness fallback so the slider always reacts live.
     */
    fun setBrightnessFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0.05f, 1f)
        if (Settings.System.canWrite(context)) {
            val systemValue = (clamped * 255f).roundToInt().coerceIn(10, 255)
            runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    systemValue
                )
                _windowBrightnessOverride.value = null
            }.onFailure {
                _windowBrightnessOverride.value = clamped
            }
        } else {
            _windowBrightnessOverride.value = clamped
        }
        _systemStatus.update {
            it.copy(
                brightnessFraction = clamped,
                isAutoBrightnessEnabled = false,
                canWriteSystemSettings = Settings.System.canWrite(context)
            )
        }
    }

    fun adjustBrightnessStep(delta: Float) {
        setBrightnessFraction(_systemStatus.value.brightnessFraction + delta)
    }

    /**
     * Toggles Android auto-brightness when WRITE_SETTINGS is granted, or opens the
     * Modify System Settings permission page if not yet allowed.
     */
    fun toggleAutoBrightness(): Boolean {
        if (!Settings.System.canWrite(context)) {
            openWriteSettingsPermission()
            return false
        }
        val currentMode = runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
        }.getOrDefault(Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        val enableAuto = currentMode != Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        val updated = runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (enableAuto) {
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                } else {
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                }
            )
            _windowBrightnessOverride.value = null
            true
        }.getOrDefault(false)
        if (updated) {
            _systemStatus.update {
                it.copy(
                    isAutoBrightnessEnabled = enableAuto,
                    canWriteSystemSettings = true
                )
            }
            refreshStatus()
        }
        return updated
    }

    fun openWifiPanel(): Boolean {
        val shizuku = shizukuController
        if (shizuku != null && shizuku.isOperational()) {
            val enableTarget = !_systemStatus.value.isWifiConnected
            bridgeScope.launch {
                val toggled = shizuku.setWifiEnabledIfEnabled(enableTarget)
                if (toggled) {
                    _systemStatus.update { it.copy(isWifiConnected = enableTarget) }
                    kotlinx.coroutines.delay(450L)
                    refreshStatus()
                } else {
                    withContext(Dispatchers.Main) {
                        startSettingsIntent(
                            primary = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY),
                            fallback = Intent(Settings.ACTION_WIFI_SETTINGS)
                        )
                    }
                }
            }
            return true
        }
        return startSettingsIntent(
            primary = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY),
            fallback = Intent(Settings.ACTION_WIFI_SETTINGS)
        )
    }

    fun openBluetoothSettings(): Boolean = startSettingsIntent(
        primary = Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun openSystemSettings(): Boolean = startSettingsIntent(
        primary = Intent(Settings.ACTION_SETTINGS)
    )

    fun openOverlayPermissionSettings(): Boolean = startSettingsIntent(
        primary = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.fromParts("package", context.packageName, null)
        ),
        fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
    )

    fun openWriteSettingsPermission(): Boolean = startSettingsIntent(
        primary = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun createDefaultHomeRoleIntent(): Intent? {
        val roleManager = context.getSystemService(RoleManager::class.java)
        return if (roleManager != null &&
            roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
            !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
        ) {
            roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
        } else {
            null
        }
    }

    fun openHomeSettingsFallback(): Boolean = startSettingsIntent(
        primary = Intent(Settings.ACTION_HOME_SETTINGS),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun openUnknownAppSourcesSettings(): Boolean = startSettingsIntent(
        primary = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.fromParts("package", context.packageName, null)
        ),
        fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
    )

    @SuppressLint("BatteryLife")
    fun openBatteryOptimizationSettings(): Boolean = startSettingsIntent(
        primary = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.fromParts("package", context.packageName, null)
        ),
        fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    ) || openAppInfoSettings()

    fun openAppInfoSettings(): Boolean = startSettingsIntent(
        primary = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun openExternalUrl(primaryUrl: String, fallbackUrl: String? = null): Boolean {
        val cleanPrimary = primaryUrl.trim()
        if (cleanPrimary.isEmpty()) return false
        val primaryIntent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanPrimary)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val primaryLaunched = runCatching {
            context.startActivity(primaryIntent)
            true
        }.getOrDefault(false)
        if (primaryLaunched) return true

        val cleanFallback = fallbackUrl?.trim().orEmpty()
        if (cleanFallback.isEmpty() || cleanFallback == cleanPrimary) return false
        val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanFallback)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)
    }

    fun persistSafFolderPermission(treeUri: Uri): Boolean = runCatching {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(treeUri, flags)
        true
    }.recoverCatching {
        context.contentResolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
        true
    }.getOrDefault(false)

    fun persistSafDocumentReadPermission(uri: Uri): Boolean = runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
        true
    }.getOrDefault(false)

    fun bringLauncherHome(): Boolean = runCatching {
        val homeIntent = Intent().apply {
            component = ComponentName(context.packageName, "${context.packageName}.MainActivity")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
        }
        context.startActivity(homeIntent)
        true
    }.getOrDefault(false)

    private fun startSettingsIntent(primary: Intent, fallback: Intent? = null): Boolean {
        val starter = foregroundActivityStarter
        if (starter != null) {
            val primaryFromActivity = runCatching {
                starter(Intent(primary))
                true
            }.getOrDefault(false)
            if (primaryFromActivity) return true

            if (fallback != null) {
                val fallbackFromActivity = runCatching {
                    starter(Intent(fallback))
                    true
                }.getOrDefault(false)
                if (fallbackFromActivity) return true
            }
        }

        val primaryNewTask = Intent(primary).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching {
            context.startActivity(primaryNewTask)
            true
        }.getOrDefault(false)
        if (launched || fallback == null) return launched

        val fallbackNewTask = Intent(fallback).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(fallbackNewTask)
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun isGameApplication(appInfo: ApplicationInfo): Boolean {
        if (appInfo.category == ApplicationInfo.CATEGORY_GAME) return true
        return (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
    }

    private fun readSnapshotSafely(): SystemStatusSnapshot =
        runCatching { readSnapshot() }.getOrElse { SystemStatusSnapshot() }

    @SuppressLint("MissingPermission")
    private fun readSnapshot(): SystemStatusSnapshot {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val wifiEnabled = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)
        val wifiConnected = runCatching {
            val activeNetwork = connectivityManager?.activeNetwork
            val caps = activeNetwork?.let { connectivityManager?.getNetworkCapabilities(it) }
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrDefault(false)

        val hasBtPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            true
        }
        val btEnabled = if (hasBtPermission) {
            runCatching { bluetoothManager?.adapter?.isEnabled == true }.getOrDefault(false)
        } else {
            false
        }

        val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
        val rawVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)?.coerceIn(0, maxVol) ?: 0
        if (rawVol > 0 && !softMutedOverride) {
            lastNonZeroMediaVolumeStep = rawVol
        }
        val isMediaMuted = softMutedOverride || rawVol == 0 ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && runCatching {
                audioManager?.isStreamMute(AudioManager.STREAM_MUSIC) == true
            }.getOrDefault(false))
        val curVol = if (isMediaMuted) 0 else rawVol
        val isAutoBrightnessEnabled = runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }.getOrDefault(false)
        val canWrite = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
        val overrideBrightness = _windowBrightnessOverride.value
        val brightnessFraction = overrideBrightness ?: runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS
            ) / 255f
        }.getOrDefault(0.5f).coerceIn(0.05f, 1f)

        val isDefaultHome = runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == context.packageName
        }.getOrDefault(false)

        val canRequestInstallPackages = runCatching {
            packageManager.canRequestPackageInstalls()
        }.getOrDefault(false)

        val isIgnoringBatteryOptimizations = runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        }.getOrDefault(false)

        val hasNotificationsPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            true
        }

        val clockText = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())

        return SystemStatusSnapshot(
            clockText = clockText,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            isWifiEnabled = wifiEnabled || wifiConnected,
            isWifiConnected = wifiConnected,
            isBluetoothEnabled = btEnabled,
            hasBluetoothPermission = hasBtPermission,
            mediaVolumeFraction = curVol.toFloat() / maxVol.toFloat(),
            mediaVolumeStep = curVol,
            mediaVolumeMax = maxVol,
            isMediaMuted = isMediaMuted,
            brightnessFraction = brightnessFraction,
            isAutoBrightnessEnabled = isAutoBrightnessEnabled,
            canWriteSystemSettings = canWrite,
            isDefaultHomeLauncher = isDefaultHome,
            canRequestInstallPackages = canRequestInstallPackages,
            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
            hasNotificationsPermission = hasNotificationsPermission
        )
    }

    fun readClipboardText(): String = runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        val clip = cm?.primaryClip ?: return@runCatching ""
        if (clip.itemCount <= 0) return@runCatching ""
        clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    }.getOrDefault("")

    fun copyToClipboard(label: String, text: String): Boolean = runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            ?: return@runCatching false
        cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
        true
    }.getOrDefault(false)
}
