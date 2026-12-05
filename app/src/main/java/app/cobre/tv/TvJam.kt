package app.cobre.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

internal const val JAM_ROOM = "cobre.jam.room"
internal const val JAM_ENTRY = "cobre.jam.entry"

internal data class JamRequest(val id: String, val query: String)
internal data class JamEntry(val id: String, val trackId: Int, val title: String, val artist: String, val by: String)
internal data class JamRoom(val id: String, val code: String, val expiresAt: Long, val guests: Int, val queue: List<JamEntry>, val searches: List<JamRequest>, val phone: Boolean)

internal class TvJamState(private val send: suspend (JSONObject) -> JSONObject) {
    private val gate = Mutex()
    var room by mutableStateOf<JamRoom?>(null)
        private set
    var message by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    private var played by mutableStateOf(emptySet<String>())
    val pending: List<JamEntry> get() = room?.queue.orEmpty().filterNot { it.id in played }

    suspend fun open(host: String, grant: String) = action {
        val result = send(JSONObject().put("action", "open").put("libraryId", host).put("grantId", grant))
        applySnapshot(result)
    }

    fun detach() {
        room = null
        played = emptySet()
    }

    fun markCurrent(roomId: String?, entry: String?) {
        if (entry != null && room?.id == roomId && roomId != null && room?.queue?.any { it.id == entry } == true)
            played = played + entry
    }

    suspend fun sync(index: JamSearchIndex) {
        val snapshot = room ?: return
        val completed = played
        val answers = if (snapshot.searches.isEmpty()) JSONArray() else withContext(Dispatchers.Default) {
            JSONArray(snapshot.searches.take(4).map { request ->
                JSONObject().put("id", request.id).put("tracks", index.search(request.query))
            })
        }
        gate.withLock {
            if (room?.id != snapshot.id) return@withLock
            runExchange {
                applySnapshot(send(JSONObject().put("action", "sync").put("room", snapshot.id)
                    .put("played", JSONArray(completed.toList())).put("answers", answers)))
                played = played - completed
            }
        }
    }

    suspend fun manage(operation: String, entry: String? = null, direction: Int = 0) = action {
        val current = room ?: return@action
        val response = send(JSONObject().put("action", operation).put("room", current.id)
            .put("entry", entry).put("direction", direction))
        if (response.optBoolean("closed")) detach() else applySnapshot(response)
    }

    private suspend fun action(block: suspend () -> Unit) = gate.withLock {
        busy = true
        try { runExchange(block) } finally { busy = false }
    }

    private suspend fun runExchange(operation: suspend () -> Unit) {
        try {
            operation()
            message = ""
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (error is TvIdException && error.status in listOf(401, 403, 410)) detach()
            message = if (error is TvIdException && error.status == 404)
                "Atualize o Cobre Server para usar o Jam." else error.message ?: "Não foi possível falar com o Cobre Server."
        }
    }

    private fun applySnapshot(json: JSONObject) {
        fun <T> array(key: String, read: (JSONObject) -> T): List<T> {
            val rows = json.getJSONArray(key)
            return List(rows.length()) { read(rows.getJSONObject(it)) }
        }
        room = JamRoom(json.getString("id"), json.getString("code"), json.getLong("expiresAt"), json.getInt("guests"),
            array("queue") { JamEntry(it.getString("id"), it.getInt("trackId"), it.getString("title"), it.optString("artist"), it.getString("by")) },
            array("searches") { JamRequest(it.getString("id"), it.getString("query")) }, json.optBoolean("phone"))
    }
}

internal class JamSearchIndex(albums: List<DesktopAlbum>) {
    private data class Row(val track: DesktopTrack, val words: String)
    private val rows = albums.asSequence().flatMap { it.tracks.asSequence() }.distinctBy { it.id }.map {
        Row(it, fold(it.title + " " + it.artist + " " + it.albumArtist + " " + it.album))
    }.toList()

    fun search(query: String): JSONArray {
        val terms = fold(query).split(' ').filter(String::isNotBlank)
        if (terms.isEmpty()) return JSONArray()
        return JSONArray(rows.asSequence().filter { row -> terms.all(row.words::contains) }.take(20).map { (track) ->
            JSONObject().put("trackId", track.id).put("title", track.title.take(120))
                .put("artist", track.artist.take(120)).put("album", track.album.take(120))
        }.toList())
    }

    private fun fold(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(marks, "").lowercase(Locale.ROOT)
    private companion object {
        val marks = Regex("\\p{M}+")
    }
}

@Composable
internal fun TvJamDialog(
    state: TvJamState,
    server: String,
    ready: Boolean,
    live: Boolean,
    nowPlaying: String,
    onOpen: () -> Unit,
    phoneName: String?,
    onOpenPhone: () -> Unit,
    onStart: () -> Unit,
    onManage: (String, String?, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val room = state.room
    val pending = state.pending
    val initialFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(19.dp)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(Unit) { runCatching { initialFocus.requestFocus() } }
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 670.dp).fillMaxWidth().heightIn(max = minOf(maxHeight, 448.dp))
                    .background(Panel, shape).border(1.dp, Hairline, shape).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvIconView(TvIcon.Playlist, Copper2, 22.dp)
                    Text("Cobre Jam", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TvIconButton(TvIcon.Close, "Fechar painel do Jam", onDismiss, size = 34.dp, focusRequester = initialFocus)
                }
                if (room == null) {
                    Text(if (ready || phoneName != null) "Escolha a biblioteca da sessão. Você controla a fila nesta TV."
                        else "Conecte uma biblioteca antes de abrir uma sessão.", color = Muted, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (ready) TvButton("Computador", onOpen, icon = TvIcon.Computer, enabled = !state.busy)
                        if (phoneName != null) TvButton(phoneName, onOpenPhone, icon = TvIcon.Playlist, enabled = !state.busy)
                    }
                } else {
                    Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        val qr = remember(server, room.id) {
                            val endpoint = URLEncoder.encode(server, Charsets.UTF_8.name())
                            "cobre://jam?v=1&server=$endpoint&code=${room.code}&expires=${room.expiresAt}"
                        }
                        Column(Modifier.width(164.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            TvPairingQrImage(qr, Modifier.size(124.dp), "Convite para o Cobre Jam")
                            Text(room.code, color = Copper2, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
                            Text("No Mobile, abra Conexões → Cobre Jam.", color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                            Text(server, color = Muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(if (room.guests == 1) "1 convidado" else "${room.guests} convidados", color = TextPrimary, fontSize = 12.sp)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("A seguir · ${pending.size}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            if (live && nowPlaying.isNotBlank()) Text(nowPlaying, color = Copper2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (pending.isEmpty()) Text("As músicas adicionadas pelos convidados aparecem aqui.", color = Muted, fontSize = 12.sp)
                            else LazyColumn(Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                itemsIndexed(pending, key = { _, item -> item.id }) { index, item ->
                                    Row(Modifier.fillMaxWidth().background(PanelHi, RoundedCornerShape(9.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                            Text(item.title, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(listOf(item.artist, item.by).filter(String::isNotBlank).joinToString(" · "), color = Muted, fontSize = 10.sp,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        TvIconButton(TvIcon.Up, "Subir ${item.title}", { onManage("move", item.id, -1) },
                                            size = 29.dp, iconSize = 14.dp, enabled = index > 0 && !state.busy)
                                        TvIconButton(TvIcon.Down, "Descer ${item.title}", { onManage("move", item.id, 1) },
                                            size = 29.dp, iconSize = 14.dp, enabled = index < pending.lastIndex && !state.busy)
                                        TvIconButton(TvIcon.Close, "Remover ${item.title}", { onManage("remove", item.id, 0) },
                                            size = 29.dp, iconSize = 14.dp, enabled = !state.busy)
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!live) TvButton("Tocar fila", onStart, primary = true, icon = TvIcon.Play, enabled = pending.isNotEmpty() && !state.busy)
                        TvButton("Encerrar sessão", { onManage("close", null, 0) }, compact = true, enabled = !state.busy)
                        if (state.busy) CircularProgressIndicator(Modifier.size(16.dp), color = Copper2, strokeWidth = 2.dp)
                    }
                }
                if (state.message.isNotBlank()) Text(state.message, color = Copper2, fontSize = 12.sp)
            }
        }
    }
}
