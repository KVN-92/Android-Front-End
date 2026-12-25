package com.kvn92.androidfrontend.core.system

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog

import java.util.concurrent.ConcurrentHashMap

sealed interface EmulatorLaunchResult {
    data class Launched(val emulatorName: String, val packageName: String) : EmulatorLaunchResult
    data class OpenedAppFallback(
        val emulatorName: String,
        val packageName: String,
        val tipMessage: String
    ) : EmulatorLaunchResult
    data class NotInstalled(val consoleName: String, val suggestedEmulators: List<String>) : EmulatorLaunchResult
    data class Failed(val message: String) : EmulatorLaunchResult
}

/**
 * Resolves installed emulator profiles from Room and dispatches platform-specific
 * launch intents with SAF read URI grants and safe generic fallbacks.
 */
class EmulatorLauncher(
    private val context: Context,
    private val emulatorProfileDao: EmulatorProfileDao,
    private val consoleCatalog: BuiltInConsoleCatalog
) {
    private val packageManager = context.packageManager
    private val installedPackageCache = ConcurrentHashMap<String, Boolean>()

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

    suspend fun resolveActiveProfile(consoleId: String): Pair<EmulatorProfile?, Boolean> {
        val profiles = emulatorProfileDao.getByConsole(consoleId.lowercase()).map { it.toModel() }
        if (profiles.isEmpty()) return null to false
        val preferred = profiles.firstOrNull { it.isDefault } ?: profiles.first()
        if (isPackageInstalled(preferred.packageName)) return preferred to true
        val installedFallback = profiles.firstOrNull { isPackageInstalled(it.packageName) }
        return if (installedFallback != null) installedFallback to true else preferred to false
    }

    suspend fun launchGame(game: GameItem, overrideRomUri: String? = null): EmulatorLaunchResult {
        if (game.isStorageOffline) {
            return EmulatorLaunchResult.Failed(
                "${game.displayTitle} is stored on your SD card. Insert the SD card to play."
            )
        }

        val romUriString = overrideRomUri?.takeIf { it.isNotBlank() } ?: game.romUri
        if (romUriString.isNullOrBlank()) {
            return EmulatorLaunchResult.Failed("No ROM file path is linked to ${game.displayTitle}.")
        }
        val (shareableUri, rawFilePath) = resolveLaunchUri(romUriString).getOrElse { err ->
            return EmulatorLaunchResult.Failed(err.message ?: "The ROM link for ${game.displayTitle} is invalid.")
        }

        val consoleName = consoleCatalog.getSpecById(game.consoleId)?.info?.name
            ?: game.consoleId.uppercase()
        val profiles = emulatorProfileDao.getByConsole(game.consoleId.lowercase()).map { it.toModel() }

        val installedOverride = game.overrideEmulatorProfileId?.let { overrideId ->
            profiles.firstOrNull { it.id == overrideId && isPackageInstalled(it.packageName) }
        }
        val coreOverride = game.overrideRetroArchCore?.takeIf { it.isNotBlank() }
        val baseProfile = installedOverride
            ?: profiles.firstOrNull { it.isDefault && isPackageInstalled(it.packageName) }
            ?: profiles.firstOrNull { isPackageInstalled(it.packageName) }

        val installedProfile = if (coreOverride != null && baseProfile != null) {
            val baseMeta = EmulatorLaunchMeta.fromJson(baseProfile.extraArgsJson)
            if (baseMeta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH) {
                baseProfile
            } else {
                profiles.firstOrNull {
                    EmulatorLaunchMeta.fromJson(it.extraArgsJson).strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH &&
                        isPackageInstalled(it.packageName)
                } ?: baseProfile
            }
        } else {
            baseProfile
        }

        if (installedProfile == null) {
            val suggestions = profiles.map { it.displayName }.distinct().take(3)
                .ifEmpty { listOf("RetroArch 64") }
            return EmulatorLaunchResult.NotInstalled(
                consoleName = consoleName,
                suggestedEmulators = suggestions
            )
        }

        val rawMeta = EmulatorLaunchMeta.fromJson(installedProfile.extraArgsJson)
        val meta = if (coreOverride != null && rawMeta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH) {
            rawMeta.copy(retroArchCore = coreOverride)
        } else {
            rawMeta
        }
        val launchLabel = if (coreOverride != null && meta.strategy == EmulatorLaunchMeta.STRATEGY_RETROARCH) {
            "${installedProfile.displayName.substringBefore(" (")} ($coreOverride)"
        } else {
            installedProfile.displayName
        }

        val primaryIntent = buildPrimaryIntent(
            profile = installedProfile,
            meta = meta,
            shareableUri = shareableUri,
            rawFilePath = rawFilePath,
            romUriString = romUriString,
            title = game.displayTitle
        )
        val targetPackage = primaryIntent?.component?.packageName
            ?: primaryIntent?.`package`
            ?: installedProfile.packageName
        grantUriSafely(targetPackage, shareableUri)

        val primaryStarted = primaryIntent != null && runCatching {
            context.startActivity(primaryIntent)
            true
        }.getOrDefault(false)

        if (primaryStarted) {
            return EmulatorLaunchResult.Launched(
                emulatorName = launchLabel,
                packageName = targetPackage
            )
        }

        // Tier-2 fallback: ACTION_VIEW scoped to the target package with read grant.
        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(shareableUri, "*/*")
            setPackage(installedProfile.packageName)
            clipData = ClipData.newUri(context.contentResolver, game.displayTitle, shareableUri)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val fallbackStarted = runCatching {
            context.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)

        if (fallbackStarted) {
            return EmulatorLaunchResult.Launched(
                emulatorName = launchLabel,
                packageName = installedProfile.packageName
            )
        }

        // Tier-3 fallback: open the emulator app directly with a plain-English tip.
        val openAppIntent = packageManager.getLaunchIntentForPackage(installedProfile.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val appOpened = openAppIntent != null && runCatching {
            context.startActivity(openAppIntent)
            true
        }.getOrDefault(false)

        return if (appOpened) {
            EmulatorLaunchResult.OpenedAppFallback(
                emulatorName = launchLabel,
                packageName = installedProfile.packageName,
                tipMessage = "Opened $launchLabel directly — pick ${game.displayTitle} inside the app to finish launching."
            )
        } else {
            EmulatorLaunchResult.Failed(
                "$launchLabel could not open this ROM directly. Try launching it inside the emulator once to grant folder access."
            )
        }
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

    private fun resolveLaunchUri(romUriString: String): Result<Pair<Uri, String?>> = runCatching {
        if (StorageUriUtils.isFileUri(romUriString)) {
            val file = StorageUriUtils.fileFromUriString(romUriString)
                ?: error("Could not resolve local ROM path.")
            if (!file.exists()) {
                error("ROM file could not be found at ${file.name}. Re-scan your ROM folder.")
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            contentUri to file.absolutePath
        } else {
            Uri.parse(romUriString) to null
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

    private fun buildPrimaryIntent(
        profile: EmulatorProfile,
        meta: EmulatorLaunchMeta,
        shareableUri: Uri,
        rawFilePath: String?,
        romUriString: String,
        title: String
    ): Intent? {
        val clip = ClipData.newUri(context.contentResolver, title, shareableUri)
        val baseFlags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        return when (meta.strategy) {
            EmulatorLaunchMeta.STRATEGY_RETROARCH -> Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "com.retroarch.browser.retroactivity.RetroActivityFuture"
                )
                putExtra("ROM", rawFilePath ?: shareableUri.toString())
                if (!meta.retroArchCore.isNullOrBlank()) {
                    putExtra("LIBRETRO", "/data/user/0/${profile.packageName}/cores/${meta.retroArchCore}_libretro_android.so")
                }
                putExtra("CONFIGFILE", "/storage/emulated/0/Android/data/${profile.packageName}/files/retroarch.cfg")
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_DOLPHIN -> Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "org.dolphinemu.dolphinemu.ui.main.EmulationActivity"
                )
                putExtra("AutoStartFile", shareableUri.toString())
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_DUCKSTATION -> Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "com.github.stenzek.duckstation.EmulationActivity"
                )
                putExtra("bootPath", shareableUri.toString())
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_AETHERSX2 -> Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "xyz.aethersx2.android.EmulationActivity"
                )
                putExtra("bootPath", shareableUri.toString())
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_PPSSPP -> Intent(Intent.ACTION_VIEW).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "org.ppsspp.ppsspp.PpssppActivity"
                )
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_MELONDS -> Intent(Intent.ACTION_VIEW).apply {
                setPackage(profile.packageName)
                putExtra("PATH", rawFilePath ?: shareableUri.toString())
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_DRASTIC -> Intent(Intent.ACTION_VIEW).apply {
                setPackage(profile.packageName)
                putExtra("GAMEPATH", rawFilePath ?: shareableUri.toString())
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA -> Intent(Intent.ACTION_VIEW).apply {
                setPackage(profile.packageName)
                putExtra("GamePath", rawFilePath ?: shareableUri.toString())
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_M64PLUS -> Intent(Intent.ACTION_VIEW).apply {
                setPackage(profile.packageName)
                putExtra("romPath", rawFilePath ?: shareableUri.toString())
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_YABA_SANSHIRO -> Intent(Intent.ACTION_VIEW).apply {
                setPackage(profile.packageName)
                putExtra("org.devmiyax.yabasanshioro2.FileNameEx", rawFilePath ?: shareableUri.toString())
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_CEMU -> Intent(Intent.ACTION_VIEW).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "info.cemu.cemu.emulation.EmulationActivity"
                )
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_SWITCH -> Intent(Intent.ACTION_VIEW).apply {
                setPackage(profile.packageName)
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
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
                    Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(
                            profile.packageName,
                            profile.activityName ?: "org.vita3k.emulator.Emulator"
                        )
                        putExtra("AppStartParameters", arrayOf("-r", titleId))
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else {
                    Intent(Intent.ACTION_VIEW).apply {
                        setPackage(profile.packageName)
                        data = shareableUri
                        clipData = clip
                        addFlags(baseFlags)
                    }
                }
            }
            EmulatorLaunchMeta.STRATEGY_PC_SHORTCUT -> {
                val spec = readSmallTextFromUri(romUriString, maxBytes = 8192)
                    ?.let(ShortcutRomParser::parsePcShortcut)
                val targetPackage = spec?.packageName
                    ?.takeIf { isPackageInstalled(it) }
                    ?: profile.packageName
                val baseIntent = packageManager.getLaunchIntentForPackage(targetPackage)
                    ?: Intent(Intent.ACTION_VIEW).apply { setPackage(targetPackage) }
                baseIntent.apply {
                    spec?.shortcutName?.let { putExtra("shortcut_name", it) }
                    spec?.containerId?.let { putExtra("container_id", it) }
                    spec?.steamAppId?.let { putExtra("steam_app_id", it) }
                    spec?.targetPath?.let { putExtra("target_path", it) }
                    addFlags(baseFlags)
                }
            }
            EmulatorLaunchMeta.STRATEGY_SCUMMVM -> Intent(Intent.ACTION_VIEW).apply {
                setPackage(profile.packageName)
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_DOSBOX -> Intent(Intent.ACTION_VIEW).apply {
                setPackage(profile.packageName)
                data = shareableUri
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_CUSTOM -> Intent(
                profile.launchAction.ifBlank { Intent.ACTION_VIEW }
            ).apply {
                if (!profile.activityName.isNullOrBlank()) {
                    component = ComponentName(profile.packageName, profile.activityName)
                } else {
                    setPackage(profile.packageName)
                }
                if (!meta.customUriExtraKey.isNullOrBlank()) {
                    putExtra(meta.customUriExtraKey, shareableUri.toString())
                } else {
                    data = shareableUri
                }
                clipData = clip
                addFlags(baseFlags)
            }
            else -> Intent(Intent.ACTION_VIEW).apply {
                data = shareableUri
                setPackage(profile.packageName)
                clipData = clip
                addFlags(baseFlags)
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
}
