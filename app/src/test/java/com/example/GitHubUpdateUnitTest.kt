package com.example

import com.example.update.GitHubReleaseChecker
import com.example.update.SemanticVersion
import com.example.update.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubUpdateUnitTest {

    @Test
    fun semanticVersion_parsesAndComparesNumerically() {
        val v100 = SemanticVersion.parse("v1.0.0")!!
        val v101 = SemanticVersion.parse("1.0.1")!!
        val v190 = SemanticVersion.parse("v1.9.0")!!
        val v1100 = SemanticVersion.parse("v1.10.0")!!
        val v200Beta = SemanticVersion.parse("v2.0.0-beta.1")!!
        val v200 = SemanticVersion.parse("v2.0.0")!!

        assertTrue(v101 > v100)
        assertTrue(v1100 > v190)
        assertTrue(v200 > v200Beta)
        assertTrue(v200Beta > v1100)
        assertEquals("1.0.0", v100.toDisplayString())
        assertNull(SemanticVersion.parse("not-a-version"))
    }

    @Test
    fun versionCode_isStrictlyMonotonicAcrossReleases() {
        val v100 = SemanticVersion.parse("v1.0.0")!!
        val v101 = SemanticVersion.parse("v1.0.1")!!
        val v110 = SemanticVersion.parse("v1.1.0")!!
        val v200 = SemanticVersion.parse("v2.0.0")!!

        assertEquals(10000, SemanticVersion.toVersionCode(v100))
        assertEquals(10001, SemanticVersion.toVersionCode(v101))
        assertEquals(10100, SemanticVersion.toVersionCode(v110))
        assertEquals(20000, SemanticVersion.toVersionCode(v200))
    }

    @Test
    fun parseReleaseJson_extractsApkAssetAndDetectsUpdate() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "name": "Halo Companion v1.2.0",
              "body": "Added BLE improvements",
              "html_url": "https://github.com/octocat/halo-companion/releases/tag/v1.2.0",
              "published_at": "2026-12-27T10:00:00Z",
              "assets": [
                {
                  "name": "HaloCompanion-v1.2.0.apk.sha256",
                  "browser_download_url": "https://example.com/sha",
                  "size": 96
                },
                {
                  "name": "HaloCompanion-v1.2.0.apk",
                  "browser_download_url": "https://github.com/octocat/halo-companion/releases/download/v1.2.0/HaloCompanion-v1.2.0.apk",
                  "size": 12450000
                }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseChecker.parseReleaseJson(sampleJson)
        assertNotNull(release)
        assertEquals("v1.2.0", release?.tagName)
        assertEquals("HaloCompanion-v1.2.0.apk", release?.apkFileName)
        assertEquals(12450000L, release?.apkSizeBytes)

        val newerResult = GitHubReleaseChecker.evaluateUpdate("1.0.0", release!!)
        assertTrue(newerResult is UpdateCheckResult.UpdateAvailable)

        val sameResult = GitHubReleaseChecker.evaluateUpdate("1.2.0", release)
        assertTrue(sameResult is UpdateCheckResult.UpToDate)

        val olderResult = GitHubReleaseChecker.evaluateUpdate("1.3.0", release)
        assertTrue(olderResult is UpdateCheckResult.UpToDate)
    }

    @Test
    fun repoSlugValidation_acceptsOwnerSlashRepoOnly() {
        assertTrue(GitHubReleaseChecker.isValidRepoSlug("octocat/halo-companion"))
        assertTrue(!GitHubReleaseChecker.isValidRepoSlug("https://github.com/octocat/halo"))
        assertTrue(!GitHubReleaseChecker.isValidRepoSlug("invalid"))
    }
}
