package app.grilletv.ui.guide

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.data.Density
import app.grilletv.ui.Format
import app.grilletv.ui.components.ChannelLogo
import app.grilletv.ui.components.Picture
import app.grilletv.ui.components.ProgressLine
import app.grilletv.ui.kindLine
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type

/** Chaîne par chaîne : ce qui passe, ce qui suit. */
@Composable
fun LiveList(
    items: List<GridItem>,
    moment: Moment,
    list: LazyListState,
    now: Int,
    density: Density,
    onProgramme: (Programme) -> Unit,
    onChannel: (Channel) -> Unit,
    onChannelMenu: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    bottom: Dp = 0.dp,
) {
    LazyColumn(modifier.fillMaxSize(), list, PaddingValues(top = 4.dp, bottom = bottom)) {
        items(items, key = { it.key }, contentType = { it is GridItem.Row }) { item ->
            when (item) {
                is GridItem.Header -> Text(item.label, style = Type.section, color = Palette.Screen, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp))
                is GridItem.Row -> LiveRow(item.channel, moment, now, density, onProgramme, onChannel, onChannelMenu)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiveRow(channel: Channel, moment: Moment, now: Int, density: Density, onProgramme: (Programme) -> Unit, onChannel: (Channel) -> Unit, onChannelMenu: (Channel) -> Unit) {
    val current = remember(channel, moment, now) { moment.programme(channel, now) }
    val following = remember(channel, current) { current?.let { channel.nextAfter(it.start) } }
    val compact = density == Density.COMPACT
    val large = density == Density.LARGE
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                onLongClickLabel = "Favori ou masquer",
                onLongClick = { onChannelMenu(channel) },
                onClickLabel = "Ouvrir la fiche",
                onClick = { if (current != null) onProgramme(current) else onChannel(channel) },
            )
            .padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChannelLogo(
            channel,
            if (compact) 52.dp else 64.dp,
            if (compact) 34.dp else 44.dp,
            Modifier.clip(RoundedCornerShape(9.dp)).combinedClickable(onClickLabel = "Voir la chaîne", onLongClick = { onChannelMenu(channel) }, onClick = { onChannel(channel) }),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (current == null) {
                Text(channel.name, style = Type.card, color = Palette.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Programmes non communiqués", style = Type.small, color = Palette.Faint)
            } else {
                CurrentTexts(current, now, large)
                if (following != null && !compact) {
                    Text(
                        Format.time(following.start) + "  " + following.headline,
                        style = Type.small,
                        color = Palette.Faint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (current != null && !compact && current.hasImage) {
            Picture(
                current.image,
                Modifier.width(if (large) 136.dp else 100.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)),
                Palette.of(current.genre),
            )
        }
    }
}

@Composable
private fun CurrentTexts(p: Programme, now: Int, large: Boolean) {
    Text(p.headline, style = Type.card, color = Palette.Screen, maxLines = if (large) 2 else 1, overflow = TextOverflow.Ellipsis)
    val kind = p.kindLine()
    if (large && kind.isNotEmpty()) Text(kind, style = Type.small, color = Palette.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (p.isAiring(now)) {
            Text(Format.time(p.start), style = Type.hourSmall, color = Palette.Dim)
            ProgressLine(p.progress(now), Modifier.weight(1f))
            Text(Format.time(p.stop), style = Type.hourSmall, color = Palette.Dim)
        } else {
            Text(Format.range(p) + (if (large || kind.isEmpty()) "" else " · $kind"), style = Type.small, color = Palette.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Étiquette d'horaire posée sur une image. */
@Composable
internal fun TimeTag(p: Programme, now: Int, modifier: Modifier = Modifier) {
    Box(modifier) {
        Text(
            if (p.isAiring(now)) "Jusqu’à " + Format.time(p.stop) else Format.time(p.start),
            style = Type.tiny,
            color = Palette.Screen,
        )
    }
}
