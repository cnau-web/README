package app.grilletv.core.source

import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.InfoDraft
import app.grilletv.core.xmltv.RawInfo
import app.grilletv.core.xmltv.XmlText

/**
 * Guide espagnol : la saison et l'épisode sont dans le titre (`Mentes criminales T14 E6 · Luke`),
 * l'année, l'âge et la note dans le sous-titre (`2018 | ⑫ | ★6.0/10`), le générique dans le résumé
 * (`· Reparto: …`).
 */
class SpanishDialect : StandardDialect() {

    override fun addCategory(category: String, out: InfoDraft) {
        for (part in category.split(',')) {
            val p = part.trim()
            if (p.isNotEmpty() && !p.equals("default", true) && !p.equals("sin clasificar", true)) out.categories.add(p)
        }
    }

    override fun read(raw: RawInfo, channelId: String, channelName: String, out: InfoDraft) {
        for (c in raw.categories) addCategory(XmlText.clean(c), out)
        out.image = raw.image
        out.rerun = raw.rerun
        title(XmlText.clean(raw.title), out)
        subTitle(XmlText.clean(raw.subTitle), out)
        description(XmlText.clean(raw.description), out)
        // « Cine », sans autre précision : c'est un film, que la chaîne n'a pas encore annoncé.
        if (out.categories.isEmpty() && UNNAMED_FILM.matches(Folding.fold(out.title))) out.categories.add("Cine")
        if (out.age < 0) out.age = ageOf(raw.rating)
        if (out.stars == 0) out.stars = starsOf(raw.starRating)
        finish(out, channelName)
    }

    private fun title(text: String, out: InfoDraft) {
        val m = TITLE.matchEntire(text)
        if (m == null) {
            out.title = text
        } else {
            out.title = m.groupValues[1].trim()
            // « T26/27 » désigne une saison sportive ou télévisuelle, pas la vingt-sixième saison.
            out.season = if (m.groupValues[3].isEmpty()) m.groupValues[2].toIntOrNull() ?: 0 else 0
            out.episode = m.groupValues[4].toIntOrNull() ?: 0
            out.episodeTitle = m.groupValues[5].trim()
        }
        if (out.title.startsWith("DIRECTO")) {
            out.live = true
            val rest = out.title.removePrefix("DIRECTO").trim(' ', ':', '-', '·')
            if ((rest.isEmpty() || DATE.matches(rest)) && out.episodeTitle.isNotEmpty()) {
                out.title = out.episodeTitle
                out.episodeTitle = ""
            } else if (rest.isNotEmpty()) {
                out.title = rest
            }
        }
        val rerun = RERUN.find(out.title)
        if (rerun != null) {
            out.rerun = true
            out.title = out.title.removeRange(rerun.range).trim()
        }
        if (out.title.endsWith("(?)")) out.title = out.title.removeSuffix("(?)").trim()
    }

    private fun subTitle(text: String, out: InfoDraft) {
        if (text.isEmpty()) return
        for (part in text.split('|')) {
            val p = part.trim()
            if (p.isEmpty()) continue
            val age = AGES[p.substringBefore(' ')]
            when {
                p.length == 4 && p.all { it in '0'..'9' } -> out.year = yearOf(p)
                p[0] == '★' -> out.stars = starsOf(p.substring(1))
                age != null -> out.age = age
                p == "SC" -> Unit
                p == "live" -> out.live = true
                NOTE.matches(p) -> Unit
                out.episodeTitle.isEmpty() -> out.episodeTitle = p
            }
        }
    }

    private fun description(text: String, out: InfoDraft) {
        var d = text
        if (d.startsWith("(")) {
            val close = d.indexOf(')')
            // Rappel des catégories, déjà connues par ailleurs.
            if (close in 2..120 && d.indexOf('\n').let { it < 0 || it > close }) {
                val inside = Folding.fold(d.substring(1, close))
                if (inside == Folding.fold(out.categories.joinToString(" ")) || (out.categories.isEmpty() && close < 60)) {
                    if (out.categories.isEmpty()) addCategory(d.substring(1, close), out)
                    d = d.substring(close + 1).trimStart()
                }
            }
        }
        if (d.indexOf("· ") >= 0) {
            val kept = StringBuilder(d.length)
            for (line in d.split('\n')) {
                val l = line.trim()
                val colon = if (l.startsWith("· ")) l.indexOf(": ") else -1
                val value = if (colon > 0) l.substring(colon + 2).trim().removeSuffix(".") else ""
                when (if (colon > 0) l.substring(2, colon) else "") {
                    "País" -> out.country = value
                    "Dirección" -> out.directors = value
                    "Reparto" -> out.actors = value
                    "Guion", "Guión" -> out.writers = value
                    "Presenta" -> out.presenters = value
                    "Música", "Productora", "Producción" -> Unit
                    else -> kept.append(line).append('\n')
                }
            }
            d = kept.toString()
        }
        d = d.trim()
        out.description = d
    }

    private companion object {
        val UNNAMED_FILM = Regex("(?:gran |sesion de )?cine|pelicula|cine de (?:tarde|noche)")
        val TITLE = Regex("""^(.*?)(?: T(\d{1,6})(/\d+)?)?(?: E(\d{1,5}))?(?: · (.*))?$""", RegexOption.DOT_MATCHES_ALL)
        val DATE = Regex("""\d{1,2}/\d{1,2}/\d{4}""")
        val RERUN = Regex("""\s*\((?:r|redifusi[oó]n|reemissi[oó]|reemisi[oó]n?)\)""", RegexOption.IGNORE_CASE)
        val NOTE = Regex("""(?:directes actualitat|infantil|[⑦⑫⑬⑯⑱] anys|especialmente recomendable.*)""")
        val AGES = mapOf("TP" to 0, "⑦" to 7, "⑩" to 10, "⑫" to 12, "⑬" to 13, "⑭" to 14, "⑯" to 16, "⑱" to 18)
    }
}
