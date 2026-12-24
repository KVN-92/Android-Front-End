package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.BackupGameMetadata
import com.kvn92.androidfrontend.core.system.BackupPreferencesSnapshot
import com.kvn92.androidfrontend.core.system.EsdeGamelistParser
import com.kvn92.androidfrontend.core.system.LauncherBackupCodec
import com.kvn92.androidfrontend.core.system.LauncherBackupPayload
import com.kvn92.androidfrontend.core.system.LibraryQueryEngine
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamePlayStatus
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.LibrarySortOption
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.androidfrontend.data.remote.impl.ExtendedArtworkResult
import com.kvn92.androidfrontend.data.remote.impl.RommJsonParser
import com.kvn92.androidfrontend.data.remote.impl.ScrapedGameMetadata
import com.kvn92.androidfrontend.data.remote.impl.ScreenScraperJsonParser
import com.kvn92.androidfrontend.data.remote.impl.mergeOnto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FoundationPass4Test {

    @Test
    fun builtInCatalogMapsAllPlatformsToPositiveScreenScraperIds() {
        val catalog = BuiltInConsoleCatalog()
        val specs = catalog.allSpecs()
        assertEquals(52, specs.size)
        for (spec in specs) {
            val id = spec.screenScraperSystemId
            assertNotNull("Missing ScreenScraper ID for ${spec.info.id}", id)
            assertTrue("Non-positive ScreenScraper ID for ${spec.info.id}: $id", id!! > 0)
        }
        assertEquals(4, BuiltInConsoleCatalog.screenScraperSystemIdFor("snes"))
    }

    @Test
    fun screenScraperParserBuildsUrlsAndExtractsRichMetadataAndMedia() {
        assertFalse(ScreenScraperJsonParser.isConfigured("", "", "", ""))
        assertTrue(ScreenScraperJsonParser.isConfigured("player1", "secret123", "", ""))
        assertTrue(ScreenScraperJsonParser.isConfigured("", "", "devId", "devPass"))

        val infoUrl = ScreenScraperJsonParser.buildJeuInfosUrl(
            username = "player1",
            password = "secret",
            devId = "",
            devPassword = "",
            systemId = 4,
            md5Hash = "ABCDEF012345",
            romFileName = "Chrono Trigger (USA).sfc"
        )
        assertTrue(infoUrl.contains("jeuInfos.php?"))
        assertTrue(infoUrl.contains("devid=player1"))
        assertTrue(infoUrl.contains("devpassword=secret"))
        assertTrue(infoUrl.contains("ssid=player1"))
        assertTrue(infoUrl.contains("sspassword=secret"))
        assertTrue(infoUrl.contains("systemeid=4"))
        assertTrue(infoUrl.contains("md5=abcdef012345"))
        assertTrue(infoUrl.contains("romnom=Chrono%20Trigger%20%28USA%29.sfc") || infoUrl.contains("romnom=Chrono+Trigger"))

        val searchUrl = ScreenScraperJsonParser.buildJeuRechercheUrl(
            username = "player1",
            password = "secret",
            devId = "customDev",
            devPassword = "customDevPass",
            systemId = 4,
            queryTitle = "Chrono Trigger"
        )
        assertTrue(searchUrl.contains("jeuRecherche.php?"))
        assertTrue(searchUrl.contains("devid=customDev"))
        assertTrue(searchUrl.contains("devpassword=customDevPass"))
        assertTrue(searchUrl.contains("systemeid=4"))
        assertTrue(searchUrl.contains("recherche="))

        val jeuJson = """
            {
              "response": {
                "jeu": {
                  "synopsis": [
                    { "langue": "fr", "text": "Resume francais" },
                    { "langue": "en", "text": "Travel through time to save the world." }
                  ],
                  "developpeur": { "text": "Square" },
                  "editeur": { "text": "Squaresoft" },
                  "joueurs": { "text": "1" },
                  "note": { "text": "18" },
                  "genres": [
                    { "noms": [{ "langue": "fr", "text": "Jeu de role" }, { "langue": "en", "text": "RPG" }] },
                    { "noms": [{ "langue": "en", "text": "Adventure" }] }
                  ],
                  "dates": [
                    { "region": "jp", "text": "1995-03-11" },
                    { "region": "us", "text": "1995-08-11" }
                  ],
                  "medias": [
                    { "type": "box-2D", "region": "jp", "url": "https://img.example/box_jp.png" },
                    { "type": "box-2D", "region": "us", "url": "https://img.example/box_us.png" },
                    { "type": "fanart", "region": "wor", "url": "https://img.example/fanart_wor.png" },
                    { "type": "wheel-hd", "region": "us", "url": "https://img.example/logo_us.png" },
                    { "type": "ss", "region": "eu", "url": "https://img.example/ss_eu.png" }
                  ]
                }
              }
            }
        """.trimIndent()

        val parsed = ScreenScraperJsonParser.parseGameInfo(jeuJson)
        assertNotNull(parsed)
        assertEquals("Travel through time to save the world.", parsed!!.synopsis)
        assertEquals("Square", parsed.developer)
        assertEquals("Squaresoft", parsed.publisher)
        assertEquals("1", parsed.players)
        assertEquals(4.5f, parsed.rating!!, 0.01f)
        assertEquals("RPG / Adventure", parsed.genre)
        assertEquals(1995, parsed.releaseYear)
        assertEquals("https://img.example/box_us.png", parsed.boxArtUrl)
        assertEquals("https://img.example/fanart_wor.png", parsed.heroArtUrl)
        assertEquals("https://img.example/logo_us.png", parsed.clearLogoUrl)
        assertEquals("https://img.example/ss_eu.png", parsed.screenshotUrl)

        val searchJson = """
            {
              "response": {
                "jeux": [
                  {
                    "synopsis": [{ "langue": "us", "text": "Search match synopsis." }],
                    "developpeur": { "text": "Nintendo" },
                    "note": { "text": "16" }
                  }
                ]
              }
            }
        """.trimIndent()
        val parsedSearch = ScreenScraperJsonParser.parseGameInfo(searchJson)
        assertNotNull(parsedSearch)
        assertEquals("Search match synopsis.", parsedSearch!!.synopsis)
        assertEquals("Nintendo", parsedSearch.developer)
        assertEquals(4.0f, parsedSearch.rating!!, 0.01f)
    }

    @Test
    fun esdeGamelistParserNormalizesRatingsAndFallbackDescriptions() {
        assertEquals(4.0f, EsdeGamelistParser.parseNormalizedRating("0.8")!!, 0.01f)
        assertEquals(4.5f, EsdeGamelistParser.parseNormalizedRating("4.5")!!, 0.01f)
        assertEquals(4.5f, EsdeGamelistParser.parseNormalizedRating("9.0")!!, 0.01f)
        assertEquals(4.5f, EsdeGamelistParser.parseNormalizedRating("18")!!, 0.01f)
        assertEquals(4.5f, EsdeGamelistParser.parseNormalizedRating("90")!!, 0.01f)
        assertNull(EsdeGamelistParser.parseNormalizedRating("0"))
        assertTrue(EsdeGamelistParser.isFallbackAutoDescription("Hosted on RomM • SNES"))

        val xml = """
            <gameList>
              <game>
                <path>./Super Metroid.sfc</path>
                <name>Super Metroid</name>
                <desc>Explore Planet Zebes.</desc>
                <releasedate>19940418T000000</releasedate>
                <developer>Nintendo R&amp;D1</developer>
                <publisher>Nintendo</publisher>
                <genre>Action / Platform</genre>
                <players>1</players>
                <rating>0.9</rating>
              </game>
            </gameList>
        """.trimIndent()
        val entries = EsdeGamelistParser.parse(xml)
        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals("Nintendo R&D1", entry.developer)
        assertEquals("Nintendo", entry.publisher)
        assertEquals("Action / Platform", entry.genre)
        assertEquals("1", entry.players)
        assertEquals(4.5f, entry.rating!!, 0.01f)
        assertEquals(1994, entry.releaseYear)
    }

    @Test
    fun rommJsonParserExtractsRichMetadataAndNormalizesRating() {
        val record = RommJsonParser.parseSingleRomMap(
            obj = mapOf(
                "id" to 42,
                "name" to "EarthBound",
                "fs_name" to "EarthBound (USA).sfc",
                "summary" to "A quirky modern RPG.",
                "metadatum" to mapOf(
                    "genres" to listOf("RPG", "Adventure", "ExtraIgnored"),
                    "companies" to listOf("Ape Inc.", "Nintendo"),
                    "player_count" to "1",
                    "average_rating" to 88.0
                )
            ),
            baseUrl = "https://romm.example.com",
            canonicalConsoleId = "snes"
        )
        assertNotNull(record)
        val game = record!!.gameItem
        assertEquals("RPG / Adventure", game.genre)
        assertEquals("Ape Inc.", game.developer)
        assertEquals("Nintendo", game.publisher)
        assertEquals("1", game.players)
        assertEquals(4.4f, game.rating!!, 0.01f)
    }

    @Test
    fun mergeOntoReplacesFallbackDescriptionsAndFillsMissingFields() {
        val metadata = ScrapedGameMetadata(
            synopsis = "Scraped synopsis text.",
            releaseYear = 1995,
            developer = "Square",
            publisher = "Squaresoft",
            genre = "RPG",
            players = "1",
            rating = 4.8f
        )
        val result = ExtendedArtworkResult(
            boxArtUrl = "file:///box.png",
            heroArtUrl = "file:///hero.png",
            clearLogoUrl = "file:///logo.png",
            screenshotUrl = "file:///ss.png",
            metadata = metadata
        )

        val fallbackGame = GameItem(
            id = "g1",
            consoleId = "snes",
            title = "Chrono Trigger",
            description = "Hosted on RomM • Chrono Trigger.sfc"
        )
        val mergedFallback = result.mergeOnto(fallbackGame, forceRefresh = false)
        assertEquals("Scraped synopsis text.", mergedFallback.description)
        assertEquals(1995, mergedFallback.releaseYear)
        assertEquals("Square", mergedFallback.developer)
        assertEquals("Squaresoft", mergedFallback.publisher)
        assertEquals("RPG", mergedFallback.genre)
        assertEquals("1", mergedFallback.players)
        assertEquals(4.8f, mergedFallback.rating!!, 0.01f)

        val customDescGame = fallbackGame.copy(
            description = "My own custom note.",
            developer = "Custom Dev"
        )
        val mergedPreserved = result.mergeOnto(customDescGame, forceRefresh = false)
        assertEquals("My own custom note.", mergedPreserved.description)
        assertEquals("Custom Dev", mergedPreserved.developer)
        assertEquals("Squaresoft", mergedPreserved.publisher)

        val mergedForced = result.mergeOnto(customDescGame, forceRefresh = true)
        assertEquals("Scraped synopsis text.", mergedForced.description)
    }

    @Test
    fun libraryQueryEngineFiltersPlayStatusSearchesRichFieldsAndPicksRandomPlayableGame() {
        val playing = GameItem(
            id = "g_playing",
            consoleId = "snes",
            title = "Chrono Trigger",
            romUri = "content://local/chrono.sfc",
            genre = "Time Travel RPG",
            developer = "Square",
            publisher = "Squaresoft",
            playStatus = GamePlayStatus.PLAYING.name
        )
        val backlog = GameItem(
            id = "g_backlog",
            consoleId = "snes",
            title = "EarthBound",
            romUri = "content://local/earthbound.sfc",
            genre = "RPG",
            developer = "HAL Laboratory",
            playStatus = GamePlayStatus.BACKLOG.name
        )
        val beaten = GameItem(
            id = "g_beaten",
            consoleId = "snes",
            title = "Super Metroid",
            romUri = "content://local/metroid.sfc",
            playStatus = GamePlayStatus.BEATEN.name
        )
        val hidden = GameItem(
            id = "g_hidden",
            consoleId = "snes",
            title = "Secret",
            romUri = "content://local/secret.sfc",
            isHidden = true,
            playStatus = GamePlayStatus.PLAYING.name
        )
        val offline = GameItem(
            id = "g_offline",
            consoleId = "snes",
            title = "Unplugged SD Game",
            romUri = "content://sd/unplugged.sfc",
            isStorageOffline = true
        )
        val cloud = GameItem(
            id = "g_cloud",
            consoleId = "snes",
            title = "Cloud Rom",
            romUri = "romm://99/cloud.sfc"
        )
        val all = listOf(playing, backlog, beaten, hidden, offline, cloud)

        assertEquals(
            listOf("g_playing"),
            LibraryQueryEngine.applySortAndFilter(all, LibrarySortOption.TITLE_ASC, LibraryFilterOption.PLAYING).map { it.id }
        )
        assertEquals(
            listOf("g_backlog"),
            LibraryQueryEngine.applySortAndFilter(all, LibrarySortOption.TITLE_ASC, LibraryFilterOption.BACKLOG).map { it.id }
        )
        assertEquals(
            listOf("g_beaten"),
            LibraryQueryEngine.applySortAndFilter(all, LibrarySortOption.TITLE_ASC, LibraryFilterOption.BEATEN).map { it.id }
        )

        assertEquals(listOf("g_playing"), LibraryQueryEngine.resolveSmartCollection(SmartCollectionType.PLAYING, all).map { it.id })
        assertEquals(listOf("g_backlog"), LibraryQueryEngine.resolveSmartCollection(SmartCollectionType.BACKLOG, all).map { it.id })
        assertEquals(listOf("g_beaten"), LibraryQueryEngine.resolveSmartCollection(SmartCollectionType.BEATEN, all).map { it.id })

        assertTrue(
            LibraryQueryEngine.searchAll("Time Travel", emptyList(), all, emptyList()).any { it.id == "game:g_playing" }
        )
        assertTrue(
            LibraryQueryEngine.searchAll("HAL Laboratory", emptyList(), all, emptyList()).any { it.id == "game:g_backlog" }
        )
        assertTrue(
            LibraryQueryEngine.searchAll("Squaresoft", emptyList(), all, emptyList()).any { it.id == "game:g_playing" }
        )

        val rng = Random(7)
        repeat(20) {
            val pick = LibraryQueryEngine.pickRandomPlayableGame(all, excludeGameId = "g_playing", random = rng)
            assertNotNull(pick)
            assertTrue(pick!!.id in setOf("g_backlog", "g_beaten"))
        }

        val cloudOnlyPick = LibraryQueryEngine.pickRandomPlayableGame(listOf(hidden, offline, cloud), random = rng)
        assertEquals("g_cloud", cloudOnlyPick?.id)

        val singleLocal = LibraryQueryEngine.pickRandomPlayableGame(listOf(playing), excludeGameId = "g_playing", random = rng)
        assertEquals("g_playing", singleLocal?.id)

        assertNull(LibraryQueryEngine.pickRandomPlayableGame(listOf(hidden, offline), random = rng))
    }

    @Test
    fun backupCodecRoundTripsPass4MetadataAndOmitsScreenScraperSecrets() {
        val payload = LauncherBackupPayload(
            exportedAtEpochMs = 1_700_000_000_000L,
            appVersionName = "0.1.0-alpha.14",
            preferences = BackupPreferencesSnapshot(
                screenMode = "AUTO",
                swapDisplays = false,
                hapticsEnabled = true,
                includePrereleases = true,
                rommBaseUrl = "https://romm.example.com",
                raUsername = "ra_user",
                screenScraperUsername = "ss_user_visible"
            ),
            emulatorDefaults = mapOf("snes" to "retroarch_snes9x"),
            games = listOf(
                BackupGameMetadata(
                    id = "snes_chrono",
                    consoleId = "snes",
                    title = "Chrono Trigger",
                    isFavorite = true,
                    playTimeMinutes = 120,
                    lastPlayedEpochMs = 1_700_000_000_000L,
                    description = "Classic RPG",
                    releaseYear = 1995,
                    playStatus = GamePlayStatus.BEATEN.name,
                    developer = "Square",
                    publisher = "Squaresoft",
                    genre = "RPG",
                    players = "1",
                    rating = 4.9f
                )
            ),
            appShortcuts = emptyList()
        )

        val encoded = LauncherBackupCodec.encode(payload)
        assertTrue(encoded.contains("ss_user_visible"))
        assertFalse(encoded.contains("screenScraperPassword"))
        assertFalse(encoded.contains("screenScraperDevId"))
        assertFalse(encoded.contains("screenScraperDevPassword"))

        val decoded = LauncherBackupCodec.decode(encoded).getOrThrow()
        assertEquals("ss_user_visible", decoded.preferences.screenScraperUsername)
        val game = decoded.games.first()
        assertEquals(GamePlayStatus.BEATEN.name, game.playStatus)
        assertEquals("Square", game.developer)
        assertEquals("Squaresoft", game.publisher)
        assertEquals("RPG", game.genre)
        assertEquals("1", game.players)
        assertEquals(4.9f, game.rating!!, 0.01f)
    }
}
