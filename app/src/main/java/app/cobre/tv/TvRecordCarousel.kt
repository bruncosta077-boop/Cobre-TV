package app.cobre.tv

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlin.math.abs
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class TvAlbumLayout(val key: String, val label: String) {
    Round("round", "Redondas"),
    Square("square", "Quadradas"),
    Records("records", "Discos");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: Round
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TvRecordCarousel(
    albums: List<DesktopAlbum>,
    origin: String,
    token: String,
    repository: DesktopLibraryRepository,
    restoreAlbumId: String?,
    onFocusRestored: () -> Unit,
    onOpen: (DesktopAlbum) -> Unit,
    contentEntry: FocusRequester?,
    onNavigateSidebar: () -> Unit,
    onNavigateToolbar: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (albums.isEmpty()) return
    val motion = tvMotionEnabled()
    val fallback = remember { FocusRequester() }
    val entry = contentEntry ?: fallback
    val openAlbum by rememberUpdatedState(onOpen)
    var focused by remember { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val initialPage = remember(albums) { albums.indexOfFirst { it.id == (restoreAlbumId ?: selectedId) }.coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = initialPage) { albums.size }
    var requestedPage by remember(albums) { mutableStateOf<Int?>(null) }
    val index = pager.currentPage.coerceIn(albums.indices)
    val selected = albums[index]

    LaunchedEffect(albums, pager) {
        val wanted = restoreAlbumId ?: selectedId
        val target = albums.indexOfFirst { it.id == wanted }.coerceAtLeast(0)
        if (pager.currentPage != target) pager.scrollToPage(target)
        snapshotFlow { pager.settledPage }.collect { page ->
            albums.getOrNull(page)?.let { selectedId = it.id }
        }
    }
    LaunchedEffect(albums, pager, origin, token, repository) {
        if (token.isBlank() && !origin.startsWith("$TV_PHONE_SCHEME://")) return@LaunchedEffect
        snapshotFlow { pager.targetPage }.collectLatest { target ->
            delay(100)
            coroutineScope {
                for (offset in listOf(-1, 1, -2, 2)) {
                    val trackId = albums.getOrNull(target + offset)?.coverTrackId ?: continue
                    launch { repository.loadCover(origin, trackId, token, CoverSize.Thumb) }
                }
            }
        }
    }
    LaunchedEffect(albums, restoreAlbumId) {
        if (restoreAlbumId != null && albums.any { it.id == restoreAlbumId }) {
            withFrameNanos { }
            if (runCatching { entry.requestFocus() }.isSuccess) onFocusRestored()
        }
    }
    LaunchedEffect(requestedPage, pager, motion) {
        val target = requestedPage ?: return@LaunchedEffect
        if (motion) pager.animateScrollToPage(target, animationSpec = tween(245, easing = FastOutSlowInEasing))
        else pager.scrollToPage(target)
        if (requestedPage == target) requestedPage = null
    }

    fun move(by: Int): Boolean {
        val current = requestedPage ?: pager.currentPage
        val next = (current + by).coerceIn(albums.indices)
        if (current == next) return false
        requestedPage = next
        return true
    }

    Column(
        modifier.focusRequester(entry).onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        if (!move(-1)) onNavigateSidebar()
                        true
                    }
                    Key.DirectionRight -> { move(1); true }
                    Key.DirectionUp -> onNavigateToolbar?.let { it(); true } ?: false
                    Key.DirectionCenter, Key.Enter -> {
                        if (event.nativeKeyEvent.repeatCount == 0) openAlbum(albums[(requestedPage ?: index).coerceIn(albums.indices)])
                        true
                    }
                    else -> false
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = "${selected.title}, ${selected.artist}, ${index + 1} de ${albums.size}"
                onClick(label = "Abrir álbum") { openAlbum(selected); true }
                customActions = listOf(
                    CustomAccessibilityAction("Álbum anterior") { move(-1) },
                    CustomAccessibilityAction("Próximo álbum") { move(1) },
                )
            }
            .focusable(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val width = minOf(305.dp, maxWidth * .58f, maxHeight * .94f).coerceAtLeast(1.dp)
            val height = width * .84f
            val sidePadding = ((maxWidth - width) / 2).coerceAtLeast(0.dp)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxWidth().height(height + 10.dp),
                    pageSize = PageSize.Fixed(width),
                    pageSpacing = 12.dp,
                    contentPadding = PaddingValues(horizontal = sidePadding),
                    key = { albums[it].id },
                    verticalAlignment = Alignment.CenterVertically,
                ) { page ->
                    val album = albums[page]
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.size(width, height).graphicsLayer {
                            if (motion) {
                                val offset = (pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                                val distance = abs(offset)
                                scaleX = 1f - distance * .12f
                                scaleY = scaleX
                                alpha = 1f - distance * .28f
                                rotationY = offset * 11f
                                cameraDistance = width.toPx() * 4f
                            }
                        }.pointerInput(album, page) {
                            detectTapGestures {
                                if (pager.currentPage == page) openAlbum(album) else requestedPage = page
                            }
                        },
                    ) {
                        Canvas(Modifier.align(Alignment.CenterEnd).padding(end = 3.dp).size(height * .90f)) {
                            val radius = size.minDimension / 2
                            drawCircle(Color(0xFF161412), radius)
                            for (groove in 1..9) {
                                drawCircle(Color(0xFF37302B), radius * (.44f + groove * .057f), style = Stroke(.65.dp.toPx()))
                            }
                            drawCircle(Color(0xFF98603E), radius * .27f)
                            drawCircle(Color(0xFF161412), radius * .034f)
                        }
                        TvCover(
                            album.coverTrackId, album.title, origin, token, repository, shape,
                            Modifier.align(Alignment.CenterStart).padding(start = 2.dp).size(height)
                                .border(if (focused && page == index) 2.dp else 1.dp, if (focused && page == index) Copper2 else Hairline, shape),
                            thumbnail = true,
                        )
                    }
                }
                Text(selected.title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp))
                val details = listOfNotNull(selected.artist.takeIf(String::isNotBlank), albumYear(selected)?.toString(), "${index + 1} de ${albums.size}")
                Text(details.joinToString(" · "), color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp, bottom = 12.dp))
            }
        }
    }
}
