package app.cobre.tv

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun TvAlbumBooklet(
    album: DesktopAlbum,
    origin: String,
    token: String,
    repository: DesktopLibraryRepository,
    onDismiss: () -> Unit,
) {
    var retry by remember { mutableIntStateOf(0) }
    val search by produceState<Result<List<TvBookletEdition>>?>(null, album.id, retry) {
        value = null
        value = bookletLoad { TvBookletRepository.editions(album) }
    }
    val editions = search?.getOrNull().orEmpty()
    var selectedId by remember(album.id) { mutableStateOf<String?>(null) }
    val selected = editions.firstOrNull { it.id == selectedId } ?: editions.firstOrNull()?.takeIf { best ->
        best.score >= 4 && editions.count { it.score == best.score } == 1
    }
    var back by remember(selected?.id) { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    val credits by produceState<Result<TvBookletCredits>?>(null, selected?.id, retry) {
        value = null
        if (selected != null) value = bookletLoad { TvBookletRepository.credits(selected) }
    }
    val art by produceState<Result<Bitmap?>?>(null, selected?.id, back, retry) {
        value = null
        if (back && selected != null) value = bookletLoad { TvBookletRepository.backCover(selected) }
    }
    val closeFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        RequestFocusOnShow(closeFocus)
        Column(Modifier.fillMaxWidth(.88f).widthIn(max = 840.dp)
            .height((LocalConfiguration.current.screenHeightDp * .82f).dp)
            .clip(RoundedCornerShape(18.dp)).background(Panel).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(album.title, color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(album.artist, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (selected != null && editions.size > 1) TvButton(if (selecting) "Ver créditos" else "Outra edição",
                    { selecting = !selecting }, compact = true, icon = TvIcon.Albums)
                TvIconButton(TvIcon.Close, "Fechar encarte", onDismiss, focusRequester = closeFocus)
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.width(188.dp).fillMaxHeight(), horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.size(176.dp).clip(RoundedCornerShape(10.dp)).background(PanelHi),
                        contentAlignment = Alignment.Center) {
                        if (!back) TvCover(album.coverTrackId, album.title, origin, token, repository,
                            RoundedCornerShape(10.dp), Modifier.fillMaxSize())
                        else {
                            val bitmap = art?.getOrNull()
                            val image = remember(bitmap) { bitmap?.asImageBitmap() }
                            if (image != null) Image(image, "Contracapa", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            else Text(if (art == null) "Abrindo contracapa…" else "Contracapa indisponível",
                                color = Muted, fontSize = 12.sp, modifier = Modifier.padding(14.dp))
                        }
                    }
                    if (selected != null) TvButton(if (back) "Ver capa" else "Ver contracapa", { back = !back },
                        compact = true, icon = TvIcon.Albums)
                    Text("MusicBrainz · Cover Art Archive", color = Muted, fontSize = 10.sp)
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    when {
                        search == null -> BookletMessage("Procurando a edição…")
                        search?.isFailure == true -> {
                            BookletMessage("O MusicBrainz está indisponível.")
                            TvButton("Tentar de novo", { retry++ }, compact = true, icon = TvIcon.Refresh)
                        }
                        editions.isEmpty() -> BookletMessage("Nenhuma edição corresponde ao álbum e ao artista na biblioteca.")
                        selected == null || selecting -> BookletScroller(keyScroll = false) {
                            Text("Edições encontradas", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            editions.forEach { edition ->
                                TvButton(edition.label, {
                                    selectedId = edition.id
                                    selecting = false
                                }, icon = TvIcon.Albums, compact = true, active = selected?.id == edition.id,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                        else -> BookletScroller {
                            Text(selected.label, color = Copper2, fontSize = 12.sp)
                            val available = credits?.getOrNull()
                            when {
                                credits == null -> BookletMessage("Carregando créditos…")
                                credits?.isFailure == true -> {
                                    BookletMessage("Os créditos estão indisponíveis no momento.")
                                    TvButton("Tentar de novo", { retry++ }, compact = true, icon = TvIcon.Refresh)
                                }
                                available != null -> {
                                    CreditGroup("Produção e técnica", available.production)
                                    CreditGroup("Músicos", available.musicians)
                                    if (available.production.isEmpty() && available.musicians.isEmpty()) {
                                        BookletMessage("Esta edição ainda não tem créditos cadastrados.")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookletScroller(keyScroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val remote = if (!keyScroll) Modifier else Modifier.onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) false else when (event.key) {
            Key.DirectionDown -> if (scroll.canScrollForward) {
                scope.launch { scroll.animateScrollBy(180f) }; true
            } else false
            Key.DirectionUp -> if (scroll.canScrollBackward) {
                scope.launch { scroll.animateScrollBy(-180f) }; true
            } else false
            else -> false
        }
    }.focusable()
    Column(Modifier.fillMaxSize().then(remote).verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun BookletMessage(value: String) {
    Text(value, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
}

@Composable
private fun CreditGroup(label: String, entries: List<TvBookletCredit>) {
    if (entries.isEmpty()) return
    Text(label, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
    entries.forEach { entry ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(entry.name, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(entry.roles.joinToString(" · "), color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1.1f))
        }
    }
}

private suspend fun <T> bookletLoad(block: suspend () -> T): Result<T> = try { Result.success(block()) }
catch (cancelled: CancellationException) { throw cancelled }
catch (failure: Exception) { Result.failure(failure) }
