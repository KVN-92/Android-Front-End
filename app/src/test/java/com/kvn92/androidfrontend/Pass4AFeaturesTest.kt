package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.EmulatorLaunchMeta
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.GuideFileMatcher
import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.core.system.LibraryQueryEngine
import com.kvn92.androidfrontend.core.system.MultiDiscGrouper
import com.kvn92.androidfrontend.core.system.RawRomCandidate
import com.kvn92.androidfrontend.data.model.AppShortcut
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.LibraryFilterOption
import com.kvn92.androidfrontend.data.model.LibrarySortOption
import com.kvn92.androidfrontend.data.model.SmartCollectionType
import com.kvn92.androidfrontend.data.remote.impl.RetroAchievementsJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Pass4AFeaturesTest {

    @Test
    fun multiDiscGrouperCollapsesDiscsAndPrefersM3u() {
        val candidates = listOf(
            RawRomCandidate("psx/FF7 (USA) (Disc 2).chd", "psx", "FF7 (USA) (Disc 2).chd", "content://d2"),
            RawRomCandidate("psx/FF7 (USA) (Disc 1).chd", "psx", "FF7 (USA) (Disc 1).chd", "content://d1"),
            RawRomCandidate("psx/FF7.m3u", "psx", "FF7.m3u", "content://m3u"),
            RawRomCandidate("psx/Crash Bandicoot (USA).chd", "psx", "Crash Bandicoot (USA).chd", "content://crash")
        )

        val grouped = MultiDiscGrouper.group(candidates)
        assertEquals(2, grouped.size)

        val ff7 = grouped.first { it.displayTitle == "FF7" }
        assertEquals("content://m3u", ff7.primaryUri)
        assertEquals(3, ff7.discs.size)
        assertEquals(0, ff7.discs[0].discNumber)
        assertEquals(1, ff7.discs[1].discNumber)
        assertEquals(2, ff7.discs[2].discNumber)

        val encoded = MultiDiscGrouper.encodeDiscs(ff7.discs)
        assertEquals(ff7.discs, MultiDiscGrouper.decodeDiscs(encoded))

        val crash = grouped.first { it.displayTitle == "Crash Bandicoot" }
        assertTrue(crash.discs.isEmpty())
    }

    @Test
    fun libraryQueryEngineHandlesSortFilterHiddenSmartCollectionsAndSearch() {
        val games = listOf(
            GameItem(id = "1", consoleId = "snes", title = "Zelda", releaseYear = 1991, playTimeMinutes = 120, lastPlayedEpochMs = 5000L, isFavorite = true),
            GameItem(id = "2", consoleId = "snes", title = "Alpha", romUri = "romm://42/a.sfc", releaseYear = 1995, playTimeMinutes = 0, lastPlayedEpochMs = null, isFavorite = false),
            GameItem(id = "3", consoleId = "psx", title = "Secret", customTitle = "Chrono Cross", isHidden = true, isFavorite = true)
        )
        val consoles = listOf(
            ConsoleInfo(id = "snes", name = "Super Nintendo", shortName = "SNES", releaseYear = 1990, manufacturer = "Nintendo", bio = "16-bit")
        )
        val apps = listOf(
            InstalledAppInfo(AppShortcut(packageName = "com.test.zeldahelper", activityName = "Main", label = "Zelda Companion", isGame = false))
        )

        // Hidden game excluded from ALL, included only in HIDDEN
        assertEquals(listOf("Alpha", "Zelda"), LibraryQueryEngine.applySortAndFilter(games, LibrarySortOption.TITLE_ASC, LibraryFilterOption.ALL).map { it.displayTitle })
        assertEquals(listOf("Chrono Cross"), LibraryQueryEngine.applySortAndFilter(games, LibrarySortOption.TITLE_ASC, LibraryFilterOption.HIDDEN).map { it.displayTitle })
        assertEquals(listOf("Alpha"), LibraryQueryEngine.applySortAndFilter(games, LibrarySortOption.TITLE_ASC, LibraryFilterOption.CLOUD_ONLY).map { it.displayTitle })
        assertEquals(listOf("Zelda"), LibraryQueryEngine.applySortAndFilter(games, LibrarySortOption.MOST_PLAYED, LibraryFilterOption.FAVORITES).map { it.displayTitle })
        assertEquals(listOf("Alpha", "Zelda"), LibraryQueryEngine.applySortAndFilter(games, LibrarySortOption.RELEASE_YEAR, LibraryFilterOption.ALL).map { it.displayTitle })

        // Smart collections exclude hidden items
        assertEquals(listOf("1"), LibraryQueryEngine.resolveSmartCollection(SmartCollectionType.ALL_FAVORITES, games).map { it.id })
        assertEquals(listOf("2"), LibraryQueryEngine.resolveSmartCollection(SmartCollectionType.NEVER_PLAYED, games).map { it.id })
        assertEquals(listOf("1"), LibraryQueryEngine.resolveSmartCollection(SmartCollectionType.RECENTLY_PLAYED, games).map { it.id })

        // Search spans games & apps and excludes hidden
        val zeldaResults = LibraryQueryEngine.searchAll("zelda", consoles, games, apps)
        assertTrue(zeldaResults.any { it.targetKey == "game:1" })
        assertTrue(zeldaResults.any { it.targetKey == "app:com.test.zeldahelper" })
        assertTrue(LibraryQueryEngine.searchAll("chrono", consoles, games, apps).isEmpty())
    }

    @Test
    fun retroAchievementsCatalogAndChecklistParsingWorks() {
        val listJson = """
            [
              {"ID": 319, "Title": "Chrono Trigger", "ConsoleID": 3, "NumAchievements": 80, "Points": 600},
              {"ID": 400, "Title": "Super Metroid", "ConsoleID": 3, "NumAchievements": 50, "Points": 400}
            ]
        """.trimIndent()
        val catalog = RetroAchievementsJsonParser.parseConsoleGameList(listJson)
        assertEquals(2, catalog.size)
        assertEquals("319", RetroAchievementsJsonParser.matchCatalogGame(catalog, "Chrono Trigger (USA)")?.gameId)

        val checklistJson = """
            {
              "ID": 319,
              "Title": "Chrono Trigger",
              "ConsoleName": "SNES",
              "NumAchievements": 2,
              "Achievements": {
                "102": {"ID": 102, "Title": "Second", "Description": "Win battle", "Points": 10, "DisplayOrder": 2, "BadgeName": "b2"},
                "101": {"ID": 101, "Title": "First", "Description": "Start quest", "Points": 5, "DisplayOrder": 1, "DateEarnedHardcore": "2026-12-23 12:00:00", "BadgeName": "b1"}
              }
            }
        """.trimIndent()
        val checklist = RetroAchievementsJsonParser.parseGameChecklist(checklistJson, "319")
        assertEquals(1, checklist.unlockedCount)
        assertEquals(2, checklist.totalCount)
        assertEquals(5, checklist.earnedPoints)
        assertEquals(15, checklist.totalPoints)
        assertEquals("First", checklist.achievements[0].title)
        assertTrue(checklist.achievements[0].isHardcore)
        assertEquals("Second", checklist.achievements[1].title)
    }

    @Test
    fun guideFileMatcherFindsMatchingManualAndIgnoresUnrelatedFiles() {
        val files = listOf("README.nfo", "Super Metroid Manual.pdf", "Chrono Trigger Walkthrough.txt", "cover.png")
        assertEquals("Super Metroid Manual.pdf", GuideFileMatcher.findBestMatch("Super Metroid", files))
        assertEquals("Chrono Trigger Walkthrough.txt", GuideFileMatcher.findBestMatch("Chrono Trigger (USA)", files))
        assertNull(GuideFileMatcher.findBestMatch("EarthBound", files))
    }

    @Test
    fun emulatorLaunchMetaRoundTripsCustomStrategyAndCoreCatalogIsPopulated() {
        val meta = EmulatorLaunchMeta(
            strategy = EmulatorLaunchMeta.STRATEGY_CUSTOM,
            retroArchCore = "bsnes",
            customUriExtraKey = "ROM_PATH"
        )
        val decoded = EmulatorLaunchMeta.fromJson(meta.toJson())
        assertEquals(meta, decoded)
        assertNotNull(EmulatorPresetCatalog.coresForConsole("snes").firstOrNull { it == "bsnes" })
        assertTrue(EmulatorPresetCatalog.coresForConsole("psx").contains("swanstation"))
    }

    @Test
    fun libraryDeckItemsOrderToggleRecentCapAndZeroCountsWork() {
        val games = (1..20).map { idx ->
            GameItem(
                id = "g$idx",
                consoleId = if (idx % 2 == 0) "snes" else "gc",
                title = "Game $idx",
                lastPlayedEpochMs = idx * 1000L,
                isFavorite = false
            )
        } + GameItem(id = "hidden_fav", consoleId = "snes", title = "Secret Fav", isFavorite = true, isHidden = true)
        val consoles = listOf(
            ConsoleInfo(id = "snes", name = "Super Nintendo", shortName = "SNES", releaseYear = 1990, manufacturer = "Nintendo", bio = "16-bit", gameCount = 10)
        )
        val collections = listOf(
            com.kvn92.androidfrontend.data.model.GameCollection(
                id = "col_1",
                name = "Weekend Picks",
                isPinnedToHome = false,
                itemKeys = listOf("game:g1", "game:hidden_fav")
            )
        )

        // ALL_GAMES excludes hidden games
        assertEquals(20, LibraryQueryEngine.resolveSmartCollection(SmartCollectionType.ALL_GAMES, games).size)
        // RECENTLY_PLAYED caps at 15 most recent games
        val recent = LibraryQueryEngine.resolveSmartCollection(SmartCollectionType.RECENTLY_PLAYED, games)
        assertEquals(15, recent.size)
        assertEquals("g20", recent.first().id)
        assertEquals("g6", recent.last().id)

        // Strict ordering All -> Recent -> Favourites (kept at 0) -> Custom Collections -> Consoles
        val items = LibraryQueryEngine.buildLibraryDeckItems(
            consoles = consoles,
            games = games,
            collections = collections,
            showAll = true,
            showRecent = true,
            showFavourites = true
        )
        assertEquals(
            listOf("builtin:smart_all", "builtin:smart_recent", "builtin:smart_favorites", "collection:col_1", "console:snes"),
            items.map { it.id }
        )
        assertEquals(20, items[0].gameCount)
        assertEquals(15, items[1].gameCount)
        assertEquals(0, items[2].gameCount)
        assertEquals(1, items[3].gameCount)

        // Toggles hide disabled built-in folders cleanly
        val filtered = LibraryQueryEngine.buildLibraryDeckItems(
            consoles = consoles,
            games = games,
            collections = collections,
            showAll = false,
            showRecent = true,
            showFavourites = false
        )
        assertEquals(
            listOf("builtin:smart_recent", "collection:col_1", "console:snes"),
            filtered.map { it.id }
        )
    }
}
