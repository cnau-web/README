package app.grilletv.core.schedule

/**
 * Façon d'annoncer un événement sportif. Les guides mêlent la compétition, la journée et l'affiche
 * dans le titre ou dans le sous-titre ; seule l'affiche permet de reconnaître un match d'un coup d'œil.
 */
class Billing(
    /** « Rennes / Lille » */
    val headline: String,
    /** « Football : Ligue 1 · Journée 17 » */
    val context: String,
) {
    companion object {
        private val VERSUS = Regex("""\p{L}[\p{L}\d.)]*\s+(?:/|-|–|vs?\.?)\s+[\p{L}\d]""", RegexOption.IGNORE_CASE)
        private val AFTER_DASH = Regex("""(.+?)\s[-–]\s(.+\s(?:/|vs\.?)\s.+)""", RegexOption.IGNORE_CASE)
        private val ROUND = Regex("""^(?:jornada|journ[ée]e|semana|round|ronda|j\d+)\b""", RegexOption.IGNORE_CASE)
        private val AFTER_COLON = Regex("""([^:]{2,60}?)\s*:\s+(.+)""")

        fun of(title: String, episode: String): Billing {
            // Le titre porte l'affiche, ou bien c'est le sous-titre.
            split(title)?.let { (before, match) -> return Billing(match, join(before, sentence(episode))) }
            if (episode.isNotEmpty() && !VERSUS.containsMatchIn(title)) split(episode)?.let { (before, match) -> return Billing(match, join(title, before)) }
            return Billing(title, sentence(episode))
        }

        /** Ce qui précède l'affiche, puis l'affiche ; null si ce texte n'en contient pas. */
        private fun split(text: String): Pair<String, String>? {
            val bar = text.indexOf(" | ")
            if (bar > 0) return text.substring(0, bar).trim() to text.substring(bar + 3).trim()
            AFTER_DASH.matchEntire(text)?.let { return it.groupValues[1].trim() to it.groupValues[2].trim() }
            AFTER_COLON.matchEntire(text)?.let { m -> if (VERSUS.containsMatchIn(m.groupValues[2]) && !VERSUS.containsMatchIn(m.groupValues[1])) return m.groupValues[1].trim() to m.groupValues[2].trim() }
            return if (VERSUS.containsMatchIn(text)) "" to text.trim().trimEnd('.') else null
        }

        /** « Football. Premier League. 17e journée. » devient « Football · Premier League · 17e journée ». */
        private fun sentence(text: String): String = text.trim().trimEnd('.').replace(". ", " · ")

        /** La compétition d'abord, la journée ensuite. */
        private fun join(a: String, b: String): String = when {
            a.isEmpty() || b.contains(a, ignoreCase = true) -> b
            b.isEmpty() || a.contains(b, ignoreCase = true) -> a
            ROUND.containsMatchIn(a) -> "$b · $a"
            else -> "$a · $b"
        }
    }
}
