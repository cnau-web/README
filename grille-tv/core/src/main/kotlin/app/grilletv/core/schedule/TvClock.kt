package app.grilletv.core.schedule

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Conversions entre les minutes du guide et les dates. La France et l'Espagne partagent la même heure. */
object TvClock {
    val ZONE: ZoneId = ZoneId.of("Europe/Paris")

    /** Source de l'heure, remplacée dans les tests. */
    @Volatile
    var source: () -> Long = System::currentTimeMillis

    fun millis(): Long = source()

    fun now(): Int = (millis() / 60_000L).toInt()

    fun today(zone: ZoneId = ZONE): LocalDate = day(now(), zone)

    fun minute(day: LocalDate, time: LocalTime, zone: ZoneId = ZONE): Int = (day.atTime(time).atZone(zone).toEpochSecond() / 60).toInt()

    fun day(minute: Int, zone: ZoneId = ZONE): LocalDate = Instant.ofEpochSecond(minute * 60L).atZone(zone).toLocalDate()

    fun time(minute: Int, zone: ZoneId = ZONE): LocalTime = Instant.ofEpochSecond(minute * 60L).atZone(zone).toLocalTime()

    /** Jour « télévisuel » : une soirée se prolonge jusqu'à 1 h du matin. */
    fun eveningDay(minute: Int): LocalDate = day(minute - 60)

    /** Même jour que [eveningDay], compté depuis le 1er janvier 1970. */
    fun eveningNumber(minute: Int): Int = (minute - 60).let { (it + offset(it)).floorDiv(DAY) }

    /** Minute de la journée, de 0 à 1439, sans créer d'objet : les sélections la demandent pour chaque programme. */
    fun minuteOfDay(minute: Int): Int = (minute + offset(minute)).mod(DAY)

    private const val DAY = 24 * 60

    /** L'heure légale ne change que deux fois par an : on retient le décalage et la période où il s'applique. */
    private class Offset(val from: Int, val to: Int, val minutes: Int)

    @Volatile
    private var lastOffset = Offset(0, 0, 0)

    private fun offset(minute: Int): Int {
        val last = lastOffset
        if (minute >= last.from && minute < last.to) return last.minutes
        val instant = Instant.ofEpochSecond(minute * 60L)
        val from = ZONE.rules.previousTransition(instant.plusSeconds(1))?.let { (it.toEpochSecond() / 60).toInt() } ?: Int.MIN_VALUE
        val to = ZONE.rules.nextTransition(instant)?.let { (it.toEpochSecond() / 60).toInt() } ?: Int.MAX_VALUE
        return Offset(from, to, ZONE.rules.getOffset(instant).totalSeconds / 60).also { lastOffset = it }.minutes
    }
}
