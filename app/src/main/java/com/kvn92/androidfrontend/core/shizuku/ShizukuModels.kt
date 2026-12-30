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
    val verifiedAlive: Boolean = true,
    val gameId: String = ""
) {
    fun matchesGame(targetGameId: String, targetPackageName: String?, targetRomKey: String?): Boolean {
        if (!verifiedAlive) return false
        if (gameId.isNotBlank() && targetGameId.isNotBlank() && gameId == targetGameId) return true
        if (!targetPackageName.isNullOrBlank() &&
            !targetRomKey.isNullOrBlank() &&
            packageName.equals(targetPackageName, ignoreCase = true) &&
            romKey == targetRomKey
        ) {
            return true
        }
        return false
    }
}

/**
 * Pure decision outcome when the user clicks a game while one or more emulators
 * may already be running in the background.
 */
sealed interface EmulatorSwitchDecision {
    /** Exact same game is already running — resume immediately without prompting. */
    data class ResumeSameGame(val session: TrackedEmulatorSession) : EmulatorSwitchDecision

    /** Another game or emulator is running — ask the player whether to close/restart or keep running. */
    data class PromptUser(
        val sessionsToClose: List<TrackedEmulatorSession>,
        val isSameEmulatorDifferentGame: Boolean,
        val sameEmulatorName: String?
    ) : EmulatorSwitchDecision

    /** Automatically close running background emulators (Screen 2 protected) and launch immediately. */
    data class AutoCloseAndLaunch(
        val sessionsToClose: List<TrackedEmulatorSession>,
        val useShizukuForceStop: Boolean
    ) : EmulatorSwitchDecision

    /** No conflict or Shizuku unavailable/disabled — launch directly. */
    data object LaunchDirectly : EmulatorSwitchDecision
}

/**
 * Legacy countdown model retained only for binary/test compatibility; return auto-close is removed.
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
    SEAMLESS_AUTO_CLOSE_ON_SWITCH(
        title = "Seamless Auto-Close on Game Switch",
        subtitle = "Automatically closes background emulators when launching a different game to free RAM & CPU immediately (Screen 2 is never closed)."
    ),
    CLOSE_ON_GAME_SWITCH(
        title = "Prompt to Close Background Emulators",
        subtitle = "Keeps emulators running when you return home, and asks whether to close them for more resources when launching another game (Screen 2 is never closed)."
    ),
    LIVE_PROCESS_CHECK(
        title = "Live Running-Emulator Check",
        subtitle = "Verifies whether background emulators are genuinely alive so RUNNING badges and Stop buttons stay accurate."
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
        subtitle = "Installs verified ArcDS release updates hands-free with no Android installer popup."
    ),
    DIRECT_WIFI_TOGGLE(
        title = "Direct Quick Panel Wi-Fi Toggle",
        subtitle = "Switches Wi-Fi ON/OFF directly from the START Quick Panel without opening Android Settings."
    )
}

/**
 * Pure, JVM-testable decision engine enforcing every user-confirmed safety guardrail:
 * - Zero-nag silent fallback when Shizuku is absent, stopped, or disabled.
 * - Never auto-closes when backing out to the launcher — emulators stay alive in background.
 * - Resumes the exact same running game immediately without asking.
 * - Prompts on game switch (when Shizuku is active) to close other emulators or restart the same emulator, or continue running both.
 * - Strictly emulators only (never native Android apps or streaming clients).
 * - Never closes an emulator running on Screen 2 / secondary display.
 * - Respects per-emulator exclusions for switch-prompt closing (manual Stop always works).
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

    fun isProtectedSecondaryScreenSession(
        session: TrackedEmulatorSession,
        externalAppOnSecondaryPackage: String?
    ): Boolean {
        if (session.launchedOnBottomScreen) return true
        if (!externalAppOnSecondaryPackage.isNullOrBlank() &&
            externalAppOnSecondaryPackage.equals(session.packageName, ignoreCase = true)
        ) {
            return true
        }
        return false
    }

    /**
     * Evaluates what should happen when the player selects a game to launch while
     * [activeSessions] may already be running in the background.
     */
    fun evaluateGameSwitch(
        activeSessions: List<TrackedEmulatorSession>,
        nextGameId: String,
        nextPackageName: String,
        nextRomKey: String,
        externalAppOnSecondaryPackage: String?,
        status: ShizukuStatusSnapshot,
        prefs: LauncherPreferences
    ): EmulatorSwitchDecision {
        val aliveSessions = activeSessions.filter { it.verifiedAlive }
        if (aliveSessions.isEmpty()) return EmulatorSwitchDecision.LaunchDirectly

        // 1. Clicking the exact same already-running game -> resume immediately without prompting.
        val exactRunningMatch = aliveSessions.firstOrNull { session ->
            session.matchesGame(
                targetGameId = nextGameId,
                targetPackageName = nextPackageName,
                targetRomKey = nextRomKey
            )
        }
        if (exactRunningMatch != null) {
            return EmulatorSwitchDecision.ResumeSameGame(exactRunningMatch)
        }

        // 2. Collect closeable background emulators (never close Screen 2 or excluded packages).
        val closeable = aliveSessions.filter { session ->
            !isProtectedSecondaryScreenSession(session, externalAppOnSecondaryPackage) &&
                ShizukuEmulatorControlService.isSafeTargetPackage(session.packageName) &&
                !isExcluded(session.packageName, prefs)
        }
        if (closeable.isEmpty()) {
            return EmulatorSwitchDecision.LaunchDirectly
        }

        // 3. Seamless Auto-Close on Game Switch (Cocoon-style enhanced device access):
        // Uses Shizuku force-stop when operational, or standard Android killBackgroundProcesses fallback.
        if (prefs.seamlessAutoCloseEmulatorsOnSwitch) {
            return EmulatorSwitchDecision.AutoCloseAndLaunch(
                sessionsToClose = closeable,
                useShizukuForceStop = isOperational(status, prefs)
            )
        }

        // 4. Without Shizuku or with prompt toggle off -> launch directly, zero nags.
        if (!isOperational(status, prefs) || !prefs.shizukuCloseOnGameSwitch) {
            return EmulatorSwitchDecision.LaunchDirectly
        }

        val sameEmulatorSession = closeable.firstOrNull {
            it.packageName.equals(nextPackageName, ignoreCase = true)
        }
        return EmulatorSwitchDecision.PromptUser(
            sessionsToClose = closeable,
            isSameEmulatorDifferentGame = sameEmulatorSession != null,
            sameEmulatorName = sameEmulatorSession?.displayName
        )
    }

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
        if (prev.launchedOnBottomScreen || prev.launchedOnBottomScreen != targetOnBottomScreen) return false
        return prev.packageName != nextPackageName || prev.romKey != nextRomKey
    }

    /**
     * Auto-close on launcher return has been removed — emulators stay running in background
     * so returning home never loses progress.
     */
    @Suppress("UNUSED_PARAMETER")
    fun shouldScheduleReturnAutoClose(
        activeSession: TrackedEmulatorSession?,
        externalAppOnSecondaryPackage: String?,
        status: ShizukuStatusSnapshot,
        prefs: LauncherPreferences
    ): Boolean = false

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
