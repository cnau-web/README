package app.grilletv.core.schedule

import app.grilletv.core.at
import app.grilletv.core.catalogue.Country
import app.grilletv.core.catalogue.Theme
import app.grilletv.core.channel
import app.grilletv.core.french
import app.grilletv.core.programme
import app.grilletv.core.schedule
import app.grilletv.core.spanish
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ScheduleTest {

    private val fr = french(
        channel("CanalPlus.fr", "CANAL+"),
        channel("France3Bretagne.fr"),
        channel("M6.fr", "M6"),
        channel("TF1.fr", "TF1"),
        channel("TEST2.fr"),
        channel("DorcelTV.fr"),
        channel("samsung.FR123.fr", "Chaîne en ligne"),
        programme("TF1.fr", "20261229200000 +0100", "20261229204500 +0100", "<title>Journal</title>"),
        programme("TF1.fr", "20261229211000 +0100", "20261229234500 +0100", "<title>Les Éternels</title><credits><actor>Gemma Chan</actor></credits>"),
        programme("M6.fr", "20261230140000 +0100", "20261230160000 +0100", "<title>Les Éternels</title>"),
        programme("CanalPlus.fr", "20261229210000 +0100", "20261229230000 +0100", "<title>Compostelle</title>"),
        programme("DorcelTV.fr", "20261229210000 +0100", "20261229230000 +0100", "<title>Interdit</title>"),
        programme("TEST2.fr", "20261229210000 +0100", "20261229230000 +0100", "<title>Essai</title>"),
        programme("samsung.FR123.fr", "20261229210000 +0100", "20261229230000 +0100", "<title>Série éternelle</title>"),
    )
    private val es = spanish(
        channel("La 1 HD"),
        channel("M+ Estrenos HD"),
        channel("FR · beIN 1"),
        programme("La 1 HD", "20261229220000 +0100", "20261229230000 +0100", "<title>La revuelta</title>"),
        programme("M+ Estrenos HD", "20261229220000 +0100", "20261229230000 +0100", "<title>Los Eternos</title>"),
    )
    private val all = schedule(fr, es)

    @Test
    fun `les grandes chaînes viennent d'abord, puis les bouquets`() {
        val names = all.channels.map { it.name }
        assertEquals(listOf("TF1", "M6", "La 1", "Canal+", "M+ Estrenos"), names.take(5))
        assertTrue("la mire n'est pas proposée", "TEST2" !in names)
        assertEquals(1, all.channels[0].number)
        assertEquals(6, all.channels[1].number)
    }

    @Test
    fun `programme à l'antenne, suivant et intervalle`() {
        val tf1 = all.channel("fr:TF1.fr")!!
        assertEquals("Journal", tf1.airing(at("20:30"))!!.title)
        assertNull("trou dans le guide", tf1.airing(at("21:00")))
        assertEquals("Les Éternels", tf1.nextAfter(at("20:30"))!!.title)
        assertEquals("Les Éternels", tf1.nextAfter(at("21:00"))!!.title)
        assertNull(tf1.nextAfter(at("22:00")))
        assertEquals(listOf("Journal", "Les Éternels"), tf1.between(at("20:30"), at("21:20")).map { it.title })
        assertEquals(emptyList<String>(), tf1.between(at("20:50"), at("21:10")).map { it.title })
        assertEquals(0.5f, tf1.airing(at("20:22"))!!.progress(at("20:22") + 0), 0.02f)
    }

    @Test
    fun `un programme se retrouve par sa clé`() {
        val p = all.channel("fr:TF1.fr")!!.airing(at("22:00"))!!
        assertEquals(p, all.programme(p.key))
        assertNull(all.programme("fr:Inconnue@12"))
        assertNull(all.programme("n'importe quoi"))
    }

    @Test
    fun `autres diffusions du même titre`() {
        val p = all.channel("fr:TF1.fr")!!.airing(at("22:00"))!!
        assertEquals(listOf("M6"), all.otherAirings(p, at("12:00")).map { it.channel.name })
    }

    @Test
    fun `recherche sans accents, par titre, par acteur et par chaîne`() {
        val byTitle = all.search("eternels", at("12:00"))
        assertEquals(listOf("Les Éternels"), byTitle.hits.map { it.programme.title })
        assertEquals(2, byTitle.hits[0].airingCount)
        assertEquals("TF1", byTitle.hits[0].programme.channel.name)
        assertEquals("Les Éternels", all.search("Gemma Chan", at("12:00")).hits.single().programme.title)
        assertEquals("Canal+", all.search("canal", at("12:00")).channels[0].name)
        assertTrue(all.search("x", at("12:00")).isEmpty)
        assertTrue("les programmes passés sont ignorés", all.search("journal", at("22:00")).hits.isEmpty())
    }

    @Test
    fun `filtres`() {
        fun names(filter: ChannelFilter, favourites: List<String> = emptyList(), hidden: Set<String> = emptySet()) = filter.apply(all.channels, favourites, hidden).map { it.name }
        assertTrue("les chaînes pour adultes sont masquées", "Dorcel TV" !in names(ChannelFilter()))
        assertTrue("Dorcel TV" in names(ChannelFilter(showAdult = true)))
        assertEquals(listOf("La 1", "M+ Estrenos"), names(ChannelFilter(country = Country.SPAIN)))
        assertEquals(listOf("TF1", "M6"), names(ChannelFilter(theme = Theme.TNT)))
        assertEquals(listOf("M6"), names(ChannelFilter(theme = Theme.TNT), hidden = setOf("fr:TF1.fr")))
        assertEquals("dans l'ordre choisi", listOf("Canal+", "TF1"), names(ChannelFilter(favouritesOnly = true), listOf("fr:CanalPlus.fr", "fr:TF1.fr", "disparue")))
        assertTrue("sans programme, une chaîne n'encombre pas la grille", "France 3 Bretagne" !in names(ChannelFilter()))
        assertNotNull(all.channels.find { it.name == "France 3 Bretagne" })
    }

    @Test
    fun `les raccourcis de l'horloge donnent la même heure que le calendrier`() {
        val start = TvClock.minute(LocalDate.of(2026, 1, 1), LocalTime.MIDNIGHT)
        // Deux ans, donc quatre changements d'heure, parcourus dans un ordre quelconque.
        val minutes = (0 until 2 * 365 * 24 * 4).map { start + it * 15 }.shuffled(java.util.Random(7))
        for (m in minutes) {
            val time = TvClock.time(m)
            assertEquals(time.hour * 60 + time.minute, TvClock.minuteOfDay(m))
            assertEquals(TvClock.eveningDay(m).toEpochDay(), TvClock.eveningNumber(m).toLong())
        }
    }
}
