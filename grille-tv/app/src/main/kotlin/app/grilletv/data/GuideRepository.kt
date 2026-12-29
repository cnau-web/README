package app.grilletv.data

import app.grilletv.core.guide.GuideSnapshot
import app.grilletv.core.net.HttpException
import app.grilletv.core.schedule.Schedule
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.source.GuideSource
import app.grilletv.core.sync.GuideStore
import app.grilletv.core.sync.GuideSync
import app.grilletv.core.sync.SyncOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.UnknownHostException

data class GuideStatus(
    /** Lecture des guides enregistrés, au tout premier instant de l'application. */
    val opening: Boolean = true,
    /** Avancement de chaque téléchargement en cours. */
    val downloads: Map<GuideSource, Float> = emptyMap(),
    val checking: Boolean = false,
    /** Dernière vérification réussie des guides principaux. */
    val checkedAt: Long = 0,
    val problem: String? = null,
    /** Octets d'une mise à jour disponible, laissée de côté en données mobiles. */
    val postponed: Long = 0,
) {
    val progress: Float?
        get() {
            if (downloads.isEmpty()) return null
            val total = downloads.keys.sumOf { it.expectedBytes }.toFloat()
            return downloads.entries.sumOf { (it.value * it.key.expectedBytes).toDouble() }.toFloat() / total
        }
}

/** La programmation affichée par l'application, et sa mise à jour. */
class GuideRepository(
    private val scope: CoroutineScope,
    private val store: GuideStore,
    private val sync: GuideSync,
    private val settings: SettingsStore,
    private val connection: Connection,
    private val clock: () -> Long = TvClock::millis,
) {
    private val _schedule = MutableStateFlow(Schedule.EMPTY)
    val schedule: StateFlow<Schedule> = _schedule.asStateFlow()

    private val _status = MutableStateFlow(GuideStatus())
    val status: StateFlow<GuideStatus> = _status.asStateFlow()

    private val guides = LinkedHashMap<GuideSource, GuideSnapshot>()
    private val lock = Mutex()
    private var running: Job? = null

    private val opened: Job = scope.launch(Dispatchers.IO) {
        val saved = store.openAll(GuideSource.values().toList())
        lock.withLock { guides.putAll(saved) }
        publish()
        _status.update { it.copy(opening = false, checkedAt = lastCheck()) }
    }

    init {
        scope.launch {
            // L'ordre des pays fait partie de la programmation : il faut la reconstruire s'il change.
            settings.state.distinctUntilChangedBy { it.firstCountry }.drop(1).collect { publish() }
        }
    }

    suspend fun awaitOpened() = opened.join()

    private suspend fun publish() = withContext(Dispatchers.Default) {
        lock.withLock { _schedule.value = Schedule.of(LinkedHashMap(guides), settings.value.firstCountry) }
    }

    private fun lastCheck(): Long = MAIN.minOf { store.status(it).checkedAt }

    fun sourceStatus(source: GuideSource) = store.status(source)

    val bytesOnDisk: Long get() = store.bytesOnDisk

    /** Tient les guides à jour tant que l'application est à l'écran. À appeler dans une portée liée à l'affichage. */
    suspend fun keepFresh() {
        opened.join()
        while (scope.isActive) {
            refresh(force = false).join()
            delay(CHECK_EVERY)
        }
    }

    /**
     * Vérifie les guides, et télécharge ceux qui ont changé.
     * @param force demande explicite : toutes les sources, même en données mobiles.
     */
    fun refresh(force: Boolean): Job {
        val current = running
        if (current?.isActive == true && !force) return current
        val job = scope.launch {
            opened.join()
            if (!connection.isOnline) {
                _status.update { it.copy(checking = false, problem = "Hors connexion") }
                return@launch
            }
            _status.update { it.copy(checking = true, problem = null, postponed = 0) }
            val due = GuideSource.values().filter { source ->
                val age = clock() - store.status(source).checkedAt
                force || source !in guides || age >= source.checkEveryMinutes * 60_000L - 30_000L || (source in MAIN && age >= CHECK_EVERY - 30_000L)
            }
            // Les grandes chaînes d'abord : les chaînes en ligne attendront leur tour.
            due.filter { it in MAIN }.map { launch { refresh(it, force) } }.joinAll()
            due.filter { it !in MAIN }.map { launch { refresh(it, force) } }.joinAll()
            _status.update { it.copy(checking = false, checkedAt = lastCheck()) }
        }
        running = job
        return job
    }

    /** Mise à jour des guides principaux par la tâche de fond. Renvoie faux si l'un d'eux a échoué. */
    suspend fun refreshInBackground(): Boolean {
        opened.join()
        return MAIN.map { refresh(it, force = true) }.all { it }
    }

    private suspend fun refresh(source: GuideSource, force: Boolean): Boolean {
        val missing = source !in guides
        val download = force || missing || !connection.isMetered || settings.value.mobileData || clock() - store.status(source).changedAt > TOO_OLD
        val outcome = sync.refresh(source, download) { progress ->
            _status.update { it.copy(downloads = it.downloads + (source to progress)) }
        }
        _status.update { it.copy(downloads = it.downloads - source) }
        when (outcome) {
            is SyncOutcome.Updated -> {
                lock.withLock { guides[source] = outcome.guide }
                publish()
                if (source in MAIN) _status.update { it.copy(postponed = 0) }
            }
            is SyncOutcome.Available -> if (source in MAIN) _status.update { it.copy(postponed = it.postponed + outcome.bytes) }
            is SyncOutcome.Failed -> if (source in MAIN) _status.update { it.copy(problem = explain(outcome.cause)) }
            SyncOutcome.Unchanged -> Unit
        }
        return outcome !is SyncOutcome.Failed
    }

    private fun explain(cause: Throwable): String = when {
        cause is UnknownHostException -> "Hors connexion"
        cause is HttpException -> "La source ne répond pas (${cause.code})"
        else -> "Mise à jour interrompue"
    }

    companion object {
        val MAIN = setOf(GuideSource.FRANCE, GuideSource.SPAIN)
        const val CHECK_EVERY = 5 * 60_000L

        /** Au-delà, un guide périmé coûte plus cher que son téléchargement en données mobiles. */
        const val TOO_OLD = 36 * 3_600_000L
    }
}
