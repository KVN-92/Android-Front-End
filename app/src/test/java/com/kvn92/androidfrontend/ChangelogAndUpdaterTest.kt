package com.kvn92.androidfrontend

import com.kvn92.androidfrontend.core.system.ChangelogParser
import com.kvn92.androidfrontend.data.remote.impl.GitHubReleaseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogAndUpdaterTest {

    private val sampleChangelog = """
        # Changelog

        ## [Unreleased]

        ## [v0.1.0-alpha.5] - 2026-12-23

        - Added local ROM folder scanning for 20 consoles.
        - Added built-in emulator launching and play-time tracking.

        ## [v0.1.0-alpha.4] - 2026-12-23

        - Enlarged virtual controller buttons.
    """.trimIndent()

    @Test
    fun changelogParserExtractsSectionsAndIgnoresEmptyUnreleased() {
        val sections = ChangelogParser.parse(sampleChangelog)
        assertEquals(3, sections.size)
        assertEquals("Unreleased", sections[0].versionTag)
        assertTrue(sections[0].bullets.isEmpty())

        val alpha5 = ChangelogParser.findSectionForVersion(sampleChangelog, "0.1.0-alpha.5")
        assertNotNull(alpha5)
        assertEquals("v0.1.0-alpha.5", alpha5?.versionTag)
        assertEquals("2026-12-23", alpha5?.dateText)
        assertEquals(2, alpha5?.bullets?.size)

        val fallback = ChangelogParser.findSectionForVersion(sampleChangelog, "9.9.9")
        assertEquals("v0.1.0-alpha.5", fallback?.versionTag)
    }

    @Test
    fun changelogParserGroupsCategorizedSubheadingsAndFlattensBullets() {
        val grouped = """
            # Changelog

            ## [Unreleased]

            ## [v0.1.0-alpha.28] - 2026-12-26

            ### Added
            - **New Feature:** First addition.
            - **Second Feature:** Another addition.

            ### Improved
            - Faster transitions.

            ### Fixed
            - Resolved crossfade seam click.
        """.trimIndent()

        val section = ChangelogParser.findSectionForVersion(grouped, "0.1.0-alpha.28")
        assertNotNull(section)
        assertEquals(3, section?.groups?.size)
        assertEquals(listOf("Added", "Improved", "Fixed"), section?.groups?.map { it.heading })
        assertEquals(2, section?.groups?.get(0)?.bullets?.size)
        assertEquals(1, section?.groups?.get(1)?.bullets?.size)
        assertEquals(1, section?.groups?.get(2)?.bullets?.size)
        assertEquals(4, section?.bullets?.size)
    }

    @Test
    fun changelogParserExtractsStructuredEntriesAndStripsMarkdownInSummary() {
        val grouped = """
            # Changelog

            ## [Unreleased]

            ## [v0.1.0-alpha.30] - 2026-12-26

            ### Added
            - **Live Emulators card:** Shows `installed/total` count right inside Settings. Second sentence stays in detail only.

            ### Improved
            - **3D carousel:** Larger hero card with `1.22x` scaling and smoother ease-out motion.

            ### Fixed
            - Resolved RomM IP login when `http://` is omitted.

            ### Removed
            - **12 redundant rows:** Cleaned up Settings and kept backup keys intact.
        """.trimIndent()

        val released = ChangelogParser.parseReleasedSections(grouped)
        assertEquals(listOf("v0.1.0-alpha.30"), released.map { it.versionTag })

        val entries = ChangelogParser.parseEntries(released.first())
        assertEquals(4, entries.size)
        assertEquals(com.kvn92.androidfrontend.core.system.ChangelogCategory.ADDED, entries[0].category)
        assertEquals("Live Emulators card", entries[0].headline)
        assertEquals("Shows installed/total count right inside Settings.", entries[0].summary)
        assertTrue(entries[0].detail.contains("Second sentence"))
        assertEquals(com.kvn92.androidfrontend.core.system.ChangelogCategory.IMPROVED, entries[1].category)
        assertEquals(com.kvn92.androidfrontend.core.system.ChangelogCategory.FIXED, entries[2].category)
        assertEquals(com.kvn92.androidfrontend.core.system.ChangelogCategory.REMOVED, entries[3].category)
        assertEquals("12 redundant rows", entries[3].headline)
    }

    @Test
    fun buildSummaryDigestBalancesCategoriesAndRollsUpSkippedUpdates() {
        val multi = """
            # Changelog

            ## [Unreleased]

            ## [v0.1.0-alpha.30] - 2026-12-26

            ### Added
            - **Feature A:** Added A.
            - **Feature B:** Added B.
            - **Feature C:** Added C.

            ### Improved
            - **Polish 1:** Improved 1.
            - **Polish 2:** Improved 2.

            ## [v0.1.0-alpha.29] - 2026-12-25

            ### Fixed
            - **Bug Fix 1:** Fixed RomM crash.

            ### Removed
            - **Old Panel:** Removed legacy panel.

            ## [v0.1.0-alpha.28] - 2026-12-24

            ### Added
            - **Older Feature:** Should not be rolled up when previous was alpha.28.
        """.trimIndent()

        val single = ChangelogParser.buildSummaryDigest(
            markdown = multi,
            currentVersionName = "0.1.0-alpha.30",
            previousVersionName = "0.1.0-alpha.29",
            isPostUpdate = true,
            maxHighlights = 4
        )
        assertNotNull(single)
        assertEquals(1, single?.includedVersionCount)
        assertEquals("v0.1.0-alpha.29", single?.previousVersionTag)
        assertEquals(3, single?.addedCount)
        assertEquals(2, single?.improvedCount)
        assertEquals(4, single?.highlights?.size)
        assertTrue(single!!.overviewLine.contains("3 new additions"))
        assertTrue(single.overviewLine.contains("2 improvements"))

        val rollup = ChangelogParser.buildSummaryDigest(
            markdown = multi,
            currentVersionName = "0.1.0-alpha.30",
            previousVersionName = "0.1.0-alpha.28",
            isPostUpdate = true,
            maxHighlights = 4
        )
        assertNotNull(rollup)
        assertEquals(2, rollup?.includedVersionCount)
        assertEquals("v0.1.0-alpha.28", rollup?.previousVersionTag)
        assertEquals(3, rollup?.addedCount)
        assertEquals(2, rollup?.improvedCount)
        assertEquals(1, rollup?.fixedCount)
        assertEquals(1, rollup?.removedCount)
        assertTrue(rollup!!.overviewLine.startsWith("2 updates rolled up"))
        assertEquals(
            setOf(
                com.kvn92.androidfrontend.core.system.ChangelogCategory.ADDED,
                com.kvn92.androidfrontend.core.system.ChangelogCategory.IMPROVED,
                com.kvn92.androidfrontend.core.system.ChangelogCategory.FIXED,
                com.kvn92.androidfrontend.core.system.ChangelogCategory.REMOVED
            ),
            rollup.highlights.map { it.category }.toSet()
        )
    }

    @Test
    fun changelogParserExtractsScreenshotsAndPrioritizesThemInHighlights() {
        val md = """
            # Changelog

            ## [Unreleased]

            ### Added
            - **Dev Preview Feature:** Shows up in debug builds.
              ![Dev Preview](docs/changelog/dev.webp)

            ## [v0.1.0-alpha.30] - 2026-12-26

            ![Banner Shot](docs/changelog/banner.webp)

            ### Improved
            - **Plain Improvement:** No screenshot here.
            - **Second Improvement:** Still no screenshot.
            - **Visual Improvement:** Comes with a screenshot!
              ![Visual Shot](docs/changelog/visual.webp)

            ## [v0.1.0-alpha.29] - 2026-12-25

            ### Fixed
            - **Older Fix:** No screenshot on alpha.29.
        """.trimIndent()

        // Non-post-update dev build (unmatched version 0.1.0-alpha.1) previews [Unreleased]
        val devDigest = ChangelogParser.buildSummaryDigest(
            markdown = md,
            currentVersionName = "0.1.0-alpha.1",
            isPostUpdate = false
        )
        assertNotNull(devDigest)
        assertEquals("Unreleased", devDigest?.currentVersionTag)
        assertEquals(listOf("docs/changelog/dev.webp"), devDigest?.screenshots?.map { it.path })

        // Exact released version selects alpha.30, attaches bullet & section screenshots, and prioritizes screenshot entries
        val releaseDigest = ChangelogParser.buildSummaryDigest(
            markdown = md,
            currentVersionName = "0.1.0-alpha.30",
            isPostUpdate = false,
            maxHighlights = 1
        )
        assertNotNull(releaseDigest)
        assertEquals("v0.1.0-alpha.30", releaseDigest?.currentVersionTag)
        assertEquals(
            listOf("docs/changelog/visual.webp", "docs/changelog/banner.webp"),
            releaseDigest?.screenshots?.map { it.path }
        )
        assertEquals("Visual Improvement", releaseDigest?.highlights?.firstOrNull()?.headline)
        assertEquals("docs/changelog/visual.webp", releaseDigest?.highlights?.firstOrNull()?.screenshot?.path)

        // screenshotsForView matches active tab and history chip
        assertEquals(
            listOf("docs/changelog/visual.webp", "docs/changelog/banner.webp"),
            ChangelogParser.screenshotsForView(releaseDigest!!, isFullTab = false, historyChipIndex = 0).map { it.path }
        )
        assertEquals(
            listOf("docs/changelog/visual.webp", "docs/changelog/banner.webp"),
            ChangelogParser.screenshotsForView(releaseDigest, isFullTab = true, historyChipIndex = 0).map { it.path }
        )
        assertTrue(
            ChangelogParser.screenshotsForView(releaseDigest, isFullTab = true, historyChipIndex = 1).isEmpty()
        )
    }

    @Test
    fun releaseParserExtractsVersionCodeAndComparesSemVer() {
        assertEquals(105, GitHubReleaseParser.extractVersionCode("**Version Code:** `105`\nNotes"))
        assertNull(GitHubReleaseParser.extractVersionCode("No version code here"))

        assertTrue(GitHubReleaseParser.isRemoteVersionNewer(105, "v0.1.0-alpha.5", 104, "0.1.0-alpha.4"))
        assertFalse(GitHubReleaseParser.isRemoteVersionNewer(104, "v0.1.0-alpha.4", 104, "0.1.0-alpha.4"))
        assertTrue(GitHubReleaseParser.isRemoteVersionNewer(null, "v0.1.0-alpha.5", 104, "0.1.0-alpha.4"))
        assertTrue(GitHubReleaseParser.isRemoteVersionNewer(null, "v0.1.0", 109, "0.1.0-alpha.9"))
        assertFalse(GitHubReleaseParser.isRemoteVersionNewer(null, "v0.1.0-alpha.4", 104, "0.1.0-alpha.5"))
    }

    @Test
    fun releaseParserRespectsPrereleaseFlagAndSkipsDrafts() {
        val json = """
            [
              {
                "tag_name": "v0.1.0-alpha.6",
                "draft": true,
                "prerelease": true,
                "body": "**Version Code:** `106`",
                "assets": [
                  {"name": "ConsoleFrontEnd-v0.1.0-alpha.6.apk", "browser_download_url": "https://example.com/draft.apk"}
                ]
              },
              {
                "tag_name": "v0.1.0-alpha.5",
                "draft": false,
                "prerelease": true,
                "body": "**Version Code:** `105`",
                "assets": [
                  {"name": "ConsoleFrontEnd-v0.1.0-alpha.5.apk", "browser_download_url": "https://example.com/alpha5.apk"},
                  {"name": "ConsoleFrontEnd-v0.1.0-alpha.5.apk.sha256", "browser_download_url": "https://example.com/alpha5.sha256"}
                ]
              },
              {
                "tag_name": "v0.1.0",
                "draft": false,
                "prerelease": false,
                "body": "**Version Code:** `103`",
                "assets": [
                  {"name": "ConsoleFrontEnd-v0.1.0.apk", "browser_download_url": "https://example.com/stable.apk"}
                ]
              }
            ]
        """.trimIndent()

        val withPre = GitHubReleaseParser.parseLatestApplicableRelease(
            jsonArrayText = json,
            includePrereleases = true,
            currentVersionCode = 104,
            currentVersionName = "0.1.0-alpha.4"
        )
        assertNotNull(withPre)
        assertEquals("0.1.0-alpha.5", withPre?.info?.versionName)
        assertEquals(105, withPre?.info?.versionCode)
        assertEquals("https://example.com/alpha5.apk", withPre?.info?.apkDownloadUrl)
        assertEquals("https://example.com/alpha5.sha256", withPre?.sha256Url)

        val stableOnly = GitHubReleaseParser.parseLatestApplicableRelease(
            jsonArrayText = json,
            includePrereleases = false,
            currentVersionCode = 104,
            currentVersionName = "0.1.0-alpha.4"
        )
        assertNull(stableOnly)
    }

    @Test
    fun releaseParserFindsHighestVersionWhenApiReturnsOutOfOrder() {
        val json = """
            [
              {
                "tag_name": "v0.1.0-alpha.9",
                "draft": false,
                "prerelease": true,
                "body": "**Version Code:** `109`",
                "assets": [
                  {"name": "ConsoleFrontEnd-v0.1.0-alpha.9.apk", "browser_download_url": "https://example.com/alpha9.apk"}
                ]
              },
              {
                "tag_name": "v0.1.0-alpha.8",
                "draft": false,
                "prerelease": true,
                "body": "**Version Code:** `108`",
                "assets": [
                  {"name": "ConsoleFrontEnd-v0.1.0-alpha.8.apk", "browser_download_url": "https://example.com/alpha8.apk"}
                ]
              },
              {
                "tag_name": "v0.1.0-alpha.10",
                "draft": false,
                "prerelease": true,
                "body": "**Version Code:** `110`",
                "assets": [
                  {"name": "ConsoleFrontEnd-v0.1.0-alpha.10.apk", "browser_download_url": "https://example.com/alpha10.apk"},
                  {"name": "ConsoleFrontEnd-v0.1.0-alpha.10.apk.sha256", "browser_download_url": "https://example.com/alpha10.sha256"}
                ]
              }
            ]
        """.trimIndent()

        val result = GitHubReleaseParser.parseLatestApplicableRelease(
            jsonArrayText = json,
            includePrereleases = true,
            currentVersionCode = 109,
            currentVersionName = "0.1.0-alpha.9"
        )
        assertNotNull(result)
        assertEquals("0.1.0-alpha.10", result?.info?.versionName)
        assertEquals(110, result?.info?.versionCode)
        assertEquals("https://example.com/alpha10.apk", result?.info?.apkDownloadUrl)
        assertEquals("https://example.com/alpha10.sha256", result?.sha256Url)
    }
}
