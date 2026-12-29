package app.grilletv.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.grilletv.GrilleApp
import app.grilletv.core.catalogue.Country
import app.grilletv.core.catalogue.Theme
import app.grilletv.core.guide.Folding
import app.grilletv.core.net.HttpException
import app.grilletv.core.picks.Evening
import app.grilletv.core.picks.Picks
import app.grilletv.core.picks.Upcoming
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.ChannelFilter
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.Schedule
import app.grilletv.core.schedule.SearchResult
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.streaming.Announcement
import app.grilletv.core.streaming.Platform
import app.grilletv.core.streaming.Region
import app.grilletv.core.streaming.StreamingLibrary
import app.grilletv.core.streaming.Title
import app.grilletv.core.streaming.TitleKind
import app.grilletv.data.Settings
import app.grilletv.ui.guide.Moment
import app.grilletv.ui.guide.TimelineState
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Chaînes affichées par le guide, avec de quoi savoir pourquoi la liste serait vide. */
class GuideContent(val schedule: Schedule, val channels: List<Channel>, val filter: ChannelFilter)

data class StreamingState(
    val library: StreamingLibrary? = null,
    val region: Region = Region.FRANCE,
    val loading: Boolean = false,
    val problem: String? = null,
)

data class SearchState(
    val query: String = "",
    val result: SearchResult = SearchResult(emptyList(), emptyList()),
    val titles: List<Title> = emptyList(),
    val searching: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    val graph = (application as GrilleApp).graph
    val schedule = graph.guides.schedule
    val status = graph.guides.status
    val settings = graph.settings.state

    /** Minute courante ; toute l'interface s'y réfère. */
    private val _now = MutableStateFlow(TvClock.now())
    val now: StateFlow<Int> = _now.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) { graph.lookup.load() }
        viewModelScope.launch {
            graph.settings.state.distinctUntilChangedBy { it.backgroundUpdates }.collect { getApplication<GrilleApp>().scheduleUpdates() }
        }
        viewModelScope.launch {
            while (true) {
                delay(60_000L - TvClock.millis() % 60_000L + 20)
                _now.value = TvClock.now()
            }
        }
    }

    /** Position dans le temps de la grille, conservée d'un onglet et d'un affichage à l'autre. */
    val timeline = TvClock.now().let { now -> TimelineState(origin = now - now.mod(60) - 6 * 60, end = now + 8 * 24 * 60, start = now) }

    private val _moment = MutableStateFlow<Moment>(Moment.Now)

    /** Instant montré par la liste et la mosaïque. */
    val moment: StateFlow<Moment> = _moment.asStateFlow()
    fun showMoment(moment: Moment) {
        _moment.value = moment
    }

    private var hiddenAt = 0L

    /** À appeler tant que l'application est visible. */
    suspend fun whileVisible() {
        _now.value = TvClock.now()
        // De retour après une longue absence, on veut savoir ce qui passe maintenant.
        if (hiddenAt > 0 && TvClock.millis() - hiddenAt > AWAY) {
            timeline.snapTo(_now.value)
            _moment.value = Moment.Now
            _eveningOffset.value = 0
        }
        try {
            graph.guides.keepFresh()
        } finally {
            hiddenAt = TvClock.millis()
        }
    }

    // ——— Guide

    val guide: StateFlow<GuideContent?> = combine(schedule, settings) { schedule, s ->
        val filter = ChannelFilter(s.country, s.theme, s.favouritesOnly, s.showAdult, s.showEmpty)
        GuideContent(schedule, filter.apply(schedule.channels, s.favourites, s.hidden), filter)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setCountry(country: Country?) = graph.settings.update { it.copy(country = country) }

    fun change(change: (Settings) -> Settings) = graph.settings.update(change)

    fun refreshGuides(): Job = graph.guides.refresh(force = true)

    // ——— Ce soir et À venir

    private val today: Flow<LocalDate> = now.map { TvClock.eveningDay(it) }.distinctUntilChanged()

    private val _eveningOffset = MutableStateFlow(0)

    /** Soirée affichée, en jours à partir d'aujourd'hui. */
    val eveningOffset: StateFlow<Int> = _eveningOffset.asStateFlow()
    fun showEvening(offset: Int) {
        _eveningOffset.value = offset
    }

    private val _upcomingEvenings = MutableStateFlow(false)
    val upcomingEvenings: StateFlow<Boolean> = _upcomingEvenings.asStateFlow()
    fun showUpcomingEvenings(only: Boolean) {
        _upcomingEvenings.value = only
    }

    private val country = settings.map { it.country }.distinctUntilChanged()

    /**
     * Une sélection, reprise à mesure que des affiches sont reconnues. Un calcul commencé va toujours à son terme,
     * sans quoi les premières réponses du réseau le relanceraient sans cesse ; les suivants lui laissent du répit.
     */
    private fun <T> refined(select: () -> T): Flow<T> = flow {
        graph.lookup.revision.collect {
            val started = SystemClock.elapsedRealtime()
            emit(select())
            delay(((SystemClock.elapsedRealtime() - started) * 3).coerceAtLeast(700))
        }
    }

    @Volatile
    private var lastPicks: Picks? = null

    /** Toutes les sélections d'un même guide partagent ce qu'elles y ont déjà lu. */
    private fun picks(schedule: Schedule): Picks {
        val year = TvClock.today(Format.zone).year
        return lastPicks?.takeIf { it.schedule === schedule && it.currentYear == year } ?: Picks(schedule, year) { graph.lookup.known(it) }.also { lastPicks = it }
    }

    val evening: StateFlow<Evening?> = combine(schedule, today, _eveningOffset, country) { schedule, today, offset, country ->
        Request(schedule, today.plusDays(offset.toLong()), country, true)
    }.flatMapLatest { r -> if (r.schedule.isEmpty) flowOf(null) else refined { picks(r.schedule).evening(r.day, r.country) } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val upcoming: StateFlow<Upcoming?> = combine(schedule, today, _upcomingEvenings, country) { schedule, today, evenings, country ->
        Request(schedule, today, country, evenings)
    }.flatMapLatest { r -> if (r.schedule.isEmpty) flowOf(null) else refined { picks(r.schedule).upcoming(TvClock.minute(r.day.plusDays(1), LocalTime.of(6, 0)), r.country, r.evenings) } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private class Request(val schedule: Schedule, val day: LocalDate, val country: Country?, val evenings: Boolean)

    init {
        // Complète les programmes mis en avant : la soirée affichée d'abord, puis les jours suivants.
        viewModelScope.launch(Dispatchers.Default) {
            combine(schedule, today, _eveningOffset, country) { schedule, today, offset, country -> Request(schedule, today.plusDays(offset.toLong()), country, false) }
                .debounce(400)
                .collectLatestSafely { r ->
                    if (r.schedule.isEmpty || !graph.connection.isOnline) return@collectLatestSafely
                    val picks = picks(r.schedule).unadvised
                    val tonight = picks.evening(r.day, r.country)
                    graph.lookup.resolve((tonight.headline + tonight.films + tonight.series + tonight.documentaries).map { it.programme })
                    val later = picks.upcoming(TvClock.minute(r.day.plusDays(1), LocalTime.of(6, 0)), r.country)
                    graph.lookup.resolve((later.newSeries + later.films + later.days.flatMap { it.picks }).map { it.programme })
                }
        }
    }

    private suspend fun <T> Flow<T>.collectLatestSafely(action: suspend (T) -> Unit) = mapLatest {
        try {
            action(it)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            // Sans réseau, les programmes gardent leurs images d'origine.
        }
    }.collect { }

    // ——— Streaming

    private val _streaming = MutableStateFlow(StreamingState())
    val streaming: StateFlow<StreamingState> = _streaming.asStateFlow()

    private val _platform = MutableStateFlow<Platform?>(null)
    val platform: StateFlow<Platform?> = _platform.asStateFlow()
    fun choosePlatform(platform: Platform?) {
        _platform.value = platform
    }

    private val _titleKind = MutableStateFlow<TitleKind?>(null)
    val titleKind: StateFlow<TitleKind?> = _titleKind.asStateFlow()
    fun chooseKind(kind: TitleKind?) {
        _titleKind.value = kind
    }

    private var streamingJob: Job? = null

    fun loadStreaming(force: Boolean = false) {
        val region = settings.value.streamingRegion
        val current = _streaming.value
        if (current.loading && current.region == region) return
        streamingJob?.cancel()
        streamingJob = viewModelScope.launch {
            if (current.region != region || current.library == null) {
                _streaming.value = StreamingState(library = null, region = region, loading = true)
                val saved = withContext(Dispatchers.IO) { graph.streaming.saved(region) }
                _streaming.value = StreamingState(library = saved, region = region, loading = true)
            }
            if (!force && _streaming.value.library != null && !withContext(Dispatchers.IO) { graph.streaming.isStale(region) }) {
                _streaming.update { it.copy(loading = false) }
                return@launch
            }
            _streaming.update { it.copy(loading = true, problem = null) }
            val next = try {
                val fresh = withContext(Dispatchers.IO) { graph.streaming.refresh(region, TvClock.today(Format.zone)) }
                StreamingState(fresh, region)
            } catch (e: IOException) {
                _streaming.value.copy(loading = false, problem = explain(e))
            }
            _streaming.value = next
        }
    }

    private val _announcements = MutableStateFlow<List<Announcement>>(emptyList())

    /** Séries annoncées pour les semaines à venir, télévision et plateformes. */
    val announcements: StateFlow<List<Announcement>> = _announcements.asStateFlow()
    private var announcementsJob: Job? = null

    fun loadAnnouncements() {
        if (announcementsJob?.isActive == true || _announcements.value.isNotEmpty()) return
        announcementsJob = viewModelScope.launch {
            _announcements.value = withContext(Dispatchers.IO) { graph.streaming.announcements(TvClock.today(Format.zone)) }
        }
    }

    fun chooseRegion(region: Region) {
        graph.settings.update { it.copy(streamingRegion = region) }
        _platform.value = null
        loadStreaming()
    }

    private fun explain(e: IOException): String = when {
        !graph.connection.isOnline -> "Hors connexion"
        e is HttpException -> "Le service ne répond pas (${e.code})"
        else -> "Le service est momentanément injoignable"
    }

    // ——— Fiches

    fun title(p: Programme): Title? = graph.lookup.known(p)

    suspend fun findTitle(p: Programme): Title? = if (p.isUnnamed) null else withContext(Dispatchers.IO) { graph.lookup.find(p) }

    suspend fun titleDetails(id: String, region: Region): Title? = withContext(Dispatchers.IO) { graph.streaming.details(id, region) }

    /** Retrouve dans la base de titres une série annoncée par le calendrier. */
    suspend fun findAnnounced(a: Announcement, region: Region): Title? = withContext(Dispatchers.IO) {
        val wanted = Folding.fold(a.name)
        val found = graph.api.search(a.name, region, setOf(TitleKind.SHOW), 6)
        val match = found.firstOrNull { Folding.fold(it.name) == wanted || Folding.fold(it.originalName) == wanted } ?: return@withContext null
        graph.streaming.details(match.id, region) ?: match
    }

    suspend fun otherAirings(p: Programme): List<Programme> = withContext(Dispatchers.Default) { schedule.value.otherAirings(p, now.value) }

    /** Diffusions télé d'un titre trouvé sur une plateforme. */
    suspend fun airings(title: Title): List<Programme> = withContext(Dispatchers.Default) {
        val result = schedule.value.search(title.name, now.value, 4)
        val wanted = Folding.fold(title.name)
        result.hits.filter { it.programme.foldedTitle == wanted }.flatMap { it.airings }.sortedBy { it.start }
    }

    // ——— Recherche

    private val query = MutableStateFlow("")
    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    fun search(text: String) {
        if (text == query.value) return
        query.value = text
        _search.update { it.copy(query = text, searching = text.trim().length >= 2) }
    }

    init {
        viewModelScope.launch {
            query.debounce(140).combine(schedule) { text, schedule -> text.trim() to schedule }.mapLatest { (text, schedule) ->
                if (text.length < 2) {
                    _search.update { SearchState(query = it.query) }
                    return@mapLatest
                }
                _search.update { it.copy(searching = true) }
                val adult = settings.value.showAdult
                val result = withContext(Dispatchers.Default) {
                    val found = schedule.search(text, now.value)
                    if (adult) found else SearchResult(found.channels.filter { !it.hasTheme(Theme.ADULT) }, found.hits.filter { !it.programme.channel.hasTheme(Theme.ADULT) })
                }
                val more = text.length >= 3
                _search.update { it.copy(result = result, titles = if (more) it.titles else emptyList(), searching = more) }
                if (!more) return@mapLatest
                delay(450)
                val titles = try {
                    withContext(Dispatchers.IO) { graph.api.search(text, settings.value.streamingRegion, setOf(TitleKind.MOVIE, TitleKind.SHOW), 12) }
                } catch (e: IOException) {
                    emptyList()
                } catch (e: IllegalArgumentException) {
                    emptyList()
                }
                _search.update { it.copy(titles = titles, searching = false) }
            }.collect { }
        }
    }

    private companion object {
        const val AWAY = 25 * 60_000L
    }
}
