package com.kvn92.arcds.data.model

import com.kvn92.arcds.core.json.SimpleJson

/**
 * Provider resolution priority used by [com.kvn92.arcds.data.remote.impl.LayeredArtworkScraper].
 */
enum class ScraperProviderOrder(val label: String, val summary: String) {
    LAUNCHBOX_PRIMARY(
        label = "LaunchBox First",
        summary = "Zero-key LaunchBox GamesDB first, then ScreenScraper, SteamGridDB, and Libretro."
    ),
    SCREENSCRAPER_PRIMARY(
        label = "ScreenScraper First",
        summary = "ScreenScraper API first, falling back to LaunchBox GamesDB, SteamGridDB, and Libretro."
    ),
    STEAMGRIDDB_PRIMARY(
        label = "SteamGridDB First",
        summary = "SteamGridDB grids/logos/heroes first, then LaunchBox GamesDB for 3D box faces and info."
    ),
    LAUNCHBOX_ONLY(
        label = "LaunchBox Only",
        summary = "Only use LaunchBox GamesDB and local ES-DE media (zero external API accounts)."
    );

    companion object {
        fun fromStored(raw: String?): ScraperProviderOrder =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LAUNCHBOX_PRIMARY
    }
}

/**
 * Region tie-breaking priority for LaunchBox GamesDB media selection.
 */
enum class LaunchBoxRegionPriority(val label: String, val preferredOrder: List<String>) {
    ROM_TAG_THEN_NA(
        label = "ROM Tag → NA",
        preferredOrder = listOf("North America", "United States", "World", "Europe", "Japan")
    ),
    NORTH_AMERICA(
        label = "North America",
        preferredOrder = listOf("North America", "United States", "World", "Europe", "Japan")
    ),
    WORLD(
        label = "World",
        preferredOrder = listOf("World", "North America", "United States", "Europe", "Japan")
    ),
    EUROPE(
        label = "Europe",
        preferredOrder = listOf("Europe", "United Kingdom", "World", "North America", "United States", "Japan")
    ),
    JAPAN(
        label = "Japan",
        preferredOrder = listOf("Japan", "World", "North America", "United States", "Europe")
    );

    companion object {
        fun fromStored(raw: String?): LaunchBoxRegionPriority =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ROM_TAG_THEN_NA
    }
}

/**
 * Complete user configuration for LaunchBox GamesDB zero-key scraping and media selection.
 * Persisted as JSON in DataStore and backed up cleanly via [SimpleJson].
 */
data class LaunchBoxScraperConfig(
    val providerOrder: ScraperProviderOrder = ScraperProviderOrder.LAUNCHBOX_PRIMARY,
    val regionPriority: LaunchBoxRegionPriority = LaunchBoxRegionPriority.ROM_TAG_THEN_NA,
    val autoSyncCatalog: Boolean = true,
    val boxFront: Boolean = true,
    val boxReconstructedFallback: Boolean = true,
    val boxFanartFallback: Boolean = true,
    val boxBack: Boolean = true,
    val boxSpine: Boolean = true,
    val boxFullWrapAutoSlice: Boolean = true,
    val box3d: Boolean = true,
    val clearLogoAndMarquee: Boolean = true,
    val cartAndDisc: Boolean = true,
    val fanartBackground: Boolean = true,
    val gameplayScreenshot: Boolean = true,
    val titleScreenshot: Boolean = true,
    val bannerAndFlyer: Boolean = true,
    val richTextMetadata: Boolean = true
) {
    fun toJson(): String = buildString {
        append('{')
        append("\"providerOrder\":\"").append(providerOrder.name).append("\",")
        append("\"regionPriority\":\"").append(regionPriority.name).append("\",")
        append("\"autoSyncCatalog\":").append(autoSyncCatalog).append(',')
        append("\"boxFront\":").append(boxFront).append(',')
        append("\"boxReconstructedFallback\":").append(boxReconstructedFallback).append(',')
        append("\"boxFanartFallback\":").append(boxFanartFallback).append(',')
        append("\"boxBack\":").append(boxBack).append(',')
        append("\"boxSpine\":").append(boxSpine).append(',')
        append("\"boxFullWrapAutoSlice\":").append(boxFullWrapAutoSlice).append(',')
        append("\"box3d\":").append(box3d).append(',')
        append("\"clearLogoAndMarquee\":").append(clearLogoAndMarquee).append(',')
        append("\"cartAndDisc\":").append(cartAndDisc).append(',')
        append("\"fanartBackground\":").append(fanartBackground).append(',')
        append("\"gameplayScreenshot\":").append(gameplayScreenshot).append(',')
        append("\"titleScreenshot\":").append(titleScreenshot).append(',')
        append("\"bannerAndFlyer\":").append(bannerAndFlyer).append(',')
        append("\"richTextMetadata\":").append(richTextMetadata)
        append('}')
    }

    val enabledMediaCount: Int
        get() = listOf(
            boxFront,
            boxBack,
            boxSpine,
            boxFullWrapAutoSlice,
            box3d,
            clearLogoAndMarquee,
            cartAndDisc,
            fanartBackground,
            gameplayScreenshot,
            titleScreenshot,
            bannerAndFlyer
        ).count { it }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromJson(raw: String?): LaunchBoxScraperConfig {
            if (raw.isNullOrBlank()) return LaunchBoxScraperConfig()
            val map = runCatching { SimpleJson.parse(raw) as? Map<String, Any?> }.getOrNull()
                ?: return LaunchBoxScraperConfig()
            fun b(key: String, def: Boolean): Boolean = (map[key] as? Boolean) ?: def
            return LaunchBoxScraperConfig(
                providerOrder = ScraperProviderOrder.fromStored(map["providerOrder"] as? String),
                regionPriority = LaunchBoxRegionPriority.fromStored(map["regionPriority"] as? String),
                autoSyncCatalog = b("autoSyncCatalog", true),
                boxFront = b("boxFront", true),
                boxReconstructedFallback = b("boxReconstructedFallback", true),
                boxFanartFallback = b("boxFanartFallback", true),
                boxBack = b("boxBack", true),
                boxSpine = b("boxSpine", true),
                boxFullWrapAutoSlice = b("boxFullWrapAutoSlice", true),
                box3d = b("box3d", true),
                clearLogoAndMarquee = b("clearLogoAndMarquee", true),
                cartAndDisc = b("cartAndDisc", true),
                fanartBackground = b("fanartBackground", true),
                gameplayScreenshot = b("gameplayScreenshot", true),
                titleScreenshot = b("titleScreenshot", true),
                bannerAndFlyer = b("bannerAndFlyer", true),
                richTextMetadata = b("richTextMetadata", true)
            )
        }
    }
}

/**
 * Single media asset entry parsed from LaunchBox `Metadata.xml` `<GameImage>`.
 */
data class LaunchBoxImageEntry(
    val fileName: String,
    val type: String,
    val region: String? = null
) {
    val fullUrl: String
        get() = if (fileName.startsWith("http://", ignoreCase = true) ||
            fileName.startsWith("https://", ignoreCase = true)
        ) {
            fileName
        } else {
            "$LAUNCHBOX_IMAGES_BASE_URL/${fileName.trimStart('/')}"
        }

    companion object {
        const val LAUNCHBOX_IMAGES_BASE_URL = "https://images.launchbox-app.com"
    }
}

/**
 * Compact LaunchBox game catalog record stored per-console in local JSONL shards.
 */
data class LaunchBoxCandidateGame(
    val databaseId: Int,
    val name: String,
    val platform: String,
    val alternateNames: List<String> = emptyList(),
    val overview: String? = null,
    val releaseYear: Int? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val genres: String? = null,
    val maxPlayers: String? = null,
    val rating: Float? = null,
    val images: List<LaunchBoxImageEntry> = emptyList()
)

/**
 * Selectable slot inside the per-game LaunchBox Media Picker.
 */
enum class LaunchBoxMediaSlot(val label: String, val esdeMediaType: String) {
    BOX_FRONT("Front Cover", "covers"),
    BOX_BACK("Back Cover", "backcovers"),
    BOX_SPINE("Spine", "spines"),
    BOX_FULL("Full Wrap", "covers"),
    BOX_3D("3D Box", "3dboxes"),
    CLEAR_LOGO("Clear Logo", "marquees"),
    CART_DISC("Cart / Disc", "physicalmedia"),
    HERO_BG("Background", "fanart"),
    SCREENSHOT("Screenshot", "screenshots"),
    TITLE_SCREEN("Title Screen", "titlescreens"),
    BANNER("Banner / Flyer", "marquees")
}

/**
 * Resolved best remote URLs + metadata from a [LaunchBoxCandidateGame] respecting [LaunchBoxScraperConfig].
 */
data class LaunchBoxResolvedMedia(
    val databaseId: Int,
    val boxFrontUrl: String? = null,
    val boxBackUrl: String? = null,
    val boxSpineUrl: String? = null,
    val boxFullUrl: String? = null,
    val box3dUrl: String? = null,
    val clearLogoUrl: String? = null,
    val cartDiscUrl: String? = null,
    val heroBackgroundUrl: String? = null,
    val screenshotUrl: String? = null,
    val titleScreenUrl: String? = null,
    val bannerUrl: String? = null,
    val synopsis: String? = null,
    val releaseYear: Int? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val genre: String? = null,
    val players: String? = null,
    val rating: Float? = null
)
