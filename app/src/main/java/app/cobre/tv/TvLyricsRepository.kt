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
import java.util.concurrent.ConcurrentHashMap

internal data class TvLyricLine(val atMs: Long?, val text: String)
internal data class TvLyrics(val lines: List<TvLyricLine>, val source: String, val instrumental: Boolean = false) {
    val synchronized: Boolean get() = lines.any { it.atMs != null }
    fun activeLine(positionMs: Long): Int = lines.indexOfLast { it.atMs != null && it.atMs <= positionMs }
}

/** Letra do Desktop (arquivo .lrc, tags e a escolhida nele) ou, sem ela, do LRCLIB.
 *  Só os dados da faixa são enviados para a busca; o áudio nunca sai da rede. */
internal object TvLyricsRepository {
    private data class Cached(val time: Long, val value: TvLyrics?)
    private val cache = ConcurrentHashMap<String, Cached>()

    /** [desktop] consulta a letra no computador; computadores antigos não têm essa rota e respondem que não há. */
    suspend fun load(artist: String, title: String, album: String, durationSeconds: Long,
                     desktop: (suspend () -> String?)? = null): TvLyrics? = withContext(Dispatchers.IO) {
        val answer = try { desktop?.invoke() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
        val own = answer?.takeIf(String::isNotBlank)
        if (own != null && LyricsMatch.isSynced(own)) return@withContext parse(own, "Computador")
        val online = if (artist.isBlank() || title.isBlank()) null else online(artist, title, album, durationSeconds)
        if (own == null) return@withContext online
        if (online?.synchronized == true && LyricsMatch.sameText(own, online.lines.joinToString("\n") { it.text })) online
        else parse(own, "Computador")
    }

    private fun online(artist: String, title: String, album: String, durationSeconds: Long): TvLyrics? {
        val key = "${LyricsMatch.plain(artist)}|${LyricsMatch.plain(title)}|${LyricsMatch.plain(album)}|$durationSeconds"
        cache[key]?.takeIf { System.currentTimeMillis() - it.time < if (it.value == null) NEGATIVE_TTL else CACHE_TTL }?.let { return it.value }
        // Timeouts and rate limits must not become a cached "no lyrics" result.
        val found = try { fetch(artist, title, album, durationSeconds) } catch (_: Exception) { return null }
        cache[key] = Cached(System.currentTimeMillis(), found)
        return found
    }

    private fun fetch(artist: String, title: String, album: String, duration: Long): TvLyrics? {
        val deadline = System.currentTimeMillis() + LOOKUP_BUDGET_MS
        val seconds = duration.toDouble()
        val cleanTitle = LyricsMatch.cleanTitle(title)
        val mainArtist = LyricsMatch.primaryArtist(artist)
        val exact = linkedMapOf("artist_name" to artist, "track_name" to title)
        if (album.isNotBlank()) exact["album_name"] = album
        val rounded = kotlin.math.round(seconds).toLong()
        if (rounded in 1..3_600) exact["duration"] = rounded.toString()
        val found = mutableListOf<JSONObject>()
        // A busca não prende ao álbum: a mesma gravação costuma estar cadastrada pela coletânea ou pelo single.
        for (address in listOf("get?" + query(exact), "search?" + query(mapOf("track_name" to cleanTitle, "artist_name" to mainArtist)),
            "search?" + query(mapOf("q" to "$cleanTitle $mainArtist")))) {
            // Uma consulta que falha não esconde o que as anteriores acharam.
            val answer = try { request("https://lrclib.net/api/$address", deadline) } catch (error: IOException) { if (found.isEmpty()) throw error else break }
            when (answer) {
                is JSONObject -> found += answer
                is JSONArray -> for (i in 0 until answer.length()) answer.optJSONObject(i)?.let(found::add)
            }
            val best = LyricsMatch.select(found, artist, title, album, seconds) ?: continue
            if (best.optBoolean("instrumental") || LyricsMatch.usableSync(best, seconds)) return lyricsOf(best, seconds)
        }
        return LyricsMatch.select(found, artist, title, album, seconds)?.let { best -> lyricsOf(best, seconds) }
    }

    private fun lyricsOf(json: JSONObject, seconds: Double): TvLyrics? =
        if (json.optBoolean("instrumental")) TvLyrics(emptyList(), "LRCLIB", instrumental = true)
        else LyricsMatch.textOf(json, seconds)?.let { parse(it) }

    internal fun parse(raw: String, source: String = "LRCLIB"): TvLyrics? =
        LyricsMatch.parse(raw).map { (time, line) -> TvLyricLine(time, line) }.takeIf { it.isNotEmpty() }?.let { TvLyrics(it, source) }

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

    private fun query(values: Map<String, String>) = values.entries.joinToString("&") {
        "${URLEncoder.encode(it.key, Charsets.UTF_8.name())}=${URLEncoder.encode(it.value, Charsets.UTF_8.name())}"
    }
    private const val CACHE_TTL = 12 * 60 * 60 * 1_000L
    private const val NEGATIVE_TTL = 30 * 60 * 1_000L
    private const val MAX_RESPONSE_BYTES = 1_000_000
    private const val LOOKUP_BUDGET_MS = 24_000L
}

