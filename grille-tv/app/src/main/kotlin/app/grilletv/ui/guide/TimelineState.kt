package app.grilletv.ui.guide

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

/**
 * L'axe du temps, partagé par toutes les chaînes : une seule position pour toute la grille,
 * lue au moment du dessin pour que le défilement ne recompose rien.
 */
@Stable
class TimelineState(
    /** Première minute accessible. */
    val origin: Int,
    end: Int,
    start: Int,
) {
    /** Dernière minute accessible, repoussée quand un nouveau guide arrive. */
    var end by mutableIntStateOf(end)

    /** Pixels par minute. */
    var scale by mutableFloatStateOf(1f)
        private set

    /** Longueur visible, en pixels. */
    var viewport by mutableFloatStateOf(0f)
        private set

    /** Minutes écoulées entre l'origine et le bord de l'écran. */
    var position by mutableFloatStateOf((start - origin).toFloat())
        private set

    /** Dernière demande de saut, honorée dès que les dimensions sont connues. */
    private var pending = start

    val scrollable = ScrollableState { delta ->
        val before = position
        position = (before + delta / scale).coerceIn(0f, limit)
        (position - before) * scale
    }

    private val limit: Float get() = (end - origin - viewport / scale).coerceAtLeast(0f)

    /** Première minute visible. */
    val firstMinute: Float get() = origin + position
    val visibleMinutes: Float get() = viewport / scale

    fun measure(viewport: Float, scale: Float) {
        if (viewport == this.viewport && scale == this.scale) return
        val first = this.viewport == 0f
        this.viewport = viewport
        this.scale = scale
        position = (if (first) pending - origin - visibleMinutes * LEAD else position).coerceIn(0f, limit)
    }

    fun toPixels(minute: Int): Float = (minute - origin - position) * scale
    fun toMinute(pixels: Float): Int = (origin + position + pixels / scale).toInt()

    /** Amène [minute] près du bord, en laissant voir un peu de ce qui précède. */
    suspend fun jumpTo(minute: Int, lead: Float = LEAD) {
        if (viewport == 0f) {
            pending = minute
            return
        }
        val target = (minute - origin - visibleMinutes * lead).coerceIn(0f, limit)
        val far = visibleMinutes * 1.4f
        // Un saut lointain ne fait défiler que la fin du trajet.
        if (abs(target - position) > far) position = if (target > position) target - far else target + far
        scrollable.animateScrollBy((target - position) * scale, tween(420, easing = FastOutSlowInEasing))
    }

    fun snapTo(minute: Int, lead: Float = LEAD) {
        pending = minute
        if (viewport > 0f) position = (minute - origin - visibleMinutes * lead).coerceIn(0f, limit)
    }

    companion object {
        /** Part de l'écran laissée à ce qui précède l'instant demandé. */
        const val LEAD = 0.12f
    }
}
