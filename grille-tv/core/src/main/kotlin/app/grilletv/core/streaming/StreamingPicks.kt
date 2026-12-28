package app.grilletv.core.streaming

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlin.math.log10

/** Rubriques du menu Streaming, déjà choisies et classées. */
class StreamingSelection(
    val headline: List<Title>,
    val top: List<Title>,
    val arrivals: List<Title>,
    val series: List<Title>,
    val films: List<Title>,
    val acclaimed: List<Title>,
    val blockbusters: List<Title>,
    val leaving: List<Title>,
) {
    val isEmpty: Boolean get() = headline.isEmpty() && top.isEmpty() && series.isEmpty() && films.isEmpty()
}

object StreamingPicks {

    fun select(titles: List<Title>, today: LocalDate, platform: Platform? = null, kind: TitleKind? = null): StreamingSelection {
        val pool = titles.filter { t ->
            (platform == null || t.offers.any { platform.matches(it.platform) }) &&
                (kind == null || (t.kind == TitleKind.MOVIE) == (kind == TitleKind.MOVIE))
        }.let(::unique)
        val recent = pool.filter { isRecent(it, today) }
        val ranked = recent.sortedByDescending { interest(it, today) }
        return StreamingSelection(
            headline = ranked.filter { it.backdrop.isNotEmpty() && it.synopsis.isNotEmpty() }.take(8),
            top = pool.filter { it.chartRank > 0 }.sortedBy { it.chartRank }.take(20),
            arrivals = pool.filter { arrival(it, today) in 0..14 }.sortedWith(compareBy<Title> { arrival(it, today) }.thenByDescending { interest(it, today) }).take(40),
            series = ranked.filter { it.kind != TitleKind.MOVIE }.take(30),
            films = ranked.filter { it.kind == TitleKind.MOVIE }.take(30),
            acclaimed = pool.filter { it.scores.imdb >= 7.7f && it.scores.imdbVotes >= 5_000 && it.year >= today.year - 3 }.sortedByDescending { it.scores.imdb + log10(it.scores.imdbVotes.toFloat()) / 4 }.take(24),
            blockbusters = ranked.filter { it.scores.popularity >= 25f || it.scores.imdbVotes >= 40_000 }.sortedByDescending { it.scores.popularity * 0.6f + log10(1f + it.scores.imdbVotes) * 12f }.take(24),
            leaving = pool.filter { t -> t.offers.any { it.until.isNotEmpty() && days(today, it.until) in 0..21 } }.sortedBy { t -> t.offers.filter { it.until.isNotEmpty() }.minOf { it.until } }.take(20),
        )
    }

    /** Une série et ses saisons apparaissent plusieurs fois dans les réponses : on garde l'entrée la plus parlante. */
    fun unique(titles: List<Title>): List<Title> {
        val out = LinkedHashMap<String, Title>()
        for (t in titles) {
            val key = t.showId.ifEmpty { t.id }
            val known = out[key]
            out[key] = when {
                known == null -> t
                t.kind == TitleKind.SEASON && known.kind == TitleKind.SHOW -> t.copy(chartRank = known.chartRank, chartTrend = known.chartTrend, daysInTop10 = known.daysInTop10, scores = if (t.scores.imdb > 0) t.scores else known.scores)
                known.kind == TitleKind.SEASON && t.kind == TitleKind.SEASON && t.seasonNumber > known.seasonNumber -> t
                known.chartRank == 0 && t.chartRank > 0 -> known.copy(chartRank = t.chartRank, chartTrend = t.chartTrend)
                else -> known
            }
        }
        return out.values.toList()
    }

    fun isRecent(t: Title, today: LocalDate): Boolean = t.year >= today.year - 1 || arrival(t, today) in 0..60 || days(t.releaseDate, today) in 0..400

    /** Nombre de jours depuis l'arrivée du titre sur une plateforme, -1 si la date est inconnue. */
    fun arrival(t: Title, today: LocalDate): Int {
        val since = t.offers.filter { it.since.isNotEmpty() && it.kind != OfferKind.BUY && it.kind != OfferKind.RENT }.map { days(it.since, today) }.filter { it >= 0 }
        return since.minOrNull() ?: -1
    }

    /** Succès, notoriété et nouveauté réunis en une seule note. */
    fun interest(t: Title, today: LocalDate): Float {
        var score = 0f
        if (t.chartRank > 0) score += (40f - t.chartRank * 0.8f).coerceAtLeast(4f)
        score += (log10(1f + t.scores.popularity) * 14f).coerceAtMost(34f)
        if (t.scores.imdb > 0f) {
            val trust = (log10(1f + t.scores.imdbVotes) / 5f).coerceIn(0.2f, 1f)
            score += (t.scores.imdb - 6f) * 9f * trust
        }
        score += (log10(1f + t.scores.imdbVotes) * 2.5f).coerceAtMost(13f)
        val age = days(t.releaseDate, today)
        score += when {
            age in 0..30 -> 16f
            age in 31..90 -> 10f
            age in 91..200 -> 5f
            else -> 0f
        }
        val arrival = arrival(t, today)
        if (arrival in 0..14) score += 10f else if (arrival in 15..45) score += 5f
        if (t.poster.isEmpty()) score -= 30f
        return score
    }

    private fun days(from: LocalDate, to: String): Int = try {
        ChronoUnit.DAYS.between(from, LocalDate.parse(to)).toInt()
    } catch (e: DateTimeParseException) {
        -1
    }

    private fun days(from: String, to: LocalDate): Int = try {
        if (from.length < 10) -1 else ChronoUnit.DAYS.between(LocalDate.parse(from), to).toInt()
    } catch (e: DateTimeParseException) {
        -1
    }
}
