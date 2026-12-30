package com.kvn92.arcds.core.display

import android.os.Build
import android.view.Display
import android.view.Window
import com.kvn92.arcds.core.system.RefreshRateLockMode
import kotlin.math.abs

/**
 * Lightweight descriptor for a display mode so refresh selection math is 100% JVM-testable.
 */
data class DisplayModeDescriptor(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRateHz: Float
)

data class AppliedRefreshRateResult(
    val modeId: Int?,
    val preferredRefreshRateHz: Float,
    val summary: String
)

/**
 * Pure-Kotlin display mode selector + Android Window applier that prevents dual-screen
 * handhelds (e.g. AYN Thor, Retroid Dual, RG DS) from dropping the Home or Companion
 * display to half refresh rate (30 Hz / 45 Hz) when a secondary screen is active.
 */
object DisplayRefreshRateController {
    private const val MIN_SMOOTH_HZ = 58.5f
    private const val TARGET_60_HZ = 60.0f

    fun selectPreferredMode(
        lockMode: RefreshRateLockMode,
        currentMode: DisplayModeDescriptor?,
        supportedModes: List<DisplayModeDescriptor>
    ): AppliedRefreshRateResult {
        if (lockMode == RefreshRateLockMode.SYSTEM_DEFAULT) {
            return AppliedRefreshRateResult(
                modeId = null,
                preferredRefreshRateHz = 0f,
                summary = "System default"
            )
        }

        val nativeModes = if (currentMode != null && supportedModes.isNotEmpty()) {
            supportedModes.filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }.ifEmpty { supportedModes }
        } else {
            supportedModes
        }

        if (nativeModes.isEmpty()) {
            val fallbackHz = when (lockMode) {
                RefreshRateLockMode.LOCK_60HZ -> TARGET_60_HZ
                RefreshRateLockMode.AUTO_60_PLUS -> maxOf(currentMode?.refreshRateHz ?: TARGET_60_HZ, TARGET_60_HZ)
                RefreshRateLockMode.NATIVE_MAX -> maxOf(currentMode?.refreshRateHz ?: TARGET_60_HZ, TARGET_60_HZ)
                RefreshRateLockMode.SYSTEM_DEFAULT -> 0f
            }
            return AppliedRefreshRateResult(
                modeId = currentMode?.modeId,
                preferredRefreshRateHz = fallbackHz,
                summary = "${fallbackHz.toInt()} Hz"
            )
        }

        val chosen = when (lockMode) {
            RefreshRateLockMode.LOCK_60HZ -> {
                // Closest mode >= 58.5 Hz to 60 Hz, otherwise highest available
                nativeModes.filter { it.refreshRateHz >= MIN_SMOOTH_HZ }
                    .minByOrNull { abs(it.refreshRateHz - TARGET_60_HZ) }
                    ?: nativeModes.maxByOrNull { it.refreshRateHz }
            }
            RefreshRateLockMode.NATIVE_MAX -> {
                nativeModes.maxByOrNull { it.refreshRateHz }
            }
            RefreshRateLockMode.AUTO_60_PLUS -> {
                // If current mode is already >= 58.5 Hz (60/90/120 Hz), keep it locked so dual-screen
                // composition can't throttle it down to 30 Hz; if it dropped below 58.5 Hz, promote to
                // closest >= 60 Hz mode (or highest supported).
                val currentHz = currentMode?.refreshRateHz ?: 0f
                if (currentMode != null && currentHz >= MIN_SMOOTH_HZ) {
                    nativeModes.firstOrNull { it.modeId == currentMode.modeId }
                        ?: nativeModes.maxByOrNull { it.refreshRateHz }
                } else {
                    nativeModes.filter { it.refreshRateHz >= MIN_SMOOTH_HZ }
                        .minByOrNull { abs(it.refreshRateHz - TARGET_60_HZ) }
                        ?: nativeModes.maxByOrNull { it.refreshRateHz }
                }
            }
            RefreshRateLockMode.SYSTEM_DEFAULT -> null
        }

        return if (chosen != null) {
            AppliedRefreshRateResult(
                modeId = chosen.modeId,
                preferredRefreshRateHz = chosen.refreshRateHz,
                summary = "${chosen.refreshRateHz.toInt()} Hz (mode ${chosen.modeId})"
            )
        } else {
            AppliedRefreshRateResult(
                modeId = null,
                preferredRefreshRateHz = TARGET_60_HZ,
                summary = "60 Hz"
            )
        }
    }

    /**
     * Applies the resolved refresh rate lock directly onto [window] without redundant
     * relayouts when attributes already match.
     */
    fun applyToWindow(
        window: Window,
        display: Display?,
        lockMode: RefreshRateLockMode
    ): AppliedRefreshRateResult {
        val currentMode = runCatching {
            display?.mode?.let {
                DisplayModeDescriptor(
                    modeId = it.modeId,
                    physicalWidth = it.physicalWidth,
                    physicalHeight = it.physicalHeight,
                    refreshRateHz = it.refreshRate
                )
            }
        }.getOrNull()

        val supported = runCatching {
            display?.supportedModes.orEmpty().map {
                DisplayModeDescriptor(
                    modeId = it.modeId,
                    physicalWidth = it.physicalWidth,
                    physicalHeight = it.physicalHeight,
                    refreshRateHz = it.refreshRate
                )
            }
        }.getOrDefault(emptyList())

        val result = selectPreferredMode(
            lockMode = lockMode,
            currentMode = currentMode,
            supportedModes = supported
        )

        runCatching {
            val attrs = window.attributes
            // Single-mode displays (e.g. fixed 60 Hz panels or emulators) cannot drop to a lower
            // refresh mode, so mutating preferredDisplayModeId/preferredRefreshRate from system
            // defaults only triggers a redundant WindowManager SurfaceSyncGroup relayout.
            if (supported.size <= 1 &&
                lockMode != RefreshRateLockMode.SYSTEM_DEFAULT &&
                attrs.preferredDisplayModeId == 0 &&
                attrs.preferredRefreshRate == 0f
            ) {
                return@runCatching
            }
            val desiredModeId = if (lockMode == RefreshRateLockMode.SYSTEM_DEFAULT) 0 else (result.modeId ?: 0)
            val desiredHz = if (lockMode == RefreshRateLockMode.SYSTEM_DEFAULT) 0f else result.preferredRefreshRateHz
            var changed = false
            if (attrs.preferredDisplayModeId != desiredModeId) {
                attrs.preferredDisplayModeId = desiredModeId
                changed = true
            }
            if (abs(attrs.preferredRefreshRate - desiredHz) > 0.25f) {
                attrs.preferredRefreshRate = desiredHz
                changed = true
            }
            if (changed) {
                window.attributes = attrs
            }
        }
        return result
    }
}
