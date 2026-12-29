package dev.projectgroups.directorygrouper.domain

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PluginVersionComparatorTest {
    @Test
    fun `compares semantic and preview versions accurately`() {
        assertTrue(isNewerVersion("0.1.3", "0.1.4"))
        assertTrue(isNewerVersion("0.1.9", "0.1.10"))
        assertTrue(isNewerVersion("0.1.4-preview.1", "0.1.4"))
        assertTrue(isNewerVersion("0.1.4-preview.1", "0.1.4-preview.2"))
        assertTrue(isNewerVersion("0.1.3", "v0.1.4"))

        assertFalse(isNewerVersion("0.1.4", "0.1.4"))
        assertFalse(isNewerVersion("0.1.4", "v0.1.4"))
        assertFalse(isNewerVersion("0.1.4", "0.1.3"))
        assertFalse(isNewerVersion("0.1.4", "0.1.4-preview.2"))
        assertFalse(isNewerVersion("0.1.4", "invalid"))
    }

    @Test
    fun `parses formal GitHub release JSON with zip asset`() {
        val json = """
            {
              "tag_name": "v0.1.4",
              "html_url": "https://github.com/myucxy/IntelliJProjectDirectoryGrouper/releases/tag/v0.1.4",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "updatePlugins.xml",
                  "browser_download_url": "https://github.com/myucxy/IntelliJProjectDirectoryGrouper/releases/download/v0.1.4/updatePlugins.xml"
                },
                {
                  "name": "IntelliJProjectDirectoryGrouper-0.1.4.zip",
                  "browser_download_url": "https://github.com/myucxy/IntelliJProjectDirectoryGrouper/releases/download/v0.1.4/IntelliJProjectDirectoryGrouper-0.1.4.zip"
                }
              ]
            }
        """.trimIndent()

        val release = parseGitHubLatestReleaseJson(json)
        assertEquals(
            GitHubReleaseInfo(
                version = "0.1.4",
                releaseUrl = "https://github.com/myucxy/IntelliJProjectDirectoryGrouper/releases/tag/v0.1.4",
                downloadUrl = "https://github.com/myucxy/IntelliJProjectDirectoryGrouper/releases/download/v0.1.4/IntelliJProjectDirectoryGrouper-0.1.4.zip",
            ),
            release,
        )
    }

    @Test
    fun `ignores draft prerelease and malformed release payloads`() {
        val draft = """{"tag_name":"v0.1.5","html_url":"https://github.com/a/b","draft":true,"prerelease":false}"""
        val prerelease = """{"tag_name":"v0.1.5-preview.1","html_url":"https://github.com/a/b","draft":false,"prerelease":true}"""
        val insecure = """{"tag_name":"v0.1.5","html_url":"http://example.com","draft":false,"prerelease":false}"""

        assertNull(parseGitHubLatestReleaseJson(draft))
        assertNull(parseGitHubLatestReleaseJson(prerelease))
        assertNull(parseGitHubLatestReleaseJson(insecure))
    }
}
