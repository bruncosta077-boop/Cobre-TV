package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvLyricsRepositoryTest {
    @Test fun parsesSynchronizedLinesAndCurrentLine() {
        val lyrics = requireNotNull(TvLyricsRepository.parse("[00:01.20]First line\n[00:03.45]Second line"))
        assertTrue(lyrics.synchronized)
        assertEquals(1_200L, lyrics.lines[0].atMs)
        assertEquals(1, lyrics.activeLine(4_000L))
    }

    @Test fun acceptsPlainLyricsWithoutInventingTiming() {
        val lyrics = requireNotNull(TvLyricsRepository.parse("First line\nSecond line"))
        assertFalse(lyrics.synchronized)
        assertEquals(null, lyrics.lines[0].atMs)
    }
}
