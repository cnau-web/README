package app.grilletv

import app.grilletv.core.net.Http
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.source.GuideSource
import app.grilletv.data.AppGraph
import coil3.EventListener
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.crossfade
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.ByteString.Companion.encodeUtf8
import okio.ForwardingSource
import okio.buffer
import okio.source
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Application branchée sur un dossier de données déjà téléchargées (-Pguides=/dossier),
 * à une heure choisie. Images et fiches ne viennent du réseau que la première fois.
 */
open class PreparedApp : GrilleApp() {

    /** Vrai si les guides, les affiches et les catalogues sont déjà sur l'appareil. */
    protected open val installed get() = true

    override fun createGraph(): AppGraph {
        TvClock.source = { NOW }
        val prepared = System.getProperty("guides")?.let(::File)
        if (prepared == null) return AppGraph(this)
        if (installed) install(prepared)
        return AppGraph(this, client(prepared))
    }

    private fun install(prepared: File) {
        File(prepared, "guides").copyRecursively(File(filesDir, "guides"), overwrite = true)
        File(prepared, "titres.jsonl").copyTo(File(filesDir, "titres.jsonl"), overwrite = true)
        File(prepared, "catalogue").copyRecursively(File(cacheDir, "catalogue"), overwrite = true)
    }

    override fun scheduleUpdates() = Unit

    /** Images demandées et pas encore affichées. */
    val pendingImages = AtomicInteger()

    @OptIn(DelicateCoilApi::class)
    override fun onCreate() {
        // Le chargeur d'images est partagé par tout le processus : chaque essai repart du sien.
        SingletonImageLoader.reset()
        super.onCreate()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = super.newImageLoader(context).newBuilder()
        // Une photo unique figerait le fondu à son premier instant : l'image serait invisible.
        .crossfade(false)
        .eventListener(object : EventListener() {
            override fun onStart(request: ImageRequest) {
                pendingImages.incrementAndGet()
            }

            override fun onSuccess(request: ImageRequest, result: SuccessResult) {
                pendingImages.decrementAndGet()
            }

            override fun onError(request: ImageRequest, result: ErrorResult) {
                pendingImages.decrementAndGet()
                println("image absente : ${request.data} : ${result.throwable}")
            }

            override fun onCancel(request: ImageRequest) {
                pendingImages.decrementAndGet()
            }
        })
        .build()

    private fun client(prepared: File): OkHttpClient {
        val kept = File(prepared, "reponses").apply { mkdirs() }
        return Http.client().newBuilder()
            .cache(null)
            .addInterceptor { chain ->
                val request = chain.request()
                // Les guides du dossier font foi : on n'en télécharge pas d'autres pendant les captures.
                val isGuide = request.url.host in GUIDES && !request.url.encodedPath.endsWith(".png")
                if (isGuide) guide(request, prepared) else replay(kept, request) { chain.proceed(request) }
            }
            .build()
    }

    protected open fun guide(request: Request, prepared: File): Response = reply(request, 304, "", ByteArray(0))

    /** Chaque réponse est gardée dans un fichier : les captures suivantes, même en parallèle, s'en servent. */
    private fun replay(kept: File, request: Request, fetch: () -> Response): Response {
        val body = Buffer().also { request.body?.writeTo(it) }.readByteString().hex()
        val file = File(kept, (request.method + request.url + body).encodeUtf8().sha1().hex())
        if (file.exists()) return DataInputStream(file.inputStream().buffered()).use { reply(request, 200, it.readUTF(), it.readBytes()) }
        val response = fetch()
        if (response.code != 200) return response
        val type = response.header("Content-Type").orEmpty()
        val bytes = response.body.bytes()
        val fresh = File.createTempFile("nouvelle", null, kept)
        DataOutputStream(fresh.outputStream().buffered()).use {
            it.writeUTF(type)
            it.write(bytes)
        }
        fresh.renameTo(file)
        return reply(request, 200, type, bytes)
    }

    private fun reply(request: Request, code: Int, type: String, bytes: ByteArray): Response = reply(request, code, type, bytes.toResponseBody(type.toMediaTypeOrNull()))

    protected fun reply(request: Request, code: Int, type: String, body: ResponseBody): Response =
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("").header("Content-Type", type).body(body).build()

    companion object {
        private val GUIDES = setOf("raw.githubusercontent.com", "cdn.jsdelivr.net")

        /** Heure de référence, à l'heure de Paris : -Pinstant=2026-12-29T20:47 */
        val NOW: Long = LocalDateTime.parse(System.getProperty("instant") ?: "2026-12-29T20:47").atZone(TvClock.ZONE).toInstant().toEpochMilli()
    }
}

/** Application qui vient d'être installée : ses guides arrivent du réseau, au rythme choisi par l'essai. */
class NewApp : PreparedApp() {

    override val installed get() = false

    /** Ouvrir cette porte laisse finir les téléchargements, arrêtés au tiers. */
    val gate = CountDownLatch(1)

    override fun guide(request: Request, prepared: File): Response {
        val source = GuideSource.values().first { request.url.toString() in it.urls }
        val file = File(prepared, "bruts/${source.id}.xml.gz")
        val whole = file.source()
        val slow = object : ForwardingSource(whole) {
            private var sent = 0L
            override fun read(sink: Buffer, byteCount: Long): Long {
                if (sent > file.length() / 3) gate.await()
                return super.read(sink, byteCount).also { sent += it }
            }
        }
        return reply(request, 200, "application/gzip", slow.buffer().asResponseBody("application/gzip".toMediaTypeOrNull(), file.length()))
    }
}
