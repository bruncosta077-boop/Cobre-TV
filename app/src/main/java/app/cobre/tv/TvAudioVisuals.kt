package app.cobre.tv

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class TvMeter { Off, Vu, Spectrum }

internal data class TvAudioFrame(val left: Float, val right: Float, val bands: FloatArray)

internal object TvAudioLevels {
    @Volatile var mode = TvMeter.Off
    val frames = MutableStateFlow<TvAudioFrame?>(null)
    fun clear() { frames.value = null }
}

/** Observes decoded stereo PCM without changing sample bytes or the reported audio format. */
@UnstableApi
internal class TvAudioTap : BaseAudioProcessor() {
    private var channels = 0
    private var sampleRate = 0
    private var frame = 0
    private var count = 0
    private var leftEnergy = 0f
    private var rightEnergy = 0f
    private val samples = FloatArray(512)
    private val window = FloatArray(samples.size) { index -> (0.5 - 0.5 * cos(2.0 * PI * index / (samples.size - 1))).toFloat() }
    private val frequencies = floatArrayOf(47f, 78f, 125f, 180f, 280f, 440f, 670f, 1_050f, 1_700f, 2_600f, 4_000f, 6_000f)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channels = inputAudioFormat.channelCount
        sampleRate = inputAudioFormat.sampleRate
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val mode = TvAudioLevels.mode
        if (mode != TvMeter.Off && sampleRate > 0) {
            val pcm = inputBuffer.duplicate().order(ByteOrder.nativeOrder()).asShortBuffer()
            val stride = (sampleRate / 16_000).coerceAtLeast(1)
            while (pcm.remaining() >= channels) {
                val l = pcm.get() / 32768f
                val r = if (channels == 2) pcm.get() / 32768f else l
                if (frame++ % stride != 0) continue
                leftEnergy += l * l
                rightEnergy += r * r
                samples[count++] = (l + r) * .5f
                if (count != samples.size) continue
                val bands = if (mode == TvMeter.Spectrum) FloatArray(frequencies.size) { band ->
                    val rate = sampleRate.toFloat() / stride
                    val frequency = frequencies[band]
                    if (frequency >= rate / 2f) 0f else {
                        val coefficient = (2.0 * cos(2.0 * PI * frequency / rate)).toFloat()
                        var previous = 0f
                        var last = 0f
                        for (i in samples.indices) {
                            val next = samples[i] * window[i] + coefficient * last - previous
                            previous = last
                            last = next
                        }
                        level(sqrt((last * last + previous * previous - coefficient * last * previous).coerceAtLeast(0f)) * 4f / samples.size)
                    }
                } else FloatArray(0)
                TvAudioLevels.frames.value = TvAudioFrame(level(sqrt(leftEnergy / count)), level(sqrt(rightEnergy / count)), bands)
                resetFrame()
            }
        }
        replaceOutputBuffer(inputBuffer.remaining()).put(inputBuffer).flip()
    }

    override fun onFlush() = resetFrame()

    private fun resetFrame() {
        count = 0
        leftEnergy = 0f
        rightEnergy = 0f
    }

    private fun level(value: Float) = ((20f * log10(value.coerceAtLeast(.001f)) + 60f) / 60f).coerceIn(0f, 1f)
}

@Composable
internal fun TvAudioMeter(mode: TvMeter, playing: Boolean, modifier: Modifier = Modifier) {
    DisposableEffect(mode, playing) {
        TvAudioLevels.mode = if (playing) mode else TvMeter.Off
        onDispose {
            TvAudioLevels.mode = TvMeter.Off
            TvAudioLevels.clear()
        }
    }
    val frame by TvAudioLevels.frames.collectAsState()
    val ink = Muted
    val accent = Copper2
    val surface = Panel
    Canvas(modifier) {
        if (mode == TvMeter.Spectrum) {
            val values = frame?.bands
            val count = 12
            val pitch = size.width / count
            for (index in 0 until count) {
                val height = ((values?.getOrNull(index) ?: 0f) * size.height * .86f).coerceAtLeast(2.dp.toPx())
                drawRect(accent, Offset(index * pitch + pitch * .16f, size.height - height), Size(pitch * .68f, height))
            }
        } else {
            for (channel in 0..1) {
                val y = size.height * (.38f + channel * .45f)
                val center = Offset(size.width * .5f, y)
                val radius = minOf(size.width * .39f, size.height * .36f)
                drawArc(surface, 215f, 110f, false, Offset(center.x - radius, y - radius), Size(radius * 2f, radius * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                val value = if (channel == 0) frame?.left ?: 0f else frame?.right ?: 0f
                val angle = (215f + value * 110f) * PI / 180
                drawLine(ink, center, Offset(center.x + radius * .94f * cos(angle).toFloat(), y + radius * .94f * sin(angle).toFloat()), 2.dp.toPx())
                drawCircle(accent, 4.dp.toPx(), center)
            }
        }
    }
}
