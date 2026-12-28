package app.grilletv.core.schedule

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Conversions entre les minutes du guide et les dates. La France et l'Espagne partagent la même heure. */
object TvClock {
    val ZONE: ZoneId = ZoneId.of("Europe/Paris")

    fun now(): Int = (System.currentTimeMillis() / 60_000L).toInt()

    fun minute(day: LocalDate, time: LocalTime, zone: ZoneId = ZONE): Int = (day.atTime(time).atZone(zone).toEpochSecond() / 60).toInt()

    fun day(minute: Int, zone: ZoneId = ZONE): LocalDate = Instant.ofEpochSecond(minute * 60L).atZone(zone).toLocalDate()

    fun time(minute: Int, zone: ZoneId = ZONE): LocalTime = Instant.ofEpochSecond(minute * 60L).atZone(zone).toLocalTime()

    /** Jour « télévisuel » : une soirée se prolonge jusqu'à 1 h du matin. */
    fun eveningDay(minute: Int): LocalDate = day(minute - 60)
}
