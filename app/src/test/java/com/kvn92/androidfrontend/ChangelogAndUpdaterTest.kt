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
