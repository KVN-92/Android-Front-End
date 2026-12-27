package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.data.remote.impl.RommJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RommClientTest {

    private val catalog = BuiltInConsoleCatalog()

    @Test
    fun normalizesUrlsAndResolvesRelativeCovers() {
        assertEquals("https://romm.example.com", RommJsonParser.normalizeBaseUrl("  romm.example.com/  "))
        assertEquals("http://192.168.1.10:8080", RommJsonParser.normalizeBaseUrl("HTTP://192.168.1.10:8080/"))
        assertEquals("https://192.168.1.50:8080", RommJsonParser.normalizeBaseUrl("https://192.168.1.50:8080/"))
        assertEquals("", RommJsonParser.normalizeBaseUrl("   "))

        assertEquals(
            "https://romm.example.com/assets/covers/12.jpg",
            RommJsonParser.resolveAssetUrl("https://romm.example.com/", "/assets/covers/12.jpg")
        )
        assertEquals(
            "http://192.168.1.50:8080/assets/covers/12.jpg",
            RommJsonParser.resolveAssetUrl("192.168.1.50:8080", "/assets/covers/12.jpg")
        )
        assertEquals(
            "https://cdn.example.com/cover.png",
            RommJsonParser.resolveAssetUrl("https://romm.example.com", "https://cdn.example.com/cover.png")
        )
        assertNull(RommJsonParser.resolveAssetUrl("https://romm.example.com", ""))
    }

    @Test
    fun normalizesPureIpAndLocalAddressesWithoutScheme() {
        // Pure IPv4 + port / no port / HTTPS ports
        assertEquals("http://192.168.1.50:8080", RommJsonParser.normalizeBaseUrl("192.168.1.50:8080"))
        assertEquals("http://10.0.0.12:3000", RommJsonParser.normalizeBaseUrl("  10.0.0.12:3000/  "))
        assertEquals("http://192.168.1.50", RommJsonParser.normalizeBaseUrl("192.168.1.50"))
        assertEquals("http://192.168.1.50:80", RommJsonParser.normalizeBaseUrl("192.168.1.50:80"))
        assertEquals("https://192.168.1.50:443", RommJsonParser.normalizeBaseUrl("192.168.1.50:443"))
        assertEquals("https://192.168.1.50:8443", RommJsonParser.normalizeBaseUrl("192.168.1.50:8443"))

        // Localhost, single-label, LAN suffix, IPv6, and domain with custom port
        assertEquals("http://localhost:8080", RommJsonParser.normalizeBaseUrl("localhost:8080"))
        assertEquals("http://romm.local:8080", RommJsonParser.normalizeBaseUrl("romm.local:8080"))
        assertEquals("http://nas:8080", RommJsonParser.normalizeBaseUrl("nas:8080"))
        assertEquals("http://[::1]:8080", RommJsonParser.normalizeBaseUrl("[::1]:8080"))
        assertEquals("http://romm.example.com:8080", RommJsonParser.normalizeBaseUrl("romm.example.com:8080"))

        // Helper edge cases
        assertEquals(true, RommJsonParser.hasExplicitScheme("http://192.168.1.50:8080"))
        assertEquals(true, RommJsonParser.hasExplicitScheme("HTTPS://romm.example.com"))
        assertEquals(false, RommJsonParser.hasExplicitScheme("192.168.1.50:8080"))
        assertEquals("https://192.168.1.50:8080", RommJsonParser.alternateSchemeUrl("http://192.168.1.50:8080"))
        assertEquals("http://romm.example.com", RommJsonParser.alternateSchemeUrl("https://romm.example.com/"))
        assertNull(RommJsonParser.alternateSchemeUrl("192.168.1.50:8080"))
        assertEquals(true, RommJsonParser.isIpv4Address("192.168.1.50"))
        assertEquals(false, RommJsonParser.isIpv4Address("999.1.1.1"))
        assertEquals(false, RommJsonParser.isIpv4Address("1.2.3"))
    }

    @Test
    fun encodesAndDecodesCloudRomUris() {
        val uri = RommJsonParser.buildCloudRomUri("42", "Chrono Trigger (USA).sfc")
        assertEquals("romm://42/Chrono%20Trigger%20%28USA%29.sfc", uri)

        val parsed = RommJsonParser.parseCloudRomUri(uri)
        assertNotNull(parsed)
        assertEquals("42", parsed?.first)
        assertEquals("Chrono Trigger (USA).sfc", parsed?.second)
        assertNull(RommJsonParser.parseCloudRomUri("content://tree/abc"))
    }

    @Test
    fun parsesPlatformsAndMapsToCatalogConsoles() {
        val json = """
            [
              {
                "id": 7,
                "slug": "snes",
                "fs_slug": "snes",
                "name": "Super Nintendo",
                "rom_count": 24,
                "url_logo": "/assets/snes.svg"
              },
              {
                "id": 99,
                "slug": "wonderswan",
                "fs_slug": "wonderswan",
                "name": "WonderSwan",
                "rom_count": 3
              },
              {
                "id": 100,
                "slug": "vectrex",
                "fs_slug": "vectrex",
                "name": "Vectrex",
                "rom_count": 2
              }
            ]
        """.trimIndent()

        val platforms = RommJsonParser.parsePlatforms(json, "https://romm.local", catalog)
        assertEquals(3, platforms.size)
        assertEquals("snes", platforms[0].consoleInfo.id)
        assertEquals(24, platforms[0].consoleInfo.gameCount)
        assertEquals("https://romm.local/assets/snes.svg", platforms[0].consoleInfo.logoUrl)
        assertEquals("wonderswan", platforms[1].consoleInfo.id)
        assertEquals(3, platforms[1].consoleInfo.gameCount)
        assertEquals("romm_vectrex", platforms[2].consoleInfo.id)
        assertEquals(2, platforms[2].consoleInfo.gameCount)
    }

    @Test
    fun parsesPaginatedV4AndLegacyV3RomResponses() {
        val paginatedJson = """
            {
              "total": 2,
              "items": [
                {
                  "id": 101,
                  "name": "Chrono Trigger",
                  "fs_name": "Chrono Trigger (USA).sfc",
                  "summary": "Time-traveling RPG classic.",
                  "path_cover_large": "/assets/covers/101.png",
                  "metadatum": {
                    "first_release_date": 794880000
                  }
                }
              ]
            }
        """.trimIndent()

        val v4Page = RommJsonParser.parseRoms(paginatedJson, "https://romm.local", "snes")
        assertEquals(2, v4Page.total)
        assertEquals(1, v4Page.items.size)
        val game = v4Page.items[0].gameItem
        assertEquals("romm_101", game.id)
        assertEquals("Chrono Trigger", game.title)
        assertEquals("https://romm.local/assets/covers/101.png", game.boxArtUrl)
        assertEquals(1995, game.releaseYear)
        assertEquals("romm://101/Chrono%20Trigger%20%28USA%29.sfc", game.romUri)

        val legacyArray = """[{"id": 5, "fs_name": "Tetris.gb"}]"""
        val v3Page = RommJsonParser.parseRoms(legacyArray, "https://romm.local", "gb")
        assertEquals(1, v3Page.total)
        assertEquals("Tetris", v3Page.items[0].gameItem.title)
    }
}
