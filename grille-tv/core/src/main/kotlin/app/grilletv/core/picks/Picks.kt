package app.grilletv.core.picks

import app.grilletv.core.catalogue.Country
import app.grilletv.core.catalogue.Theme
import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.Genre
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.Schedule
import app.grilletv.core.schedule.TvClock
import java.time.LocalDate
import java.time.LocalTime

/** Ce qu'une base de films et de séries sait d'un titre du guide. */
interface TitleFacts {
    val year: Int

    /** Note IMDb sur 10, 0 si inconnue. */
    val imdbScore: Float
    val imdbVotes: Int

    /** Popularité TMDB du moment. */
    val popularity: Float
}

/** Raison affichée en pastille sur une affiche. */
enum class Badge(val label: String) {
    NEW_SERIES("Nouvelle série"),
    NEW_SEASON("Nouvelle saison"),
    FIRST_EPISODE("Premier épisode"),
    UNSEEN("Inédit"),
    RECENT("Récent"),
    LIVE("Direct"),
    ACCLAIMED("Très bien noté"),
    EVENT("Événement"),
}

/** Un programme retenu, avec toutes ses diffusions de la période. */
class Pick(
    val programme: Programme,
    val airings: List<Programme>,
    val score: Float,
    val badges: List<Badge>,
) {
    val key: String get() = programme.key
}

class Evening(
    val day: LocalDate,
    val headline: List<Pick>,
    val films: List<Pick>,
    val series: List<Pick>,
    val sport: List<Pick>,
    val documentaries: List<Pick>,
    val shows: List<Pick>,
    /** Première et seconde partie de soirée des grandes chaînes. */
    val byChannel: List<ChannelEvening>,
) {
    val isEmpty: Boolean get() = headline.isEmpty() && byChannel.isEmpty()
}

class ChannelEvening(val channel: Channel, val programmes: List<Programme>)

class DayPicks(val day: LocalDate, val picks: List<Pick>)

class Upcoming(
    val newSeries: List<Pick>,
    val films: List<Pick>,
    val sport: List<Pick>,
    val documentaries: List<Pick>,
    val shows: List<Pick>,
    val days: List<DayPicks>,
) {
    val isEmpty: Boolean get() = days.isEmpty()
}

/**
 * Choisit les programmes les plus intéressants. Aucun guide ne dit lesquels le sont : on croise
 * le genre, l'exposition de la chaîne, l'horaire, la nouveauté et, quand on la connaît,
 * l'appréciation du public.
 */
class Picks(
    private val schedule: Schedule,
    private val currentYear: Int,
    private val facts: (Programme) -> TitleFacts? = { null },
) {

    fun evening(day: LocalDate, country: Country? = null): Evening {
        val from = TvClock.minute(day, LocalTime.of(20, 15))
        val to = TvClock.minute(day.plusDays(1), LocalTime.of(0, 45))
        val candidates = ArrayList<Pick>()
        for (channel in eligible(country)) {
            for (p in channel.between(from, to)) {
                if (p.start < from) continue
                candidate(p)?.let { candidates.add(it) }
            }
        }
        val picks = merge(candidates)
        fun of(limit: Int, perChannel: Int, vararg genres: Genre) = spread(picks.filter { it.programme.genre in genres }, limit, perChannel)
        val films = of(24, 2, Genre.FILM)
        val series = of(24, 2, Genre.SERIES)
        val sport = of(16, 2, Genre.SPORT)
        val documentaries = of(16, 2, Genre.DOCUMENTARY, Genre.MUSIC)
        val shows = of(16, 2, Genre.ENTERTAINMENT, Genre.MAGAZINE)
        return Evening(day, headline(films, series, sport, documentaries, shows), films, series, sport, documentaries, shows, channelEvenings(day, country))
    }

    /** Mélange les genres : deux films, une série, puis le reste selon l'intérêt. */
    private fun headline(films: List<Pick>, series: List<Pick>, sport: List<Pick>, documentaries: List<Pick>, shows: List<Pick>): List<Pick> {
        val pool = (films.take(5) + series.take(4) + sport.take(1) + documentaries.take(1) + shows.take(1)).filter { it.programme.hasImage || it.programme.genre == Genre.FILM }
        return spread(pool.sortedByDescending { it.score }, 8, 1)
    }

    private fun channelEvenings(day: LocalDate, country: Country?): List<ChannelEvening> {
        val out = ArrayList<ChannelEvening>()
        for (channel in eligible(country)) {
            if (channel.identity.prestige < 7 || channel.hasTheme(Theme.NEWS) || (channel.hasTheme(Theme.SPORT) && !channel.hasTheme(Theme.TNT))) continue
            val spain = channel.country == Country.SPAIN
            val from = TvClock.minute(day, if (spain) LocalTime.of(21, 25) else LocalTime.of(20, 50))
            val to = TvClock.minute(day.plusDays(1), if (spain) LocalTime.of(1, 0) else LocalTime.of(0, 30))
            val evening = channel.between(from, to).filter { it.start >= from && it.minutes >= 20 && !it.isFiller && it.genre != Genre.NEWS }
            if (evening.isNotEmpty()) out.add(ChannelEvening(channel, evening.take(3)))
        }
        return out
    }

    fun upcoming(from: Int, country: Country? = null, eveningOnly: Boolean = false): Upcoming {
        val candidates = ArrayList<Pick>()
        for (channel in eligible(country)) {
            var position = channel.positionAt(from)
            if (position < 0) continue
            while (position < channel.programmeCount) {
                val p = channel.programme(position++)
                if (p.start < from) continue
                if (eveningOnly && TvClock.time(p.start).hour.let { it < 20 && it > 0 }) continue
                candidate(p)?.let { candidates.add(it) }
            }
        }
        val picks = merge(candidates)
        val fresh = picks.filter { p -> p.badges.any { it == Badge.NEW_SERIES || it == Badge.NEW_SEASON || it == Badge.FIRST_EPISODE || it == Badge.UNSEEN } }
        val newSeries = spread(fresh.filter { it.programme.genre == Genre.SERIES }, 24, 4)
        val films = spread(picks.filter { it.programme.genre == Genre.FILM }, 30, 5)
        val sport = spread(picks.filter { it.programme.genre == Genre.SPORT }, 20, 4)
        val documentaries = spread(picks.filter { it.programme.genre == Genre.DOCUMENTARY || it.programme.genre == Genre.MUSIC }, 20, 3)
        val shows = spread(picks.filter { it.programme.genre == Genre.ENTERTAINMENT }, 16, 3)

        // L'agenda jour par jour reprend chaque diffusion phare, pas seulement la première.
        val byDay = candidates.groupBy { TvClock.eveningDay(it.programme.start) }.toSortedMap()
        val days = byDay.map { (day, list) -> DayPicks(day, spread(merge(list), 12, 1)) }.filter { it.picks.size >= 3 }
        return Upcoming(newSeries, films, sport, documentaries, shows, days)
    }

    private fun eligible(country: Country?): List<Channel> = schedule.channels.filter { c ->
        !c.identity.echo && c.programmeCount > 0 && (country == null || c.country == country) && c.identity.themes[0] !in EXCLUDED
    }

    /** Note un programme, ou l'écarte. */
    private fun candidate(p: Programme): Pick? {
        if (p.isFiller) return null
        val genre = p.genre
        if (genre == Genre.OTHER || genre == Genre.NEWS || genre == Genre.KIDS || genre == Genre.ADULT) return null
        val minutes = p.minutes
        if (minutes < 25 || minutes > 330) return null
        val title = p.foldedTitle
        if (title.length < 2 || GENERIC.matches(title)) return null
        // « M+ Deportes 4 », hors antenne, n'annonce que son propre nom.
        val station = Folding.fold(p.channel.name)
        if (title.startsWith(station) && title.length <= station.length + 2) return null

        val badges = ArrayList<Badge>()
        val known = facts(p)
        val spain = p.channel.country == Country.SPAIN
        val year = known?.year?.takeIf { it > 0 } ?: p.year
        var score = when (genre) {
            Genre.FILM -> 40f
            Genre.SERIES -> 34f
            Genre.SPORT -> 24f
            Genre.ENTERTAINMENT -> 22f
            Genre.DOCUMENTARY -> 20f
            Genre.MUSIC -> 14f
            else -> 10f
        }
        score += p.channel.identity.prestige
        score += slot(p.start, spain)
        if (!p.hasImage) score -= 7f
        if (!p.hasDescription) score -= 5f
        if (p.isRerun) score -= 9f

        when (genre) {
            Genre.FILM -> {
                if (minutes < 60) return null
                score += recency(year)
                if (year >= currentYear - 1) badges.add(Badge.RECENT)
            }
            Genre.SERIES -> {
                if (minutes < 35) score -= 14f
                // Un premier épisode n'est une nouveauté que si rien n'indique une rediffusion.
                val recent = year >= currentYear - 1
                if (p.episode == 1 && !p.isRerun && (recent || year == 0) && p.channel.identity.prestige >= 7) {
                    if (!recent && !p.isPremiere) {
                        // L'année est inconnue : on annonce le premier épisode sans parler de nouveauté.
                        score += if (p.channel.identity.prestige >= 13) 10f else 4f
                        badges.add(Badge.FIRST_EPISODE)
                    } else if (p.season <= 1) {
                        score += 14f
                        badges.add(Badge.NEW_SERIES)
                    } else {
                        score += 11f
                        badges.add(Badge.NEW_SEASON)
                    }
                } else if (p.season > 0 && year >= currentYear - 1 && known != null) {
                    score += 5f
                }
                if (p.season == 0 && p.episode == 0) score -= 4f
                // Feuilleton quotidien : rendez-vous habituel, pas un temps fort.
                if (p.episode >= 80) score -= 9f
            }
            Genre.SPORT -> {
                if (SPORT_TALK.containsMatchIn(title) || SPORT_TALK.containsMatchIn(Folding.fold(p.episodeTitle))) return null
                if (minutes < 75) score -= 12f
                if (p.isLive) {
                    score += 12f
                    badges.add(Badge.LIVE)
                } else {
                    // Le guide espagnol signale ses directs : ce qui ne l'est pas est presque toujours une rediffusion.
                    if (spain) score -= 14f
                    if (p.start > firstShown(p) + 45) score -= 14f
                }
                if (BIG_EVENTS.containsMatchIn(title)) score += 10f
                if (CURIOSITIES.containsMatchIn(title)) score -= 14f
                if (p.isRerun) score -= 12f
            }
            Genre.DOCUMENTARY -> if (minutes < 45) score -= 8f
            Genre.ENTERTAINMENT, Genre.MAGAZINE, Genre.MUSIC -> if (minutes < 60) score -= 10f
            else -> Unit
        }
        if (p.isPremiere) {
            score += 7f
            if (badges.isEmpty()) badges.add(Badge.UNSEEN)
        }
        if (known != null) {
            score += acclaim(known)
            if (known.imdbScore >= 7.6f && known.imdbVotes >= 20_000) badges.add(Badge.ACCLAIMED)
        } else if (genre == Genre.FILM && p.stars > 0) {
            score += ((p.stars - 60) / 4f).coerceIn(-6f, 6f)
        }
        if (score < 34f) return null
        return Pick(p, listOf(p), score, badges)
    }

    /** Première diffusion de chaque match, dans tout le guide. */
    private val firstMatches: Map<String, Int> by lazy {
        val out = HashMap<String, Int>()
        for (channel in eligible(null)) {
            if (!channel.hasTheme(Theme.SPORT) && channel.identity.prestige < 9) continue
            for (position in 0 until channel.programmeCount) {
                val p = channel.programme(position)
                if (p.genre == Genre.SPORT && p.minutes >= 60) out.merge(matchKey(p), p.start) { a, b -> minOf(a, b) }
            }
        }
        out
    }

    private fun firstShown(p: Programme): Int = firstMatches[matchKey(p)] ?: p.start

    private fun matchKey(p: Programme): String = p.foldedTitle + ":" + p.episodeTitle

    /** Appréciation du public : la note ne compte que si assez de personnes ont voté. */
    private fun acclaim(f: TitleFacts): Float {
        var bonus = 0f
        if (f.imdbScore > 0f && f.imdbVotes >= 500) {
            val weight = when {
                f.imdbVotes >= 100_000 -> 1f
                f.imdbVotes >= 10_000 -> 0.8f
                else -> 0.5f
            }
            bonus += ((f.imdbScore - 6.2f) * 6f).coerceIn(-12f, 14f) * weight
        }
        bonus += (Math.log10(1.0 + f.popularity).toFloat() * 4f).coerceAtMost(9f)
        return bonus
    }

    private fun recency(year: Int): Float = when {
        year <= 0 -> 0f
        year >= currentYear -> 14f
        year == currentYear - 1 -> 12f
        year == currentYear - 2 -> 9f
        year >= currentYear - 5 -> 4f
        year >= currentYear - 15 -> 0f
        year >= currentYear - 35 -> -2f
        else -> -5f
    }

    /** La première partie de soirée commence vers 21 h 10 en France et vers 22 h en Espagne. */
    private fun slot(start: Int, spain: Boolean): Float {
        val t = TvClock.time(start)
        val m = t.hour * 60 + t.minute
        return if (spain) {
            when (m) {
                in 1290..1375 -> 14f
                in 1376..1425 -> 7f
                in 1230..1289 -> 2f
                in 900..1229 -> -4f
                in 60..899 -> -16f
                else -> 0f
            }
        } else {
            when (m) {
                in 1245..1295 -> 15f
                in 1296..1365 -> 6f
                in 1230..1244 -> 0f
                in 810..1229 -> -5f
                in 60..809 -> -16f
                else -> -1f
            }
        }
    }

    /** Réunit les diffusions d'un même titre ; la mieux notée le représente. */
    private fun merge(candidates: List<Pick>): List<Pick> {
        val groups = LinkedHashMap<String, ArrayList<Pick>>()
        for (c in candidates) {
            val p = c.programme
            // Deux matchs portent le même titre (« Football : Ligue 1 ») : c'est l'affiche qui les distingue.
            val name = if (p.genre == Genre.SPORT) Folding.fold(p.headline) else p.foldedTitle
            groups.getOrPut(p.genre.ordinal.toString() + ":" + name) { ArrayList() }.add(c)
        }
        return groups.values.map { group ->
            // Un match compte pour son direct, donc pour ses premières diffusions.
            val first = group.minOf { it.programme.start }
            val best = group.filter { it.programme.genre != Genre.SPORT || it.programme.start <= first + 45 }.maxByOrNull { it.score }!!
            if (group.size == 1) best else Pick(best.programme, group.map { it.programme }.sortedBy { it.start }, best.score, best.badges)
        }.sortedByDescending { it.score }
    }

    /** Évite qu'une seule chaîne occupe toute une rubrique. */
    private fun spread(sorted: List<Pick>, limit: Int, perChannel: Int): List<Pick> {
        val used = HashMap<String, Int>()
        val out = ArrayList<Pick>()
        for (p in sorted) {
            if (out.size == limit) break
            val n = used.getOrElse(p.programme.channel.key) { 0 }
            if (n >= perChannel) continue
            used[p.programme.channel.key] = n + 1
            out.add(p)
        }
        return out
    }

    private companion object {
        val EXCLUDED = setOf(Theme.ONLINE, Theme.ADULT, Theme.LOCAL, Theme.INTERNATIONAL, Theme.OVERSEAS, Theme.REGIONS)
        val GENERIC = Regex(
            "cine|cinema|film|films|pelicula|serie|series|sport|deportes|football|futbol|concert|concierto|musique|divertissement|documentaire|documental|magazine|" +
                "programme.*|programacion.*|redifusion|best of|clips?|teleachat|tele ?tienda|la tienda en casa|surprises?|.*bande annonce.*",
        )
        val SPORT_TALK = Regex(
            "\\b(?:mag|magazine|deporteplus|deporte plus|resume|resumen|resumenes|previa|post ?partido|highlights|zapping|best of|le club|debrief|conference de presse|multiplex|top 10|goles|noticias|" +
                "jt|journal|histoires?|historia|documental|docu|tertulia|plateau|avant match|apres match|rediffusion|replay|lo mejor|mejores|informe|estudio|classiques?|universo valdano|tercer tiempo|" +
                "l annee du|post de|retro|legendes?|leyendas?|sur canal|les matchs de|onze|club de|show|tour d horizon|inside|grand format|portraits?|entretien|entrevista|el dia despues|zona)\\b",
        )
        val CURIOSITIES = Regex("\\b(?:bucheronnage|petanque|flechettes|dards|darts|billard|billar|snooker|poker|echecs|ajedrez|peche|pesca|chasse|caza|palet|teqball|homme le plus fort|strongman)\\b")
        val BIG_EVENTS = Regex(
            "\\b(?:ligue des champions|champions league|liga de campeones|coupe du monde|copa del mundo|mundial|championnats? du monde|euro 20|clasico|finale?|ligue 1|laliga|la liga|" +
                "premier league|top 14|champions cup|six nations|6 nations|nba|formule 1|formula 1|f1|grand prix|gran premio|moto ?gp|tour de france|vuelta|giro|jeux olympiques|juegos olimpicos|" +
                "roland garros|wimbledon|open d australie|us open|supercoupe|supercopa|coupe de france|copa del rey|europa league)\\b",
        )
    }
}
