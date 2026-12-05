package app.cobre.tv

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpUtil
import androidx.media3.datasource.TransferListener
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.runBlocking

private val contentRangePattern = Regex("bytes (\\d+)-(\\d+)/(\\d+)")

internal fun validPhoneContentRange(header: String, position: Long, length: Long): Boolean {
    val match = contentRangePattern.matchEntire(header) ?: return false
    val (start, end, total) = match.groupValues.drop(1).map { it.toLongOrNull() ?: return false }
    return start == position && end in start until total && length == end - start + 1
}

@UnstableApi
internal class TvLibraryDataSource(
    private val desktop: DataSource.Factory,
    private val phone: TvPhoneLibrary,
    private val desktopHeaders: (Uri) -> Map<String, String>,
) : DataSource {
    private val listeners = mutableListOf<TransferListener>()
    private var opened: DataSource? = null
    override fun addTransferListener(listener: TransferListener) {
        listeners += listener
        opened?.addTransferListener(listener)
    }
    override fun open(dataSpec: DataSpec): Long {
        val fromPhone = dataSpec.uri.scheme == TV_PHONE_SCHEME
        val source = if (fromPhone) TvPhoneDataSource(phone) else desktop.createDataSource()
        opened = source
        listeners.forEach(source::addTransferListener)
        return source.open(if (fromPhone) dataSpec else dataSpec.withAdditionalHeaders(desktopHeaders(dataSpec.uri)))
    }
    override fun read(buffer: ByteArray, offset: Int, length: Int) = checkNotNull(opened).read(buffer, offset, length)
    override fun getUri(): Uri? = opened?.uri
    override fun getResponseHeaders(): Map<String, List<String>> = opened?.responseHeaders.orEmpty()
    override fun close() {
        try { opened?.close() } finally { opened = null }
    }
}

@UnstableApi
private class TvPhoneDataSource(private val library: TvPhoneLibrary) : BaseDataSource(true) {
    private var logicalUri: Uri? = null
    private var connection: HttpsURLConnection? = null
    private var stream: InputStream? = null
    private var remaining = 0L
    private var transferred = false

    override fun open(dataSpec: DataSpec): Long {
        val target = dataSpec.uri
        if (dataSpec.httpMethod != DataSpec.HTTP_METHOD_GET || target.lastPathSegment != "stream") throw TvPhoneClosed()
        logicalUri = target
        transferInitializing(dataSpec)
        try {
            // Media3 invokes open on its loader thread. Refreshing here keeps the queue URI stable.
            val peer = runBlocking { library.connection(target) }
            connection = peer
            val range = HttpUtil.buildRangeRequestHeader(dataSpec.position, dataSpec.length)
            range?.let { peer.setRequestProperty("Range", it) }
            val status = peer.responseCode
            if (status == 416 && peer.getHeaderField("Content-Range") == "bytes */${dataSpec.position}") {
                transferred = true
                transferStarted(dataSpec)
                return 0
            }
            if (status in setOf(404, 415, 416)) throw TvPhoneTrackUnavailable()
            if (status != if (range == null) 200 else 206) throw IOException("O áudio do celular está temporariamente indisponível.")
            val contentType = peer.contentType.orEmpty()
            if (!contentType.startsWith("audio/")) throw TvPhoneTrackUnavailable()
            remaining = peer.getHeaderField("Content-Length")?.toLongOrNull()?.takeIf { it >= 0 }
                ?: throw IOException("Tamanho do áudio não informado.")
            if (range != null) {
                val contentRange = peer.getHeaderField("Content-Range").orEmpty()
                if (!validPhoneContentRange(contentRange, dataSpec.position, remaining) ||
                    (dataSpec.length != C.LENGTH_UNSET.toLong() && remaining > dataSpec.length)
                ) throw IOException("O celular retornou um intervalo de áudio inválido.")
            }
            stream = peer.inputStream
            transferred = true
            transferStarted(dataSpec)
            return remaining
        } catch (error: Exception) {
            library.invalidate(target)
            close()
            if (error is IOException) throw error
            throw IOException("Falha ao abrir o áudio do celular.", error)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        try {
            val count = checkNotNull(stream).read(buffer, offset, minOf(remaining, length.toLong()).toInt())
            if (count < 0) throw EOFException("A conexão terminou antes do fim do trecho.")
            remaining -= count
            bytesTransferred(count)
            return count
        } catch (error: IOException) {
            logicalUri?.let(library::invalidate)
            throw error
        }
    }

    override fun getUri(): Uri? = logicalUri
    override fun close() {
        try { stream?.close() }
        finally {
            stream = null
            connection?.disconnect()
            connection = null
            logicalUri = null
            remaining = 0
            if (transferred) {
                transferred = false
                transferEnded()
            }
        }
    }
}
