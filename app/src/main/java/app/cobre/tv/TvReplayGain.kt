@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.cobre.tv

import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.id3.CommentFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import kotlin.math.pow

internal enum class TvReplayGainMode(val label: String) {
    Off("Desligado"), Track("Por faixa"), Album("Por álbum"),
}

internal data class TvReplayGain(val trackDb: Float?, val albumDb: Float?, val trackPeak: Float?, val albumPeak: Float?) {
    fun volume(mode: TvReplayGainMode): Float {
        if (mode == TvReplayGainMode.Off) return 1f
        val album = mode == TvReplayGainMode.Album && albumDb != null || trackDb == null
        val gain = if (album) albumDb else trackDb
        val peak = if (album) albumPeak else trackPeak
        if (gain == null) return 1f
        return minOf(10f.pow(gain / 20f), peak?.let { 1f / it } ?: 1f, 1f)
    }
}

private val gainNumber = Regex("[-+]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)")

internal fun tvReplayGain(metadata: Metadata): TvReplayGain {
    val values = mutableMapOf<String, Float>()
    fun read(key: String?, raw: String) {
        val normalized = key.orEmpty().trim().uppercase()
        if (normalized !in setOf("REPLAYGAIN_TRACK_GAIN", "REPLAYGAIN_ALBUM_GAIN", "REPLAYGAIN_TRACK_PEAK", "REPLAYGAIN_ALBUM_PEAK")) return
        val number = gainNumber.find(raw.trim())?.value?.toFloatOrNull() ?: return
        val valid = if (normalized.endsWith("_PEAK")) number > 0f && number <= 20f else number in -60f..24f
        if (valid && normalized !in values) values[normalized] = number
    }
    for (index in 0 until metadata.length()) when (val entry = metadata[index]) {
        is VorbisComment -> read(entry.key, entry.value)
        is TextInformationFrame -> if (entry.id == "TXXX") entry.values.forEach { read(entry.description, it) }
        is CommentFrame -> read(entry.description, entry.text)
    }
    return TvReplayGain(values["REPLAYGAIN_TRACK_GAIN"], values["REPLAYGAIN_ALBUM_GAIN"],
        values["REPLAYGAIN_TRACK_PEAK"], values["REPLAYGAIN_ALBUM_PEAK"])
}
