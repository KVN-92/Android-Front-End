package com.kvn92.arcds

import android.view.Display
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kvn92.arcds.core.di.ColdBootDeferralGate
import com.kvn92.arcds.core.display.DualScreenWakeHoldPolicy
import com.kvn92.arcds.core.system.LibraryQueryEngine
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.ConsoleInfo
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.data.model.LauncherHub
import com.kvn92.arcds.data.model.RommAuthMode
import com.kvn92.arcds.data.remote.impl.BuiltInConsoleCatalog
import com.kvn92.arcds.ui.components.BootRevealTiming
import com.kvn92.arcds.ui.components.ConsoleBestGamesLayoutMode
import com.kvn92.arcds.ui.components.ConsoleBestGamesResolver
import com.kvn92.arcds.ui.components.ConsoleDetailsViewportBudget
import com.kvn92.arcds.ui.components.ConsoleHardware3DReliefMath
import com.kvn92.arcds.ui.components.FrostedBladeVisualTokens
import com.kvn92.arcds.ui.components.LogoCrossfadeMath
import com.kvn92.arcds.ui.components.RIGHT_FLOATING_BLADE_BOW_DP
import com.kvn92.arcds.ui.components.RIGHT_FLOATING_BLADE_CORNER_DP
import com.kvn92.arcds.ui.components.RIGHT_FLOATING_BLADE_VERTICAL_INSET_FRAC
import com.kvn92.arcds.ui.components.ReelCarouselMath
import com.kvn92.arcds.ui.components.SIDE_BLADE_CURVE_BOW_DP
import com.kvn92.arcds.ui.components.SIDE_BLADE_MIN_WIDTH_DP
import com.kvn92.arcds.ui.components.SIDE_BLADE_OPEN_WIDTH_FRACTION
import com.kvn92.arcds.ui.components.SideBladeCurveMath
import com.kvn92.arcds.ui.theme.ConsoleThemeCatalog
import com.kvn92.arcds.viewmodel.QuickPanelLibraryContext
import com.kvn92.arcds.viewmodel.QuickSettingControl
import com.kvn92.arcds.viewmodel.QuickSettingsGridModel
import com.kvn92.arcds.viewmodel.RommLoginSlot
import com.kvn92.arcds.viewmodel.ServiceLoginErrorClassifier
import com.kvn92.arcds.viewmodel.ServiceLoginFocusSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class Alpha79FeaturesTest {

    @Test
    fun logoCrossfadeTimingAndInterruptionSafeAlphaAreMonotonicAndBounded() {
        assertEquals(220, LogoCrossfadeMath.EXIT_DURATION_MS)
        assertEquals(300, LogoCrossfadeMath.ENTER_DURATION_MS)

        val out0 = LogoCrossfadeMath.outgoingAlpha(0.75f, 0f)
        val outMid = LogoCrossfadeMath.outgoingAlpha(0.75f, 0.5f)
        val out1 = LogoCrossfadeMath.outgoingAlpha(0.75f, 1f)
        assertEquals(0.75f, out0, 0.0001f)
        assertEquals(0.375f, outMid, 0.0001f)
        assertEquals(0f, out1, 0.0001f)

        val in0 = LogoCrossfadeMath.incomingAlpha(0f)
        val inMid = LogoCrossfadeMath.incomingAlpha(0.5f)
        val in1 = LogoCrossfadeMath.incomingAlpha(1f)
        assertTrue(in0 < inMid && inMid < in1)
        assertEquals(0f, in0, 0.0001f)
        assertEquals(1f, in1, 0.0001f)

        // Rapid multi-card scroll: dimmer displaced active logo must NOT snap brighter outgoing back up
        val (replaceKeepOld, keptAlpha) = LogoCrossfadeMath.resolveOutgoingReplacement(
            currentOutgoingAlpha = 0.65f,
            displacedActiveAlpha = 0.22f
        )
        assertFalse(replaceKeepOld)
        assertEquals(0.65f, keptAlpha, 0.0001f)

        // Once displaced active is brighter (or outgoing nearly gone), promote active at its live alpha
        val (replacePromote, promotedAlpha) = LogoCrossfadeMath.resolveOutgoingReplacement(
            currentOutgoingAlpha = 0.18f,
            displacedActiveAlpha = 0.44f
        )
        assertTrue(replacePromote)
        assertEquals(0.44f, promotedAlpha, 0.0001f)
    }

    @Test
    fun reelCarouselThinEdgeTopLogoPlacementAndQuantizedDecodeWork() {
        assertEquals(0f, ReelCarouselMath.solveThinCardEdgePx(0f, density = 2f), 0.0001f)
        assertEquals(0f, ReelCarouselMath.solveThinCardEdgePx(1.0f, density = 2f), 0.0001f)
        val edge50 = ReelCarouselMath.solveThinCardEdgePx(50f, density = 2f)
        assertTrue("50° edge ($edge50) must stay > 0 and <= 5.2dp * density (10.4px)", edge50 > 0f && edge50 <= 10.4f)
        val edge90 = ReelCarouselMath.solveThinCardEdgePx(90f, density = 3f)
        assertEquals(5.2f * 3f, edge90, 0.01f)

        // Seamless ~14dp 3D extrusion math compensates for cos(tilt) foreshortening
        assertEquals(0f, ConsoleHardware3DReliefMath.solveProjected3dDepthDp(0f), 0.0001f)
        val proj50 = ConsoleHardware3DReliefMath.solveProjected3dDepthDp(50f)
        assertTrue("50° projected depth ($proj50) should be ~10.7dp", proj50 in 10.0f..11.5f)
        val localPx = ConsoleHardware3DReliefMath.solveLocalPlaneExtrusionPx(50f, density = 2f)
        assertTrue("local extrusion px ($localPx) should exceed projected px (${proj50 * 2f})", localPx > proj50 * 2f)
        assertTrue(localPx <= ConsoleHardware3DReliefMath.MAX_LOCAL_EXTRUSION_DP * 2f + 0.01f)

        // Spotlight-reactive 3D hardware relief keeps outer wings (±2..±4) free of grey specular halo
        val heroLit = ConsoleHardware3DReliefMath.sampleForCarousel(
            offset = 0f, tiltDeg = 0f, spotlightIntensity = 1f, isHorizontal = true, isLightTheme = false, reduceMotion = false
        )
        val heroSpinning = ConsoleHardware3DReliefMath.sampleForCarousel(
            offset = 0f, tiltDeg = 0f, spotlightIntensity = 0f, isHorizontal = true, isLightTheme = false, reduceMotion = false
        )
        val wing3 = ConsoleHardware3DReliefMath.sampleForCarousel(
            offset = 3f, tiltDeg = -50f, spotlightIntensity = 1f, isHorizontal = true, isLightTheme = false, reduceMotion = false
        )
        assertTrue(heroLit.specularRimAlpha in 0.18f..0.22f)
        assertEquals(0f, heroSpinning.specularRimAlpha, 0.0001f)
        assertEquals(0f, wing3.specularRimAlpha, 0.0001f)
        assertTrue(heroLit.foregroundScale > wing3.foregroundScale)

        val gridLit = ConsoleHardware3DReliefMath.sampleForGrid(1f, 1f, isLightTheme = false, reduceMotion = false)
        val gridIdle = ConsoleHardware3DReliefMath.sampleForGrid(0f, 1f, isLightTheme = false, reduceMotion = false)
        assertTrue(gridLit.specularRimAlpha > gridIdle.specularRimAlpha)
        assertEquals(0f, gridIdle.specularRimAlpha, 0.0001f)

        // Centered top logo band sits halfway from screen top (0) to focused card top
        val bandH = ReelCarouselMath.solveTopLogoBandHeightDp(720f, 403.2f, 61.2f)
        assertEquals((720f - 403.2f) * 0.5f + 61.2f, bandH, 0.01f)
        val tallPad = ReelCarouselMath.solveTopLogoPlacementDp(
            viewportHeightDp = 720f,
            heroHeightDp = 403.2f,
            verticalTrackShiftDp = 61.2f,
            isHorizontal = true,
            logoSlotHeightDp = 86f
        )
        assertEquals(bandH * 0.5f, tallPad + 43f, 0.01f)

        assertEquals(128, ReelCarouselMath.quantizeDecodeSize(40f))
        assertEquals(512, ReelCarouselMath.quantizeDecodeSize(500f))
        assertEquals(1024, ReelCarouselMath.quantizeDecodeSize(1600f))
        val (cw, ch) = ReelCarouselMath.solveTargetDecodeSizePx(530f, 398f, isConsole = true)
        assertEquals(0, cw % 64)
        assertEquals(0, ch % 64)
        val (gw, gh) = ReelCarouselMath.solveTargetDecodeSizePx(320f, 400f, isConsole = false)
        assertEquals(0, gw % 64)
        assertEquals(0, gh % 64)
    }

    @Test
    fun all55BuiltInConsolesHaveValidWebpAssets() {
        val specs = BuiltInConsoleCatalog().allSpecs()
        assertEquals(55, specs.size)
        val dir = File("src/main/res/drawable-nodpi").takeIf { it.isDirectory }
            ?: File("app/src/main/res/drawable-nodpi")
        assertTrue("Expected drawable-nodpi directory at ${dir.absolutePath}", dir.isDirectory)
        for (spec in specs) {
            val file = File(dir, "console_art_${spec.info.id}.webp")
            assertTrue("Missing console hardware WebP: ${file.path}", file.isFile && file.length() > 100L)
            val header = ByteArray(12)
            file.inputStream().use { it.read(header) }
            val riff = String(header, 0, 4, Charsets.US_ASCII)
            val webp = String(header, 8, 4, Charsets.US_ASCII)
            assertEquals("Expected RIFF header in ${file.name}", "RIFF", riff)
            assertEquals("Expected WEBP signature in ${file.name}", "WEBP", webp)
        }
    }

    @Test
    fun all55ConsolesHaveTenPlusUniqueClassicsAndRotatingFourAvoidsRepeats() {
        val specs = BuiltInConsoleCatalog().allSpecs()
        assertEquals(55, specs.size)
        for (spec in specs) {
            val classics = BuiltInConsoleCatalog.bestGamesFor(spec.info.id)
            assertTrue("${spec.info.id} has ${classics.size} (< 10)", classics.size >= 10)
            val uniqueTitles = classics.map { it.title.lowercase().trim() }.toSet()
            assertEquals("Duplicate titles in ${spec.info.id}", classics.size, uniqueTitles.size)
        }

        val ownedHigh = GameItem(
            id = "owned-high",
            consoleId = "snes",
            title = "Secret Gem DX",
            metacriticScore = 91
        )
        val pool = ConsoleBestGamesResolver.resolveCandidatePoolForConsole(
            consoleId = "snes",
            ownedGamesInConsole = listOf(ownedHigh)
        )
        assertTrue(pool.any { it.ownedGame?.id == "owned-high" })

        val visit1 = ConsoleBestGamesResolver.selectRotatingFour(pool, previousTitles = emptySet(), seed = 11)
        assertEquals(4, visit1.size)
        assertEquals(4, visit1.map { it.title }.toSet().size)

        val visit2 = ConsoleBestGamesResolver.selectRotatingFour(
            pool = pool,
            previousTitles = visit1.map { it.title }.toSet(),
            seed = 12
        )
        assertEquals(4, visit2.size)
        val overlap = visit1.map { it.title }.toSet().intersect(visit2.map { it.title }.toSet())
        assertTrue("Expected zero back-to-back repeat with pool size ${pool.size}, got $overlap", overlap.isEmpty())
    }

    @Test
    fun consoleDetailsViewportBudgetSupportsHideLogoHeaderAndFourCardLayoutModes() {
        val wide = ConsoleDetailsViewportBudget.solve(
            availWidthDp = 720f,
            availHeightDp = 480f,
            isFullScreenShowcase = true,
            hasStatsLine = true,
            bestGamesCount = 4,
            hideLogoHeader = true
        )
        val wideWithLogo = ConsoleDetailsViewportBudget.solve(
            availWidthDp = 720f,
            availHeightDp = 480f,
            isFullScreenShowcase = true,
            hasStatsLine = true,
            bestGamesCount = 4,
            hideLogoHeader = false
        )
        assertEquals(ConsoleBestGamesLayoutMode.FOUR_ACROSS, wide.bestGamesLayoutMode)
        assertTrue(wide.hideLogoHeader)
        assertEquals(0f, wide.logoSlotHeightDp, 0.001f)
        assertTrue(wide.bestGameCardHeightDp > wideWithLogo.bestGameCardHeightDp)
        assertTrue(wide.totalUsedHeightDp <= 480.01f)

        val medium = ConsoleDetailsViewportBudget.solve(
            availWidthDp = 420f,
            availHeightDp = 480f,
            isFullScreenShowcase = false,
            hasStatsLine = false,
            bestGamesCount = 4,
            hideLogoHeader = false
        )
        assertEquals(ConsoleBestGamesLayoutMode.GRID_2X2, medium.bestGamesLayoutMode)
        assertTrue(medium.totalUsedHeightDp <= 480.01f)

        val narrow = ConsoleDetailsViewportBudget.solve(
            availWidthDp = 300f,
            availHeightDp = 420f,
            isFullScreenShowcase = false,
            hasStatsLine = false,
            bestGamesCount = 4,
            hideLogoHeader = false
        )
        assertEquals(ConsoleBestGamesLayoutMode.STACKED, narrow.bestGamesLayoutMode)
        assertTrue(narrow.totalUsedHeightDp <= 420.01f)
    }

    @Test
    fun wakeHoldCompanionFocusabilityAndWakeFocusRecoveryPoliciesWork() {
        assertEquals(1_800L, DualScreenWakeHoldPolicy.WAKE_GRACE_HOLD_MS)
        assertTrue(DualScreenWakeHoldPolicy.isDisplaySleeping(Display.STATE_OFF))
        assertTrue(DualScreenWakeHoldPolicy.isDisplaySleeping(Display.STATE_DOZE))
        assertTrue(DualScreenWakeHoldPolicy.isDisplayPoweredOn(Display.STATE_ON))
        assertFalse(DualScreenWakeHoldPolicy.isDisplayPoweredOn(Display.STATE_OFF))

        assertTrue(
            DualScreenWakeHoldPolicy.shouldHoldDualScreenDuringWake(
                previouslyHadRealDualScreen = true,
                secondaryDisplayStillAttached = false,
                elapsedSinceSleepOrWakeMs = 900L
            )
        )
        assertFalse(
            DualScreenWakeHoldPolicy.shouldHoldDualScreenDuringWake(
                previouslyHadRealDualScreen = true,
                secondaryDisplayStillAttached = false,
                elapsedSinceSleepOrWakeMs = 2_400L
            )
        )
        assertFalse(
            DualScreenWakeHoldPolicy.shouldHoldDualScreenDuringWake(
                previouslyHadRealDualScreen = false,
                secondaryDisplayStillAttached = false,
                elapsedSinceSleepOrWakeMs = 100L
            )
        )

        assertTrue(CompanionFocusabilityPolicy.shouldSetNotFocusableFlag(isLauncherInForeground = false, isConsoleKeyboardOpen = false))
        // Screen 2 stays focusable while launcher is foreground so controller input works on the Screen 2 keyboard.
        assertFalse(CompanionFocusabilityPolicy.shouldSetNotFocusableFlag(isLauncherInForeground = true, isConsoleKeyboardOpen = true))
        assertFalse(CompanionFocusabilityPolicy.shouldSetNotFocusableFlag(isLauncherInForeground = true, isConsoleKeyboardOpen = false))

        assertTrue(
            WakeFocusRecoveryPolicy.RECOVERY_CHECK_DELAYS_MS.contentEquals(
                longArrayOf(120L, 350L, 750L, 1350L, 2200L)
            )
        )
        assertTrue(
            WakeFocusRecoveryPolicy.shouldAttemptWindowFocusReclaim(
                isResumed = true,
                hasWindowFocus = false,
                isKeyguardLocked = false,
                isLaunchHandoffInFlight = false,
                hasPendingSettingsStep = false,
                elapsedSinceLastReclaimMs = 2_000L,
                companionHasWindowFocus = false
            )
        )
        assertFalse(
            WakeFocusRecoveryPolicy.shouldAttemptWindowFocusReclaim(
                isResumed = true,
                hasWindowFocus = false,
                isKeyguardLocked = false,
                isLaunchHandoffInFlight = false,
                hasPendingSettingsStep = false,
                elapsedSinceLastReclaimMs = 2_000L,
                companionHasWindowFocus = true
            )
        )
    }

    @Test
    fun devShowAllConsolesToggleGatesCatalogAndQuickSettingsRow() {
        val locked = LauncherPreferences(developerModeUnlocked = false, devShowAllConsoles = true)
        assertFalse(locked.effectiveDevShowAllConsoles)

        val unlocked = LauncherPreferences(developerModeUnlocked = true, devShowAllConsoles = true)
        assertTrue(unlocked.effectiveDevShowAllConsoles)

        val catalog = mapOf(
            "snes" to ConsoleInfo(id = "snes", name = "SNES", shortName = "SNES", manufacturer = "Nintendo", releaseYear = 1990, bio = "16-bit"),
            "n64" to ConsoleInfo(id = "n64", name = "N64", shortName = "N64", manufacturer = "Nintendo", releaseYear = 1996, bio = "64-bit"),
            "psx" to ConsoleInfo(id = "psx", name = "PSX", shortName = "PSX", manufacturer = "Sony", releaseYear = 1994, bio = "32-bit")
        )
        val localGames = listOf(GameItem(id = "g1", consoleId = "snes", title = "Super Mario World"))

        val (hiddenConsoles, _) = LibraryQueryEngine.filterLocalLibrary(
            consoles = emptyList(),
            games = localGames,
            catalogConsolesById = catalog,
            includeAllCatalogConsoles = false
        )
        assertEquals(listOf("snes"), hiddenConsoles.map { it.id })

        val (allConsoles, _) = LibraryQueryEngine.filterLocalLibrary(
            consoles = emptyList(),
            games = localGames,
            catalogConsolesById = catalog,
            includeAllCatalogConsoles = true
        )
        assertEquals(setOf("snes", "n64", "psx"), allConsoles.map { it.id }.toSet())

        val rowsHidden = QuickSettingsGridModel.buildRows(
            activeHub = LauncherHub.LIBRARY,
            libraryContext = QuickPanelLibraryContext(showDevAllConsolesToggle = false)
        ).flatten()
        assertFalse(QuickSettingControl.DEV_SHOW_ALL_CONSOLES in rowsHidden)

        val rowsVisible = QuickSettingsGridModel.buildRows(
            activeHub = LauncherHub.LIBRARY,
            libraryContext = QuickPanelLibraryContext(showDevAllConsolesToggle = true)
        ).flatten()
        assertTrue(QuickSettingControl.DEV_SHOW_ALL_CONSOLES in rowsVisible)
    }

    @Test
    fun serviceLoginErrorClassifierMapsValidationAndNetworkFailures() {
        val blankUrl = ServiceLoginErrorClassifier.validateRommInputs("", "user", "pass", "", RommAuthMode.ACCOUNT)
        assertNotNull(blankUrl)
        assertEquals(RommLoginSlot.SERVER_URL, blankUrl!!.focusSlot)

        val blankToken = ServiceLoginErrorClassifier.validateRommInputs("https://romm.local", "", "", "", RommAuthMode.API_TOKEN)
        assertNotNull(blankToken)
        assertEquals(RommLoginSlot.SECRET_FIELD, blankToken!!.focusSlot)

        assertNull(ServiceLoginErrorClassifier.validateRommInputs("https://romm.local", "u", "p", "", RommAuthMode.ACCOUNT))

        val auth401 = ServiceLoginErrorClassifier.classifyRommError(RuntimeException("HTTP 401 Unauthorized"), RommAuthMode.ACCOUNT, "https://romm.local")
        assertTrue(RommLoginSlot.USERNAME in auth401.failedSlots && RommLoginSlot.SECRET_FIELD in auth401.failedSlots)

        val token403 = ServiceLoginErrorClassifier.classifyRommError(RuntimeException("HTTP 403 Forbidden"), RommAuthMode.API_TOKEN, "https://romm.local")
        assertEquals(setOf(RommLoginSlot.SECRET_FIELD), token403.failedSlots)

        val hostErr = ServiceLoginErrorClassifier.classifyRommError(UnknownHostException("romm.bad"), RommAuthMode.ACCOUNT, "https://romm.bad")
        assertEquals(RommLoginSlot.SERVER_URL, hostErr.focusSlot)

        val timeoutErr = ServiceLoginErrorClassifier.classifyRommError(SocketTimeoutException("timed out"), RommAuthMode.ACCOUNT, "https://romm.local")
        assertEquals(RommLoginSlot.SERVER_URL, timeoutErr.focusSlot)

        val raBlank = ServiceLoginErrorClassifier.validateRaInputs("player", "")
        assertNotNull(raBlank)
        assertEquals(ServiceLoginFocusSlot.SECRET_FIELD, raBlank!!.focusSlot)

        val raKeyErr = ServiceLoginErrorClassifier.classifyRaError(RuntimeException("401 Invalid API key"))
        assertEquals(ServiceLoginFocusSlot.SECRET_FIELD, raKeyErr.focusSlot)

        val raUserErr = ServiceLoginErrorClassifier.classifyRaError(RuntimeException("404 User not found"))
        assertEquals(ServiceLoginFocusSlot.PRIMARY_FIELD, raUserErr.focusSlot)
    }

    @Test
    fun frostedCurvedBladeGeometryAndThemeTokensMatchSpec() {
        assertEquals(0.34f, SIDE_BLADE_OPEN_WIDTH_FRACTION, 0.0001f)
        assertEquals(256.dp, SIDE_BLADE_MIN_WIDTH_DP)
        assertEquals(30.dp, SIDE_BLADE_CURVE_BOW_DP)
        assertEquals(26.dp, RIGHT_FLOATING_BLADE_CORNER_DP)
        assertEquals(14.dp, RIGHT_FLOATING_BLADE_BOW_DP)
        assertEquals(0.08f, RIGHT_FLOATING_BLADE_VERTICAL_INSET_FRAC, 0.0001f)

        assertEquals(370f, SideBladeCurveMath.leftCurveMidpointX(400f, 30f), 0.001f)
        assertEquals(0f, SideBladeCurveMath.floatingRightLeftEdgeMidpointX(400f, 14f), 0.001f)
        assertEquals(26f, SideBladeCurveMath.floatingRightCornerRadiusPx(400f, 26f), 0.001f)
        assertEquals(22f, SideBladeCurveMath.floatingRightCornerRadiusPx(100f, 40f), 0.001f)
        assertEquals(40f, SideBladeCurveMath.floatingRightVerticalInsetPx(500f), 0.001f)
        assertEquals(16f, SideBladeCurveMath.floatingRightVerticalInsetPx(100f), 0.001f)

        val accent = Color(0xFF00B4FF)
        val light = FrostedBladeVisualTokens.forTheme(ConsoleThemeCatalog.forPack(ConsoleThemePack.LIGHT), accent)
        val dark = FrostedBladeVisualTokens.forTheme(ConsoleThemeCatalog.forPack(ConsoleThemePack.DARK), accent)
        val oled = FrostedBladeVisualTokens.forTheme(ConsoleThemeCatalog.forPack(ConsoleThemePack.OLED), accent)

        assertTrue(light.isLight)
        assertFalse(dark.isLight)
        assertFalse(oled.isLight)
        assertTrue(light.fillTop.red > 0.9f)
        assertTrue(oled.fillBottom.red < 0.05f)
    }

    @Test
    fun bootRevealTimingAndColdBootDeferralGateWork() {
        assertEquals(240L, BootRevealTiming.HOLD_MS)
        assertEquals(180L, BootRevealTiming.FADE_OUT_MS)
        assertEquals(420L, BootRevealTiming.TOTAL_MS)

        val gate = ColdBootDeferralGate()
        assertFalse(gate.isFirstFrameCommitted)
        assertTrue(gate.markFirstFrameCommitted())
        assertTrue(gate.isFirstFrameCommitted)
        assertFalse(gate.markFirstFrameCommitted())
    }

    @Test
    fun gpuOffloadPoliciesGateApi33AndCoverTargetAnimatedBackdrops() {
        val expectedStyles = listOf(
            com.kvn92.arcds.data.model.AnimatedBackgroundStyle.OBSIDIAN_MIST,
            com.kvn92.arcds.data.model.AnimatedBackgroundStyle.SILK_WAVES,
            com.kvn92.arcds.data.model.AnimatedBackgroundStyle.AMBIENT_ORBS,
            com.kvn92.arcds.data.model.AnimatedBackgroundStyle.AURORA_CURTAINS,
            com.kvn92.arcds.data.model.AnimatedBackgroundStyle.HORIZON_GRID,
            com.kvn92.arcds.data.model.AnimatedBackgroundStyle.LIQUID_MESH,
            com.kvn92.arcds.data.model.AnimatedBackgroundStyle.SONIC_RIPPLE_RINGS
        )
        assertEquals(7, com.kvn92.arcds.ui.components.BackdropGpuOffloadRegistry.AGSL_SUPPORTED_STYLES.size)
        assertFalse(
            "DUAL_SPOTLIGHTS uses lightweight pre-cached unit radial brushes rather than a full-screen AGSL sqrt shader",
            com.kvn92.arcds.ui.components.BackdropGpuOffloadRegistry.supportsAgslGpuShader(
                com.kvn92.arcds.data.model.AnimatedBackgroundStyle.DUAL_SPOTLIGHTS
            )
        )
        for (style in expectedStyles) {
            assertTrue(
                "Expected $style to support AGSL GPU shader",
                com.kvn92.arcds.ui.components.BackdropGpuOffloadRegistry.supportsAgslGpuShader(style)
            )
        }
        assertTrue(com.kvn92.arcds.ui.components.BackdropGpuOffloadRegistry.isAgslAvailable(33))
        assertFalse(com.kvn92.arcds.ui.components.BackdropGpuOffloadRegistry.isAgslAvailable(32))

        // Console 3D relief is baked once at decode time (zero per-frame 8-tap AGSL FBO overhead).
        assertFalse(ConsoleHardware3DReliefMath.shouldUseGpuHardwareRelief(33))
        assertFalse(ConsoleHardware3DReliefMath.shouldUseGpuHardwareRelief(32))

        // Contrast borders are baked once in Coil worker transformation (zero per-frame GPU FBOs).
        assertFalse(com.kvn92.arcds.ui.components.ConsoleLogoGpuOffloadPolicy.shouldUseGpuOutline(33))
        assertFalse(com.kvn92.arcds.ui.components.ConsoleLogoGpuOffloadPolicy.shouldUseGpuOutline(32))
    }
}
