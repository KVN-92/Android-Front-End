package com.kvn92.androidfrontend.core.system

import android.app.ActivityManager
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.SuspendedGameSession
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure Kotlin decision rules for emulator suspend/resume vs. clean cartridge-swap switching.
 */
object EmulatorSessionSwitchPolicy {
    fun shouldResumeSuspendedSession(
        suspended: SuspendedGameSession?,
        gameId: String,
        targetRomUri: String,
        targetPackageName: String,
        targetRetroArchCore: String?
    ): Boolean {
        if (suspended == null) return false
        return suspended.gameId == gameId &&
            suspended.romUri == targetRomUri &&
            suspended.emulatorPackageName == targetPackageName &&
            suspended.retroArchCore.orEmpty() == targetRetroArchCore.orEmpty()
    }

    fun packagesToCloseBeforeFreshLaunch(
        trackedOpenPackages: Set<String>,
        targetPackageName: String,
        ownPackageName: String
    ): Set<String> = (trackedOpenPackages + targetPackageName)
        .filterTo(LinkedHashSet()) { it.isNotBlank() && it != ownPackageName }

    fun computeFreshLaunchIntentFlags(
        strategy: String,
        hadPreviousOpenSessionForTarget: Boolean
    ): Int {
        val base = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        return if (strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH) {
            // Never set CLEAR_TASK for RetroActivityFuture: NativeActivity recreation inside
            // a dirty Linux PID corrupts libretro C globals instead of calling System.exit(0).
            base
        } else if (hadPreviousOpenSessionForTarget) {
            base or Intent.FLAG_ACTIVITY_CLEAR_TASK
        } else {
            base
        }
    }

    fun computeResumeIntentFlags(): Int =
        Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_GRANT_READ_URI_PERMISSION

    fun shouldFollowThroughWarmRetroArchExit(
        strategy: String,
        isResume: Boolean,
        pauseCountBefore: Int,
        pauseCountAfter: Int,
        isHostStillInForeground: Boolean
    ): Boolean = strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH &&
        !isResume &&
        pauseCountBefore == pauseCountAfter &&
        isHostStillInForeground

    fun canResumeOnSecondHomePress(
        suspended: SuspendedGameSession?,
        nowEpochMs: Long,
        minDebounceMs: Long = 400L
    ): Boolean = suspended != null && (nowEpochMs - suspended.suspendedAtEpochMs) >= minDebounceMs
}

sealed interface EmulatorLaunchResult {
    data class Launched(
        val emulatorName: String,
        val packageName: String,
        val romUri: String? = null,
        val retroArchCore: String? = null,
        val wasResumed: Boolean = false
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
    private val consoleCatalog: BuiltInConsoleCatalog
) {
    private val packageManager = context.packageManager
    private val installedPackageCache = ConcurrentHashMap<String, Boolean>()
    private val hostPauseEpoch = AtomicInteger(0)

    @Volatile
    private var foregroundActivityStarter: ((Intent) -> Unit)? = null

    @Volatile
    private var hostForegroundChecker: () -> Boolean = { false }

    fun setForegroundActivityStarter(starter: ((Intent) -> Unit)?) {
        foregroundActivityStarter = starter
    }

    fun setHostForegroundChecker(checker: () -> Boolean) {
        hostForegroundChecker = checker
    }

    fun notifyHostActivityPaused() {
        hostPauseEpoch.incrementAndGet()
    }

    fun closeEmulatorPackages(packages: Collection<String>) {
        if (packages.isEmpty()) return
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val ownPackage = context.packageName
        packages.forEach { pkg ->
            if (pkg.isNotBlank() && pkg != ownPackage) {
                runCatching { am.killBackgroundProcesses(pkg) }
                    .onFailure { err ->
                        Log.w(TAG, "Failed to close background emulator $pkg: ${err.message}")
                    }
            }
        }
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

    fun openEmulatorAppDirectly(packageName: String): Boolean {
        val openAppIntent = runCatching {
            packageManager.getLaunchIntentForPackage(packageName)
        }.getOrNull()?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return runCatching {
            dispatchIntent(openAppIntent)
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

    suspend fun launchGame(
        game: GameItem,
        overrideRomUri: String? = null,
        suspendedSession: SuspendedGameSession? = null,
        trackedOpenPackages: Set<String> = emptySet()
    ): EmulatorLaunchResult {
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
        val effectiveCore = meta.retroArchCore
            ?.takeIf { it.isNotBlank() && meta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH }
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

        val isResume = EmulatorSessionSwitchPolicy.shouldResumeSuspendedSession(
            suspended = suspendedSession,
            gameId = game.id,
            targetRomUri = romUriString,
            targetPackageName = installedProfile.packageName,
            targetRetroArchCore = effectiveCore
        )

        if (isResume && meta.strategy != EmulatorLaunchMeta.STRATEGY_RETROARCH) {
            val resumeTaskIntent = runCatching {
                packageManager.getLaunchIntentForPackage(installedProfile.packageName)
            }.getOrNull()?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            if (resumeTaskIntent != null) {
                val resumed = withContext(Dispatchers.Main.immediate) {
                    runCatching { dispatchIntent(resumeTaskIntent) }
                }
                if (resumed.isSuccess) {
                    return EmulatorLaunchResult.Launched(
                        emulatorName = launchLabel,
                        packageName = installedProfile.packageName,
                        romUri = romUriString,
                        retroArchCore = effectiveCore,
                        wasResumed = true
                    )
                }
            }
        }

        val hadPreviousOpenSessionForTarget =
            installedProfile.packageName in trackedOpenPackages ||
                suspendedSession?.emulatorPackageName == installedProfile.packageName

        if (!isResume) {
            val toClose = EmulatorSessionSwitchPolicy.packagesToCloseBeforeFreshLaunch(
                trackedOpenPackages = trackedOpenPackages,
                targetPackageName = installedProfile.packageName,
                ownPackageName = context.packageName
            )
            closeEmulatorPackages(toClose)
            if (hadPreviousOpenSessionForTarget) {
                delay(140L)
            }
        }

        val intentFlags = if (isResume) {
            EmulatorSessionSwitchPolicy.computeResumeIntentFlags()
        } else {
            EmulatorSessionSwitchPolicy.computeFreshLaunchIntentFlags(
                strategy = meta.strategy,
                hadPreviousOpenSessionForTarget = hadPreviousOpenSessionForTarget
            )
        }

        val candidates = buildCandidateIntents(
            profile = installedProfile,
            meta = meta,
            shareableUri = resolved.shareableUri,
            rawFilePath = resolved.rawFilePath,
            romUriString = romUriString,
            title = game.displayTitle,
            intentFlags = intentFlags
        )

        val attemptDiagnostics = mutableListOf<String>()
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
            val launchAttempt = withContext(Dispatchers.Main.immediate) {
                runCatching { dispatchIntent(intent) }
            }
            if (launchAttempt.isSuccess) {
                if (meta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH && !isResume && hostForegroundChecker()) {
                    var waitedMs = 0
                    while (waitedMs < 500 && hostPauseEpoch.get() == pauseBefore && hostForegroundChecker()) {
                        delay(50L)
                        waitedMs += 50
                    }
                    if (EmulatorSessionSwitchPolicy.shouldFollowThroughWarmRetroArchExit(
                            strategy = meta.strategy,
                            isResume = isResume,
                            pauseCountBefore = pauseBefore,
                            pauseCountAfter = hostPauseEpoch.get(),
                            isHostStillInForeground = hostForegroundChecker()
                        )
                    ) {
                        withContext(Dispatchers.Main.immediate) {
                            runCatching { dispatchIntent(intent) }
                        }
                    }
                }
                return EmulatorLaunchResult.Launched(
                    emulatorName = launchLabel,
                    packageName = targetPackage,
                    romUri = romUriString,
                    retroArchCore = effectiveCore,
                    wasResumed = isResume
                )
            } else {
                val err = launchAttempt.exceptionOrNull()
                val detail = "${err?.javaClass?.simpleName ?: "Error"}: ${err?.message ?: "Rejected by Android"}"
                Log.w(TAG, "Candidate '$candidateLabel' failed for $launchLabel: $detail")
                attemptDiagnostics.add("$candidateLabel: $detail")
            }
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

    private fun dispatchIntent(intent: Intent) {
        val starter = foregroundActivityStarter
        if (starter != null) {
            starter(intent)
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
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
        title: String,
        intentFlags: Int = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
    ): List<Pair<String, Intent>> {
        val clip = runCatching {
            ClipData.newUri(context.contentResolver, title, shareableUri)
        }.getOrNull()
        val baseFlags = intentFlags
        val pkg = profile.packageName
        val uriString = shareableUri.toString()
        val pathOrUri = rawFilePath ?: uriString
        val list = mutableListOf<Pair<String, Intent>>()

        fun addViewFallback() {
            list.add(
                "ACTION_VIEW ($pkg)" to Intent(Intent.ACTION_VIEW).apply {
                    data = shareableUri
                    setPackage(pkg)
                    clipData = clip
                    addFlags(baseFlags)
                }
            )
            list.add(
                "ACTION_VIEW */* ($pkg)" to Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(shareableUri, "*/*")
                    setPackage(pkg)
                    clipData = clip
                    addFlags(baseFlags)
                }
            )
        }

        when (meta.strategy) {
            EmulatorLaunchMeta.STRATEGY_RETROARCH -> {
                val activity = profile.activityName ?: "com.retroarch.browser.retroactivity.RetroActivityFuture"
                val configFile = "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg"
                val corePath = meta.retroArchCore?.takeIf { it.isNotBlank() }?.let { core ->
                    "/data/user/0/$pkg/cores/${core}_libretro_android.so"
                }
                list.add(
                    "RetroArch Direct" to Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(pkg, activity)
                        putExtra("ROM", pathOrUri)
                        if (corePath != null) putExtra("LIBRETRO", corePath)
                        if (File(configFile).exists()) putExtra("CONFIGFILE", configFile)
                        putExtra("IME", "com.android.inputmethod.latin/.LatinIME")
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                list.add(
                    "RetroArch Minimal" to Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(pkg, activity)
                        putExtra("ROM", pathOrUri)
                        if (corePath != null) putExtra("LIBRETRO", corePath)
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_DOLPHIN -> {
                val activities = listOfNotNull(
                    profile.activityName,
                    "org.dolphinemu.dolphinemu.ui.main.EmulationActivity",
                    "org.dolphinemu.dolphinemu.ui.main.MainActivity"
                ).distinct()
                for (act in activities) {
                    list.add(
                        "Dolphin (${act.substringAfterLast('.')})" to Intent(Intent.ACTION_MAIN).apply {
                            component = ComponentName(pkg, act)
                            putExtra("AutoStartFile", uriString)
                            clipData = clip
                            addFlags(baseFlags)
                        }
                    )
                    if (!rawFilePath.isNullOrBlank() && rawFilePath != uriString) {
                        list.add(
                            "Dolphin Path (${act.substringAfterLast('.')})" to Intent(Intent.ACTION_MAIN).apply {
                                component = ComponentName(pkg, act)
                                putExtra("AutoStartFile", rawFilePath)
                                clipData = clip
                                addFlags(baseFlags)
                            }
                        )
                    }
                }
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_DUCKSTATION -> {
                val act = profile.activityName ?: "com.github.stenzek.duckstation.EmulationActivity"
                list.add(
                    "DuckStation URI" to Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(pkg, act)
                        putExtra("bootPath", uriString)
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                if (!rawFilePath.isNullOrBlank()) {
                    list.add(
                        "DuckStation Path" to Intent(Intent.ACTION_MAIN).apply {
                            component = ComponentName(pkg, act)
                            putExtra("bootPath", rawFilePath)
                            clipData = clip
                            addFlags(baseFlags)
                        }
                    )
                }
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_AETHERSX2 -> {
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
                    list.add(
                        "PS2 (${act.substringAfterLast('.')})" to Intent(Intent.ACTION_MAIN).apply {
                            component = ComponentName(pkg, act)
                            putExtra("bootPath", uriString)
                            clipData = clip
                            addFlags(baseFlags)
                        }
                    )
                    if (!rawFilePath.isNullOrBlank()) {
                        list.add(
                            "PS2 Path (${act.substringAfterLast('.')})" to Intent(Intent.ACTION_MAIN).apply {
                                component = ComponentName(pkg, act)
                                putExtra("bootPath", rawFilePath)
                                clipData = clip
                                addFlags(baseFlags)
                            }
                        )
                    }
                }
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_PPSSPP -> {
                val act = profile.activityName ?: "org.ppsspp.ppsspp.PpssppActivity"
                list.add(
                    "PPSSPP Direct" to Intent(Intent.ACTION_VIEW).apply {
                        component = ComponentName(pkg, act)
                        data = shareableUri
                        putExtra("org.ppsspp.ppsspp.Shortcuts", pathOrUri)
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_MELONDS -> {
                val act = profile.activityName ?: "me.magnum.melonds.ui.emulator.EmulatorActivity"
                list.add(
                    "melonDS EmulatorActivity" to Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(pkg, act)
                        putExtra("uri", uriString)
                        if (!rawFilePath.isNullOrBlank()) putExtra("PATH", rawFilePath)
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                list.add(
                    "melonDS View" to Intent(Intent.ACTION_VIEW).apply {
                        component = ComponentName(pkg, act)
                        data = shareableUri
                        putExtra("uri", uriString)
                        if (!rawFilePath.isNullOrBlank()) putExtra("PATH", rawFilePath)
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_DRASTIC -> {
                val act = profile.activityName ?: "com.dsemu.drastic.DraSticActivity"
                list.add(
                    "DraStic Direct" to Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(pkg, act)
                        putExtra("GAMEPATH", pathOrUri)
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                list.add(
                    "DraStic View" to Intent(Intent.ACTION_VIEW).apply {
                        setPackage(pkg)
                        putExtra("GAMEPATH", pathOrUri)
                        data = shareableUri
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA -> {
                val activities = buildList {
                    profile.activityName?.takeIf { it.isNotBlank() }?.let(::add)
                    if (pkg == "org.citra.emu") {
                        add("org.citra.emu.ui.EmulationActivity")
                    } else {
                        add("$pkg.activities.EmulationActivity")
                        add("org.citra.citra_emu.activities.EmulationActivity")
                    }
                }.distinct()
                for (act in activities) {
                    list.add(
                        "3DS (${act.substringAfterLast('.')})" to Intent(Intent.ACTION_VIEW).apply {
                            component = ComponentName(pkg, act)
                            data = shareableUri
                            putExtra("SelectedGame", uriString)
                            putExtra("GamePath", pathOrUri)
                            clipData = clip
                            addFlags(baseFlags)
                        }
                    )
                    list.add(
                        "3DS Main (${act.substringAfterLast('.')})" to Intent(Intent.ACTION_MAIN).apply {
                            component = ComponentName(pkg, act)
                            putExtra("SelectedGame", uriString)
                            putExtra("GamePath", pathOrUri)
                            clipData = clip
                            addFlags(baseFlags)
                        }
                    )
                }
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_M64PLUS -> {
                val act = profile.activityName ?: "paulscode.android.mupen64plusae.SplashActivity"
                list.add(
                    "M64Plus FZ Direct" to Intent(Intent.ACTION_VIEW).apply {
                        component = ComponentName(pkg, act)
                        data = shareableUri
                        putExtra("romPath", pathOrUri)
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_YABA_SANSHIRO -> {
                val act = profile.activityName ?: "org.uoyabause.android.Yabause"
                list.add(
                    "Yaba Sanshiro Direct" to Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(pkg, act)
                        putExtra("org.uoyabause.android.FileNameEx", pathOrUri)
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_CEMU -> {
                val act = profile.activityName ?: "info.cemu.cemu.emulation.EmulationActivity"
                list.add(
                    "Cemu Direct" to Intent(Intent.ACTION_VIEW).apply {
                        component = ComponentName(pkg, act)
                        data = shareableUri
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_SWITCH -> {
                val activities = listOfNotNull(
                    profile.activityName,
                    "$pkg.activities.EmulationActivity",
                    "org.yuzu.yuzu_emu.activities.EmulationActivity",
                    "$pkg.MainActivity"
                ).distinct()
                for (act in activities) {
                    list.add(
                        "Switch (${act.substringAfterLast('.')})" to Intent(Intent.ACTION_VIEW).apply {
                            component = ComponentName(pkg, act)
                            data = shareableUri
                            clipData = clip
                            addFlags(baseFlags)
                        }
                    )
                }
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_VITA3K -> {
                val isVitaShortcut = romUriString.lowercase().endsWith(".psvita") ||
                    shareableUri.lastPathSegment?.lowercase()?.endsWith(".psvita") == true
                val titleId = if (isVitaShortcut) {
                    readSmallTextFromUri(romUriString, maxBytes = 4096)
                        ?.let(ShortcutRomParser::parseVitaTitleId)
                } else {
                    null
                }
                if (titleId != null) {
                    list.add(
                        "Vita3K Shortcut" to Intent(Intent.ACTION_MAIN).apply {
                            component = ComponentName(
                                pkg,
                                profile.activityName ?: "org.vita3k.emulator.Emulator"
                            )
                            putExtra("AppStartParameters", arrayOf("-r", titleId))
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT -> {
                val spec = readSmallTextFromUri(romUriString, maxBytes = 8192)
                    ?.let(ShortcutRomParser::parsePcShortcut)
                val targetPackage = spec?.packageName
                    ?.takeIf { isPackageInstalled(it) }
                    ?: pkg
                val baseIntent = packageManager.getLaunchIntentForPackage(targetPackage)
                    ?: Intent(Intent.ACTION_VIEW).apply { setPackage(targetPackage) }
                list.add(
                    "PC Shortcut" to baseIntent.apply {
                        spec?.shortcutName?.let { putExtra("shortcut_name", it) }
                        spec?.containerId?.let { putExtra("container_id", it) }
                        spec?.steamAppId?.let { putExtra("steam_app_id", it) }
                        spec?.targetPath?.let { putExtra("target_path", it) }
                        addFlags(baseFlags)
                    }
                )
            }
            EmulatorLaunchMeta.STRATEGY_SCUMMVM,
            EmulatorLaunchMeta.STRATEGY_DOSBOX -> {
                addViewFallback()
            }
            EmulatorLaunchMeta.STRATEGY_CUSTOM -> {
                list.add(
                    "Custom Emulator" to Intent(profile.launchAction.ifBlank { Intent.ACTION_VIEW }).apply {
                        if (!profile.activityName.isNullOrBlank()) {
                            component = ComponentName(pkg, profile.activityName)
                        } else {
                            setPackage(pkg)
                        }
                        if (!meta.customUriExtraKey.isNullOrBlank()) {
                            putExtra(meta.customUriExtraKey, uriString)
                        } else {
                            data = shareableUri
                        }
                        clipData = clip
                        addFlags(baseFlags)
                    }
                )
                addViewFallback()
            }
            else -> {
                if (!profile.activityName.isNullOrBlank()) {
                    list.add(
                        "Explicit Activity" to Intent(Intent.ACTION_VIEW).apply {
                            component = ComponentName(pkg, profile.activityName)
                            data = shareableUri
                            clipData = clip
                            addFlags(baseFlags)
                        }
                    )
                }
                addViewFallback()
            }
        }
        return list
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
