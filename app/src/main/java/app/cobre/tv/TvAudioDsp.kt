package app.cobre.tv

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** Settings for the optional PCM processing path. Disabled by default to preserve normal output. */
internal data class TvAudioDspConfig(
    val equalizerEnabled: Boolean = false,
    val bandCount: Int = 16,
    val gainsDb: List<Float> = List(BAND_CAPACITY) { 0f },
    val frequenciesHz: List<Float> = defaultFrequencies(),
    val qValues: List<Float> = List(BAND_CAPACITY) { 1f },
    val crossfeedLevel: Int = 0,
    val replayGainMode: TvReplayGainMode = TvReplayGainMode.Off,
    val audioMetersEnabled: Boolean = false,
) {
    val processingEnabled: Boolean get() = equalizerEnabled || crossfeedLevel > 0

    fun slotForBand(bandIndex: Int): Int {
        val safeIndex = bandIndex.coerceIn(0, bandCount - 1)
        return if (bandCount == 16) (safeIndex * (BAND_CAPACITY - 1f) / 15f).roundToInt() else safeIndex
    }

    fun frequencyForBand(bandIndex: Int): Float = frequenciesHz[slotForBand(bandIndex)]
    fun gainForBand(bandIndex: Int): Float = gainsDb[slotForBand(bandIndex)]
    fun qForBand(bandIndex: Int): Float = qValues[slotForBand(bandIndex)]

    fun signalSummary(): String {
        val active = buildList {
            if (equalizerEnabled) add("EQ $bandCount bandas")
            if (crossfeedLevel > 0) add("Crossfeed ${if (crossfeedLevel == 1) "leve" else "médio"}")
            if (replayGainMode != TvReplayGainMode.Off) add("ReplayGain ${replayGainMode.label.lowercase()}")
        }.ifEmpty { listOf("DSP desligado") }
        return (active + "Gapless automático").joinToString(" · ")
    }

    fun toJson(): JSONObject = JSONObject()
        .put("equalizerEnabled", equalizerEnabled)
        .put("bandCount", bandCount)
        .put("gainsDb", JSONArray(gainsDb.map(Float::toDouble)))
        .put("frequenciesHz", JSONArray(frequenciesHz.map(Float::toDouble)))
        .put("qValues", JSONArray(qValues.map(Float::toDouble)))
        .put("crossfeedLevel", crossfeedLevel)
        .put("replayGainMode", replayGainMode.name)
        .put("audioMetersEnabled", audioMetersEnabled)

    fun save(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(PREF_KEY, toJson().toString())
            .apply()
    }

    companion object {
        const val BAND_CAPACITY = 32
        private const val PREFS_NAME = "cobre-tv-settings"
        private const val PREF_KEY = "audio-dsp-config"

        fun defaults(): TvAudioDspConfig = TvAudioDspConfig()

        fun load(context: Context): TvAudioDspConfig {
            val json = runCatching {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(PREF_KEY, null)
                    ?.let(::JSONObject)
            }.getOrNull() ?: return defaults()
            return fromJson(json)
        }

        fun fromJson(json: JSONObject?): TvAudioDspConfig {
            if (json == null) return defaults()
            val defaults = defaultFrequencies()
            fun readArray(name: String, fallback: List<Float>, range: ClosedFloatingPointRange<Float>): List<Float> {
                val source = json.optJSONArray(name) ?: return fallback
                return List(BAND_CAPACITY) { index ->
                    source.optDouble(index, fallback[index].toDouble()).toFloat().takeIf(Float::isFinite)?.coerceIn(range)
                        ?: fallback[index]
                }
            }
            return TvAudioDspConfig(
                equalizerEnabled = json.optBoolean("equalizerEnabled", false),
                bandCount = json.optInt("bandCount", 16).let { if (it == 32) 32 else 16 },
                gainsDb = readArray("gainsDb", List(BAND_CAPACITY) { 0f }, -9f..9f),
                frequenciesHz = readArray("frequenciesHz", defaults, 20f..20_000f),
                qValues = readArray("qValues", List(BAND_CAPACITY) { 1f }, 0.35f..4f),
                crossfeedLevel = json.optInt("crossfeedLevel", 0).coerceIn(0, 2),
                replayGainMode = TvReplayGainMode.entries.firstOrNull { it.name == json.optString("replayGainMode") } ?: TvReplayGainMode.Off,
                audioMetersEnabled = json.optBoolean("audioMetersEnabled"),
            )
        }

        private fun defaultFrequencies(): List<Float> = List(BAND_CAPACITY) { index ->
            val fraction = index.toFloat() / (BAND_CAPACITY - 1)
            (20f * (20_000f / 20f).pow(fraction)).coerceIn(20f, 20_000f)
        }
    }
}

internal fun formatAudioFrequency(frequencyHz: Float): String = if (frequencyHz >= 1_000f) {
    String.format(java.util.Locale.ROOT, "%.1f", frequencyHz / 1_000f).trimEnd('0').trimEnd('.') + " kHz"
} else {
    "${frequencyHz.roundToInt()} Hz"
}

/**
 * Low-overhead stereo PCM processor. It is only placed in Media3's sink while an effect is active;
 * encoded passthrough and offload remain available when processing is off.
 */
@UnstableApi
internal class CobreDspAudioProcessor(private val config: TvAudioDspConfig) : BaseAudioProcessor() {
    private var encoding = C.ENCODING_INVALID
    private var channelCount = 0
    private var sampleRate = 0
    private var filters: Array<Array<PeakingBiquad>> = emptyArray()
    private var leftBleedLowPass = 0f
    private var rightBleedLowPass = 0f
    private var crossfeedAlpha = 0f
    private var preamp = 1f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (!config.processingEnabled || inputAudioFormat.sampleRate <= 0 || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        encoding = inputAudioFormat.encoding
        channelCount = inputAudioFormat.channelCount
        sampleRate = inputAudioFormat.sampleRate
        val activeBands = if (config.equalizerEnabled) config.bandCount else 0
        filters = Array(channelCount) { _ ->
            Array(activeBands) { index ->
                val slot = config.slotForBand(index)
                PeakingBiquad.create(
                    sampleRate = sampleRate,
                    frequencyHz = config.frequenciesHz[slot],
                    q = config.qValues[slot],
                    gainDb = config.gainsDb[slot],
                )
            }
        }
        preamp = if (config.equalizerEnabled && config.gainsDb.any { it > 0f }) 10f.pow(-6f / 20f) else 1f
        val crossfeedCutoffHz = 700f
        crossfeedAlpha = (1f - kotlin.math.exp((-2f * PI.toFloat() * crossfeedCutoffHz) / sampleRate)).coerceIn(0f, 1f)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameSize = bytesPerSample * channelCount
        val frames = inputBuffer.remaining() / frameSize
        if (frames == 0) return

        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val output = replaceOutputBuffer(frames * frameSize).order(ByteOrder.nativeOrder())
        repeat(frames) {
            val left = readSample(input)
            val right = if (channelCount == 2) readSample(input) else left
            var processedLeft = left
            var processedRight = right

            if (channelCount == 2 && config.crossfeedLevel > 0) {
                val mix = if (config.crossfeedLevel == 1) 0.12f else 0.22f
                leftBleedLowPass += crossfeedAlpha * (right - leftBleedLowPass)
                rightBleedLowPass += crossfeedAlpha * (left - rightBleedLowPass)
                processedLeft = left * (1f - mix) + leftBleedLowPass * mix
                processedRight = right * (1f - mix) + rightBleedLowPass * mix
            }

            if (config.equalizerEnabled) {
                for (filter in filters[0]) processedLeft = filter.process(processedLeft)
                if (channelCount == 2) for (filter in filters[1]) processedRight = filter.process(processedRight)
                processedLeft *= preamp
                processedRight *= preamp
            }

            writeSample(output, processedLeft.coerceIn(-1f, 1f))
            if (channelCount == 2) writeSample(output, processedRight.coerceIn(-1f, 1f))
        }
        inputBuffer.position(inputBuffer.limit())
        output.flip()
    }

    private fun readSample(buffer: ByteBuffer): Float = if (encoding == C.ENCODING_PCM_FLOAT) {
        buffer.float.coerceIn(-1f, 1f)
    } else {
        buffer.short.toFloat() / 32768f
    }

    private fun writeSample(buffer: ByteBuffer, sample: Float) {
        if (encoding == C.ENCODING_PCM_FLOAT) buffer.putFloat(sample)
        else buffer.putShort((sample * 32767f).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
    }

    override fun onFlush() {
        leftBleedLowPass = 0f
        rightBleedLowPass = 0f
        filters.forEach { channel -> channel.forEach(PeakingBiquad::reset) }
    }

    override fun onReset() {
        encoding = C.ENCODING_INVALID
        channelCount = 0
        sampleRate = 0
        filters = emptyArray()
    }
}

/** RBJ peaking-EQ section in transposed direct form II. */
internal class PeakingBiquad private constructor(
    private val b0: Float,
    private val b1: Float,
    private val b2: Float,
    private val a1: Float,
    private val a2: Float,
) {
    private var z1 = 0f
    private var z2 = 0f

    fun process(input: Float): Float {
        val output = b0 * input + z1
        z1 = b1 * input - a1 * output + z2
        z2 = b2 * input - a2 * output
        return output
    }

    fun reset() { z1 = 0f; z2 = 0f }

    companion object {
        fun create(sampleRate: Int, frequencyHz: Float, q: Float, gainDb: Float): PeakingBiquad {
            val safeRate = sampleRate.coerceAtLeast(1)
            val frequency = frequencyHz.coerceIn(20f, safeRate * 0.45f)
            val safeQ = q.coerceIn(0.35f, 4f)
            val amplitude = 10f.pow(gainDb.coerceIn(-9f, 9f) / 40f)
            val omega = (2.0 * PI * frequency / safeRate).toFloat()
            val alpha = sin(omega) / (2f * safeQ)
            val cosOmega = cos(omega)
            val a0 = 1f + alpha / amplitude
            return PeakingBiquad(
                b0 = (1f + alpha * amplitude) / a0,
                b1 = (-2f * cosOmega) / a0,
                b2 = (1f - alpha * amplitude) / a0,
                a1 = (-2f * cosOmega) / a0,
                a2 = (1f - alpha / amplitude) / a0,
            )
        }
    }
}
