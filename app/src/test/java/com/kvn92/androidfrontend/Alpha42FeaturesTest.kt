package com.kvn92.androidfrontend

import androidx.compose.ui.graphics.vector.PathParser
import com.kvn92.androidfrontend.core.system.ChangelogParser
import com.kvn92.androidfrontend.core.system.EmulatorLaunchMeta
import com.kvn92.androidfrontend.core.system.EmulatorPresetCatalog
import com.kvn92.androidfrontend.core.system.buildCandidateIntentSpecs
import com.kvn92.androidfrontend.data.model.AppLaunchScreen
import com.kvn92.androidfrontend.data.model.BulkScrapeQueueState
import com.kvn92.androidfrontend.data.model.CompanionDimPolicy
import com.kvn92.androidfrontend.data.model.DownloadQueueItem
import com.kvn92.androidfrontend.data.model.DownloadQueueStatus
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import com.kvn92.androidfrontend.data.model.PreferredAppScreen
import com.kvn92.androidfrontend.data.model.ScrapeQueueMode
import com.kvn92.androidfrontend.data.remote.impl.UpdateFlowState
import com.kvn92.androidfrontend.ui.components.FloatingControllerSimulation
import com.kvn92.androidfrontend.ui.components.FloatingControllerVectors
import com.kvn92.androidfrontend.ui.components.TopEdgeTransferResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

class Alpha42FeaturesTest {

    @Test
    fun emulatorPresets_prioritizeWatermelonDsAzaharRfAndEdenDuo_andHealAliases() {
        val ndsPresets = EmulatorPresetCatalog.presetsForConsole("nds")
        assertTrue("Expected NDS presets", ndsPresets.isNotEmpty())
        val ndsFirst = ndsPresets.first()
        assertEquals("me.magnum.melondualds", ndsFirst.packageName)
        assertTrue(
            "Expected WatermelonDS to report RetroAchievements support",
            EmulatorPresetCatalog.metadataForProfile(ndsFirst).supportsRetroAchievements
        )

        val n3dsPresets = EmulatorPresetCatalog.presetsForConsole("3ds")
        assertTrue("Expected 3DS presets", n3dsPresets.isNotEmpty())
        assertEquals("io.github.rfandango.azahar", n3dsPresets.first().packageName)

        val switchPresets = EmulatorPresetCatalog.presetsForConsole("switch")
        assertTrue("Expected Switch presets", switchPresets.isNotEmpty())
        assertEquals("dev.igawa6.edenduo", switchPresets.first().packageName)

        val switch2Presets = EmulatorPresetCatalog.presetsForConsole("switch2")
        assertTrue("Expected Switch 2 presets", switch2Presets.isNotEmpty())
        assertEquals("dev.igawa6.edenduo", switch2Presets.first().packageName)

        // Custom profile pointing to launcher menu aliases should auto-heal to direct EmulatorActivity + LAUNCH_ROM
        for (alias in listOf(
            "me.magnum.melonds.ui.romlist.RomListActivity",
            "me.magnum.melondualds.DefaultIcon",
            "me.magnum.melonds.MainActivity"
        )) {
            val customProfile = EmulatorProfile(
                id = "custom_nds_test",
                consoleId = "nds",
                displayName = "WatermelonDS Custom",
                packageName = "me.magnum.melondualds",
                activityName = alias,
                launchAction = "android.intent.action.VIEW",
                extraArgsJson = EmulatorLaunchMeta(EmulatorLaunchMeta.STRATEGY_CUSTOM).toJson()
            )
            val specs = buildCandidateIntentSpecs(
                profile = customProfile,
                meta = EmulatorLaunchMeta.fromJson(customProfile.extraArgsJson),
                shareableUriString = "content://example/roms/mario_kart_ds.nds",
                rawFilePath = "/storage/emulated/0/ROMs/nds/mario_kart_ds.nds"
            )
            assertTrue("Expected candidate specs for alias $alias", specs.isNotEmpty())
            val primary = specs.first()
            assertEquals("me.magnum.melondualds.LAUNCH_ROM", primary.action)
            assertEquals("me.magnum.melondualds", primary.componentPackage)
            assertEquals("me.magnum.melonds.ui.emulator.EmulatorActivity", primary.componentClass)
            assertEquals("content://example/roms/mario_kart_ds.nds", primary.dataUri)
        }
    }

    @Test
    fun screenLaunchRouting_andDualScreenEmulatorPolicy() {
        assertTrue(CompanionDimPolicy.isDualScreenEmulatorPackage("me.magnum.melondualds.nightly"))
        assertTrue(CompanionDimPolicy.isDualScreenEmulatorPackage("io.github.rfandango.azahar"))
        assertTrue(CompanionDimPolicy.isDualScreenEmulatorPackage("dev.igawa6.edenduo"))
        assertFalse(CompanionDimPolicy.isDualScreenEmulatorPackage("org.dolphinemu.dolphinemu"))

        assertFalse(
            CompanionDimPolicy.isEligibleSingleScreenGameSession(
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "switch",
                emulatorPackageName = "dev.igawa6.edenduo"
            )
        )
        assertTrue(
            CompanionDimPolicy.isEligibleSingleScreenGameSession(
                hasActiveSession = true,
                isAndroidAppSession = false,
                consoleId = "snes",
                emulatorPackageName = "com.retroarch.aarch64"
            )
        )

        assertEquals(
            AppLaunchScreen.BOTTOM_SECONDARY,
            PreferredAppScreen.DEFAULT.resolveEffective(AppLaunchScreen.BOTTOM_SECONDARY)
        )
        assertEquals(
            AppLaunchScreen.TOP_PRIMARY,
            PreferredAppScreen.DEFAULT.resolveEffective(AppLaunchScreen.TOP_PRIMARY)
        )
        assertEquals(
            AppLaunchScreen.TOP_PRIMARY,
            PreferredAppScreen.TOP_PRIMARY.resolveEffective(AppLaunchScreen.BOTTOM_SECONDARY)
        )
        assertEquals(
            AppLaunchScreen.BOTTOM_SECONDARY,
            PreferredAppScreen.BOTTOM_SECONDARY.resolveEffective(AppLaunchScreen.TOP_PRIMARY)
        )
    }

    @Test
    fun topEdgeTransferResolver_enforcesPriorityAndCompletionFlares() {
        val activeRom = DownloadQueueItem(
            id = "dl1",
            gameId = "g1",
            rommRomId = "r1",
            consoleId = "nds",
            title = "Test DS Game",
            fileName = "test.nds",
            targetFolderUri = "content://roms",
            storageSource = "PRIMARY",
            status = DownloadQueueStatus.DOWNLOADING,
            bytesDownloaded = 50L,
            totalBytes = 100L
        )
        val completedRom = activeRom.copy(
            status = DownloadQueueStatus.COMPLETED,
            bytesDownloaded = 100L
        )
        val activeUpdate = UpdateFlowState.Downloading("v0.1.0-alpha.42", 0.3f)
        val verifyingUpdate = UpdateFlowState.Verifying("v0.1.0-alpha.42")
        val activeScrape = BulkScrapeQueueState(
            isRunning = true,
            mode = ScrapeQueueMode.MISSING_ONLY,
            total = 10,
            completed = 4
        )
        val finishedScrape = BulkScrapeQueueState(
            isRunning = false,
            mode = ScrapeQueueMode.MISSING_ONLY,
            total = 10,
            completed = 10,
            wasCancelled = false
        )

        // Priority 1: ROM download beats update and scrape
        val romSignal = TopEdgeTransferResolver.resolveActive(
            downloadTasks = listOf(activeRom),
            updateState = activeUpdate,
            scrapeQueueState = activeScrape
        )
        assertNotNull(romSignal)
        assertEquals("rom:dl1", romSignal!!.itemKey)
        assertEquals(0.5f, romSignal.progressFraction, 0.001f)

        // Priority 2: Update beats scrape when ROM finishes
        val updateSignal = TopEdgeTransferResolver.resolveActive(
            downloadTasks = listOf(completedRom),
            updateState = activeUpdate,
            scrapeQueueState = activeScrape
        )
        assertNotNull(updateSignal)
        assertEquals("update:v0.1.0-alpha.42", updateSignal!!.itemKey)
        assertEquals(0.3f, updateSignal.progressFraction, 0.001f)

        assertTrue(
            "Expected ROM completion flare",
            TopEdgeTransferResolver.didItemComplete(
                previous = romSignal,
                current = updateSignal,
                downloadTasks = listOf(completedRom),
                updateState = activeUpdate,
                scrapeQueueState = activeScrape
            )
        )

        // Priority 3: Scrape active when no ROM or update is downloading
        val scrapeSignal = TopEdgeTransferResolver.resolveActive(
            downloadTasks = listOf(completedRom),
            updateState = verifyingUpdate,
            scrapeQueueState = activeScrape
        )
        assertNotNull(scrapeSignal)
        assertEquals("scrape:MISSING_ONLY:10", scrapeSignal!!.itemKey)
        assertEquals(0.4f, scrapeSignal.progressFraction, 0.001f)

        assertTrue(
            "Expected update completion flare",
            TopEdgeTransferResolver.didItemComplete(
                previous = updateSignal,
                current = scrapeSignal,
                downloadTasks = listOf(completedRom),
                updateState = verifyingUpdate,
                scrapeQueueState = activeScrape
            )
        )

        // Idle once scrape completes
        val idleSignal = TopEdgeTransferResolver.resolveActive(
            downloadTasks = listOf(completedRom),
            updateState = UpdateFlowState.Idle,
            scrapeQueueState = finishedScrape
        )
        assertNull(idleSignal)
        assertTrue(
            "Expected scrape completion flare",
            TopEdgeTransferResolver.didItemComplete(
                previous = scrapeSignal,
                current = null,
                downloadTasks = listOf(completedRom),
                updateState = UpdateFlowState.Idle,
                scrapeQueueState = finishedScrape
            )
        )
    }

    @Test
    fun floatingControllerVectorsAndSimulation_parseAllElevenAndStayNonOverlapping() {
        assertEquals(11, FloatingControllerVectors.COUNT)
        assertEquals(11, FloatingControllerVectors.SPECS.size)

        val parser = PathParser()
        for (spec in FloatingControllerVectors.SPECS) {
            assertTrue("Blank path for ${spec.id}", spec.pathData.isNotBlank())
            assertTrue("Non-positive aspect ratio for ${spec.id}", spec.aspectRatio > 0f)
            val nodes = parser.parsePathString(spec.pathData).toNodes()
            assertTrue("Parsed zero path nodes for ${spec.id}", nodes.isNotEmpty())
        }

        val sim = FloatingControllerSimulation(count = 11)
        val w = 1280f
        val h = 720f
        val density = 2f
        sim.ensureInitialized(w, h, density)

        assertEquals(11, sim.bodies.size)
        for (body in sim.bodies) {
            assertTrue(
                "Expected smaller controller width (60..96px at 2x density), got ${body.widthPx}",
                body.widthPx in 58f..98f
            )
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
                    "Body overlap between $i and $j",
                    hypot(b.x - a.x, b.y - a.y) >= (a.radius + b.radius) - 2.0f
                )
            }
        }
    }

    @Test
    fun changelogAlpha42_hasBundledIllustrationsAndSwitchesOnSummaryTab() {
        val repoRoot = listOf(File(".."), File("."))
            .firstOrNull { File(it, "CHANGELOG.md").isFile }
        assertNotNull("Expected CHANGELOG.md in repository root", repoRoot)
        val markdown = File(repoRoot!!, "CHANGELOG.md").readText(Charsets.UTF_8)

        val digest = ChangelogParser.buildSummaryDigest(
            markdown = markdown,
            currentVersionName = "0.1.0-alpha.42",
            isPostUpdate = false
        )
        assertNotNull(digest)
        assertEquals("v0.1.0-alpha.42", digest!!.currentVersionTag)
        assertEquals("Expected 4 illustrations in v0.1.0-alpha.42", 4, digest.screenshots.size)

        for (shot in digest.screenshots) {
            val imageFile = File(repoRoot, shot.path)
            assertTrue("Missing changelog asset ${shot.path}", imageFile.isFile && imageFile.length() > 0L)
        }

        val summaryCurrentShots = ChangelogParser.screenshotsForView(
            digest = digest,
            isFullTab = false,
            historyChipIndex = 0
        )
        assertEquals(4, summaryCurrentShots.size)

        // Switching to an older release on the Summary tab should switch screenshots to that release
        val olderChipIndex = digest.historySections
            .indexOfFirst { it.versionTag == "v0.1.0-alpha.42" } + 1
        val summaryOlderShots = ChangelogParser.screenshotsForView(
            digest = digest,
            isFullTab = false,
            historyChipIndex = olderChipIndex
        )
        assertTrue(
            "Expected Summary tab history chip 1 to not reuse alpha.42 screenshots",
            summaryOlderShots.map { it.path } != summaryCurrentShots.map { it.path }
        )
    }
}
