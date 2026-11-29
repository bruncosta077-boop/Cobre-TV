package app.cobre.tv

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvPlaybackRecoveryTest {
    @Test fun classifiesHttpStatusAndNetworkErrors() {
        assertEquals(TvPlaybackFailure.Unauthorized, classifyPlaybackFailure(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, 401))
        assertEquals(TvPlaybackFailure.Unauthorized, classifyPlaybackFailure(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, 403))
        assertEquals(TvPlaybackFailure.Server, classifyPlaybackFailure(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, 503))
        assertEquals(TvPlaybackFailure.Other, classifyPlaybackFailure(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, 404))
        assertEquals(TvPlaybackFailure.Network, classifyPlaybackFailure(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, null))
        assertEquals(TvPlaybackFailure.Network, classifyPlaybackFailure(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, null))
        assertEquals(TvPlaybackFailure.Other, classifyPlaybackFailure(PlaybackException.ERROR_CODE_UNSPECIFIED, null))
    }

    @Test fun expiredPermissionRefreshesTwiceThenGivesUp() {
        val recovery = TvPlaybackRecovery()
        assertEquals(TvRecoveryAction.Retry(500L, true), recovery.next(TvPlaybackFailure.Unauthorized))
        assertEquals(TvRecoveryAction.Retry(500L, true), recovery.next(TvPlaybackFailure.Unauthorized))
        assertTrue(recovery.next(TvPlaybackFailure.Unauthorized) is TvRecoveryAction.GiveUp)
    }

    @Test fun networkRetriesWithGrowingDelayThenGivesUp() {
        val recovery = TvPlaybackRecovery()
        assertEquals(TvRecoveryAction.Retry(2_000L, false), recovery.next(TvPlaybackFailure.Network))
        assertEquals(TvRecoveryAction.Retry(5_000L, false), recovery.next(TvPlaybackFailure.Network))
        assertEquals(TvRecoveryAction.Retry(10_000L, false), recovery.next(TvPlaybackFailure.Network))
        assertTrue(recovery.next(TvPlaybackFailure.Network) is TvRecoveryAction.GiveUp)
    }

    @Test fun brokenTrackIsRetriedThenSkippedTwiceThenPlaybackStops() {
        val recovery = TvPlaybackRecovery()
        assertEquals(TvRecoveryAction.Retry(1_500L, false), recovery.next(TvPlaybackFailure.Other))
        assertTrue(recovery.next(TvPlaybackFailure.Server) is TvRecoveryAction.SkipTrack)
        assertTrue(recovery.next(TvPlaybackFailure.Other) is TvRecoveryAction.SkipTrack)
        assertTrue(recovery.next(TvPlaybackFailure.Other) is TvRecoveryAction.GiveUp)
    }

    @Test fun resetStartsOverAfterPlaybackRecovers() {
        val recovery = TvPlaybackRecovery()
        repeat(3) { recovery.next(TvPlaybackFailure.Network) }
        recovery.reset()
        assertEquals(TvRecoveryAction.Retry(2_000L, false), recovery.next(TvPlaybackFailure.Network))
    }
}
