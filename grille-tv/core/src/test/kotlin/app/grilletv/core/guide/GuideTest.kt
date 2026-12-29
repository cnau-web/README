package app.grilletv.core.guide

import app.grilletv.core.at
import app.grilletv.core.channel
import app.grilletv.core.french
import app.grilletv.core.programme
import app.grilletv.core.snapshot
import app.grilletv.core.source.GuideSource
import app.grilletv.core.spanish
import app.grilletv.core.temporaryDirectory
import app.grilletv.core.xmltv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class GuideTest {

    private fun one(guide: GuideSnapshot): Int {
        assertEquals(1, guide.programmeCount)
        return guide.infos[0]
    }

    private fun frenchInfo(body: String, stop: String = "20261229230000 +0100"): Pair<GuideSnapshot, Int> {
        val g = french(channel("TF1.fr", "TF1"), programme("TF1.fr", "20261229211000 +0100", stop, body))
        return g to one(g)
    }

    private fun spanishInfo(body: String, stop: String = "20261229230000 +0100"): Pair<GuideSnapshot, Int> {
        val g = spanish(channel("La 1 HD", "La 1 HD"), programme("La 1 HD", "20261229211000 +0100", stop, body))
        return g to one(g)
    }

    @Test
    fun `une fiche complète traverse l'enregistrement sans perte`() {
        val (g, i) = frenchInfo(
            """<title lang="fr">Les Éternels</title><desc>Une équipe ancestrale.</desc>
               <credits><director>Chloé Zhao</director><actor role="Sersi">Gemma Chan</actor><actor>Richard Madden</actor></credits>
               <date>2021</date><category>Film : Science-fiction</category><icon src="https://exemple.fr/a.jpg"/><rating><value>-12</value></rating>""",
        )
        assertEquals("Les Éternels", g.title(i))
        assertEquals("les eternels", g.foldedTitle(i))
        assertEquals("Une équipe ancestrale.", g.description(i))
        assertEquals("https://exemple.fr/a.jpg", g.image(i))
        val (h, k) = frenchInfo("<title>Essai</title><icon src=\"https://exemple.fr\\/images\\/b.jpg\"/>")
        assertEquals("https://exemple.fr/images/b.jpg", h.image(k))
        assertTrue(g.directors(i).contains("Chloé Zhao"))
        assertTrue(g.actors(i).contains("Gemma Chan"))
        assertTrue(g.actors(i).contains("Richard Madden"))
        assertEquals(2021, g.year(i))
        assertEquals(12, g.age(i))
        assertEquals(Genre.FILM, g.genre(i))
        assertEquals("Science-fiction", g.labels(i))
        assertEquals(at("21:10"), g.starts[0])
        assertEquals(at("23:00"), g.stops[0])
    }

    @Test
    fun `titre espagnol, saison et épisode`() {
        val (g, i) = spanishInfo(
            "<title>The White Lotus T3 E1</title><sub-title>2025 | 16 | 6.2★</sub-title><desc>Un complejo de lujo.</desc><category>Serie</category>",
            "20261229221000 +0100",
        )
        assertEquals("The White Lotus", g.title(i))
        assertEquals(3, g.season(i))
        assertEquals(1, g.episode(i))
        assertEquals(Genre.SERIES, g.genre(i))
    }

    @Test
    fun `une même description n'est enregistrée qu'une fois`() {
        val body = "<title>Journal</title><desc>Les titres du soir.</desc>"
        val g = french(
            channel("TF1.fr"),
            programme("TF1.fr", "20261229200000 +0100", "20261229204000 +0100", body),
            programme("TF1.fr", "20261230200000 +0100", "20261230204000 +0100", body),
        )
        assertEquals(2, g.programmeCount)
        assertEquals(1, g.infoCount)
    }

    @Test
    fun `chevauchements, doublons et fins manquantes sont réparés`() {
        val g = french(
            channel("TF1.fr"),
            programme("TF1.fr", "20261229220000 +0100", "20261229230000 +0100", "<title>C</title>"),
            programme("TF1.fr", "20261229200000 +0100", "20261229213000 +0100", "<title>A</title>"),
            programme("TF1.fr", "20261229210000 +0100", null, "<title>B</title>"),
            programme("TF1.fr", "20261229210000 +0100", null, "<title>B</title><desc>La version la plus complète de ce programme.</desc>"),
        )
        assertEquals(3, g.programmeCount)
        val titles = (0 until 3).map { g.title(g.infos[it]) }
        assertEquals(listOf("A", "B", "C"), titles)
        assertEquals(at("21:00"), g.stops[0])
        assertEquals(at("22:00"), g.stops[1])
        assertEquals("La version la plus complète de ce programme.", g.description(g.infos[1]))
        for (k in 1 until 3) assertTrue(g.starts[k] >= g.stops[k - 1])
    }

    @Test
    fun `les programmes trop anciens sont écartés`() {
        val g = snapshot(
            xmltv(
                channel("TF1.fr"),
                programme("TF1.fr", "20261228080000 +0100", "20261228090000 +0100", "<title>Hier</title>"),
                programme("TF1.fr", "20261229080000 +0100", "20261229090000 +0100", "<title>Aujourd'hui</title>"),
            ),
            GuideSource.FRANCE.dialect(),
            keepAfter = at("00:00"),
        )
        assertEquals(1, g.programmeCount)
        assertEquals("Aujourd'hui", g.title(g.infos[0]))
    }

    @Test
    fun `une diffusion mal décrite d'un film profite des autres`() {
        val story = "Dans les années 1970, un jeune chanteur prodige rêve de quitter le groupe familial pour tenter une carrière solo."
        val g = french(
            channel("CanalPlus.fr"),
            channel("CanalPlusSeries.fr"),
            programme("CanalPlus.fr", "20261231210000 +0100", "20261231231000 +0100", "<title>Michael</title><desc>$story</desc><category>Histoire</category>"),
            programme(
                "CanalPlusSeries.fr", "20261231210000 +0100", "20261231231000 +0100",
                "<title>Michael</title><desc>$story</desc><category>Film</category><date>2026</date><credits><actor>Jaafar Jackson</actor></credits><icon src=\"https://exemple.fr/m.jpg\"/>",
            ),
        )
        val i = g.infos[g.firstProgramme(0)]
        assertEquals(Genre.FILM, g.genre(i))
        assertEquals(2026, g.year(i))
        assertEquals("https://exemple.fr/m.jpg", g.image(i))
        assertTrue(g.actors(i).contains("Jaafar Jackson"))
    }

    @Test
    fun `un film que la chaîne n'a pas encore nommé reste un film`() {
        val (g, i) = spanishInfo("<title>Cine</title><desc>Programa por determinar...</desc>")
        assertEquals(Genre.FILM, g.genre(i))
        assertEquals("", g.description(i))
        assertFalse(g.isFiller(i))
    }

    @Test
    fun `le nom d'une émission numérotée se trouve dans son sous-titre`() {
        val (g, i) = spanishInfo("<title>DIRECTO 03/01/2027 · Programa 15</title><sub-title>El Post de DAZN</sub-title><category>Deportes</category>")
        assertEquals("El Post de DAZN", g.title(i))
        assertEquals("", g.episodeTitle(i))
        assertEquals(15, g.episode(i))
    }

    @Test
    fun `les bandeaux d'attente sont repérés`() {
        assertTrue("une chaîne qui n'annonce que son nom", spanishInfo("<title>LA 1</title><desc>(Sin clasificar) Programa por determinar...</desc>").let { (g, i) -> g.isFiller(i) })
        assertTrue(spanishInfo("<title>Próximo evento el 08/01 a las 21:00</title>").let { (g, i) -> g.isFiller(i) })
        assertTrue(frenchInfo("<title>Fin des programmes</title>").let { (g, i) -> g.isFiller(i) })
        assertFalse(frenchInfo("<title>Fin de partie</title>").let { (g, i) -> g.isFiller(i) })
    }

    @Test
    fun `genres déduits des rubriques`() {
        fun genre(category: String, minutes: Int = 110): Genre {
            val stop = "20261229%02d%02d00 +0100".format(21 + (10 + minutes) / 60, (10 + minutes) % 60)
            return frenchInfo("<title>Essai</title><category>$category</category>", stop).let { (g, i) -> g.genre(i) }
        }
        assertEquals(Genre.FILM, genre("Film policier"))
        assertEquals(Genre.SERIES, genre("Série dramatique", 50))
        assertEquals(Genre.SPORT, genre("Football"))
        assertEquals(Genre.DOCUMENTARY, genre("Documentaire histoire"))
        assertEquals(Genre.NEWS, genre("Journal", 40))
        assertEquals(Genre.KIDS, genre("Dessin animé", 25))
        assertEquals(Genre.ENTERTAINMENT, genre("Divertissement"))
        assertEquals(Genre.OTHER, genre("Rubrique inconnue"))
    }

    @Test
    fun `un fichier abîmé est refusé, jamais lu de travers`() {
        val file = File(temporaryDirectory(), "abime.gtv")
        file.writeBytes(ByteArray(10))
        assertThrows(IOException::class.java) { GuideSnapshot.open(file) }
        file.writeBytes(ByteArray(4096) { it.toByte() })
        assertThrows(IOException::class.java) { GuideSnapshot.open(file) }
    }

    @Test
    fun `les images sont demandées en https`() {
        val (g, i) = frenchInfo("<title>Essai</title><icon src=\"http://exemple.fr/a.jpg\"/>")
        assertEquals("https://exemple.fr/a.jpg", g.image(i))
    }

    @Test
    fun `sans accents ni ponctuation`() {
        assertEquals("l ete eternel coeur a vif", Folding.fold("L’Été éternel : cœur à vif !"))
        assertEquals("nino", Folding.fold("Niño"))
    }
}
