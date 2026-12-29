package app.grilletv

import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.grilletv.data.Settings
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assume.assumeTrue
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.File
import java.nio.ByteBuffer
import java.util.TimeZone

/** Ouvre l'application comme sur un téléphone, attend que tout soit chargé, et photographie l'écran. */
class Stage(private val compose: ComposeTestRule) : AutoCloseable {

    val app: PreparedApp = ApplicationProvider.getApplicationContext()
    private val captures = System.getProperty("captures")?.let(::File)
    private var scenario: ActivityScenario<MainActivity>? = null

    /** @param ready attendre que le guide soit lu ; faux pour regarder l'application pendant qu'il arrive. */
    fun open(online: Boolean = true, ready: Boolean = true, settings: (Settings) -> Settings = { it }) {
        assumeTrue("Rendu avec de vrais guides : -Pguides=/dossier", System.getProperty("guides") != null)
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"))
        // Le moteur graphique de Robolectric doit être réveillé sur le fil principal, avant les décodeurs d'images.
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).copyPixelsFromBuffer(ByteBuffer.allocateDirect(4))
        val manager = app.getSystemService(ConnectivityManager::class.java)
        val network = ShadowNetworkCapabilities.newInstance()
        if (online) shadowOf(network).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, network)
        app.graph.settings.update(settings)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor { !app.graph.guides.status.value.opening && !(ready && app.graph.guides.schedule.value.isEmpty) }
        settle()
    }

    fun waitFor(seconds: Int = 20, condition: () -> Boolean) = compose.waitUntil(seconds * 1000L) {
        shadowOf(Looper.getMainLooper()).idle()
        condition()
    }

    /** Sans cela, la capture suivante photographierait encore cet écran. */
    override fun close() {
        scenario?.close()
    }

    /** Laisse arriver les données et les images, sans attendre plus que nécessaire. */
    fun settle(seconds: Int = 25) {
        val calls = app.graph.http.dispatcher
        val end = System.nanoTime() + seconds * 1_000_000_000L
        var quiet = 0
        while (quiet < 8 && System.nanoTime() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitForIdle()
            Thread.sleep(70)
            quiet = if (calls.runningCallsCount() + calls.queuedCallsCount() == 0 && app.pendingImages.get() <= 0) quiet + 1 else 0
        }
        println("réglages : ${app.graph.settings.value.guideMode}, images en attente : ${app.pendingImages.get()}")
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    fun shoot(name: String) {
        val folder = captures ?: return
        settle()
        folder.mkdirs()
        captureScreenRoboImage(File(folder, "$name.png").path, RoborazziOptions(taskType = RoborazziTaskType.Record))
    }
}
