package app.grilletv.ui.upcoming

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.core.picks.Pick
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.streaming.Announcement
import app.grilletv.core.streaming.Arrivals
import app.grilletv.core.streaming.StreamingPicks
import app.grilletv.ui.Format
import app.grilletv.ui.LocalLayout
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.StreamingState
import app.grilletv.ui.components.Card
import app.grilletv.ui.components.EmptyState
import app.grilletv.ui.components.PageHeader
import app.grilletv.ui.components.Pill
import app.grilletv.ui.components.PosterSkeleton
import app.grilletv.ui.components.PartHeader
import app.grilletv.ui.components.shelf
import app.grilletv.ui.components.toCard
import app.grilletv.ui.components.toComingCard
import app.grilletv.ui.evening.StyleSwitch
import app.grilletv.ui.guide.CountrySwitch
import app.grilletv.ui.theme.Icons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Les nouveautés et les temps forts à venir : demain, cette semaine, les semaines suivantes. */
@Composable
fun UpcomingScreen(model: MainViewModel, onOpen: (Card) -> Unit) {
    val upcoming by model.upcoming.collectAsStateWithLifecycle()
    val evenings by model.upcomingEvenings.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val status by model.status.collectAsStateWithLifecycle()
    val announcements by model.announcements.collectAsStateWithLifecycle()
    val streaming by model.streaming.collectAsStateWithLifecycle()
    val now by model.now.collectAsStateWithLifecycle()
    val schedule by model.schedule.collectAsStateWithLifecycle()
    val layout = LocalLayout.current
    val style = settings.cardStyle
    val shown = upcoming
    val list = rememberLazyListState()
    val today = remember(now / 60) { TvClock.today(Format.zone) }
    var open by rememberSaveable { mutableStateOf(setOf<String>()) }
    LaunchedEffect(settings.country, evenings) { list.scrollToItem(0) }
    LaunchedEffect(Unit) {
        model.loadAnnouncements()
        model.loadStreaming()
    }
    val periods by produceState(emptyList<Period>(), announcements, streaming.library, today) {
        value = withContext(Dispatchers.Default) { periods(announcements, streaming, today) }
    }
    fun cards(picks: List<Pick>) = picks.map { it.toCard(now, model.title(it.programme)) }

    LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(top = layout.top, bottom = layout.bottom + 24.dp)) {
        item("titre") {
            Column {
                PageHeader("À venir", status = "Nouveautés et temps forts des prochains jours") { StyleSwitch(style) { chosen -> model.change { it.copy(cardStyle = chosen) } } }
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    item("pays") { CountrySwitch(settings.country) { model.setCountry(it) } }
                    item("journée") { Pill("Toute la journée", !evenings, { model.showUpcomingEvenings(false) }) }
                    item("soirées") { Pill("Soirées", evenings, { model.showUpcomingEvenings(true) }, icon = Icons.Moon) }
                }
            }
        }
        if (shown == null) {
            item("attente") {
                if (!schedule.isEmpty || status.opening || status.progress != null || status.checking) PosterSkeleton(Modifier.padding(top = 20.dp))
                else EmptyState(Icons.Calendar, "Le guide n’est pas encore là", "Les prochains temps forts apparaîtront dès le premier téléchargement du guide.", action = "Télécharger", onAction = { model.refreshGuides() })
            }
        } else {
            fun add(key: String, title: String, picks: List<Pick>, wide: Boolean = false, hint: String = "") =
                shelf(key, title, cards(picks), style, onOpen, hint, wide, expanded = key in open, onExpand = { open = open + key })
            add("nouvelles", "Nouvelles séries et saisons", shown.newSeries)
            add("films", "Films à ne pas manquer", shown.films)
            for (day in shown.days) {
                val away = ChronoUnit.DAYS.between(today, day.day)
                add("jour-${day.day}", if (away == 1L) "Demain" else Format.longDay(day.day), day.picks, hint = if (away > 1) "dans $away jours" else "")
            }
            add("sport", "Sport", shown.sport, wide = true)
            add("docs", "Documentaires et concerts", shown.documentaries, wide = true)
            add("divertissement", "Divertissement", shown.shows, wide = true)
        }
        if (periods.isNotEmpty()) {
            item("semaines") { PartHeader("Dans les prochaines semaines", "Sorties annoncées par les chaînes et les plateformes", Modifier.padding(top = 38.dp)) }
            for (p in periods) shelf(p.key, p.title, p.cards, style, onOpen, expanded = p.key in open, onExpand = { open = open + p.key })
        }
    }
}

/** Sorties regroupées par semaine, puis par mois. */
@Immutable
private class Period(val key: String, val title: String, val cards: List<Card>)

/** Au-delà de l'horizon du guide, les sorties les plus attendues de chaque période d'abord. */
private fun periods(announcements: List<Announcement>, streaming: StreamingState, today: LocalDate): List<Period> {
    val arrivals = Arrivals.of(streaming.library, announcements, streaming.region, today)
    val periods = arrivals.groupBy { a ->
        val days = ChronoUnit.DAYS.between(today, a.date)
        when {
            days < 7 -> "Dans les 7 jours"
            days < 14 -> "La semaine suivante"
            else -> Format.inMonth(a.date, today)
        }
    }
    val dated = periods.entries.sortedBy { (_, list) -> list.minOf { it.date } }.map { (title, list) ->
        Period("période-$title", title, list.take(PER_PERIOD).mapNotNull { a -> a.title?.toComingCard(today) ?: a.announcement?.toCard(today) })
    }
    val later = streaming.library?.let { StreamingPicks.coming(it.upcoming, today) }.orEmpty()
        .filter { StreamingPicks.release(it, today)?.isDated == false }.sortedByDescending { StreamingPicks.anticipation(it, today) }.take(PER_PERIOD)
    return if (later.isEmpty()) dated else dated + Period("période-plus-tard", "Annoncés, sans date précise", later.map { it.toComingCard(today) })
}

private const val PER_PERIOD = 30
