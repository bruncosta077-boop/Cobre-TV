package app.cobre.tv

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal data class TvAudioReport(
    val outputName: String,
    val outputLabel: String,
    val outputAvailable: Boolean?,
    val stream: TvStreamMeasurement?,
    val playing: Boolean,
    val playbackState: Int,
    val track: DesktopTrack?,
    val processingDescription: String,
    val sourceStream: StreamAudioSignal?,
    val playerInput: SignalFormat?,
    val openedAudio: SinkSignal?,
    val hasTrack: Boolean,
    val sourceName: String?,
    val notice: TvPlaybackNotice?,
    val hdmiCapabilities: List<String> = emptyList(),
)

internal fun readTvAudioOutput(context: Context): Triple<String, String, Boolean?> {
    val predicted = predictedAudioRoutes(context)
    if (predicted.isNotEmpty()) return Triple(predicted.joinToString(" / "), "ROTA PREVISTA", true)
    val manager = context.getSystemService(AudioManager::class.java)
    val detected = runCatching {
        manager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty().filter {
            it.isSink && it.type != AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
        }.map(::audioDeviceName).distinct().take(3)
    }.getOrDefault(emptyList())
    return Triple(detected.joinToString(" / ").ifBlank { "Saída gerenciada pelo Android" },
        if (detected.isEmpty()) "ROTA INDISPONÍVEL" else "SAÍDAS DISPONÍVEIS", detected.isNotEmpty())
}

internal fun diagnoseTvAudio(report: TvAudioReport, volume: Int?): Pair<String, String> {
    val notice = report.notice
    return when {
        notice?.waitingForNetwork == true -> "Rede indisponível" to "A fila está guardada. O player aguarda a rede para retomar a faixa."
        notice?.failure == PlaybackFailure.Output -> "Falha na saída de áudio" to
            "O Android reportou uma falha ao enviar o áudio. Confira a saída selecionada e use o bip para testar."
        notice?.failure == PlaybackFailure.Format -> "Falha ao decodificar" to
            "Confira o formato da faixa e tente outra do mesmo álbum."
        notice?.failure == PlaybackFailure.Track -> "Faixa indisponível" to
            "Confira se o arquivo ainda pode ser lido no aparelho de origem."
        notice?.failure in setOf(PlaybackFailure.Expired, PlaybackFailure.Denied, PlaybackFailure.Sharing) ->
            "Acesso à fonte" to checkNotNull(notice).message
        notice != null -> "Falha na transmissão" to notice.message
        !report.hasTrack -> "Nenhuma faixa na fila" to "Escolha uma faixa ou use o bip para testar a saída."
        report.playing && volume == 0 -> "Volume da TV zerado" to "Aumente o volume de mídia e confira o volume do receiver."
        report.playbackState == androidx.media3.common.Player.STATE_BUFFERING ->
            "Aguardando áudio" to "O player está carregando dados. Se continuar, confira a conexão e a fonte."
        report.playing -> "Player em reprodução" to
            "Se estiver sem som, teste o bip e confira volume, mudo e a entrada do receiver."
        report.outputAvailable == false -> "Saída não identificada" to "Confira a saída selecionada nas configurações da TV."
        report.playbackState == androidx.media3.common.Player.STATE_READY -> "Reprodução pausada" to
            "Retome a faixa para verificar a transmissão."
        report.playbackState == androidx.media3.common.Player.STATE_ENDED -> "Fila concluída" to "Escolha outra faixa para verificar o áudio."
        else -> "Aguardando reprodução" to "Aperte Tocar para verificar o fluxo de áudio."
    }
}

@androidx.compose.runtime.Composable
internal fun TvAudioChecker(report: TvAudioReport, toneMessage: String?, testingTone: Boolean,
    onDismiss: () -> Unit, onTestTone: () -> Unit, onRetry: (() -> Unit)?) {
    var showDetails by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val currentVolume = manager?.let { runCatching {
        if (it.isStreamMute(AudioManager.STREAM_MUSIC)) 0
        else it.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }.getOrNull() }
    val measurement = report.stream?.takeIf { it.ageMs <= 15_000L }
    val source = report.sourceStream?.source?.label().orEmpty().ifBlank { report.track?.qualityLabel.orEmpty() }
    val preparation = when (report.sourceStream?.converted) {
        true -> "Convertido para FLAC no Desktop"
        false -> "Transmitido no formato original"
        null -> null
    }
    val output = report.openedAudio
    val inRate = report.playerInput?.rate ?: 0
    val outRate = output?.format?.rate ?: 0
    val conversion = if (inRate > 0 && outRate > 0 && inRate != outRate) signalRateLabel(inRate) + " → " + signalRateLabel(outRate) else null

    val (headline, explanation) = diagnoseTvAudio(report, currentVolume)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val closeFocus = remember { FocusRequester() }
        RequestFocusOnShow(closeFocus)
        Surface(
            modifier = Modifier.fillMaxWidth(.68f).widthIn(max = 720.dp),
            shape = RoundedCornerShape(26.dp), color = Panel,
            border = androidx.compose.foundation.BorderStroke(1.dp, Hairline), shadowElevation = 24.dp,
        ) {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Caminho do áudio", color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    }
                    TvButton("Fechar", onDismiss, compact = true, icon = TvIcon.Close, focusRequester = closeFocus)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    TvButton("Testar bip", { if (!testingTone) onTestTone() }, compact = true, icon = TvIcon.SignalPath)
                    if (onRetry != null) TvButton("Tentar novamente", onRetry, compact = true, icon = TvIcon.Refresh)
                    TvButton(if (showDetails) "Ocultar detalhes" else "Ver detalhes",
                        { showDetails = !showDetails }, compact = true, icon = TvIcon.Info)
                }
                toneMessage?.let { Text(it, color = Copper2, fontSize = 12.sp) }
                if (showDetails) {
                report.sourceName?.let { Text("Fonte · $it", color = Muted, fontSize = 12.sp) }
                Column(Modifier.fillMaxWidth().background(PanelHi, RoundedCornerShape(14.dp)).padding(13.dp)) {
                    Text(headline, color = Copper2, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(explanation, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    AudioInfoCard("ARQUIVO ORIGINAL", source.ifBlank { "Sem dados de origem" }, Modifier.weight(1f))
                    AudioInfoCard(report.outputLabel, report.outputName, Modifier.weight(1f))
                }
                AudioInfoCard("HDMI · CAPACIDADES INFORMADAS",
                    report.hdmiCapabilities.joinToString("\n").ifBlank { "O Android não informou uma saída HDMI, ARC ou eARC." },
                    Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    val input = report.playerInput?.label().orEmpty()
                    AudioInfoCard("ENTRADA DO PLAYER", listOfNotNull(preparation, input.takeIf(String::isNotBlank)).joinToString(" · ")
                        .ifBlank { "Aguardando leitura" }, Modifier.weight(1f))
                    AudioInfoCard("FORMATO ABERTO NO ANDROID", output?.let {
                        listOfNotNull(it.format.label(), "Offload".takeIf { _ -> it.offload }, "Túnel".takeIf { _ -> it.tunneling }).joinToString(" · ")
                    } ?: "Aguardando saída", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    AudioInfoCard("FLUXO", when {
                        measurement == null -> "Sem amostra recente"
                        else -> "${measurement.bytesPerSecond * 8L / 1000L} kb/s · até o primeiro byte ${measurement.latencyMs} ms"
                    }, Modifier.weight(1f))
                    AudioInfoCard("PLAYER · ${currentVolume?.let { "$it%" } ?: "volume n/d"}", when (report.playbackState) {
                        androidx.media3.common.Player.STATE_BUFFERING -> "Carregando / buffer"
                        androidx.media3.common.Player.STATE_READY -> if (report.playing) "Tocando" else "Pausada"
                        androidx.media3.common.Player.STATE_ENDED -> "Faixa concluída"
                        else -> "Aguardando reprodução"
                    }, Modifier.weight(1f))
                }
                conversion?.let { Text("Conversão de taxa no player · $it", color = Copper2, fontSize = 11.sp, lineHeight = 15.sp) }
                Text("Processamento configurado · ${report.processingDescription}", color = Copper2, fontSize = 11.sp, lineHeight = 15.sp)
                Text("O formato do receiver é gerenciado pela TV. A rota prevista pode mudar.", color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun AudioInfoCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Bg, RoundedCornerShape(14.dp)).border(1.dp, Hairline, RoundedCornerShape(14.dp)).padding(13.dp)) {
        Text(label, color = Copper2, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
    }
}
