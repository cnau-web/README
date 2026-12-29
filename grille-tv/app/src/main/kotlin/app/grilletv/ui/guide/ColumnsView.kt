package app.grilletv.ui.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private class ColumnMetrics(val width: Dp, val hour: Dp) {
    companion object {
        fun of(density: Density, fontScale: Float): ColumnMetrics {
            val k = fontScale.coerceIn(1f, 1.4f)
            return when (density) {
                Density.COMPACT -> ColumnMetrics(118.dp, 96.dp * k)
                Density.COMFORT -> ColumnMetrics(156.dp, 138.dp * k)
                Density.LARGE -> ColumnMetrics(212.dp, 190.dp * k)
            }
        }
    }
}

private val AXIS = 50.dp

/** Une colonne par chaîne, comme dans un magazine de programmes : les heures descendent. */
@Composable
fun ColumnsView(
    channels: List<Channel>,
    timeline: TimelineState,
    row: LazyListState,
    now: Int,
    density: Density,
    onProgramme: (Programme) -> Unit,
    onChannel: (Channel) -> Unit,
    onChannelMenu: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    bottom: Dp = 0.dp,
) {
    val screen = LocalDensity.current
    val metrics = remember(density, screen.fontScale) { ColumnMetrics.of(density, screen.fontScale) }
    val measurer = rememberTextMeasurer(0)
    val head = 58.dp
    BoxWithConstraints(modifier) {
        val height = with(screen) { (maxHeight - head - bottom).toPx() }
        val scale = with(screen) { metrics.hour.toPx() / 60f }
        SideEffect { timeline.measure(height, scale) }
        Row(Modifier.fillMaxSize().scrollable(timeline.scrollable, Orientation.Vertical, reverseDirection = true)) {
            Column(Modifier.width(AXIS).fillMaxHeight()) {
                ColumnCorner(timeline, Modifier.fillMaxWidth().height(head))
                HourAxis(timeline, now, measurer, Modifier.fillMaxWidth().weight(1f))
            }
            LazyRow(Modifier.weight(1f).fillMaxHeight(), row, PaddingValues(end = 12.dp)) {
                items(channels, key = { it.key }) { channel ->
                    Column(Modifier.width(metrics.width).fillMaxHeight()) {
                        ColumnHead(channel, metrics, { onChannel(channel) }, { onChannelMenu(channel) }, Modifier.fillMaxWidth().height(head))
                        ProgrammeColumn(channel, timeline, now, measurer, onProgramme, Modifier.fillMaxWidth().weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColumnHead(channel: Channel, metrics: ColumnMetrics, onOpen: () -> Unit, onMenu: () -> Unit, modifier: Modifier) {
    Box(
        modifier.combinedClickable(onClickLabel = "Voir la chaîne", onLongClickLabel = "Favori ou masquer", onLongClick = onMenu, onClick = onOpen),
        contentAlignment = Alignment.Center,
    ) {
        ChannelLogo(channel, metrics.width - 6.dp, 48.dp)
    }
}

@Composable
private fun ColumnCorner(timeline: TimelineState, modifier: Modifier) {
    val day by remember(timeline) { derivedStateOf { Format.day((timeline.firstMinute + 5).toInt()) } }
    val parts = Format.shortDay(day).split(' ')
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(parts.first().trimEnd('.'), style = Type.strong, color = Palette.Amber, maxLines = 1)
        Text(parts.last(), style = Type.section, color = Palette.Amber, maxLines = 1)
    }
}

@Composable
private fun HourAxis(timeline: TimelineState, now: Int, measurer: TextMeasurer, modifier: Modifier) {
    val labels = remember(measurer) { HashMap<String, TextLayoutResult>() }
    val hour = remember { Type.hour.copy(color = Palette.Screen) }
    val half = remember { Type.hourSmall.copy(color = Palette.Faint) }
    val current = remember { Type.strong.copy(color = Palette.Night) }
    Canvas(modifier.background(Palette.Night).clearAndSetSemantics { contentDescription = "Règle des heures, ${Format.time(now)}" }) {
        clipRect {
            var minute = ceil((timeline.firstMinute - 20) / 30f).toInt() * 30
            val nowY = timeline.toPixels(now)
            val pill = labels.getOrPut("*" + Format.time(now)) { measurer.measure(Format.time(now), current) }
            val shown = nowY >= 0f && nowY <= size.height
            val pillHeight = 20.dp.toPx()
            val pillTop = (nowY - pillHeight / 2).coerceAtLeast(0f)
            while (true) {
                val y = timeline.toPixels(minute)
                if (y > size.height) break
                val whole = minute % 60 == 0
                val text = Format.time(minute)
                val label = labels.getOrPut(text) { measurer.measure(text, if (whole) hour else half) }
                val covered = shown && y + label.size.height > pillTop && y < pillTop + pillHeight
                if (!covered) drawText(label, topLeft = Offset((size.width - label.size.width) / 2f, y + 3.dp.toPx()))
                minute += 30
            }
            if (shown) {
                drawRoundRect(Palette.Coral, Offset(3.dp.toPx(), pillTop), Size(size.width - 5.dp.toPx(), pillHeight), CornerRadius(pillHeight / 2))
                drawText(pill, topLeft = Offset((size.width - pill.size.width) / 2f - 1.dp.toPx(), pillTop + (pillHeight - pill.size.height) / 2f))
            }
        }
        if (labels.size > 200) labels.clear()
    }
}

@Composable
private fun ProgrammeColumn(channel: Channel, timeline: TimelineState, now: Int, measurer: TextMeasurer, onProgramme: (Programme) -> Unit, modifier: Modifier) {
    val row = remember(channel) { CellRow(channel) }
    val none = remember { FittedText("Programmes non communiqués") }
    Canvas(
        modifier
            .pointerInput(channel) {
                detectTapGestures { offset -> channel.airing(timeline.toMinute(offset.y))?.let(onProgramme) }
            }
            .semantics {
                val current = channel.airing(now)
                contentDescription = channel.name + (current?.let { ", en ce moment " + it.title } ?: "")
                if (current != null) onClick("Ouvrir le programme en cours") {
                    onProgramme(current)
                    true
                }
            },
    ) {
        clipRect {
            val current = timeline.toPixels(now)
            if (current >= 0f && current <= size.height) drawLine(Palette.Coral, Offset(0f, current), Offset(size.width, current), 2.dp.toPx())
            var position = channel.positionAt(timeline.firstMinute.toInt())
            var drawn = false
            while (position in 0 until channel.programmeCount) {
                val top = timeline.toPixels(channel.startOf(position))
                if (top > size.height) break
                drawColumnCell(row.cell(position), top, timeline.toPixels(channel.stopOf(position)), now, timeline, measurer)
                drawn = true
                position++
            }
            if (!drawn) {
                val text = none.fit(measurer, Type.small, (size.width - 20.dp.toPx()).toInt(), 3)
                drawText(text, Palette.Faint, Offset(10.dp.toPx(), 14.dp.toPx()))
            }
        }
    }
}

private fun DrawScope.drawColumnCell(cell: Cell, start: Float, stop: Float, now: Int, timeline: TimelineState, measurer: TextMeasurer) {
    val gap = 1.5.dp.toPx()
    val top = start + gap
    val bottom = stop - gap
    if (bottom - top < 1f) return
    val left = 3.dp.toPx()
    val width = size.width - 2 * left
    val radius = CornerRadius(min(10.dp.toPx(), (bottom - top) / 2))
    val airing = now in cell.start until cell.stop
    val past = cell.stop <= now
    val alpha = if (past) 0.5f else 1f
    drawRoundRect(if (airing) cell.colors.airing else cell.colors.rest, Offset(left, top), Size(width, bottom - top), radius, alpha = if (cell.filler) alpha * 0.55f else alpha)
    if (airing) {
        clipRect(left, top, left + width, timeline.toPixels(now)) {
            drawRoundRect(cell.colors.played, Offset(left, top), Size(width, bottom - top), radius)
        }
        val y = timeline.toPixels(now)
        drawLine(Palette.Coral, Offset(left, y), Offset(left + width, y), 1.5.dp.toPx(), alpha = 0.6f)
    }

    val visible = max(top, 0f)
    val room = bottom - visible
    if (room < 13.dp.toPx()) return
    val bar = 3.dp.toPx()
    val margin = min(8.dp.toPx(), room * 0.16f)
    if (!cell.filler) drawRoundRect(cell.colors.accent, Offset(left + 6.dp.toPx(), visible + margin), Size(bar, room - 2 * margin), CornerRadius(bar / 2), alpha = alpha)
    val textLeft = left + 15.dp.toPx()
    val textWidth = (width - 20.dp.toPx()).toInt()
    val line = 17.dp.toPx()
    clipRect(left, visible, left + width, bottom) {
        var y = visible + min(6.dp.toPx(), (room - 13.dp.toPx()) / 2)
        val ink = if (cell.filler) Palette.Faint else Palette.Screen
        // Une case très courte n'a de place que pour son titre.
        if (room < 40.dp.toPx()) {
            val title = cell.title.fit(measurer, SHORT, textWidth, 1)
            drawText(title, ink, Offset(textLeft, visible + (room - title.size.height) / 2), alpha = alpha)
            return@clipRect
        }
        val detail = cell.detail.fit(measurer, DETAIL, textWidth, 1)
        drawText(detail, if (cell.live && !past) Palette.Coral else Palette.Dim, Offset(textLeft, y), alpha = alpha)
        y += detail.size.height + 1.dp.toPx()
        val lines = ((bottom - y) / line).toInt().coerceIn(1, 3)
        val title = cell.title.fit(measurer, Type.strong, textWidth, lines)
        drawText(title, ink, Offset(textLeft, y), alpha = alpha)
        y += title.size.height + 2.dp.toPx()
        if (cell.hasThird && bottom - y > line) {
            val third = cell.third.fit(measurer, DETAIL, textWidth, 1)
            drawText(third, Palette.Dim, Offset(textLeft, y), alpha = alpha)
            y += third.size.height + 3.dp.toPx()
        }
        val rest = ((bottom - y - 4.dp.toPx()) / (16.dp.toPx())).toInt()
        if (cell.hasSynopsis && rest >= 2) {
            val synopsis = cell.synopsis.fit(measurer, DETAIL, textWidth, min(rest, 7))
            drawText(synopsis, Palette.Faint, Offset(textLeft, y), alpha = alpha)
        }
    }
}

private val DETAIL = Type.small.copy(color = Color.Unspecified)
private val SHORT = Type.small.copy(color = Color.Unspecified, fontWeight = Type.strong.fontWeight)
