package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.BackupAppShortcut
import com.kvn92.androidfrontend.core.system.BackupCollection
import com.kvn92.androidfrontend.core.system.BackupCustomEmulator
import com.kvn92.androidfrontend.core.system.BackupGameMetadata
import com.kvn92.androidfrontend.core.system.BackupPreferencesSnapshot
import com.kvn92.androidfrontend.core.system.LauncherBackupCodec
import com.kvn92.androidfrontend.core.system.LauncherBackupPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    @Test
    fun roundTripsV2BackupWithCollectionsCustomEmulatorsAndZeroSecrets() {
        val payload = LauncherBackupPayload(
            schemaVersion = 2,
            exportedAtEpochMs = 1766520000000L,
            appVersionName = "0.1.0-alpha.8",
            preferences = BackupPreferencesSnapshot(
                screenMode = "AUTO",
                swapDisplays = true,
                showPreviewPlaceholders = false,
                hapticsEnabled = true,
                includePrereleases = true,
                rommBaseUrl = "https://romm.example.com",
                raUsername = "PlayerOne",
                themePack = "OLED_PITCH_BLACK",
                uiSoundPack = "GLASS_CHIME",
                uiSfxVolume = 0.65f,
                ambientBgmEnabled = true,
                ambientBgmVolume = 0.25f,
                layoutDensity = "COMPACT",
                heroStageMode = "COMPACT",
                bundleSavesWithBackup = false,
                immersiveModeEnabled = false
            ),
            emulatorDefaults = mapOf("snes" to "snes_ra64", "psx" to "custom_psx_1"),
            games = listOf(
                BackupGameMetadata(
                    id = "snes_abc",
                    consoleId = "snes",
                    title = "Chrono Trigger",
                    isFavorite = true,
                    playTimeMinutes = 145,
                    lastPlayedEpochMs = 1766510000000L,
                    description = "Classic RPG",
                    releaseYear = 1995,
                    customTitle = "Chrono Trigger (Director Cut)",
                    isHidden = false,
                    overrideEmulatorProfileId = "snes_ra64",
                    overrideRetroArchCore = "bsnes",
                    raGameIdOverride = "319",
                    notes = "Bring Epoch to 1999 A.D."
                )
            ),
            appShortcuts = listOf(
                BackupAppShortcut(
                    packageName = "com.valvesoftware.steamlink",
                    activityName = "com.valvesoftware.steamlink.SteamShellActivity",
                    label = "Steam Link",
                    isGame = false,
                    isPinnedToHome = true,
                    lastLaunchedEpochMs = 1766500000000L,
                    playTimeMinutes = 65
                )
            ),
            collections = listOf(
                BackupCollection(
                    id = "col_rpg",
                    name = "Best RPGs",
                    isPinnedToHome = true,
                    createdAtEpochMs = 1766505000000L,
                    itemKeys = listOf("game:snes_abc", "app:com.valvesoftware.steamlink")
                )
            ),
            customEmulators = listOf(
                BackupCustomEmulator(
                    id = "custom_psx_1",
                    consoleId = "psx",
                    displayName = "My PSX Emu",
                    packageName = "org.example.psx",
                    activityName = "org.example.psx.Main",
                    launchAction = "android.intent.action.VIEW",
                    extraArgsJson = """{"strategy":"CUSTOM","customUriExtraKey":"ROM"}""",
                    isDefault = true
                )
            )
        )

        val encoded = LauncherBackupCodec.encode(payload)
        assertFalse(encoded.contains("rommApiToken"))
        assertFalse(encoded.contains("raApiKey"))
        assertFalse(encoded.contains("steamGridDbApiKey"))

        val decoded = LauncherBackupCodec.decode(encoded).getOrThrow()
        assertEquals(payload, decoded)
    }

    @Test
    fun decodesLegacyV1BackupCleanly() {
        val v1Json = """
            {
              "schemaVersion": 1,
              "exportedAtEpochMs": 1766520000000,
              "appVersionName": "0.1.0-alpha.6",
              "preferences": {
                "screenMode": "AUTO",
                "swapDisplays": false,
                "showPreviewPlaceholders": true,
                "hapticsEnabled": true,
                "includePrereleases": true,
                "rommBaseUrl": "https://romm.example.com",
                "raUsername": "OldUser"
              },
              "emulatorDefaults": {"snes": "snes_ra64"},
              "games": [
                {
                  "id": "snes_1",
                  "consoleId": "snes",
                  "title": "Super Metroid",
                  "isFavorite": true,
                  "playTimeMinutes": 90,
                  "lastPlayedEpochMs": 1766500000000,
                  "description": "SNES Classic",
                  "releaseYear": 1994
                }
              ],
              "appShortcuts": []
            }
        """.trimIndent()

        val decoded = LauncherBackupCodec.decode(v1Json).getOrThrow()
        assertEquals(1, decoded.schemaVersion)
        assertEquals("Super Metroid", decoded.games.single().title)
        assertEquals("", decoded.games.single().notes)
        assertEquals("OBSIDIAN_GLASS", decoded.preferences.themePack)
        assertFalse(decoded.preferences.ambientBgmEnabled)
        assertEquals("BALANCED", decoded.preferences.layoutDensity)
        assertEquals("FULL", decoded.preferences.heroStageMode)
        assertTrue(decoded.preferences.immersiveModeEnabled)
        assertTrue(decoded.collections.isEmpty())
        assertTrue(decoded.customEmulators.isEmpty())
    }

    @Test
    fun decodesAlpha8V2BackupWithoutPass4BFieldsCleanly() {
        val alpha8Json = """
            {
              "schemaVersion": 2,
              "exportedAtEpochMs": 1766525000000,
              "appVersionName": "0.1.0-alpha.8",
              "preferences": {
                "screenMode": "REAL_DUAL_DISPLAY",
                "swapDisplays": false,
                "showPreviewPlaceholders": false,
                "hapticsEnabled": true,
                "includePrereleases": true,
                "rommBaseUrl": "",
                "raUsername": ""
              },
              "emulatorDefaults": {},
              "games": [],
              "appShortcuts": [],
              "collections": [],
              "customEmulators": []
            }
        """.trimIndent()

        val decoded = LauncherBackupCodec.decode(alpha8Json).getOrThrow()
        assertEquals(2, decoded.schemaVersion)
        assertEquals("OBSIDIAN_GLASS", decoded.preferences.themePack)
        assertEquals("OBSIDIAN_TACTILE", decoded.preferences.uiSoundPack)
        assertEquals(0.80f, decoded.preferences.uiSfxVolume, 0.001f)
        assertFalse(decoded.preferences.ambientBgmEnabled)
        assertEquals(0.35f, decoded.preferences.ambientBgmVolume, 0.001f)
        assertEquals("BALANCED", decoded.preferences.layoutDensity)
        assertEquals("FULL", decoded.preferences.heroStageMode)
        assertTrue(decoded.preferences.bundleSavesWithBackup)
        assertTrue(decoded.preferences.immersiveModeEnabled)
    }

    @Test
    fun rejectsUnsupportedSchemaAndNonBackupJson() {
        val badSchema = """{"schemaVersion": 99, "preferences": {}}"""
        assertTrue(LauncherBackupCodec.decode(badSchema).isFailure)

        val notObject = """["invalid"]"""
        assertTrue(LauncherBackupCodec.decode(notObject).isFailure)

        val missingPrefs = """{"schemaVersion": 1}"""
        assertTrue(LauncherBackupCodec.decode(missingPrefs).isFailure)
    }
}
