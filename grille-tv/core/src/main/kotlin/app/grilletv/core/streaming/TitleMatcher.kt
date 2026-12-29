package app.grilletv.core.streaming

import app.grilletv.core.catalogue.Country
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
    /** Un documentaire : on n'accepte qu'un titre identique et du même genre. */
    val documentary: Boolean = false,
    /** Nature du programme incertaine : on n'accepte qu'un titre identique. */
    val strict: Boolean = false,
) {
    val folded: String = Folding.fold(title)

    /** « Blue Bloods (Familia de policías) » porte deux titres, qu'on cherche l'un et l'autre. */
    internal val names: List<String> = PARENTHESES.find(title)?.let { m ->
        listOf(folded, Folding.fold(title.removeRange(m.range)), Folding.fold(m.groupValues[1])).filter { it.length > 2 }.distinct()
    } ?: listOf(folded)

    /** Texte envoyé à la recherche, sans la partie entre parenthèses. */
    val text: String get() = title.replace(PARENTHESES, " ").trim().ifEmpty { title }

    /** Même titre, cherché parmi les séries plutôt que les films, ou l'inverse. */
    val other: TitleQuery? get() = if (strict || documentary) null else TitleQuery(title, region, !film, if (film) year else 0, minutes, directors, description, strict = true)
    val key: String get() = key(region, film, documentary, folded, year)
    val kinds: Set<TitleKind> get() = setOf(if (film) TitleKind.MOVIE else TitleKind.SHOW)

    companion object {
        private val PARENTHESES = Regex("""\s*\(([^()]{3,})\)\s*$""")

        fun of(p: Programme): TitleQuery? {
            val film = isFilm(p) ?: return null
            return TitleQuery(p.title, region(p), film, p.year, p.minutes, p.directors, p.description, documentary = film && p.genre == Genre.DOCUMENTARY, strict = isNumbered(p))
        }

        /** La clé de [of], sans lire ni résumé ni générique : les sélections la demandent pour chaque programme. */
        fun key(p: Programme): String? {
            val film = isFilm(p) ?: return null
            return key(region(p), film, film && p.genre == Genre.DOCUMENTARY, p.foldedTitle, p.year)
        }

        private fun key(region: Region, film: Boolean, documentary: Boolean, folded: String, year: Int): String =
            region.code + (if (documentary) "|d|" else if (film) "|f|" else "|s|") + folded + (if (film && year > 0) "|$year" else "")

        private fun isNumbered(p: Programme) = p.season > 0 || p.episode > 0

        /** Vrai pour un film, faux pour une série, null si la base ne connaît pas ce genre de programme. */
        private fun isFilm(p: Programme): Boolean? = when (p.genre) {
            Genre.FILM -> true
            Genre.SERIES -> false
            // Dessins animés et documentaires feuilletonnés : la base les connaît comme des séries.
            Genre.KIDS -> if (isNumbered(p)) false else null
            Genre.DOCUMENTARY -> !isNumbered(p)
            else -> null
        }

        private fun region(p: Programme) = if (p.channel.country == Country.SPAIN) Region.SPAIN else Region.FRANCE
    }
}

/**
 * Reconnaît un titre du guide parmi les réponses d'une recherche. Mieux vaut ne rien
 * reconnaître que d'afficher l'affiche d'un autre film.
 */
object TitleMatcher {

    private const val ACCEPTED = 80
    private const val SUBTITLE = 81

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
        val candidates = listOf(t.name, t.originalName).filter { it.isNotEmpty() }
        var likeness = q.names.maxOf { name -> candidates.maxOf { likeness(name, Folding.fold(it)) } }
        // « HPI » et « HPI : Haut Potentiel Intellectuel » : une série porte souvent un sous-titre dans une seule des deux bases.
        if (likeness < SUBTITLE && !q.film) {
            val short = Folding.fold(q.title.substringBefore(':'))
            if (candidates.any { c -> Folding.fold(c.substringBefore(':')).let { it.isNotEmpty() && it == short && (':' in c) != (':' in q.title) } }) likeness = SUBTITLE
        }
        if (likeness == 0) return 0
        if ((q.documentary || q.strict && q.film) && likeness < 88) return 0
        if (q.documentary && "Documentaire" !in t.genres) return 0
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
        "ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "uno" to "1", "dos" to "2", "tres" to "3", "cuatro" to "4", "cinco" to "5", "seis" to "6", "siete" to "7", "ocho" to "8", "diez" to "10",
        "deux" to "2", "trois" to "3", "quatre" to "4", "cinq" to "5", "six" to "6", "sept" to "7", "huit" to "8", "neuf" to "9", "dix" to "10", "douze" to "12",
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
