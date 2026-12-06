package app.cobre.tv

import java.security.MessageDigest
import java.text.Collator
import java.util.Locale
import kotlin.random.Random

/** Artista agrupado a partir dos álbuns da biblioteca (comparação sem diferenciar maiúsculas). */
internal data class TvArtistEntry(val name: String, val albums: List<DesktopAlbum>) {
    val displayName: String get() = name.ifBlank { "Artista desconhecido" }
    val trackCount: Int get() = albums.sumOf { it.tracks.size }
}

internal fun tvLibraryCollator(): Collator = Collator.getInstance(Locale.forLanguageTag("pt-BR")).apply {
    strength = Collator.PRIMARY
}

internal fun buildArtistEntries(albums: List<DesktopAlbum>): List<TvArtistEntry> {
    val alphabetical = tvLibraryCollator()
    return albums.groupBy { it.artist.trim().lowercase() }.values
        .map { group ->
            TvArtistEntry(
                name = group.first().artist.trim(),
                albums = group.sortedWith(compareBy<DesktopAlbum> { albumYear(it) ?: Int.MAX_VALUE }
                    .thenComparator { a, b -> alphabetical.compare(a.title, b.title) }.thenBy { it.id }),
            )
        }
        .sortedWith(compareBy<TvArtistEntry> { it.name.isBlank() }
            .thenComparator { a, b -> alphabetical.compare(a.displayName, b.displayName) })
}

internal fun albumYear(album: DesktopAlbum): Int? {
    val known = album.tracks.firstOrNull { it.year in 1000..9999 }?.year ?: return null
    if (album.tracks.none { it.year in 1000..9999 && it.year != known }) return known
    return album.tracks.asSequence().map { it.year }.filter { it in 1000..9999 }.groupingBy { it }.eachCount()
        .entries.minWithOrNull(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })?.key
}

/** Returns one stable suggestion for this local day and catalog; an empty catalog has no suggestion. */
internal fun albumOfTheDay(albums: List<DesktopAlbum>, epochDay: Long): DesktopAlbum? {
    if (albums.isEmpty()) return null
    val catalogSeed = albums.map { it.id }.sorted().hashCode().toLong()
    return albums[Random(epochDay xor catalogSeed).nextInt(albums.size)]
}

internal fun currentLocalEpochDay(nowMs: Long = System.currentTimeMillis()): Long =
    (nowMs + java.util.TimeZone.getDefault().getOffset(nowMs)) / 86_400_000L

/** Escolhe até [limit] faixas em ordem aleatória. O limite evita enviar filas gigantes ao serviço de mídia. */
internal fun pickShuffleSample(tracks: List<DesktopTrack>, limit: Int = 300, random: Random = Random.Default): List<DesktopTrack> =
    tracks.shuffled(random).take(limit.coerceAtLeast(0))

internal fun formatTrackDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    return "${safe / 60}:${(safe % 60).toString().padStart(2, '0')}"
}

internal fun formatClock(milliseconds: Long): String = formatTrackDuration(milliseconds / 1000)

/** Builds the visible queue in playback order, stopping at the end even when repeat is on. */
internal fun upcomingQueueIndexes(count: Int, current: Int, next: (Int) -> Int): List<Int> {
    if (current !in 0 until count) return emptyList()
    return buildList {
        val visited = BooleanArray(count)
        var index = current
        while (index in 0 until count && !visited[index]) {
            visited[index] = true
            add(index)
            index = next(index)
        }
    }
}

/** "47 min" ou "1 h 12 min". */
internal fun formatAlbumLength(totalSeconds: Long): String {
    val minutes = (totalSeconds.coerceAtLeast(0L) + 30L) / 60L
    return if (minutes >= 60) "${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')} min" else "$minutes min"
}

/** The edition is optional on older Desktop catalogs and cache snapshots. */
internal fun groupCatalogAlbums(tracks: List<DesktopTrack>): List<DesktopAlbum> =
    tracks.groupBy { track ->
        val base = track.albumArtist.trim().lowercase() + "\u0000" + track.album.trim().lowercase()
        track.albumEditionId?.let { base + "\u0000" + it } ?: base
    }.map { (key, group) ->
        val ordered = group.sortedWith(compareBy<DesktopTrack>(
            { it.discNumber.coerceAtLeast(1) },
            { it.trackNumber.takeIf { number -> number > 0 } ?: Int.MAX_VALUE },
            { it.title.lowercase() },
        ))
        val id = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        DesktopAlbum(id, ordered.first().album, ordered.first().albumArtist, ordered)
    }.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }, { it.tracks.first().year }))

internal fun DesktopAlbum.legacyFavoriteIds(): List<String> = tracks.map { track ->
    track.artist.trim().lowercase() + "\u0000" + track.album.trim().lowercase()
}.distinct()

internal data class TvCatalogMerge(val albums: List<DesktopAlbum>, val phoneCopies: Map<String, DesktopAlbum>)

internal data class TvPlaybackCopies(
    val computerScope: String,
    val phoneOrigin: String,
    val tracks: Map<Int, DesktopTrack>,
)

internal fun mergeTvCatalogs(computer: List<DesktopAlbum>, phone: List<DesktopAlbum>): TvCatalogMerge {
    if (computer.isEmpty() || phone.isEmpty()) return TvCatalogMerge(computer.ifEmpty { phone }, emptyMap())
    data class Song(val disc: Int, val number: Int, val title: String, val artist: String, val album: String,
        val albumArtist: String, val year: Int, val seconds: Long)
    fun normalized(value: String) = value.trim().lowercase()
    fun index(albums: List<DesktopAlbum>): Map<List<Song>, DesktopAlbum?> = buildMap {
        for (album in albums) {
            val tracks = album.tracks
            if (tracks.isEmpty() || tracks.any { it.trackNumber <= 0 || it.year <= 0 || it.durationSeconds <= 0 ||
                    it.album.isBlank() }) continue
            val songs = tracks.map {
                Song(it.discNumber.coerceAtLeast(1), it.trackNumber, normalized(it.title), normalized(it.artist),
                    normalized(it.album), normalized(it.albumArtist.ifBlank { it.artist }), it.year, it.durationSeconds)
            }.sortedWith(compareBy(Song::disc, Song::number))
            if (songs.zipWithNext().any { (a, b) -> a.disc == b.disc && a.number == b.number }) continue
            put(songs, if (containsKey(songs)) null else album)
        }
    }
    val desktopIndex = index(computer)
    val pairs = buildMap {
        for ((songs, copy) in index(phone)) {
            val preferred = desktopIndex[songs]
            if (preferred != null && copy != null) put(preferred.id, copy)
        }
    }
    val duplicates = pairs.values.mapTo(hashSetOf(), DesktopAlbum::id)
    val extra = phone.filterNot { it.id in duplicates }
    return TvCatalogMerge(if (extra.isEmpty()) computer else computer + extra, pairs)
}
