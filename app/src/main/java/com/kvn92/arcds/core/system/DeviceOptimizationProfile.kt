package com.kvn92.arcds.core.system

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.kvn92.arcds.data.model.AnimatedBackgroundStyle

/**
 * User-selectable optimization profile preference persisted in DataStore.
 * AUTO detects the handheld hardware tier automatically on startup and after app updates.
 */
enum class OptimizationProfileMode(
    val displayName: String,
    val description: String,
    val shortLabel: String = displayName
) {
    AUTO(
        displayName = "Auto",
        description = "Automatically detects your handheld hardware and applies a tailored 60 FPS profile",
        shortLabel = "Auto"
    ),
    HIGH_END(
        displayName = "Performance",
        description = "Full visual richness, 60 FPS live backgrounds, 6x parallel scraping, and full art cache",
        shortLabel = "Performance"
    ),
    BALANCED(
        displayName = "Balanced",
        description = "Tuned 30 FPS live backdrops and balanced caches for steady 60 FPS navigation",
        shortLabel = "Balanced"
    ),
    LITE_HANDHELD(
        displayName = "Lite Handheld",
        description = "Selectively disables only the heaviest animated shaders while keeping smooth 60 FPS UI motion",
        shortLabel = "Lite"
    ),
    BATTERY_SAVER(
        displayName = "Battery Saver",
        description = "Freezes animated backgrounds, pauses video autoplay and hover prefetch, narrows CoverFlow wings, and slows telemetry for maximum battery life",
        shortLabel = "Battery Saver"
    );

    companion object {
        /** Primary user-facing modes stepped in Settings -> System -> Performance Mode. */
        val SETTINGS_MODES: List<OptimizationProfileMode> = listOf(
            AUTO,
            HIGH_END,
            BALANCED,
            BATTERY_SAVER
        )

        fun fromStored(raw: String?): OptimizationProfileMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

/**
 * Resolved hardware capability tier for the current Android handheld or phone.
 */
enum class DeviceHardwareTier(
    val label: String,
    val shortBadge: String
) {
    HIGH_END("Flagship / High-End Handheld", "High-End"),
    BALANCED("Mid-Range Handheld", "Balanced"),
    LITE_HANDHELD("Budget / Lite Handheld", "Lite 60 FPS")
}

/**
 * Video & live animated wallpaper performance cap inside Appearance settings.
 */
enum class WallpaperPerformanceMode(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val targetBackdropFps: Int,
    val videoAutoPlayAllowed: Boolean,
    val videoSettleDelayMs: Long,
    val particleScale: Float
) {
    AUTO(
        displayName = "Auto (Device Profile)",
        shortLabel = "Auto",
        description = "Follows your active handheld optimization profile automatically",
        targetBackdropFps = 30,
        videoAutoPlayAllowed = true,
        videoSettleDelayMs = 2_000L,
        particleScale = 1.0f
    ),
    ULTRA_60FPS(
        displayName = "High (60 FPS Smooth)",
        shortLabel = "60 FPS",
        description = "Full 60 FPS live backgrounds, crisp backdrops, and smooth 2s idle video previews",
        targetBackdropFps = 60,
        videoAutoPlayAllowed = true,
        videoSettleDelayMs = 2_000L,
        particleScale = 1.0f
    ),
    BALANCED_30FPS(
        displayName = "Balanced (30 FPS Cap)",
        shortLabel = "30 FPS",
        description = "Caps live backgrounds at 30 FPS while keeping UI navigation locked at 60 FPS",
        targetBackdropFps = 30,
        videoAutoPlayAllowed = true,
        videoSettleDelayMs = 2_000L,
        particleScale = 0.72f
    ),
    ECO_15FPS(
        displayName = "Eco (15 FPS Cap)",
        shortLabel = "15 FPS",
        description = "Ultra-light 15 FPS backdrop pacing and delayed video previews to save GPU headroom",
        targetBackdropFps = 15,
        videoAutoPlayAllowed = true,
        videoSettleDelayMs = 2_400L,
        particleScale = 0.45f
    ),
    STATIC_ONLY(
        displayName = "Static (Max 60 FPS UI)",
        shortLabel = "Static",
        description = "Freezes live backgrounds and disables video autoplay for maximum 60 FPS scrolling headroom",
        targetBackdropFps = 0,
        videoAutoPlayAllowed = false,
        videoSettleDelayMs = 2_400L,
        particleScale = 0.0f
    );

    companion object {
        fun fromStored(raw: String?): WallpaperPerformanceMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

/**
 * Dual-screen and primary display refresh-rate lock mode preventing half-rate (30 Hz) drops.
 */
enum class RefreshRateLockMode(
    val displayName: String,
    val shortLabel: String,
    val description: String
) {
    AUTO_60_PLUS(
        displayName = "Auto 60+ Hz Fix",
        shortLabel = "Auto 60+ Hz",
        description = "Fixes dual-screen half-refresh drops by locking primary & companion windows to >= 60 Hz"
    ),
    LOCK_60HZ(
        displayName = "Locked 60 Hz",
        shortLabel = "60 Hz",
        description = "Pins launcher windows to a steady 60 Hz refresh mode for consistent pacing and battery life"
    ),
    NATIVE_MAX(
        displayName = "Native Max (60–120+ Hz)",
        shortLabel = "Max Hz",
        description = "Requests the highest native refresh rate supported by each connected screen"
    ),
    SYSTEM_DEFAULT(
        displayName = "System Default",
        shortLabel = "System",
        description = "Lets Android manage display refresh rates without launcher overrides"
    );

    companion object {
        fun fromStored(raw: String?): RefreshRateLockMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AUTO_60_PLUS
    }
}

/**
 * Immutable snapshot of detected handheld hardware traits (pure Kotlin for JVM unit testing).
 */
data class DeviceHardwareCapabilities(
    val manufacturer: String,
    val model: String,
    val device: String,
    val hardware: String,
    val socModel: String,
    val totalRamMb: Int,
    val cpuCores: Int,
    val isLowRamDevice: Boolean,
    val sdkInt: Int
) {
    val displayLabel: String
        get() {
            val cleanModel = model.trim().ifBlank { device.trim() }.ifBlank { "Android Handheld" }
            val cleanMfr = manufacturer.trim()
            val name = if (cleanMfr.isNotBlank() && !cleanModel.startsWith(cleanMfr, ignoreCase = true)) {
                "$cleanMfr $cleanModel"
            } else {
                cleanModel
            }
            val ramGb = ((totalRamMb + 512) / 1024).coerceAtLeast(1)
            val socSuffix = socModel.trim().takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                ?.let { " • $it" }
                .orEmpty()
            return "$name (${ramGb}GB RAM$socSuffix)"
        }
}

/**
 * Effective runtime optimization budget applied across Compose, Coil, Video Previews, and Scraping.
 *
 * Notice Selective Asset Scaling: even on [DeviceHardwareTier.LITE_HANDHELD], core UI navigation
 * animations (carousel glide, focus springs, medallion spin) stay smooth 60 FPS unless the user
 * explicitly enables Reduce Motion; only the heaviest procedural shaders, backdrop blooms, and
 * oversized caches are selectively scaled down.
 */
data class EffectiveOptimizationConfig(
    val resolvedTier: DeviceHardwareTier = DeviceHardwareTier.HIGH_END,
    val profileMode: OptimizationProfileMode = OptimizationProfileMode.AUTO,
    val wallpaperPerformanceMode: WallpaperPerformanceMode = WallpaperPerformanceMode.AUTO,
    val heavyAnimatedAssetsAllowed: Boolean = true,
    val targetBackdropFps: Int = 30,
    val particleDensityScale: Float = 1.0f,
    val backdropBloomsEnabled: Boolean = true,
    val backdropLowResDecode: Boolean = false,
    val videoAutoPlayAllowed: Boolean = true,
    val videoSettleDelayMs: Long = 2_000L,
    val scraperParallelWorkers: Int = 6,
    val coilMemoryCachePercent: Double = 0.24,
    val coilDecodeParallelism: Int = 6,
    val thumbnailPrebakeYieldMs: Long = 6L,
    val deviceSummary: String = "Android Handheld"
) {
    /**
     * Selective Asset Scaling: on Lite/Budget handhelds, replaces heavy multi-pass procedural
     * shaders (physics controllers, aurora curtains, starfield bokeh, retro horizon grid,
     * circuit pulse, embers) with ultra-lightweight Obsidian Mist while keeping smooth UI motion.
     */
    fun resolveEffectiveAnimatedBackground(
        requested: AnimatedBackgroundStyle,
        motionMode: com.kvn92.arcds.data.model.BackgroundMotionMode =
            com.kvn92.arcds.data.model.BackgroundMotionMode.ANIMATED
    ): AnimatedBackgroundStyle {
        if (requested == AnimatedBackgroundStyle.OFF) return AnimatedBackgroundStyle.OFF
        // Static mode or static-only wallpaper budget renders the exact chosen composition at 0 FPS.
        if (motionMode == com.kvn92.arcds.data.model.BackgroundMotionMode.STATIC || targetBackdropFps <= 0) {
            return requested
        }
        if (heavyAnimatedAssetsAllowed) return requested
        return when (requested) {
            AnimatedBackgroundStyle.OFF -> AnimatedBackgroundStyle.OFF
            AnimatedBackgroundStyle.DUAL_SPOTLIGHTS -> AnimatedBackgroundStyle.DUAL_SPOTLIGHTS
            AnimatedBackgroundStyle.OBSIDIAN_MIST -> AnimatedBackgroundStyle.OBSIDIAN_MIST
            // Heavy multi-pass procedural shaders selectively downgraded on budget chipsets while animating
            AnimatedBackgroundStyle.FLOATING_CONTROLLERS,
            AnimatedBackgroundStyle.AURORA_CURTAINS,
            AnimatedBackgroundStyle.STARFIELD_BOKEH,
            AnimatedBackgroundStyle.HORIZON_GRID,
            AnimatedBackgroundStyle.FLOATING_GEOMETRY,
            AnimatedBackgroundStyle.CIRCUIT_PULSE,
            AnimatedBackgroundStyle.GENTLE_EMBERS,
            AnimatedBackgroundStyle.SILK_WAVES,
            AnimatedBackgroundStyle.AMBIENT_ORBS,
            AnimatedBackgroundStyle.MONOLITH_TOWERS,
            AnimatedBackgroundStyle.LIQUID_MESH,
            AnimatedBackgroundStyle.SONIC_RIPPLE_RINGS,
            AnimatedBackgroundStyle.PRISM_CUBES,
            AnimatedBackgroundStyle.RETRO_PIXEL_CASCADE,
            AnimatedBackgroundStyle.TOPOGRAPHIC_CONTOURS -> AnimatedBackgroundStyle.OBSIDIAN_MIST
        }
    }

    val summaryBadge: String
        get() = buildString {
            append(resolvedTier.shortBadge)
            if (targetBackdropFps <= 0) {
                append(" • Static BG")
            } else {
                append(" • ${targetBackdropFps}fps BG")
            }
            if (!heavyAnimatedAssetsAllowed) {
                append(" • Selective Lite")
            }
        }
}

/**
 * Pure-Kotlin hardware capability classifier and profile patch resolver.
 */
object DeviceOptimizationResolver {
    /** Increment whenever device optimization defaults/tuning rules receive a patch. */
    const val CURRENT_OPTIMIZATION_PATCH_VERSION = 1

    private val HIGH_END_DEVICE_TOKENS = listOf(
        "odin 2", "odin2", "ayn thor", "thor", "pocket s", "pocket dmg", "pocket evo",
        "pocket micro", "rp5", "retroid pocket 5", "retroid pocket flip 2", "flip 2",
        "rog ally", "razer edge", "abxylute s9", "redmagic", "y700"
    )

    private val HIGH_END_SOC_TOKENS = listOf(
        "sm8550", "sm8650", "sm8750", "sm8475", "sm8450", "sm8350",
        "sg8250", "g3x", "8 gen 2", "8 gen 3", "8 elite", "8 gen 1", "888",
        "dimensity 9", "mt6983", "mt6985", "mt6989", "mt6991", "tensor g3", "tensor g4"
    )

    private val LITE_HANDHELD_TOKENS = listOf(
        "duo lite", "rg ds", "rgds", "rg405", "rg505", "rg353", "rg35xx", "rg40xx",
        "rp2s", "rp3", "retroid pocket 2", "retroid pocket 3", "powkiddy", "trimui",
        "miyoo", "xu mini", "magicx", "zero 40"
    )

    private val LITE_SOC_TOKENS = listOf(
        "t618", "t610", "t606", "ums512", "ums9230", "rk3566", "rk3326",
        "h700", "a133", "mt6765", "mt6768", "g85", "g88", "g99", "mt6789",
        "sm6115", "sm6225", "sdm660", "sdm665"
    )

    fun probeCapabilities(context: Context): DeviceHardwareCapabilities {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        val totalRamMb = runCatching {
            if (am != null) {
                am.getMemoryInfo(memInfo)
                (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(512)
            } else {
                4096
            }
        }.getOrDefault(4096)
        val isLowRam = runCatching { am?.isLowRamDevice ?: false }.getOrDefault(false)
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty()
        } else {
            ""
        }
        return DeviceHardwareCapabilities(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            socModel = soc,
            totalRamMb = totalRamMb,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            isLowRamDevice = isLowRam,
            sdkInt = Build.VERSION.SDK_INT
        )
    }

    fun detectHardwareTier(caps: DeviceHardwareCapabilities): DeviceHardwareTier {
        val deviceHaystack = "${caps.manufacturer} ${caps.model} ${caps.device}".lowercase()
        val socHaystack = "${caps.socModel} ${caps.hardware}".lowercase()

        if (LITE_HANDHELD_TOKENS.any { it in deviceHaystack } ||
            LITE_SOC_TOKENS.any { it in socHaystack } ||
            caps.isLowRamDevice ||
            caps.totalRamMb <= 4_300 ||
            caps.cpuCores <= 4
        ) {
            return DeviceHardwareTier.LITE_HANDHELD
        }

        if (HIGH_END_DEVICE_TOKENS.any { it in deviceHaystack } ||
            HIGH_END_SOC_TOKENS.any { it in socHaystack } ||
            (caps.totalRamMb >= 7_400 && caps.cpuCores >= 8)
        ) {
            return DeviceHardwareTier.HIGH_END
        }

        return DeviceHardwareTier.BALANCED
    }

    fun resolveConfig(
        caps: DeviceHardwareCapabilities,
        profileMode: OptimizationProfileMode,
        wallpaperMode: WallpaperPerformanceMode,
        batterySaverMode: Boolean
    ): EffectiveOptimizationConfig {
        val detectedTier = detectHardwareTier(caps)
        val effectiveTier = when (profileMode) {
            OptimizationProfileMode.AUTO -> detectedTier
            OptimizationProfileMode.HIGH_END -> DeviceHardwareTier.HIGH_END
            OptimizationProfileMode.BALANCED -> DeviceHardwareTier.BALANCED
            OptimizationProfileMode.LITE_HANDHELD,
            OptimizationProfileMode.BATTERY_SAVER -> DeviceHardwareTier.LITE_HANDHELD
        }
        val effectiveBatterySaver = batterySaverMode || profileMode == OptimizationProfileMode.BATTERY_SAVER

        // Base budgets per hardware tier
        var heavyAssets = effectiveTier != DeviceHardwareTier.LITE_HANDHELD
        var backdropFps = when (effectiveTier) {
            DeviceHardwareTier.HIGH_END -> 60
            DeviceHardwareTier.BALANCED -> 30
            DeviceHardwareTier.LITE_HANDHELD -> 15
        }
        var particleScale = when (effectiveTier) {
            DeviceHardwareTier.HIGH_END -> 1.0f
            DeviceHardwareTier.BALANCED -> 0.68f
            DeviceHardwareTier.LITE_HANDHELD -> 0.35f
        }
        var bloomsEnabled = effectiveTier != DeviceHardwareTier.LITE_HANDHELD
        var lowResDecode = effectiveTier == DeviceHardwareTier.LITE_HANDHELD
        var videoAutoPlay = effectiveTier != DeviceHardwareTier.LITE_HANDHELD
        var videoSettleMs = when (effectiveTier) {
            DeviceHardwareTier.HIGH_END -> 2_000L
            DeviceHardwareTier.BALANCED -> 2_000L
            DeviceHardwareTier.LITE_HANDHELD -> 2_400L
        }
        val scraperWorkers = when (effectiveTier) {
            DeviceHardwareTier.HIGH_END -> 6
            DeviceHardwareTier.BALANCED -> 4
            DeviceHardwareTier.LITE_HANDHELD -> 3
        }
        val coilPercent = when (effectiveTier) {
            DeviceHardwareTier.HIGH_END -> 0.24
            DeviceHardwareTier.BALANCED -> 0.20
            DeviceHardwareTier.LITE_HANDHELD -> 0.14
        }
        val coilParallel = when (effectiveTier) {
            DeviceHardwareTier.HIGH_END -> 6
            DeviceHardwareTier.BALANCED -> 4
            DeviceHardwareTier.LITE_HANDHELD -> 2
        }
        val prebakeYieldMs = when (effectiveTier) {
            DeviceHardwareTier.HIGH_END -> 4L
            DeviceHardwareTier.BALANCED -> 8L
            DeviceHardwareTier.LITE_HANDHELD -> 14L
        }

        // Explicit Wallpaper Performance Mode override
        when (wallpaperMode) {
            WallpaperPerformanceMode.AUTO -> Unit
            WallpaperPerformanceMode.ULTRA_60FPS -> {
                backdropFps = 60
                particleScale = 1.0f
                videoAutoPlay = true
                videoSettleMs = wallpaperMode.videoSettleDelayMs
                lowResDecode = false
            }
            WallpaperPerformanceMode.BALANCED_30FPS -> {
                backdropFps = 30
                particleScale = minOf(particleScale, wallpaperMode.particleScale)
                videoAutoPlay = true
                videoSettleMs = wallpaperMode.videoSettleDelayMs
            }
            WallpaperPerformanceMode.ECO_15FPS -> {
                backdropFps = 15
                particleScale = minOf(particleScale, wallpaperMode.particleScale)
                videoAutoPlay = true
                videoSettleMs = wallpaperMode.videoSettleDelayMs
                lowResDecode = true
                bloomsEnabled = false
            }
            WallpaperPerformanceMode.STATIC_ONLY -> {
                backdropFps = 0
                particleScale = 0f
                videoAutoPlay = false
                videoSettleMs = wallpaperMode.videoSettleDelayMs
                heavyAssets = false
                bloomsEnabled = false
            }
        }

        if (effectiveBatterySaver) {
            backdropFps = 0
            particleScale = 0f
            videoAutoPlay = false
            heavyAssets = false
            bloomsEnabled = false
            lowResDecode = true
        }

        return EffectiveOptimizationConfig(
            resolvedTier = effectiveTier,
            profileMode = profileMode,
            wallpaperPerformanceMode = wallpaperMode,
            heavyAnimatedAssetsAllowed = heavyAssets,
            targetBackdropFps = backdropFps,
            particleDensityScale = particleScale,
            backdropBloomsEnabled = bloomsEnabled,
            backdropLowResDecode = lowResDecode,
            videoAutoPlayAllowed = videoAutoPlay,
            videoSettleDelayMs = videoSettleMs,
            scraperParallelWorkers = scraperWorkers,
            coilMemoryCachePercent = coilPercent,
            coilDecodeParallelism = coilParallel,
            thumbnailPrebakeYieldMs = prebakeYieldMs,
            deviceSummary = caps.displayLabel
        )
    }

    fun shouldApplyStartupOptimizationPatch(
        lastAppliedPatchVersion: Int,
        lastSeenVersionCode: Int,
        currentVersionCode: Int
    ): Boolean = lastAppliedPatchVersion < CURRENT_OPTIMIZATION_PATCH_VERSION ||
        (lastSeenVersionCode in 1 until currentVersionCode)
}
