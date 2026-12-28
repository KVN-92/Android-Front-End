package com.kvn92.androidfrontend.core.shizuku

import com.kvn92.androidfrontend.data.local.LauncherPreferences

/**
 * Live installation and authorization state of optional Shizuku integration.
 */
enum class ShizukuInstallState {
    NOT_INSTALLED,
    INSTALLED_STOPPED,
    RUNNING_NO_PERMISSION,
    READY
}

/**
 * Immutable snapshot of Shizuku connectivity and most recent diagnostic action.
 */
data class ShizukuStatusSnapshot(
    val installState: ShizukuInstallState = ShizukuInstallState.NOT_INSTALLED,
    val shizukuVersion: Int? = null,
    val privilegeUid: Int? = null,
    val lastPingMs: Long? = null,
    val lastActionSummary: String? = null,
    val lastClosedPackage: String? = null,
    val isTestingConnection: Boolean = false
) {
    val isReady: Boolean
        get() = installState == ShizukuInstallState.READY

    val isInstalled: Boolean
        get() = installState != ShizukuInstallState.NOT_INSTALLED

    val isServiceRunning: Boolean
        get() = installState == ShizukuInstallState.RUNNING_NO_PERMISSION ||
            installState == ShizukuInstallState.READY

    val privilegeLabel: String?
        get() = when (privilegeUid) {
            null -> null
            0 -> "Root (UID 0)"
            2000 -> "ADB Shell (UID 2000)"
            else -> "UID $privilegeUid"
        }

    /** Calm, non-alarming status pill for Settings -> System (zero nagging when unconfigured). */
    fun settingsSummaryPill(masterEnabled: Boolean): String = when {
        installState == ShizukuInstallState.NOT_INSTALLED -> "Optional"
        installState == ShizukuInstallState.INSTALLED_STOPPED -> "Service Off"
        installState == ShizukuInstallState.RUNNING_NO_PERMISSION -> "Needs Access"
        !masterEnabled -> "Paused"
        privilegeUid == 0 -> "Active • Root"
        else -> "Active • ADB"
    }
}

/**
 * Tracks an emulator process launched directly by Console Front-End.
 * Native Android apps and streaming clients are NEVER recorded here so Shizuku auto-close
 * strictly targets emulators only.
 */
data class TrackedEmulatorSession(
    val packageName: String,
    val displayName: String,
    val gameTitle: String,
    val consoleId: String,
    val romKey: String,
    val launchedDisplayId: Int?,
    val launchedOnBottomScreen: Boolean,
    val launchedAtMs: Long,
    val verifiedAlive: Boolean = true
)

/**
 * Active 5-second grace countdown shown when returning to the launcher after playing an emulator.
 */
data class PendingAutoCloseCountdown(
    val session: TrackedEmulatorSession,
    val secondsRemaining: Int,
    val totalSeconds: Int = DEFAULT_RETURN_GRACE_SECONDS
) {
    val progressFraction: Float
        get() = if (totalSeconds <= 0) 0f else (secondsRemaining.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

    companion object {
        const val DEFAULT_RETURN_GRACE_SECONDS = 5
    }
}

/**
 * One-time non-blocking reminder shown ONLY to users who previously authorized Shizuku
 * when a device reboot stops Wireless Debugging.
 */
data class ShizukuRebootReminder(
    val message: String = "Shizuku stopped after reboot. Open Shizuku to resume background emulator controls."
)

/**
 * Individual Shizuku power features controllable inside Settings -> System -> Shizuku.
 */
enum class ShizukuPowerFeature(
    val title: String,
    val subtitle: String
) {
    MASTER_ENABLED(
        title = "Enable Shizuku Power Suite",
        subtitle = "Master switch. Turn off anytime to fall back to standard Android behavior."
    ),
    CLOSE_ON_GAME_SWITCH(
        title = "Auto-Close on Game Switch",
        subtitle = "Cleanly stops a stale emulator before launching a different ROM so games cold-boot cleanly."
    ),
    CLOSE_ON_LAUNCHER_RETURN(
        title = "Auto-Close on Return (5s Grace Timer)",
        subtitle = "Shows a 5-second countdown with Cancel when returning home so accidental Home taps never lose progress."
    ),
    LIVE_PROCESS_CHECK(
        title = "Live Running-Emulator Check",
        subtitle = "Verifies whether an emulator process is genuinely running so Close buttons stay accurate."
    ),
    HEAVY_3D_RAM_CLEAR(
        title = "Heavy 3D RAM Cleaner",
        subtitle = "Closes other lingering emulators before launching PS2, GameCube, Wii, Switch, 3DS, Vita, Dreamcast, Saturn, or PSP."
    ),
    DUAL_SCREEN_FORCE_LAUNCH(
        title = "Dual-Screen Force-Launch Routing",
        subtitle = "Uses display-targeted launch for stubborn emulators routed to Screen 1 or Screen 2."
    ),
    GAME_MODE_PERFORMANCE(
        title = "Android 12+ Game Mode Performance",
        subtitle = "Requests Android's native Performance game mode profile right before launching emulators."
    ),
    SILENT_SELF_UPDATE(
        title = "Silent GitHub Self-Update Install",
        subtitle = "Installs verified Console Front-End release updates hands-free with no Android installer popup."
    ),
    DIRECT_WIFI_TOGGLE(
        title = "Direct Quick Panel Wi-Fi Toggle",
        subtitle = "Switches Wi-Fi ON/OFF directly from the START Quick Panel without opening Android Settings."
    )
}

/**
 * Pure, JVM-testable decision engine enforcing every user-confirmed safety guardrail:
 * - Zero-nag silent fallback when Shizuku is absent, stopped, or disabled.
 * - Strictly emulators only (never native Android apps or streaming clients).
 * - Never auto-closes an emulator intentionally running on the opposite display.
 * - Respects per-emulator exclusions for automatic closing (manual Stop always works).
 * - One-time post-reboot reminder fires ONLY if the user previously authorized Shizuku.
 */
object ShizukuClosePolicy {

    val HEAVY_3D_CONSOLE_IDS: Set<String> = setOf(
        "ps2",
        "ps3",
        "gc",
        "wii",
        "wiiu",
        "switch",
        "switch2",
        "3ds",
        "psvita",
        "dreamcast",
        "saturn",
        "psp"
    )

    fun isOperational(status: ShizukuStatusSnapshot, prefs: LauncherPreferences): Boolean =
        status.isReady && prefs.shizukuEnabled

    fun isHeavy3dConsole(consoleId: String): Boolean =
        consoleId.lowercase().removePrefix("romm_") in HEAVY_3D_CONSOLE_IDS

    fun isExcluded(packageName: String, prefs: LauncherPreferences): Boolean =
        packageName.trim().lowercase() in prefs.shizukuExcludedPackages()

    fun shouldAutoCloseOnGameSwitch(
        previousSession: TrackedEmulatorSession?,
        nextPackageName: String,
        nextRomKey: String,
        targetOnBottomScreen: Boolean,
        status: ShizukuStatusSnapshot,
        prefs: LauncherPreferences
    ): Boolean {
        if (!isOperational(status, prefs) || !prefs.shizukuCloseOnGameSwitch) return false
        val prev = previousSession ?: return false
        if (!ShizukuEmulatorControlService.isSafeTargetPackage(prev.packageName)) return false
        if (isExcluded(prev.packageName, prefs)) return false
        // Never kill an emulator running intentionally on the opposite display.
        if (prev.launchedOnBottomScreen != targetOnBottomScreen) return false
        // Same emulator + same ROM doesn't need recycling; different ROM or different emulator does.
        return prev.packageName != nextPackageName || prev.romKey != nextRomKey
    }

    fun shouldScheduleReturnAutoClose(
        activeSession: TrackedEmulatorSession?,
        externalAppOnSecondaryPackage: String?,
        status: ShizukuStatusSnapshot,
        prefs: LauncherPreferences
    ): Boolean {
        if (!isOperational(status, prefs) || !prefs.shizukuCloseOnLauncherReturn) return false
        val session = activeSession ?: return false
        if (!ShizukuEmulatorControlService.isSafeTargetPackage(session.packageName)) return false
        if (isExcluded(session.packageName, prefs)) return false
        // Never auto-close an emulator intentionally running on the secondary/bottom screen.
        if (session.launchedOnBottomScreen) return false
        if (!externalAppOnSecondaryPackage.isNullOrBlank() &&
            externalAppOnSecondaryPackage.equals(session.packageName, ignoreCase = true)
        ) {
            return false
        }
        return session.verifiedAlive
    }

    fun heavy3dCandidatesToClear(
        nextConsoleId: String,
        nextPackageName: String,
        installedEmulatorPackages: Collection<String>,
        externalAppOnSecondaryPackage: String?,
        status: ShizukuStatusSnapshot,
        prefs: LauncherPreferences
    ): List<String> {
        if (!isOperational(status, prefs) || !prefs.shizukuHeavy3dRamClear) return emptyList()
        if (!isHeavy3dConsole(nextConsoleId)) return emptyList()
        return installedEmulatorPackages
            .map { it.trim() }
            .distinct()
            .filter { pkg ->
                pkg.isNotEmpty() &&
                    !pkg.equals(nextPackageName, ignoreCase = true) &&
                    !pkg.equals(externalAppOnSecondaryPackage, ignoreCase = true) &&
                    ShizukuEmulatorControlService.isSafeTargetPackage(pkg) &&
                    !isExcluded(pkg, prefs)
            }
    }

    fun shouldShowPostRebootReminder(
        status: ShizukuStatusSnapshot,
        prefs: LauncherPreferences,
        alreadyShownThisBoot: Boolean
    ): Boolean {
        if (alreadyShownThisBoot) return false
        if (!prefs.shizukuWasEverAuthorized) return false
        if (!prefs.shizukuEnabled) return false
        return status.installState == ShizukuInstallState.INSTALLED_STOPPED
    }

    fun shouldShowManualCloseInUi(
        status: ShizukuStatusSnapshot,
        prefs: LauncherPreferences,
        activeSession: TrackedEmulatorSession?
    ): Boolean = isOperational(status, prefs) && activeSession != null && activeSession.verifiedAlive
}
