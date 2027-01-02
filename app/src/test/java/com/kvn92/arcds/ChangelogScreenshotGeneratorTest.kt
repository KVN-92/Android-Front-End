package com.kvn92.arcds

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import coil.Coil
import coil.ImageLoader
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.BackgroundMotionMode
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.CpuThreadUsage
import com.kvn92.arcds.data.model.FullAppStressReport
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LibraryDisplayDensity
import com.kvn92.arcds.data.model.NativeRamBreakdown
import com.kvn92.arcds.data.model.PhaseRunDiff
import com.kvn92.arcds.data.model.PinpointCulprit
import com.kvn92.arcds.data.model.RecompositionHotspot
import com.kvn92.arcds.data.model.ResourceStatusRating
import com.kvn92.arcds.data.model.StressPhaseGrade
import com.kvn92.arcds.data.model.StressPhaseId
import com.kvn92.arcds.data.model.StressPhaseResult
import com.kvn92.arcds.data.model.StressResourceAudit
import com.kvn92.arcds.data.model.StressRunDelta
import com.kvn92.arcds.data.model.StressTestTarget
import com.kvn92.arcds.ui.components.AtmosphericBackdrop
import com.kvn92.arcds.ui.components.BookshelfGameLibrary
import com.kvn92.arcds.ui.components.ConsoleBundledArtwork
import com.kvn92.arcds.ui.components.FullAppStressScorecardModal
import com.kvn92.arcds.ui.components.Reel3DCarouselStage
import com.kvn92.arcds.ui.components.ReelCardItem
import com.kvn92.arcds.ui.components.ReelCarouselMath
import com.kvn92.arcds.ui.theme.ArcDsTheme
import com.kvn92.arcds.ui.theme.ConsolePlatformPalette
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

/**
 * Renders 100% pixel-exact screenshots directly from real ArcDS Jetpack Compose UI components
 * at 1280x720 using Robolectric Native Graphics (Skia).
 *
 * Gated behind `-Darcds.generateScreenshots=true` so standard `:app:testDebugUnitTest` runs
 * remain instant in CI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(
    application = android.app.Application::class,
    sdk = [34],
    qualifiers = "w1280dp-h720dp-mdpi"
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChangelogScreenshotGeneratorTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var outDir: File

    @Before
    fun checkEnabled() {
        Assume.assumeTrue(
            "Skipped unless -Darcds.generateScreenshots=true is passed",
            System.getProperty("arcds.generateScreenshots") == "true"
        )
        val dirPath = System.getProperty("arcds.screenshotsOutDir")
            ?: File("docs/changelog").absolutePath
        outDir = File(dirPath).apply { mkdirs() }

        val appContext = RuntimeEnvironment.getApplication()
        Coil.setImageLoader(
            ImageLoader.Builder(appContext)
                .allowHardware(false)
                .dispatcher(Dispatchers.Unconfined)
                .build()
        )
    }

    @After
    fun tearDown() {
        Coil.reset()
    }

    @Test
    fun renderTightSpotlightConsoleCarousel() {
        val consoleIds = listOf("n64", "gc", "gba", "snes", "ps2", "dreamcast", "nds", "psp", "switch")
        val consoleNames = mapOf(
            "n64" to "Nintendo 64",
            "gc" to "Nintendo GameCube",
            "gba" to "Game Boy Advance",
            "snes" to "Super Nintendo",
            "ps2" to "PlayStation 2",
            "dreamcast" to "Sega Dreamcast",
            "nds" to "Nintendo DS",
            "psp" to "PlayStation Portable",
            "switch" to "Nintendo Switch"
        )
        val items = consoleIds.map { cid ->
            val style = ConsolePlatformPalette.forConsoleId(cid)
            ReelCardItem(
                id = cid,
                title = consoleNames[cid] ?: cid.uppercase(),
                subtitle = "16 GAMES",
                accent = style.primaryAccent,
                imageUrl = null,
                bundledArtRes = ConsoleBundledArtwork.hardwareArtRes(cid),
                consoleId = cid,
                silhouette = null,
                fitArtwork = true,
                fallbackLabel = cid.uppercase(),
                isConsole = true,
                isFolder = false,
                solidBackgroundColor = ConsolePlatformPalette.solidCardColorFor(style),
                boxSpec = null,
                spineArtUrl = null,
                clearLogoUrl = null,
                isPhysicalGameBox = false
            )
        }
        val focusedIdx = 3 // SNES centered
        val snesStyle = ConsolePlatformPalette.forConsoleId("snes")

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ArcDsTheme(themePack = ConsoleThemePack.DARK) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AtmosphericBackdrop(
                        artUrl = null,
                        platformStyle = snesStyle,
                        animatedBackground = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS,
                        backgroundMotion = BackgroundMotionMode.STATIC,
                        modifier = Modifier.fillMaxSize()
                    )
                    Reel3DCarouselStage(
                        items = items,
                        focusedIndex = focusedIdx,
                        cardAspect = ReelCarouselMath.CONSOLE_CARD_ASPECT,
                        isHorizontal = true,
                        reduceMotion = false,
                        showTopGameLogo = false,
                        showTopConsoleLogo = true,
                        isConsoleDeck = true,
                        onItemFocus = {},
                        onItemClick = {},
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        settleFramesAndAsyncImages(advanceMs = 1_800L)
        saveScreenshot("v0_1_0_alpha_85_tight_spotlight_carousel.webp")
    }

    @Test
    fun renderAlphabeticalBookshelfShelves() {
        val games = sampleBookshelfLibrary()
        val focusedIdx = games.indexOfFirst { it.id == "g_chrono" }.coerceAtLeast(0)
        val snesStyle = ConsolePlatformPalette.forConsoleId("snes")

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ArcDsTheme(themePack = ConsoleThemePack.DARK) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AtmosphericBackdrop(
                        artUrl = null,
                        platformStyle = snesStyle,
                        animatedBackground = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS,
                        backgroundMotion = BackgroundMotionMode.STATIC,
                        modifier = Modifier.fillMaxSize()
                    )
                    BookshelfGameLibrary(
                        games = games,
                        focusedIndex = focusedIdx,
                        pulledOutGameId = null,
                        bookshelfDensity = LibraryDisplayDensity.MEDIUM,
                        isSingleScreenMode = false,
                        reduceMotion = false,
                        onGameFocus = {},
                        onGameClick = {},
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        settleFramesAndAsyncImages(advanceMs = 1_200L)
        saveScreenshot("v0_1_0_alpha_85_bookshelf_shelves.webp")
    }

    @Test
    fun renderBookshelfPulledOut3dBoxStage() {
        val games = sampleBookshelfLibrary()
        val focusedIdx = games.indexOfFirst { it.id == "g_chrono" }.coerceAtLeast(0)
        val snesStyle = ConsolePlatformPalette.forConsoleId("snes")

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ArcDsTheme(themePack = ConsoleThemePack.DARK) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AtmosphericBackdrop(
                        artUrl = null,
                        platformStyle = snesStyle,
                        animatedBackground = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS,
                        backgroundMotion = BackgroundMotionMode.STATIC,
                        modifier = Modifier.fillMaxSize()
                    )
                    BookshelfGameLibrary(
                        games = games,
                        focusedIndex = focusedIdx,
                        pulledOutGameId = "g_chrono",
                        bookshelfDensity = LibraryDisplayDensity.MEDIUM,
                        isSingleScreenMode = true,
                        reduceMotion = false,
                        onGameFocus = {},
                        onGameClick = {},
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        settleFramesAndAsyncImages(advanceMs = 1_400L)
        saveScreenshot("v0_1_0_alpha_85_bookshelf_pullout_3d.webp")
    }

    @Test
    fun renderPinpointStressScorecardModal() {
        val phases = listOf(
            StressPhaseResult(
                phase = StressPhaseId.PREFLIGHT,
                grade = StressPhaseGrade.PASS,
                durationMs = 2_000L,
                avgFps = 60f,
                jankPercent = 0f,
                worstFrameMs = 16f,
                peakRamMb = 342f,
                ramDeltaMb = 0f,
                avgCpuPercent = 14f,
                peakCpuPercent = 22f,
                avgGpuMs = 2.8f,
                peakGpuMs = 3.4f,
                peakGraphicsMb = 44f,
                notes = "Input locked (Hold B 1.5s only); baseline 342 MB RAM"
            ),
            StressPhaseResult(
                phase = StressPhaseId.IDLE_BASELINE,
                grade = StressPhaseGrade.PASS,
                durationMs = 6_000L,
                avgFps = 60f,
                jankPercent = 0.4f,
                worstFrameMs = 18f,
                peakRamMb = 344f,
                ramDeltaMb = 2f,
                avgCpuPercent = 7f,
                peakCpuPercent = 11f,
                avgGpuMs = 1.9f,
                peakGpuMs = 2.6f,
                peakGraphicsMb = 45f,
                companionAvgFrameMs = 3.2f,
                companionJankPercent = 0f,
                notes = "6s hands-off idle measurement complete (0 synthetic inputs)"
            ),
            StressPhaseResult(
                phase = StressPhaseId.CONSOLE_CAROUSEL,
                grade = StressPhaseGrade.PASS,
                durationMs = 8_000L,
                avgFps = 59.2f,
                jankPercent = 3.1f,
                worstFrameMs = 34f,
                peakRamMb = 398f,
                ramDeltaMb = 54f,
                avgCpuPercent = 41f,
                peakCpuPercent = 66f,
                avgGpuMs = 5.4f,
                peakGpuMs = 7.8f,
                peakGraphicsMb = 72f,
                avgAnimMs = 1.2f,
                avgLayoutMs = 1.1f,
                avgDrawMs = 2.4f,
                avgSyncUploadMs = 0.7f,
                avgCmdIssueMs = 1.3f,
                companionAvgFrameMs = 4.6f,
                companionJankPercent = 1.2f,
                notes = "18 consoles tortured (84 inputs, multi-wrap + reversals + LB/RB)"
            ),
            StressPhaseResult(
                phase = StressPhaseId.GAME_LIST_ART_RAIL,
                grade = StressPhaseGrade.PASS,
                durationMs = 8_000L,
                avgFps = 58.6f,
                jankPercent = 4.2f,
                worstFrameMs = 41f,
                peakRamMb = 418f,
                ramDeltaMb = 20f,
                avgCpuPercent = 48f,
                peakCpuPercent = 74f,
                avgGpuMs = 6.1f,
                peakGpuMs = 8.9f,
                peakGraphicsMb = 82f,
                notes = "SNES/PS2: 46 multi-console list/bookshelf/rail ops"
            ),
            StressPhaseResult(
                phase = StressPhaseId.APP_DRAWER,
                grade = StressPhaseGrade.PASS,
                durationMs = 4_000L,
                avgFps = 59.6f,
                jankPercent = 1.8f,
                worstFrameMs = 26f,
                peakRamMb = 421f,
                ramDeltaMb = 3f,
                avgCpuPercent = 32f,
                peakCpuPercent = 51f,
                avgGpuMs = 3.9f,
                peakGpuMs = 5.2f,
                peakGraphicsMb = 78f,
                notes = "X App Drawer hammered (53 apps, GPU-only rail)"
            )
        )
        val preflightRam = NativeRamBreakdown(
            label = "Preflight",
            totalPssMb = 342f,
            webViewChromiumMb = 0f,
            gpuGrallocKgslMb = 58f,
            skiaHwuiNativeHeapMb = 94f,
            bitmapsAshmemMb = 48f,
            artDexCodeMb = 92f,
            sqliteRoomMb = 14f,
            otherMb = 36f,
            parsedFromSmaps = true
        )
        val peakRam = NativeRamBreakdown(
            label = "Peak",
            totalPssMb = 421f,
            webViewChromiumMb = 0f,
            gpuGrallocKgslMb = 82f,
            skiaHwuiNativeHeapMb = 118f,
            bitmapsAshmemMb = 68f,
            artDexCodeMb = 98f,
            sqliteRoomMb = 16f,
            otherMb = 39f,
            parsedFromSmaps = true
        )
        val postGcRam = NativeRamBreakdown(
            label = "Post-GC",
            totalPssMb = 356f,
            webViewChromiumMb = 0f,
            gpuGrallocKgslMb = 61f,
            skiaHwuiNativeHeapMb = 98f,
            bitmapsAshmemMb = 51f,
            artDexCodeMb = 94f,
            sqliteRoomMb = 14f,
            otherMb = 38f,
            parsedFromSmaps = true
        )
        val report = FullAppStressReport(
            completedAtEpochMs = 1_798_828_000_000L,
            formattedTimestamp = "2027-01-01 18:26:40",
            totalDurationMs = 51_000L,
            wasAborted = false,
            isDualScreenDevice = true,
            overallScore = 96,
            letterGrade = "A+",
            avgFps = 59.3f,
            avgJankPercent = 2.4f,
            worstFrameMs = 41f,
            baselineRamMb = 342f,
            peakRamMb = 421f,
            finalRamMb = 356f,
            leakCheckSummary = "clean (watchedRefs=24)",
            leakSuspected = false,
            phases = phases,
            resourceAudit = StressResourceAudit(
                avgCpuCorePercent = 34f,
                peakCpuCorePercent = 74f,
                avgCpuTotalCapacityPercent = 4.3f,
                peakCpuTotalCapacityPercent = 9.2f,
                cpuCores = 8,
                peakThreadCount = 46,
                cpuStatus = ResourceStatusRating.OPTIMAL,
                heaviestCpuPhase = StressPhaseId.GAME_LIST_ART_RAIL,
                avgGpuMs = 4.2f,
                peakGpuMs = 8.9f,
                avgGpuBudgetPercent = 25f,
                peakGpuBudgetPercent = 53f,
                avgGraphicsMb = 68f,
                peakGraphicsMb = 82f,
                avgSyncUploadMs = 0.7f,
                displayRefreshHz = 60f,
                gpuStatus = ResourceStatusRating.OPTIMAL,
                heaviestGpuPhase = StressPhaseId.GAME_LIST_ART_RAIL,
                baselineRamMb = 342f,
                peakRamMb = 421f,
                finalRamMb = 356f,
                peakJavaHeapMb = 96f,
                javaHeapMaxMb = 512f,
                peakJavaHeapPercent = 19f,
                peakNativeHeapMb = 118f,
                peakCoilCacheMb = 44f,
                deviceTotalRamMb = 12_288f,
                minAvailRamMb = 6_420f,
                ramStatus = ResourceStatusRating.OPTIMAL,
                heaviestRamPhase = StressPhaseId.APP_DRAWER,
                avgUiDrawMs = 3.9f,
                peakUiDrawMs = 5.4f,
                avgRenderThreadMs = 2.1f,
                gpuOffloadSharePercent = 48f,
                bottleneckClassification = "Balanced",
                activeGpuOffloadFeatures = listOf(
                    "AGSL Backdrops",
                    "AGSL Card Lighting",
                    "Baked 3D Relief",
                    "GPU Logo Outlines",
                    "HW Bitmaps",
                    "Center ±2 Reflections"
                )
            ),
            target = StressTestTarget.FULL_SUITE,
            runFolderPath = "/ArcDS/logs/stress_test_2027-01-01_18-26-40",
            nativeRamPreflight = preflightRam,
            nativeRamPeak = peakRam,
            nativeRamPostGc = postGcRam,
            sessionTopCpuThreads = listOf(
                CpuThreadUsage(11402, "RenderThread", 32.4f, 16_520f),
                CpuThreadUsage(11380, "main", 24.8f, 12_640f),
                CpuThreadUsage(11419, "coil-decode-1", 11.2f, 5_710f),
                CpuThreadUsage(11428, "DefaultDispatch", 6.4f, 3_260f)
            ),
            artworkOffenders = emptyList(),
            recompositionHotspots = listOf(
                RecompositionHotspot("Reel3DCarouselStage", 48L),
                RecompositionHotspot("BookshelfGameLibrary", 34L),
                RecompositionHotspot("CompanionGameShowcase", 29L),
                RecompositionHotspot("AppsScreen", 14L)
            ),
            qualityInvariants = listOf(
                "Baked 3D Relief (0 FBO)",
                "Center ±2 Reflections",
                "Scale.FIT Spines",
                "Unified 512px Covers",
                "GPU Rail App Drawer",
                "WebView: 0 MB (Unloaded)"
            ),
            culprits = listOf(
                PinpointCulprit(
                    rank = 1,
                    category = "OK",
                    severity = "INFO",
                    title = "No Major Bottlenecks Detected — All 5 Pinpoint Layers Optimal",
                    evidence = "Idle CPU 7% (0.4% jank), Carousel 59.2 FPS (5.4ms GPU), Peak PSS 421 MB with 0 MB WebView overhead and 0 oversized/duplicate decodes.",
                    actionHint = "Zero visual quality compromises required — keep baked relief, center ±2 reflections, and tight spotlights active."
                )
            ),
            totalArtworkDecodes = 142,
            artworkDiskDecodes = 28,
            artworkMemoryHits = 114
        )
        val delta = StressRunDelta(
            previousTimestamp = "2027-01-01 18:02:10",
            scoreDelta = +48,
            avgFpsDelta = +18.7f,
            jankPercentDelta = -31.8f,
            peakRamMbDelta = -431f,
            worstFrameMsDelta = -459f,
            issueCountDelta = -12,
            peakCpuPercentDelta = -107f,
            avgGpuMsDelta = -14.5f,
            peakGraphicsMbDelta = -132f,
            phaseDiffs = listOf(
                PhaseRunDiff(StressPhaseId.CONSOLE_CAROUSEL, fpsDelta = +19.4f, jankDelta = -35.2f, worstMsDelta = -380f, cpuDelta = -68f, gpuMsDelta = -13.1f, ramDeltaMb = -410f),
                PhaseRunDiff(StressPhaseId.GAME_LIST_ART_RAIL, fpsDelta = +16.2f, jankDelta = -28.4f, worstMsDelta = -310f, cpuDelta = -54f, gpuMsDelta = -11.4f, ramDeltaMb = -425f),
                PhaseRunDiff(StressPhaseId.APP_DRAWER, fpsDelta = +21.1f, jankDelta = -48.6f, worstMsDelta = -445f, cpuDelta = -71f, gpuMsDelta = -15.2f, ramDeltaMb = -431f)
            )
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ArcDsTheme(themePack = ConsoleThemePack.DARK) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AtmosphericBackdrop(
                        artUrl = null,
                        platformStyle = ConsolePlatformPalette.forConsoleId("snes"),
                        animatedBackground = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS,
                        backgroundMotion = BackgroundMotionMode.STATIC,
                        modifier = Modifier.fillMaxSize()
                    )
                    FullAppStressScorecardModal(
                        report = report,
                        delta = delta,
                        exportStatusMessage = "Saved to /ArcDS/logs/stress_test_2027-01-01_18-26-40/",
                        activeTabIndex = 1
                    )
                }
            }
        }

        settleFramesAndAsyncImages(advanceMs = 800L)
        saveScreenshot("v0_1_0_alpha_85_pinpoint_stress_scorecard.webp")
    }

    @Test
    fun renderOnboardingControlsStep() {
        val prefs = com.kvn92.arcds.data.local.LauncherPreferences(
            themePack = ConsoleThemePack.DARK,
            animatedBackground = AnimatedBackgroundStyle.DUAL_SPOTLIGHTS,
            backgroundMotionMode = BackgroundMotionMode.STATIC,
            buttonGlyphStyle = com.kvn92.arcds.data.model.ButtonGlyphStyle.XBOX,
            swapFaceButtons = true
        )
        val settingsState = com.kvn92.arcds.viewmodel.SettingsUiState(preferences = prefs)
        val onboardingState = com.kvn92.arcds.data.model.OnboardingUiState(
            isOpen = true,
            isFirstRun = true,
            stepIndex = 0,
            focusedRowIndex = 2 // Xbox highlighted -> live preview diamond
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ArcDsTheme(
                themePack = ConsoleThemePack.DARK,
                buttonGlyphStyle = prefs.buttonGlyphStyle,
                swapFaceButtons = prefs.swapFaceButtons
            ) {
                com.kvn92.arcds.ui.components.ConsoleOnboardingWizardOverlay(
                    onboardingState = onboardingState,
                    settingsUiState = settingsState,
                    actions = com.kvn92.arcds.ui.components.OnboardingWizardActions(),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        settleFramesAndAsyncImages(advanceMs = 800L)
        saveScreenshot("v0_1_0_alpha_85_onboarding_controls.webp")
    }

    private fun sampleBookshelfLibrary(): List<GameItem> = listOf(
        GameItem(id = "g_007", consoleId = "n64", title = "007 GoldenEye", releaseYear = 1997, genre = "FPS", developer = "Rare"),
        GameItem(id = "g_1080", consoleId = "n64", title = "1080° Snowboarding", releaseYear = 1998, genre = "Sports", developer = "Nintendo EAD"),
        GameItem(id = "g_alttp", consoleId = "snes", title = "A Link to the Past", releaseYear = 1991, genre = "Action RPG", developer = "Nintendo EAD"),
        GameItem(id = "g_adv", consoleId = "gba", title = "Advance Wars", releaseYear = 2001, genre = "Strategy", developer = "Intelligent Systems"),
        GameItem(id = "g_ac", consoleId = "gc", title = "Animal Crossing", releaseYear = 2001, genre = "Simulation", developer = "Nintendo EAD"),
        // Shelf B (8 titles)
        GameItem(id = "g_bk", consoleId = "n64", title = "Banjo-Kazooie", releaseYear = 1998, genre = "Platformer", developer = "Rare"),
        GameItem(id = "g_bt", consoleId = "n64", title = "Banjo-Tooie", releaseYear = 2000, genre = "Platformer", developer = "Rare"),
        GameItem(id = "g_baten", consoleId = "gc", title = "Baten Kaitos", releaseYear = 2003, genre = "JRPG", developer = "Monolith Soft"),
        GameItem(id = "g_bayo", consoleId = "switch", title = "Bayonetta 2", releaseYear = 2018, genre = "Action", developer = "PlatinumGames"),
        GameItem(id = "g_bge", consoleId = "gc", title = "Beyond Good & Evil", releaseYear = 2003, genre = "Action Adventure", developer = "Ubisoft"),
        GameItem(id = "g_bof", consoleId = "snes", title = "Breath of Fire II", releaseYear = 1994, genre = "RPG", developer = "Capcom"),
        GameItem(id = "g_bof3", consoleId = "ps1", title = "Breath of Fire III", releaseYear = 1997, genre = "RPG", developer = "Capcom"),
        GameItem(id = "g_burn3", consoleId = "ps2", title = "Burnout 3: Takedown", releaseYear = 2004, genre = "Racing", developer = "Criterion"),
        // Shelf C (9 titles, Chrono Trigger focused)
        GameItem(id = "g_cast", consoleId = "ps1", title = "Castlevania: Symphony of the Night", releaseYear = 1997, genre = "Action RPG", developer = "Konami"),
        GameItem(id = "g_casta", consoleId = "gba", title = "Castlevania: Aria of Sorrow", releaseYear = 2003, genre = "Action RPG", developer = "Konami"),
        GameItem(id = "g_ccross", consoleId = "ps1", title = "Chrono Cross", releaseYear = 1999, genre = "JRPG", developer = "Square"),
        GameItem(
            id = "g_chrono",
            consoleId = "snes",
            title = "Chrono Trigger",
            releaseYear = 1995,
            genre = "JRPG",
            developer = "Square",
            publisher = "Square",
            players = "1 Player",
            description = "A timeless 16-bit time-travel RPG crafted by the Dream Team: Hironobu Sakaguchi, Yuji Horii, Akira Toriyama, and Yasunori Mitsuda. Journey across seven eras to stop Lavos and reshape history across multiple endings."
        ),
        GameItem(id = "g_conker", consoleId = "n64", title = "Conker's Bad Fur Day", releaseYear = 2001, genre = "Platformer", developer = "Rare"),
        GameItem(id = "g_contra", consoleId = "snes", title = "Contra III: The Alien Wars", releaseYear = 1992, genre = "Run & Gun", developer = "Konami"),
        GameItem(id = "g_crash", consoleId = "ps1", title = "Crash Bandicoot: Warped", releaseYear = 1998, genre = "Platformer", developer = "Naughty Dog"),
        GameItem(id = "g_ctaxi", consoleId = "dreamcast", title = "Crazy Taxi", releaseYear = 2000, genre = "Arcade Racing", developer = "Hitmaker"),
        GameItem(id = "g_cupro", consoleId = "switch", title = "Cuphead", releaseYear = 2019, genre = "Run & Gun", developer = "Studio MDHR"),
        // Shelf D (8 titles)
        GameItem(id = "g_darkc", consoleId = "ps2", title = "Dark Cloud 2", releaseYear = 2002, genre = "Action RPG", developer = "Level-5"),
        GameItem(id = "g_dmc3", consoleId = "ps2", title = "Devil May Cry 3", releaseYear = 2005, genre = "Action", developer = "Capcom"),
        GameItem(id = "g_dkr", consoleId = "n64", title = "Diddy Kong Racing", releaseYear = 1997, genre = "Racing", developer = "Rare"),
        GameItem(id = "g_dkc", consoleId = "snes", title = "Donkey Kong Country", releaseYear = 1994, genre = "Platformer", developer = "Rare"),
        GameItem(id = "g_dkc2", consoleId = "snes", title = "Donkey Kong Country 2", releaseYear = 1995, genre = "Platformer", developer = "Rare"),
        GameItem(id = "g_dq8", consoleId = "ps2", title = "Dragon Quest VIII", releaseYear = 2004, genre = "JRPG", developer = "Level-5"),
        GameItem(id = "g_dq9", consoleId = "nds", title = "Dragon Quest IX", releaseYear = 2009, genre = "JRPG", developer = "Level-5"),
        GameItem(id = "g_drill", consoleId = "gba", title = "Drill Dozer", releaseYear = 2005, genre = "Platformer", developer = "Game Freak"),
        // Shelf E-M
        GameItem(id = "g_earth", consoleId = "snes", title = "EarthBound", releaseYear = 1994, genre = "RPG", developer = "Ape / HAL"),
        GameItem(id = "g_fzero", consoleId = "gc", title = "F-Zero GX", releaseYear = 2003, genre = "Racing", developer = "Amusement Vision"),
        GameItem(id = "g_ff6", consoleId = "snes", title = "Final Fantasy VI", releaseYear = 1994, genre = "RPG", developer = "Square"),
        GameItem(id = "g_gsun", consoleId = "gba", title = "Golden Sun", releaseYear = 2001, genre = "RPG", developer = "Camelot"),
        GameItem(id = "g_jet", consoleId = "dreamcast", title = "Jet Set Radio", releaseYear = 2000, genre = "Action", developer = "Smilebit"),
        GameItem(id = "g_mario", consoleId = "snes", title = "Super Mario World", releaseYear = 1990, genre = "Platformer", developer = "Nintendo EAD"),
        GameItem(id = "g_metroid", consoleId = "snes", title = "Super Metroid", releaseYear = 1994, genre = "Action Adventure", developer = "Nintendo R&D1"),
        GameItem(id = "g_mgs2", consoleId = "ps2", title = "Metal Gear Solid 2", releaseYear = 2001, genre = "Stealth Action", developer = "Konami"),
        GameItem(id = "g_mp", consoleId = "gc", title = "Metroid Prime", releaseYear = 2002, genre = "Action Adventure", developer = "Retro Studios")
    )

    private fun settleFramesAndAsyncImages(advanceMs: Long) {
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        // Advance animation clock in realistic steps and flush Robolectric main looper for Coil/Compose
        val steps = (advanceMs / 100L).toInt().coerceAtLeast(4)
        repeat(steps) {
            composeRule.mainClock.advanceTimeBy(100L)
            ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
        }
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    private fun saveScreenshot(fileName: String) {
        val bitmap = composeRule.runOnUiThread {
            val contentRoot = composeRule.activity.window.decorView.findViewById<View>(android.R.id.content)
                ?: composeRule.activity.window.decorView
            val width = contentRoot.width.takeIf { it > 0 } ?: 1280
            val height = contentRoot.height.takeIf { it > 0 } ?: 720
            if (contentRoot.width != width || contentRoot.height != height) {
                contentRoot.measure(
                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
                )
                contentRoot.layout(0, 0, width, height)
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
                val canvas = Canvas(bmp)
                contentRoot.draw(canvas)
            }
        }
        val target = File(outDir, fileName)
        FileOutputStream(target).use { fos ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 92, fos)
            } else {
                @Suppress("DEPRECATION")
                bitmap.compress(Bitmap.CompressFormat.WEBP, 92, fos)
            }
        }
        bitmap.recycle()
        require(target.exists() && target.length() > 4_000L) {
            "Rendered screenshot $fileName was unexpectedly small (${target.length()} bytes)"
        }
    }
}
