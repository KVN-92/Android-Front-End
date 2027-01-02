package com.kvn92.arcds

import com.kvn92.arcds.core.input.ControllerCommand
import com.kvn92.arcds.core.system.NativeSystemProbes
import com.kvn92.arcds.core.system.PinpointTelemetry
import com.kvn92.arcds.data.model.ArtworkDecodeOffender
import com.kvn92.arcds.data.model.ConsolePhysicalCatalog
import com.kvn92.arcds.data.model.CpuThreadUsage
import com.kvn92.arcds.data.model.FullAppStressReport
import com.kvn92.arcds.data.model.FullAppStressScoring
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LaunchBoxScraperConfig
import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryViewMode
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.data.model.NativeRamBreakdown
import com.kvn92.arcds.data.model.RecompositionHotspot
import com.kvn92.arcds.data.model.StressPhaseGrade
import com.kvn92.arcds.data.model.StressPhaseId
import com.kvn92.arcds.data.model.StressPhaseResult
import com.kvn92.arcds.data.model.StressResourceAudit
import com.kvn92.arcds.data.model.StressTestTarget
import com.kvn92.arcds.data.model.VideoPreviewUrlResolver
import com.kvn92.arcds.ui.components.BookshelfConfirmActionType
import com.kvn92.arcds.ui.components.BookshelfLayoutMath
import com.kvn92.arcds.ui.components.CardSurfaceLightingMath
import com.kvn92.arcds.ui.components.CompanionShowcaseLogic
import com.kvn92.arcds.ui.components.ReelCarouselMath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class Alpha85FeaturesAndPinpointTest {

    @After
    fun tearDown() {
        PinpointTelemetry.endSession()
    }

    // ─── 1. Uncropped Fit-Inside Video Scaling & Direct-Stream Priority ──────────────────────

    @Test
    fun fitInsideVideoScalingNeverCropsOrUpsizesBeyondContainer() {
        // 16:9 video in a tall 4:3 container -> letterboxed vertically (scaleX == 1, scaleY < 1)
        val (sxWide, syWide) = CompanionShowcaseLogic.computeFitInsideScale(
            viewWidth = 800,
            viewHeight = 600,
            videoWidth = 1920,
            videoHeight = 1080
        )
        assertEquals(1f, sxWide, 0.001f)
        assertEquals(0.75f, syWide, 0.005f)
        assertTrue(sxWide <= 1.001f && syWide <= 1.001f)

        // 4:3 retro gameplay video in a 16:9 container -> pillarboxed horizontally (scaleY == 1, scaleX < 1)
        val (sxTall, syTall) = CompanionShowcaseLogic.computeFitInsideScale(
            viewWidth = 1280,
            viewHeight = 720,
            videoWidth = 640,
            videoHeight = 480
        )
        assertEquals(0.75f, sxTall, 0.005f)
        assertEquals(1f, syTall, 0.001f)

        // Exact aspect match -> (1, 1)
        val (sxMatch, syMatch) = CompanionShowcaseLogic.computeFitInsideScale(1280, 720, 1920, 1080)
        assertEquals(1f, sxMatch, 0.001f)
        assertEquals(1f, syMatch, 0.001f)
    }

    @Test
    fun videoPreviewUrlResolverPrioritizesLocalThenDirectMp4ThenYouTube() {
        val local = "file:///storage/emulated/0/ArcDS/media/snes/mario.mp4"
        val mp4 = "https://cdn.example.com/trailers/mario.mp4"
        val yt = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"

        assertEquals(local, VideoPreviewUrlResolver.pickPreferredVideoUrl(listOf(yt, mp4, local), allowYouTube = true))
        assertEquals(mp4, VideoPreviewUrlResolver.pickPreferredVideoUrl(listOf(yt, mp4), allowYouTube = true))
        assertEquals(yt, VideoPreviewUrlResolver.pickPreferredVideoUrl(listOf(yt), allowYouTube = true))
        assertNull(VideoPreviewUrlResolver.pickPreferredVideoUrl(listOf(yt), allowYouTube = false))
        assertEquals(mp4, VideoPreviewUrlResolver.pickPreferredVideoUrl(listOf(yt, mp4), allowYouTube = false))

        // LaunchBoxScraperConfig persists directVideosOnlyLowRam and defaults false (YouTube enabled by default)
        val defaults = LaunchBoxScraperConfig()
        assertFalse(defaults.directVideosOnlyLowRam)
        val lowRam = defaults.copy(directVideosOnlyLowRam = true)
        val roundTrip = LaunchBoxScraperConfig.fromJson(lowRam.toJson())
        assertTrue(roundTrip.directVideosOnlyLowRam)
    }

    // ─── 2. Dynamic Vertical Centering of Top Logo for Horizontal Box Art ────────────────────

    @Test
    fun horizontalBoxArtLowersCarouselTopLogoToStayVerticallyCentered() {
        val snesSpec = ConsolePhysicalCatalog.boxSpecFor("snes")
        val ps2Spec = ConsolePhysicalCatalog.boxSpecFor("ps2")
        assertTrue("SNES should be wider than tall", snesSpec.aspectRatio > 1.2f)
        assertTrue("PS2 should be taller than wide", ps2Spec.aspectRatio < 0.85f)

        val heroW = 240f
        val heroH = 260f
        val snesLayout = ReelCarouselMath.solvePhysicalCardSizeAndBottomAlignPx(
            spec = snesSpec,
            heroWidthPx = heroW,
            heroHeightPx = heroH,
            viewportWidthPx = 1280f,
            viewportHeightPx = 720f,
            isHorizontal = true
        )
        val ps2Layout = ReelCarouselMath.solvePhysicalCardSizeAndBottomAlignPx(
            spec = ps2Spec,
            heroWidthPx = heroW,
            heroHeightPx = heroH,
            viewportWidthPx = 1280f,
            viewportHeightPx = 720f,
            isHorizontal = true
        )

        assertTrue(
            "Horizontal SNES box should sit lower on the shared floor line (bottomAlignOffsetPx=${snesLayout.bottomAlignOffsetPx} vs PS2 ${ps2Layout.bottomAlignOffsetPx})",
            snesLayout.bottomAlignOffsetPx > ps2Layout.bottomAlignOffsetPx + 20f
        )

        val snesLogoTop = ReelCarouselMath.solveTopLogoPlacementDp(
            viewportHeightDp = 720f,
            heroHeightDp = heroH,
            verticalTrackShiftDp = 12f,
            isHorizontal = true,
            logoSlotHeightDp = 110f,
            bottomAlignOffsetDp = snesLayout.bottomAlignOffsetPx
        )
        val ps2LogoTop = ReelCarouselMath.solveTopLogoPlacementDp(
            viewportHeightDp = 720f,
            heroHeightDp = heroH,
            verticalTrackShiftDp = 12f,
            isHorizontal = true,
            logoSlotHeightDp = 110f,
            bottomAlignOffsetDp = ps2Layout.bottomAlignOffsetPx
        )
        assertTrue(
            "SNES logo top ($snesLogoTop dp) should shift down relative to tall PS2 box ($ps2LogoTop dp)",
            snesLogoTop > ps2LogoTop + 10f
        )
    }

    // ─── 3. Tight ~1.05x Stage Spotlight Zero Neighbor Spill ─────────────────────────────────

    @Test
    fun tightStageSpotlightHasCrispCutoffAndZeroNeighborSpill() {
        assertTrue(CardSurfaceLightingMath.STAGE_BEAM_BOTTOM_HALF_FRAC in 0.65f..0.75f)
        assertTrue(CardSurfaceLightingMath.GRID_CONE_BOTTOM_HALF_FRAC in 0.63f..0.73f)
        assertTrue(CardSurfaceLightingMath.STAGE_EDGE_INNER_STOP in 0.50f..0.62f)

        val focused = CardSurfaceLightingMath.sampleFor(
            offset = 0f,
            tiltAngleDeg = 0f,
            isHorizontal = true,
            isLightTheme = false,
            focusSpotlightIntensity = 1f
        )
        val neighborLeft = CardSurfaceLightingMath.sampleFor(
            offset = -1f,
            tiltAngleDeg = 32f,
            isHorizontal = true,
            isLightTheme = false,
            focusSpotlightIntensity = 1f
        )
        val neighborRight = CardSurfaceLightingMath.sampleFor(
            offset = 1f,
            tiltAngleDeg = -32f,
            isHorizontal = true,
            isLightTheme = false,
            focusSpotlightIntensity = 1f
        )
        assertTrue(focused.spotlightAlpha in 0.035f..0.050f)
        assertEquals(0f, neighborLeft.spotlightAlpha, 0.0001f)
        assertEquals(0f, neighborRight.spotlightAlpha, 0.0001f)
        assertEquals(0f, neighborLeft.sheenAlpha, 0.0001f)
        assertEquals(0f, neighborRight.sheenAlpha, 0.0001f)
    }

    // ─── 4. Games-Only Alphabetical Bookshelf View & 2-Step Pull -> Launch ───────────────────

    @Test
    fun bookshelfViewIsGamesOnlyWithThreeShelfDensitiesAndFullWidthStage() {
        assertFalse("Consoles must NOT allow Bookshelf", LibraryViewMode.consoleEntries.contains(LibraryViewMode.BOOKSHELF))
        assertTrue("Games MUST allow Bookshelf", LibraryViewMode.gameEntries.contains(LibraryViewMode.BOOKSHELF))
        assertEquals(LibraryViewMode.CAROUSEL, LibraryViewMode.BOOKSHELF.coerceForConsoles())

        assertEquals(2, LibraryDisplayDensity.LARGE.bookshelfVisibleShelves)
        assertEquals(3, LibraryDisplayDensity.MEDIUM.bookshelfVisibleShelves)
        assertEquals(4, LibraryDisplayDensity.SMALL.bookshelfVisibleShelves)
        assertEquals(3, LibraryDisplayDensity.bookshelfEntries.size)

        val singleScreenCfg = LibraryScreenCustomizationConfig.forUserSelection(
            scope = com.kvn92.arcds.data.model.LibraryScreenScope.GAMES_SCREEN,
            isSingleScreen = true,
            viewMode = LibraryViewMode.BOOKSHELF,
            gridDensity = LibraryDisplayDensity.MEDIUM,
            listDensity = LibraryDisplayDensity.MEDIUM,
            bookshelfDensity = LibraryDisplayDensity.LARGE
        )
        assertEquals(MetadataPlacement.OFF, singleScreenCfg.metadataPlacement)
        assertEquals(LibraryDisplayDensity.LARGE, singleScreenCfg.bookshelfDensity)
    }

    @Test
    fun bookshelfGroupsNonEmptyShelvesNavigatesByXAndEnforcesTwoStepConfirm() {
        val games = listOf(
            sampleGame("g1", "007 GoldenEye", "n64"),
            sampleGame("g2", "Chrono Trigger", "snes"),
            sampleGame("g3", "The Legend of Zelda: A Link to the Past", "snes"),
            sampleGame("g4", "Advance Wars", "gba"),
            sampleGame("g5", "Animal Crossing", "gamecube"),
            sampleGame("g6", "Castlevania: Symphony of the Night", "ps1")
        )
        val shelves = BookshelfLayoutMath.buildShelves(games, shelfInteriorHeightDp = 160f)
        // Non-empty letters only: #, A, C, L (ignoring "The ")
        assertEquals(listOf('#', 'A', 'C', 'L'), shelves.map { it.letter })
        assertEquals(listOf("Advance Wars", "Animal Crossing"), shelves[1].entries.map { it.title })
        assertEquals(listOf("Castlevania: Symphony of the Night", "Chrono Trigger"), shelves[2].entries.map { it.title })

        // Right from last item on # shelf flows to first item on A shelf
        val g1Idx = shelves[0].entries.first().gameIndex
        val nextRight = BookshelfLayoutMath.navigate(shelves, g1Idx, ControllerCommand.MOVE_RIGHT, isPulledOut = false)
        assertEquals(shelves[1].entries.first().gameIndex, nextRight)

        // Down from A shelf moves to C shelf preserving horizontal X alignment
        val aSecondIdx = shelves[1].entries[1].gameIndex
        val downFromA = BookshelfLayoutMath.navigate(shelves, aSecondIdx, ControllerCommand.MOVE_DOWN, isPulledOut = false)
        assertEquals(shelves[2].entries[1].gameIndex, downFromA)

        // Down/Up disabled while pulled out inspecting 3D box, while Left/Right swaps smoothly
        assertNull(BookshelfLayoutMath.navigate(shelves, aSecondIdx, ControllerCommand.MOVE_DOWN, isPulledOut = true))
        assertNotNull(BookshelfLayoutMath.navigate(shelves, aSecondIdx, ControllerCommand.MOVE_RIGHT, isPulledOut = true))

        // RB jumps directly to next letter shelf
        val rbJump = BookshelfLayoutMath.navigate(shelves, aSecondIdx, ControllerCommand.NEXT_HUB, isPulledOut = false)
        assertEquals(shelves[2].entries.first().gameIndex, rbJump)

        // 2-step A Pull -> A Launch state machine
        assertEquals(BookshelfConfirmActionType.PULL_OUT, BookshelfLayoutMath.resolveConfirm("g2", pulledOutGameId = null))
        assertEquals(BookshelfConfirmActionType.PULL_OUT, BookshelfLayoutMath.resolveConfirm("g2", pulledOutGameId = "g3"))
        assertEquals(BookshelfConfirmActionType.LAUNCH, BookshelfLayoutMath.resolveConfirm("g2", pulledOutGameId = "g2"))
    }

    // ─── 5. Surgical Stress Test 5-Layer Pinpoint Profiler & Dated Folder Naming ─────────────

    @Test
    fun nativeSystemProbesParsesProcStatThreadDeltasAndSmapsSubsystems() {
        // Thread name containing spaces AND nested parentheses must parse safely via lastIndexOf(')')
        val statLine = "4321 (RenderThread (0)) R 1 1 1 0 -1 4194304 10 0 0 0 120 30 0 0 20 0 40 0 100 0 0"
        val parsed = NativeSystemProbes.parseProcStatCpuTicks(statLine)
        assertNotNull(parsed)
        assertEquals("RenderThread (0)", parsed!!.first)
        assertEquals(150L, parsed.second)

        val before = mapOf(
            10 to NativeSystemProbes.ThreadCpuSample(10, "main", 100L),
            20 to NativeSystemProbes.ThreadCpuSample(20, "RenderThread", 200L)
        )
        val after = mapOf(
            10 to NativeSystemProbes.ThreadCpuSample(10, "main", 140L),        // +40 ticks = 400ms in 1000ms = 40%
            20 to NativeSystemProbes.ThreadCpuSample(20, "RenderThread", 285L) // +85 ticks = 850ms in 1000ms = 85%
        )
        val top = NativeSystemProbes.computeTopCpuThreads(before, after, wallMs = 1_000L, clockTicksPerSec = 100L, limit = 5)
        assertEquals(2, top.size)
        assertEquals("RenderThread", top[0].threadName)
        assertEquals(85f, top[0].cpuCorePercent, 0.2f)
        assertEquals("main", top[1].threadName)
        assertEquals(40f, top[1].cpuCorePercent, 0.2f)

        val smaps = """
            71000000-72000000 r-xp 00000000 fd:01 123 /product/app/TrichromeLibrary/TrichromeLibrary.apk
            Pss:              204800 kB
            72000000-73000000 rw-p 00000000 00:00 0 /dev/kgsl-3d0
            Pss:              102400 kB
            73000000-74000000 rw-p 00000000 00:00 0 [anon:scudo:primary]
            Pss:               51200 kB
            74000000-75000000 rw-p 00000000 00:00 0 /data/data/com.kvn92.arcds/databases/launcher.db
            Pss:               10240 kB
        """.trimIndent().lineSequence()
        val ram = NativeSystemProbes.parseSmapsMemoryBreakdown(smaps, label = "Peak")
        assertTrue(ram.parsedFromSmaps)
        assertEquals(200f, ram.webViewChromiumMb, 0.5f)
        assertEquals(100f, ram.gpuGrallocKgslMb, 0.5f)
        assertEquals(50f, ram.skiaHwuiNativeHeapMb, 0.5f)
        assertEquals(10f, ram.sqliteRoomMb, 0.5f)
        assertEquals(360f, ram.totalPssMb, 0.5f)
    }

    @Test
    fun datedStressFolderNamesIncludeDateTimeAndOptionalProbeSlug() {
        val utc = TimeZone.getTimeZone("UTC")
        // 2027-01-01 18:26:40 UTC
        val epochMs = 1_798_828_000_000L
        assertEquals(
            "stress_test_2027-01-01_18-26-40",
            NativeSystemProbes.formatDatedStressFolderName(epochMs, targetSlug = "full", timeZone = utc)
        )
        assertEquals(
            "stress_test_2027-01-01_18-26-40_carousel",
            NativeSystemProbes.formatDatedStressFolderName(epochMs, targetSlug = "carousel", timeZone = utc)
        )
    }

    @Test
    fun baselineContaminatedGradingPinpointCulpritsAndPhaseDiffsWorkEndToEnd() {
        // Pre-run RAM already at 760 MB on a 12 GB device (PSS warn ~720 MB):
        // an innocent phase with +4 MB delta should PASS (not falsely FAIL for inherited WebView RAM).
        assertTrue(FullAppStressScoring.isBaselineRamContaminated(baselineRamMb = 760f, deviceTotalRamMb = 12_288f))
        val fairGrade = FullAppStressScoring.evaluatePhaseGrade(
            avgFps = 60f,
            jankPercent = 1.5f,
            worstFrameMs = 20f,
            ramDeltaMb = 4f,
            errorCount = 0,
            peakRamMb = 764f,
            deviceTotalRamMb = 12_288f,
            baselineRamMb = 760f
        )
        assertEquals(StressPhaseGrade.PASS, fairGrade)

        // PinpointTelemetry detects recompositions and duplicate multi-size decodes
        PinpointTelemetry.beginSession()
        PinpointTelemetry.markPhaseStart()
        repeat(12) { PinpointTelemetry.recordRecomposition("Reel3DCarouselStage") }
        PinpointTelemetry.recordArtworkDecode("/media/zelda.png", "DISK", 512, 512, 55L, oversized = false)
        PinpointTelemetry.recordArtworkDecode("/media/zelda.png", "DISK", 1600, 1600, 90L, oversized = true)
        val audit = PinpointTelemetry.collectArtworkAudit()
        assertEquals(2, audit.totalDecodes)
        assertEquals(1, audit.oversizedCount)
        assertEquals(1, audit.duplicateKeyCount)
        assertEquals(listOf("Reel3DCarouselStage" to 12L), PinpointTelemetry.collectPhaseRecompDeltas())

        // Culprit ranking surfaces WebView RAM & Carousel Jank cleanly
        val idlePhase = StressPhaseResult(
            phase = StressPhaseId.IDLE_BASELINE,
            grade = StressPhaseGrade.PASS,
            durationMs = 6_000L,
            avgFps = 60f,
            jankPercent = 0.5f,
            worstFrameMs = 18f,
            peakRamMb = 760f,
            ramDeltaMb = 2f,
            avgCpuPercent = 8f
        )
        val carouselPhase = StressPhaseResult(
            phase = StressPhaseId.CONSOLE_CAROUSEL,
            grade = StressPhaseGrade.WARN,
            durationMs = 8_000L,
            avgFps = 52f,
            jankPercent = 22f,
            worstFrameMs = 115f,
            peakRamMb = 780f,
            ramDeltaMb = 20f,
            avgCpuPercent = 64f,
            avgGpuMs = 14.2f,
            avgDrawMs = 5.5f
        )
        val culprits = FullAppStressScoring.buildPinpointCulprits(
            phases = listOf(idlePhase, carouselPhase),
            audit = StressResourceAudit(peakGraphicsMb = 95f),
            nativeRamPreflight = NativeRamBreakdown("Preflight", totalPssMb = 760f, webViewChromiumMb = 310f),
            nativeRamPeak = NativeRamBreakdown("Peak", totalPssMb = 780f, webViewChromiumMb = 310f),
            sessionTopCpuThreads = listOf(CpuThreadUsage(22, "RenderThread", 68f, 5400f)),
            artworkOffenders = listOf(ArtworkDecodeOffender("zelda.png", "OVERSIZED", "1600x1600")),
            recompositionHotspots = listOf(RecompositionHotspot("Reel3DCarouselStage", 220L)),
            baselineContaminated = true
        )
        assertTrue(culprits.size >= 3)
        assertEquals(1, culprits[0].rank)
        assertEquals("RAM", culprits[0].category)

        // Phase-to-phase Before/After diff + single-file pinpoint report formatting
        val prevReport = FullAppStressReport(
            completedAtEpochMs = 1000L,
            formattedTimestamp = "2027-01-01 18:00:00",
            totalDurationMs = 51_000L,
            wasAborted = false,
            overallScore = 70,
            letterGrade = "C",
            avgFps = 46f,
            avgJankPercent = 25f,
            worstFrameMs = 180f,
            baselineRamMb = 760f,
            peakRamMb = 820f,
            finalRamMb = 770f,
            phases = listOf(carouselPhase.copy(avgFps = 44f, jankPercent = 34f, avgGpuMs = 18.5f, peakRamMb = 820f))
        )
        val curReport = prevReport.copy(
            completedAtEpochMs = 2000L,
            formattedTimestamp = "2027-01-01 18:30:00",
            overallScore = 92,
            letterGrade = "A",
            avgFps = 58f,
            avgJankPercent = 6f,
            worstFrameMs = 42f,
            peakRamMb = 780f,
            phases = listOf(idlePhase, carouselPhase),
            target = StressTestTarget.FULL_SUITE,
            runFolderPath = "/ArcDS/logs/stress_test_2027-01-01_18-30-00",
            baselineContaminated = true,
            culprits = culprits
        )
        val delta = FullAppStressScoring.computeRunDelta(curReport, prevReport)
        assertNotNull(delta)
        assertEquals(1, delta!!.phaseDiffs.size)
        assertEquals(StressPhaseId.CONSOLE_CAROUSEL, delta.phaseDiffs[0].phase)
        assertTrue(delta.phaseDiffs[0].fpsDelta > 0f)
        assertTrue(delta.phaseDiffs[0].jankDelta < 0f)

        val pinpointText = FullAppStressScoring.formatPinpointReport(curReport, delta)
        assertTrue(pinpointText.contains("RANKED PINPOINT CULPRITS"))
        assertTrue(pinpointText.contains("NATIVE RAM SUBSYSTEM MAP"))
        assertTrue(pinpointText.contains("BEFORE / AFTER DIFF"))
        assertTrue(pinpointText.contains("/ArcDS/logs/stress_test_2027-01-01_18-30-00"))
    }

    private fun sampleGame(id: String, title: String, consoleId: String): GameItem = GameItem(
        id = id,
        consoleId = consoleId,
        title = title,
        romUri = "/roms/$consoleId/$id.rom"
    )
}
