package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.RomHashEngine
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueuePolicy
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.remote.impl.RaCacheKeys
import com.kvn92.androidfrontend.data.remote.impl.RetroAchievementsJsonParser
import com.kvn92.androidfrontend.viewmodel.RommFilterHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FoundationPass2Test {

    private fun md5Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun `download queue policy handles restart recovery fifo ordering byte formatting and content range`() {
        assertEquals(DownloadQueueStatus.QUEUED, DownloadQueuePolicy.normalizeStatusOnRestart(DownloadQueueStatus.DOWNLOADING))
        assertEquals(DownloadQueueStatus.PAUSED, DownloadQueuePolicy.normalizeStatusOnRestart(DownloadQueueStatus.PAUSED))
        assertEquals(DownloadQueueStatus.FAILED, DownloadQueuePolicy.normalizeStatusOnRestart(DownloadQueueStatus.FAILED))
        assertEquals(DownloadQueueStatus.COMPLETED, DownloadQueuePolicy.normalizeStatusOnRestart(DownloadQueueStatus.COMPLETED))

        val items = listOf(
            DownloadQueueItem("a", "a", "1", "snes", "Game A", "a.sfc", "file:///", "INTERNAL", status = DownloadQueueStatus.PAUSED, createdAtEpochMs = 10L),
            DownloadQueueItem("b", "b", "2", "snes", "Game B", "b.sfc", "file:///", "INTERNAL", status = DownloadQueueStatus.QUEUED, createdAtEpochMs = 30L),
            DownloadQueueItem("c", "c", "3", "snes", "Game C", "c.sfc", "file:///", "INTERNAL", status = DownloadQueueStatus.QUEUED, createdAtEpochMs = 20L)
        )
        assertEquals("c", DownloadQueuePolicy.selectNextQueued(items)?.id)

        assertEquals("512 B", DownloadQueuePolicy.formatByteCount(512L))
        assertEquals("2.0 KB", DownloadQueuePolicy.formatByteCount(2048L))
        assertEquals("1.5 MB", DownloadQueuePolicy.formatByteCount(1_572_864L))
        assertEquals("2.00 GB", DownloadQueuePolicy.formatByteCount(2L * 1024L * 1024L * 1024L))

        assertEquals(500L, DownloadQueuePolicy.parseContentRangeTotal("bytes 100-199/500"))
        assertNull(DownloadQueuePolicy.parseContentRangeTotal("bytes 0-99/*"))
        assertNull(DownloadQueuePolicy.parseContentRangeTotal("invalid"))
        assertNull(DownloadQueuePolicy.parseContentRangeTotal(null))
    }

    @Test
    fun `rom hash engine strips nes fds snes atari7800 and lynx headers`() {
        val payload = ByteArray(1024) { (it * 7).toByte() }
        val expected = md5Hex(payload)

        // NES 16-byte iNES header
        val nesHeader = byteArrayOf(0x4E, 0x45, 0x53, 0x1A) + ByteArray(12) { 0x01 }
        assertEquals(expected, RomHashEngine.computeStreamHash("nes", "mario.nes", ByteArrayInputStream(nesHeader + payload)))

        // FDS 16-byte header
        val fdsHeader = byteArrayOf(0x46, 0x44, 0x53, 0x1A) + ByteArray(12) { 0x02 }
        assertEquals(expected, RomHashEngine.computeStreamHash("fds", "zelda.fds", ByteArrayInputStream(fdsHeader + payload)))

        // SNES 512-byte copier header (known size AND unknown size path)
        val snesHeader = ByteArray(512) { 0x05 }
        val snesWithHeader = snesHeader + payload
        assertEquals(
            expected,
            RomHashEngine.computeStreamHash("snes", "ct.sfc", ByteArrayInputStream(snesWithHeader), knownSizeBytes = snesWithHeader.size.toLong())
        )
        assertEquals(
            expected,
            RomHashEngine.computeStreamHash("snes", "ct.sfc", ByteArrayInputStream(snesWithHeader), knownSizeBytes = null)
        )

        // Atari 7800 128-byte header
        val a78Header = byteArrayOf(0x01) + "ATARI7800".toByteArray(Charsets.US_ASCII) + ByteArray(118) { 0x03 }
        assertEquals(expected, RomHashEngine.computeStreamHash("atari7800", "game.a78", ByteArrayInputStream(a78Header + payload)))

        // Atari Lynx 64-byte header
        val lynxHeader = "LYNX\u0000".toByteArray(Charsets.US_ASCII) + ByteArray(59) { 0x04 }
        assertEquals(expected, RomHashEngine.computeStreamHash("atarilynx", "game.lnx", ByteArrayInputStream(lynxHeader + payload)))
    }

    @Test
    fun `rom hash engine normalizes n64 z64 v64 and n64 endianness identically`() {
        val z64 = ByteArray(16)
        z64[0] = 0x80.toByte()
        z64[1] = 0x37.toByte()
        z64[2] = 0x12.toByte()
        z64[3] = 0x40.toByte()
        for (i in 4 until z64.size) z64[i] = (i + 10).toByte()

        // Byte-swapped (.v64)
        val v64 = z64.copyOf()
        var i = 0
        while (i + 1 < v64.size) {
            val tmp = v64[i]; v64[i] = v64[i + 1]; v64[i + 1] = tmp
            i += 2
        }

        // Word-swapped (.n64)
        val n64 = z64.copyOf()
        i = 0
        while (i + 3 < n64.size) {
            val b0 = n64[i]; val b1 = n64[i + 1]
            n64[i] = n64[i + 3]; n64[i + 1] = n64[i + 2]
            n64[i + 2] = b1; n64[i + 3] = b0
            i += 4
        }

        val expected = md5Hex(z64)
        assertEquals(expected, RomHashEngine.computeStreamHash("n64", "sm64.z64", ByteArrayInputStream(z64)))
        assertEquals(expected, RomHashEngine.computeStreamHash("n64", "sm64.v64", ByteArrayInputStream(v64)))
        assertEquals(expected, RomHashEngine.computeStreamHash("n64", "sm64.n64", ByteArrayInputStream(n64)))
    }

    @Test
    fun `rom hash engine hashes zip entry arcade stem and skips unsupported disc systems`() {
        val romBytes = ByteArray(256) { (it * 3).toByte() }
        val nesHeader = byteArrayOf(0x4E, 0x45, 0x53, 0x1A) + ByteArray(12)
        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            zos.putNextEntry(ZipEntry("readme.txt"))
            zos.write("hello".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("game.nes"))
            zos.write(nesHeader + romBytes)
            zos.closeEntry()
        }
        assertEquals(
            md5Hex(romBytes),
            RomHashEngine.computeStreamHash("nes", "game.zip", ByteArrayInputStream(zipOut.toByteArray()))
        )

        assertEquals(
            md5Hex("mslug".toByteArray(Charsets.UTF_8)),
            RomHashEngine.computeStreamHash("arcade", "Mslug.zip", ByteArrayInputStream(ByteArray(0)))
        )
        assertEquals(
            md5Hex("kof98".toByteArray(Charsets.UTF_8)),
            RomHashEngine.computeArcadeNameHash("/roms/neogeo/KOF98.zip")
        )

        assertFalse(RomHashEngine.isHashSupportedForConsole("ps2"))
        assertNull(RomHashEngine.computeStreamHash("switch", "game.nsp", ByteArrayInputStream(romBytes)))
    }

    @Test
    fun `ra parser extracts hashes matches by md5 and normalizes cache keys`() {
        val json = """
            [
              {
                "ID": 319,
                "Title": "Chrono Trigger",
                "ConsoleID": 3,
                "NumAchievements": 64,
                "Points": 500,
                "Hashes": ["a1b2c3d4e5f6", "AABBCCDDEEFF"]
              }
            ]
        """.trimIndent()
        val catalog = RetroAchievementsJsonParser.parseConsoleGameList(json)
        assertEquals(1, catalog.size)
        assertEquals(listOf("a1b2c3d4e5f6", "aabbccddeeff"), catalog[0].hashes)
        assertNotNull(RetroAchievementsJsonParser.matchCatalogGameByHash(catalog, "AABBCCDDEEFF"))
        assertNull(RetroAchievementsJsonParser.matchCatalogGameByHash(catalog, "000000000000"))

        assertEquals("profile:playerone", RaCacheKeys.profileKey("  PlayerOne "))
        assertEquals("catalog:3", RaCacheKeys.consoleCatalogKey(3))
        assertEquals("checklist:playerone:319", RaCacheKeys.checklistKey("PlayerOne", " 319 "))
    }

    @Test
    fun `romm filter helper builds sorted console chips and filters cleanly`() {
        val games = listOf(
            GameItem("1", "snes", "Chrono Trigger"),
            GameItem("2", "gba", "Metroid Fusion"),
            GameItem("3", "snes", "EarthBound")
        )
        val filters = RommFilterHelper.buildFilters(games, mapOf("snes" to "SNES", "gba" to "GBA"))
        assertEquals(3, filters.size)
        assertNull(filters[0].consoleId)
        assertEquals("All", filters[0].label)
        assertEquals(3, filters[0].count)
        assertEquals("GBA", filters[1].label)
        assertEquals(1, filters[1].count)
        assertEquals("SNES", filters[2].label)
        assertEquals(2, filters[2].count)

        assertTrue(RommFilterHelper.applyFilter(games, null).size == 3)
        assertEquals(listOf("1", "3"), RommFilterHelper.applyFilter(games, "snes").map { it.id })
    }
}
