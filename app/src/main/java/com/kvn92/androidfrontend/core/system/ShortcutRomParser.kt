package com.kvn92.androidfrontend.core.system

/**
 * Parsed descriptor for Windows / Winlator / GameHub / Steam shortcut files (`.pcgame`, `.winlator`, `.steam`).
 */
data class PcShortcutSpec(
    val packageName: String? = null,
    val shortcutName: String? = null,
    val containerId: String? = null,
    val steamAppId: String? = null,
    val targetPath: String? = null
)

/**
 * Pure-Kotlin parsers for PlayStation Vita `.psvita` title-ID files and PC shortcut files,
 * plus the installed-first emulator cycling policy.
 */
object ShortcutRomParser {
    private val VITA_TITLE_ID_REGEX = Regex("""^[A-Z]{4}[0-9]{5}$""")

    fun parseVitaTitleId(text: String): String? {
        val lines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }
            .toList()
        if (lines.isEmpty()) return null

        val strictHit = lines.firstOrNull { VITA_TITLE_ID_REGEX.matches(it.uppercase()) }
        if (strictHit != null) return strictHit.uppercase()

        val firstToken = lines.first().substringBefore(' ').trim()
        return firstToken.takeIf { it.isNotEmpty() }
    }

    fun parsePcShortcut(text: String): PcShortcutSpec {
        val lines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") && !it.startsWith("[") }
            .toList()
        if (lines.isEmpty()) return PcShortcutSpec()

        if (lines.none { it.contains('=') }) {
            val single = lines.first()
            return if (single.all { it.isDigit() }) {
                PcShortcutSpec(steamAppId = single)
            } else {
                PcShortcutSpec(shortcutName = single)
            }
        }

        var packageName: String? = null
        var shortcutName: String? = null
        var containerId: String? = null
        var steamAppId: String? = null
        var targetPath: String? = null

        for (line in lines) {
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue
            val key = line.substring(0, eqIdx).trim().lowercase()
            val value = line.substring(eqIdx + 1).trim().takeIf { it.isNotEmpty() } ?: continue
            when (key) {
                "package", "packagename", "app" -> packageName = value
                "shortcut", "shortcutname", "name" -> shortcutName = value
                "container", "containerid" -> containerId = value
                "steamappid", "appid", "steamid" -> steamAppId = value
                "target", "exe", "path" -> targetPath = value
            }
        }
        return PcShortcutSpec(
            packageName = packageName,
            shortcutName = shortcutName,
            containerId = containerId,
            steamAppId = steamAppId,
            targetPath = targetPath
        )
    }
}

/**
 * Cycles through installed emulator options first when 2+ are installed,
 * and falls back to cycling all supported presets when 0 or 1 is installed.
 */
object EmulatorCyclingPolicy {
    fun <T> nextOption(
        options: List<T>,
        currentId: String,
        forward: Boolean,
        idSelector: (T) -> String,
        installedSelector: (T) -> Boolean
    ): T? {
        if (options.isEmpty()) return null
        val installed = options.filter(installedSelector)
        val pool = if (installed.size >= 2) installed else options
        if (pool.size == 1) return pool.first()

        val currentIdx = pool.indexOfFirst { idSelector(it) == currentId }
        if (currentIdx < 0) {
            return if (forward) pool.first() else pool.last()
        }
        val nextIdx = if (forward) {
            (currentIdx + 1) % pool.size
        } else {
            (currentIdx - 1 + pool.size) % pool.size
        }
        return pool[nextIdx]
    }
}
