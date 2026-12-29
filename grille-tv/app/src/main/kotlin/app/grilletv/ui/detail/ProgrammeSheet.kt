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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.core.catalogue.Country
import app.grilletv.core.guide.Genre
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.streaming.Title
import app.grilletv.ui.Format
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.Links
import app.grilletv.ui.components.ChannelLogo
import app.grilletv.ui.components.IconAction
import app.grilletv.ui.components.LiveDot
import app.grilletv.ui.components.MainButton
import app.grilletv.ui.components.ProgressLine
import app.grilletv.ui.components.Tag
import app.grilletv.ui.components.pressable
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

/** Ce que l'on sait d'un titre, du plus immédiat au plus complet. */
internal class Known(val title: Title?, val searching: Boolean)

@Composable
private fun rememberKnown(model: MainViewModel, p: Programme): Known {
    val known by produceState(Known(model.title(p), true), p.key) {
        value = try {
            val title = model.findTitle(p)
            if (title != null) value = Known(title, true)
            val full = title?.let { model.titleDetails(it.id, model.settings.value.streamingRegion) }
            // Le classement et les affiches de la recherche complètent la fiche.
            Known(full ?: title, false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Known(value.title, false)
        }
    }
    return known
}

/** Fiche d'un programme : tout ce que disent le guide et la base de films et de séries. */
@Composable
fun ProgrammeSheet(
    p: Programme,
    model: MainViewModel,
    onProgramme: (Programme) -> Unit,
    onChannel: (Channel) -> Unit,
    onBack: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val now by model.now.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val known = rememberKnown(model, p)
    val title = known.title
    val airings by produceState(emptyList<Programme>(), p.key) { value = model.otherAirings(p) }
    val today = remember(now / 60) { TvClock.today(Format.zone) }
    val spanish = p.channel.country == Country.SPAIN
    val year = if (p.year > 0) p.year else title?.year ?: 0
    val trailers = title?.trailers.orEmpty()
    // Sans bande-annonce connue, le bouton la cherche sur YouTube.
    val searched = trailers.isEmpty() && !known.searching
    val playable = !p.isUnnamed && (p.genre == Genre.FILM || p.genre == Genre.SERIES || title != null)

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 28.dp)) {
        SheetImage(
            image = p.image.ifEmpty { title?.backdrop.orEmpty().ifEmpty { title?.poster.orEmpty() } },
            tint = Palette.of(p.genre),
            title = p.title,
            onPlay = trailers.firstOrNull()?.let { trailer -> { Links.open(context, trailer.url) } },
            onBack = onBack,
            onClose = onClose,
        )
        Broadcast(p, now, onChannel)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(p.headline, style = Type.page, color = Palette.Screen)
            val subtitle = if (p.genre == Genre.SPORT) p.context else listOf(p.episodeLabel, p.episodeTitle).filter { it.isNotEmpty() }.joinToString(" · ")
            if (subtitle.isNotEmpty()) Text(subtitle, style = Type.card, color = Palette.Amber)
            val facts = listOf(
                if (p.genre != Genre.OTHER) p.genre.label else "",
                p.labels.ifEmpty { title?.genres.orEmpty().take(2).joinToString(", ") },
                if (year > 0) year.toString() else "",
                p.country.ifEmpty { title?.countries.orEmpty().joinToString(", ") },
                Format.duration(if (title != null && title.minutes > 0 && p.genre == Genre.FILM) title.minutes else p.minutes),
                ageLabel(p.age, title),
            ).filter { it.isNotEmpty() }
            Text(Format.facts(facts), style = Type.label, color = Palette.Dim)
            Flags(p)
        }
        Spacer(Modifier.height(14.dp))
        ScoreRow(title?.scores, p.stars)

        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (playable) {
                MainButton(
                    "Bande-annonce",
                    { trailers.firstOrNull()?.let { Links.open(context, it.url) } ?: Links.searchTrailer(context, p.title, year, spanish) },
                    Modifier.weight(1f, fill = false),
                    if (searched) Icons.Search else Icons.PlayFilled,
                    hint = if (searched) "Chercher sur YouTube" else "Regarder",
                )
            }
            if (p.stop > now) IconAction(Icons.AddToCalendar, "Ajouter à l’agenda", { Links.addToCalendar(context, p) }, background = Palette.Seat, size = 44.dp)
            IconAction(Icons.Share, "Partager", { Links.share(context, shareText(p, year)) }, background = Palette.Seat, size = 44.dp)
            val favourite = p.channel.key in settings.favourites
            IconAction(
                if (favourite) Icons.StarFilled else Icons.Star,
                if (favourite) "Retirer ${p.channel.name} des favoris" else "Ajouter ${p.channel.name} aux favoris",
                { model.graph.settings.toggleFavourite(p.channel.key) },
                tint = if (favourite) Palette.Amber else Palette.Screen,
                background = Palette.Seat,
                size = 44.dp,
            )
        }

        val own = p.description
        val official = title?.synopsis.orEmpty()
        Synopsis(own.ifEmpty { official })
        if (own.isNotEmpty() && official.isNotEmpty() && p.genre == Genre.SERIES && !similar(own, official)) {
            BlockTitle("La série")
            Synopsis(official)
        } else if (own.isNotEmpty() && own.length < 160 && official.length > own.length * 3 / 2 && !similar(own, official)) {
            BlockTitle("L’histoire")
            Synopsis(official)
        }
        if (own.isEmpty() && official.isEmpty() && !known.searching) {
            val note = if (p.isUnnamed) "La chaîne passera un film à cette heure-ci, mais n’a pas encore annoncé lequel." else "Le diffuseur n’a pas publié de résumé pour ce programme."
            Text(note, style = Type.body, color = Palette.Faint, modifier = Modifier.padding(horizontal = 20.dp))
        }

        val cast = title?.cast.orEmpty().ifEmpty { people(p.actors) }
        if (cast.isNotEmpty()) {
            BlockTitle("Acteurs principaux")
            CastRail(cast.take(20))
        }
        if (trailers.isNotEmpty()) {
            BlockTitle(if (trailers.size > 1) "Bandes-annonces et extraits" else "Bande-annonce")
            TrailerRail(trailers.take(8), { Links.open(context, it.url) })
        }

        BlockTitle("Fiche technique")
        FactTable(
            listOf(
                "Diffusion" to Format.longDay(Format.day(p.start)) + ", " + Format.range(p),
                "Titre original" to title?.originalName.orEmpty().takeIf { it.isNotEmpty() && it != p.title }.orEmpty(),
                "Réalisation" to p.directors.ifEmpty { title?.directors.orEmpty().joinToString(", ") },
                "Scénario" to p.writers.ifEmpty { title?.writers.orEmpty().joinToString(", ") },
                "Présentation" to p.presenters,
                "Genre" to p.labels.ifEmpty { title?.genres.orEmpty().joinToString(", ").ifEmpty { if (p.genre == Genre.OTHER) "" else p.genre.label } },
                "Pays" to p.country.ifEmpty { title?.countries.orEmpty().joinToString(", ") },
                "Année" to if (year > 0) year.toString() else "",
                "Saisons" to if ((title?.seasonCount ?: 0) > 0) title?.seasonCount.toString() else "",
                "Durée" to Format.duration(p.minutes) + (if (title != null && title.minutes > 0 && p.genre == Genre.FILM && title.minutes != p.minutes) " à l’antenne, " + Format.duration(title.minutes) + " pour le film" else ""),
                "Âge conseillé" to ageLabel(p.age, title),
            ),
        )

        val offers = title?.offers.orEmpty()
        if (offers.isNotEmpty()) {
            BlockTitle("Aussi sur les plateformes")
            OfferList(offers, today, { Links.open(context, it.url) })
        }
        if (airings.isNotEmpty()) {
            BlockTitle("Autres diffusions")
            AiringList(airings, now, onProgramme)
        }
        Credit(if (title != null) "Guide : ${p.channel.source.provider} · Affiches, notes et distribution : JustWatch" else "Guide : ${p.channel.source.provider}")
    }
}

/** Chaîne et horaire, avec l'avancement si le programme est à l'antenne. */
@Composable
private fun Broadcast(p: Programme, now: Int, onChannel: (Channel) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp).pressable({ onChannel(p.channel) }, label = "Voir la chaîne"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChannelLogo(p.channel, 66.dp, 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (p.isAiring(now)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LiveDot()
                    Text("En ce moment · encore ${Format.duration(p.stop - now)}", style = Type.card, color = Palette.Coral, maxLines = 1)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Format.time(p.start), style = Type.small, color = Palette.Dim)
                    ProgressLine(p.progress(now), Modifier.weight(1f))
                    Text(Format.time(p.stop), style = Type.small, color = Palette.Dim)
                }
            } else {
                Text(Format.moment(p.start, now) + " – " + Format.time(p.stop), style = Type.card, color = Palette.Amber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(p.channel.name + " · " + Format.duration(p.minutes), style = Type.small, color = Palette.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Flags(p: Programme) {
    if (!p.isLive && !p.isPremiere && !p.isRerun) return
    Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (p.isLive) Tag("Direct", color = Palette.Coral)
        if (p.isPremiere) Tag("Inédit")
        if (p.isRerun) Tag("Rediffusion", color = Palette.Rail, onColor = Palette.Dim)
    }
}

internal fun ageLabel(age: Int, title: Title?): String = when {
    // « Tout public » est la valeur par défaut du guide, même pour un film violent : on ne la répète pas.
    age > 0 -> "Dès $age ans"
    else -> title?.certification.orEmpty().let { c ->
        when {
            c.isEmpty() -> ""
            c.all { it.isDigit() } -> if (c.toInt() == 0) "Tous publics" else "Dès $c ans"
            else -> c
        }
    }
}

/** Deux résumés qui racontent la même chose ne sont affichés qu'une fois. */
internal fun similar(a: String, b: String): Boolean {
    fun words(s: String) = app.grilletv.core.guide.Folding.fold(s).split(' ').filter { it.length > 4 }.toHashSet()
    val x = words(a)
    val y = words(b)
    if (x.isEmpty() || y.isEmpty()) return true
    return x.count { it in y } >= minOf(x.size, y.size) * 0.45f
}

private fun shareText(p: Programme, year: Int): String = buildString {
    append(p.title)
    if (year > 0) append(" (").append(year).append(")")
    if (p.episodeLabel.isNotEmpty()) append(" · ").append(p.episodeLabel)
    append("\n").append(Format.longDay(Format.day(p.start))).append(" à ").append(Format.time(p.start)).append(" sur ").append(p.channel.name)
    if (p.hasDescription) append("\n\n").append(p.description.take(400))
}

@Composable
internal fun Credit(text: String) {
    Text(text, style = Type.small, color = Palette.Faint, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp))
}
