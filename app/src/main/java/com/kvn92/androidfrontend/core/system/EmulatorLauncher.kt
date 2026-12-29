package com.kvn92.androidfrontend.core.system

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.kvn92.androidfrontend.core.shizuku.ShizukuClosePolicy
import com.kvn92.androidfrontend.core.shizuku.ShizukuController
import com.kvn92.androidfrontend.data.local.LauncherPreferences
import com.kvn92.androidfrontend.data.local.LauncherPreferencesDataSource
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object RetroArchLaunchRetryPolicy {
    fun shouldRetryAfterWarmExit(
        strategy: String,
        wasHostResumedBeforeDispatch: Boolean,
        pauseCountBefore: Int,
        pauseCountAfter: Int,
        isHostResumedAfterSettle: Boolean
    ): Boolean = strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH &&
        wasHostResumedBeforeDispatch &&
        pauseCountAfter >= pauseCountBefore &&
        isHostResumedAfterSettle
}

/**
 * Many standalone emulators (WatermelonDS/melonDS, Dolphin, PPSSPP, AetherSX2/NetherSX2, RetroArch…)
 * keep a single native emulation core alive per process. When the user backs out to the launcher the
 * emulator process stays cached, and the next ROM intent either lands in `onNewIntent` (ignored) or
 * races the old activity's native teardown, so the new game never boots. The launcher therefore
 * recycles the cached emulator process before handing it a *different* ROM.
 */
object EmulatorProcessRecyclePolicy {
    /** Delay that lets ActivityManager finish tearing down the cached process before relaunching. */
    const val SETTLE_DELAY_MS = 350L

    fun shouldRecycle(
        targetPackage: String,
        hostPackage: String,
        previousRomForPackage: String?,
        nextRom: String
    ): Boolean {
        if (targetPackage.isBlank() || targetPackage == hostPackage) return false
        // Re-launching the exact same ROM keeps the emulator alive so it can resume where supported.
        return previousRomForPackage != nextRom
    }
}

private const val ACTION_MAIN_INTENT = "android.intent.action.MAIN"
private const val ACTION_VIEW_INTENT = "android.intent.action.VIEW"
private const val ACTION_TECH_DISCOVERED = "android.nfc.action.TECH_DISCOVERED"

internal data class LaunchIntentSpec(
    val label: String,
    val action: String,
    val targetPackage: String? = null,
    val componentPackage: String? = null,
    val componentClass: String? = null,
    val dataUri: String? = null,
    val mimeType: String? = null,
    val stringExtras: Map<String, String> = emptyMap(),
    val booleanExtras: Map<String, Boolean> = emptyMap(),
    val stringArrayExtras: Map<String, Array<String>> = emptyMap(),
    val attachClipData: Boolean = true,
    val clearTask: Boolean = false,
    val clearTop: Boolean = true,
    val grantReadUriPermission: Boolean = true
)

internal fun buildCandidateIntentSpecs(
    profile: EmulatorProfile,
    meta: EmulatorLaunchMeta,
    shareableUriString: String,
    rawFilePath: String?,
    retroArchConfigExists: Boolean = false,
    vitaTitleId: String? = null
): List<LaunchIntentSpec> {
    val pkg = profile.packageName
    val knownOverride = if (meta.strategy != EmulatorLaunchMeta.STRATEGY_RETROARCH) {
        EmulatorPresetCatalog.inferKnownPackageOverrides(pkg)
    } else {
        null
    }
    val effectiveStrategy = if (knownOverride != null &&
        (meta.strategy == EmulatorLaunchMeta.STRATEGY_CUSTOM || meta.strategy == EmulatorLaunchMeta.STRATEGY_GENERIC_VIEW)
    ) {
        knownOverride.strategy
    } else {
        meta.strategy
    }
    val rawActivity = profile.activityName?.takeIf { it.isNotBlank() }
    val isLauncherMenuAlias = rawActivity != null && (
        rawActivity.endsWith(".DefaultIcon") ||
            rawActivity.endsWith(".AltIcon") ||
            rawActivity.endsWith(".RomListActivity") ||
            rawActivity.endsWith(".ui.main.MainActivity") ||
            rawActivity.endsWith(".MainActivity") ||
            rawActivity.endsWith(".SplashActivity")
        )
    val sanitizedActivity = if (knownOverride != null && (rawActivity == null || isLauncherMenuAlias)) {
        knownOverride.emulationActivity
    } else {
        rawActivity
    }
    val pathOrUri = rawFilePath ?: shareableUriString
    val isStandalone = effectiveStrategy != EmulatorLaunchMeta.STRATEGY_RETROARCH
    val list = mutableListOf<LaunchIntentSpec>()

    fun addViewFallback() {
        list.add(
            LaunchIntentSpec(
                label = "ACTION_VIEW ($pkg)",
                action = ACTION_VIEW_INTENT,
                targetPackage = pkg,
                dataUri = shareableUriString,
                clearTask = isStandalone,
                clearTop = true,
                grantReadUriPermission = true
            )
        )
        list.add(
            LaunchIntentSpec(
                label = "ACTION_VIEW */* ($pkg)",
                action = ACTION_VIEW_INTENT,
                targetPackage = pkg,
                dataUri = shareableUriString,
                mimeType = "*/*",
                clearTask = isStandalone,
                clearTop = true,
                grantReadUriPermission = true
            )
        )
    }

    when (effectiveStrategy) {
        EmulatorLaunchMeta.STRATEGY_RETROARCH -> {
            val activity = sanitizedActivity ?: "com.retroarch.browser.retroactivity.RetroActivityFuture"
            val configFile = "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg"
            val corePath = meta.retroArchCore?.takeIf { it.isNotBlank() }?.let { core ->
                "/data/user/0/$pkg/cores/${core}_libretro_android.so"
            }
            val directExtras = buildMap {
                put("ROM", pathOrUri)
                if (corePath != null) put("LIBRETRO", corePath)
                if (retroArchConfigExists) put("CONFIGFILE", configFile)
                put("IME", "com.android.inputmethod.latin/.LatinIME")
            }
            list.add(
                LaunchIntentSpec(
                    label = "RetroArch Direct",
                    action = ACTION_MAIN_INTENT,
                    componentPackage = pkg,
                    componentClass = activity,
                    stringExtras = directExtras,
                    clearTask = false,
                    clearTop = true,
                    grantReadUriPermission = true
                )
            )
            val minimalExtras = buildMap {
                put("ROM", pathOrUri)
                if (corePath != null) put("LIBRETRO", corePath)
            }
            list.add(
                LaunchIntentSpec(
                    label = "RetroArch Minimal",
                    action = ACTION_MAIN_INTENT,
                    componentPackage = pkg,
                    componentClass = activity,
                    stringExtras = minimalExtras,
                    clearTask = false,
                    clearTop = true,
                    grantReadUriPermission = true
                )
            )
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_DOLPHIN -> {
            val activities = listOfNotNull(
                profile.activityName?.takeUnless { it == "org.dolphinemu.dolphinemu.ui.main.EmulationActivity" },
                "org.dolphinemu.dolphinemu.ui.main.MainActivity"
            ).distinct()
            for (act in activities) {
                list.add(
                    LaunchIntentSpec(
                        label = "Dolphin (${act.substringAfterLast('.')})",
                        action = ACTION_MAIN_INTENT,
                        componentPackage = pkg,
                        componentClass = act,
                        stringExtras = mapOf("AutoStartFile" to shareableUriString),
                        clearTask = true
                    )
                )
                if (!rawFilePath.isNullOrBlank() && rawFilePath != shareableUriString) {
                    list.add(
                        LaunchIntentSpec(
                            label = "Dolphin Path (${act.substringAfterLast('.')})",
                            action = ACTION_MAIN_INTENT,
                            componentPackage = pkg,
                            componentClass = act,
                            stringExtras = mapOf("AutoStartFile" to rawFilePath),
                            clearTask = true
                        )
                    )
                }
            }
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_DUCKSTATION -> {
            val act = sanitizedActivity ?: "com.github.stenzek.duckstation.EmulationActivity"
            if (!rawFilePath.isNullOrBlank()) {
                list.add(
                    LaunchIntentSpec(
                        label = "DuckStation Path",
                        action = ACTION_MAIN_INTENT,
                        componentPackage = pkg,
                        componentClass = act,
                        stringExtras = mapOf("bootPath" to rawFilePath),
                        booleanExtras = mapOf("resumeState" to false),
                        clearTask = true
                    )
                )
            }
            list.add(
                LaunchIntentSpec(
                    label = "DuckStation URI",
                    action = ACTION_MAIN_INTENT,
                    componentPackage = pkg,
                    componentClass = act,
                    stringExtras = mapOf("bootPath" to shareableUriString),
                    booleanExtras = mapOf("resumeState" to false),
                    clearTask = true
                )
            )
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_AETHERSX2 -> {
            val isArmsX2 = pkg.startsWith("com.armsx2") || pkg == "come.nanodata.armsx2"
            if (isArmsX2) {
                list.add(
                    LaunchIntentSpec(
                        label = "ARMSX2 View",
                        action = ACTION_VIEW_INTENT,
                        targetPackage = pkg,
                        dataUri = shareableUriString,
                        stringExtras = mapOf("bootPath" to pathOrUri),
                        clearTask = true
                    )
                )
            }
            val activities = buildList {
                profile.activityName?.takeIf { it.isNotBlank() }?.let(::add)
                if (pkg == "xyz.aethersx2.android") {
                    add("xyz.aethersx2.android.EmulationActivity")
                } else {
                    add("$pkg.EmulationActivity")
                    add("$pkg.MainActivity")
                }
            }.distinct()
            for (act in activities) {
                if (!rawFilePath.isNullOrBlank()) {
                    list.add(
                        LaunchIntentSpec(
                            label = "PS2 Path (${act.substringAfterLast('.')})",
                            action = ACTION_MAIN_INTENT,
                            componentPackage = pkg,
                            componentClass = act,
                            stringExtras = mapOf("bootPath" to rawFilePath),
                            clearTask = true
                        )
                    )
                }
                list.add(
                    LaunchIntentSpec(
                        label = "PS2 (${act.substringAfterLast('.')})",
                        action = ACTION_MAIN_INTENT,
                        componentPackage = pkg,
                        componentClass = act,
                        stringExtras = mapOf("bootPath" to shareableUriString),
                        clearTask = true
                    )
                )
            }
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_PPSSPP -> {
            val act = sanitizedActivity ?: "org.ppsspp.ppsspp.PpssppActivity"
            list.add(
                LaunchIntentSpec(
                    label = "PPSSPP Direct",
                    action = ACTION_VIEW_INTENT,
                    componentPackage = pkg,
                    componentClass = act,
                    dataUri = shareableUriString,
                    stringExtras = mapOf("org.ppsspp.ppsspp.Shortcuts" to pathOrUri),
                    clearTask = true
                )
            )
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_MELONDS -> {
            val act = sanitizedActivity ?: "me.magnum.melonds.ui.emulator.EmulatorActivity"
            val extras = buildMap {
                put("uri", shareableUriString)
                if (!rawFilePath.isNullOrBlank()) put("PATH", rawFilePath)
            }
            // Preferred WatermelonDS / melonDS frontend contract: explicit EmulatorActivity + LAUNCH_ROM + Intent data URI.
            list.add(
                LaunchIntentSpec(
                    label = "WatermelonDS / melonDS LAUNCH_ROM Data",
                    action = "$pkg.LAUNCH_ROM",
                    componentPackage = pkg,
                    componentClass = act,
                    dataUri = shareableUriString,
                    clearTask = true,
                    grantReadUriPermission = true
                )
            )
            list.add(
                LaunchIntentSpec(
                    label = "WatermelonDS / melonDS LAUNCH_ROM Extras",
                    action = "$pkg.LAUNCH_ROM",
                    componentPackage = pkg,
                    componentClass = act,
                    dataUri = shareableUriString,
                    stringExtras = extras,
                    clearTask = true,
                    grantReadUriPermission = true
                )
            )
            list.add(
                LaunchIntentSpec(
                    label = "melonDS View",
                    action = ACTION_VIEW_INTENT,
                    componentPackage = pkg,
                    componentClass = act,
                    dataUri = shareableUriString,
                    stringExtras = extras,
                    clearTask = true,
                    grantReadUriPermission = true
                )
            )
            list.add(
                LaunchIntentSpec(
                    label = "melonDS EmulatorActivity",
                    action = ACTION_MAIN_INTENT,
                    componentPackage = pkg,
                    componentClass = act,
                    stringExtras = extras,
                    clearTask = true,
                    grantReadUriPermission = true
                )
            )
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_DRASTIC -> {
            val act = sanitizedActivity ?: "com.dsemu.drastic.DraSticActivity"
            list.add(
                LaunchIntentSpec(
                    label = "DraStic Direct",
                    action = ACTION_MAIN_INTENT,
                    componentPackage = pkg,
                    componentClass = act,
                    stringExtras = mapOf("GAMEPATH" to pathOrUri),
                    clearTask = true
                )
            )
            list.add(
                LaunchIntentSpec(
                    label = "DraStic View",
                    action = ACTION_VIEW_INTENT,
                    targetPackage = pkg,
                    dataUri = shareableUriString,
                    stringExtras = mapOf("GAMEPATH" to pathOrUri),
                    clearTask = true
                )
            )
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA -> {
            val activities = buildList {
                add("org.citra.citra_emu.activities.EmulationActivity")
                sanitizedActivity?.let(::add)
                if (pkg == "org.citra.emu") {
                    add("org.citra.emu.ui.EmulationActivity")
                } else {
                    add("$pkg.activities.EmulationActivity")
                }
            }.distinct()
            val extras = mapOf(
                "SelectedGame" to shareableUriString,
                "GamePath" to pathOrUri
            )
            for (act in activities) {
                list.add(
                    LaunchIntentSpec(
                        label = "3DS Octet-Stream (${act.substringAfterLast('.')})",
                        action = ACTION_VIEW_INTENT,
                        componentPackage = pkg,
                        componentClass = act,
                        dataUri = shareableUriString,
                        mimeType = "application/octet-stream",
                        stringExtras = extras,
                        clearTask = true,
                        grantReadUriPermission = true
                    )
                )
                list.add(
                    LaunchIntentSpec(
                        label = "3DS (${act.substringAfterLast('.')})",
                        action = ACTION_VIEW_INTENT,
                        componentPackage = pkg,
                        componentClass = act,
                        dataUri = shareableUriString,
                        stringExtras = extras,
                        clearTask = true,
                        grantReadUriPermission = true
                    )
                )
                list.add(
                    LaunchIntentSpec(
                        label = "3DS Main (${act.substringAfterLast('.')})",
                        action = ACTION_MAIN_INTENT,
                        componentPackage = pkg,
                        componentClass = act,
                        stringExtras = extras,
                        clearTask = true,
                        grantReadUriPermission = true
                    )
                )
            }
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_M64PLUS -> {
            val act = profile.activityName ?: "paulscode.android.mupen64plusae.SplashActivity"
            list.add(
                LaunchIntentSpec(
                    label = "M64Plus FZ Direct",
                    action = ACTION_VIEW_INTENT,
                    componentPackage = pkg,
                    componentClass = act,
                    dataUri = shareableUriString,
                    stringExtras = mapOf("romPath" to pathOrUri),
                    clearTask = true
                )
            )
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_YABA_SANSHIRO -> {
            val act = profile.activityName ?: "org.uoyabause.android.Yabause"
            list.add(
                LaunchIntentSpec(
                    label = "Yaba Sanshiro Direct",
                    action = ACTION_MAIN_INTENT,
                    componentPackage = pkg,
                    componentClass = act,
                    stringExtras = mapOf("org.uoyabause.android.FileNameEx" to pathOrUri),
                    clearTask = true
                )
            )
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_CEMU -> {
            val act = profile.activityName ?: "info.cemu.cemu.emulation.EmulationActivity"
            list.add(
                LaunchIntentSpec(
                    label = "Cemu Direct",
                    action = ACTION_VIEW_INTENT,
                    componentPackage = pkg,
                    componentClass = act,
                    dataUri = shareableUriString,
                    clearTask = true
                )
            )
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_SWITCH -> {
            if (pkg.contains("kenjinx", ignoreCase = true) || pkg.contains("benjisc", ignoreCase = true)) {
                list.add(
                    LaunchIntentSpec(
                        label = "Kenji-NX LAUNCH_GAME",
                        action = "org.kenjinx.android.LAUNCH_GAME",
                        componentPackage = pkg,
                        componentClass = profile.activityName ?: "$pkg.MainActivity",
                        stringExtras = mapOf("bootPath" to pathOrUri),
                        clearTask = true
                    )
                )
            }
            val activities = listOfNotNull(
                profile.activityName,
                "$pkg.activities.EmulationActivity",
                "org.yuzu.yuzu_emu.activities.EmulationActivity",
                "$pkg.MainActivity"
            ).distinct()
            for (act in activities) {
                list.add(
                    LaunchIntentSpec(
                        label = "Switch NFC (${act.substringAfterLast('.')})",
                        action = ACTION_TECH_DISCOVERED,
                        componentPackage = pkg,
                        componentClass = act,
                        dataUri = shareableUriString,
                        clearTask = true
                    )
                )
                list.add(
                    LaunchIntentSpec(
                        label = "Switch (${act.substringAfterLast('.')})",
                        action = ACTION_VIEW_INTENT,
                        componentPackage = pkg,
                        componentClass = act,
                        dataUri = shareableUriString,
                        clearTask = true
                    )
                )
            }
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_PIZZABOY -> {
            val act = profile.activityName ?: "$pkg.MainActivity"
            list.add(
                LaunchIntentSpec(
                    label = "Pizza Boy Direct",
                    action = ACTION_MAIN_INTENT,
                    componentPackage = pkg,
                    componentClass = act,
                    stringExtras = mapOf("rom_uri" to shareableUriString),
                    clearTask = true
                )
            )
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_VITA3K -> {
            if (vitaTitleId != null) {
                list.add(
                    LaunchIntentSpec(
                        label = "Vita3K Shortcut",
                        action = ACTION_MAIN_INTENT,
                        componentPackage = pkg,
                        componentClass = profile.activityName ?: "org.vita3k.emulator.Emulator",
                        stringArrayExtras = mapOf("AppStartParameters" to arrayOf("-r", vitaTitleId)),
                        attachClipData = false,
                        clearTask = true,
                        clearTop = true,
                        grantReadUriPermission = false
                    )
                )
            }
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_SCUMMVM,
        EmulatorLaunchMeta.STRATEGY_DOSBOX -> {
            addViewFallback()
        }
        EmulatorLaunchMeta.STRATEGY_CUSTOM -> {
            list.add(
                LaunchIntentSpec(
                    label = "Custom Emulator",
                    action = profile.launchAction.ifBlank { ACTION_VIEW_INTENT },
                    targetPackage = if (profile.activityName.isNullOrBlank()) pkg else null,
                    componentPackage = if (!profile.activityName.isNullOrBlank()) pkg else null,
                    componentClass = profile.activityName?.takeIf { it.isNotBlank() },
                    dataUri = if (meta.customUriExtraKey.isNullOrBlank()) shareableUriString else null,
                    stringExtras = if (!meta.customUriExtraKey.isNullOrBlank()) {
                        mapOf(meta.customUriExtraKey to shareableUriString)
                    } else {
                        emptyMap()
                    },
                    clearTask = true
                )
            )
            addViewFallback()
        }
        else -> {
            if (!profile.activityName.isNullOrBlank()) {
                list.add(
                    LaunchIntentSpec(
                        label = "Explicit Activity",
                        action = ACTION_VIEW_INTENT,
                        componentPackage = pkg,
                        componentClass = profile.activityName,
                        dataUri = shareableUriString,
                        clearTask = true
                    )
                )
            }
            addViewFallback()
        }
    }
    return list
}

sealed interface EmulatorLaunchResult {
    data class Launched(
        val emulatorName: String,
        val packageName: String,
        val launchedDisplayId: Int? = null
    ) : EmulatorLaunchResult
    data class OpenedAppFallback(
        val emulatorName: String,
        val packageName: String,
        val tipMessage: String
    ) : EmulatorLaunchResult
    data class NotInstalled(val consoleName: String, val suggestedEmulators: List<String>) : EmulatorLaunchResult
    data class Failed(
        val message: String,
        val emulatorName: String? = null,
        val packageName: String? = null,
        val technicalDetail: String? = null,
        val canOpenAppDirectly: Boolean = false
    ) : EmulatorLaunchResult
}

/**
 * Resolves installed emulator profiles from Room and dispatches verified, multi-candidate
 * platform-specific launch intents via the foreground Activity with SAF & FileProvider read grants
 * and detailed failure diagnostics.
 */
class EmulatorLauncher(
    private val context: Context,
    private val emulatorProfileDao: EmulatorProfileDao,
    private val consoleCatalog: BuiltInConsoleCatalog,
    private val shizukuController: ShizukuController? = null,
    private val preferencesDataSource: LauncherPreferencesDataSource? = null,
    private val externalAppOnSecondaryProvider: () -> String? = { null },
    private val secondaryDisplayIdProvider: () -> Int? = { null },
    private val telemetryHub: DeveloperTelemetryHub? = null
) {
    private val packageManager = context.packageManager
    private val installedPackageCache = ConcurrentHashMap<String, Boolean>()
    private val hostPauseEpoch = AtomicInteger(0)
    private val lastRomByPackage = ConcurrentHashMap<String, String>()

    /**
     * Kills the cached (backgrounded) process of [packageName] so the next ROM intent cold-starts the
     * emulator instead of being swallowed by a stale activity / native core. Only works while the
     * emulator is not in the foreground, which is always the case when launching from the launcher.
     */
    private suspend fun recycleEmulatorProcessIfNeeded(packageName: String, nextRom: String) {
        val previous = lastRomByPackage[packageName]
        if (!EmulatorProcessRecyclePolicy.shouldRecycle(packageName, context.packageName, previous, nextRom)) return
        val killed = withContext(Dispatchers.IO) {
            runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                am?.killBackgroundProcesses(packageName)
                am != null
            }.onFailure { Log.w(TAG, "Unable to recycle $packageName before launch", it) }
                .getOrDefault(false)
        }
        if (killed) delay(EmulatorProcessRecyclePolicy.SETTLE_DELAY_MS)
    }

    @Volatile
    var isLaunchHandoffInFlight: Boolean = false
        private set

    @Volatile
    private var foregroundActivityStarter: ((Intent, android.os.Bundle?) -> Unit)? = null

    @Volatile
    private var hostResumedChecker: () -> Boolean = { false }

    fun setForegroundActivityStarter(starter: ((Intent, android.os.Bundle?) -> Unit)?) {
        foregroundActivityStarter = starter
    }

    fun setHostResumedChecker(checker: () -> Boolean) {
        hostResumedChecker = checker
    }

    fun notifyHostActivityPaused() {
        hostPauseEpoch.incrementAndGet()
    }

    fun invalidateInstalledPackageCache() {
        installedPackageCache.clear()
    }

    fun isPackageInstalled(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return installedPackageCache.computeIfAbsent(packageName) { pkg ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
        }
    }

    fun getInstalledPackages(candidatePackages: Collection<String>): Set<String> =
        candidatePackages.distinct().filterTo(HashSet()) { isPackageInstalled(it) }

    fun canOpenAppDirectly(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return runCatching { packageManager.getLaunchIntentForPackage(packageName) != null }
            .getOrDefault(false)
    }

    fun openEmulatorAppDirectly(packageName: String, targetDisplayId: Int? = null): Boolean {
        lastRomByPackage.remove(packageName)
        val openAppIntent = runCatching {
            packageManager.getLaunchIntentForPackage(packageName)
        }.getOrNull()?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return runCatching {
            dispatchIntent(openAppIntent, targetDisplayId)
            true
        }.getOrDefault(false)
    }

    fun resolveInstalledRetroArchPackage(): String? =
        EmulatorPresetCatalog.RETROARCH_PACKAGES.firstOrNull { isPackageInstalled(it) }

    fun isProfileInstalled(profile: EmulatorProfile): Boolean =
        if (EmulatorPresetCatalog.isRetroArchProfile(profile)) {
            resolveInstalledRetroArchPackage() != null
        } else {
            isPackageInstalled(profile.packageName)
        }

    private fun bindEffectivePackage(profile: EmulatorProfile): EmulatorProfile {
        if (!EmulatorPresetCatalog.isRetroArchProfile(profile)) return profile
        val liveRa = resolveInstalledRetroArchPackage() ?: return profile
        return if (profile.packageName == liveRa) profile else profile.copy(packageName = liveRa)
    }

    suspend fun resolveEffectiveProfileForGame(game: GameItem): Pair<EmulatorProfile?, Boolean> {
        val profiles = emulatorProfileDao.getByConsole(game.consoleId.lowercase()).map { it.toModel() }
        if (profiles.isEmpty()) return null to false
        val overrideProfile = game.overrideEmulatorProfileId?.let { id ->
            profiles.firstOrNull { it.id == id }
        }
        val preferred = overrideProfile ?: profiles.firstOrNull { it.isDefault } ?: profiles.first()
        if (isProfileInstalled(preferred)) return bindEffectivePackage(preferred) to true
        val installedFallback = profiles.firstOrNull { isProfileInstalled(it) }
        return if (installedFallback != null) {
            bindEffectivePackage(installedFallback) to true
        } else {
            preferred to false
        }
    }

    suspend fun resolveActiveProfile(consoleId: String): Pair<EmulatorProfile?, Boolean> {
        val profiles = emulatorProfileDao.getByConsole(consoleId.lowercase()).map { it.toModel() }
        if (profiles.isEmpty()) return null to false
        val preferred = profiles.firstOrNull { it.isDefault } ?: profiles.first()
        if (isProfileInstalled(preferred)) return bindEffectivePackage(preferred) to true
        val installedFallback = profiles.firstOrNull { isProfileInstalled(it) }
        return if (installedFallback != null) {
            bindEffectivePackage(installedFallback) to true
        } else {
            preferred to false
        }
    }

    /**
     * Brings an already-running emulator task straight back to the foreground without
     * force-stopping it or re-sending a ROM intent that might reset unsaved progress.
     */
    suspend fun resumeRunningSession(
        packageName: String,
        displayName: String,
        targetDisplayId: Int? = null
    ): EmulatorLaunchResult {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        } ?: return EmulatorLaunchResult.Failed(
            message = "Couldn't resume $displayName.",
            emulatorName = displayName,
            packageName = packageName,
            technicalDetail = "getLaunchIntentForPackage returned null for $packageName"
        )
        isLaunchHandoffInFlight = true
        return try {
            val result = withContext(Dispatchers.Main.immediate) {
                runCatching { dispatchIntent(launchIntent, targetDisplayId) }
            }
            if (result.isSuccess) {
                EmulatorLaunchResult.Launched(
                    emulatorName = displayName,
                    packageName = packageName,
                    launchedDisplayId = result.getOrNull()
                )
            } else {
                EmulatorLaunchResult.Failed(
                    message = "Couldn't resume $displayName.",
                    emulatorName = displayName,
                    packageName = packageName,
                    technicalDetail = result.exceptionOrNull()?.message
                )
            }
        } finally {
            isLaunchHandoffInFlight = false
        }
    }

    suspend fun launchGame(
        game: GameItem,
        overrideRomUri: String? = null,
        targetDisplayId: Int? = null,
        skipProcessRecycle: Boolean = false
    ): EmulatorLaunchResult {
        if (com.kvn92.androidfrontend.data.model.StressTestSafetyGuard.shouldBlock("emulator_launch:${game.displayTitle}")) {
            return EmulatorLaunchResult.Failed(
                message = "Launch blocked by Stress Test safety lock.",
                technicalDetail = "StressTestSafetyGuard.isActive=true"
            )
        }
        if (game.isStorageOffline) {
            return EmulatorLaunchResult.Failed(
                message = "${game.displayTitle} is stored on your SD card. Insert the SD card to play.",
                technicalDetail = "Storage source offline (${game.romUri ?: "no URI"})"
            )
        }

        val romUriString = overrideRomUri?.takeIf { it.isNotBlank() } ?: game.romUri
        if (romUriString.isNullOrBlank()) {
            return EmulatorLaunchResult.Failed(
                message = "No ROM file path is linked to ${game.displayTitle}.",
                technicalDetail = "game.romUri is null or blank"
            )
        }

        // Refresh installed check for this console so newly installed emulators are never missed.
        val consoleName = consoleCatalog.getSpecById(game.consoleId)?.info?.name
            ?: game.consoleId.uppercase()
        val profiles = emulatorProfileDao.getByConsole(game.consoleId.lowercase()).map { it.toModel() }

        val installedOverride = game.overrideEmulatorProfileId?.let { overrideId ->
            profiles.firstOrNull { it.id == overrideId && isProfileInstalled(it) }
        }
        val coreOverride = game.overrideRetroArchCore?.takeIf { it.isNotBlank() }
        val baseProfile = installedOverride
            ?: profiles.firstOrNull { it.isDefault && isProfileInstalled(it) }
            ?: profiles.firstOrNull { isProfileInstalled(it) }

        val rawInstalledProfile = if (coreOverride != null && baseProfile != null) {
            val baseMeta = EmulatorLaunchMeta.fromJson(baseProfile.extraArgsJson)
            if (baseMeta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH) {
                baseProfile
            } else {
                profiles.firstOrNull {
                    EmulatorLaunchMeta.fromJson(it.extraArgsJson).strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH &&
                        isProfileInstalled(it)
                } ?: baseProfile
            }
        } else {
            baseProfile
        }

        if (rawInstalledProfile == null) {
            val suggestions = profiles.map { it.displayName }.distinct().take(3)
                .ifEmpty { listOf("RetroArch 64") }
            return EmulatorLaunchResult.NotInstalled(
                consoleName = consoleName,
                suggestedEmulators = suggestions
            )
        }

        val installedProfile = bindEffectivePackage(rawInstalledProfile)
        val rawMeta = EmulatorLaunchMeta.fromJson(installedProfile.extraArgsJson)
        val meta = if (coreOverride != null && rawMeta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH) {
            rawMeta.copy(retroArchCore = coreOverride)
        } else {
            rawMeta
        }
        val launchLabel = if (coreOverride != null && meta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH) {
            "${installedProfile.displayName.substringBefore(" (")} ($coreOverride)"
        } else if (meta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH && !installedProfile.displayName.contains("RetroArch", ignoreCase = true)) {
            "${installedProfile.displayName} (RetroArch)"
        } else {
            installedProfile.displayName
        }

        val resolved = resolveLaunchUri(romUriString).getOrElse { err ->
            return EmulatorLaunchResult.Failed(
                message = err.message ?: "The ROM file for ${game.displayTitle} could not be accessed.",
                emulatorName = launchLabel,
                packageName = installedProfile.packageName,
                technicalDetail = "${err.javaClass.simpleName}: ${err.message}\nURI: $romUriString",
                canOpenAppDirectly = canOpenAppDirectly(installedProfile.packageName)
            )
        }

        val candidates = buildCandidateIntents(
            profile = installedProfile,
            meta = meta,
            shareableUri = resolved.shareableUri,
            rawFilePath = resolved.rawFilePath,
            romUriString = romUriString,
            title = game.displayTitle
        )

        val attemptDiagnostics = mutableListOf<String>()
        val secondaryDisplayId = secondaryDisplayIdProvider()
        val targetOnBottomScreen = targetDisplayId != null &&
            secondaryDisplayId != null &&
            targetDisplayId == secondaryDisplayId
        val prefs = preferencesDataSource?.let { ds ->
            runCatching { ds.preferencesFlow.first() }.getOrNull()
        } ?: LauncherPreferences()

        isLaunchHandoffInFlight = true
        try {
            shizukuController?.cancelPendingReturnAutoClose(notifyUser = false)
            val shizuku = shizukuController
            if (shizuku != null) {
                // Android 12+ Game Mode Performance profile boost (no-op if disabled or API < 31).
                shizuku.applyGameModePerformanceIfEnabled(installedProfile.packageName)
            }

            if (!skipProcessRecycle) {
                recycleEmulatorProcessIfNeeded(installedProfile.packageName, romUriString)
            }

            for ((candidateLabel, intent) in candidates) {
                val targetPackage = intent.component?.packageName
                    ?: intent.`package`
                    ?: installedProfile.packageName

                // Pre-verify explicit component exportability so we skip unexported activities cleanly.
                val resolveFailure = checkIntentResolvable(intent)
                if (resolveFailure != null) {
                    attemptDiagnostics.add("$candidateLabel: $resolveFailure")
                    continue
                }

                grantUriSafely(targetPackage, resolved.shareableUri)
                val pauseBefore = hostPauseEpoch.get()
                val wasHostResumedBeforeDispatch = hostResumedChecker()

                val launchedViaShizukuDisplay = if (targetDisplayId != null && shizuku != null) {
                    shizuku.startActivityOnDisplayIfEnabled(intent, targetDisplayId)
                } else {
                    false
                }

                val launchAttempt: Result<Int?> = if (launchedViaShizukuDisplay) {
                    Result.success(targetDisplayId)
                } else {
                    withContext(Dispatchers.Main.immediate) {
                        runCatching { dispatchIntent(intent, targetDisplayId) }
                    }
                }
                if (launchAttempt.isSuccess) {
                    val dispatchedDisplayId = launchAttempt.getOrNull()
                    if (!launchedViaShizukuDisplay &&
                        meta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH &&
                        wasHostResumedBeforeDispatch
                    ) {
                        var waitedNoPauseMs = 0
                        while (waitedNoPauseMs < 360 && hostPauseEpoch.get() == pauseBefore) {
                            delay(40L)
                            waitedNoPauseMs += 40
                        }
                        if (hostPauseEpoch.get() > pauseBefore) {
                            var waitedBounceMs = 0
                            while (waitedBounceMs < 800 && !hostResumedChecker()) {
                                delay(40L)
                                waitedBounceMs += 40
                            }
                        }
                        if (RetroArchLaunchRetryPolicy.shouldRetryAfterWarmExit(
                                strategy = meta.strategy,
                                wasHostResumedBeforeDispatch = wasHostResumedBeforeDispatch,
                                pauseCountBefore = pauseBefore,
                                pauseCountAfter = hostPauseEpoch.get(),
                                isHostResumedAfterSettle = hostResumedChecker()
                            )
                        ) {
                            delay(160L)
                            if (hostResumedChecker()) {
                                grantUriSafely(targetPackage, resolved.shareableUri)
                                val retryIntent = Intent(intent)
                                withContext(Dispatchers.Main.immediate) {
                                    runCatching { dispatchIntent(retryIntent, targetDisplayId) }
                                }
                            }
                        }
                    }
                    lastRomByPackage[installedProfile.packageName] = romUriString
                    if (targetPackage != installedProfile.packageName) {
                        lastRomByPackage[targetPackage] = romUriString
                    }
                    shizuku?.recordTrackedEmulatorLaunch(
                        packageName = targetPackage,
                        displayName = launchLabel,
                        gameTitle = game.displayTitle,
                        consoleId = game.consoleId,
                        romKey = romUriString,
                        launchedDisplayId = dispatchedDisplayId,
                        launchedOnBottomScreen = targetOnBottomScreen,
                        gameId = game.id
                    )
                    telemetryHub?.traceLaunchIntent(
                        kind = "EMULATOR_ROM",
                        targetTitle = "${game.displayTitle} [$launchLabel]",
                        packageName = targetPackage,
                        action = intent.action,
                        component = intent.component?.flattenToShortString(),
                        uriScheme = intent.data?.scheme ?: resolved.shareableUri.scheme,
                        uriSummary = intent.dataString ?: resolved.rawFilePath ?: romUriString,
                        flagsHex = "0x${Integer.toHexString(intent.flags)}",
                        extrasKeys = intent.extras?.keySet()?.toList().orEmpty(),
                        targetDisplayId = dispatchedDisplayId ?: targetDisplayId,
                        launchPath = if (launchedViaShizukuDisplay) "Shizuku:$candidateLabel" else "Activity:$candidateLabel",
                        succeeded = true
                    )
                    return EmulatorLaunchResult.Launched(
                        emulatorName = launchLabel,
                        packageName = targetPackage,
                        launchedDisplayId = dispatchedDisplayId
                    )
                } else {
                    val err = launchAttempt.exceptionOrNull()
                    val detail = "${err?.javaClass?.simpleName ?: "Error"}: ${err?.message ?: "Rejected by Android"}"
                    Log.w(TAG, "Candidate '$candidateLabel' failed for $launchLabel: $detail")
                    telemetryHub?.traceLaunchIntent(
                        kind = "EMULATOR_ROM",
                        targetTitle = "${game.displayTitle} [$launchLabel]",
                        packageName = targetPackage,
                        action = intent.action,
                        component = intent.component?.flattenToShortString(),
                        uriScheme = intent.data?.scheme ?: resolved.shareableUri.scheme,
                        uriSummary = intent.dataString ?: resolved.rawFilePath ?: romUriString,
                        flagsHex = "0x${Integer.toHexString(intent.flags)}",
                        extrasKeys = intent.extras?.keySet()?.toList().orEmpty(),
                        targetDisplayId = targetDisplayId,
                        launchPath = if (launchedViaShizukuDisplay) "Shizuku:$candidateLabel" else "Activity:$candidateLabel",
                        succeeded = false,
                        errorDetail = detail
                    )
                    attemptDiagnostics.add("$candidateLabel: $detail")
                }
            }
        } finally {
            isLaunchHandoffInFlight = false
        }

        val friendlyReason = buildFriendlyFailureMessage(
            launchLabel = launchLabel,
            strategy = meta.strategy,
            rawFilePath = resolved.rawFilePath,
            diagnostics = attemptDiagnostics
        )
        val technicalDetail = buildString {
            append("Emulator: ").append(launchLabel).append(" (").append(installedProfile.packageName).append(")\n")
            append("Strategy: ").append(meta.strategy)
            if (!meta.retroArchCore.isNullOrBlank()) {
                append(" • Core: ").append(meta.retroArchCore)
            }
            append("\nROM: ").append(resolved.rawFilePath ?: romUriString)
            if (attemptDiagnostics.isNotEmpty()) {
                append("\nAttempts:\n")
                attemptDiagnostics.take(4).forEach { line ->
                    append("• ").append(line).append('\n')
                }
            }
        }.trimEnd()

        return EmulatorLaunchResult.Failed(
            message = friendlyReason,
            emulatorName = launchLabel,
            packageName = installedProfile.packageName,
            technicalDetail = technicalDetail,
            canOpenAppDirectly = canOpenAppDirectly(installedProfile.packageName)
        )
    }

    fun resolveEffectiveEmulatorLabel(
        game: GameItem,
        profiles: List<EmulatorProfile>
    ): String? {
        val consoleProfiles = profiles.filter { it.consoleId == game.consoleId.lowercase() }
        if (consoleProfiles.isEmpty()) return null
        val chosen = game.overrideEmulatorProfileId?.let { id -> consoleProfiles.firstOrNull { it.id == id } }
            ?: consoleProfiles.firstOrNull { it.isDefault }
            ?: consoleProfiles.first()
        val coreOverride = game.overrideRetroArchCore?.takeIf { it.isNotBlank() }
        return if (coreOverride != null) {
            val baseName = if (EmulatorLaunchMeta.fromJson(chosen.extraArgsJson).strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH) {
                chosen.displayName.substringBefore(" (")
            } else {
                "RetroArch"
            }
            "$baseName ($coreOverride)"
        } else {
            chosen.displayName
        }
    }

    private data class ResolvedRomLaunchTarget(
        val shareableUri: Uri,
        val rawFilePath: String?
    )

    private fun resolveLaunchUri(romUriString: String): Result<ResolvedRomLaunchTarget> = runCatching {
        if (StorageUriUtils.isFileUri(romUriString)) {
            val file = StorageUriUtils.fileFromUriString(romUriString)
                ?: error("Could not resolve local ROM path.")
            if (!file.exists()) {
                error("ROM file could not be found at ${file.name}. Re-scan your ROM folder.")
            }
            val contentUri = runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }.getOrElse { err ->
                Log.w(TAG, "FileProvider could not wrap ${file.absolutePath}; falling back to file URI", err)
                Uri.fromFile(file)
            }
            ResolvedRomLaunchTarget(
                shareableUri = contentUri,
                rawFilePath = file.absolutePath
            )
        } else {
            val parsedUri = Uri.parse(romUriString)
            val decodedDirectFile = StorageUriUtils.resolveDirectFileFromSafDocumentUri(romUriString)
            ResolvedRomLaunchTarget(
                shareableUri = parsedUri,
                rawFilePath = decodedDirectFile?.absolutePath
            )
        }
    }

    private fun dispatchIntent(intent: Intent, targetDisplayId: Int? = null): Int? {
        val optionsBundle = if (targetDisplayId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                android.app.ActivityOptions.makeBasic().apply {
                    launchDisplayId = targetDisplayId
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        setLaunchBounds(null)
                    }
                }.toBundle()
            }.getOrNull()
        } else {
            null
        }
        val starter = foregroundActivityStarter
        if (starter != null) {
            if (optionsBundle != null) {
                val secondaryAttempt = runCatching { starter(intent, optionsBundle) }
                if (secondaryAttempt.isSuccess) return targetDisplayId
                Log.w(TAG, "Secondary display launch rejected (display=$targetDisplayId); falling back", secondaryAttempt.exceptionOrNull())
            }
            starter(intent, null)
            return null
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (optionsBundle != null) {
                val secondaryAttempt = runCatching { context.startActivity(intent, optionsBundle) }
                if (secondaryAttempt.isSuccess) return targetDisplayId
                Log.w(TAG, "Secondary display launch rejected (display=$targetDisplayId); falling back", secondaryAttempt.exceptionOrNull())
            }
            context.startActivity(intent)
            return null
        }
    }

    private fun checkIntentResolvable(intent: Intent): String? {
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.resolveActivity(intent, 0)
            }
        }.getOrNull() ?: return "No matching exported activity found"

        val info = resolved.activityInfo ?: return "Target activity metadata missing"
        if (!info.exported) {
            return "Activity ${info.name.substringAfterLast('.')} is not exported"
        }
        return null
    }

    private fun buildFriendlyFailureMessage(
        launchLabel: String,
        strategy: String,
        rawFilePath: String?,
        diagnostics: List<String>
    ): String {
        val combined = diagnostics.joinToString(" | ").lowercase()
        return when {
            strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH && rawFilePath.isNullOrBlank() ->
                "$launchLabel needs a direct file path to boot this ROM. Grant All Files Access in Settings and re-scan your ROM folder."
            "not exported" in combined || "securityexception" in combined ->
                "$launchLabel blocked external direct launching on this build. Open the emulator directly or switch to another emulator."
            "no matching" in combined || "activitynotfound" in combined ->
                "$launchLabel did not expose a direct ROM launch activity on this version. Try opening it directly or choosing another emulator."
            else ->
                "$launchLabel could not launch this ROM directly. Check that the emulator and core are set up, or open the app directly."
        }
    }

    private fun readSmallTextFromUri(romUriString: String, maxBytes: Int): String? = runCatching {
        val stream = if (StorageUriUtils.isFileUri(romUriString)) {
            StorageUriUtils.fileFromUriString(romUriString)?.inputStream()
        } else {
            context.contentResolver.openInputStream(Uri.parse(romUriString))
        } ?: return@runCatching null

        stream.use { input ->
            val buffer = ByteArray(maxBytes)
            var total = 0
            while (total < maxBytes) {
                val read = input.read(buffer, total, maxBytes - total)
                if (read <= 0) break
                total += read
            }
            if (total == 0) null else String(buffer, 0, total, Charsets.UTF_8)
        }
    }.getOrNull()

    private fun buildCandidateIntents(
        profile: EmulatorProfile,
        meta: EmulatorLaunchMeta,
        shareableUri: Uri,
        rawFilePath: String?,
        romUriString: String,
        title: String
    ): List<Pair<String, Intent>> {
        val clip = runCatching {
            ClipData.newUri(context.contentResolver, title, shareableUri)
        }.getOrNull()
        val uriString = shareableUri.toString()
        val configExists = if (meta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH) {
            File("/storage/emulated/0/Android/data/${profile.packageName}/files/retroarch.cfg").exists()
        } else {
            false
        }
        val pcSpec = if (meta.strategy == EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT) {
            readSmallTextFromUri(romUriString, maxBytes = 8192)
                ?.let(ShortcutRomParser::parsePcShortcut)
        } else {
            null
        }
        val vitaTitleId = if (meta.strategy == EmulatorLaunchMeta.STRATEGY_VITA3K &&
            (romUriString.lowercase().endsWith(".psvita") ||
                shareableUri.lastPathSegment?.lowercase()?.endsWith(".psvita") == true)
        ) {
            readSmallTextFromUri(romUriString, maxBytes = 4096)
                ?.let(ShortcutRomParser::parseVitaTitleId)
        } else {
            null
        }

        if (meta.strategy == EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT) {
            val targetPackage = pcSpec?.packageName
                ?.takeIf { isPackageInstalled(it) }
                ?: profile.packageName
            val baseIntent = packageManager.getLaunchIntentForPackage(targetPackage)
                ?: Intent(Intent.ACTION_VIEW).apply { setPackage(targetPackage) }
            return listOf(
                "PC Shortcut" to baseIntent.apply {
                    pcSpec?.shortcutName?.let { putExtra("shortcut_name", it) }
                    pcSpec?.containerId?.let { putExtra("container_id", it) }
                    pcSpec?.steamAppId?.let { putExtra("steam_app_id", it) }
                    pcSpec?.targetPath?.let { putExtra("target_path", it) }
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            )
        }

        val specs = buildCandidateIntentSpecs(
            profile = profile,
            meta = meta,
            shareableUriString = uriString,
            rawFilePath = rawFilePath,
            retroArchConfigExists = configExists,
            vitaTitleId = vitaTitleId
        )
        return specs.map { spec ->
            spec.label to Intent(spec.action).apply {
                if (spec.componentPackage != null && spec.componentClass != null) {
                    component = ComponentName(spec.componentPackage, spec.componentClass)
                } else if (spec.targetPackage != null) {
                    setPackage(spec.targetPackage)
                }
                if (spec.dataUri != null && spec.mimeType != null) {
                    setDataAndType(Uri.parse(spec.dataUri), spec.mimeType)
                } else if (spec.dataUri != null) {
                    data = Uri.parse(spec.dataUri)
                }
                spec.stringExtras.forEach { (k, v) -> putExtra(k, v) }
                spec.booleanExtras.forEach { (k, v) -> putExtra(k, v) }
                spec.stringArrayExtras.forEach { (k, v) -> putExtra(k, v) }
                if (spec.attachClipData) {
                    clipData = clip
                }
                var flags = Intent.FLAG_ACTIVITY_NEW_TASK
                if (spec.clearTask) flags = flags or Intent.FLAG_ACTIVITY_CLEAR_TASK
                if (spec.clearTop) flags = flags or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (spec.grantReadUriPermission) flags = flags or Intent.FLAG_GRANT_READ_URI_PERMISSION
                addFlags(flags)
            }
        }
    }

    private fun grantUriSafely(packageName: String, uri: Uri) {
        runCatching {
            context.grantUriPermission(
                packageName,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    companion object {
        private const val TAG = "EmulatorLauncher"
    }
}
