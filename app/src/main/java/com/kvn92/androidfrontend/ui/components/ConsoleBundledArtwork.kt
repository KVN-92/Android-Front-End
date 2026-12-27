package com.kvn92.androidfrontend.ui.components

import androidx.annotation.DrawableRes
import com.kvn92.androidfrontend.R

/**
 * Maps all 52 built-in console IDs (including `romm_`-prefixed aliases) to bundled
 * human-crafted studio hardware art, official vector logos (ES-DE Linear / Szymon Kulak, MIT),
 * and monochrome hardware silhouette badges (RetroArch XMB Monochrome, CC BY 4.0).
 */
object ConsoleBundledArtwork {

    fun normalizeConsoleId(consoleId: String?): String =
        consoleId?.trim()?.lowercase()?.removePrefix("romm_").orEmpty()

    @DrawableRes
    fun hardwareArtRes(consoleId: String?): Int? = when (normalizeConsoleId(consoleId)) {
        "nes" -> R.drawable.console_art_nes
        "snes" -> R.drawable.console_art_snes
        "n64" -> R.drawable.console_art_n64
        "gc" -> R.drawable.console_art_gc
        "wii" -> R.drawable.console_art_wii
        "wiiu" -> R.drawable.console_art_wiiu
        "switch" -> R.drawable.console_art_switch
        "gb" -> R.drawable.console_art_gb
        "gbc" -> R.drawable.console_art_gbc
        "gba" -> R.drawable.console_art_gba
        "nds" -> R.drawable.console_art_nds
        "3ds" -> R.drawable.console_art_3ds
        "psx" -> R.drawable.console_art_psx
        "ps2" -> R.drawable.console_art_ps2
        "psp" -> R.drawable.console_art_psp
        "sms" -> R.drawable.console_art_sms
        "genesis" -> R.drawable.console_art_genesis
        "saturn" -> R.drawable.console_art_saturn
        "dreamcast" -> R.drawable.console_art_dreamcast
        "arcade" -> R.drawable.console_art_arcade
        "psvita" -> R.drawable.console_art_psvita
        "ps3" -> R.drawable.console_art_ps3
        "fds" -> R.drawable.console_art_fds
        "virtualboy" -> R.drawable.console_art_virtualboy
        "pokemini" -> R.drawable.console_art_pokemini
        "gamegear" -> R.drawable.console_art_gamegear
        "segacd" -> R.drawable.console_art_segacd
        "sega32x" -> R.drawable.console_art_sega32x
        "sg1000" -> R.drawable.console_art_sg1000
        "pcengine" -> R.drawable.console_art_pcengine
        "pcenginecd" -> R.drawable.console_art_pcenginecd
        "neogeo" -> R.drawable.console_art_neogeo
        "neogeocd" -> R.drawable.console_art_neogeocd
        "ngp" -> R.drawable.console_art_ngp
        "ngpc" -> R.drawable.console_art_ngpc
        "wonderswan" -> R.drawable.console_art_wonderswan
        "wonderswancolor" -> R.drawable.console_art_wonderswancolor
        "atari2600" -> R.drawable.console_art_atari2600
        "atari5200" -> R.drawable.console_art_atari5200
        "atari7800" -> R.drawable.console_art_atari7800
        "atarilynx" -> R.drawable.console_art_atarilynx
        "atarijaguar" -> R.drawable.console_art_atarijaguar
        "colecovision" -> R.drawable.console_art_colecovision
        "intellivision" -> R.drawable.console_art_intellivision
        "3do" -> R.drawable.console_art_3do
        "msx" -> R.drawable.console_art_msx
        "c64" -> R.drawable.console_art_c64
        "amiga" -> R.drawable.console_art_amiga
        "pico8" -> R.drawable.console_art_pico8
        "dos" -> R.drawable.console_art_dos
        "scummvm" -> R.drawable.console_art_scummvm
        "windows" -> R.drawable.console_art_windows
        else -> null
    }

    @DrawableRes
    fun logoRes(consoleId: String?): Int? = when (normalizeConsoleId(consoleId)) {
        "nes" -> R.drawable.console_logo_nes
        "snes" -> R.drawable.console_logo_snes
        "n64" -> R.drawable.console_logo_n64
        "gc" -> R.drawable.console_logo_gc
        "wii" -> R.drawable.console_logo_wii
        "wiiu" -> R.drawable.console_logo_wiiu
        "switch" -> R.drawable.console_logo_switch
        "gb" -> R.drawable.console_logo_gb
        "gbc" -> R.drawable.console_logo_gbc
        "gba" -> R.drawable.console_logo_gba
        "nds" -> R.drawable.console_logo_nds
        "3ds" -> R.drawable.console_logo_3ds
        "psx" -> R.drawable.console_logo_psx
        "ps2" -> R.drawable.console_logo_ps2
        "psp" -> R.drawable.console_logo_psp
        "sms" -> R.drawable.console_logo_sms
        "genesis" -> R.drawable.console_logo_genesis
        "saturn" -> R.drawable.console_logo_saturn
        "dreamcast" -> R.drawable.console_logo_dreamcast
        "arcade" -> R.drawable.console_logo_arcade
        "psvita" -> R.drawable.console_logo_psvita
        "ps3" -> R.drawable.console_logo_ps3
        "fds" -> R.drawable.console_logo_fds
        "virtualboy" -> R.drawable.console_logo_virtualboy
        "pokemini" -> R.drawable.console_logo_pokemini
        "gamegear" -> R.drawable.console_logo_gamegear
        "segacd" -> R.drawable.console_logo_segacd
        "sega32x" -> R.drawable.console_logo_sega32x
        "sg1000" -> R.drawable.console_logo_sg1000
        "pcengine" -> R.drawable.console_logo_pcengine
        "pcenginecd" -> R.drawable.console_logo_pcenginecd
        "neogeo" -> R.drawable.console_logo_neogeo
        "neogeocd" -> R.drawable.console_logo_neogeocd
        "ngp" -> R.drawable.console_logo_ngp
        "ngpc" -> R.drawable.console_logo_ngpc
        "wonderswan" -> R.drawable.console_logo_wonderswan
        "wonderswancolor" -> R.drawable.console_logo_wonderswancolor
        "atari2600" -> R.drawable.console_logo_atari2600
        "atari5200" -> R.drawable.console_logo_atari5200
        "atari7800" -> R.drawable.console_logo_atari7800
        "atarilynx" -> R.drawable.console_logo_atarilynx
        "atarijaguar" -> R.drawable.console_logo_atarijaguar
        "colecovision" -> R.drawable.console_logo_colecovision
        "intellivision" -> R.drawable.console_logo_intellivision
        "3do" -> R.drawable.console_logo_3do
        "msx" -> R.drawable.console_logo_msx
        "c64" -> R.drawable.console_logo_c64
        "amiga" -> R.drawable.console_logo_amiga
        "pico8" -> R.drawable.console_logo_pico8
        "dos" -> R.drawable.console_logo_dos
        "scummvm" -> R.drawable.console_logo_scummvm
        "windows" -> R.drawable.console_logo_windows
        else -> null
    }

    @DrawableRes
    fun monochromeBadgeRes(consoleId: String?): Int? = when (normalizeConsoleId(consoleId)) {
        "nes" -> R.drawable.console_badge_nes
        "snes" -> R.drawable.console_badge_snes
        "n64" -> R.drawable.console_badge_n64
        "gc" -> R.drawable.console_badge_gc
        "wii" -> R.drawable.console_badge_wii
        "wiiu" -> R.drawable.console_badge_wiiu
        "switch" -> R.drawable.console_badge_switch
        "gb" -> R.drawable.console_badge_gb
        "gbc" -> R.drawable.console_badge_gbc
        "gba" -> R.drawable.console_badge_gba
        "nds" -> R.drawable.console_badge_nds
        "3ds" -> R.drawable.console_badge_3ds
        "psx" -> R.drawable.console_badge_psx
        "ps2" -> R.drawable.console_badge_ps2
        "psp" -> R.drawable.console_badge_psp
        "sms" -> R.drawable.console_badge_sms
        "genesis" -> R.drawable.console_badge_genesis
        "saturn" -> R.drawable.console_badge_saturn
        "dreamcast" -> R.drawable.console_badge_dreamcast
        "arcade" -> R.drawable.console_badge_arcade
        "psvita" -> R.drawable.console_badge_psvita
        "ps3" -> R.drawable.console_badge_ps3
        "fds" -> R.drawable.console_badge_fds
        "virtualboy" -> R.drawable.console_badge_virtualboy
        "pokemini" -> R.drawable.console_badge_pokemini
        "gamegear" -> R.drawable.console_badge_gamegear
        "segacd" -> R.drawable.console_badge_segacd
        "sega32x" -> R.drawable.console_badge_sega32x
        "sg1000" -> R.drawable.console_badge_sg1000
        "pcengine" -> R.drawable.console_badge_pcengine
        "pcenginecd" -> R.drawable.console_badge_pcenginecd
        "neogeo" -> R.drawable.console_badge_neogeo
        "neogeocd" -> R.drawable.console_badge_neogeocd
        "ngp" -> R.drawable.console_badge_ngp
        "ngpc" -> R.drawable.console_badge_ngpc
        "wonderswan" -> R.drawable.console_badge_wonderswan
        "wonderswancolor" -> R.drawable.console_badge_wonderswancolor
        "atari2600" -> R.drawable.console_badge_atari2600
        "atari5200" -> R.drawable.console_badge_atari5200
        "atari7800" -> R.drawable.console_badge_atari7800
        "atarilynx" -> R.drawable.console_badge_atarilynx
        "atarijaguar" -> R.drawable.console_badge_atarijaguar
        "colecovision" -> R.drawable.console_badge_colecovision
        "intellivision" -> R.drawable.console_badge_intellivision
        "3do" -> R.drawable.console_badge_3do
        "msx" -> R.drawable.console_badge_msx
        "c64" -> R.drawable.console_badge_c64
        "amiga" -> R.drawable.console_badge_amiga
        "pico8" -> R.drawable.console_badge_pico8
        "dos" -> R.drawable.console_badge_dos
        "scummvm" -> R.drawable.console_badge_scummvm
        "windows" -> R.drawable.console_badge_windows
        else -> null
    }
}
