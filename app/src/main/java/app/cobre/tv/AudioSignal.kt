@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.cobre.tv

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

internal data class SignalFormat(val codec: String = "", val rate: Int = 0, val bits: Int = 0, val channels: Int = 0) {
    fun label(): String = listOfNotNull(
        codec.takeIf(String::isNotBlank),
        rate.takeIf { it > 0 }?.let(::signalRateLabel),
        bits.takeIf { it > 0 }?.let { if (it == 1) "1 bit" else "$it bits" },
        channels.takeIf { it > 0 }?.let { if (it == 1) "1 canal" else "$it canais" },
    ).joinToString(" · ")
}

internal fun signalRateLabel(rate: Int): String {
    val factor = if (rate >= 1_000_000) 1_000_000.0 else 1_000.0
    val number = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR")).apply { maximumFractionDigits = 4 }
    return number.format(rate / factor) + if (factor == 1_000.0) " kHz" else " MHz"
}

internal fun signalCodec(mime: String?): String = when (mime?.lowercase()) {
    "audio/mp4a-latm", "audio/aac" -> "AAC"
    "audio/mpeg" -> "MP3"
    "audio/flac" -> "FLAC"
    "audio/raw" -> "PCM"
    "audio/alac", "audio/x-alac" -> "ALAC"
    "audio/eac3" -> "E-AC-3"
    "audio/ac3" -> "AC-3"
    "audio/vnd.dts" -> "DTS"
    else -> mime?.substringAfter('/')?.uppercase(Locale.ROOT).orEmpty()
}

internal fun signalBits(encoding: Int): Int = when (encoding) {
    C.ENCODING_PCM_8BIT -> 8
    C.ENCODING_PCM_16BIT -> 16
    C.ENCODING_PCM_24BIT -> 24
    C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
    else -> 0
}

internal data class StreamAudioSignal(val source: SignalFormat, val converted: Boolean?)
internal fun readStreamAudioSignal(headers: Map<String, List<String>>): StreamAudioSignal? {
    fun value(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, true) }?.value?.firstOrNull()
    fun number(name: String, limit: Int): Int = value(name)?.toIntOrNull()?.takeIf { it in 1..limit } ?: 0
    val converted = when (value("X-Cobre-Audio-Preparation")) {
        "flac" -> true
        "original" -> false
        else -> null
    }
    val codec = value("X-Cobre-Source-Codec")?.filter { it in ' '..'~' }?.take(64).orEmpty()
    val source = SignalFormat(codec, number("X-Cobre-Source-Rate", 50_000_000), number("X-Cobre-Source-Bits", 64),
        number("X-Cobre-Source-Channels", 32))
    if (converted == null && source == SignalFormat()) return null
    return StreamAudioSignal(source, converted)
}

internal class AudioStreamSignals {
    private val formats = LinkedHashMap<String, StreamAudioSignal>()

    @Synchronized fun record(uri: Uri, headers: Map<String, List<String>>) {
        val key = uri.toString()
        val data = readStreamAudioSignal(headers)
        formats.remove(key)
        if (data != null) formats[key] = data
        if (formats.size > 12) formats.remove(formats.keys.first())
    }

    @Synchronized fun forUri(uri: Uri?): StreamAudioSignal? = uri?.let { formats[it.toString()] }
}

internal data class SinkSignal(val format: SignalFormat, val offload: Boolean, val tunneling: Boolean) {
    companion object {
        fun from(config: AudioTrackConfig): SinkSignal {
            val bits = signalBits(config.encoding)
            val kind = when {
                config.encoding == C.ENCODING_PCM_FLOAT -> "PCM float"
                bits > 0 -> "PCM"
                else -> "Áudio codificado"
            }
            val channels = if (config.channelConfig > 1) Integer.bitCount(config.channelConfig) else 0
            return SinkSignal(SignalFormat(kind, config.sampleRate, bits, channels), config.offload, config.tunneling)
        }
    }
}

internal class PlaybackSignalObserver : AnalyticsListener {
    @Volatile private var input: Pair<String, SignalFormat>? = null
    @Volatile var output: SinkSignal? = null
        private set

    override fun onAudioInputFormatChanged(eventTime: AnalyticsListener.EventTime, format: Format, decoderReuseEvaluation: DecoderReuseEvaluation?) {
        if (eventTime.windowIndex !in 0 until eventTime.timeline.windowCount) return
        val item = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem
        input = item.mediaId to SignalFormat(signalCodec(format.sampleMimeType), format.sampleRate, signalBits(format.pcmEncoding), format.channelCount)
    }

    override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: AudioTrackConfig) {
        output = SinkSignal.from(audioTrackConfig)
    }

    override fun onAudioTrackReleased(eventTime: AnalyticsListener.EventTime, audioTrackConfig: AudioTrackConfig) {
        if (output == SinkSignal.from(audioTrackConfig)) output = null
    }

    fun forItem(id: String?): SignalFormat? = input?.takeIf { it.first == id }?.second
}

internal fun audioDeviceName(device: AudioDeviceInfo): String {
    val type = when (device.type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Alto-falante"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Fone com fio"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI ARC"
        AudioDeviceInfo.TYPE_HDMI_EARC -> "HDMI eARC"
        else -> "Áudio do sistema"
    }
    val name = device.productName?.toString()?.trim().orEmpty()
    return if (name.isBlank() || name.equals(type, true)) type else "$type · $name"
}

internal fun hdmiAudioCapabilities(context: Context): List<String> {
    val manager = context.getSystemService(AudioManager::class.java) ?: return emptyList()
    return manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).asSequence()
        .filter { it.isSink && it.type in setOf(AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC) }
        .map { device ->
            val rates = device.sampleRates.filter { it > 0 }.distinct().sorted().joinToString(", ", transform = ::signalRateLabel)
            val channels = device.channelCounts.filter { it > 0 }.distinct().sorted().joinToString("/")
            listOfNotNull(audioDeviceName(device),
                rates.takeIf(String::isNotBlank),
                channels.takeIf(String::isNotBlank)?.let { "$it canais" }).joinToString(" · ")
        }.distinct().toList()
}

/** Reports the route used by the test itself, independently of the music player's format. */
internal suspend fun testTvAudioRoute(): String? = withContext(Dispatchers.IO) {
    val rate = 48_000
    val frameCount = rate / 2
    val fade = rate / 50
    val samples = ShortArray(frameCount * 2) { i ->
        val frame = i / 2
        val envelope = minOf(1.0, frame.toDouble() / fade, (frameCount - 1 - frame).toDouble() / fade)
        (sin(2 * PI * 525 * frame / rate) * envelope * 3_000).toInt().toShort()
    }
    val tone = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(samples.size * 2).build()
    try {
        check(tone.write(samples, 0, samples.size) == samples.size && tone.state == AudioTrack.STATE_INITIALIZED)
        tone.play()
        delay(170)
        val route = tone.routedDevice?.let(::audioDeviceName)
        delay(370)
        route
    } finally {
        tone.release()
    }
}

internal fun predictedAudioRoutes(context: Context): List<String> {
    if (Build.VERSION.SDK_INT < 33) return emptyList()
    val manager = context.getSystemService(AudioManager::class.java) ?: return emptyList()
    val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    return runCatching { manager.getAudioDevicesForAttributes(attributes).filter { it.isSink }
        .map(::audioDeviceName).distinct().take(3) }.getOrDefault(emptyList())
}
