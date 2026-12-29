package app.grilletv.core.source

import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.InfoDraft
import app.grilletv.core.xmltv.RawInfo
import app.grilletv.core.xmltv.XmlText

/** Chaque guide a ses habitudes d'écriture ; un dialecte les traduit en [InfoDraft]. */
interface Dialect {
    /** [channelName] sert aux chaînes consacrées à une seule série, qui n'annoncent que « Épisode 12 ». */
    fun read(raw: RawInfo, channelId: String, channelName: String, out: InfoDraft)
}

/** Règles communes, suffisantes pour un guide XMLTV classique. */
open class StandardDialect : Dialect {

    override fun read(raw: RawInfo, channelId: String, channelName: String, out: InfoDraft) {
        out.title = XmlText.clean(raw.title)
        out.episodeTitle = XmlText.clean(raw.subTitle)
        out.description = XmlText.clean(raw.description)
        out.image = raw.image
        out.country = XmlText.clean(raw.country)
        out.rerun = raw.rerun
        out.premiere = raw.premiere
        for (c in raw.categories) addCategory(XmlText.clean(c), out)
        readEpisode(raw, out)
        out.year = yearOf(raw.date)
        out.age = ageOf(raw.rating)
        out.stars = starsOf(raw.starRating)
        out.directors = raw.directors.joinToString(", ")
        out.actors = raw.actors.joinToString(", ")
        out.writers = raw.writers.joinToString(", ")
        out.presenters = raw.presenters.joinToString(", ")
        finish(out, channelName)
    }

    protected open fun addCategory(category: String, out: InfoDraft) {
        if (category.isNotEmpty()) out.categories.add(category)
    }

    protected fun readEpisode(raw: RawInfo, out: InfoDraft) {
        if (raw.episodeNs.isNotEmpty()) {
            val parts = raw.episodeNs.split('.')
            out.season = (parts.getOrNull(0)?.substringBefore('/')?.trim()?.toIntOrNull() ?: -1) + 1
            out.episode = (parts.getOrNull(1)?.substringBefore('/')?.trim()?.toIntOrNull() ?: -1) + 1
        }
        if (raw.episodeText.isNotEmpty() && out.season == 0 && out.episode == 0) {
            val m = EPISODE_TEXT.find(raw.episodeText)
            if (m != null) {
                out.season = m.groupValues[1].toIntOrNull() ?: 0
                out.episode = m.groupValues[2].toIntOrNull() ?: 0
            }
        }
    }

    /** Derniers nettoyages, identiques pour toutes les sources. */
    protected fun finish(out: InfoDraft, channelName: String) {
        out.title = tidyTitle(out.title)
        if (out.title.isEmpty() && out.episodeTitle.isNotEmpty()) {
            out.title = out.episodeTitle
            out.episodeTitle = ""
        }
        if (out.episodeTitle.isNotEmpty()) {
            val folded = Folding.fold(out.episodeTitle)
            if (folded.isEmpty() || folded == Folding.fold(out.title)) {
                out.episodeTitle = ""
            } else {
                val number = PLAIN_EPISODE.matchEntire(folded)
                if (number != null) {
                    if (out.episode == 0) out.episode = number.groupValues[1].toIntOrNull() ?: 0
                    out.episodeTitle = ""
                }
            }
        }
        val alone = if (out.title.length < 16) PLAIN_EPISODE.matchEntire(Folding.fold(out.title)) else null
        if (alone != null) {
            // « Programa 15 », sous-titré « El Post de DAZN » : le nom de l'émission est dans le sous-titre.
            if (out.episodeTitle.isNotEmpty()) {
                out.title = out.episodeTitle
                out.episodeTitle = ""
            } else if (channelName.isNotEmpty()) {
                out.title = channelName
            }
            if (out.episode == 0) out.episode = alone.groupValues[1].toIntOrNull() ?: 0
        }
        if (out.description.isNotEmpty()) {
            if (out.description.indexOf('\\') >= 0) out.description = out.description.replace("\\\"", "\"").replace("\\'", "'")
            if (out.description.length < 60 && Folding.fold(out.description) in EMPTY_TEXTS) {
                out.description = ""
                // Une chaîne qui n'annonce que son propre nom n'annonce rien.
                if (channelName.isNotEmpty() && Folding.fold(channelName).startsWith(Folding.fold(out.title))) out.filler = true
            }
        }
        // Android refuse les images non chiffrées, et leurs serveurs acceptent tous le https.
        if (out.image.startsWith("http://")) out.image = "https://" + out.image.substring(7)
        // Certaines adresses arrivent avec les barres échappées du JSON d'où elles viennent.
        if (out.image.indexOf('\\') >= 0) out.image = out.image.replace("\\/", "/")
        out.directors = tidyPeople(out.directors)
        out.actors = tidyPeople(out.actors)
        if (out.season > 9999) out.season = 0
        if (out.episode > 32000) out.episode = 0
        if (FILLER.matches(Folding.fold(out.title))) out.filler = true
    }

    private fun tidyPeople(people: String): String =
        if (people.indexOf('(') < 0) people else ROLE_NOTE.replace(people, "")

    private fun tidyTitle(title: String): String {
        var t = title
        if (t.indexOf("  ") >= 0) t = t.replace(SPACES, " ")
        // Un titre entièrement en capitales fatigue l'œil dans une grille.
        if (t.length > 8 && t.indexOf(' ') > 0 && t.none { it.isLowerCase() } && LONG_WORD.containsMatchIn(t)) {
            t = t.lowercase().replaceFirstChar { it.uppercase() }
        }
        return t.trim()
    }

    companion object {
        private val EPISODE_TEXT = Regex("""(?i)^\s*(?:S(\d{1,4}))?\s*(?:E(\d{1,5}))?""")
        private val PLAIN_EPISODE = Regex("""(?:episodio|episode|capitulo|capitol|programa|ep) (\d{1,5})""")
        private val ROLE_NOTE = Regex("""\s*\((?:director|directora|r[ée]alisateur|r[ée]alisatrice|gui[oó]n|actor|actriz)\)""", RegexOption.IGNORE_CASE)
        private val EMPTY_TEXTS = setOf(
            "programa por determinar", "programacion por determinar", "por determinar", "sin detalles", "sin informacion", "sin descripcion", "no disponible", "le resume n est pas disponible", "aucune description",
            "resume non disponible", "pas de resume", "no description available", "no description", "description non disponible", "programme non communique",
        )
        private val LONG_WORD = Regex("""\p{Lu}{5,}""")
        private val SPACES = Regex("""\s{2,}""")
        private val FILLER = Regex(
            "(?:programa(?:cion)? por determinar|fin(?: des programmes| de la programmation| de programacion| d emission)?|programmes? de (?:la )?nuit|pas de diffusion|" +
                "programmes? non (?:communiques?|precises?|disponibles?)|pas d information(?: disponible)?|arret de la chaine|" +
                "interruption des programmes|programmation non communiquee|non communique|" +
                "cierre(?: de emision)?|sin (?:programacion|emision|informacion|detalles)|programacion (?:no disponible|sin confirmar|por confirmar)|" +
                "fin de (?:la )?emision|fin de emisiones|no hay emision|fora d emissio|carta de ajuste|" +
                "disfruta de .* en movistar.*|proximo evento .*|proxima emision .*|sin eventos?.*|no hay eventos?.*|prochain (?:direct|evenement|match) .*|fin de la transmision|fuera de emision|" +
                "off ?air|no (?:information|programme|program|data)(?: available)?|to be announced|tba|sendeschluss|signing off|close ?down)",
        )

        private val YEAR = Regex("""(18|19|20)\d\d""")

        fun yearOf(date: String): Int {
            val y = YEAR.find(date)?.value?.toIntOrNull() ?: return 0
            return if (y in 1890..2100 && !date.startsWith("0001")) y else 0
        }

        fun ageOf(rating: String): Int {
            if (rating.isEmpty()) return -1
            val r = Folding.fold(rating)
            if (r.startsWith("tout public") || r == "tp" || r == "all" || r == "g" || r == "0") return 0
            val n = NUMBER.find(r)?.value?.toIntOrNull() ?: return -1
            return if (n in 0..18) n else -1
        }

        /** "3/5", "6.4/10" ou "7.1" ramenés sur 100. */
        fun starsOf(value: String): Int {
            if (value.isEmpty()) return 0
            val parts = value.replace(',', '.').split('/')
            val v = parts[0].trim().toFloatOrNull() ?: return 0
            val max = parts.getOrNull(1)?.trim()?.toFloatOrNull() ?: 10f
            if (max <= 0f) return 0
            return Math.round(v / max * 100).coerceIn(0, 100)
        }

        private val NUMBER = Regex("""\d+""")
    }
}
