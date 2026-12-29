package app.grilletv.core.streaming

import app.grilletv.core.guide.Folding
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Une sortie datée au-delà du guide : un titre de plateforme, ou une série annoncée par une chaîne. */
class Arrival(val date: LocalDate, val interest: Float, val title: Title? = null, val announcement: Announcement? = null)

/**
 * Croise deux calendriers. JustWatch connaît les titres des plateformes, en français ou en espagnol ;
 * TVmaze connaît les chaînes et l'attente suscitée par chaque série, mais sous son titre original.
 */
object Arrivals {

    fun of(library: StreamingLibrary?, announcements: List<Announcement>, region: Region, today: LocalDate, until: LocalDate = today.plusMonths(5)): List<Arrival> {
        val titles = library?.let { StreamingPicks.coming(it.upcoming, today) }.orEmpty()
        val names = announcements.associateBy { Folding.fold(it.name) }
        val told = HashSet<Long>()
        val out = ArrayList<Arrival>()
        for (t in titles) {
            val twin = twin(t, today, names, announcements)?.also { told.add(it.showId) }
            val release = StreamingPicks.release(t, today)?.takeIf { it.isDated } ?: continue
            val date = parse(release.date) ?: continue
            // L'attente mesurée par TVmaze départage les séries inédites, que personne n'a encore notées.
            val fame = if (twin == null) 0f else ((twin.weight - 85) * 0.6f).coerceAtLeast(0f)
            out.add(Arrival(date, StreamingPicks.anticipation(t, today) + fame, title = t))
        }
        val platforms = Platforms.of(region)
        for (a in announcements) {
            if (a.showId in told || a.day < today) continue
            // Une plateforme sans annonce de son côté : seules les séries très attendues valent le détour.
            if (a.online && (a.weight < 85 || platforms.none { it.matches(a.channel) })) continue
            out.add(Arrival(a.day, 24f + a.weight * 0.28f + if (a.isNewSeries) 4f else 0f, announcement = a))
        }
        return out.filter { it.date < until }.sortedByDescending { it.interest }
    }

    /** La même série dans l'autre calendrier, d'après son nom ou, à défaut, sa plateforme, sa saison et son jour. */
    private fun twin(t: Title, today: LocalDate, names: Map<String, Announcement>, all: List<Announcement>): Announcement? {
        if (t.kind == TitleKind.MOVIE) return null
        names[Folding.fold(t.name)]?.let { return it }
        if (t.originalName.isNotEmpty()) names[Folding.fold(t.originalName)]?.let { return it }
        if (t.seasonNumber < 2) return null
        val release = StreamingPicks.release(t, today)?.takeIf { it.isDated } ?: return null
        val date = parse(release.date) ?: return null
        val platform = Platforms.ALL.firstOrNull { it.matches(release.platform) } ?: return null
        return all.singleOrNull { it.season == t.seasonNumber && platform.matches(it.channel) && abs(ChronoUnit.DAYS.between(it.day, date)) <= 1 }
    }

    private fun parse(date: String): LocalDate? = try {
        LocalDate.parse(date)
    } catch (e: DateTimeParseException) {
        null
    }
}
