package app.cobre.tv

import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class DesktopTrack(
    val id: Int,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int,
    val durationSeconds: Long,
    val trackNumber: Int,
    val genre: String = "",
    val format: String = "",
    val codec: String = "",
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val lossless: Boolean = false,
    val hiRes: Boolean = false,
    val qualitySpec: String = "",
)

val DesktopTrack.qualityLabel: String
    get() {
        val container = format.trim().uppercase()
        val codecName = codec.trim().uppercase()
        val fileType = if (container == "M4A" && codecName in setOf("ALAC", "AAC")) "$codecName (M4A)"
            else container.ifBlank { codecName }
        val details = qualitySpec.trim().ifBlank {
            buildList {
                if (lossless && bitDepth > 0) add("$bitDepth bit")
                if (sampleRateHz > 0) add("${sampleRateHz / 1000.0} kHz")
                if (!lossless && bitrateKbps > 0) add("$bitrateKbps kbps")
            }.joinToString(" · ")
        }
        return listOf(fileType, details).filter(String::isNotBlank).joinToString(" · ")
    }

data class DesktopAlbum(val id: String, val title: String, val artist: String, val tracks: List<DesktopTrack>) {
    val coverTrackId: Int get() = tracks.first().id
}

/** Loads metadata and stream URLs directly from a paired Desktop. The Cobre Server never carries audio. */
class DesktopLibraryRepository(context: Context) {
    private val coverCacheDir = java.io.File(context.applicationContext.cacheDir, "cobre-tv-covers").apply { mkdirs() }
    suspend fun load(origin: String, grantToken: String): List<DesktopAlbum> = withContext(Dispatchers.IO) {
        require(grantToken.isNotBlank()) { "Autorize esta TV no Cobre Desktop antes de carregar a biblioteca." }
        val base = normalizeOrigin(origin)
        val endpoint = Uri.parse(base).buildUpon().appendPath("v1").appendPath("library").build()
        val connection = (URL(endpoint.toString()).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 6_000
            readTimeout = 20_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-store")
            setRequestProperty("Authorization", "Bearer $grantToken")
        }
        val tracks = try {
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val errorCode = runCatching { JSONObject(detail).optString("error") }.getOrDefault("")
                throw IllegalStateException(when (status) {
                    HttpURLConnection.HTTP_UNAUTHORIZED -> "A permissão da TV expirou ou foi revogada. Conecte o computador novamente."
                    HttpURLConnection.HTTP_FORBIDDEN -> "A permissão aprovada não inclui acesso à biblioteca. Revogue e autorize novamente."
                    HttpURLConnection.HTTP_UNAVAILABLE -> when (errorCode) {
                        "cobre_id_unreachable" -> "O Desktop respondeu, mas não alcança o Cobre Server para validar a permissão. Confira se o Server está ativo e se o endereço dele nas configurações do Desktop está correto."
                        "cobre_id_unavailable", "authorization_unavailable" -> "O Desktop está conectado, mas o Cobre Server não conseguiu validar a permissão agora. Confira o estado do Server e tente Atualizar biblioteca."
                        else -> "O Desktop respondeu, mas a validação no Cobre Server está indisponível. Confira se os dois aplicativos usam o mesmo Server."
                    }
                    else -> "Desktop respondeu HTTP $status ${detail.take(120)}".trim()
                })
            }
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_CATALOG_BYTES) throw IllegalStateException("O catálogo do Desktop excede o limite de segurança.")
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
            val list = JSONObject(bytes.toString(Charsets.UTF_8)).optJSONArray("tracks")
                ?: throw IllegalStateException("O Desktop retornou um catálogo inválido.")
            buildList {
                for (index in 0 until list.length()) {
                    val row = list.optJSONObject(index) ?: continue
                    val id = row.optInt("id", -1)
                    if (id < 0) continue
                    add(DesktopTrack(
                        id = id,
                        title = row.optString("title").ifBlank { "Faixa sem título" },
                        artist = row.optString("artist").ifBlank { "Artista desconhecido" },
                        album = row.optString("album").ifBlank { "Sem álbum" },
                        year = row.optInt("year").coerceAtLeast(0),
                        durationSeconds = row.optLong("durationSeconds").coerceAtLeast(0),
                        trackNumber = row.optInt("trackNumber").coerceAtLeast(0),
                        genre = row.optString("genre").takeUnless { it == "null" }.orEmpty(),
                        format = row.optString("format").takeUnless { it == "null" }.orEmpty(),
                        codec = row.optString("codec").takeUnless { it == "null" }.orEmpty(),
                        bitrateKbps = row.optInt("bitrateKbps").coerceAtLeast(0),
                        sampleRateHz = row.optInt("sampleRateHz").coerceAtLeast(0),
                        bitDepth = row.optInt("bitDepth").coerceAtLeast(0),
                        lossless = row.optBoolean("lossless"),
                        hiRes = row.optBoolean("hiRes"),
                        qualitySpec = row.optString("qualitySpec").takeUnless { it == "null" }.orEmpty(),
                    ))
                }
            }
        } finally { connection.disconnect() }

        tracks.groupBy { "${it.artist.trim().lowercase()}\u0000${it.album.trim().lowercase()}" }
            .map { (key, items) ->
                val ordered = items.sortedWith(compareBy<DesktopTrack> { it.trackNumber.takeIf { n -> n > 0 } ?: Int.MAX_VALUE }.thenBy { it.title.lowercase() })
                DesktopAlbum(key, ordered.first().album, ordered.first().artist, ordered)
            }
            .sortedWith(compareBy<DesktopAlbum> { it.artist.lowercase() }.thenBy { it.title.lowercase() })
    }

    fun streamUri(origin: String, trackId: Int): Uri = Uri.parse(normalizeOrigin(origin)).buildUpon()
        .appendPath("v1").appendPath("tracks").appendPath(trackId.toString()).appendPath("stream").build()

    suspend fun loadCover(origin: String, trackId: Int, grantToken: String): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "${origin.trim().trimEnd('/')}|$trackId"
        coverCache.get(cacheKey)?.let { return@withContext it }
        val diskFile = coverFile(cacheKey)
        if (diskFile.isFile && System.currentTimeMillis() - diskFile.lastModified() < COVER_CACHE_TTL_MS) {
            val cached = runCatching { decodeScaled(diskFile.readBytes()) }.getOrNull()
            if (cached != null) {
                diskFile.setLastModified(System.currentTimeMillis())
                coverCache.put(cacheKey, cached)
                return@withContext cached
            }
            diskFile.delete()
        }
        val endpoint = Uri.parse(normalizeOrigin(origin)).buildUpon().appendPath("v1").appendPath("tracks")
            .appendPath(trackId.toString()).appendPath("cover").build()
        val connection = (URL(endpoint.toString()).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 6_000
            readTimeout = 10_000
            setRequestProperty("Authorization", "Bearer $grantToken")
            setRequestProperty("Cache-Control", "no-store")
        }
        try {
            val contentLength = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            if (connection.responseCode != HttpURLConnection.HTTP_OK || contentLength > MAX_COVER_BYTES) return@withContext null
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_COVER_BYTES) return@withContext null
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
            decodeScaled(bytes)?.also { bitmap ->
                coverCache.put(cacheKey, bitmap)
                saveCover(diskFile, bitmap)
            }
        } catch (_: Exception) { null } finally { connection.disconnect() }
    }

    /** Decodifica reduzindo imagens grandes: a TV mostra capas de no máximo ~700 px e tem pouca memória. */
    private fun decodeScaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest / (sample * 2) >= MAX_COVER_PIXELS) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun normalizeOrigin(raw: String): String {
        return TvNetworkEndpoint.normalize(raw, "Cobre Desktop")
    }

    private fun coverFile(key: String): java.io.File {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return java.io.File(coverCacheDir, "$digest.jpg")
    }

    private fun saveCover(file: java.io.File, bitmap: Bitmap) {
        runCatching {
            val temp = java.io.File(coverCacheDir, "${file.name}.tmp")
            temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            if (!temp.renameTo(file)) temp.delete()
            trimDiskCoverCache()
        }
    }

    private fun trimDiskCoverCache() {
        val files = coverCacheDir.listFiles()?.filter { it.isFile && it.extension == "jpg" }.orEmpty()
        val now = System.currentTimeMillis()
        files.filter { now - it.lastModified() > COVER_CACHE_TTL_MS }.forEach { it.delete() }
        var total = coverCacheDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        if (total <= COVER_CACHE_MAX_BYTES) return
        for (oldest in coverCacheDir.listFiles()?.filter { it.isFile && it.extension == "jpg" }?.sortedBy { it.lastModified() }.orEmpty()) {
            total -= oldest.length()
            oldest.delete()
            if (total <= COVER_CACHE_MAX_BYTES) break
        }
    }

    companion object {
        private const val MAX_CATALOG_BYTES = 8 * 1024 * 1024
        private const val MAX_COVER_BYTES = 1024 * 1024
        private const val MAX_COVER_PIXELS = 700
        private const val COVER_CACHE_BYTES = 24 * 1024 * 1024
        private const val COVER_CACHE_MAX_BYTES = 96L * 1024 * 1024
        private const val COVER_CACHE_TTL_MS = 30L * 24 * 60 * 60 * 1000

        /** Cache em memória compartilhado: evita baixar/decodificar a mesma capa a cada rolagem da grade. */
        private val coverCache = object : android.util.LruCache<String, Bitmap>(COVER_CACHE_BYTES) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
        }
    }
}
