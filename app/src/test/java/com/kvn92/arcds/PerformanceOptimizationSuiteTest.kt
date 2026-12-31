package com.kvn92.arcds

import com.kvn92.arcds.core.display.DisplayModeDescriptor
import com.kvn92.arcds.core.display.DisplayRefreshRateController
import com.kvn92.arcds.core.shizuku.EmulatorSwitchDecision
import com.kvn92.arcds.core.shizuku.ShizukuClosePolicy
import com.kvn92.arcds.core.shizuku.ShizukuInstallState
import com.kvn92.arcds.core.shizuku.ShizukuStatusSnapshot
import com.kvn92.arcds.core.shizuku.TrackedEmulatorSession
import com.kvn92.arcds.core.system.CompactStringPool
import com.kvn92.arcds.core.system.DeviceHardwareCapabilities
import com.kvn92.arcds.core.system.DeviceHardwareTier
import com.kvn92.arcds.core.system.DeviceOptimizationResolver
import com.kvn92.arcds.core.system.GameDetailHydrationCache
import com.kvn92.arcds.core.system.LargeLibraryRamOptimizer
import com.kvn92.arcds.core.system.OptimizationProfileMode
import com.kvn92.arcds.core.system.RefreshRateLockMode
import com.kvn92.arcds.core.system.WallpaperPerformanceMode
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle
import com.kvn92.arcds.data.model.GameItem
import com.kvn92.arcds.ui.components.BackgroundFramePacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceOptimizationSuiteTest {

    @Test
    fun deviceOptimizationResolverClassifiesFlagshipBalancedAndBudgetHandhelds() {
        val aynThor = DeviceHardwareCapabilities(
            manufacturer = "AYN",
            model = "AYN Thor",
            device = "thor",
            hardware = "qcom",
            socModel = "SM8550",
            totalRamMb = 12_288,
            cpuCores = 8,
            isLowRamDevice = false,
            sdkInt = 34
        )
        assertEquals(DeviceHardwareTier.HIGH_END, DeviceOptimizationResolver.detectHardwareTier(aynThor))

        val retroidDuoLite = DeviceHardwareCapabilities(
            manufacturer = "Retroid",
            model = "Retroid Pocket Duo Lite",
            device = "rp_duo_lite",
            hardware = "unisoc",
            socModel = "T618",
            totalRamMb = 4_096,
            cpuCores = 8,
            isLowRamDevice = false,
            sdkInt = 33
        )
        assertEquals(DeviceHardwareTier.LITE_HANDHELD, DeviceOptimizationResolver.detectHardwareTier(retroidDuoLite))

        val rgDs = DeviceHardwareCapabilities(
            manufacturer = "Anbernic",
            model = "RG DS",
            device = "rgds",
            hardware = "rk3566",
            socModel = "RK3566",
            totalRamMb = 3_072,
            cpuCores = 4,
            isLowRamDevice = false,
            sdkInt = 31
        )
        assertEquals(DeviceHardwareTier.LITE_HANDHELD, DeviceOptimizationResolver.detectHardwareTier(rgDs))

        val midRange = DeviceHardwareCapabilities(
            manufacturer = "Generic",
            model = "Handheld Pro",
            device = "hh_pro",
            hardware = "mtk",
            socModel = "Dimensity 1100",
            totalRamMb = 6_144,
            cpuCores = 8,
            isLowRamDevice = false,
            sdkInt = 33
        )
        assertEquals(DeviceHardwareTier.BALANCED, DeviceOptimizationResolver.detectHardwareTier(midRange))
    }

    @Test
    fun startupOptimizationPatchFiresOnFirstBootAndAppVersionUpgrades() {
        assertTrue(
            DeviceOptimizationResolver.shouldApplyStartupOptimizationPatch(
                lastAppliedPatchVersion = 0,
                lastSeenVersionCode = 0,
                currentVersionCode = 44
            )
        )
        assertTrue(
            DeviceOptimizationResolver.shouldApplyStartupOptimizationPatch(
                lastAppliedPatchVersion = DeviceOptimizationResolver.CURRENT_OPTIMIZATION_PATCH_VERSION,
                lastSeenVersionCode = 43,
                currentVersionCode = 44
            )
        )
        assertFalse(
            DeviceOptimizationResolver.shouldApplyStartupOptimizationPatch(
                lastAppliedPatchVersion = DeviceOptimizationResolver.CURRENT_OPTIMIZATION_PATCH_VERSION,
                lastSeenVersionCode = 44,
                currentVersionCode = 44
            )
        )
    }

    @Test
    fun selectiveAssetScalingDowngradesOnlyHeavyShadersOnLiteHandheldsWhileKeepingHighEndFull() {
        val liteCaps = DeviceHardwareCapabilities(
            manufacturer = "Anbernic",
            model = "RG DS",
            device = "rgds",
            hardware = "rk3566",
            socModel = "T618",
            totalRamMb = 4_096,
            cpuCores = 4,
            isLowRamDevice = false,
            sdkInt = 33
        )
        val liteCfg = DeviceOptimizationResolver.resolveConfig(
            caps = liteCaps,
            profileMode = OptimizationProfileMode.AUTO,
            wallpaperMode = WallpaperPerformanceMode.AUTO,
            batterySaverMode = false
        )
        assertFalse(liteCfg.heavyAnimatedAssetsAllowed)
        assertEquals(15, liteCfg.targetBackdropFps)
        assertEquals(
            AnimatedBackgroundStyle.OBSIDIAN_MIST,
            liteCfg.resolveEffectiveAnimatedBackground(AnimatedBackgroundStyle.FLOATING_CONTROLLERS)
        )
        assertEquals(
            AnimatedBackgroundStyle.OBSIDIAN_MIST,
            liteCfg.resolveEffectiveAnimatedBackground(AnimatedBackgroundStyle.AURORA_CURTAINS)
        )
        assertEquals(
            AnimatedBackgroundStyle.DUAL_SPOTLIGHTS,
            liteCfg.resolveEffectiveAnimatedBackground(AnimatedBackgroundStyle.DUAL_SPOTLIGHTS)
        )
        assertEquals(
            AnimatedBackgroundStyle.OFF,
            liteCfg.resolveEffectiveAnimatedBackground(AnimatedBackgroundStyle.OFF)
        )

        val flagshipCfg = DeviceOptimizationResolver.resolveConfig(
            caps = liteCaps,
            profileMode = OptimizationProfileMode.HIGH_END,
            wallpaperMode = WallpaperPerformanceMode.ULTRA_60FPS,
            batterySaverMode = false
        )
        assertTrue(flagshipCfg.heavyAnimatedAssetsAllowed)
        assertEquals(60, flagshipCfg.targetBackdropFps)
        assertEquals(6, flagshipCfg.scraperParallelWorkers)
        assertEquals(
            AnimatedBackgroundStyle.FLOATING_CONTROLLERS,
            flagshipCfg.resolveEffectiveAnimatedBackground(AnimatedBackgroundStyle.FLOATING_CONTROLLERS)
        )

        val staticCfg = DeviceOptimizationResolver.resolveConfig(
            caps = liteCaps,
            profileMode = OptimizationProfileMode.HIGH_END,
            wallpaperMode = WallpaperPerformanceMode.STATIC_ONLY,
            batterySaverMode = false
        )
        assertEquals(0, staticCfg.targetBackdropFps)
        assertFalse(staticCfg.videoAutoPlayAllowed)
        assertEquals(
            AnimatedBackgroundStyle.AURORA_CURTAINS,
            staticCfg.resolveEffectiveAnimatedBackground(AnimatedBackgroundStyle.AURORA_CURTAINS)
        )
        assertEquals(
            AnimatedBackgroundStyle.MONOLITH_TOWERS,
            liteCfg.resolveEffectiveAnimatedBackground(
                AnimatedBackgroundStyle.MONOLITH_TOWERS,
                motionMode = com.kvn92.arcds.data.model.BackgroundMotionMode.STATIC
            )
        )
        assertEquals(
            AnimatedBackgroundStyle.OBSIDIAN_MIST,
            liteCfg.resolveEffectiveAnimatedBackground(
                AnimatedBackgroundStyle.MONOLITH_TOWERS,
                motionMode = com.kvn92.arcds.data.model.BackgroundMotionMode.ANIMATED
            )
        )
    }

    @Test
    fun backgroundFramePacingMaps60Fps30Fps15FpsAndStaticAccurately() {
        assertEquals(BackgroundFramePacing.FRAME_INTERVAL_60FPS_NS, BackgroundFramePacing.frameIntervalNsForFps(60))
        assertEquals(BackgroundFramePacing.FRAME_INTERVAL_30FPS_NS, BackgroundFramePacing.frameIntervalNsForFps(30))
        assertEquals(BackgroundFramePacing.FRAME_INTERVAL_15FPS_NS, BackgroundFramePacing.frameIntervalNsForFps(15))
        assertEquals(Long.MAX_VALUE, BackgroundFramePacing.frameIntervalNsForFps(0))

        assertFalse(
            BackgroundFramePacing.shouldRenderFrame(
                frameNanos = 100_000_000L,
                lastRenderedNanos = 0L,
                minIntervalNs = Long.MAX_VALUE
            )
        )
        assertTrue(
            BackgroundFramePacing.shouldRenderFrame(
                frameNanos = 20_000_000L,
                lastRenderedNanos = 1_000_000L,
                minIntervalNs = BackgroundFramePacing.FRAME_INTERVAL_60FPS_NS
            )
        )
    }

    @Test
    fun dualScreenRefreshRateLockPromotesHalfRate30HzDisplaysTo60HzAndSupportsNativeMax() {
        val mode30 = DisplayModeDescriptor(modeId = 1, physicalWidth = 1920, physicalHeight = 1080, refreshRateHz = 30f)
        val mode60 = DisplayModeDescriptor(modeId = 2, physicalWidth = 1920, physicalHeight = 1080, refreshRateHz = 60f)
        val mode120 = DisplayModeDescriptor(modeId = 3, physicalWidth = 1920, physicalHeight = 1080, refreshRateHz = 120f)
        val modes = listOf(mode30, mode60, mode120)

        // Dual-screen bug fix: display throttled to 30 Hz gets promoted immediately to 60 Hz
        val fixedFrom30 = DisplayRefreshRateController.selectPreferredMode(
            lockMode = RefreshRateLockMode.AUTO_60_PLUS,
            currentMode = mode30,
            supportedModes = modes
        )
        assertEquals(2, fixedFrom30.modeId)
        assertEquals(60f, fixedFrom30.preferredRefreshRateHz, 0.01f)

        // Already running at 120 Hz -> AUTO_60_PLUS keeps 120 Hz locked so it can't drop to 30 Hz
        val kept120 = DisplayRefreshRateController.selectPreferredMode(
            lockMode = RefreshRateLockMode.AUTO_60_PLUS,
            currentMode = mode120,
            supportedModes = modes
        )
        assertEquals(3, kept120.modeId)
        assertEquals(120f, kept120.preferredRefreshRateHz, 0.01f)

        // Explicit 60 Hz pin selects 60 Hz even on a 120 Hz panel
        val locked60 = DisplayRefreshRateController.selectPreferredMode(
            lockMode = RefreshRateLockMode.LOCK_60HZ,
            currentMode = mode120,
            supportedModes = modes
        )
        assertEquals(2, locked60.modeId)
        assertEquals(60f, locked60.preferredRefreshRateHz, 0.01f)

        // Native Max selects 120 Hz even when starting at 30 Hz
        val nativeMax = DisplayRefreshRateController.selectPreferredMode(
            lockMode = RefreshRateLockMode.NATIVE_MAX,
            currentMode = mode30,
            supportedModes = modes
        )
        assertEquals(3, nativeMax.modeId)
        assertEquals(120f, nativeMax.preferredRefreshRateHz, 0.01f)
    }

    @Test
    fun largeLibraryRamOptimizerCuts100kRomFootprintByOver70PercentAndHydratesOnDemand() {
        val pool = CompactStringPool()
        val consoles = listOf("snes", "gba", "psx", "nds", "genesis", "arcade", "ps2", "n64")
        val genres = listOf("Action / RPG", "Platformer", "Fighting", "Shoot 'Em Up")
        val longSynopsis = "A sweeping 16-bit masterpiece featuring time travel across multiple eras, " +
            "dynamic dual and triple tech combos, memorable orchestral compositions, and twelve distinct endings " +
            "crafted by an all-star development dream team for handheld collectors everywhere. ".repeat(6)
        val longNotes = "Completed 100% sidequests on New Game+ with Rainbow sword equipped and party at Lv. 78. ".repeat(3)

        var fullBytesTotal = 0L
        var slimBytesTotal = 0L
        var sampleFirstFull: GameItem? = null
        var sampleFirstSlim: GameItem? = null

        // Simulate 100,000 ROMs in catalog
        for (i in 0 until 100_000) {
            val console = String(consoles[i % consoles.size].toCharArray())
            val genre = String(genres[i % genres.size].toCharArray())
            val full = GameItem(
                id = "g_$i",
                consoleId = console,
                title = "Game Title #$i",
                romUri = "file:///storage/emulated/0/ROMs/$console/game_$i.zip",
                boxArtUrl = "file:///storage/emulated/0/Art/$console/covers/game_$i.webp",
                description = longSynopsis,
                notes = longNotes,
                guideUriOverride = "file:///storage/emulated/0/Guides/game_$i.pdf",
                videoPreviewUrl = "https://cdn.screenscraper.fr/videos/$console/game_$i.mp4",
                romMd5Hash = "0123456789abcdef0123456789abcdef",
                developer = "SquareSoft Development Division",
                publisher = "Nintendo of America",
                genre = genre,
                players = "1-2 Players"
            )
            val slim = LargeLibraryRamOptimizer.compactForCatalogCache(full, pool)
            if (i == 0) {
                sampleFirstFull = full
                sampleFirstSlim = slim
            } else if (i == 8) {
                // Verify canonical reference deduplication across distinct allocations
                assertSame(sampleFirstSlim!!.consoleId, slim.consoleId)
                assertSame(sampleFirstSlim.genre, slim.genre)
            }
            fullBytesTotal += LargeLibraryRamOptimizer.estimateItemHeapBytes(full)
            slimBytesTotal += LargeLibraryRamOptimizer.estimateItemHeapBytes(slim)
        }

        val reductionFraction = 1.0 - (slimBytesTotal.toDouble() / fullBytesTotal.toDouble())
        assertTrue(
            "Expected >= 70% RAM reduction across 100,000 ROMs, got ${(reductionFraction * 100).toInt()}%",
            reductionFraction >= 0.70
        )

        // Verify 64-entry bounded LRU hydration cache + live state merge
        val hydrationCache = GameDetailHydrationCache(maxEntries = 64)
        hydrationCache.put(sampleFirstFull!!)
        val mutatedSlim = sampleFirstSlim!!.copy(isFavorite = true, playTimeMinutes = 95)
        val merged = LargeLibraryRamOptimizer.mergeHydratedDetail(mutatedSlim, hydrationCache.get("g_0"))
        assertTrue(merged.isFavorite)
        assertEquals(95, merged.playTimeMinutes)
        assertEquals(longSynopsis, merged.description)
        assertEquals(longNotes, merged.notes)
        assertEquals("SquareSoft Development Division", merged.developer)

        for (i in 1..80) {
            hydrationCache.put(sampleFirstFull.copy(id = "g_$i"))
        }
        assertEquals(64, hydrationCache.size)
        assertNull(hydrationCache.get("g_0"))
        assertNotNull(hydrationCache.get("g_80"))
    }

    @Test
    fun seamlessGameSwitchAutoClosesBackgroundEmulatorsWithOrWithoutShizukuWhileProtectingScreen2() {
        val bgRetroArch = TrackedEmulatorSession(
            packageName = "com.retroarch.aarch64",
            displayName = "RetroArch",
            gameTitle = "Super Metroid",
            consoleId = "snes",
            romKey = "file:///roms/snes/metroid.sfc",
            launchedDisplayId = 0,
            launchedOnBottomScreen = false,
            launchedAtMs = 1_000L,
            verifiedAlive = true,
            gameId = "g_metroid"
        )
        val screen2CompanionEmu = TrackedEmulatorSession(
            packageName = "org.ppsspp.ppsspp",
            displayName = "PPSSPP",
            gameTitle = "Lumines",
            consoleId = "psp",
            romKey = "file:///roms/psp/lumines.iso",
            launchedDisplayId = 2,
            launchedOnBottomScreen = true,
            launchedAtMs = 1_200L,
            verifiedAlive = true,
            gameId = "g_lumines"
        )

        val seamlessPrefs = LauncherPreferences(
            seamlessAutoCloseEmulatorsOnSwitch = true,
            shizukuEnabled = true
        )

        // 1. Without Shizuku installed -> still triggers AutoCloseAndLaunch via Android fallback, skipping Screen 2
        val fallbackDecision = ShizukuClosePolicy.evaluateGameSwitch(
            activeSessions = listOf(bgRetroArch, screen2CompanionEmu),
            nextGameId = "g_chrono",
            nextPackageName = "org.dolphinemu.dolphinemu",
            nextRomKey = "file:///roms/gc/windwaker.rvz",
            externalAppOnSecondaryPackage = "org.ppsspp.ppsspp",
            status = ShizukuStatusSnapshot(installState = ShizukuInstallState.NOT_INSTALLED),
            prefs = seamlessPrefs
        )
        assertTrue(fallbackDecision is EmulatorSwitchDecision.AutoCloseAndLaunch)
        val fallbackAuto = fallbackDecision as EmulatorSwitchDecision.AutoCloseAndLaunch
        assertFalse(fallbackAuto.useShizukuForceStop)
        assertEquals(listOf("com.retroarch.aarch64"), fallbackAuto.sessionsToClose.map { it.packageName })

        // 2. With Shizuku READY -> triggers AutoCloseAndLaunch with useShizukuForceStop = true
        val shizukuDecision = ShizukuClosePolicy.evaluateGameSwitch(
            activeSessions = listOf(bgRetroArch, screen2CompanionEmu),
            nextGameId = "g_chrono",
            nextPackageName = "org.dolphinemu.dolphinemu",
            nextRomKey = "file:///roms/gc/windwaker.rvz",
            externalAppOnSecondaryPackage = "org.ppsspp.ppsspp",
            status = ShizukuStatusSnapshot(installState = ShizukuInstallState.READY, privilegeUid = 2000),
            prefs = seamlessPrefs
        )
        assertTrue(shizukuDecision is EmulatorSwitchDecision.AutoCloseAndLaunch)
        assertTrue((shizukuDecision as EmulatorSwitchDecision.AutoCloseAndLaunch).useShizukuForceStop)

        // 3. Clicking the exact same running game still resumes immediately without closing it!
        val resumeDecision = ShizukuClosePolicy.evaluateGameSwitch(
            activeSessions = listOf(bgRetroArch),
            nextGameId = "g_metroid",
            nextPackageName = "com.retroarch.aarch64",
            nextRomKey = "file:///roms/snes/metroid.sfc",
            externalAppOnSecondaryPackage = null,
            status = ShizukuStatusSnapshot(installState = ShizukuInstallState.READY, privilegeUid = 2000),
            prefs = seamlessPrefs
        )
        assertEquals(EmulatorSwitchDecision.ResumeSameGame(bgRetroArch), resumeDecision)
    }
}
