package com.kvn92.arcds.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.kvn92.arcds.data.model.LauncherHub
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

    const val DEFAULT_CARD_DARK_TINT = 0.15f
    private val CARD_TINT_OBSIDIAN = Color(0xFF0A0C10)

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
        "switch2" to PlatformVisualStyle(
            key = "switch2",
            primaryAccent = Color(0xFFFF4D5A),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "HYBRID 4K • 2025",
            monogram = "NSW2"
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
        ),
        "psvita" to PlatformVisualStyle(
            key = "psvita",
            primaryAccent = Color(0xFF3B82F6),
            secondaryAccent = Color(0xFF06B6D4),
            eraLabel = "OLED PORTABLE • 2011",
            monogram = "PSV"
        ),
        "ps3" to PlatformVisualStyle(
            key = "ps3",
            primaryAccent = Color(0xFF94A3B8),
            secondaryAccent = Color(0xFF3B82F6),
            eraLabel = "HD BLU-RAY • 2006",
            monogram = "PS3"
        ),
        "fds" to PlatformVisualStyle(
            key = "fds",
            primaryAccent = Color(0xFFF59E0B),
            secondaryAccent = Color(0xFFDC2626),
            eraLabel = "DISK SYSTEM • 1986",
            monogram = "FDS"
        ),
        "virtualboy" to PlatformVisualStyle(
            key = "virtualboy",
            primaryAccent = Color(0xFFEF4444),
            secondaryAccent = Color(0xFF7F1D1D),
            eraLabel = "3D LED • 1995",
            monogram = "VB"
        ),
        "pokemini" to PlatformVisualStyle(
            key = "pokemini",
            primaryAccent = Color(0xFFFACC15),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "MICRO HANDHELD • 2001",
            monogram = "PKM"
        ),
        "gamegear" to PlatformVisualStyle(
            key = "gamegear",
            primaryAccent = Color(0xFF38BDF8),
            secondaryAccent = Color(0xFFEF4444),
            eraLabel = "8-BIT COLOR • 1990",
            monogram = "GG"
        ),
        "segacd" to PlatformVisualStyle(
            key = "segacd",
            primaryAccent = Color(0xFF60A5FA),
            secondaryAccent = Color(0xFF9CA3AF),
            eraLabel = "CD ADD-ON • 1991",
            monogram = "SCD"
        ),
        "sega32x" to PlatformVisualStyle(
            key = "sega32x",
            primaryAccent = Color(0xFFF97316),
            secondaryAccent = Color(0xFF3B82F6),
            eraLabel = "32-BIT ADD-ON • 1994",
            monogram = "32X"
        ),
        "sg1000" to PlatformVisualStyle(
            key = "sg1000",
            primaryAccent = Color(0xFFE11D48),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "8-BIT DEBUT • 1983",
            monogram = "SG1K"
        ),
        "pcengine" to PlatformVisualStyle(
            key = "pcengine",
            primaryAccent = Color(0xFFF97316),
            secondaryAccent = Color(0xFF94A3B8),
            eraLabel = "HUCARD 16 • 1987",
            monogram = "PCE"
        ),
        "pcenginecd" to PlatformVisualStyle(
            key = "pcenginecd",
            primaryAccent = Color(0xFFFB923C),
            secondaryAccent = Color(0xFF6366F1),
            eraLabel = "CD-ROM • 1988",
            monogram = "PCCD"
        ),
        "neogeo" to PlatformVisualStyle(
            key = "neogeo",
            primaryAccent = Color(0xFFEAB308),
            secondaryAccent = Color(0xFF0EA5E9),
            eraLabel = "24-BIT ARCADE • 1990",
            monogram = "NG"
        ),
        "neogeocd" to PlatformVisualStyle(
            key = "neogeocd",
            primaryAccent = Color(0xFFF59E0B),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "NEO CD • 1994",
            monogram = "NGCD"
        ),
        "ngp" to PlatformVisualStyle(
            key = "ngp",
            primaryAccent = Color(0xFFCBD5E1),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "POCKET • 1998",
            monogram = "NGP"
        ),
        "ngpc" to PlatformVisualStyle(
            key = "ngpc",
            primaryAccent = Color(0xFF22D3EE),
            secondaryAccent = Color(0xFFF43F5E),
            eraLabel = "COLOR POCKET • 1999",
            monogram = "NGPC"
        ),
        "wonderswan" to PlatformVisualStyle(
            key = "wonderswan",
            primaryAccent = Color(0xFFA3E635),
            secondaryAccent = Color(0xFF64748B),
            eraLabel = "PORTABLE • 1999",
            monogram = "WS"
        ),
        "wonderswancolor" to PlatformVisualStyle(
            key = "wonderswancolor",
            primaryAccent = Color(0xFF818CF8),
            secondaryAccent = Color(0xFF22D3EE),
            eraLabel = "COLOR SWAN • 2000",
            monogram = "WSC"
        ),
        "atari2600" to PlatformVisualStyle(
            key = "atari2600",
            primaryAccent = Color(0xFFD97706),
            secondaryAccent = Color(0xFFDC2626),
            eraLabel = "VCS CLASSIC • 1977",
            monogram = "2600"
        ),
        "atari5200" to PlatformVisualStyle(
            key = "atari5200",
            primaryAccent = Color(0xFFEA580C),
            secondaryAccent = Color(0xFF94A3B8),
            eraLabel = "8-BIT • 1982",
            monogram = "5200"
        ),
        "atari7800" to PlatformVisualStyle(
            key = "atari7800",
            primaryAccent = Color(0xFF38BDF8),
            secondaryAccent = Color(0xFF9CA3AF),
            eraLabel = "PROSYSTEM • 1986",
            monogram = "7800"
        ),
        "atarilynx" to PlatformVisualStyle(
            key = "atarilynx",
            primaryAccent = Color(0xFFFB7185),
            secondaryAccent = Color(0xFFF59E0B),
            eraLabel = "COLOR HANDHELD • 1989",
            monogram = "LYNX"
        ),
        "atarijaguar" to PlatformVisualStyle(
            key = "atarijaguar",
            primaryAccent = Color(0xFFEF4444),
            secondaryAccent = Color(0xFF64748B),
            eraLabel = "64-BIT • 1993",
            monogram = "JAG"
        ),
        "colecovision" to PlatformVisualStyle(
            key = "colecovision",
            primaryAccent = Color(0xFF06B6D4),
            secondaryAccent = Color(0xFFF59E0B),
            eraLabel = "ARCADE HOME • 1982",
            monogram = "CV"
        ),
        "intellivision" to PlatformVisualStyle(
            key = "intellivision",
            primaryAccent = Color(0xFFB45309),
            secondaryAccent = Color(0xFF10B981),
            eraLabel = "16-BIT EARLY • 1979",
            monogram = "INTV"
        ),
        "3do" to PlatformVisualStyle(
            key = "3do",
            primaryAccent = Color(0xFFF59E0B),
            secondaryAccent = Color(0xFF3B82F6),
            eraLabel = "32-BIT CD • 1993",
            monogram = "3DO"
        ),
        "msx" to PlatformVisualStyle(
            key = "msx",
            primaryAccent = Color(0xFF60A5FA),
            secondaryAccent = Color(0xFF94A3B8),
            eraLabel = "HOME PC • 1983",
            monogram = "MSX"
        ),
        "c64" to PlatformVisualStyle(
            key = "c64",
            primaryAccent = Color(0xFF818CF8),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "8-BIT PC • 1982",
            monogram = "C64"
        ),
        "amiga" to PlatformVisualStyle(
            key = "amiga",
            primaryAccent = Color(0xFF2DD4BF),
            secondaryAccent = Color(0xFFF43F5E),
            eraLabel = "16/32-BIT PC • 1985",
            monogram = "AMI"
        ),
        "pico8" to PlatformVisualStyle(
            key = "pico8",
            primaryAccent = Color(0xFFFF004D),
            secondaryAccent = Color(0xFF29ADFF),
            eraLabel = "FANTASY CONSOLE • 2015",
            monogram = "P8"
        ),
        "dos" to PlatformVisualStyle(
            key = "dos",
            primaryAccent = Color(0xFF4ADE80),
            secondaryAccent = Color(0xFF64748B),
            eraLabel = "CLASSIC PC • 1981",
            monogram = "DOS"
        ),
        "scummvm" to PlatformVisualStyle(
            key = "scummvm",
            primaryAccent = Color(0xFF34D399),
            secondaryAccent = Color(0xFFF59E0B),
            eraLabel = "ADVENTURE • 2001",
            monogram = "SCUM"
        ),
        "windows" to PlatformVisualStyle(
            key = "windows",
            primaryAccent = Color(0xFF0EA5E9),
            secondaryAccent = Color(0xFF6366F1),
            eraLabel = "PC & PORTS • 1995",
            monogram = "WIN"
        ),
        "xbox" to PlatformVisualStyle(
            key = "xbox",
            primaryAccent = Color(0xFF22C55E),
            secondaryAccent = Color(0xFF15803D),
            eraLabel = "128-BIT • 2001",
            monogram = "XBOX"
        ),
        "xbox360" to PlatformVisualStyle(
            key = "xbox360",
            primaryAccent = Color(0xFF84CC16),
            secondaryAccent = Color(0xFF22C55E),
            eraLabel = "HD ERA • 2005",
            monogram = "X360"
        ),
        "folder_all" to PlatformVisualStyle(
            key = "folder_all",
            primaryAccent = Color(0xFF38BDF8),
            secondaryAccent = Color(0xFF818CF8),
            eraLabel = "COMPLETE LIBRARY",
            monogram = "ALL"
        ),
        "folder_recent" to PlatformVisualStyle(
            key = "folder_recent",
            primaryAccent = Color(0xFF2DD4BF),
            secondaryAccent = Color(0xFF0EA5E9),
            eraLabel = "LAST 15 PLAYED",
            monogram = "REC"
        ),
        "folder_favourites" to PlatformVisualStyle(
            key = "folder_favourites",
            primaryAccent = Color(0xFFF43F5E),
            secondaryAccent = Color(0xFFFB7185),
            eraLabel = "STARRED GAMES",
            monogram = "FAV"
        ),
        "folder_collection" to PlatformVisualStyle(
            key = "folder_collection",
            primaryAccent = Color(0xFFA78BFA),
            secondaryAccent = Color(0xFF38BDF8),
            eraLabel = "CUSTOM PLAYLIST",
            monogram = "LIST"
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

    fun solidCardColorFor(
        style: PlatformVisualStyle,
        darkTint: Float = DEFAULT_CARD_DARK_TINT
    ): Color = androidx.compose.ui.graphics.lerp(
        style.primaryAccent,
        CARD_TINT_OBSIDIAN,
        darkTint.coerceIn(0f, 1f)
    ).copy(alpha = 1f)

    fun solidCardColor(
        consoleId: String?,
        darkTint: Float = DEFAULT_CARD_DARK_TINT
    ): Color = solidCardColorFor(forConsoleId(consoleId), darkTint)

    val appDrawerStyle: PlatformVisualStyle = PlatformVisualStyle(
        key = "hub_apps",
        primaryAccent = Color(0xFF22C55E),
        secondaryAccent = Color(0xFF10B981),
        eraLabel = "APP DRAWER",
        monogram = "APP"
    )

    fun forHub(hub: LauncherHub): PlatformVisualStyle = when (hub) {
        LauncherHub.LIBRARY -> PlatformVisualStyle(
            key = "hub_library",
            primaryAccent = Color(0xFFA855F7),
            secondaryAccent = Color(0xFF7C3AED),
            eraLabel = "GAME LIBRARY",
            monogram = "LIB"
        )
        LauncherHub.ROMM -> PlatformVisualStyle(
            key = "hub_romm",
            primaryAccent = Color(0xFF38BDF8),
            secondaryAccent = Color(0xFF06B6D4),
            eraLabel = "ROMM SERVER",
            monogram = "RMM"
        )
        LauncherHub.RETRO_ACHIEVEMENTS -> PlatformVisualStyle(
            key = "hub_ra",
            primaryAccent = Color(0xFFFACC15),
            secondaryAccent = Color(0xFFEAB308),
            eraLabel = "TROPHIES",
            monogram = "RA"
        )
        LauncherHub.DOWNLOADS -> PlatformVisualStyle(
            key = "hub_downloads",
            primaryAccent = Color(0xFFF43F5E),
            secondaryAccent = Color(0xFFFB7185),
            eraLabel = "TRANSFERS",
            monogram = "DL"
        )
        LauncherHub.SETTINGS -> PlatformVisualStyle(
            key = "hub_settings",
            primaryAccent = Color(0xFFF97316),
            secondaryAccent = Color(0xFFFB923C),
            eraLabel = "SYSTEM",
            monogram = "SYS"
        )
    }

    val arcDsSignatureSpotlightStyle = PlatformVisualStyle(
        key = "arcds_signature",
        primaryAccent = Color(0xFF38BDF8),
        secondaryAccent = Color(0xFF06B6D4),
        eraLabel = "ARCDS OS",
        monogram = "ARC"
    )

    fun spotlightStyleForConsoleOrSignature(consoleId: String?): PlatformVisualStyle {
        val clean = consoleId?.trim()?.lowercase()?.takeIf {
            it.isNotBlank() && !it.startsWith("folder_") && !it.startsWith("hub_") && it != "default"
        }
        return if (clean != null) forConsoleId(clean) else arcDsSignatureSpotlightStyle
    }
}
