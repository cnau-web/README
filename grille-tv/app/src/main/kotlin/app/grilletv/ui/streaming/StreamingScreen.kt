package app.grilletv.ui.streaming

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.streaming.Offer
import app.grilletv.core.streaming.Platforms
import app.grilletv.core.streaming.Region
import app.grilletv.core.streaming.StreamingPicks
import app.grilletv.core.streaming.StreamingSelection
import app.grilletv.core.streaming.Title
import app.grilletv.core.streaming.TitleKind
import app.grilletv.data.CardStyle
import app.grilletv.ui.Format
import app.grilletv.ui.LocalLayout
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.StreamingState
import app.grilletv.ui.components.Card
import app.grilletv.ui.components.EmptyState
import app.grilletv.ui.components.Hero
import app.grilletv.ui.components.PageHeader
import app.grilletv.ui.components.Pill
import app.grilletv.ui.components.PosterSkeleton
import app.grilletv.ui.components.Segmented
import app.grilletv.ui.components.UpdateLine
import app.grilletv.ui.components.shelf
import app.grilletv.ui.components.toCard
import app.grilletv.ui.components.toComingCard
import app.grilletv.ui.evening.StyleSwitch
import app.grilletv.ui.theme.Icons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Netflix, Prime Video, Disney+, HBO Max… : ce qui vient d'arriver, ce qui marche, ce qui arrive. */
@Composable
fun StreamingScreen(model: MainViewModel, onOpen: (Card) -> Unit) {
    val state by model.streaming.collectAsStateWithLifecycle()
    val platform by model.platform.collectAsStateWithLifecycle()
    val kind by model.titleKind.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val layout = LocalLayout.current
    val style = settings.cardStyle
    val today = remember(state) { TvClock.today(Format.zone) }
    val list = rememberLazyListState()
    var open by rememberSaveable { mutableStateOf(setOf<String>()) }
    LaunchedEffect(Unit) { model.loadStreaming() }
    LaunchedEffect(platform, kind, state.region) { list.scrollToItem(0) }
    val library = state.library
    val selection by produceState<StreamingSelection?>(null, library, platform, kind) {
        value = library?.let { withContext(Dispatchers.Default) { StreamingPicks.select(it, today, platform, kind) } }
    }
    val shown = selection
    // Seules les plateformes dont on connaît des titres sont proposées.
    val platforms = remember(library, state.region) {
        val all = Platforms.of(state.region)
        if (library == null) all else all.filter { p -> library.titles.any { t -> t.streaming.any { p.matches(it.platform) } } }
    }

    LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = layout.bottom + 24.dp)) {
        val hero = style == CardStyle.POSTERS && (shown?.headline?.isNotEmpty() ?: state.loading)
        item("tête") {
            if (hero) Hero(remember(shown) { shown?.headline.orEmpty().map { it.toCard(today, arrival(it, today)) } }, onOpen, (layout.height * 0.6f).coerceIn(300.dp, 600.dp), wide = layout.wide)
            Column(Modifier.padding(top = if (hero) 8.dp else layout.top)) {
                PageHeader("Streaming", status = statusText(state)) { StyleSwitch(style) { chosen -> model.change { it.copy(cardStyle = chosen) } } }
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    item("toutes") { Pill("Toutes", platform == null, { model.choosePlatform(null) }) }
                    items(platforms, key = { it.label }) { p -> Pill(p.label, platform == p, { model.choosePlatform(if (platform == p) null else p) }, dot = Color(p.color)) }
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                    item("genre") { Segmented(listOf(null, TitleKind.MOVIE, TitleKind.SHOW), kind, { if (it == null) "Tout" else if (it == TitleKind.MOVIE) "Films" else "Séries" }, { model.chooseKind(it) }) }
                    item("pays") { Segmented(Region.values().toList(), settings.streamingRegion, { it.label }, { model.chooseRegion(it) }) }
                }
                UpdateLine(null, state.loading && library != null)
            }
        }
        when {
            shown == null && state.loading -> item("attente") { PosterSkeleton(Modifier.padding(top = 20.dp)) }
            shown == null -> item("vide") {
                EmptyState(Icons.Play, "Catalogues indisponibles", (state.problem ?: "Les nouveautés n’ont pas pu être chargées") + ". Le guide télé, lui, reste consultable.", action = "Réessayer", onAction = { model.loadStreaming(force = true) })
            }
            shown.isEmpty -> item("rien") { EmptyState(Icons.Play, "Rien de neuf ici", "Aucune nouveauté récente sur cette plateforme pour ce choix.") }
            else -> {
                fun add(key: String, title: String, titles: List<Title>, hint: String = "", card: (Int, Title) -> Card = { _, t -> t.toCard(today, arrival(t, today)) }) =
                    shelf(key, title, titles.mapIndexed(card), style, onOpen, hint, expanded = key in open, onExpand = { open = open + key })
                if (style == CardStyle.LIST) add("une", "À la une", shown.headline)
                val place = if (platform == null) state.region.label else platform?.label.orEmpty()
                add("top-films", "Films les plus regardés", shown.topFilms, hint = place) { index, t -> t.toCard(today, rank = index + 1) }
                add("top-séries", "Séries les plus regardées", shown.topSeries, hint = place) { index, t -> t.toCard(today, rank = index + 1) }
                add("arrivées", "Viennent d’arriver", shown.arrivals)
                add("bientôt", "Bientôt en ligne", shown.coming) { _, t -> t.toComingCard(today, platform) }
                add("séries", "Séries du moment", shown.series)
                add("films", "Films récents", shown.films)
                add("succès", "Grosses productions et succès publics", shown.blockbusters)
                add("notes", "Les mieux notés", shown.acclaimed)
                add("annoncés", "Annoncés, sans date précise", shown.announced) { _, t -> t.toComingCard(today, platform) }
                add("départs", "Derniers jours pour les voir", shown.leaving, hint = "films") { _, t ->
                    val offer = StreamingPicks.leaving(t, today, platform)
                    t.toCard(today, offer?.let { leaving(it, today) }.orEmpty(), offers = listOfNotNull(offer))
                }
            }
        }
    }
}

private fun statusText(state: StreamingState): String = when {
    state.loading && state.library == null -> "Chargement des catalogues…"
    state.loading -> "Mise à jour…"
    state.problem != null -> state.problem
    state.library != null -> "Catalogues mis à jour " + Format.ago(state.library.savedAt)
    else -> ""
}

/** « Aujourd'hui », « Il y a 3 jours », ou rien si l'arrivée n'est pas récente. */
private fun arrival(t: Title, today: LocalDate): String = when (val days = StreamingPicks.arrival(t, today)) {
    0 -> "Aujourd’hui"
    1 -> "Hier"
    in 2..30 -> "Il y a $days jours"
    else -> ""
}

private fun leaving(offer: Offer, today: LocalDate): String {
    val until = Format.date(offer.until) ?: return ""
    val days = ChronoUnit.DAYS.between(today, until)
    return if (days <= 0) "Dernier jour" else if (days == 1L) "Jusqu’à demain" else "Encore $days jours"
}
