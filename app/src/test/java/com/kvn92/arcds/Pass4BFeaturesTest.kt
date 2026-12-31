package com.kvn92.arcds

import androidx.compose.ui.graphics.Color
import com.kvn92.arcds.core.audio.AmbientSynthLoopGenerator
import com.kvn92.arcds.core.cache.ArtworkDiskCache
import com.kvn92.arcds.core.system.SaveFolderRegistryCodec
import com.kvn92.arcds.core.system.SaveZipManifest
import com.kvn92.arcds.core.system.SaveZipManifestCodec
import com.kvn92.arcds.core.system.SaveZipManifestEntry
import com.kvn92.arcds.core.system.VideoSnapMatcher
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.LayoutDensityPreset
import com.kvn92.arcds.data.model.SaveFolderEntry
import com.kvn92.arcds.data.model.UiSoundPack
import com.kvn92.arcds.data.remote.impl.LibretroThumbnailUrlBuilder
import com.kvn92.arcds.data.remote.impl.SteamGridJsonParser
import com.kvn92.arcds.ui.audio.ConsoleWaveforms
import com.kvn92.arcds.ui.theme.ConsoleThemeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs

class Pass4BFeaturesTest {

    @Test
    fun themeCatalogCoversThreeThemesWithLegacyMigration() {
        assertEquals(3, ConsoleThemePack.entries.size)
        ConsoleThemePack.entries.forEach { pack ->
            val tokens = ConsoleThemeCatalog.forPack(pack)
            assertEquals(pack, tokens.pack)
            assertTrue(tokens.primaryAccent.alpha > 0f)
        }

        val oled = ConsoleThemeCatalog.forPack(ConsoleThemePack.OLED)
        assertEquals(Color(0xFF000000), oled.background)
        assertTrue(oled.isOled)
        assertFalse(oled.isLight)

        val dark = ConsoleThemeCatalog.forPack(ConsoleThemePack.DARK)
        assertEquals(Color(0xFF070A10), dark.background)
        assertFalse(dark.isOled)
        assertFalse(dark.isLight)

        val light = ConsoleThemeCatalog.forPack(ConsoleThemePack.LIGHT)
        assertEquals(Color(0xFFF2F5F9), light.background)
        assertTrue(light.isLight)
        assertEquals(Color(0xFF0F172A), light.textPrimary)

        assertEquals(ConsoleThemePack.OLED, ConsoleThemePack.fromStored("OLED_PITCH_BLACK"))
        assertEquals(ConsoleThemePack.OLED, ConsoleThemePack.fromStored("OLED"))
        assertEquals(ConsoleThemePack.LIGHT, ConsoleThemePack.fromStored("LIGHT"))
        assertEquals(ConsoleThemePack.DARK, ConsoleThemePack.fromStored("OBSIDIAN_GLASS"))
        assertEquals(ConsoleThemePack.DARK, ConsoleThemePack.fromStored("XMB_SILK_WAVE"))
        assertEquals(ConsoleThemePack.DARK, ConsoleThemePack.fromStored("HANDHELD_MINIMAL"))
        assertEquals(ConsoleThemePack.DARK, ConsoleThemePack.fromStored("RETRO_CRT_GLOW"))
        assertEquals(ConsoleThemePack.DARK, ConsoleThemePack.fromStored(null))
    }

    @Test
    fun layoutDensityProgressesFromCozyToCompact() {
        assertTrue(LayoutDensityPreset.COZY.compactGridColumns < LayoutDensityPreset.BALANCED.compactGridColumns)
        assertTrue(LayoutDensityPreset.BALANCED.compactGridColumns < LayoutDensityPreset.COMPACT.compactGridColumns)
        assertTrue(LayoutDensityPreset.COZY.cardArtHeightDp > LayoutDensityPreset.BALANCED.cardArtHeightDp)
        assertTrue(LayoutDensityPreset.BALANCED.cardArtHeightDp > LayoutDensityPreset.COMPACT.cardArtHeightDp)
        assertTrue(LayoutDensityPreset.COZY.homeCardWidthDp > LayoutDensityPreset.COMPACT.homeCardWidthDp)
    }

    @Test
    fun soundPacksGenerateDistinctNonClippingWaveformsAndMuteReturnsEmpty() {
        val activePacks = UiSoundPack.entries.filter { it != UiSoundPack.MUTED }
        assertEquals(8, activePacks.size)

        val ticks = activePacks.associateWith { ConsoleWaveforms.generateFocusTick(1.0f, it) }
        val confirms = activePacks.associateWith { ConsoleWaveforms.generateConfirmChime(it) }
        val backs = activePacks.associateWith { ConsoleWaveforms.generateBackChime(it) }
        val swooshes = activePacks.associateWith { ConsoleWaveforms.generateBladeSwoosh(rising = true, pack = it) }

        for (pack in activePacks) {
            for (wave in listOf(ticks[pack]!!, confirms[pack]!!, backs[pack]!!, swooshes[pack]!!)) {
                assertTrue("Expected non-empty waveform for $pack", wave.isNotEmpty())
                assertTrue("Expected non-clipping waveform for $pack", wave.maxOf { abs(it.toInt()) } < Short.MAX_VALUE)
            }
        }
        for (i in activePacks.indices) {
            for (j in i + 1 until activePacks.size) {
                val a = activePacks[i]
                val b = activePacks[j]
                assertFalse("Ticks must differ: $a vs $b", ticks[a]!!.contentEquals(ticks[b]!!))
                assertFalse("Confirms must differ: $a vs $b", confirms[a]!!.contentEquals(confirms[b]!!))
                assertFalse("Backs must differ: $a vs $b", backs[a]!!.contentEquals(backs[b]!!))
                assertFalse("Swooshes must differ: $a vs $b", swooshes[a]!!.contentEquals(swooshes[b]!!))
            }
        }

        assertEquals(0, ConsoleWaveforms.generateFocusTick(1.0f, UiSoundPack.MUTED).size)
        assertEquals(0, ConsoleWaveforms.generateConfirmChime(UiSoundPack.MUTED).size)
        assertEquals(0, ConsoleWaveforms.generateBackChime(UiSoundPack.MUTED).size)
        assertEquals(0, ConsoleWaveforms.generateBladeSwoosh(rising = true, pack = UiSoundPack.MUTED).size)
    }

    @Test
    fun ambientSynthLoopIsSeamlessAndNonClipping() {
        val pcm = AmbientSynthLoopGenerator.generateSeamlessPadLoopPcm(durationSeconds = 24)
        assertEquals(AmbientSynthLoopGenerator.SAMPLE_RATE * 24, pcm.size)
        val peak = pcm.maxOf { abs(it.toInt()) }
        assertTrue("Expected audible pad (peak=$peak)", peak > 500)
        assertTrue("Expected non-clipping pad (peak=$peak)", peak < Short.MAX_VALUE)
        assertTrue(
            "Expected seamless loop wrap (start=${pcm.first()}, end=${pcm.last()})",
            abs(pcm.first().toInt() - pcm.last().toInt()) < 600
        )

        // Verify harmonic evolution between chord bar 0 and chord bar 2 (not a single flat drone)
        val barSamples = AmbientSynthLoopGenerator.SAMPLE_RATE * 6
        val windowLen = AmbientSynthLoopGenerator.SAMPLE_RATE
        val bar0Offset = AmbientSynthLoopGenerator.SAMPLE_RATE * 2
        val bar2Offset = barSamples * 2 + AmbientSynthLoopGenerator.SAMPLE_RATE * 2
        var meanAbsDiff = 0.0
        for (i in 0 until windowLen) {
            meanAbsDiff += abs(pcm[bar0Offset + i].toInt() - pcm[bar2Offset + i].toInt())
        }
        meanAbsDiff /= windowLen
        assertTrue("Expected bar 0 and bar 2 to evolve harmonically (meanAbsDiff=$meanAbsDiff)", meanAbsDiff > 150.0)
    }

    @Test
    fun libretroScreenshotUrlsAndSteamGridJsonParserWorkCorrectly() {
        val snaps = LibretroThumbnailUrlBuilder.candidateScreenshotUrls(
            libretroSystemName = "Sony - PlayStation",
            gameTitle = "Final Fantasy VII"
        )
        assertTrue(snaps.isNotEmpty())
        assertTrue(snaps.all { it.contains("/Named_Snaps/") })

        val searchJson = """{"success":true,"data":[{"id":12345,"name":"Chrono Trigger"}]}"""
        assertEquals(12345, SteamGridJsonParser.parseFirstGameId(searchJson))

        val logosJson = """{"success":true,"data":[{"url":"https://cdn.example.com/logo1.png"},{"url":"http://cdn.example.com/logo2.png"},{"url":"invalid"}]}"""
        assertEquals(
            listOf("https://cdn.example.com/logo1.png", "http://cdn.example.com/logo2.png"),
            SteamGridJsonParser.parseAssetUrls(logosJson)
        )

        assertNull(SteamGridJsonParser.parseFirstGameId("{}"))
        assertNull(SteamGridJsonParser.parseFirstGameId("not-json"))
        assertTrue(SteamGridJsonParser.parseAssetUrls("""{"data":[]}""").isEmpty())
    }

    @Test
    fun videoSnapMatcherPrefersExactAndMp4AndIgnoresUnsupportedExtensions() {
        assertTrue(VideoSnapMatcher.isSupportedVideoFile("game.mp4"))
        assertTrue(VideoSnapMatcher.isSupportedVideoFile("game.WEBM"))
        assertTrue(VideoSnapMatcher.isSupportedVideoFile("game.mkv"))
        assertFalse(VideoSnapMatcher.isSupportedVideoFile("game.png"))

        val match = VideoSnapMatcher.findBestMatch(
            gameTitle = "Super Metroid (USA)",
            candidateFileNames = listOf(
                "Super Metroid.mkv",
                "Super Metroid.mp4",
                "Super Mario World.mp4",
                "Super Metroid.png"
            )
        )
        assertEquals("Super Metroid.mp4", match)
    }

    @Test
    fun customArtworkUriHelperDistinguishesUserPickedFiles() {
        assertTrue(ArtworkDiskCache.isCustomArtworkUri("file:///data/user/0/app/files/artwork_cache/custom_abcdef.img"))
        assertFalse(ArtworkDiskCache.isCustomArtworkUri("file:///data/user/0/app/files/artwork_cache/abcdef.img"))
        assertFalse(ArtworkDiskCache.isCustomArtworkUri("https://example.com/custom_abcdef.img"))
        assertFalse(ArtworkDiskCache.isCustomArtworkUri(null))
    }

    @Test
    fun saveFolderRegistryAndZipManifestCodecsProtectAgainstZipSlip() {
        val entries = listOf(
            SaveFolderEntry(id = "save_ra", label = "RetroArch Saves", treeUri = "content://tree/ra", consoleId = "snes"),
            SaveFolderEntry(id = "save_psx", label = "DuckStation Memcards", treeUri = "content://tree/psx")
        )
        val encodedFolders = SaveFolderRegistryCodec.encode(entries)
        assertEquals(entries, SaveFolderRegistryCodec.decode(encodedFolders))

        assertNull(SaveZipManifestCodec.sanitizeEntryPath("../evil.sav"))
        assertNull(SaveZipManifestCodec.sanitizeEntryPath("saves/../../evil.sav"))
        assertNull(SaveZipManifestCodec.sanitizeEntryPath("/abs/path.sav"))
        assertNull(SaveZipManifestCodec.sanitizeEntryPath("saves\\windows.sav"))
        assertNull(SaveZipManifestCodec.sanitizeEntryPath("./dot.sav"))
        assertNull(SaveZipManifestCodec.sanitizeEntryPath("saves//double.sav"))
        assertEquals("saves/save_ra/snes/zelda.srm", SaveZipManifestCodec.sanitizeEntryPath("saves/save_ra/snes/zelda.srm"))

        val manifest = SaveZipManifest(
            schemaVersion = 1,
            exportedAtEpochMs = 1766530000000L,
            folders = listOf(SaveZipManifestEntry("save_ra", "RetroArch Saves", "snes"))
        )
        val manifestJson = SaveZipManifestCodec.encodeManifest(manifest)
        val decodedManifest = SaveZipManifestCodec.decodeManifest(manifestJson).getOrThrow()
        assertEquals(manifest, decodedManifest)

        val payload = linkedMapOf(
            SaveZipManifestCodec.MANIFEST_ENTRY_NAME to manifestJson.toByteArray(Charsets.UTF_8),
            "saves/save_ra/zelda.srm" to byteArrayOf(1, 2, 3, 4)
        )
        val zipBytes = SaveZipManifestCodec.writeInMemoryZip(payload)
        val extracted = SaveZipManifestCodec.readInMemoryZip(zipBytes).getOrThrow()
        assertEquals(2, extracted.size)
        assertNotNull(extracted["saves/save_ra/zelda.srm"])
        assertTrue(byteArrayOf(1, 2, 3, 4).contentEquals(extracted["saves/save_ra/zelda.srm"]))

        // Build malicious ZIP containing Zip-Slip traversal and ensure rejection
        val badOut = ByteArrayOutputStream()
        ZipOutputStream(badOut).use { zos ->
            zos.putNextEntry(ZipEntry("saves/../../escape.sav"))
            zos.write(byteArrayOf(9, 9))
            zos.closeEntry()
        }
        assertTrue(SaveZipManifestCodec.readInMemoryZip(badOut.toByteArray()).isFailure)
    }
}
