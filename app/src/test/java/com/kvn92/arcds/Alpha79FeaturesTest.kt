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
import com.kvn92.arcds.ui.components.FrostedBladeVisualTokens
import com.kvn92.arcds.ui.components.LogoCurtainMaskMath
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
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class Alpha79FeaturesTest {

    @Test
    fun logoCurtainMaskTimingAndSweepsAreMonotonicAndBounded() {
        assertEquals(460, LogoCurtainMaskMath.EXIT_DURATION_MS)
        assertEquals(520, LogoCurtainMaskMath.ENTER_DURATION_MS)
        assertEquals(70, LogoCurtainMaskMath.ENTER_DELAY_MS)
        assertEquals(0.28f, LogoCurtainMaskMath.FEATHER_FRACTION, 0.0001f)

        val exitStart = LogoCurtainMaskMath.solveExitRevealTop(0f)
        val exitMid = LogoCurtainMaskMath.solveExitRevealTop(0.5f)
        val exitEnd = LogoCurtainMaskMath.solveExitRevealTop(1f)
        assertTrue(exitStart < exitMid && exitMid < exitEnd)
        assertTrue(exitStart <= 0f)
        assertTrue(exitEnd >= 1f)

        val enterStart = LogoCurtainMaskMath.solveEnterRevealBottom(0f)
        val enterMid = LogoCurtainMaskMath.solveEnterRevealBottom(0.5f)
        val enterEnd = LogoCurtainMaskMath.solveEnterRevealBottom(1f)
        assertTrue(enterStart < enterMid && enterMid < enterEnd)
        assertTrue(enterStart <= 0f)
        assertTrue(enterEnd >= 1f)
    }

    @Test
    fun reelCarouselThinEdgeTopLogoPlacementAndQuantizedDecodeWork() {
        assertEquals(0f, ReelCarouselMath.solveThinCardEdgePx(0f, density = 2f), 0.0001f)
        assertEquals(0f, ReelCarouselMath.solveThinCardEdgePx(1.0f, density = 2f), 0.0001f)
        val edge40 = ReelCarouselMath.solveThinCardEdgePx(40f, density = 2f)
        assertTrue("40° edge ($edge40) must stay > 0 and <= 5.2dp * density (10.4px)", edge40 > 0f && edge40 <= 10.4f)
        val edge90 = ReelCarouselMath.solveThinCardEdgePx(90f, density = 3f)
        assertEquals(5.2f * 3f, edge90, 0.01f)

        val compactPad = ReelCarouselMath.solveTopLogoPlacementDp(
            viewportHeightDp = 420f,
            heroHeightDp = 243.6f,
            verticalTrackShiftDp = 14.7f,
            isHorizontal = true,
            logoSlotHeightDp = 75.6f
        )
        val cardTopCompact = (420f - 243.6f) * 0.5f + 14.7f
        assertTrue("compact top pad ($compactPad) + logo must stay clear of $cardTopCompact", compactPad >= 14f)

        val tallPad = ReelCarouselMath.solveTopLogoPlacementDp(
            viewportHeightDp = 720f,
            heroHeightDp = 417.6f,
            verticalTrackShiftDp = 25.2f,
            isHorizontal = true,
            logoSlotHeightDp = 86f
        )
        assertEquals(34f, tallPad, 0.01f)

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
        assertTrue(wide.logoSlotHeightDp in 30f..46f)
        assertTrue(wide.logoSlotHeightDp < wideWithLogo.logoSlotHeightDp)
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
        assertTrue(CompanionFocusabilityPolicy.shouldSetNotFocusableFlag(isLauncherInForeground = true, isConsoleKeyboardOpen = true))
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
}
