package com.kvn92.androidfrontend.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.kvn92.androidfrontend.data.model.LauncherHub
import kotlin.math.abs

/**
 * Hardware-authentic dual-tone visual identity for consoles, hubs, and streaming providers.
 */
data class PlatformVisualStyle(
    val key: String,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val eraLabel: String,
    val monogram: String
)

val LocalPlatformStyle = compositionLocalOf { ConsolePlatformPalette.defaultStyle }

object ConsolePlatformPalette {

    val defaultStyle = PlatformVisualStyle(
        key = "default",
        primaryAccent = Color(0xFF38BDF8),
        secondaryAccent = Color(0xFF6366F1),
        eraLabel = "CONSOLE SANCTUARY",
        monogram = "CFE"
    )

    private val consoleStyles: Map<String, PlatformVisualStyle> = mapOf(
        "nes" to PlatformVisualStyle(
            key = "nes",
            primaryAccent = Color(0xFFE63946),
            secondaryAccent = Color(0xFF9CA3AF),
            eraLabel = "8-BIT • 1983",
            monogram = "NES"
        ),
        "snes" to PlatformVisualStyle(
            key = "snes",
            primaryAccent = Color(0xFF8B7AE6),
            secondaryAccent = Color(0xFF5D46B8),
            eraLabel = "16-BIT • 1990",
            monogram = "SNES"
        ),
        "n64" to PlatformVisualStyle(
            key = "n64",
            primaryAccent = Color(0xFF34D399),
            secondaryAccent = Color(0xFFF59E0B),
            eraLabel = "64-BIT • 1996",
            monogram = "N64"
        ),
        "gc" to PlatformVisualStyle(
            key = "gc",
            primaryAccent = Color(0xFF7C6CE6),
            secondaryAccent = Color(0xFF4338CA),
            eraLabel = "128-BIT • 2001",
            monogram = "GC"
        ),
        "wii" to PlatformVisualStyle(
            key = "wii",
            primaryAccent = Color(0xFF38BDF8),
            secondaryAccent = Color(0xFFBAE6FD),
            eraLabel = "MOTION • 2006",
            monogram = "WII"
        ),
        "wiiu" to PlatformVisualStyle(
            key = "wiiu",
            primaryAccent = Color(0xFF00B4D8),
            secondaryAccent = Color(0xFF48CAE4),
            eraLabel = "HD DUAL • 2012",
            monogram = "WIIU"
        ),
        "switch" to PlatformVisualStyle(
            key = "switch",
            primaryAccent = Color(0xFFFF4D5A),
            secondaryAccent = Color(0xFF00C2E8),
            eraLabel = "HYBRID HD • 2017",
            monogram = "NSW"
        ),
        "gb" to PlatformVisualStyle(
            key = "gb",
            primaryAccent = Color(0xFF9BBC0F),
            secondaryAccent = Color(0xFF6B8E23),
            eraLabel = "8-BIT HANDHELD • 1989",
            monogram = "GB"
        ),
        "gbc" to PlatformVisualStyle(
            key = "gbc",
            primaryAccent = Color(0xFFA855F7),
            secondaryAccent = Color(0xFF14B8A6),
            eraLabel = "COLOR POCKET • 1998",
            monogram = "GBC"
        ),
        "gba" to PlatformVisualStyle(
            key = "gba",
            primaryAccent = Color(0xFF6366F1),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "32-BIT HANDHELD • 2001",
            monogram = "GBA"
        ),
        "nds" to PlatformVisualStyle(
            key = "nds",
            primaryAccent = Color(0xFF94A3B8),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "DUAL-SCREEN • 2004",
            monogram = "NDS"
        ),
        "3ds" to PlatformVisualStyle(
            key = "3ds",
            primaryAccent = Color(0xFFEC4899),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "STEREO DUAL • 2011",
            monogram = "3DS"
        ),
        "psx" to PlatformVisualStyle(
            key = "psx",
            primaryAccent = Color(0xFF60A5FA),
            secondaryAccent = Color(0xFFF59E0B),
            eraLabel = "32-BIT DISC • 1994",
            monogram = "PS1"
        ),
        "ps2" to PlatformVisualStyle(
            key = "ps2",
            primaryAccent = Color(0xFF3B82F6),
            secondaryAccent = Color(0xFF1D4ED8),
            eraLabel = "128-BIT DVD • 2000",
            monogram = "PS2"
        ),
        "psp" to PlatformVisualStyle(
            key = "psp",
            primaryAccent = Color(0xFF38BDF8),
            secondaryAccent = Color(0xFF475569),
            eraLabel = "UMD PORTABLE • 2004",
            monogram = "PSP"
        ),
        "sms" to PlatformVisualStyle(
            key = "sms",
            primaryAccent = Color(0xFFEF4444),
            secondaryAccent = Color(0xFF3B82F6),
            eraLabel = "8-BIT • 1985",
            monogram = "SMS"
        ),
        "genesis" to PlatformVisualStyle(
            key = "genesis",
            primaryAccent = Color(0xFF2563EB),
            secondaryAccent = Color(0xFFF43F5E),
            eraLabel = "16-BIT • 1988",
            monogram = "MD"
        ),
        "saturn" to PlatformVisualStyle(
            key = "saturn",
            primaryAccent = Color(0xFF0EA5E9),
            secondaryAccent = Color(0xFF6366F1),
            eraLabel = "32-BIT • 1994",
            monogram = "SAT"
        ),
        "dreamcast" to PlatformVisualStyle(
            key = "dreamcast",
            primaryAccent = Color(0xFFFB923C),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "128-BIT • 1998",
            monogram = "DC"
        ),
        "arcade" to PlatformVisualStyle(
            key = "arcade",
            primaryAccent = Color(0xFFFBBF24),
            secondaryAccent = Color(0xFFEF4444),
            eraLabel = "ARCADE CABINET",
            monogram = "ARC"
        )
    )

    private val fallbackAccents: List<Pair<Color, Color>> = listOf(
        Color(0xFF38BDF8) to Color(0xFF6366F1),
        Color(0xFF34D399) to Color(0xFF0EA5E9),
        Color(0xFFF59E0B) to Color(0xFFEF4444),
        Color(0xFFA78BFA) to Color(0xFFEC4899),
        Color(0xFF22D3EE) to Color(0xFF14B8A6)
    )

    fun forConsoleId(consoleId: String?): PlatformVisualStyle {
        val normalized = consoleId?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return defaultStyle
        consoleStyles[normalized]?.let { return it }

        val cleanKey = normalized.removePrefix("romm_")
        consoleStyles[cleanKey]?.let { return it }

        val pair = fallbackAccents[abs(cleanKey.hashCode()) % fallbackAccents.size]
        val mono = cleanKey.replace(Regex("[^a-z0-9]"), "").take(4).uppercase().ifEmpty { "ROM" }
        return PlatformVisualStyle(
            key = normalized,
            primaryAccent = pair.first,
            secondaryAccent = pair.second,
            eraLabel = "CUSTOM PLATFORM",
            monogram = mono
        )
    }

    fun forStreamProvider(shortcutId: String): PlatformVisualStyle {
        val id = shortcutId.lowercase()
        return when {
            id.contains("moonlight") || id.contains("artemis") -> PlatformVisualStyle(
                key = id,
                primaryAccent = Color(0xFF2DD4BF),
                secondaryAccent = Color(0xFF38BDF8),
                eraLabel = "PC STREAM",
                monogram = "ML"
            )
            id.contains("steam") -> PlatformVisualStyle(
                key = id,
                primaryAccent = Color(0xFF60A5FA),
                secondaryAccent = Color(0xFF1E40AF),
                eraLabel = "REMOTE PLAY",
                monogram = "STM"
            )
            id.contains("ps") || id.contains("pxplay") -> PlatformVisualStyle(
                key = id,
                primaryAccent = Color(0xFF3B82F6),
                secondaryAccent = Color(0xFF6366F1),
                eraLabel = "PLAYSTATION",
                monogram = "PS"
            )
            id.contains("xbox") || id.contains("console") -> PlatformVisualStyle(
                key = id,
                primaryAccent = Color(0xFF22C55E),
                secondaryAccent = Color(0xFF15803D),
                eraLabel = "CLOUD / REMOTE",
                monogram = "XB"
            )
            id.contains("geforce") -> PlatformVisualStyle(
                key = id,
                primaryAccent = Color(0xFF84CC16),
                secondaryAccent = Color(0xFF16A34A),
                eraLabel = "CLOUD RIG",
                monogram = "GFN"
            )
            id.contains("parsec") -> PlatformVisualStyle(
                key = id,
                primaryAccent = Color(0xFFA855F7),
                secondaryAccent = Color(0xFFEC4899),
                eraLabel = "LOW LATENCY",
                monogram = "PRC"
            )
            else -> PlatformVisualStyle(
                key = id,
                primaryAccent = Color(0xFF38BDF8),
                secondaryAccent = Color(0xFF0EA5E9),
                eraLabel = "STREAM CLIENT",
                monogram = "STR"
            )
        }
    }

    fun forHub(hub: LauncherHub): PlatformVisualStyle = when (hub) {
        LauncherHub.LIBRARY -> PlatformVisualStyle(
            key = "hub_library",
            primaryAccent = Color(0xFF8B7AE6),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "GAME LIBRARY",
            monogram = "LIB"
        )
        LauncherHub.APPS -> PlatformVisualStyle(
            key = "hub_apps",
            primaryAccent = Color(0xFF2DD4BF),
            secondaryAccent = Color(0xFF3B82F6),
            eraLabel = "ANDROID APPS",
            monogram = "APP"
        )
        LauncherHub.ROMM -> PlatformVisualStyle(
            key = "hub_romm",
            primaryAccent = Color(0xFF60A5FA),
            secondaryAccent = Color(0xFF818CF8),
            eraLabel = "ROMM SERVER",
            monogram = "RMM"
        )
        LauncherHub.RETRO_ACHIEVEMENTS -> PlatformVisualStyle(
            key = "hub_ra",
            primaryAccent = Color(0xFFFACC15),
            secondaryAccent = Color(0xFFF97316),
            eraLabel = "TROPHIES",
            monogram = "RA"
        )
        LauncherHub.DOWNLOADS -> PlatformVisualStyle(
            key = "hub_downloads",
            primaryAccent = Color(0xFF34D399),
            secondaryAccent = Color(0xFF22D3EE),
            eraLabel = "TRANSFERS",
            monogram = "DL"
        )
        LauncherHub.SETTINGS -> PlatformVisualStyle(
            key = "hub_settings",
            primaryAccent = Color(0xFFF59E0B),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "SYSTEM",
            monogram = "SYS"
        )
    }
}
