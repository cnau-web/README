package app.grilletv.core.sync

import app.grilletv.core.channel
import app.grilletv.core.net.Http
import app.grilletv.core.programme
import app.grilletv.core.source.GuideSource
import app.grilletv.core.temporaryDirectory
import app.grilletv.core.xmltv
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.zip.GZIPOutputStream

class GuideSyncTest {

    private val server = MockWebServer()
    private val directory = temporaryDirectory()
    private val store = GuideStore(directory)
    private var now = Instant.parse("2026-12-29T18:00:00Z").toEpochMilli()
    private lateinit var sync: GuideSync

    @Before
    fun start() {
        server.start()
        sync = GuideSync(Http.client(), store, { now }, { listOf(server.url("/principal").toString(), server.url("/miroir").toString()) })
    }

    @After
    fun stop() = server.close()

    private fun guide(title: String) = xmltv(channel("TF1.fr"), programme("TF1.fr", "20261229211000 +0100", "20261229234500 +0100", "<title>$title</title>"))

    private fun gzip(text: String): ByteArray = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(text.toByteArray()) } }.toByteArray()

    private fun reply(body: ByteArray, etag: String) = MockResponse.Builder().code(200).addHeader("ETag", etag).body(Buffer().write(body)).build()

    private fun refresh(download: Boolean = true) = runBlocking { sync.refresh(GuideSource.FRANCE, download) }

    @Test
    fun `premier téléchargement puis vérification sans changement`() {
        server.enqueue(reply(gzip(guide("Un")), "\"a\""))
        val first = refresh()
        assertTrue(first is SyncOutcome.Updated)
        val saved = store.open(GuideSource.FRANCE)!!
        assertEquals("Un", saved.title(saved.infos[0]))
        assertNull(server.takeRequest().headers["If-None-Match"])

        now += 300_000
        server.enqueue(MockResponse.Builder().code(304).build())
        assertTrue(refresh() is SyncOutcome.Unchanged)
        assertEquals("\"a\"", server.takeRequest().headers["If-None-Match"])
        assertEquals(now, store.status(GuideSource.FRANCE).checkedAt)
        assertEquals(now - 300_000, store.status(GuideSource.FRANCE).changedAt)
    }

    @Test
    fun `une nouvelle version remplace la précédente, encore lisible par l'écran affiché`() {
        server.enqueue(reply(gzip(guide("Un")), "\"a\""))
        server.enqueue(reply(gzip(guide("Deux")), "\"b\""))
        val shown = (refresh() as SyncOutcome.Updated).guide
        val fresh = (refresh() as SyncOutcome.Updated).guide
        assertEquals("Deux", fresh.title(fresh.infos[0]))
        assertEquals("Un", shown.title(shown.infos[0]))
    }

    @Test
    fun `un téléchargement tronqué ne détruit pas le guide`() {
        server.enqueue(reply(gzip(guide("Un")), "\"a\""))
        refresh()
        val body = gzip(guide("Deux"))
        repeat(2) { server.enqueue(reply(body.copyOf(body.size - 6), "\"b\"")) }
        assertTrue(refresh() is SyncOutcome.Failed)
        val saved = store.open(GuideSource.FRANCE)!!
        assertEquals("Un", saved.title(saved.infos[0]))
        assertEquals("\"a\"", store.status(GuideSource.FRANCE).etag)
        assertTrue(directory.listFiles()!!.none { it.name.endsWith(".tmp") })
    }

    @Test
    fun `un guide vide ou une page d'erreur sont refusés`() {
        server.enqueue(reply("<html>Maintenance</html>".toByteArray(), "\"x\""))
        server.enqueue(reply(gzip(xmltv(channel("TF1.fr"))), "\"y\""))
        assertTrue(refresh() is SyncOutcome.Failed)
        assertNull(store.open(GuideSource.FRANCE))
    }

    @Test
    fun `le miroir prend le relais, même s'il livre le fichier décompressé`() {
        server.enqueue(MockResponse.Builder().code(503).build())
        server.enqueue(reply(guide("Miroir").toByteArray(), "\"m\""))
        assertTrue(refresh() is SyncOutcome.Updated)
        assertEquals("/principal", server.takeRequest().target)
        assertEquals("/miroir", server.takeRequest().target)
        assertTrue(store.status(GuideSource.FRANCE).url.endsWith("/miroir"))
    }

    @Test
    fun `en données mobiles on peut seulement signaler la nouveauté`() {
        val body = gzip(guide("Un"))
        server.enqueue(reply(body, "\"a\""))
        val outcome = refresh(download = false)
        assertEquals(body.size.toLong(), (outcome as SyncOutcome.Available).bytes)
        assertNull(store.open(GuideSource.FRANCE))
    }

    @Test
    fun `sans réseau, l'échec est signalé et le guide conservé`() {
        server.enqueue(reply(gzip(guide("Un")), "\"a\""))
        refresh()
        server.close()
        assertTrue(refresh() is SyncOutcome.Failed)
        assertNotNull(store.open(GuideSource.FRANCE))
    }
}
