package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.BackupAppShortcut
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
    fun roundTripsBackupAndExcludesSecrets() {
        val payload = LauncherBackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = 1766520000000L,
            appVersionName = "0.1.0-alpha.6",
            preferences = BackupPreferencesSnapshot(
                screenMode = "AUTO",
                swapDisplays = true,
                showPreviewPlaceholders = false,
                hapticsEnabled = true,
                includePrereleases = true,
                rommBaseUrl = "https://romm.example.com",
                raUsername = "PlayerOne"
            ),
            emulatorDefaults = mapOf("snes" to "snes_ra64", "psx" to "psx_duckstation"),
            games = listOf(
                BackupGameMetadata(
                    id = "snes_abc",
                    consoleId = "snes",
                    title = "Chrono Trigger",
                    isFavorite = true,
                    playTimeMinutes = 145,
                    lastPlayedEpochMs = 1766510000000L,
                    description = "Classic RPG",
                    releaseYear = 1995
                )
            ),
            appShortcuts = listOf(
                BackupAppShortcut(
                    packageName = "com.valvesoftware.steamlink",
                    activityName = "com.valvesoftware.steamlink.SteamShellActivity",
                    label = "Steam Link",
                    isGame = false,
                    isPinnedToHome = true,
                    lastLaunchedEpochMs = 1766500000000L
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
    fun rejectsUnsupportedSchemaAndNonBackupJson() {
        val badSchema = """{"schemaVersion": 99, "preferences": {}}"""
        assertTrue(LauncherBackupCodec.decode(badSchema).isFailure)

        val notObject = """["invalid"]"""
        assertTrue(LauncherBackupCodec.decode(notObject).isFailure)

        val missingPrefs = """{"schemaVersion": 1}"""
        assertTrue(LauncherBackupCodec.decode(missingPrefs).isFailure)
    }
}
