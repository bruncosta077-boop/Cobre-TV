package app.cobre.tv

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
    val outputType: String,
    val outputAvailable: Boolean,
    val stream: TvStreamMeasurement?,
    val playing: Boolean,
    val playbackState: Int,
    val track: DesktopTrack?,
    val processingDescription: String,
)

internal fun readTvAudioOutput(context: Context): Triple<String, String, Boolean> {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ?: return Triple("Saída do sistema", "Não identificada", false)
    val outputs = runCatching { manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }.getOrDefault(emptyList())
    val device = outputs.firstOrNull { it.isSink && it.type in PRIORITY_OUTPUT_TYPES }
        ?: outputs.firstOrNull { it.isSink && it.type != AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
    if (device == null) return Triple("Saída gerenciada pelo Android", "Não identificada", false)
    val name = device.productName?.toString()?.takeIf(String::isNotBlank) ?: "Saída de áudio conectada"
    val type = when (device.type) {
        AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC -> "HDMI / TV ou receiver"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Fone com fio"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Alto-falantes da TV"
        else -> "Dispositivo Android · tipo ${device.type}"
    }
    return Triple(name, "$type · detectada", true)
}

private val PRIORITY_OUTPUT_TYPES = setOf(
    AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC,
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
)

@androidx.compose.runtime.Composable
internal fun TvAudioChecker(report: TvAudioReport, onDismiss: () -> Unit, onTestTone: () -> Unit) {
    val context = LocalContext.current
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val currentVolume = manager?.let { runCatching { it.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / it.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }.getOrNull() }
    val measurement = report.stream
    val fresh = measurement != null && measurement.ageMs <= 15_000L
    val measuredKbps = measurement?.bytesPerSecond?.times(8L)?.div(1000L)
    val sourceKbps = report.track?.bitrateKbps?.takeIf { it > 0 }
    val rateLooksLow = fresh && sourceKbps != null && measuredKbps != null && measuredKbps < sourceKbps * 1.2
    val (headline, explanation) = when {
        report.track == null -> "Nenhuma faixa na fila" to "Abra um álbum e inicie a reprodução para o Cobre analisar o caminho do áudio."
        !report.outputAvailable -> "Saída não identificada" to "O Android não listou uma saída de áudio. Confira o volume da TV, HDMI/receiver e a saída selecionada no sistema."
        !report.playing && report.playbackState == androidx.media3.common.Player.STATE_READY -> "Reprodução pausada" to "A faixa está pronta, mas pausada. Retome a reprodução para verificar a transmissão."
        report.playbackState == androidx.media3.common.Player.STATE_BUFFERING -> "Áudio aguardando dados" to "O player está em buffer. Se continuar, verifique Wi‑Fi/VPN ou a disponibilidade do Desktop."
        rateLooksLow -> "Transmissão abaixo do esperado" to "A amostra recente da rede ficou próxima ou abaixo da taxa do arquivo. Pode haver engasgos; aproxime a TV do roteador ou use uma rede mais estável."
        fresh && report.playing -> "Caminho ativo" to "A TV está reproduzindo e recebeu dados recentes do Desktop. Se não houver som, verifique volume/mudo da TV e do receiver."
        report.playing -> "Reprodução ativa · rede sem medição recente" to "A faixa está tocando, mas não há leitura recente de bytes do Desktop. Isso pode ocorrer por buffer; se o áudio parar, confira a conexão."
        else -> "Player pronto" to "A faixa está carregada. Inicie a reprodução para verificar o fluxo de áudio."
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(.68f).widthIn(max = 720.dp),
            shape = RoundedCornerShape(26.dp), color = Panel,
            border = androidx.compose.foundation.BorderStroke(1.dp, Hairline), shadowElevation = 24.dp,
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Áudio", color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Diagnóstico rápido", color = Muted, fontSize = 13.sp)
                    }
                    Button(onClick = onDismiss) { Text("Fechar") }
                }
                Column(Modifier.fillMaxWidth().background(PanelHi, RoundedCornerShape(14.dp)).padding(13.dp)) {
                    Text(headline, color = Copper2, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(explanation, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    AudioInfoCard("FAIXA", report.track?.let { listOf(it.format.ifBlank { it.codec }, it.qualitySpec.ifBlank { it.qualityLabel }).filter(String::isNotBlank).distinct().joinToString(" · ") }.orEmpty().ifBlank { "Sem dados" }, Modifier.weight(1f))
                    AudioInfoCard("SAÍDA DETECTADA", "${report.outputName} · ${report.outputType}", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    AudioInfoCard("FLUXO", when {
                        !fresh -> "Sem amostra recente"
                        measuredKbps != null -> "$measuredKbps kb/s · latência ${measurement.latencyMs} ms"
                        else -> "Recebendo dados"
                    }, Modifier.weight(1f))
                    AudioInfoCard("PLAYER · ${currentVolume?.let { "$it%" } ?: "volume n/d"}", when (report.playbackState) {
                        androidx.media3.common.Player.STATE_BUFFERING -> "Carregando / buffer"
                        androidx.media3.common.Player.STATE_READY -> if (report.playing) "Tocando" else "Pausada"
                        androidx.media3.common.Player.STATE_ENDED -> "Faixa concluída"
                        else -> "Aguardando reprodução"
                    }, Modifier.weight(1f))
                }
                Text("Sinal · ${report.processingDescription}", color = Copper2, fontSize = 11.sp, lineHeight = 15.sp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("A rota ativa e o passthrough não são expostos pelo Android.", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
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
