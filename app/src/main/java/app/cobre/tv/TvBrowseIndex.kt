package app.cobre.tv

import java.text.CollationKey

internal class TvBrowseIndex(val source: List<DesktopAlbum>) {
    private data class Entry(
        val album: DesktopAlbum, val artist: CollationKey, val title: CollationKey,
        val year: Int?, val words: String, val genres: Set<String>,
    )

    private val genreNames = linkedMapOf<String, String>()
    private val entries = tvLibraryCollator().let { alphabet ->
        source.map { album ->
            val genres = album.tracks.mapNotNullTo(linkedSetOf()) { track ->
                val name = track.genre.trim()
                if (name.isEmpty()) null else name.lowercase().also { genreNames.getOrPut(it) { name } }
            }
            val artist = album.artist.trim()
            val title = album.title.trim()
            Entry(album, alphabet.getCollationKey(artist), alphabet.getCollationKey(title), albumYear(album), buildString {
                append(title.lowercase()).append(' ').append(artist.lowercase())
                album.tracks.forEach { append(' ').append(it.title.lowercase()).append(' ').append(it.genre.lowercase()) }
            }, genres)
        }
    }
    val genres: List<String> = listOf("Todos") + tvLibraryCollator().let { alphabet ->
        genreNames.values.sortedWith(Comparator<String> { a, b -> alphabet.compare(a, b) })
    }
    private val orders = mutableMapOf<AlbumSort, List<Entry>>()

    @Synchronized
    private fun ordered(sort: AlbumSort): List<Entry> = orders.getOrPut(sort) {
        when (sort) {
            AlbumSort.Artist -> entries.sortedWith(compareBy<Entry> { it.album.artist.isBlank() }.thenBy { it.artist }
                .thenBy { it.year ?: Int.MAX_VALUE }.thenBy { it.title }.thenBy { it.album.id })
            AlbumSort.Year, AlbumSort.Decade -> entries.sortedWith(compareBy<Entry> { it.year ?: Int.MAX_VALUE }
                .thenBy { it.artist }.thenBy { it.title }.thenBy { it.album.id })
            AlbumSort.Title -> entries.sortedWith(compareBy<Entry> { it.title }.thenBy { it.artist }.thenBy { it.album.id })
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

internal class TvBrowseCache {
    internal data class View(
        val index: TvBrowseIndex,
        val query: String,
        val sort: AlbumSort,
        val genre: String,
        val result: TvBrowseResult,
    )

    @Volatile private var last: View? = null

    fun cached(albums: List<DesktopAlbum>, query: String, sort: AlbumSort, genre: String): View? =
        last?.takeIf { it.index.source === albums && it.query == query && it.sort == sort && it.genre == genre }

    @Synchronized
    fun load(albums: List<DesktopAlbum>, query: String, sort: AlbumSort, genre: String): View {
        cached(albums, query, sort, genre)?.let { return it }
        val index = last?.index?.takeIf { it.source === albums } ?: TvBrowseIndex(albums)
        return View(index, query, sort, genre, index.find(query, sort, genre)).also { last = it }
    }
}
