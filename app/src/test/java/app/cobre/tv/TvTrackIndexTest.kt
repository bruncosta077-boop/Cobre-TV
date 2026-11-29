package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun coverSampleSizeReducesInPowersOfTwoKeepingTargetResolution() {
        assertEquals(1, coverSampleSize(700, 700))
        assertEquals(2, coverSampleSize(1400, 700))
        assertEquals(4, coverSampleSize(3000, 700))
        assertEquals(2, coverSampleSize(700, 320))
        assertEquals(1, coverSampleSize(0, 320))
        assertEquals(1, coverSampleSize(500, 0))
    }
}
