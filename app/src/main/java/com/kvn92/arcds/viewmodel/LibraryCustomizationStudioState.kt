package com.kvn92.arcds.viewmodel

import com.kvn92.arcds.data.model.AccentColorSource
import com.kvn92.arcds.data.model.BackdropMotionMode
import com.kvn92.arcds.data.model.BadgeCornerPlacement
import com.kvn92.arcds.data.model.BadgeVisibilityMode
import com.kvn92.arcds.data.model.BoxArtAspectMode
import com.kvn92.arcds.data.model.BoxArtFitMode
import com.kvn92.arcds.data.model.CarouselAnimationStyle
import com.kvn92.arcds.data.model.CarouselBorderStyle
import com.kvn92.arcds.data.model.CarouselCardAspect
import com.kvn92.arcds.data.model.CarouselCardFinish
import com.kvn92.arcds.data.model.CarouselControlId
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.CarouselIdleEffect
import com.kvn92.arcds.data.model.CarouselOrientationMode
import com.kvn92.arcds.data.model.CarouselPositionIndicator
import com.kvn92.arcds.data.model.CarouselTiltDirection
import com.kvn92.arcds.data.model.ConsoleSortOrder
import com.kvn92.arcds.data.model.DualScreenCompanionMode
import com.kvn92.arcds.data.model.FocusBorderStyle
import com.kvn92.arcds.data.model.FolderTransitionStyle
import com.kvn92.arcds.data.model.GridScrollBehavior
import com.kvn92.arcds.data.model.LibraryFocusAnimation
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibraryScreenStarterPreset
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.ListRowDensity
import com.kvn92.arcds.data.model.ListRowStyle
import com.kvn92.arcds.data.model.LongTitleMode
import com.kvn92.arcds.data.model.MetadataHeaderStyle
import com.kvn92.arcds.data.model.MetadataPaneSide
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.data.model.MissingArtFallbackStyle
import com.kvn92.arcds.data.model.ScrollAnchorMode
import com.kvn92.arcds.data.model.SmartFoldersPlacement
import com.kvn92.arcds.data.model.TileArtSource
import com.kvn92.arcds.data.model.TileTapBehavior
import com.kvn92.arcds.data.model.TitleDisplayMode
import com.kvn92.arcds.data.model.TopHubBarMode
import com.kvn92.arcds.data.model.UnifiedLibraryLookBundle
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────────────────────
// LIBRARY CUSTOMIZATION HUB STATE (pure Kotlin)
// ─────────────────────────────────────────────────────────────────────────────

enum class LibraryCustomizationHubRow(val label: String) {
    PROFILE_SWITCHER("Active Profile"),
    CUSTOMIZE_CONSOLE_SCREEN("Customize Console Screen"),
    CUSTOMIZE_GAMES_SCREEN("Customize Games Screen"),
    UNIFIED_LOOK_BUNDLE("Unified Look Bundle"),
    RESET_ALL("Reset All Customizations")
}

data class LibraryCustomizationHubUiState(
    val isOpen: Boolean = false,
    val focusedRowIndex: Int = 1, // Land on Customize Console Screen by default
    val activeProfileSingleScreen: Boolean = true,
    val selectedBundle: UnifiedLibraryLookBundle = UnifiedLibraryLookBundle.ARCDS_CLASSIC,
    val useDemoDeck: Boolean = false,
    val previewConsoleIndex: Int = 0,
    val previewGameIndex: Int = 0,
    val showResetAllConfirm: Boolean = false,
    val statusBanner: String? = null
) {
    val focusedRow: LibraryCustomizationHubRow
        get() = LibraryCustomizationHubRow.entries[
            focusedRowIndex.coerceIn(0, LibraryCustomizationHubRow.entries.lastIndex)
        ]

    val previewScope: LibraryScreenScope
        get() = when (focusedRow) {
            LibraryCustomizationHubRow.CUSTOMIZE_GAMES_SCREEN -> LibraryScreenScope.GAMES_SCREEN
            else -> LibraryScreenScope.CONSOLE_SCREEN
        }
}

object LibraryCustomizationHubReducer {

    fun open(isCurrentlySingleScreen: Boolean): LibraryCustomizationHubUiState =
        LibraryCustomizationHubUiState(
            isOpen = true,
            focusedRowIndex = 1,
            activeProfileSingleScreen = isCurrentlySingleScreen
        )

    fun moveFocus(state: LibraryCustomizationHubUiState, delta: Int): LibraryCustomizationHubUiState {
        if (!state.isOpen) return state
        val count = LibraryCustomizationHubRow.entries.size
        val next = ((state.focusedRowIndex + delta) % count + count) % count
        return state.copy(focusedRowIndex = next, statusBanner = null)
    }

    fun adjustFocusedRow(state: LibraryCustomizationHubUiState, delta: Int): LibraryCustomizationHubUiState {
        if (!state.isOpen || delta == 0) return state
        return when (state.focusedRow) {
            LibraryCustomizationHubRow.PROFILE_SWITCHER ->
                state.copy(activeProfileSingleScreen = !state.activeProfileSingleScreen, statusBanner = null)
            LibraryCustomizationHubRow.UNIFIED_LOOK_BUNDLE -> {
                val all = UnifiedLibraryLookBundle.entries
                val nextIdx = ((state.selectedBundle.ordinal + delta) % all.size + all.size) % all.size
                state.copy(selectedBundle = all[nextIdx], statusBanner = null)
            }
            else -> state
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// UNIFIED 7-TAB SINGLE-COLUMN SCREEN STUDIO (Console Screen & Games Screen)
// ─────────────────────────────────────────────────────────────────────────────

enum class StudioTab(val shortLabel: String) {
    PRESETS("Presets"),
    LAYOUT("Layout"),
    ENGINE("Engine"),
    CARD("Card"),
    BACKDROP("Backdrop"),
    MOTION("Motion"),
    HUD("HUD")
}

enum class ScreenStudioRow(
    val tab: StudioTab,
    val label: String,
    val isAction: Boolean = false
) {
    // ── PRESETS ──────────────────────────────────────────────────────────────
    PROFILE_SELECTOR(StudioTab.PRESETS, "Display Profile"),
    CONSOLE_OVERRIDE_SCOPE(StudioTab.PRESETS, "Override Scope"),
    CLEAR_CONSOLE_OVERRIDE(StudioTab.PRESETS, "Clear Console Override", isAction = true),
    STARTER_PRESET(StudioTab.PRESETS, "Starter Preset"),
    CUSTOM_SLOT_1(StudioTab.PRESETS, "Custom Slot 1"),
    CUSTOM_SLOT_2(StudioTab.PRESETS, "Custom Slot 2"),
    CUSTOM_SLOT_3(StudioTab.PRESETS, "Custom Slot 3"),
    COPY_TO_OTHER_PROFILE(StudioTab.PRESETS, "Copy to Other Profile", isAction = true),
    COPY_FROM_OTHER_SCREEN(StudioTab.PRESETS, "Copy Style from Other Screen", isAction = true),
    SHARE_CODE_TOOL(StudioTab.PRESETS, "Share / Import Code", isAction = true),
    RESET_SCREEN_DEFAULTS(StudioTab.PRESETS, "Reset Screen to Default", isAction = true),

    // ── LAYOUT ───────────────────────────────────────────────────────────────
    VIEW_ENGINE(StudioTab.LAYOUT, "Layout Engine"),
    METADATA_PLACEMENT(StudioTab.LAYOUT, "Metadata Placement"),
    METADATA_PANE_SIDE(StudioTab.LAYOUT, "Metadata Pane Side"),
    METADATA_PANE_WIDTH(StudioTab.LAYOUT, "Metadata Pane Width"),
    METADATA_ART_HEIGHT(StudioTab.LAYOUT, "Art / Info Split"),
    OUTER_MARGIN(StudioTab.LAYOUT, "Outer Screen Margin"),
    CONSOLE_SORT_ORDER(StudioTab.LAYOUT, "Console Sort Order"),
    SMART_FOLDERS_PLACEMENT(StudioTab.LAYOUT, "Smart Folders"),
    TOP_HUB_BAR_MODE(StudioTab.LAYOUT, "Top Hub Bar"),
    DUAL_SCREEN_COMPANION_MODE(StudioTab.LAYOUT, "Screen 2 Companion Mode"),

    // ── ENGINE (3D Carousel OR Grid/List/Cover Strip) ───────────────────────
    CAROUSEL_ORIENTATION(StudioTab.ENGINE, "Carousel Orientation"),
    CAROUSEL_VISIBLE_CARDS(StudioTab.ENGINE, "Visible Cards"),
    CAROUSEL_HERO_SCALE(StudioTab.ENGINE, "Center Hero Size"),
    CAROUSEL_NEIGHBOR_SCALE(StudioTab.ENGINE, "Side Cards Size"),
    CAROUSEL_OVERLAP(StudioTab.ENGINE, "Card Overlap"),
    CAROUSEL_TILT_ANGLE(StudioTab.ENGINE, "3D Tilt Angle"),
    CAROUSEL_TILT_DIRECTION(StudioTab.ENGINE, "Tilt Direction"),
    CAROUSEL_CAMERA_PERSPECTIVE(StudioTab.ENGINE, "3D Perspective Lens"),
    CAROUSEL_CARD_ASPECT(StudioTab.ENGINE, "Carousel Card Shape"),
    CAROUSEL_SLAB_THICKNESS(StudioTab.ENGINE, "3D Slab Thickness"),
    CAROUSEL_STAGE_OFFSET(StudioTab.ENGINE, "Stage Offset"),
    CAROUSEL_REVERSE_SCROLL(StudioTab.ENGINE, "Reverse Scroll"),
    CAROUSEL_INFINITE_LOOP(StudioTab.ENGINE, "Infinite Loop"),
    CAROUSEL_FRICTION(StudioTab.ENGINE, "Scroll Friction"),

    GRID_COLUMNS(StudioTab.ENGINE, "Grid Columns"),
    CARD_SIZE_SCALE(StudioTab.ENGINE, "Card Size Scale"),
    ITEM_SPACING(StudioTab.ENGINE, "Tile Spacing"),
    BOX_ART_ASPECT(StudioTab.ENGINE, "Box Art Shape"),
    BOX_ART_FIT(StudioTab.ENGINE, "Art Fit Mode"),
    LIST_ROW_STYLE(StudioTab.ENGINE, "List Row Style"),
    LIST_ROW_DENSITY(StudioTab.ENGINE, "List Row Height"),
    SHOW_LIST_THUMBNAILS(StudioTab.ENGINE, "List Art Thumbnails"),
    GRID_SCROLL_BEHAVIOR(StudioTab.ENGINE, "Scroll Behavior"),
    SCROLL_ANCHOR_MODE(StudioTab.ENGINE, "Scroll Anchor"),
    WRAP_ROW_EDGES(StudioTab.ENGINE, "Wrap Around Edges"),

    // ── CARD ─────────────────────────────────────────────────────────────────
    CARD_FINISH(StudioTab.CARD, "Card Finish"),
    FOCUS_BORDER_STYLE(StudioTab.CARD, "Focus Border Style"),
    FOCUS_BORDER_SWEEP(StudioTab.CARD, "Animated Border Sweep"),
    BORDER_THICKNESS(StudioTab.CARD, "Border Thickness"),
    CORNER_RADIUS(StudioTab.CARD, "Corner Roundness"),
    FOCUS_ZOOM_SCALE(StudioTab.CARD, "Focus Zoom Scale"),
    DROP_SHADOW_DEPTH(StudioTab.CARD, "Drop Shadow Depth"),
    FOCUS_TILT_3D(StudioTab.CARD, "3D Focus Tilt"),
    PLATFORM_ACCENT_GLOW(StudioTab.CARD, "Platform Accent Glow"),
    ACCENT_COLOR_SOURCE(StudioTab.CARD, "Accent Color Source"),
    TILE_ART_SOURCE(StudioTab.CARD, "Tile Art Source"),
    CLEAR_LOGO_OVERLAY(StudioTab.CARD, "Clear Logo on Tiles"),
    MISSING_ART_FALLBACK(StudioTab.CARD, "Missing Art Fallback"),
    MONOCHROME_UNFOCUSED(StudioTab.CARD, "Monochrome Unfocused"),
    UNFOCUSED_DIM(StudioTab.CARD, "Unfocused Dimming"),
    CAROUSEL_PARALLAX(StudioTab.CARD, "3D Art Parallax"),
    CAROUSEL_REFLECTION(StudioTab.CARD, "Floor Reflection"),
    CAROUSEL_SPECULAR_SHEEN(StudioTab.CARD, "Specular Gloss Sheen"),
    CAROUSEL_OUTER_BLUR(StudioTab.CARD, "Outer Depth Blur"),
    CAROUSEL_ARTWORK_SCALE(StudioTab.CARD, "Artwork Scale"),

    // ── BACKDROP ─────────────────────────────────────────────────────────────
    DYNAMIC_BACKDROP(StudioTab.BACKDROP, "Dynamic Backdrop"),
    BACKDROP_MOTION(StudioTab.BACKDROP, "Backdrop Motion"),
    BACKDROP_DIM(StudioTab.BACKDROP, "Backdrop Dimming"),
    BACKDROP_BLUR(StudioTab.BACKDROP, "Backdrop Blur"),
    STAGE_VIGNETTE(StudioTab.BACKDROP, "Stage Vignette"),
    EDGE_FADE(StudioTab.BACKDROP, "Edge Fade"),
    IDLE_ART_CYCLE(StudioTab.BACKDROP, "Idle Screenshot Cycle"),

    // ── MOTION ───────────────────────────────────────────────────────────────
    FOCUS_ANIMATION(StudioTab.MOTION, "Focus Animation"),
    CAROUSEL_ANIMATION_STYLE(StudioTab.MOTION, "3D Wheel Physics"),
    CAROUSEL_IDLE_EFFECT(StudioTab.MOTION, "Hero Idle Effect"),
    ANIMATION_SPEED(StudioTab.MOTION, "Animation Speed"),
    FOLDER_TRANSITION(StudioTab.MOTION, "Folder Open Transition"),
    TILE_TAP_BEHAVIOR(StudioTab.MOTION, "Touch Tap Action"),

    // ── HUD & MODULES ────────────────────────────────────────────────────────
    SHOW_HEADER_BAR(StudioTab.HUD, "Header Bar"),
    SHOW_GAME_COUNT_BADGES(StudioTab.HUD, "Game Count Badges"),
    SHOW_POSITION_COUNTER(StudioTab.HUD, "Position Counter"),
    SHOW_CONTROLLER_HINTS(StudioTab.HUD, "Controller Hints"),
    SHOW_RECENTLY_PLAYED(StudioTab.HUD, "Recently Played Shelf"),
    SHOW_SORT_FILTER_CHIP(StudioTab.HUD, "Sort & Filter Chip"),
    SHOW_ALPHABET_RAIL(StudioTab.HUD, "A–Z Quick-Jump Rail"),
    TITLE_DISPLAY_MODE(StudioTab.HUD, "Tile Titles"),
    LONG_TITLE_MODE(StudioTab.HUD, "Long Title Behavior"),
    TITLE_FONT_SCALE(StudioTab.HUD, "Title Font Size"),
    BADGE_VISIBILITY(StudioTab.HUD, "Badge Visibility"),
    BADGE_CORNER(StudioTab.HUD, "Badge Corner"),
    SHOW_SYNOPSIS(StudioTab.HUD, "Game Synopsis"),
    METADATA_HEADER_STYLE(StudioTab.HUD, "Pane Title Style"),
    SHOW_PLAYTIME_RA_STATS(StudioTab.HUD, "Playtime & RA Stats"),
    SHOW_STATUS_ROMM_BADGES(StudioTab.HUD, "Status & RomM Badges"),
    SHOW_RATING_YEAR(StudioTab.HUD, "Rating & Year Pill"),
    SHOW_RA_PROGRESS(StudioTab.HUD, "RA Progress Badge"),
    SHOW_MULTI_DISC(StudioTab.HUD, "Multi-Disc Badge"),
    SHOW_EMULATOR_PILL(StudioTab.HUD, "Assigned Emulator Pill"),
    SHOW_CONSOLE_SPECS(StudioTab.HUD, "Console Specs & Year"),
    CAROUSEL_HERO_TITLE(StudioTab.HUD, "3D Stage Hero Title"),
    CAROUSEL_POSITION_INDICATOR(StudioTab.HUD, "3D Position Indicator")
}

data class UnifiedScreenStudioUiState(
    val isOpen: Boolean = false,
    val scope: LibraryScreenScope = LibraryScreenScope.CONSOLE_SCREEN,
    val activeProfileSingleScreen: Boolean = true,
    /** Optional consoleId when editing a Per-Console Override on Games Screen (`null` = Global profile). */
    val overrideConsoleId: String? = null,
    val availableOverrideConsoles: List<Pair<String, String>> = emptyList(),
    val activeTab: StudioTab = StudioTab.PRESETS,
    val focusedRowIndex: Int = 0,
    val draftSingleConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen,
    val draftDualConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.DefaultConsoleDualScreen,
    val savedSingleConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen,
    val savedDualConfig: LibraryScreenCustomizationConfig = LibraryScreenCustomizationConfig.DefaultConsoleDualScreen,
    val draftOverrides: Map<String, LibraryScreenCustomizationConfig> = emptyMap(),
    val savedOverrides: Map<String, LibraryScreenCustomizationConfig> = emptyMap(),
    val customSlots: List<LibraryScreenCustomizationConfig?> = listOf(null, null, null),
    val useDemoDeck: Boolean = false,
    val showModifiedOnly: Boolean = false,
    val isComparingSaved: Boolean = false,
    val isAutoSpinEnabled: Boolean = false,
    val previewIndex: Int = 0,
    val showDiscardConfirm: Boolean = false,
    val showShareCodeDialog: Boolean = false,
    val statusBanner: String? = null
) {
    val activeOverrideKey: String?
        get() = if (scope == LibraryScreenScope.GAMES_SCREEN && !overrideConsoleId.isNullOrBlank()) {
            "${if (activeProfileSingleScreen) "single" else "dual"}:${overrideConsoleId.trim().lowercase()}"
        } else null

    val hasActiveConsoleOverride: Boolean
        get() = activeOverrideKey != null && draftOverrides.containsKey(activeOverrideKey)

    val activeDraftConfig: LibraryScreenCustomizationConfig
        get() {
            val base = if (activeProfileSingleScreen) draftSingleConfig else draftDualConfig
            val key = activeOverrideKey
            return (if (key != null) draftOverrides[key] ?: base else base).sanitized()
        }

    val activeSavedConfig: LibraryScreenCustomizationConfig
        get() {
            val base = if (activeProfileSingleScreen) savedSingleConfig else savedDualConfig
            val key = activeOverrideKey
            return (if (key != null) savedOverrides[key] ?: base else base).sanitized()
        }

    val displayedPreviewConfig: LibraryScreenCustomizationConfig
        get() = if (isComparingSaved) activeSavedConfig else activeDraftConfig

    val defaultConfigForActiveProfile: LibraryScreenCustomizationConfig
        get() = LibraryScreenCustomizationConfig.defaultFor(scope, activeProfileSingleScreen)

    val hasUnsavedChanges: Boolean
        get() = draftSingleConfig.sanitized() != savedSingleConfig.sanitized() ||
            draftDualConfig.sanitized() != savedDualConfig.sanitized() ||
            draftOverrides != savedOverrides

    val visibleRows: List<ScreenStudioRow>
        get() = UnifiedScreenStudioReducer.rowsForTab(
            scope = scope,
            tab = activeTab,
            config = activeDraftConfig,
            defaultConfig = defaultConfigForActiveProfile,
            hasOverrideActive = hasActiveConsoleOverride,
            showModifiedOnly = showModifiedOnly
        )

    val focusedRow: ScreenStudioRow?
        get() = visibleRows.getOrNull(focusedRowIndex.coerceIn(0, (visibleRows.size - 1).coerceAtLeast(0)))
}

/**
 * Pure-Kotlin state reducer for [UnifiedScreenStudioUiState].
 * Handles tab navigation, dynamic row filtering (`CAROUSEL_3D` vs `GRID`/`LIST`/`COVER_STRIP`,
 * `CONSOLE_SCREEN` vs `GAMES_SCREEN`, `showModifiedOnly`), slider/stepper adjustments,
 * single-control reset, presets, custom slots, profile/screen copying, and overrides.
 */
object UnifiedScreenStudioReducer {

    fun open(
        scope: LibraryScreenScope,
        isSingleScreen: Boolean,
        savedSingle: LibraryScreenCustomizationConfig,
        savedDual: LibraryScreenCustomizationConfig,
        savedOverrides: Map<String, LibraryScreenCustomizationConfig>,
        customSlots: List<LibraryScreenCustomizationConfig?>,
        overrideConsoleId: String? = null,
        availableOverrideConsoles: List<Pair<String, String>> = emptyList()
    ): UnifiedScreenStudioUiState = UnifiedScreenStudioUiState(
        isOpen = true,
        scope = scope,
        activeProfileSingleScreen = isSingleScreen,
        overrideConsoleId = if (scope == LibraryScreenScope.GAMES_SCREEN) overrideConsoleId else null,
        availableOverrideConsoles = availableOverrideConsoles,
        activeTab = StudioTab.PRESETS,
        focusedRowIndex = 0,
        draftSingleConfig = savedSingle.sanitized(),
        draftDualConfig = savedDual.sanitized(),
        savedSingleConfig = savedSingle.sanitized(),
        savedDualConfig = savedDual.sanitized(),
        draftOverrides = savedOverrides,
        savedOverrides = savedOverrides,
        customSlots = List(3) { customSlots.getOrNull(it) }
    )

    fun rowsForTab(
        scope: LibraryScreenScope,
        tab: StudioTab,
        config: LibraryScreenCustomizationConfig,
        defaultConfig: LibraryScreenCustomizationConfig,
        hasOverrideActive: Boolean,
        showModifiedOnly: Boolean
    ): List<ScreenStudioRow> {
        val isCarousel = config.viewEngine == LibraryViewEngine.CAROUSEL_3D
        val isConsole = scope == LibraryScreenScope.CONSOLE_SCREEN

        val baseRows = when (tab) {
            StudioTab.PRESETS -> buildList {
                add(ScreenStudioRow.PROFILE_SELECTOR)
                if (!isConsole) {
                    add(ScreenStudioRow.CONSOLE_OVERRIDE_SCOPE)
                    if (hasOverrideActive) add(ScreenStudioRow.CLEAR_CONSOLE_OVERRIDE)
                }
                add(ScreenStudioRow.STARTER_PRESET)
                add(ScreenStudioRow.CUSTOM_SLOT_1)
                add(ScreenStudioRow.CUSTOM_SLOT_2)
                add(ScreenStudioRow.CUSTOM_SLOT_3)
                add(ScreenStudioRow.COPY_TO_OTHER_PROFILE)
                add(ScreenStudioRow.COPY_FROM_OTHER_SCREEN)
                add(ScreenStudioRow.SHARE_CODE_TOOL)
                add(ScreenStudioRow.RESET_SCREEN_DEFAULTS)
            }

            StudioTab.LAYOUT -> buildList {
                add(ScreenStudioRow.VIEW_ENGINE)
                add(ScreenStudioRow.METADATA_PLACEMENT)
                if (config.metadataPlacement == MetadataPlacement.SIDE_SPLIT) {
                    add(ScreenStudioRow.METADATA_PANE_SIDE)
                    add(ScreenStudioRow.METADATA_PANE_WIDTH)
                    if (!isConsole) add(ScreenStudioRow.METADATA_ART_HEIGHT)
                }
                if (!isCarousel) add(ScreenStudioRow.OUTER_MARGIN)
                if (isConsole) {
                    add(ScreenStudioRow.CONSOLE_SORT_ORDER)
                    add(ScreenStudioRow.SMART_FOLDERS_PLACEMENT)
                }
                add(ScreenStudioRow.TOP_HUB_BAR_MODE)
                add(ScreenStudioRow.DUAL_SCREEN_COMPANION_MODE)
            }

            StudioTab.ENGINE -> if (isCarousel) {
                listOf(
                    ScreenStudioRow.CAROUSEL_ORIENTATION,
                    ScreenStudioRow.CAROUSEL_VISIBLE_CARDS,
                    ScreenStudioRow.CAROUSEL_HERO_SCALE,
                    ScreenStudioRow.CAROUSEL_NEIGHBOR_SCALE,
                    ScreenStudioRow.CAROUSEL_OVERLAP,
                    ScreenStudioRow.CAROUSEL_TILT_ANGLE,
                    ScreenStudioRow.CAROUSEL_TILT_DIRECTION,
                    ScreenStudioRow.CAROUSEL_CAMERA_PERSPECTIVE,
                    ScreenStudioRow.CAROUSEL_CARD_ASPECT,
                    ScreenStudioRow.CAROUSEL_SLAB_THICKNESS,
                    ScreenStudioRow.CAROUSEL_STAGE_OFFSET,
                    ScreenStudioRow.CAROUSEL_REVERSE_SCROLL,
                    ScreenStudioRow.CAROUSEL_INFINITE_LOOP,
                    ScreenStudioRow.CAROUSEL_FRICTION
                )
            } else {
                buildList {
                    when (config.viewEngine) {
                        LibraryViewEngine.GRID -> {
                            add(ScreenStudioRow.GRID_COLUMNS)
                            add(ScreenStudioRow.ITEM_SPACING)
                            add(ScreenStudioRow.BOX_ART_ASPECT)
                            add(ScreenStudioRow.BOX_ART_FIT)
                            add(ScreenStudioRow.GRID_SCROLL_BEHAVIOR)
                            add(ScreenStudioRow.SCROLL_ANCHOR_MODE)
                            add(ScreenStudioRow.WRAP_ROW_EDGES)
                        }
                        LibraryViewEngine.LIST -> {
                            add(ScreenStudioRow.LIST_ROW_STYLE)
                            add(ScreenStudioRow.LIST_ROW_DENSITY)
                            add(ScreenStudioRow.SHOW_LIST_THUMBNAILS)
                            add(ScreenStudioRow.ITEM_SPACING)
                            add(ScreenStudioRow.SCROLL_ANCHOR_MODE)
                            add(ScreenStudioRow.WRAP_ROW_EDGES)
                        }
                        LibraryViewEngine.COVER_STRIP -> {
                            add(ScreenStudioRow.CARD_SIZE_SCALE)
                            add(ScreenStudioRow.ITEM_SPACING)
                            add(ScreenStudioRow.BOX_ART_ASPECT)
                            add(ScreenStudioRow.BOX_ART_FIT)
                            add(ScreenStudioRow.WRAP_ROW_EDGES)
                        }
                        LibraryViewEngine.CAROUSEL_3D -> Unit
                    }
                }
            }

            StudioTab.CARD -> buildList {
                add(ScreenStudioRow.CARD_FINISH)
                add(ScreenStudioRow.FOCUS_BORDER_STYLE)
                add(ScreenStudioRow.FOCUS_BORDER_SWEEP)
                add(ScreenStudioRow.BORDER_THICKNESS)
                add(ScreenStudioRow.CORNER_RADIUS)
                if (!isCarousel) {
                    add(ScreenStudioRow.FOCUS_ZOOM_SCALE)
                    add(ScreenStudioRow.DROP_SHADOW_DEPTH)
                    add(ScreenStudioRow.FOCUS_TILT_3D)
                }
                add(ScreenStudioRow.PLATFORM_ACCENT_GLOW)
                add(ScreenStudioRow.ACCENT_COLOR_SOURCE)
                if (!isConsole) {
                    add(ScreenStudioRow.TILE_ART_SOURCE)
                    add(ScreenStudioRow.CLEAR_LOGO_OVERLAY)
                    add(ScreenStudioRow.MISSING_ART_FALLBACK)
                }
                add(ScreenStudioRow.MONOCHROME_UNFOCUSED)
                add(ScreenStudioRow.UNFOCUSED_DIM)
                if (isCarousel) {
                    add(ScreenStudioRow.CAROUSEL_PARALLAX)
                    add(ScreenStudioRow.CAROUSEL_REFLECTION)
                    add(ScreenStudioRow.CAROUSEL_SPECULAR_SHEEN)
                    add(ScreenStudioRow.CAROUSEL_OUTER_BLUR)
                    add(ScreenStudioRow.CAROUSEL_ARTWORK_SCALE)
                }
            }

            StudioTab.BACKDROP -> buildList {
                add(ScreenStudioRow.DYNAMIC_BACKDROP)
                add(ScreenStudioRow.BACKDROP_MOTION)
                add(ScreenStudioRow.BACKDROP_DIM)
                add(ScreenStudioRow.BACKDROP_BLUR)
                if (isCarousel) {
                    add(ScreenStudioRow.STAGE_VIGNETTE)
                    add(ScreenStudioRow.EDGE_FADE)
                }
                if (!isConsole) {
                    add(ScreenStudioRow.IDLE_ART_CYCLE)
                }
            }

            StudioTab.MOTION -> buildList {
                if (isCarousel) {
                    add(ScreenStudioRow.CAROUSEL_ANIMATION_STYLE)
                    add(ScreenStudioRow.CAROUSEL_IDLE_EFFECT)
                    add(ScreenStudioRow.ANIMATION_SPEED)
                } else {
                    add(ScreenStudioRow.FOCUS_ANIMATION)
                }
                add(ScreenStudioRow.FOLDER_TRANSITION)
                add(ScreenStudioRow.TILE_TAP_BEHAVIOR)
            }

            StudioTab.HUD -> buildList {
                add(ScreenStudioRow.SHOW_HEADER_BAR)
                add(ScreenStudioRow.SHOW_GAME_COUNT_BADGES)
                add(ScreenStudioRow.SHOW_POSITION_COUNTER)
                add(ScreenStudioRow.SHOW_CONTROLLER_HINTS)
                if (isCarousel) {
                    add(ScreenStudioRow.CAROUSEL_HERO_TITLE)
                    add(ScreenStudioRow.CAROUSEL_POSITION_INDICATOR)
                }
                if (isConsole) {
                    add(ScreenStudioRow.SHOW_RECENTLY_PLAYED)
                    add(ScreenStudioRow.SHOW_CONSOLE_SPECS)
                } else {
                    add(ScreenStudioRow.SHOW_SORT_FILTER_CHIP)
                    add(ScreenStudioRow.SHOW_ALPHABET_RAIL)
                    add(ScreenStudioRow.SHOW_SYNOPSIS)
                    add(ScreenStudioRow.METADATA_HEADER_STYLE)
                    add(ScreenStudioRow.SHOW_PLAYTIME_RA_STATS)
                    add(ScreenStudioRow.SHOW_STATUS_ROMM_BADGES)
                    add(ScreenStudioRow.SHOW_RATING_YEAR)
                    add(ScreenStudioRow.SHOW_RA_PROGRESS)
                    add(ScreenStudioRow.SHOW_MULTI_DISC)
                    add(ScreenStudioRow.SHOW_EMULATOR_PILL)
                }
                if (!isCarousel) {
                    add(ScreenStudioRow.TITLE_DISPLAY_MODE)
                    add(ScreenStudioRow.LONG_TITLE_MODE)
                    add(ScreenStudioRow.TITLE_FONT_SCALE)
                    add(ScreenStudioRow.BADGE_VISIBILITY)
                    add(ScreenStudioRow.BADGE_CORNER)
                }
            }
        }

        return if (!showModifiedOnly || tab == StudioTab.PRESETS) {
            baseRows
        } else {
            baseRows.filter { isRowModified(it, config, defaultConfig) }
        }
    }

    fun isRowModified(
        row: ScreenStudioRow,
        config: LibraryScreenCustomizationConfig,
        defaultConfig: LibraryScreenCustomizationConfig
    ): Boolean {
        val c = config.sanitized()
        val d = defaultConfig.sanitized()
        val cc = c.carouselConfig
        val dc = d.carouselConfig
        return when (row) {
            ScreenStudioRow.VIEW_ENGINE -> c.viewEngine != d.viewEngine
            ScreenStudioRow.METADATA_PLACEMENT -> c.metadataPlacement != d.metadataPlacement
            ScreenStudioRow.METADATA_PANE_SIDE -> c.metadataPaneSide != d.metadataPaneSide
            ScreenStudioRow.METADATA_PANE_WIDTH -> c.splitLeftPaneWeight != d.splitLeftPaneWeight
            ScreenStudioRow.METADATA_ART_HEIGHT -> c.artMetadataHeightSplit != d.artMetadataHeightSplit
            ScreenStudioRow.OUTER_MARGIN -> c.outerMarginDp != d.outerMarginDp
            ScreenStudioRow.CONSOLE_SORT_ORDER -> c.consoleSortOrder != d.consoleSortOrder
            ScreenStudioRow.SMART_FOLDERS_PLACEMENT -> c.smartFoldersPlacement != d.smartFoldersPlacement
            ScreenStudioRow.TOP_HUB_BAR_MODE -> c.topHubBarMode != d.topHubBarMode
            ScreenStudioRow.DUAL_SCREEN_COMPANION_MODE -> c.dualScreenCompanionMode != d.dualScreenCompanionMode

            ScreenStudioRow.CAROUSEL_ORIENTATION -> cc.orientationMode != dc.orientationMode
            ScreenStudioRow.CAROUSEL_VISIBLE_CARDS -> cc.visibleCardCount != dc.visibleCardCount
            ScreenStudioRow.CAROUSEL_HERO_SCALE -> cc.heroScale != dc.heroScale
            ScreenStudioRow.CAROUSEL_NEIGHBOR_SCALE -> cc.unfocusedScale != dc.unfocusedScale
            ScreenStudioRow.CAROUSEL_OVERLAP -> cc.overlapPercent != dc.overlapPercent
            ScreenStudioRow.CAROUSEL_TILT_ANGLE -> cc.tiltAngleDegrees != dc.tiltAngleDegrees
            ScreenStudioRow.CAROUSEL_TILT_DIRECTION -> cc.tiltDirection != dc.tiltDirection
            ScreenStudioRow.CAROUSEL_CAMERA_PERSPECTIVE -> cc.cameraPerspectivePercent != dc.cameraPerspectivePercent
            ScreenStudioRow.CAROUSEL_CARD_ASPECT -> cc.cardAspect != dc.cardAspect
            ScreenStudioRow.CAROUSEL_SLAB_THICKNESS -> cc.slabThicknessDp != dc.slabThicknessDp
            ScreenStudioRow.CAROUSEL_STAGE_OFFSET -> cc.stageOffsetDp != dc.stageOffsetDp
            ScreenStudioRow.CAROUSEL_REVERSE_SCROLL -> cc.reverseScroll != dc.reverseScroll
            ScreenStudioRow.CAROUSEL_INFINITE_LOOP -> cc.infiniteLoop != dc.infiniteLoop
            ScreenStudioRow.CAROUSEL_FRICTION -> cc.momentumFriction != dc.momentumFriction

            ScreenStudioRow.GRID_COLUMNS -> c.gridColumns != d.gridColumns
            ScreenStudioRow.CARD_SIZE_SCALE -> c.cardScalePercent != d.cardScalePercent
            ScreenStudioRow.ITEM_SPACING -> c.tileSpacingDp != d.tileSpacingDp
            ScreenStudioRow.BOX_ART_ASPECT -> c.boxArtAspect != d.boxArtAspect
            ScreenStudioRow.BOX_ART_FIT -> c.boxArtFitMode != d.boxArtFitMode
            ScreenStudioRow.LIST_ROW_STYLE -> c.listRowStyle != d.listRowStyle
            ScreenStudioRow.LIST_ROW_DENSITY -> c.listRowDensity != d.listRowDensity
            ScreenStudioRow.SHOW_LIST_THUMBNAILS -> c.showListThumbnails != d.showListThumbnails
            ScreenStudioRow.GRID_SCROLL_BEHAVIOR -> c.scrollBehavior != d.scrollBehavior
            ScreenStudioRow.SCROLL_ANCHOR_MODE -> c.scrollAnchorMode != d.scrollAnchorMode
            ScreenStudioRow.WRAP_ROW_EDGES -> c.wrapRowEdges != d.wrapRowEdges

            ScreenStudioRow.CARD_FINISH -> c.cardFinish != d.cardFinish || cc.cardFinish != dc.cardFinish
            ScreenStudioRow.FOCUS_BORDER_STYLE -> c.focusBorderStyle != d.focusBorderStyle
            ScreenStudioRow.FOCUS_BORDER_SWEEP -> c.animatedBorderLightSweep != d.animatedBorderLightSweep || cc.heroBorderLightSweep != dc.heroBorderLightSweep
            ScreenStudioRow.BORDER_THICKNESS -> c.borderThicknessDp != d.borderThicknessDp || cc.cardBorderThicknessDp != dc.cardBorderThicknessDp
            ScreenStudioRow.CORNER_RADIUS -> c.cornerRadiusDp != d.cornerRadiusDp || cc.cornerRadiusDp != dc.cornerRadiusDp
            ScreenStudioRow.FOCUS_ZOOM_SCALE -> c.focusZoomScale != d.focusZoomScale
            ScreenStudioRow.DROP_SHADOW_DEPTH -> c.cardDropShadowPercent != d.cardDropShadowPercent
            ScreenStudioRow.FOCUS_TILT_3D -> c.subtle3DTiltOnFocus != d.subtle3DTiltOnFocus
            ScreenStudioRow.PLATFORM_ACCENT_GLOW -> c.showAmbientTileGlow != d.showAmbientTileGlow
            ScreenStudioRow.ACCENT_COLOR_SOURCE -> c.accentColorSource != d.accentColorSource
            ScreenStudioRow.TILE_ART_SOURCE -> c.tileArtSource != d.tileArtSource
            ScreenStudioRow.CLEAR_LOGO_OVERLAY -> c.showClearLogoOverlayOnTiles != d.showClearLogoOverlayOnTiles
            ScreenStudioRow.MISSING_ART_FALLBACK -> c.missingArtFallback != d.missingArtFallback
            ScreenStudioRow.MONOCHROME_UNFOCUSED -> c.unfocusedMonochromeFade != d.unfocusedMonochromeFade || cc.monochromeFadeOuter != dc.monochromeFadeOuter
            ScreenStudioRow.UNFOCUSED_DIM -> c.unfocusedDimPercent != d.unfocusedDimPercent || cc.unfocusedDimPercent != dc.unfocusedDimPercent
            ScreenStudioRow.CAROUSEL_PARALLAX -> cc.parallaxDepthDp != dc.parallaxDepthDp
            ScreenStudioRow.CAROUSEL_REFLECTION -> cc.reflectionShadowPercent != dc.reflectionShadowPercent
            ScreenStudioRow.CAROUSEL_SPECULAR_SHEEN -> cc.activeSpecularSheen != dc.activeSpecularSheen
            ScreenStudioRow.CAROUSEL_OUTER_BLUR -> cc.outerDepthBlur != dc.outerDepthBlur
            ScreenStudioRow.CAROUSEL_ARTWORK_SCALE -> cc.artworkScalePercent != dc.artworkScalePercent

            ScreenStudioRow.DYNAMIC_BACKDROP -> c.showDynamicBackdrop != d.showDynamicBackdrop
            ScreenStudioRow.BACKDROP_MOTION -> c.backdropMotionMode != d.backdropMotionMode
            ScreenStudioRow.BACKDROP_DIM -> c.backdropDimPercent != d.backdropDimPercent
            ScreenStudioRow.BACKDROP_BLUR -> c.backdropBlurDp != d.backdropBlurDp
            ScreenStudioRow.STAGE_VIGNETTE -> cc.stageVignettePercent != dc.stageVignettePercent
            ScreenStudioRow.EDGE_FADE -> cc.edgeFadePercent != dc.edgeFadePercent
            ScreenStudioRow.IDLE_ART_CYCLE -> c.idleScreenshotCycle != d.idleScreenshotCycle

            ScreenStudioRow.FOCUS_ANIMATION -> c.focusAnimation != d.focusAnimation
            ScreenStudioRow.CAROUSEL_ANIMATION_STYLE -> cc.animationStyle != dc.animationStyle
            ScreenStudioRow.CAROUSEL_IDLE_EFFECT -> cc.idleEffect != dc.idleEffect
            ScreenStudioRow.ANIMATION_SPEED -> cc.animationSpeed != dc.animationSpeed
            ScreenStudioRow.FOLDER_TRANSITION -> c.folderTransition != d.folderTransition
            ScreenStudioRow.TILE_TAP_BEHAVIOR -> c.tileTapBehavior != d.tileTapBehavior

            ScreenStudioRow.SHOW_HEADER_BAR -> c.showFolderHeaderBar != d.showFolderHeaderBar
            ScreenStudioRow.SHOW_GAME_COUNT_BADGES -> c.showGameCountBadges != d.showGameCountBadges || cc.showHeroGameCount != dc.showHeroGameCount
            ScreenStudioRow.SHOW_POSITION_COUNTER -> c.showPositionCounter != d.showPositionCounter
            ScreenStudioRow.SHOW_CONTROLLER_HINTS -> c.showControllerHints != d.showControllerHints
            ScreenStudioRow.SHOW_RECENTLY_PLAYED -> c.showRecentlyPlayedShelf != d.showRecentlyPlayedShelf
            ScreenStudioRow.SHOW_SORT_FILTER_CHIP -> c.showSortFilterChip != d.showSortFilterChip
            ScreenStudioRow.SHOW_ALPHABET_RAIL -> c.showAlphabetRail != d.showAlphabetRail
            ScreenStudioRow.TITLE_DISPLAY_MODE -> c.titleDisplayMode != d.titleDisplayMode
            ScreenStudioRow.LONG_TITLE_MODE -> c.longTitleMode != d.longTitleMode
            ScreenStudioRow.TITLE_FONT_SCALE -> c.titleFontScalePercent != d.titleFontScalePercent
            ScreenStudioRow.BADGE_VISIBILITY -> c.badgeVisibilityMode != d.badgeVisibilityMode
            ScreenStudioRow.BADGE_CORNER -> c.badgeCornerPlacement != d.badgeCornerPlacement
            ScreenStudioRow.SHOW_SYNOPSIS -> c.showSynopsisInPane != d.showSynopsisInPane
            ScreenStudioRow.METADATA_HEADER_STYLE -> c.metadataHeaderStyle != d.metadataHeaderStyle
            ScreenStudioRow.SHOW_PLAYTIME_RA_STATS -> c.showPlaytimeAndRaStats != d.showPlaytimeAndRaStats
            ScreenStudioRow.SHOW_STATUS_ROMM_BADGES -> c.showStatusBadges != d.showStatusBadges
            ScreenStudioRow.SHOW_RATING_YEAR -> c.showRatingYearPill != d.showRatingYearPill
            ScreenStudioRow.SHOW_RA_PROGRESS -> c.showRaProgressBadge != d.showRaProgressBadge
            ScreenStudioRow.SHOW_MULTI_DISC -> c.showMultiDiscBadge != d.showMultiDiscBadge
            ScreenStudioRow.SHOW_EMULATOR_PILL -> c.showEmulatorPill != d.showEmulatorPill
            ScreenStudioRow.SHOW_CONSOLE_SPECS -> c.showConsoleSpecsAndYear != d.showConsoleSpecsAndYear
            ScreenStudioRow.CAROUSEL_HERO_TITLE -> cc.showHeroConsoleTitle != dc.showHeroConsoleTitle
            ScreenStudioRow.CAROUSEL_POSITION_INDICATOR -> cc.positionIndicator != dc.positionIndicator
            else -> false
        }
    }

    fun selectTab(state: UnifiedScreenStudioUiState, tab: StudioTab): UnifiedScreenStudioUiState =
        state.copy(activeTab = tab, focusedRowIndex = 0, statusBanner = null)

    fun stepTab(state: UnifiedScreenStudioUiState, delta: Int): UnifiedScreenStudioUiState {
        val tabs = StudioTab.entries
        val next = ((state.activeTab.ordinal + delta) % tabs.size + tabs.size) % tabs.size
        return selectTab(state, tabs[next])
    }

    fun moveFocus(state: UnifiedScreenStudioUiState, delta: Int): UnifiedScreenStudioUiState {
        val rows = state.visibleRows
        if (rows.isEmpty()) return state
        val next = ((state.focusedRowIndex + delta) % rows.size + rows.size) % rows.size
        return state.copy(focusedRowIndex = next)
    }

    fun updateActiveConfig(
        state: UnifiedScreenStudioUiState,
        transform: (LibraryScreenCustomizationConfig) -> LibraryScreenCustomizationConfig
    ): UnifiedScreenStudioUiState {
        val updated = transform(state.activeDraftConfig).sanitized()
        val key = state.activeOverrideKey
        return if (key != null) {
            state.copy(
                draftOverrides = state.draftOverrides + (key to updated),
                statusBanner = null
            )
        } else if (state.activeProfileSingleScreen) {
            state.copy(draftSingleConfig = updated, statusBanner = null)
        } else {
            state.copy(draftDualConfig = updated, statusBanner = null)
        }
    }

    fun adjustRow(
        state: UnifiedScreenStudioUiState,
        row: ScreenStudioRow,
        delta: Int
    ): UnifiedScreenStudioUiState {
        if (delta == 0) return state
        return when (row) {
            ScreenStudioRow.PROFILE_SELECTOR ->
                state.copy(activeProfileSingleScreen = !state.activeProfileSingleScreen, statusBanner = null)

            ScreenStudioRow.CONSOLE_OVERRIDE_SCOPE -> {
                val options: List<String?> = listOf(null) + state.availableOverrideConsoles.map { it.first }
                val curIdx = options.indexOf(state.overrideConsoleId).coerceAtLeast(0)
                val nextIdx = ((curIdx + delta) % options.size + options.size) % options.size
                state.copy(overrideConsoleId = options[nextIdx], statusBanner = null)
            }

            ScreenStudioRow.STARTER_PRESET -> {
                val presets = LibraryScreenStarterPreset.entries
                val matched = presets.indexOfFirst {
                    LibraryScreenCustomizationConfig.forStarterPreset(it, state.scope, state.activeProfileSingleScreen) == state.activeDraftConfig
                }
                val nextIdx = if (matched < 0) 0 else ((matched + delta) % presets.size + presets.size) % presets.size
                val preset = presets[nextIdx]
                updateActiveConfig(state) {
                    LibraryScreenCustomizationConfig.forStarterPreset(preset, state.scope, state.activeProfileSingleScreen)
                }.copy(statusBanner = "Applied ${preset.label}")
            }

            ScreenStudioRow.VIEW_ENGINE -> updateActiveConfig(state) {
                it.copy(viewEngine = cycleEnum(it.viewEngine, LibraryViewEngine.entries, delta))
            }
            ScreenStudioRow.METADATA_PLACEMENT -> updateActiveConfig(state) {
                it.copy(metadataPlacement = cycleEnum(it.metadataPlacement, MetadataPlacement.entries, delta))
            }
            ScreenStudioRow.METADATA_PANE_SIDE -> updateActiveConfig(state) {
                it.copy(metadataPaneSide = cycleEnum(it.metadataPaneSide, MetadataPaneSide.entries, delta))
            }
            ScreenStudioRow.METADATA_PANE_WIDTH -> updateActiveConfig(state) {
                it.copy(splitLeftPaneWeight = stepFloat(it.splitLeftPaneWeight, delta * 0.02f, 0.30f, 0.65f))
            }
            ScreenStudioRow.METADATA_ART_HEIGHT -> updateActiveConfig(state) {
                it.copy(artMetadataHeightSplit = stepFloat(it.artMetadataHeightSplit, delta * 0.04f, 0.35f, 0.70f))
            }
            ScreenStudioRow.OUTER_MARGIN -> updateActiveConfig(state) {
                it.copy(outerMarginDp = (it.outerMarginDp + delta * 2f).coerceIn(0f, 28f))
            }
            ScreenStudioRow.CONSOLE_SORT_ORDER -> updateActiveConfig(state) {
                it.copy(consoleSortOrder = cycleEnum(it.consoleSortOrder, ConsoleSortOrder.entries, delta))
            }
            ScreenStudioRow.SMART_FOLDERS_PLACEMENT -> updateActiveConfig(state) {
                it.copy(smartFoldersPlacement = cycleEnum(it.smartFoldersPlacement, SmartFoldersPlacement.entries, delta))
            }
            ScreenStudioRow.TOP_HUB_BAR_MODE -> updateActiveConfig(state) {
                it.copy(topHubBarMode = cycleEnum(it.topHubBarMode, TopHubBarMode.entries, delta))
            }
            ScreenStudioRow.DUAL_SCREEN_COMPANION_MODE -> updateActiveConfig(state) {
                it.copy(dualScreenCompanionMode = cycleEnum(it.dualScreenCompanionMode, DualScreenCompanionMode.entries, delta))
            }

            // ── 3D Carousel Engine ───────────────────────────────────────────
            ScreenStudioRow.CAROUSEL_ORIENTATION -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(orientationMode = cycleEnum(it.carouselConfig.orientationMode, CarouselOrientationMode.entries, delta)))
            }
            ScreenStudioRow.CAROUSEL_VISIBLE_CARDS -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(visibleCardCount = (it.carouselConfig.visibleCardCount + delta * 2).coerceIn(5, 9)))
            }
            ScreenStudioRow.CAROUSEL_HERO_SCALE -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(heroScale = stepFloat(it.carouselConfig.heroScale, delta * 0.06f, 0.90f, 2.20f)))
            }
            ScreenStudioRow.CAROUSEL_NEIGHBOR_SCALE -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(unfocusedScale = stepFloat(it.carouselConfig.unfocusedScale, delta * 0.04f, 0.40f, 1.05f)))
            }
            ScreenStudioRow.CAROUSEL_OVERLAP -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(overlapPercent = (it.carouselConfig.overlapPercent + delta * 4f).coerceIn(-10f, 35f)))
            }
            ScreenStudioRow.CAROUSEL_TILT_ANGLE -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(tiltAngleDegrees = (it.carouselConfig.tiltAngleDegrees + delta * 4f).coerceIn(0f, 55f)))
            }
            ScreenStudioRow.CAROUSEL_TILT_DIRECTION -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(tiltDirection = cycleEnum(it.carouselConfig.tiltDirection, CarouselTiltDirection.entries, delta)))
            }
            ScreenStudioRow.CAROUSEL_CAMERA_PERSPECTIVE -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(cameraPerspectivePercent = (it.carouselConfig.cameraPerspectivePercent + delta * 10).coerceIn(0, 100)))
            }
            ScreenStudioRow.CAROUSEL_CARD_ASPECT -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(cardAspect = cycleEnum(it.carouselConfig.cardAspect, CarouselCardAspect.entries, delta)))
            }
            ScreenStudioRow.CAROUSEL_SLAB_THICKNESS -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(slabThicknessDp = (it.carouselConfig.slabThicknessDp + delta * 2f).coerceIn(0f, 26f)))
            }
            ScreenStudioRow.CAROUSEL_STAGE_OFFSET -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(stageOffsetDp = (it.carouselConfig.stageOffsetDp + delta * 4f).coerceIn(-48f, 48f)))
            }
            ScreenStudioRow.CAROUSEL_REVERSE_SCROLL -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(reverseScroll = !it.carouselConfig.reverseScroll))
            }
            ScreenStudioRow.CAROUSEL_INFINITE_LOOP -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(infiniteLoop = !it.carouselConfig.infiniteLoop))
            }
            ScreenStudioRow.CAROUSEL_FRICTION -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(momentumFriction = stepFloat(it.carouselConfig.momentumFriction, delta * 0.1f, 0.5f, 2.0f)))
            }

            // ── Grid / List / Strip Engine ───────────────────────────────────
            ScreenStudioRow.GRID_COLUMNS -> updateActiveConfig(state) {
                it.copy(gridColumns = (it.gridColumns + delta).coerceIn(2, 8))
            }
            ScreenStudioRow.CARD_SIZE_SCALE -> updateActiveConfig(state) {
                it.copy(cardScalePercent = (it.cardScalePercent + delta * 5).coerceIn(75, 135))
            }
            ScreenStudioRow.ITEM_SPACING -> updateActiveConfig(state) {
                it.copy(tileSpacingDp = (it.tileSpacingDp + delta * 2f).coerceIn(4f, 24f))
            }
            ScreenStudioRow.BOX_ART_ASPECT -> updateActiveConfig(state) {
                it.copy(boxArtAspect = cycleEnum(it.boxArtAspect, BoxArtAspectMode.entries, delta))
            }
            ScreenStudioRow.BOX_ART_FIT -> updateActiveConfig(state) {
                it.copy(boxArtFitMode = cycleEnum(it.boxArtFitMode, BoxArtFitMode.entries, delta))
            }
            ScreenStudioRow.LIST_ROW_STYLE -> updateActiveConfig(state) {
                it.copy(listRowStyle = cycleEnum(it.listRowStyle, ListRowStyle.entries, delta))
            }
            ScreenStudioRow.LIST_ROW_DENSITY -> updateActiveConfig(state) {
                it.copy(listRowDensity = cycleEnum(it.listRowDensity, ListRowDensity.entries, delta))
            }
            ScreenStudioRow.SHOW_LIST_THUMBNAILS -> updateActiveConfig(state) {
                it.copy(showListThumbnails = !it.showListThumbnails)
            }
            ScreenStudioRow.GRID_SCROLL_BEHAVIOR -> updateActiveConfig(state) {
                it.copy(scrollBehavior = cycleEnum(it.scrollBehavior, GridScrollBehavior.entries, delta))
            }
            ScreenStudioRow.SCROLL_ANCHOR_MODE -> updateActiveConfig(state) {
                it.copy(scrollAnchorMode = cycleEnum(it.scrollAnchorMode, ScrollAnchorMode.entries, delta))
            }
            ScreenStudioRow.WRAP_ROW_EDGES -> updateActiveConfig(state) {
                it.copy(wrapRowEdges = !it.wrapRowEdges)
            }

            // ── Card & Style ─────────────────────────────────────────────────
            ScreenStudioRow.CARD_FINISH -> updateActiveConfig(state) {
                val next = cycleEnum(it.cardFinish, CarouselCardFinish.entries, delta)
                it.copy(cardFinish = next, carouselConfig = it.carouselConfig.copy(cardFinish = next))
            }
            ScreenStudioRow.FOCUS_BORDER_STYLE -> updateActiveConfig(state) {
                val next = cycleEnum(it.focusBorderStyle, FocusBorderStyle.entries, delta)
                val carouselBorder = when (next) {
                    FocusBorderStyle.NEON, FocusBorderStyle.CORNER_BRACKETS -> CarouselBorderStyle.NEON
                    FocusBorderStyle.GLASS -> CarouselBorderStyle.GLASS
                    FocusBorderStyle.CHROME -> CarouselBorderStyle.CHROME
                    FocusBorderStyle.NONE -> CarouselBorderStyle.NONE
                }
                it.copy(focusBorderStyle = next, carouselConfig = it.carouselConfig.copy(cardBorderStyle = carouselBorder))
            }
            ScreenStudioRow.FOCUS_BORDER_SWEEP -> updateActiveConfig(state) {
                val next = !it.animatedBorderLightSweep
                it.copy(animatedBorderLightSweep = next, carouselConfig = it.carouselConfig.copy(heroBorderLightSweep = next))
            }
            ScreenStudioRow.BORDER_THICKNESS -> updateActiveConfig(state) {
                val next = stepFloat(it.borderThicknessDp, delta * 0.5f, 0.5f, 4.0f)
                it.copy(borderThicknessDp = next, carouselConfig = it.carouselConfig.copy(cardBorderThicknessDp = next))
            }
            ScreenStudioRow.CORNER_RADIUS -> updateActiveConfig(state) {
                val next = (it.cornerRadiusDp + delta * 2f).coerceIn(0f, 24f)
                it.copy(cornerRadiusDp = next, carouselConfig = it.carouselConfig.copy(cornerRadiusDp = next))
            }
            ScreenStudioRow.FOCUS_ZOOM_SCALE -> updateActiveConfig(state) {
                it.copy(focusZoomScale = stepFloat(it.focusZoomScale, delta * 0.02f, 1.00f, 1.18f))
            }
            ScreenStudioRow.DROP_SHADOW_DEPTH -> updateActiveConfig(state) {
                it.copy(cardDropShadowPercent = (it.cardDropShadowPercent + delta * 10).coerceIn(0, 150))
            }
            ScreenStudioRow.FOCUS_TILT_3D -> updateActiveConfig(state) { it.copy(subtle3DTiltOnFocus = !it.subtle3DTiltOnFocus) }
            ScreenStudioRow.PLATFORM_ACCENT_GLOW -> updateActiveConfig(state) { it.copy(showAmbientTileGlow = !it.showAmbientTileGlow) }
            ScreenStudioRow.ACCENT_COLOR_SOURCE -> updateActiveConfig(state) {
                it.copy(accentColorSource = cycleEnum(it.accentColorSource, AccentColorSource.entries, delta))
            }
            ScreenStudioRow.TILE_ART_SOURCE -> updateActiveConfig(state) {
                it.copy(tileArtSource = cycleEnum(it.tileArtSource, TileArtSource.entries, delta))
            }
            ScreenStudioRow.CLEAR_LOGO_OVERLAY -> updateActiveConfig(state) {
                it.copy(showClearLogoOverlayOnTiles = !it.showClearLogoOverlayOnTiles)
            }
            ScreenStudioRow.MISSING_ART_FALLBACK -> updateActiveConfig(state) {
                it.copy(missingArtFallback = cycleEnum(it.missingArtFallback, MissingArtFallbackStyle.entries, delta))
            }
            ScreenStudioRow.MONOCHROME_UNFOCUSED -> updateActiveConfig(state) {
                val next = !it.unfocusedMonochromeFade
                it.copy(unfocusedMonochromeFade = next, carouselConfig = it.carouselConfig.copy(monochromeFadeOuter = next))
            }
            ScreenStudioRow.UNFOCUSED_DIM -> updateActiveConfig(state) {
                val next = (it.unfocusedDimPercent + delta * 5).coerceIn(0, 65)
                it.copy(unfocusedDimPercent = next, carouselConfig = it.carouselConfig.copy(unfocusedDimPercent = next))
            }
            ScreenStudioRow.CAROUSEL_PARALLAX -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(parallaxDepthDp = (it.carouselConfig.parallaxDepthDp + delta * 2f).coerceIn(0f, 32f)))
            }
            ScreenStudioRow.CAROUSEL_REFLECTION -> updateActiveConfig(state) {
                val next = (it.carouselConfig.reflectionShadowPercent + delta * 15).coerceIn(0, 150)
                it.copy(carouselConfig = it.carouselConfig.copy(reflectionShadowPercent = next))
            }
            ScreenStudioRow.CAROUSEL_SPECULAR_SHEEN -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(activeSpecularSheen = !it.carouselConfig.activeSpecularSheen))
            }
            ScreenStudioRow.CAROUSEL_OUTER_BLUR -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(outerDepthBlur = !it.carouselConfig.outerDepthBlur))
            }
            ScreenStudioRow.CAROUSEL_ARTWORK_SCALE -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(artworkScalePercent = (it.carouselConfig.artworkScalePercent + delta * 5).coerceIn(65, 130)))
            }

            // ── Backdrop ─────────────────────────────────────────────────────
            ScreenStudioRow.DYNAMIC_BACKDROP -> updateActiveConfig(state) { it.copy(showDynamicBackdrop = !it.showDynamicBackdrop) }
            ScreenStudioRow.BACKDROP_MOTION -> updateActiveConfig(state) {
                it.copy(backdropMotionMode = cycleEnum(it.backdropMotionMode, BackdropMotionMode.entries, delta))
            }
            ScreenStudioRow.BACKDROP_DIM -> updateActiveConfig(state) {
                it.copy(backdropDimPercent = (it.backdropDimPercent + delta * 5).coerceIn(0, 85))
            }
            ScreenStudioRow.BACKDROP_BLUR -> updateActiveConfig(state) {
                it.copy(backdropBlurDp = (it.backdropBlurDp + delta * 2f).coerceIn(0f, 24f))
            }
            ScreenStudioRow.STAGE_VIGNETTE -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(stageVignettePercent = (it.carouselConfig.stageVignettePercent + delta * 10).coerceIn(0, 100)))
            }
            ScreenStudioRow.EDGE_FADE -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(edgeFadePercent = (it.carouselConfig.edgeFadePercent + delta * 10).coerceIn(0, 100)))
            }
            ScreenStudioRow.IDLE_ART_CYCLE -> updateActiveConfig(state) {
                it.copy(idleScreenshotCycle = !it.idleScreenshotCycle)
            }

            // ── Motion ───────────────────────────────────────────────────────
            ScreenStudioRow.FOCUS_ANIMATION -> updateActiveConfig(state) {
                it.copy(focusAnimation = cycleEnum(it.focusAnimation, LibraryFocusAnimation.entries, delta))
            }
            ScreenStudioRow.CAROUSEL_ANIMATION_STYLE -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(animationStyle = cycleEnum(it.carouselConfig.animationStyle, CarouselAnimationStyle.entries, delta)))
            }
            ScreenStudioRow.CAROUSEL_IDLE_EFFECT -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(idleEffect = cycleEnum(it.carouselConfig.idleEffect, CarouselIdleEffect.entries, delta)))
            }
            ScreenStudioRow.ANIMATION_SPEED -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(animationSpeed = stepFloat(it.carouselConfig.animationSpeed, delta * 0.1f, 0.5f, 2.0f)))
            }
            ScreenStudioRow.FOLDER_TRANSITION -> updateActiveConfig(state) {
                it.copy(folderTransition = cycleEnum(it.folderTransition, FolderTransitionStyle.entries, delta))
            }
            ScreenStudioRow.TILE_TAP_BEHAVIOR -> updateActiveConfig(state) {
                it.copy(tileTapBehavior = cycleEnum(it.tileTapBehavior, TileTapBehavior.entries, delta))
            }

            // ── HUD & Modules ────────────────────────────────────────────────
            ScreenStudioRow.SHOW_HEADER_BAR -> updateActiveConfig(state) { it.copy(showFolderHeaderBar = !it.showFolderHeaderBar) }
            ScreenStudioRow.SHOW_GAME_COUNT_BADGES -> updateActiveConfig(state) {
                val next = !it.showGameCountBadges
                it.copy(showGameCountBadges = next, carouselConfig = it.carouselConfig.copy(showHeroGameCount = next))
            }
            ScreenStudioRow.SHOW_POSITION_COUNTER -> updateActiveConfig(state) { it.copy(showPositionCounter = !it.showPositionCounter) }
            ScreenStudioRow.SHOW_CONTROLLER_HINTS -> updateActiveConfig(state) { it.copy(showControllerHints = !it.showControllerHints) }
            ScreenStudioRow.SHOW_RECENTLY_PLAYED -> updateActiveConfig(state) { it.copy(showRecentlyPlayedShelf = !it.showRecentlyPlayedShelf) }
            ScreenStudioRow.SHOW_SORT_FILTER_CHIP -> updateActiveConfig(state) { it.copy(showSortFilterChip = !it.showSortFilterChip) }
            ScreenStudioRow.SHOW_ALPHABET_RAIL -> updateActiveConfig(state) { it.copy(showAlphabetRail = !it.showAlphabetRail) }
            ScreenStudioRow.TITLE_DISPLAY_MODE -> updateActiveConfig(state) {
                it.copy(titleDisplayMode = cycleEnum(it.titleDisplayMode, TitleDisplayMode.entries, delta))
            }
            ScreenStudioRow.LONG_TITLE_MODE -> updateActiveConfig(state) {
                it.copy(longTitleMode = cycleEnum(it.longTitleMode, LongTitleMode.entries, delta))
            }
            ScreenStudioRow.TITLE_FONT_SCALE -> updateActiveConfig(state) {
                it.copy(titleFontScalePercent = (it.titleFontScalePercent + delta * 5).coerceIn(85, 125))
            }
            ScreenStudioRow.BADGE_VISIBILITY -> updateActiveConfig(state) {
                it.copy(badgeVisibilityMode = cycleEnum(it.badgeVisibilityMode, BadgeVisibilityMode.entries, delta))
            }
            ScreenStudioRow.BADGE_CORNER -> updateActiveConfig(state) {
                it.copy(badgeCornerPlacement = cycleEnum(it.badgeCornerPlacement, BadgeCornerPlacement.entries, delta))
            }
            ScreenStudioRow.SHOW_SYNOPSIS -> updateActiveConfig(state) { it.copy(showSynopsisInPane = !it.showSynopsisInPane) }
            ScreenStudioRow.METADATA_HEADER_STYLE -> updateActiveConfig(state) {
                it.copy(metadataHeaderStyle = cycleEnum(it.metadataHeaderStyle, MetadataHeaderStyle.entries, delta))
            }
            ScreenStudioRow.SHOW_PLAYTIME_RA_STATS -> updateActiveConfig(state) { it.copy(showPlaytimeAndRaStats = !it.showPlaytimeAndRaStats) }
            ScreenStudioRow.SHOW_STATUS_ROMM_BADGES -> updateActiveConfig(state) { it.copy(showStatusBadges = !it.showStatusBadges) }
            ScreenStudioRow.SHOW_RATING_YEAR -> updateActiveConfig(state) { it.copy(showRatingYearPill = !it.showRatingYearPill) }
            ScreenStudioRow.SHOW_RA_PROGRESS -> updateActiveConfig(state) { it.copy(showRaProgressBadge = !it.showRaProgressBadge) }
            ScreenStudioRow.SHOW_MULTI_DISC -> updateActiveConfig(state) { it.copy(showMultiDiscBadge = !it.showMultiDiscBadge) }
            ScreenStudioRow.SHOW_EMULATOR_PILL -> updateActiveConfig(state) { it.copy(showEmulatorPill = !it.showEmulatorPill) }
            ScreenStudioRow.SHOW_CONSOLE_SPECS -> updateActiveConfig(state) { it.copy(showConsoleSpecsAndYear = !it.showConsoleSpecsAndYear) }
            ScreenStudioRow.CAROUSEL_HERO_TITLE -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(showHeroConsoleTitle = !it.carouselConfig.showHeroConsoleTitle))
            }
            ScreenStudioRow.CAROUSEL_POSITION_INDICATOR -> updateActiveConfig(state) {
                it.copy(carouselConfig = it.carouselConfig.copy(positionIndicator = cycleEnum(it.carouselConfig.positionIndicator, CarouselPositionIndicator.entries, delta)))
            }

            else -> state
        }
    }

    /**
     * Resets a single control back to the screen default (triggered by Y / double-tap on a row).
     */
    fun resetRow(state: UnifiedScreenStudioUiState, row: ScreenStudioRow): UnifiedScreenStudioUiState {
        val d = state.defaultConfigForActiveProfile
        val dc = d.carouselConfig
        return updateActiveConfig(state) { c ->
            when (row) {
                ScreenStudioRow.VIEW_ENGINE -> c.copy(viewEngine = d.viewEngine)
                ScreenStudioRow.METADATA_PLACEMENT -> c.copy(metadataPlacement = d.metadataPlacement)
                ScreenStudioRow.METADATA_PANE_SIDE -> c.copy(metadataPaneSide = d.metadataPaneSide)
                ScreenStudioRow.METADATA_PANE_WIDTH -> c.copy(splitLeftPaneWeight = d.splitLeftPaneWeight)
                ScreenStudioRow.METADATA_ART_HEIGHT -> c.copy(artMetadataHeightSplit = d.artMetadataHeightSplit)
                ScreenStudioRow.OUTER_MARGIN -> c.copy(outerMarginDp = d.outerMarginDp)
                ScreenStudioRow.CONSOLE_SORT_ORDER -> c.copy(consoleSortOrder = d.consoleSortOrder)
                ScreenStudioRow.SMART_FOLDERS_PLACEMENT -> c.copy(smartFoldersPlacement = d.smartFoldersPlacement)
                ScreenStudioRow.TOP_HUB_BAR_MODE -> c.copy(topHubBarMode = d.topHubBarMode)
                ScreenStudioRow.DUAL_SCREEN_COMPANION_MODE -> c.copy(dualScreenCompanionMode = d.dualScreenCompanionMode)
                ScreenStudioRow.CAROUSEL_ORIENTATION -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.ORIENTATION_MODE))
                ScreenStudioRow.CAROUSEL_VISIBLE_CARDS -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.VISIBLE_CARDS))
                ScreenStudioRow.CAROUSEL_HERO_SCALE -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.HERO_SCALE))
                ScreenStudioRow.CAROUSEL_NEIGHBOR_SCALE -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.UNFOCUSED_SCALE))
                ScreenStudioRow.CAROUSEL_OVERLAP -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.OVERLAP_SPACING))
                ScreenStudioRow.CAROUSEL_TILT_ANGLE -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.TILT_ANGLE))
                ScreenStudioRow.CAROUSEL_TILT_DIRECTION -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.TILT_DIRECTION))
                ScreenStudioRow.CAROUSEL_CAMERA_PERSPECTIVE -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.CAMERA_PERSPECTIVE))
                ScreenStudioRow.CAROUSEL_CARD_ASPECT -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.CARD_ASPECT))
                ScreenStudioRow.CAROUSEL_SLAB_THICKNESS -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.SLAB_THICKNESS))
                ScreenStudioRow.CAROUSEL_STAGE_OFFSET -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.STAGE_OFFSET))
                ScreenStudioRow.CAROUSEL_REVERSE_SCROLL -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.REVERSE_SCROLL))
                ScreenStudioRow.CAROUSEL_INFINITE_LOOP -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.INFINITE_LOOP))
                ScreenStudioRow.CAROUSEL_FRICTION -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.MOMENTUM_FRICTION))
                ScreenStudioRow.GRID_COLUMNS -> c.copy(gridColumns = d.gridColumns)
                ScreenStudioRow.CARD_SIZE_SCALE -> c.copy(cardScalePercent = d.cardScalePercent)
                ScreenStudioRow.ITEM_SPACING -> c.copy(tileSpacingDp = d.tileSpacingDp)
                ScreenStudioRow.BOX_ART_ASPECT -> c.copy(boxArtAspect = d.boxArtAspect)
                ScreenStudioRow.BOX_ART_FIT -> c.copy(boxArtFitMode = d.boxArtFitMode)
                ScreenStudioRow.LIST_ROW_STYLE -> c.copy(listRowStyle = d.listRowStyle)
                ScreenStudioRow.LIST_ROW_DENSITY -> c.copy(listRowDensity = d.listRowDensity)
                ScreenStudioRow.SHOW_LIST_THUMBNAILS -> c.copy(showListThumbnails = d.showListThumbnails)
                ScreenStudioRow.GRID_SCROLL_BEHAVIOR -> c.copy(scrollBehavior = d.scrollBehavior)
                ScreenStudioRow.SCROLL_ANCHOR_MODE -> c.copy(scrollAnchorMode = d.scrollAnchorMode)
                ScreenStudioRow.WRAP_ROW_EDGES -> c.copy(wrapRowEdges = d.wrapRowEdges)
                ScreenStudioRow.CARD_FINISH -> c.copy(cardFinish = d.cardFinish, carouselConfig = c.carouselConfig.copy(cardFinish = dc.cardFinish))
                ScreenStudioRow.FOCUS_BORDER_STYLE -> c.copy(focusBorderStyle = d.focusBorderStyle, carouselConfig = c.carouselConfig.copy(cardBorderStyle = dc.cardBorderStyle))
                ScreenStudioRow.FOCUS_BORDER_SWEEP -> c.copy(animatedBorderLightSweep = d.animatedBorderLightSweep, carouselConfig = c.carouselConfig.copy(heroBorderLightSweep = dc.heroBorderLightSweep))
                ScreenStudioRow.BORDER_THICKNESS -> c.copy(borderThicknessDp = d.borderThicknessDp, carouselConfig = c.carouselConfig.copy(cardBorderThicknessDp = dc.cardBorderThicknessDp))
                ScreenStudioRow.CORNER_RADIUS -> c.copy(cornerRadiusDp = d.cornerRadiusDp, carouselConfig = c.carouselConfig.copy(cornerRadiusDp = dc.cornerRadiusDp))
                ScreenStudioRow.FOCUS_ZOOM_SCALE -> c.copy(focusZoomScale = d.focusZoomScale)
                ScreenStudioRow.DROP_SHADOW_DEPTH -> c.copy(cardDropShadowPercent = d.cardDropShadowPercent)
                ScreenStudioRow.FOCUS_TILT_3D -> c.copy(subtle3DTiltOnFocus = d.subtle3DTiltOnFocus)
                ScreenStudioRow.PLATFORM_ACCENT_GLOW -> c.copy(showAmbientTileGlow = d.showAmbientTileGlow)
                ScreenStudioRow.ACCENT_COLOR_SOURCE -> c.copy(accentColorSource = d.accentColorSource)
                ScreenStudioRow.TILE_ART_SOURCE -> c.copy(tileArtSource = d.tileArtSource)
                ScreenStudioRow.CLEAR_LOGO_OVERLAY -> c.copy(showClearLogoOverlayOnTiles = d.showClearLogoOverlayOnTiles)
                ScreenStudioRow.MISSING_ART_FALLBACK -> c.copy(missingArtFallback = d.missingArtFallback)
                ScreenStudioRow.MONOCHROME_UNFOCUSED -> c.copy(unfocusedMonochromeFade = d.unfocusedMonochromeFade, carouselConfig = c.carouselConfig.copy(monochromeFadeOuter = dc.monochromeFadeOuter))
                ScreenStudioRow.UNFOCUSED_DIM -> c.copy(unfocusedDimPercent = d.unfocusedDimPercent, carouselConfig = c.carouselConfig.copy(unfocusedDimPercent = dc.unfocusedDimPercent))
                ScreenStudioRow.CAROUSEL_PARALLAX -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.PARALLAX_DEPTH))
                ScreenStudioRow.CAROUSEL_REFLECTION -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.REFLECTION_SHADOW))
                ScreenStudioRow.CAROUSEL_SPECULAR_SHEEN -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.SPECULAR_SHEEN))
                ScreenStudioRow.CAROUSEL_OUTER_BLUR -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.OUTER_DEPTH_BLUR))
                ScreenStudioRow.CAROUSEL_ARTWORK_SCALE -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.ARTWORK_SCALE))
                ScreenStudioRow.DYNAMIC_BACKDROP -> c.copy(showDynamicBackdrop = d.showDynamicBackdrop)
                ScreenStudioRow.BACKDROP_MOTION -> c.copy(backdropMotionMode = d.backdropMotionMode)
                ScreenStudioRow.BACKDROP_DIM -> c.copy(backdropDimPercent = d.backdropDimPercent)
                ScreenStudioRow.BACKDROP_BLUR -> c.copy(backdropBlurDp = d.backdropBlurDp)
                ScreenStudioRow.STAGE_VIGNETTE -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.STAGE_VIGNETTE))
                ScreenStudioRow.EDGE_FADE -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.EDGE_FADE))
                ScreenStudioRow.IDLE_ART_CYCLE -> c.copy(idleScreenshotCycle = d.idleScreenshotCycle)
                ScreenStudioRow.FOCUS_ANIMATION -> c.copy(focusAnimation = d.focusAnimation)
                ScreenStudioRow.CAROUSEL_ANIMATION_STYLE -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.ANIMATION_STYLE))
                ScreenStudioRow.CAROUSEL_IDLE_EFFECT -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.IDLE_EFFECT))
                ScreenStudioRow.ANIMATION_SPEED -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.ANIMATION_SPEED))
                ScreenStudioRow.FOLDER_TRANSITION -> c.copy(folderTransition = d.folderTransition)
                ScreenStudioRow.TILE_TAP_BEHAVIOR -> c.copy(tileTapBehavior = d.tileTapBehavior)
                ScreenStudioRow.SHOW_HEADER_BAR -> c.copy(showFolderHeaderBar = d.showFolderHeaderBar)
                ScreenStudioRow.SHOW_GAME_COUNT_BADGES -> c.copy(showGameCountBadges = d.showGameCountBadges, carouselConfig = c.carouselConfig.copy(showHeroGameCount = dc.showHeroGameCount))
                ScreenStudioRow.SHOW_POSITION_COUNTER -> c.copy(showPositionCounter = d.showPositionCounter)
                ScreenStudioRow.SHOW_CONTROLLER_HINTS -> c.copy(showControllerHints = d.showControllerHints)
                ScreenStudioRow.SHOW_RECENTLY_PLAYED -> c.copy(showRecentlyPlayedShelf = d.showRecentlyPlayedShelf)
                ScreenStudioRow.SHOW_SORT_FILTER_CHIP -> c.copy(showSortFilterChip = d.showSortFilterChip)
                ScreenStudioRow.SHOW_ALPHABET_RAIL -> c.copy(showAlphabetRail = d.showAlphabetRail)
                ScreenStudioRow.TITLE_DISPLAY_MODE -> c.copy(titleDisplayMode = d.titleDisplayMode)
                ScreenStudioRow.LONG_TITLE_MODE -> c.copy(longTitleMode = d.longTitleMode)
                ScreenStudioRow.TITLE_FONT_SCALE -> c.copy(titleFontScalePercent = d.titleFontScalePercent)
                ScreenStudioRow.BADGE_VISIBILITY -> c.copy(badgeVisibilityMode = d.badgeVisibilityMode)
                ScreenStudioRow.BADGE_CORNER -> c.copy(badgeCornerPlacement = d.badgeCornerPlacement)
                ScreenStudioRow.SHOW_SYNOPSIS -> c.copy(showSynopsisInPane = d.showSynopsisInPane)
                ScreenStudioRow.METADATA_HEADER_STYLE -> c.copy(metadataHeaderStyle = d.metadataHeaderStyle)
                ScreenStudioRow.SHOW_PLAYTIME_RA_STATS -> c.copy(showPlaytimeAndRaStats = d.showPlaytimeAndRaStats)
                ScreenStudioRow.SHOW_STATUS_ROMM_BADGES -> c.copy(showStatusBadges = d.showStatusBadges)
                ScreenStudioRow.SHOW_RATING_YEAR -> c.copy(showRatingYearPill = d.showRatingYearPill)
                ScreenStudioRow.SHOW_RA_PROGRESS -> c.copy(showRaProgressBadge = d.showRaProgressBadge)
                ScreenStudioRow.SHOW_MULTI_DISC -> c.copy(showMultiDiscBadge = d.showMultiDiscBadge)
                ScreenStudioRow.SHOW_EMULATOR_PILL -> c.copy(showEmulatorPill = d.showEmulatorPill)
                ScreenStudioRow.SHOW_CONSOLE_SPECS -> c.copy(showConsoleSpecsAndYear = d.showConsoleSpecsAndYear)
                ScreenStudioRow.CAROUSEL_HERO_TITLE -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.SHOW_HERO_CONSOLE_TITLE))
                ScreenStudioRow.CAROUSEL_POSITION_INDICATOR -> c.copy(carouselConfig = c.carouselConfig.resetControl(CarouselControlId.POSITION_INDICATOR))
                else -> c
            }
        }.copy(statusBanner = "Reset ${row.label} to default")
    }

    fun copyToOtherProfile(state: UnifiedScreenStudioUiState): UnifiedScreenStudioUiState {
        val current = state.activeDraftConfig
        return if (state.activeProfileSingleScreen) {
            state.copy(draftDualConfig = current, statusBanner = "Copied Single-Screen → Dual-Screen")
        } else {
            state.copy(draftSingleConfig = current, statusBanner = "Copied Dual-Screen → Single-Screen")
        }
    }

    fun clearActiveConsoleOverride(state: UnifiedScreenStudioUiState): UnifiedScreenStudioUiState {
        val key = state.activeOverrideKey ?: return state
        return state.copy(
            draftOverrides = state.draftOverrides - key,
            statusBanner = "Cleared per-console override"
        )
    }

    fun valueLabel(state: UnifiedScreenStudioUiState, row: ScreenStudioRow): String {
        val c = state.activeDraftConfig
        val cc = c.carouselConfig
        return when (row) {
            ScreenStudioRow.PROFILE_SELECTOR -> if (state.activeProfileSingleScreen) "Single-Screen" else "Dual-Screen"
            ScreenStudioRow.CONSOLE_OVERRIDE_SCOPE -> {
                val id = state.overrideConsoleId
                if (id == null) "All Consoles (Global)"
                else state.availableOverrideConsoles.firstOrNull { it.first == id }?.second ?: id.uppercase()
            }
            ScreenStudioRow.STARTER_PRESET -> {
                LibraryScreenStarterPreset.entries.firstOrNull {
                    LibraryScreenCustomizationConfig.forStarterPreset(it, state.scope, state.activeProfileSingleScreen) == c
                }?.label ?: "Custom"
            }
            ScreenStudioRow.VIEW_ENGINE -> c.viewEngine.label
            ScreenStudioRow.METADATA_PLACEMENT -> c.metadataPlacement.label
            ScreenStudioRow.METADATA_PANE_SIDE -> c.metadataPaneSide.label
            ScreenStudioRow.METADATA_PANE_WIDTH -> "${(c.splitLeftPaneWeight * 100).roundToInt()}%"
            ScreenStudioRow.METADATA_ART_HEIGHT -> "${(c.artMetadataHeightSplit * 100).roundToInt()}%"
            ScreenStudioRow.OUTER_MARGIN -> "${c.outerMarginDp.roundToInt()} dp"
            ScreenStudioRow.CONSOLE_SORT_ORDER -> c.consoleSortOrder.label
            ScreenStudioRow.SMART_FOLDERS_PLACEMENT -> c.smartFoldersPlacement.label
            ScreenStudioRow.TOP_HUB_BAR_MODE -> c.topHubBarMode.label
            ScreenStudioRow.DUAL_SCREEN_COMPANION_MODE -> c.dualScreenCompanionMode.label

            ScreenStudioRow.CAROUSEL_ORIENTATION -> cc.orientationMode.label
            ScreenStudioRow.CAROUSEL_VISIBLE_CARDS -> "${cc.visibleCardCount}"
            ScreenStudioRow.CAROUSEL_HERO_SCALE -> "${(cc.heroScale * 100).roundToInt()}%"
            ScreenStudioRow.CAROUSEL_NEIGHBOR_SCALE -> "${(cc.unfocusedScale * 100).roundToInt()}%"
            ScreenStudioRow.CAROUSEL_OVERLAP -> "${cc.overlapPercent.roundToInt()}%"
            ScreenStudioRow.CAROUSEL_TILT_ANGLE -> "${cc.tiltAngleDegrees.roundToInt()}°"
            ScreenStudioRow.CAROUSEL_TILT_DIRECTION -> cc.tiltDirection.label
            ScreenStudioRow.CAROUSEL_CAMERA_PERSPECTIVE -> "${cc.cameraPerspectivePercent}%"
            ScreenStudioRow.CAROUSEL_CARD_ASPECT -> cc.cardAspect.label
            ScreenStudioRow.CAROUSEL_SLAB_THICKNESS -> "${cc.slabThicknessDp.roundToInt()} dp"
            ScreenStudioRow.CAROUSEL_STAGE_OFFSET -> "${cc.stageOffsetDp.roundToInt()} dp"
            ScreenStudioRow.CAROUSEL_REVERSE_SCROLL -> if (cc.reverseScroll) "On" else "Off"
            ScreenStudioRow.CAROUSEL_INFINITE_LOOP -> if (cc.infiniteLoop) "Loop" else "Stop"
            ScreenStudioRow.CAROUSEL_FRICTION -> "${"%.1f".format(cc.momentumFriction)}x"

            ScreenStudioRow.GRID_COLUMNS -> "${c.gridColumns} Cols"
            ScreenStudioRow.CARD_SIZE_SCALE -> "${c.cardScalePercent}%"
            ScreenStudioRow.ITEM_SPACING -> "${c.tileSpacingDp.roundToInt()} dp"
            ScreenStudioRow.BOX_ART_ASPECT -> c.boxArtAspect.label
            ScreenStudioRow.BOX_ART_FIT -> c.boxArtFitMode.label
            ScreenStudioRow.LIST_ROW_STYLE -> c.listRowStyle.label
            ScreenStudioRow.LIST_ROW_DENSITY -> c.listRowDensity.label
            ScreenStudioRow.SHOW_LIST_THUMBNAILS -> if (c.showListThumbnails) "On" else "Off"
            ScreenStudioRow.GRID_SCROLL_BEHAVIOR -> c.scrollBehavior.label
            ScreenStudioRow.SCROLL_ANCHOR_MODE -> c.scrollAnchorMode.label
            ScreenStudioRow.WRAP_ROW_EDGES -> if (c.wrapRowEdges) "On" else "Off"

            ScreenStudioRow.CARD_FINISH -> c.cardFinish.label
            ScreenStudioRow.FOCUS_BORDER_STYLE -> c.focusBorderStyle.label
            ScreenStudioRow.FOCUS_BORDER_SWEEP -> if (c.animatedBorderLightSweep) "On" else "Off"
            ScreenStudioRow.BORDER_THICKNESS -> "${"%.1f".format(c.borderThicknessDp)} dp"
            ScreenStudioRow.CORNER_RADIUS -> "${c.cornerRadiusDp.roundToInt()} dp"
            ScreenStudioRow.FOCUS_ZOOM_SCALE -> "${(c.focusZoomScale * 100).roundToInt()}%"
            ScreenStudioRow.DROP_SHADOW_DEPTH -> "${c.cardDropShadowPercent}%"
            ScreenStudioRow.FOCUS_TILT_3D -> if (c.subtle3DTiltOnFocus) "On" else "Off"
            ScreenStudioRow.PLATFORM_ACCENT_GLOW -> if (c.showAmbientTileGlow) "On" else "Off"
            ScreenStudioRow.ACCENT_COLOR_SOURCE -> c.accentColorSource.label
            ScreenStudioRow.TILE_ART_SOURCE -> c.tileArtSource.label
            ScreenStudioRow.CLEAR_LOGO_OVERLAY -> if (c.showClearLogoOverlayOnTiles) "On" else "Off"
            ScreenStudioRow.MISSING_ART_FALLBACK -> c.missingArtFallback.label
            ScreenStudioRow.MONOCHROME_UNFOCUSED -> if (c.unfocusedMonochromeFade) "On" else "Off"
            ScreenStudioRow.UNFOCUSED_DIM -> "${c.unfocusedDimPercent}%"
            ScreenStudioRow.CAROUSEL_PARALLAX -> "${cc.parallaxDepthDp.roundToInt()} dp"
            ScreenStudioRow.CAROUSEL_REFLECTION -> "${cc.reflectionShadowPercent}%"
            ScreenStudioRow.CAROUSEL_SPECULAR_SHEEN -> if (cc.activeSpecularSheen) "On" else "Off"
            ScreenStudioRow.CAROUSEL_OUTER_BLUR -> if (cc.outerDepthBlur) "On" else "Off"
            ScreenStudioRow.CAROUSEL_ARTWORK_SCALE -> "${cc.artworkScalePercent}%"

            ScreenStudioRow.DYNAMIC_BACKDROP -> if (c.showDynamicBackdrop) "On" else "Off"
            ScreenStudioRow.BACKDROP_MOTION -> c.backdropMotionMode.label
            ScreenStudioRow.BACKDROP_DIM -> "${c.backdropDimPercent}%"
            ScreenStudioRow.BACKDROP_BLUR -> "${c.backdropBlurDp.roundToInt()} dp"
            ScreenStudioRow.STAGE_VIGNETTE -> "${cc.stageVignettePercent}%"
            ScreenStudioRow.EDGE_FADE -> "${cc.edgeFadePercent}%"
            ScreenStudioRow.IDLE_ART_CYCLE -> if (c.idleScreenshotCycle) "On" else "Off"

            ScreenStudioRow.FOCUS_ANIMATION -> c.focusAnimation.label
            ScreenStudioRow.CAROUSEL_ANIMATION_STYLE -> cc.animationStyle.label
            ScreenStudioRow.CAROUSEL_IDLE_EFFECT -> cc.idleEffect.label
            ScreenStudioRow.ANIMATION_SPEED -> "${"%.1f".format(cc.animationSpeed)}x"
            ScreenStudioRow.FOLDER_TRANSITION -> c.folderTransition.label
            ScreenStudioRow.TILE_TAP_BEHAVIOR -> c.tileTapBehavior.label

            ScreenStudioRow.SHOW_HEADER_BAR -> if (c.showFolderHeaderBar) "On" else "Off"
            ScreenStudioRow.SHOW_GAME_COUNT_BADGES -> if (c.showGameCountBadges) "On" else "Off"
            ScreenStudioRow.SHOW_POSITION_COUNTER -> if (c.showPositionCounter) "On" else "Off"
            ScreenStudioRow.SHOW_CONTROLLER_HINTS -> if (c.showControllerHints) "On" else "Off"
            ScreenStudioRow.SHOW_RECENTLY_PLAYED -> if (c.showRecentlyPlayedShelf) "On" else "Off"
            ScreenStudioRow.SHOW_SORT_FILTER_CHIP -> if (c.showSortFilterChip) "On" else "Off"
            ScreenStudioRow.SHOW_ALPHABET_RAIL -> if (c.showAlphabetRail) "On" else "Off"
            ScreenStudioRow.TITLE_DISPLAY_MODE -> c.titleDisplayMode.label
            ScreenStudioRow.LONG_TITLE_MODE -> c.longTitleMode.label
            ScreenStudioRow.TITLE_FONT_SCALE -> "${c.titleFontScalePercent}%"
            ScreenStudioRow.BADGE_VISIBILITY -> c.badgeVisibilityMode.label
            ScreenStudioRow.BADGE_CORNER -> c.badgeCornerPlacement.label
            ScreenStudioRow.SHOW_SYNOPSIS -> if (c.showSynopsisInPane) "On" else "Off"
            ScreenStudioRow.METADATA_HEADER_STYLE -> c.metadataHeaderStyle.label
            ScreenStudioRow.SHOW_PLAYTIME_RA_STATS -> if (c.showPlaytimeAndRaStats) "On" else "Off"
            ScreenStudioRow.SHOW_STATUS_ROMM_BADGES -> if (c.showStatusBadges) "On" else "Off"
            ScreenStudioRow.SHOW_RATING_YEAR -> if (c.showRatingYearPill) "On" else "Off"
            ScreenStudioRow.SHOW_RA_PROGRESS -> if (c.showRaProgressBadge) "On" else "Off"
            ScreenStudioRow.SHOW_MULTI_DISC -> if (c.showMultiDiscBadge) "On" else "Off"
            ScreenStudioRow.SHOW_EMULATOR_PILL -> if (c.showEmulatorPill) "On" else "Off"
            ScreenStudioRow.SHOW_CONSOLE_SPECS -> if (c.showConsoleSpecsAndYear) "On" else "Off"
            ScreenStudioRow.CAROUSEL_HERO_TITLE -> if (cc.showHeroConsoleTitle) "On" else "Off"
            ScreenStudioRow.CAROUSEL_POSITION_INDICATOR -> cc.positionIndicator.label
            else -> ""
        }
    }

    private fun <T : Enum<T>> cycleEnum(current: T, entries: List<T>, delta: Int): T {
        val next = ((current.ordinal + delta) % entries.size + entries.size) % entries.size
        return entries[next]
    }

    private fun stepFloat(current: Float, delta: Float, min: Float, max: Float): Float =
        (((current + delta).coerceIn(min, max)) * 100f).roundToInt() / 100f
}
