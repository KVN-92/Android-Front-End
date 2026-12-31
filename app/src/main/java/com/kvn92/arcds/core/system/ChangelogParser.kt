package com.kvn92.arcds.core.system

import android.content.Context

data class ChangelogScreenshot(
    val caption: String,
    val path: String,
    val headline: String? = null
)

data class ChangelogGroup(
    val heading: String?,
    val bullets: List<String>,
    val bulletScreenshots: Map<Int, ChangelogScreenshot> = emptyMap()
)

data class ChangelogSection(
    val versionTag: String,
    val dateText: String?,
    val bullets: List<String>,
    val groups: List<ChangelogGroup> = if (bullets.isEmpty()) {
        emptyList()
    } else {
        listOf(ChangelogGroup(heading = null, bullets = bullets))
    },
    val screenshots: List<ChangelogScreenshot> = emptyList()
)

enum class ChangelogCategory(val label: String) {
    ADDED("New"),
    IMPROVED("Improved"),
    FIXED("Fixed"),
    REMOVED("Cleaned Up"),
    OTHER("Highlights")
}

data class ChangelogEntry(
    val category: ChangelogCategory,
    val headline: String,
    val summary: String,
    val detail: String,
    val rawMarkdown: String,
    val versionTag: String? = null,
    val screenshot: ChangelogScreenshot? = null
)

data class ReleaseSummaryDigest(
    val currentVersionTag: String,
    val previousVersionTag: String?,
    val dateText: String?,
    val includedVersionCount: Int,
    val isPostUpdate: Boolean,
    val overviewLine: String,
    val addedCount: Int,
    val improvedCount: Int,
    val fixedCount: Int,
    val removedCount: Int,
    val highlights: List<ChangelogEntry>,
    val allEntries: List<ChangelogEntry>,
    val historySections: List<ChangelogSection>,
    val screenshots: List<ChangelogScreenshot> = emptyList()
)

data class ChangelogCategoryGroup(
    val category: ChangelogCategory,
    val label: String,
    val entries: List<ChangelogEntry>
)

data class ChangelogViewSnapshot(
    val displayedVersionTag: String,
    val screenshots: List<ChangelogScreenshot>,
    val addedCount: Int,
    val improvedCount: Int,
    val fixedCount: Int,
    val removedCount: Int,
    val remainingHiddenCount: Int,
    val groupedEntries: List<ChangelogCategoryGroup>
)

/**
 * Parses Keep-a-Changelog formatted `CHANGELOG.md` files (including optional `###` category
 * subheadings and `![Caption](docs/changelog/...)` feature screenshots) and builds concise
 * executive summaries for the post-update "What's New" page.
 */
object ChangelogParser {
    private val HEADER_REGEX = Regex("""^##\s+\[([^]]+)](?:\s*-\s*(.+))?$""")
    private val SUBHEADER_REGEX = Regex("""^###\s+(.+)$""")
    private val BULLET_REGEX = Regex("""^[-*]\s+(.*)$""")
    private val IMAGE_REGEX = Regex("""^!\[([^\]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)$""")
    private val TRAILING_IMAGE_REGEX = Regex("""\s*!\[([^\]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)\s*$""")
    private val LEADING_BOLD_REGEX = Regex("""^\*\*([^*]+?)\*\*:?\s*(.*)$""")
    private val INLINE_MARKDOWN_STRIP_REGEX = Regex("""\*\*([^*]+)\*\*|`([^`]+)`|\*([^*]+)\*""")
    private val SENTENCE_SPLIT_REGEX = Regex("""(?<=[.!?])\s+(?=[A-Z0-9])""")

    fun parse(markdown: String): List<ChangelogSection> {
        val sections = mutableListOf<ChangelogSection>()
        var currentTag: String? = null
        var currentDate: String? = null
        var currentHeading: String? = null
        var currentGroupBullets = mutableListOf<String>()
        var currentGroupScreenshots = mutableMapOf<Int, ChangelogScreenshot>()
        var currentGroups = mutableListOf<ChangelogGroup>()
        var currentSectionScreenshots = mutableListOf<ChangelogScreenshot>()

        fun flushGroup() {
            if (currentGroupBullets.isNotEmpty()) {
                currentGroups.add(
                    ChangelogGroup(
                        heading = currentHeading?.trim()?.takeIf { it.isNotEmpty() },
                        bullets = currentGroupBullets.toList(),
                        bulletScreenshots = currentGroupScreenshots.toMap()
                    )
                )
                currentGroupBullets = mutableListOf()
                currentGroupScreenshots = mutableMapOf()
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
                    groups = builtGroups,
                    screenshots = currentSectionScreenshots.toList()
                )
            )
            currentHeading = null
            currentGroups = mutableListOf()
            currentSectionScreenshots = mutableListOf()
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

            val imageMatch = IMAGE_REGEX.matchEntire(line)
            if (imageMatch != null) {
                val caption = imageMatch.groupValues[1].trim()
                val path = imageMatch.groupValues[2].trim()
                if (path.isNotEmpty()) {
                    val shot = ChangelogScreenshot(caption = caption, path = path)
                    if (currentGroupBullets.isNotEmpty() &&
                        currentGroupBullets.lastIndex !in currentGroupScreenshots
                    ) {
                        currentGroupScreenshots[currentGroupBullets.lastIndex] = shot
                    } else {
                        currentSectionScreenshots.add(shot)
                    }
                }
                return@forEach
            }

            val bulletMatch = BULLET_REGEX.matchEntire(line)
            if (bulletMatch != null) {
                var text = bulletMatch.groupValues[1].trim()
                val trailingImg = TRAILING_IMAGE_REGEX.find(text)
                var trailingShot: ChangelogScreenshot? = null
                if (trailingImg != null) {
                    val caption = trailingImg.groupValues[1].trim()
                    val path = trailingImg.groupValues[2].trim()
                    if (path.isNotEmpty()) {
                        trailingShot = ChangelogScreenshot(caption = caption, path = path)
                    }
                    text = text.removeRange(trailingImg.range).trim()
                }
                if (text.isNotEmpty()) {
                    currentGroupBullets.add(text)
                    if (trailingShot != null) {
                        currentGroupScreenshots[currentGroupBullets.lastIndex] = trailingShot
                    }
                } else if (trailingShot != null) {
                    currentSectionScreenshots.add(trailingShot)
                }
            }
        }
        flushSection()
        return sections
    }

    fun parseReleasedSections(markdown: String): List<ChangelogSection> =
        parse(markdown).filter { section ->
            !section.versionTag.equals("Unreleased", ignoreCase = true) &&
                section.bullets.isNotEmpty()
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

    fun parseEntries(section: ChangelogSection): List<ChangelogEntry> {
        val groups = section.groups.ifEmpty {
            if (section.bullets.isEmpty()) emptyList() else listOf(ChangelogGroup(null, section.bullets))
        }
        return groups.flatMap { group ->
            val category = mapCategory(group.heading)
            group.bullets.mapIndexed { bulletIdx, raw ->
                val (headline, detail) = extractHeadlineAndDetail(raw)
                val summarySource = detail.ifBlank { raw }
                val attachedShot = group.bulletScreenshots[bulletIdx]?.let { shot ->
                    shot.copy(
                        caption = shot.caption.ifBlank { headline },
                        headline = headline
                    )
                }
                ChangelogEntry(
                    category = category,
                    headline = headline,
                    summary = buildConciseSummary(summarySource),
                    detail = detail.ifBlank { raw },
                    rawMarkdown = raw,
                    versionTag = section.versionTag,
                    screenshot = attachedShot
                )
            }
        }
    }

    fun buildSummaryDigest(
        markdown: String,
        currentVersionName: String,
        previousVersionName: String? = null,
        isPostUpdate: Boolean = false,
        maxHighlights: Int = 6
    ): ReleaseSummaryDigest? {
        val allParsed = parse(markdown)
        val released = allParsed.filter { section ->
            !section.versionTag.equals("Unreleased", ignoreCase = true) &&
                section.bullets.isNotEmpty()
        }
        val unreleased = allParsed.firstOrNull { section ->
            section.versionTag.equals("Unreleased", ignoreCase = true) &&
                section.bullets.isNotEmpty()
        }
        val currentNorm = currentVersionName.trim().removePrefix("v")
        val exactReleasedIdx = released.indexOfFirst {
            it.versionTag.removePrefix("v").equals(currentNorm, ignoreCase = true)
        }

        val candidates = when {
            exactReleasedIdx >= 0 -> released
            !isPostUpdate && unreleased != null -> listOf(unreleased) + released
            released.isEmpty() && unreleased != null -> listOf(unreleased)
            else -> released
        }
        if (candidates.isEmpty()) return null

        val prevNorm = previousVersionName?.trim()?.removePrefix("v")?.takeIf { it.isNotEmpty() }
        val startIdx = if (exactReleasedIdx >= 0) exactReleasedIdx else 0
        val currentSection = candidates[startIdx]
        val currentSectionNorm = currentSection.versionTag.removePrefix("v")
        val hasDistinctPrev = isPostUpdate &&
            prevNorm != null &&
            !prevNorm.equals(currentSectionNorm, ignoreCase = true)

        val includedSections = if (hasDistinctPrev) {
            val prevIdx = candidates.indexOfFirst {
                it.versionTag.removePrefix("v").equals(prevNorm, ignoreCase = true)
            }
            if (prevIdx > startIdx) {
                candidates.subList(startIdx, minOf(prevIdx, startIdx + 5))
            } else {
                listOf(currentSection)
            }
        } else {
            listOf(currentSection)
        }

        val allEntries = includedSections.flatMap { parseEntries(it) }
        val addedCount = allEntries.count { it.category == ChangelogCategory.ADDED }
        val improvedCount = allEntries.count { it.category == ChangelogCategory.IMPROVED }
        val fixedCount = allEntries.count { it.category == ChangelogCategory.FIXED }
        val removedCount = allEntries.count { it.category == ChangelogCategory.REMOVED }

        val highlights = pickBalancedHighlights(allEntries, maxHighlights.coerceAtLeast(1))
        val overviewLine = buildOverviewLine(
            includedVersionCount = includedSections.size,
            addedCount = addedCount,
            improvedCount = improvedCount,
            fixedCount = fixedCount,
            removedCount = removedCount
        )
        val digestScreenshots = (
            allEntries.mapNotNull { it.screenshot } +
                includedSections.flatMap { it.screenshots }
            ).distinctBy { it.path }

        val formattedPrevTag = if (hasDistinctPrev) "v$prevNorm" else null
        return ReleaseSummaryDigest(
            currentVersionTag = currentSection.versionTag,
            previousVersionTag = formattedPrevTag,
            dateText = currentSection.dateText,
            includedVersionCount = includedSections.size,
            isPostUpdate = isPostUpdate,
            overviewLine = overviewLine,
            addedCount = addedCount,
            improvedCount = improvedCount,
            fixedCount = fixedCount,
            removedCount = removedCount,
            highlights = highlights,
            allEntries = allEntries,
            historySections = candidates.drop(startIdx).take(10),
            screenshots = digestScreenshots
        )
    }

    fun screenshotsForView(
        digest: ReleaseSummaryDigest,
        isFullTab: Boolean,
        historyChipIndex: Int
    ): List<ChangelogScreenshot> {
        val hasRollupChip = digest.isPostUpdate && digest.includedVersionCount > 1
        if (historyChipIndex == 0 && (hasRollupChip || !isFullTab)) return digest.screenshots
        val sectionIdx = (if (hasRollupChip) historyChipIndex - 1 else historyChipIndex)
            .coerceIn(0, (digest.historySections.size - 1).coerceAtLeast(0))
        val section = digest.historySections.getOrNull(sectionIdx) ?: return digest.screenshots
        return (parseEntries(section).mapNotNull { it.screenshot } + section.screenshots)
            .distinctBy { it.path }
    }

    fun resolveViewSnapshot(
        digest: ReleaseSummaryDigest,
        isFullTab: Boolean,
        historyChipIndex: Int
    ): ChangelogViewSnapshot {
        val hasRollupChip = digest.isPostUpdate && digest.includedVersionCount > 1
        val displayedEntries = if (historyChipIndex == 0 && hasRollupChip) {
            digest.allEntries
        } else {
            val sectionIdx = (if (hasRollupChip) historyChipIndex - 1 else historyChipIndex)
                .coerceIn(0, (digest.historySections.size - 1).coerceAtLeast(0))
            digest.historySections.getOrNull(sectionIdx)?.let(::parseEntries) ?: digest.allEntries
        }
        val displayedHighlights = if (historyChipIndex == 0 && (hasRollupChip || !isFullTab)) {
            digest.highlights
        } else {
            pickBalancedHighlights(displayedEntries, 6)
        }
        val displayedVersionTag = if (historyChipIndex == 0 && hasRollupChip) {
            digest.currentVersionTag
        } else {
            val sectionIdx = (if (hasRollupChip) historyChipIndex - 1 else historyChipIndex)
                .coerceIn(0, (digest.historySections.size - 1).coerceAtLeast(0))
            digest.historySections.getOrNull(sectionIdx)?.versionTag ?: digest.currentVersionTag
        }
        val visibleSource = if (isFullTab) displayedEntries else displayedHighlights
        val byCategory = visibleSource.groupBy { it.category }
        val order = listOf(
            ChangelogCategory.ADDED,
            ChangelogCategory.IMPROVED,
            ChangelogCategory.FIXED,
            ChangelogCategory.REMOVED,
            ChangelogCategory.OTHER
        )
        val grouped = order.mapNotNull { category ->
            val items = byCategory[category].orEmpty()
            if (items.isEmpty()) null else ChangelogCategoryGroup(category, category.label, items)
        }
        return ChangelogViewSnapshot(
            displayedVersionTag = displayedVersionTag,
            screenshots = screenshotsForView(digest, isFullTab, historyChipIndex),
            addedCount = displayedEntries.count { it.category == ChangelogCategory.ADDED },
            improvedCount = displayedEntries.count { it.category == ChangelogCategory.IMPROVED },
            fixedCount = displayedEntries.count { it.category == ChangelogCategory.FIXED },
            removedCount = displayedEntries.count { it.category == ChangelogCategory.REMOVED },
            remainingHiddenCount = (displayedEntries.size - displayedHighlights.size).coerceAtLeast(0),
            groupedEntries = grouped
        )
    }

    fun stripMarkdown(text: String): String =
        INLINE_MARKDOWN_STRIP_REGEX.replace(text) { match ->
            match.groups[1]?.value
                ?: match.groups[2]?.value
                ?: match.groups[3]?.value
                ?: match.value
        }

    private fun mapCategory(heading: String?): ChangelogCategory =
        when (heading?.trim()?.lowercase()) {
            "added" -> ChangelogCategory.ADDED
            "improved", "changed" -> ChangelogCategory.IMPROVED
            "fixed" -> ChangelogCategory.FIXED
            "removed" -> ChangelogCategory.REMOVED
            else -> ChangelogCategory.OTHER
        }

    private fun extractHeadlineAndDetail(raw: String): Pair<String, String> {
        val trimmed = raw.trim()
        val boldMatch = LEADING_BOLD_REGEX.matchEntire(trimmed)
        if (boldMatch != null) {
            val head = stripMarkdown(boldMatch.groupValues[1]).trim().trimEnd(':')
            val rest = boldMatch.groupValues[2].trim()
            if (head.isNotEmpty()) {
                return head to rest
            }
        }
        val plain = stripMarkdown(trimmed)
        val clauseBreak = listOf(" — ", ": ", ". ")
            .map { delim -> plain.indexOf(delim) }
            .filter { it in 4..72 }
            .minOrNull()
        val headline = if (clauseBreak != null) {
            plain.substring(0, clauseBreak).trim().trimEnd(':', '.', '—')
        } else {
            trimToWordBoundary(plain, 56)
        }
        return headline to trimmed
    }

    private fun buildConciseSummary(rawText: String): String {
        val plain = stripMarkdown(rawText).replace(Regex("""\s+"""), " ").trim()
        if (plain.isEmpty()) return ""
        val firstSentence = SENTENCE_SPLIT_REGEX.split(plain, limit = 2).firstOrNull()?.trim().orEmpty()
        val shortened = if (firstSentence.length > 112) {
            trimToWordBoundary(firstSentence, 112)
        } else {
            firstSentence
        }
        return if (shortened.endsWith(".") || shortened.endsWith("!") || shortened.endsWith("?") || shortened.endsWith("…")) {
            shortened
        } else {
            "$shortened."
        }
    }

    private fun trimToWordBoundary(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        val cut = text.substring(0, maxChars - 1)
        val lastSpace = cut.lastIndexOf(' ')
        val base = if (lastSpace >= maxChars / 2) cut.substring(0, lastSpace) else cut
        return base.trimEnd(',', ';', ':', '-', '—', ' ') + "…"
    }

    internal fun pickBalancedHighlights(
        entries: List<ChangelogEntry>,
        maxHighlights: Int
    ): List<ChangelogEntry> {
        if (entries.size <= maxHighlights) return entries
        val order = listOf(
            ChangelogCategory.ADDED,
            ChangelogCategory.IMPROVED,
            ChangelogCategory.FIXED,
            ChangelogCategory.REMOVED,
            ChangelogCategory.OTHER
        )
        val buckets = order.map { cat ->
            entries.filter { it.category == cat }
                .sortedByDescending { it.screenshot != null }
                .toMutableList()
        }.filter { it.isNotEmpty() }

        val chosen = mutableListOf<ChangelogEntry>()
        var round = 0
        while (chosen.size < maxHighlights) {
            var addedThisRound = false
            for (bucket in buckets) {
                if (round < bucket.size && chosen.size < maxHighlights) {
                    chosen.add(bucket[round])
                    addedThisRound = true
                }
            }
            if (!addedThisRound) break
            round++
        }
        return chosen
    }

    private fun buildOverviewLine(
        includedVersionCount: Int,
        addedCount: Int,
        improvedCount: Int,
        fixedCount: Int,
        removedCount: Int
    ): String {
        val parts = buildList {
            if (addedCount > 0) add("$addedCount new ${if (addedCount == 1) "addition" else "additions"}")
            if (improvedCount > 0) add("$improvedCount ${if (improvedCount == 1) "improvement" else "improvements"}")
            if (fixedCount > 0) add("$fixedCount ${if (fixedCount == 1) "fix" else "fixes"}")
            if (removedCount > 0) add("$removedCount ${if (removedCount == 1) "cleanup" else "cleanups"}")
        }
        val summary = when (parts.size) {
            0 -> "Latest polish and updates included."
            1 -> parts[0]
            2 -> "${parts[0]} and ${parts[1]}"
            else -> parts.dropLast(1).joinToString(", ") + " and ${parts.last()}"
        }
        return if (includedVersionCount > 1) {
            "$includedVersionCount updates rolled up  •  $summary"
        } else {
            summary
        }
    }

    fun readBundledChangelog(context: Context): String = runCatching {
        context.assets.open("CHANGELOG.md").bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrDefault("")
}
