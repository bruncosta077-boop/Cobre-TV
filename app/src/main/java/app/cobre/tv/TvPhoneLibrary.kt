package app.cobre.tv

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import android.util.AtomicFile
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.Proxy
import java.net.URI
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal const val TV_PHONE_SCHEME = "cobre-phone"
internal val tvPhoneId = Regex("[0-9a-f-]{36}")
private val phoneTrackId = Regex("[0-9a-f]{64}")
internal data class TvPhoneSource(val id: String, val name: String)
internal data class TvPhoneCatalog(val source: TvPhoneSource, val origin: String, val albums: List<DesktopAlbum>)
internal class TvPhoneClosed : IOException("O compartilhamento do celular mudou ou foi encerrado.")
internal class TvPhoneTrackUnavailable : IOException("A faixa já não está disponível no celular.")

internal fun privatePhoneOrigin(raw: String): URI {
    val uri = URI(raw)
    val host = uri.host.orEmpty()
    val octets = host.split('.').mapNotNull { it.toIntOrNull() }
    require(uri.scheme == "https" && uri.rawAuthority == "$host:${uri.port}" &&
        uri.rawPath.isEmpty() && uri.rawQuery == null && uri.rawFragment == null && uri.port in 1024..65535 &&
        octets.size == 4 && octets.all { it in 0..255 } && octets.joinToString(".") == host &&
        (octets[0] == 10 || (octets[0] == 172 && octets[1] in 16..31) || (octets[0] == 192 && octets[1] == 168))
    ) { "O celular precisa de um endereço HTTPS privado." }
    return uri
}

private class PhoneCertificate(val bytes: ByteArray) {
    private val certificate = CertificateFactory.getInstance("X.509")
        .generateCertificate(ByteArrayInputStream(bytes)) as X509Certificate
    val sockets: SSLSocketFactory = SSLContext.getInstance("TLS").apply {
        init(null, arrayOf(object : X509TrustManager {
            override fun getAcceptedIssuers() = arrayOf(certificate)
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, auth: String?) {
                throw CertificateException("Certificado de cliente não esperado.")
            }
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, auth: String?) {
                val peer = chain?.firstOrNull() ?: throw CertificateException("Certificado do celular ausente.")
                if (!java.security.MessageDigest.isEqual(bytes, peer.encoded)) throw CertificateException("Certificado do celular mudou.")
                peer.checkValidity()
            }
        }), null)
    }.socketFactory
}

private class PhoneGrant(
    val origin: URI,
    val instance: String,
    val bearer: String,
    val pin: PhoneCertificate,
) {
    fun connection(path: String): HttpsURLConnection =
        (origin.resolve(path).toURL().openConnection(Proxy.NO_PROXY) as HttpsURLConnection).apply {
            sslSocketFactory = pin.sockets
            // The grant binds this private IP to the exact certificate authorized by Cobre ID.
            hostnameVerifier = javax.net.ssl.HostnameVerifier { requestedHost, session ->
                requestedHost == origin.host && runCatching {
                    session.peerCertificates.firstOrNull()?.encoded?.contentEquals(pin.bytes) == true
                }.getOrDefault(false)
            }
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = 4_000
            readTimeout = 7_000
            setRequestProperty("Authorization", "Bearer $bearer")
            setRequestProperty("Cache-Control", "no-store")
            setRequestProperty("Accept-Encoding", "identity")
        }
}

internal class TvPhoneLibrary private constructor(context: Context) {
    private val account = TvIdRepository(context.applicationContext)
    private val grantGate = Mutex()
    private val catalogGate = Mutex()
    private val catalogFile = AtomicFile(File(context.noBackupFilesDir, "cobre-tv-phone-catalog.json"))
    private class Selected(val catalog: TvPhoneCatalog, val accountKey: String, val ids: Map<Int, String>, initial: PhoneGrant?) {
        @Volatile var grant: PhoneGrant? = initial
        @Volatile var refreshAt: Long = if (initial == null) 0L else SystemClock.elapsedRealtime() + 20_000
    }
    @Volatile private var selected: Selected? = null

    suspend fun sources() = account.phoneLibraries()

    suspend fun restoreCached(): TvPhoneCatalog? = withContext(Dispatchers.IO) {
        catalogGate.withLock {
            currentCatalog()?.let { return@withLock it }
            if (!account.isConnected) return@withLock null
            val accountKey = account.phoneAccountKey
            val scope = tvResumeScope(accountKey, account.savedEmail)
            val cached = runCatching {
                if (catalogFile.baseFile.length() > MAX_CATALOG_BYTES) return@runCatching null
                val data = JSONObject(catalogFile.readFully().toString(Charsets.UTF_8))
                if (data.optString("scope") != scope || System.currentTimeMillis() - data.optLong("savedAt") !in 0..CACHE_AGE_MS) {
                    return@runCatching null
                }
                val id = data.getString("id").also { require(tvPhoneId.matches(it)) }
                val source = TvPhoneSource(id, data.getString("name"))
                val rows = data.getJSONArray("tracks")
                require(rows.length() <= MAX_TRACKS)
                buildSelection(source, accountKey, rows, null)
            }.getOrNull()
            if (account.phoneAccountKey != accountKey || !account.isConnected) return@withLock null
            selected = cached
            cached?.catalog
        }
    }

    suspend fun open(source: TvPhoneSource): TvPhoneCatalog = withContext(Dispatchers.IO) {
        catalogGate.withLock { fetchCatalog(source) }
    }

    private suspend fun fetchCatalog(source: TvPhoneSource): TvPhoneCatalog {
        val accountKey = account.phoneAccountKey
        val grant = grantFor(source.id)
        val allRows = JSONArray()
        var offset = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val connection = grant.connection("/v1/library?offset=$offset")
            val page = try {
                if (connection.responseCode != 200) throw IOException("O celular não liberou o catálogo.")
                JSONObject(connection.inputStream.use { input ->
                    val buffer = ByteArray(8192)
                    val bytes = java.io.ByteArrayOutputStream()
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        currentCoroutineContext().ensureActive()
                        if (bytes.size() + count > 2_000_000) throw IOException("Página do catálogo grande demais.")
                        bytes.write(buffer, 0, count)
                    }
                    bytes.toString("UTF-8")
                })
            } finally { connection.disconnect() }
            val rows = page.getJSONArray("tracks")
            require(rows.length() <= 250)
            require(allRows.length() + rows.length() <= MAX_TRACKS)
            for (index in 0 until rows.length()) allRows.put(rows.getJSONObject(index))
            require(page.has("next"))
            if (page.isNull("next")) break
            val next = page.getInt("next")
            require(next > offset && next == offset + rows.length() && next <= MAX_TRACKS)
            offset = next
        }
        currentCoroutineContext().ensureActive()
        if (account.phoneAccountKey != accountKey || !account.isConnected) throw TvPhoneClosed()
        val loaded = buildSelection(source, accountKey, allRows, grant)
        writeCatalog(source, accountKey, allRows)
        selected = loaded
        return loaded.catalog
    }

    private fun buildSelection(source: TvPhoneSource, accountKey: String, rows: JSONArray, grant: PhoneGrant?): Selected {
        val ids = LinkedHashMap<Int, String>()
        val seen = HashSet<String>()
        val tracks = mutableListOf<DesktopTrack>()
        for (index in 0 until rows.length()) {
                val row = rows.getJSONObject(index)
                val uuid = row.getString("id")
                require(phoneTrackId.matches(uuid))
                if (!seen.add(uuid)) continue
                var id = -1 - (uuid.take(8).toLong(16) and Int.MAX_VALUE.toLong()).toInt()
                while (id in ids) id = if (id == Int.MIN_VALUE) -1 else id - 1
                ids[id] = uuid
                tracks += DesktopTrack(
                    id = id, title = row.optString("title").take(512).ifBlank { "Faixa sem título" },
                    artist = row.optString("artist").take(256), album = row.optString("album").take(512),
                    year = row.optInt("year"), durationSeconds = row.optDouble("dur", 0.0).coerceIn(0.0, 86400.0).toLong(),
                    trackNumber = row.optInt("no"), format = row.optString("fmt").take(10),
                    albumArtist = row.optString("albumArtist").take(256), discNumber = row.optInt("disc"), phoneKey = uuid,
                    albumEditionId = row.optString("albumId").takeIf(phoneTrackId::matches),
                )
        }
        val albums = groupCatalogAlbums(tracks).map { album -> album.copy(id = "phone:${source.id}:${album.id}") }
        val catalog = TvPhoneCatalog(source, "$TV_PHONE_SCHEME://${source.id}/library", albums)
        return Selected(catalog, accountKey, ids, grant)
    }

    private fun writeCatalog(source: TvPhoneSource, accountKey: String, rows: JSONArray) {
        val bytes = JSONObject().put("scope", tvResumeScope(accountKey, account.savedEmail))
            .put("id", source.id).put("name", source.name).put("savedAt", System.currentTimeMillis())
            .put("tracks", rows).toString().toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_CATALOG_BYTES) return
        runCatching {
            val stream = catalogFile.startWrite()
            try {
                stream.write(bytes)
                catalogFile.finishWrite(stream)
            } catch (error: IOException) {
                catalogFile.failWrite(stream)
                throw error
            }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        catalogGate.withLock {
            selected = null
            catalogFile.delete()
        }
    }
    fun currentCatalog(): TvPhoneCatalog? =
        selected?.takeIf { it.accountKey == account.phoneAccountKey && account.isConnected }?.catalog

    fun connectLibrary(): HandoffLibrary? {
        val catalog = currentCatalog() ?: return null
        val instance = selected?.grant?.instance ?: return null
        return HandoffLibrary(catalog.source.id, instance, catalog.origin, phone = true)
    }

    fun resolveTracks(keys: List<String>): List<DesktopTrack> {
        val catalog = currentCatalog() ?: return emptyList()
        val ids = selected?.takeIf { it.catalog === catalog }?.ids ?: return emptyList()
        val tracks = catalog.albums.asSequence().flatMap { it.tracks.asSequence() }
            .mapNotNull { track -> ids[track.id]?.let { it to track } }.toMap()
        return keys.map { tracks[it] ?: return emptyList() }
    }

    private suspend fun grantFor(id: String, expected: PhoneGrant? = null): PhoneGrant {
        val grant = account.phoneLibraryGrant(id)
        val instance = grant.getString("instance")
        val bearer = grant.getString("token")
        val certificate = grant.getString("cert")
        require(tvPhoneId.matches(instance) && phoneTrackId.matches(bearer) && certificate.length in 200..4096)
        val origin = privatePhoneOrigin(grant.getString("origin"))
        val bytes = Base64.decode(certificate, Base64.DEFAULT)
        if (expected != null && (instance != expected.instance || !bytes.contentEquals(expected.pin.bytes))) throw TvPhoneClosed()
        return PhoneGrant(origin, instance, bearer, expected?.pin ?: PhoneCertificate(bytes))
    }

    private fun resolve(uri: Uri): Pair<Selected, String> {
        val current = selected ?: throw TvPhoneClosed()
        val parts = uri.pathSegments
        if (uri.scheme != TV_PHONE_SCHEME || uri.host != current.catalog.source.id || uri.query != null || uri.fragment != null ||
            parts.size != 4 || parts[0] !in listOf("library", current.grant?.instance) || parts[1] != "tracks" ||
            parts[3] !in setOf("stream", "cover") || account.phoneAccountKey != current.accountKey || !account.isConnected
        ) throw TvPhoneClosed()
        val track = current.ids[parts[2].toIntOrNull()] ?: throw TvPhoneTrackUnavailable()
        return current to "/v1/tracks/$track/${parts[3]}"
    }

    fun invalidate(uri: Uri) {
        runCatching { resolve(uri).first.refreshAt = 0 }
    }

    suspend fun connection(uri: Uri): HttpsURLConnection {
        val (current, path) = resolve(uri)
        val grant = grantGate.withLock {
            if (selected !== current || account.phoneAccountKey != current.accountKey) throw TvPhoneClosed()
            if (SystemClock.elapsedRealtime() >= current.refreshAt) {
                try {
                    current.grant = grantFor(current.catalog.source.id, current.grant)
                    current.refreshAt = SystemClock.elapsedRealtime() + 20_000
                } catch (error: TvIdException) {
                    if (error.status in setOf(401, 403)) throw TvPhoneClosed()
                    throw IOException("O celular está temporariamente indisponível.", error)
                }
            }
            current.grant ?: throw TvPhoneClosed()
        }
        if (selected !== current || account.phoneAccountKey != current.accountKey) throw TvPhoneClosed()
        return grant.connection(path)
    }

    companion object {
        private const val MAX_TRACKS = 100_000
        private const val MAX_CATALOG_BYTES = 32 * 1024 * 1024
        private const val CACHE_AGE_MS = 60L * 24 * 60 * 60 * 1_000
        @Volatile private var instance: TvPhoneLibrary? = null
        fun get(context: Context): TvPhoneLibrary = instance ?: synchronized(this) {
            instance ?: TvPhoneLibrary(context).also { instance = it }
        }
    }
}
