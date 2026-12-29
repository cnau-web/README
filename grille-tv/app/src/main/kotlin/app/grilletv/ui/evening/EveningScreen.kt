package app.grilletv.ui.evening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.core.picks.ChannelEvening
import app.grilletv.core.picks.Evening
import app.grilletv.core.picks.Pick
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.TvClock
import app.grilletv.data.CardStyle
import app.grilletv.ui.Format
import app.grilletv.ui.LocalLayout
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.components.Card
import app.grilletv.ui.components.ChannelLogo
import app.grilletv.ui.components.EmptyState
import app.grilletv.ui.components.Hero
import app.grilletv.ui.components.PageHeader
import app.grilletv.ui.components.Picture
import app.grilletv.ui.components.Pill
import app.grilletv.ui.components.PosterSkeleton
import app.grilletv.ui.components.SectionHeader
import app.grilletv.ui.components.Segmented
import app.grilletv.ui.components.pressable
import app.grilletv.ui.components.shelf
import app.grilletv.ui.components.toCard
import app.grilletv.ui.guide.CountrySwitch
import app.grilletv.ui.kindLine
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import java.time.LocalDate

/** La soirée en grandes affiches : ce qui mérite d'être regardé, toutes chaînes confondues. */
@Composable
fun EveningScreen(model: MainViewModel, onOpen: (Card) -> Unit, onProgramme: (Programme) -> Unit, onChannel: (Channel) -> Unit) {
    val evening by model.evening.collectAsStateWithLifecycle()
    val offset by model.eveningOffset.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val now by model.now.collectAsStateWithLifecycle()
    val schedule by model.schedule.collectAsStateWithLifecycle()
    val hasGuide = !schedule.isEmpty
    val layout = LocalLayout.current
    val style = settings.cardStyle
    val shown = evening
    val list = rememberLazyListState()
    LaunchedEffect(offset, settings.country) { list.scrollToItem(0) }
    var open by rememberSaveable(offset) { mutableStateOf(setOf<String>()) }
    val today = TvClock.eveningDay(now)
    val day = today.plusDays(offset.toLong())
    fun cards(picks: List<Pick>) = picks.map { it.toCard(now, model.title(it.programme)) }

    LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = layout.bottom + 24.dp)) {
        val waiting = shown == null && (hasGuide || status.opening || status.progress != null || status.checking)
        val hero = style == CardStyle.POSTERS && (waiting || shown?.headline?.isNotEmpty() == true)
        // L'affiche et le titre ne font qu'un : quand l'affiche arrive, elle reste en haut de l'écran.
        item("tête") {
            if (hero) Hero(remember(shown, now) { cards(shown?.headline.orEmpty()) }, onOpen, (layout.height * 0.62f).coerceIn(300.dp, 620.dp), wide = layout.wide)
            Column(Modifier.padding(top = if (hero) 8.dp else layout.top)) {
                PageHeader(
                    if (offset == 0) "Ce soir" else if (offset == 1) "Demain soir" else Format.mediumDay(day) + " au soir",
                    status = if (offset < 2) Format.longDay(day) else "Dans $offset jours",
                ) { StyleSwitch(style) { chosen -> model.change { it.copy(cardStyle = chosen) } } }
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    item("pays") { CountrySwitch(settings.country) { model.setCountry(it) } }
                    items(7) { index ->
                        Pill(eveningLabel(index, today), offset == index, { model.showEvening(index) })
                    }
                }
            }
        }
        when {
            shown == null -> item("attente") {
                if (waiting) PosterSkeleton(Modifier.padding(top = 20.dp))
                else EmptyState(Icons.Moon, "Le guide n’est pas encore là", "Les affiches de la soirée apparaîtront dès le premier téléchargement du guide.", action = "Télécharger", onAction = { model.refreshGuides() })
            }
            shown.isEmpty -> item("vide") { EmptyState(Icons.Moon, "Soirée non communiquée", "Les chaînes n’ont pas encore publié leurs programmes pour cette soirée.") }
            else -> {
                shelves(shown, style, open, { open = open + it }, { cards(it) }, onOpen)
                channels(shown, now, onProgramme, onChannel)
            }
        }
    }
}

private fun LazyListScope.shelves(
    evening: Evening,
    style: CardStyle,
    open: Set<String>,
    onExpand: (String) -> Unit,
    cards: (List<Pick>) -> List<Card>,
    onOpen: (Card) -> Unit,
) {
    if (style == CardStyle.LIST) shelf("une", "À ne pas manquer", cards(evening.headline), style, onOpen, preview = 8)
    fun add(key: String, title: String, picks: List<Pick>, wide: Boolean = false) =
        shelf(key, title, cards(picks), style, onOpen, wide = wide, expanded = key in open, onExpand = { onExpand(key) })
    add("films", "Films", evening.films)
    add("series", "Séries", evening.series)
    add("sport", "Sport", evening.sport, wide = true)
    add("docs", "Documentaires et concerts", evening.documentaries, wide = true)
    add("divertissement", "Divertissement et magazines", evening.shows, wide = true)
}

/** Première et seconde partie de soirée des grandes chaînes, dans l'ordre de la télécommande. */
private fun LazyListScope.channels(evening: Evening, now: Int, onProgramme: (Programme) -> Unit, onChannel: (Channel) -> Unit) {
    if (evening.byChannel.isEmpty()) return
    item("chaînes-titre") { SectionHeader("Chaîne par chaîne", Modifier.padding(top = 26.dp, bottom = 4.dp)) }
    items(evening.byChannel, key = { "chaîne-" + it.channel.key }, contentType = { "chaîne" }) { ChannelRow(it, now, onProgramme, onChannel) }
}

@Composable
private fun ChannelRow(evening: ChannelEvening, now: Int, onProgramme: (Programme) -> Unit, onChannel: (Channel) -> Unit) {
    val first = evening.programmes.first()
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ChannelLogo(evening.channel, 60.dp, 40.dp, Modifier.pressable({ onChannel(evening.channel) }, label = "Voir la chaîne"))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Column(Modifier.fillMaxWidth().pressable({ onProgramme(first) }, label = "Ouvrir la fiche"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (first.isAiring(now)) "En ce moment" else Format.time(first.start), style = Type.overline, color = if (first.isAiring(now)) Palette.Coral else Palette.Amber)
                Text(first.headline, style = Type.card, color = Palette.Screen, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val line = listOf(first.kindLine(), Format.duration(first.minutes)).filter { it.isNotEmpty() }.joinToString(" · ")
                Text(line, style = Type.small, color = Palette.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            for (p in evening.programmes.drop(1).take(2)) {
                Text(
                    Format.time(p.start) + "  " + p.headline,
                    style = Type.small,
                    color = Palette.Dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().pressable({ onProgramme(p) }, label = "Ouvrir la fiche").padding(top = 3.dp),
                )
            }
        }
        Box(Modifier.width(112.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Palette.Stage).pressable({ onProgramme(first) }, label = "Ouvrir la fiche")) {
            Picture(first.image, Modifier.fillMaxSize(), Palette.of(first.genre))
        }
    }
}

private fun eveningLabel(index: Int, today: LocalDate): String = when (index) {
    0 -> "Ce soir"
    1 -> "Demain"
    else -> Format.shortDay(today.plusDays(index.toLong()))
}

/** Affiches ou liste. */
@Composable
fun StyleSwitch(style: CardStyle, onChange: (CardStyle) -> Unit) {
    Segmented(CardStyle.values().toList(), style, { it.label }, onChange, icon = { if (it == CardStyle.POSTERS) Icons.Posters else Icons.List })
    Spacer(Modifier.size(8.dp))
}
