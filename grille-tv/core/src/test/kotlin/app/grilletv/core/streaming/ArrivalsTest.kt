package app.grilletv.core.streaming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ArrivalsTest {

    private val today = LocalDate.of(2026, 12, 29)

    private fun season(name: String, number: Int, date: String, platform: String, original: String = "", votes: Int = 50_000) = Title(
        "s-$name", TitleKind.SEASON, name, originalName = original, year = 2027, releaseDate = date, seasonNumber = number, showId = "show-$name", poster = "p", synopsis = "Résumé",
        scores = Scores(imdb = 8f, imdbVotes = votes, popularity = 20f), releases = listOf(Release(date, platform)),
    )

    private fun show(id: Long, name: String, season: Int, date: String, channel: String, weight: Int, online: Boolean = true) =
        Announcement(id, date, name, season, channel, if (online) "" else "FR", online, weight = weight)

    private fun arrivals(titles: List<Title>, shows: List<Announcement>) = Arrivals.of(StreamingLibrary(0, emptyList(), titles), shows, Region.FRANCE, today)

    @Test
    fun `une série connue sous deux titres n'apparaît qu'une fois`() {
        val titles = listOf(
            season("La Défense Lincoln", 5, "2027-02-11", "Netflix", original = "The Lincoln Lawyer"),
            season("Berlin ER", 2, "2027-02-24", "Apple TV+"),
        )
        val shows = listOf(
            show(1, "The Lincoln Lawyer", 5, "2027-02-11", "Netflix", 100),
            show(2, "KRANK Berlin", 2, "2027-02-24", "Apple TV", 96),
            show(3, "Presumed Innocent", 2, "2027-02-19", "Apple TV", 100),
        )
        val out = arrivals(titles, shows)
        assertEquals(setOf("La Défense Lincoln", "Berlin ER", "Presumed Innocent"), out.map { it.title?.name ?: it.announcement!!.name }.toSet())
    }

    @Test
    fun `les chaînes comptent toujours, les plateformes seulement si la série est attendue ici`() {
        val shows = listOf(
            show(1, "Feuilleton de TF1", 1, "2027-01-20", "TF1", 40, online = false),
            show(2, "Série confidentielle", 1, "2027-01-20", "Netflix", 30),
            show(3, "Absente de France", 1, "2027-01-20", "SkyShowtime", 99),
            show(4, "Déjà commencée", 1, "2026-12-20", "Netflix", 99),
            show(5, "Trop lointaine", 1, "2027-11-20", "Netflix", 99),
        )
        assertEquals(listOf("Feuilleton de TF1"), arrivals(emptyList(), shows).map { it.announcement!!.name })
    }

    @Test
    fun `les plus attendues d'abord, quel que soit leur jour`() {
        val titles = listOf(season("Discrète", 2, "2027-01-02", "Netflix", votes = 900), season("Très suivie", 3, "2027-01-28", "Netflix", votes = 400_000))
        assertEquals(listOf("Très suivie", "Discrète"), arrivals(titles, emptyList()).map { it.title!!.name })
        val fresh = Title("n", TitleKind.SEASON, "Inédite", year = 2027, releaseDate = "2027-01-22", seasonNumber = 1, showId = "n", poster = "p", synopsis = "Résumé", scores = Scores(popularity = 8f), releases = listOf(Release("2027-01-22", "Apple TV+")))
        val veteran = season("Plateau hebdomadaire", 25, "2027-01-15", "HBO Max")
        assertTrue("une création passe avant la vingt-cinquième saison d'une émission", StreamingPicks.anticipation(fresh, today) > StreamingPicks.anticipation(veteran, today))
    }
}
