package app.cobre.tv

import android.os.Bundle
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusGroup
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

private const val DEFAULT_ACCENT = 0xFFC9773FL
private var Copper by mutableStateOf(Color(DEFAULT_ACCENT))
private var Copper2 by mutableStateOf(Color(0xFFE6A06A))
private var Bg by mutableStateOf(Color(0xFF121110))
private var Panel by mutableStateOf(Color(0xFF201D1A))
private var Muted by mutableStateOf(Color(0xFFAAA199))
private var TextPrimary by mutableStateOf(Color(0xFFECE6DF))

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
    val background = if (dark) Color(0xFF121110) else Color(0xFFF4F1EC)
    val surface = if (dark) Color(0xFF201D1A) else Color(0xFFFFFFFF)
    val text = if (dark) Color(0xFFECE6DF) else Color(0xFF211D19)
    val muted = if (dark) Color(0xFFAAA199) else Color(0xFF746B62)
    val argb = accent.toArgb()
    val whiteMix = if (dark) 0f else .22f
    val highlight = Color(android.graphics.Color.rgb(
        (android.graphics.Color.red(argb) * (1f - whiteMix) + 255f * whiteMix).toInt(),
        (android.graphics.Color.green(argb) * (1f - whiteMix) + 255f * whiteMix).toInt(),
        (android.graphics.Color.blue(argb) * (1f - whiteMix) + 255f * whiteMix).toInt(),
    ))
    SideEffect {
        Copper = accent; Copper2 = highlight; Bg = background; Panel = surface; Muted = muted; TextPrimary = text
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
    val desktopRepository = remember { DesktopLibraryRepository() }
    val desktopDiscovery = remember(context) { DesktopDiscovery(context) }
    val scope = rememberCoroutineScope()

    var serverAddress by remember { mutableStateOf(idRepository.serverUrl) }
    var desktopAddress by remember { mutableStateOf(idRepository.desktopOrigin) }
    var tailscaleHost by remember { mutableStateOf("") }
    var accountEmail by remember { mutableStateOf(idRepository.savedEmail) }
    var sessionReady by remember { mutableStateOf(false) }
    var desktopHosts by remember { mutableStateOf(emptyList<TvDesktopHost>()) }
    var nearbyDesktops by remember { mutableStateOf(emptyList<NearbyDesktop>()) }
    var albums by remember { mutableStateOf(emptyList<DesktopAlbum>()) }
    var activeGrantToken by remember { mutableStateOf(idRepository.desktopGrantToken.orEmpty()) }
    var connectionMessage by remember { mutableStateOf("Conecte o Cobre ID e escolha um computador.") }
    var connectionError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showConnectionsDialog by remember { mutableStateOf(false) }
    var showAdvancedConnection by remember { mutableStateOf(false) }
    var pairingChallenge by remember { mutableStateOf<TvPairingChallenge?>(null) }
    var pairingJob by remember { mutableStateOf<Job?>(null) }
    var selectedAlbum by remember { mutableStateOf<DesktopAlbum?>(null) }
    var viewingAlbum by remember { mutableStateOf<DesktopAlbum?>(null) }
    var artistInfo by remember { mutableStateOf<ArtistInfo?>(null) }
    var artistInfoLoading by remember { mutableStateOf(false) }
    val miniPlayerFocus = remember { FocusRequester() }

    LaunchedEffect(viewingAlbum?.artist) {
        val artist = viewingAlbum?.artist
        artistInfo = null
        artistInfoLoading = !artist.isNullOrBlank()
        if (!artist.isNullOrBlank()) artistInfo = ArtistInfoRepository.lookup(artist)
        artistInfoLoading = false
    }
    BackHandler(enabled = viewingAlbum != null) { viewingAlbum = null }
    var nowPlaying by remember { mutableStateOf(player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty()) }
    var playing by remember { mutableStateOf(player.isPlaying) }

    LaunchedEffect(selectedAlbum?.id, desktopAddress, activeGrantToken) {
        val currentAlbum = selectedAlbum
        if (currentAlbum == null || activeGrantToken.isBlank()) onAlbumAccent(Color(DEFAULT_ACCENT))
        else {
            val art = desktopRepository.loadCover(desktopAddress, currentAlbum.coverTrackId, activeGrantToken)
            onAlbumAccent(art?.let(::albumAccentColor) ?: Color(DEFAULT_ACCENT))
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                nowPlaying = mediaItem?.mediaMetadata?.title?.toString().orEmpty()
            }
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
                player.setMediaItems(items, startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)), 0L)
                player.prepare()
                player.play()
                selectedAlbum = album
                playing = true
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
            runCatching { idRepository.sendPresence(CobrePlaybackService.recentMeasurement()) }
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
    val playerCover by produceState<android.graphics.Bitmap?>(null, selectedAlbum?.id, desktopAddress, activeGrantToken) {
        value = selectedAlbum?.takeIf { activeGrantToken.isNotBlank() }
            ?.let { desktopRepository.loadCover(desktopAddress, it.coverTrackId, activeGrantToken) }
    }
    val columnCount = (LocalContext.current.resources.displayMetrics.widthPixels /
        (LocalContext.current.resources.displayMetrics.density * 184f)).toInt().coerceIn(1, 10)

    Column(Modifier.fillMaxSize().background(Bg).padding(horizontal = 36.dp, vertical = 20.dp)) {
        Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.mipmap.ic_launcher), "Cobre", Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)))
            Text("Cobre", color = Copper2, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp).weight(1f))
            if (connectionError) Text(connectionMessage, color = Color(0xFFE58B78), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(2f))
            androidx.compose.material3.IconButton(onClick = { showConnectionsDialog = true }) {
                Text("⚙", color = Muted, style = MaterialTheme.typography.titleLarge)
            }
        }

        Spacer(Modifier.height(10.dp))
        androidx.tv.material3.Surface(
            onClick = { viewingAlbum = selectedAlbum },
            modifier = Modifier.fillMaxWidth().height(72.dp).focusRequester(miniPlayerFocus),
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(16.dp)),
            colors = ClickableSurfaceDefaults.colors(containerColor = Panel, focusedContainerColor = Copper.copy(alpha = .18f)),
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (playerCover != null) Image(playerCover!!.asImageBitmap(), "Capa da faixa atual", Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)))
                else Image(painterResource(R.mipmap.ic_launcher), "Cobre", Modifier.size(42.dp).clip(RoundedCornerShape(8.dp)))
                Column(Modifier.weight(1f)) {
                    Text(currentTitle.ifBlank { "Nada tocando" }, color = TextPrimary, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(currentArtist.ifBlank { "Escolha um álbum para começar" }, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                androidx.compose.material3.IconButton(onClick = { player.seekToPreviousMediaItem() }, enabled = player.mediaItemCount > 0) { Text("⏮", color = TextPrimary, fontSize = 22.sp) }
                androidx.compose.material3.IconButton(onClick = { if (player.isPlaying) player.pause() else player.play(); playing = player.isPlaying }, enabled = player.mediaItemCount > 0) { Text(if (playing) "Ⅱ" else "▶", color = Copper2, fontSize = 24.sp) }
                androidx.compose.material3.IconButton(onClick = { player.seekToNextMediaItem() }, enabled = player.mediaItemCount > 0) { Text("⏭", color = TextPrimary, fontSize = 22.sp) }
            }
        }

        Spacer(Modifier.height(14.dp))
        if (albums.isEmpty()) {
            Column(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.dp)).background(Panel).padding(28.dp), verticalArrangement = Arrangement.Center) {
                Text("Sua biblioteca aparece aqui", color = TextPrimary, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text("Abra ⚙ Configurações para conectar sua conta e computador.", color = Muted)
            }
        } else if (viewingAlbum == null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Text("Álbuns", color = TextPrimary, fontSize = 20.sp, modifier = Modifier.weight(1f))
                Text("${albums.size} álbuns", color = Muted, fontSize = 13.sp)
                androidx.compose.material3.TextButton(onClick = {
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
                }, enabled = !busy && activeGrantToken.isNotBlank()) { Text("Atualizar") }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(164.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f).focusGroup(),
            ) {
                itemsIndexed(albums, key = { _, album -> album.id }) { index, album ->
                    val tileFocus = if (index < columnCount) Modifier.focusProperties { up = miniPlayerFocus } else Modifier
                    AlbumTile(album, desktopAddress, activeGrantToken, desktopRepository, tileFocus) { viewingAlbum = album }
                }
            }
        } else {
            val album = viewingAlbum!!
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Column(Modifier.width(260.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.tv.material3.Surface(
                        onClick = { viewingAlbum = null },
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                        colors = ClickableSurfaceDefaults.colors(containerColor = Panel, focusedContainerColor = Copper.copy(alpha = .24f)),
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                    ) {
                        val cover by produceState<android.graphics.Bitmap?>(null, album.id, desktopAddress, activeGrantToken) {
                            value = desktopRepository.loadCover(desktopAddress, album.coverTrackId, activeGrantToken)
                        }
                        if (cover != null) Image(cover!!.asImageBitmap(), "Capa de ${album.title}", Modifier.fillMaxSize())
                        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("‹ Voltar", color = TextPrimary) }
                    }
                    Text(album.title, color = TextPrimary, fontSize = 24.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(album.artist, color = Muted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${album.tracks.size} faixas", color = Muted, fontSize = 13.sp)
                    Button(onClick = { playAlbum(album) }, enabled = !busy) { Text("▶  Tocar álbum") }
                }
                Column(Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${album.artist} · sobre a banda", color = Copper2, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("${album.tracks.size} faixas", color = Muted, fontSize = 12.sp)
                    }
                    ArtistInfoCard(artistInfo, artistInfoLoading, Modifier.fillMaxWidth())
                    val relatedAlbums = albums.filter { it.artist.equals(album.artist, ignoreCase = true) && it.id != album.id }
                    if (relatedAlbums.isNotEmpty()) {
                        Text("Mais de ${album.artist}", color = TextPrimary, fontSize = 14.sp)
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth().height(126.dp).focusGroup(),
                        ) {
                            lazyItems(relatedAlbums.take(12), key = { it.id }) { related ->
                                RelatedAlbumTile(related, desktopAddress, activeGrantToken, desktopRepository) { viewingAlbum = related }
                            }
                        }
                    }
                    Text("Faixas", color = TextPrimary, fontSize = 14.sp)
                    LazyColumn(Modifier.weight(1f).focusGroup().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    lazyItemsIndexed(album.tracks, key = { _, track -> track.id }) { index, track ->
                        androidx.tv.material3.Surface(
                            onClick = { playAlbum(album, index) },
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                            colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Copper.copy(alpha = .20f)),
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                        ) {
                            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("${index + 1}", color = Muted, fontSize = 13.sp, modifier = Modifier.width(28.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(track.title, color = TextPrimary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(formatTrackDuration(track.durationSeconds), color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                    }
                }
            }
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
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ConnectionSection("", "Aparência") {
                            Text("Tema", color = Muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(onClick = onToggleTheme) { Text(if (isLight) "Usar tema escuro" else "Usar tema claro") }
                                Text("A cor de destaque acompanha o álbum tocando.", color = Muted, modifier = Modifier.align(Alignment.CenterVertically))
                            }
                        }

                        Text("A música vai direto do Desktop para esta TV. O Server coordena a conta e a autorização; não retransmite áudio.", color = Muted)

                        ConnectionSection("1", "Cobre Server") {
                            OutlinedTextField(value = serverAddress, onValueChange = { serverAddress = it }, label = { Text("Cobre Server · rede local ou Tailscale") }, placeholder = { Text("http://100.82.9.13") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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

                        ConnectionSection("3", "Fora de casa · Tailscale") {
                            Text("Instale o Tailscale na TV e no computador e entre na mesma rede privada. Digite o IP 100.x ou nome MagicDNS do computador; não abra portas no roteador.", color = Muted)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(value = tailscaleHost, onValueChange = { tailscaleHost = it }, label = { Text("IP 100.x ou nome .ts.net") }, placeholder = { Text("meu-pc.tailnet.ts.net") }, singleLine = true, modifier = Modifier.weight(1f))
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

                        androidx.compose.material3.TextButton(onClick = { showAdvancedConnection = !showAdvancedConnection }) {
                            Text(if (showAdvancedConnection) "Ocultar endereços avançados" else "Opções avançadas · servidores separados")
                        }
                        if (showAdvancedConnection) ConnectionSection("A", "Endereços separados") {
                            OutlinedTextField(value = desktopAddress, onValueChange = { desktopAddress = it }, label = { Text("Endereço do Desktop") }, placeholder = { Text("http://100.82.9.13") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Text("A porta 8787 é adicionada automaticamente quando você informar só o IP.", color = Muted)
                            Button(onClick = {
                                try { idRepository.saveDesktopOrigin(desktopAddress); desktopAddress = idRepository.desktopOrigin; connectionMessage = "Endereço do Desktop salvo."; connectionError = false }
                                catch (error: Exception) { connectionMessage = error.message ?: "Endereço inválido."; connectionError = true }
                            }, enabled = !busy) { Text("Salvar Desktop") }
                        }
                    }
                }
            }
        }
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

private fun formatTrackDuration(seconds: Long): String =
    "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AlbumTile(album: DesktopAlbum, origin: String, grantToken: String, repository: DesktopLibraryRepository, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cover by produceState<android.graphics.Bitmap?>(null, album.id, origin, grantToken) {
        value = repository.loadCover(origin, album.coverTrackId, grantToken)
    }
    Column(modifier) {
        Surface(
            onClick = onClick,
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
            colors = ClickableSurfaceDefaults.colors(containerColor = Panel, focusedContainerColor = Copper.copy(alpha = .28f)),
            modifier = Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(10.dp)),
        ) {
            if (cover != null) Image(bitmap = cover!!.asImageBitmap(), contentDescription = "Capa de ${album.title}", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF251C16), Color(0xFF60402B), Color(0xFF29221D)))), contentAlignment = Alignment.Center) {
                Text(album.title.take(1).uppercase(), color = Copper2.copy(alpha = 0.8f), fontSize = 42.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(album.title, color = TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${album.artist} · ${album.tracks.size} faixas", color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ArtistInfoCard(info: ArtistInfo?, loading: Boolean, modifier: Modifier = Modifier) {
    androidx.tv.material3.Surface(
        modifier = modifier.height(104.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(containerColor = Panel, focusedContainerColor = Panel),
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.Center) {
            when {
                info != null -> {
                    Text(info.description ?: info.title, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(info.extract, color = Muted, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(3.dp))
                    Text("Fonte: Wikipedia · ${info.language.uppercase()}", color = Copper2, fontSize = 10.sp)
                }
                loading -> Text("Buscando informações da banda…", color = Muted, fontSize = 12.sp)
                else -> Text("Informações da banda indisponíveis agora. As faixas da biblioteca continuam disponíveis.", color = Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RelatedAlbumTile(album: DesktopAlbum, origin: String, grantToken: String, repository: DesktopLibraryRepository, onClick: () -> Unit) {
    val cover by produceState<android.graphics.Bitmap?>(null, album.id, origin, grantToken) {
        value = repository.loadCover(origin, album.coverTrackId, grantToken)
    }
    Column(Modifier.width(96.dp)) {
        Surface(
            onClick = onClick,
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(9.dp)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
            colors = ClickableSurfaceDefaults.colors(containerColor = Panel, focusedContainerColor = Copper.copy(alpha = .26f)),
            modifier = Modifier.size(88.dp),
        ) {
            if (cover != null) Image(cover!!.asImageBitmap(), "Capa de ${album.title}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize().background(Panel), contentAlignment = Alignment.Center) { Text(album.title.take(1), color = Copper2) }
        }
        Spacer(Modifier.height(4.dp))
        Text(album.title, color = TextPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.tracks.size.toString() + " faixas", color = Muted, fontSize = 10.sp, maxLines = 1)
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
