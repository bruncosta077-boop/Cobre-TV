package app.cobre.tv

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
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
        player = buildPlayer(TvAudioDspConfig.load(this))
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

    private fun buildPlayer(config: TvAudioDspConfig): ExoPlayer {
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink {
                val processors = if (config.processingEnabled) {
                    arrayOf<androidx.media3.common.audio.AudioProcessor>(CobreDspAudioProcessor(config))
                } else {
                    emptyArray()
                }
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setAudioProcessors(processors)
                    .build()
            }
        }
        return ExoPlayer.Builder(this, renderersFactory)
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
    }

    private fun rebuildPlayerWithProcessing(config: TvAudioDspConfig) {
        if (!::player.isInitialized) return
        val previousPlayer = player
        val mediaItems = (0 until previousPlayer.mediaItemCount).map(previousPlayer::getMediaItemAt)
        val currentIndex = previousPlayer.currentMediaItemIndex
        val currentPosition = if (previousPlayer.playbackState == androidx.media3.common.Player.STATE_ENDED) 0L else previousPlayer.currentPosition
        val resumePlayback = previousPlayer.playWhenReady && previousPlayer.playbackState != androidx.media3.common.Player.STATE_ENDED
        val shuffle = previousPlayer.shuffleModeEnabled
        val repeat = previousPlayer.repeatMode
        val replacement = buildPlayer(config)
        mediaSession?.setPlayer(replacement)
        player = replacement
        previousPlayer.release()
        if (mediaItems.isNotEmpty()) {
            replacement.setMediaItems(mediaItems, currentIndex.coerceIn(0, mediaItems.lastIndex), currentPosition.coerceAtLeast(0L))
            replacement.shuffleModeEnabled = shuffle
            replacement.repeatMode = repeat
            replacement.prepare()
            replacement.playWhenReady = resumePlayback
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

        /** Rebuilds the PCM sink and resumes the current queue when the user explicitly applies DSP. */
        internal fun applyAudioProcessing(config: TvAudioDspConfig) {
            activeService?.rebuildPlayerWithProcessing(config)
        }

        fun recentMeasurement(): TvStreamMeasurement? = activeService?.streamMetrics?.recent()
    }
}
