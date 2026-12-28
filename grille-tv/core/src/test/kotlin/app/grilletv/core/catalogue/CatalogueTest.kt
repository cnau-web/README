package app.grilletv.core.catalogue

import app.grilletv.core.guide.Genre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueTest {

    @Test
    fun `numérotation de la TNT et de la TDT`() {
        assertEquals(1, ChannelCatalogue.french("TF1.fr", "TF1", "").number)
        assertEquals(25, ChannelCatalogue.french("Cherie25.fr", "Chérie 25", "").number)
        assertEquals(0, ChannelCatalogue.french("ParisPremiere.fr", "", "").number)
        assertEquals(6, ChannelCatalogue.spanish("La Sexta HD", "", "").number)
        assertEquals(0, ChannelCatalogue.spanish("Neox", "", "").number)
    }

    @Test
    fun `chaque ligne du catalogue se lit`() {
        for (table in listOf(FrenchChannels.TABLE, SpanishChannels.TABLE)) {
            val ids = table.lines().map { it.trim() }.filter { it.isNotEmpty() && it[0] != '#' }.map { it.substringBefore('|') }
            assertEquals("identifiants en double", ids.size, ids.toSet().size)
        }
        assertEquals("BFMTV", ChannelCatalogue.french("BFMTV.fr", "", "").name)
        assertEquals(listOf(Theme.TNT, Theme.NEWS), ChannelCatalogue.french("BFMTV.fr", "", "").themes)
    }

    @Test
    fun `une chaîne inconnue reste utilisable`() {
        val c = ChannelCatalogue.french("Nouvelle.Chaine.fr", "NOUVELLE CHAINE HD", "https://exemple.fr/l.png")
        assertEquals("Nouvelle Chaine", c.name)
        assertEquals("https://exemple.fr/l.png", c.logo)
        assertEquals(Theme.INTERNATIONAL, c.themes[0])
        assertEquals(listOf(Theme.MOVISTAR, Theme.SPORT), ChannelCatalogue.spanish("M+ LaLiga 9", "", "").themes)
        assertEquals("Pluto TV", ChannelCatalogue.french("pluto.abc", "Pluto", "").platform)
    }

    @Test
    fun `les reprises ne comptent pas dans les sélections`() {
        assertTrue(ChannelCatalogue.french("France3Bretagne.fr", "", "").echo)
        assertTrue(ChannelCatalogue.french("DisneyChannelPlus1.fr", "", "").echo)
        assertTrue(ChannelCatalogue.spanish("La 1 Cataluña", "", "").echo)
        assertFalse(ChannelCatalogue.french("TF1.fr", "", "").echo)
    }

    @Test
    fun `genre par défaut`() {
        assertEquals(Genre.SPORT, ChannelCatalogue.defaultGenre(ChannelCatalogue.french("Eurosport1.fr", "", "")))
        assertEquals(Genre.OTHER, ChannelCatalogue.defaultGenre(ChannelCatalogue.french("TF1.fr", "", "")))
        assertEquals(Genre.NEWS, ChannelCatalogue.defaultGenre(ChannelCatalogue.french("LCI.fr", "", "")))
    }

    @Test
    fun `les chaînes étrangères du guide espagnol sont écartées`() {
        assertFalse(SpanishChannels.accepts("FR · beIN 1"))
        assertFalse(SpanishChannels.accepts("UK | Sky"))
        assertTrue(SpanishChannels.accepts("La 1 HD"))
    }
}
