package app.grilletv.core.picks

import app.grilletv.core.guide.Folding
import app.grilletv.core.guide.GuideSnapshot
import app.grilletv.core.schedule.Programme
import java.util.Collections
import java.util.WeakHashMap

/**
 * Ce que les mots d'un titre apprennent. Un même titre revient des centaines de fois dans un guide :
 * chaque texte n'est examiné qu'une fois, et la réponse sert tant que ce guide est en mémoire.
 */
internal class Words private constructor(texts: Int) {

    // Deux fils peuvent examiner le même texte au même moment : au pire, le travail est fait deux fois.
    private val traits = ByteArray(texts)

    /** Trop vague pour être mis en avant : « Film », « Programmes de la nuit ». */
    private fun isVague(guide: GuideSnapshot, title: Int): Boolean {
        val known = traits[title].toInt()
        if (known and READ != 0) return known and VAGUE != 0
        val vague = isVague(guide.string(title))
        traits[title] = (traits[title].toInt() or if (vague) READ or VAGUE else READ).toByte()
        return vague
    }

    private fun sport(guide: GuideSnapshot, text: Int): Int {
        val known = traits[text].toInt()
        if (known and READ_AS_SPORT != 0) return known
        val words = Folding.fold(guide.string(text))
        var found = READ_AS_SPORT
        if (SPORT_TALK.containsMatchIn(words)) found = found or TALK
        if (BIG_EVENTS.containsMatchIn(words)) found = found or BIG_EVENT
        if (CURIOSITIES.containsMatchIn(words)) found = found or CURIOSITY
        traits[text] = (traits[text].toInt() or found).toByte()
        return found
    }

    companion object {
        private const val READ = 1
        private const val VAGUE = 2
        private const val READ_AS_SPORT = 4
        private const val TALK = 8
        private const val BIG_EVENT = 16
        private const val CURIOSITY = 32

        private val byGuide = Collections.synchronizedMap(WeakHashMap<GuideSnapshot, Words>())

        fun of(guide: GuideSnapshot): Words = byGuide.getOrPut(guide) { Words(guide.stringCount) }

        private val VAGUE_TITLES = setOf(
            "cine", "cinema", "film", "films", "pelicula", "serie", "series", "sport", "deportes", "football", "futbol", "concert", "concierto", "musique",
            "divertissement", "documentaire", "documental", "magazine", "redifusion", "best of", "clip", "clips", "teleachat", "teletienda", "tele tienda",
            "la tienda en casa", "surprise", "surprises",
        )
        private val SPORT_TALK = Regex(
            "\\b(?:mag|magazine|deporteplus|deporte plus|resume|resumen|resumenes|previa|post ?partido|highlights|zapping|best of|le club|debrief|conference de presse|multiplex|top 10|goles|noticias|" +
                "jt|journal|histoires?|historia|documental|docu|tertulia|plateau|avant match|apres match|rediffusion|replay|lo mejor|mejores|informe|estudio|classiques?|universo valdano|tercer tiempo|" +
                "l annee du|post de|retro|legendes?|leyendas?|sur canal|les matchs de|onze|club de|show|tour d horizon|inside|grand format|portraits?|entretien|entrevista|el dia despues|zona)\\b",
        )
        private val CURIOSITIES = Regex("\\b(?:bucheronnage|petanque|flechettes|dards|darts|billard|billar|snooker|poker|echecs|ajedrez|peche|pesca|chasse|caza|palet|teqball|homme le plus fort|strongman)\\b")
        private val BIG_EVENTS = Regex(
            "\\b(?:ligue des champions|champions league|liga de campeones|coupe du monde|copa del mundo|mundial|championnats? du monde|euro 20|clasico|finale?|ligue 1|laliga|la liga|" +
                "premier league|top 14|champions cup|six nations|6 nations|nba|formule 1|formula 1|f1|grand prix|gran premio|moto ?gp|tour de france|vuelta|giro|jeux olympiques|juegos olimpicos|" +
                "roland garros|wimbledon|open d australie|us open|supercoupe|supercopa|coupe de france|copa del rey|europa league)\\b",
        )

        internal fun isVague(foldedTitle: String): Boolean = foldedTitle.length < 2 || foldedTitle in VAGUE_TITLES || foldedTitle.startsWith("programme") ||
            foldedTitle.startsWith("programacion") || "bande annonce" in foldedTitle

        fun isVague(p: Programme): Boolean = of(p.guide).isVague(p.guide, p.titleId)

        /** Émission autour du sport : magazine, résumé, débat, archives… et non une rencontre. */
        fun isSportTalk(p: Programme): Boolean = of(p.guide).let { it.sport(p.guide, p.titleId) and TALK != 0 || it.sport(p.guide, p.episodeTitleId) and TALK != 0 }

        fun isBigEvent(p: Programme): Boolean = of(p.guide).sport(p.guide, p.titleId) and BIG_EVENT != 0

        fun isCuriosity(p: Programme): Boolean = of(p.guide).sport(p.guide, p.titleId) and CURIOSITY != 0
    }
}
