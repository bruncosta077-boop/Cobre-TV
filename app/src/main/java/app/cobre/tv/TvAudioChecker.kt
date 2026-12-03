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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal data class TvAudioReport(
    val outputName: String,
    val outputLabel: String,
    val outputAvailable: Boolean,
    val stream: TvStreamMeasurement?,
    val playing: Boolean,
    val playbackState: Int,
    val track: DesktopTrack?,
    val processingDescription: String,
    val sourceStream: StreamAudioSignal?,
    val playerInput: SignalFormat?,
    val openedAudio: SinkSignal?,
)

internal fun readTvAudioOutput(context: Context): Triple<String, String, Boolean> {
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

@androidx.compose.runtime.Composable
internal fun TvAudioChecker(report: TvAudioReport, onDismiss: () -> Unit, onTestTone: () -> Unit) {
    val context = LocalContext.current
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val currentVolume = manager?.let { runCatching { it.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }.getOrNull() }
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

    val (headline, explanation) = when {
        report.track == null -> "Nenhuma faixa na fila" to "Abra um álbum e inicie a reprodução para o Cobre analisar o caminho do áudio."
        !report.outputAvailable && !report.playing -> "Rota não informada" to "Confira a saída selecionada nas configurações da TV."
        !report.playing && report.playbackState == androidx.media3.common.Player.STATE_READY -> "Reprodução pausada" to "A faixa está pronta, mas pausada. Retome a reprodução para verificar a transmissão."
        report.playbackState == androidx.media3.common.Player.STATE_BUFFERING -> "Áudio aguardando dados" to "O player está em buffer. Se continuar, verifique Wi‑Fi/VPN ou a disponibilidade do Desktop."
        measurement != null && report.playing -> "Caminho ativo" to "A TV está reproduzindo e recebeu dados recentes do Desktop. Se não houver som, verifique volume/mudo da TV e do receiver."
        report.playing -> "Reprodução ativa · rede sem medição recente" to "A faixa está tocando, mas não há leitura recente de bytes do Desktop. Isso pode ocorrer por buffer; se o áudio parar, confira a conexão."
        else -> "Player pronto" to "A faixa está carregada. Inicie a reprodução para verificar o fluxo de áudio."
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                    Button(onClick = onDismiss) { Text("Fechar") }
                }
                Column(Modifier.fillMaxWidth().background(PanelHi, RoundedCornerShape(14.dp)).padding(13.dp)) {
                    Text(headline, color = Copper2, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(explanation, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    AudioInfoCard("ARQUIVO ORIGINAL", source.ifBlank { "Sem dados de origem" }, Modifier.weight(1f))
                    AudioInfoCard(report.outputLabel, report.outputName, Modifier.weight(1f))
                }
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
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("A rota prevista pode mudar. O formato do receiver é gerenciado pela TV.", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onTestTone) { Text("Testar bip") }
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
