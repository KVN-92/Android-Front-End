package com.kvn92.androidfrontend.data.model

/**
 * Built-in console visual theme packs applied strictly inside `ui/theme/`.
 */
enum class ConsoleThemePack(val displayName: String, val tagline: String) {
    OBSIDIAN_GLASS("Obsidian Glass", "Deep obsidian glass & subtle blue-violet silk waves"),
    XMB_SILK_WAVE("XMB Silk Wave", "Flowing luminous ribbons over deep twilight sapphire"),
    HANDHELD_MINIMAL("Handheld Minimal", "Clean matte slate with crisp focus contrast"),
    RETRO_CRT_GLOW("Retro CRT Glow", "Phosphor accents with subtle scanline texture"),
    OLED_PITCH_BLACK("OLED Pitch Black", "True #000000 canvas for OLED battery & contrast")
}

/**
 * Procedural UI sound packs synthesized at runtime inside `ui/audio/`.
 */
enum class UiSoundPack(val displayName: String, val description: String) {
    OBSIDIAN_TACTILE("Obsidian Tactile", "Crisp, modern console micro-clicks"),
    GLASS_CHIME("Glass Chime", "Soft airy harmonics inspired by glass OS menus"),
    RETRO_CLICK("Retro Click", "Snappy 16-bit style arcade ticks"),
    MUTED("Mute", "Disable all UI navigation sounds")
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
 * Hero Stage display mode on the Home screen.
 */
enum class HeroStageMode(val displayName: String) {
    FULL("Full"),
    COMPACT("Compact"),
    HIDDEN("Hidden")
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
 * Active tab inside the Left Blade overlay (swapped via LT/RT or swipe).
 */
enum class LeftBladeTab(val label: String) {
    PAGES("Pages"),
    QUICK_SETTINGS("Quick Settings")
}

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
 * Pure Kotlin layout calculator for the Apps 5x3 scaling grid (testable on JVM).
 */
object AppsGridLayoutMath {
    const val COLUMNS = 5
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
        innerPaddingDp: Float = 4f
    ): AppsGridMetrics {
        val rawTileHeight =
            (viewportHeightDp - innerPaddingDp * 2f - spacingDp * (VISIBLE_ROWS - 1)) / VISIBLE_ROWS
        val tileHeightDp = rawTileHeight.coerceAtLeast(52f)
        val iconBoxDp = (tileHeightDp * 0.46f).coerceIn(30f, 64f)
        val iconDp = iconBoxDp * 0.84f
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
 * Computed sizing metrics ensuring the Games detail view displays a full 4x3 grid with zero cut-off rows.
 */
data class GamesGridMetrics(
    val columns: Int,
    val visibleRows: Int,
    val tileHeightDp: Float,
    val footerHeightDp: Float,
    val artHeightDp: Float
)

/**
 * Pure Kotlin layout calculator for the Games 4x3 paged scaling grid (testable on JVM).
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
        val tileHeightDp = rawTileHeight.coerceAtLeast(78f)
        val safeFooter = footerHeightDp.coerceAtMost(tileHeightDp * 0.42f)
        val artHeightDp = (tileHeightDp - safeFooter).coerceAtLeast(40f)
        return GamesGridMetrics(
            columns = COLUMNS,
            visibleRows = VISIBLE_ROWS,
            tileHeightDp = tileHeightDp,
            footerHeightDp = safeFooter,
            artHeightDp = artHeightDp
        )
    }
}


