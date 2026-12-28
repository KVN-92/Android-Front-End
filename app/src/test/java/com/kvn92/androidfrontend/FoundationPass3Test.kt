package com.kvn92.androidfrontend

import android.view.KeyEvent
import com.kvn92.androidfrontend.core.display.DualScreenEngine
import com.kvn92.androidfrontend.core.input.ControllerCommand
import com.kvn92.androidfrontend.core.input.ControllerInputRouter
import com.kvn92.androidfrontend.core.system.BackupAppShortcut
import com.kvn92.androidfrontend.core.system.BackupPreferencesSnapshot
import com.kvn92.androidfrontend.core.system.LauncherBackupCodec
import com.kvn92.androidfrontend.core.system.LauncherBackupPayload
import com.kvn92.androidfrontend.data.model.ActiveScreenMode
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.CompanionDimPolicy
import com.kvn92.androidfrontend.data.model.CompanionGameDimMode
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoundationPass3Test {

    @Test
    fun mapKeyCodeToCommandSwapsOnlyFaceButtonsWhenEnabled() {
        // Default AYN/Nintendo layout
        assertEquals(ControllerCommand.CONFIRM, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_A, false))
        assertEquals(ControllerCommand.BACK, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_B, false))
        assertEquals(ControllerCommand.ACTION_X, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_X, false))
        assertEquals(ControllerCommand.ACTION_Y, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_Y, false))

        // Swapped Xbox layout
        assertEquals(ControllerCommand.BACK, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_A, true))
        assertEquals(ControllerCommand.CONFIRM, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_B, true))
        assertEquals(ControllerCommand.ACTION_Y, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_X, true))
        assertEquals(ControllerCommand.ACTION_X, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BUTTON_Y, true))

        // Non-face keys must NEVER be swapped
        assertEquals(ControllerCommand.CONFIRM, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_DPAD_CENTER, true))
        assertEquals(ControllerCommand.CONFIRM, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_ENTER, true))
        assertEquals(ControllerCommand.BACK, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_BACK, true))
        assertEquals(ControllerCommand.BACK, ControllerInputRouter.mapKeyCodeToCommand(KeyEvent.KEYCODE_ESCAPE, true))
    }

    @Test
    fun companionDimPolicySleepsOnlyDuringEligibleSingleScreenGameSessions() {
        val singleScreenConsoles = listOf("snes", "ps2", "gba", "switch")
        for (consoleId in singleScreenConsoles) {
            assertTrue(
                "Expected blackout sleep for $consoleId",
                CompanionDimPolicy.shouldSleepCompanion(
                    hasActiveSession = true,
                    isAndroidAppSession = false,
                    consoleId = consoleId,
                    dimMode = CompanionGameDimMode.BLACKOUT,
                    awakeOverrideForSession = false
                )
            )
            assertTrue(
                "Expected auto-sleep after idle timeout for $consoleId",
                CompanionDimPolicy.shouldSleepCompanion(
                    hasActiveSession = true,
                    isAndroidAppSession = false,
                    consoleId = consoleId,
                    dimMode = CompanionGameDimMode.AUTO_SLEEP_30S,
                    awakeOverrideForSession = false,
                    autoSleepTimedOut = true
                )
            )
            assertFalse(
                "Expected Companion View mode to keep screen lit for $consoleId",
                CompanionDimPolicy.shouldSleepCompanion(
                    hasActiveSession = true,
                    isAndroidAppSession = false,
                    consoleId = consoleId,
                    dimMode = CompanionGameDimMode.COMPANION_VIEW,
                    awakeOverrideForSession = false
                )
            )
            assertFalse(
                "Expected wake override to keep screen lit for $consoleId",
                CompanionDimPolicy.shouldSleepCompanion(
                    hasActiveSession = true,
                    isAndroidAppSession = false,
                    consoleId = consoleId,
                    dimMode = CompanionGameDimMode.BLACKOUT,
                    awakeOverrideForSession = true
                )
            )
        }

        // Dual-screen consoles (case-insensitive) stay awake
        for (dual in listOf("nds", "3ds", "wiiu", "NDS", "3DS", "WiiU")) {
            assertFalse(
                "Expected $dual to stay awake",
                CompanionDimPolicy.shouldSleepCompanion(
                    hasActiveSession = true,
                    isAndroidAppSession = false,
                    consoleId = dual,
                    dimMode = CompanionGameDimMode.BLACKOUT,
                    awakeOverrideForSession = false
                )
            )
        }

        // No active session, Android apps, and external apps on Companion stay awake
        assertFalse(
            CompanionDimPolicy.shouldSleepCompanion(
                hasActiveSession = false,
                isAndroidAppSession = false,
                consoleId = "snes",
                dimMode = CompanionGameDimMode.BLACKOUT,
                awakeOverrideForSession = false
            )
        )
        assertFalse(
            CompanionDimPolicy.shouldSleepCompanion(
                hasActiveSession = true,
                isAndroidAppSession = true,
                consoleId = null,
                dimMode = CompanionGameDimMode.BLACKOUT,
                awakeOverrideForSession = false
            )
        )
        assertFalse(
            CompanionDimPolicy.shouldSleepCompanion(
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "snes",
                dimMode = CompanionGameDimMode.BLACKOUT,
                awakeOverrideForSession = false,
                hasExternalAppOnCompanion = true
            )
        )
    }

    @Test
    fun resolveTargetDisplayIdAndPreferredScreenHonorSwapDisplaysAndMode() {
        assertEquals(
            AppLaunchScreen.BOTTOM_SECONDARY,
            PreferredAppScreen.DEFAULT.resolveEffective(AppLaunchScreen.BOTTOM_SECONDARY)
        )
        assertEquals(
            AppLaunchScreen.TOP_PRIMARY,
            PreferredAppScreen.TOP_PRIMARY.resolveEffective(AppLaunchScreen.BOTTOM_SECONDARY)
        )
        assertEquals(
            AppLaunchScreen.BOTTOM_SECONDARY,
            PreferredAppScreen.BOTTOM_SECONDARY.resolveEffective(AppLaunchScreen.TOP_PRIMARY)
        )
        assertEquals(PreferredAppScreen.TOP_PRIMARY, PreferredAppScreen.DEFAULT.next())
        assertEquals(PreferredAppScreen.BOTTOM_SECONDARY, PreferredAppScreen.TOP_PRIMARY.next())
        assertEquals(PreferredAppScreen.DEFAULT, PreferredAppScreen.BOTTOM_SECONDARY.next())

        // Real dual display normal
        assertEquals(
            0,
            DualScreenEngine.resolveTargetDisplayId(
                targetScreen = AppLaunchScreen.TOP_PRIMARY,
                activeMode = ActiveScreenMode.REAL_DUAL_DISPLAY,
                primaryDisplayId = 0,
                secondaryDisplayId = 2,
                swapDisplays = false
            )
        )
        assertEquals(
            2,
            DualScreenEngine.resolveTargetDisplayId(
                targetScreen = AppLaunchScreen.BOTTOM_SECONDARY,
                activeMode = ActiveScreenMode.REAL_DUAL_DISPLAY,
                primaryDisplayId = 0,
                secondaryDisplayId = 2,
                swapDisplays = false
            )
        )

        // Screen Swapping removed: Top is permanently locked to primary, Bottom to secondary even if legacy swapDisplays=true
        assertEquals(
            0,
            DualScreenEngine.resolveTargetDisplayId(
                targetScreen = AppLaunchScreen.TOP_PRIMARY,
                activeMode = ActiveScreenMode.REAL_DUAL_DISPLAY,
                primaryDisplayId = 0,
                secondaryDisplayId = 2,
                swapDisplays = true
            )
        )
        assertEquals(
            2,
            DualScreenEngine.resolveTargetDisplayId(
                targetScreen = AppLaunchScreen.BOTTOM_SECONDARY,
                activeMode = ActiveScreenMode.REAL_DUAL_DISPLAY,
                primaryDisplayId = 0,
                secondaryDisplayId = 2,
                swapDisplays = true
            )
        )

        // Single-screen and simulated modes return null
        assertNull(
            DualScreenEngine.resolveTargetDisplayId(
                targetScreen = AppLaunchScreen.BOTTOM_SECONDARY,
                activeMode = ActiveScreenMode.SINGLE_LANDSCAPE,
                primaryDisplayId = 0,
                secondaryDisplayId = 2,
                swapDisplays = false
            )
        )
        assertNull(
            DualScreenEngine.resolveTargetDisplayId(
                targetScreen = AppLaunchScreen.BOTTOM_SECONDARY,
                activeMode = ActiveScreenMode.SIMULATED_DUAL_PORTRAIT,
                primaryDisplayId = 0,
                secondaryDisplayId = 2,
                swapDisplays = false
            )
        )
    }

    @Test
    fun backupCodecRoundTripsPass3PreferencesAndLegacyDefaults() {
        val payload = LauncherBackupPayload(
            exportedAtEpochMs = 1_766_600_000_000L,
            appVersionName = "0.1.0-alpha.15",
            preferences = BackupPreferencesSnapshot(
                screenMode = "AUTO",
                swapDisplays = false,
                showPreviewPlaceholders = false,
                hapticsEnabled = true,
                includePrereleases = true,
                rommBaseUrl = "",
                raUsername = "",
                defaultAppLaunchScreen = AppLaunchScreen.BOTTOM_SECONDARY.name,
                companionGameDimMode = CompanionGameDimMode.AUTO_SLEEP_30S.name,
                swapFaceButtons = true
            ),
            emulatorDefaults = emptyMap(),
            games = emptyList(),
            appShortcuts = listOf(
                BackupAppShortcut(
                    packageName = "com.discord",
                    activityName = "com.discord.Main",
                    label = "Discord",
                    isGame = false,
                    isPinnedToHome = true,
                    lastLaunchedEpochMs = 1_766_500_000_000L,
                    playTimeMinutes = 42,
                    preferredLaunchScreen = PreferredAppScreen.BOTTOM_SECONDARY.name
                )
            )
        )

        val encoded = LauncherBackupCodec.encode(payload)
        val decoded = LauncherBackupCodec.decode(encoded).getOrThrow()
        assertEquals(AppLaunchScreen.BOTTOM_SECONDARY.name, decoded.preferences.defaultAppLaunchScreen)
        assertEquals(CompanionGameDimMode.AUTO_SLEEP_30S.name, decoded.preferences.companionGameDimMode)
        assertTrue(decoded.preferences.swapFaceButtons)
        assertEquals(PreferredAppScreen.BOTTOM_SECONDARY.name, decoded.appShortcuts.single().preferredLaunchScreen)

        val legacyJson = encoded
            .replace(""""defaultAppLaunchScreen": "BOTTOM_SECONDARY",""", "")
            .replace(""""companionGameDimMode": "AUTO_SLEEP_30S",""", "")
            .replace(""",\s*"swapFaceButtons"\s*:\s*true""".toRegex(), "")
            .replace(""",\s*"preferredLaunchScreen"\s*:\s*"BOTTOM_SECONDARY"""".toRegex(), "")
        val decodedLegacy = LauncherBackupCodec.decode(legacyJson).getOrThrow()
        assertEquals(AppLaunchScreen.TOP_PRIMARY.name, decodedLegacy.preferences.defaultAppLaunchScreen)
        assertEquals(CompanionGameDimMode.COMPANION_VIEW.name, decodedLegacy.preferences.companionGameDimMode)
        assertFalse(decodedLegacy.preferences.swapFaceButtons)
        assertNull(decodedLegacy.appShortcuts.single().preferredLaunchScreen)
    }
}
