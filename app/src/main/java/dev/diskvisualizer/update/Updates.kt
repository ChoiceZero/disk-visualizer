package dev.diskvisualizer.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

const val REPO_URL = "https://github.com/ChoiceZero/disk-visualizer"
const val RELEASES_URL = "$REPO_URL/releases"
private const val RELEASES_API = "https://api.github.com/repos/ChoiceZero/disk-visualizer/releases?per_page=20"

/** A published GitHub release. */
data class Release(val tag: String, val url: String, val prerelease: Boolean)

/**
 * An app version as the release workflow numbers them: `x.y.z` for a release, `x.y.z.n` for the
 * n-th pre-release of `x.y.z`. Ordered like the versionCode scheme in `.github/scripts/next-version.sh`:
 * a release sorts after its own pre-releases.
 */
data class AppVersion(val major: Int, val minor: Int, val patch: Int, val build: Int?) : Comparable<AppVersion> {
    val isPrerelease get() = build != null

    override fun compareTo(other: AppVersion) = compareValuesBy(
        this, other, { it.major }, { it.minor }, { it.patch }, { it.build ?: Int.MAX_VALUE },
    )

    override fun toString() = listOfNotNull(major, minor, patch, build).joinToString(".")

    companion object {
        /** Parses `1.2.3`, `v1.2.3.4` or `0.0.0-dev`; null when it isn't a version. */
        fun parse(text: String): AppVersion? {
            val parts = text.removePrefix("v").substringBefore('-').split('.')
            if (parts.size !in 3..4) return null
            val n = parts.map { it.toIntOrNull()?.takeIf { v -> v >= 0 } ?: return null }
            // A local development build (0.0.0-dev) follows pre-releases, like CI's 0.0.0.N builds.
            val build = n.getOrNull(3) ?: if ('-' in text) 0 else null
            return AppVersion(n[0], n[1], n[2], build)
        }
    }
}

/**
 * Whether update checks offer pre-releases: the user's [choice] when they made one, otherwise
 * whatever kind of version is [installed], so stable installs stay on stable releases by default.
 */
fun includePrereleases(choice: Boolean?, installed: String): Boolean =
    choice ?: (AppVersion.parse(installed)?.isPrerelease ?: true)

/** The newest release that is newer than [current], or null. Pre-releases count only with [includePrereleases]. */
fun newestUpdate(current: AppVersion, releases: List<Release>, includePrereleases: Boolean): Pair<Release, AppVersion>? =
    releases
        .filter { includePrereleases || !it.prerelease }
        .mapNotNull { r -> AppVersion.parse(r.tag)?.let { r to it } }
        .filter { (_, v) -> v > current }
        .maxByOrNull { (_, v) -> v }

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val version: AppVersion, val url: String) : UpdateState
    data class Failed(val reason: String) : UpdateState
}

/** Asks GitHub for the published releases and compares them with [currentVersion]. */
suspend fun checkForUpdate(currentVersion: String, includePrereleases: Boolean): UpdateState = withContext(Dispatchers.IO) {
    val current = AppVersion.parse(currentVersion) ?: AppVersion(0, 0, 0, 0)
    try {
        val conn = URL(RELEASES_API).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "DiskVisualizer/$currentVersion")
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) return@withContext UpdateState.Failed("No public releases found on GitHub")
            if (code != HttpURLConnection.HTTP_OK) return@withContext UpdateState.Failed("GitHub answered HTTP $code")
            val json = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            val releases = (0 until json.length()).map { json.getJSONObject(it) }
                .filterNot { it.optBoolean("draft") }
                .map { Release(it.getString("tag_name"), it.getString("html_url"), it.optBoolean("prerelease")) }
            newestUpdate(current, releases, includePrereleases)
                ?.let { (release, version) -> UpdateState.Available(version, release.url) }
                ?: UpdateState.UpToDate
        } finally {
            conn.disconnect()
        }
    } catch (e: Exception) {
        UpdateState.Failed(e.message ?: e.javaClass.simpleName)
    }
}
