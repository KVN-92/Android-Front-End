package com.kvn92.androidfrontend.core.system

/**
 * Parsed metadata entry from an ES-DE `gamelist.xml` file.
 * Pure Kotlin (zero Android imports) so JVM unit tests run cleanly.
 */
data class EsdeGamelistEntry(
    val path: String,
    val name: String? = null,
    val description: String? = null,
    val releaseYear: Int? = null,
    val imagePath: String? = null,
    val marqueePath: String? = null,
    val fanartPath: String? = null,
    val videoPath: String? = null,
    val manualPath: String? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val genre: String? = null,
    val players: String? = null,
    val rating: Float? = null
)

/**
 * Tolerant pure-Kotlin parser for ES-DE / EmulationStation `gamelist.xml` files.
 */
object EsdeGamelistParser {
    private val GAME_BLOCK_REGEX = Regex("""<game\b[^>]*>(.*?)</game>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val CDATA_REGEX = Regex("""<!\[CDATA\[(.*?)]]>""", RegexOption.DOT_MATCHES_ALL)
    private val NUMERIC_ENTITY_REGEX = Regex("""&#(x?[0-9a-fA-F]+);""")
    private val YEAR_REGEX = Regex("""\b(19[7-9]\d|20[0-3]\d)\b""")
    private val AUTO_DESCRIPTION_REGEX = Regex("""^.+\s+ROM\s+•\s+.+$""")

    fun parse(xmlText: String): List<EsdeGamelistEntry> {
        if (xmlText.isBlank() || !xmlText.contains("<game", ignoreCase = true)) {
            return emptyList()
        }
        val entries = mutableListOf<EsdeGamelistEntry>()
        for (match in GAME_BLOCK_REGEX.findAll(xmlText)) {
            val block = match.groupValues[1]
            val path = extractTag(block, "path")?.takeIf { it.isNotBlank() } ?: continue
            val name = extractTag(block, "name")?.takeIf { it.isNotBlank() }
            val description = extractTag(block, "desc")?.takeIf { it.isNotBlank() }
            val releaseYear = parseReleaseYear(extractTag(block, "releasedate"))
            val imagePath = extractTag(block, "image")?.takeIf { it.isNotBlank() }
            val marqueePath = extractTag(block, "marquee")?.takeIf { it.isNotBlank() }
            val fanartPath = extractTag(block, "fanart")?.takeIf { it.isNotBlank() }
            val videoPath = extractTag(block, "video")?.takeIf { it.isNotBlank() }
            val manualPath = extractTag(block, "manual")?.takeIf { it.isNotBlank() }
            val developer = extractTag(block, "developer")?.takeIf { it.isNotBlank() }
            val publisher = extractTag(block, "publisher")?.takeIf { it.isNotBlank() }
            val genre = extractTag(block, "genre")?.takeIf { it.isNotBlank() }
            val players = extractTag(block, "players")?.takeIf { it.isNotBlank() }
            val rating = parseNormalizedRating(extractTag(block, "rating"))

            entries.add(
                EsdeGamelistEntry(
                    path = path,
                    name = name,
                    description = description,
                    releaseYear = releaseYear,
                    imagePath = imagePath,
                    marqueePath = marqueePath,
                    fanartPath = fanartPath,
                    videoPath = videoPath,
                    manualPath = manualPath,
                    developer = developer,
                    publisher = publisher,
                    genre = genre,
                    players = players,
                    rating = rating
                )
            )
        }
        return entries
    }

    fun parseReleaseYear(rawDate: String?): Int? {
        if (rawDate.isNullOrBlank()) return null
        val trimmed = rawDate.trim()
        if (trimmed.length >= 4 && trimmed.take(4).all { it.isDigit() }) {
            val year = trimmed.take(4).toIntOrNull()
            if (year != null && year in 1970..2035) return year
        }
        val match = YEAR_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return match?.takeIf { it in 1970..2035 }
    }

    /**
     * Normalizes ratings from 0..1 (ES-DE), 0..5, 0..10, 0..20 (ScreenScraper), or 0..100 scales
     * into a rounded 0.1..5.0 star rating.
     */
    fun parseNormalizedRating(rawRating: String?): Float? {
        val value = rawRating?.trim()?.toFloatOrNull() ?: return null
        if (!value.isFinite() || value <= 0f) return null
        val normalized = when {
            value <= 1.0f -> value * 5f
            value <= 5.0f -> value
            value <= 10.0f -> value / 2f
            value <= 20.0f -> value / 4f
            else -> (value / 20f).coerceAtMost(5f)
        }
        return (kotlin.math.round(normalized.coerceIn(0f, 5f) * 10f) / 10f).takeIf { it > 0f }
    }

    fun buildLookupMap(entries: List<EsdeGamelistEntry>): Map<String, EsdeGamelistEntry> {
        if (entries.isEmpty()) return emptyMap()
        val map = LinkedHashMap<String, EsdeGamelistEntry>(entries.size * 2)
        for (entry in entries) {
            val cleanFileName = entry.path
                .replace('\\', '/')
                .trim()
                .removePrefix("./")
                .substringAfterLast('/')
                .lowercase()
            if (cleanFileName.isNotEmpty()) {
                map.putIfAbsent(cleanFileName, entry)
                val stem = cleanFileName.substringBeforeLast('.', cleanFileName)
                if (stem.isNotEmpty()) {
                    map.putIfAbsent(stem, entry)
                }
            }
        }
        return map
    }

    fun findMatch(
        lookup: Map<String, EsdeGamelistEntry>,
        fileName: String,
        romStem: String
    ): EsdeGamelistEntry? {
        if (lookup.isEmpty()) return null
        val fileKey = fileName.trim().lowercase()
        lookup[fileKey]?.let { return it }
        val stemKey = romStem.trim().lowercase()
        if (stemKey.isNotEmpty()) {
            lookup[stemKey]?.let { return it }
        }
        val rawStem = fileKey.substringBeforeLast('.', fileKey)
        if (rawStem.isNotEmpty()) {
            lookup[rawStem]?.let { return it }
        }
        return null
    }

    fun isFallbackAutoDescription(description: String?): Boolean {
        val trimmed = description?.trim().orEmpty()
        return trimmed.isEmpty() ||
            trimmed.startsWith("Hosted on RomM", ignoreCase = true) ||
            AUTO_DESCRIPTION_REGEX.matches(trimmed)
    }

    private fun extractTag(block: String, tagName: String): String? {
        val regex = Regex("""<$tagName\b[^>]*>(.*?)</$tagName>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val raw = regex.find(block)?.groupValues?.getOrNull(1) ?: return null
        val unwrapped = CDATA_REGEX.replace(raw) { it.groupValues[1] }
        return unescapeXml(unwrapped).trim()
    }

    private fun unescapeXml(input: String): String {
        val withNumeric = NUMERIC_ENTITY_REGEX.replace(input) { match ->
            val token = match.groupValues[1]
            val codePoint = if (token.startsWith("x", ignoreCase = true)) {
                token.substring(1).toIntOrNull(16)
            } else {
                token.toIntOrNull(10)
            }
            if (codePoint != null && codePoint in 1..0x10FFFF) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
        return withNumeric
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
    }
}
