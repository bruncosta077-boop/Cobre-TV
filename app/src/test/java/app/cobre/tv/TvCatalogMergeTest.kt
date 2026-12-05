package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvCatalogMergeTest {
    private val opening = DesktopTrack(0, "Abertura", "Grupo", "Disco", 2000, 140, 1, discNumber = 1)
    private val closing = opening.copy(id = 1, title = "Final", discNumber = 2)
    private val desktop = DesktopAlbum("pc", "Disco", "Grupo", listOf(opening, closing))
    private val phone = desktop.copy(id = "phone", tracks = listOf(closing.copy(id = -2), opening.copy(id = -1)))

    @Test fun matchesCompleteEditionsAndKeepsTheTracksOfBothSourcesAddressable() {
        val merged = mergeTvCatalogs(listOf(desktop), listOf(phone))
        assertEquals(listOf(desktop), merged.albums)
        assertEquals(phone, merged.phoneCopies[desktop.id])
        val tracks = buildTrackIndex(listOf(desktop, phone))
        assertEquals("Abertura", tracks.track(0)?.title)
        assertEquals("Abertura", tracks.track(-1)?.title)
    }

    @Test fun incompleteOrAmbiguousEditionsRemainVisible() {
        val partial = phone.copy(tracks = listOf(phone.tracks.last()))
        assertEquals(listOf(desktop, partial), mergeTvCatalogs(listOf(desktop), listOf(partial)).albums)
        val secondCopy = phone.copy(id = "other")
        val merged = mergeTvCatalogs(listOf(desktop), listOf(phone, secondCopy))
        assertEquals(listOf(desktop, phone, secondCopy), merged.albums)
        assertTrue(merged.phoneCopies.isEmpty())
    }
}
