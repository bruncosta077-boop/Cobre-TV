package app.cobre.tv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

internal data class ArtistInfo(
    val title: String,
    val description: String?,
    val extract: String,
    val articleUrl: String?,
    val language: String,
)

/** Optional, cached band context. A lookup failure never blocks the Desktop library. */
internal object ArtistInfoRepository {
    private data class Cached(val savedAt: Long, val info: ArtistInfo?)
    private val cache = ConcurrentHashMap<String, Cached>()

    suspend fun lookup(artist: String): ArtistInfo? = withContext(Dispatchers.IO) {
        val name = artist.trim().take(160)
        if (name.isBlank()) return@withContext null
        val key = name.lowercase()
        cache[key]?.takeIf { System.currentTimeMillis() - it.savedAt < CACHE_TTL_MS }?.let { return@withContext it.info }

        val result = fetch(name, "pt") ?: fetch(name, "en")
        cache[key] = Cached(System.currentTimeMillis(), result)
        result
    }

    private fun fetch(name: String, language: String): ArtistInfo? {
        val page = URLEncoder.encode(name.replace(' ', '_'), Charsets.UTF_8.name()).replace("+", "%20")
        val connection = (URL("https://$language.wikipedia.org/api/rest_v1/page/summary/$page").openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 2_500
            readTimeout = 3_500
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "CobreTV/0.8 (music library artist context)")
        }
        return try {
            if (connection.responseCode !in 200..299) return null
            parseSummary(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }, language)
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseSummary(raw: String, language: String): ArtistInfo? = runCatching {
        val json = JSONObject(raw)
        val type = json.optString("type")
        val title = json.optString("title").trim()
        val extract = json.optString("extract").replace(Regex("\\s+"), " ").trim()
        if (title.isBlank() || extract.length < 50 || type == "disambiguation" || type == "no-extract") return null
        val description = json.optString("description").takeIf { it.isNotBlank() && it != "null" }
        val articleUrl = json.optJSONObject("content_urls")?.optJSONObject("desktop")?.optString("page")
            ?.takeIf { it.startsWith("https://") }
        ArtistInfo(title, description, extract.take(MAX_EXTRACT_CHARS), articleUrl, language)
    }.getOrNull()

    private const val CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MAX_EXTRACT_CHARS = 720
}
