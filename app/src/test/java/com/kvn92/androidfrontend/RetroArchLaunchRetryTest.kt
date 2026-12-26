package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.EmulatorLaunchMeta
import com.kvn92.androidfrontend.core.system.RetroArchLaunchRetryPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetroArchLaunchRetryTest {

    @Test
    fun retriesWhenWarmRetroArchBouncesBackToResumedHost() {
        assertTrue(
            RetroArchLaunchRetryPolicy.shouldRetryAfterWarmExit(
                strategy = EmulatorLaunchMeta.STRATEGY_RETROARCH,
                wasHostResumedBeforeDispatch = true,
                pauseCountBefore = 3,
                pauseCountAfter = 4,
                isHostResumedAfterSettle = true
            )
        )
    }

    @Test
    fun retriesOnFastInlineBounceWithoutPauseIncrement() {
        assertTrue(
            RetroArchLaunchRetryPolicy.shouldRetryAfterWarmExit(
                strategy = EmulatorLaunchMeta.STRATEGY_RETROARCH,
                wasHostResumedBeforeDispatch = true,
                pauseCountBefore = 3,
                pauseCountAfter = 3,
                isHostResumedAfterSettle = true
            )
        )
    }

    @Test
    fun doesNotRetryWhenRetroArchStaysInForeground() {
        assertFalse(
            RetroArchLaunchRetryPolicy.shouldRetryAfterWarmExit(
                strategy = EmulatorLaunchMeta.STRATEGY_RETROARCH,
                wasHostResumedBeforeDispatch = true,
                pauseCountBefore = 3,
                pauseCountAfter = 4,
                isHostResumedAfterSettle = false
            )
        )
    }

    @Test
    fun doesNotRetryWhenHostWasNotResumedBeforeDispatch() {
        assertFalse(
            RetroArchLaunchRetryPolicy.shouldRetryAfterWarmExit(
                strategy = EmulatorLaunchMeta.STRATEGY_RETROARCH,
                wasHostResumedBeforeDispatch = false,
                pauseCountBefore = 3,
                pauseCountAfter = 3,
                isHostResumedAfterSettle = true
            )
        )
    }

    @Test
    fun doesNotRetryForNonRetroArchEmulators() {
        assertFalse(
            RetroArchLaunchRetryPolicy.shouldRetryAfterWarmExit(
                strategy = EmulatorLaunchMeta.STRATEGY_DOLPHIN,
                wasHostResumedBeforeDispatch = true,
                pauseCountBefore = 3,
                pauseCountAfter = 4,
                isHostResumedAfterSettle = true
            )
        )
    }
}
