package app.grilletv.core.net

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException

class HttpException(val code: Int, url: String) : IOException("Réponse $code de $url")

/** Attend la réponse sans bloquer de fil d'exécution ; l'annulation interrompt le téléchargement. */
suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation: CancellableContinuation<Response> ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (!continuation.isCancelled) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, unused, _ -> unused.close() }
        }
    })
}

object Http {
    /** Volontairement neutre : aucune donnée sur l'appareil ni sur la personne. */
    const val USER_AGENT = "GrilleTV/1.0 (Android)"

    fun client(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val request = chain.request()
            chain.proceed(if (request.header("User-Agent") == null) request.newBuilder().header("User-Agent", USER_AGENT).build() else request)
        }
        .build()

    val JSON = "application/json".toMediaType()

    suspend fun OkHttpClient.postJson(url: String, body: String): String =
        text(Request.Builder().url(url).post(body.toRequestBody(JSON)).build())

    suspend fun OkHttpClient.getText(url: String): String = text(Request.Builder().url(url).build())

    private suspend fun OkHttpClient.text(request: Request): String = newCall(request).await().use { response ->
        if (!response.isSuccessful) throw HttpException(response.code, request.url.host)
        response.body.string()
    }
}
