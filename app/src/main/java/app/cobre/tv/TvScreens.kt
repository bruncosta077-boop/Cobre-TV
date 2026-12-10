Warning: truncated output (original token count: 22152)
Total output lines: 1611

package app.cobre.tv

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.itemsIndexed as listItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class TvSection { Albums, Artists, Favorites, Playlists, Collection, Discover, Replay }
internal enum class AlbumSort(val label: String) {
    Artist("Artista A–Z · lançamento"), Year("Ano de lançamento"), Title("Título A–Z"), Decade("Décadas"),
}

internal data class TvQueueEntry(
    val key: String, val index: Int, val title: String, val artist: String, val album: String, val isCurrent: Boolean,
)

internal val ErrorColor = Color(0xFFE58B78)

internal fun plural(count: Int, one: String, many: String): String = "$count ${if (count == 1) one else many}"

/** Pede foco para [requester] logo depois que a tela aparece (o controle remoto precisa de um ponto de partida). */
@Composable
internal fun RequestFocusOnShow(requester: FocusRequester, key: Any? = Unit) {
    LaunchedEffect(key) {
        withFrameNanos { }
        runCatching { requester.requestFocus() }
    }
}

// =============================================================================================
// Barra lateral (mesma organização do Cobre Desktop)
// =============================================================================================
@Composable
internal fun TvSidebar(
    section: TvSection,
    onSection: (TvSection) -> Unit,
    onSettings: () -> Unit,
    onJam: () -> Unit,
    jamOpen: Boolean,
    navigationFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.focusGroup().width(160.dp).fillMaxHeight().clip(shape).background(Panel).border(1.dp, Hairline, shape)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.padding(start = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            CobreBrandIcon(28.dp)
            Text("Cobre", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 9.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SidebarItem(TvIcon.Albums, "Álbuns", section == TvSection.Albums, modifier = if (section == TvSection.Albums) Modifier.focusRequester(navigationFocus) else Modifier) { onSection(TvSection.Albums) }
            SidebarItem(TvIcon.Artists, "Artistas", section == TvSection.Artists, modifier = if (section == TvSection.Artists) Modifier.focusRequester(navigationFocus) else Modifier) { onSection(TvSection.Artists) }
            SidebarItem(TvIcon.Star, "Favoritos", section == TvSection.Favorites, modifier = if (section == TvSection.Favorites) Modifier.focusRequester(navigationFocus) else Modifier) { onSection(TvSection.Favorites) }
            SidebarItem(TvIcon.Playlist, "Playlists", section == TvSection.Playlists, modifier = if (section == TvSection.Playlists) Modifier.focusRequester(navigationFocus) else Modifier) { onSection(TvSection.Playlists) }
            SidebarItem(TvIcon.Star, "Coleção Cobre ID", section == TvSection.Collection, modifier = if (section == TvSection.Collection) Modifier.focusRequester(navigationFocus) else Modifier) { onSection(TvSection.Collection) }
            SidebarItem(TvIcon.Replay, "Cobre Replay", section == TvSection.Replay, modifier = if (section == TvSection.Replay) Modifier.focusRequester(navigationFocus) else Modifier) { onSection(TvSection.Replay) }
            SidebarItem(TvIcon.Albums, "Descobrir", section == TvSection.Discover, modifier = if (section == TvSection.Discover) Modifier.focusRequester(navigationFocus) else Modifier) { onSection(TvSection.Discover) }
        }
        SidebarItem(TvIcon.Playlist, "Cobre Jam", jamOpen, onClick = onJam)
        SidebarItem(TvIcon.Settings, "Configurações", false, onClick = onSettings)
    }
}

@Composable
private fun SidebarItem(icon: TvIcon, label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(34.dp)
            .tvClickable(RoundedCornerShape(14.dp), focusedScale = 1.01f, ringWidth = 2.dp, onClick = onClick)
            .background(if (selected) PanelHi else Color.Transparent)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvIconView(icon, if (selected) Copper else Muted, 18.dp)
        Text(
            label, color = if (selected) TextPrimary else Muted, fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp),
        )
    }
}

// =============================================================================================
// Capas
// =============================================================================================
@Composable
internal fun TvCover(
    trackId: Int,
    fallback: String,
    origin: String,
    token: String,
    repository: DesktopLibraryRepository,
    shape: Shape,
    modifier: Modifier = Modifier,
    thumbnail: Boolean = false,
) {
    val size = if (thumbnail) CoverSize.Thumb else CoverSize.Full
    val revisions by repository.coverRevisions.collectAsState()
    val address = repository.coverOrigin(origin, trackId)
    val revision = revisions?.takeIf { it.first == revisionOrigin(address) }?.second?.get(trackId)
    key(address, trackId, size, revision) {
        val cached = remember { repository.peekCover(origin, trackId, size) }
        val preview = remember { if (thumbnail) null else repository.peekCover(origin, trackId, CoverSize.Thumb) }
        val bitmap by produceState(cached, token, repository) {
            if (value == null) value = repository.loadCover(origin, trackId, token, size)
        }
        val visibleBitmap = bitmap ?: preview
        val image = remember(visibleBitmap) { visibleBitmap?.asImageBitmap() }
        Box(modifier.clip(shape).background(PanelHi), contentAlignment = Alignment.Center) {
            if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(fallback.take(1).uppercase(), color = Muted, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CoverGridItem(
    trackId: Int,
    title: String,
    subtitle: String,
    origin: String,
    token: String,
    repository: DesktopLibraryRepository,
    restoreFocus: Boolean,
    onFocusRestored: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverShape: Shape = CircleShape,
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(restoreFocus) {
        if (restoreFocus) {
            withFrameNanos { }
            if (runCatching { requester.requestFocus() }.isSuccess) onFocusRestored()
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        TvCover(
            trackId, title, origin, token, repository, coverShape,
            modifier.size(110.dp).semantics { contentDescription = "$title, $subtitle" }.focusRequester(requester).tvClickable(coverShape, focusedScale = 1.04f, onClick = onClick),
            thumbnail = true,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Text(
            subtitle, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }
}

// =============================================================================================
// Biblioteca: álbuns e artistas
// =============================================================================================
@Composable
internal fun TvAlbumsScreen(
    albums: List<DesktopAlbum>,
    browseCache: TvBrowseCache,
    origin: String,
    token: String,
    repository: DesktopLibraryRepository,
    gridState: LazyGridState,
    restoreAlbumId: String?,
    onFocusRestored: () -> Unit,
    busy: Boolean,
    canRefresh: Boolean,
    statusMessage: String?,
    statusIsError: Boolean,
    onOpen: (DesktopAlbum) -> Unit,
    onShuffleAll: () -> Unit,
    onRefresh: () -> Unit,
    headerTitle: String = "Álbuns",
    emptyMessage: String = "Nenhum álbum nesta lista.",
    showActions: Boolean = true,
    dailyAlbum: DesktopAlbum? = null,
    onPlayDailyAlbum: () -> Unit = {},
    onNavigateSidebar: () -> Unit = {},
    contentEntry: FocusRequester? = null,
    albumLayout: TvAlbumLayout = TvAlbumLayout.Round,
    modifier: Modifier = Modifier,
) {
    var filterFocused by remember { mutableStateOf(false) }
    var filterLabelVisible by remember { mutableStateOf(false) }
    val filterInteraction = remember { MutableInteractionSource() }
    val filterHovered by filterInteraction.collectIsHoveredAsState()
    LaunchedEffect(filterFocused, filterHovered) {
        filterLabelVisible = false
        if (filterFocused || filterHovered) { delay(900); filterLabelVisible = true }
    }
    var optionsOpen by remember { mutableStateOf(false) }
    var genresOpen by remember { mutableStateOf(false) }
    val toolbarFocus = remember { FocusRequester() }
    val filterFocus = remember { FocusRequester() }
    val navigateSidebar by rememberUpdatedState(onNavigateSidebar)
    var searchOpen by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var returnToToolbar by remember { mutableStateOf<FocusRequester?>(null) }
    fun closeSearch() {
        searchOpen = false
        query = ""
        returnToToolbar = toolbarFocus
    }
    fun closeOptions(restoreFocus: Boolean = true) {
        optionsOpen = false
        genresOpen = false
        if (restoreFocus) returnToToolbar = filterFocus
    }
    BackHandler(enabled = searchOpen || optionsOpen) {
        if (optionsOpen) closeOptions() else closeSearch()
    }
    LaunchedEffect(returnToToolbar) {
        val target = returnToToolbar ?: return@LaunchedEffect
        withFrameNanos { }
        runCatching { target.requestFocus() }
        returnToToolbar = null
    }
    var sort by rememberSaveable { mutableStateOf(AlbumSort.Artist) }
    var genreFilter by rememberSaveable { mutableStateOf("Todos") }
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            delay(100)
            runCatching { …14152 tokens truncated…       listOfNotNull(artist.ifBlank { null }, (album + (year?.let { " · $it" } ?: "")).ifBlank { null }).joinToString(" · "),
                        color = Muted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
                    )
                    if (nextTitle != null) {
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Próxima:", color = Muted, fontSize = 12.sp)
                            Text(nextTitle, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (remainingTracks != null && remainingTracks > 0) Text("· Faltam ${plural(remainingTracks, "faixa", "faixas")}", color = Muted, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    if (quality.isNotBlank()) TvPill(quality, Modifier.padding(top = 10.dp))
                    if (showLyrics) TvLyricsPanel(lyrics, false, positionMs, Modifier.padding(top = 14.dp).weight(1f).fillMaxWidth())
                }
            }
            playbackNotice?.let { notice ->
                Row(Modifier.fillMaxWidth().padding(bottom = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(notice.message, fontSize = 12.sp, color = Copper2, modifier = Modifier.weight(1f, fill = false))
                    if (!notice.retrying) TvButton("Tentar novamente", onPlayPause, compact = true, icon = TvIcon.Refresh)
                }
            }
            TvPlayerTimeline(positionMs, durationMs, onSeekBy, onSeekTo,
                Modifier.focusRequester(timelineFocus).focusProperties { up = optionsFocus; down = playFocus })
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!jamOrder) TvIconButton(TvIcon.Shuffle, "Aleatório", onToggleShuffle, modifier = transportFocus, size = 48.dp, active = shuffle)
                TvIconButton(TvIcon.Previous, "Faixa anterior", onPrevious, modifier = transportFocus, size = 52.dp, iconSize = 24.dp)
                TvIconButton(
                    if (playing) TvIcon.Pause else TvIcon.Play, if (vinylTurn) "Virar para o lado B" else if (playing) "Pausar" else "Tocar", onPlayPause,
                    modifier = transportFocus, size = 64.dp, iconSize = 30.dp, primary = true, focusRequester = playFocus,
                )
                TvIconButton(TvIcon.Next, "Próxima faixa", onNext, modifier = transportFocus, size = 52.dp, iconSize = 24.dp)
                if (!jamOrder) TvIconButton(
                    if (repeatMode == Player.REPEAT_MODE_ONE) TvIcon.RepeatOne else TvIcon.Repeat, "Repetir", onCycleRepeat,
                    modifier = transportFocus, size = 48.dp, active = repeatMode != Player.REPEAT_MODE_OFF,
                )
            }
        }
    }
}

@Composable
private fun TvPlayerTimeline(positionMs: () -> Long, durationMs: () -> Long, onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit, seekModifier: Modifier) {
    val position = positionMs()
    val duration = durationMs()
    TvSeekBar(position, duration, onSeekBy, onSeekTo, seekModifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatClock(position), color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        Text("-" + formatClock((duration - position).coerceAtLeast(0L)), color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
internal fun TvQueueScreen(
    items: List<TvQueueEntry>,
    canReorder: Boolean,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    val listState = rememberLazyListState()
    val firstActionFocus = remember { FocusRequester() }
    val requestedRowFocus = remember { FocusRequester() }
    var editing by remember { mutableStateOf<String?>(null) }
    var restoreFocusAt by remember { mutableStateOf<Int?>(null) }
    val firstAction = items.indexOfFirst { !it.isCurrent }.coerceAtLeast(0)
    RequestFocusOnShow(firstActionFocus, items.isEmpty())
    LaunchedEffect(restoreFocusAt, editing, items.size) {
        val row = restoreFocusAt ?: return@LaunchedEffect
        if (editing != null || items.isEmpty()) return@LaunchedEffect
        listState.scrollToItem(row.coerceAtMost(items.lastIndex))
        withFrameNanos { }
        runCatching { requestedRowFocus.requestFocus() }
        restoreFocusAt = null
    }
    Column(Modifier.fillMaxSize().background(Bg).padding(horizontal = 52.dp, vertical = 30.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CobreBrandIcon(24.dp, monochrome = true)
            Spacer(Modifier.width(8.dp))
            TvIconButton(TvIcon.Back, "Voltar ao player", onBack, size = 44.dp,
                focusRequester = if (items.isEmpty()) firstActionFocus else null)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text("Fila de reprodução", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(plural(items.count { !it.isCurrent }, "faixa a seguir", "faixas a seguir"), color = Muted, fontSize = 13.sp)
            }
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("A fila está vazia", color = Muted, fontSize = 16.sp)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                listItemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val restoreRow = restoreFocusAt?.coerceAtMost(items.lastIndex)
                        val focus = when (index) { restoreRow -> requestedRowFocus; firstAction -> firstActionFocus; else -> null }
                        Row(
                            Modifier.weight(1f).heightIn(min = 50.dp)
                                .then(if (focus == null) Modifier else Modifier.focusRequester(focus))
                                .tvClickable(shape, focusedScale = 1f, ringWidth = 2.dp) {
                                    if (item.isCurrent) onBack() else onPlay(item.index)
                                }.background(if (item.isCurrent) PanelHi else Panel).padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TvIconView(if (item.isCurrent) TvIcon.NowPlaying else TvIcon.Play, if (item.isCurrent) Copper2 else Muted, 18.dp)
                            Column(Modifier.weight(1f)) {
                                Text(item.title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val detail = listOf(item.artist, item.album).filter(String::isNotBlank).joinToString(" · ")
                                if (detail.isNotEmpty()) Text(detail, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (item.isCurrent) TvPill("Tocando agora")
                        }
                        if (!item.isCurrent) {
                            TvIconButton(TvIcon.More, "Opções de ${item.title}", { editing = item.key }, size = 40.dp)
                        }
                    }
                }
            }
        }
    }
    val editIndex = items.indexOfFirst { it.key == editing && !it.isCurrent }
    val item = items.getOrNull(editIndex)
    LaunchedEffect(editIndex, editing) { if (editing != null && item == null) editing = null }
    if (item != null) {
        fun closeOptions() { restoreFocusAt = editIndex; editing = null }
        Dialog(onDismissRequest = ::closeOptions) {
            val done = remember { FocusRequester() }
            RequestFocusOnShow(done)
            Column(Modifier.width(300.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                TvButton("Voltar à fila", ::closeOptions, focusRequester = done)
                if (canReorder) {
                    items.getOrNull(editIndex - 1)?.takeUnless { it.isCurrent }?.let { previous ->
                        TvButton("Subir na fila", { onMove(item.index, previous.index) }, icon = TvIcon.Up)
                    }
                    items.getOrNull(editIndex + 1)?.let { next ->
                        TvButton("Descer na fila", { onMove(item.index, next.index) }, icon = TvIcon.Down)
                    }
                }
                TvButton("Remover da fila", { closeOptions(); onRemove(item.index) }, icon = TvIcon.Close)
            }
        }
    }
}


@Composable
internal fun TvLyricsPanel(lyrics: TvLyrics?, loading: Boolean, positionMs: () -> Long, modifier: Modifier = Modifier, cinema: Boolean = false) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val active = lyrics?.takeIf { it.synchronized }?.activeLine(positionMs()) ?: -1
    LaunchedEffect(active, lyrics) {
        if (lyrics?.synchronized == true && active >= 0) runCatching { state.animateScrollToItem((active - 1).coerceAtLeast(0)) }
    }
    when {
        loading -> Box(modifier, contentAlignment = Alignment.CenterStart) { Text("Buscando letra…", color = Muted, fontSize = 15.sp) }
        lyrics?.instrumental == true ->
            Box(modifier, contentAlignment = Alignment.CenterStart) { Text("Faixa instrumental.", color = Muted, fontSize = 15.sp) }
        lyrics == null || lyrics.lines.isEmpty() ->
            Box(modifier, contentAlignment = Alignment.CenterStart) { Text("Letra indisponível para esta faixa.", color = Muted, fontSize = 15.sp) }
        else -> {
            val synced = lyrics.synchronized
            // Letra sem tempo: o controle remoto rola com ▲ ▼ quando a letra tem foco.
            val manualScroll = if (synced) Modifier else Modifier
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) false
                    else when (event.key) {
                        Key.DirectionDown -> if (state.canScrollForward) { scope.launch { state.animateScrollBy(260f) }; true } else false
                        Key.DirectionUp -> if (state.canScrollBackward) { scope.launch { state.animateScrollBy(-260f) }; true } else false
                        else -> false
                    }
                }
                .focusable()
            LazyColumn(state = state, modifier = modifier.then(manualScroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(lyrics.lines.size) { index ->
                    val on = index == active
                    Text(
                        lyrics.lines[index].text.ifBlank { "♪" },
                        color = if (!synced) TextPrimary.copy(alpha = .85f) else if (on) LocalTvLyricsAccent.current else Muted.copy(alpha = .55f),
                        fontSize = if (cinema) 34.sp else if (synced) 24.sp else 18.sp,
                        lineHeight = if (cinema) 44.sp else if (synced) 30.sp else 24.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TvVinylRecord(cover: Bitmap?, playing: Boolean, modifier: Modifier = Modifier) {
    val animate = tvMotionEnabled()
    val rotation = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(playing, animate) {
        if (playing && animate) {
            while (true) {
                rotation.animateTo(360f, tween(((360f - rotation.value) / 360f * 7_000).toInt().coerceAtLeast(1), easing = LinearEasing))
                rotation.snapTo(0f)
            }
        }
    }
    val image = remember(cover) { cover?.asImageBitmap() }
    Box(modifier.graphicsLayer { rotationZ = rotation.value }.clip(CircleShape).background(Color(0xFF171615)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
            val max = size.minDimension / 2f
            drawCircle(Color(0xFF242220), radius = max, center = center)
            for (i in 1..12) drawCircle(
                Color(0xFF3A3733).copy(alpha = .48f), radius = max * (0.42f + i * .043f), center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
            )
            drawCircle(Copper2, radius = max * .09f, center = center)
        }
        if (image != null) Image(image, "Rótulo do vinil", Modifier.fillMaxSize(.38f).clip(CircleShape), contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun TvAmbientScreen(title: String, artist: String, cover: Bitmap?, accent: Color) {
    val animate = tvMotionEnabled()
    val drift = if (animate) {
        val transition = rememberInfiniteTransition(label = "ambient-artwork")
        transition.animateFloat(-1f, 1f, infiniteRepeatable(tween(32_000), RepeatMode.Reverse), label = "ambient-drift")
    } else null
    val ambientMotion = Modifier.graphicsLayer {
        val progress = drift?.value ?: 0f
        translationX = 20f * progress
        translationY = -14f * progress
    }
    val image = remember(cover) { cover?.asImageBitmap() }
    val ambientBackground = tvBackdrop(LocalTvBackground.current, accent)
    Box(Modifier.fillMaxSize().background(ambientBackground), contentAlignment = Alignment.Center) {
        CobreBrandIcon(
            18.dp,
            monochrome = true,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 14.dp, top = 12.dp).graphicsLayer { alpha = .38f },
        )
        if (image != null) {
            Image(
                image, "Capa em modo ambiente",
                Modifier.size(300.dp).then(ambientMotion)
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop,
            )
        } else {
            TvVinylRecord(null, playing = true, modifier = Modifier.size(220.dp).then(ambientMotion))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 26.dp, bottom = 20.dp)) {
            Text(title.ifBlank { "Em reprodução" }, color = TextPrimary.copy(alpha = .86f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (artist.isNotBlank()) Text(artist, color = Muted.copy(alpha = .78f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

