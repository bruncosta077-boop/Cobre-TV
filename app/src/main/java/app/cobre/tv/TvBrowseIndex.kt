package app.cobre.tv

internal class TvBrowseIndex(val source: List<DesktopAlbum>) {
    private data class Entry(val album: DesktopAlbum, val artist: String, val title: String, val year: Int?, val words: String, val genres: Set<String>)

    private val genreNames = linkedMapOf<String, String>()
    private val entries = source.map { album ->
        val genres = album.tracks.mapNotNullTo(linkedSetOf()) { track ->
            val name = track.genre.trim()
            if (name.isEmpty()) null else name.lowercase().also { genreNames.getOrPut(it) { name } }
        }
        val artist = album.artist.lowercase()
        val title = album.title.lowercase()
        Entry(album, artist, title, albumYear(album), buildString {
            append(title).append(' ').append(artist)
            album.tracks.forEach { append(' ').append(it.title.lowercase()).append(' ').append(it.genre.lowercase()) }
        }, genres)
    }
    val genres: List<String> = listOf("Todos") + genreNames.toSortedMap().values
    private val orders = mutableMapOf<AlbumSort, List<Entry>>()

    @Synchronized
    private fun ordered(sort: AlbumSort): List<Entry> = orders.getOrPut(sort) {
        when (sort) {
            AlbumSort.Artist -> entries.sortedWith(compareBy<Entry> { it.artist }.thenBy { it.title })
            AlbumSort.Year -> entries.sortedWith(compareByDescending<Entry> { it.year ?: 0 }.thenBy { it.artist }.thenBy { it.title })
            AlbumSort.Title -> entries.sortedBy { it.title }
            AlbumSort.Decade -> entries.sortedWith(compareBy<Entry> { it.year ?: Int.MAX_VALUE }.thenBy { it.artist })
        }
    }

    fun find(query: String, sort: AlbumSort, genre: String): TvBrowseResult {
        val needle = query.trim().lowercase()
        val genreKey = genre.lowercase()
        val selected = ordered(sort).filter { (needle.isEmpty() || needle in it.words) && (genre == "Todos" || genreKey in it.genres) }
        val decades = if (sort == AlbumSort.Decade) selected.groupBy({ it.year?.div(10)?.times(10) }, { it.album }).entries
            .sortedByDescending { it.key ?: Int.MIN_VALUE }
            .associate { (year, albums) -> (year?.let { "${it}s" } ?: "Sem ano") to albums }
        else emptyMap()
        return TvBrowseResult(selected.map { it.album }, decades)
    }
}

internal data class TvBrowseResult(val albums: List<DesktopAlbum>, val decades: Map<String, List<DesktopAlbum>>)
