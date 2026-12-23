package com.kvn92.androidfrontend.core.system

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.kvn92.androidfrontend.data.local.dao.EmulatorProfileDao
import com.kvn92.androidfrontend.data.local.entity.toModel
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog

sealed interface EmulatorLaunchResult {
    data class Launched(val emulatorName: String, val packageName: String) : EmulatorLaunchResult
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

    fun isPackageInstalled(packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
        true
    }.getOrDefault(false)

    fun getInstalledPackages(candidatePackages: Collection<String>): Set<String> =
        candidatePackages.filterTo(HashSet()) { isPackageInstalled(it) }

    suspend fun resolveActiveProfile(consoleId: String): Pair<EmulatorProfile?, Boolean> {
        val profiles = emulatorProfileDao.getByConsole(consoleId.lowercase()).map { it.toModel() }
        if (profiles.isEmpty()) return null to false
        val preferred = profiles.firstOrNull { it.isDefault } ?: profiles.first()
        if (isPackageInstalled(preferred.packageName)) return preferred to true
        val installedFallback = profiles.firstOrNull { isPackageInstalled(it.packageName) }
        return if (installedFallback != null) installedFallback to true else preferred to false
    }

    suspend fun launchGame(game: GameItem): EmulatorLaunchResult {
        val romUriString = game.romUri
        if (romUriString.isNullOrBlank()) {
            return EmulatorLaunchResult.Failed("No ROM file path is linked to ${game.title}.")
        }
        val romUri = runCatching { Uri.parse(romUriString) }.getOrElse {
            return EmulatorLaunchResult.Failed("The ROM link for ${game.title} is invalid.")
        }

        val consoleName = consoleCatalog.getSpecById(game.consoleId)?.info?.name
            ?: game.consoleId.uppercase()
        val profiles = emulatorProfileDao.getByConsole(game.consoleId.lowercase()).map { it.toModel() }
        val installedProfile = profiles.firstOrNull { it.isDefault && isPackageInstalled(it.packageName) }
            ?: profiles.firstOrNull { isPackageInstalled(it.packageName) }

        if (installedProfile == null) {
            val suggestions = profiles.map { it.displayName }.distinct().take(3)
                .ifEmpty { listOf("RetroArch 64") }
            return EmulatorLaunchResult.NotInstalled(
                consoleName = consoleName,
                suggestedEmulators = suggestions
            )
        }

        val meta = EmulatorLaunchMeta.fromJson(installedProfile.extraArgsJson)
        val primaryIntent = buildPrimaryIntent(installedProfile, meta, romUri, game.title)
        grantUriSafely(installedProfile.packageName, romUri)

        val primaryStarted = runCatching {
            context.startActivity(primaryIntent)
            true
        }.getOrDefault(false)

        if (primaryStarted) {
            return EmulatorLaunchResult.Launched(
                emulatorName = installedProfile.displayName,
                packageName = installedProfile.packageName
            )
        }

        // Safe fallback: ACTION_VIEW scoped to the target package with read grant.
        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(romUri, "*/*")
            setPackage(installedProfile.packageName)
            clipData = ClipData.newUri(context.contentResolver, game.title, romUri)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val fallbackStarted = runCatching {
            context.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)

        return if (fallbackStarted) {
            EmulatorLaunchResult.Launched(
                emulatorName = installedProfile.displayName,
                packageName = installedProfile.packageName
            )
        } else {
            EmulatorLaunchResult.Failed(
                "${installedProfile.displayName} could not open this ROM directly. Try launching it inside the emulator once to grant folder access."
            )
        }
    }

    private fun buildPrimaryIntent(
        profile: EmulatorProfile,
        meta: EmulatorLaunchMeta,
        romUri: Uri,
        title: String
    ): Intent {
        val clip = ClipData.newUri(context.contentResolver, title, romUri)
        val baseFlags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        return when (meta.strategy) {
            EmulatorLaunchMeta.STRATEGY_RETROARCH -> Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "com.retroarch.browser.retroactivity.RetroActivityFuture"
                )
                putExtra("ROM", romUri.toString())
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
                putExtra("AutoStartFile", romUri.toString())
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_DUCKSTATION -> Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "com.github.stenzek.duckstation.EmulationActivity"
                )
                putExtra("bootPath", romUri.toString())
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_AETHERSX2 -> Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "xyz.aethersx2.android.EmulationActivity"
                )
                putExtra("bootPath", romUri.toString())
                clipData = clip
                addFlags(baseFlags)
            }
            EmulatorLaunchMeta.STRATEGY_PPSSPP -> Intent(Intent.ACTION_VIEW).apply {
                component = ComponentName(
                    profile.packageName,
                    profile.activityName ?: "org.ppsspp.ppsspp.PpssppActivity"
                )
                data = romUri
                clipData = clip
                addFlags(baseFlags)
            }
            else -> Intent(Intent.ACTION_VIEW).apply {
                data = romUri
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
