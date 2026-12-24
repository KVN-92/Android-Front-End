package com.kvn92.androidfrontend.core.input

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Lightweight, rate-limited LRA haptic detents for gamepad navigation.
 * Uses Android 11+ VibrationEffect.Composition primitives where available,
 * with API 29 predefined-effect fallback.
 */
class HapticFeedbackController(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    @Volatile
    var enabled: Boolean = true

    private var lastTickAtMs: Long = 0L
    private var lastConfirmAtMs: Long = 0L
    private var lastBackAtMs: Long = 0L
    private var lastBoundaryAtMs: Long = 0L
    private var lastPanelAtMs: Long = 0L
    private var lastLaunchAtMs: Long = 0L

    fun tick() {
        if (!canFire(lastTickAtMs, minIntervalMs = 42L) { lastTickAtMs = it }) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) == true
        ) {
            playComposition(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.30f)
        } else {
            playPredefined(VibrationEffect.EFFECT_TICK)
        }
    }

    fun confirm() {
        if (!canFire(lastConfirmAtMs, minIntervalMs = 40L) { lastConfirmAtMs = it }) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) == true
        ) {
            playComposition(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.58f)
        } else {
            playPredefined(VibrationEffect.EFFECT_CLICK)
        }
    }

    fun back() {
        if (!canFire(lastBackAtMs, minIntervalMs = 40L) { lastBackAtMs = it }) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) == true
        ) {
            playComposition(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.38f)
        } else {
            playPredefined(VibrationEffect.EFFECT_TICK)
        }
    }

    fun boundaryThud() {
        if (!canFire(lastBoundaryAtMs, minIntervalMs = 80L) { lastBoundaryAtMs = it }) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD) == true
        ) {
            playComposition(VibrationEffect.Composition.PRIMITIVE_THUD, 0.55f)
        } else {
            playPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
        }
    }

    fun panelSlide(opening: Boolean) {
        if (!canFire(lastPanelAtMs, minIntervalMs = 50L) { lastPanelAtMs = it }) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val primitive = if (opening) {
                VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
            } else {
                VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
            }
            if (vibrator?.areAllPrimitivesSupported(primitive) == true) {
                playComposition(primitive, if (opening) 0.45f else 0.35f)
                return
            }
        }
        playPredefined(VibrationEffect.EFFECT_CLICK)
    }

    fun launchIgnition() {
        if (!canFire(lastLaunchAtMs, minIntervalMs = 180L) { lastLaunchAtMs = it }) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            vibrator?.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                VibrationEffect.Composition.PRIMITIVE_CLICK
            ) == true
        ) {
            runCatching {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.55f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f, 45)
                    .compose()
                vibrator?.vibrate(effect)
            }
        } else {
            playPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
        }
    }

    private fun canFire(lastMs: Long, minIntervalMs: Long, update: (Long) -> Unit): Boolean {
        if (!enabled || vibrator?.hasVibrator() != true) return false
        val now = SystemClock.uptimeMillis()
        if (now - lastMs < minIntervalMs) return false
        update(now)
        return true
    }

    private fun playComposition(primitive: Int, scale: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(primitive, scale)
                    .compose()
                vibrator?.vibrate(effect)
            }
        }
    }

    private fun playPredefined(effectId: Int) {
        runCatching {
            vibrator?.vibrate(VibrationEffect.createPredefined(effectId))
        }
    }
}
