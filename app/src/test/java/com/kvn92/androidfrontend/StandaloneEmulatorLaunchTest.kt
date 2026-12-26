package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.EmulatorLaunchMeta
import com.kvn92.androidfrontend.core.system.LastStandaloneLaunch
import com.kvn92.androidfrontend.core.system.PlaySessionTracker
import com.kvn92.androidfrontend.core.system.buildCandidateIntentSpecs
import com.kvn92.androidfrontend.data.model.EmulatorProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StandaloneEmulatorLaunchTest {

    private fun profile(
        consoleId: String,
        pkg: String,
        activity: String? = null
    ) = EmulatorProfile(
        id = "p_$consoleId",
        consoleId = consoleId,
        displayName = pkg,
        packageName = pkg,
        activityName = activity
    )

    @Test
    fun retroArchPreservesClearTaskFalse() {
        val specs = buildCandidateIntentSpecs(
            profile = profile("snes", "com.retroarch.aarch64", "com.retroarch.browser.retroactivity.RetroActivityFuture"),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_RETROARCH, retroArchCore = "snes9x"),
            shareableUriString = "content://rom/mario.sfc",
            rawFilePath = "/storage/emulated/0/ROMs/snes/mario.sfc"
        )
        assertTrue(specs.isNotEmpty())
        assertTrue(specs.all { !it.clearTask })
        assertTrue(specs.first().grantReadUriPermission)
    }

    @Test
    fun dolphinUsesMainActivityAndClearTask() {
        val specs = buildCandidateIntentSpecs(
            profile = profile("gc", "org.dolphinemu.dolphinemu", "org.dolphinemu.dolphinemu.ui.main.EmulationActivity"),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN),
            shareableUriString = "content://rom/melee.rvz",
            rawFilePath = "/storage/emulated/0/ROMs/gc/melee.rvz"
        )
        assertTrue(specs.all { it.clearTask })
        assertEquals("org.dolphinemu.dolphinemu.ui.main.MainActivity", specs.first().componentClass)
        assertTrue(specs.none { it.componentClass == "org.dolphinemu.dolphinemu.ui.main.EmulationActivity" })
        assertEquals("content://rom/melee.rvz", specs.first().stringExtras["AutoStartFile"])
    }

    @Test
    fun duckStationSetsResumeStateFalseAndClearTask() {
        val specs = buildCandidateIntentSpecs(
            profile = profile("psx", "com.github.stenzek.duckstation", "com.github.stenzek.duckstation.EmulationActivity"),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_DUCKSTATION),
            shareableUriString = "content://rom/ff7.chd",
            rawFilePath = "/storage/emulated/0/ROMs/psx/ff7.chd"
        )
        assertTrue(specs.all { it.clearTask })
        assertEquals("/storage/emulated/0/ROMs/psx/ff7.chd", specs.first().stringExtras["bootPath"])
        assertEquals(false, specs.first().booleanExtras["resumeState"])
    }

    @Test
    fun armsx2AndNetherSx2UseClearTaskAndExpectedOrder() {
        val armsSpecs = buildCandidateIntentSpecs(
            profile = profile("ps2", "com.armsx2.emulator", null),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_AETHERSX2),
            shareableUriString = "content://rom/gow.iso",
            rawFilePath = "/storage/emulated/0/ROMs/ps2/gow.iso"
        )
        assertTrue(armsSpecs.all { it.clearTask })
        assertEquals("android.intent.action.VIEW", armsSpecs.first().action)
        assertEquals("content://rom/gow.iso", armsSpecs.first().dataUri)

        val netherSpecs = buildCandidateIntentSpecs(
            profile = profile("ps2", "xyz.aethersx2.android", null),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_AETHERSX2),
            shareableUriString = "content://rom/gow.iso",
            rawFilePath = "/storage/emulated/0/ROMs/ps2/gow.iso"
        )
        assertTrue(netherSpecs.all { it.clearTask })
        assertEquals("/storage/emulated/0/ROMs/ps2/gow.iso", netherSpecs.first().stringExtras["bootPath"])
    }

    @Test
    fun melonDsAzaharSwitchAndPizzaBoyUseClearTaskAndSpecificIntents() {
        val melonSpecs = buildCandidateIntentSpecs(
            profile = profile("nds", "me.magnum.melonds", null),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_MELONDS),
            shareableUriString = "content://rom/pkmn.nds",
            rawFilePath = "/storage/emulated/0/ROMs/nds/pkmn.nds"
        )
        assertTrue(melonSpecs.all { it.clearTask })
        assertEquals("me.magnum.melonds.LAUNCH_ROM", melonSpecs.first().action)

        val azaharSpecs = buildCandidateIntentSpecs(
            profile = profile("n3ds", "org.azahar_emu.azahar", null),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_AZAHAR_CITRA),
            shareableUriString = "content://rom/oot.3ds",
            rawFilePath = "/storage/emulated/0/ROMs/n3ds/oot.3ds"
        )
        assertTrue(azaharSpecs.all { it.clearTask })
        assertEquals("content://rom/oot.3ds", azaharSpecs.first().stringExtras["SelectedGame"])

        val kenjiSpecs = buildCandidateIntentSpecs(
            profile = profile("switch", "org.kenjinx.android", null),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_SWITCH),
            shareableUriString = "content://rom/totk.nsp",
            rawFilePath = "/storage/emulated/0/ROMs/switch/totk.nsp"
        )
        assertTrue(kenjiSpecs.all { it.clearTask })
        assertEquals("org.kenjinx.android.LAUNCH_GAME", kenjiSpecs.first().action)

        val edenSpecs = buildCandidateIntentSpecs(
            profile = profile("switch", "dev.eden.eden_emulator", null),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_SWITCH),
            shareableUriString = "content://rom/totk.nsp",
            rawFilePath = "/storage/emulated/0/ROMs/switch/totk.nsp"
        )
        assertTrue(edenSpecs.all { it.clearTask })
        assertEquals("android.nfc.action.TECH_DISCOVERED", edenSpecs.first().action)

        val pizzaSpecs = buildCandidateIntentSpecs(
            profile = profile("gba", "it.dbtecno.pizzaboygba", null),
            meta = EmulatorLaunchMeta(strategy = EmulatorLaunchMeta.STRATEGY_PIZZABOY),
            shareableUriString = "content://rom/minish.gba",
            rawFilePath = "/storage/emulated/0/ROMs/gba/minish.gba"
        )
        assertTrue(pizzaSpecs.all { it.clearTask })
        assertEquals("content://rom/minish.gba", pizzaSpecs.first().stringExtras["rom_uri"])
    }

    @Test
    fun isDolphinSwitchOnlyFlagsDifferentGameInDolphin() {
        val prev = LastStandaloneLaunch(gameId = "g1", packageName = "org.dolphinemu.dolphinemu", launchedAtEpochMs = 100L)
        assertFalse(PlaySessionTracker.isDolphinSwitch(null, "g2", "org.dolphinemu.dolphinemu"))
        assertFalse(PlaySessionTracker.isDolphinSwitch(prev, "g1", "org.dolphinemu.dolphinemu"))
        assertFalse(PlaySessionTracker.isDolphinSwitch(prev, "g2", "com.github.stenzek.duckstation"))
        assertTrue(PlaySessionTracker.isDolphinSwitch(prev, "g2", "org.dolphinemu.dolphinemu"))
    }
}
