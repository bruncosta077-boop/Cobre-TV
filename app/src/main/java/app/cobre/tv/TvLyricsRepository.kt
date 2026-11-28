package app.cobre.tv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

internal data class TvLyricLine(val atMs: Long?, val text: String)
internal data class TvLyrics(val lines: List<TvLyricLine>, val source: String) {
    val synchronized: Boolean get() = lines.any { it.atMs != null }
    fun activeLine(positionMs: Long): Int = lines.indexOfLast { it.atMs != null && it.atMs <= positionMs }
}

/** Optional LRCLIB lookup. Metadata is sent only to find lyrics; audio is never uploaded. */
internal object TvLyricsRepository {
    private data class Cached(val time: Long, val value: TvLyrics?)
    private val cache = ConcurrentHashMap<String, Cached>()

    suspend fun load(artist: String, title: String, album: String, durationSeconds: Long): TvLyrics? = withContext(Dispatchers.IO) {
        if (artist.isBlank() || title.isBlank()) return@withContext null
        val key = "${norm(artist)}|${norm(title)}|${norm(album)}"
        cache[key]?.takeIf { System.currentTimeMillis() - it.time < if (it.value == null) NEGATIVE_TTL else CACHE_TTL }?.let { return@withContext it.value }
        val found = runCatching { fetch(artist, title, album, durationSeconds) }.getOrNull()
        cache[key] = Cached(System.currentTimeMillis(), found)
        found
    }

    private fun fetch(artist: String, title: String, album: String, duration: Long): TvLyrics? {
        val params = linkedMapOf("artist_name" to artist, "track_name" to title)
        if (album.isNotBlank()) params["album_name"] = album
        if (duration > 0) params["duration"] = duration.toString()
        val direct = request("https://lrclib.net/api/get?${query(params)}") as? JSONObject
        best(direct)?.let { return it }
        val results = request("https://lrclib.net/api/search?${query(mapOf("artist_name" to artist, "track_name" to title))}") as? JSONArray ?: return null
        val match = (0 until results.length()).mapNotNull(results::optJSONObject)
            .filter { norm(it.optString("trackName")) == norm(title) && norm(it.optString("artistName")) == norm(artist) }
            .minByOrNull { candidate ->
                val seconds = candidate.optDouble("duration", -1.0)
                if (duration > 0 && seconds >= 0) kotlin.math.abs(seconds - duration) else 0.0
            }
        return best(match)
    }

    private fun best(json: JSONObject?): TvLyrics? {
        if (json == null || json.optBoolean("instrumental")) return null
        val raw = json.optString("syncedLyrics").takeIf(String::isNotBlank)
            ?: json.optString("plainLyrics").takeIf(String::isNotBlank) ?: return null
        return parse(raw)
    }

    internal fun parse(raw: String): TvLyrics? {
        val lines = raw.lineSequence().mapNotNull { line ->
            val stamp = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")
            val match = stamp.find(line)
            val text = line.replace(stamp, "").trim()
            if (text.isBlank()) null else {
                val at = match?.let {
                    val fraction = it.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
                    (it.groupValues[1].toLong() * 60 + it.groupValues[2].toLong()) * 1000 + fraction
                }
                TvLyricLine(at, text)
            }
        }.toList().take(2_000)
        return lines.takeIf(List<TvLyricLine>::isNotEmpty)?.let { TvLyrics(it, "LRCLIB") }
    }

    private fun request(address: String): Any? {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 3_500; readTimeout = 4_500; requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "CobreTV/0.8 (lyrics lookup)")
        }
        return try {
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().take(MAX_RESPONSE_CHARS) }
            if (body.trimStart().startsWith("[")) JSONArray(body) else JSONObject(body)
        } catch (_: Exception) { null } finally { connection.disconnect() }
    }

    private fun query(values: Map<String, String>) = values.entries.joinToString("&") {
        "${URLEncoder.encode(it.key, Charsets.UTF_8.name())}=${URLEncoder.encode(it.value, Charsets.UTF_8.name())}"
    }
    private fun norm(value: String) = Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace(Regex("[^a-z0-9]+"), "")

    private const val CACHE_TTL = 12 * 60 * 60 * 1_000L
    private const val NEGATIVE_TTL = 30 * 60 * 1_000L
    private const val MAX_RESPONSE_CHARS = 1_000_000
}
