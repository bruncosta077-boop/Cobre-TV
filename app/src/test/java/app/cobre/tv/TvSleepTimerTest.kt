package app.cobre.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class TvSleepTimerTest {
    @Test fun buttonCyclesThroughOptionsAndBackToOff() {
        var minutes = 0
        val seen = buildList { repeat(TvSleepTimer.OPTIONS_MINUTES.size) { minutes = TvSleepTimer.next(minutes); add(minutes) } }
        assertEquals(listOf(15, 30, 45, 60, 90, 0), seen)
    }

    @Test fun unknownValueFallsBackToOff() {
        assertEquals(0, TvSleepTimer.next(20))
    }

    @Test fun volumeIsFullThenFadesToSilence() {
        assertEquals(1f, TvSleepTimer.volume(10 * 60_000L), 0.0001f)
        assertEquals(1f, TvSleepTimer.volume(TvSleepTimer.FADE_MS), 0.0001f)
        assertEquals(0.5f, TvSleepTimer.volume(TvSleepTimer.FADE_MS / 2), 0.0001f)
        assertEquals(0f, TvSleepTimer.volume(0L), 0.0001f)
        assertEquals(0f, TvSleepTimer.volume(-1_000L), 0.0001f)
    }

    @Test fun remainingTimeLabelUsesMinutesOrSeconds() {
        assertEquals("Dormir em 27 min", formatSleepRemaining(27 * 60_000L))
        assertEquals("Dormir em 28 min", formatSleepRemaining(27 * 60_000L + 1L))
        assertEquals("Dormir em 45 s", formatSleepRemaining(45_000L))
        assertEquals("Dormir em 0 s", formatSleepRemaining(-3L))
    }
}
