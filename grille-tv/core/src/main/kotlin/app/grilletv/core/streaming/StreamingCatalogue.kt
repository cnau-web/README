package app.grilletv.core.streaming

import app.grilletv.core.net.DiskCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.IOException
import java.time.LocalDate

/** Tout ce que le menu Streaming affiche pour un pays, tel qu'enregistré sur l'appareil. */
@Serializable
class StreamingLibrary(
    val savedAt: Long,
    val titles: List<Title>,
    /** Prochaines arrivées annoncées par les plateformes. */
    val upcoming: List<Title> = emptyList(),
)

class StreamingCatalogue(
    private val api: JustWatch,
    private val tvMaze: TvMaze,
    private val cache: DiskCache,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = JustWatch.json

    /** Dernier catalogue enregistré, affiché en attendant mieux. */
    fun saved(region: Region): StreamingLibrary? {
        val entry = cache.read(key(region)) ?: return null
        return try {
            json.decodeFromString(StreamingLibrary.serializer(), entry.text)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    fun isStale(region: Region): Boolean = cache.age(key(region)) > FRESH

    /**
     * Interroge chaque plateforme du pays. Une plateforme qui ne répond pas n'empêche pas les autres :
     * l'erreur n'est transmise que si aucune n'a répondu.
     */
    suspend fun refresh(region: Region, today: LocalDate): StreamingLibrary = coroutineScope {
        val codes = codes(region)
        val permits = Semaphore(4)
        var failure: Exception? = null
        suspend fun attempt(block: suspend () -> List<Title>): List<Title> = permits.withPermit {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                failure = e
                emptyList()
            } catch (e: IllegalArgumentException) {
                failure = e
                emptyList()
            }
        }

        val all = codes.values.flatten().distinct()
        val requests = ArrayList<suspend () -> List<Title>>()
        requests.add { api.titles(region, all, ranking = Ranking.POPULAR, first = 80) }
        for (packages in codes.values) {
            requests.add { api.titles(region, packages, minYear = today.year - 1, ranking = Ranking.POPULAR, first = 40) }
            // Sans limite d'année, pour les nouvelles saisons de séries plus anciennes.
            requests.add { api.titles(region, packages, ranking = Ranking.POPULAR, first = 25) }
        }
        for (back in 0L..6L) requests.add { api.added(today.minusDays(back), region, all, first = 80) }
        val upcoming = async { attempt { api.upcoming(region, all, today) } }
        val titles = requests.map { request -> async { attempt(request) } }.awaitAll().flatten()
        if (titles.isEmpty()) throw failure ?: IOException("Aucune plateforme n'a répondu")

        val library = StreamingLibrary(clock(), StreamingPicks.unique(titles.distinctBy { it.id }, today), upcoming.await())
        cache.write(key(region), json.encodeToString(StreamingLibrary.serializer(), library))
        library
    }

    /** Séries annoncées par les chaînes et les plateformes. Le calendrier complet est lourd : une fois par jour suffit. */
    suspend fun announcements(today: LocalDate): List<Announcement> {
        val serializer = ListSerializer(Announcement.serializer())
        val saved = cache.read(ANNOUNCEMENTS)
        if (saved != null && cache.age(ANNOUNCEMENTS) < DAY) return json.decodeFromString(serializer, saved.text)
        return try {
            tvMaze.premieres(today, today.plusDays(120)).also { cache.write(ANNOUNCEMENTS, json.encodeToString(serializer, it)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            saved?.let { json.decodeFromString(serializer, it.text) }.orEmpty()
        } catch (e: IllegalArgumentException) {
            saved?.let { json.decodeFromString(serializer, it.text) }.orEmpty()
        }
    }

    /** Fiche complète d'un titre : distribution, bandes-annonces, dates de sortie. */
    suspend fun details(id: String, region: Region): Title? {
        val key = "fiche|${region.code}|$id"
        val saved = cache.read(key)
        val known = saved?.let {
            try {
                json.decodeFromString(Title.serializer(), it.text)
            } catch (e: IllegalArgumentException) {
                null
            }
        }
        if (known != null && cache.age(key) < DAY) return known
        return try {
            api.details(id, region)?.also { cache.write(key, json.encodeToString(Title.serializer(), it)) } ?: known
        } catch (e: IOException) {
            known ?: throw e
        }
    }

    /** Codes JustWatch de chaque plateforme, lus dans la liste officielle du pays. */
    private suspend fun codes(region: Region): Map<Platform, List<String>> {
        val key = "plateformes|${region.code}"
        val serializer = MapSerializer(String.serializer(), String.serializer())
        val official: Map<String, String> = try {
            val saved = cache.read(key)
            if (saved != null && cache.age(key) < 7 * DAY) {
                json.decodeFromString(serializer, saved.text)
            } else {
                api.packages(region).also { cache.write(key, json.encodeToString(serializer, it)) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            emptyMap()
        } catch (e: IllegalArgumentException) {
            emptyMap()
        }
        return Platforms.of(region).associateWith { platform ->
            official.filterKeys(platform::matches).values.toList().ifEmpty { if (official.isEmpty()) platform.codes else emptyList() }
        }.filterValues { it.isNotEmpty() }
    }

    private fun key(region: Region) = "catalogue|${region.code}|$FORMAT"

    private companion object {
        const val DAY = 86_400_000L
        const val FRESH = 3 * 3_600_000L
        const val FORMAT = 2
        const val ANNOUNCEMENTS = "annonces"
    }
}
