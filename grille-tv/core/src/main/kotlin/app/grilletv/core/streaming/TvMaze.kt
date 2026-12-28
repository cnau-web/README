package app.grilletv.core.streaming

import app.grilletv.core.guide.Folding
import app.grilletv.core.net.HttpException
import app.grilletv.core.net.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.json.decodeToSequence
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.InputStream
import java.time.LocalDate

/** Première d'une série ou d'une saison annoncée pour les semaines à venir. */
@Serializable
data class Announcement(
    val showId: Long,
    val date: String,
    val name: String,
    val season: Int,
    /** Chaîne ou plateforme, telle que l'écrit TVmaze. */
    val channel: String,
    /** "FR", "ES", ou vide pour une plateforme mondiale. */
    val country: String,
    val online: Boolean,
    val image: String = "",
    val genres: List<String> = emptyList(),
    val rating: Float = 0f,
    /** Notoriété selon TVmaze, de 0 à 100. */
    val weight: Int = 0,
    val imdbId: String = "",
) {
    val isNewSeries: Boolean get() = season <= 1
    val day: LocalDate get() = LocalDate.parse(date)
}

/**
 * Calendrier mondial des séries de TVmaze (données sous licence CC BY-SA).
 * Il annonce les premières bien au-delà des quelques jours couverts par les guides télé.
 */
class TvMaze(
    private val client: OkHttpClient,
    private val endpoint: String = "https://api.tvmaze.com",
) {
    suspend fun premieres(from: LocalDate, until: LocalDate): List<Announcement> = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url("$endpoint/schedule/full").build()).await().use { response ->
            if (!response.isSuccessful) throw HttpException(response.code, "api.tvmaze.com")
            read(response.body.byteStream(), from, until)
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    internal fun read(stream: InputStream, from: LocalDate, until: LocalDate): List<Announcement> {
        val first = from.toString()
        val last = until.toString()
        val out = LinkedHashMap<String, Announcement>()
        for (episode in JustWatch.json.decodeToSequence(stream, Episode.serializer(), DecodeSequenceMode.ARRAY_WRAPPED)) {
            if (episode.number != 1) continue
            val date = episode.airdate ?: continue
            if (date < first || date > last) continue
            val show = episode.embedded?.show ?: continue
            if (show.type != "Scripted" && show.type != "Animation" && show.type != "Documentary") continue
            val network = show.network
            val web = show.webChannel
            val online = network == null
            val channel = (network ?: web)?.name ?: continue
            val country = (network ?: web)?.country?.code.orEmpty()
            // Chaînes de France et d'Espagne, et plateformes qui y sont présentes.
            if (country != "FR" && country != "ES" && !(online && Folding.fold(channel) in WORLDWIDE)) continue
            val key = "${show.id}-${episode.season}"
            if (key in out) continue
            out[key] = Announcement(
                showId = show.id,
                date = date,
                name = show.name.orEmpty(),
                season = episode.season ?: 1,
                channel = channel,
                country = country,
                online = online,
                image = (show.image?.original ?: show.image?.medium).orEmpty(),
                genres = show.genres.orEmpty(),
                rating = show.rating?.average ?: 0f,
                weight = show.weight ?: 0,
                imdbId = show.externals?.imdb.orEmpty(),
            )
        }
        return out.values.sortedBy { it.date }
    }

    @Serializable
    private class Episode(val season: Int? = null, val number: Int? = null, val airdate: String? = null, @SerialName("_embedded") val embedded: Embedded? = null)

    @Serializable
    private class Embedded(val show: Show? = null)

    @Serializable
    private class Show(
        val id: Long = 0,
        val name: String? = null,
        val type: String? = null,
        val genres: List<String>? = null,
        val network: Network? = null,
        val webChannel: Network? = null,
        val image: Image? = null,
        val rating: Rating? = null,
        val weight: Int? = null,
        val externals: Externals? = null,
    )

    @Serializable
    private class Network(val name: String? = null, val country: CountryNode? = null)

    @Serializable
    private class CountryNode(val code: String? = null)

    @Serializable
    private class Image(val medium: String? = null, val original: String? = null)

    @Serializable
    private class Rating(val average: Float? = null)

    @Serializable
    private class Externals(val imdb: String? = null)

    private companion object {
        val WORLDWIDE = setOf(
            "netflix", "prime video", "amazon prime video", "disney", "disney plus", "max", "hbo max", "apple tv", "apple tv plus", "paramount", "paramount plus", "crunchyroll", "skyshowtime", "hulu", "star",
        )
    }
}
