package app.grilletv

import android.app.Application
import app.grilletv.data.AppGraph
import app.grilletv.data.RefreshWorker
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

open class GrilleApp : Application(), SingletonImageLoader.Factory {

    lateinit var graph: AppGraph
        protected set

    override fun onCreate() {
        super.onCreate()
        graph = createGraph()
        graph.scope.launch {
            graph.settings.state.distinctUntilChangedBy { it.backgroundUpdates to it.mobileData }.collect { scheduleUpdates() }
        }
    }

    protected open fun createGraph(): AppGraph = AppGraph(this)

    protected open fun scheduleUpdates() = RefreshWorker.schedule(this, graph.settings.value)

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { graph.http })) }
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.25).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("images")).maxSizeBytes(250L * 1024 * 1024).build() }
        .crossfade(220)
        .build()
}
