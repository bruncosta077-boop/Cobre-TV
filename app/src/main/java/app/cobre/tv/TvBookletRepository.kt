package app.cobre.tv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal data class TvBookletEdition(val id: String, val date: String, val region: String, val format: String, val trackCount: Int, val score: Int) {
    val label: String get() = listOf(date, region, format, trackCount.takeIf { it > 0 }?.let { plural(it, "faixa", "faixas") }.orEmpty())
        .filter(String::isNotBlank).joinToString(" · ").ifBlank { "Edição cadastrada" }
}

internal data class TvBookletCredit(val name: String, val roles: List<String>)
internal data class TvBookletCredits(val production: List<TvBookletCredit>, val musicians: List<TvBookletCredit>)

internal object TvBookletRepository {
    private const val MUSICBRAINZ = "https://musicbrainz.org/ws/2/"
    private const val COVER_ARCHIVE = "https://coverartarchive.org/release/"
    private const val SERVICE_AGENT = "CobreTV/0.43 (+https://github.com/bruncosta077-boop/Cobre-TV)"
    private const val MAX_JSON = 2 * 1024 * 1024
    private val catalogGate = Mutex()
    private var lastMusicRequest = -1_100L
    private val editions = LruCache<String, List<TvBookletEdition>>(30)
    private val releaseCredits = LruCache<String, TvBookletCredits>(24)
    private val covers = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun editions(album: DesktopAlbum): List<TvBookletEdition> {
        if (album.artist.isBlank() || album.title.isBlank()) return emptyList()
        val year = albumYear(album)
        val key = listOf(album.artist, album.title, year, album.tracks.size).joinToString("\n")
        editions.get(key)?.let { return it }
        val query = "release:\"${lucene(album.title)}\" AND artist:\"${lucene(album.artist)}\""
        val json = musicRequest("release?query=${encode(query)}&limit=25&fmt=json")
        return matchBookletEditions(json, album.title, album.artist, year, album.tracks.size).also { editions.put(key, it) }
    }

    suspend fun credits(edition: TvBookletEdition): TvBookletCredits {
        releaseCredits.get(edition.id)?.let { return it }
        val json = musicRequest("release/${edition.id}?inc=recordings%2Bartist-rels%2Brecording-level-rels&fmt=json")
        return parseBookletCredits(json).also { releaseCredits.put(edition.id, it) }
    }

    suspend fun backCover(edition: TvBookletEdition): Bitmap? = withContext(Dispatchers.IO) {
        if (!bookletId.matches(edition.id)) return@withContext null
        covers.get(edition.id)?.let { return@withContext it }
        val bytes = request(COVER_ARCHIVE + edition.id + "/back-500", MAX_JSON, allowArchiveRedirect = true) ?: return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest !in 1..4_000) return@withContext null
        val options = BitmapFactory.Options().apply { inSampleSize = coverSampleSize(longest, 500) }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.also { covers.put(edition.id, it) }
    }

    private suspend fun musicRequest(path: String): JSONObject = withContext(Dispatchers.IO) {
        catalogGate.withLock {
            val since = SystemClock.elapsedRealtime() - lastMusicRequest
            if (since < 1_100L) delay(1_100L - since)
            lastMusicRequest = SystemClock.elapsedRealtime()
            val bytes = request(MUSICBRAINZ + path, MAX_JSON, allowArchiveRedirect = false) ?: throw IOException("Edição indisponível.")
            JSONObject(bytes.toString(Charsets.UTF_8))
        }
    }

    private suspend fun request(address: String, limit: Int, allowArchiveRedirect: Boolean): ByteArray? {
        var uri = URI(address)
        repeat(if (allowArchiveRedirect) 5 else 1) {
            currentCoroutineContext().ensureActive()
            val connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 4_000
                readTimeout = 5_000
                setRequestProperty("User-Agent", SERVICE_AGENT)
                setRequestProperty("Accept", if (allowArchiveRedirect) "image/*" else "application/json")
            }
            try {
                when (val code = connection.responseCode) {
                    404 -> return null
                    HttpURLConnection.HTTP_OK -> {
                        if ((connection.getHeaderField("Content-Length")?.toLongOrNull() ?: 0L) > limit) throw IOException("Encarte grande demais.")
                        if (allowArchiveRedirect && !connection.contentType.orEmpty().startsWith("image/")) return null
                        return connection.inputStream.use { input ->
                            val buffer = ByteArray(8192)
                            val output = ByteArrayOutputStream()
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                if (output.size() + read > limit) throw IOException("Encarte grande demais.")
                                output.write(buffer, 0, read)
                            }
                            output.toByteArray()
                        }
                    }
                    in 300..399 -> {
                        if (!allowArchiveRedirect) throw IOException("Redirecionamento não esperado.")
                        val redirected = uri.resolve(connection.getHeaderField("Location") ?: return null)
                        val host = redirected.host?.lowercase(Locale.ROOT).orEmpty()
                        if (host != "coverartarchive.org" && host != "archive.org" && !host.endsWith(".archive.org")) return null
                        if (redirected.userInfo != null || redirected.port !in listOf(-1, 443) || redirected.scheme !in listOf("https", "http")) return null
                        uri = if (redirected.scheme == "https") redirected else URI("https" + redirected.toASCIIString().removePrefix("http"))
                    }
                    else -> throw IOException("Encarte indisponível ($code).")
                }
            } finally { connection.disconnect() }
        }
        return null
    }

    private fun lucene(value: String) = value.take(240).replace("\\", "\\\\").replace("\"", "\\\"")
    private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())
}

private val bookletId = Regex("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")

private fun bookletFold(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

internal fun matchBookletEditions(payload: JSONObject, title: String, artist: String, year: Int?, tracks: Int): List<TvBookletEdition> {
    val releases = payload.optJSONArray("releases").objects()
    val wantedTitle = bookletFold(title)
    val wantedArtist = bookletFold(artist)
    if (wantedTitle.isBlank() || wantedArtist.isBlank()) return emptyList()
    return releases.mapNotNull { entry ->
        val id = entry.optString("id")
        val credit = entry.optJSONArray("artist-credit").objects().joinToString("") {
            it.optString("name").ifBlank { it.optJSONObject("artist")?.optString("name").orEmpty() } + it.optString("joinphrase")
        }
        if (!bookletId.matches(id) || bookletFold(entry.optString("title")) != wantedTitle || bookletFold(credit) != wantedArtist) return@mapNotNull null
        val date = entry.optString("date").take(10)
        val count = entry.optInt("track-count")
        val score = (if (year != null && date.take(4).toIntOrNull() == year) 3 else 0) +
            (if (tracks > 0 && tracks == count) 4 else 0) + if (entry.optString("status") == "Official") 1 else 0
        val format = entry.optJSONArray("media").objects().map { it.optString("format") }.filter(String::isNotBlank)
            .distinct().take(2).joinToString(" / ").take(48)
        TvBookletEdition(id, date, entry.optString("country").take(4), format, count, score)
    }.distinctBy(TvBookletEdition::id).sortedWith(compareByDescending<TvBookletEdition> { it.score }.thenBy { it.date.ifBlank { "9999" } }).take(8)
}

private val productionRoles = mapOf("producer" to "Produção", "executive producer" to "Produção executiva",
    "engineer" to "Engenharia", "mix" to "Mixagem", "mastering" to "Masterização", "recording" to "Gravação",
    "arranger" to "Arranjo", "writer" to "Composição", "composer" to "Composição", "lyricist" to "Letra")
private val musicianRoles = mapOf("instrument" to "Instrumento", "performer" to "Músico", "vocal" to "Vocal",
    "conductor" to "Regência", "orchestra" to "Orquestra", "programming" to "Programação")
private val instruments = mapOf("electric guitar" to "Guitarra elétrica", "guitar" to "Guitarra", "bass guitar" to "Baixo",
    "drums" to "Bateria", "keyboard" to "Teclado", "lead vocals" to "Vocal principal", "background vocals" to "Vocal de apoio")

internal fun parseBookletCredits(release: JSONObject): TvBookletCredits {
    val production = linkedMapOf<String, MutableSet<String>>()
    val musicians = linkedMapOf<String, MutableSet<String>>()
    fun read(source: JSONObject) {
        for (relation in source.optJSONArray("relations").objects()) {
            val artist = relation.optJSONObject("artist") ?: continue
            val name = artist.optString("name").trim().take(120)
            if (name.isBlank()) continue
            val type = relation.optString("type")
            val role = productionRoles[type]
            val musician = musicianRoles[type]
            if (role != null) production.getOrPut(name, ::linkedSetOf).add(role)
            else if (musician != null) {
                val attributes = relation.optJSONArray("attributes")
                val description = (0 until minOf(attributes?.length() ?: 0, 6)).mapNotNull { index ->
                    attributes?.optString(index)?.takeIf(String::isNotBlank)?.take(45)?.let { instruments[it] ?: it.replaceFirstChar(Char::uppercaseChar) }
                }.joinToString(", ").ifBlank { musician }
                musicians.getOrPut(name, ::linkedSetOf).add(description)
            }
        }
    }
    read(release)
    for (disc in release.optJSONArray("media").objects()) {
        for (track in disc.optJSONArray("tracks").objects()) track.optJSONObject("recording")?.let(::read)
    }
    fun credits(rows: Map<String, Set<String>>) = rows.entries.take(60).map { (name, roles) -> TvBookletCredit(name, roles.take(5)) }
    return TvBookletCredits(credits(production), credits(musicians))
}

private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList()
    else (0 until length()).mapNotNull(::optJSONObject)
