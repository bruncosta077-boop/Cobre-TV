package app.cobre.tv

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.io.IOException
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

internal data class TvLyricLine(val atMs: Long?, val text: String)
internal data class TvLyrics(val lines: List<TvLyricLine>, val source: String, val instrumental: Boolean = false) {
    val synchronized: Boolean get() = lines.any { it.atMs != null }
    fun activeLine(positionMs: Long): Int = lines.indexOfLast { it.atMs != null && it.atMs <= positionMs }
}

/** Optional LRCLIB lookup. Metadata is sent only to find lyrics; audio is never uploaded. */
internal object TvLyricsRepository {
    private data class Cached(val time: Long, val value: TvLyrics?)
    private val cache = ConcurrentHashMap<String, Cached>()

    suspend fun load(artist: String, title: String, album: String, durationSeconds: Long): TvLyrics? = withContext(Dispatchers.IO) {
        if (artist.isBlank() || title.isBlank()) return@withContext null
        val key = "${norm(artist)}|${norm(title)}|${norm(album)}|$durationSeconds"
        cache[key]?.takeIf { System.currentTimeMillis() - it.time < if (it.value == null) NEGATIVE_TTL else CACHE_TTL }?.let { return@withContext it.value }
        // Timeouts and rate limits must not become a cached "no lyrics" result.
        val found = try {
            fetch(artist, title, album, durationSeconds)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withContext null
        }
        cache[key] = Cached(System.currentTimeMillis(), found)
        found
    }

    private fun fetch(artist: String, title: String, album: String, duration: Long): TvLyrics? {
        val deadline = System.currentTimeMillis() + LOOKUP_BUDGET_MS
        val params = linkedMapOf("artist_name" to artist, "track_name" to title)
        if (album.isNotBlank()) params["album_name"] = album
        if (duration > 0) params["duration"] = duration.toString()
        val direct = request("https://lrclib.net/api/get?${query(params)}", deadline) as? JSONObject
        selectLyricsRecord(listOfNotNull(direct), artist, title, album, duration)?.let { return best(it) }

        val structured = request("https://lrclib.net/api/search?${query(mapOf(
            "artist_name" to artist, "track_name" to title, "album_name" to album
        ))}", deadline) as? JSONArray
        structured?.let { selectLyricsRecord((0 until it.length()).mapNotNull(it::optJSONObject), artist, title, album, duration)?.let { chosen -> return best(chosen) } }

        val broad = request("https://lrclib.net/api/search?${query(mapOf(
            "q" to listOf(title, artist, album).filter(String::isNotBlank).joinToString(" ")
        ))}", deadline) as? JSONArray ?: return null
        val chosen = selectLyricsRecord((0 until broad.length()).mapNotNull(broad::optJSONObject), artist, title, album, duration) ?: return null
        return best(chosen)
    }

    private fun best(json: JSONObject): TvLyrics? {
        if (json.optBoolean("instrumental")) return TvLyrics(emptyList(), "LRCLIB", instrumental = true)
        val raw = json.optString("syncedLyrics").takeIf(String::isNotBlank)
            ?: json.optString("plainLyrics").takeIf(String::isNotBlank) ?: return null
        return parse(raw)
    }

    internal fun parse(raw: String): TvLyrics? {
        val stamp = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
        val lines = buildList {
            for (line in raw.lineSequence()) {
                val matches = stamp.findAll(line).toList()
                val text = line.replace(stamp, "").trim()
                if (text.isBlank()) continue
                if (matches.isEmpty()) {
                    add(TvLyricLine(null, text))
                    continue
                }
                for (match in matches) {
                    val minutes = match.groupValues[1].toLongOrNull() ?: continue
                    val seconds = match.groupValues[2].toLongOrNull() ?: continue
                    if (seconds > 59) continue
                    val fraction = match.groupValues[3]
                    val millis = when (fraction.length) {
                        1 -> (fraction.toLongOrNull() ?: 0) * 100
                        2 -> (fraction.toLongOrNull() ?: 0) * 10
                        else -> fraction.toLongOrNull() ?: 0
                    }
                    add(TvLyricLine((minutes * 60 + seconds) * 1_000 + millis.coerceIn(0, 999), text))
                    if (size >= 2_000) break
                }
                if (size >= 2_000) break
            }
        }.withIndex()
            .sortedWith(compareBy<IndexedValue<TvLyricLine>>({ it.value.atMs ?: Long.MAX_VALUE }, { it.index }))
            .map { it.value }
            .take(2_000)
        return lines.takeIf(List<TvLyricLine>::isNotEmpty)?.let { TvLyrics(it, "LRCLIB") }
    }

    private fun request(address: String, deadline: Long): Any? {
        repeat(2) { attempt ->
            val remaining = deadline - System.currentTimeMillis()
            if (remaining <= 0) throw IOException("Busca LRCLIB excedeu o tempo limite")
            val connection = (URL(address).openConnection() as HttpURLConnection).apply {
                connectTimeout = minOf(3_500L, remaining).toInt()
                readTimeout = minOf(4_500L, remaining).toInt()
                requestMethod = "GET"
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "CobreTV/${BuildConfig.VERSION_NAME} (https://github.com/bruncosta077-boop/Cobre-TV)")
            }
            try {
                val code = connection.responseCode
                if (code == 429 && attempt == 0) {
                    val retrySeconds = connection.getHeaderField("Retry-After")?.toLongOrNull()?.coerceIn(1, 3) ?: 1L
                    Thread.sleep(minOf(retrySeconds * 1_000, (deadline - System.currentTimeMillis()).coerceAtLeast(0)))
                    return@repeat
                }
                if (code == HttpURLConnection.HTTP_NOT_FOUND) return null
                if (code != HttpURLConnection.HTTP_OK) throw IOException("LRCLIB HTTP $code")
                val body = connection.inputStream.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8_192)
                    var total = 0
                    while (true) {
                        val readRemaining = deadline - System.currentTimeMillis()
                        if (readRemaining <= 0) throw IOException("Busca LRCLIB excedeu o tempo limite")
                        connection.readTimeout = minOf(4_500L, readRemaining).toInt()
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_RESPONSE_BYTES) throw IOException("Resposta LRCLIB excede o limite")
                        out.write(buffer, 0, count)
                    }
                    out.toString(Charsets.UTF_8.name())
                }
                return if (body.trimStart().startsWith("[")) JSONArray(body) else JSONObject(body)
            } finally { connection.disconnect() }
        }
        throw IOException("LRCLIB continua limitando a busca")
    }

    private fun selectLyricsRecord(records: List<JSONObject>, artist: String, title: String, album: String, duration: Long): JSONObject? {
        return records.asSequence().take(20).mapNotNull { record ->
            if (!record.optBoolean("instrumental") && record.optString("syncedLyrics").isBlank() && record.optString("plainLyrics").isBlank()) return@mapNotNull null
            val titleScore = tokenSimilarity(title, record.optString("trackName"))
            val artistScore = tokenSimilarity(artist, record.optString("artistName"))
            if (titleScore < .55 || artistScore < .40) return@mapNotNull null
            var score = titleScore * .58 + artistScore * .34
            if (album.isNotBlank() && record.optString("albumName").isNotBlank()) score += tokenSimilarity(album, record.optString("albumName")) * .08
            else if (album.isNotBlank()) score += .04
            val foundDuration = record.optDouble("duration", -1.0)
            if (duration > 0 && foundDuration > 0) {
                val difference = kotlin.math.abs(foundDuration - duration.toDouble())
                score += when { difference <= 3 -> .04; difference <= 12 -> .02; difference > 45 -> -.08; else -> 0.0 }
            }
            if (record.optString("syncedLyrics").isNotBlank()) score += .005
            record to score.coerceIn(0.0, 1.0)
        }.filter { it.second >= .72 }.maxByOrNull { it.second }?.first
    }

    private fun query(values: Map<String, String>) = values.entries.joinToString("&") {
        "${URLEncoder.encode(it.key, Charsets.UTF_8.name())}=${URLEncoder.encode(it.value, Charsets.UTF_8.name())}"
    }
    private fun normalizedTokens(value: String): List<String> = Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFKD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace(Regex("\\s*[\\[(][^\\])]*(?:remaster(?:ed)?|radio edit|single version|album version|deluxe edition)[^\\])]*[\\])]", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\b(feat(?:uring)?|ft)\\.?\\s+.*$", RegexOption.IGNORE_CASE), " ")
        .split(Regex("[^\\p{L}\\p{N}]+")).filter(String::isNotBlank)

    private fun norm(value: String) = normalizedTokens(value).joinToString("")

    private fun tokenSimilarity(left: String, right: String): Double {
        val a = normalizedTokens(left).toSet()
        val b = normalizedTokens(right).toSet()
        if (a.isEmpty() || b.isEmpty()) return 0.0
        return 2.0 * a.intersect(b).size / (a.size + b.size)
    }

    private const val CACHE_TTL = 12 * 60 * 60 * 1_000L
    private const val NEGATIVE_TTL = 30 * 60 * 1_000L
    private const val MAX_RESPONSE_BYTES = 1_000_000
    private const val LOOKUP_BUDGET_MS = 24_000L
}

