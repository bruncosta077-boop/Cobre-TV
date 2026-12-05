package app.cobre.tv

import androidx.media3.common.PlaybackException
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TvAlbumExperienceTest {
    private fun track(id: Int, seconds: Long, disc: Int = 0) =
        DesktopTrack(id, "Faixa $id", "Artista", "Álbum", 1983, seconds, id, discNumber = disc)

    @Test fun proposesDiscBoundaryOrBalancesVinylSidesByDuration() {
        assertEquals(3, suggestVinylSplit(listOf(track(1, 90, 1), track(2, 100, 1), track(3, 90, 1), track(4, 280, 2))))
        assertEquals(2, suggestVinylSplit(listOf(track(1, 30), track(2, 90), track(3, 90), track(4, 30))))
        assertEquals(0, suggestVinylSplit(listOf(track(1, 120))))
    }

    @Test fun completedSideIsRetainedWhenThePausedQueueIsRestored() {
        val scope = "a".repeat(64)
        val state = requireNotNull(TvResumeCodec.build(listOf(1, 2, 3), 3, 0, false, 0,
            libraryScope = scope, libraryScopes = listOf(scope, scope, scope), vinylSides = listOf(1, 1, 2), vinylTurn = true))
        assertEquals(state, TvResumeCodec.decode(TvResumeCodec.encode(state)))
        assertFalse(requireNotNull(TvResumeCodec.build(listOf(1, 2), 1, 0, false, 0,
            vinylSides = listOf(1, 2), vinylTurn = true)).vinylTurn)
    }

    @Test fun recognizesOnlyMatchingEditionsAndCombinesDistinctAlbumAndRecordingCredits() {
        val payload = JSONObject("""
            {"releases":[
              {"id":"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa","title":"Álbum","date":"1983","track-count":12,"artist-credit":[{"name":"Artista"}]},
              {"id":"bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb","title":"Álbum","date":"2000","track-count":12,"artist-credit":[{"name":"Outro"}]},
              {"id":"cccccccc-cccc-cccc-cccc-cccccccccccc","title":"Álbum","date":"2000","track-count":18,"artist-credit":[{"name":"Artista"}]}]}
        """.trimIndent())
        val results = matchBookletEditions(payload, "Album", "Artista", 1983, 12)
        assertEquals(listOf("1983", "2000"), results.map { it.date })
        val credits = parseBookletCredits(JSONObject("""
            {"relations":[{"type":"producer","artist":{"name":"Pessoa A"}}],
             "media":[{"tracks":[
               {"recording":{"relations":[{"type":"producer","artist":{"name":"Pessoa A"}},{"type":"instrument","attributes":["drums"],"artist":{"name":"Pessoa B"}}]}}
             ]}]}
        """.trimIndent()))
        assertEquals(listOf(TvBookletCredit("Pessoa A", listOf("Produção"))), credits.production)
        assertEquals(listOf(TvBookletCredit("Pessoa B", listOf("Bateria"))), credits.musicians)
    }

    @Test fun retriesTemporaryAudioOutputFailureBeforeAskingToCheckTheRoute() {
        val failure = playbackFailure(PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED, null)
        assertEquals(PlaybackFailure.Output, failure)
        assertNotNull(recoveryDelay(failure, 0))
        assertNull(recoveryDelay(failure, 2))
    }
}
