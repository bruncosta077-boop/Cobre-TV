package app.cobre.tv

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keeps the TV's music player alive and controllable after the screen is left. */
@UnstableApi
class CobrePlaybackService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private lateinit var httpFactory: DefaultHttpDataSource.Factory
    private var mediaSession: MediaSession? = null
    private val streamMetrics = TvStreamMetrics()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(false)
            .setTransferListener(streamMetrics)
        val idRepository = TvIdRepository(this)
        idRepository.desktopGrantToken?.let(::setAuthorization)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, httpFactory)))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .build()
        activeService = this
        serviceScope.launch {
            while (isActive) {
                delay(GRANT_REFRESH_INTERVAL_MS)
                if (!player.isPlaying) continue
                runCatching {
                    idRepository.restoreSession()
                    idRepository.refreshDesktopGrant()
                }.onSuccess { grant -> setAuthorization(grant.token) }
            }
        }
        val history = TvListeningHistory(this)
        serviceScope.launch {
            var trackedUri = ""
            var title = ""
            var artist = ""
            var album = ""
            var playedAtMs = 0L
            var listenedMs = 0L
            var lastPositionMs = 0L
            suspend fun saveCurrent() {
                if (listenedMs >= TvListeningHistory.MIN_LISTEN_MS) {
                    val event = TvListenRecord(title, artist, album, playedAtMs, listenedMs)
                    withContext(Dispatchers.IO) { history.record(event) }
                }
                listenedMs = 0L
            }
            while (isActive) {
                val item = player.currentMediaItem
                val uri = item?.localConfiguration?.uri?.toString().orEmpty()
                if (uri != trackedUri) {
                    saveCurrent()
                    trackedUri = uri
                    val metadata = item?.mediaMetadata
                    title = metadata?.title?.toString().orEmpty()
                    artist = metadata?.artist?.toString().orEmpty()
                    album = metadata?.albumTitle?.toString().orEmpty()
                    playedAtMs = System.currentTimeMillis()
                    lastPositionMs = player.currentPosition.coerceAtLeast(0L)
                } else {
                    val position = player.currentPosition.coerceAtLeast(0L)
                    val advancedBy = position - lastPositionMs
                    if (player.isPlaying && advancedBy in 1L..1_500L) listenedMs += advancedBy
                    lastPositionMs = position
                }
                if (trackedUri.isNotBlank() && player.playbackState == androidx.media3.common.Player.STATE_ENDED) {
                    saveCurrent()
                    trackedUri = ""
                }
                delay(1_000L)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        serviceScope.cancel()
        activeService = null
        mediaSession?.release()
        mediaSession = null
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }

    private fun setAuthorization(token: String) {
        if (token.isNotBlank()) {
            httpFactory.setDefaultRequestProperties(
                mapOf("Authorization" to "Bearer $token", "Cache-Control" to "no-store"),
            )
        }
    }

    companion object {
        private const val GRANT_REFRESH_INTERVAL_MS = 5 * 60 * 1000L
        @Volatile private var activeService: CobrePlaybackService? = null

        /** Update the stream header after Cobre ID grants or renews a Desktop token. */
        fun updateAuthorization(token: String) {
            activeService?.setAuthorization(token)
        }

        fun recentMeasurement(): TvStreamMeasurement? = activeService?.streamMetrics?.recent()
    }
}
