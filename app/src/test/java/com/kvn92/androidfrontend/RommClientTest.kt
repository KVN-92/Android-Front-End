package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.data.remote.impl.RommJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun prefersSmallCoverForBrowsingAndLargeForDownloads() {
        val json = """
            {
              "total": 1,
              "items": [
                {
                  "id": 77,
                  "name": "Super Metroid",
                  "fs_name": "Super Metroid.sfc",
                  "url_cover": "/assets/covers/77_orig.png",
                  "path_cover_large": "/assets/covers/77_large.png",
                  "path_cover_small": "/assets/covers/77_small.png"
                }
              ]
            }
        """.trimIndent()
        val browse = RommJsonParser.parseRoms(json, "https://romm.local", "snes", preferSmallCover = true)
        assertEquals("https://romm.local/assets/covers/77_small.png", browse.items[0].gameItem.boxArtUrl)
        assertEquals("https://romm.local/assets/covers/77_large.png", browse.items[0].gameItem.heroArtUrl)

        val detail = RommJsonParser.parseRoms(json, "https://romm.local", "snes", preferSmallCover = false)
        assertEquals("https://romm.local/assets/covers/77_large.png", detail.items[0].gameItem.boxArtUrl)

        val noLargeJson = """
            {
              "items": [
                {
                  "id": 78,
                  "name": "EarthBound",
                  "fs_name": "EarthBound.sfc",
                  "url_cover": "/assets/covers/78_orig.png",
                  "path_cover_small": "/assets/covers/78_small.png"
                }
              ]
            }
        """.trimIndent()
        val detailFallback = RommJsonParser.parseRoms(noLargeJson, "https://romm.local", "snes", preferSmallCover = false)
        assertEquals("https://romm.local/assets/covers/78_orig.png", detailFallback.items[0].gameItem.boxArtUrl)
    }

    @Test
    fun filterLocalLibraryIsolatesLocalGamesCountsAndStripsRemoteBuiltInLogos() {
        val catalogById = catalog.allSpecs().associate { it.info.id to it.info }
        val dbConsoles = listOf(
            com.kvn92.androidfrontend.data.model.ConsoleInfo(
                id = "snes",
                name = "Super Nintendo",
                shortName = "SNES",
                releaseYear = 1990,
                manufacturer = "Nintendo",
                bio = "16-bit",
                logoUrl = "https://romm.local/assets/snes.svg",
                gameCount = 99
            ),
            com.kvn92.androidfrontend.data.model.ConsoleInfo(
                id = "nes",
                name = "NES",
                shortName = "NES",
                releaseYear = 1983,
                manufacturer = "Nintendo",
                bio = "8-bit",
                logoUrl = "file:///custom/nes.png",
                gameCount = 10
            ),
            com.kvn92.androidfrontend.data.model.ConsoleInfo(
                id = "gba",
                name = "Game Boy Advance",
                shortName = "GBA",
                releaseYear = 2001,
                manufacturer = "Nintendo",
                bio = "32-bit",
                logoUrl = "https://romm.local/assets/gba.svg",
                gameCount = 5
            ),
            com.kvn92.androidfrontend.data.model.ConsoleInfo(
                id = "romm_vectrex",
                name = "Vectrex",
                shortName = "VECT",
                releaseYear = 0,
                manufacturer = "RomM Library",
                bio = "Cloud only",
                gameCount = 2
            )
        )
        val dbGames = listOf(
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "local_snes_1",
                consoleId = "snes",
                title = "Super Metroid",
                romUri = "file:///roms/snes/Super%20Metroid.sfc",
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.INTERNAL
            ),
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "local_nes_1",
                consoleId = "nes",
                title = "Zelda",
                romUri = "content://sd/nes/Zelda.nes",
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.SECONDARY
            ),
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "local_psx_1",
                consoleId = "psx",
                title = "Xenogears",
                romUri = "file:///roms/psx/Xenogears.chd",
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.INTERNAL
            ),
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "romm_101",
                consoleId = "snes",
                title = "Chrono Trigger",
                romUri = "romm://101/Chrono%20Trigger.sfc",
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.CLOUD
            ),
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "cloud_flagged",
                consoleId = "gba",
                title = "Minish Cap",
                romUri = null,
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.CLOUD
            ),
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "romm_200",
                consoleId = "romm_vectrex",
                title = "Mine Storm",
                romUri = "romm://200/Mine%20Storm.vec",
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.CLOUD
            )
        )

        val (localConsoles, localGames) = com.kvn92.androidfrontend.core.system.LibraryQueryEngine.filterLocalLibrary(
            consoles = dbConsoles,
            games = dbGames,
            catalogConsolesById = catalogById
        )

        assertEquals(listOf("local_snes_1", "local_nes_1", "local_psx_1"), localGames.map { it.id })
        // Ordered chronologically: NES (1983), SNES (1990), synthesized PSX (1994) — GBA & romm_vectrex dropped
        assertEquals(listOf("nes", "snes", "psx"), localConsoles.map { it.id })
        assertEquals(1, localConsoles[0].gameCount)
        assertEquals("file:///custom/nes.png", localConsoles[0].logoUrl)
        assertEquals(1, localConsoles[1].gameCount)
        assertNull(localConsoles[1].logoUrl)
        assertEquals(1, localConsoles[2].gameCount)
    }

    @Test
    fun rommDeckHelperBuildsDecksMatchesInstalledAndFiltersProperly() {
        val cloudGames = listOf(
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "romm_1",
                consoleId = "snes",
                title = "Chrono Trigger",
                romUri = "romm://1/Chrono%20Trigger%20%28USA%29.sfc",
                releaseYear = 1995,
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.CLOUD
            ),
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "romm_2",
                consoleId = "snes",
                title = "EarthBound",
                romUri = "romm://2/EarthBound%20%28USA%29.sfc",
                releaseYear = 1994,
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.CLOUD
            ),
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "romm_3",
                consoleId = "nes",
                title = "Metroid",
                romUri = "romm://3/Metroid.nes",
                releaseYear = 1986,
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.CLOUD
            )
        )
        val localGames = listOf(
            com.kvn92.androidfrontend.data.model.GameItem(
                id = "local_snes_ct",
                consoleId = "snes",
                title = "Chrono Trigger",
                romUri = "file:///roms/snes/CT.sfc",
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.INTERNAL
            )
        )
        val queueItems = listOf(
            com.kvn92.androidfrontend.data.model.DownloadQueueItem(
                id = "romm_3",
                gameId = "romm_3",
                rommRomId = "3",
                consoleId = "nes",
                title = "Metroid",
                fileName = "Metroid.nes",
                targetFolderUri = "file:///roms",
                storageSource = com.kvn92.androidfrontend.data.model.GameStorageSource.INTERNAL,
                status = com.kvn92.androidfrontend.data.model.DownloadQueueStatus.COMPLETED
            )
        )
        val dbConsoles = listOf(
            com.kvn92.androidfrontend.data.model.ConsoleInfo(
                id = "snes",
                name = "SNES",
                shortName = "SNES",
                releaseYear = 1990,
                manufacturer = "Nintendo",
                bio = "16-bit",
                logoUrl = "https://romm.local/assets/snes.svg",
                gameCount = 99
            )
        )

        val (rommConsoles, decks) = com.kvn92.androidfrontend.viewmodel.RommDeckHelper.buildRommConsolesAndDecks(
            cloudGames = cloudGames,
            dbConsoles = dbConsoles,
            catalog = catalog
        )
        assertEquals(listOf("nes", "snes"), rommConsoles.map { it.id })
        assertNull(rommConsoles[1].logoUrl)
        assertEquals(2, rommConsoles[1].gameCount)
        assertEquals(listOf("builtin:smart_all", "console:nes", "console:snes"), decks.map { it.id })
        assertEquals(3, decks[0].gameCount)

        val installedIds = com.kvn92.androidfrontend.viewmodel.RommDeckHelper.computeLocallyInstalledCloudIds(
            cloudGames = cloudGames,
            localGames = localGames,
            queueItems = queueItems
        )
        assertEquals(setOf("romm_1", "romm_3"), installedIds)

        assertEquals(
            listOf("romm_2"),
            com.kvn92.androidfrontend.viewmodel.RommDeckHelper.filterAndSortDetailGames(
                cloudGames = cloudGames,
                selectedConsoleId = "snes",
                installFilter = com.kvn92.androidfrontend.viewmodel.RommInstallFilter.NOT_DOWNLOADED,
                sortOption = com.kvn92.androidfrontend.data.model.LibrarySortOption.TITLE_ASC,
                installedIds = installedIds
            ).map { it.id }
        )
        assertEquals(
            listOf("romm_1"),
            com.kvn92.androidfrontend.viewmodel.RommDeckHelper.filterAndSortDetailGames(
                cloudGames = cloudGames,
                selectedConsoleId = "snes",
                installFilter = com.kvn92.androidfrontend.viewmodel.RommInstallFilter.ON_DEVICE,
                sortOption = com.kvn92.androidfrontend.data.model.LibrarySortOption.TITLE_ASC,
                installedIds = installedIds
            ).map { it.id }
        )
        assertEquals(
            listOf("romm_1", "romm_2", "romm_3"),
            com.kvn92.androidfrontend.viewmodel.RommDeckHelper.filterAndSortDetailGames(
                cloudGames = cloudGames,
                selectedConsoleId = null,
                installFilter = com.kvn92.androidfrontend.viewmodel.RommInstallFilter.ALL,
                sortOption = com.kvn92.androidfrontend.data.model.LibrarySortOption.RELEASE_YEAR,
                installedIds = installedIds
            ).map { it.id }
        )
    }

    @Test
    fun rommDeckHelperMergesServerPlatformsBeforeRomsAreCached() {
        val serverPlatforms = listOf(
            com.kvn92.androidfrontend.data.model.ConsoleInfo(
                id = "xbox",
                name = "Xbox",
                shortName = "XBOX",
                releaseYear = 2001,
                manufacturer = "Microsoft",
                bio = "6th gen",
                gameCount = 12
            ),
            com.kvn92.androidfrontend.data.model.ConsoleInfo(
                id = "switch2",
                name = "Nintendo Switch 2",
                shortName = "NS2",
                releaseYear = 2025,
                manufacturer = "Nintendo",
                bio = "Hybrid",
                gameCount = 0
            )
        )
        val (consoles, decks) = com.kvn92.androidfrontend.viewmodel.RommDeckHelper.buildRommConsolesAndDecks(
            cloudGames = emptyList(),
            dbConsoles = emptyList(),
            catalog = catalog,
            serverPlatforms = serverPlatforms
        )
        assertEquals(listOf("xbox"), consoles.map { it.id })
        assertEquals(12, consoles[0].gameCount)
        assertEquals(listOf("builtin:smart_all", "console:xbox"), decks.map { it.id })
    }

    @Test
    fun gridThumbnailKeyHelperMatchesGridSizeAndComputesSampleSize() {
        val helper = com.kvn92.androidfrontend.core.cache.GridThumbnailKeyHelper
        assertTrue(helper.isGridThumbnailSize(280, 360))
        assertFalse(helper.isGridThumbnailSize(104, 136))
        assertFalse(helper.isGridThumbnailSize(960, 540))
        assertFalse(helper.isGridThumbnailSize(null, 360))

        assertEquals(1, helper.computeInSampleSize(280, 360, 280, 360))
        assertEquals(2, helper.computeInSampleSize(560, 720, 280, 360))
        assertEquals(4, helper.computeInSampleSize(1120, 1440, 280, 360))
        assertEquals(8, helper.computeInSampleSize(2240, 2880, 280, 360))
    }

    @Test
    fun developerLogSanitizerFormatterAndPerformanceThresholdsWork() {
        val dirty = "Authorization: Bearer abc.def_123 Basic YWJj token=rmm_secret99 http://admin:hunter2@192.168.1.5:8080/api api_key=myRaKey password=topsecret https://ra.org/api?y=12345&u=me"
        val clean = com.kvn92.androidfrontend.data.model.DeveloperLogSanitizer.redact(dirty)
        assertFalse(clean.contains("abc.def_123"))
        assertFalse(clean.contains("YWJj"))
        assertFalse(clean.contains("rmm_secret99"))
        assertFalse(clean.contains("hunter2"))
        assertFalse(clean.contains("myRaKey"))
        assertFalse(clean.contains("topsecret"))
        assertFalse(clean.contains("12345"))
        assertTrue(clean.contains("Authorization: [REDACTED]"))
        assertTrue(clean.contains("Basic [REDACTED]"))
        assertTrue(clean.contains("rmm_[REDACTED]"))

        val entry = com.kvn92.androidfrontend.data.model.DeveloperLogEntry(
            id = "e1",
            timestampEpochMs = 1766700000000L,
            formattedTime = "2026-12-27 12:00:00",
            severity = com.kvn92.androidfrontend.data.model.DeveloperLogSeverity.ERROR,
            source = "RomM",
            summary = "Sync failed",
            details = "Bearer secret_token_xyz",
            appVersion = "v0.1.0",
            deviceInfo = "TestDevice"
        )
        val single = com.kvn92.androidfrontend.data.model.DeveloperLogFormatter.formatSingleForClipboard(entry)
        assertTrue(single.contains("### [ERROR] RomM — Sync failed"))
        assertFalse(single.contains("secret_token_xyz"))

        val all = com.kvn92.androidfrontend.data.model.DeveloperLogFormatter.formatAllForClipboard(
            entries = listOf(entry),
            logPathDisplay = "/ConsoleFrontEnd/logs"
        )
        assertTrue(all.contains("/ConsoleFrontEnd/logs"))
        assertTrue(all.contains("Sync failed"))

        val baseSample = com.kvn92.androidfrontend.data.model.PerformanceSample(
            timestampEpochMs = 1L,
            formattedTime = "12:00:00",
            activeContext = "LIBRARY",
            javaHeapUsedMb = 60f,
            javaHeapMaxMb = 256f,
            javaHeapPercent = 23f,
            nativeHeapMb = 40f,
            totalPssMb = 180f,
            graphicsMemoryMb = 80f,
            coilMemCacheMb = 24f,
            coilMemCacheMaxMb = 96f,
            deviceAvailRamMb = 4096f,
            deviceTotalRamMb = 8192f,
            isLowMemory = false,
            cpuCoreUsagePercent = 20f,
            cpuTotalCapacityPercent = 3f,
            cpuCores = 8,
            activeThreadCount = 32,
            displayRefreshHz = 60f,
            frameBudgetMs = 16.6f,
            measuredFrames = 120,
            avgFrameMs = 8.0f,
            p95FrameMs = 12.0f,
            maxFrameMs = 18.0f,
            avgGpuMs = 4.0f,
            avgSyncUploadMs = 1.0f,
            jankyFrames = 2,
            jankPercent = 1.7f,
            estimatedFps = 60f
        )
        val (okStatus, okWarnings) = com.kvn92.androidfrontend.data.model.PerformanceThresholds.evaluate(baseSample)
        assertEquals(com.kvn92.androidfrontend.data.model.PerformanceHealthStatus.OPTIMAL, okStatus)
        assertTrue(okWarnings.isEmpty())

        val (elevStatus, elevWarnings) = com.kvn92.androidfrontend.data.model.PerformanceThresholds.evaluate(
            baseSample.copy(totalPssMb = 400f, maxFrameMs = 180f)
        )
        assertEquals(com.kvn92.androidfrontend.data.model.PerformanceHealthStatus.ELEVATED, elevStatus)
        assertEquals(2, elevWarnings.size)

        val (highStatus, highWarnings) = com.kvn92.androidfrontend.data.model.PerformanceThresholds.evaluate(
            baseSample.copy(
                javaHeapPercent = 92f,
                graphicsMemoryMb = 290f,
                cpuCoreUsagePercent = 160f,
                jankPercent = 40f,
                jankyFrames = 48
            )
        )
        assertEquals(com.kvn92.androidfrontend.data.model.PerformanceHealthStatus.HIGH, highStatus)
        assertTrue(highWarnings.size >= 4)

        val report = com.kvn92.androidfrontend.data.model.DeveloperLogFormatter.formatPerformanceReport(
            snapshot = com.kvn92.androidfrontend.data.model.PerformanceTelemetrySnapshot(
                latest = baseSample.copy(health = highStatus, activeWarnings = highWarnings),
                peakTotalPssMb = 420f,
                alertCount = 2
            ),
            logPathDisplay = "/ConsoleFrontEnd/logs"
        )
        assertTrue(report.contains("# Console Front-End Performance Report"))
        assertTrue(report.contains("## Active Warnings"))
        assertTrue(report.contains("High Usage"))
    }
}
