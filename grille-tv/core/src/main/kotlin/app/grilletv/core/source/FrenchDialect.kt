package app.grilletv.core.source

import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.InfoDraft
import app.grilletv.core.xmltv.RawInfo

/**
 * Guide français : il réunit plusieurs diffuseurs, donc plusieurs façons d'écrire un épisode
 * (`2 Broke Girls (Et le nouveau job) S4 (16/22)`, `NCIS - S16E21`, `Ici tout commence - Saison 7`)
 * et des génériques ajoutés à la fin du résumé.
 */
class FrenchDialect : StandardDialect() {

    private val online = OnlineDialect()

    override fun addCategory(category: String, out: InfoDraft) {
        when (Folding.fold(category)) {
            "" -> Unit
            "inedit" -> out.premiere = true
            "pas de diffusion" -> out.filler = true
            else -> out.categories.add(category)
        }
    }

    override fun read(raw: RawInfo, channelId: String, channelName: String, out: InfoDraft) {
        if (channelId.startsWith("samsung.") || channelId.startsWith("pluto.") || channelId.startsWith("plex.")) {
            online.read(raw, channelId, channelName, out)
            return
        }
        super.read(raw, channelId, channelName, out)
        title(out)
        subTitle(out)
        description(out)
        finish(out, channelName)
    }

    private fun title(out: InfoDraft) {
        EPISODE_IN_TITLE.matchEntire(out.title)?.let { m ->
            out.title = m.groupValues[1]
            if (m.groupValues[2].isNotEmpty() && out.episodeTitle.isEmpty()) out.episodeTitle = m.groupValues[2]
            out.season = m.groupValues[3].toIntOrNull() ?: out.season
            m.groupValues[4].toIntOrNull()?.let { out.episode = it }
            return
        }
        DASH_EPISODE.matchEntire(out.title)?.let { m ->
            out.title = m.groupValues[1]
            out.season = m.groupValues[2].toIntOrNull() ?: out.season
            out.episode = m.groupValues[3].toIntOrNull() ?: out.episode
            return
        }
        SEASON_SUFFIX.matchEntire(out.title)?.let { m ->
            out.title = m.groupValues[1]
            if (out.season == 0) out.season = m.groupValues[2].toIntOrNull() ?: 0
        }
    }

    private fun subTitle(out: InfoDraft) {
        val s = out.episodeTitle
        if (s.isEmpty()) return
        val folded = Folding.fold(s)
        when {
            folded == "pas de diffusion" -> {
                out.filler = true
                out.episodeTitle = ""
            }
            KIND.matches(folded) -> {
                out.categories.add(s)
                out.episodeTitle = ""
            }
            DATED.containsMatchIn(folded) -> out.episodeTitle = ""
            // « Scènes de ménages 6h00 » n'apprend rien de plus que le titre.
            folded.startsWith(Folding.fold(out.title)) && TIME.containsMatchIn(folded) -> out.episodeTitle = ""
        }
    }

    private fun description(out: InfoDraft) {
        var d = out.description
        if (d.isEmpty()) return
        if (d[0] == '«') {
            val close = d.indexOf('»')
            if (close in 2..160 && Folding.fold(d.substring(1, close)) == Folding.fold(out.episodeTitle)) {
                d = d.substring(close + 1).trimStart()
            }
        }
        if (CREDIT_HINT.containsMatchIn(d)) {
            val kept = StringBuilder(d.length)
            for (line in d.split('\n')) {
                val m = CREDIT_LINE.matchEntire(line.trim())
                if (m == null) {
                    kept.append(line).append('\n')
                    continue
                }
                val value = m.groupValues[2].trim()
                when (Folding.fold(m.groupValues[1]).substringBefore(' ')) {
                    "realisateur", "realisateurs", "realisation" -> if (out.directors.isEmpty()) out.directors = value
                    "acteurs", "acteur", "avec" -> if (out.actors.isEmpty()) out.actors = value
                    "presentateur", "presentateurs", "presentation" -> if (out.presenters.isEmpty()) out.presenters = value
                    "scenario", "scenariste" -> if (out.writers.isEmpty()) out.writers = value
                    "annee" -> if (out.year == 0) out.year = yearOf(value)
                }
            }
            d = kept.toString().trim()
        }
        out.description = d
    }

    private companion object {
        val EPISODE_IN_TITLE = Regex("""^(.+?)(?: \((.+)\))? S(\d{1,4})(?: \((?:n°)?(\d{1,5})(?:/\d+)?\))?$""")
        val DASH_EPISODE = Regex("""^(.+?) - S(\d{1,4}) ?E(\d{1,5})$""")
        val SEASON_SUFFIX = Regex("""^(.+?)(?:\s*[-–:])? \(?saison (\d{1,3})\)?$""", RegexOption.IGNORE_CASE)
        val KIND = Regex(
            "(?:mag|doc|magazine|film|telefilm|tele film|court metrage|dessin anime|divers|journal|sport)" +
                "(?: (?:sport|sportif|animation|comedie|drame|policier|action|aventure|aventures|thriller|horreur|fantastique|" +
                "science fiction|western|romance|societe|decouverte|culture|histoire|nature|musique|sentimental|suspense|guerre|" +
                "dramatique|tv|jeunesse|biographie|familial|musical|erotique))*",
        )
        val DATED = Regex("""^(?:emission|edition|journal) du (?:\p{L}+ )?\d{1,2}(?:er)? \p{L}+ \d{4}$""")
        val TIME = Regex("""\d{1,2}h\d{0,2}|\d{1,2} \d{2}$""")
        val CREDIT_HINT = Regex("""(?m)^\s*(?:R[ée]alis|Acteurs?|Pr[ée]sentat|Ann[ée]e|Sc[ée]nari|Avec)[\p{L}()]*\s*:""")
        val CREDIT_LINE = Regex("""^(R[ée]alisateur(?:\(s\)|s)?|R[ée]alisation|Acteurs?(?:\(s\))?|Avec|Pr[ée]sentateur(?:\(s\)|s)?|Pr[ée]sentation|Sc[ée]nario|Sc[ée]nariste(?:\(s\)|s)?|Ann[ée]e)\s*:\s*(.+)$""")
    }
}
