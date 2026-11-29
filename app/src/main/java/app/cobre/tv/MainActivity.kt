package app.cobre.tv

import android.os.Bundle
import android.os.SystemClock
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.itemsIndexed as lazyItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.produceState
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import androidx.tv.material3.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@UnstableApi
class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null

    @OptIn(ExperimentalTvMaterial3Api::class)
    @UnstableApi
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val future = MediaController.Builder(
            this,
            SessionToken(this, ComponentName(this, CobrePlaybackService::class.java)),
        ).buildAsync()
        controllerFuture = future
        future.addListener({
            if (isFinishing || isDestroyed) {
                MediaController.releaseFuture(future)
                return@addListener
            }
            runCatching { future.get() }.onSuccess { controller ->
                setContent {
                    CobreTvApp(controller)
                }
            }.onFailure {
                setContent {
                    CobreTvTheme(dark = true, accent = Color(DEFAULT_ACCENT)) {
                        Box(Modifier.fillMaxSize().background(Bg).padding(48.dp), contentAlignment = Alignment.Center) {
                            Text("Não foi possível iniciar o player Cobre TV.", color = Color(0xFFE58B78), style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                }
            }
        }, Executor { command -> runOnUiThread(command) })
    }

    override fun onDestroy() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        super.onDestroy()
    }
}

@Composable
private fun CobreTvTheme(dark: Boolean, accent: Color, content: @Composable () -> Unit) {
    val background = if (dark) Color(0xFF0C0B0A) else Color(0xFFF4F1EC)
    val surface = if (dark) Color(0xFF171513) else Color(0xFFFFFFFF)
    val surfaceHigh = if (dark) Color(0xFF24211F) else Color(0xFFE9E3DB)
    val hairline = if (dark) Color(0xFF2A2623) else Color(0xFFDDD5CB)
    val text = if (dark) Color(0xFFF3EEE8) else Color(0xFF211D19)
    val muted = if (dark) Color(0xFFA39A92) else Color(0xFF746B62)
    val argb = accent.toArgb()
    val whiteMix = if (dark) 0f else .22f
    val highlight = Color(android.graphics.Color.rgb(
        (android.graphics.Color.red(argb) * (1f - whiteMix) + 255f * whiteMix).toInt(),
        (android.graphics.Color.green(argb) * (1f - whiteMix) + 255f * whiteMix).toInt(),
        (android.graphics.Color.blue(argb) * (1f - whiteMix) + 255f * whiteMix).toInt(),
    ))
    SideEffect {
        Copper = accent; Copper2 = highlight; Bg = background; Panel = surface; PanelHi = surfaceHigh; Hairline = hairline; Muted = muted; TextPrimary = text
    }
    androidx.compose.material3.MaterialTheme(
        colorScheme = (if (dark) androidx.compose.material3.darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = highlight,
            onSecondary = if (dark) Color.White else Color(0xFF211D19),
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            surfaceVariant = if (dark) Color(0xFF302923) else Color(0xFFE9E3DB),
            onSurfaceVariant = muted,
        ) else androidx.compose.material3.lightColorScheme(
            primary = accent, onPrimary = Color.White, secondary = highlight, onSecondary = Color(0xFF211D19),
            background = background, onBackground = text, surface = surface, onSurface = text,
            surfaceVariant = Color(0xFFE9E3DB), onSurfaceVariant = muted,
        )),
    ) {
        MaterialTheme(
            colorScheme = (if (dark) darkColorScheme(
                primary = accent,
                onPrimary = Color.White,
                primaryContainer = if (dark) accent.copy(alpha = .28f) else accent.copy(alpha = .16f),
                onPrimaryContainer = text,
                secondary = highlight,
                onSecondary = if (dark) Color.White else text,
                secondaryContainer = if (dark) accent.copy(alpha = .18f) else accent.copy(alpha = .12f),
                onSecondaryContainer = text,
                background = background,
                onBackground = text,
                surface = surface,
                onSurface = text,
                surfaceVariant = if (dark) Color(0xFF302923) else Color(0xFFE9E3DB),
                onSurfaceVariant = muted,
                border = if (dark) Color(0xFF50443A) else Color(0xFFD5CCC1),
                borderVariant = if (dark) Color(0xFF38312C) else Color(0xFFE3DBD1),
            ) else lightColorScheme(
                primary = accent, onPrimary = Color.White,
                primaryContainer = accent.copy(alpha = .16f), onPrimaryContainer = text,
                secondary = highlight, onSecondary = text,
                secondaryContainer = accent.copy(alpha = .12f), onSecondaryContainer = text,
                background = background, onBackground = text,
                surface = surface, onSurface = text,
                surfaceVariant = Color(0xFFE9E3DB), onSurfaceVariant = muted,
                border = Color(0xFFD5CCC1), borderVariant = Color(0xFFE3DBD1),
            )),
            content = content,
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@UnstableApi
@Composable
fun CobreTvApp(player: Player) {
    val context = LocalContext.current
    val appearance = remember { context.getSharedPreferences("cobre-tv-appearance", android.content.Context.MODE_PRIVATE) }
    var lightTheme by remember { mutableStateOf(appearance.getBoolean("light", false)) }
    var albumAccent by remember { mutableStateOf(Color(DEFAULT_ACCENT)) }
    CobreTvTheme(dark = !lightTheme, accent = albumAccent) {
        CobreTvContent(player, isLight = lightTheme, onToggleTheme = {
            lightTheme = !lightTheme
            appearance.edit().putBoolean("light", lightTheme).apply()
        }, onAlbumAccent = { albumAccent = it })
    }
}

@Composable
@UnstableApi
private fun CobreTvContent(player: Player, isLight: Boolean, onToggleTheme: () -> Unit, onAlbumAccent: (Color) -> Unit) {
    val context = LocalContext.current
    val idRepository = remember { TvIdRepository(context) }
    val desktopRepository = remember(context) { DesktopLibraryRepository(context) }
    val desktopDiscovery = remember(context) { DesktopDiscovery(context) }
    val scope = rememberCoroutineScope()
    val favoritesPrefs = remember(context) { context.getSharedPreferences("cobre-tv-favorites", android.content.Context.MODE_PRIVATE) }
    val listeningHistory = remember(context) { TvListeningHistory(context) }

    var serverAddress by remember { mutableStateOf(idRepository.serverUrl) }
    var desktopAddress by remember { mutableStateOf(idRepository.desktopOrigin) }
    var tailscaleHost by remember { mutableStateOf("") }
    var accountEmail by remember { mutableStateOf(idRepository.savedEmail) }
    var sessionReady by remember { mutableStateOf(false) }
    var desktopHosts by remember { mutableStateOf(emptyList<TvDesktopHost>()) }
    var nearbyDesktops by remember { mutableStateOf(emptyList<NearbyDesktop>()) }
    var albums by remember { mutableStateOf(emptyList<DesktopAlbum>()) }
    var favoriteAlbumIds by remember { mutableStateOf(favoritesPrefs.getStringSet("albums", emptySet())?.toSet().orEmpty()) }
    var activeGrantToken by remember { mutableStateOf(idRepository.desktopGrantToken.orEmpty()) }
    var connectionMessage by remember { mutableStateOf("Conecte o Cobre ID e escolha um computador.") }
    var connectionError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showConnectionsDialog by remember { mutableStateOf(false) }
    var settingsCategory by remember { mutableStateOf("Conta") }
    var lookupLyrics by remember {
        mutableStateOf(context.getSharedPreferences("cobre-tv-settings", android.content.Context.MODE_PRIVATE).getBoolean("lyrics-online", true))
    }
    var shuffleEnabled by remember { mutableStateOf(player.shuffleModeEnabled) }
    var repeatMode by remember { mutableIntStateOf(player.repeatMode) }
    var showAdvancedConnection by remember { mutableStateOf(false) }
    var pairingChallenge by remember { mutableStateOf<TvPairingChallenge?>(null) }
    var pairingJob by remember { mutableStateOf<Job?>(null) }
    var selectedAlbum by remember { mutableStateOf<DesktopAlbum?>(null) }
    var viewingAlbum by remember { mutableStateOf<DesktopAlbum?>(null) }
    var viewingArtist by remember { mutableStateOf<String?>(null) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showAudioChecker by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var ambientEnabled by remember { mutableStateOf(context.getSharedPreferences("cobre-tv-settings", android.content.Context.MODE_PRIVATE).getBoolean("ambient-enabled", true)) }
    var ambientDelayMinutes by remember { mutableIntStateOf(context.getSharedPreferences("cobre-tv-settings", android.content.Context.MODE_PRIVATE).getInt("ambient-delay-minutes", 5)) }
    var showAmbient by remember { mutableStateOf(false) }
    var lastInteractionAtMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyrics by remember { mutableStateOf<TvLyrics?>(null) }
    var playerPositionMs by remember { mutableLongStateOf(0L) }
    var playerDurationMs by remember { mutableLongStateOf(0L) }
    var streamMeasurement by remember { mutableStateOf<TvStreamMeasurement?>(null) }
    var listeningHistoryRevision by remember { mutableIntStateOf(TvListeningHistory.revision) }
    var replayYear by remember { mutableIntStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)) }
    var artistInfo by remember { mutableStateOf<ArtistInfo?>(null) }
    var artistInfoLoading by remember { mutableStateOf(false) }
    var section by remember { mutableStateOf(TvSection.Albums) }
    var trackIndex by remember { mutableIntStateOf(player.currentMediaItemIndex) }
    var lastOpenedAlbumId by remember { mutableStateOf<String?>(null) }
    var lastOpenedArtist by remember { mutableStateOf<String?>(null) }
    val albumGridState = rememberLazyGridState()
    val artistGridState = rememberLazyGridState()

    LaunchedEffect(viewingArtist, viewingAlbum?.artist) {
        val artist = viewingArtist ?: viewingAlbum?.artist
        artistInfo = null
        artistInfoLoading = !artist.isNullOrBlank()
        if (!artist.isNullOrBlank()) artistInfo = ArtistInfoRepository.lookup(artist)
        artistInfoLoading = false
    }
    BackHandler(enabled = showAmbient || showQueue || showNowPlaying || viewingArtist != null || viewingAlbum != null) {
        when {
            showAmbient -> showAmbient = false
            showQueue -> showQueue = false
            showNowPlaying -> showNowPlaying = false
            viewingArtist != null -> viewingArtist = null
            else -> viewingAlbum = null
        }
    }
    var nowPlaying by remember { mutableStateOf(player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty()) }
    var playing by remember { mutableStateOf(player.isPlaying) }
    var queueRevision by remember { mutableIntStateOf(0) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                nowPlaying = mediaItem?.mediaMetadata?.title?.toString().orEmpty()
                trackIndex = player.currentMediaItemIndex
            }
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) { queueRevision++ }
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) { shuffleEnabled = shuffleModeEnabled }
            override fun onRepeatModeChanged(newRepeatMode: Int) { repeatMode = newRepeatMode }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    fun playAlbum(album: DesktopAlbum, startIndex: Int = 0) {
        if (activeGrantToken.isBlank()) {
            connectionMessage = "Conecte e autorize o computador antes de reproduzir."
            connectionError = true
            return
        }
        scope.launch {
            busy = true
            try {
                idRepository.restoreSession()
                val grant = idRepository.refreshDesktopGrant()
                activeGrantToken = grant.token
                CobrePlaybackService.updateAuthorization(grant.token)
                val items = album.tracks.map { track ->
                    MediaItem.Builder()
                        .setUri(desktopRepository.streamUri(desktopAddress, track.id))
                        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album).build())
                        .build()
                }
                val firstIndex = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                player.setMediaItems(items, firstIndex, 0L)
                trackIndex = firstIndex
                player.prepare()
                player.play()
                selectedAlbum = album
                playing = true
                showNowPlaying = true
                connectionMessage = "Reproduzindo diretamente do Cobre Desktop."
                connectionError = false
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                connectionMessage = error.message ?: "Não foi possível iniciar a reprodução."
                connectionError = true
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (idRepository.isConnected && serverAddress.isNotBlank()) {
            busy = true
            try {
                runCatching { idRepository.restoreSession() }
                    .onSuccess { session ->
                        accountEmail = session.email
                        connectionMessage = "Cobre ID conectado · ${session.email}"
                        connectionError = false
                        if (idRepository.desktopGrantId != null && desktopAddress.isNotBlank()) {
                            runCatching {
                                val grant = idRepository.refreshDesktopGrant()
                                activeGrantToken = grant.token
                                val catalog = desktopRepository.load(desktopAddress, grant.token)
                                albums = catalog
                                connectionMessage = "Computador conectado · ${catalog.sumOf { it.tracks.size }} faixas em ${catalog.size} álbuns."
                            }.onFailure { error ->
                                activeGrantToken = ""
                                connectionMessage = error.message ?: "Não foi possível restaurar o acesso ao computador."
                                connectionError = true
                            }
                        }
                    }
                    .onFailure { error -> connectionMessage = error.message ?: "Sessão do Cobre ID expirada."; connectionError = true }
            } finally {
                busy = false
                sessionReady = true
            }
        } else {
            sessionReady = true
        }
    }

    LaunchedEffect(accountEmail, sessionReady) {
        if (accountEmail.isBlank() || !sessionReady) return@LaunchedEffect
        while (isActive) {
            runCatching {
                val metadata = player.currentMediaItem?.mediaMetadata
                idRepository.sendPresence(
                    measurement = CobrePlaybackService.recentMeasurement(),
                    title = metadata?.title?.toString().orEmpty(),
                    artist = metadata?.artist?.toString().orEmpty(),
                    album = metadata?.albumTitle?.toString().orEmpty(),
                    playing = player.isPlaying,
                    positionSeconds = (player.currentPosition.coerceAtLeast(0L) / 1_000L),
                    durationSeconds = player.duration.takeIf { it > 0L }?.div(1_000L) ?: 0L,
                )
            }
            delay(20_000L)
        }
    }

    LaunchedEffect(showConnectionsDialog, accountEmail) {
        if (showConnectionsDialog && accountEmail.isNotBlank()) {
            runCatching { idRepository.desktops() }
                .onSuccess { desktopHosts = it }
                .onFailure { error -> connectionMessage = error.message ?: "Não foi possível localizar seus computadores."; connectionError = true }
        }
    }

    DisposableEffect(showConnectionsDialog, accountEmail, desktopDiscovery) {
        if (showConnectionsDialog && accountEmail.isNotBlank()) {
            desktopDiscovery.start(
                onChanged = { nearbyDesktops = it },
                onError = { connectionMessage = it; connectionError = true },
            )
        }
        onDispose {
            desktopDiscovery.stop()
            nearbyDesktops = emptyList()
        }
    }

    fun connectDesktop(hostId: String, hostName: String, origin: String) {
        scope.launch {
            busy = true
            try {
                idRepository.saveDesktopOrigin(origin)
                desktopAddress = idRepository.desktopOrigin
                val (requestId, expiresIn) = idRepository.requestDesktopAccess(hostId)
                showConnectionsDialog = false
                connectionMessage = "Pedido enviado a $hostName. Aprove no Cobre Desktop."
                connectionError = false
                val deadline = System.currentTimeMillis() + expiresIn * 1000L
                var grant: TvDesktopGrant? = null
                while (System.currentTimeMillis() < deadline && grant == null) {
                    delay(2500L)
                    grant = idRepository.pollDesktopAccess(hostId, requestId)
                }
                val approved = grant ?: throw IllegalStateException("O pedido expirou. Tente conectar novamente.")
                activeGrantToken = approved.token
                CobrePlaybackService.updateAuthorization(approved.token)
                connectionMessage = "Acesso aprovado. Carregando biblioteca do computador…"
                val catalog = desktopRepository.load(desktopAddress, approved.token)
                albums = catalog
                connectionMessage = "Computador conectado · ${catalog.sumOf { it.tracks.size }} faixas em ${catalog.size} álbuns."
                connectionError = false
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) { connectionMessage = error.message ?: "Não foi possível conectar ao computador."; connectionError = true }
            finally { busy = false }
        }
    }

    val currentTitle = player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty().ifBlank { nowPlaying }
    val currentArtist = player.currentMediaItem?.mediaMetadata?.artist?.toString().orEmpty()
        .ifBlank { selectedAlbum?.artist.orEmpty() }
    val currentAlbumTitle = player.currentMediaItem?.mediaMetadata?.albumTitle?.toString().orEmpty()
        .ifBlank { selectedAlbum?.title.orEmpty() }
    val currentTrack = selectedAlbum?.tracks?.getOrNull(trackIndex)
    LaunchedEffect(currentTrack?.id, desktopAddress, activeGrantToken) {
        val track = currentTrack
        if (track == null || activeGrantToken.isBlank()) onAlbumAccent(Color(DEFAULT_ACCENT))
        else {
            val art = desktopRepository.loadCover(desktopAddress, track.id, activeGrantToken)
            onAlbumAccent(art?.let(::albumAccentColor) ?: Color(DEFAULT_ACCENT))
        }
    }
    LaunchedEffect(showNowPlaying, lookupLyrics, currentTitle, currentArtist, currentAlbumTitle, trackIndex) {
        lyrics = null
        if (showNowPlaying && lookupLyrics && currentTitle.isNotBlank() && currentArtist.isNotBlank()) {
            lyricsLoading = true
            lyrics = TvLyricsRepository.load(currentArtist, currentTitle, currentAlbumTitle, currentTrack?.durationSeconds ?: 0L)
            lyricsLoading = false
        } else lyricsLoading = false
    }
    LaunchedEffect(player) {
        while (isActive) {
            playerPositionMs = player.currentPosition.coerceAtLeast(0L)
            playerDurationMs = player.duration.takeIf { it > 0 } ?: 0L
            streamMeasurement = CobrePlaybackService.recentMeasurement()
            listeningHistoryRevision = TvListeningHistory.revision
            delay(500L)
        }
    }
    LaunchedEffect(ambientEnabled, ambientDelayMinutes, playing, busy) {
        while (isActive) {
            delay(1_000L)
            if (ambientEnabled && playing && !busy && !showConnectionsDialog && !showAudioChecker && !showQueue && pairingChallenge == null &&
                SystemClock.elapsedRealtime() - lastInteractionAtMs >= ambientDelayMinutes * 60_000L) {
                showAmbient = true
            }
        }
    }
    val playerCover by produceState<android.graphics.Bitmap?>(null, currentTrack?.id, desktopAddress, activeGrantToken) {
        val track = currentTrack
        value = if (track == null || activeGrantToken.isBlank()) null else desktopRepository.loadCover(desktopAddress, track.id, activeGrantToken)
    }
    val hasQueue = player.mediaItemCount > 0
    val queueItems = remember(queueRevision, trackIndex) {
        (0 until player.mediaItemCount).map { index ->
            val metadata = player.getMediaItemAt(index).mediaMetadata
            TvQueueEntry(
                title = metadata.title?.toString().orEmpty().ifBlank { "Faixa ${index + 1}" },
                artist = metadata.artist?.toString().orEmpty(),
                album = metadata.albumTitle?.toString().orEmpty(),
                isCurrent = index == player.currentMediaItemIndex,
            )
        }
    }
    val nextIndex = player.nextMediaItemIndex
    val nextTitle = if (hasQueue && nextIndex >= 0) selectedAlbum?.tracks?.getOrNull(nextIndex)?.title else null
    val remainingTracks = if (hasQueue && !shuffleEnabled) (player.mediaItemCount - trackIndex - 1).coerceAtLeast(0) else null
    val artistEntries = remember(albums) { buildArtistEntries(albums) }
    val favoriteAlbums = remember(albums, favoriteAlbumIds) { albums.filter { it.id in favoriteAlbumIds } }
    val todayEpochDay by produceState(initialValue = currentLocalEpochDay()) {
        while (isActive) {
            delay(60_000L)
            value = currentLocalEpochDay()
        }
    }
    val dailyAlbum = remember(albums, todayEpochDay) { albumOfTheDay(albums, todayEpochDay) }
    val openAlbum = viewingAlbum
    val openArtist = viewingArtist
    val statusMessage = when {
        busy -> "Carregando…"
        connectionError -> connectionMessage
        else -> null
    }

    fun setShuffle(enabled: Boolean) {
        shuffleEnabled = enabled
        player.shuffleModeEnabled = enabled
    }
    fun toggleFavorite(album: DesktopAlbum) {
        val next = favoriteAlbumIds.toMutableSet().apply { if (!add(album.id)) remove(album.id) }
        favoriteAlbumIds = next
        favoritesPrefs.edit().putStringSet("albums", next).apply()
    }
    fun cycleRepeat() {
        repeatMode = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = repeatMode
    }
    fun togglePlayPause() { if (player.isPlaying) player.pause() else player.play() }
    fun seekBy(deltaMs: Long) {
        val limit = if (playerDurationMs > 0) playerDurationMs else Long.MAX_VALUE
        player.seekTo((player.currentPosition + deltaMs).coerceIn(0L, limit))
        playerPositionMs = player.currentPosition.coerceAtLeast(0L)
    }
    fun refreshLibrary() {
        scope.launch {
            busy = true
            runCatching { idRepository.restoreSession(); idRepository.refreshDesktopGrant() }
                .onSuccess { grant ->
                    activeGrantToken = grant.token
                    CobrePlaybackService.updateAuthorization(grant.token)
                    runCatching { desktopRepository.load(desktopAddress, grant.token) }
                        .onSuccess { albums = it; connectionMessage = "Biblioteca atualizada."; connectionError = false }
                        .onFailure { error -> connectionMessage = error.message ?: "Falha ao atualizar a biblioteca."; connectionError = true }
                }.onFailure { error -> connectionMessage = error.message ?: "Autorização do computador expirada."; connectionError = true }
            busy = false
        }
    }
    fun playShuffled() {
        val sample = pickShuffleSample(albums.flatMap { it.tracks })
        if (sample.isEmpty()) return
        setShuffle(true)
        playAlbum(DesktopAlbum("cobre-shuffle-all", "Biblioteca", "Aleatório", sample))
    }

    Box(
        Modifier.fillMaxSize().background(Bg).onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) false
            else {
                lastInteractionAtMs = SystemClock.elapsedRealtime()
                if (showAmbient) {
                    showAmbient = false
                    true
                } else if (player.mediaItemCount == 0) false else when (event.key) {
                Key.MediaPlayPause -> { togglePlayPause(); true }
                Key.MediaNext -> { player.seekToNextMediaItem(); true }
                Key.MediaPrevious -> { player.seekToPreviousMediaItem(); true }
                else -> false
            }
            }
        },
    ) {
        if (showQueue && hasQueue) {
            TvQueueScreen(
                items = queueItems,
                onBack = { showQueue = false },
                onPlay = { index -> player.seekTo(index, 0L); player.play(); showQueue = false; showNowPlaying = true },
                onMove = { from, to -> player.moveMediaItem(from, to); queueRevision++ },
                onRemove = { index -> player.removeMediaItem(index); queueRevision++ },
            )
        } else if (showNowPlaying && hasQueue) {
            TvNowPlayingScreen(
                title = currentTitle,
                artist = currentArtist,
                album = currentAlbumTitle,
                year = currentTrack?.year?.takeIf { it > 0 },
                quality = currentTrack?.qualityLabel.orEmpty(),
                cover = playerCover,
                playing = playing,
                nextTitle = nextTitle,
                remainingTracks = remainingTracks,
                shuffle = shuffleEnabled,
                repeatMode = repeatMode,
                positionMs = { playerPositionMs },
                durationMs = { playerDurationMs },
                lyrics = lyrics,
                lyricsLoading = lyricsLoading,
                lyricsEnabled = lookupLyrics,
                onAudioCheck = { showAudioChecker = true },
                onBack = { showNowPlaying = false },
                onQueue = { showQueue = true },
                onArtist = { viewingArtist = currentArtist; showNowPlaying = false },
                onSeekBy = { delta -> seekBy(delta) },
                onToggleShuffle = { setShuffle(!shuffleEnabled) },
                onPrevious = { player.seekToPreviousMediaItem() },
                onPlayPause = { togglePlayPause() },
                onNext = { player.seekToNextMediaItem() },
                onCycleRepeat = { cycleRepeat() },
            )
        } else {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    TvSidebar(
                        section = section,
                        hasPlayer = hasQueue,
                        onSection = { target ->
                            section = target
                            viewingAlbum = null
                            viewingArtist = null
                            lastOpenedAlbumId = null
                            lastOpenedArtist = null
                        },
                        onNowPlaying = { showNowPlaying = true },
                        onSettings = { showConnectionsDialog = true },
                    )
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        when {
                            section == TvSection.Replay -> TvReplayScreen(
                                summary = remember(listeningHistoryRevision, replayYear) {
                                    buildTvReplay(listeningHistory.read(), replayYear)
                                },
                                year = replayYear,
                                onYearChange = { replayYear = it },
                            )
                            albums.isEmpty() -> TvEmptyLibrary(
                                message = connectionMessage,
                                isError = connectionError,
                                busy = busy,
                                ready = sessionReady,
                                onOpenConnections = { showConnectionsDialog = true },
                            )
                            openArtist != null -> TvArtistScreen(
                                artist = openArtist,
                                albums = artistEntries.firstOrNull { it.name.equals(openArtist.trim(), ignoreCase = true) }?.albums.orEmpty(),
                                info = artistInfo,
                                loading = artistInfoLoading,
                                origin = desktopAddress,
                                token = activeGrantToken,
                                repository = desktopRepository,
                                currentTrackId = currentTrack?.id,
                                onAlbum = { viewingAlbum = it; viewingArtist = null },
                                onTrack = { album, index -> viewingArtist = null; viewingAlbum = album; playAlbum(album, index) },
                            )
                            openAlbum != null -> TvAlbumDetailScreen(
                                album = openAlbum,
                                origin = desktopAddress,
                                token = activeGrantToken,
                                repository = desktopRepository,
                                currentTrackId = if (selectedAlbum?.id == openAlbum.id) currentTrack?.id else null,
                                busy = busy,
                                onPlayAll = { setShuffle(false); playAlbum(openAlbum) },
                                onShuffle = { setShuffle(true); playAlbum(openAlbum, kotlin.random.Random.nextInt(openAlbum.tracks.size)) },
                                onPlayTrack = { index -> playAlbum(openAlbum, index) },
                                onArtist = { viewingArtist = openAlbum.artist },
                                isFavorite = openAlbum.id in favoriteAlbumIds,
                                onToggleFavorite = { toggleFavorite(openAlbum) },
                            )
                            section == TvSection.Artists -> TvArtistsScreen(
                                artists = artistEntries,
                                origin = desktopAddress,
                                token = activeGrantToken,
                                repository = desktopRepository,
                                gridState = artistGridState,
                                restoreArtist = lastOpenedArtist,
                                onFocusRestored = { lastOpenedArtist = null },
                                onOpen = { entry -> lastOpenedArtist = entry.name; viewingArtist = entry.name },
                            )
                            section == TvSection.Favorites -> TvAlbumsScreen(
                                albums = favoriteAlbums,
                                origin = desktopAddress,
                                token = activeGrantToken,
                                repository = desktopRepository,
                                gridState = albumGridState,
                                restoreAlbumId = lastOpenedAlbumId,
                                onFocusRestored = { lastOpenedAlbumId = null },
                                busy = busy,
                                canRefresh = false,
                                statusMessage = null,
                                statusIsError = false,
                                onOpen = { lastOpenedAlbumId = it.id; viewingAlbum = it },
                                onShuffleAll = { playShuffled() },
                                onRefresh = {},
                                headerTitle = "Favoritos",
                                emptyMessage = "Marque a estrela de um álbum para guardá-lo aqui.",
                                showActions = false,
                            )
                            else -> TvAlbumsScreen(
                                albums = albums,
                                origin = desktopAddress,
                                token = activeGrantToken,
                                repository = desktopRepository,
                                gridState = albumGridState,
                                restoreAlbumId = lastOpenedAlbumId,
                                onFocusRestored = { lastOpenedAlbumId = null },
                                busy = busy,
                                canRefresh = activeGrantToken.isNotBlank(),
                                statusMessage = statusMessage,
                                statusIsError = connectionError,
                                onOpen = { lastOpenedAlbumId = it.id; viewingAlbum = it },
                                onShuffleAll = { playShuffled() },
                                onRefresh = { refreshLibrary() },
                                dailyAlbum = dailyAlbum,
                                onPlayDailyAlbum = { dailyAlbum?.let { setShuffle(false); playAlbum(it) } },
                            )
                        }
                    }
                }
                if (hasQueue) {
                    TvPlayerBar(
                        title = currentTitle,
                        artist = currentArtist,
                        cover = playerCover,
                        playing = playing,
                        shuffle = shuffleEnabled,
                        repeatMode = repeatMode,
                        positionMs = { playerPositionMs },
                        durationMs = { playerDurationMs },
                        onOpen = { showNowPlaying = true },
                        onToggleShuffle = { setShuffle(!shuffleEnabled) },
                        onPrevious = { player.seekToPreviousMediaItem() },
                        onPlayPause = { togglePlayPause() },
                        onNext = { player.seekToNextMediaItem() },
                        onCycleRepeat = { cycleRepeat() },
                    )
                }
            }
        }
        if (showAmbient) {
            TvAmbientScreen(title = currentTitle, artist = currentArtist, cover = playerCover)
        }
    }

    if (showConnectionsDialog) {
        Dialog(
            onDismissRequest = { showConnectionsDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            androidx.compose.material3.Surface(
                modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 1040.dp).heightIn(min = 500.dp, max = 850.dp),
                shape = RoundedCornerShape(28.dp),
                color = Panel,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.border),
                shadowElevation = 24.dp,
            ) {
                Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 26.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.mipmap.ic_launcher), "Cobre", Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("Configurações", color = TextPrimary, style = MaterialTheme.typography.headlineSmall)
                            Text("Conexão e aparência", color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = { showConnectionsDialog = false }) { Text("Fechar") }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Column(Modifier.width(205.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("EXPERIÊNCIA", color = Copper2, fontSize = 10.sp, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 10.dp, top = 4.dp, bottom = 2.dp))
                            listOf("Aparência", "Reprodução", "Letras").forEach { category -> TvSettingsNavItem(category, selected = settingsCategory == category) { settingsCategory = category } }
                            Text("CONEXÃO", color = Copper2, fontSize = 10.sp, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 2.dp))
                            listOf("Conta", "Computador", "Acesso remoto").forEach { category -> TvSettingsNavItem(category, selected = settingsCategory == category) { settingsCategory = category } }
                            Text("APLICATIVO", color = Copper2, fontSize = 10.sp, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 2.dp))
                            TvSettingsNavItem("Sobre e atualizações", selected = settingsCategory == "Sobre e atualizações") { settingsCategory = "Sobre e atualizações" }
                        }
                        Column(
                            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                        if (settingsCategory == "Aparência") {
                        ConnectionSection("", "Aparência") {
                            Text("Tema", color = Muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(onClick = onToggleTheme) { Text(if (isLight) "Usar tema escuro" else "Usar tema claro") }
                                Text("A cor de destaque acompanha o álbum tocando.", color = Muted, modifier = Modifier.align(Alignment.CenterVertically))
                            }
                        }
                        }

                        if (settingsCategory == "Reprodução") {
                            ConnectionSection("", "Controles de reprodução") {
                                Text("Os controles abaixo também ficam disponíveis na tela Tocando agora.", color = Muted)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(onClick = { shuffleEnabled = !shuffleEnabled; player.shuffleModeEnabled = shuffleEnabled }) {
                                        Text(if (shuffleEnabled) "Aleatório · ligado" else "Aleatório · desligado")
                                    }
                                    Button(onClick = {
                                        repeatMode = when (repeatMode) {
                                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                            else -> Player.REPEAT_MODE_OFF
                                        }
                                        player.repeatMode = repeatMode
                                    }) {
                                        Text("Repetição · " + when (repeatMode) {
                                            Player.REPEAT_MODE_ALL -> "fila"
                                            Player.REPEAT_MODE_ONE -> "faixa"
                                            else -> "desligada"
                                        })
                                    }
                                }
                            }
                            ConnectionSection("", "Modo ambiente") {
                                Text("Durante a reprodução, a capa se move lentamente para reduzir a imagem estática. Pressione qualquer botão para voltar.", color = Muted)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(onClick = {
                                        ambientEnabled = !ambientEnabled
                                        context.getSharedPreferences("cobre-tv-settings", android.content.Context.MODE_PRIVATE).edit().putBoolean("ambient-enabled", ambientEnabled).apply()
                                    }) { Text(if (ambientEnabled) "Modo ambiente · ligado" else "Modo ambiente · desligado") }
                                    Text("Ativar após:", color = Muted)
                                    listOf(2, 5, 10).forEach { minutes ->
                                        Button(onClick = {
                                            ambientDelayMinutes = minutes
                                            context.getSharedPreferences("cobre-tv-settings", android.content.Context.MODE_PRIVATE).edit().putInt("ambient-delay-minutes", minutes).apply()
                                        }) { Text(if (ambientDelayMinutes == minutes) "${minutes} min · atual" else "$minutes min") }
                                    }
                                }
                            }
                        }

                        if (settingsCategory == "Letras") {
                            ConnectionSection("", "Letras de músicas") {
                                Text("Quando você abre Letras, o Cobre procura uma versão sincronizada no LRCLIB. A consulta usa somente artista, faixa, álbum e duração — o áudio não é enviado.", color = Muted)
                                Button(onClick = {
                                    lookupLyrics = !lookupLyrics
                                    context.getSharedPreferences("cobre-tv-settings", android.content.Context.MODE_PRIVATE).edit().putBoolean("lyrics-online", lookupLyrics).apply()
                                    if (!lookupLyrics) lyrics = null
                                }) { Text(if (lookupLyrics) "Busca de letras · ligada" else "Busca de letras · desligada") }
                                Text("A letra sincronizada acompanha a faixa atual na tela de reprodução e no Modo cinema.", color = TextPrimary)
                            }
                        }

                        if (settingsCategory == "Conta") {
                        Text("A música vai direto do Desktop para esta TV. O Server coordena a conta e a autorização; não retransmite áudio.", color = Muted)

                        ConnectionSection("1", "Cobre Server") {
                            OutlinedTextField(value = serverAddress, onValueChange = { serverAddress = it }, label = { Text("Cobre Server · rede local ou Tailscale", color = Muted) }, placeholder = { Text("http://100.82.9.13", color = Muted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedLabelColor = Copper2, unfocusedLabelColor = Muted, focusedBorderColor = Copper2, unfocusedBorderColor = Muted.copy(alpha = .55f), cursorColor = Copper2))
                            Text("Informe só o IP ou nome do computador; a TV completa a porta do serviço.", color = Muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(onClick = {
                                    try {
                                        idRepository.saveServerUrl(serverAddress); serverAddress = idRepository.serverUrl
                                        scope.launch { runCatching { idRepository.checkServer() }.onSuccess { ok -> connectionMessage = if (ok) "Cobre Server conectado." else "O endereço não respondeu como Cobre Server."; connectionError = !ok }.onFailure { e -> connectionMessage = e.message ?: "Não foi possível alcançar o Server."; connectionError = true } }
                                    } catch (error: Exception) { connectionMessage = error.message ?: "Endereço inválido."; connectionError = true }
                                }, enabled = !busy) { Text("Salvar e testar") }
                                Button(onClick = {
                                    if (serverAddress.isBlank()) { connectionMessage = "Informe primeiro o endereço do Cobre Server."; connectionError = true }
                                    else scope.launch {
                                        busy = true
                                        try {
                                            idRepository.saveServerUrl(serverAddress); serverAddress = idRepository.serverUrl
                                            val challenge = idRepository.requestPairing()
                                            pairingChallenge = challenge
                                            showConnectionsDialog = false
                                            connectionMessage = "Leia o QR com Cobre Mobile ou digite o código em Conta Cobre no Desktop."
                                            pairingJob?.cancel()
                                            pairingJob = launch {
                                                try {
                                                    val session = idRepository.awaitApproval(challenge)
                                                    accountEmail = session.email; pairingChallenge = null
                                                    connectionMessage = "Cobre ID conectado · ${session.email}"; connectionError = false
                                                } catch (error: CancellationException) { throw error }
                                                catch (error: Exception) { pairingChallenge = null; connectionMessage = error.message ?: "Não foi possível vincular a TV."; connectionError = true }
                                                finally { busy = false }
                                            }
                                        } catch (error: Exception) { connectionMessage = error.message ?: "Não foi possível gerar o pareamento."; connectionError = true; busy = false }
                                    }
                                }, enabled = !busy && serverAddress.isNotBlank()) { Text(if (accountEmail.isBlank()) "Vincular por QR" else "Vincular outra conta") }
                            }
                            if (accountEmail.isNotBlank()) Text("Conta conectada · $accountEmail", color = Color(0xFFD3C8BC))
                        }
                        }

                        if (settingsCategory == "Computador") {
                        ConnectionSection("2", "Computador nesta rede") {
                            Text("A TV encontra o Desktop automaticamente. Escolha um e aprove o pedido no próprio Desktop.", color = Muted)
                            if (nearbyDesktops.isEmpty()) Text("Procurando computadores locais…", color = Muted)
                            nearbyDesktops.forEach { nearby -> Button(onClick = { connectDesktop(nearby.hostId, nearby.name, nearby.origin) }, enabled = !busy && accountEmail.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Conectar · ${nearby.name}") } }
                            desktopHosts.filter { host -> nearbyDesktops.none { it.hostId == host.id } }.forEach { host ->
                                Button(onClick = { connectDesktop(host.id, host.name, desktopAddress) }, enabled = host.online && !busy && accountEmail.isNotBlank() && desktopAddress.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                                    Text("${host.name}${if (host.online) " · Online" else " · Offline"}")
                                }
                            }
                        }
                        }

                        if (settingsCategory == "Acesso remoto") {
                        ConnectionSection("3", "Fora de casa · Tailscale") {
                            Text("Instale o Tailscale na TV e no computador e entre na mesma rede privada. Digite o IP 100.x ou nome MagicDNS do computador; não abra portas no roteador.", color = Muted)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(value = tailscaleHost, onValueChange = { tailscaleHost = it }, label = { Text("IP 100.x ou nome .ts.net", color = Muted) }, placeholder = { Text("meu-pc.tailnet.ts.net", color = Muted) }, singleLine = true, modifier = Modifier.weight(1f), colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedLabelColor = Copper2, unfocusedLabelColor = Muted, focusedBorderColor = Copper2, unfocusedBorderColor = Muted.copy(alpha = .55f), cursorColor = Copper2))
                                Button(onClick = {
                                    try {
                                        val (server, desktop) = TvNetworkEndpoint.tailscaleOrigins(tailscaleHost)
                                        idRepository.saveServerUrl(server); idRepository.saveDesktopOrigin(desktop)
                                        serverAddress = idRepository.serverUrl; desktopAddress = idRepository.desktopOrigin
                                        scope.launch {
                                            runCatching { idRepository.checkServer() }.onSuccess { ok ->
                                                if (!ok) {
                                                    connectionMessage = "Endereços Tailscale salvos, mas o Server não respondeu. Confira se o Cobre Server está ativo nesse computador."
                                                    connectionError = true
                                                } else if (accountEmail.isNotBlank() && idRepository.desktopGrantId != null) {
                                                    runCatching {
                                                        idRepository.restoreSession()
                                                        val grant = idRepository.refreshDesktopGrant()
                                                        activeGrantToken = grant.token
                                                        CobrePlaybackService.updateAuthorization(grant.token)
                                                        desktopRepository.load(desktopAddress, grant.token)
                                                    }.onSuccess { catalog ->
                                                        albums = catalog
                                                        connectionMessage = "Tailscale conectado · ${catalog.sumOf { it.tracks.size }} faixas em ${catalog.size} álbuns."
                                                        connectionError = false
                                                    }.onFailure { e -> connectionMessage = e.message ?: "Server alcançado, mas não foi possível carregar a biblioteca pelo Tailscale."; connectionError = true }
                                                } else {
                                                    connectionMessage = "Cobre Server alcançado pelo Tailscale. Agora vincule o Cobre ID por QR."
                                                    connectionError = false
                                                }
                                            }.onFailure { e -> connectionMessage = e.message ?: "Não foi possível alcançar o Server pelo Tailscale."; connectionError = true }
                                        }
                                    } catch (error: Exception) { connectionMessage = error.message ?: "Endereço Tailscale inválido."; connectionError = true }
                                }, enabled = !busy) { Text("Usar Tailscale") }
                            }
                        }

                        TvAction(if (showAdvancedConnection) "Ocultar endereços avançados" else "Opções avançadas · servidores separados", onClick = { showAdvancedConnection = !showAdvancedConnection })
                        if (showAdvancedConnection) ConnectionSection("A", "Endereços separados") {
                            OutlinedTextField(value = desktopAddress, onValueChange = { desktopAddress = it }, label = { Text("Endereço do Desktop") }, placeholder = { Text("http://100.82.9.13") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Text("A porta 8787 é adicionada automaticamente quando você informar só o IP.", color = Muted)
                            Button(onClick = {
                                try { idRepository.saveDesktopOrigin(desktopAddress); desktopAddress = idRepository.desktopOrigin; connectionMessage = "Endereço do Desktop salvo."; connectionError = false }
                                catch (error: Exception) { connectionMessage = error.message ?: "Endereço inválido."; connectionError = true }
                            }, enabled = !busy) { Text("Salvar Desktop") }
                        }
                        }

                        if (settingsCategory == "Sobre e atualizações") {
                            ConnectionSection("", "Cobre TV") {
                                Text("Versão instalada · ${BuildConfig.VERSION_NAME}", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                                Text("Cobre TV acompanha o Desktop na TV. As atualizações do APK precisam da confirmação de instalação do Android.", color = Muted)
                            }
                            ConnectionSection("", "Novidades desta versão") {
                                Text("Modo ambiente configurável com capa em movimento suave e Álbum do dia com opção para ouvir o disco inteiro em ordem.", color = TextPrimary)
                                Text("A biblioteca também oferece busca, ordenação, décadas e Favoritos. O modo ambiente pode ser desligado ou atrasado nas Configurações de reprodução.", color = Muted)
                                TvAction("Ver versões e baixar", onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/bruncosta077-boop/Cobre-TV/releases"))) } })
                            }
                        }
                        }
                    }
                }
            }
        }
    }

    if (showAudioChecker && showNowPlaying) {
        val (outputName, outputType, outputAvailable) = readTvAudioOutput(context)
        TvAudioChecker(
            report = TvAudioReport(
                outputName = outputName,
                outputType = outputType,
                outputAvailable = outputAvailable,
                stream = streamMeasurement,
                playing = playing,
                playbackState = player.playbackState,
                track = currentTrack,
            ),
            onDismiss = { showAudioChecker = false },
            onTestTone = {
                scope.launch {
                    val resumePlayback = player.isPlaying
                    if (resumePlayback) player.pause()
                    val tone = runCatching { android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 38) }.getOrNull()
                    if (tone != null) {
                        tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 650)
                        delay(750L)
                        tone.release()
                    }
                    if (resumePlayback) player.play()
                }
            },
        )
    }

    pairingChallenge?.let { challenge ->
        Dialog(
            onDismissRequest = { pairingJob?.cancel(); pairingJob = null; pairingChallenge = null; connectionMessage = "Pareamento cancelado." },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            androidx.compose.material3.Surface(
                modifier = Modifier.fillMaxWidth(0.82f).widthIn(max = 860.dp),
                shape = RoundedCornerShape(28.dp), color = Panel,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.border), shadowElevation = 24.dp,
            ) {
                Row(Modifier.padding(30.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    val payload = remember(challenge, serverAddress) { runCatching { TvPairingQr.create(serverAddress, challenge.userCode, challenge.expiresAt) }.getOrNull() }
                    TvPairingQrImage(payload, Modifier.size(260.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Vincular Cobre ID", color = TextPrimary, style = MaterialTheme.typography.headlineMedium)
                        Text("No Cobre Mobile, abra Conta Cobre → Ler QR e aponte a câmera para esta tela.", color = Muted, style = MaterialTheme.typography.bodyLarge)
                        Text("Sem o celular? Digite este código em Conta Cobre no Desktop.", color = Muted)
                        Text(challenge.userCode, color = Copper2, style = MaterialTheme.typography.displayMedium)
                        Text("Código único · expira em até ${challenge.expiresInSeconds / 60} min · não contém senha nem token", color = Muted, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { pairingJob?.cancel(); pairingJob = null; pairingChallenge = null; busy = false; connectionMessage = "Pareamento cancelado." }) { Text("Cancelar") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    TvButton(text, onClick, modifier, enabled = enabled)
}

@Composable
private fun TvSettingsNavItem(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(44.dp)
            .tvClickable(RoundedCornerShape(14.dp), focusedScale = 1.02f, ringWidth = 2.dp, onClick = onClick)
            .background(if (selected) PanelHi else Color.Transparent)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text, color = if (selected) TextPrimary else Muted, fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ConnectionSection(number: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    androidx.compose.material3.Surface(
        color = Panel, shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.border),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).background(Copper.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                    Text(number, color = Copper2, style = MaterialTheme.typography.titleSmall)
                }
                Text(title, color = TextPrimary, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}

@Composable
private fun TvPairingQrImage(payload: String?, modifier: Modifier = Modifier) {
    val bitmap = remember(payload) {
        payload?.let { value -> runCatching {
            val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(value, com.google.zxing.BarcodeFormat.QR_CODE, 480, 480)
            android.graphics.Bitmap.createBitmap(480, 480, android.graphics.Bitmap.Config.ARGB_8888).also { image ->
                for (y in 0 until 480) for (x in 0 until 480) image.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }.getOrNull() }
    }
    androidx.compose.material3.Surface(color = Color.White, shape = RoundedCornerShape(16.dp), modifier = modifier) {
        if (bitmap != null) Image(bitmap.asImageBitmap(), "QR temporário para vincular o Cobre TV", Modifier.fillMaxSize().padding(10.dp))
        else Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) { Text("Configure o Cobre Server para gerar o QR.", color = Bg) }
    }
}

private fun albumAccentColor(bitmap: android.graphics.Bitmap): Color {
    val hsv = FloatArray(3)
    var bestColor = DEFAULT_ACCENT.toInt()
    var bestScore = 0f
    val stepX = (bitmap.width / 20).coerceAtLeast(1)
    val stepY = (bitmap.height / 20).coerceAtLeast(1)
    for (y in stepY until bitmap.height step stepY) for (x in stepX until bitmap.width step stepX) {
        val pixel = bitmap.getPixel(x, y)
        android.graphics.Color.colorToHSV(pixel, hsv)
        val saturation = hsv[1]
        val value = hsv[2]
        if (saturation < .28f || value < .20f || value > .92f) continue
        val score = saturation * (1f - kotlin.math.abs(value - .58f))
        if (score > bestScore) { bestScore = score; bestColor = pixel }
    }
    return if (bestScore == 0f) Color(DEFAULT_ACCENT) else Color(bestColor).copy(alpha = 1f)
}
