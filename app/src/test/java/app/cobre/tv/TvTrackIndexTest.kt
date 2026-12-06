package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class TvTrackIndexTest {
    private fun track(id: Int, album: String, number: Int) =
        DesktopTrack(id, "Song $id", "Band", album, 1975, 200, number)

    private val albums = listOf(
        DesktopAlbum("band|record", "Record", "Band", listOf(track(10, "Record", 1), track(11, "Record", 2), track(12, "Record", 3))),
        DesktopAlbum("band|other", "Other", "Band", listOf(track(20, "Other", 1))),
    )

    @Test fun findsTracksByMediaId() {
        val index = buildTrackIndex(albums)
        assertEquals("Song 11", index.track("11")?.title)
        assertEquals("Song 20", index.track(20)?.title)
    }

    @Test fun unknownOrInvalidMediaIdsReturnNull() {
        val index = buildTrackIndex(albums)
        assertNull(index.track("999"))
        assertNull(index.track(""))
        assertNull(index.track("abc"))
        assertNull(index.track(null as String?))
    }

    @Test fun everyTrackOfAnAlbumSharesTheAlbumCover() {
        val index = buildTrackIndex(albums)
        assertEquals(10, index.coverTrackIdFor(index.track(12)!!))
        assertEquals(10, index.coverTrackIdFor(index.track(10)!!))
        assertEquals(20, index.coverTrackIdFor(index.track(20)!!))
    }

    @Test fun trackOutsideTheLibraryUsesItsOwnCover() {
        val index = buildTrackIndex(albums)
        assertEquals(77, index.coverTrackIdFor(track(77, "Missing", 1)))
    }

    @Test fun playerUsesTheAlbumsYearWhenTheCurrentTrackHasNone() {
        val first = track(10, "Record", 1).copy(year = 0)
        val second = track(11, "Record", 2)
        val index = buildTrackIndex(listOf(albums.first().copy(tracks = listOf(first, second))))
        assertEquals(1975, index.releaseYearFor(first))
    }

    @Test fun coverSampleSizeReducesInPowersOfTwoKeepingTargetResolution() {
        assertEquals(1, coverSampleSize(700, 700))
        assertEquals(2, coverSampleSize(1400, 700))
        assertEquals(4, coverSampleSize(3000, 700))
        assertEquals(2, coverSampleSize(700, 320))
        assertEquals(1, coverSampleSize(0, 320))
        assertEquals(1, coverSampleSize(500, 0))
    }

    @Test fun diskCoverBudgetExpandsWithRoomAndKeepsTheFreeSpaceReserve() {
        val mib = 1024L * 1024L
        assertEquals(0L, tvCoverBytesToReclaim(2_048 * mib, 4_096 * mib))
        assertEquals(64 * mib, tvCoverBytesToReclaim(2_112 * mib, 4_096 * mib))
        assertEquals(456 * mib, tvCoverBytesToReclaim(1_000 * mib, 600 * mib))
        assertEquals(462 * mib, tvCoverBytesToReclaim(512 * mib, 100 * mib))
        assertEquals(32 * mib, tvCoverBytesToReclaim(32 * mib, 100 * mib))
    }

    @Test fun reopeningTheLibraryReusesTheLastBrowseWithoutResorting() {
        val cache = TvBrowseCache()
        val first = cache.load(albums, "song 10", AlbumSort.Artist, "Todos")
        assertSame(albums, mergeTvCatalogs(emptyList(), albums).albums)
        assertSame(albums, mergeTvCatalogs(albums, emptyList()).albums)
        assertEquals(listOf("Record"), first.result.albums.map(DesktopAlbum::title))
        assertSame(first, cache.cached(albums, "song 10", AlbumSort.Artist, "Todos"))
        assertSame(first.index, cache.load(albums, "", AlbumSort.Title, "Todos").index)
        assertNull(cache.cached(albums.reversed(), "", AlbumSort.Title, "Todos"))
    }
}
