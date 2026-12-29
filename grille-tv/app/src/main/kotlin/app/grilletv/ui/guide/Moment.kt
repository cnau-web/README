package app.grilletv.ui.guide

import app.grilletv.core.catalogue.Country
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.TvClock
import java.time.LocalDate
import java.time.LocalTime

/** Instant montré par la liste et la mosaïque. */
sealed interface Moment {
    data object Now : Moment

    /** Première partie de soirée. */
    data class Evening(val day: LocalDate) : Moment

    /** Seconde partie de soirée. */
    data class Late(val day: LocalDate) : Moment

    /** Minute à regarder sur cette chaîne : l'Espagne lance ses soirées une bonne heure après la France. */
    fun minute(channel: Channel, now: Int): Int {
        val spain = channel.country == Country.SPAIN
        return when (this) {
            Now -> now
            is Evening -> TvClock.minute(day, if (spain) LocalTime.of(22, 55) else LocalTime.of(21, 25))
            is Late -> if (spain) TvClock.minute(day.plusDays(1), LocalTime.of(0, 35)) else TvClock.minute(day, LocalTime.of(23, 15))
        }
    }

    /** Programme à l'antenne à cet instant ; à défaut, le suivant s'il commence bientôt. */
    fun programme(channel: Channel, now: Int): Programme? {
        val minute = minute(channel, now)
        return channel.airing(minute) ?: channel.nextAfter(minute)?.takeIf { it.start < minute + 90 }
    }
}
