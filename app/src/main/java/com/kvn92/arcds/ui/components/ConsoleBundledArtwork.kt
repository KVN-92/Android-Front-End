package com.kvn92.arcds.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import com.kvn92.arcds.R
import com.kvn92.arcds.data.model.ConsoleLogoVariant

/**
 * Maps all 55 built-in console IDs (including `romm_`-prefixed aliases) to bundled
 * human-crafted studio hardware art (`ES-DE Linear`), official Colored & White vector-derived
 * wordmarks (`ES-DE System Logos` — `gitlab.com/es-de/themes/system-logos`, plus Wikimedia Commons
 * CC BY-SA 4.0 for `switch2`), dark-ink OLED contrast metadata, and monochrome hardware silhouette
 * badges (`RetroArch XMB Monochrome`, CC BY 4.0).
 *
 * Because `ES-DE System Logos` provides `system-logo-color` and `system-logo-white` without a
 * separate black folder, [ConsoleLogoVariant.BLACK] reuses the white monochrome logos tinted
 * dynamically via `ColorFilter.tint(Color.Black)`.
 */
object ConsoleBundledArtwork {

    /**
     * Stealth dark graphite tint used for [ConsoleLogoVariant.BLACK] so monochrome stealth logos
     * remain visible against `#000000` OLED surfaces without any radial background halo.
     */
    val STEALTH_GRAPHITE_LOGO_TINT: Color = Color(0xFF2A2E39)

    /**
     * Authentic colored console wordmarks whose lettering includes heavy dark/black or deep-navy
     * ink strokes, receiving a subtle pixel-level brightness and saturation lift on `#000000` OLED
     * instead of any background lighting halo.
     */
    private val DARK_INK_COLORED_LOGO_IDS: Set<String> = setOf(
        "3do",
        "atari2600",
        "atari7800",
        "atarijaguar",
        "atarilynx",
        "c64",
        "gb",
        "gbc",
        "msx",
        "neogeocd",
        "ngpc",
        "pico8",
        "pokemini",
        "scummvm",
        "sg1000",
        "sms",
        "snes",
        "switch",
        "switch2",
        "virtualboy"
    )

    internal val DARK_INK_PIXEL_LIFT_MATRIX: androidx.compose.ui.graphics.ColorMatrix by lazy {
        val saturation = 1.22f
        val gain = 1.14f
        val lift = 46f
        val sr = (1f - saturation) * 0.213f
        val sg = (1f - saturation) * 0.715f
        val sb = (1f - saturation) * 0.072f
        androidx.compose.ui.graphics.ColorMatrix(
            floatArrayOf(
                gain * (sr + saturation), gain * sg, gain * sb, 0f, lift,
                gain * sr, gain * (sg + saturation), gain * sb, 0f, lift,
                gain * sr, gain * sg, gain * (sb + saturation), 0f, lift,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    private val DARK_INK_PIXEL_LIFT_FILTER: ColorFilter by lazy {
        ColorFilter.colorMatrix(DARK_INK_PIXEL_LIFT_MATRIX)
    }

    fun normalizeConsoleId(consoleId: String?): String {
        val raw = consoleId?.trim()?.lowercase()?.removePrefix("romm_").orEmpty()
        val compact = raw.replace("-", "").replace("_", "").replace(" ", "")
        return when (compact) {
            "switch2", "nintendoswitch2", "nsw2", "nx2", "ounce" -> "switch2"
            "xbox", "microsoftxbox", "ogxbox", "msxbox",
            "xboxone", "microsoftxboxone", "xbone",
            "xboxseries", "xboxseriesx", "xboxseriess", "xboxseriesxs" -> "xbox"
            "xbox360", "microsoftxbox360", "x360" -> "xbox360"
            else -> raw
        }
    }

    /**
     * All background lighting/halos behind console logos are permanently disabled across the UI.
     * Readability for dark-ink colored logos and stealth black logos is handled directly on logo
     * pixels via [resolveLogoColorFilter].
     */
    fun needsDarkInkContrastHalo(
        consoleId: String?,
        variant: ConsoleLogoVariant
    ): Boolean = false

    /**
     * Returns true when a bundled [ConsoleLogoVariant.COLORED] wordmark contains dark/black or
     * deep-navy strokes that receive a subtle pixel-level brightness & saturation lift on OLED.
     */
    fun needsDarkInkPixelLift(
        consoleId: String?,
        variant: ConsoleLogoVariant
    ): Boolean = variant == ConsoleLogoVariant.COLORED &&
        coloredLogoRes(consoleId) != null &&
        normalizeConsoleId(consoleId) in DARK_INK_COLORED_LOGO_IDS

    /**
     * Resolves the Compose [ColorFilter] for the active [ConsoleLogoVariant]:
     * - On light surfaces ([onLightSurface] == true): monochrome `WHITE` and `BLACK` logos tint to
     *   crisp dark-slate ink (`#0F172A`) so they never vanish, and `COLORED` logos skip the OLED
     *   pixel lift to preserve authentic contrast.
     * - [ConsoleLogoVariant.BLACK]: tints the monochrome logo in stealth dark graphite
     *   ([STEALTH_GRAPHITE_LOGO_TINT]) on dark/OLED surfaces with zero halo.
     * - [ConsoleLogoVariant.WHITE]: tints the monochrome logo crisp pure white (`ColorFilter.tint(Color.White)`).
     * - [ConsoleLogoVariant.COLORED]: applies [DARK_INK_PIXEL_LIFT_FILTER] to dark-ink colored
     *   wordmarks on dark/OLED, tints monochrome folder wordmarks (`ALL GAMES`, `FAVOURITES`, `RECENT`)
     *   with [accent], and leaves bright multi-color logos untouched (`null`).
     */
    fun resolveLogoColorFilter(
        variant: ConsoleLogoVariant,
        isFolderWordmark: Boolean,
        hasCustomLogo: Boolean,
        accent: Color,
        consoleId: String? = null,
        onLightSurface: Boolean = false
    ): ColorFilter? {
        if (hasCustomLogo) return null
        if (onLightSurface) {
            return when (variant) {
                ConsoleLogoVariant.WHITE,
                ConsoleLogoVariant.BLACK -> ColorFilter.tint(Color(0xFF0F172A))
                ConsoleLogoVariant.COLORED -> when {
                    isFolderWordmark -> ColorFilter.tint(accent, BlendMode.SrcIn)
                    else -> null
                }
            }
        }
        return when (variant) {
            ConsoleLogoVariant.BLACK -> ColorFilter.tint(STEALTH_GRAPHITE_LOGO_TINT)
            ConsoleLogoVariant.WHITE -> ColorFilter.tint(Color.White)
            ConsoleLogoVariant.COLORED -> when {
                isFolderWordmark -> ColorFilter.tint(accent, BlendMode.SrcIn)
                needsDarkInkPixelLift(consoleId, variant) -> DARK_INK_PIXEL_LIFT_FILTER
                else -> null
            }
        }
    }

    @DrawableRes
    fun hardwareArtRes(consoleId: String?): Int? = when (normalizeConsoleId(consoleId)) {
        "nes" -> R.drawable.console_art_nes
        "snes" -> R.drawable.console_art_snes
        "n64" -> R.drawable.console_art_n64
        "gc" -> R.drawable.console_art_gc
        "wii" -> R.drawable.console_art_wii
        "wiiu" -> R.drawable.console_art_wiiu
        "switch" -> R.drawable.console_art_switch
        "switch2" -> R.drawable.console_art_switch2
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
        "xbox" -> R.drawable.console_art_xbox
        "xbox360" -> R.drawable.console_art_xbox360
        else -> null
    }

    @DrawableRes
    fun logoRes(
        consoleId: String?,
        variant: ConsoleLogoVariant = ConsoleLogoVariant.COLORED
    ): Int? = when (variant) {
        ConsoleLogoVariant.COLORED -> coloredLogoRes(consoleId) ?: whiteLogoRes(consoleId)
        ConsoleLogoVariant.WHITE,
        ConsoleLogoVariant.BLACK -> whiteLogoRes(consoleId)
    }

    @DrawableRes
    fun coloredLogoRes(consoleId: String?): Int? = when (normalizeConsoleId(consoleId)) {
        "nes" -> R.drawable.console_logo_color_nes
        "snes" -> R.drawable.console_logo_color_snes
        "n64" -> R.drawable.console_logo_color_n64
        "gc" -> R.drawable.console_logo_color_gc
        "wii" -> R.drawable.console_logo_color_wii
        "wiiu" -> R.drawable.console_logo_color_wiiu
        "switch" -> R.drawable.console_logo_color_switch
        "switch2" -> R.drawable.console_logo_color_switch2
        "gb" -> R.drawable.console_logo_color_gb
        "gbc" -> R.drawable.console_logo_color_gbc
        "gba" -> R.drawable.console_logo_color_gba
        "nds" -> R.drawable.console_logo_color_nds
        "3ds" -> R.drawable.console_logo_color_3ds
        "psx" -> R.drawable.console_logo_color_psx
        "ps2" -> R.drawable.console_logo_color_ps2
        "psp" -> R.drawable.console_logo_color_psp
        "sms" -> R.drawable.console_logo_color_sms
        "genesis" -> R.drawable.console_logo_color_genesis
        "saturn" -> R.drawable.console_logo_color_saturn
        "dreamcast" -> R.drawable.console_logo_color_dreamcast
        "arcade" -> R.drawable.console_logo_color_arcade
        "psvita" -> R.drawable.console_logo_color_psvita
        "ps3" -> R.drawable.console_logo_color_ps3
        "fds" -> R.drawable.console_logo_color_fds
        "virtualboy" -> R.drawable.console_logo_color_virtualboy
        "pokemini" -> R.drawable.console_logo_color_pokemini
        "gamegear" -> R.drawable.console_logo_color_gamegear
        "segacd" -> R.drawable.console_logo_color_segacd
        "sega32x" -> R.drawable.console_logo_color_sega32x
        "sg1000" -> R.drawable.console_logo_color_sg1000
        "pcengine" -> R.drawable.console_logo_color_pcengine
        "pcenginecd" -> R.drawable.console_logo_color_pcenginecd
        "neogeo" -> R.drawable.console_logo_color_neogeo
        "neogeocd" -> R.drawable.console_logo_color_neogeocd
        "ngp" -> R.drawable.console_logo_color_ngp
        "ngpc" -> R.drawable.console_logo_color_ngpc
        "wonderswan" -> R.drawable.console_logo_color_wonderswan
        "wonderswancolor" -> R.drawable.console_logo_color_wonderswancolor
        "atari2600" -> R.drawable.console_logo_color_atari2600
        "atari5200" -> R.drawable.console_logo_color_atari5200
        "atari7800" -> R.drawable.console_logo_color_atari7800
        "atarilynx" -> R.drawable.console_logo_color_atarilynx
        "atarijaguar" -> R.drawable.console_logo_color_atarijaguar
        "colecovision" -> R.drawable.console_logo_color_colecovision
        "intellivision" -> R.drawable.console_logo_color_intellivision
        "3do" -> R.drawable.console_logo_color_3do
        "msx" -> R.drawable.console_logo_color_msx
        "c64" -> R.drawable.console_logo_color_c64
        "amiga" -> R.drawable.console_logo_color_amiga
        "pico8" -> R.drawable.console_logo_color_pico8
        "dos" -> R.drawable.console_logo_color_dos
        "scummvm" -> R.drawable.console_logo_color_scummvm
        "windows" -> R.drawable.console_logo_color_windows
        "xbox" -> R.drawable.console_logo_color_xbox
        "xbox360" -> R.drawable.console_logo_color_xbox360
        else -> null
    }

    @DrawableRes
    fun whiteLogoRes(consoleId: String?): Int? = when (normalizeConsoleId(consoleId)) {
        "nes" -> R.drawable.console_logo_nes
        "snes" -> R.drawable.console_logo_snes
        "n64" -> R.drawable.console_logo_n64
        "gc" -> R.drawable.console_logo_gc
        "wii" -> R.drawable.console_logo_wii
        "wiiu" -> R.drawable.console_logo_wiiu
        "switch" -> R.drawable.console_logo_switch
        "switch2" -> R.drawable.console_logo_switch2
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
        "xbox" -> R.drawable.console_logo_xbox
        "xbox360" -> R.drawable.console_logo_xbox360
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
        "switch2" -> R.drawable.console_badge_switch2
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
        "xbox" -> R.drawable.console_badge_xbox
        "xbox360" -> R.drawable.console_badge_xbox360
        else -> null
    }

    @DrawableRes
    fun folderArtRes(folderKey: String?): Int? = when (folderKey?.trim()?.lowercase()) {
        "folder_all" -> R.drawable.folder_art_all
        "folder_favourites" -> R.drawable.folder_art_favourites
        "folder_recent" -> R.drawable.folder_art_recent
        "folder_collection" -> R.drawable.folder_art_collection
        else -> null
    }

    @DrawableRes
    fun folderLogoRes(folderKey: String?): Int? = when (folderKey?.trim()?.lowercase()) {
        "folder_all" -> R.drawable.folder_logo_all
        "folder_favourites" -> R.drawable.folder_logo_favourites
        "folder_recent" -> R.drawable.folder_logo_recent
        else -> null
    }
}
