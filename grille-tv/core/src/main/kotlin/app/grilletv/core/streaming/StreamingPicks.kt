package app.grilletv.core.streaming

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlin.math.log10

/** Rubriques du menu Streaming, déjà choisies et classées. */
class StreamingSelection(
    val headline: List<Title>,
    /** Les plus regardés dans le pays ; films et séries ont chacun leur classement. */
    val topFilms: List<Title>,
    val topSeries: List<Title>,
    val arrivals: List<Title>,
    val series: List<Title>,
    val films: List<Title>,
    val acclaimed: List<Title>,
    val blockbusters: List<Title>,
    /** Prochaines arrivées dont le jour est connu, dans l'ordre du calendrier. */
    val coming: List<Title>,
    /** Titres annoncés pour une année ou une saison, sans date précise. */
    val announced: List<Title>,
    val leaving: List<Title>,
) {
    val isEmpty: Boolean get() = headline.isEmpty() && topFilms.isEmpty() && topSeries.isEmpty() && series.isEmpty() && films.isEmpty() && coming.isEmpty()
}

object StreamingPicks {

    fun select(library: StreamingLibrary, today: LocalDate, platform: Platform? = null, kind: TitleKind? = null): StreamingSelection =
        select(library.titles, library.upcoming, today, platform, kind)

    fun select(titles: List<Title>, upcoming: List<Title>, today: LocalDate, platform: Platform? = null, kind: TitleKind? = null): StreamingSelection {
        fun suits(t: Title) = kind == null || (t.kind == TitleKind.MOVIE) == (kind == TitleKind.MOVIE)
        val pool = unique(titles.filter { t -> suits(t) && t.streaming.any { platform == null || platform.matches(it.platform) } }, today)
        val fresh = pool.filter { isNew(it, today) }.sortedByDescending { interest(it, today) }
        val coming = coming(upcoming.filter(::suits), today, platform)
        return StreamingSelection(
            headline = varied(fresh.filter { it.backdrop.isNotEmpty() && it.synopsis.isNotEmpty() && !isRoutine(it) }, 8, if (platform == null) 3 else 8),
            topFilms = pool.filter { it.kind == TitleKind.MOVIE && it.chartRank > 0 }.sortedBy { it.chartRank }.take(10),
            topSeries = pool.filter { it.kind != TitleKind.MOVIE && it.chartRank > 0 }.sortedBy { it.chartRank }.take(10),
            arrivals = pool.filter { arrival(it, today) in 0..14 && (isNew(it, today) || it.kind == TitleKind.MOVIE && it.scores.imdbVotes >= KNOWN) }
                .sortedByDescending { interest(it, today) }.take(40)
                .sortedWith(compareBy<Title> { arrival(it, today) }.thenByDescending { interest(it, today) }),
            series = fresh.filter { it.kind != TitleKind.MOVIE }.take(30),
            films = fresh.filter { it.kind == TitleKind.MOVIE }.take(30),
            acclaimed = pool.filter { it.scores.imdb >= 7.7f && it.scores.imdbVotes >= 5_000 && days(newest(it, today), today) in 0..1_100 }
                .sortedByDescending { it.scores.imdb + log10(it.scores.imdbVotes.toFloat()) / 4 }.take(24),
            blockbusters = fresh.filter { !isRoutine(it) && (it.scores.popularity >= 25f || it.scores.imdbVotes >= 40_000) }.sortedByDescending(::fame).take(24),
            coming = coming.filter { release(it, today, platform)?.isDated == true }
                .sortedByDescending { anticipation(it, today) }.take(40).sortedBy { release(it, today, platform)?.date },
            announced = coming.filter { release(it, today, platform)?.isDated == false }.take(30),
            // Pour une série, la date de fin ne vaut souvent que pour une partie des saisons : on s'en tient aux films.
            leaving = pool.filter { it.kind == TitleKind.MOVIE && it.scores.imdbVotes >= 5_000 && leaving(it, today, platform) != null }
                .sortedByDescending(::fame).take(24).sortedBy { leaving(it, today, platform)?.until },
        )
    }

    /** Une série et ses saisons apparaissent plusieurs fois dans les réponses : on garde l'entrée la plus parlante. */
    fun unique(titles: List<Title>, today: LocalDate): List<Title> {
        val out = LinkedHashMap<String, Title>()
        for (t in titles) {
            val key = t.showId.ifEmpty { t.id }
            val known = out[key]
            out[key] = if (known == null) t else merge(known, t, today)
        }
        return out.values.toList()
    }

    private fun merge(a: Title, b: Title, today: LocalDate): Title = when {
        a.kind == TitleKind.SEASON && b.kind == TitleKind.SHOW -> merge(b, a, today)
        a.kind == TitleKind.SHOW && b.kind == TitleKind.SEASON -> {
            // Seule la dernière saison parue représente la série ; une ancienne saison remise en ligne, non.
            val latest = a.seasons.firstOrNull { it.date <= today.toString() }?.number ?: 0
            if (b.seasonNumber < latest) a
            else b.copy(
                chartRank = a.chartRank, chartTrend = a.chartTrend, daysInTop10 = a.daysInTop10,
                scores = if (b.scores.imdb > 0) b.scores else a.scores, seasonCount = a.seasonCount, seasons = a.seasons,
            )
        }
        a.kind == TitleKind.SEASON && b.kind == TitleKind.SEASON -> {
            val last = if (b.seasonNumber > a.seasonNumber) b else a
            val other = if (last === a) b else a
            if (last.chartRank == 0 && other.chartRank > 0) last.copy(chartRank = other.chartRank, chartTrend = other.chartTrend) else last
        }
        a.chartRank == 0 && b.chartRank > 0 -> a.copy(chartRank = b.chartRank, chartTrend = b.chartTrend, daysInTop10 = b.daysInTop10)
        else -> a
    }

    /** Prochaines arrivées intéressantes, dans l'ordre du calendrier. */
    fun coming(upcoming: List<Title>, today: LocalDate, platform: Platform? = null): List<Title> =
        unique(upcoming.filter { release(it, today, platform) != null }, today)
            .map { it to anticipation(it, today) }.filter { it.second >= WORTH }
            .sortedByDescending { it.second }.take(90).map { it.first }
            .sortedBy { release(it, today, platform)?.date }

    /** Prochaine sortie annoncée sur une plateforme. */
    fun release(t: Title, today: LocalDate, platform: Platform? = null): Release? = t.releases.firstOrNull { r ->
        r.platform.isNotEmpty() && !r.cinema && (platform == null || platform.matches(r.platform)) &&
            (if (r.isDated) r.date >= today.toString() else r.date.take(4) >= today.year.toString())
    }

    /** Offre d'abonnement ou gratuite qui prend fin dans les trois semaines. */
    fun leaving(t: Title, today: LocalDate, platform: Platform? = null): Offer? =
        t.streaming.filter { o -> o.until.isNotEmpty() && (platform == null || platform.matches(o.platform)) && days(today, o.until) in 0..21 }.minByOrNull { it.until }

    /** Une sortie de l'année écoulée, ou un film célèbre qui vient d'entrer dans un catalogue. */
    fun isNew(t: Title, today: LocalDate): Boolean {
        val date = newest(t, today)
        val recent = if (date.isNotEmpty()) days(date, today) in 0..400 else t.year >= today.year - 1
        return recent || t.kind == TitleKind.MOVIE && arrival(t, today) in 0..45 && t.scores.imdbVotes >= FAMOUS
    }

    /** Sortie du film, de la saison, ou de la dernière saison parue pour une série entière. */
    private fun newest(t: Title, today: LocalDate): String =
        (if (t.kind == TitleKind.SHOW) t.seasons.firstOrNull { it.date <= today.toString() }?.date else null) ?: t.releaseDate

    /** Émissions hebdomadaires, catch et téléréalité : regardées, mais ce ne sont pas des sorties. */
    private fun isRoutine(t: Title): Boolean = t.kind != TitleKind.MOVIE && ("Sport" in t.genres || "Téléréalité" in t.genres)

    /** Nombre de jours depuis l'arrivée du titre sur une plateforme, -1 si la date est inconnue. */
    fun arrival(t: Title, today: LocalDate): Int =
        t.streaming.filter { it.since.isNotEmpty() }.map { days(it.since, today) }.filter { it >= 0 }.minOrNull() ?: -1

    private fun fame(t: Title): Float = t.scores.popularity * 0.6f + log10(1f + t.scores.imdbVotes) * 12f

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
        score += when (days(newest(t, today), today)) {
            in 0..30 -> 20f
            in 31..90 -> 13f
            in 91..200 -> 6f
            else -> 0f
        }
        val arrival = arrival(t, today)
        if (arrival in 0..14) score += 10f else if (arrival in 15..45) score += 5f
        if (t.poster.isEmpty()) score -= 30f
        return score
    }

    /** Intérêt d'un titre qui n'est pas encore sorti : on le juge sur l'attente qu'il suscite. */
    fun anticipation(t: Title, today: LocalDate): Float {
        var score = (log10(1f + t.scores.popularity) * 14f).coerceAtMost(34f) + (log10(1f + t.scores.imdbVotes) * 3f).coerceAtMost(16f)
        if (t.scores.imdb > 0f && t.scores.imdbVotes >= 1_000) score += (t.scores.imdb - 6.5f) * 5f
        val known = t.releaseDate.ifEmpty { if (t.year > 0) "${t.year}-06-01" else "" }
        val age = if (known.isEmpty()) -1 else days(known, today)
        // Un film ou une saison jamais montrés comptent plus qu'un ancien titre qui change de plateforme.
        score += if (age > 700) -30f else if (age > 250) -8f else 14f
        // Une nouvelle saison hérite des votes des précédentes ; un film ou une série inédits partent de zéro.
        if (t.kind == TitleKind.MOVIE || t.seasonNumber <= 1) score += if (t.scores.imdbVotes < 1_000 && age <= 250) 14f else 5f
        if (t.releases.any { it.platform in MAJOR }) score += 8f
        if (t.poster.isEmpty()) score -= 18f
        if (t.synopsis.isEmpty()) score -= 6f
        if (isRoutine(t)) score -= 12f
        // Vingt-cinquième saison : un rendez-vous, pas une attente.
        if (t.seasonNumber >= 12) score -= if ("Animation" in t.genres || "Drame" in t.genres) 14f else 34f
        return score
    }

    /** Les meilleurs d'abord, sans qu'une plateforme occupe toute la place. */
    private fun varied(ranked: List<Title>, count: Int, perPlatform: Int): List<Title> {
        val used = HashMap<String, Int>()
        return ranked.filter { t ->
            val platform = t.streaming.firstOrNull()?.platform.orEmpty()
            val n = used[platform] ?: 0
            used[platform] = n + 1
            n < perPlatform
        }.take(count)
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

    private const val KNOWN = 20_000
    private const val FAMOUS = 60_000
    private const val WORTH = 26f
    private val MAJOR = setOf("Netflix", "Prime Video", "Disney+", "HBO Max", "Apple TV+", "Paramount+", "Canal+", "SkyShowtime", "Movistar Plus+")
}
