package app.cobre.tv

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvPlaybackRecoveryTest {
    @Test fun temporaryFailuresKeepTheTrackAndRetryWithBackoff() {
        for (status in listOf(408, 429, 500, 502, 503, 504)) {
            val failure = playbackFailure(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, status)
            assertEquals(PlaybackFailure.Service, failure)
            assertEquals(listOf(1000L, 3000L, 7000L, 15000L), (0..3).map { recoveryDelay(failure, it) })
            assertNull(recoveryDelay(failure, 4))
        }
        assertEquals(PlaybackFailure.Network, playbackFailure(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, null))
    }

    @Test fun distinguishesRenewalFromPermissionAndTrackFailures() {
        val code = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
        assertEquals(PlaybackFailure.Expired, playbackFailure(code, 401))
        assertEquals(400L, recoveryDelay(PlaybackFailure.Expired, 0))
        assertNull(recoveryDelay(PlaybackFailure.Expired, 3))
        assertEquals(PlaybackFailure.Denied, playbackFailure(code, 403))
        assertNull(recoveryDelay(PlaybackFailure.Denied, 0))
        assertEquals(PlaybackFailure.Track, playbackFailure(code, 404))
        assertNull(recoveryDelay(PlaybackFailure.Track, 0))
    }

    @Test fun reportsOutputAndDecodeFailuresSeparately() {
        assertEquals(PlaybackFailure.Output, playbackFailure(PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED, null))
        assertEquals(PlaybackFailure.Format, playbackFailure(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, null))
        assertNull(recoveryDelay(PlaybackFailure.Format, 0))
    }

    @Test fun diagnosisPreservesTheSourceAndNeverMistakesABufferForAnOutputFailure() {
        val report = TvAudioReport("HDMI", "Rota prevista", true, null, false, Player.STATE_BUFFERING,
            null, "", null, null, null, true, "Celular", null)
        assertEquals("Aguardando áudio", diagnoseTvAudio(report, 25).first)
        val offline = TvPlaybackNotice(PlaybackFailure.Network, phone = true, retrying = true, waitingForNetwork = true)
        assertEquals("Rede indisponível", diagnoseTvAudio(report.copy(notice = offline), 25).first)
        assertEquals("Conexão com o celular interrompida.", offline.copy(retrying = false, waitingForNetwork = false).message)
        val outputFailure = TvPlaybackNotice(PlaybackFailure.Output, phone = false, retrying = false)
        assertEquals("Falha na saída de áudio", diagnoseTvAudio(report.copy(notice = outputFailure), 25).first)
    }
}
