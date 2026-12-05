package app.cobre.tv

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.SystemClock
import android.widget.Toast
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps the TV's music player alive and controllable after the screen is left. */
@UnstableApi
class CobrePlaybackService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private lateinit var httpFactory: DefaultHttpDataSource.Factory
    @Volatile private var desktopAuthorization: Pair<String, Map<String, String>>? = null
    private val desktopLibrary by lazy { DesktopLibraryRepository(this) }
    private var mediaSession: MediaSession? = null
    private val streamMetrics = TvStreamMetrics()
    private var signal = PlaybackSignalObserver()
    private var recoveryAttempts = 0
    private var recoveryJob: Job? = null
    private var lastPlaybackStartMs: Long? = null
    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java) }
    private var sleepJob: Job? = null
    private var sleepVolume = 1f
    private var replayVolume = 1f
    @Volatile private var sleepDeadlineMs = 0L
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(false)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(120_000)
            .setTransferListener(streamMetrics)
        val idRepository = TvIdRepository(this)
        idRepository.desktopGrantToken?.let(::setAuthorization)
        player = buildPlayer(TvAudioDspConfig.load(this), idRepository)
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
            fun phoneLibrary() = TvPhoneLibrary.get(this@CobrePlaybackService).connectLibrary()
            fun computerLibrary(): HandoffLibrary? {
                val host = idRepository.desktopHostId ?: return null
                val grant = idRepository.desktopGrantId ?: return null
                val address = idRepository.desktopOrigin.takeIf(String::isNotBlank) ?: return null
                return HandoffLibrary(host, grant, address)
            }
            receiveConnectPlayback(
                player = { player },
                account = { if (idRepository.isConnected) idRepository.serverUrl to idRepository.savedEmail else null },
                exchange = idRepository::exchangeConnectPlayback,
                library = select@{
                    val phone = phoneLibrary()
                    if (phone != null && (player.mediaItemCount == 0 ||
                        player.connectPhoneTrack(player.currentMediaItemIndex, phone.id) != null)) return@select phone
                    computerLibrary() ?: phone
                },
                alternateLibrary = { if (it?.phone == true) computerLibrary() else phoneLibrary() },
                resolveQueue = resolve@{ library, queue ->
                    if (library.phone) return@resolve withContext(Dispatchers.Default) {
                        TvPhoneLibrary.get(this@CobrePlaybackService).resolveTracks(queue.phoneTracks).map {
                            desktopLibrary.mediaItem(library.origin, it, library.origin, idRepository.savedEmail)
                        }
                    }
                    val grant = idRepository.refreshDesktopGrant()
                    setAuthorization(grant.token)
                    val email = idRepository.savedEmail
                    val entries = desktopLibrary.load(library.origin, grant.token, email)
                        .flatMap(DesktopAlbum::tracks).associateBy(DesktopTrack::id)
                    queue.trackIds.map { id ->
                        val track = entries[id] ?: return@resolve emptyList()
                        desktopLibrary.mediaItem(library.origin, track, library.id, email)
                    }
                },
            )
        }
        serviceScope.launch {
            while (isActive) {
                delay(RESUME_SAVE_INTERVAL_MS)
                if (player.isPlaying) saveResumeSnapshot()
            }
        }
        serviceScope.launch {
            while (isActive) {
                delay(GRANT_REFRESH_INTERVAL_MS)
                if (!player.isPlaying || player.currentMediaItem?.localConfiguration?.uri?.scheme == TV_PHONE_SCHEME) continue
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

    private fun buildPlayer(config: TvAudioDspConfig, idRepository: TvIdRepository): ExoPlayer {
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink {
                val processors = buildList<androidx.media3.common.audio.AudioProcessor> {
                    if (config.processingEnabled) add(CobreDspAudioProcessor(config))
                    if (config.audioMetersEnabled) add(TvAudioTap())
                }.toTypedArray()
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setAudioProcessors(processors)
                    .build()
            }
        }
        val desktop = DefaultDataSource.Factory(this, httpFactory)
        val phone = TvPhoneLibrary.get(this)
        val built = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(
                DataSource.Factory { TvLibraryDataSource(desktop, phone, ::desktopRequestHeaders) },
                DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
                    .setMp3ExtractorFlags(Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING)
            ))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            // Mantém o Wi-Fi ativo durante a música: evita engasgos quando a TV entra em modo ambiente/descanso.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        // Cada player novo (inclusive o recriado ao aplicar o EQ) ganha a mesma recuperação de erros.
        built.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                if (built !== player || config.replayGainMode == TvReplayGainMode.Off) return
                val metadata = tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }?.let { group ->
                    (0 until group.length).firstOrNull(group::isTrackSelected)?.let { group.getTrackFormat(it).metadata }
                }
                replayVolume = metadata?.let(::tvReplayGain)?.volume(config.replayGainMode) ?: 1f
                updateVolume()
            }
            override fun onPlayerError(error: PlaybackException) = recoverFromError(built, idRepository, error)
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (built !== player) return
                if (playWhenReady) _vinylTurn.value = false
                if (!playWhenReady) {
                    recoveryJob?.cancel()
                    recoveryAttempts = 0
                    lastPlaybackStartMs = null
                    _playbackNotice.value?.takeIf { it.retrying }?.let {
                        _playbackNotice.value = it.copy(retrying = false, waitingForNetwork = false)
                    }
                    if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM && shouldPauseForVinyl(built)) {
                        built.seekTo(built.nextMediaItemIndex, 0L)
                        _vinylTurn.value = true
                        saveResumeSnapshot()
                    }
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    lastPlaybackStartMs = SystemClock.elapsedRealtime()
                    _playbackNotice.value = null
                } else saveResumeSnapshot()
            }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                if (built !== player) return
                replayVolume = 1f
                updateVolume()
                TvAudioLevels.clear()
                recoveryJob?.cancel()
                recoveryAttempts = 0
                lastPlaybackStartMs = null
                _playbackNotice.value = null
                _vinylTurn.value = false
                saveResumeSnapshot()
            }
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = saveResumeSnapshot()
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED, Player.EVENT_REPEAT_MODE_CHANGED)) {
                    built.pauseAtEndOfMediaItems = shouldPauseForVinyl(built)
                }
            }
        })
        signal = PlaybackSignalObserver()
        built.addAnalyticsListener(signal)
        return built
    }

    private fun shouldPauseForVinyl(active: Player): Boolean {
        val next = active.nextMediaItemIndex
        return next in 0 until active.mediaItemCount && !active.shuffleModeEnabled &&
            active.repeatMode != Player.REPEAT_MODE_ONE && isVinylBoundary(active.currentMediaItem, active.getMediaItemAt(next))
    }

    private fun recoverFromError(active: ExoPlayer, account: TvIdRepository, error: PlaybackException) {
        if (active !== player) return
        val failure = playbackFailure(error)
        if (lastPlaybackStartMs?.let { SystemClock.elapsedRealtime() - it >= 5_000L } == true) recoveryAttempts = 0
        lastPlaybackStartMs = null
        saveResumeSnapshot()
        if (!active.playWhenReady) {
            _playbackNotice.value = TvPlaybackNotice(failure, active.currentMediaItem?.localConfiguration?.uri?.scheme == TV_PHONE_SCHEME, false)
            return
        }
        restartTrack(active, account, failure)
    }

    private fun retryFailedTrack(): Boolean {
        val notice = _playbackNotice.value ?: return false
        if (notice.retrying || player.playbackState != Player.STATE_IDLE || player.currentMediaItem == null) return false
        recoveryAttempts = 0
        player.play()
        restartTrack(player, TvIdRepository(this), notice.failure, manually = true)
        return true
    }

    private fun restartTrack(active: ExoPlayer, account: TvIdRepository, failure: PlaybackFailure, manually: Boolean = false) {
        val item = active.currentMediaItem ?: return
        val uri = item.localConfiguration?.uri
        val fromPhone = uri?.scheme == TV_PHONE_SCHEME
        val connectionFailure = failure in setOf(PlaybackFailure.Network, PlaybackFailure.Service, PlaybackFailure.Expired, PlaybackFailure.Sharing)
        val position = active.currentPosition.coerceAtLeast(0L)
        val index = active.currentMediaItemIndex
        val host = account.desktopHostId
        val grant = account.desktopGrantId
        val origin = account.desktopOrigin
        fun isCurrent() = active === player && active.playWhenReady && active.playbackState == Player.STATE_IDLE &&
            active.currentMediaItemIndex == index && active.currentMediaItem == item &&
            (fromPhone || (account.desktopHostId == host && account.desktopGrantId == grant && account.desktopOrigin == origin))
        recoveryJob?.cancel()
        recoveryJob = serviceScope.launch {
            val canSwitch = connectionFailure && failure != PlaybackFailure.Expired
            val offline = failure == PlaybackFailure.Network && connectivity?.let { it.activeNetwork == null } == true
            if (canSwitch && !offline) {
                delay(250)
                if (!isCurrent()) return@launch
                if (useLibraryCopy(active, account, index, position)) return@launch
            }
            // Media3 notifica onPlayerError antes de publicar STATE_IDLE.
            var wait = when {
                manually -> 0L
                fromPhone && failure != PlaybackFailure.Output -> if (connectionFailure && failure != PlaybackFailure.Sharing)
                    phoneRecoveryDelays.getOrNull(recoveryAttempts++) else null
                else -> recoveryDelay(failure, recoveryAttempts++)
            }
            if (wait != null) {
                _playbackNotice.value = TvPlaybackNotice(failure, fromPhone, retrying = true)
                if (fromPhone && connectionFailure) uri?.let(TvPhoneLibrary.get(this@CobrePlaybackService)::invalidate)
            }
            while (wait != null) {
                if (failure == PlaybackFailure.Network && connectivity?.let { it.activeNetwork == null } == true) {
                    _playbackNotice.value = TvPlaybackNotice(failure, fromPhone, retrying = true, waitingForNetwork = true)
                    val deadline = SystemClock.elapsedRealtime() + 90_000L
                    while (connectivity?.let { it.activeNetwork == null } == true && SystemClock.elapsedRealtime() < deadline) {
                        delay(500)
                        if (!isCurrent()) return@launch
                    }
                    if (connectivity?.let { it.activeNetwork == null } == true) break
                    if (canSwitch && useLibraryCopy(active, account, index, position)) return@launch
                    _playbackNotice.value = TvPlaybackNotice(failure, fromPhone, retrying = true)
                }
                delay(wait)
                if (!isCurrent()) return@launch
                if (!fromPhone && failure == PlaybackFailure.Expired) {
                    try {
                        val updated = account.refreshDesktopGrant()
                        if (!isCurrent()) return@launch
                        setAuthorization(updated.token)
                    } catch (canceled: kotlinx.coroutines.CancellationException) {
                        throw canceled
                    } catch (denied: TvIdException) {
                        if (denied.status in setOf(401, 403, 404)) {
                            active.pause()
                            _playbackNotice.value = TvPlaybackNotice(PlaybackFailure.Denied, phone = false, retrying = false)
                            return@launch
                        }
                        wait = recoveryDelay(failure, recoveryAttempts++)
                        continue
                    } catch (_: Exception) {
                        wait = recoveryDelay(failure, recoveryAttempts++)
                        continue
                    }
                }
                active.seekTo(index, position)
                active.prepare()
                return@launch
            }
            if (!isCurrent()) return@launch
            active.pause()
            _playbackNotice.value = TvPlaybackNotice(failure, fromPhone, retrying = false)
        }
    }

    private fun useLibraryCopy(active: ExoPlayer, account: TvIdRepository, index: Int, position: Long): Boolean {
        val copies = playbackCopies ?: return false
        val host = account.desktopHostId ?: return false
        val email = account.savedEmail
        val phone = TvPhoneLibrary.get(this).currentCatalog() ?: return false
        if (copies.computerScope != tvResumeScope(host, email) || copies.phoneOrigin != phone.origin || !account.isConnected) return false
        val current = active.currentMediaItem ?: return false
        val id = current.mediaId.toIntOrNull() ?: return false
        if (current.mediaMetadata.extras?.getBoolean("cobre.copy-fallback") == true ||
            current.mediaMetadata.extras?.getString(JAM_ROOM) != null) return false
        val uri = current.localConfiguration?.uri ?: return false
        val fromPhone = uri.scheme == TV_PHONE_SCHEME
        if (fromPhone != (id < 0)) return false
        val origin = if (fromPhone) account.desktopOrigin else phone.origin
        if (origin.isBlank() || (fromPhone && account.desktopGrantToken.isNullOrBlank())) return false
        val alternate = copies.tracks[id] ?: return false
        if (fromPhone) setAuthorization(account.desktopGrantToken.orEmpty())
        val alternateItem = desktopLibrary.mediaItem(origin, alternate, if (fromPhone) host else origin, email)
        val extras = android.os.Bundle(alternateItem.mediaMetadata.extras).apply {
            putBoolean("cobre.copy-fallback", true)
            current.mediaMetadata.extras?.getString(VINYL_ALBUM)?.let {
                putString(VINYL_ALBUM, it)
                putInt(VINYL_SIDE, current.mediaMetadata.extras?.getInt(VINYL_SIDE) ?: 0)
            }
        }
        val replacement = alternateItem.buildUpon()
            .setMediaMetadata(alternateItem.mediaMetadata.buildUpon().setExtras(extras).build()).build()
        active.replaceMediaItem(index, replacement)
        active.seekTo(index, position)
        active.prepare()
        return true
    }

    /** Guarda só ids de faixa, posição e modos; nunca caminhos, tokens ou endereços. */
    private fun saveResumeSnapshot() {
        if (!::player.isInitialized || player.mediaItemCount == 0) return
        val extras = player.currentMediaItem?.mediaMetadata?.extras ?: return
        val scope = extras.getString(TV_RESUME_SCOPE_KEY) ?: return
        val jamPrefs = if (extras.getString(JAM_ROOM) != null) getSharedPreferences("cobre-tv-settings", Context.MODE_PRIVATE) else null
        val entries = (0 until player.mediaItemCount).map { slot ->
            val item = player.getMediaItemAt(slot)
            val id = item.mediaId.toIntOrNull() ?: return
            val itemScope = item.mediaMetadata.extras?.getString(TV_RESUME_SCOPE_KEY) ?: return
            Triple(id, itemScope, item.mediaMetadata.extras?.getString(HANDOFF_PHONE_TRACK))
        }
        val state = TvResumeCodec.build(
            queueIds = entries.map { it.first },
            currentId = player.currentMediaItem?.mediaId?.toIntOrNull(),
            positionMs = player.currentPosition,
            shuffle = jamPrefs?.getBoolean("shuffle", false) ?: player.shuffleModeEnabled,
            repeatMode = jamPrefs?.getInt("repeat-mode", Player.REPEAT_MODE_OFF) ?: player.repeatMode,
            libraryScope = scope,
            currentIndex = player.currentMediaItemIndex,
            libraryScopes = entries.map { it.second },
            phoneKeys = entries.map { it.third },
            vinylSides = (0 until player.mediaItemCount).map {
                player.getMediaItemAt(it).mediaMetadata.extras?.getInt(VINYL_SIDE) ?: 0
            },
            vinylTurn = _vinylTurn.value,
        ) ?: return
        getSharedPreferences(RESUME_PREFS, Context.MODE_PRIVATE).edit().putString(RESUME_KEY, TvResumeCodec.encode(state)).apply()
    }

    /** Timer de sono: o volume desce nos últimos 15 s e a música pausa. Roda no serviço, então vale com a tela fechada. */
    private fun startSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            sleepDeadlineMs = 0L
            sleepVolume = 1f
            updateVolume()
            return
        }
        val deadline = SystemClock.elapsedRealtime() + minutes * 60_000L
        sleepDeadlineMs = deadline
        sleepJob = serviceScope.launch {
            try {
                while (isActive) {
                    val remaining = deadline - SystemClock.elapsedRealtime()
                    if (remaining <= 0L) break
                    sleepVolume = TvSleepTimer.volume(remaining)
                    updateVolume()
                    delay(1_000L)
                }
                if (isActive) {
                    player.pause()
                    toast("Timer de sono encerrado")
                }
            } finally {
                if (sleepDeadlineMs == deadline) sleepDeadlineMs = 0L
                sleepVolume = 1f
                updateVolume()
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
    }

    private fun updateVolume() {
        if (::player.isInitialized) player.volume = sleepVolume * replayVolume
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
        val restoreTurn = _vinylTurn.value
        recoveryJob?.cancel()
        recoveryAttempts = 0
        val replacement = buildPlayer(config, TvIdRepository(this))
        mediaSession?.setPlayer(replacement)
        player = replacement
        replayVolume = 1f
        updateVolume()
        previousPlayer.release()
        if (mediaItems.isNotEmpty()) {
            replacement.setMediaItems(mediaItems, currentIndex.coerceIn(0, mediaItems.lastIndex), currentPosition.coerceAtLeast(0L))
            replacement.shuffleModeEnabled = shuffle
            replacement.repeatMode = repeat
            replacement.prepare()
            replacement.playWhenReady = resumePlayback
            if (restoreTurn && !resumePlayback) restoreVinylTurn()
        }
    }

    private fun restoreVinylTurn() {
        if (player.currentMediaItem?.mediaMetadata?.extras?.getInt(VINYL_SIDE) != 2 || player.playWhenReady) return
        _vinylTurn.value = true
        saveResumeSnapshot()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        saveResumeSnapshot()
        sleepJob?.cancel()
        recoveryJob?.cancel()
        serviceScope.cancel()
        _playbackNotice.value = null
        _vinylTurn.value = false
        activeService = null
        mediaSession?.release()
        mediaSession = null
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }

    private fun setAuthorization(token: String) {
        val origin = TvIdRepository(this).desktopOrigin
        desktopAuthorization = if (token.isBlank() || origin.isBlank()) null else origin to
            mapOf("X-Cobre-Audio" to "android", "Authorization" to "Bearer $token", "Cache-Control" to "no-store")
    }

    private fun desktopRequestHeaders(uri: android.net.Uri): Map<String, String> {
        val origin = "${uri.scheme}://${uri.encodedAuthority}"
        return desktopAuthorization?.takeIf { it.first == origin }?.second.orEmpty()
    }

    companion object {
        private val phoneRecoveryDelays = listOf(500L, 1_500L, 3_000L, 5_000L, 8_000L, 13_000L, 18_000L, 24_000L, 30_000L)
        private val _playbackNotice = MutableStateFlow<TvPlaybackNotice?>(null)
        internal val playbackNotice = _playbackNotice.asStateFlow()
        internal fun retryPlayback(): Boolean = activeService?.retryFailedTrack() == true
        private val _vinylTurn = MutableStateFlow(false)
        internal val vinylTurn = _vinylTurn.asStateFlow()
        internal fun restoreVinylTurn() = activeService?.restoreVinylTurn()
        private const val GRANT_REFRESH_INTERVAL_MS = 5 * 60 * 1000L
        private const val RESUME_SAVE_INTERVAL_MS = 10_000L
        internal const val RESUME_PREFS = "cobre-tv-resume"
        internal const val RESUME_KEY = "state"
        @Volatile private var activeService: CobrePlaybackService? = null
        @Volatile private var playbackCopies: TvPlaybackCopies? = null

        internal fun updatePlaybackCopies(copies: TvPlaybackCopies?) {
            playbackCopies = copies
        }

        fun startSleepTimer(minutes: Int) {
            activeService?.startSleepTimer(minutes)
        }

        /** Tempo restante do timer de sono (0 = desligado). */
        fun sleepRemainingMs(): Long {
            val deadline = activeService?.sleepDeadlineMs ?: return 0L
            return if (deadline <= 0L) 0L else (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        }

        /** Update the stream header after Cobre ID grants or renews a Desktop token. */
        fun updateAuthorization(token: String) {
            activeService?.setAuthorization(token)
        }

        /** Rebuilds the PCM sink and resumes the current queue when the user explicitly applies DSP. */
        internal fun applyAudioProcessing(config: TvAudioDspConfig) {
            activeService?.rebuildPlayerWithProcessing(config)
        }

        fun recentMeasurement(): TvStreamMeasurement? = activeService?.streamMetrics?.recent()

        internal fun openedAudio(): SinkSignal? = activeService?.signal?.output

        internal fun audioInput(mediaItem: androidx.media3.common.MediaItem?): SignalFormat? =
            activeService?.signal?.forItem(mediaItem?.mediaId)

        internal fun streamAudio(mediaItem: androidx.media3.common.MediaItem?): StreamAudioSignal? =
            activeService?.streamMetrics?.signalFor(mediaItem?.localConfiguration?.uri)
    }
}
