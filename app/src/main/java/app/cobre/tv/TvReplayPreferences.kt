package app.cobre.tv

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.URI

internal data class TvAccountReplay(
    val enabled: Boolean, val lastFmAvailable: Boolean, val lastFmName: String?, val summary: TvReplaySummary?,
    val lastFmPending: Int? = null, val lastFmLastSent: Long = 0L,
)

internal fun parseAccountReplay(payload: JSONObject): TvAccountReplay {
    val summary = payload.optJSONObject("summary")?.let { data ->
        fun rank(key: String): List<TvReplayRank> {
            val rows = data.optJSONArray(key) ?: return emptyList()
            return List(minOf(rows.length(), 5)) { index ->
                val row = rows.getJSONObject(index)
                TvReplayRank(row.getString("name"), row.optString("artist"), row.getInt("plays"))
            }
        }
        TvReplaySummary(data.optInt("plays"), data.optLong("listeningMinutes"), rank("artists"), rank("albums"), rank("tracks"))
    }
    return TvAccountReplay(payload.optBoolean("enabled"), payload.optBoolean("lastFmAvailable"),
        payload.optString("lastFmName").takeUnless { it.isBlank() || it == "null" }, summary,
        payload.optInt("lastFmPending", -1).takeIf { it >= 0 }, payload.optLong("lastFmLastSent", 0L))
}

@Composable
internal fun TvReplayPreferences(
    status: TvAccountReplay?,
    statusError: String?,
    exchange: suspend (JSONObject) -> JSONObject,
    onChange: (TvAccountReplay) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var link by remember { mutableStateOf<String?>(null) }
    val qr = remember(link) { link?.let(::lastFmQr)?.asImageBitmap() }

    fun act(action: String, enabled: Boolean? = null) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                val request = JSONObject().put("action", action).put("enabled", enabled)
                if (action == "summary") request.put("year", java.util.Calendar.getInstance().get(java.util.Calendar.YEAR))
                val response = exchange(request)
                if (action == "lastfm-start") link = response.getString("url")
                else {
                    onChange(parseAccountReplay(response))
                    link = null
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                message = failure.message ?: "Não foi possível salvar a preferência."
            } finally {
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("O Replay da conta reúne as músicas ouvidas enquanto Desktop, Mobile e TV estiverem conectados ao Cobre ID.", color = Muted, fontSize = 12.sp)
        TvButton(if (status?.enabled == true) "Histórico da conta ligado" else "Ativar histórico da conta",
            onClick = { act("history", status?.enabled != true) }, enabled = status != null && !busy,
            icon = TvIcon.Replay, compact = true, active = status?.enabled == true)
        Text("LAST.FM", color = Copper2, fontSize = 10.sp)
        Text(if (status?.lastFmName != null) "Vinculado a ${status.lastFmName}. Registra as faixas ouvidas nesta TV."
            else "Vincule uma conta para registrar no Last.fm as faixas ouvidas nesta TV.", color = Muted, fontSize = 12.sp)
        if (status?.lastFmName != null) {
            status.lastFmPending?.let { waiting ->
                val last = status.lastFmLastSent.takeIf { it > 0 }?.let {
                    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(it))
                }
                Text((last?.let { "Último envio · $it" } ?: "Aguardando o primeiro envio") +
                    if (waiting > 0) " · ${plural(waiting, "envio pendente", "envios pendentes")}" else "",
                    color = Muted, fontSize = 11.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvButton("Atualizar status", { act("summary") }, icon = TvIcon.Refresh, compact = true, enabled = !busy)
                TvButton("Desvincular", { act("lastfm-unlink") }, icon = TvIcon.Close, compact = true, enabled = !busy)
            }
        } else if (status?.lastFmAvailable == true) {
            if (qr == null) TvButton("Vincular por QR", { act("lastfm-start") }, icon = TvIcon.Computer, compact = true, enabled = !busy)
            else {
                Image(qr, "QR de autorização do Last.fm", Modifier.size(148.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvButton("Já autorizei", { act("lastfm-finish") }, icon = TvIcon.Refresh, compact = true, enabled = !busy)
                    TvButton("Fechar QR", { link = null }, icon = TvIcon.Close, compact = true, enabled = !busy)
                }
            }
        } else if (status != null) {
            Text("No Cobre Server, abra Configurações → Last.fm e salve a chave e o segredo do aplicativo.", color = Muted, fontSize = 11.sp)
            TvButton("Verificar configuração", { act("summary") }, icon = TvIcon.Refresh, compact = true, enabled = !busy)
        }
        (message ?: statusError)?.let { Text(it, color = ErrorColor, fontSize = 11.sp) }
    }
}

private fun lastFmQr(raw: String): Bitmap? = runCatching {
    val uri = URI(raw)
    require(uri.scheme == "https" && uri.rawAuthority == "www.last.fm" && uri.path == "/api/auth/" && raw.length < 1024)
    val data = QRCodeWriter().encode(raw, BarcodeFormat.QR_CODE, 240, 240)
    Bitmap.createBitmap(IntArray(240 * 240) { index ->
        if (data[index % 240, index / 240]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }, 240, 240, Bitmap.Config.ARGB_8888)
}.getOrNull()
