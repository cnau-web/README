package app.grilletv.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import app.grilletv.core.guide.Genre
import app.grilletv.core.picks.Badge
import app.grilletv.core.picks.Pick
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.core.streaming.Announcement
import app.grilletv.core.streaming.Offer
import app.grilletv.core.streaming.Platform
import app.grilletv.core.streaming.StreamingPicks
import app.grilletv.core.streaming.Title
import app.grilletv.core.streaming.TitleKind
import app.grilletv.core.streaming.smallPoster
import app.grilletv.ui.Format
import app.grilletv.ui.kindLabel
import app.grilletv.ui.kindLine
import app.grilletv.ui.theme.Palette
import java.time.LocalDate

/** Un film, une série ou un programme prêt à être affiché, quelle que soit son origine. */
@Immutable
class Card(
    val key: String,
    val title: String,
    /** Affiche verticale officielle, si elle est connue. */
    val portrait: String = "",
    /** Image horizontale : celle du guide ou le fond officiel. */
    val landscape: String = "",
    /** Quand et où : « Ce soir · 21:10 ». */
    val overline: String = "",
    val caption: String = "",
    /** Légende d'affiche, là où la place est comptée. */
    val brief: String = caption,
    val synopsis: String = "",
    val badge: String = "",
    val badgeColor: Color = Palette.Amber,
    /** Note IMDb, 0 si inconnue. */
    val score: Float = 0f,
    val channel: Channel? = null,
    /** Logos des plateformes où le voir. */
    val platforms: List<Pair<String, String>> = emptyList(),
    val tint: Color = Palette.Seat,
    val rank: Int = 0,
    val target: Target,
) {
    val image: String get() = smallPoster(portrait).ifEmpty { landscape }
    val wide: String get() = landscape.ifEmpty { portrait }
}

/** Ce qu'ouvre une carte. */
sealed interface Target {
    class Broadcast(val programme: Programme) : Target
    class Catalogue(val title: Title) : Target
    class Coming(val announcement: Announcement) : Target
}

private fun Badge.color(): Color = when (this) {
    Badge.LIVE -> Palette.Coral
    Badge.ACCLAIMED -> Palette.Mint
    else -> Palette.Amber
}

fun Programme.toCard(now: Int, known: Title?, badges: List<Badge> = emptyList(), overline: String = Format.moment(start, now, short = true)): Card {
    val badge = badges.firstOrNull()
    val line = kindLine(known)
    return Card(
        key = key,
        title = headline,
        portrait = known?.poster.orEmpty(),
        landscape = image.ifEmpty { known?.backdrop.orEmpty() },
        overline = overline,
        caption = line,
        brief = if (genre == Genre.FILM) line.removePrefix(Genre.FILM.label + " · ") else line,
        synopsis = description.ifEmpty { known?.synopsis.orEmpty() },
        badge = badge?.label.orEmpty(),
        badgeColor = badge?.color() ?: Palette.Amber,
        score = known?.scores?.imdb ?: 0f,
        channel = channel,
        tint = Palette.of(genre),
        target = Target.Broadcast(this),
    )
}

fun Pick.toCard(now: Int, known: Title?): Card = programme.toCard(now, known, badges)

fun Title.toCard(today: LocalDate, overline: String = "", rank: Int = 0, offers: List<Offer> = streaming): Card {
    val arrival = StreamingPicks.arrival(this, today)
    val badge = when {
        arrival in 0..1 -> "Vient d’arriver"
        arrival in 2..10 -> "Nouveau"
        else -> ""
    }
    return Card(
        key = id,
        title = name,
        portrait = poster,
        landscape = backdrop,
        overline = overline,
        caption = listOf(kindLabel, if (year > 0) year.toString() else "").filter { it.isNotEmpty() }.joinToString(" · "),
        brief = listOf(kindLabel.removePrefix("Série · "), if (year > 0) year.toString() else "").filter { it.isNotEmpty() }.joinToString(" · "),
        synopsis = synopsis,
        badge = badge,
        score = scores.imdb,
        platforms = offers.take(3).map { it.platform to it.icon },
        tint = Palette.of(if (kind == TitleKind.MOVIE) Genre.FILM else Genre.SERIES),
        rank = rank,
        target = Target.Catalogue(this),
    )
}

/** Titre annoncé : la date de sortie passe avant tout le reste. */
fun Title.toComingCard(today: LocalDate, platform: Platform? = null): Card {
    val release = StreamingPicks.release(this, today, platform)
    val nature = when {
        kind == TitleKind.MOVIE -> "Film"
        seasonNumber > 1 -> "Saison $seasonNumber"
        else -> "Nouvelle série"
    }
    return Card(
        key = id,
        title = name,
        portrait = poster,
        landscape = backdrop,
        overline = release?.let { r -> r.period.ifEmpty { Format.date(r.date)?.let { Format.relativeDay(it, today) } } }.orEmpty(),
        caption = listOf(nature, release?.platform.orEmpty()).filter { it.isNotEmpty() }.joinToString(" · "),
        brief = nature,
        synopsis = synopsis,
        // La note d'une saison à venir est celle des précédentes.
        score = if (kind == TitleKind.SEASON && seasonNumber > 1) scores.imdb else 0f,
        platforms = release?.let { listOf(it.platform to it.icon) }.orEmpty(),
        tint = Palette.of(if (kind == TitleKind.MOVIE) Genre.FILM else Genre.SERIES),
        target = Target.Catalogue(this),
    )
}

fun Announcement.toCard(today: LocalDate): Card = Card(
    key = "annonce-$showId-$season",
    title = name,
    portrait = image,
    overline = Format.relativeDay(day, today),
    caption = (if (isNewSeries) "Nouvelle série" else "Saison $season") + " · " + channel,
    score = 0f,
    tint = Palette.of(Genre.SERIES),
    target = Target.Coming(this),
)
