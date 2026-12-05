package app.cobre.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.tv.material3.Text

// ---------------------------------------------------------------------------------------------
// Paleta. Os valores são atualizados pelo CobreTvTheme (tema claro/escuro e cor do álbum tocando).
// ---------------------------------------------------------------------------------------------
internal const val DEFAULT_ACCENT = 0xFFC9773FL
internal var Copper by mutableStateOf(Color(DEFAULT_ACCENT))
internal var Copper2 by mutableStateOf(Color(0xFFE6A06A))
internal var Bg by mutableStateOf(Color(0xFF0C0B0A))
internal var Panel by mutableStateOf(Color(0xFF171513))
internal var PanelHi by mutableStateOf(Color(0xFF24211F))
internal var Hairline by mutableStateOf(Color(0xFF2A2623))
internal var Muted by mutableStateOf(Color(0xFFA39A92))
internal var TextPrimary by mutableStateOf(Color(0xFFF3EEE8))

/** Cor do texto/ícone sobre o destaque (preto em destaques claros, branco nos escuros). */
internal val OnAccent: Color get() = if (Copper.luminance() > 0.55f) Color(0xFF1A1613) else Color.White

// ---------------------------------------------------------------------------------------------
// Foco do controle remoto: escala suave + anel claro. Funciona com qualquer forma (círculo, cartão…).
// ---------------------------------------------------------------------------------------------
@Composable
internal fun tvMotionEnabled(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(context) {
        runCatching { android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
            .getOrDefault(1f) > 0f
    }
}

internal fun Modifier.tvPanelMotion(destination: Any?): Modifier = composed {
    val enabled = tvMotionEnabled()
    val progress = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(destination, enabled) {
        if (enabled) {
            progress.snapTo(.92f)
            progress.animateTo(1f, tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        } else progress.snapTo(1f)
    }
    graphicsLayer {
        alpha = progress.value
        translationX = (1f - progress.value) * 56.dp.toPx()
    }
}

internal fun Modifier.tvClickable(
    shape: Shape,
    enabled: Boolean = true,
    focusedScale: Float = 1.05f,
    ringWidth: Dp = 3.dp,
    onClick: () -> Unit,
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val animate = tvMotionEnabled()
    val scale by animateFloatAsState(if (focused) focusedScale.coerceAtMost(1.045f) else 1f,
        if (animate) tween(105, easing = androidx.compose.animation.core.FastOutSlowInEasing) else androidx.compose.animation.core.snap(),
        label = "tv-focus-scale",
    )
    val interaction = remember { MutableInteractionSource() }
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(ringWidth, TextPrimary, shape) else Modifier)
        .clip(shape)
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
}

// ---------------------------------------------------------------------------------------------
// Ícones desenhados em Canvas (não dependem de fonte nem de biblioteca de ícones).
// ---------------------------------------------------------------------------------------------
internal val TvBackgroundChoices = listOf("copper" to "Cobre", "album" to "Capa do álbum", "blue" to "Azul", "olive" to "Oliva", "solid" to "Liso")
internal val TvAccentChoices = listOf("album" to "Capa · app", "lyrics" to "Capa · letras", "copper" to "Cobre", "blue" to "Azul", "olive" to "Oliva")
internal val LocalTvBackground = staticCompositionLocalOf { "copper" }
internal val LocalTvLyricsAccent = staticCompositionLocalOf { Color(DEFAULT_ACCENT) }

internal fun tvReadableAccent(color: Color, light: Boolean): Color {
    val background = if (light) Color(0xFFF4F1EC) else Color(0xFF0C0B0A)
    val target = if (light) Color.Black else Color.White
    var result = color
    repeat(12) {
        val first = result.luminance()
        val second = background.luminance()
        val contrast = (maxOf(first, second) + .05f) / (minOf(first, second) + .05f)
        if (contrast >= 4.5f) return result
        result = lerp(result, target, .15f)
    }
    return result
}

internal fun tvBackdrop(mode: String, album: Color): Brush {
    val color = when (mode) {
        "album" -> album
        "blue" -> Color(0xFF477D9A)
        "olive" -> Color(0xFF77834A)
        else -> Color(DEFAULT_ACCENT)
    }
    val tint = if (mode == "solid") Bg else lerp(Bg, color, if (Bg.luminance() > .5f) .12f else .24f)
    return Brush.linearGradient(listOf(tint, Bg))
}

internal enum class TvIcon {
    Up, Down, Play, Pause, Next, Previous, Shuffle, Repeat, RepeatOne, Albums, Artists, Star, Search, Filter, Replay, Settings, NowPlaying, Lyrics, SignalPath, Timer, Back, Refresh, Vinyl, Palette, Computer, Info, Close, Backup, Playlist, More, Cinema,
}

@Composable
internal fun TvIconView(icon: TvIcon, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawTvIcon(icon, tint) }
}

/** Marca sempre presente. O modo neutro conserva o cobre; no player e no ambiente fica monocromática. */
@Composable
internal fun CobreBrandIcon(size: Dp, monochrome: Boolean = false, modifier: Modifier = Modifier) {
    val filter = remember(monochrome) {
        if (monochrome) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    }
    Image(
        painter = painterResource(R.mipmap.ic_launcher),
        contentDescription = "Cobre",
        modifier = modifier.size(size).clip(RoundedCornerShape(size * .24f)),
        colorFilter = filter,
    )
}

internal fun DrawScope.drawTvIcon(icon: TvIcon, tint: Color) {
    val s = size.minDimension / 24f
    when (icon) {
        TvIcon.Filter -> {
            strokePath(tint, s, 1.6f) { u ->
                moveTo(4f * u, 6f * u); lineTo(20f * u, 6f * u)
                moveTo(4f * u, 12f * u); lineTo(20f * u, 12f * u)
                moveTo(4f * u, 18f * u); lineTo(20f * u, 18f * u)
            }
            disc(tint, s, 9f, 6f, 2.4f)
            disc(tint, s, 15f, 12f, 2.4f)
            disc(tint, s, 8f, 18f, 2.4f)
        }
        TvIcon.Play -> {
            fillPoly(tint, s, 8f, 5f, 8f, 19f, 19.5f, 12f)
        }
        TvIcon.Pause -> {
            bar(tint, s, 6.5f, 5f, 4f, 14f, 1.2f)
            bar(tint, s, 13.5f, 5f, 4f, 14f, 1.2f)
        }
        TvIcon.Next -> {
            fillPoly(tint, s, 5f, 5.5f, 5f, 18.5f, 15f, 12f)
            bar(tint, s, 16.5f, 5.5f, 2.8f, 13f, 1.2f)
        }
        TvIcon.Previous -> {
            fillPoly(tint, s, 19f, 5.5f, 19f, 18.5f, 9f, 12f)
            bar(tint, s, 4.7f, 5.5f, 2.8f, 13f, 1.2f)
        }
        TvIcon.Shuffle -> {
            strokePath(tint, s, 2f) { u ->
                moveTo(3f * u, 7f * u)
                lineTo(7f * u, 7f * u)
                cubicTo(12f * u, 7f * u, 12f * u, 17f * u, 17f * u, 17f * u)
                lineTo(18.5f * u, 17f * u)
            }
            strokePath(tint, s, 2f) { u ->
                moveTo(3f * u, 17f * u)
                lineTo(7f * u, 17f * u)
                cubicTo(12f * u, 17f * u, 12f * u, 7f * u, 17f * u, 7f * u)
                lineTo(18.5f * u, 7f * u)
            }
            fillPoly(tint, s, 18f, 4.5f, 18f, 9.5f, 22f, 7f)
            fillPoly(tint, s, 18f, 14.5f, 18f, 19.5f, 22f, 17f)
        }
        TvIcon.Repeat -> {
            strokePath(tint, s, 2f) { u ->
                moveTo(4.5f * u, 12f * u)
                lineTo(4.5f * u, 10f * u)
                quadraticBezierTo(4.5f * u, 7.5f * u, 7f * u, 7.5f * u)
                lineTo(16.5f * u, 7.5f * u)
            }
            strokePath(tint, s, 2f) { u ->
                moveTo(19.5f * u, 12f * u)
                lineTo(19.5f * u, 14f * u)
                quadraticBezierTo(19.5f * u, 16.5f * u, 17f * u, 16.5f * u)
                lineTo(7.5f * u, 16.5f * u)
            }
            fillPoly(tint, s, 16f, 4.5f, 16f, 10.5f, 20.5f, 7.5f)
            fillPoly(tint, s, 8f, 13.5f, 8f, 19.5f, 3.5f, 16.5f)
        }
        TvIcon.RepeatOne -> {
            strokePath(tint, s, 2f) { u ->
                moveTo(4.5f * u, 12f * u)
                lineTo(4.5f * u, 10f * u)
                quadraticBezierTo(4.5f * u, 7.5f * u, 7f * u, 7.5f * u)
                lineTo(16.5f * u, 7.5f * u)
            }
            strokePath(tint, s, 2f) { u ->
                moveTo(19.5f * u, 12f * u)
                lineTo(19.5f * u, 14f * u)
                quadraticBezierTo(19.5f * u, 16.5f * u, 17f * u, 16.5f * u)
                lineTo(7.5f * u, 16.5f * u)
            }
            fillPoly(tint, s, 16f, 4.5f, 16f, 10.5f, 20.5f, 7.5f)
            fillPoly(tint, s, 8f, 13.5f, 8f, 19.5f, 3.5f, 16.5f)
            strokePath(tint, s, 1.8f) { u ->
                moveTo(10.6f * u, 10.6f * u)
                lineTo(12.2f * u, 9.6f * u)
                lineTo(12.2f * u, 14.4f * u)
            }
        }
        TvIcon.Albums -> {
            ring(tint, s, 12f, 12f, 8.2f, 1.9f)
            disc(tint, s, 12f, 12f, 2.3f)
        }
        TvIcon.Playlist -> {
            line(tint, s, 4f, 6f, 20f, 6f, 1.7f)
            line(tint, s, 4f, 11f, 13f, 11f, 1.7f)
            line(tint, s, 4f, 16f, 10f, 16f, 1.7f)
            fillPoly(tint, s, 15f, 11f, 15f, 19f, 21f, 15f)
        }
        TvIcon.Artists -> {
            ring(tint, s, 12f, 8f, 3.7f, 1.9f)
            strokePath(tint, s, 1.9f) { u ->
                moveTo(5f * u, 20f * u)
                cubicTo(5f * u, 14.2f * u, 19f * u, 14.2f * u, 19f * u, 20f * u)
            }
        }
        TvIcon.Star -> {
            val path = Path()
            val points = listOf(12f to 2.5f, 14.8f to 8.3f, 21.2f to 9.2f, 16.6f to 13.7f, 17.7f to 20.3f, 12f to 17.2f, 6.3f to 20.3f, 7.4f to 13.7f, 2.8f to 9.2f, 9.2f to 8.3f)
            path.moveTo(points.first().first * s, points.first().second * s)
            points.drop(1).forEach { path.lineTo(it.first * s, it.second * s) }
            path.close()
            drawPath(path, tint, style = Stroke(width = 1.8f * s, join = StrokeJoin.Round))
        }
        TvIcon.Search -> {
            ring(tint, s, 10.5f, 10.5f, 6.2f, 2f)
            line(tint, s, 15f, 15f, 21f, 21f, 2.2f)
        }
        TvIcon.Replay -> {
            bar(tint, s, 3.5f, 13f, 3f, 8f, 1.1f)
            bar(tint, s, 8.5f, 9f, 3f, 12f, 1.1f)
            bar(tint, s, 13.5f, 5f, 3f, 16f, 1.1f)
            bar(tint, s, 18.5f, 10f, 3f, 11f, 1.1f)
        }
        TvIcon.Settings -> {
            ring(tint, s, 12f, 12f, 3.1f, 1.9f)
            ring(tint, s, 12f, 12f, 6.6f, 1.9f)
            line(tint, s, 20.4f, 12f, 22.4f, 12f, 2.2f)
            line(tint, s, 17.94f, 17.94f, 19.35f, 19.35f, 2.2f)
            line(tint, s, 12f, 20.4f, 12f, 22.4f, 2.2f)
            line(tint, s, 6.06f, 17.94f, 4.65f, 19.35f, 2.2f)
            line(tint, s, 3.6f, 12f, 1.6f, 12f, 2.2f)
            line(tint, s, 6.06f, 6.06f, 4.65f, 4.65f, 2.2f)
            line(tint, s, 12f, 3.6f, 12f, 1.6f, 2.2f)
            line(tint, s, 17.94f, 6.06f, 19.35f, 4.65f, 2.2f)
        }
        TvIcon.NowPlaying -> {
            bar(tint, s, 4.5f, 10f, 3.2f, 9f, 1.4f)
            bar(tint, s, 10.4f, 4.5f, 3.2f, 14.5f, 1.4f)
            bar(tint, s, 16.3f, 8f, 3.2f, 11f, 1.4f)
        }
        TvIcon.Cinema -> {
            strokePath(tint, s, 1.8f) { u ->
                moveTo(4f * u, 10f * u); lineTo(4f * u, 5f * u); lineTo(9f * u, 5f * u)
                moveTo(15f * u, 5f * u); lineTo(20f * u, 5f * u); lineTo(20f * u, 10f * u)
                moveTo(4f * u, 14f * u); lineTo(4f * u, 19f * u); lineTo(9f * u, 19f * u)
                moveTo(15f * u, 19f * u); lineTo(20f * u, 19f * u); lineTo(20f * u, 14f * u)
            }
        }
        TvIcon.Lyrics -> {
            line(tint, s, 4f, 6f, 15f, 6f, 1.8f)
            line(tint, s, 4f, 10f, 12f, 10f, 1.8f)
            line(tint, s, 4f, 14f, 10f, 14f, 1.8f)
            line(tint, s, 17f, 5f, 17f, 16f, 1.8f)
            ring(tint, s, 15.2f, 17f, 2f, 1.6f)
        }
        TvIcon.Timer -> {
            ring(tint, s, 12f, 13.5f, 7f, 1.9f)
            line(tint, s, 12f, 13.5f, 12f, 9.5f, 1.9f)
            line(tint, s, 9.5f, 3.5f, 14.5f, 3.5f, 2f)
            line(tint, s, 12f, 3.5f, 12f, 6.5f, 2f)
        }
        TvIcon.SignalPath -> {
            line(tint, s, 2.5f, 12f, 6f, 12f, 2f)
            line(tint, s, 6f, 12f, 8.5f, 7f, 2f)
            line(tint, s, 8.5f, 7f, 12f, 17f, 2f)
            line(tint, s, 12f, 17f, 15.5f, 9f, 2f)
            line(tint, s, 15.5f, 9f, 18f, 12f, 2f)
            line(tint, s, 18f, 12f, 21.5f, 12f, 2f)
        }
        TvIcon.Back -> {
            strokePath(tint, s, 2.3f) { u ->
                moveTo(15f * u, 5f * u)
                lineTo(8f * u, 12f * u)
                lineTo(15f * u, 19f * u)
            }
        }
        TvIcon.Refresh -> {
            arc(tint, s, 12f, 12f, 7.5f, 40f, 280f, 2f)
            fillPoly(tint, s, 20.45f, 10.4f, 20.35f, 4.99f, 15.14f, 9.36f)
        }
        TvIcon.Vinyl -> {
            ring(tint, s, 12f, 12f, 8.4f, 1.9f)
            ring(tint, s, 12f, 12f, 4.4f, 1.5f)
            disc(tint, s, 12f, 12f, 1.3f)
        }
        TvIcon.Palette -> {
            strokePath(tint, s, 1.8f) { u ->
                moveTo(12f * u, 3f * u)
                cubicTo(6f * u, 3f * u, 3f * u, 7f * u, 3f * u, 12f * u)
                cubicTo(3f * u, 17f * u, 7f * u, 21f * u, 12f * u, 21f * u)
                cubicTo(14f * u, 21f * u, 14f * u, 18f * u, 13f * u, 16f * u)
                cubicTo(12f * u, 14f * u, 14f * u, 13f * u, 16f * u, 13f * u)
                cubicTo(19f * u, 13f * u, 21f * u, 12f * u, 21f * u, 10f * u)
                cubicTo(21f * u, 6f * u, 17f * u, 3f * u, 12f * u, 3f * u)
                close()
            }
            listOf(7f to 9f, 11f to 6.5f, 16f to 8.5f).forEach { (x, y) -> drawCircle(tint, radius = 0.8f * s, center = Offset(x * s, y * s)) }
        }
        TvIcon.Computer -> {
            drawRoundRect(tint, topLeft = Offset(3f * s, 4f * s), size = Size(18f * s, 12f * s), cornerRadius = CornerRadius(1.5f * s), style = Stroke(width = 1.8f * s))
            line(tint, s, 12f, 16.5f, 12f, 19f, 1.8f)
            line(tint, s, 8f, 20f, 16f, 20f, 1.8f)
        }
        TvIcon.Info -> {
            ring(tint, s, 12f, 12f, 9f, 1.8f)
            drawCircle(tint, radius = 1f * s, center = Offset(12f * s, 8f * s))
            line(tint, s, 12f, 11f, 12f, 16.5f, 1.8f)
        }
        TvIcon.More -> {
            for (x in listOf(5f, 12f, 19f)) drawCircle(tint, radius = 1.65f * s, center = Offset(x * s, 12f * s))
        }
        TvIcon.Up, TvIcon.Down -> {
            val upper = if (icon == TvIcon.Up) 14f else 10f
            val lower = 24f - upper
            line(tint, s, 7f, upper, 12f, lower, 1.8f)
            line(tint, s, 12f, lower, 17f, upper, 1.8f)
        }
        TvIcon.Close -> {
            line(tint, s, 6f, 6f, 18f, 18f, 2f)
            line(tint, s, 18f, 6f, 6f, 18f, 2f)
        }
        TvIcon.Backup -> {
            drawRoundRect(tint, Offset(4f * s, 9f * s), Size(16f * s, 11f * s), CornerRadius(2f * s), style = Stroke(width = 1.8f * s))
            line(tint, s, 12f, 16f, 12f, 4f, 1.8f)
            line(tint, s, 8.5f, 7.5f, 12f, 4f, 1.8f)
            line(tint, s, 15.5f, 7.5f, 12f, 4f, 1.8f)
        }
    }
}

private fun DrawScope.fillPoly(color: Color, s: Float, vararg p: Float) {
    val path = Path()
    path.moveTo(p[0] * s, p[1] * s)
    var i = 2
    while (i < p.size) { path.lineTo(p[i] * s, p[i + 1] * s); i += 2 }
    path.close()
    drawPath(path, color)
}
private fun DrawScope.bar(color: Color, s: Float, x: Float, y: Float, w: Float, h: Float, r: Float) =
    drawRoundRect(color, Offset(x * s, y * s), Size(w * s, h * s), CornerRadius(r * s, r * s))
private fun DrawScope.ring(color: Color, s: Float, cx: Float, cy: Float, r: Float, w: Float) =
    drawCircle(color, radius = r * s, center = Offset(cx * s, cy * s), style = Stroke(width = w * s))
private fun DrawScope.disc(color: Color, s: Float, cx: Float, cy: Float, r: Float) =
    drawCircle(color, radius = r * s, center = Offset(cx * s, cy * s))
private fun DrawScope.line(color: Color, s: Float, x1: Float, y1: Float, x2: Float, y2: Float, w: Float) =
    drawLine(color, Offset(x1 * s, y1 * s), Offset(x2 * s, y2 * s), strokeWidth = w * s, cap = StrokeCap.Round)
private fun DrawScope.arc(color: Color, s: Float, cx: Float, cy: Float, r: Float, start: Float, sweep: Float, w: Float) =
    drawArc(
        color, start, sweep, false,
        topLeft = Offset((cx - r) * s, (cy - r) * s), size = Size(2f * r * s, 2f * r * s),
        style = Stroke(width = w * s, cap = StrokeCap.Round),
    )
private fun DrawScope.strokePath(color: Color, s: Float, width: Float, build: Path.(Float) -> Unit) {
    val path = Path()
    path.build(s)
    drawPath(path, color, style = Stroke(width = width * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

// ---------------------------------------------------------------------------------------------
// Componentes básicos
// ---------------------------------------------------------------------------------------------
@Composable
internal fun TvLabel(text: String, modifier: Modifier = Modifier, color: Color = Copper2) {
    Text(
        text, color = color, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium, letterSpacing = 1.6.sp, maxLines = 1, modifier = modifier,
    )
}

@Composable
internal fun TvPill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.border(1.dp, Copper.copy(alpha = .65f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Copper2, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: TvIcon? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    compact: Boolean = false,
    active: Boolean = false,
) {
    val foreground = when {
        primary -> OnAccent
        active -> Copper2
        compact -> Muted
        else -> TextPrimary
    }
    Row(
        modifier
            .height(if (compact) 27.dp else 34.dp)
            .alpha(if (enabled) 1f else .45f)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .tvClickable(RoundedCornerShape(50), enabled, if (compact) 1.02f else 1.05f, onClick = onClick)
            .background(if (primary) Copper else if (active) Copper.copy(alpha = .12f) else if (compact) Color.Transparent else PanelHi)
            .padding(horizontal = if (compact) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            TvIconView(icon, foreground, if (compact) 13.dp else 16.dp)
            Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
        }
        Text(text, color = foreground, fontSize = if (compact) 10.sp else 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun TvIconButton(
    icon: TvIcon,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 19.dp,
    primary: Boolean = false,
    active: Boolean = false,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
) {
    val tint = when {
        primary -> OnAccent
        active -> Copper2
        else -> TextPrimary
    }
    Box(
        modifier
            .size(size)
            .alpha(if (enabled) 1f else .4f)
            .semantics { contentDescription = description }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .tvClickable(CircleShape, enabled, if (primary) 1.08f else 1.12f, onClick = onClick)
            .background(if (primary) Copper else if (active) Copper.copy(alpha = .18f) else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) { TvIconView(icon, tint, iconSize) }
}
