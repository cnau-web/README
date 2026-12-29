package app.grilletv.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.grilletv.GrilleApp
import java.util.concurrent.TimeUnit

/** Prépare les guides quand l'application est fermée, pour qu'elle s'ouvre toujours à jour. */
class RefreshWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val graph = (applicationContext as GrilleApp).graph
        // On passe par le dépôt, et non par le fichier : si l'application est encore en mémoire, elle est à jour aussi.
        return if (graph.guides.refreshInBackground() || runAttemptCount >= 3) Result.success() else Result.retry()
    }

    companion object {
        private const val NAME = "guides"

        /** En arrière-plan, uniquement en Wi-Fi : une mise à jour complète pèse près de 20 Mo. */
        fun schedule(context: Context, settings: Settings) {
            val manager = WorkManager.getInstance(context)
            if (!settings.backgroundUpdates) {
                manager.cancelUniqueWork(NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(1, TimeUnit.HOURS, 20, TimeUnit.MINUTES).setConstraints(constraints).build()
            manager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
