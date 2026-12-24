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
enum class LocalArtSlot(val keyPrefix: String, val label: String) {
    BOX_ART("custom_box", "Box Art"),
    HERO_ART("custom_hero", "Hero Banner"),
    CLEAR_LOGO("custom_logo", "Clear Logo")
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
