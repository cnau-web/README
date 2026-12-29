package app.grilletv.core.streaming

import app.grilletv.core.at
import app.grilletv.core.channel
import app.grilletv.core.french
import app.grilletv.core.net.DiskCache
import app.grilletv.core.net.Http
import app.grilletv.core.programme
import app.grilletv.core.schedule
import app.grilletv.core.temporaryDirectory
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

class LookupTest {

    private val server = MockWebServer()
    private val calls = AtomicInteger()
    private var answer: (String) -> MockResponse = { MockResponse.Builder().code(500).build() }

    @Before
    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                calls.incrementAndGet()
                return answer(request.body?.utf8().orEmpty())
            }
        }
        server.start()
    }

    @After
    fun stop() = server.close()

    private fun json(text: String) = MockResponse.Builder().body(text).build()
    private fun title(id: String, name: String, type: String = "MOVIE", year: Int = 2021) =
        """{"node":{"id":"$id","objectType":"$type","content":{"title":"$name","originalReleaseYear":$year,"runtime":150},"offers":[]}}"""

    private val guide = schedule(
        french(
            channel("TF1.fr"), channel("M6.fr"),
            programme("TF1.fr", "20261229211000 +0100", "20261229234500 +0100", "<title>Les Éternels</title><category>Film</category>"),
            programme("M6.fr", "20261229211000 +0100", "20261229225000 +0100", "<title>Film introuvable</title><category>Film</category>"),
            programme("M6.fr", "20261229190000 +0100", "20261229200000 +0100", "<title>Le journal</title><category>Journal</category>"),
        ),
    )
    private val eternals = guide.channel("fr:TF1.fr")!!.airing(at("22:00"))!!
    private val missing = guide.channel("fr:M6.fr")!!.airing(at("22:00"))!!
    private val news = guide.channel("fr:M6.fr")!!.airing(at("19:30"))!!
    private val file = File(temporaryDirectory(), "titres.jsonl")

    private fun lookup() = TitleLookup(JustWatch(Http.client(), server.url("/").toString()), MatchStore(file)).also { it.load() }

    @Test
    fun `reconnaît les films une seule fois, même absents de la base`() = runBlocking {
        answer = { body -> json("""{"data":{"popularTitles":{"edges":[${if (body.contains("ternels")) title("tm1", "Les Éternels") else ""}]}}}""") }
        val lookup = lookup()
        assertNull(lookup.known(eternals))
        lookup.resolve(listOf(eternals, missing, news, eternals))
        assertEquals("tm1", lookup.known(eternals)?.id)
        assertEquals(2021, lookup.known(eternals)?.year)
        assertNull(lookup.known(missing))
        assertEquals(1, lookup.revision.value)
        assertEquals("le film introuvable est aussi cherché parmi les séries, le journal ne l'est pas", 3, calls.get())

        val restarted = lookup()
        assertEquals("tm1", restarted.known(eternals)?.id)
        restarted.resolve(listOf(eternals, missing))
        assertNull(restarted.find(missing))
        assertEquals(3, calls.get())
    }

    @Test
    fun `n'insiste pas quand le service est en panne`() = runBlocking {
        val lookup = lookup()
        lookup.resolve(listOf(eternals, missing))
        assertNull(lookup.known(eternals))
        assertThrows(IOException::class.java) { runBlocking { lookup.find(eternals) } }
        Unit
    }

    @Test
    fun `une plateforme en panne n'empêche pas les autres`() = runBlocking {
        answer = { body ->
            when {
                body.contains("GetPackages") -> json("""{"data":{"packages":[{"clearName":"Netflix","shortName":"nfx"},{"clearName":"Disney Plus","shortName":"dnp"},{"clearName":"Inconnue","shortName":"zzz"}]}}""")
                body.contains("GetNewTitles") -> json("""{"errors":[{"message":"indisponible"}]}""")
                body.contains(""""packages":["dnp"]""") -> MockResponse.Builder().code(503).build()
                body.contains(""""packages":["nfx"]""") -> json("""{"data":{"popularTitles":{"edges":[${title("tm9", "Exclusivité", year = 2026)}]}}}""")
                body.contains("popularTitles") -> json("""{"data":{"popularTitles":{"edges":[${title("tm1", "Succès")},${title("tm9", "Exclusivité", year = 2026)}]}}}""")
                else -> json("[]")
            }
        }
        val cache = DiskCache(temporaryDirectory())
        val catalogue = StreamingCatalogue(JustWatch(Http.client(), server.url("/").toString()), TvMaze(Http.client(), server.url("").toString().trimEnd('/')), cache)
        assertNull(catalogue.saved(Region.FRANCE))
        assertTrue(catalogue.isStale(Region.FRANCE))
        val library = catalogue.refresh(Region.FRANCE, LocalDate.of(2026, 12, 29))
        assertEquals(listOf("tm1", "tm9"), library.titles.map { it.id })
        assertEquals(library.titles, catalogue.saved(Region.FRANCE)?.titles)
        assertTrue(!catalogue.isStale(Region.FRANCE))
    }

    @Test
    fun `sans aucune réponse, l'erreur remonte et le catalogue enregistré reste`() {
        val catalogue = StreamingCatalogue(JustWatch(Http.client(), server.url("/").toString()), TvMaze(Http.client(), server.url("").toString().trimEnd('/')), DiskCache(temporaryDirectory()))
        assertThrows(IOException::class.java) { runBlocking { catalogue.refresh(Region.SPAIN, LocalDate.of(2026, 12, 29)) } }
        assertNull(catalogue.saved(Region.SPAIN))
    }

    @Test
    fun `le cache oublie les textes les plus anciens`() {
        var now = 1_000_000_000_000L
        val cache = DiskCache(temporaryDirectory(), maxBytes = 1000) { now }
        repeat(20) { k ->
            now += 10_000
            cache.write("clé $k", "x".repeat(100))
        }
        assertTrue(cache.bytesOnDisk <= 1000)
        assertNull(cache.read("clé 0"))
        assertEquals(100, cache.read("clé 19")!!.text.length)
    }

    @Test
    fun `la clé rapide est celle de la recherche complète`() {
        val numbered = "<episode-num system=\"xmltv_ns\">1.4.</episode-num>"
        val bodies = listOf(
            "<title>Les Éternels (Eternals)</title><category>Film</category><date>2021</date>",
            "<title>Œuvre sans année</title><category>Film</category>",
            "<title>Une série</title><category>Série</category>$numbered",
            "<title>Un documentaire</title><category>Documentaire</category><date>2019</date>",
            "<title>Une série documentaire</title><category>Documentaire</category>$numbered",
            "<title>Un dessin animé</title><category>Dessin animé</category>$numbered",
            "<title>Un match</title><category>Football</category>",
        )
        val programmes = bodies.mapIndexed { i, body -> programme("TF1.fr", "2026122${i + 1}120000 +0100", "2026122${i + 1}140000 +0100", body) }
        val channel = schedule(french(channel("TF1.fr"), *programmes.toTypedArray())).channel("fr:TF1.fr")!!
        val keys = (0 until channel.programmeCount).map { TitleQuery.key(channel.programme(it)) }
        assertEquals((0 until channel.programmeCount).map { TitleQuery.of(channel.programme(it))?.key }, keys)
        assertEquals("films, séries et documentaires seulement", bodies.size - 1, keys.filterNotNull().distinct().size)
    }
}
