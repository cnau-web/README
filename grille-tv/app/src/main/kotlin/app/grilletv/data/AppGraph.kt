package app.grilletv.data

import android.content.Context
import app.grilletv.core.net.DiskCache
import app.grilletv.core.net.Http
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.streaming.JustWatch
import app.grilletv.core.streaming.MatchStore
import app.grilletv.core.streaming.StreamingCatalogue
import app.grilletv.core.streaming.TitleLookup
import app.grilletv.core.streaming.TvMaze
import app.grilletv.core.sync.GuideStore
import app.grilletv.core.sync.GuideSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.io.File

/** Assemble les pièces de l'application ; une seule instance par processus. */
class AppGraph(
    context: Context,
    val http: OkHttpClient = Http.client(),
    justWatch: JustWatch = JustWatch(http),
    tvMaze: TvMaze = TvMaze(http),
) {
    private val application = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = SettingsStore(application)
    val connection = Connection(application)

    private val store = GuideStore(File(application.filesDir, "guides"))
    val sync = GuideSync(http, store, clock = TvClock::millis)
    val guides = GuideRepository(scope, store, sync, settings, connection)

    val api = justWatch
    val lookup = TitleLookup(justWatch, MatchStore(File(application.filesDir, "titres.jsonl")))
    val streaming = StreamingCatalogue(justWatch, tvMaze, DiskCache(File(application.cacheDir, "catalogue")))
}
