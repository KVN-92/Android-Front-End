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
    val videoPreview: Boolean = true,
    val directVideosOnlyLowRam: Boolean = false,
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
        append("\"videoPreview\":").append(videoPreview).append(',')
        append("\"directVideosOnlyLowRam\":").append(directVideosOnlyLowRam).append(',')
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
            bannerAndFlyer,
            videoPreview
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
                videoPreview = b("videoPreview", true),
                directVideosOnlyLowRam = b("directVideosOnlyLowRam", false),
                richTextMetadata = b("richTextMetadata", true)
            )
        }
    }
}

/**
 * Pure-Kotlin normalizer and classifier for LaunchBox `<VideoURL>` / `<ThemeVideoURL>` and
 * direct video preview stream URLs (zero Android imports for JVM unit testing).
 */
object LaunchBoxVideoUrlParser {
    const val LAUNCHBOX_VIDEOS_BASE_URL = "https://videos.launchbox-app.com"
    private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "m4v", "mkv")
    private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val YOUTUBE_WATCH_V_REGEX = Regex("""(?:youtube\.com|m\.youtube\.com|music\.youtube\.com|www\.youtube\.com)/watch\?(?:[^#]*&)?v=([A-Za-z0-9_-]{11})(?:[&#]|$)""", RegexOption.IGNORE_CASE)
    private val YOUTUBE_PATH_REGEX = Regex("""(?:youtu\.be|youtube\.com/embed|youtube-nocookie\.com/embed|youtube\.com/shorts|youtube\.com/v)/([A-Za-z0-9_-]{11})(?:[/?#&]|$)""", RegexOption.IGNORE_CASE)

    fun extractYouTubeVideoId(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val match = YOUTUBE_WATCH_V_REGEX.find(trimmed) ?: YOUTUBE_PATH_REGEX.find(trimmed) ?: return null
        val candidate = match.groupValues.getOrNull(1) ?: return null
        return candidate.takeIf { YOUTUBE_ID_REGEX.matches(it) }
    }

    fun isYouTubeUrl(raw: String?): Boolean = extractYouTubeVideoId(raw) != null

    fun youTubeThumbnailUrl(raw: String?): String? =
        extractYouTubeVideoId(raw)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    fun isDirectVideoStreamUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()
        val hasSupportedScheme = lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("file://") ||
            lower.startsWith("content://")
        if (!hasSupportedScheme) return false
        val pathOnly = lower.substringBefore('#').substringBefore('?')
        val ext = pathOnly.substringAfterLast('.', "")
        if (ext in VIDEO_EXTENSIONS) return true
        return "screenscraper.fr" in lower && "media=video" in lower
    }

    fun normalizeVideoUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        extractYouTubeVideoId(trimmed)?.let { id ->
            return "https://www.youtube.com/watch?v=$id"
        }
        val lower = trimmed.lowercase()
        val candidate = if (lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("file://") ||
            lower.startsWith("content://")
        ) {
            trimmed
        } else {
            val ext = trimmed.substringBefore('#').substringBefore('?').substringAfterLast('.', "").lowercase()
            if (ext in VIDEO_EXTENSIONS) {
                "$LAUNCHBOX_VIDEOS_BASE_URL/${trimmed.trimStart('/')}"
            } else {
                return null
            }
        }
        val candidateLower = candidate.lowercase()
        return when {
            candidateLower.startsWith("file://") || candidateLower.startsWith("content://") -> candidate
            isDirectVideoStreamUrl(candidate) -> candidate
            else -> null
        }
    }
}

/**
 * Pure-Kotlin priority selector that prefers zero-WebView local files and direct MP4/WebM
 * streams (ES-DE local snaps, LaunchBox `<ThemeVideoURL>`, ScreenScraper MP4) ahead of YouTube
 * URLs while keeping YouTube trailers enabled unless [allowYouTube] is false.
 */
object VideoPreviewUrlResolver {
    fun pickPreferredVideoUrl(
        candidates: List<String?>,
        allowYouTube: Boolean = true
    ): String? {
        val normalized = candidates.mapNotNull { LaunchBoxVideoUrlParser.normalizeVideoUrl(it) }
        if (normalized.isEmpty()) return null
        normalized.firstOrNull {
            it.startsWith("file://", ignoreCase = true) || it.startsWith("content://", ignoreCase = true)
        }?.let { return it }
        normalized.firstOrNull {
            !LaunchBoxVideoUrlParser.isYouTubeUrl(it) && LaunchBoxVideoUrlParser.isDirectVideoStreamUrl(it)
        }?.let { return it }
        if (!allowYouTube) return null
        return normalized.firstOrNull { LaunchBoxVideoUrlParser.isYouTubeUrl(it) }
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
    val videoUrl: String? = null,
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
    BANNER("Banner / Flyer", "marquees"),
    VIDEO_PREVIEW("Video Preview", "videos")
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
    val videoPreviewUrl: String? = null,
    val synopsis: String? = null,
    val releaseYear: Int? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val genre: String? = null,
    val players: String? = null,
    val rating: Float? = null
)
