package com.kvn92.arcds.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import com.kvn92.arcds.R
import com.kvn92.arcds.data.model.ConsoleLogoVariant

/**
 * Maps all 55 built-in console IDs (including `romm_`-prefixed aliases) to bundled
 * studio hardware + controller photography (`Evan Amos — Vanamo Online Game Museum`, Wikimedia
 * Commons; Public Domain / CC0 / CC BY-SA, supplemented with existing arcade/handheld assets and
 * generated PC studio renders), official Colored & White vector-derived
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

    /**
     * Authentic colored console wordmarks whose lettering is predominantly white/silver ink
     * and therefore loses readability on bright Light theme canvases unless outlined thinly in black.
     */
    private val LIGHT_INK_COLORED_LOGO_IDS: Set<String> = setOf(
        "3ds",
        "dreamcast",
        "nds",
        "ngp",
        "ngpc",
        "ps2",
        "ps3",
        "psp",
        "psvita",
        "psx",
        "saturn",
        "wii",
        "wonderswan",
        "xbox360"
    )

    enum class LogoContrastOutline {
        NONE,
        THIN_BLACK,
        THIN_WHITE
    }

    data class ConsoleLogoRenderSpec(
        val effectiveVariant: ConsoleLogoVariant,
        val outline: LogoContrastOutline,
        val foregroundTintArgb: Int? = null,
        val applyDarkInkLift: Boolean = false,
        val colorFilter: ColorFilter? = null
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
     * pixels via [resolveLogoRenderSpec].
     */
    fun needsDarkInkContrastHalo(
        consoleId: String?,
        variant: ConsoleLogoVariant
    ): Boolean = false

    /**
     * Returns true when a bundled [ConsoleLogoVariant.COLORED] wordmark contains dark/black or
     * deep-navy strokes that risk disappearing on dark/OLED surfaces.
     */
    fun needsDarkInkPixelLift(
        consoleId: String?,
        variant: ConsoleLogoVariant
    ): Boolean = variant == ConsoleLogoVariant.COLORED &&
        coloredLogoRes(consoleId) != null &&
        normalizeConsoleId(consoleId) in DARK_INK_COLORED_LOGO_IDS

    /**
     * Returns true when a bundled [ConsoleLogoVariant.COLORED] wordmark contains predominantly
     * white/silver ink strokes that risk disappearing on light surfaces.
     */
    fun needsLightInkBlackOutline(
        consoleId: String?,
        variant: ConsoleLogoVariant
    ): Boolean = variant == ConsoleLogoVariant.COLORED &&
        coloredLogoRes(consoleId) != null &&
        normalizeConsoleId(consoleId) in LIGHT_INK_COLORED_LOGO_IDS

    /**
     * Resolves the effective console/folder logo treatment and smart contrast outline strictly from
     * the requested [variant] and active [themePack] (`AUTO` -> White on OLED, Colored on Dark,
     * Black on Light):
     * - High-contrast defaults (`White` on OLED/Dark, `Black` on Light, well-contrasted `Colored`)
     *   draw with NO outline (`LogoContrastOutline.NONE`).
     * - Low-contrast pairings receive a crisp thin perimeter contour:
     *   - `White` on Light -> true white fill + `THIN_BLACK` border.
     *   - White-ink `Colored` on Light -> `THIN_BLACK` border.
     *   - `Black` on OLED/Dark -> true stealth black fill (`#080A0F`) + `THIN_WHITE` border.
     *   - Dark-ink `Colored` on OLED/Dark -> `THIN_WHITE` border.
     *
     * Note: When an outline is drawn, [foregroundTintArgb] is baked inside the Coil transformation
     * and [colorFilter] is left `null` so Compose never tints over the contrast outline itself.
     */
    fun resolveLogoRenderSpec(
        variant: ConsoleLogoVariant,
        themePack: com.kvn92.arcds.data.model.ConsoleThemePack = com.kvn92.arcds.data.model.ConsoleThemePack.DARK,
        consoleId: String? = null,
        isFolderWordmark: Boolean = false,
        hasCustomLogo: Boolean = false,
        accent: Color = Color.White,
        onLightSurface: Boolean = themePack == com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT
    ): ConsoleLogoRenderSpec {
        val effective = variant.resolveForTheme(themePack)
        val normalizedId = normalizeConsoleId(consoleId)
        val stealthBlackArgb = 0xFF080A0F.toInt()
        val pureWhiteArgb = 0xFFFFFFFF.toInt()
        val lightSurfaceBlackArgb = 0xFF0B0F19.toInt()

        if (hasCustomLogo) {
            return when {
                effective == ConsoleLogoVariant.WHITE && onLightSurface -> ConsoleLogoRenderSpec(
                    effectiveVariant = effective,
                    outline = LogoContrastOutline.THIN_BLACK,
                    foregroundTintArgb = pureWhiteArgb,
                    colorFilter = null
                )
                effective == ConsoleLogoVariant.BLACK && !onLightSurface -> ConsoleLogoRenderSpec(
                    effectiveVariant = effective,
                    outline = LogoContrastOutline.THIN_WHITE,
                    foregroundTintArgb = stealthBlackArgb,
                    colorFilter = null
                )
                onLightSurface -> ConsoleLogoRenderSpec(
                    effectiveVariant = effective,
                    outline = LogoContrastOutline.THIN_BLACK,
                    colorFilter = null
                )
                else -> ConsoleLogoRenderSpec(
                    effectiveVariant = effective,
                    outline = LogoContrastOutline.THIN_WHITE,
                    colorFilter = null
                )
            }
        }

        if (onLightSurface) {
            return when (effective) {
                ConsoleLogoVariant.BLACK -> ConsoleLogoRenderSpec(
                    effectiveVariant = effective,
                    outline = LogoContrastOutline.NONE,
                    colorFilter = ColorFilter.tint(Color(lightSurfaceBlackArgb))
                )
                ConsoleLogoVariant.WHITE -> ConsoleLogoRenderSpec(
                    effectiveVariant = effective,
                    outline = LogoContrastOutline.THIN_BLACK,
                    foregroundTintArgb = pureWhiteArgb,
                    colorFilter = null
                )
                ConsoleLogoVariant.COLORED,
                ConsoleLogoVariant.AUTO -> when {
                    isFolderWordmark -> ConsoleLogoRenderSpec(
                        effectiveVariant = ConsoleLogoVariant.COLORED,
                        outline = LogoContrastOutline.THIN_BLACK,
                        foregroundTintArgb = accent.copy(alpha = 1f).let { c ->
                            android.graphics.Color.argb(
                                255,
                                (c.red * 255f).toInt().coerceIn(0, 255),
                                (c.green * 255f).toInt().coerceIn(0, 255),
                                (c.blue * 255f).toInt().coerceIn(0, 255)
                            )
                        },
                        colorFilter = null
                    )
                    else -> ConsoleLogoRenderSpec(
                        effectiveVariant = ConsoleLogoVariant.COLORED,
                        outline = LogoContrastOutline.THIN_BLACK,
                        foregroundTintArgb = null,
                        colorFilter = null
                    )
                }
            }
        }

        return when (effective) {
            ConsoleLogoVariant.WHITE -> ConsoleLogoRenderSpec(
                effectiveVariant = effective,
                outline = LogoContrastOutline.NONE,
                colorFilter = ColorFilter.tint(Color.White)
            )
            ConsoleLogoVariant.BLACK -> ConsoleLogoRenderSpec(
                effectiveVariant = effective,
                outline = LogoContrastOutline.THIN_WHITE,
                foregroundTintArgb = stealthBlackArgb,
                colorFilter = null
            )
            ConsoleLogoVariant.COLORED,
            ConsoleLogoVariant.AUTO -> when {
                isFolderWordmark -> ConsoleLogoRenderSpec(
                    effectiveVariant = ConsoleLogoVariant.COLORED,
                    outline = LogoContrastOutline.THIN_WHITE,
                    foregroundTintArgb = accent.copy(alpha = 1f).let { c ->
                        android.graphics.Color.argb(
                            255,
                            (c.red * 255f).toInt().coerceIn(0, 255),
                            (c.green * 255f).toInt().coerceIn(0, 255),
                            (c.blue * 255f).toInt().coerceIn(0, 255)
                        )
                    },
                    colorFilter = null
                )
                else -> ConsoleLogoRenderSpec(
                    effectiveVariant = ConsoleLogoVariant.COLORED,
                    outline = LogoContrastOutline.THIN_WHITE,
                    foregroundTintArgb = null,
                    applyDarkInkLift = false,
                    colorFilter = null
                )
            }
        }
    }

    /**
     * Resolves the Compose [ColorFilter] for the active [ConsoleLogoVariant], delegating directly
     * to [resolveLogoRenderSpec] so outline-backed logos never get over-tinted by Compose.
     */
    fun resolveLogoColorFilter(
        variant: ConsoleLogoVariant,
        isFolderWordmark: Boolean,
        hasCustomLogo: Boolean,
        accent: Color,
        consoleId: String? = null,
        onLightSurface: Boolean = false,
        themePack: com.kvn92.arcds.data.model.ConsoleThemePack =
            if (onLightSurface) com.kvn92.arcds.data.model.ConsoleThemePack.LIGHT
            else com.kvn92.arcds.data.model.ConsoleThemePack.DARK
    ): ColorFilter? = resolveLogoRenderSpec(
        variant = variant,
        themePack = themePack,
        consoleId = consoleId,
        isFolderWordmark = isFolderWordmark,
        hasCustomLogo = hasCustomLogo,
        accent = accent,
        onLightSurface = onLightSurface
    ).colorFilter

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
        variant: ConsoleLogoVariant = ConsoleLogoVariant.AUTO,
        themePack: com.kvn92.arcds.data.model.ConsoleThemePack = com.kvn92.arcds.data.model.ConsoleThemePack.DARK
    ): Int? = when (variant.resolveForTheme(themePack)) {
        ConsoleLogoVariant.COLORED,
        ConsoleLogoVariant.AUTO -> coloredLogoRes(consoleId) ?: whiteLogoRes(consoleId)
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
