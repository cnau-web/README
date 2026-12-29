package app.grilletv.core.streaming

import app.grilletv.core.schedule.Programme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Complète les programmes télé avec l'affiche, l'année, la distribution et les notes de la base de titres.
 * Les réponses déjà connues sont immédiates ; les autres arrivent en arrière-plan.
 */
class TitleLookup(
    private val api: JustWatch,
    private val store: MatchStore,
) {
    private val _revision = MutableStateFlow(0)

    /** Change chaque fois que de nouveaux titres ont été reconnus : l'interface sait qu'elle peut se compléter. */
    val revision: StateFlow<Int> = _revision.asStateFlow()

    private val permits = Semaphore(PARALLEL)
    private val pending = ConcurrentHashMap.newKeySet<String>()

    fun load() = store.load()

    private fun query(p: Programme): TitleQuery? = TitleQuery.of(p)

    /** Titre reconnu lors d'une recherche précédente, sans aucune attente. */
    fun known(p: Programme): Title? = if (store.isEmpty) null else TitleQuery.key(p)?.let { store.get(it)?.title }

    /** Cherche un titre précis, pour ouvrir sa fiche. Une erreur de réseau est transmise à l'appelant. */
    suspend fun find(p: Programme): Title? {
        val query = query(p) ?: return null
        if (!store.isStale(query.key)) return store.get(query.key)?.title
        return search(query)
    }

    /**
     * Reconnaît un ensemble de programmes, du plus important au moins important.
     * S'arrête de lui-même si le service ne répond plus.
     */
    suspend fun resolve(programmes: List<Programme>, limit: Int = 200) {
        val queries = programmes.asSequence().mapNotNull(::query).distinctBy { it.key }.filter { store.isStale(it.key) && it.key !in pending }.take(limit).toList()
        if (queries.isEmpty()) return
        val failures = AtomicInteger()
        for (batch in queries.chunked(BATCH)) {
            var found = 0
            coroutineScope {
                batch.map { query ->
                    async {
                        if (failures.get() >= GIVE_UP || !pending.add(query.key)) return@async false
                        try {
                            permits.withPermit { search(query) } != null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: IOException) {
                            failures.incrementAndGet()
                            false
                        } catch (e: IllegalArgumentException) {
                            failures.incrementAndGet()
                            false
                        } finally {
                            pending.remove(query.key)
                        }
                    }
                }.awaitAll().forEach { if (it) found++ }
            }
            if (found > 0) _revision.update { it + 1 }
            if (failures.get() >= GIVE_UP) return
        }
    }

    private suspend fun search(query: TitleQuery): Title? {
        val match = (attempt(query) ?: query.other?.let { attempt(it) })?.let(::light)
        store.put(query.key, match)
        return match
    }

    private suspend fun attempt(query: TitleQuery): Title? = TitleMatcher.best(query, api.search(query.text, query.region, query.kinds, first = 5))

    /** Pour une affiche, inutile de garder toutes les offres de location. */
    private fun light(t: Title): Title = t.copy(offers = t.streaming.take(6), backdrops = t.backdrops.take(2))

    private companion object {
        const val PARALLEL = 4
        const val BATCH = 12
        const val GIVE_UP = 4
    }
}
