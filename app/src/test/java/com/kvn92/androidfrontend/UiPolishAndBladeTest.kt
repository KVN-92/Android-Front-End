package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.InstalledAppInfo
import com.kvn92.androidfrontend.data.model.AlphabetIndex
import com.kvn92.androidfrontend.data.model.AppCategoryOverride
import com.kvn92.androidfrontend.data.model.AppShortcut
import com.kvn92.androidfrontend.data.model.AppsGridLayoutMath
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.GamesGridLayoutMath
import com.kvn92.androidfrontend.ui.components.FloatingControllerSimulation
import com.kvn92.androidfrontend.ui.components.GameBoxArtZoomMath
import com.kvn92.androidfrontend.ui.components.IdleGameHudFormatter
import com.kvn92.androidfrontend.ui.screens.ConsoleToastClassifier
import com.kvn92.androidfrontend.ui.screens.ConsoleToastTone
import com.kvn92.androidfrontend.viewmodel.AppsCatalogHelper
import com.kvn92.androidfrontend.viewmodel.AppsFilter
import com.kvn92.androidfrontend.viewmodel.DownloadsQueueOrderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class UiPolishAndBladeTest {

    @Test
    fun appsGridLayoutMath_fitsExactlyFourFullRowsAcrossViewportHeights() {
        val spacing = 6f
        val padding = 4f
        val viewports = listOf(360f, 480f, 720f)

        assertEquals(5, AppsGridLayoutMath.COLUMNS)
        assertEquals(4, AppsGridLayoutMath.VISIBLE_ROWS)

        for (height in viewports) {
            val metrics = AppsGridLayoutMath.computeMetrics(
                viewportHeightDp = height,
                spacingDp = spacing,
                innerPaddingDp = padding
            )
            assertEquals(5, metrics.columns)
            assertEquals(4, metrics.visibleRows)
            val totalUsedHeight =
                metrics.tileHeightDp * metrics.visibleRows +
                    spacing * (metrics.visibleRows - 1) +
                    padding * 2f
            assertEquals(height, totalUsedHeight, 0.01f)
            assertTrue("Icon box should fit inside tile height", metrics.iconBoxDp < metrics.tileHeightDp)
            assertTrue("Icon should fit inside icon box", metrics.iconDp <= metrics.iconBoxDp)
            assertTrue("Icon box stays within bounds", metrics.iconBoxDp in 26f..56f)
        }
    }

    @Test
    fun appsGridLayoutMath_paginatesInGroupsOfFourRows() {
        assertEquals(20, AppsGridLayoutMath.ITEMS_PER_PAGE)
        assertEquals(1, AppsGridLayoutMath.pageCount(0))
        assertEquals(1, AppsGridLayoutMath.pageCount(20))
        assertEquals(2, AppsGridLayoutMath.pageCount(21))
        assertEquals(3, AppsGridLayoutMath.pageCount(45))

        assertEquals(0, AppsGridLayoutMath.pageForIndex(0))
        assertEquals(0, AppsGridLayoutMath.pageForIndex(19))
        assertEquals(1, AppsGridLayoutMath.pageForIndex(20))
        assertEquals(1, AppsGridLayoutMath.pageForIndex(39))
        assertEquals(2, AppsGridLayoutMath.pageForIndex(40))

        assertEquals(0, AppsGridLayoutMath.pageStartIndex(0))
        assertEquals(20, AppsGridLayoutMath.pageStartIndex(1))
        assertEquals(40, AppsGridLayoutMath.pageStartIndex(2))
    }

    @Test
    fun gamesGridLayoutMath_fitsExactly4x3AndPaginatesByTwelve() {
        val spacing = 8f
        val padding = 4f
        val viewports = listOf(360f, 480f, 720f)

        assertEquals(4, GamesGridLayoutMath.COLUMNS)
        assertEquals(3, GamesGridLayoutMath.VISIBLE_ROWS)
        assertEquals(12, GamesGridLayoutMath.ITEMS_PER_PAGE)

        for (height in viewports) {
            val metrics = GamesGridLayoutMath.computeMetrics(
                viewportHeightDp = height,
                spacingDp = spacing,
                innerPaddingDp = padding
            )
            assertEquals(4, metrics.columns)
            assertEquals(3, metrics.visibleRows)
            val totalUsedHeight =
                metrics.tileHeightDp * metrics.visibleRows +
                    spacing * (metrics.visibleRows - 1) +
                    padding * 2f
            assertEquals(height, totalUsedHeight, 0.01f)
            assertEquals(metrics.tileHeightDp, metrics.artHeightDp + metrics.footerHeightDp, 0.01f)
        }

        assertEquals(1, GamesGridLayoutMath.pageCount(0))
        assertEquals(1, GamesGridLayoutMath.pageCount(12))
        assertEquals(2, GamesGridLayoutMath.pageCount(13))
        assertEquals(0, GamesGridLayoutMath.pageForIndex(11))
        assertEquals(1, GamesGridLayoutMath.pageForIndex(12))
        assertEquals(12, GamesGridLayoutMath.pageStartIndex(1))
    }

    @Test
    fun alphabetIndexWithUpdatedFocus_updatesBucketAndProgressWithoutDroppingMap() {
        val titles = listOf("Alpha", "Beta", "Gamma", "Delta", "Epsilon", "Zelda")
        val initial = AlphabetIndex.buildState(
            titles = titles,
            focusedIndex = 0,
            itemsPerPage = 2,
            isAlphabeticalSort = true,
            isBarFocused = false
        )
        val updated = AlphabetIndex.withUpdatedFocus(
            current = initial,
            focusedTitle = "Zelda",
            focusedIndex = 5,
            totalCount = titles.size,
            isBarFocused = true,
            jumpPulseToken = 3
        )
        assertEquals('Z', updated.activeBucket)
        assertEquals(1f, updated.scrollProgress, 0.001f)
        assertTrue(updated.isFocused)
        assertEquals(3, updated.jumpPulseToken)
        assertEquals(initial.firstIndexByBucket, updated.firstIndexByBucket)
    }

    @Test
    fun idleGameHudFormatter_formatsFullFallbackAndEmptyMetadataLines() {
        val full = GameItem(
            id = "g1",
            consoleId = "snes",
            title = "Chrono Trigger",
            releaseYear = 1995,
            developer = "Square",
            publisher = "SquareSoft",
            genre = "RPG",
            rating = 4.9f
        )
        assertEquals(
            "1995  •  Square  •  RPG  •  ★ 4.9",
            IdleGameHudFormatter.buildMetadataLine(full)
        )

        val publisherFallback = GameItem(
            id = "g2",
            consoleId = "nes",
            title = "Mystery Game",
            releaseYear = 0,
            developer = "  ",
            publisher = "Nintendo",
            genre = null,
            rating = 0f
        )
        assertEquals("Nintendo", IdleGameHudFormatter.buildMetadataLine(publisherFallback))

        val empty = GameItem(id = "g3", consoleId = "gb", title = "Bare")
        assertEquals("", IdleGameHudFormatter.buildMetadataLine(empty))
    }

    @Test
    fun appsCatalogHelper_classifiesFiltersCountsAndHidesEmptyCategories() {
        val apps = listOf(
            InstalledAppInfo(AppShortcut("com.retroarch", "Main", "RetroArch", isGame = false, isPinnedToHome = true)),
            InstalledAppInfo(AppShortcut("com.example.game", "Main", "Cool Game", isGame = true, isPinnedToHome = false)),
            InstalledAppInfo(AppShortcut("com.limelight", "Main", "Moonlight", isGame = false, isPinnedToHome = false)),
            InstalledAppInfo(AppShortcut("com.netflix.mediaclient", "Main", "Netflix", isGame = false, isPinnedToHome = false)),
            InstalledAppInfo(AppShortcut("com.spotify.music", "Main", "Spotify", isGame = false, isPinnedToHome = false)),
            InstalledAppInfo(
                AppShortcut("com.example.custom", "Main", "Mystery App", isGame = false, customCategory = AppCategoryOverride.SOCIAL.name)
            ),
            InstalledAppInfo(AppShortcut("com.example.util", "Main", "Files", isGame = false, isPinnedToHome = true))
        )
        val emuPkgs = setOf("com.retroarch")

        val counts = AppsCatalogHelper.categoryCounts(apps, emuPkgs)
        assertEquals(7, counts[AppsFilter.ALL])
        assertEquals(1, counts[AppsFilter.GAMES])
        assertEquals(1, counts[AppsFilter.EMULATORS])
        assertEquals(2, counts[AppsFilter.STREAMING])
        assertEquals(1, counts[AppsFilter.MEDIA])
        assertEquals(1, counts[AppsFilter.SOCIAL])
        assertEquals(1, counts[AppsFilter.UTILITIES])
        assertEquals(2, counts[AppsFilter.PINNED])

        assertEquals(listOf("Cool Game"), AppsCatalogHelper.filterApps(apps, AppsFilter.GAMES, emuPkgs).map { it.shortcut.label })
        assertEquals(listOf("RetroArch"), AppsCatalogHelper.filterApps(apps, AppsFilter.EMULATORS, emuPkgs).map { it.shortcut.label })
        assertEquals(listOf("Moonlight", "Netflix"), AppsCatalogHelper.filterApps(apps, AppsFilter.STREAMING, emuPkgs).map { it.shortcut.label })
        assertEquals(listOf("Spotify"), AppsCatalogHelper.filterApps(apps, AppsFilter.MEDIA, emuPkgs).map { it.shortcut.label })
        assertEquals(listOf("Mystery App"), AppsCatalogHelper.filterApps(apps, AppsFilter.SOCIAL, emuPkgs).map { it.shortcut.label })
        assertEquals(listOf("Files"), AppsCatalogHelper.filterApps(apps, AppsFilter.UTILITIES, emuPkgs).map { it.shortcut.label })
        assertEquals(listOf("Files", "RetroArch"), AppsCatalogHelper.filterApps(apps, AppsFilter.PINNED, emuPkgs).map { it.shortcut.label })

        // Empty categories are hidden while ALL and PINNED stay visible
        val sparseCounts = mapOf(
            AppsFilter.ALL to 1,
            AppsFilter.GAMES to 0,
            AppsFilter.EMULATORS to 1,
            AppsFilter.STREAMING to 0,
            AppsFilter.MEDIA to 0,
            AppsFilter.UTILITIES to 0,
            AppsFilter.SOCIAL to 0,
            AppsFilter.PINNED to 0
        )
        assertEquals(
            listOf(AppsFilter.ALL, AppsFilter.EMULATORS, AppsFilter.PINNED),
            AppsCatalogHelper.visibleCategories(sparseCounts)
        )
    }

    @Test
    fun floatingControllerSimulation_spreadsAcrossViewportAndBouncesWithoutOverlap() {
        val sim = FloatingControllerSimulation(count = 10)
        val w = 1280f
        val h = 720f
        val density = 2f
        sim.ensureInitialized(w, h, density)

        assertEquals(10, sim.bodies.size)
        assertTrue("Expected left viewport coverage", sim.bodies.minOf { it.x } < w * 0.25f)
        assertTrue("Expected right viewport coverage", sim.bodies.maxOf { it.x } > w * 0.75f)
        assertTrue("Expected top viewport coverage", sim.bodies.minOf { it.y } < h * 0.35f)
        assertTrue("Expected bottom viewport coverage", sim.bodies.maxOf { it.y } > h * 0.65f)

        for (i in sim.bodies.indices) {
            for (j in i + 1 until sim.bodies.size) {
                val a = sim.bodies[i]
                val b = sim.bodies[j]
                assertTrue(
                    "Initial spawn overlap between $i and $j",
                    hypot(b.x - a.x, b.y - a.y) >= (a.radius + b.radius) - 1.5f
                )
            }
        }

        repeat(120) {
            sim.step(dtSec = 1f / 60f, width = w, height = h, density = density)
        }
        for (i in sim.bodies.indices) {
            val a = sim.bodies[i]
            assertTrue("Body $i escaped X bounds", a.x in a.radius..(w - a.radius))
            assertTrue("Body $i escaped Y bounds", a.y in a.radius..(h - a.radius))
            for (j in i + 1 until sim.bodies.size) {
                val b = sim.bodies[j]
                assertTrue(
                    "Body overlap after simulation between $i and $j",
                    hypot(b.x - a.x, b.y - a.y) >= (a.radius + b.radius) - 2.0f
                )
            }
        }
    }

    @Test
    fun gameBoxArtZoomMath_fillsUncappedEdgeToEdgeAndZoomsOutOnFocus() {
        val landscapeFill = GameBoxArtZoomMath.computeFillScale(boxWidth = 140f, boxHeight = 200f, imageAspect = 1.45f)
        assertTrue("Expected landscape fill > 2.1f without old 1.92f cap, got $landscapeFill", landscapeFill > 2.1f)
        val squareFill = GameBoxArtZoomMath.computeFillScale(boxWidth = 140f, boxHeight = 200f, imageAspect = 1.0f)
        assertTrue("Expected square fill > 1.4f, got $squareFill", squareFill > 1.4f)
        val portraitFill = GameBoxArtZoomMath.computeFillScale(boxWidth = 140f, boxHeight = 200f, imageAspect = 0.70f)
        assertEquals(1.04f, portraitFill, 0.01f)
        assertEquals(0.93f, GameBoxArtZoomMath.interpolateScale(landscapeFill, 0f), 0.001f)
        assertEquals(landscapeFill, GameBoxArtZoomMath.interpolateScale(landscapeFill, 1f), 0.001f)
    }

    @Test
    fun consoleToastClassifier_mapsSemanticNotificationTones() {
        assertEquals(ConsoleToastTone.ERROR, ConsoleToastClassifier.classify("Could not launch game."))
        assertEquals(ConsoleToastTone.WARNING, ConsoleToastClassifier.classify("Tip: Exit Dolphin before switching discs."))
        assertEquals(ConsoleToastTone.SUCCESS, ConsoleToastClassifier.classify("Pinned RetroArch."))
        assertEquals(ConsoleToastTone.SUCCESS, ConsoleToastClassifier.classify("Files: Category set to Utilities."))
        assertEquals(ConsoleToastTone.ACCENT, ConsoleToastClassifier.classify("Filter: Streaming"))
    }

    @Test
    fun downloadsQueueOrderer_pinsActiveDownloadingItemFirst() {
        fun item(id: String, status: DownloadQueueStatus) = DownloadQueueItem(
            id = id,
            gameId = "g_$id",
            rommRomId = id,
            consoleId = "snes",
            title = "Title $id",
            fileName = "$id.sfc",
            targetFolderUri = "file:///roms",
            storageSource = "internal",
            status = status
        )
        val ordered = DownloadsQueueOrderer.orderForDisplay(
            listOf(
                item("done", DownloadQueueStatus.COMPLETED),
                item("paused", DownloadQueueStatus.PAUSED),
                item("queued", DownloadQueueStatus.QUEUED),
                item("active", DownloadQueueStatus.DOWNLOADING),
                item("failed", DownloadQueueStatus.FAILED)
            )
        )
        assertEquals(
            listOf("active", "queued", "paused", "failed", "done"),
            ordered.map { it.id }
        )
    }
}

