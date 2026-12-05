@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.cobre.tv

import android.os.Bundle
import androidx.media3.common.MediaItem
import java.util.UUID
import kotlin.math.abs

internal const val VINYL_SIDE = "app.cobre.tv.vinyl.side"
internal const val VINYL_ALBUM = "app.cobre.tv.vinyl.album"

internal fun suggestVinylSplit(tracks: List<DesktopTrack>): Int {
    if (tracks.size < 2) return 0
    val discChange = tracks.indexOfFirst { it.discNumber > tracks.first().discNumber }
    if (discChange > 0 && tracks.map { it.discNumber }.distinct().size == 2) return discChange
    val total = tracks.sumOf { it.durationSeconds.coerceAtLeast(0) }
    if (total == 0L) return tracks.size / 2
    var elapsed = 0L
    var split = 1
    var distance = Long.MAX_VALUE
    tracks.dropLast(1).forEachIndexed { index, track ->
        elapsed += track.durationSeconds.coerceAtLeast(0)
        val current = abs(total - 2 * elapsed)
        if (current < distance) {
            split = index + 1
            distance = current
        }
    }
    return split
}

internal fun markVinylSides(items: List<MediaItem>, startOfSideB: Int): List<MediaItem> {
    if (startOfSideB !in 1 until items.size) return items
    val album = UUID.randomUUID().toString()
    return items.mapIndexed { index, item -> item.withVinylSide(album, if (index < startOfSideB) 1 else 2) }
}

internal fun MediaItem.withVinylSide(album: String, side: Int): MediaItem {
    val extras = Bundle(mediaMetadata.extras ?: Bundle()).apply {
        putString(VINYL_ALBUM, album)
        putInt(VINYL_SIDE, side)
    }
    return buildUpon().setMediaMetadata(mediaMetadata.buildUpon().setExtras(extras).build()).build()
}

internal fun isVinylBoundary(current: MediaItem?, next: MediaItem?): Boolean {
    val from = current?.mediaMetadata?.extras ?: return false
    val to = next?.mediaMetadata?.extras ?: return false
    val album = from.getString(VINYL_ALBUM) ?: return false
    return from.getInt(VINYL_SIDE) == 1 && to.getInt(VINYL_SIDE) == 2 && to.getString(VINYL_ALBUM) == album
}
