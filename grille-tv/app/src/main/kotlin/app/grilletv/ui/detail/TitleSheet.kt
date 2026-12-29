package app.grilletv.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.core.guide.Genre
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.streaming.Announcement
import app.grilletv.core.streaming.Region
import app.grilletv.core.streaming.Release
import app.grilletv.core.streaming.Season
import app.grilletv.core.streaming.StreamingPicks
import app.grilletv.core.streaming.Title
import app.grilletv.core.streaming.TitleKind
import app.grilletv.ui.Format
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.Links
import app.grilletv.ui.components.IconAction
import app.grilletv.ui.components.MainButton
import app.grilletv.ui.components.PlatformIcon
import app.grilletv.ui.kindLabel
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

/** Fiche d'un film ou d'une série trouvés sur une plateforme. */
@Composable
fun TitleSheet(title: Title, model: MainViewModel, onProgramme: (Programme) -> Unit, onBack: (() -> Unit)?, onClose: () -> Unit) {
    val region = model.settings.value.streamingRegion
    val known by produceState(Known(title, true), title.id) {
        value = try {
            val full = model.titleDetails(title.id, region)
            Known(full?.copy(chartRank = title.chartRank, chartTrend = title.chartTrend, daysInTop10 = title.daysInTop10) ?: title, false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Known(title, false)
        }
    }
    TitleContent(known.title ?: title, known.searching, "", model, onProgramme, onBack, onClose)
}

/** Fiche d'une nouveauté annoncée : on cherche d'abord la série correspondante. */
@Composable
fun AnnouncementSheet(announcement: Announcement, model: MainViewModel, onProgramme: (Programme) -> Unit, onBack: (() -> Unit)?, onClose: () -> Unit) {
    val region = model.settings.value.streamingRegion
    val basic = remember(announcement) {
        Title(
            id = "",
            kind = TitleKind.SHOW,
            name = announcement.name,
            genres = announcement.genres,
            poster = announcement.image,
            seasonNumber = announcement.season,
        )
    }
    val known by produceState(Known(basic, true), announcement.showId) {
        value = try {
            Known(model.findAnnounced(announcement, region) ?: basic, false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Known(basic, false)
        }
    }
    val date = remember(announcement) { Format.fullDate(announcement.day) }
    val note = (if (announcement.isNewSeries) "Nouvelle série" else "Saison ${announcement.season}") + " le $date sur ${announcement.channel}"
    TitleContent(known.title ?: basic, known.searching, note, model, onProgramme, onBack, onClose)
}

@Composable
private fun TitleContent(title: Title, searching: Boolean, note: String, model: MainViewModel, onProgramme: (Programme) -> Unit, onBack: (() -> Unit)?, onClose: () -> Unit) {
    val context = LocalContext.current
    val now by model.now.collectAsStateWithLifecycle()
    val airings by produceState(emptyList<Programme>(), title.name) { value = model.airings(title) }
    val today = remember(now / 60) { TvClock.today(Format.zone) }
    val trailers = title.trailers
    val film = title.kind == TitleKind.MOVIE
    val main = title.streaming.firstOrNull()

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 28.dp)) {
        SheetImage(
            image = title.backdrop.ifEmpty { title.poster },
            tint = Palette.of(if (film) Genre.FILM else Genre.SERIES),
            title = title.name,
            onPlay = trailers.firstOrNull()?.let { trailer -> { Links.open(context, trailer.url) } },
            onBack = onBack,
            onClose = onClose,
        )
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (title.streaming.isNotEmpty()) {
                Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (offer in title.streaming.take(4)) PlatformIcon(offer.platform, offer.icon, 34.dp)
                    if (title.streaming.size == 1) Text(title.streaming[0].platform, style = Type.card, color = Palette.Screen)
                }
            }
            Text(title.name, style = Type.page, color = Palette.Screen)
            val highlight = note.ifEmpty { comingNote(title, today).ifEmpty { arrivalNote(title, today) } }
            if (highlight.isNotEmpty()) Text(highlight, style = Type.card, color = Palette.Amber)
            val facts = listOf(
                title.kindLabel,
                title.genres.take(3).joinToString(", "),
                if (title.year > 0) title.year.toString() else "",
                title.countries.joinToString(", "),
                if (title.minutes > 0) Format.duration(title.minutes) + (if (film) "" else " par épisode") else "",
                ageLabel(-1, title),
            ).filter { it.isNotEmpty() }
            Text(Format.facts(facts), style = Type.label, color = Palette.Dim)
            if (title.chartRank > 0) Text("N° ${title.chartRank} des ${if (film) "films les plus regardés" else "séries les plus regardées"} en ce moment", style = Type.label, color = Palette.Mint)
        }
        Spacer(Modifier.height(14.dp))
        ScoreRow(title.scores, 0)

        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MainButton(
                "Bande-annonce",
                { trailers.firstOrNull()?.let { Links.open(context, it.url) } ?: Links.searchTrailer(context, title.name, title.year, model.settings.value.streamingRegion == Region.SPAIN) },
                Modifier.weight(1f, fill = false),
                if (trailers.isEmpty() && !searching) Icons.Search else Icons.PlayFilled,
                hint = if (trailers.isEmpty() && !searching) "Chercher sur YouTube" else "Regarder",
            )
            if (main != null && main.url.isNotEmpty()) IconAction(Icons.External, "Ouvrir " + main.platform, { Links.open(context, main.url) }, background = Palette.Seat, size = 44.dp)
            IconAction(Icons.Share, "Partager", { Links.share(context, shareText(title)) }, background = Palette.Seat, size = 44.dp)
        }

        if (title.synopsis.isNotEmpty()) Synopsis(title.synopsis)
        else if (!searching) Text("Aucun résumé n’est encore publié.", style = Type.body, color = Palette.Faint, modifier = Modifier.padding(horizontal = 20.dp))

        if (title.cast.isNotEmpty()) {
            BlockTitle("Acteurs principaux")
            CastRail(title.cast.take(20))
        }
        if (trailers.isNotEmpty()) {
            BlockTitle(if (trailers.size > 1) "Bandes-annonces et extraits" else "Bande-annonce")
            TrailerRail(trailers.take(8), { Links.open(context, it.url) })
        }
        if (title.offers.isNotEmpty()) {
            BlockTitle("Où le regarder")
            OfferList(title.offers, today, { Links.open(context, it.url) })
        }
        if (airings.isNotEmpty()) {
            BlockTitle("À la télévision")
            AiringList(airings, now, onProgramme)
        }
        BlockTitle("Fiche technique")
        FactTable(
            listOf(
                "Titre original" to title.originalName.takeIf { it != title.name }.orEmpty(),
                "Sortie" to (Format.date(title.releaseDate)?.let(Format::fullDate) ?: if (title.year > 0) title.year.toString() else ""),
                "Réalisation" to title.directors.joinToString(", "),
                "Scénario" to title.writers.joinToString(", "),
                "Genre" to title.genres.joinToString(", "),
                "Pays" to title.countries.joinToString(", "),
                "Durée" to if (title.minutes > 0) Format.duration(title.minutes) + (if (film) "" else " par épisode") else "",
                "Saisons" to if (title.seasonCount > 0) title.seasonCount.toString() else "",
                "Dernière saison" to title.seasons.firstOrNull { it.date <= today.toString() }?.let(::seasonLabel).orEmpty(),
                "Prochaine saison" to title.seasons.lastOrNull { it.date > today.toString() }?.let(::seasonLabel).orEmpty(),
                "Épisodes" to if (title.episodeCount > 0) title.episodeCount.toString() else "",
                "Âge conseillé" to ageLabel(-1, title),
                "À venir" to title.releases.filter { !it.isDated || it.date >= today.toString() }.map(::releaseLabel).distinct().joinToString("\n"),
            ).ifEmpty { listOf("Titre" to title.name) },
        )
        Credit("Données : JustWatch" + (if (note.isNotEmpty()) " · Calendrier : TVmaze" else ""))
    }
}

private fun seasonLabel(s: Season): String = listOf("Saison ${s.number}", Format.date(s.date)?.let(Format::fullDate).orEmpty(), if (s.episodes > 1) "${s.episodes} épisodes" else "").filter { it.isNotEmpty() }.joinToString(" · ")

private fun releaseLabel(r: Release): String =
    r.period.ifEmpty { "Le " + Format.date(r.date)?.let(Format::fullDate).orEmpty() } + (if (r.cinema) " au cinéma" else if (r.platform.isNotEmpty()) " sur " + r.platform else "")

/** « Saison 3 · Le 7 janvier 2027 sur HBO Max » */
private fun comingNote(title: Title, today: LocalDate): String {
    val release = StreamingPicks.release(title, today) ?: return ""
    return (if (title.kind == TitleKind.SEASON && title.seasonNumber > 0) "Saison ${title.seasonNumber} · " else "") + releaseLabel(release)
}

private fun arrivalNote(title: Title, today: LocalDate): String {
    val offer = title.streaming.filter { it.since.isNotEmpty() }.maxByOrNull { it.since } ?: return ""
    val since = Format.date(offer.since) ?: return ""
    val season = if (title.kind == TitleKind.SEASON && title.seasonNumber > 0) "Saison ${title.seasonNumber} · " else ""
    return when {
        since.isAfter(today) -> season + "Le " + Format.fullDate(since) + " sur " + offer.platform
        since == today -> season + "Arrive aujourd’hui sur " + offer.platform
        since.isAfter(today.minusDays(60)) -> season + "Sur " + offer.platform + " depuis le " + Format.fullDate(since)
        else -> ""
    }
}

private fun shareText(title: Title): String = buildString {
    append(title.name)
    if (title.year > 0) append(" (").append(title.year).append(")")
    title.streaming.firstOrNull()?.let { append(" · sur ").append(it.platform) }
    if (title.synopsis.isNotEmpty()) append("\n\n").append(title.synopsis.take(400))
    if (title.page.isNotEmpty()) append("\n").append(title.page)
}
