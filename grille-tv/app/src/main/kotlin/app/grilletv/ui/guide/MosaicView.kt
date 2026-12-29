package app.grilletv.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.grilletv.core.guide.Genre
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.data.Density
import app.grilletv.ui.components.ChannelLogo
import app.grilletv.ui.components.Picture
import app.grilletv.ui.components.ProgressLine
import app.grilletv.ui.components.pressable
import app.grilletv.ui.kindLine
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type

private val Shade = Brush.verticalGradient(0f to Color(0x800B0D14), 0.35f to Color(0x000B0D14), 0.6f to Color(0x000B0D14), 1f to Color(0xD90B0D14))
private val Frame = RoundedCornerShape(12.dp)

/** Toutes les chaînes en images, comme un mur d'écrans. */
@Composable
fun MosaicView(
    items: List<GridItem>,
    moment: Moment,
    grid: LazyGridState,
    now: Int,
    density: Density,
    onProgramme: (Programme) -> Unit,
    onChannel: (Channel) -> Unit,
    onChannelMenu: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    bottom: Dp = 0.dp,
) {
    // Sur un téléphone, même étroit : trois, deux ou une image de front.
    val minimum = when (density) {
        Density.COMPACT -> 100.dp
        Density.COMFORT -> 150.dp
        Density.LARGE -> 300.dp
    }
    LazyVerticalGrid(
        GridCells.Adaptive(minimum),
        modifier.fillMaxSize(),
        grid,
        PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottom),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(
            items,
            key = { it.key },
            span = { if (it is GridItem.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { it is GridItem.Row },
        ) { item ->
            when (item) {
                is GridItem.Header -> Text(item.label, style = Type.section, color = Palette.Screen, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                is GridItem.Row -> Screen(item.channel, moment, now, density, onProgramme, onChannel, onChannelMenu)
            }
        }
    }
}

@Composable
private fun Screen(channel: Channel, moment: Moment, now: Int, density: Density, onProgramme: (Programme) -> Unit, onChannel: (Channel) -> Unit, onChannelMenu: (Channel) -> Unit) {
    val p = remember(channel, moment, now) { moment.programme(channel, now) }
    val compact = density == Density.COMPACT
    Column(
        Modifier.pressable({ if (p != null) onProgramme(p) else onChannel(channel) }, { onChannelMenu(channel) }, "Ouvrir la fiche"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(Frame)) {
            Picture(p?.image.orEmpty(), Modifier.fillMaxSize(), Palette.of(p?.genre ?: Genre.OTHER))
            Box(Modifier.fillMaxSize().background(Shade))
            ChannelLogo(channel, if (compact) 38.dp else 48.dp, if (compact) 24.dp else 30.dp, Modifier.align(Alignment.TopStart).padding(0.dp), Palette.Seat.copy(alpha = 0.86f))
            if (p != null) {
                TimeTag(p, now, Modifier.align(Alignment.BottomStart).padding(start = 9.dp, bottom = 9.dp))
                if (p.isAiring(now)) ProgressLine(p.progress(now), Modifier.align(Alignment.BottomCenter).fillMaxWidth(), height = 3.dp)
            }
        }
        if (p != null) {
            Column {
                Text(p.headline, style = if (compact) Type.strong else Type.card, color = Palette.Screen, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
                val kind = p.kindLine()
                if (!compact && kind.isNotEmpty()) Row { Text(kind, style = Type.small, color = Palette.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        } else {
            Text(channel.name, style = Type.strong, color = Palette.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
