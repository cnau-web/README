package app.grilletv.core.sync

import app.grilletv.core.catalogue.ChannelCatalogue
import app.grilletv.core.guide.GuideBuilder
import app.grilletv.core.guide.GuideSnapshot
import app.grilletv.core.net.HttpException
import app.grilletv.core.net.await
import app.grilletv.core.source.GuideSource
import app.grilletv.core.xmltv.XmltvReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.BufferedInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream
import kotlin.coroutines.coroutineContext

sealed class SyncOutcome {
    /** Le guide n'a pas changé depuis la dernière fois. */
    object Unchanged : SyncOutcome()

    /** Une version plus récente existe, mais elle n'a pas été téléchargée ([GuideSync.refresh] sans `download`). */
    class Available(val bytes: Long) : SyncOutcome()

    class Updated(val guide: GuideSnapshot, val bytes: Long) : SyncOutcome()

    class Failed(val cause: Throwable) : SyncOutcome()
}

/**
 * Tient les guides à jour. Chaque vérification est une requête conditionnelle de quelques octets ;
 * le guide n'est téléchargé que s'il a réellement changé, puis remplacé d'un seul coup.
 */
class GuideSync(
    private val client: OkHttpClient,
    private val store: GuideStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val urls: (GuideSource) -> List<String> = { it.urls },
) {
    private val locks = GuideSource.values().associateWith { Mutex() }

    /**
     * @param download faux pour seulement savoir si une nouvelle version existe (données mobiles).
     * @param onProgress avancement du téléchargement, entre 0 et 1.
     */
    suspend fun refresh(source: GuideSource, download: Boolean = true, onProgress: (Float) -> Unit = {}): SyncOutcome =
        locks.getValue(source).withLock {
            withContext(Dispatchers.IO) {
                var failure: Throwable = IOException("Aucune adresse pour ${source.title}")
                for (url in urls(source)) {
                    try {
                        return@withContext fetch(source, url, download, onProgress)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        coroutineContext.ensureActive()
                        failure = e
                    }
                }
                SyncOutcome.Failed(failure)
            }
        }

    private suspend fun fetch(source: GuideSource, url: String, download: Boolean, onProgress: (Float) -> Unit): SyncOutcome {
        val status = store.status(source)
        val current = status.url == url && status.etag.isNotEmpty() && status.format == FORMAT && store.file(source).exists()
        val request = Request.Builder().url(url)
        if (current) request.header("If-None-Match", status.etag)
        // Sans cela, OkHttp demanderait une seconde compression et masquerait la taille réelle.
        request.header("Accept-Encoding", "identity")

        client.newCall(request.build()).await().use { response ->
            if (response.code == 304) {
                store.save(source, status.copy(checkedAt = clock()))
                return SyncOutcome.Unchanged
            }
            if (!response.isSuccessful) throw HttpException(response.code, url)
            val etag = response.header("ETag").orEmpty()
            if (current && etag.isNotEmpty() && etag == status.etag) {
                store.save(source, status.copy(checkedAt = clock()))
                return SyncOutcome.Unchanged
            }
            if (!download) return SyncOutcome.Available(response.body.contentLength().coerceAtLeast(0))
            return install(source, url, etag, response, onProgress)
        }
    }

    private suspend fun install(source: GuideSource, url: String, etag: String, response: Response, onProgress: (Float) -> Unit): SyncOutcome {
        val now = clock()
        val nowMinute = (now / 60_000L).toInt()
        val expected = response.body.contentLength().takeIf { it > 0 } ?: source.expectedBytes
        val context = coroutineContext
        val counting = CountingStream(response.body.byteStream()) { count ->
            context.ensureActive()
            onProgress((count.toFloat() / expected).coerceIn(0f, 1f))
        }
        val builder = GuideBuilder(
            dialect = source.dialect(),
            keepAfter = nowMinute - KEEP_PAST_MINUTES,
            fallbackGenre = { id, name -> ChannelCatalogue.defaultGenre(source.identify(id, name, "")) },
            accept = source::accepts,
        )
        // La fin du fichier compressé contient une somme de contrôle : un téléchargement tronqué échoue ici.
        XmltvReader(plain(counting)).read(builder)
        if (builder.programmeCount == 0) throw IOException("Le guide reçu est vide")

        val target = store.file(source)
        builder.write(target, now)
        val guide = GuideSnapshot.open(target)
        store.save(source, SourceStatus(url, etag, now, now, counting.count, FORMAT))
        return SyncOutcome.Updated(guide, counting.count)
    }

    /** Certains miroirs livrent le fichier déjà décompressé : on se fie aux premiers octets, pas à l'extension. */
    private fun plain(stream: InputStream): InputStream {
        val buffered = BufferedInputStream(stream, 1 shl 16)
        buffered.mark(2)
        val a = buffered.read()
        val b = buffered.read()
        buffered.reset()
        return if (a == 0x1f && b == 0x8b) GZIPInputStream(buffered, 1 shl 16) else buffered
    }

    private class CountingStream(stream: InputStream, private val onCount: (Long) -> Unit) : FilterInputStream(stream) {
        var count = 0L
            private set
        private var reported = 0L

        override fun read(): Int {
            val v = super.read()
            if (v >= 0) add(1)
            return v
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) add(n)
            return n
        }

        private fun add(n: Int) {
            count += n
            if (count - reported >= 1 shl 17) {
                reported = count
                onCount(count)
            }
        }
    }

    companion object {
        /** On garde la journée écoulée, pour retrouver ce qui passait hier soir. */
        const val KEEP_PAST_MINUTES = 24 * 60

        /** À augmenter quand les règles de lecture changent : les guides enregistrés sont alors relus. */
        const val FORMAT = 1
    }
}
