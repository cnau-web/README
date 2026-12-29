package app.grilletv.core.picks

import app.grilletv.core.at
import app.grilletv.core.catalogue.Country
import app.grilletv.core.channel
import app.grilletv.core.french
import app.grilletv.core.programme
import app.grilletv.core.schedule
import app.grilletv.core.spanish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PicksTest {

    private class Facts(override val imdbScore: Float, override val imdbVotes: Int) : TitleFacts {
        override val year = 2020
        override val popularity = 20f
    }

    private val day = LocalDate.of(2026, 12, 29)
    private val icon = "<icon src=\"https://exemple.fr/a.jpg\"/><desc>Un résumé suffisamment long pour être utile.</desc>"
    private fun film(title: String, more: String = "") = "<title>$title</title><category>Film</category>$icon$more"
    private fun series(title: String, episode: String = "", more: String = "") = "<title>$title</title><category>Série</category>$icon$episode$more"

    private val fr = french(
        channel("TF1.fr"), channel("M6.fr"), channel("W9.fr"), channel("CanalPlusFoot.fr"), channel("France3Bretagne.fr"), channel("BFMTV.fr"), channel("samsung.X.fr"),
        programme("TF1.fr", "20261229211000 +0100", "20261229234500 +0100", film("Les Éternels")),
        programme("TF1.fr", "20261229200000 +0100", "20261229204500 +0100", "<title>Journal</title><category>Journal</category>"),
        programme("M6.fr", "20261229211000 +0100", "20261229220500 +0100", series("La nouvelle série", "<episode-num system=\"xmltv_ns\">0.0.</episode-num>", "<date>2026</date>")),
        programme("M6.fr", "20261229220500 +0100", "20261229230000 +0100", series("La nouvelle série", "<episode-num system=\"xmltv_ns\">0.1.</episode-num>", "<date>2026</date>")),
        programme("W9.fr", "20261229211000 +0100", "20261229225000 +0100", film("Un vieux film", "<date>1974</date>")),
        programme("CanalPlusFoot.fr", "20261229210000 +0100", "20261229230000 +0100", "<title>Football : Ligue 1</title><sub-title>Lyon / Lens</sub-title><category>Football</category>$icon"),
        programme("CanalPlusFoot.fr", "20261230210000 +0100", "20261230230000 +0100", "<title>Football : Ligue 1</title><sub-title>Paris / Nice</sub-title><category>Football</category>$icon"),
        programme("France3Bretagne.fr", "20261229211000 +0100", "20261229230000 +0100", film("Décrochage régional")),
        programme("samsung.X.fr", "20261229211000 +0100", "20261229230000 +0100", film("Film en ligne")),
        programme("BFMTV.fr", "20261229210000 +0100", "20261229230000 +0100", "<title>Le débat</title><category>Débat</category>"),
    )
    private val es = spanish(
        channel("La 1 HD"),
        programme("La 1 HD", "20261229220000 +0100", "20261230000000 +0100", film("Los Eternos", "<date>2025</date>")),
        programme("La 1 HD", "20261229100000 +0100", "20261229120000 +0100", film("Matinée")),
    )
    private val picks = Picks(schedule(fr, es), 2026)

    @Test
    fun `la soirée réunit films, séries et sport des chaînes nationales`() {
        val evening = picks.evening(day)
        val films = evening.films.map { it.programme.title }
        assertEquals(setOf("Les Éternels", "Los Eternos", "Un vieux film"), films.toSet())
        assertEquals("un vieux film passe après les récents", "Un vieux film", films.last())
        assertEquals(listOf("Football : Ligue 1"), evening.sport.map { it.programme.title })
        assertFalse(evening.isEmpty)
    }

    @Test
    fun `une série n'apparaît qu'une fois, avec toutes ses diffusions`() {
        val series = picks.evening(day).series.single()
        assertEquals(2, series.airings.size)
        assertEquals(1, series.programme.episode)
        assertEquals(listOf(Badge.NEW_SERIES), series.badges)
    }

    @Test
    fun `le pays choisi filtre la soirée`() {
        assertEquals(listOf("Los Eternos"), picks.evening(day, Country.SPAIN).films.map { it.programme.title })
        assertTrue(picks.evening(day, Country.FRANCE).films.none { it.programme.title == "Los Eternos" })
    }

    @Test
    fun `deux matchs de même intitulé restent distincts à venir`() {
        val sport = picks.upcoming(at("12:00"), Country.FRANCE).sport
        assertEquals(setOf("Lyon / Lens", "Paris / Nice"), sport.map { it.programme.episodeTitle }.toSet())
    }

    @Test
    fun `un match déjà passé l'après-midi n'est pas un temps fort du soir`() {
        val match = "<title>Rugby : Top 14</title><sub-title>Toulon / Pau</sub-title><category>Rugby</category>$icon"
        val guide = french(
            channel("CanalPlusSport.fr"), channel("CanalPlusFoot.fr"),
            programme("CanalPlusSport.fr", "20261229160000 +0100", "20261229180000 +0100", match),
            programme("CanalPlusSport.fr", "20261229210000 +0100", "20261229230000 +0100", match),
            programme("CanalPlusFoot.fr", "20261229210000 +0100", "20261229230000 +0100", "<title>Football : Ligue 1</title><sub-title>Lyon / Lens</sub-title><category>Football</category>$icon"),
        )
        val picks = Picks(schedule(guide), 2026)
        assertEquals("Lyon / Lens", picks.evening(day).sport.first().programme.headline)
        val upcoming = picks.upcoming(at("12:00")).sport.first { it.programme.headline == "Toulon / Pau" }
        assertEquals("la première diffusion représente le match", at("16:00"), upcoming.programme.start)
    }

    @Test
    fun `soirée par chaîne`() {
        val byChannel = picks.evening(day, Country.FRANCE).byChannel
        assertEquals(listOf("TF1", "M6", "W9"), byChannel.map { it.channel.name })
        assertEquals("Les Éternels", byChannel[0].programmes[0].title)
    }

    @Test
    fun `l'avis du public départage deux films`() {
        val informed = Picks(schedule(fr), 2026) { p -> if (p.title == "Un vieux film") Facts(9f, 900_000) else Facts(3.1f, 120_000) }
        val films = informed.evening(day).films
        assertEquals("Un vieux film", films[0].programme.title)
        assertTrue(Badge.ACCLAIMED in films[0].badges)
    }

    @Test
    fun `un premier épisode d'année inconnue n'est pas présenté comme une nouveauté`() {
        val guide = french(
            channel("TF1.fr"),
            programme("TF1.fr", "20261229211000 +0100", "20261229220500 +0100", series("HPI", "<episode-num system=\"xmltv_ns\">0.0.</episode-num>")),
        )
        assertEquals(listOf(Badge.FIRST_EPISODE), Picks(schedule(guide), 2026).evening(day).series.single().badges)
    }

    @Test
    fun `l'avis du public ne change pas les choix de base`() {
        val informed = Picks(schedule(fr), 2026) { p -> if (p.title == "Un vieux film") Facts(9f, 900_000) else Facts(3.1f, 120_000) }
        fun Picks.films() = evening(day).films.map { it.programme.title to it.score }
        assertEquals(Picks(schedule(fr), 2026).films(), informed.unadvised.films())
    }

    @Test
    fun `reconnaît les titres trop vagues`() {
        for (title in listOf("", "a", "film", "series", "clips", "teletienda", "tele tienda", "surprise", "programme de la nuit", "programacion regional", "la bande annonce du mois")) assertTrue(title, Words.isVague(title))
        for (title in listOf("filmographie", "le programme", "cine mundo", "clip clap", "surprise sur prise", "bande a part", "magazine de la sante")) assertFalse(title, Words.isVague(title))
    }

    @Test
    fun `écarte la chaîne qui n'annonce que son nom`() {
        val guide = spanish(
            channel("La 1 HD"),
            programme("La 1 HD", "20261229220000 +0100", "20261230000000 +0100", film("La 1")),
            programme("La 1 HD", "20261230220000 +0100", "20261231000000 +0100", film("La 1 y sus amigos")),
        )
        val picks = Picks(schedule(spanish = guide), 2026)
        assertEquals(emptyList<String>(), picks.evening(day).films.map { it.programme.title })
        assertEquals(listOf("La 1 y sus amigos"), picks.evening(day.plusDays(1)).films.map { it.programme.title })
    }
}
