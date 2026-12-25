package app.cobre.tv

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvLibraryLogicTest {
    private fun track(id: Int, artist: String = "Artist", album: String = "Album", year: Int = 2000) =
        DesktopTrack(id, "Song $id", artist, album, year, 200, id)

    private fun album(id: String, artist: String, year: Int, vararg trackIds: Int) =
        DesktopAlbum(id, "Album $id", artist, trackIds.map { track(it, artist, "Album $id", year) })

    @Test fun compilationDiscsStayTogetherAndReissuesStaySeparate() {
        val first = "a".repeat(64)
        val second = "b".repeat(64)
        val albums = groupCatalogAlbums(listOf(
            track(2, "Second artist").copy(albumArtist = "Various", discNumber = 2, trackNumber = 1, albumEditionId = first),
            track(4, "First artist").copy(albumArtist = "Various", discNumber = 1, trackNumber = 1, albumEditionId = second),
            track(1, "First artist").copy(albumArtist = "Various", discNumber = 1, trackNumber = 1, albumEditionId = first),
        ))
        assertEquals(2, albums.size)
        assertEquals(listOf(1, 2), albums.single { it.tracks.size == 2 }.tracks.map { it.id })
        assertEquals("Various", albums.first().artist)
        assertEquals(listOf(4), albums.single { it.tracks.size == 1 }.tracks.map { it.id })
    }

    @Test fun artistsAreGroupedIgnoringCaseAndSortedByName() {
        val entries = buildArtistEntries(
            listOf(
                album("a", "black sabbath", 1971, 1),
                album("b", "Alice in Chains", 1992, 2),
                album("c", "Black Sabbath", 1970, 3, 4),
            ),
        )
        assertEquals(listOf("Alice in Chains", "black sabbath"), entries.map { it.name })
        val sabbath = entries[1]
        assertEquals(2, sabbath.albums.size)
        assertEquals(3, sabbath.trackCount)
    }

    @Test fun albumsOfAnArtistAreOrderedByYear() {
        val entry = buildArtistEntries(listOf(album("late", "Band", 1990, 1), album("early", "Band", 1980, 2))).single()
        assertEquals(listOf("early", "late"), entry.albums.map { it.id })
    }

    @Test fun blankArtistGetsReadableDisplayName() {
        val entry = buildArtistEntries(listOf(album("x", "  ", 2001, 1))).single()
        assertEquals("Artista desconhecido", entry.displayName)
    }

    @Test fun albumYearIgnoresMissingYear() {
        assertEquals(1975, albumYear(album("a", "Band", 1975, 1)))
        assertNull(albumYear(album("b", "Band", 0, 1)))
    }

    @Test fun albumYearUsesTheSharedYearEvenWhenTheFirstTrackHasNoYear() {
        val release = DesktopAlbum("edition", "Release", "Band", listOf(
            track(1, year = 0), track(2, year = 1982), track(3, year = 1982), track(4, year = 2013),
        ))
        assertEquals(1982, albumYear(release))
        assertNull(albumYear(release.copy(tracks = listOf(track(1, year = 0), track(2, year = 99)))))
    }

    @Test fun libraryOrdersArtistsAlphabeticallyAndEachArtistsReleasesChronologically() {
        val albums = listOf(
            album("zulu", "Zulu", 1969, 1),
            album("aaa-late", "Ébano", 1988, 2),
            album("bbb-unknown", "Ébano", 0, 3),
            album("first", "Álamo", 1994, 4),
            album("zzz-early", "Ébano", 1978, 5),
            album("ddd-same-year", "Ébano", 1978, 6),
        )
        val index = TvBrowseIndex(albums)
        assertEquals(listOf("first", "ddd-same-year", "zzz-early", "aaa-late", "bbb-unknown", "zulu"),
            index.find("", AlbumSort.Artist, "Todos").albums.map { it.id })
        assertEquals(listOf("ddd-same-year", "zzz-early", "aaa-late", "bbb-unknown"),
            index.find("Ébano", AlbumSort.Artist, "Todos").albums.map { it.id })
        assertEquals(listOf("zulu", "ddd-same-year", "zzz-early", "aaa-late", "first", "bbb-unknown"),
            index.find("", AlbumSort.Year, "Todos").albums.map { it.id })
    }

    @Test fun genreFilterSortsAccentsAlphabeticallyWithoutDroppingSimilarNames() {
        val albums = listOf("Samba", "Ópera", "jazz", "Forró", "Forro", "Árabe").mapIndexed { i, genre ->
            DesktopAlbum("$i", "Album $i", "Band", listOf(track(i).copy(genre = genre)))
        }
        val genres = TvBrowseIndex(albums).genres
        assertEquals(listOf("Todos", "Árabe"), genres.take(2))
        assertEquals(setOf("Forró", "Forro"), genres.subList(2, 4).toSet())
        assertEquals(listOf("jazz", "Ópera", "Samba"), genres.drop(4))
    }

    @Test fun albumOfTheDayIsStableForDayAndUsesOnlyLibraryAlbums() {
        val albums = listOf(album("a", "Band A", 1970, 1), album("b", "Band B", 1980, 2), album("c", "Band C", 1990, 3))
        assertEquals(albumOfTheDay(albums, 20_000), albumOfTheDay(albums, 20_000))
        assertTrue(albumOfTheDay(albums, 20_000) in albums)
        assertNull(albumOfTheDay(emptyList(), 20_000))
    }

    @Test fun replayKeepsSongsWithTheSameTitleSeparatedByArtist() {
        val now = System.currentTimeMillis()
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val replay = buildTvReplay(listOf(
            TvListenRecord("Intro", "Band", "Debut", now, 60_000),
            TvListenRecord("Intro", "band", "Debut", now, 60_000),
            TvListenRecord("Intro", "Other", "Debut", now, 60_000),
        ), year)
        assertEquals(listOf(TvReplayRank("Intro", "Band", 2), TvReplayRank("Intro", "Other", 1)), replay.tracks)
        assertEquals(listOf(2, 1), replay.albums.map { it.plays })
        assertEquals(listOf(2, 1), replay.artists.map { it.plays })
    }

    @Test fun replayAggregatesOnlySelectedYearAndRanksArtistsAlbumsAndTracks() {
        val calendar = java.util.Calendar.getInstance()
        val year = calendar.get(java.util.Calendar.YEAR)
        val now = System.currentTimeMillis()
        val records = listOf(
            TvListenRecord("Song A", "Band", "Record", now, 120_000),
            TvListenRecord("Song A", "Band", "Record", now, 90_000),
            TvListenRecord("Song B", "Other", "Other record", now, 60_000),
            TvListenRecord("Old song", "Old band", "Old record", calendar.apply { add(java.util.Calendar.YEAR, -1) }.timeInMillis, 500_000),
        )
        val replay = buildTvReplay(records, year)
        assertEquals(3, replay.plays)
        assertEquals(4L, replay.listeningMinutes)
        assertEquals(TvReplayRank("Band", "", 2), replay.artists.first())
        assertEquals(TvReplayRank("Song A", "Band", 2), replay.tracks.first())
        assertEquals(TvReplayRank("Record", "Band", 2), replay.albums.first())
    }

    @Test fun replayIgnoresSessionsShorterThanThirtySeconds() {
        assertEquals(0, buildTvReplay(listOf(TvListenRecord("Short", "Band", "Record", System.currentTimeMillis(), 29_999)), java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)).plays)
    }

    @Test fun shuffleSampleRespectsLimitAndKeepsOnlyLibraryTracks() {
        val tracks = (1..50).map { track(it) }
        val sample = pickShuffleSample(tracks, 10, Random(42))
        assertEquals(10, sample.size)
        assertEquals(10, sample.map { it.id }.toSet().size)
        assertTrue(sample.all { it in tracks })
    }

    @Test fun shuffleSampleWithSmallLibraryReturnsEverything() {
        val tracks = (1..3).map { track(it) }
        assertEquals(setOf(1, 2, 3), pickShuffleSample(tracks, 300, Random(1)).map { it.id }.toSet())
        assertTrue(pickShuffleSample(emptyList(), 300).isEmpty())
    }

    @Test fun clockAndDurationFormatting() {
        assertEquals("0:00", formatClock(0))
        assertEquals("0:09", formatClock(9_999))
        assertEquals("1:01", formatClock(61_000))
        assertEquals("0:00", formatClock(-4_000))
        assertEquals("3:05", formatTrackDuration(185))
    }

    @Test fun albumLengthUsesMinutesOrHours() {
        assertEquals("47 min", formatAlbumLength(47 * 60L))
        assertEquals("1 h 12 min", formatAlbumLength(72 * 60L))
        assertEquals("0 min", formatAlbumLength(-5))
    }

    @Test fun pluralPicksCorrectForm() {
        assertEquals("1 álbum", plural(1, "álbum", "álbuns"))
        assertEquals("463 álbuns", plural(463, "álbum", "álbuns"))
    }
}
