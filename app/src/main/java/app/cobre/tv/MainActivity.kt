package app.cobre.tv

import android.os.Bundle
import android.os.SystemClock
import android.content.ComponentName
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                    CobreTvApp(controller, window)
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

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        DesktopLibraryRepository.trimMemory(level)
    }

    override fun onDestroy() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        super.onDestroy()
    }
}

@Composable
private fun CobreTvTheme(
    dark: Boolean,
    accent: Color,
    fontScale: Float = 1.1f,
    fontFamilyKey: String = "system",
    textColorMode: String = "default",
    content: @Composable () -> Unit,
) {
    val background = if (dark) Color(0xFF0C0B0A) else Color(0xFFF4F1EC)
    val surface = if (dark) Color(0xFF171513) else Color(0xFFFFFFFF)
    val surfaceHigh = if (dark) Color(0xFF24211F) else Color(0xFFE9E3DB)
    val hairline = if (dark) Color(0xFF2A2623) else Color(0xFFDDD5CB)
    val text = when (textColorMode) {
        "contrast" -> if (dark) Color.White else Color(0xFF17130F)
        "copper" -> if (dark) Color(0xFFE6A06A) else Color(0xFF854315)
        else -> if (dark) Color(0xFFF3EEE8) else Color(0xFF211D19)
    }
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
    val density = LocalDensity.current
    val selectedFont = when (fontFamilyKey) {
        "serif" -> androidx.compose.ui.text.font.FontFamily.Serif
        "mono" -> androidx.compose.ui.text.font.FontFamily.Monospace
        else -> androidx.compose.ui.text.font.FontFamily.SansSerif
    }
    CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale * fontScale.coerceIn(1f, 1.2f))) {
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
            content = {
                androidx.tv.material3.ProvideTextStyle(androidx.compose.ui.text.TextStyle(fontFamily = selectedFont), content)
            },
        )
    }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@UnstableApi
@Composable
fun CobreTvApp(player: Player, window: Window) {
    val context = LocalContext.current
    val appearance = remember { context.getSharedPreferences("cobre-tv-appearance", android.content.Context.MODE_PRIVATE) }
    val settings = remember { context.getSharedPreferences("cobre-tv-settings", android.content.Context.MODE_PRIVATE) }
    var lightTheme by remember { mutableStateOf(appearance.getBoolean("light", false)) }
    var fontScale by remember { mutableFloatStateOf(settings.getFloat("font-scale", 1.1f).coerceIn(1f, 1.2f)) }
    var fontFamilyKey by remember { mutableStateOf(settings.getString("font-family", "system")?.takeIf { it in setOf("system", "serif", "mono") } ?: "system") }
    var textColorMode by remember { mutableStateOf(settings.getString("text-color", "default")?.takeIf { it in setOf("default", "contrast", "copper") } ?: "default") }
    var backgroundMode by remember { mutableStateOf(settings.getString("background-mode", "copper")?.takeIf { value -> TvBackgroundChoices.any { it.first == value } } ?: "copper") }
    var accentMode by remember { mutableStateOf(settings.getString("accent-mode", "album")?.takeIf { value -> TvAccentChoices.any { it.first == value } } ?: "album") }
    var albumAccent by remember { mutableStateOf(Color(DEFAULT_ACCENT)) }
    val interfaceAccent = tvReadableAccent(when (accentMode) {
        "album" -> albumAccent
        "blue" -> Color(0xFF5793B4)
        "olive" -> Color(0xFF929D61)
        else -> Color(DEFAULT_ACCENT)
    }, lightTheme)
    val lyricAccent = tvReadableAccent(if (accentMode == "album" || accentMode == "lyrics") albumAccent else interfaceAccent, lightTheme)
    CobreTvTheme(dark = !lightTheme, accent = interfaceAccent, fontScale = fontScale, fontFamilyKey = fontFamilyKey, textColorMode = textColorMode) {
        CompositionLocalProvider(LocalTvBackground provides backgroundMode, LocalTvLyricsAccent provides lyricAccent) {
        CobreTvContent(
            player,
            window,
            backgroundMode = backgroundMode,
            accentMode = accentMode,
            onBackground = { value -> backgroundMode = value; settings.edit().putString("background-mode", value).apply() },
            onAccent = { value -> accentMode = value; settings.edit().putString("accent-mode", value).apply() },
            isLight = lightTheme,
            albumAccent = albumAccent,
            fontScale = fontScale,
            fontFamilyKey = fontFamilyKey,
            textColorMode = textColorMode,
            onFontScale = { value -> fontScale = value; settings.edit().putFloat("font-scale", value).apply() },
            onFontFamily = { value -> fontFamilyKey = value; settings.edit().putString("font-family", value).apply() },
            onTextColor = { value -> textColorMode = value; settings.edit().putString("text-color", value).apply() },
            onToggleTheme = {
            lightTheme = !lightTheme
            appearance.edit().putBoolean("light", lightTheme).apply()
            },
            onAlbumAccent = { albumAccent = it },
        )
        }
    }
}

@Composable
@UnstableApi
private fun CobreTvContent(
    player: Player,
    window: Window,
    backgroundMode: String,
    accentMode: String,
    onBackground: (String) -> Unit,
    onAccent: (String) -> Unit,
    isLight: Boolean,
    albumAccent: Color,
    fontScale: Float,
    fontFamilyKey: String,
    textColorMode: String,
    onFontScale: (Float) -> Unit,
    onFontFamily: (String) -> Unit,
    onTextColor: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onAlbumAccent: (Color) -> Unit,
) {
    val context = LocalContext.current
    val updateState = rememberTvUpdateState()
    val idRepository = remember { TvIdRepository(context) }
    val desktopRepository = remember(context) { DesktopLibraryRepository(context) }
    val phoneLibrary = remember(context) { TvPhoneLibrary.get(context) }
    var phoneCatalog by remember(phoneLibrary) { mutableStateOf(phoneLibrary.currentCatalog()) }
    var phoneManuallySelected by remember { mutableStateOf(false) }
    var phoneSources by remember { mutableStateOf(emptyList<TvPhoneSource>()) }
    var checkingPhoneSources by remember { mutableStateOf(false) }
    var phoneSourceMessage by remember { mutableStateOf("") }
    val playbackNotice by CobrePlaybackService.playbackNotice.collectAsState()
    val networkStatus by CobrePlaybackService.networkStatus.collectAsState()
    val desktopDiscovery = remember(context) { DesktopDiscovery(context) }
    val scope = rememberCoroutineScope()
    val favoritesPrefs = remember(context) { context.getSharedPreferences("cobre-tv-favorites", android.content.Context.MODE_PRIVATE) }
    val settingsPrefs = remember(context) { context.getSharedPreferences("cobre-tv-settings", android.content.Context.MODE_PRIVATE) }
    val listeningHistory = remember(context) { TvListeningHistory(context) }
    var albumLayout by remember(settingsPrefs) { mutableStateOf(TvAlbumLayout.fromKey(settingsPrefs.getString("album-layout", null))) }
    fun setAlbumLayout(layout: TvAlbumLayout) {
        albumLayout = layout
        settingsPrefs.edit().putString("album-layout", layout.key).apply()
    }

    var serverAddress by remember { mutableStateOf(idRepository.serverUrl) }
    var desktopAddress by remember { mutableStateOf(idRepository.desktopOrigin) }
    var serverDraft by remember(serverAddress) { mutableStateOf(serverAddress) }
    var desktopDraft by remember(desktopAddress) { mutableStateOf(desktopAddress) }
    var tailscaleHost by remember { mutableStateOf("") }
    var accountEmail by remember { mutableStateOf(idRepository.savedEmail) }
    fun playlistScope() = Triple(desktopAddress, accountEmail, idRepository.desktopGrantId)
    var playlistLibrary by remember { mutableStateOf<Pair<Triple<String, String, String?>, DesktopPlaylists>?>(null) }
    val desktopPlaylists = playlistLibrary?.takeIf { it.first == playlistScope() }?.second
    var viewingPlaylist by remember(playlistScope()) { mutableStateOf<String?>(null) }
    var sessionReady by remember { mutableStateOf(false) }
    var desktopHosts by remember { mutableStateOf(emptyList<TvDesktopHost>()) }
    var nearbyDesktops by remember { mutableStateOf(emptyList<NearbyDesktop>()) }
    var desktopAlbums by remember { mutableStateOf(emptyList<DesktopAlbum>()) }
    var desktopLink by remember { mutableStateOf(TvLibraryLink.Unchecked) }
    var phoneLink by remember { mutableStateOf(TvLibraryLink.Unchecked) }
    var connectionRefresh by remember { mutableIntStateOf(0) }
    val phoneAlbums = phoneCatalog?.albums.orEmpty()
    val merged by produceState<Triple<List<DesktopAlbum>, List<DesktopAlbum>, TvCatalogMerge>?>(null, desktopAlbums, phoneAlbums) {
        value = Triple(desktopAlbums, phoneAlbums, withContext(Dispatchers.Default) { mergeTvCatalogs(desktopAlbums, phoneAlbums) })
    }
    val mergedCatalog = merged?.takeIf { it.first === desktopAlbums && it.second === phoneAlbums }?.third
    val visibleCatalog = mergedCatalog?.albums ?: desktopAlbums.ifEmpty { phoneAlbums }
    val albums = remember(visibleCatalog) { visibleCatalog }
    val libraryOrigin = desktopAddress.ifBlank { phoneCatalog?.origin.orEmpty() }
    var favoriteAlbumIds by remember { mutableStateOf(favoritesPrefs.getStringSet("albums", emptySet())?.toSet().orEmpty()) }
    var activeGrantToken by remember { mutableStateOf(idRepository.desktopGrantToken.orEmpty()) }
    val coverGrantToken = activeGrantToken
    var connectionMessage by remember { mutableStateOf("Conecte o Cobre ID e escolha um computador.") }
    var connectionError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showConnectionsDialog by remember { mutableStateOf(false) }
    var settingsCategory by remember { mutableStateOf("Conexões") }
    var accountReplay by remember(serverAddress, accountEmail) { mutableStateOf<TvAccountReplay?>(null) }
    var replayError by remember(serverAddress, accountEmail) { mutableStateOf<String?>(null) }
    var localReplay by remember { mutableStateOf(false) }
    var replayRefresh by remember { mutableIntStateOf(0) }
    fun openLibraryConnections() {
        settingsCategory = "Conexões"
        showConnectionsDialog = true
    }
    var showConnectHandoff by remember { mutableStateOf(false) }
    val jam = remember(idRepository, serverAddress, accountEmail, desktopAddress) { TvJamState(idRepository::exchangeJam) }
    var showJam by remember { mutableStateOf(false) }
    val currentJam by rememberUpdatedState(jam)
    var modesBeforeJam by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    var audioDspConfig by remember { mutableStateOf(TvAudioDspConfig.load(context)) }
    var selectedEqBand by remember { mutableIntStateOf(0) }
    var audioDspMessage by remember { mutableStateOf("") }
    var lookupLyrics by remember {
        mutableStateOf(settingsPrefs.getBoolean("lyrics-online", true))
    }
    var showPlayerLyrics by remember { mutableStateOf(settingsPrefs.getBoolean("player-lyrics", true)) }
    var playerVinyl by remember { mutableStateOf(settingsPrefs.getBoolean("player-vinyl", false)) }
    var cinema by remember { mutableStateOf(false) }
    var playerMeter by remember { mutableStateOf(TvMeter.Off) }
    fun togglePlayerLyrics() {
        showPlayerLyrics = !showPlayerLyrics
        settingsPrefs.edit().putBoolean("player-lyrics", showPlayerLyrics).apply()
    }
    fun togglePlayerVinyl() {
        playerVinyl = !playerVinyl
        settingsPrefs.edit().putBoolean("player-vinyl", playerVinyl).apply()
    }
    var shuffleEnabled by remember { mutableStateOf(settingsPrefs.getBoolean("shuffle", player.shuffleModeEnabled)) }
    var repeatMode by remember { mutableIntStateOf(settingsPrefs.getInt("repeat-mode", player.repeatMode).coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ONE)) }
    var showAdvancedConnection by remember { mutableStateOf(false) }
    var pairingChallenge by remember { mutableStateOf<TvPairingChallenge?>(null) }
    var pairingJob by remember { mutableStateOf<Job?>(null) }
    var selectedAlbum by remember { mutableStateOf<DesktopAlbum?>(null) }
    var viewingAlbum by remember { mutableStateOf<DesktopAlbum?>(null) }
    var viewingArtist by remember { mutableStateOf<String?>(null) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showAudioChecker by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var ambientEnabled by remember { mutableStateOf(settingsPrefs.getBoolean("ambient-enabled", true)) }
    var ambientDelayMinutes by remember { mutableIntStateOf(settingsPrefs.getInt("ambient-delay-minutes", 5)) }
    var keepScreenAwake by remember { mutableStateOf(settingsPrefs.getBoolean("keep-screen-awake", false)) }
    DisposableEffect(window, keepScreenAwake) {
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        window.setFlags(if (keepScreenAwake) flag else 0, flag)
        onDispose { if (keepScreenAwake) window.clearFlags(flag) }
    }
    var showAmbient by remember { mutableStateOf(false) }
    val vinylTurn by CobrePlaybackService.vinylTurn.collectAsState()
    LaunchedEffect(vinylTurn) {
        if (vinylTurn && showAmbient) {
            showAmbient = false
            showNowPlaying = true
        }
    }
    var lastInteractionAtMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var lyrics by remember { mutableStateOf<TvLyrics?>(null) }
    var playerPositionMs by remember { mutableLongStateOf(0L) }
    var playerDurationMs by remember { mutableLongStateOf(0L) }
    var streamMeasurement by remember { mutableStateOf<TvStreamMeasurement?>(null) }
    var listeningHistoryRevision by remember { mutableIntStateOf(TvListeningHistory.revision) }
    var backupMessage by remember { mutableStateOf("") }
    var backupNextSection by remember { mutableStateOf<String?>(null) }
    var replayYear by remember { mutableIntStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)) }
    var section by remember { mutableStateOf(TvSection.Albums) }
    val showReplayPreferences = showConnectionsDialog && settingsCategory == "Replay e Last.fm"
    LaunchedEffect(accountEmail, serverAddress, replayYear, section, showReplayPreferences, replayRefresh) {
        if (accountEmail.isBlank() || (section != TvSection.Replay && !showReplayPreferences)) return@LaunchedEffect
        accountReplay = accountReplay?.copy(summary = null)
        while (isActive) {
            try {
                accountReplay = parseAccountReplay(idRepository.exchangeReplay(org.json.JSONObject().put("action", "summary").put("year", replayYear)))
                replayError = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                replayError = if (failure is TvIdException && failure.status == 404) "Atualize o Cobre Server para usar o Replay da conta."
                    else failure.message ?: "Não foi possível abrir o Replay da conta."
            }
            if (section != TvSection.Replay) break
            delay(30_000)
        }
    }
    var artistInfo by remember { mutableStateOf<ArtistInfo?>(null) }
    var artistInfoLoading by remember { mutableStateOf(false) }
    val collectionHost = idRepository.desktopHostId
    val collectionGrant = idRepository.desktopGrantId
    val shared = remember(serverAddress, accountEmail, collectionHost, collectionGrant) {
        if (serverAddress.isNotBlank() && accountEmail.isNotBlank() && collectionHost != null && collectionGrant != null)
            SharedCollection(context, "$serverAddress|$accountEmail|$collectionHost|$collectionGrant")
        else null
    }
    LaunchedEffect(shared, sessionReady, section, shared?.requested) {
        if (shared != null && sessionReady && collectionHost != null && collectionGrant != null) {
            shared.sync({ idRepository.exchangeCollection(collectionHost, collectionGrant, it) })
        }
    }
    LaunchedEffect(shared, sessionReady) {
        if (shared == null || !sessionReady || collectionHost == null || collectionGrant == null) return@LaunchedEffect
        fun handoffId(item: MediaItem?): Int? {
            val extras = item?.mediaMetadata?.extras ?: return null
            return extras.getInt(HANDOFF_SOURCE_ID, -1).takeIf { it >= 0 && extras.getString(HANDOFF_HOST) == collectionHost }
        }
        while (true) {
            delay(12_000)
            val current = handoffId(player.currentMediaItem)
            val checkpoint = if (player.isPlaying && current != null) {
                val count = player.mediaItemCount
                val ids = if (count in 1..1000) (0 until count).mapNotNull { handoffId(player.getMediaItemAt(it)) } else emptyList()
                CollectionPlayback(if (ids.size == count) ids else listOf(current),
                    if (ids.size == count) player.currentMediaItemIndex else 0, player.currentPosition.coerceIn(0L, 604_800_000L))
            } else null
            shared.sync({ idRepository.exchangeCollection(collectionHost, collectionGrant, it) }, checkpoint)
        }
    }
    var trackIndex by remember { mutableIntStateOf(player.currentMediaItemIndex) }
    var lastOpenedAlbumId by remember { mutableStateOf<String?>(null) }
    var lastOpenedArtist by remember { mutableStateOf<String?>(null) }
    val albumGridState = rememberLazyGridState()
    val favoritesGridState = rememberLazyGridState()
    val browseState = rememberSaveableStateHolder()
    val albumBrowse = remember(albums) { TvBrowseCache() }
    val discoverBrowse = remember(albums) { TvBrowseCache() }
    val favoritesBrowse = remember(albums) { TvBrowseCache() }
    val artistGridState = rememberLazyGridState()
    val discoverGridState = rememberLazyGridState()
    var sleepMinutes by remember { mutableIntStateOf(0) }
    var sleepRemainingMs by remember { mutableLongStateOf(0L) }
    var resumeAttempted by remember { mutableStateOf(false) }
    val resumePrefs = remember(context) { context.getSharedPreferences(CobrePlaybackService.RESUME_PREFS, android.content.Context.MODE_PRIVATE) }
    // Faixa pelo mediaId: continua certa após mover/remover itens da fila, aplicar o EQ ou reabrir o app tocando.
    val emptyTrackIndex = remember { buildTrackIndex(emptyList()) }
    val indexedTracks by produceState<Triple<List<DesktopAlbum>, List<DesktopAlbum>, TvTrackIndex>?>(null, desktopAlbums, phoneAlbums) {
        value = Triple(desktopAlbums, phoneAlbums, withContext(Dispatchers.Default) { buildTrackIndex(desktopAlbums + phoneAlbums) })
    }
    val trackIndexMap = indexedTracks?.takeIf { it.first === desktopAlbums && it.second === phoneAlbums }?.third ?: emptyTrackIndex

    fun applyAudioDsp(config: TvAudioDspConfig) {
        audioDspConfig = config
        config.save(context)
        CobrePlaybackService.applyAudioProcessing(config)
        audioDspMessage = if (config.processingEnabled || config.audioMetersEnabled || config.replayGainMode != TvReplayGainMode.Off) {
            "Processamento aplicado. A faixa foi retomada no mesmo ponto."
        } else {
            "Processamento desligado. A saída normal da TV foi restaurada."
        }
    }

    val exportSettingsBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val backup = org.json.JSONObject()
                .put("format", "cobre-tv-settings")
                .put("schema", 1)
                .put("lightTheme", isLight)
                .put("albumBackdrop", backgroundMode == "album")
                .put("backgroundMode", backgroundMode)
                .put("albumLayout", albumLayout.key)
                .put("accentMode", accentMode)
                .put("fontScalePercent", (fontScale * 100f).toInt())
                .put("fontFamily", fontFamilyKey)
                .put("textColor", textColorMode)
                .put("lyricsOnline", lookupLyrics)
                .put("playerLyrics", showPlayerLyrics)
                .put("playerVinyl", playerVinyl)
                .put("ambientEnabled", ambientEnabled)
                .put("ambientDelayMinutes", ambientDelayMinutes)
                .put("keepScreenAwake", keepScreenAwake)
                .put("shuffle", modesBeforeJam?.first ?: shuffleEnabled)
                .put("repeatMode", modesBeforeJam?.second ?: repeatMode)
                .put("audioDsp", audioDspConfig.toJson())
                .put("serverAddress", idRepository.serverUrl)
                .put("desktopAddress", idRepository.desktopOrigin)
                .put("favoriteAlbums", org.json.JSONArray(favoriteAlbumIds.sorted()))
            scope.launch {
                runCatching {
                    withContext(kotlinx.coroutines.Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(backup.toString(2).toByteArray(Charsets.UTF_8)) }
                            ?: error("Não foi possível criar o arquivo de backup.")
                    }
                }.onSuccess { backupMessage = "Backup das preferências salvo." }
                    .onFailure { backupMessage = it.message ?: "Não foi possível salvar o backup." }
            }
        }
    }
    val importSettingsBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = runCatching {
                val backup = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use(::readTvSettingsBackup)
                        ?: error("Não foi possível ler o arquivo selecionado.")
                }
                val addresses = tvRestoredAddresses(backup, idRepository.serverUrl, idRepository.desktopOrigin,
                    idRepository.isConnected || idRepository.desktopGrantId != null)
                val restoredLightTheme = backup.optBoolean("lightTheme", isLight)
                if (restoredLightTheme != isLight) onToggleTheme()
                val restoredFontScale = when (backup.optInt("fontScalePercent", (fontScale * 100f).toInt())) {
                    100 -> 1f
                    120 -> 1.2f
                    else -> 1.1f
                }
                val restoredFontFamily = backup.optString("fontFamily", fontFamilyKey).takeIf { it in setOf("system", "serif", "mono") } ?: "system"
                val restoredTextColor = backup.optString("textColor", textColorMode).takeIf { it in setOf("default", "contrast", "copper") } ?: "default"
                onFontScale(restoredFontScale)
                onFontFamily(restoredFontFamily)
                onTextColor(restoredTextColor)
                val restoredBackground = backup.optString("backgroundMode", if (backup.optBoolean("albumBackdrop", false)) "album" else "copper")
                onBackground(restoredBackground.takeIf { value -> TvBackgroundChoices.any { it.first == value } } ?: "copper")
                setAlbumLayout(TvAlbumLayout.fromKey(backup.optString("albumLayout", albumLayout.key)))
                val restoredAccent = backup.optString("accentMode", accentMode)
                onAccent(restoredAccent.takeIf { value -> TvAccentChoices.any { it.first == value } } ?: "album")
                lookupLyrics = backup.optBoolean("lyricsOnline", true)
                showPlayerLyrics = backup.optBoolean("playerLyrics", showPlayerLyrics)
                playerVinyl = backup.optBoolean("playerVinyl", playerVinyl)
                ambientEnabled = backup.optBoolean("ambientEnabled", true)
                keepScreenAwake = backup.optBoolean("keepScreenAwake", keepScreenAwake)
                ambientDelayMinutes = backup.optInt("ambientDelayMinutes", 5).let { if (it in listOf(2, 5, 10)) it else 5 }
                shuffleEnabled = backup.optBoolean("shuffle", false)
                repeatMode = backup.optInt("repeatMode", Player.REPEAT_MODE_OFF).coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ONE)
                player.shuffleModeEnabled = shuffleEnabled
                player.repeatMode = repeatMode
                backup.optJSONArray("favoriteAlbums")?.let { array ->
                    val favorites = buildSet {
                        for (i in 0 until array.length()) array.optString(i).takeIf(String::isNotBlank)?.let(::add)
                    }
                    favoriteAlbumIds = favorites
                    favoritesPrefs.edit().putStringSet("albums", favorites).apply()
                }
                addresses.server?.let { idRepository.saveServerUrl(it); serverAddress = idRepository.serverUrl }
                addresses.desktop?.let { idRepository.saveDesktopOrigin(it); desktopAddress = idRepository.desktopOrigin }
                settingsPrefs.edit()
                    .putBoolean("lyrics-online", lookupLyrics)
                    .putBoolean("player-lyrics", showPlayerLyrics)
                    .putBoolean("player-vinyl", playerVinyl)
                    .putBoolean("ambient-enabled", ambientEnabled)
                    .putInt("ambient-delay-minutes", ambientDelayMinutes)
                    .putBoolean("keep-screen-awake", keepScreenAwake)
                    .putBoolean("shuffle", shuffleEnabled)
                    .putInt("repeat-mode", repeatMode)
                    .apply()
                if (backup.has("audioDsp")) {
                    val restoredAudioDsp = TvAudioDspConfig.fromJson(backup.optJSONObject("audioDsp"))
                    audioDspConfig = restoredAudioDsp
                    restoredAudioDsp.save(context)
                    CobrePlaybackService.applyAudioProcessing(restoredAudioDsp)
                }
                buildList {
                    addAll(listOf("aparência", "reprodução", "letras", "modo ambiente"))
                    if (backup.has("audioDsp")) add("ajustes de áudio")
                    if (backup.optJSONArray("favoriteAlbums") != null) add("álbuns favoritos")
                    if (addresses.server != null || addresses.desktop != null) add("endereços")
                }
            }
            result.onSuccess { restored ->
                backupNextSection = "Conexões".takeIf { !idRepository.isConnected || idRepository.desktopGrantId == null }
                val connectionNote = when (backupNextSection) {
                    "Conexões" -> if (idRepository.isConnected) " Autorize este aparelho no computador para recuperar a biblioteca."
                        else " Entre no Cobre ID e vincule o computador para recuperar a biblioteca."
                    else -> " O pareamento está salvo."
                }
                backupMessage = "Recuperado: ${restored.joinToString(", ")}.$connectionNote"
            }
                .onFailure { backupMessage = it.message ?: "Não foi possível restaurar este backup." }
        }
    }

    LaunchedEffect(viewingArtist, viewingAlbum?.artist) {
        val artist = viewingArtist ?: viewingAlbum?.artist
        artistInfo = null
        artistInfoLoading = !artist.isNullOrBlank()
        if (!artist.isNullOrBlank()) artistInfo = ArtistInfoRepository.lookup(artist)
        artistInfoLoading = false
    }
    val navigationFocus = remember { FocusRequester() }
    val contentEntry = remember { FocusRequester() }
    LaunchedEffect(showNowPlaying, showQueue, showAmbient) {
        if (!showNowPlaying && !showQueue && !showAmbient && viewingAlbum == null && viewingArtist == null &&
            viewingPlaylist == null && lastOpenedAlbumId == null && lastOpenedArtist == null) {
            withFrameNanos { }
            runCatching { navigationFocus.requestFocus() }
        }
    }
    var navigationHasFocus by remember { mutableStateOf(false) }
    BackHandler(enabled = !showConnectionsDialog && !showNowPlaying && !showAmbient && !showQueue && viewingAlbum == null && viewingArtist == null && viewingPlaylist == null && !navigationHasFocus) {
        runCatching { navigationFocus.requestFocus() }
    }
    BackHandler(enabled = showAmbient || showQueue || showNowPlaying || viewingArtist != null || viewingAlbum != null || viewingPlaylist != null) {
        when {
            showAmbient -> showAmbient = false
            showQueue -> showQueue = false
            showNowPlaying && cinema -> cinema = false
            showNowPlaying -> showNowPlaying = false
            viewingArtist != null -> viewingArtist = null
            viewingPlaylist != null -> viewingPlaylist = null
            else -> viewingAlbum = null
        }
    }
    var nowPlaying by remember { mutableStateOf(player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty()) }
    var playing by remember { mutableStateOf(player.isPlaying) }
    var playbackState by remember(player) { mutableIntStateOf(player.playbackState) }
    var queueRevision by remember { mutableIntStateOf(0) }

    DisposableEffect(player) {
        player.shuffleModeEnabled = shuffleEnabled
        player.repeatMode = repeatMode
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlaybackStateChanged(state: Int) { playbackState = state }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                nowPlaying = mediaItem?.mediaMetadata?.title?.toString().orEmpty()
                val extras = mediaItem?.mediaMetadata?.extras
                currentJam.markCurrent(extras?.getString(JAM_ROOM), extras?.getString(JAM_ENTRY))
                if (mediaItem != null && extras?.getString(JAM_ROOM) == null) modesBeforeJam?.let { (shuffle, repeat) ->
                    modesBeforeJam = null
                    player.shuffleModeEnabled = shuffle
                    player.repeatMode = repeat
                }
                trackIndex = player.currentMediaItemIndex
            }
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                queueRevision++
                trackIndex = player.currentMediaItemIndex
            }
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                shuffleEnabled = shuffleModeEnabled
                if (modesBeforeJam == null) settingsPrefs.edit().putBoolean("shuffle", shuffleModeEnabled).apply()
            }
            override fun onRepeatModeChanged(newRepeatMode: Int) {
                repeatMode = newRepeatMode
                if (modesBeforeJam == null) settingsPrefs.edit().putInt("repeat-mode", newRepeatMode).apply()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    val computerScope = tvResumeScope(idRepository.desktopHostId, accountEmail)
    val phoneScope = tvResumeScope(phoneCatalog?.origin, accountEmail)
    LaunchedEffect(mergedCatalog, computerScope, phoneCatalog?.origin) {
        val phoneOrigin = phoneCatalog?.origin
        val copies = if (computerScope == null || phoneOrigin == null || mergedCatalog == null) null
        else withContext(Dispatchers.Default) {
            val tracks = buildMap {
                for (computer in desktopAlbums) {
                    val phone = mergedCatalog.phoneCopies[computer.id] ?: continue
                    val slots = phone.tracks.associateBy { it.discNumber.coerceAtLeast(1) to it.trackNumber }
                    for (track in computer.tracks) {
                        val alternate = slots[track.discNumber.coerceAtLeast(1) to track.trackNumber] ?: continue
                        put(track.id, alternate)
                        put(alternate.id, track)
                    }
                }
            }
            TvPlaybackCopies(computerScope, phoneOrigin, tracks)
        }
        CobrePlaybackService.updatePlaybackCopies(copies)
    }
    fun mediaItemFor(track: DesktopTrack): MediaItem =
        if (track.id < 0) {
            val origin = checkNotNull(phoneCatalog?.origin) { "O compartilhamento do celular foi encerrado." }
            desktopRepository.mediaItem(origin, track, origin, accountEmail)
        } else desktopRepository.mediaItem(desktopAddress, track, idRepository.desktopHostId, accountEmail)

    val room = jam.room
    val jamReady = sessionReady && !activeGrantToken.isBlank() && collectionHost != null && collectionGrant != null && desktopAlbums.isNotEmpty()
    val jamPhone = phoneLibrary.connectLibrary()?.takeIf { phoneAlbums.isNotEmpty() }
    val jamLive = room != null && player.currentMediaItem?.mediaMetadata?.extras?.getString(JAM_ROOM) == room.id &&
        player.playbackState != Player.STATE_ENDED
    fun jamItem(roomId: String, entry: JamEntry): MediaItem? {
        val track = trackIndexMap.track(entry.trackId) ?: return null
        val item = mediaItemFor(track)
        val extras = android.os.Bundle(item.mediaMetadata.extras ?: android.os.Bundle()).apply {
            putString(JAM_ROOM, roomId)
            putString(JAM_ENTRY, entry.id)
        }
        return item.buildUpon().setMediaMetadata(item.mediaMetadata.buildUpon().setExtras(extras).build()).build()
    }

    LaunchedEffect(jam, room?.id, desktopAlbums, phoneAlbums, jamReady, jamPhone) {
        if (room == null) return@LaunchedEffect
        if (if (room.phone) jamPhone == null else !jamReady) {
            jam.detach()
            return@LaunchedEffect
        }
        val index = withContext(Dispatchers.Default) { JamSearchIndex(if (room.phone) phoneAlbums else desktopAlbums) }
        while (isActive) {
            jam.sync(index)
            if (jam.room?.id != room.id) break
            delay(if (jam.message.isEmpty() && jam.room?.searches?.isNotEmpty() == true) 100L else 1_650L)
        }
    }

    val jamPending = jam.pending
    LaunchedEffect(room?.id, jamPending, trackIndex) {
        val activeRoom = room?.id ?: return@LaunchedEffect
        val currentIndex = player.currentMediaItemIndex
        val extras = player.currentMediaItem?.mediaMetadata?.extras ?: return@LaunchedEffect
        if (extras.getString(JAM_ROOM) != activeRoom || currentIndex !in 0 until player.mediaItemCount) return@LaunchedEffect
        val currentEntry = extras.getString(JAM_ENTRY)
        val desired = jamPending.filterNot { it.id == currentEntry }.mapNotNull { jamItem(activeRoom, it) }
        val start = currentIndex + 1
        val existing = (start until player.mediaItemCount).map { player.getMediaItemAt(it).mediaMetadata.extras?.getString(JAM_ENTRY) }
        if (existing == desired.map { it.mediaMetadata.extras?.getString(JAM_ENTRY) }) return@LaunchedEffect
        val resume = player.playbackState == Player.STATE_ENDED && player.playWhenReady && desired.isNotEmpty()
        player.replaceMediaItems(start, player.mediaItemCount, desired)
        if (resume) {
            player.seekToNextMediaItem()
            player.prepare()
            player.play()
        }
    }

    suspend fun loadDesktopCatalog(token: String): List<DesktopAlbum> {
        val key = playlistScope()
        try {
            val catalog = desktopRepository.loadWithPlaylists(key.first, token, key.second, key.third)
            check(key == playlistScope()) { "O computador conectado mudou. Atualize a biblioteca." }
            playlistLibrary = catalog.playlists?.let { key to it }
            desktopLink = TvLibraryLink.Available
            return catalog.albums
        } catch (error: Exception) {
            if (error is TvCatalogHttpException && error.status == 403 && playlistLibrary?.first == key && key == playlistScope())
                playlistLibrary = null
            throw error
        }
    }

    suspend fun renewComputerToken(): String {
        val grant = idRepository.refreshDesktopGrant()
        activeGrantToken = grant.token
        CobrePlaybackService.updateAuthorization(grant.token)
        return grant.token
    }

    suspend fun refreshDesktopCatalog(): List<DesktopAlbum> {
        val token = activeGrantToken.ifBlank { renewComputerToken() }
        return try {
            loadDesktopCatalog(token)
        } catch (error: TvCatalogHttpException) {
            if (error.status != 401) throw error
            loadDesktopCatalog(renewComputerToken())
        }
    }

    fun updateDesktopAlbums(catalog: List<DesktopAlbum>) {
        if (catalog === desktopAlbums) return
        desktopAlbums = catalog
        viewingAlbum = viewingAlbum?.let { selected ->
            if (selected.coverTrackId < 0) selected else catalog.firstOrNull { it.id == selected.id }
        }
        selectedAlbum = selectedAlbum?.let { selected -> catalog.firstOrNull { it.id == selected.id } ?: selected }
    }

    fun useComputer() {
        phoneManuallySelected = true
        if (viewingAlbum?.tracks?.firstOrNull()?.id?.let { it < 0 } == true) viewingAlbum = null
        phoneCatalog = null
        phoneLink = TvLibraryLink.Unchecked
        scope.launch { phoneLibrary.clear() }
        CobrePlaybackService.updatePlaybackCopies(null)
        if (player.currentMediaItem?.localConfiguration?.uri?.scheme == TV_PHONE_SCHEME) {
            player.stop()
            player.clearMediaItems()
            selectedAlbum = null
            showNowPlaying = false
            showAmbient = false
        }
    }

    suspend fun findPhones() {
        checkingPhoneSources = true
        try {
            phoneSources = phoneLibrary.sources()
            phoneSourceMessage = if (phoneSources.isEmpty())
                "No Mobile, abra Compartilhar biblioteca e escolha esta TV." else ""
            if (phoneCatalog?.source?.let { selected -> phoneSources.none { it.id == selected.id } } == true)
                phoneLink = TvLibraryLink.Offline
        } catch (error: CancellationException) { throw error }
        catch (_: Exception) { phoneSourceMessage = "Não foi possível consultar os celulares no Cobre Server." }
        finally { checkingPhoneSources = false }
    }

    LaunchedEffect(showConnectionsDialog, settingsCategory, serverAddress, accountEmail, connectionRefresh) {
        if (!showConnectionsDialog || settingsCategory != "Conexões" || accountEmail.isBlank()) return@LaunchedEffect
        while (isActive) {
            findPhones()
            delay(15_000)
        }
    }

    LaunchedEffect(serverAddress, accountEmail) {
        if (phoneCatalog != null && phoneLibrary.currentCatalog() == null) useComputer()
    }

    suspend fun loadPhoneCatalog(source: TvPhoneSource) {
        val catalog = phoneLibrary.open(source)
        phoneCatalog = catalog
        phoneLink = TvLibraryLink.Available
        viewingAlbum = viewingAlbum?.let { item ->
            if (item.coverTrackId < 0) catalog.albums.firstOrNull { it.id == item.id } else item
        }
    }

    LaunchedEffect(serverAddress, accountEmail, phoneManuallySelected) {
        if (accountEmail.isBlank() || phoneManuallySelected) return@LaunchedEffect
        val cached = phoneLibrary.restoreCached() ?: return@LaunchedEffect
        phoneCatalog = cached
        var retry = 10_000L
        while (isActive) {
            phoneLink = TvLibraryLink.Checking
            try {
                loadPhoneCatalog(cached.source)
                return@LaunchedEffect
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: TvIdException) {
                if (failure.status == 403) {
                    useComputer()
                    return@LaunchedEffect
                }
            } catch (_: Exception) {
                // A cópia salva permanece disponível para navegar durante uma queda de rede.
            }
            phoneLink = TvLibraryLink.Offline
            delay(retry)
            retry = (retry * 2).coerceAtMost(60_000L)
        }
    }

    fun usePhone(source: TvPhoneSource) {
        phoneManuallySelected = true
        scope.launch {
            busy = true
            try {
                loadPhoneCatalog(source)
                connectionMessage = "${source.name} adicionado à biblioteca."
                connectionError = false
                showConnectionsDialog = false
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                if (phoneCatalog?.source?.id == source.id) phoneLink = TvLibraryLink.Offline
                connectionMessage = error.message ?: "Não foi possível abrir a biblioteca do celular."
                connectionError = true
            } finally { busy = false }
        }
    }

    fun playAlbum(album: DesktopAlbum, startIndex: Int = 0, positionMs: Long = 0L, vinylSplit: Int? = null) {
        val usesComputer = album.tracks.any { it.id >= 0 }
        if (usesComputer && (desktopAddress.isBlank() || idRepository.desktopGrantId == null)) {
            connectionMessage = "Conecte e autorize o computador antes de reproduzir."
            connectionError = true
            return
        }
        scope.launch {
            busy = true
            try {
                if (usesComputer && activeGrantToken.isBlank()) {
                    idRepository.restoreSession()
                    val grant = idRepository.refreshDesktopGrant()
                    activeGrantToken = grant.token
                    CobrePlaybackService.updateAuthorization(grant.token)
                }
                val queue = album.tracks.map(::mediaItemFor)
                val items = if (vinylSplit != null) markVinylSides(queue, vinylSplit) else queue
                if (vinylSplit != null) {
                    playerVinyl = true
                    playerMeter = TvMeter.Off
                }
                val firstIndex = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                player.setMediaItems(items, firstIndex, positionMs.coerceAtLeast(0))
                trackIndex = firstIndex
                player.prepare()
                player.play()
                selectedAlbum = album
                playing = true
                showNowPlaying = true
                connectionMessage = if (items[firstIndex].localConfiguration?.uri?.scheme == TV_PHONE_SCHEME)
                    "Reproduzindo diretamente do celular." else "Reproduzindo diretamente do Cobre Desktop."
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
                if (idRepository.desktopGrantId != null && desktopAddress.isNotBlank() && accountEmail.isNotBlank()) {
                    desktopRepository.loadCachedCatalog(desktopAddress, accountEmail)?.let { cached ->
                        desktopAlbums = cached
                        connectionMessage = "Biblioteca salva aberta · atualizando com o computador…"
                        connectionError = false
                    }
                }
                runCatching { idRepository.restoreSession() }
                    .onSuccess { session ->
                        accountEmail = session.email
                        connectionMessage = "Cobre ID conectado · ${session.email}"
                        connectionError = false
                        if (idRepository.desktopGrantId != null && desktopAddress.isNotBlank()) {
                            desktopLink = TvLibraryLink.Checking
                            runCatching {
                                val grant = idRepository.refreshDesktopGrant()
                                activeGrantToken = grant.token
                                CobrePlaybackService.updateAuthorization(grant.token)
                                val catalog = loadDesktopCatalog(grant.token)
                                desktopAlbums = catalog
                                connectionMessage = "Computador conectado · ${catalog.sumOf { it.tracks.size }} faixas em ${catalog.size} álbuns."
                            }.onFailure {
                                desktopLink = TvLibraryLink.Offline
                                connectionMessage = if (desktopAlbums.isNotEmpty()) "Biblioteca salva · computador indisponível no momento."
                                    else "Não foi possível abrir a biblioteca do computador."
                                connectionError = true
                            }
                        }
                    }
                    .onFailure { error ->
                        val expiredSession = error is TvIdException && error.status == 401
                        desktopLink = if (expiredSession) TvLibraryLink.Authorization else TvLibraryLink.Offline
                        if (expiredSession) accountEmail = idRepository.savedEmail
                        connectionMessage = if (expiredSession) "Vincule a TV novamente pelo QR." else "Cobre Server indisponível · tentando reconectar."
                        connectionError = true
                    }
            } finally {
                busy = false
                sessionReady = true
            }
        } else {
            sessionReady = true
        }
    }

    LaunchedEffect(sessionReady, desktopAddress, accountEmail, idRepository.desktopGrantId) {
        if (!sessionReady || desktopAddress.isBlank() || accountEmail.isBlank() || idRepository.desktopGrantId == null) return@LaunchedEffect
        while (isActive) {
            delay(30_000)
            if (busy || !idRepository.isConnected) continue
            val key = playlistScope()
            try {
                val catalog = refreshDesktopCatalog()
                if (key != playlistScope() || busy) continue
                if (viewingPlaylist != null && desktopPlaylists?.entries.orEmpty().none { it.id == viewingPlaylist }) {
                    viewingPlaylist = null
                }
                updateDesktopAlbums(catalog)
                if (connectionError && !showConnectionsDialog) {
                    connectionMessage = "Biblioteca do computador atualizada."
                    connectionError = false
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (key == playlistScope()) desktopLink = if (error is TvCatalogHttpException && error.status == 403)
                    TvLibraryLink.Authorization else TvLibraryLink.Offline
            }
        }
    }

    LaunchedEffect(accountEmail, sessionReady, playing, trackIndex) {
        if (accountEmail.isBlank() || !sessionReady) return@LaunchedEffect
        delay(600L) // junta várias trocas rápidas de faixa em um único envio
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

    LaunchedEffect(showConnectionsDialog, settingsCategory, serverAddress, accountEmail, connectionRefresh) {
        if (showConnectionsDialog && settingsCategory == "Conexões" && accountEmail.isNotBlank()) {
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
                val address = TvNetworkEndpoint.normalizeDesktop(origin)
                val previous = idRepository.desktopOrigin to idRepository.desktopHostId
                val (requestId, expiresIn) = idRepository.requestDesktopAccess(hostId)
                connectionMessage = "Pedido enviado a $hostName. Aprove no Cobre Desktop."
                connectionError = false
                val deadline = System.currentTimeMillis() + expiresIn * 1000L
                var grant: TvDesktopGrant? = null
                while (System.currentTimeMillis() < deadline && grant == null) {
                    delay(2500L)
                    grant = idRepository.pollDesktopAccess(hostId, requestId, address)
                }
                val approved = grant ?: throw IllegalStateException("O pedido expirou. Tente conectar novamente.")
                if (previous != (address to hostId)) {
                    desktopAlbums = emptyList()
                    playlistLibrary = null
                    CobrePlaybackService.updatePlaybackCopies(null)
                }
                desktopAddress = idRepository.desktopOrigin
                desktopLink = TvLibraryLink.Checking
                activeGrantToken = approved.token
                CobrePlaybackService.updateAuthorization(approved.token)
                connectionMessage = "Acesso aprovado. Carregando biblioteca do computador…"
                desktopRepository.loadCachedCatalog(desktopAddress, accountEmail)?.let { cached ->
                    desktopAlbums = cached
                    connectionMessage = "Biblioteca salva aberta · atualizando com $hostName…"
                }
                val catalog = loadDesktopCatalog(approved.token)
                desktopAlbums = catalog
                connectionMessage = "Computador conectado · ${catalog.sumOf { it.tracks.size }} faixas em ${catalog.size} álbuns."
                connectionError = false
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) {
                if (desktopLink == TvLibraryLink.Checking) desktopLink = TvLibraryLink.Offline
                connectionMessage = error.message ?: "Não foi possível conectar ao computador."
                connectionError = true
            }
            finally { busy = false }
        }
    }

    val currentTitle = player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty().ifBlank { nowPlaying }
    val currentTrack = trackIndexMap.track(player.currentMediaItem?.mediaId)
    val currentArtist = player.currentMediaItem?.mediaMetadata?.artist?.toString().orEmpty()
        .ifBlank { currentTrack?.artist.orEmpty() }
    val currentAlbumTitle = player.currentMediaItem?.mediaMetadata?.albumTitle?.toString().orEmpty()
        .ifBlank { currentTrack?.album.orEmpty() }
    val currentCoverTrackId = currentTrack?.let(trackIndexMap::coverTrackIdFor)
    val versions by desktopRepository.coverRevisions.collectAsState()
    val activeCoverRevision = currentCoverTrackId?.let { id ->
        versions?.takeIf { it.first == revisionOrigin(libraryOrigin) }?.second?.get(id)
    }
    LaunchedEffect(currentCoverTrackId, libraryOrigin, coverGrantToken, activeCoverRevision) {
        val coverId = currentCoverTrackId
        if (coverId == null) onAlbumAccent(Color(DEFAULT_ACCENT))
        else {
            val art = desktopRepository.loadCover(libraryOrigin, coverId, coverGrantToken)
            onAlbumAccent(art?.let(::albumAccentColor) ?: Color(DEFAULT_ACCENT))
        }
    }
    val currentTrackState = rememberUpdatedState(currentTrack)
    LaunchedEffect(showNowPlaying, lookupLyrics, currentTitle, currentArtist, currentAlbumTitle, trackIndex) {
        lyrics = null
        if (showNowPlaying && lookupLyrics && currentTitle.isNotBlank() && currentArtist.isNotBlank()) {
            val lyricTrack = currentTrack?.takeIf { it.phoneKey == null }
            lyrics = TvLyricsRepository.load(currentArtist, currentTitle, currentAlbumTitle, currentTrack?.durationSeconds ?: 0L,
                lyricTrack?.let { track -> { desktopRepository.loadLyrics(libraryOrigin, track.id, coverGrantToken) } })
        }
    }
    LaunchedEffect(player) {
        while (isActive) {
            playerPositionMs = player.currentPosition.coerceAtLeast(0L)
            playerDurationMs = player.duration.takeIf { it > 0 } ?: ((currentTrackState.value?.durationSeconds ?: 0L) * 1_000L)
            // O timer de sono vive no serviço (continua mesmo com a tela fechada); aqui só lemos o que falta.
            sleepRemainingMs = CobrePlaybackService.sleepRemainingMs()
            if (sleepRemainingMs == 0L) sleepMinutes = 0
            streamMeasurement = CobrePlaybackService.recentMeasurement()
            listeningHistoryRevision = TvListeningHistory.revision
            delay(500L)
        }
    }
    // Continuar de onde parou: recoloca a última fila (pausada) assim que a biblioteca estiver disponível.
    LaunchedEffect(desktopAlbums, phoneAlbums, computerScope, phoneScope, trackIndexMap) {
        if (albums.isEmpty() || resumeAttempted) return@LaunchedEffect
        if (player.mediaItemCount > 0) return@LaunchedEffect
        val state = TvResumeCodec.decode(resumePrefs.getString(CobrePlaybackService.RESUME_KEY, null)) ?: return@LaunchedEffect
        val legacyIds = state.libraryScope != null && state.libraryScope == phoneScope && state.trackIds.all { it >= 0 }
        val availableScopes = setOfNotNull(computerScope?.takeIf { desktopAlbums.isNotEmpty() }, phoneScope?.takeIf { phoneAlbums.isNotEmpty() })
        val savedScopes = state.libraryScopes.ifEmpty { listOfNotNull(state.libraryScope) }
        if (savedScopes.isEmpty() || !availableScopes.containsAll(savedScopes)) return@LaunchedEffect
        val ids = if (legacyIds) state.trackIds.map { -1 - it } else state.trackIds
        val phoneKeys = state.phoneKeys.filterNotNull().toSet()
        val sharedByKey = if (phoneKeys.isEmpty()) emptyMap() else withContext(Dispatchers.Default) {
            phoneAlbums.asSequence().flatMap { it.tracks.asSequence() }
                .mapNotNull { track -> track.phoneKey?.takeIf { it in phoneKeys }?.let { it to track } }.toMap()
        }
        if (player.mediaItemCount > 0) return@LaunchedEffect
        val tracks = ids.mapIndexedNotNull { index, id ->
            val key = state.phoneKeys.getOrNull(index)
            val track = if (key == null) trackIndexMap.track(id) else sharedByKey[key]
            track?.let { index to it }
        }
        if (tracks.isEmpty()) return@LaunchedEffect
        resumeAttempted = true
        val matchedIndex = tracks.indexOfFirst { it.first == state.index }
        val start = matchedIndex.coerceAtLeast(0)
        val vinylAlbum = java.util.UUID.randomUUID().toString()
        val items = tracks.map { (index, track) ->
            val item = mediaItemFor(track)
            val side = state.vinylSides.getOrNull(index)
            if (side == 1 || side == 2) item.withVinylSide(vinylAlbum, side) else item
        }
        player.setMediaItems(items, start, if (matchedIndex < 0) 0L else state.positionMs)
        player.shuffleModeEnabled = state.shuffle
        player.repeatMode = state.repeatMode
        trackIndex = start
        if (matchedIndex >= 0 && state.vinylTurn) CobrePlaybackService.restoreVinylTurn()
        // Sem prepare() aqui: nada é baixado até o usuário apertar tocar.
    }

    LaunchedEffect(ambientEnabled, ambientDelayMinutes, keepScreenAwake, playing, busy) {
        if (!ambientEnabled || keepScreenAwake) {
            showAmbient = false
            return@LaunchedEffect
        }
        while (isActive) {
            delay(1_000L)
            if (playing && !busy && !showConnectionsDialog && !showAudioChecker && !showQueue && !showJam &&
                updateState.notes == null && updateState.notice == null && pairingChallenge == null &&
                SystemClock.elapsedRealtime() - lastInteractionAtMs >= ambientDelayMinutes * 60_000L) {
                showAmbient = true
            }
        }
    }
    val playerCover by produceState<android.graphics.Bitmap?>(
        currentCoverTrackId?.let { desktopRepository.peekCover(libraryOrigin, it) },
        currentCoverTrackId, libraryOrigin, coverGrantToken, activeCoverRevision,
    ) {
        value = currentCoverTrackId?.let { desktopRepository.loadCover(libraryOrigin, it, coverGrantToken) }
    }
    val hasQueue = player.mediaItemCount > 0
    LaunchedEffect(hasQueue) {
        if (!hasQueue) {
            showQueue = false
            showNowPlaying = false
            showAmbient = false
        }
    }
    val queueItems = remember(player, queueRevision, trackIndex, shuffleEnabled) {
        val count = player.mediaItemCount
        val current = player.currentMediaItemIndex
        val timeline = player.currentTimeline
        val seen = HashMap<String, Int>()
        val keys = (0 until count).map { index ->
            val id = player.getMediaItemAt(index).mediaId
            val occurrence = seen[id] ?: 0
            seen[id] = occurrence + 1
            "${id.length}:$id:$occurrence"
        }
        upcomingQueueIndexes(count, current) { index ->
            if (shuffleEnabled && timeline.windowCount == count) timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true)
            else index + 1
        }.map { index ->
            val metadata = player.getMediaItemAt(index).mediaMetadata
            TvQueueEntry(
                key = keys[index],
                index = index,
                title = metadata.title?.toString().orEmpty().ifBlank { "Faixa ${index + 1}" },
                artist = metadata.artist?.toString().orEmpty(),
                album = metadata.albumTitle?.toString().orEmpty(),
                isCurrent = index == current,
            )
        }
    }
    val nextIndex = player.nextMediaItemIndex
    val nextTitle = if (hasQueue && nextIndex >= 0 && nextIndex < player.mediaItemCount && nextIndex != player.currentMediaItemIndex) {
        player.getMediaItemAt(nextIndex).mediaMetadata.title?.toString()
    } else null
    val remainingTracks = if (hasQueue && !shuffleEnabled) (player.mediaItemCount - trackIndex - 1).coerceAtLeast(0) else null
    val indexedArtists by produceState<Pair<List<DesktopAlbum>, List<TvArtistEntry>>?>(null, albums) {
        value = albums to withContext(Dispatchers.Default) { buildArtistEntries(albums) }
    }
    val artistEntries = indexedArtists?.takeIf { it.first === albums }?.second.orEmpty()
    val legacyFavoriteAliases = remember(albums) {
        albums.flatMap { album -> album.legacyFavoriteIds().map { it to album.id } }
            .groupBy({ it.first }, { it.second }).mapNotNull { (old, ids) -> ids.singleOrNull()?.let { old to it } }.toMap()
    }
    val resolvedFavoriteIds = remember(legacyFavoriteAliases, favoriteAlbumIds) {
        favoriteAlbumIds.mapTo(HashSet()) { legacyFavoriteAliases[it] ?: it }
    }
    val favoriteAlbums = remember(albums, resolvedFavoriteIds) { albums.filter { it.id in resolvedFavoriteIds } }
    val todayEpochDay by produceState(initialValue = currentLocalEpochDay()) {
        while (isActive) {
            delay(60_000L)
            value = currentLocalEpochDay()
        }
    }
    val dailyAlbum = remember(albums, todayEpochDay) { albumOfTheDay(albums, todayEpochDay) }
    val discoverAlbums by remember(albums, todayEpochDay) {
        androidx.compose.runtime.derivedStateOf { albums.shuffled(kotlin.random.Random(todayEpochDay)).take(18) }
    }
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
        settingsPrefs.edit().putBoolean("shuffle", enabled).apply()
    }
    fun toggleFavorite(album: DesktopAlbum) {
        val next = favoriteAlbumIds.toMutableSet().apply {
            if (album.id in resolvedFavoriteIds) removeAll { it == album.id || legacyFavoriteAliases[it] == album.id }
            else add(album.id)
        }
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
        settingsPrefs.edit().putInt("repeat-mode", repeatMode).apply()
    }
    fun togglePlayPause() {
        if (player.isPlaying || (playbackNotice?.retrying == true && player.playWhenReady)) player.pause()
        else if (!CobrePlaybackService.retryPlayback()) {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }
    fun cycleSleepTimer() {
        // Timer ativo mas a tela não sabe quantos minutos (app reaberto): o primeiro toque desliga.
        val runningUnknown = sleepMinutes == 0 && CobrePlaybackService.sleepRemainingMs() > 0L
        sleepMinutes = if (runningUnknown) 0 else TvSleepTimer.next(sleepMinutes)
        CobrePlaybackService.startSleepTimer(sleepMinutes)
        sleepRemainingMs = CobrePlaybackService.sleepRemainingMs()
    }
    fun seekTo(positionMs: Long) {
        if (!player.isCurrentMediaItemSeekable) return
        val limit = if (playerDurationMs > 0) playerDurationMs else Long.MAX_VALUE
        player.seekTo(positionMs.coerceIn(0L, limit))
        playerPositionMs = player.currentPosition.coerceAtLeast(0L)
    }
    fun refreshLibrary() {
        if (busy) return
        scope.launch {
            busy = true
            connectionMessage = "Atualizando a biblioteca…"
            connectionError = false
            try {
                val failures = mutableListOf<String>()
                if (desktopAddress.isNotBlank() && idRepository.desktopGrantId != null) {
                    desktopLink = TvLibraryLink.Checking
                    try { updateDesktopAlbums(refreshDesktopCatalog()) }
                    catch (error: CancellationException) { throw error }
                    catch (error: Exception) {
                        val authorization = (error is TvCatalogHttpException && error.status in listOf(401, 403)) ||
                            (error is TvIdException && error.status in listOf(401, 403, 404))
                        desktopLink = if (authorization) TvLibraryLink.Authorization else TvLibraryLink.Offline
                        failures.add("computador")
                    }
                }
                phoneCatalog?.source?.let { source ->
                    phoneLink = TvLibraryLink.Checking
                    try { loadPhoneCatalog(source) }
                    catch (error: CancellationException) { throw error }
                    catch (_: Exception) { phoneLink = TvLibraryLink.Offline; failures.add("celular") }
                }
                connectionError = failures.isNotEmpty()
                connectionMessage = if (connectionError) "Falha ao atualizar: ${failures.joinToString(" e ")}. Mostrando a biblioteca salva."
                    else "Biblioteca atualizada."
            } finally { busy = false }
        }
    }
    var priorNetwork by remember { mutableStateOf<TvNetworkStatus?>(null) }
    LaunchedEffect(networkStatus) {
        val update = networkStatus ?: return@LaunchedEffect
        val previous = priorNetwork
        priorNetwork = update
        if (previous == null || previous.network == update.network || !sessionReady) return@LaunchedEffect
        if (!update.available) {
            if (desktopLink == TvLibraryLink.Available) desktopLink = TvLibraryLink.Offline
            if (phoneLink == TvLibraryLink.Available) phoneLink = TvLibraryLink.Offline
            return@LaunchedEffect
        }
        delay(500)
        if (idRepository.desktopGrantId != null || phoneCatalog != null) refreshLibrary()
    }
    fun playShuffled() {
        val sample = pickShuffleSample(albums.flatMap { it.tracks })
        if (sample.isEmpty()) return
        setShuffle(true)
        playAlbum(DesktopAlbum("cobre-shuffle-all", "Biblioteca", "Aleatório", sample))
    }

    Box(
        Modifier.fillMaxSize().background(tvBackdrop(backgroundMode, albumAccent)).onPreviewKeyEvent { event ->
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
                canReorder = !shuffleEnabled,
                onBack = { showQueue = false },
                onPlay = { index ->
                    player.seekTo(index, 0L)
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    player.play()
                    showQueue = false
                    showNowPlaying = true
                },
                onMove = { from, to -> player.moveMediaItem(from, to); queueRevision++ },
                onRemove = { index -> player.removeMediaItem(index); queueRevision++ },
            )
        } else if (showNowPlaying && hasQueue) {
            TvNowPlayingScreen(
                title = currentTitle,
                artist = currentArtist,
                album = currentAlbumTitle,
                accent = albumAccent,
                year = currentTrack?.let(trackIndexMap::releaseYearFor),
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
                lyricsEnabled = lookupLyrics,
                lyricsShown = showPlayerLyrics,
                onToggleLyrics = ::togglePlayerLyrics,
                vinyl = playerVinyl,
                onToggleVinyl = ::togglePlayerVinyl,
                vinylSide = player.currentMediaItem?.mediaMetadata?.extras?.getInt(VINYL_SIDE) ?: 0,
                vinylTurn = vinylTurn,
                cinema = cinema,
                onToggleCinema = { cinema = !cinema },
                meter = playerMeter.takeIf { audioDspConfig.audioMetersEnabled } ?: TvMeter.Off,
                onCycleMeter = if (audioDspConfig.audioMetersEnabled) {
                    { playerMeter = TvMeter.entries[(playerMeter.ordinal + 1) % TvMeter.entries.size] }
                } else null,
                onAudioCheck = { showAudioChecker = true },
                playbackNotice = playbackNotice,
                sleepRemainingMs = { sleepRemainingMs },
                onSleepTimer = { cycleSleepTimer() },
                onBack = { if (cinema) cinema = false else showNowPlaying = false },
                onQueue = { if (jamLive) showJam = true else showQueue = true },
                jamOrder = modesBeforeJam != null,
                onArtist = { viewingArtist = currentArtist; showNowPlaying = false },
                onSeekBy = { delta -> seekTo(player.currentPosition + delta) },
                onSeekTo = ::seekTo,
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
                        navigationFocus = navigationFocus,
                        modifier = Modifier.onFocusChanged { navigationHasFocus = it.hasFocus }.onPreviewKeyEvent { event ->
                            val browsingGrid = section == TvSection.Albums || section == TvSection.Discover ||
                                section == TvSection.Favorites || section == TvSection.Artists
                            if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionRight || !browsingGrid ||
                                openAlbum != null || openArtist != null || viewingPlaylist != null) false
                            else runCatching { contentEntry.requestFocus() }.isSuccess
                        },
                        section = section,
                        onSection = { target ->
                            section = target
                            viewingAlbum = null
                            viewingArtist = null
                            viewingPlaylist = null
                            lastOpenedAlbumId = null
                            lastOpenedArtist = null
                        },
                        onSettings = { showConnectionsDialog = true },
                        onJam = { showJam = true },
                        jamOpen = room != null,
                    )
                    val destination = openArtist ?: openAlbum?.id ?: section
                    val panelMotion = if (openAlbum != null && albumLayout == TvAlbumLayout.Records) Modifier
                        else Modifier.tvPanelMotion(destination)
                    Box(Modifier.weight(1f).fillMaxHeight().then(panelMotion)) {
                        when {
                            section == TvSection.Collection && !showNowPlaying -> if (shared == null) {
                                TvEmptyLibrary("Conecte a TV à biblioteca do Desktop para usar a coleção.", false, busy,
                                    sessionReady, onOpenConnections = ::openLibraryConnections)
                            } else {
                                val available = remember(desktopAlbums) { desktopAlbums.flatMap { it.tracks }.associateBy(DesktopTrack::id) }
                                val displayTracks = remember(available) { available.values.map { CollectionTrack(it.id, it.title, it.artist) } }
                                val displayAlbums = remember(desktopAlbums) { desktopAlbums.mapNotNull { album ->
                                    album.tracks.firstOrNull()?.albumEditionId?.let { edition ->
                                        CollectionAlbum(edition, album.title, album.artist, album.tracks.map(DesktopTrack::id))
                                    }
                                }.distinctBy(CollectionAlbum::id) }
                                val copies = desktopPlaylists?.entries.orEmpty().filterNot(DesktopPlaylist::smart).map {
                                    CollectionPlaylist(it.id, it.name, it.tracks.map(DesktopTrack::id))
                                }
                                SharedCollectionScreen(shared, displayTracks, displayAlbums, copies, onPlay = { ids, index, position ->
                                    if (available[ids.getOrNull(index)] != null) {
                                        setShuffle(false)
                                        val queue = ids.mapNotNull(available::get)
                                        playAlbum(DesktopAlbum("shared-collection", "Coleção", "", queue),
                                            ids.take(index).count(available::containsKey), position)
                                    }
                                }, onClose = { section = TvSection.Albums })
                            }
                            section == TvSection.Playlists && viewingArtist == null -> TvPlaylistsScreen(
                                playlists = desktopPlaylists,
                                selectedId = viewingPlaylist,
                                currentTrackId = currentTrack?.id,
                                busy = busy,
                                canRefresh = libraryOrigin.isNotBlank() && accountEmail.isNotBlank(),
                                connectionError = if (connectionError) connectionMessage else null,
                                onSelect = { viewingPlaylist = it },
                                onRefresh = ::refreshLibrary,
                                onPlay = { playlist, index ->
                                    setShuffle(false)
                                    playAlbum(DesktopAlbum("playlist:${playlist.id}", playlist.name, "", playlist.tracks), index)
                                },
                            )
                            section == TvSection.Replay -> TvReplayScreen(
                                summary = accountReplay?.summary?.takeIf { accountReplay?.enabled == true && !localReplay } ?: remember(listeningHistoryRevision, replayYear) {
                                    buildTvReplay(listeningHistory.read(), replayYear)
                                },
                                year = replayYear,
                                onYearChange = { replayYear = it },
                                accountHistory = accountReplay?.enabled == true && accountReplay?.summary != null && !localReplay,
                                onToggleHistory = if (accountReplay?.enabled == true) { { localReplay = !localReplay } } else null,
                            )
                            albums.isEmpty() -> TvEmptyLibrary(
                                message = connectionMessage,
                                isError = connectionError,
                                busy = busy,
                                ready = sessionReady,
                                onOpenConnections = ::openLibraryConnections,
                            )
                            openArtist != null -> TvArtistScreen(
                                artist = openArtist,
                                albums = artistEntries.firstOrNull { it.name.equals(openArtist.trim(), ignoreCase = true) }?.albums.orEmpty(),
                                info = artistInfo,
                                loading = artistInfoLoading,
                                origin = libraryOrigin,
                                token = coverGrantToken,
                                repository = desktopRepository,
                                currentTrackId = currentTrack?.id,
                                onAlbum = { viewingAlbum = it; viewingArtist = null },
                                onTrack = { album, index -> viewingArtist = null; viewingAlbum = album; playAlbum(album, index) },
                            )
                            openAlbum != null -> TvAlbumDetailScreen(
                                album = openAlbum,
                                origin = libraryOrigin,
                                token = coverGrantToken,
                                repository = desktopRepository,
                                recordSleeve = albumLayout == TvAlbumLayout.Records,
                                currentTrackId = currentTrack?.id,
                                busy = busy,
                                onPlayAll = { setShuffle(false); playAlbum(openAlbum) },
                                onPlaySides = { split -> setShuffle(false); playAlbum(openAlbum, vinylSplit = split) },
                                onShuffle = { setShuffle(true); playAlbum(openAlbum, kotlin.random.Random.nextInt(openAlbum.tracks.size)) },
                                onPlayTrack = { index -> playAlbum(openAlbum, index) },
                                onArtist = { viewingArtist = openAlbum.artist },
                                isFavorite = openAlbum.id in resolvedFavoriteIds,
                                onToggleFavorite = { toggleFavorite(openAlbum) },
                                onPlayPhone = mergedCatalog?.phoneCopies?.get(openAlbum.id)?.let { copy ->
                                    { setShuffle(false); playAlbum(copy) }
                                },
                            )
                            section == TvSection.Artists -> TvArtistsScreen(
                                artists = artistEntries,
                                origin = libraryOrigin,
                                token = coverGrantToken,
                                repository = desktopRepository,
                                gridState = artistGridState,
                                restoreArtist = lastOpenedArtist,
                                onFocusRestored = { lastOpenedArtist = null },
                                onOpen = { entry -> lastOpenedArtist = entry.name; viewingArtist = entry.name },
                                contentEntry = contentEntry,
                            )
                            section == TvSection.Discover -> browseState.SaveableStateProvider("discover") { TvAlbumsScreen(
                                albums = discoverAlbums,
                                browseCache = discoverBrowse,
                                origin = libraryOrigin, token = coverGrantToken, repository = desktopRepository,
                                gridState = discoverGridState, restoreAlbumId = lastOpenedAlbumId,
                                onFocusRestored = { lastOpenedAlbumId = null },
                                busy = busy, canRefresh = false, statusMessage = null, statusIsError = false,
                                onOpen = { lastOpenedAlbumId = it.id; viewingAlbum = it },
                                onShuffleAll = { playShuffled() }, onRefresh = {},
                                headerTitle = "Descobrir", showActions = false,
                                dailyAlbum = dailyAlbum,
                                onPlayDailyAlbum = { dailyAlbum?.let { setShuffle(false); playAlbum(it) } },
                                onNavigateSidebar = { navigationFocus.requestFocus() },
                                contentEntry = contentEntry,
                                albumLayout = albumLayout,
                            ) }
                            section == TvSection.Favorites -> browseState.SaveableStateProvider("favorites") { TvAlbumsScreen(
                                albums = favoriteAlbums,
                                browseCache = favoritesBrowse,
                                origin = libraryOrigin,
                                token = coverGrantToken,
                                repository = desktopRepository,
                                gridState = favoritesGridState,
                                restoreAlbumId = lastOpenedAlbumId,
                                onFocusRestored = { lastOpenedAlbumId = null },
                                busy = busy,
                                canRefresh = false,
                                statusMessage = null,
                                statusIsError = false,
                                onOpen = { lastOpenedAlbumId = it.id; viewingAlbum = it },
                                onShuffleAll = { playShuffled() },
                                onRefresh = {},
                                onNavigateSidebar = { navigationFocus.requestFocus() },
                                contentEntry = contentEntry,
                                albumLayout = albumLayout,
                                headerTitle = "Favoritos",
                                emptyMessage = "Marque a estrela de um álbum para guardá-lo aqui.",
                                showActions = false,
                            ) }
                            else -> browseState.SaveableStateProvider("albums") { TvAlbumsScreen(
                                albums = albums,
                                browseCache = albumBrowse,
                                origin = libraryOrigin,
                                token = coverGrantToken,
                                repository = desktopRepository,
                                gridState = albumGridState,
                                restoreAlbumId = lastOpenedAlbumId,
                                onFocusRestored = { lastOpenedAlbumId = null },
                                busy = busy,
                                canRefresh = libraryOrigin.isNotBlank() && accountEmail.isNotBlank(),
                                statusMessage = statusMessage,
                                statusIsError = connectionError,
                                onOpen = { lastOpenedAlbumId = it.id; viewingAlbum = it },
                                onShuffleAll = { playShuffled() },
                                onRefresh = { refreshLibrary() },
                                onNavigateSidebar = { navigationFocus.requestFocus() },
                                contentEntry = contentEntry,
                                albumLayout = albumLayout,
                            ) }
                        }
                    }
                }
                if (hasQueue) {
                    TvPlayerBar(
                        title = currentTitle,
                        artist = currentArtist,
                        cover = playerCover,
                        playing = playing,
                        positionMs = { playerPositionMs },
                        durationMs = { playerDurationMs },
                        onOpen = { showNowPlaying = true },
                        onPrevious = { player.seekToPreviousMediaItem() },
                        onPlayPause = { togglePlayPause() },
                        onNext = { player.seekToNextMediaItem() },

                    )
                }
            }
        }
        if (showAmbient) {
            TvAmbientScreen(title = currentTitle, artist = currentArtist, cover = playerCover, accent = albumAccent)
        }
        playbackNotice?.takeIf { !showNowPlaying && !showAmbient && !showQueue }?.let { notice ->
            TvPill(notice.message, Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp))
        }
    }

    val settingsDialogHeight = when (settingsCategory) {
        "Letras" -> 350
        "Aparência" -> 500
        "Reprodução" -> 410
        "Áudio" -> 500
        "Backup" -> 410
        "Sobre e atualizações" -> 500
        "Conexões" -> 490
        else -> 380 // QR abre uma tela própria; a página de conta só precisa do endereço e do pareamento.
    }

    if (showJam) {
        TvJamDialog(jam, serverAddress, jamReady, jamLive, nowPlaying,
            onOpen = {
                if (collectionHost != null && collectionGrant != null) scope.launch { jam.open(collectionHost, collectionGrant) }
            },
            phoneName = phoneCatalog?.source?.name?.takeIf { jamPhone != null },
            onOpenPhone = { jamPhone?.let { library -> scope.launch { jam.open(library.id, library.grantId) } } },
            onStart = startJam@{
                val current = jam.room ?: return@startJam
                val items = jam.pending.mapNotNull { jamItem(current.id, it) }
                if (items.isEmpty()) return@startJam
                if (modesBeforeJam == null) modesBeforeJam = player.shuffleModeEnabled to player.repeatMode
                player.setMediaItems(items, 0, 0L)
                player.shuffleModeEnabled = false
                player.repeatMode = Player.REPEAT_MODE_OFF
                jam.markCurrent(current.id, items.first().mediaMetadata.extras?.getString(JAM_ENTRY))
                player.prepare()
                player.play()
                showJam = false
                showNowPlaying = true
            },
            onManage = { action, entry, direction -> scope.launch { jam.manage(action, entry, direction) } },
            onDismiss = { showJam = false },
        )
    }

    if (showConnectionsDialog) {
        Dialog(
            onDismissRequest = { showConnectionsDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val categoryFocus = remember { FocusRequester() }
            RequestFocusOnShow(categoryFocus)
            androidx.compose.material3.Surface(
                modifier = Modifier.fillMaxWidth(0.88f).widthIn(max = 920.dp).height(settingsDialogHeight.dp),
                shape = RoundedCornerShape(18.dp),
                color = Panel,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.border),
                shadowElevation = 24.dp,
            ) {
                Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.mipmap.ic_launcher), "Cobre", Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)))
                        Column(Modifier.weight(1f).padding(start = 9.dp)) {
                            Text("Preferências", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("Ajustes de reprodução e conexão", color = Muted, fontSize = 10.sp)
                        }
                        TvIconButton(TvIcon.Close, "Fechar preferências", { showConnectionsDialog = false }, size = 30.dp, iconSize = 14.dp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.width(166.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("EXPERIÊNCIA", color = Copper2, fontSize = 8.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 8.dp, top = 3.dp, bottom = 1.dp))
                            TvSettingsNavItem(TvIcon.Palette, "Aparência", settingsCategory == "Aparência", categoryFocus) { settingsCategory = "Aparência" }
                            TvSettingsNavItem(TvIcon.NowPlaying, "Reprodução", settingsCategory == "Reprodução", categoryFocus) { settingsCategory = "Reprodução" }
                            TvSettingsNavItem(TvIcon.SignalPath, "Áudio", settingsCategory == "Áudio", categoryFocus) { settingsCategory = "Áudio" }
                            TvSettingsNavItem(TvIcon.Lyrics, "Letras", settingsCategory == "Letras", categoryFocus) { settingsCategory = "Letras" }
                            Text("CONEXÃO", color = Copper2, fontSize = 8.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 1.dp))
                            TvSettingsNavItem(TvIcon.Computer, "Conexões", settingsCategory == "Conexões", categoryFocus) { settingsCategory = "Conexões" }
                            TvSettingsNavItem(TvIcon.Replay, "Replay e Last.fm", settingsCategory == "Replay e Last.fm", categoryFocus) { settingsCategory = "Replay e Last.fm" }
                            Text("APLICATIVO", color = Copper2, fontSize = 8.sp, letterSpacing = 1.sp, modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 1.dp))
                            TvSettingsNavItem(TvIcon.Backup, "Backup", settingsCategory == "Backup", categoryFocus) { settingsCategory = "Backup" }
                            TvSettingsNavItem(TvIcon.Info, "Sobre e atualizações", settingsCategory == "Sobre e atualizações", categoryFocus) { settingsCategory = "Sobre e atualizações" }
                        }
                        Column(
                            Modifier.weight(1f).fillMaxHeight().verticalScroll(androidx.compose.runtime.key(settingsCategory) { rememberScrollState() }),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                        if (settingsCategory == "Aparência") {
                        ConnectionSection("", "Aparência", icon = TvIcon.Palette) {
                            Text("Tema", color = Muted, fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvButton(if (isLight) "Tema escuro" else "Tema claro", onToggleTheme, icon = TvIcon.Palette, compact = true)
                            }
                            Text("Visual dos álbuns", color = Muted, fontSize = 10.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                lazyItems(TvAlbumLayout.entries, key = { it.key }) { layout ->
                                    TvButton(layout.label, { setAlbumLayout(layout) }, compact = true, active = albumLayout == layout)
                                }
                            }
                            Text("Fundo", color = Muted, fontSize = 10.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                lazyItems(TvBackgroundChoices) { (key, label) ->
                                    TvButton(label, { onBackground(key) }, compact = true, active = backgroundMode == key)
                                }
                            }
                            Text("Cor de destaque", color = Muted, fontSize = 10.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                lazyItems(TvAccentChoices) { (key, label) ->
                                    TvButton(label, { onAccent(key) }, compact = true, active = accentMode == key)
                                }
                            }
                        }
                        ConnectionSection("", "Fonte e leitura", icon = TvIcon.Info) {
                            Text("Estilo da fonte", color = Muted, fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("system" to "Sistema", "serif" to "Serif", "mono" to "Mono").forEach { (key, label) ->
                                    TvButton(label, onClick = { onFontFamily(key) }, compact = true, active = fontFamilyKey == key)
                                }
                            }
                            Text("Tamanho · ${(fontScale * 100f).toInt()}%", color = Muted, fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1f to "100%", 1.1f to "110%", 1.2f to "120%").forEach { (scale, label) ->
                                    TvButton(label, onClick = { onFontScale(scale) }, compact = true, active = fontScale == scale)
                                }
                            }
                            Text("Cor principal", color = Muted, fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("default" to "Automática", "contrast" to "Contraste", "copper" to "Cobre").forEach { (key, label) ->
                                    TvButton(label, onClick = { onTextColor(key) }, compact = true, active = textColorMode == key)
                                }
                            }
                            Text("A cor automática mantém contraste no tema claro e no escuro.", color = Muted, fontSize = 9.sp)
                        }
                        }

                        if (settingsCategory == "Reprodução") {
                            ConnectionSection("", "Reprodução", icon = TvIcon.NowPlaying) {
                                TvButton(if (playerVinyl) "Visual · Vinil" else "Visual · Capa", ::togglePlayerVinyl,
                                    icon = TvIcon.Vinyl, compact = true)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TvButton("Aleatório", { shuffleEnabled = !shuffleEnabled; player.shuffleModeEnabled = shuffleEnabled }, icon = TvIcon.Shuffle, compact = true, active = shuffleEnabled)
                                    TvButton("Repetição · " + when (repeatMode) {
                                        Player.REPEAT_MODE_ALL -> "fila"
                                        Player.REPEAT_MODE_ONE -> "faixa"
                                        else -> "desligada"
                                    }, onClick = {
                                        repeatMode = when (repeatMode) {
                                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                            else -> Player.REPEAT_MODE_OFF
                                        }
                                        player.repeatMode = repeatMode
                                    }, icon = TvIcon.Repeat, compact = true, active = repeatMode != Player.REPEAT_MODE_OFF)
                                }
                            }
                            ConnectionSection("", "Modo ambiente", icon = TvIcon.Vinyl) {
                                TvButton(if (keepScreenAwake) "Manter tela ligada · ativo" else "Manter tela ligada", onClick = {
                                    keepScreenAwake = !keepScreenAwake
                                    settingsPrefs.edit().putBoolean("keep-screen-awake", keepScreenAwake).apply()
                                }, icon = TvIcon.Cinema, compact = true, active = keepScreenAwake)
                                Text(if (keepScreenAwake) "Mantém esta tela visível enquanto o Cobre estiver aberto."
                                    else "Move a capa durante períodos de inatividade. Qualquer botão retorna ao app.",
                                    color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                                if (!keepScreenAwake) Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TvButton(if (ambientEnabled) "Ativado" else "Desativado", onClick = {
                                        ambientEnabled = !ambientEnabled
                                        settingsPrefs.edit().putBoolean("ambient-enabled", ambientEnabled).apply()
                                    }, compact = true, active = ambientEnabled)
                                    if (ambientEnabled) Text("Iniciar após", color = Muted, fontSize = 10.sp)
                                    if (ambientEnabled) listOf(2, 5, 10).forEach { minutes ->
                                        TvButton("${minutes} min", onClick = {
                                            ambientDelayMinutes = minutes
                                            settingsPrefs.edit().putInt("ambient-delay-minutes", minutes).apply()
                                        }, compact = true, active = ambientDelayMinutes == minutes)
                                    }
                                }
                            }
                        }

                        if (settingsCategory == "Áudio") {
                            ConnectionSection("1", "Caminho do sinal", icon = TvIcon.SignalPath) {
                                TvButton("Diagnóstico de áudio", onClick = {
                                    showConnectionsDialog = false
                                    showAudioChecker = true
                                }, icon = TvIcon.SignalPath, compact = true)
                                Text("Fonte → decodificador da TV → processamento PCM opcional → saída detectada", color = TextPrimary, fontSize = 11.sp, lineHeight = 15.sp)
                                Text("Gapless é automático quando o arquivo fornece metadados de atraso e preenchimento. A taxa de saída é negociada pelo Android e pelo receiver; o Cobre não força oversampling.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                            }
                            ConnectionSection("2", "Equalizador paramétrico", icon = TvIcon.NowPlaying) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TvButton(if (audioDspConfig.equalizerEnabled) "Ligado" else "Desligado", onClick = {
                                        audioDspConfig = audioDspConfig.copy(equalizerEnabled = !audioDspConfig.equalizerEnabled)
                                        audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                    }, compact = true, active = audioDspConfig.equalizerEnabled)
                                    TvButton("16 bandas", onClick = {
                                        audioDspConfig = audioDspConfig.copy(bandCount = 16)
                                        selectedEqBand = selectedEqBand.coerceAtMost(15)
                                        audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                    }, compact = true, active = audioDspConfig.bandCount == 16)
                                    TvButton("32 bandas", onClick = {
                                        audioDspConfig = audioDspConfig.copy(bandCount = 32)
                                        audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                    }, compact = true, active = audioDspConfig.bandCount == 32)
                                }
                                val eqSlot = audioDspConfig.slotForBand(selectedEqBand)
                                val currentFrequency = audioDspConfig.frequenciesHz[eqSlot]
                                val currentGain = audioDspConfig.gainsDb[eqSlot]
                                val currentQ = audioDspConfig.qValues[eqSlot]
                                Text(
                                    "Banda ${selectedEqBand + 1}/${audioDspConfig.bandCount} · ${formatAudioFrequency(currentFrequency)} · ${currentGain.toInt()} dB · Q ${String.format(java.util.Locale.ROOT, "%.2f", currentQ)}",
                                    color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TvButton("◀ Banda", onClick = { selectedEqBand = (selectedEqBand - 1).coerceAtLeast(0) }, compact = true, enabled = selectedEqBand > 0)
                                    TvButton("Banda ▶", onClick = { selectedEqBand = (selectedEqBand + 1).coerceAtMost(audioDspConfig.bandCount - 1) }, compact = true, enabled = selectedEqBand < audioDspConfig.bandCount - 1)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TvButton("Frequência −", onClick = {
                                        val values = audioDspConfig.frequenciesHz.toMutableList()
                                        values[eqSlot] = (values[eqSlot] / 1.0594631f).coerceAtLeast(20f)
                                        audioDspConfig = audioDspConfig.copy(frequenciesHz = values)
                                        audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                    }, compact = true)
                                    TvButton("Frequência +", onClick = {
                                        val values = audioDspConfig.frequenciesHz.toMutableList()
                                        values[eqSlot] = (values[eqSlot] * 1.0594631f).coerceAtMost(20_000f)
                                        audioDspConfig = audioDspConfig.copy(frequenciesHz = values)
                                        audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                    }, compact = true)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TvButton("− 1 dB", onClick = {
                                        val values = audioDspConfig.gainsDb.toMutableList()
                                        values[eqSlot] = (values[eqSlot] - 1f).coerceAtLeast(-9f)
                                        audioDspConfig = audioDspConfig.copy(gainsDb = values)
                                        audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                    }, compact = true)
                                    TvButton("+ 1 dB", onClick = {
                                        val values = audioDspConfig.gainsDb.toMutableList()
                                        values[eqSlot] = (values[eqSlot] + 1f).coerceAtMost(9f)
                                        audioDspConfig = audioDspConfig.copy(gainsDb = values)
                                        audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                    }, compact = true)
                                    TvButton("Q mais estreito", onClick = {
                                        val values = audioDspConfig.qValues.toMutableList()
                                        values[eqSlot] = (values[eqSlot] * 1.25f).coerceAtMost(4f)
                                        audioDspConfig = audioDspConfig.copy(qValues = values)
                                        audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                    }, compact = true)
                                    TvButton("Q mais amplo", onClick = {
                                        val values = audioDspConfig.qValues.toMutableList()
                                        values[eqSlot] = (values[eqSlot] / 1.25f).coerceAtLeast(0.35f)
                                        audioDspConfig = audioDspConfig.copy(qValues = values)
                                        audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                    }, compact = true)
                                }
                                Text("Cada banda tem frequência central, ganho e largura Q próprios. Ganho ajustável de −9 a +9 dB.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                            }
                            ConnectionSection("3", "Crossfeed para fones", icon = TvIcon.SignalPath) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0 to "Desligado", 1 to "Leve", 2 to "Médio").forEach { (level, label) ->
                                        TvButton(label, onClick = {
                                            audioDspConfig = audioDspConfig.copy(crossfeedLevel = level)
                                            audioDspMessage = "Ajustes pendentes. Toque em Aplicar para atualizar o áudio."
                                        }, compact = true, active = audioDspConfig.crossfeedLevel == level)
                                    }
                                }
                                Text("Mistura uma pequena parte dos canais para uma escuta mais natural em fones estéreo.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                            }
                            ConnectionSection("", "ReplayGain e medidores", icon = TvIcon.Replay) {
                                TvButton("ReplayGain · ${audioDspConfig.replayGainMode.label}", onClick = {
                                    val modes = TvReplayGainMode.entries
                                    applyAudioDsp(audioDspConfig.copy(replayGainMode = modes[(audioDspConfig.replayGainMode.ordinal + 1) % modes.size]))
                                }, icon = TvIcon.SignalPath, compact = true)
                                TvButton(if (audioDspConfig.audioMetersEnabled) "Medidores PCM ligados" else "Medidores PCM desligados",
                                    onClick = { applyAudioDsp(audioDspConfig.copy(audioMetersEnabled = !audioDspConfig.audioMetersEnabled)) },
                                    icon = TvIcon.Replay, compact = true, active = audioDspConfig.audioMetersEnabled)
                                Text("ReplayGain usa as tags da faixa ou do álbum. VU e espectro leem o PCM; no passthrough ficam sem leitura.",
                                    color = Muted, fontSize = 10.sp)
                            }
                            ConnectionSection("4", "Aplicar", icon = TvIcon.Refresh) {
                                Text("O Cobre reconfigura o player e retoma a fila no ponto atual. EQ e crossfeed são aplicados a PCM; com ambos desligados, o caminho original, inclusive passthrough/offload quando disponível, fica livre.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                                TvButton("Aplicar processamento", onClick = { applyAudioDsp(audioDspConfig) }, icon = TvIcon.Refresh, compact = true, primary = true)
                                if (audioDspMessage.isNotBlank()) Text(audioDspMessage, color = Copper2, fontSize = 10.sp, lineHeight = 14.sp)
                            }
                        }

                        if (settingsCategory == "Letras") {
                            ConnectionSection("", "Letras", icon = TvIcon.Lyrics) {
                                Text("Busca letras sincronizadas no LRCLIB usando artista, faixa, álbum e duração. O áudio não é enviado.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                                TvButton(if (lookupLyrics) "Busca de letras ligada" else "Busca de letras desligada", onClick = {
                                    lookupLyrics = !lookupLyrics
                                    settingsPrefs.edit().putBoolean("lyrics-online", lookupLyrics).apply()
                                    if (!lookupLyrics) lyrics = null
                                }, icon = TvIcon.Lyrics, compact = true, active = lookupLyrics)
                                if (lookupLyrics) TvButton(if (showPlayerLyrics) "Mostrar letras no player" else "Letras ocultas no player",
                                    ::togglePlayerLyrics, icon = TvIcon.Lyrics, compact = true, active = showPlayerLyrics)
                            }
                        }

                        if (settingsCategory == "Replay e Last.fm") {
                            ConnectionSection("", "Histórico de reprodução", icon = TvIcon.Replay) {
                                if (accountEmail.isBlank()) TvButton("Entrar na Conta Cobre", { settingsCategory = "Conexões" }, icon = TvIcon.Artists, compact = true)
                                else TvReplayPreferences(accountReplay, replayError, idRepository::exchangeReplay) { state ->
                                    accountReplay = state
                                    replayRefresh++
                                }
                            }
                        }

                        if (settingsCategory == "Conexões") {
                        ConnectionSection("", "Conta Cobre", icon = TvIcon.Artists) {
                            if (accountEmail.isNotBlank()) Text(accountEmail, color = TextPrimary, fontSize = 12.sp)
                            networkStatus?.let { TvConnectionStatus("Rede da TV", it.label) }
                            if (serverAddress.isBlank() || showAdvancedConnection) {
                            OutlinedTextField(value = serverDraft, onValueChange = { serverDraft = it }, label = { Text("Cobre Server · rede local ou Tailscale", color = Muted, fontSize = 10.sp) }, placeholder = { Text("http://100.82.9.13", color = Muted, fontSize = 10.sp) }, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 14.sp), singleLine = true, modifier = Modifier.fillMaxWidth(), colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedLabelColor = Copper2, unfocusedLabelColor = Muted, focusedBorderColor = Copper2, unfocusedBorderColor = Muted.copy(alpha = .55f), cursorColor = Copper2))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                if (showAdvancedConnection) TvButton("Salvar e testar", onClick = {
                                    try {
                                        idRepository.saveServerUrl(serverDraft); serverAddress = idRepository.serverUrl
                                        scope.launch { runCatching { idRepository.checkServer() }.onSuccess { ok -> connectionMessage = if (ok) "Cobre Server conectado." else "O endereço não respondeu como Cobre Server."; connectionError = !ok }.onFailure { e -> connectionMessage = e.message ?: "Não foi possível alcançar o Server."; connectionError = true } }
                                    } catch (error: Exception) { connectionMessage = error.message ?: "Endereço inválido."; connectionError = true }
                                }, enabled = !busy, compact = true, icon = TvIcon.Refresh)
                                if (accountEmail.isBlank() || showAdvancedConnection) TvButton(if (accountEmail.isBlank()) "Vincular por QR" else "Vincular outra conta", onClick = {
                                    if (serverDraft.isBlank()) { connectionMessage = "Informe primeiro o endereço do Cobre Server."; connectionError = true }
                                    else scope.launch {
                                        busy = true
                                        try {
                                            idRepository.saveServerUrl(serverDraft); serverAddress = idRepository.serverUrl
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
                                }, enabled = !busy && serverDraft.isNotBlank(), compact = true, primary = true)
                            }
                        }
                        if (busy || connectionError) Text(connectionMessage, color = Copper2, fontSize = 12.sp)
                        if (accountEmail.isNotBlank()) {
                        ConnectionSection("", "Bibliotecas", icon = TvIcon.Albums) {
                            val computerName = desktopHosts.firstOrNull { it.id == idRepository.desktopHostId }?.name ?: "Computador"
                            TvConnectionStatus(computerName, when {
                                idRepository.desktopGrantId == null -> "Vincule um computador"
                                playbackNotice?.let { !it.phone && it.retrying && it.failure != PlaybackFailure.Output } == true -> "Reconectando…"
                                desktopLink == TvLibraryLink.Available -> if (TvNetworkEndpoint.usesTailscale(desktopAddress))
                                    "Disponível · VPN" else "Disponível · rede local"
                                else -> desktopLink.label(desktopAlbums.isNotEmpty())
                            })
                            TvConnectionStatus(phoneCatalog?.source?.name ?: "Celular", when {
                                phoneCatalog == null -> "Escolha um celular"
                                playbackNotice?.let { it.phone && it.retrying && it.failure != PlaybackFailure.Output } == true -> "Reconectando…"
                                else -> phoneLink.label(phoneAlbums.isNotEmpty())
                            })
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                TvButton("Atualizar bibliotecas", onClick = {
                                    connectionRefresh++
                                    if (idRepository.desktopGrantId != null || phoneCatalog != null) refreshLibrary()
                                }, enabled = !busy && !checkingPhoneSources, compact = true, icon = TvIcon.Refresh)
                                if (phoneCatalog != null) TvButton("Remover celular", { useComputer() }, enabled = !busy, compact = true, icon = TvIcon.Close)
                            }
                            if (phoneSources.isEmpty() && phoneSourceMessage.isNotBlank()) Text(phoneSourceMessage, color = Muted, fontSize = 12.sp)
                            phoneSources.filter { it.id != phoneCatalog?.source?.id || phoneLink == TvLibraryLink.Offline }.forEach { source ->
                                TvButton(if (source.id == phoneCatalog?.source?.id) "Reconectar · ${source.name}" else "Conectar · ${source.name}",
                                    onClick = { usePhone(source) }, enabled = !busy, modifier = Modifier.fillMaxWidth(), compact = true, icon = TvIcon.Computer)
                            }
                        }
                        ConnectionSection("", "Computadores", icon = TvIcon.Computer) {
                            if (nearbyDesktops.isEmpty() && desktopHosts.isEmpty())
                                Text("Nenhum computador encontrado. Abra o Cobre Desktop na mesma rede.", color = Muted, fontSize = 12.sp)
                            nearbyDesktops.filter { it.hostId != idRepository.desktopHostId || desktopLink != TvLibraryLink.Available }.forEach { nearby ->
                                TvButton("Conectar · ${nearby.name}", onClick = { connectDesktop(nearby.hostId, nearby.name, nearby.origin) },
                                    enabled = !busy, modifier = Modifier.fillMaxWidth(), compact = true, icon = TvIcon.Computer)
                            }
                            desktopHosts.filter { host -> nearbyDesktops.none { it.hostId == host.id } &&
                                (host.id != idRepository.desktopHostId || desktopLink != TvLibraryLink.Available) }.forEach { host ->
                                if (host.online && host.id == idRepository.desktopHostId && desktopAddress.isNotBlank()) {
                                    TvButton("Reconectar · ${host.name}", onClick = { connectDesktop(host.id, host.name, desktopAddress) },
                                        enabled = !busy, compact = true, icon = TvIcon.Computer)
                                } else TvConnectionStatus(host.name, if (host.online) "Disponível na conta" else "Offline")
                            }
                        }
                        ConnectionSection("", "Cobre Connect", icon = TvIcon.Computer) {
                            TvButton(if (showConnectHandoff) "Fechar transferência" else "Transferir reprodução",
                                onClick = { showConnectHandoff = !showConnectHandoff }, compact = true, icon = TvIcon.NowPlaying)
                            if (showConnectHandoff) ConnectHandoffPanel(idRepository::connectDevices, idRepository::sendHandoff) { label, enabled, action ->
                                TvButton(label, enabled = enabled, onClick = action, compact = true)
                            }
                        }
                        }
                        TvButton(if (showAdvancedConnection) "Ocultar opções avançadas" else "Opções avançadas",
                            onClick = { showAdvancedConnection = !showAdvancedConnection }, compact = true, active = showAdvancedConnection, icon = TvIcon.Info)
                        if (showAdvancedConnection) {
                        ConnectionSection("", "Fora de casa · Tailscale", icon = TvIcon.SignalPath) {
                                Text("Instale o Tailscale na TV e no computador e entre na mesma rede privada. Digite o IP 100.x ou nome MagicDNS do computador; não abra portas no roteador.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                OutlinedTextField(value = tailscaleHost, onValueChange = { tailscaleHost = it }, label = { Text("IP 100.x ou nome .ts.net", color = Muted, fontSize = 10.sp) }, placeholder = { Text("meu-pc.tailnet.ts.net", color = Muted, fontSize = 10.sp) }, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 14.sp), singleLine = true, modifier = Modifier.weight(1f), colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedLabelColor = Copper2, unfocusedLabelColor = Muted, focusedBorderColor = Copper2, unfocusedBorderColor = Muted.copy(alpha = .55f), cursorColor = Copper2))
                                TvButton("Usar Tailscale", onClick = {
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
                                                        loadDesktopCatalog(grant.token)
                                                    }.onSuccess { catalog ->
                                                        desktopAlbums = catalog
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
                                }, enabled = !busy, compact = true, icon = TvIcon.SignalPath, primary = true)
                            }
                        }

                        ConnectionSection("", "Endereço manual do Desktop", icon = TvIcon.Computer) {
                            OutlinedTextField(value = desktopDraft, onValueChange = { desktopDraft = it }, label = { Text("Endereço do Desktop") }, placeholder = { Text("http://100.82.9.13") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Text("A porta 8787 é adicionada automaticamente quando você informar só o IP.", color = Muted)
                            desktopHosts.filter { it.online }.forEach { host ->
                                TvButton("Conectar · ${host.name}", { connectDesktop(host.id, host.name, desktopDraft) },
                                    enabled = !busy && desktopDraft.isNotBlank(), compact = true)
                            }
                            if (desktopHosts.none { it.online }) Text("Abra o Cobre Desktop com a Conta Cobre conectada.", color = Muted, fontSize = 12.sp)
                        }
                        }
                        }

                        if (settingsCategory == "Sobre e atualizações") {
                            ConnectionSection("", "Atualizar Cobre", icon = TvIcon.Refresh) {
                                Text("Versão instalada · ${BuildConfig.VERSION_NAME}", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                TvUpdateControls(updateState)
                            }
                            ConnectionSection("", "Cobre TV", icon = TvIcon.Info) {
                                Text("Cache em disco · até 2 GB de capas, conforme o espaço livre, e até 160 MB para os catálogos do Desktop.", color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                            }
                            ConnectionSection("", "Sobre o projeto", icon = TvIcon.Artists) {
                                Text("Cobre TV é um projeto de Bruno C S Moraes, com contribuições de dilucas00. O app conecta a TV à biblioteca e ao áudio do Cobre Desktop.", color = TextPrimary)
                                Text("O código é proprietário e público para inspeção. Componentes de terceiros mantêm suas próprias licenças.", color = Muted)
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    TvButton("Projeto", onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/bruncosta077-boop/Cobre-TV"))) } }, compact = true, icon = TvIcon.Computer)
                                    TvButton("Licença do Cobre", onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/bruncosta077-boop/Cobre-TV/blob/main/LICENSE"))) } }, compact = true, icon = TvIcon.Info)
                                    TvButton("Licenças de terceiros", onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/bruncosta077-boop/Cobre-TV/blob/main/THIRD-PARTY-LICENSES.md"))) } }, compact = true, icon = TvIcon.Backup)
                                }
                            }
                            ConnectionSection("", "Novidades desta versão", icon = TvIcon.Replay) {
                                TvButton("Ver notas da versão instalada", onClick = { updateState.notes = BuildConfig.RELEASE_NOTES },
                                    compact = true, icon = TvIcon.Info)
                            }
                        }

                        if (settingsCategory == "Backup") {
                            ConnectionSection("", "Backup de preferências", icon = TvIcon.Backup) {
                                Text("Exporte ou restaure o tema, os efeitos visuais, reprodução, letras, endereços e favoritos. O arquivo fica onde você escolher.", color = TextPrimary)
                                Text("Senhas, sessões e tokens de acesso nunca são incluídos. Depois de apagar os dados do app, será necessário entrar no Cobre ID novamente.", color = Muted)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TvButton("Criar backup", onClick = {
                                        backupMessage = ""
                                        backupNextSection = null
                                        try {
                                            exportSettingsBackup.launch("cobre-tv-preferencias.json")
                                        } catch (_: android.content.ActivityNotFoundException) {
                                            backupMessage = "A TV não tem um seletor de arquivos para salvar o backup."
                                        }
                                    }, compact = true, icon = TvIcon.Backup)
                                    TvButton("Restaurar backup", onClick = {
                                        backupMessage = ""
                                        backupNextSection = null
                                        try {
                                            importSettingsBackup.launch(arrayOf("application/json", "text/*"))
                                        } catch (_: android.content.ActivityNotFoundException) {
                                            backupMessage = "A TV não tem um seletor de arquivos para abrir o backup."
                                        }
                                    }, compact = true, primary = true, icon = TvIcon.Refresh)
                                }
                                if (backupMessage.isNotBlank()) Text(backupMessage, color = TextPrimary, fontSize = 13.sp)
                                backupNextSection?.let { section ->
                                    TvButton("Abrir Conexões",
                                        onClick = { settingsCategory = section }, compact = true,
                                        icon = TvIcon.Computer)
                                }
                            }
                        }
                        }
                    }
                }
            }
        }
    }

    updateState.notes?.let { TvUpdateNotesDialog(BuildConfig.VERSION_NAME, it, updateState::dismissNotes) }
    if (updateState.notes == null && !showConnectionsDialog && !showAudioChecker && !showQueue &&
        !showAmbient && !busy && pairingChallenge == null) {
        updateState.notice?.let { update ->
            TvUpdateAvailableDialog(update.version, onOpen = {
                updateState.markNoticeShown(update.version)
                settingsCategory = "Sobre e atualizações"
                showConnectionsDialog = true
            }, onDismiss = { updateState.markNoticeShown(update.version) })
        }
    }

    if (showAudioChecker) {
        val outputs by produceState(Triple("Aguardando Android", "ROTA", null as Boolean?) to emptyList<String>(), context) {
            while (isActive) {
                value = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    readTvAudioOutput(context) to runCatching { hdmiAudioCapabilities(context) }.getOrDefault(emptyList())
                }
                delay(1_500L)
            }
        }
        val (outputName, outputLabel, outputAvailable) = outputs.first
        var testingTone by remember { mutableStateOf(false) }
        var toneMessage by remember { mutableStateOf<String?>(null) }
        val sound = player.currentMediaItem
        val scheme = sound?.localConfiguration?.uri?.scheme
        TvAudioChecker(
            report = TvAudioReport(
                outputName = outputName,
                outputLabel = outputLabel,
                outputAvailable = outputAvailable,
                stream = streamMeasurement.takeIf { scheme == "http" || scheme == "https" },
                playing = playing,
                playbackState = playbackState,
                track = currentTrack,
                processingDescription = audioDspConfig.signalSummary(),
                sourceStream = CobrePlaybackService.streamAudio(sound),
                playerInput = CobrePlaybackService.audioInput(sound),
                openedAudio = CobrePlaybackService.openedAudio(),
                hasTrack = sound != null,
                sourceName = when (scheme) {
                    TV_PHONE_SCHEME -> "Celular"
                    "http", "https" -> "Computador"
                    else -> null
                },
                notice = playbackNotice,
                hdmiCapabilities = outputs.second,
            ),
            toneMessage = toneMessage,
            testingTone = testingTone,
            onDismiss = { showAudioChecker = false },
            onRetry = if (playbackNotice?.retrying == false) ({ togglePlayPause() }) else null,
            onTestTone = {
                testingTone = true
                toneMessage = "Enviando bip…"
                scope.launch {
                    val resumePlayback = player.isPlaying
                    val original = player.currentMediaItem
                    val index = player.currentMediaItemIndex
                    if (resumePlayback) player.pause()
                    try {
                        val route = testTvAudioRoute()
                        toneMessage = route?.let { "Bip enviado por $it" } ?: "Bip enviado · o Android não identificou a rota."
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        toneMessage = "O Android não conseguiu iniciar o bip. Confira a saída selecionada."
                    } finally {
                        testingTone = false
                        if (resumePlayback && player.currentMediaItem == original && player.currentMediaItemIndex == index) player.play()
                    }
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
private fun TvSettingsNavItem(icon: TvIcon, text: String, selected: Boolean, categoryFocus: FocusRequester, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(34.dp)
            .then(if (selected) Modifier.focusRequester(categoryFocus) else Modifier)
            .tvClickable(RoundedCornerShape(11.dp), focusedScale = 1.015f, ringWidth = 2.dp, onClick = onClick)
            .background(if (selected) PanelHi else Color.Transparent)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvIconView(icon, if (selected) Copper2 else Muted, 15.dp)
        Text(
            text, color = if (selected) TextPrimary else Muted, fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 7.dp),
        )
    }
}

@Composable
private fun ConnectionSection(number: String, title: String, icon: TvIcon? = null, content: @Composable ColumnScope.() -> Unit) {
    androidx.compose.material3.Surface(
        color = Panel, shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.border),
    ) {
        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                when {
                    number.isNotBlank() -> Box(Modifier.size(25.dp).clip(CircleShape).background(Copper.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                        Text(number, color = Copper2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    icon != null -> TvIconView(icon, Copper2, 17.dp)
                }
                Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            androidx.compose.material3.ProvideTextStyle(androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 14.sp)) {
                content()
            }
        }
    }
}

private enum class TvLibraryLink {
    Unchecked, Checking, Available, Offline, Authorization;

    fun label(hasCache: Boolean): String = when (this) {
        Unchecked -> if (hasCache) "Biblioteca salva" else "Aguardando verificação"
        Checking -> "Verificando conexão…"
        Available -> "Disponível"
        Offline -> if (hasCache) "Offline · biblioteca salva" else "Offline"
        Authorization -> "Precisa de autorização"
    }
}

@Composable
private fun TvConnectionStatus(name: String, status: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(status, color = if (status.startsWith("Disponível")) Copper2 else Muted, fontSize = 12.sp)
    }
}

@Composable
internal fun TvPairingQrImage(payload: String?, modifier: Modifier = Modifier, description: String = "QR temporário para vincular o Cobre TV") {
    val bitmap = remember(payload) {
        payload?.let { value -> runCatching {
            val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(value, com.google.zxing.BarcodeFormat.QR_CODE, 480, 480)
            android.graphics.Bitmap.createBitmap(480, 480, android.graphics.Bitmap.Config.ARGB_8888).also { image ->
                for (y in 0 until 480) for (x in 0 until 480) image.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }.getOrNull() }
    }
    androidx.compose.material3.Surface(color = Color.White, shape = RoundedCornerShape(16.dp), modifier = modifier) {
        if (bitmap != null) Image(bitmap.asImageBitmap(), description, Modifier.fillMaxSize().padding(10.dp))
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
