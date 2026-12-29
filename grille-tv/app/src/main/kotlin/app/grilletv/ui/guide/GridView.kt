package app.grilletv.ui.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.data.Density
import app.grilletv.ui.Format
import app.grilletv.ui.components.ChannelLogo
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Dimensions de la grille pour une densité donnée. */
class GridMetrics(val row: Dp, val channel: Dp, val halfHour: Dp, val lines: Int, val third: Boolean) {
    companion object {
        fun of(density: Density, fontScale: Float): GridMetrics {
            val k = fontScale.coerceIn(1f, 1.4f)
            return when (density) {
                Density.COMPACT -> GridMetrics(50.dp * k, 66.dp, 88.dp, 1, false)
                Density.COMFORT -> GridMetrics(66.dp * k, 78.dp, 112.dp, 2, false)
                Density.LARGE -> GridMetrics(92.dp * k, 92.dp, 150.dp, 2, true)
            }
        }
    }
}

/** Ligne de la grille : une chaîne, ou l'intitulé d'un bouquet. */
sealed interface GridItem {
    val key: String

    class Header(val label: String, override val key: String) : GridItem
    class Row(val channel: Channel) : GridItem {
        override val key: String get() = channel.key
    }
}

fun gridItems(content: app.grilletv.ui.GuideContent): List<GridItem> {
    val grouped = content.filter.theme == null && !content.filter.favouritesOnly
    if (!grouped) return content.channels.map { GridItem.Row(it) }
    val out = ArrayList<GridItem>(content.channels.size + 24)
    var last = ""
    for (channel in content.channels) {
        val label = channel.identity.themes[0].label + " · " + channel.country.label
        if (label != last) {
            out.add(GridItem.Header(label, "bouquet:$label"))
            last = label
        }
        out.add(GridItem.Row(channel))
    }
    return out
}

@Composable
fun GridView(
    items: List<GridItem>,
    timeline: TimelineState,
    list: LazyListState,
    now: Int,
    density: Density,
    favourites: Set<String>,
    onProgramme: (Programme) -> Unit,
    onChannel: (Channel) -> Unit,
    onChannelMenu: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    bottom: Dp = 0.dp,
) {
    val screen = LocalDensity.current
    val metrics = remember(density, screen.fontScale) { GridMetrics.of(density, screen.fontScale) }
    val measurer = rememberTextMeasurer(0)
    BoxWithConstraints(modifier) {
        val width = with(screen) { (maxWidth - metrics.channel).toPx() }
        val scale = with(screen) { metrics.halfHour.toPx() / 30f }
        SideEffect { timeline.measure(width, scale) }
        Column(Modifier.fillMaxSize().scrollable(timeline.scrollable, Orientation.Horizontal, reverseDirection = true)) {
            Row(Modifier.fillMaxWidth().height(32.dp)) {
                DayCorner(timeline, Modifier.width(metrics.channel).fillMaxHeight())
                TimeRuler(timeline, now, measurer, Modifier.weight(1f).fillMaxHeight())
            }
            LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = bottom)) {
                items(items, key = { it.key }, contentType = { it is GridItem.Row }) { item ->
                    when (item) {
                        is GridItem.Header -> GroupHeader(item.label)
                        is GridItem.Row -> Row(Modifier.fillMaxWidth().height(metrics.row)) {
                            ChannelCell(item.channel, metrics, item.channel.key in favourites, { onChannel(item.channel) }, { onChannelMenu(item.channel) })
                            ProgrammeLane(item.channel, timeline, now, metrics, measurer, onProgramme, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(label: String) {
    Text(
        label,
        style = Type.section,
        color = Palette.Screen,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 18.dp, bottom = 8.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelCell(channel: Channel, metrics: GridMetrics, favourite: Boolean, onOpen: () -> Unit, onMenu: () -> Unit) {
    Box(
        Modifier
            .width(metrics.channel)
            .fillMaxHeight()
            .combinedClickable(onClickLabel = "Voir la chaîne", onLongClickLabel = "Favori ou masquer", onLongClick = onMenu, onClick = onOpen)
            .padding(start = 8.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        ChannelLogo(channel, metrics.channel - 13.dp, minOf(metrics.row - 10.dp, 62.dp))
        if (favourite) Icon(Icons.StarFilled, "Favori", Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).size(12.dp), tint = Palette.Amber)
    }
}

/** Jour affiché au bord gauche de la grille. */
@Composable
private fun DayCorner(timeline: TimelineState, modifier: Modifier) {
    val day by remember(timeline) { derivedStateOf { Format.day((timeline.firstMinute + 5).toInt()) } }
    Box(modifier.background(Palette.Night), contentAlignment = Alignment.Center) {
        Text(Format.shortDay(day), style = Type.strong, color = Palette.Amber, maxLines = 1)
    }
}

/** Règle des heures, avec l'heure qu'il est. */
@Composable
private fun TimeRuler(timeline: TimelineState, now: Int, measurer: TextMeasurer, modifier: Modifier) {
    val labels = remember(measurer) { HashMap<String, TextLayoutResult>() }
    val hour = remember { Type.hour.copy(color = Palette.Screen) }
    val half = remember { Type.small.copy(color = Palette.Faint) }
    val current = remember { Type.strong.copy(color = Palette.Night) }
    Canvas(modifier.clearAndSetSemantics { contentDescription = "Règle des heures, ${Format.time(now)}" }) {
        clipRect {
            val from = timeline.firstMinute
            var minute = ceil((from - 20) / 30f).toInt() * 30
            val nowX = timeline.toPixels(now)
            val pill = labels.getOrPut("*" + Format.time(now)) { measurer.measure(Format.time(now), current) }
            val pillWidth = pill.size.width + 14.dp.toPx()
            val pillLeft = (nowX - pillWidth / 2).coerceAtLeast(0f)
            val pillShown = nowX >= -1f && nowX <= size.width
            while (true) {
                val x = timeline.toPixels(minute)
                if (x > size.width) break
                val text = Format.time(minute)
                val whole = minute % 60 == 0
                val label = labels.getOrPut(text) { measurer.measure(text, if (whole) hour else half) }
                val left = x + 6.dp.toPx()
                val covered = pillShown && left < pillLeft + pillWidth + 4.dp.toPx() && left + label.size.width > pillLeft - 4.dp.toPx()
                drawLine(Palette.Rail, Offset(x, size.height - (if (whole) 9 else 5).dp.toPx()), Offset(x, size.height), 1.dp.toPx())
                // Au bord gauche, une heure à moitié sortie s'efface au lieu de laisser un bout de chiffre.
                val seen = ((left + label.size.width) / label.size.width).coerceIn(0f, 1f)
                if (!covered && seen > 0.5f) drawText(label, topLeft = Offset(left, (size.height - label.size.height) / 2f), alpha = seen * 2 - 1)
                minute += 30
            }
            if (pillShown) {
                val height = 20.dp.toPx()
                val top = (size.height - height) / 2
                drawRoundRect(Palette.Coral, Offset(pillLeft, top), Size(pillWidth, height), CornerRadius(height / 2))
                drawText(pill, topLeft = Offset(pillLeft + 7.dp.toPx(), (size.height - pill.size.height) / 2f))
                drawLine(Palette.Coral, Offset(nowX, top + height), Offset(nowX, size.height), 2.dp.toPx())
            }
        }
        if (labels.size > 200) labels.clear()
    }
}

/** Les programmes d'une chaîne, dessinés d'un trait. */
@Composable
private fun ProgrammeLane(
    channel: Channel,
    timeline: TimelineState,
    now: Int,
    metrics: GridMetrics,
    measurer: TextMeasurer,
    onProgramme: (Programme) -> Unit,
    modifier: Modifier,
) {
    val row = remember(channel) { CellRow(channel) }
    val none = remember { FittedText("Programmes non communiqués") }
    Canvas(
        modifier
            .pointerInput(channel) {
                detectTapGestures { offset -> channel.airing(timeline.toMinute(offset.x))?.let(onProgramme) }
            }
            .semantics {
                val current = channel.airing(now)
                val next = channel.nextAfter(now)
                contentDescription = buildString {
                    append(channel.name)
                    if (current != null) append(", en ce moment ").append(current.title).append(" jusqu’à ").append(Format.time(current.stop))
                    if (next != null) append(", puis à ").append(Format.time(next.start)).append(" ").append(next.title)
                }
                if (current != null) onClick("Ouvrir le programme en cours") {
                    onProgramme(current)
                    true
                }
            },
    ) {
        clipRect {
            // L'heure qu'il est passe derrière les cases : elle ne barre aucun titre.
            val current = timeline.toPixels(now)
            if (current >= 0f && current <= size.width) drawLine(Palette.Coral, Offset(current, 0f), Offset(current, size.height), 2.dp.toPx())
            val first = timeline.firstMinute
            var position = channel.positionAt(first.toInt())
            var drawn = false
            while (position in 0 until channel.programmeCount) {
                val left = timeline.toPixels(channel.startOf(position))
                if (left > size.width) break
                drawCell(row.cell(position), left, timeline.toPixels(channel.stopOf(position)), now, timeline, metrics, measurer)
                drawn = true
                position++
            }
            if (!drawn) {
                val text = none.fit(measurer, Type.small, size.width.toInt(), 1)
                drawText(text, Palette.Faint, Offset(12.dp.toPx(), (size.height - text.size.height) / 2f))
            }
        }
    }
}

private fun DrawScope.drawCell(cell: Cell, start: Float, stop: Float, now: Int, timeline: TimelineState, metrics: GridMetrics, measurer: TextMeasurer) {
    val gap = 1.5.dp.toPx()
    val left = start + gap
    val right = stop - gap
    if (right - left < 1f) return
    val top = 3.dp.toPx()
    val height = size.height - 2 * top
    val radius = CornerRadius(min(10.dp.toPx(), (right - left) / 2))
    val airing = now in cell.start until cell.stop
    val past = cell.stop <= now
    val alpha = if (past) 0.5f else 1f
    drawRoundRect(if (airing) cell.colors.airing else cell.colors.rest, Offset(left, top), Size(right - left, height), radius, alpha = if (cell.filler) alpha * 0.55f else alpha)
    if (airing) {
        clipRect(left, top, timeline.toPixels(now), top + height) {
            drawRoundRect(cell.colors.played, Offset(left, top), Size(right - left, height), radius)
        }
        val x = timeline.toPixels(now)
        drawLine(Palette.Coral, Offset(x, top), Offset(x, top + height), 1.5.dp.toPx(), alpha = 0.6f)
    }

    // Le texte reste au bord de l'écran tant que le programme y est visible.
    val visible = max(left, 0f)
    val room = right - visible
    val bar = 3.dp.toPx()
    val barLeft = visible + 7.dp.toPx()
    if (room > 14.dp.toPx() && !cell.filler) {
        drawRoundRect(cell.colors.accent, Offset(barLeft, top + 9.dp.toPx()), Size(bar, height - 18.dp.toPx()), CornerRadius(bar / 2), alpha = alpha)
    }
    val textLeft = barLeft + bar + 7.dp.toPx()
    // Par paliers, pour ne pas remettre le texte en forme à chaque pixel.
    val step = 10.dp.toPx()
    val textWidth = (((right - textLeft - 5.dp.toPx()) / step).toInt() * step).toInt()
    if (textWidth < 26.dp.toPx()) return
    val title = cell.title.fit(measurer, if (metrics.third) Type.card else TITLE, textWidth, metrics.lines)
    // Une heure coupée se lirait de travers : elle disparaît si la case est trop étroite.
    val detail = cell.detail.fit(measurer, DETAIL, textWidth, 1).takeIf { !it.didOverflowWidth }
    val third = if (metrics.third && cell.hasThird) cell.third.fit(measurer, DETAIL, textWidth, 1) else null
    var total = title.size.height + (detail?.size?.height ?: 0) + (third?.size?.height ?: 0)
    val showThird = third != null && total <= height - 6.dp.toPx()
    if (third != null && !showThird) total -= third.size.height
    var y = top + (height - total) / 2
    drawText(title, if (cell.filler) Palette.Faint else Palette.Screen, Offset(textLeft, y), alpha = alpha)
    y += title.size.height
    if (third != null && showThird) {
        drawText(third, Palette.Dim, Offset(textLeft, y), alpha = alpha)
        y += third.size.height
    }
    if (detail != null) drawText(detail, if (cell.live && !past) Palette.Coral else Palette.Dim, Offset(textLeft, y), alpha = alpha)
}

private val TITLE = Type.strong
private val DETAIL = Type.small.copy(color = Color.Unspecified)
