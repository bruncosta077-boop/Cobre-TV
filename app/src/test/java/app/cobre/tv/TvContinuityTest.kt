package app.cobre.tv

import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import org.junit.Assert.*
import org.junit.Test

@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
class TvContinuityTest {
    @Test fun monitorIgnoresTheSharedEmptyBufferAndPassesThroughAudioBytes() {
        val monitor = TvAudioTap()
        monitor.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertEquals(0, monitor.output.remaining())
        val original = byteArrayOf(0, 12, 35, -7)
        val input = ByteBuffer.wrap(original)
        monitor.queueInput(input)
        val output = monitor.output
        val received = ByteArray(output.remaining()).apply { output.get(this) }
        assertArrayEquals(original, received)
        assertEquals(0, input.remaining())
    }

    @Test fun mixedQueuePreservesTheCurrentOccurrenceAndBothLibraryScopes() {
        val computer = "a".repeat(64)
        val phone = "b".repeat(64)
        val state = TvResumeCodec.build(listOf(10, -20, 10), 10, 55800L, false, 1,
            libraryScope = computer, currentIndex = 2, libraryScopes = listOf(computer, phone, computer))
        assertNotNull(state)
        val restored = TvResumeCodec.decode(TvResumeCodec.encode(requireNotNull(state)))
        assertEquals(2, restored?.index)
        assertEquals(55800L, restored?.positionMs)
        assertEquals(listOf(computer, phone, computer), restored?.libraryScopes)
    }

    @Test fun mobileHandoffOnlyAcceptsSharedTrackKeys() {
        val keys = listOf("a".repeat(64), "b".repeat(64))
        val phoneQueue = ConnectQueue("phone", emptyList(), 1, 12_345, true, false, 0, keys)
        assertEquals(phoneQueue, ConnectQueue.parse(phoneQueue.json(), "phone", phone = true))
        assertNull(ConnectQueue.parse(phoneQueue.json(), "phone"))
        val ordinaryQueue = ConnectQueue("phone", listOf(1), 0, 0, false, false, 0)
        assertNull(ConnectQueue.parse(ordinaryQueue.json(), "phone", phone = true))
    }

    @Test fun replayGainPrefersTheRequestedScopeAndDoesNotAmplifyAboveUnity() {
        val gain = TvReplayGain(trackDb = -6f, albumDb = -12f, trackPeak = null, albumPeak = null)
        assertEquals(.501f, gain.volume(TvReplayGainMode.Track), .002f)
        assertEquals(.251f, gain.volume(TvReplayGainMode.Album), .002f)
        assertEquals(1f, gain.volume(TvReplayGainMode.Off), .001f)
        assertEquals(.5f, TvReplayGain(3f, null, 2f, null).volume(TvReplayGainMode.Track), .001f)
    }
}
