package com.khalfiyati.app.update

import com.khalfiyati.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class UpdateChecker(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {

    private val owner = BuildConfig.GITHUB_OWNER
    private val repo = BuildConfig.GITHUB_REPO

    private val versionJsonUrl =
        "https://github.com/$owner/$repo/releases/latest/download/version.json"
    private val githubReleaseApiUrl =
        "https://api.github.com/repos/$owner/$repo/releases/latest"

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val remote = fetchFromVersionJson() ?: fetchFromGitHubApi()
            ?: return@withContext UpdateCheckResult.Error(
                "تعذّر التحقق من وجود تحديثات حالياً. تأكد من الاتصال بالإنترنت."
            )

        if (VersionParser.isNewer(remote, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)) {
            UpdateCheckResult.Available(remote)
        } else {
            UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
        }
    }

    private fun fetchFromVersionJson(): UpdateInfo? {
        return runCatching {
            val request = Request.Builder()
                .url("$versionJsonUrl?t=${System.currentTimeMillis() / 60_000L}")
                .header("Accept", "application/json")
                .header("User-Agent", "Khalfiyati-Android/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                VersionParser.parseVersionJson(body)
            }
        }.getOrNull()
    }

    private fun fetchFromGitHubApi(): UpdateInfo? {
        return runCatching {
            val request = Request.Builder()
                .url(githubReleaseApiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Khalfiyati-Android/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                VersionParser.parseGitHubReleaseJson(body)
            }
        }.getOrNull()
    }
}
