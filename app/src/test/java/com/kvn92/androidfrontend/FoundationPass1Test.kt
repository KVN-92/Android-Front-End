package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.EmulatorCyclingPolicy
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.EsdeGamelistParser
import com.kvn92.androidfrontend.core.system.LauncherBackupCodec
import com.kvn92.androidfrontend.core.system.LauncherBackupPayload
import com.kvn92.androidfrontend.core.system.BackupPreferencesSnapshot
import com.kvn92.androidfrontend.core.system.RomMergeHelper
import com.kvn92.androidfrontend.core.system.ShortcutRomParser
import com.kvn92.androidfrontend.core.system.StorageUriUtils
import com.kvn92.androidfrontend.data.model.GameStorageSource
import com.kvn92.androidfrontend.data.model.RomDownloadTarget
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FoundationPass1Test {

    @Test
    fun `esde gamelist parser decodes cdata entities dates and matches stems`() {
        val xml = """
            <?xml version="1.0"?>
            <gameList>
              <game>
                <path>./Chrono Trigger (USA).sfc</path>
                <name><![CDATA[Chrono Trigger & Friends]]></name>
                <desc>Time-traveling &quot;classic&quot; RPG &#x2014; unforgettable.</desc>
                <releasedate>19950811T000000</releasedate>
                <image>./downloaded_media/snes/covers/Chrono Trigger (USA).png</image>
                <marquee>./downloaded_media/snes/marquees/Chrono Trigger (USA).png</marquee>
                <video>./downloaded_media/snes/videos/Chrono Trigger (USA).mp4</video>
                <manual>./downloaded_media/snes/manuals/Chrono Trigger (USA).pdf</manual>
                <developer>Square</developer>
              </game>
            </gameList>
        """.trimIndent()

        val entries = EsdeGamelistParser.parse(xml)
        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals("Chrono Trigger & Friends", entry.name)
        assertEquals("Time-traveling \"classic\" RPG \u2014 unforgettable.", entry.description)
        assertEquals(1995, entry.releaseYear)
        assertEquals("Square", entry.developer)

        val lookup = EsdeGamelistParser.buildLookupMap(entries)
        assertNotNull(EsdeGamelistParser.findMatch(lookup, "Chrono Trigger (USA).sfc", "Chrono Trigger (USA)"))
        assertNotNull(EsdeGamelistParser.findMatch(lookup, "chrono trigger (usa).zip", "Chrono Trigger (USA)"))
        assertNull(EsdeGamelistParser.findMatch(lookup, "EarthBound.sfc", "EarthBound"))

        assertEquals(1998, EsdeGamelistParser.parseReleaseYear("1998"))
        assertEquals(2001, EsdeGamelistParser.parseReleaseYear("Nov 2001"))
        assertNull(EsdeGamelistParser.parseReleaseYear("unknown"))

        assertTrue(EsdeGamelistParser.isFallbackAutoDescription(""))
        assertTrue(EsdeGamelistParser.isFallbackAutoDescription("SNES ROM • Chrono Trigger.sfc"))
        assertFalse(EsdeGamelistParser.isFallbackAutoDescription("A grand time-traveling RPG."))
    }

    @Test
    fun `saf tree uri helper resolves primary and sd roots and blocks traversal`() {
        val primary = StorageUriUtils.resolveDirectFileFromSafTreeUri(
            "content://com.android.externalstorage.documents/tree/primary%3AROMs%2FMy%20Games"
        )
        assertEquals(File("/storage/emulated/0/ROMs/My Games"), primary)

        val sdCard = StorageUriUtils.resolveDirectFileFromSafTreeUri(
            "content://com.android.externalstorage.documents/tree/1234-ABCD%3AEmulation%2Froms"
        )
        assertEquals(File("/storage/1234-ABCD/Emulation/roms"), sdCard)

        assertNull(
            StorageUriUtils.resolveDirectFileFromSafTreeUri(
                "content://com.android.externalstorage.documents/tree/primary%3A..%2Fsecret"
            )
        )
        assertNull(
            StorageUriUtils.resolveDirectFileFromSafTreeUri(
                "content://com.example.other/tree/primary%3AROMs"
            )
        )
    }

    @Test
    fun `rom merge helper normalizes keys and preserves offline secondary games only when unmounted`() {
        val k1 = RomMergeHelper.normalizeMergeKey("SNES", "Super Mario World!")
        val k2 = RomMergeHelper.normalizeMergeKey("snes", "super mario world")
        assertEquals(k1, k2)

        assertTrue(
            RomMergeHelper.shouldPreserveOfflineSecondaryGame(
                existingStorageSource = GameStorageSource.SECONDARY,
                hasConfiguredSecondary = true,
                secondaryWasUnreadable = true
            )
        )
        assertFalse(
            RomMergeHelper.shouldPreserveOfflineSecondaryGame(
                existingStorageSource = GameStorageSource.SECONDARY,
                hasConfiguredSecondary = true,
                secondaryWasUnreadable = false
            )
        )
        assertFalse(
            RomMergeHelper.shouldPreserveOfflineSecondaryGame(
                existingStorageSource = GameStorageSource.INTERNAL,
                hasConfiguredSecondary = true,
                secondaryWasUnreadable = true
            )
        )
    }

    @Test
    fun `shortcut parsers handle psvita title ids and pc shortcut files`() {
        assertEquals(
            "PCSE00120",
            ShortcutRomParser.parseVitaTitleId("# comment\npcse00120\n")
        )
        assertEquals(
            "PCSA00017",
            ShortcutRomParser.parseVitaTitleId("PCSA00017 Persona 4")
        )
        assertNull(ShortcutRomParser.parseVitaTitleId("# only comments"))

        val pcSpec = ShortcutRomParser.parsePcShortcut(
            """
            # Windows shortcut
            package=com.winlator.cmod
            shortcut=Hollow Knight
            container=1
            steamAppId=367520
            """.trimIndent()
        )
        assertEquals("com.winlator.cmod", pcSpec.packageName)
        assertEquals("Hollow Knight", pcSpec.shortcutName)
        assertEquals("1", pcSpec.containerId)
        assertEquals("367520", pcSpec.steamAppId)

        assertEquals("620", ShortcutRomParser.parsePcShortcut("620").steamAppId)
        assertEquals("Portal 2", ShortcutRomParser.parsePcShortcut("Portal 2").shortcutName)
    }

    @Test
    fun `emulator cycling prefers installed options when two or more are installed`() {
        data class Opt(val id: String, val installed: Boolean)
        val twoInstalled = listOf(
            Opt("a", installed = true),
            Opt("b", installed = true),
            Opt("c", installed = false)
        )
        assertEquals(
            "b",
            EmulatorCyclingPolicy.nextOption(twoInstalled, "a", forward = true, { it.id }, { it.installed })?.id
        )
        assertEquals(
            "a",
            EmulatorCyclingPolicy.nextOption(twoInstalled, "b", forward = true, { it.id }, { it.installed })?.id
        )
        assertEquals(
            "b",
            EmulatorCyclingPolicy.nextOption(twoInstalled, "a", forward = false, { it.id }, { it.installed })?.id
        )

        val oneInstalled = listOf(
            Opt("a", installed = true),
            Opt("b", installed = false),
            Opt("c", installed = false)
        )
        assertEquals(
            "b",
            EmulatorCyclingPolicy.nextOption(oneInstalled, "a", forward = true, { it.id }, { it.installed })?.id
        )
    }

    @Test
    fun `every one of the 52 catalog consoles has at least one emulator preset`() {
        val catalog = BuiltInConsoleCatalog()
        val consoleIds = catalog.allSpecs().map { it.info.id }.toSet()
        assertEquals(52, consoleIds.size)

        consoleIds.forEach { consoleId ->
            val presets = EmulatorPresetCatalog.presetsForConsole(consoleId)
            assertTrue("Missing emulator preset for console '$consoleId'", presets.isNotEmpty())
        }
        EmulatorPresetCatalog.allPresets.forEach { preset ->
            assertTrue(
                "Preset '${preset.id}' references unknown console '${preset.consoleId}'",
                preset.consoleId in consoleIds
            )
        }
    }

    @Test
    fun `backup codec round-trips romDownloadTarget and defaults older backups to INTERNAL`() {
        val payload = LauncherBackupPayload(
            exportedAtEpochMs = 1_700_000_000_000L,
            appVersionName = "0.1.0-alpha.14",
            preferences = BackupPreferencesSnapshot(
                screenMode = "AUTO",
                swapDisplays = false,
                showPreviewPlaceholders = false,
                hapticsEnabled = true,
                includePrereleases = true,
                rommBaseUrl = "",
                raUsername = "",
                romDownloadTarget = RomDownloadTarget.SECONDARY_SD.name
            ),
            emulatorDefaults = emptyMap(),
            games = emptyList(),
            appShortcuts = emptyList()
        )
        val encoded = LauncherBackupCodec.encode(payload)
        val decoded = LauncherBackupCodec.decode(encoded).getOrThrow()
        assertEquals(RomDownloadTarget.SECONDARY_SD.name, decoded.preferences.romDownloadTarget)

        val legacyJson = encoded.replace(""""romDownloadTarget": "SECONDARY_SD",""", "")
            .replace(""""romDownloadTarget":"SECONDARY_SD",""", "")
            .replace(""",\s*"romDownloadTarget"\s*:\s*"SECONDARY_SD"""".toRegex(), "")
        val decodedLegacy = LauncherBackupCodec.decode(legacyJson).getOrThrow()
        assertEquals(RomDownloadTarget.INTERNAL.name, decodedLegacy.preferences.romDownloadTarget)
    }
}
