package com.example.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val version: SemanticVersion,
    val releaseName: String,
    val changelog: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long?,
    val publishedAt: String?,
)

sealed interface UpdateCheckResult {
    data object Idle : UpdateCheckResult
    data object Checking : UpdateCheckResult
    data object NotConfigured : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object GitHubReleaseChecker {

    private val REPO_SLUG_REGEX = Regex("""^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$""")

    fun isValidRepoSlug(repo: String): Boolean = REPO_SLUG_REGEX.matches(repo.trim())

    fun parseReleaseJson(jsonText: String): GitHubReleaseInfo? {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        val tagName = root.optString("tag_name", "").trim()
        val version = SemanticVersion.parse(tagName) ?: return null
        val releaseName = root.optString("name", "").trim().ifEmpty { tagName }
        val body = root.optString("body", "").trim()
        val htmlUrl = root.optString("html_url", "").trim()
        val publishedAt = root.optString("published_at", "").trim().ifEmpty { null }

        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize: Long? = null

        val assets = root.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    apkName = name
                    apkUrl = downloadUrl
                    apkSize = asset.optLong("size", 0L).takeIf { it > 0L }
                    break
                }
            }
        }

        return GitHubReleaseInfo(
            tagName = tagName,
            version = version,
            releaseName = releaseName,
            changelog = body,
            releasePageUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            apkFileName = apkName,
            apkSizeBytes = apkSize,
            publishedAt = publishedAt,
        )
    }

    fun evaluateUpdate(
        installedVersionName: String,
        latestRelease: GitHubReleaseInfo,
    ): UpdateCheckResult {
        val installed = SemanticVersion.parse(installedVersionName)
            ?: SemanticVersion(1, 0, 0)
        return if (latestRelease.version > installed) {
            UpdateCheckResult.UpdateAvailable(latestRelease)
        } else {
            UpdateCheckResult.UpToDate(
                currentVersion = installed.toDisplayString(),
                latestTag = latestRelease.tagName,
            )
        }
    }

    suspend fun checkLatestRelease(
        repoSlug: String,
        installedVersionName: String,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanRepo = repoSlug.trim()
        if (cleanRepo.isEmpty()) return@withContext UpdateCheckResult.NotConfigured
        if (!isValidRepoSlug(cleanRepo)) {
            return@withContext UpdateCheckResult.Error(
                "Invalid repository format. Use owner/repository.",
            )
        }

        val apiUrl = "https://api.github.com/repos/$cleanRepo/releases/latest"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "HaloCompanion-Android/$installedVersionName")
            }

            val code = connection.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val parsed = parseReleaseJson(body)
                        ?: return@withContext UpdateCheckResult.Error(
                            "Latest GitHub release tag is not a valid SemVer (e.g., v1.0.1).",
                        )
                    evaluateUpdate(installedVersionName, parsed)
                }
                HttpURLConnection.HTTP_NOT_FOUND -> {
                    UpdateCheckResult.Error("No published GitHub releases found for $cleanRepo.")
                }
                403, 429 -> {
                    UpdateCheckResult.Error("GitHub API rate limit reached. Try again later.")
                }
                else -> {
                    UpdateCheckResult.Error("GitHub returned HTTP $code while checking updates.")
                }
            }
        } catch (err: Exception) {
            UpdateCheckResult.Error(err.localizedMessage ?: "Unable to reach GitHub Releases.")
        } finally {
            connection?.disconnect()
        }
    }
}
