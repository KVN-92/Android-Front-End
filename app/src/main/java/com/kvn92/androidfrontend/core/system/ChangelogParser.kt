package com.kvn92.androidfrontend.core.system

import android.content.Context

data class ChangelogGroup(
    val heading: String?,
    val bullets: List<String>
)

data class ChangelogSection(
    val versionTag: String,
    val dateText: String?,
    val bullets: List<String>,
    val groups: List<ChangelogGroup> = if (bullets.isEmpty()) {
        emptyList()
    } else {
        listOf(ChangelogGroup(heading = null, bullets = bullets))
    }
)

/**
 * Parses Keep-a-Changelog formatted `CHANGELOG.md` files (including optional `###` category
 * subheadings) for the offline post-update "What's New" dialog.
 */
object ChangelogParser {
    private val HEADER_REGEX = Regex("""^##\s+\[([^]]+)](?:\s*-\s*(.+))?$""")
    private val SUBHEADER_REGEX = Regex("""^###\s+(.+)$""")
    private val BULLET_REGEX = Regex("""^[-*]\s+(.*)$""")

    fun parse(markdown: String): List<ChangelogSection> {
        val sections = mutableListOf<ChangelogSection>()
        var currentTag: String? = null
        var currentDate: String? = null
        var currentHeading: String? = null
        var currentGroupBullets = mutableListOf<String>()
        var currentGroups = mutableListOf<ChangelogGroup>()

        fun flushGroup() {
            if (currentGroupBullets.isNotEmpty()) {
                currentGroups.add(
                    ChangelogGroup(
                        heading = currentHeading?.trim()?.takeIf { it.isNotEmpty() },
                        bullets = currentGroupBullets.toList()
                    )
                )
                currentGroupBullets = mutableListOf()
            }
        }

        fun flushSection() {
            val tag = currentTag ?: return
            flushGroup()
            val builtGroups = currentGroups.filter { it.bullets.isNotEmpty() }
            sections.add(
                ChangelogSection(
                    versionTag = tag.trim(),
                    dateText = currentDate?.trim()?.takeIf { it.isNotEmpty() },
                    bullets = builtGroups.flatMap { it.bullets },
                    groups = builtGroups
                )
            )
            currentHeading = null
            currentGroups = mutableListOf()
        }

        markdown.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            val headerMatch = HEADER_REGEX.matchEntire(line)
            if (headerMatch != null) {
                flushSection()
                currentTag = headerMatch.groupValues[1]
                currentDate = headerMatch.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
                return@forEach
            }

            if (currentTag == null) return@forEach

            val subHeaderMatch = SUBHEADER_REGEX.matchEntire(line)
            if (subHeaderMatch != null) {
                flushGroup()
                currentHeading = subHeaderMatch.groupValues[1].trim()
                return@forEach
            }

            val bulletMatch = BULLET_REGEX.matchEntire(line)
            if (bulletMatch != null) {
                val text = bulletMatch.groupValues[1].trim()
                if (text.isNotEmpty()) {
                    currentGroupBullets.add(text)
                }
            }
        }
        flushSection()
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
