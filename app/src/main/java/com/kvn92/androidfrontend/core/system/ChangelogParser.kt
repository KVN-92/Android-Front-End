package com.kvn92.androidfrontend.core.system

import android.content.Context

data class ChangelogSection(
    val versionTag: String,
    val dateText: String?,
    val bullets: List<String>
)

/**
 * Parses Keep-a-Changelog formatted `CHANGELOG.md` files for the offline
 * post-update "What's New" dialog.
 */
object ChangelogParser {
    private val HEADER_REGEX = Regex("""^##\s+\[([^]]+)](?:\s*-\s*(.+))?$""")
    private val BULLET_REGEX = Regex("""^[-*]\s+(.*)$""")

    fun parse(markdown: String): List<ChangelogSection> {
        val sections = mutableListOf<ChangelogSection>()
        var currentTag: String? = null
        var currentDate: String? = null
        var currentBullets = mutableListOf<String>()

        fun flush() {
            val tag = currentTag ?: return
            sections.add(
                ChangelogSection(
                    versionTag = tag.trim(),
                    dateText = currentDate?.trim()?.takeIf { it.isNotEmpty() },
                    bullets = currentBullets.toList()
                )
            )
        }

        markdown.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            val headerMatch = HEADER_REGEX.matchEntire(line)
            if (headerMatch != null) {
                flush()
                currentTag = headerMatch.groupValues[1]
                currentDate = headerMatch.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
                currentBullets = mutableListOf()
                return@forEach
            }

            if (currentTag != null) {
                val bulletMatch = BULLET_REGEX.matchEntire(line)
                if (bulletMatch != null) {
                    val text = bulletMatch.groupValues[1].trim()
                    if (text.isNotEmpty()) {
                        currentBullets.add(text)
                    }
                }
            }
        }
        flush()
        return sections
    }

    fun findSectionForVersion(markdown: String, versionName: String): ChangelogSection? {
        val sections = parse(markdown)
        val normalized = versionName.trim().removePrefix("v")
        val exact = sections.firstOrNull { section ->
            val tagNorm = section.versionTag.removePrefix("v")
            tagNorm.equals(normalized, ignoreCase = true)
        }
        if (exact != null && exact.bullets.isNotEmpty()) return exact

        return sections.firstOrNull { section ->
            !section.versionTag.equals("Unreleased", ignoreCase = true) &&
                section.bullets.isNotEmpty()
        }
    }

    fun readBundledChangelog(context: Context): String = runCatching {
        context.assets.open("CHANGELOG.md").bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrDefault("")
}
