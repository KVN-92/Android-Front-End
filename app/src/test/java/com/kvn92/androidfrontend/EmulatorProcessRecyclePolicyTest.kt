package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.EmulatorProcessRecyclePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmulatorProcessRecyclePolicyTest {
    private val host = "com.kvn92.androidfrontend"
    private val melon = "me.magnum.melondualds"

    @Test
    fun recyclesWhenSwitchingToDifferentRom() {
        assertTrue(EmulatorProcessRecyclePolicy.shouldRecycle(melon, host, "content://roms/a.nds", "content://roms/b.nds"))
    }

    @Test
    fun recyclesWhenPreviousRomUnknown() {
        assertTrue(EmulatorProcessRecyclePolicy.shouldRecycle(melon, host, null, "content://roms/a.nds"))
    }

    @Test
    fun keepsProcessWhenRelaunchingSameRom() {
        assertFalse(EmulatorProcessRecyclePolicy.shouldRecycle(melon, host, "content://roms/a.nds", "content://roms/a.nds"))
    }

    @Test
    fun neverRecyclesHostOrBlankPackage() {
        assertFalse(EmulatorProcessRecyclePolicy.shouldRecycle(host, host, null, "x"))
        assertFalse(EmulatorProcessRecyclePolicy.shouldRecycle("", host, null, "x"))
    }
}
