package app.cobre.tv

import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import java.io.IOException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    val albumArtist: String = artist,
    val discNumber: Int = 0,
    val albumEditionId: String? = null,
    val coverRevision: String? = null,
    val phoneKey: String? = null,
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

data class DesktopPlaylist(val id: String, val name: String, val tracks: List<DesktopTrack>, val missing: Int, val smart: Boolean = false)
data class DesktopPlaylists(val entries: List<DesktopPlaylist>, val limited: Boolean)
data class DesktopCatalog(val albums: List<DesktopAlbum>, val playlists: DesktopPlaylists?)
internal class TvCatalogHttpException(val status: Int, message: String) : IllegalStateException(message)

/** Miniaturas (grade, ~118 dp) gastam ~4x menos memória que a capa grande (player, detalhe). */
enum class CoverSize(val maxPixels: Int) { Thumb(320), Full(700) }

/** Loads metadata and stream URLs directly from a paired Desktop. The Cobre Server never carries audio. */
class DesktopLibraryRepository(context: Context) {
    private val catalogGate = Mutex()
    private val _coverRevisions = MutableStateFlow<Pair<String, Map<Int, String>>?>(null)
    internal val coverRevisions = _coverRevisions.asStateFlow()

    private fun rememberCoverRevisions(origin: String, tracks: List<DesktopTrack>) {
        val revisions = tracks.mapNotNull { track -> track.coverRevision?.let { track.id to it } }.toMap()
        _coverRevisions.value = revisionOrigin(origin) to revisions
    }

    internal fun coverRevision(origin: String, trackId: Int): String? =
        _coverRevisions.value?.takeIf { it.first == revisionOrigin(origin) }?.second?.get(trackId)

    fun mediaItem(origin: String, track: DesktopTrack, hostId: String?, email: String): androidx.media3.common.MediaItem =
        androidx.media3.common.MediaItem.Builder().setMediaId(track.id.toString()).setUri(streamUri(origin, track.id))
            .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist)
                .setAlbumArtist(track.albumArtist).setAlbumTitle(track.album)
                .setTrackNumber(track.trackNumber.takeIf { it > 0 }).setDiscNumber(track.discNumber.takeIf { it > 0 })
                .setExtras(android.os.Bundle().apply {
                    putString(TV_RESUME_SCOPE_KEY, tvResumeScope(hostId, email))
                    if (track.phoneKey != null) {
                        putString(HANDOFF_HOST, android.net.Uri.parse(origin).host)
                        putString(HANDOFF_PHONE_TRACK, track.phoneKey)
                    } else {
                        putString(HANDOFF_HOST, hostId)
                        putInt(HANDOFF_SOURCE_ID, track.id)
                    }
                }).build()).build()

    private val appContext = context.applicationContext
    private val coverCacheDir = java.io.File(appContext.cacheDir, "cobre-tv-covers").apply { mkdirs() }
    private val catalogCacheDir = java.io.File(appContext.noBackupFilesDir, "cobre-tv-catalog").apply { mkdirs() }
    private data class CatalogKey(val origin: String, val owner: String, val grantId: String)
    private data class CachedCatalog(
        val key: CatalogKey, val etag: String, val catalog: DesktopCatalog,
        val tracks: List<DesktopTrack>, val playlists: CatalogPlaylistRows,
    )
    private val catalogTag = Regex("\"[0-9a-f]{64}\"")
    @Volatile private var recentCatalog: CachedCatalog? = null

    /** Catálogo local por conta e computador; não guarda tokens, caminhos de arquivos nem URLs de mídia. */
    suspend fun loadCachedCatalog(origin: String, cacheOwner: String): List<DesktopAlbum>? = withContext(Dispatchers.IO) {
        val file = runCatching { catalogFile(normalizeOrigin(origin), cacheOwner) }.getOrNull() ?: return@withContext null
        if (!file.isFile) return@withContext null
        runCatching {
            if (file.length() !in 1L..MAX_CATALOG_CACHE_BYTES || System.currentTimeMillis() - file.lastModified() > CATALOG_CACHE_TTL_MS) {
                file.delete()
                return@runCatching null
            }
            val bytes = file.readBytes()
            val payload = JSONObject(bytes.toString(Charsets.UTF_8))
            if (payload.optInt("schema", -1) != CATALOG_CACHE_SCHEMA) {
                file.delete()
                return@runCatching null
            }
            val tracks = parseTracks(payload)
            rememberCoverRevisions(origin, tracks)
            groupCatalogAlbums(tracks)
        }.getOrElse {
            file.delete()
            null
        }
    }

    suspend fun load(origin: String, grantToken: String, cacheOwner: String = ""): List<DesktopAlbum> =
        loadCatalog(origin, grantToken, cacheOwner, false, null).albums

    suspend fun loadWithPlaylists(origin: String, grantToken: String, cacheOwner: String, grantId: String?): DesktopCatalog =
        loadCatalog(origin, grantToken, cacheOwner, true, grantId)

    private suspend fun loadCatalog(origin: String, grantToken: String, cacheOwner: String, includePlaylists: Boolean, grantId: String?): DesktopCatalog =
        catalogGate.withLock { withContext(Dispatchers.IO) { requestCatalog(origin, grantToken, cacheOwner, includePlaylists, grantId) } }

    private fun requestCatalog(origin: String, grantToken: String, cacheOwner: String, includePlaylists: Boolean,
                               grantId: String?, useRevision: Boolean = true): DesktopCatalog {
        require(grantToken.isNotBlank()) { "Autorize esta TV no Cobre Desktop antes de carregar a biblioteca." }
        val base = normalizeOrigin(origin)
        val key = if (includePlaylists && grantId != null) CatalogKey(base, cacheOwner, grantId) else null
        val cached = recentCatalog?.takeIf { useRevision && it.key == key }
        val endpoint = Uri.parse(base).buildUpon().appendPath("v1").appendPath("library").apply {
            if (includePlaylists) appendQueryParameter("include", "playlists")
        }.build()
        val connection = (URL(endpoint.toString()).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = 6_000
            readTimeout = 20_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-store")
            setRequestProperty("Authorization", "Bearer $grantToken")
            if (cached != null) {
                setRequestProperty("If-None-Match", cached.etag)
                setRequestProperty("X-Cobre-Catalog-Delta", "1")
            }
        }
        var incremental = false
        val (payload, etag) = try {
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_MODIFIED && cached != null) {
                if (_coverRevisions.value?.first != revisionOrigin(base)) rememberCoverRevisions(base, cached.tracks)
                return cached.catalog
            }
            if (status != HttpURLConnection.HTTP_OK) {
                if (status == HttpURLConnection.HTTP_UNAUTHORIZED || status == HttpURLConnection.HTTP_FORBIDDEN) {
                    if (recentCatalog?.key == key) recentCatalog = null
                }
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val errorCode = runCatching { JSONObject(detail).optString("error") }.getOrDefault("")
                throw TvCatalogHttpException(status, when (status) {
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
            incremental = connection.getHeaderField("X-Cobre-Catalog-Delta") == "1"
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
            JSONObject(bytes.toString(Charsets.UTF_8)) to connection.getHeaderField("ETag")
        } catch (error: JSONException) {
            if (!incremental) throw error
            null to null
        } finally { connection.disconnect() }
        val revision = etag?.takeIf(catalogTag::matches)
        val (tracks, playlistRows) = if (incremental) {
            val merged = runCatching {
                requireNotNull(payload)
                requireNotNull(cached)
                requireNotNull(revision)
                val updated = applyCatalogDelta(payload, cached.etag, cached.tracks, DesktopTrack::id, ::parseTrack)
                require(updated.size <= MAX_CATALOG_TRACKS)
                updated to cached.playlists.updatedBy(payload)
            }.getOrNull()
            merged ?: if (useRevision) return requestCatalog(origin, grantToken, cacheOwner, includePlaylists, grantId, useRevision = false)
                else throw IllegalStateException("O Desktop retornou um catálogo incremental inválido.")
        } else {
            checkNotNull(payload)
            parseTracks(payload) to CatalogPlaylistRows(payload)
        }
        val albums = cached?.takeIf { it.tracks === tracks }?.catalog?.albums ?: groupCatalogAlbums(tracks)
        val catalog = DesktopCatalog(albums, parsePlaylists(playlistRows, tracks))
        if (key != null) {
            recentCatalog = revision?.let { CachedCatalog(key, it, catalog, tracks, playlistRows) }
        }
        if (tracks !== cached?.tracks) {
            rememberCoverRevisions(base, tracks)
            saveCatalog(base, cacheOwner, albums)
        }
        return catalog
    }

    private fun parseTracks(payload: JSONObject): List<DesktopTrack> {
        val list = payload.optJSONArray("tracks")
            ?: throw IllegalStateException("O Desktop retornou um catálogo inválido.")
        if (list.length() > MAX_CATALOG_TRACKS) throw IllegalStateException("O catálogo excede o limite seguro de faixas.")
        return buildList(list.length()) {
            for (i in 0 until list.length()) list.optJSONObject(i)?.let(::parseTrack)?.let(::add)
        }
    }

    private fun parseTrack(row: JSONObject): DesktopTrack? {
        val id = row.optInt("id", -1)
        if (id < 0) return null
        val artist = row.optString("artist").ifBlank { "Artista desconhecido" }
        return DesktopTrack(
            id = id,
            title = row.optString("title").ifBlank { "Faixa sem título" },
            artist = artist,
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
            albumArtist = row.optString("albumArtist", "").takeUnless { it.isBlank() || it == "null" } ?: artist,
            discNumber = row.optInt("discNumber").coerceIn(0, 9999),
            albumEditionId = row.optString("albumEditionId", "").takeIf { it.matches(Regex("[a-f0-9]{64}")) },
            coverRevision = row.optString("coverRevision", "").takeIf { it.matches(Regex("[a-f0-9]{64}")) },
        )
    }

    private fun parsePlaylists(playlistRows: CatalogPlaylistRows, tracks: List<DesktopTrack>): DesktopPlaylists? =
        playlistRows.rows?.let { rows ->
            val byId = tracks.associateBy(DesktopTrack::id)
            val seen = HashSet<String>()
            val entries = buildList {
                for (index in 0 until minOf(rows.length(), 100)) {
                    val row = rows.optJSONObject(index) ?: continue
                    val id = row.optString("id", "")
                    val name = row.optString("name", "").trim().take(120)
                    val ids = row.optJSONArray("trackIds") ?: continue
                    if (id.isBlank() || name.isBlank() || !seen.add(id)) continue
                    val members = (0 until minOf(ids.length(), 2_000)).mapNotNull { byId[ids.optInt(it, -1)] }
                    add(DesktopPlaylist(id, name, members, row.optInt("missing").coerceAtLeast(0), smart = row.optBoolean("smart")))
                }
            }
            DesktopPlaylists(entries, playlistRows.limited)
        }

    private fun saveCatalog(origin: String, cacheOwner: String, albums: List<DesktopAlbum>) {
        runCatching {
            val tracks = org.json.JSONArray()
            albums.forEach { album -> album.tracks.forEach { track ->
                tracks.put(JSONObject()
                    .put("id", track.id).put("title", track.title).put("artist", track.artist).put("album", track.album)
                    .put("year", track.year).put("durationSeconds", track.durationSeconds).put("trackNumber", track.trackNumber)
                    .put("albumArtist", track.albumArtist).put("discNumber", track.discNumber).put("albumEditionId", track.albumEditionId)
                    .put("coverRevision", track.coverRevision)
                    .put("genre", track.genre).put("format", track.format).put("codec", track.codec)
                    .put("bitrateKbps", track.bitrateKbps).put("sampleRateHz", track.sampleRateHz).put("bitDepth", track.bitDepth)
                    .put("lossless", track.lossless).put("hiRes", track.hiRes).put("qualitySpec", track.qualitySpec))
            } }
            val bytes = JSONObject().put("schema", CATALOG_CACHE_SCHEMA).put("tracks", tracks).toString().toByteArray(Charsets.UTF_8)
            if (bytes.size > MAX_CATALOG_CACHE_BYTES || catalogCacheDir.usableSpace - bytes.size < TV_CACHE_FREE_RESERVE) return
            val destination = catalogFile(origin, cacheOwner)
            val temp = java.io.File(catalogCacheDir, "${destination.name}.tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(destination)) {
                destination.delete()
                if (!temp.renameTo(destination)) temp.delete()
            }
            trimCatalogCache()
        }
    }

    private fun catalogFile(origin: String, cacheOwner: String): java.io.File {
        val key = "${origin.trim().trimEnd('/')}\u0000${cacheOwner.trim().lowercase()}"
        return java.io.File(catalogCacheDir, "${sha256(key)}.json")
    }

    private fun trimCatalogCache() {
        val files = catalogCacheDir.listFiles()?.filter { it.isFile && it.extension == "json" }.orEmpty()
        val now = System.currentTimeMillis()
        files.filter { now - it.lastModified() > CATALOG_CACHE_TTL_MS || it.length() > MAX_CATALOG_CACHE_BYTES }.forEach { it.delete() }
        var total = catalogCacheDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        if (total <= CATALOG_CACHE_TOTAL_BYTES) return
        for (oldest in catalogCacheDir.listFiles()?.filter { it.isFile && it.extension == "json" }?.sortedBy { it.lastModified() }.orEmpty()) {
            total -= oldest.length()
            oldest.delete()
            if (total <= CATALOG_CACHE_TOTAL_BYTES) break
        }
    }

    private fun sha256(value: String): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    fun streamUri(origin: String, trackId: Int): Uri = trackUri(origin, trackId, "stream")

    private fun trackUri(origin: String, trackId: Int, asset: String): Uri {
        val phone = origin.startsWith("$TV_PHONE_SCHEME://")
        val builder = Uri.parse(if (phone) origin else normalizeOrigin(origin)).buildUpon()
        if (!phone) builder.appendPath("v1")
        return builder.appendPath("tracks").appendPath(trackId.toString()).appendPath(asset).build()
    }

    /** Capa já em memória (sem rede nem disco): evita o "piscar" ao voltar para itens já vistos na grade. */
    internal fun coverOrigin(origin: String, trackId: Int): String =
        if (trackId < 0) TvPhoneLibrary.get(appContext).currentCatalog()?.origin.orEmpty() else origin

    fun peekCover(origin: String, trackId: Int, size: CoverSize = CoverSize.Full): Bitmap? =
        coverOrigin(origin, trackId).takeIf(String::isNotBlank)?.let { coverCache.get(memoryKey(it, trackId, size)) }

    /**
     * Memória -> disco -> rede. Sem token só usa memória e disco (a grade continua com capas offline).
     * No máximo [MAX_PARALLEL_DOWNLOADS] downloads ao mesmo tempo: rolar a grade rápido não derruba o Desktop.
     */
    suspend fun loadCover(address: String, trackId: Int, grantToken: String, size: CoverSize = CoverSize.Full): Bitmap? =
        withContext(Dispatchers.IO) {
            val origin = coverOrigin(address, trackId)
            if (origin.isBlank()) return@withContext null
            val revision = coverRevision(origin, trackId)
            val diskKey = coverCacheKey(origin, trackId, revision)
            val memoryKey = diskKey + "#" + size.maxPixels
            coverCache.get(memoryKey)?.let { return@withContext it }
            val diskFile = coverFile(diskKey)
            val lock = coverLocks[(diskKey.hashCode() and Int.MAX_VALUE) % coverLocks.size]
            lock.withLock {
                coverCache.get(memoryKey)?.let { return@withLock it }
                readDiskCover(diskFile, size, memoryKey)?.let { return@withLock it }
                if (grantToken.isBlank() && !origin.startsWith("$TV_PHONE_SCHEME://")) return@withLock null
                for (attempt in 0..2) {
                    try {
                        return@withLock downloadGate.withPermit {
                            downloadCover(origin, trackId, grantToken, diskFile, size, memoryKey, revision)
                        }
                    } catch (_: IOException) {
                        currentCoroutineContext().ensureActive()
                        if (attempt == 2) break
                        delay(300L * (attempt + 1))
                    }
                }
                null
            }
        }

    private fun readDiskCover(file: java.io.File, size: CoverSize, memoryKey: String): Bitmap? {
        if (!file.isFile || System.currentTimeMillis() - file.lastModified() >= COVER_CACHE_TTL_MS) return null
        val bitmap = if (file.length() in 1..MAX_COVER_BYTES.toLong())
            runCatching { decodeCover(size) { options -> BitmapFactory.decodeFile(file.path, options) } }.getOrNull() else null
        if (bitmap == null) {
            file.delete()
            return null
        }
        // Marca o uso (para descartar os mais antigos) sem regravar a data a cada leitura.
        val now = System.currentTimeMillis()
        if (now - file.lastModified() > TOUCH_INTERVAL_MS) file.setLastModified(now)
        coverCache.put(memoryKey, bitmap)
        return bitmap
    }

    /** Letra que o computador tem para a faixa. Chamar fora da thread da interface. */
    fun loadLyrics(origin: String, trackId: Int, grantToken: String): String? {
        if (origin.isBlank() || origin.startsWith("$TV_PHONE_SCHEME://") || grantToken.isBlank()) return null
        val connection = (URL(trackUri(origin, trackId, "lyrics").toString()).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = 3_000
            readTimeout = 26_000 // o computador pode estar consultando o LRCLIB
            setRequestProperty("Authorization", "Bearer $grantToken")
        }
        return try {
            val length = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: 0L
            if (connection.responseCode != HttpURLConnection.HTTP_OK || length > MAX_LYRICS_BYTES) null
            else JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }).optString("text")
        } finally { connection.disconnect() }
    }

    private suspend fun downloadCover(
        origin: String,
        trackId: Int,
        grantToken: String,
        diskFile: java.io.File,
        size: CoverSize,
        memoryKey: String,
        revision: String?,
    ): Bitmap? {
        val uri = trackUri(origin, trackId, "cover")
        val phone = origin.startsWith("$TV_PHONE_SCHEME://")
        val endpoint = if (phone || revision == null) uri else uri.buildUpon().appendQueryParameter("rev", revision).build()
        val connection = if (phone) TvPhoneLibrary.get(appContext).connection(endpoint)
            else (URL(endpoint.toString()).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 4_000
            readTimeout = 6_000
            setRequestProperty("Authorization", "Bearer $grantToken")
            setRequestProperty("Cache-Control", "no-store")
        }
        return try {
            val status = connection.responseCode
            if (phone && status == 401) {
                TvPhoneLibrary.get(appContext).invalidate(endpoint)
                throw IOException("A permissão da capa precisa ser renovada.")
            }
            if (status == 408 || status == 429 || status in 500..599) throw IOException("Falha temporária na capa")
            val contentLength = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            if (status != HttpURLConnection.HTTP_OK || contentLength > MAX_COVER_BYTES) return null
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    currentCoroutineContext().ensureActive()
                    if (total > MAX_COVER_BYTES) return null
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
            currentCoroutineContext().ensureActive()
            val full = decodeScaled(bytes, CoverSize.Full) ?: return null
            saveCover(diskFile, full)
            val result = if (size == CoverSize.Full) full else scaleToLongestSide(full, size.maxPixels)
            if (result !== full) full.recycle()
            coverCache.put(memoryKey, result)
            result
        } finally { connection.disconnect() }
    }

    private fun scaleToLongestSide(source: Bitmap, longestSide: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= longestSide) return source
        val ratio = longestSide.toFloat() / longest
        return Bitmap.createScaledBitmap(
            source,
            (source.width * ratio).toInt().coerceAtLeast(1),
            (source.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    /** Capa grande: no máximo ~700 px (limite de memória). Miniatura: a menor redução que ainda mantém ~320 px. */
    private fun decodeScaled(bytes: ByteArray, size: CoverSize): Bitmap? =
        decodeCover(size) { options -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }

    private fun decodeCover(size: CoverSize, decode: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val near = coverSampleSize(longest, size.maxPixels)
        val sample = if (size == CoverSize.Full && longest / near > 1_000) near * 2 else near
        val bitmap = decode(BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val scaled = scaleToLongestSide(bitmap, size.maxPixels)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun memoryKey(origin: String, trackId: Int, size: CoverSize) =
        coverCacheKey(origin, trackId, coverRevision(origin, trackId)) + "#" + size.maxPixels

    private fun normalizeOrigin(raw: String): String {
        return TvNetworkEndpoint.normalize(raw, "Cobre Desktop")
    }

    private fun coverFile(key: String): java.io.File {
        val digest = sha256(key)
        return java.io.File(coverCacheDir, "$digest.jpg")
    }

    private fun saveCover(file: java.io.File, bitmap: Bitmap) {
        runCatching {
            val now = System.currentTimeMillis()
            val trimInterval = if (coverCacheDir.usableSpace < TV_CACHE_FREE_RESERVE) LOW_SPACE_TRIM_INTERVAL_MS else TRIM_INTERVAL_MS
            if (now - lastTrimAtMs >= trimInterval) {
                synchronized(coverTrimLock) {
                    if (now - lastTrimAtMs >= trimInterval) {
                        lastTrimAtMs = now
                        trimDiskCoverCache()
                    }
                }
            }
            if (coverCacheDir.usableSpace < TV_CACHE_FREE_RESERVE) return
            val temp = java.io.File(coverCacheDir, file.name + ".tmp")
            try {
                val saved = temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                if (saved && coverCacheDir.usableSpace >= TV_CACHE_FREE_RESERVE) temp.renameTo(file)
            } finally {
                if (temp.exists()) temp.delete()
            }
        }
    }

    private fun trimDiskCoverCache() {
        val files = coverCacheDir.listFiles()?.filter { it.isFile }.orEmpty()
        val now = System.currentTimeMillis()
        files.filter {
            (it.extension == "jpg" && now - it.lastModified() > COVER_CACHE_TTL_MS) ||
                (it.extension == "tmp" && now - it.lastModified() > TEMP_CACHE_TTL_MS)
        }.forEach { it.delete() }
        val covers = files.filter { it.extension == "jpg" && it.isFile }
        var excess = tvCoverBytesToReclaim(covers.sumOf { it.length() }, coverCacheDir.usableSpace)
        if (excess == 0L) return
        for (oldest in covers.sortedBy { it.lastModified() }) {
            val size = oldest.length()
            if (oldest.delete()) excess -= size
            if (excess <= 0L) break
        }
    }

    companion object {
        private const val MAX_CATALOG_BYTES = 16 * 1024 * 1024
        private const val MAX_CATALOG_TRACKS = 50_000
        private const val MAX_CATALOG_CACHE_BYTES = 32 * 1024 * 1024L
        private const val CATALOG_CACHE_TOTAL_BYTES = 160L * 1024 * 1024
        private const val CATALOG_CACHE_TTL_MS = 60L * 24 * 60 * 60 * 1000
        private const val CATALOG_CACHE_SCHEMA = 1
        private const val TEMP_CACHE_TTL_MS = 24L * 60 * 60 * 1000
        private const val MAX_COVER_BYTES = 4 * 1024 * 1024
        private const val MAX_LYRICS_BYTES = 1_000_000L
        private const val COVER_CACHE_BYTES = 48 * 1024 * 1024
        private const val COVER_CACHE_TTL_MS = 90L * 24 * 60 * 60 * 1000
        private const val TOUCH_INTERVAL_MS = 60L * 60 * 1000
        private const val TRIM_INTERVAL_MS = 60_000L
        private const val LOW_SPACE_TRIM_INTERVAL_MS = 5_000L
        private const val MAX_PARALLEL_DOWNLOADS = 4

        @Volatile private var lastTrimAtMs = 0L
        private val downloadGate = Semaphore(MAX_PARALLEL_DOWNLOADS)
        private val coverLocks = Array(64) { Mutex() }
        private val coverTrimLock = Any()

        /** Cache em memória compartilhado: evita baixar/decodificar a mesma capa a cada rolagem da grade. */
        private val coverCache = object : android.util.LruCache<String, Bitmap>(
            (Runtime.getRuntime().maxMemory() / 8).coerceIn(12L * 1024 * 1024, COVER_CACHE_BYTES.toLong()).toInt()
        ) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
        }

        /** Com o app fora da tela, as capas voltam do disco; a TV recupera a memória para o que está aberto. */
        fun trimMemory(level: Int) {
            val keep = tvCoverBytesToKeep(level, coverCache.maxSize()) ?: return
            if (keep == 0) coverCache.evictAll() else coverCache.trimToSize(keep)
        }
    }
}

/** Quanto do cache de capas manter para cada aviso de memória do Android; nulo quando não há nada a soltar. */
internal fun tvCoverBytesToKeep(level: Int, maxBytes: Int): Int? = when {
    level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> 0
    level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> maxBytes / 4
    level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> maxBytes / 2
    else -> null
}

private const val COVER_DISK_LIMIT = 2L * 1024 * 1024 * 1024
private const val TV_CACHE_FREE_RESERVE = 512L * 1024 * 1024

internal fun tvCoverBytesToReclaim(used: Long, available: Long): Long {
    // Somar o cache que já ocupa o disco mantém a cota estável enquanto novas capas são gravadas.
    val budget = ((used + available - TV_CACHE_FREE_RESERVE) / 2).coerceIn(0, COVER_DISK_LIMIT)
    return maxOf(0L, used - budget, TV_CACHE_FREE_RESERVE - available).coerceAtMost(used)
}

internal fun revisionOrigin(origin: String) = origin.trim().trimEnd('/')

internal fun coverCacheKey(origin: String, trackId: Int, revision: String?): String =
    revisionOrigin(origin) + "|" + trackId + if (revision.isNullOrBlank()) "" else "|" + revision
