package app.cobre.tv

import org.json.JSONArray
import java.net.URI

internal const val TV_RELEASES = "https://github.com/bruncosta077-boop/Cobre-TV/releases"
internal const val TV_RELEASES_API = "https://api.github.com/repos/bruncosta077-boop/Cobre-TV/releases?per_page=35"
internal const val MAX_TV_APK_BYTES = 96L * 1024 * 1024

internal data class TvUpdate(val version: String, val notes: String, val sha256: String, val bytes: Long) {
    val downloadUrl: String get() = "$TV_RELEASES/download/v$version/Cobre-TV-$version.apk"
}

private val tvVersionPattern = Regex("([0-9]{1,5})\\.([0-9]{1,5})\\.([0-9]{1,5})(?:-(alpha|beta|rc)\\.([0-9]{1,5}))?")
private val tvDigestPattern = Regex("[0-9a-f]{64}")

private fun tvVersionParts(value: String): List<Int>? {
    val m = tvVersionPattern.matchEntire(value) ?: return null
    val stage = when (m.groupValues[4]) {
        "alpha" -> 0
        "beta" -> 1
        "rc" -> 2
        else -> 3
    }
    return listOf(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(),
        stage, m.groupValues[5].toIntOrNull() ?: 0)
}

internal fun compareTvVersions(left: String, right: String): Int {
    val a = requireNotNull(tvVersionParts(left))
    val b = requireNotNull(tvVersionParts(right))
    for (i in a.indices) if (a[i] != b[i]) return a[i].compareTo(b[i])
    return 0
}

internal fun selectTvUpdate(releases: JSONArray, current: String): TvUpdate? {
    if (tvVersionParts(current) == null) return null
    return (0 until releases.length()).mapNotNull { index ->
        val release = releases.optJSONObject(index) ?: return@mapNotNull null
        val tag = release.optString("tag_name")
        val version = tag.removePrefix("v")
        if (!tag.startsWith("v") || tvVersionParts(version) == null || release.optBoolean("draft") ||
            compareTvVersions(version, current) <= 0) return@mapNotNull null
        if ('-' !in current && ('-' in version || release.optBoolean("prerelease"))) return@mapNotNull null
        val assets = release.optJSONArray("assets") ?: return@mapNotNull null
        val asset = (0 until assets.length()).mapNotNull(assets::optJSONObject)
            .singleOrNull { it.optString("name") == "Cobre-TV-$version.apk" } ?: return@mapNotNull null
        val update = tvUpdateRecord(version, release.optString("body"), asset.optString("digest"), asset.optLong("size"))
            ?: return@mapNotNull null
        update.takeIf { it.downloadUrl == asset.optString("browser_download_url") }
    }.maxWithOrNull { left, right -> compareTvVersions(left.version, right.version) }
}

internal fun tvUpdateRecord(version: String, notes: String, assetDigest: String, size: Long): TvUpdate? {
    if (tvVersionParts(version) == null || !assetDigest.startsWith("sha256:") || size !in 1..MAX_TV_APK_BYTES) return null
    val digest = assetDigest.removePrefix("sha256:").lowercase()
    return if (tvDigestPattern.matches(digest)) TvUpdate(version, notes.take(8_000), digest, size) else null
}

internal fun trustedTvAssetLocation(value: URI): Boolean =
    value.scheme == "https" && value.rawUserInfo == null && value.rawFragment == null &&
        (value.port == -1 || value.port == 443) && (value.host == "release-assets.githubusercontent.com" ||
        (value.host == "github.com" && value.rawPath.startsWith("/bruncosta077-boop/Cobre-TV/releases/download/")))

internal fun tvReleaseNotes(raw: String): String = raw.lineSequence()
    .filterNot { it.trimStart().startsWith("<!--") }
    .map { it.trim().removePrefix("### ").removePrefix("## ").removePrefix("# ").replace("**", "") }
    .joinToString("\n").trim().ifBlank { "Notas indisponíveis nesta versão." }
