package com.shelfscout.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

/** A newer release published on GitHub. */
data class UpdateInfo(
    val version: String,
    val notes: String,
    /** Direct APK download, or the release page if the release has no APK attached. */
    val downloadUrl: String,
    /** The release APK itself (https), or null when the release has none and must be opened in a browser. */
    val apkUrl: String? = null
)

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAsset> = emptyList()
)

@Serializable
private data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val url: String = ""
)

/** Result of a manual or automatic update check. */
sealed interface CheckResult {
    data class Available(val info: UpdateInfo) : CheckResult
    data object UpToDate : CheckResult
    /** Offline, rate limited, or GitHub returned something we could not read. */
    data object Failed : CheckResult
}

/** Checks the latest GitHub release and reports it when it is newer than the installed version. */
object UpdateChecker {
    private const val LATEST_URL = "https://api.github.com/repos/trilokmehta/ShelfScout/releases/latest"
    private val json = Json { ignoreUnknownKeys = true }

    /** Returns the update, or null when up to date, offline, rate limited or on any error. Never throws. */
    suspend fun check(currentVersion: String): UpdateInfo? =
        (status(currentVersion) as? CheckResult.Available)?.info

    /** Like [check], but tells "up to date" apart from "could not check". Never throws. */
    suspend fun status(currentVersion: String): CheckResult = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(LATEST_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                if (conn.responseCode != 200) return@runCatching CheckResult.Failed
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val release = runCatching { json.decodeFromString<GitHubRelease>(body) }.getOrNull()
                    ?: return@runCatching CheckResult.Failed
                if (!isNewerRelease(release, currentVersion)) return@runCatching CheckResult.UpToDate
                // A newer release we cannot download is a failed check, not "up to date".
                toInfo(release)?.let { CheckResult.Available(it) } ?: CheckResult.Failed
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(CheckResult.Failed)
    }

    internal fun parse(body: String, currentVersion: String): UpdateInfo? {
        val release = runCatching { json.decodeFromString<GitHubRelease>(body) }.getOrNull() ?: return null
        if (!isNewerRelease(release, currentVersion)) return null
        return toInfo(release)
    }

    private fun isNewerRelease(release: GitHubRelease, currentVersion: String): Boolean =
        !release.draft && !release.prerelease && isNewer(release.tagName, currentVersion)

    private fun toInfo(release: GitHubRelease): UpdateInfo? {
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }?.url
        val download = apk?.takeIf { it.startsWith("https://") } ?: release.htmlUrl.takeIf { it.startsWith("https://") } ?: return null
        return UpdateInfo(release.tagName.removePrefix("v"), release.body.orEmpty().trim(), download, apk?.takeIf { it.startsWith("https://") })
    }

    /** True when [remote] (for example "v0.5.0") is a higher version than [current] ("0.4.0"). */
    internal fun isNewer(remote: String, current: String): Boolean {
        val r = numbers(remote)
        val c = numbers(current)
        if (r.isEmpty()) return false
        for (i in 0 until maxOf(r.size, c.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = c.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun numbers(v: String): List<Int> =
        v.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
            .split('.').map { it.toIntOrNull() ?: return emptyList() }
}
