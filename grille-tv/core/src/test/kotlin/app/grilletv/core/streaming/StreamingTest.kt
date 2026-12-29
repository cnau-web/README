package app.grilletv.core.streaming

import app.grilletv.core.net.Http
import app.grilletv.core.temporaryDirectory
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.time.LocalDate

class StreamingTest {

    private fun <T> serving(body: String, code: Int = 200, use: suspend (JustWatch, MockWebServer) -> T): T {
        val server = MockWebServer()
        server.start()
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
        return try {
            runBlocking { use(JustWatch(Http.client(), server.url("/graphql").toString()), server) }
        } finally {
            server.close()
        }
    }

    private val details = """{"data":{"node":{"__typename":"Movie","id":"tm1","objectType":"MOVIE",
        "content":{"title":"Los Eternos","originalTitle":"Eternals","originalReleaseYear":2021,"originalReleaseDate":"2021-11-03","runtime":156,
          "shortDescription":"Texto en español","fullPath":"/es/pelicula/eternals","genres":[{"shortName":"act","translation":"Acción"},{"shortName":"scf"}],
          "posterUrl":"/poster/1/s718/a.jpg","backdrops":[{"backdropUrl":"/backdrop/2/{profile}/a.{format}"}],
          "scoring":{"imdbScore":6.3,"imdbVotes":400123.0,"tmdbPopularity":88.1,"tmdbScore":6.9,"tomatoMeter":47,"jwRating":0.61},
          "ageCertification":"12","productionCountries":["US"],
          "clips":[{"provider":"YOUTUBE","externalId":"aaaaaaaaaaa","name":"Tráiler","sourceUrl":"https://www.youtube.com/watch?v=aaaaaaaaaaa"}],
          "credits":[{"role":"ACTOR","name":"Gemma Chan","characterName":"Sersi","portraitUrl":"/portrait/3/s332/gemma"},{"role":"ACTOR","name":"Gemma Chan","characterName":"Doublon"},
                     {"role":"DIRECTOR","name":"Chloé Zhao"},{"role":"SCREENPLAY","name":"Ryan Firpo"},{"role":"MUSIC","name":"Ramin Djawadi"}],
          "upcomingReleases":[{"releaseDate":"2027-01-15","releaseType":"DIGITAL","package":{"clearName":"Disney Plus","shortName":"dnp","icon":"/icon/1/s100/d.png"}}]},
        "french":{"title":"Les Éternels","shortDescription":"Texte en français","genres":[{"shortName":"act"},{"shortName":"scf"}],"clips":[{"provider":"YOUTUBE","externalId":"bbbbbbbbbbb","name":"Bande-annonce VF"}]},
        "englishClips":{"clips":[{"provider":"YOUTUBE","externalId":"aaaaaaaaaaa","name":"Trailer"},{"provider":"YOUTUBE","externalId":"javascript:x"}],"dailymotion":[{"provider":"DAILYMOTION","externalId":"x8"}]},
        "streamingCharts":{"edges":[{"streamingChartInfo":{"rank":4,"trend":"UP","daysInTop10":12}}]},
        "offers":[{"monetizationType":"FLATRATE","standardWebURL":"https://disneyplus.com/x","availableTo":"2027-02-01","package":{"clearName":"Disney Plus","shortName":"dnp","icon":"/icon/1/s100/d.png"}},
                  {"monetizationType":"RENT","package":{"clearName":"Rakuten TV","shortName":"wki"}},{"monetizationType":"INCONNU","package":{"clearName":"X"}}],
        "champInconnu":{"a":1}}}}"""

    @Test
    fun `les plateformes portent le nom de leur marque`() {
        assertEquals("Disney+", Platforms.label("Disney Plus"))
        assertEquals("Netflix", Platforms.label("Netflix Standard with Ads"))
        assertEquals("Movistar Plus+", Platforms.label("Movistar Plus+ Ficción Total "))
        assertEquals("Paramount+ via Amazon", Platforms.label("Paramount+ Amazon Channel"))
        assertEquals("Paramount+ via Apple TV", Platforms.label("Paramount Plus Apple TV channel"))
        assertEquals("Canal VOD", Platforms.label("Canal VOD"))
    }

    @Test
    fun `un revendeur ne compte que s'il est seul à proposer la plateforme`() {
        fun offer(name: String) = Offer(Platforms.label(name), "", OfferKind.SUBSCRIPTION)
        val both = Platforms.tidy(listOf(offer("Paramount Plus"), offer("Paramount+ Amazon Channel"), offer("Paramount Plus Premium")))
        assertEquals(listOf("Paramount+"), both.map { it.platform })
        assertEquals(listOf("Crunchyroll via Amazon"), Platforms.tidy(listOf(offer("Crunchyroll Amazon Channel"))).map { it.platform })
    }

    @Test
    fun `une fiche complète en français, avec acteurs et bandes-annonces`() {
        val t = serving(details) { api, _ -> api.details("tm1", Region.SPAIN) }!!
        assertEquals("Los Eternos", t.name)
        assertEquals("Eternals", t.originalName)
        assertEquals("Texte en français", t.synopsis)
        assertEquals(listOf("Action et aventure", "Science-fiction"), t.genres)
        assertEquals(listOf(Person("Gemma Chan", "Sersi", "https://images.justwatch.com/portrait/3/s332/gemma")), t.cast)
        assertEquals(listOf("Chloé Zhao"), t.directors)
        assertEquals(listOf("Ryan Firpo"), t.writers)
        assertEquals(listOf("États-Unis"), t.countries)
        assertEquals("https://images.justwatch.com/backdrop/2/s1920/a.webp", t.backdrop)
        assertEquals(400_123, t.imdbVotes)
        assertEquals(61, t.scores.justWatch)
        assertEquals(4, t.chartRank)
        assertEquals(listOf("Disney+"), t.streaming.map { it.platform })
        assertEquals("2027-02-01", t.offers[0].until)
        assertEquals("2027-01-15", t.releases.single().date)
        assertEquals("la version française d'abord, sans doublon ni adresse douteuse", listOf("bbbbbbbbbbb", "aaaaaaaaaaa", "x8"), t.trailers.map { it.videoId })
        assertEquals("https://i.ytimg.com/vi/bbbbbbbbbbb/hqdefault.jpg", t.trailers[0].thumbnail)
    }

    @Test
    fun `la recherche envoie le titre, le pays et le type`() {
        val request = serving("""{"data":{"popularTitles":{"edges":[]}}}""") { api, server ->
            assertTrue(api.search("L'été \"éternel\"", Region.FRANCE, setOf(TitleKind.MOVIE)).isEmpty())
            server.takeRequest()
        }
        val body = request.body!!.utf8()
        assertTrue(body.contains(""""searchQuery":"L'été \"éternel\"""""))
        assertTrue(body.contains(""""country":"FR""""))
        assertTrue(body.contains(""""objectTypes":["MOVIE"]"""))
        assertEquals("GrilleTV/1.0 (Android)", request.headers["User-Agent"])
    }

    @Test
    fun `une erreur du service est signalée`() {
        assertThrows(IOException::class.java) { serving("""{"errors":[{"message":"Champ inconnu"}]}""") { api, _ -> api.details("tm1", Region.FRANCE) } }
        assertThrows(IOException::class.java) { serving("", 500) { api, _ -> api.details("tm1", Region.FRANCE) } }
        assertNull(serving("""{"data":{"node":null}}""") { api, _ -> api.details("tm1", Region.FRANCE) })
    }

    private fun movie(name: String, year: Int, minutes: Int = 110, synopsis: String = "", directors: List<String> = emptyList(), original: String = "") =
        Title(name + year, TitleKind.MOVIE, name, original, year, minutes = minutes, synopsis = synopsis, directors = directors)

    @Test
    fun `reconnaît un film malgré la ponctuation et choisit la bonne version`() {
        val dumbo = listOf(movie("Dumbo", 1941, 64), movie("Dumbo", 2019, 112))
        assertEquals(2019, TitleMatcher.best(TitleQuery("Dumbo", Region.FRANCE, true, minutes = 125), dumbo)?.year)
        assertEquals(1941, TitleMatcher.best(TitleQuery("Dumbo", Region.SPAIN, true, year = 1941, minutes = 70), dumbo)?.year)
        assertEquals(
            "Mission : Impossible - Protocole fantôme",
            TitleMatcher.best(
                TitleQuery("Mission impossible : protocole fantôme", Region.FRANCE, true, minutes = 140),
                listOf(movie("Mission : Impossible", 1996), movie("Mission : Impossible - Protocole fantôme", 2011, 133)),
            )?.name,
        )
    }

    @Test
    fun `reconnaît les titres doubles, abrégés et chiffrés`() {
        fun show(name: String, original: String = "") = Title(name, TitleKind.SHOW, name, original, 2010)
        assertEquals("Familia de policías", TitleMatcher.best(TitleQuery("Blue Bloods (Familia de policías)", Region.SPAIN, false), listOf(show("Familia de policías", "Blue Bloods")))?.name)
        assertEquals("Blue Bloods", TitleQuery("Blue Bloods (Familia de policías)", Region.SPAIN, false).text)
        val ncis = listOf(show("NCIS : Enquêtes spéciales"), show("NCIS : Los Angeles"), show("NCIS : Hawaï"))
        assertEquals("NCIS : Enquêtes spéciales", TitleMatcher.best(TitleQuery("NCIS", Region.FRANCE, false), ncis)?.name)
        assertEquals("NCIS : Los Angeles", TitleMatcher.best(TitleQuery("NCIS : Los Angeles", Region.FRANCE, false), ncis)?.name)
        assertEquals("HPI : Haut Potentiel Intellectuel", TitleMatcher.best(TitleQuery("HPI", Region.FRANCE, false), listOf(show("HPI : Haut Potentiel Intellectuel")))?.name)
        assertEquals("Quatre mariages et un enterrement", TitleMatcher.best(TitleQuery("4 mariages et un enterrement", Region.FRANCE, true), listOf(movie("Quatre mariages et un enterrement", 1994)))?.name)
        assertNull("un film n'est pas reconnu à son seul début", TitleMatcher.best(TitleQuery("Mission", Region.FRANCE, true), listOf(movie("Mission : Impossible", 1996))))
        val documentary = TitleQuery("Las Vegas", Region.FRANCE, true, documentary = true)
        assertNull("un documentaire n'est pas confondu avec un film", TitleMatcher.best(documentary, listOf(movie("Las Vegas", 1998))))
        assertEquals("Las Vegas", TitleMatcher.best(documentary, listOf(movie("Las Vegas", 2020).copy(genres = listOf("Documentaire"))))?.name)
    }

    @Test
    fun `mieux vaut aucun film que le mauvais`() {
        assertNull(TitleMatcher.best(TitleQuery("Le jour J", Region.FRANCE, true), listOf(movie("Le jour où tout bascula", 2010))))
        assertNull(TitleMatcher.best(TitleQuery("Dumbo", Region.SPAIN, true, year = 1941), listOf(movie("Dumbo", 2019))))
        assertNull(TitleMatcher.best(TitleQuery("Dexter", Region.FRANCE, false), listOf(movie("Dexter", 2010))))
        val remakes = listOf(movie("Menteur", 2004, 94, directors = listOf("Autre")), movie("Menteur", 2025, 101, directors = listOf("Olivier Baroux")))
        assertEquals(2025, TitleMatcher.best(TitleQuery("Menteur", Region.FRANCE, true, directors = "Olivier Baroux"), remakes)?.year)
        val twins = listOf(movie("Michael", 1996, 105, "Deux journalistes enquêtent sur un archange installé dans un motel."), movie("Michael", 2026, 127, "La vie du chanteur Michael Jackson, prodige des Jackson Five."))
        assertEquals(2026, TitleMatcher.best(TitleQuery("Michael", Region.FRANCE, true, minutes = 129, description = "Leader des Jackson Five, le jeune chanteur rêve d'une carrière solo."), twins)?.year)
    }

    @Test
    fun `les titres reconnus survivent à un redémarrage`() {
        val file = File(temporaryDirectory(), "titres.jsonl")
        var now = 1_000_000_000_000L
        val store = MatchStore(file) { now }
        store.load()
        store.put("a", movie("A", 2020))
        store.put("b", null)
        store.put("a", movie("A corrigé", 2021))
        file.appendText("{\"key\":\"coupé")
        val again = MatchStore(file) { now }
        again.load()
        assertEquals("A corrigé", again.get("a")?.title?.name)
        assertNotNull(again.get("b"))
        assertNull(again.get("b")?.title)
        assertFalse(again.isStale("b"))
        now += 5 * 86_400_000L
        assertTrue("un titre introuvable est recherché de nouveau", again.isStale("b"))
        assertFalse(again.isStale("a"))
        assertTrue(again.isStale("jamais vu"))
    }

    @Test
    fun `annonces de TVmaze`() {
        fun episode(show: Int, name: String, date: String, number: Int, channel: String, type: String = "Scripted") =
            """{"id":$show$number,"season":2,"number":$number,"airdate":"$date","_embedded":{"show":{"id":$show,"name":"$name","type":"$type","genres":["Drama"],$channel,"rating":{"average":null},"weight":90,"image":null,"externals":{"imdb":"tt1"}}}}"""
        val fr = """"network":{"name":"TF1","country":{"code":"FR"}},"webChannel":null"""
        val us = """"network":{"name":"NBC","country":{"code":"US"}},"webChannel":null"""
        val netflix = """"network":null,"webChannel":{"name":"Netflix","country":null}"""
        val body = "[" + listOf(
            episode(1, "Série TF1", "2027-01-20", 1, fr), episode(1, "Série TF1", "2027-01-27", 2, fr), episode(2, "Américaine", "2027-01-20", 1, us),
            episode(3, "Mondiale", "2027-01-08", 1, netflix), episode(4, "Trop tard", "2028-01-01", 1, netflix), episode(5, "Plateau", "2027-01-08", 1, fr, "Talk Show"),
        ).joinToString(",") + "]"
        val list = TvMaze(Http.client()).read(body.byteInputStream(), LocalDate.of(2026, 12, 29), LocalDate.of(2027, 3, 1))
        assertEquals(listOf("Mondiale", "Série TF1"), list.map { it.name })
        assertTrue(list[0].online)
        assertEquals("FR", list[1].country)
    }

    @Test
    fun `sélection du menu streaming`() {
        val today = LocalDate.of(2026, 12, 29)
        fun t(id: String, kind: TitleKind, year: Int, rank: Int, popularity: Float, platform: String, since: String = "", until: String = "", show: String = "", season: Int = 0) = Title(
            id, kind, id, year = year, poster = "p", backdrops = listOf("b"), synopsis = "Résumé", chartRank = rank, showId = show, seasonNumber = season,
            scores = Scores(imdb = 7.8f, imdbVotes = 20_000, popularity = popularity), offers = listOf(Offer(platform, "x", OfferKind.SUBSCRIPTION, since = since, until = until)),
        )
        val all = listOf(
            t("ancien", TitleKind.MOVIE, 2001, 9, 10f, "Netflix"),
            t("film", TitleKind.MOVIE, 2026, 2, 90f, "Netflix", since = "2026-12-20"),
            t("série", TitleKind.SHOW, 2020, 1, 80f, "Disney Plus"),
            t("série-s3", TitleKind.SEASON, 2026, 0, 0f, "Disney Plus", since = "2026-12-25", show = "série", season = 3),
            t("bientôt retiré", TitleKind.MOVIE, 2026, 0, 3f, "Netflix", until = "2027-01-05"),
        )
        val s = StreamingPicks.select(all, emptyList(), today)
        assertEquals(listOf("film", "ancien"), s.topFilms.map { it.id })
        assertEquals(listOf("série-s3"), s.topSeries.map { it.id })
        assertEquals(listOf("série-s3", "film"), s.arrivals.map { it.id })
        assertEquals(listOf("bientôt retiré"), s.leaving.map { it.id })
        assertTrue("un film ancien n'est pas une nouveauté", s.films.none { it.id == "ancien" })
        val netflix = Platforms.ALL.first { it.label == "Netflix" }
        assertTrue(StreamingPicks.select(all, emptyList(), today, netflix).series.isEmpty())
        assertTrue(StreamingPicks.select(all, emptyList(), today, kind = TitleKind.SHOW).films.isEmpty())
    }

    @Test
    fun `une ancienne saison remise en ligne ne passe pas pour une nouveauté`() {
        val today = LocalDate.of(2026, 12, 29)
        val offer = listOf(Offer("Prime Video", "prv", OfferKind.SUBSCRIPTION, since = "2026-12-28"))
        val show = Title("s", TitleKind.SHOW, "Longue série", year = 2003, poster = "p", offers = offer, seasons = listOf(Season(24, "2027-02-01"), Season(23, "2026-10-14"), Season(22, "2025-10-01")))
        val old = Title("s8", TitleKind.SEASON, "Longue série", year = 2010, releaseDate = "2010-09-21", showId = "s", seasonNumber = 8, poster = "p", offers = offer)
        assertEquals(listOf("s"), StreamingPicks.unique(listOf(old, show), today).map { it.id })
        assertTrue("la série est récente par sa dernière saison parue", StreamingPicks.isNew(show, today))
        assertFalse(StreamingPicks.isNew(old, today))
        assertTrue(StreamingPicks.select(listOf(old), emptyList(), today).arrivals.isEmpty())
        val last = Title("s23", TitleKind.SEASON, "Longue série", year = 2026, showId = "s", seasonNumber = 23, poster = "p", offers = offer)
        assertEquals(listOf("s23"), StreamingPicks.unique(listOf(show, last), today).map { it.id })
    }

    @Test
    fun `les sorties à venir sont datées et classées`() {
        val body = """{"data":{"newTitles":{"pageInfo":{"hasNextPage":false,"endCursor":"x"},"edges":[
          {"node":{"id":"tss1","objectType":"SHOW_SEASON","content":{"title":"Saison 2","seasonNumber":2,"posterUrl":"/poster/1/s718/a.jpg","shortDescription":"Résumé de la saison.",
            "upcomingReleases":[{"releaseDate":"2027-01-07","releaseType":"DIGITAL","label":"DATE","package":{"clearName":"HBO Max","shortName":"mxx"}},{"releaseDate":"2027-01-07","releaseType":"DIGITAL","label":"DATE","package":{"clearName":"HBO Max  Amazon Channel"}}]},
            "show":{"id":"ts1","content":{"title":" The Pitt ","scoring":{"imdbScore":8.9,"imdbVotes":184253,"tmdbPopularity":63.8}}}}},
          {"node":{"id":"tm2","objectType":"MOVIE","content":{"title":"Voltron","posterUrl":"/poster/2/s718/a.jpg","shortDescription":"Des lions géants.","scoring":{"tmdbPopularity":22.0},
            "upcomingReleases":[{"releaseDate":"2027-01-01","releaseType":"DIGITAL","label":"YEAR","package":{"clearName":"Amazon Prime Video","shortName":"prv"}}]}}},
          {"node":{"id":"tm3","objectType":"MOVIE","content":{"title":"Déjà sorti","posterUrl":"/poster/3/s718/a.jpg","upcomingReleases":[{"releaseDate":"2026-12-01","label":"DATE","package":{"clearName":"Netflix"}}]}}}]}}}"""
        val today = LocalDate.of(2026, 12, 29)
        val titles = serving(body) { api, _ -> api.upcoming(Region.FRANCE, listOf("nfx", "mxx"), today) }
        assertEquals("The Pitt", titles[0].name)
        assertEquals(listOf("HBO Max"), titles[0].releases.map { it.platform })
        val s = StreamingPicks.select(emptyList(), titles, today)
        assertEquals(listOf("The Pitt"), s.coming.map { it.name })
        assertEquals(listOf("Voltron"), s.announced.map { it.name })
        assertEquals("En 2027", s.announced[0].releases[0].period)
        assertTrue(StreamingPicks.select(emptyList(), titles, today, Platforms.ALL.first { it.label == "Netflix" }).coming.isEmpty())
    }

    @Test
    fun `un résumé non traduit est reconnu`() {
        assertTrue(TitleReader.isEnglish("A year after moving to Paris for her dream job, Emily arrives at a career and romantic crossroads."))
        assertFalse(TitleReader.isEnglish("Un an après son arrivée à Paris, Emily est à la croisée des chemins dans sa carrière et dans sa vie."))
        assertFalse(TitleReader.isEnglish("Tras una tragedia familiar, el agente especial Tom Brandis vuelve al campo y lidera un nuevo equipo."))
    }
}
