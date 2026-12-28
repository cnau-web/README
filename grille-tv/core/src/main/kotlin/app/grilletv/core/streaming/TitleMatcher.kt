package app.grilletv.core.streaming

import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.Genre
import app.grilletv.core.schedule.Programme
import kotlin.math.abs

/** Ce que le guide télé dit d'un film ou d'une série, pour le retrouver dans la base de titres. */
class TitleQuery(
    val title: String,
    val region: Region,
    val film: Boolean,
    val year: Int = 0,
    /** Durée du créneau, publicité comprise. */
    val minutes: Int = 0,
    val directors: String = "",
    val description: String = "",
) {
    val folded: String = Folding.fold(title)
    val key: String get() = region.code + (if (film) "|f|" else "|s|") + folded + (if (film && year > 0) "|$year" else "")
    val kinds: Set<TitleKind> get() = setOf(if (film) TitleKind.MOVIE else TitleKind.SHOW)

    companion object {
        fun of(p: Programme): TitleQuery? {
            val film = when (p.genre) {
                Genre.FILM -> true
                Genre.SERIES -> false
                // Dessins animés et documentaires feuilletonnés : la base les connaît comme des séries.
                Genre.KIDS, Genre.DOCUMENTARY -> if (p.season > 0 || p.episode > 0) false else return null
                else -> return null
            }
            val region = if (p.channel.country == app.grilletv.core.catalogue.Country.SPAIN) Region.SPAIN else Region.FRANCE
            return TitleQuery(p.title, region, film, p.year, p.minutes, p.directors, p.description)
        }
    }
}

/**
 * Reconnaît un titre du guide parmi les réponses d'une recherche. Mieux vaut ne rien
 * reconnaître que d'afficher l'affiche d'un autre film.
 */
object TitleMatcher {

    private const val ACCEPTED = 80

    fun best(query: TitleQuery, candidates: List<Title>): Title? {
        var best: Title? = null
        var bestScore = 0
        for ((rank, candidate) in candidates.withIndex()) {
            if ((candidate.kind == TitleKind.MOVIE) != query.film) continue
            val score = score(query, candidate) - rank
            if (score > bestScore) {
                best = candidate
                bestScore = score
            }
        }
        return if (bestScore >= ACCEPTED) best else null
    }

    internal fun score(q: TitleQuery, t: Title): Int {
        val likeness = maxOf(likeness(q.folded, Folding.fold(t.name)), if (t.originalName.isEmpty()) 0 else likeness(q.folded, Folding.fold(t.originalName)))
        if (likeness == 0) return 0
        var score = likeness
        if (q.film && q.year > 0 && t.year > 0) {
            score += when (abs(q.year - t.year)) {
                0 -> 25
                1 -> 14
                2 -> 0
                else -> return 0
            }
        }
        if (!q.film && q.year > 0 && t.year > 0 && q.year < t.year - 1) return 0
        if (q.film && t.minutes > 0 && q.minutes > 0) {
            val ratio = q.minutes.toFloat() / t.minutes
            score += when {
                ratio in 0.92f..1.45f -> 6
                ratio < 0.75f || ratio > 2f -> -18
                else -> 0
            }
        }
        if (q.directors.isNotEmpty() && t.directors.isNotEmpty()) {
            val folded = Folding.fold(q.directors)
            score += if (t.directors.any { folded.contains(Folding.fold(it)) }) 25 else -25
        }
        score += (common(q.description, t.synopsis) * 4).coerceAtMost(24)
        return score
    }

    /** 0 si les titres n'ont rien à voir, 90 s'ils sont identiques. */
    private fun likeness(a: String, b: String): Int {
        if (a.isEmpty() || b.isEmpty()) return 0
        if (a == b) return 90
        val x = normal(a)
        val y = normal(b)
        if (x == y) return 88
        // « Mission : Impossible » contre « Mission : Impossible - Protocole fantôme » : deux films différents,
        // mais « Dumbo » contre « Dumbo (2019) » en est un seul ; l'année ou le résumé tranchera.
        val left = x.split(' ').filter { it.isNotEmpty() }
        val right = y.split(' ').filter { it.isNotEmpty() }
        val shared = left.toSet().intersect(right.toSet()).size
        val union = left.toSet().union(right.toSet()).size
        if (union == 0) return 0
        val ratio = shared.toFloat() / union
        return when {
            ratio >= 0.8f && union >= 4 -> 78
            ratio >= 0.6f && shared >= 2 -> 64
            shared == minOf(left.size, right.size) && shared >= 2 -> 58
            else -> 0
        }
    }

    private val ARTICLES = setOf("le", "la", "les", "l", "un", "une", "des", "el", "los", "las", "una", "the", "a", "de", "du", "d", "del", "et", "y", "and", "and", "film", "pelicula")
    private val NUMBERS = mapOf(
        "ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "uno" to "1", "dos" to "2", "tres" to "3", "deux" to "2", "trois" to "3",
    )

    private fun normal(folded: String): String {
        val words = folded.split(' ').map { NUMBERS[it] ?: it }
        return words.filter { it !in ARTICLES }.ifEmpty { words }.joinToString(" ")
    }

    private fun common(a: String, b: String): Int {
        if (a.isEmpty() || b.isEmpty()) return 0
        val left = Folding.fold(a).split(' ').filterTo(HashSet()) { it.length >= 5 }
        return Folding.fold(b).split(' ').filterTo(HashSet()) { it.length >= 5 }.count { it in left }
    }
}
