package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvResumeStateTest {
    @Test fun encodeAndDecodeRoundTrip() {
        val state = TvResumeState(listOf(5, 9, 12), index = 1, positionMs = 73_500L, shuffle = true, repeatMode = 2)
        assertEquals(state, TvResumeCodec.decode(TvResumeCodec.encode(state)))
    }

    @Test fun blankOrBrokenDataIsIgnored() {
        assertNull(TvResumeCodec.decode(null))
        assertNull(TvResumeCodec.decode(""))
        assertNull(TvResumeCodec.decode("not json"))
        assertNull(TvResumeCodec.decode("""{"v":2,"ids":[1]}"""))
        assertNull(TvResumeCodec.decode("""{"v":1,"ids":[]}"""))
    }

    @Test fun libraryScopeBindsResumeToTheSameHostAndAccount() {
        val scope = tvResumeScope("Host A", " Listener@example.test ")
        val state = TvResumeState(listOf(2, 7), 1, 2_000L, false, 0, scope)
        assertNotNull(scope)
        assertEquals(scope, tvResumeScope("host a", "listener@example.test"))
        assertTrue(scope != tvResumeScope("host b", "listener@example.test"))
        assertTrue(scope != tvResumeScope("host a", "another@example.test"))
        assertEquals(state, TvResumeCodec.decode(TvResumeCodec.encode(state)))
    }

    @Test fun decodeClampsOutOfRangeValues() {
        val state = TvResumeCodec.decode("""{"v":1,"ids":[1,2],"index":9,"positionMs":-50,"repeat":7}""")!!
        assertEquals(1, state.index)
        assertEquals(0L, state.positionMs)
        assertEquals(2, state.repeatMode)
    }

    @Test fun buildKeepsCurrentTrackIndex() {
        val state = TvResumeCodec.build(listOf(4, 8, 15), currentId = 8, positionMs = -10, shuffle = false, repeatMode = 0)!!
        assertEquals(1, state.index)
        assertEquals(0L, state.positionMs)
    }

    @Test fun buildRejectsEmptyQueueOrUnknownCurrentTrack() {
        assertNull(TvResumeCodec.build(emptyList(), 1, 0, false, 0))
        assertNull(TvResumeCodec.build(listOf(1, 2), null, 0, false, 0))
        assertNull(TvResumeCodec.build(listOf(1, 2), 99, 0, false, 0))
    }

    @Test fun hugeQueueIsCutAroundCurrentTrack() {
        val ids = (1..700).toList()
        val state = TvResumeCodec.build(ids, currentId = 651, positionMs = 1_000, shuffle = false, repeatMode = 0)!!
        assertEquals(TvResumeCodec.MAX_QUEUE, state.trackIds.size)
        assertEquals(651, state.trackIds[state.index])
        val early = TvResumeCodec.build(ids, currentId = 11, positionMs = 0, shuffle = false, repeatMode = 0)!!
        assertEquals(TvResumeCodec.MAX_QUEUE, early.trackIds.size)
        assertEquals(11, early.trackIds[early.index])
        assertNotNull(early)
    }
}
