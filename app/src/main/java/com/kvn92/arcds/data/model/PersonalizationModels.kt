package com.kvn92.arcds.data.model

import com.kvn92.arcds.core.input.ControllerCommand

/**
 * Built-in console visual theme packs applied strictly inside `ui/theme/`.
 */
enum class ConsoleThemePack(val displayName: String, val tagline: String) {
    OLED("OLED", "True #000000 pitch-black canvas for OLED contrast & battery"),
    DARK("Dark", "Matte obsidian-slate glass with soft console-accent ambience"),
    LIGHT("Light", "Warm satin alabaster daylight canvas with crisp dark-slate ink");

    companion object {
        fun fromStored(raw: String?): ConsoleThemePack = when (raw?.trim()?.uppercase()) {
            "OLED", "OLED_PITCH_BLACK" -> OLED
            "LIGHT" -> LIGHT
            "DARK", "OBSIDIAN_GLASS", "XMB_SILK_WAVE", "HANDHELD_MINIMAL", "RETRO_CRT_GLOW" -> DARK
            else -> DARK
        }
    }
}

/**
 * Procedural UI sound packs synthesized at runtime inside `ui/audio/`.
 */
enum class UiSoundPack(val displayName: String, val description: String) {
    OBSIDIAN_TACTILE("Obsidian Tactile", "Crisp, modern console micro-clicks"),
    GLASS_CHIME("Glass Chime", "Soft airy harmonics inspired by glass OS menus"),
    RETRO_CLICK("Retro Click", "Snappy 16-bit style arcade ticks"),
    SWITCH_SNAP("Handheld Snap", "Crisp woody tactile snap inspired by handheld consoles"),
    XMB_CRYSTAL("Crystal Harp", "Silky crystal click and major-9th harp chimes"),
    DREAM_CHIME("Dream Chime", "Warm late-90s marimba and swirl harmonics"),
    ARCADE_CHIP("8-Bit Chip", "Punchy classic pulse-wave arcade blips"),
    MECHANICAL_SWITCH("Mechanical Key", "Damped tactile mechanical switch clicks"),
    MUTED("Mute", "Disable all UI navigation sounds")
}

/**
 * Console button glyph visual style applied globally via `LocalButtonGlyphStyle`.
 */
enum class ButtonGlyphStyle(val displayName: String, val tagline: String) {
    AYN("AYN", "AYN handheld A/B/X/Y, LB/RB, LT/RT"),
    NINTENDO("Nintendo", "Nintendo A/B/X/Y colors, L/R, ZL/ZR, +/-"),
    PLAYSTATION("PlayStation", "PlayStation ✕ ○ □ △, L1/R1, L2/R2, OPT"),
    XBOX("Xbox", "Xbox A/B/X/Y colors, LB/RB, LT/RT, MENU"),
    DREAMCAST("Sega Dreamcast", "Dreamcast A/B/X/Y colors, L/R, START")
}

/**
 * Unified Controller Layout preset combining button glyph icons with physical A/B & X/Y face-button mapping.
 */
enum class ControllerLayoutPreset(
    val displayName: String,
    val description: String,
    val glyphStyle: ButtonGlyphStyle,
    val swapFaceButtons: Boolean
) {
    AYN_HANDHELD(
        displayName = "AYN / Handheld",
        description = "Handheld A-Right Confirm & B-Down Back with AYN LB/RB/LT/RT glyphs",
        glyphStyle = ButtonGlyphStyle.AYN,
        swapFaceButtons = false
    ),
    NINTENDO(
        displayName = "Nintendo",
        description = "Nintendo A-Right Confirm & B-Down Back with colored Nintendo L/R & ZL/ZR glyphs",
        glyphStyle = ButtonGlyphStyle.NINTENDO,
        swapFaceButtons = false
    ),
    XBOX(
        displayName = "Xbox",
        description = "Xbox A-Down Confirm & B-Right Back with colored Xbox LB/RB/LT/RT glyphs",
        glyphStyle = ButtonGlyphStyle.XBOX,
        swapFaceButtons = true
    ),
    PLAYSTATION(
        displayName = "PlayStation",
        description = "PlayStation Cross-Down Confirm & Circle-Right Back with L1/R1 & L2/R2 glyphs",
        glyphStyle = ButtonGlyphStyle.PLAYSTATION,
        swapFaceButtons = true
    ),
    XBOX_ICONS_HANDHELD_AB(
        displayName = "Xbox Icons (A-Right)",
        description = "Xbox button glyphs paired with handheld A-Right Confirm & B-Down Back",
        glyphStyle = ButtonGlyphStyle.XBOX,
        swapFaceButtons = false
    ),
    DREAMCAST(
        displayName = "Sega Dreamcast",
        description = "Dreamcast A-Down Confirm & B-Right Back with classic Sega glyphs",
        glyphStyle = ButtonGlyphStyle.DREAMCAST,
        swapFaceButtons = true
    );

    val label: String get() = displayName
    val shortLabel: String get() = displayName
    val subtitle: String get() = description

    companion object {
        fun resolve(glyphStyle: ButtonGlyphStyle, swapFaceButtons: Boolean): ControllerLayoutPreset =
            entries.firstOrNull {
                it.glyphStyle == glyphStyle && it.swapFaceButtons == swapFaceButtons
            } ?: when (glyphStyle) {
                ButtonGlyphStyle.AYN -> AYN_HANDHELD
                ButtonGlyphStyle.NINTENDO -> NINTENDO
                ButtonGlyphStyle.PLAYSTATION -> PLAYSTATION
                ButtonGlyphStyle.XBOX -> if (swapFaceButtons) XBOX else XBOX_ICONS_HANDHELD_AB
                ButtonGlyphStyle.DREAMCAST -> DREAMCAST
            }
    }
}

/**
 * Paired motion preference for every procedural background style.
 */
enum class BackgroundMotionMode(val displayName: String, val description: String) {
    ANIMATED("Animated", "Smooth frame-paced living motion that rests automatically when idle"),
    STATIC("Static", "Crisp 0-FPS frozen keyframe composition of your selected background");

    companion object {
        fun fromStored(raw: String?): BackgroundMotionMode = when (raw?.trim()?.uppercase()) {
            "STATIC" -> STATIC
            else -> ANIMATED
        }
    }
}

/**
 * Independent procedural background layer selectable under Settings -> Appearance.
 * Every visual style renders in both Animated and 0-FPS Static compositions tuned to OLED, Dark, and Light.
 */
enum class AnimatedBackgroundStyle(val displayName: String, val description: String) {
    DUAL_SPOTLIGHTS("Dual Spotlights", "Two dim console-colored pools of light drifting slowly across the canvas"),
    OBSIDIAN_MIST("Soft Mist", "Calm slow-breathing console mist adapted to your active theme"),
    OFF("Plain Canvas", "Clean theme canvas with zero procedural pattern"),
    SILK_WAVES("Silk Waves", "Flowing PS3/PSP XMB-style luminous ribbons"),
    AMBIENT_ORBS("Ambient Orbs", "Slow drifting PS5-style soft glowing light blobs"),
    STARFIELD_BOKEH("Starfield & Bokeh", "Gentle parallax stars and floating dust sparks"),
    AURORA_CURTAINS("Aurora Curtains", "Soft sweeping northern-lights waves across the sky"),
    HORIZON_GRID("Retro Horizon Grid", "Slow-scrolling perspective neon synthwave grid"),
    FLOATING_GEOMETRY("Floating Geometry", "Subtle translucent rings, diamonds, and squares drifting in depth"),
    FLOATING_CONTROLLERS("Floating Controllers", "Detailed vector PlayStation, Xbox, Nintendo, and Sega controllers drifting in depth"),
    CIRCUIT_PULSE("Circuit Pulse", "Faint motherboard trace lines with soft glowing light pulses"),
    GENTLE_EMBERS("Gentle Embers", "Soft slow-falling light streaks and rising embers"),
    MONOLITH_TOWERS("Monolith Towers", "PS2-inspired translucent 3D glass pillars breathing gently in depth"),
    LIQUID_MESH("Liquid Mesh", "Silky multi-hue organic plasma ribbons and smooth gradient swells"),
    SONIC_RIPPLE_RINGS("Sonic Ripple Rings", "Concentric harmonic pulse rings expanding softly across the stage"),
    PRISM_CUBES("Prism Cubes", "GameCube-inspired slow-tumbling translucent 3D wireframe & glass cubes"),
    RETRO_PIXEL_CASCADE("Retro Pixel Cascade", "Subtle 8-bit/16-bit drifting pixel tiles and arcade glints"),
    TOPOGRAPHIC_CONTOURS("Topographic Contours", "Sleek handheld cyber-deck shifting elevation contour lines");

    companion object {
        fun fromStored(raw: String?): AnimatedBackgroundStyle {
            val normalized = raw?.trim()?.uppercase()
            if (normalized.isNullOrEmpty() || normalized == "THEME_DEFAULT") return DUAL_SPOTLIGHTS
            return entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) } ?: DUAL_SPOTLIGHTS
        }
    }
}

/**
 * Console brand logo color treatment selectable under Settings -> Appearance.
 */
enum class ConsoleLogoVariant(val displayName: String, val description: String) {
    AUTO("Auto (Match Theme)", "White on OLED, Colored on Dark, and Black on Light"),
    COLORED("Colored", "Authentic multi-color official console brand logos"),
    WHITE("White", "Clean monochrome white wordmarks for high OLED contrast"),
    BLACK("Black", "Matte-black stealth wordmarks backed by smart contrast outlines");

    val label: String get() = displayName
    val subtitle: String get() = description

    fun resolveForTheme(themePack: ConsoleThemePack): ConsoleLogoVariant = when (this) {
        AUTO -> when (themePack) {
            ConsoleThemePack.OLED -> WHITE
            ConsoleThemePack.DARK -> COLORED
            ConsoleThemePack.LIGHT -> BLACK
        }
        else -> this
    }

    companion object {
        fun fromStored(raw: String?): ConsoleLogoVariant {
            val normalized = raw?.trim()?.uppercase()
            if (normalized.isNullOrEmpty()) return AUTO
            return entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) } ?: AUTO
        }
    }
}

/**
 * Authentication mode for RomM server connections.
 */
enum class RommAuthMode(val label: String) {
    ACCOUNT("Account"),
    API_TOKEN("API Token")
}

/**
 * Visibility and idle reveal timing for the standalone bottom controller glyphs.
 */
enum class FloatingPromptMode(
    val label: String,
    val subtitle: String,
    val idleDelayMs: Long?,
    val enabled: Boolean
) {
    AUTO_HIDE("Auto-Hide", "Appears after idle pause, hides while navigating", 800L, true),
    ALWAYS_ON("Always On", "Keeps bottom button prompts visible at all times", 0L, true),
    OFF("Off", "Hides bottom-corner controller button prompts", null, false);

    companion object {
        fun fromStored(name: String?, legacyEnabled: Boolean? = null): FloatingPromptMode {
            if (!name.isNullOrBlank()) {
                val normalized = name.trim().uppercase()
                when (normalized) {
                    "AUTO_HIDE", "IDLE_500MS", "IDLE_800MS", "IDLE_1000MS" -> return AUTO_HIDE
                    "ALWAYS_ON" -> return ALWAYS_ON
                    "OFF" -> return OFF
                }
            }
            return if (legacyEnabled == false) OFF else AUTO_HIDE
        }
    }
}

/**
 * Enforces the fixed left-to-right bottom controller glyph order across every screen:
 * - Far bottom-left:  LT/RT, LB/RB, Select, L3
 * - Far bottom-right: Start, R3, Y, X, B, A
 * Unused buttons are omitted while preserving exact canonical order and one-word labels.
 */
object FloatingPromptOrder {
    val LEFT_SLOTS: List<String> = listOf("LT/RT", "LB/RB", "SELECT", "L3")
    val RIGHT_SLOTS: List<String> = listOf("START", "R3", "Y", "X", "B", "A")

    fun orderPrompts(
        actionsByButton: Map<String, String>
    ): Pair<List<Pair<String, String>>, List<Pair<String, String>>> {
        val normalized = actionsByButton.entries.associate { (k, v) ->
            k.trim().uppercase() to v.trim()
        }
        val left = LEFT_SLOTS.mapNotNull { slot ->
            normalized[slot]?.takeIf { it.isNotBlank() }?.let { slot to it }
        }
        val right = RIGHT_SLOTS.mapNotNull { slot ->
            normalized[slot]?.takeIf { it.isNotBlank() }?.let { slot to it }
        }
        return left to right
    }

    fun commandForSlot(slot: String): ControllerCommand? = when (slot.trim().uppercase()) {
        "A" -> ControllerCommand.CONFIRM
        "B" -> ControllerCommand.BACK
        "X" -> ControllerCommand.ACTION_X
        "Y" -> ControllerCommand.ACTION_Y
        "LB/RB" -> ControllerCommand.NEXT_HUB
        "LT/RT" -> ControllerCommand.TRIGGER_R2
        "SELECT" -> ControllerCommand.SELECT
        "L3" -> ControllerCommand.LEFT_STICK_CLICK
        "R3" -> ControllerCommand.RIGHT_STICK_CLICK
        "START" -> ControllerCommand.TOGGLE_QUICK_PANEL
        else -> null
    }
}

/**
 * Density presets controlling grid columns and Home shelf card sizing.
 */
enum class LayoutDensityPreset(
    val displayName: String,
    val compactGridColumns: Int,
    val wideGridColumns: Int,
    val cardArtHeightDp: Int,
    val homeCardWidthDp: Int
) {
    COZY("Cozy", 2, 3, 136, 152),
    BALANCED("Balanced", 3, 4, 118, 134),
    COMPACT("Compact", 4, 5, 98, 114)
}

/**
 * Slots for user-picked local artwork stored persistently in `ArtworkDiskCache`.
 */
enum class LocalArtSlot(
    val keyPrefix: String,
    val label: String,
    val esdeMediaType: String
) {
    BOX_ART("custom_box", "Box Art", "covers"),
    HERO_ART("custom_hero", "Hero Banner", "fanart"),
    CLEAR_LOGO("custom_logo", "Clear Logo", "marquees")
}

/**
 * Mode selector for the bulk artwork scraper queue.
 */
enum class ScrapeQueueMode(val displayName: String) {
    MISSING_ONLY("Missing only"),
    REFRESH_ALL("Refresh all")
}

/**
 * Live progress state emitted by `LayeredArtworkScraper`'s cancellable bulk queue.
 */
data class BulkScrapeQueueState(
    val isRunning: Boolean = false,
    val mode: ScrapeQueueMode = ScrapeQueueMode.MISSING_ONLY,
    val total: Int = 0,
    val completed: Int = 0,
    val updated: Int = 0,
    val skippedCustom: Int = 0,
    val failed: Int = 0,
    val currentTitle: String = "",
    val statusMessage: String = "Idle",
    val wasCancelled: Boolean = false
) {
    val progressFraction: Float
        get() = if (total <= 0) 0f else (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

/**
 * User-registered emulator save folder tree included in ZIP snapshots.
 */
data class SaveFolderEntry(
    val id: String,
    val label: String,
    val treeUri: String,
    val consoleId: String? = null
)

/**
 * Summary returned after exporting or restoring a SAF save snapshot ZIP.
 */
data class SaveSnapshotSummary(
    val foldersIncluded: Int,
    val filesProcessed: Int,
    val totalBytes: Long,
    val includedBackupJson: Boolean
)

/**
 * Computed sizing metrics ensuring the Apps hub displays a full 5x3 grid with zero cut-off rows.
 */
data class AppsGridMetrics(
    val columns: Int,
    val visibleRows: Int,
    val tileHeightDp: Float,
    val iconBoxDp: Float,
    val iconDp: Float
)

/**
 * Pure Kotlin layout calculator for the Apps 5x4 scaling grid (testable on JVM).
 */
object AppsGridLayoutMath {
    const val COLUMNS = 5
    const val VISIBLE_ROWS = 4
    const val ITEMS_PER_PAGE = COLUMNS * VISIBLE_ROWS

    fun pageForIndex(index: Int): Int =
        (index.coerceAtLeast(0)) / ITEMS_PER_PAGE

    fun pageStartIndex(page: Int): Int =
        page.coerceAtLeast(0) * ITEMS_PER_PAGE

    fun pageCount(totalItems: Int): Int =
        if (totalItems <= 0) 1 else (totalItems + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE

    fun computeMetrics(
        viewportHeightDp: Float,
        spacingDp: Float = 8f,
        innerPaddingDp: Float = 4f
    ): AppsGridMetrics {
        val rawTileHeight =
            (viewportHeightDp - innerPaddingDp * 2f - spacingDp * (VISIBLE_ROWS - 1)) / VISIBLE_ROWS
        val tileHeightDp = rawTileHeight.coerceAtLeast(50f)
        val iconBoxDp = (tileHeightDp * 0.48f).coerceIn(26f, 56f)
        val iconDp = iconBoxDp * 0.86f
        return AppsGridMetrics(
            columns = COLUMNS,
            visibleRows = VISIBLE_ROWS,
            tileHeightDp = tileHeightDp,
            iconBoxDp = iconBoxDp,
            iconDp = iconDp
        )
    }
}

/**
 * Computed sizing metrics ensuring the Games detail view displays a full 5x4 grid with zero cut-off rows.
 */
data class GamesGridMetrics(
    val columns: Int,
    val visibleRows: Int,
    val tileHeightDp: Float,
    val footerHeightDp: Float,
    val artHeightDp: Float
)

/**
 * Pure Kotlin layout calculator for the streamlined Games 4x3 paged scaling grid (testable on JVM).
 */
object GamesGridLayoutMath {
    const val COLUMNS = 4
    const val VISIBLE_ROWS = 3
    const val ITEMS_PER_PAGE = COLUMNS * VISIBLE_ROWS

    fun pageForIndex(index: Int): Int =
        (index.coerceAtLeast(0)) / ITEMS_PER_PAGE

    fun pageStartIndex(page: Int): Int =
        page.coerceAtLeast(0) * ITEMS_PER_PAGE

    fun pageCount(totalItems: Int): Int =
        if (totalItems <= 0) 1 else (totalItems + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE

    fun computeMetrics(
        viewportHeightDp: Float,
        spacingDp: Float = 8f,
        innerPaddingDp: Float = 6f,
        footerHeightDp: Float = 38f
    ): GamesGridMetrics {
        val rawTileHeight =
            (viewportHeightDp - innerPaddingDp * 2f - spacingDp * (VISIBLE_ROWS - 1)) / VISIBLE_ROWS
        val tileHeightDp = rawTileHeight.coerceAtLeast(56f)
        val safeFooter = footerHeightDp.coerceAtMost(tileHeightDp * 0.42f)
        val artHeightDp = (tileHeightDp - safeFooter).coerceAtLeast(36f)
        return GamesGridMetrics(
            columns = COLUMNS,
            visibleRows = VISIBLE_ROWS,
            tileHeightDp = tileHeightDp,
            footerHeightDp = safeFooter,
            artHeightDp = artHeightDp
        )
    }
}

/**
 * Top-level navigable sections on the Library landing view.
 */
enum class LibraryLandingSection {
    CONTINUE_PLAYING,
    COLLECTIONS,
    CONSOLE_DECKS
}

/**
 * Two-tab structure for right-hand contextual slide-in drawers (`LB` / `RB`).
 */
enum class ActionDrawerTab(val label: String) {
    QUICK("Quick"),
    DETAILS("Details")
}

/**
 * Editable text fields opened from the Game Drawer Details tab.
 */
enum class GameTextEditField(val title: String) {
    DISPLAY_TITLE("Edit Display Title"),
    RA_GAME_ID("RetroAchievements Game ID"),
    NOTES("Game Scratchpad Notes")
}

/**
 * Transient launch ignition state shown for ~340ms before firing an emulator intent.
 */
data class LaunchIgnitionState(
    val title: String,
    val subtitle: String,
    val consoleId: String? = null,
    val artUrl: String? = null,
    val clearLogoUrl: String? = null,
    val startedAtMs: Long = 0L
)

/**
 * Sizing metrics ensuring the Library Console Decks view displays a crisp 4x2 grid with zero cut-off rows.
 */
data class ConsoleDecksGridMetrics(
    val columns: Int,
    val visibleRows: Int,
    val tileHeightDp: Float,
    val stageHeightDp: Float,
    val footerHeightDp: Float
)

/**
 * Pure Kotlin layout calculator for the paged 4x2 Console Decks grid (testable on JVM).
 */
object ConsoleDecksLayoutMath {
    const val COLUMNS = 4
    const val VISIBLE_ROWS = 2
    const val ITEMS_PER_PAGE = COLUMNS * VISIBLE_ROWS

    fun pageForIndex(index: Int): Int =
        (index.coerceAtLeast(0)) / ITEMS_PER_PAGE

    fun pageStartIndex(page: Int): Int =
        page.coerceAtLeast(0) * ITEMS_PER_PAGE

    fun pageCount(totalItems: Int): Int =
        if (totalItems <= 0) 1 else (totalItems + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE

    fun computeMetrics(
        viewportHeightDp: Float,
        spacingDp: Float = 8f,
        innerPaddingDp: Float = 4f,
        footerHeightDp: Float = 38f
    ): ConsoleDecksGridMetrics {
        val rawTileHeight =
            (viewportHeightDp - innerPaddingDp * 2f - spacingDp * (VISIBLE_ROWS - 1)) / VISIBLE_ROWS
        val tileHeightDp = rawTileHeight.coerceAtLeast(76f)
        val safeFooter = footerHeightDp.coerceAtMost(tileHeightDp * 0.38f)
        val stageHeightDp = (tileHeightDp - safeFooter).coerceAtLeast(42f)
        return ConsoleDecksGridMetrics(
            columns = COLUMNS,
            visibleRows = VISIBLE_ROWS,
            tileHeightDp = tileHeightDp,
            stageHeightDp = stageHeightDp,
            footerHeightDp = safeFooter
        )
    }
}

/**
 * Hardware form-factor silhouettes rendered as etched line-art emblems on Console Decks
 * and media fallback faces.
 */
enum class ConsoleHardwareSilhouette {
    FRONT_LOADER_DECK,
    TOP_SLOT_CART_DECK,
    SWEPT_ANALOG_DECK,
    COMPACT_CUBE_DECK,
    TOP_LID_DISC_DECK,
    MONOLITH_SLOT_DECK,
    HYBRID_TABLET_DOCK,
    VERTICAL_POCKET_HANDHELD,
    HORIZONTAL_POCKET_HANDHELD,
    DUAL_SCREEN_CLAMSHELL,
    OVAL_WIDESCREEN_PORTABLE,
    ARCADE_CABINET,
    RETRO_HOME_COMPUTER,
    STEREO_VISOR,
    LIBRARY_VAULT,
    CHRONO_DIAL,
    FAVOURITE_CREST,
    COLLECTION_BINDER;

    companion object {
        fun forConsoleId(consoleId: String?): ConsoleHardwareSilhouette {
            val id = consoleId?.trim()?.lowercase()?.removePrefix("romm_").orEmpty()
            return when (id) {
                "nes", "fds", "atari7800", "sg1000" -> FRONT_LOADER_DECK
                "snes", "genesis", "sms", "sega32x", "pcengine", "neogeo",
                "atari5200", "atarijaguar", "colecovision", "intellivision" -> TOP_SLOT_CART_DECK
                "n64", "atari2600" -> SWEPT_ANALOG_DECK
                "gc" -> COMPACT_CUBE_DECK
                "psx", "saturn", "dreamcast", "segacd", "pcenginecd", "neogeocd", "3do" -> TOP_LID_DISC_DECK
                "ps2", "ps3", "wii", "xbox", "xbox360" -> MONOLITH_SLOT_DECK
                "switch", "switch2", "wiiu" -> HYBRID_TABLET_DOCK
                "gb", "gbc", "pokemini", "pico8" -> VERTICAL_POCKET_HANDHELD
                "gba", "gamegear", "ngp", "ngpc", "wonderswan", "wonderswancolor", "atarilynx" -> HORIZONTAL_POCKET_HANDHELD
                "nds", "3ds" -> DUAL_SCREEN_CLAMSHELL
                "psp", "psvita" -> OVAL_WIDESCREEN_PORTABLE
                "arcade" -> ARCADE_CABINET
                "msx", "c64", "amiga", "dos", "scummvm", "windows" -> RETRO_HOME_COMPUTER
                "virtualboy" -> STEREO_VISOR
                else -> if (id.contains("cd") || id.contains("disc")) TOP_LID_DISC_DECK else TOP_SLOT_CART_DECK
            }
        }
    }
}

/**
 * Physical media shape used for refined game cases and unscraped artwork fallbacks.
 */
enum class ConsoleMediaFormat {
    CARTRIDGE,
    OPTICAL_DISC,
    GAME_CARD,
    ARCADE_OR_DISK;

    companion object {
        fun forConsoleId(consoleId: String?): ConsoleMediaFormat {
            val id = consoleId?.trim()?.lowercase()?.removePrefix("romm_").orEmpty()
            return when (id) {
                "psx", "ps2", "ps3", "psp", "gc", "wii", "wiiu",
                "xbox", "xbox360",
                "saturn", "dreamcast", "segacd", "pcenginecd", "neogeocd", "3do" -> OPTICAL_DISC
                "nds", "3ds", "switch", "switch2", "psvita", "pcengine" -> GAME_CARD
                "arcade", "fds", "msx", "c64", "amiga", "pico8", "dos", "scummvm", "windows" -> ARCADE_OR_DISK
                else -> if (id.contains("cd") || id.contains("disc")) OPTICAL_DISC else CARTRIDGE
            }
        }
    }
}

val CREATE_COLLECTION_PRESETS: List<String> = listOf(
    "Favorites+",
    "RPGs",
    "Co-Op",
    "Arcade Classics",
    "Handheld Picks",
    "Weekend"
)

/**
 * Shared deterministic row definitions for the right-hand Game and App drawers so
 * ViewModel controller navigation and Compose rendering can never drift apart.
 */
sealed interface GameQuickDrawerRow {
    data object Play : GameQuickDrawerRow
    data object CloseRunningEmulator : GameQuickDrawerRow
    data object ChooseDisc : GameQuickDrawerRow
    data object Favorite : GameQuickDrawerRow
    data object PlayStatus : GameQuickDrawerRow
    data object Emulator : GameQuickDrawerRow
    data object RetroArchCore : GameQuickDrawerRow
    data class Collection(val collectionId: String) : GameQuickDrawerRow
    data object NewCollection : GameQuickDrawerRow
    data object SurpriseMe : GameQuickDrawerRow
}

fun buildGameQuickDrawerRows(
    discCount: Int,
    hasRetroArchCores: Boolean,
    collectionIds: List<String>,
    canCloseRunningEmulator: Boolean = false
): List<GameQuickDrawerRow> = buildList {
    add(GameQuickDrawerRow.Favorite)
    add(GameQuickDrawerRow.Play)
    if (canCloseRunningEmulator) add(GameQuickDrawerRow.CloseRunningEmulator)
    if (discCount > 1) add(GameQuickDrawerRow.ChooseDisc)
    add(GameQuickDrawerRow.PlayStatus)
    add(GameQuickDrawerRow.Emulator)
    if (hasRetroArchCores) add(GameQuickDrawerRow.RetroArchCore)
    collectionIds.forEach { add(GameQuickDrawerRow.Collection(it)) }
    add(GameQuickDrawerRow.NewCollection)
    add(GameQuickDrawerRow.SurpriseMe)
}

const val GAME_DETAILS_DRAWER_ROW_COUNT = 12

sealed interface AppQuickDrawerRow {
    data object LaunchSingle : AppQuickDrawerRow
    data object LaunchTop : AppQuickDrawerRow
    data object LaunchBottom : AppQuickDrawerRow
    data object AlwaysOpenOn : AppQuickDrawerRow
    data object Category : AppQuickDrawerRow
    data object PinApp : AppQuickDrawerRow
    data class Collection(val collectionId: String) : AppQuickDrawerRow
}

fun buildAppQuickDrawerRows(
    collectionIds: List<String>,
    hasDualScreen: Boolean = true
): List<AppQuickDrawerRow> = buildList {
    if (hasDualScreen) {
        add(AppQuickDrawerRow.LaunchTop)
        add(AppQuickDrawerRow.LaunchBottom)
        add(AppQuickDrawerRow.AlwaysOpenOn)
    } else {
        add(AppQuickDrawerRow.LaunchSingle)
    }
    add(AppQuickDrawerRow.Category)
    add(AppQuickDrawerRow.PinApp)
    collectionIds.forEach { add(AppQuickDrawerRow.Collection(it)) }
}

const val APP_DETAILS_DRAWER_ROW_COUNT = 2

fun appDetailsDrawerRowCount(hasDualScreen: Boolean): Int =
    if (hasDualScreen) APP_DETAILS_DRAWER_ROW_COUNT else 1
