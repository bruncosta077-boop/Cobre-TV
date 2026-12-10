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
            runCatching { searchFocus.requestFocus() }
        }
    }
    val cached = browseCache.cached(albums, query, sort, genreFilter)
    val built by produceState(cached, albums, query, sort, genreFilter) {
        if (cached == null && query.isNotBlank()) delay(100)
        value = cached ?: withContext(Dispatchers.Default) { browseCache.load(albums, query, sort, genreFilter) }
    }
    val view = built?.takeIf { it.index.source === albums }
    val genres = view?.index?.genres ?: listOf("Todos")
    val matches = view?.result
    val visibleAlbums = matches?.albums ?: albums
    val visibleTracks = remember(visibleAlbums) { visibleAlbums.sumOf { it.tracks.size } }
    val decadeGroups = matches?.decades.orEmpty()
    val downToAlbums = if (contentEntry != null && visibleAlbums.isNotEmpty() &&
        (albumLayout != TvAlbumLayout.Records || matches != null) &&
        (sort != AlbumSort.Decade || decadeGroups.isNotEmpty())) {
        Modifier.focusProperties { down = contentEntry }
    } else Modifier
    val decadeListState = rememberLazyListState()
    val coverShape = if (albumLayout == TvAlbumLayout.Square) RoundedCornerShape(10.dp) else CircleShape
    LaunchedEffect(restoreAlbumId, matches, sort, albumLayout) {
        if (albumLayout == TvAlbumLayout.Records) return@LaunchedEffect
        val id = restoreAlbumId ?: return@LaunchedEffect
        if (sort == AlbumSort.Decade) {
            val row = decadeGroups.values.indexOfFirst { group -> group.any { it.id == id } }
            if (row >= 0 && decadeListState.layoutInfo.visibleItemsInfo.none { it.index == row }) decadeListState.scrollToItem(row)
        } else {
            val target = visibleAlbums.indexOfFirst { it.id == id }
            if (target >= 0 && gridState.layoutInfo.visibleItemsInfo.none { it.index == target }) gridState.scrollToItem(target)
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
    val columns = (maxWidth / (136.dp + 12.dp)).toInt().coerceAtLeast(1)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(headerTitle, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${plural(visibleAlbums.size, "álbum", "álbuns")} · ${plural(visibleTracks, "faixa", "faixas")}",
                    color = Muted, fontSize = 13.sp,
                )
            }
            if (showActions && searchOpen) {
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = TextPrimary, fontSize = 12.sp),
                    cursorBrush = SolidColor(Copper),
                    modifier = Modifier.width(190.dp).height(34.dp).focusRequester(searchFocus).then(downToAlbums)
                        .border(1.dp, Hairline, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp),
                    decorationBox = { field ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text("Buscar na biblioteca", color = Muted, fontSize = 12.sp)
                            field()
                        }
                    },
                )
            }
            if (showActions) {
                TvIconButton(TvIcon.Search, if (searchOpen) "Fechar busca" else "Buscar álbum, artista ou faixa", {
                    if (searchOpen) closeSearch() else searchOpen = true
                }, modifier = downToAlbums, size = 34.dp, iconSize = 16.dp, focusRequester = toolbarFocus)
                Box(Modifier.hoverable(filterInteraction)) {
                    TvIconButton(TvIcon.Filter, "Filtros e ordenação", { optionsOpen = true },
                        modifier = downToAlbums.onFocusChanged { filterFocused = it.isFocused },
                        focusRequester = filterFocus, size = 34.dp, iconSize = 17.dp)
                    if (filterLabelVisible && !optionsOpen) Popup(alignment = Alignment.BottomCenter, offset = IntOffset(0, 40)) {
                        Text("Filtros e ordenação", color = TextPrimary, fontSize = 10.sp,
                            modifier = Modifier.background(PanelHi, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }

            }
        }
        if (headerTitle == "Descobrir" && dailyAlbum != null && query.isBlank() && !searchOpen) {
            Row(
                Modifier.fillMaxWidth().padding(top = 9.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TvCover(dailyAlbum.coverTrackId, dailyAlbum.title, origin, token, repository, RoundedCornerShape(10.dp), Modifier.size(58.dp), thumbnail = true)
                Column(Modifier.weight(1f)) {
                    TvLabel("ÁLBUM DO DIA", color = Copper2)
                    Text(dailyAlbum.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(dailyAlbum.artist.takeIf(String::isNotBlank), albumYear(dailyAlbum)?.toString()).joinToString(" · "), color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TvButton("Disco inteiro · sem pular", onPlayDailyAlbum, icon = TvIcon.Play, primary = true, enabled = !busy)
            }
        }
        if (statusMessage != null && (statusIsError || busy)) {
            Text(
                statusMessage, color = if (statusIsError) ErrorColor else Muted, fontSize = 12.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp, top = 4.dp),
            )
        }
        if (visibleAlbums.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        query.isNotBlank() -> "Nada encontrado para ‘$query’."
                        genreFilter != "Todos" -> "Nenhum álbum no gênero ‘$genreFilter’."
                        else -> emptyMessage
                    },
                    color = Muted, fontSize = 16.sp,
                )
            }
        } else if (albumLayout == TvAlbumLayout.Records && matches == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Organizando álbuns…", color = Muted, fontSize = 14.sp)
            }
        } else if (albumLayout == TvAlbumLayout.Records) {
            val ordered = remember(visibleAlbums, decadeGroups, sort) {
                if (sort == AlbumSort.Decade && decadeGroups.isNotEmpty()) decadeGroups.values.flatten() else visibleAlbums
            }
            TvRecordCarousel(
                albums = ordered, origin = origin, token = token, repository = repository,
                restoreAlbumId = restoreAlbumId, onFocusRestored = onFocusRestored, onOpen = onOpen,
                contentEntry = contentEntry, onNavigateSidebar = onNavigateSidebar,
                onNavigateToolbar = if (showActions) ({ toolbarFocus.requestFocus(); Unit }) else null,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else if (sort == AlbumSort.Decade) LazyColumn(
            state = decadeListState,
            modifier = Modifier.weight(1f).fillMaxWidth().focusGroup(),
            contentPadding = PaddingValues(top = 14.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            decadeGroups.entries.forEachIndexed { rowIndex, (decade, groupedAlbums) ->
                item(key = "time-$decade") {
                    Column {
                        Text(decade, color = Copper2, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
                        val restoreIndex = remember(groupedAlbums, restoreAlbumId) {
                            groupedAlbums.indexOfFirst { it.id == restoreAlbumId }
                        }
                        val rowState = rememberLazyListState(restoreIndex.coerceAtLeast(0))
                        LaunchedEffect(restoreIndex) {
                            if (restoreIndex >= 0 && rowState.layoutInfo.visibleItemsInfo.none { it.index == restoreIndex }) {
                                rowState.scrollToItem(restoreIndex)
                            }
                        }
                        LazyRow(state = rowState, horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                            listItemsIndexed(groupedAlbums, key = { _, album -> album.id }) { index, album ->
                                val entry by remember(index, rowIndex, rowState) {
                                    derivedStateOf { decadeListState.firstVisibleItemIndex == rowIndex && rowState.firstVisibleItemIndex == index }
                                }
                                CoverGridItem(
                                    trackId = album.coverTrackId,
                                    title = album.title,
                                    subtitle = album.artist,
                                    origin = origin, token = token, repository = repository,
                                    restoreFocus = album.id == restoreAlbumId,
                                    onFocusRestored = onFocusRestored,
                                    onClick = { onOpen(album) },
                                    coverShape = coverShape,
                                    modifier = (if (contentEntry != null && entry) Modifier.focusRequester(contentEntry) else Modifier)
                                        .onPreviewKeyEvent { event ->
                                            if (event.type != KeyEventType.KeyDown) false
                                            else when {
                                                event.key == Key.DirectionLeft && index == 0 -> { navigateSidebar(); true }
                                                event.key == Key.DirectionUp && rowIndex == 0 && showActions -> { toolbarFocus.requestFocus(); true }
                                                else -> false
                                            }
                                        },
                                )
                            }
                        }
                    }
                }
            }
        } else LazyVerticalGrid(
            columns = GridCells.Adaptive(136.dp),
            state = gridState,
            contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.weight(1f).fillMaxWidth().focusGroup(),
        ) {
            itemsIndexed(visibleAlbums, key = { _, album -> album.id }) { index, album ->
                val entry by remember(index, gridState) { derivedStateOf { index == gridState.firstVisibleItemIndex } }
                val year = albumYear(album)
                CoverGridItem(
                    trackId = album.coverTrackId,
                    title = album.title,
                    subtitle = listOfNotNull(album.artist.ifBlank { null }, year?.toString()).joinToString(" · "),
                    origin = origin, token = token, repository = repository,
                    restoreFocus = album.id == restoreAlbumId,
                    onFocusRestored = onFocusRestored,
                    onClick = { onOpen(album) },
                    coverShape = coverShape,
                    modifier = (if (contentEntry != null && entry) Modifier.focusRequester(contentEntry) else Modifier)
                        .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) false
                        else when {
                            event.key == Key.DirectionLeft && index % columns == 0 -> { navigateSidebar(); true }
                            event.key == Key.DirectionUp && index < columns && showActions -> { toolbarFocus.requestFocus(); true }
                            else -> false
                        }
                    },
                )
            }
        }
    }
    }
    if (optionsOpen) LibraryOptionsDialog(sort, genres, genreFilter, genresOpen, canRefresh && !busy,
        onSort = { sort = it; closeOptions() },
        onGenres = { genresOpen = !genresOpen },
        onGenre = { genreFilter = it; closeOptions() },
        onShuffle = { closeOptions(false); onShuffleAll() },
        onRefresh = { closeOptions(); onRefresh() },
        onClose = { closeOptions() })
}

@Composable
private fun LibraryOptionsDialog(
    sort: AlbumSort, genres: List<String>, genre: String, showGenres: Boolean, canRefresh: Boolean,
    onSort: (AlbumSort) -> Unit, onGenres: () -> Unit, onGenre: (String) -> Unit,
    onShuffle: () -> Unit, onRefresh: () -> Unit, onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    RequestFocusOnShow(focus)
    Dialog(onDismissRequest = { if (showGenres) onGenres() else onClose() }) {
        Column(Modifier.width(320.dp).heightIn(max = 400.dp).clip(RoundedCornerShape(18.dp))
            .background(Panel).border(1.dp, Hairline, RoundedCornerShape(18.dp)).padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (showGenres) "Gêneros" else "Biblioteca", color = TextPrimary, fontSize = 18.sp, modifier = Modifier.weight(1f))
                TvIconButton(TvIcon.Close, "Fechar opções", onClose, size = 32.dp, iconSize = 16.dp, focusRequester = focus)
            }
            LazyColumn(Modifier.padding(top = 16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showGenres) {
                    listItems(genres, key = { it }) { value -> TvOptionRow(value, { onGenre(value) }, selected = value == genre) }
                } else {
                    item { TvLabel("ORDENAR POR", color = Muted) }
                    listItems(AlbumSort.entries) { value -> TvOptionRow(value.label, { onSort(value) }, selected = value == sort) }
                    item { TvOptionRow("Gênero · $genre", onGenres) }
                    item { TvOptionRow("Reproduzir aleatório", onShuffle) }
                    item { TvOptionRow("Atualizar biblioteca", onRefresh, enabled = canRefresh) }
                }
            }
        }
    }
}

@Composable
private fun TvOptionRow(
    text: String, onClick: () -> Unit, selected: Boolean = false, enabled: Boolean = true,
    icon: TvIcon? = null, modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().height(32.dp)
            .tvClickable(RoundedCornerShape(8.dp), enabled = enabled, focusedScale = 1f, ringWidth = 1.5.dp, onClick = onClick)
            .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            TvIconView(icon, if (selected) Copper2 else Muted, 15.dp)
            Spacer(Modifier.width(9.dp))
        }
        Text(text, color = if (!enabled) Muted.copy(alpha = .45f) else if (selected) Copper2 else TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
        if (selected) Box(Modifier.size(4.dp).background(Copper, CircleShape))
    }
}

@Composable
internal fun TvArtistsScreen(
    artists: List<TvArtistEntry>,
    origin: String,
    token: String,
    repository: DesktopLibraryRepository,
    gridState: LazyGridState,
    restoreArtist: String?,
    onFocusRestored: () -> Unit,
    onOpen: (TvArtistEntry) -> Unit,
    contentEntry: FocusRequester,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(artists, restoreArtist) {
        val target = artists.indexOfFirst { it.name == restoreArtist }
        if (target >= 0 && gridState.layoutInfo.visibleItemsInfo.none { it.index == target }) {
            gridState.scrollToItem(target)
        }
    }
    Column(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            Text("Artistas", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(plural(artists.size, "artista", "artistas"), color = Muted, fontSize = 13.sp)
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(136.dp),
            state = gridState,
            contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.weight(1f).fillMaxWidth().focusGroup(),
        ) {
            itemsIndexed(artists, key = { _, artist -> artist.name.lowercase() }) { index, artist ->
                val entry by remember(index, gridState) { derivedStateOf { index == gridState.firstVisibleItemIndex } }
                CoverGridItem(
                    trackId = artist.albums.first().coverTrackId,
                    title = artist.displayName,
                    subtitle = "${plural(artist.albums.size, "álbum", "álbuns")} · ${plural(artist.trackCount, "faixa", "faixas")}",
                    origin = origin, token = token, repository = repository,
                    restoreFocus = artist.name == restoreArtist,
                    onFocusRestored = onFocusRestored,
                    onClick = { onOpen(artist) },
                    modifier = if (entry) Modifier.focusRequester(contentEntry) else Modifier,
                )
            }
        }
    }
}

@Composable
internal fun TvReplayScreen(
    summary: TvReplaySummary,
    year: Int,
    onYearChange: (Int) -> Unit,
    accountHistory: Boolean,
    onToggleHistory: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Cobre Replay", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(if (accountHistory) "Dispositivos da Conta Cobre" else "Histórico desta TV", color = Muted, fontSize = 13.sp)
            }
            if (onToggleHistory != null) {
                TvButton(if (accountHistory) "Só nesta TV" else "Ver Conta Cobre", onToggleHistory, icon = TvIcon.Replay, compact = true)
                Spacer(Modifier.width(10.dp))
            }
            TvButton("‹  Ano anterior", onClick = { onYearChange(year - 1) }, enabled = year > 2020)
            Spacer(Modifier.width(10.dp))
            TvLabel(year.toString(), color = Copper2)
            Spacer(Modifier.width(10.dp))
            TvButton("Ano seguinte  ›", onClick = { onYearChange(year + 1) }, enabled = year < java.util.Calendar.getInstance().get(java.util.Calendar.YEAR))
        }
        if (summary.plays == 0) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvIconView(TvIcon.Replay, Copper2, 32.dp)
                    Text("Seu Replay começa agora", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("As faixas ouvidas por pelo menos 30 segundos aparecem aqui.", color = Muted, fontSize = 13.sp)
                    if (accountHistory) Text("Histórico da conta a partir da ativação.", color = Muted, fontSize = 12.sp)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ReplayStat("REPRODUÇÕES", summary.plays.toString(), Modifier.weight(1f))
                ReplayStat("TEMPO OUVINDO", replayDuration(summary.listeningMinutes), Modifier.weight(1f))
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ReplayRanking("Artistas mais ouvidos", summary.artists, Modifier.weight(1f))
                ReplayRanking("Álbuns mais ouvidos", summary.albums, Modifier.weight(1f))
                ReplayRanking("Faixas mais ouvidas", summary.tracks, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReplayStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Panel).border(1.dp, Hairline, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        TvLabel(label, color = Muted)
        Text(value, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ReplayRanking(title: String, rows: List<TvReplayRank>, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Panel).border(1.dp, Hairline, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        rows.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", color = Copper2, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
                Column(Modifier.weight(1f)) {
                    Text(row.name, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (row.artist.isNotBlank() && row.artist != row.name) Text(row.artist, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("${row.plays}×", color = Muted, fontSize = 12.sp)
            }
        }
        if (rows.isEmpty()) Text("Ainda sem dados", color = Muted, fontSize = 12.sp)
    }
}

private fun replayDuration(minutes: Long): String = when {
    minutes < 60 -> "$minutes min"
    minutes < 24 * 60 -> "${minutes / 60} h ${minutes % 60} min"
    else -> "${minutes / (24 * 60)} d ${(minutes % (24 * 60)) / 60} h"
}

@Composable
internal fun TvEmptyLibrary(
    message: String,
    isError: Boolean,
    busy: Boolean,
    ready: Boolean,
    onOpenConnections: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    RequestFocusOnShow(focus, ready)
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.mipmap.ic_launcher), "Cobre", Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)))
        Spacer(Modifier.height(18.dp))
        Text("Sua música, direto do computador", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            if (busy) "Carregando…" else message,
            color = if (isError && !busy) ErrorColor else Muted, fontSize = 14.sp, textAlign = TextAlign.Center,
            maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 520.dp),
        )
        Spacer(Modifier.height(22.dp))
        TvButton("Conectar", onOpenConnections, icon = TvIcon.Settings, primary = true, enabled = ready, focusRequester = focus)
    }
}

// =============================================================================================
// Faixas, álbum e artista
// =============================================================================================
@Composable
internal fun TvTrackRow(number: Int, track: DesktopTrack, subtitle: String, isCurrent: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp)
            .tvClickable(RoundedCornerShape(14.dp), focusedScale = 1.02f, ringWidth = 2.dp, onClick = onClick)
            .background(if (isCurrent) Copper.copy(alpha = .16f) else Color.Transparent)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.width(26.dp), contentAlignment = Alignment.Center) {
            if (isCurrent) TvIconView(TvIcon.NowPlaying, Copper2, 18.dp)
            else Text(number.toString(), color = Muted, fontSize = 13.sp)
        }
        Column(Modifier.weight(1f)) {
            Text(
                track.title, color = if (isCurrent) Copper2 else TextPrimary, fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) Text(subtitle, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val format = track.format.trim().uppercase()
        if (format.isNotBlank()) Text(format, color = Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
        Text(formatTrackDuration(track.durationSeconds), color = Muted, fontSize = 13.sp)
    }
}

@Composable
internal fun TvPlaylistsScreen(
    playlists: DesktopPlaylists?,
    selectedId: String?,
    currentTrackId: Int?,
    busy: Boolean,
    canRefresh: Boolean,
    connectionError: String?,
    onSelect: (String?) -> Unit,
    onRefresh: () -> Unit,
    onPlay: (DesktopPlaylist, Int) -> Unit,
) {
    val entries = playlists?.entries.orEmpty()
    val selected = entries.firstOrNull { it.id == selectedId }
    val selectedListFocus = remember { FocusRequester() }
    val detailFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var lastSelected by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedId, entries) {
        if (selectedId == null && lastSelected != null) {
            val index = entries.indexOfFirst { it.id == lastSelected }
            if (index >= 0) {
                listState.scrollToItem(index)
                delay(80)
                runCatching { selectedListFocus.requestFocus() }
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected != null) {
                TvIconButton(TvIcon.Back, "Voltar para playlists", { onSelect(null) }, size = 34.dp, focusRequester = detailFocus)
                RequestFocusOnShow(detailFocus, selected.id)
            }
            Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(selected?.name ?: "Playlists", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                val count = if (selected == null) "Do computador" else {
                    (if (selected.smart) "Inteligente · " else "") + plural(selected.tracks.size, "faixa", "faixas") +
                        if (selected.missing > 0) " · ${selected.missing} indisponíveis" else ""
                }
                Text(count, color = Muted, fontSize = 13.sp)
            }
            if (selected != null && selected.tracks.isNotEmpty()) {
                TvIconButton(TvIcon.Play, "Tocar playlist", { onPlay(selected, 0) }, primary = true)
            } else if (selected == null && canRefresh) {
                TvIconButton(TvIcon.Refresh, "Atualizar playlists", onRefresh, enabled = !busy)
            }
        }
        if (selected == null) {
            when {
                busy && entries.isEmpty() -> Text("Carregando playlists…", color = Muted, fontSize = 14.sp)
                connectionError != null && entries.isEmpty() -> Text(connectionError, color = ErrorColor, fontSize = 13.sp)
                playlists == null -> Text("Conecte um Cobre Desktop atualizado para ver suas playlists.", color = Muted, fontSize = 14.sp)
                entries.isEmpty() -> Text("Crie uma playlist no Cobre Desktop e atualize a biblioteca.", color = Muted, fontSize = 14.sp)
                playlists.limited -> Text("Algumas playlists ou faixas excedem o limite de compartilhamento.", color = Muted, fontSize = 13.sp)
            }
            LazyColumn(state = listState, contentPadding = PaddingValues(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listItems(entries, key = { it.id }) { playlist ->
                    val focus = if (playlist.id == lastSelected) Modifier.focusRequester(selectedListFocus) else Modifier
                    Row(focus.fillMaxWidth().height(46.dp)
                        .tvClickable(RoundedCornerShape(10.dp), focusedScale = 1.01f, ringWidth = 2.dp, onClick = {
                            lastSelected = playlist.id
                            onSelect(playlist.id)
                        }).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        TvIconView(TvIcon.Playlist, Copper2, 18.dp)
                        Text(playlist.name, color = TextPrimary, fontSize = 15.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                        val count = (if (playlist.smart) "Inteligente · " else "") + plural(playlist.tracks.size, "faixa", "faixas")
                        Text(count, color = Muted, fontSize = 12.sp)
                    }
                }
            }
        } else {
            if (selected.tracks.isEmpty()) Text("Nenhuma faixa disponível nesta playlist.", color = Muted, fontSize = 14.sp)
            LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
                listItemsIndexed(selected.tracks, key = { index, _ -> index }) { index, track ->
                    TvTrackRow(index + 1, track, track.artist, track.id == currentTrackId) { onPlay(selected, index) }
                }
            }
        }
    }
}

@Composable
internal fun TvAlbumDetailScreen(
    album: DesktopAlbum,
    origin: String,
    token: String,
    repository: DesktopLibraryRepository,
    recordSleeve: Boolean = false,
    currentTrackId: Int?,
    busy: Boolean,
    onPlayAll: () -> Unit,
    onPlaySides: (Int) -> Unit,
    onShuffle: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onArtist: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlayPhone: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val playFocus = remember { FocusRequester() }
    var sourceMenu by remember(album.id) { mutableStateOf(false) }
    var vinylMenu by remember(album.id) { mutableStateOf(false) }
    var booklet by remember(album.id) { mutableStateOf(false) }
    RequestFocusOnShow(playFocus, album.id)
    val year = albumYear(album)
    val totalSeconds = remember(album.tracks) { album.tracks.sumOf { it.durationSeconds } }
    Row(modifier.fillMaxSize().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.width(220.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            TvAlbumSleeve(album, origin, token, repository, recordSleeve)
            Spacer(Modifier.height(2.dp))
            Text(album.title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(album.artist, color = Copper2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(year?.toString(), plural(album.tracks.size, "faixa", "faixas"), formatAlbumLength(totalSeconds)).joinToString(" · "),
                color = Muted, fontSize = 12.sp, maxLines = 2,
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TvButton("Tocar", onPlayAll, icon = TvIcon.Play, primary = true, enabled = !busy, focusRequester = playFocus)
                TvIconButton(TvIcon.Shuffle, "Tocar em ordem aleatória", onShuffle, enabled = !busy)
                TvIconButton(TvIcon.Star, if (isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos", onToggleFavorite, active = isFavorite)
                TvIconButton(TvIcon.Artists, "Sobre a banda", onArtist)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (album.tracks.size >= 2) TvButton("Lados A/B", { vinylMenu = true }, icon = TvIcon.Vinyl,
                    enabled = !busy, compact = true)
                TvButton("Encarte", { booklet = true }, icon = TvIcon.Info, compact = true)
            }
            if (onPlayPhone != null) TvButton("Fonte de reprodução", { sourceMenu = true },
                icon = TvIcon.Computer, enabled = !busy, compact = true)
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxHeight().focusGroup(),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listItemsIndexed(album.tracks, key = { _, track -> track.id }) { index, track ->
                TvTrackRow(
                    number = index + 1, track = track,
                    subtitle = track.artist.takeIf { !it.equals(album.artist, ignoreCase = true) }.orEmpty(),
                    isCurrent = track.id == currentTrackId,
                    onClick = { onPlayTrack(index) },
                )
            }
        }
    }
    if (vinylMenu && album.tracks.size >= 2) TvVinylSidesDialog(album, onPlay = { split -> vinylMenu = false; onPlaySides(split) },
        onDismiss = { vinylMenu = false })
    if (booklet) TvAlbumBooklet(album, origin, token, repository, onDismiss = { booklet = false })
    if (sourceMenu && onPlayPhone != null) Dialog(onDismissRequest = { sourceMenu = false }) {
        val first = remember { FocusRequester() }
        RequestFocusOnShow(first)
        Column(
            Modifier.width(270.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Fonte de reprodução", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            TvButton("Computador", { sourceMenu = false; onPlayAll() }, icon = TvIcon.Computer, focusRequester = first)
            TvButton("Celular", { sourceMenu = false; onPlayPhone() }, icon = TvIcon.Play)
        }
    }
}

@Composable
private fun TvAlbumSleeve(
    album: DesktopAlbum,
    origin: String,
    token: String,
    repository: DesktopLibraryRepository,
    recordSleeve: Boolean,
) {
    val shape = RoundedCornerShape(if (recordSleeve) 10.dp else 20.dp)
    Box(Modifier.size(width = if (recordSleeve) 210.dp else 150.dp, height = 150.dp)) {
        if (recordSleeve) {
            val motion = tvMotionEnabled()
            val progress = remember(album.id, motion) { Animatable(if (motion) 0f else 1f) }
            LaunchedEffect(progress) {
                if (motion) progress.animateTo(1f, tween(330, easing = FastOutSlowInEasing))
            }
            TvSleeveDisc(Modifier.align(Alignment.CenterStart).size(142.dp).graphicsLayer {
                translationX = 5.dp.toPx() + 58.dp.toPx() * progress.value
            })
        }
        TvCover(album.coverTrackId, album.title, origin, token, repository, shape,
            Modifier.size(150.dp).border(1.dp, Hairline, shape))
    }
}

@Composable
private fun TvVinylSidesDialog(album: DesktopAlbum, onPlay: (Int) -> Unit, onDismiss: () -> Unit) {
    var split by remember(album.tracks) { mutableIntStateOf(suggestVinylSplit(album.tracks)) }
    val playFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        RequestFocusOnShow(playFocus)
        Column(Modifier.width(395.dp).clip(RoundedCornerShape(16.dp)).background(Panel).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Text("Lados A e B", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Lado A · ${plural(split, "faixa", "faixas")}", color = Muted, fontSize = 13.sp)
            Text("Lado B começa em ${split + 1}. ${album.tracks[split].title}", color = TextPrimary,
                fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvButton("Faixa anterior", { split-- }, icon = TvIcon.Previous, enabled = split > 1, compact = true)
                TvButton("Próxima faixa", { split++ }, icon = TvIcon.Next, enabled = split < album.tracks.lastIndex, compact = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvButton("Tocar lado A", { onPlay(split) }, icon = TvIcon.Play, primary = true, focusRequester = playFocus)
                TvButton("Voltar", onDismiss, compact = true)
            }
        }
    }
}

@Composable
internal fun TvArtistScreen(
    artist: String,
    albums: List<DesktopAlbum>,
    info: ArtistInfo?,
    loading: Boolean,
    origin: String,
    token: String,
    repository: DesktopLibraryRepository,
    currentTrackId: Int?,
    onAlbum: (DesktopAlbum) -> Unit,
    onTrack: (DesktopAlbum, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstAlbumFocus = remember { FocusRequester() }
    RequestFocusOnShow(firstAlbumFocus, artist)
    val trackCount = remember(albums) { albums.sumOf { it.tracks.size } }
    val tracks = remember(albums) {
        albums.flatMap { album -> album.tracks.mapIndexed { index, track -> Triple(album, index, track) } }.take(50)
    }
    Row(modifier.fillMaxSize().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.width(220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val first = albums.firstOrNull()
            if (first != null) {
                TvCover(
                    first.coverTrackId, artist, origin, token, repository, CircleShape,
                    Modifier.size(120.dp).border(1.dp, Hairline, CircleShape),
                )
            }
            Text(artist.ifBlank { "Artista desconhecido" }, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${plural(albums.size, "álbum", "álbuns")} · ${plural(trackCount, "faixa", "faixas")}",
                color = Copper2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            )
            when {
                info != null -> {
                    info.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(info.extract, color = Muted, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 7, overflow = TextOverflow.Ellipsis)
                    TvLabel("WIKIPEDIA · ${info.language.uppercase()}", color = Muted)
                }
                loading -> Text("Buscando informações da banda…", color = Muted, fontSize = 12.sp)
                else -> Text("Informações da banda indisponíveis agora. A música continua disponível.", color = Muted, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            TvLabel("ÁLBUNS", Modifier.padding(start = 6.dp), Muted)
            LazyRow(
                Modifier.fillMaxWidth().height(172.dp).focusGroup(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                listItemsIndexed(albums, key = { _, album -> album.id }) { index, album ->
                    Column(Modifier.width(112.dp)) {
                        TvCover(
                            album.coverTrackId, album.title, origin, token, repository, RoundedCornerShape(16.dp),
                            Modifier.size(104.dp)
                                .then(if (index == 0) Modifier.focusRequester(firstAlbumFocus) else Modifier)
                                .tvClickable(RoundedCornerShape(16.dp), focusedScale = 1.07f, onClick = { onAlbum(album) }),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(album.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(albumYear(album)?.toString().orEmpty(), color = Muted, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            TvLabel("FAIXAS", Modifier.padding(start = 6.dp, bottom = 4.dp), Muted)
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().focusGroup(),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listItems(tracks, key = { it.third.id }) { (album, index, track) ->
                    TvTrackRow(
                        number = index + 1, track = track, subtitle = album.title,
                        isCurrent = track.id == currentTrackId, onClick = { onTrack(album, index) },
                    )
                }
            }
        }
    }
}

// =============================================================================================
// Player: barra inferior e tela cheia
// =============================================================================================
@Composable
internal fun TvPlayerBar(
    title: String,
    artist: String,
    cover: Bitmap?,
    playing: Boolean,
    positionMs: () -> Long,
    durationMs: () -> Long,
    onOpen: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    val image = remember(cover) { cover?.asImageBitmap() }
    Box(modifier.fillMaxWidth().height(62.dp).clip(shape).background(Panel).border(1.dp, Hairline, shape)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp)
                    .tvClickable(RoundedCornerShape(16.dp), focusedScale = 1.02f, ringWidth = 2.dp, onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(PanelHi)) {
                    if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Column(Modifier.padding(start = 12.dp, end = 8.dp)) {
                    Text(title.ifBlank { "Nada tocando" }, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(artist, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                TvIconButton(TvIcon.Previous, "Faixa anterior", onPrevious, size = 40.dp, iconSize = 20.dp)
                TvIconButton(if (playing) TvIcon.Pause else TvIcon.Play, if (playing) "Pausar" else "Tocar", onPlayPause, size = 48.dp, iconSize = 22.dp, primary = true)
                TvIconButton(TvIcon.Next, "Próxima faixa", onNext, size = 40.dp, iconSize = 20.dp)
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TvBarTime(positionMs, durationMs)
            }
        }
        Box(
            Modifier.align(Alignment.BottomStart).padding(horizontal = 22.dp).fillMaxWidth().height(3.dp)
                .clip(RoundedCornerShape(50)).background(Hairline),
        ) { TvBarProgress(positionMs, durationMs) }
    }
}

@Composable
private fun TvBarTime(positionMs: () -> Long, durationMs: () -> Long) {
    Text("${formatClock(positionMs())} / ${formatClock(durationMs())}", color = Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
}

@Composable
private fun TvBarProgress(positionMs: () -> Long, durationMs: () -> Long) {
    val duration = durationMs()
    val fraction = if (duration > 0) (positionMs().toFloat() / duration).coerceIn(0f, 1f) else 0f
    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Copper))
}

/** Barra de progresso para controle remoto: com foco, ◀ ▶ voltam/avançam 10 s (segurar acelera). */
@Composable
internal fun TvSeekBar(positionMs: Long, durationMs: Long, onSeekBy: (Long) -> Unit, onSeekTo: (Long) -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val seekTo by rememberUpdatedState(onSeekTo)
    val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val thickness by animateDpAsState(if (focused) 8.dp else 4.dp, tween(120), label = "seek-thickness")
    Box(
        modifier.height(24.dp)
            .pointerInput(durationMs) {
                detectTapGestures { point ->
                    if (durationMs > 0 && size.width > 0) {
                        seekTo((point.x.toDouble() / size.width * durationMs).toLong().coerceIn(0L, durationMs))
                    }
                }
            }
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || durationMs <= 0) false
                else when (event.key) {
                    Key.DirectionLeft -> { onSeekBy(-10_000L); true }
                    Key.DirectionRight -> { onSeekBy(10_000L); true }
                    else -> false
                }
            }
            .focusable(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(thickness).clip(RoundedCornerShape(50)).background(Muted.copy(alpha = .3f)))
        Box(Modifier.fillMaxWidth(fraction).height(thickness).clip(RoundedCornerShape(50)).background(Copper))
        if (focused) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(fraction.coerceAtLeast(0.0001f)))
                Box(Modifier.size(16.dp).clip(CircleShape).background(TextPrimary))
                Spacer(Modifier.weight((1f - fraction).coerceAtLeast(0.0001f)))
            }
        }
    }
}

@Composable
internal fun TvNowPlayingScreen(
    title: String,
    artist: String,
    album: String,
    accent: Color,
    year: Int?,
    quality: String,
    cover: Bitmap?,
    playing: Boolean,
    nextTitle: String?,
    remainingTracks: Int?,
    shuffle: Boolean,
    repeatMode: Int,
    positionMs: () -> Long,
    durationMs: () -> Long,
    lyrics: TvLyrics?,
    lyricsEnabled: Boolean,
    lyricsShown: Boolean,
    onToggleLyrics: () -> Unit,
    vinyl: Boolean,
    onToggleVinyl: () -> Unit,
    vinylSide: Int,
    vinylTurn: Boolean,
    cinema: Boolean,
    onToggleCinema: () -> Unit,
    meter: TvMeter,
    onCycleMeter: (() -> Unit)?,
    onBack: () -> Unit,
    onQueue: () -> Unit,
    jamOrder: Boolean,
    onArtist: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onAudioCheck: () -> Unit,
    playbackNotice: TvPlaybackNotice? = null,
    sleepRemainingMs: () -> Long = { 0L },
    onSleepTimer: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val cinemaLyrics = cinema && lyricsEnabled && lyrics != null
    val showLyrics = !cinema && meter == TvMeter.Off && lyricsEnabled && lyrics != null && lyricsShown
    val playFocus = remember { FocusRequester() }
    RequestFocusOnShow(playFocus)
    val image = remember(cover) { cover?.asImageBitmap() }
    val coverShape = RoundedCornerShape(22.dp)
    val optionsFocus = remember { FocusRequester() }
    val timelineFocus = remember { FocusRequester() }
    val transportFocus = Modifier.focusProperties { up = timelineFocus }
    var playerOptionsOpen by remember { mutableStateOf(false) }
    var returnToOptions by remember { mutableStateOf(false) }
    fun closePlayerOptions() {
        playerOptionsOpen = false
        returnToOptions = true
    }
    LaunchedEffect(playerOptionsOpen, returnToOptions) {
        if (!playerOptionsOpen && returnToOptions) {
            withFrameNanos { }
            runCatching { optionsFocus.requestFocus() }
            returnToOptions = false
        }
    }

    val playerBackground = tvBackdrop(if (cinema) "album" else LocalTvBackground.current, accent)
    Box(modifier.fillMaxSize().background(playerBackground)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 44.dp, vertical = 22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CobreBrandIcon(24.dp, monochrome = true)
                Spacer(Modifier.width(8.dp))
                TvIconButton(TvIcon.Back, "Voltar à biblioteca", onBack, size = 40.dp, iconSize = 20.dp)
                TvLabel("TOCANDO AGORA", Modifier.padding(start = 12.dp).weight(1f))
                if (vinylSide > 0) {
                    TvPill(if (vinylTurn) "Vire o disco" else if (vinylSide == 1) "Lado A" else "Lado B")
                    Spacer(Modifier.width(8.dp))
                }
                Box {
                    TvIconButton(TvIcon.More, "Opções do player", { playerOptionsOpen = true },
                        modifier = Modifier.focusProperties { down = timelineFocus },
                        size = 40.dp, iconSize = 20.dp, focusRequester = optionsFocus)
                    if (playerOptionsOpen) {
                        val offset = with(androidx.compose.ui.platform.LocalDensity.current) { 44.dp.roundToPx() }
                        Popup(alignment = Alignment.TopEnd, offset = IntOffset(0, offset),
                            onDismissRequest = ::closePlayerOptions,
                            properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
                            val firstOption = remember { FocusRequester() }
                            RequestFocusOnShow(firstOption)
                            val shape = RoundedCornerShape(14.dp)
                            Column(
                                Modifier.width(250.dp).heightIn(max = 360.dp).clip(shape).background(Panel)
                                    .border(1.dp, Hairline, shape).verticalScroll(rememberScrollState()).padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                TvOptionRow(if (jamOrder) "Abrir Cobre Jam" else "Fila de reprodução",
                                    onClick = { closePlayerOptions(); onQueue() }, icon = TvIcon.Playlist,
                                    modifier = Modifier.focusRequester(firstOption))
                                if (cinema || lyricsEnabled && lyrics != null) {
                                    TvOptionRow(if (cinema) "Sair do modo cinema" else "Letra em tela cheia",
                                        onToggleCinema, selected = cinema, icon = TvIcon.Cinema)
                                }
                                if (!cinema && meter == TvMeter.Off && lyricsEnabled && lyrics != null) {
                                    TvOptionRow(if (showLyrics) "Ocultar letra" else "Mostrar letra",
                                        onToggleLyrics, selected = showLyrics, icon = TvIcon.Lyrics)
                                }
                                if (!cinemaLyrics && meter == TvMeter.Off) {
                                    TvOptionRow(if (vinyl) "Mostrar capa" else "Mostrar vinil",
                                        onToggleVinyl, selected = vinyl, icon = TvIcon.Vinyl)
                                }
                                if (!cinema && onCycleMeter != null) {
                                    val action = when (meter) {
                                        TvMeter.Off -> "Mostrar VU"
                                        TvMeter.Vu -> "Mostrar espectro"
                                        TvMeter.Spectrum -> "Voltar à capa"
                                    }
                                    TvOptionRow(action, onCycleMeter, selected = meter != TvMeter.Off, icon = TvIcon.Replay)
                                }
                                TvOptionRow("Diagnóstico de áudio", { closePlayerOptions(); onAudioCheck() }, icon = TvIcon.SignalPath)
                                if (artist.isNotBlank()) {
                                    TvOptionRow("Sobre a banda", { closePlayerOptions(); onArtist() }, icon = TvIcon.Artists)
                                }
                                val sleepLeft = sleepRemainingMs()
                                TvOptionRow(if (sleepLeft > 0L) formatSleepRemaining(sleepLeft) else "Timer de sono",
                                    onSleepTimer, selected = sleepLeft > 0L, icon = TvIcon.Timer)
                                TvOptionRow("Fechar opções do player", ::closePlayerOptions, icon = TvIcon.Close)
                            }
                        }
                    }
                }
            }
            if (cinemaLyrics) {
                Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 52.dp, vertical = 12.dp)) {
                    Text(title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(artist, color = Muted, fontSize = 13.sp, maxLines = 1)
                    TvLyricsPanel(lyrics, false, positionMs, Modifier.padding(top = 20.dp).weight(1f).fillMaxWidth(), cinema = true)
                }
            } else Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(44.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(if (showLyrics) .8f else 1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    val coverSize = Modifier.sizeIn(maxWidth = if (showLyrics) 330.dp else 390.dp, maxHeight = if (showLyrics) 330.dp else 390.dp).aspectRatio(1f)
                    if (meter != TvMeter.Off && !cinema) TvAudioMeter(meter, playing, Modifier.fillMaxSize().padding(16.dp))
                    else if (vinyl) TvVinylRecord(cover, playing, coverSize)
                    else Box(coverSize.clip(coverShape).background(Panel).border(1.dp, Hairline, coverShape), contentAlignment = Alignment.Center) {
                        if (image != null) Image(image, "Capa de $album", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else CobreBrandIcon(60.dp, monochrome = true)
                    }
                }
                Column(Modifier.weight(if (showLyrics) 1.2f else 1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                    Text(title.ifBlank { "Nada tocando" }, color = TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(artist.ifBlank { null }, (album + (year?.let { " · $it" } ?: "")).ifBlank { null }).joinToString(" · "),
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