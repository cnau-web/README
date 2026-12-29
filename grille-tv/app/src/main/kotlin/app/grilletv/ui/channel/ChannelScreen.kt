package app.grilletv.ui.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.core.catalogue.Theme
import app.grilletv.core.guide.Genre
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.TvClock
import app.grilletv.ui.Format
import app.grilletv.ui.LocalLayout
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.components.ChannelLogo
import app.grilletv.ui.components.EmptyState
import app.grilletv.ui.components.IconAction
import app.grilletv.ui.components.OutlinedTag
import app.grilletv.ui.components.Picture
import app.grilletv.ui.components.Pill
import app.grilletv.ui.components.ProgressLine
import app.grilletv.ui.components.Tag
import app.grilletv.ui.components.pressable
import app.grilletv.ui.kindLine
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Toute la programmation d'une chaîne, jour par jour. */
@Composable
fun ChannelScreen(channelKey: String, model: MainViewModel, onProgramme: (Programme) -> Unit, onBack: () -> Unit) {
    val schedule by model.schedule.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val now by model.now.collectAsStateWithLifecycle()
    val layout = LocalLayout.current
    val channel = remember(schedule, channelKey) { schedule.channel(channelKey) }
    if (channel == null) {
        Column(Modifier.fillMaxSize().padding(top = layout.top)) {
            IconAction(Icons.Back, "Retour", onBack, Modifier.padding(8.dp))
            EmptyState(Icons.Tv, "Chaîne introuvable", "Elle n’est plus décrite par le guide.")
        }
        return
    }
    val today = Format.day(now)
    val days = remember(channel, today) { days(channel, today) }
    var offset by rememberSaveable(channelKey) { mutableStateOf(0) }
    val day = today.plusDays(offset.toLong())
    val programmes = remember(channel, day) {
        // La journée d'une chaîne commence au petit matin, pas à minuit.
        channel.between(TvClock.minute(day, LocalTime.of(5, 0), Format.zone), TvClock.minute(day.plusDays(1), LocalTime.of(5, 0), Format.zone))
    }
    val list = rememberLazyListState()
    LaunchedEffect(channelKey, day) {
        val current = programmes.indexOfFirst { it.stop > now }
        list.scrollToItem(if (offset == 0 && current > 0) (current - 1).coerceAtLeast(0) else 0)
    }
    Column(Modifier.fillMaxSize().padding(top = layout.top)) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconAction(Icons.Back, "Retour", onBack)
            ChannelLogo(channel, 76.dp, 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(channel.name, style = Type.title, color = Palette.Screen, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(describe(channel), style = Type.small, color = Palette.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val favourite = channel.key in settings.favourites
            IconAction(
                if (favourite) Icons.StarFilled else Icons.Star,
                if (favourite) "Retirer des favoris" else "Ajouter aux favoris",
                { model.graph.settings.toggleFavourite(channel.key) },
                tint = if (favourite) Palette.Amber else Palette.Screen,
            )
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            items(days, key = { it.toString() }) { d ->
                val index = ChronoUnit.DAYS.between(today, d).toInt()
                Pill(if (index == 0) "Aujourd’hui" else if (index == 1) "Demain" else Format.shortDay(d), offset == index, { offset = index })
            }
        }
        if (programmes.isEmpty()) {
            EmptyState(Icons.Calendar, "Programmes non communiqués", "La chaîne n’a pas publié sa programmation pour cette journée.")
        } else {
            LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = layout.bottom + 24.dp)) {
                items(programmes, key = { it.start }) { ProgrammeRow(it, now, onProgramme) }
            }
        }
    }
}

private fun days(channel: Channel, today: LocalDate): List<LocalDate> {
    if (channel.programmeCount == 0) return listOf(today)
    val last = Format.day(channel.guideEnd - 90)
    return generateSequence(today) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.take(16).toList().ifEmpty { listOf(today) }
}

private fun describe(channel: Channel): String = buildList {
    if (channel.number > 0) add("Canal ${channel.number}")
    add(channel.identity.themes[0].takeIf { it != Theme.INTERNATIONAL }?.label.orEmpty())
    add(channel.platform)
    add(channel.country.label)
}.filter { it.isNotEmpty() }.distinct().joinToString(" · ")

@Composable
private fun ProgrammeRow(p: Programme, now: Int, onProgramme: (Programme) -> Unit) {
    val airing = p.isAiring(now)
    val past = p.stop <= now
    Row(
        Modifier
            .fillMaxWidth()
            .pressable({ onProgramme(p) }, label = "Ouvrir la fiche")
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (airing) Palette.Seat else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 9.dp)
            .alpha(if (past) 0.5f else 1f),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(Format.time(p.start), style = Type.hourStrong, color = if (airing) Palette.Coral else Palette.Amber, modifier = Modifier.width(44.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val sport = p.genre == Genre.SPORT
            Text(p.headline, style = Type.card, color = if (p.isFiller) Palette.Faint else Palette.Screen, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val line = listOf(p.kindLine(), if (sport) "" else p.episodeTitle, Format.duration(p.minutes)).filter { it.isNotEmpty() }.joinToString(" · ")
            Text(line, style = Type.small, color = Palette.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (airing) ProgressLine(p.progress(now), Modifier.fillMaxWidth().padding(top = 4.dp))
            else if (p.hasDescription && p.minutes >= 40 && !past) Text(p.description, style = Type.small, color = Palette.Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (p.isLive || p.isPremiere || p.age >= 12) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                    if (p.isLive) Tag("Direct", color = Palette.Coral)
                    if (p.isPremiere) Tag("Inédit")
                    if (p.age >= 12) OutlinedTag("−${p.age}")
                }
            }
        }
        if (p.hasImage && p.minutes >= 25) Picture(p.image, Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(9.dp)), Palette.of(p.genre))
    }
}
