package com.kvn92.arcds.core.input

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Lightweight, rate-limited LRA haptic detents for gamepad and keyboard navigation.
 * Uses Android 11+ VibrationEffect.Composition primitives where available,
 * with intensity-scaled one-shot fallback so the strength slider works on every device.
 *
 * All Binder IPCs (`hasVibrator`, `areAllPrimitivesSupported`, `vibrate`) are cached
 * and dispatched off the main thread with latest-wins coalescing.
 */
class HapticFeedbackController(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val hasVibratorCached: Boolean by lazy {
        runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)
    }
    private val primitiveSupportCache = ConcurrentHashMap<Int, Boolean>()
    private val pendingWork = AtomicReference<(() -> Unit)?>(null)
    private val workerScheduled = AtomicBoolean(false)

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var intensity: Float = 0.70f

    private var lastTickAtMs: Long = 0L
    private var lastConfirmAtMs: Long = 0L
    private var lastBackAtMs: Long = 0L
    private var lastBoundaryAtMs: Long = 0L
    private var lastPanelAtMs: Long = 0L
    private var lastLaunchAtMs: Long = 0L
    private var lastKeyMoveAtMs: Long = 0L
    private var lastKeyPressAtMs: Long = 0L
    private var lastKeyActionAtMs: Long = 0L
    private var lastKeySubmitAtMs: Long = 0L

    fun tick() {
        if (!canFire(lastTickAtMs, minIntervalMs = 42L) { lastTickAtMs = it }) return
        fireDetent(
            primitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            } else {
                null
            },
            primitiveScale = 0.30f,
            fallbackDurationMs = 8L,
            fallbackBaseAmp = 72
        )
    }

    fun confirm() {
        if (!canFire(lastConfirmAtMs, minIntervalMs = 40L) { lastConfirmAtMs = it }) return
        fireDetent(
            primitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_CLICK
            } else {
                null
            },
            primitiveScale = 0.58f,
            fallbackDurationMs = 13L,
            fallbackBaseAmp = 148
        )
    }

    fun back() {
        if (!canFire(lastBackAtMs, minIntervalMs = 40L) { lastBackAtMs = it }) return
        fireDetent(
            primitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            } else {
                null
            },
            primitiveScale = 0.38f,
            fallbackDurationMs = 10L,
            fallbackBaseAmp = 96
        )
    }

    fun boundaryThud() {
        if (!canFire(lastBoundaryAtMs, minIntervalMs = 80L) { lastBoundaryAtMs = it }) return
        fireDetent(
            primitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_THUD
            } else {
                null
            },
            primitiveScale = 0.55f,
            fallbackDurationMs = 20L,
            fallbackBaseAmp = 170
        )
    }

    fun keyMove() {
        if (!canFire(lastKeyMoveAtMs, minIntervalMs = 18L) { lastKeyMoveAtMs = it }) return
        fireDetent(
            primitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            } else {
                null
            },
            primitiveScale = 0.24f,
            fallbackDurationMs = 7L,
            fallbackBaseAmp = 55
        )
    }

    fun keyPress() {
        if (!canFire(lastKeyPressAtMs, minIntervalMs = 16L) { lastKeyPressAtMs = it }) return
        fireDetent(
            primitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_CLICK
            } else {
                null
            },
            primitiveScale = 0.54f,
            fallbackDurationMs = 11L,
            fallbackBaseAmp = 135
        )
    }

    fun keyAction() {
        if (!canFire(lastKeyActionAtMs, minIntervalMs = 22L) { lastKeyActionAtMs = it }) return
        fireDetent(
            primitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_CLICK
            } else {
                null
            },
            primitiveScale = 0.72f,
            fallbackDurationMs = 14L,
            fallbackBaseAmp = 180
        )
    }

    fun keySubmit() {
        if (!canFire(lastKeySubmitAtMs, minIntervalMs = 30L) { lastKeySubmitAtMs = it }) return
        fireDetent(
            primitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_CLICK
            } else {
                null
            },
            primitiveScale = 0.86f,
            fallbackDurationMs = 18L,
            fallbackBaseAmp = 220
        )
    }

    fun panelSlide(opening: Boolean) {
        if (!canFire(lastPanelAtMs, minIntervalMs = 50L) { lastPanelAtMs = it }) return
        val primitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (opening) VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
            else VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
        } else {
            null
        }
        fireDetent(
            primitive = primitive,
            primitiveScale = if (opening) 0.45f else 0.35f,
            fallbackDurationMs = 14L,
            fallbackBaseAmp = if (opening) 118 else 92
        )
    }

    fun launchIgnition() {
        if (!canFire(lastLaunchAtMs, minIntervalMs = 180L) { lastLaunchAtMs = it }) return
        val strength = intensity.coerceIn(0f, 1f)
        dispatchAsync {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                isPrimitiveSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE) &&
                isPrimitiveSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
            ) {
                runCatching {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, (0.55f * strength).coerceIn(0.05f, 1f))
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.85f * strength).coerceIn(0.05f, 1f), 45)
                        .compose()
                    vibrator?.vibrate(effect)
                }
            } else {
                playOneShot(24L, 210, strength)
            }
        }
    }

    private fun fireDetent(
        primitive: Int?,
        primitiveScale: Float,
        fallbackDurationMs: Long,
        fallbackBaseAmp: Int
    ) {
        val strength = intensity.coerceIn(0f, 1f)
        dispatchAsync {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                primitive != null &&
                isPrimitiveSupported(primitive)
            ) {
                playComposition(primitive, (primitiveScale * strength).coerceIn(0.05f, 1f))
            } else {
                playOneShot(fallbackDurationMs, fallbackBaseAmp, strength)
            }
        }
    }

    private fun isPrimitiveSupported(primitive: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        primitiveSupportCache[primitive]?.let { return it }
        val supported = runCatching {
            vibrator?.areAllPrimitivesSupported(primitive) == true
        }.getOrDefault(false)
        primitiveSupportCache[primitive] = supported
        return supported
    }

    private fun dispatchAsync(task: () -> Unit) {
        pendingWork.set(task)
        if (workerScheduled.compareAndSet(false, true)) {
            runCatching {
                HAPTIC_EXECUTOR.execute {
                    try {
                        while (true) {
                            val next = pendingWork.getAndSet(null) ?: break
                            runCatching { next() }
                        }
                    } finally {
                        workerScheduled.set(false)
                        // Guard against a race where a new task landed right before clearing workerScheduled.
                        if (pendingWork.get() != null && workerScheduled.compareAndSet(false, true)) {
                            runCatching {
                                HAPTIC_EXECUTOR.execute {
                                    try {
                                        while (true) {
                                            val retry = pendingWork.getAndSet(null) ?: break
                                            runCatching { retry() }
                                        }
                                    } finally {
                                        workerScheduled.set(false)
                                    }
                                }
                            }.onFailure { workerScheduled.set(false) }
                        }
                    }
                }
            }.onFailure {
                workerScheduled.set(false)
                pendingWork.set(null)
            }
        }
    }

    private fun canFire(lastMs: Long, minIntervalMs: Long, update: (Long) -> Unit): Boolean {
        val strength = intensity.coerceIn(0f, 1f)
        if (!enabled || strength <= 0.01f || !hasVibratorCached) return false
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

    private fun playOneShot(durationMs: Long, baseAmp: Int, strength: Float) {
        val scaledAmp = (baseAmp * strength).toInt().coerceIn(1, 255)
        runCatching {
            vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, scaledAmp))
        }
    }

    companion object {
        private val HAPTIC_EXECUTOR: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "ArcDs-Haptics").apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY - 1
            }
        }
    }
}
