package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class TvUpcomingQueueTest {
    @Test fun startsAtTheCurrentTrackAndFollowsActualPlaybackOrder() {
        val next = mapOf(3 to 1, 1 to 4, 4 to -1)
        assertEquals(listOf(3, 1, 4), upcomingQueueIndexes(5, 3) { next.getValue(it) })
        assertEquals(listOf(3, 4), upcomingQueueIndexes(5, 3) { it + 1 })
    }

    @Test fun stopsOnUnusableOrRepeatedIndexes() {
        assertEquals(emptyList<Int>(), upcomingQueueIndexes(0, -1) { it + 1 })
        assertEquals(listOf(0, 1), upcomingQueueIndexes(5, 0) { 1 - it })
    }
}
