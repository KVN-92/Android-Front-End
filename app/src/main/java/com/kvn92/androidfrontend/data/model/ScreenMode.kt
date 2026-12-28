package com.kvn92.androidfrontend.data.model

/**
 * User-selectable display mode preference persisted in DataStore.
 */
enum class ScreenModePreference(val label: String, val subtitle: String) {
    AUTO(
        label = "Auto Detect",
        subtitle = "Uses Dual Screen when a second display is connected, otherwise Single Landscape"
    ),
    REAL_DUAL_DISPLAY(
        label = "Real Dual Display",
        subtitle = "Force Companion screen onto the secondary display (e.g., AYN Thor)"
    ),
    SINGLE_LANDSCAPE(
        label = "Single Landscape",
        subtitle = "Standard single-screen landscape dashboard for handhelds and phones"
    ),
    SIMULATED_DUAL_PORTRAIT(
        label = "Simulated Dual (Portrait)",
        subtitle = "Portrait-only dual-screen simulator with virtual gamepad for testing"
    )
}

/**
 * Resolved runtime rendering mode computed by ScreenModeResolver.
 */
enum class ActiveScreenMode(val friendlyLabel: String) {
    SINGLE_LANDSCAPE("Single Screen"),
    REAL_DUAL_DISPLAY("Dual Screen"),
    SIMULATED_DUAL_PORTRAIT("Dual-Screen Simulator")
}

/**
 * Default display target for launching Android apps on dual-screen hardware.
 */
enum class AppLaunchScreen(val label: String, val subtitle: String) {
    TOP_PRIMARY(
        label = "Top / Primary",
        subtitle = "Open Android apps on the main gameplay display by default"
    ),
    BOTTOM_SECONDARY(
        label = "Bottom / Companion",
        subtitle = "Open Android apps on the secondary Companion display when connected"
    )
}

/**
 * Per-app launch screen preference stored on AppShortcut / Room.
 */
enum class PreferredAppScreen(val label: String, val shortBadge: String?) {
    DEFAULT("Default", null),
    TOP_PRIMARY("Top Screen", "TOP"),
    BOTTOM_SECONDARY("Bottom Screen", "BTM");

    fun resolveEffective(globalDefault: AppLaunchScreen): AppLaunchScreen = when (this) {
        DEFAULT -> globalDefault
        TOP_PRIMARY -> AppLaunchScreen.TOP_PRIMARY
        BOTTOM_SECONDARY -> AppLaunchScreen.BOTTOM_SECONDARY
    }

    fun next(): PreferredAppScreen {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromStored(raw: String?): PreferredAppScreen =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

/**
 * Bottom / Companion screen behavior while playing a single-screen game.
 */
enum class CompanionGameDimMode(val label: String, val subtitle: String) {
    COMPANION_VIEW(
        label = "Companion View",
        subtitle = "Keep bottom screen active with live Achievements, Clock & Timers, and 1-tap Sleep"
    ),
    AUTO_SLEEP_30S(
        label = "Auto-Sleep 30s",
        subtitle = "Show Companion View while interacting, then fade to OLED Sleep after 30s idle"
    ),
    BLACKOUT(
        label = "Blackout (OLED Off)",
        subtitle = "Pitch-black bottom screen during single-screen games; tap anywhere to wake"
    );

    companion object {
        /**
         * Parses persisted preference strings, migrating legacy RA_TRACKER/OFF/DIM values seamlessly.
         */
        fun fromStored(raw: String?): CompanionGameDimMode = when (raw?.trim()?.uppercase()) {
            "COMPANION_VIEW", "RA_TRACKER", "OFF" -> COMPANION_VIEW
            "AUTO_SLEEP_30S", "DIM" -> AUTO_SLEEP_30S
            "BLACKOUT" -> BLACKOUT
            else -> COMPANION_VIEW
        }
    }
}

/**
 * Pure-Kotlin policy determining when the Companion screen should auto-sleep, black out,
 * or display the live Active-Game Companion View for single-screen games.
 */
object CompanionDimPolicy {
    val DUAL_SCREEN_CONSOLE_IDS: Set<String> = setOf("nds", "dsi", "3ds", "wiiu")
    const val AUTO_SLEEP_IDLE_MS: Long = 30_000L

    private val DUAL_SCREEN_EMULATOR_PREFIXES: List<String> = listOf(
        "dev.igawa6.edenduo",
        "me.magnum.melondualds",
        "io.github.rfandango.azahar"
    )

    fun isDualScreenConsole(consoleId: String?): Boolean =
        consoleId?.trim()?.lowercase()?.removePrefix("romm_") in DUAL_SCREEN_CONSOLE_IDS

    fun isDualScreenEmulatorPackage(packageName: String?): Boolean {
        val pkg = packageName?.trim()?.lowercase().orEmpty()
        if (pkg.isEmpty()) return false
        return DUAL_SCREEN_EMULATOR_PREFIXES.any { pkg.startsWith(it) }
    }

    fun isEligibleSingleScreenGameSession(
        hasActiveSession: Boolean,
        isAndroidAppSession: Boolean,
        consoleId: String?,
        hasExternalAppOnCompanion: Boolean = false,
        emulatorPackageName: String? = null
    ): Boolean {
        if (!hasActiveSession || isAndroidAppSession) return false
        if (hasExternalAppOnCompanion) return false
        if (isDualScreenConsole(consoleId)) return false
        if (isDualScreenEmulatorPackage(emulatorPackageName)) return false
        return true
    }

    fun shouldShowCompanionView(
        hasActiveSession: Boolean,
        isAndroidAppSession: Boolean,
        consoleId: String?,
        dimMode: CompanionGameDimMode,
        hasExternalAppOnCompanion: Boolean = false,
        emulatorPackageName: String? = null
    ): Boolean {
        if (dimMode == CompanionGameDimMode.BLACKOUT) return false
        return isEligibleSingleScreenGameSession(
            hasActiveSession = hasActiveSession,
            isAndroidAppSession = isAndroidAppSession,
            consoleId = consoleId,
            hasExternalAppOnCompanion = hasExternalAppOnCompanion,
            emulatorPackageName = emulatorPackageName
        )
    }

    fun shouldSleepCompanion(
        hasActiveSession: Boolean,
        isAndroidAppSession: Boolean,
        consoleId: String?,
        dimMode: CompanionGameDimMode,
        awakeOverrideForSession: Boolean,
        hasExternalAppOnCompanion: Boolean = false,
        emulatorPackageName: String? = null,
        autoSleepTimedOut: Boolean = false
    ): Boolean {
        if (!isEligibleSingleScreenGameSession(
                hasActiveSession = hasActiveSession,
                isAndroidAppSession = isAndroidAppSession,
                consoleId = consoleId,
                hasExternalAppOnCompanion = hasExternalAppOnCompanion,
                emulatorPackageName = emulatorPackageName
            )
        ) {
            return false
        }
        return when (dimMode) {
            CompanionGameDimMode.COMPANION_VIEW -> false
            CompanionGameDimMode.AUTO_SLEEP_30S -> autoSleepTimedOut && !awakeOverrideForSession
            CompanionGameDimMode.BLACKOUT -> !awakeOverrideForSession
        }
    }
}

