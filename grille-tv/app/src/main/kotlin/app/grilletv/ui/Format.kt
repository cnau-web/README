package app.grilletv.ui

import app.grilletv.core.guide.Genre
import app.grilletv.core.schedule.Programme
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.streaming.Title
import app.grilletv.core.streaming.TitleKind
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Dates, heures et durées telles qu'on les écrit en français. Les heures suivent le fuseau de l'appareil. */
object Format {
    private val FRENCH = Locale.FRENCH
    private val DAY_SHORT = DateTimeFormatter.ofPattern("EEE d", FRENCH)
    private val DAY_MEDIUM = DateTimeFormatter.ofPattern("EEE d MMM", FRENCH)
    private val DAY_LONG = DateTimeFormatter.ofPattern("EEEE d MMMM", FRENCH)
    private val DATE_FULL = DateTimeFormatter.ofPattern("d MMMM yyyy", FRENCH)

    val zone: ZoneId get() = ZoneId.systemDefault()

    fun time(minute: Int): String {
        val t = TvClock.time(minute, zone)
        return two(t.hour) + ":" + two(t.minute)
    }

    private fun two(n: Int): String = if (n < 10) "0$n" else n.toString()

    fun range(p: Programme): String = time(p.start) + " – " + time(p.stop)

    fun duration(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${two(minutes % 60)}"
    }

    fun day(minute: Int): LocalDate = TvClock.day(minute, zone)

    /** « mer. 30 » */
    fun shortDay(day: LocalDate): String = DAY_SHORT.format(day).replaceFirstChar { it.uppercase(FRENCH) }

    /** « mer. 30 déc. » */
    fun mediumDay(day: LocalDate): String = DAY_MEDIUM.format(day).replaceFirstChar { it.uppercase(FRENCH) }

    /** « Mercredi 30 décembre » */
    fun longDay(day: LocalDate): String = DAY_LONG.format(day).replaceFirstChar { it.uppercase(FRENCH) }.replace(" 1 ", " 1er ")

    fun fullDate(day: LocalDate): String = DATE_FULL.format(day).let { if (it.startsWith("1 ")) "1er " + it.substring(2) else it }

    /** « En janvier », ou « En janvier 2028 » au-delà d'un an. */
    fun inMonth(day: LocalDate, today: LocalDate): String =
        "En " + DateTimeFormatter.ofPattern(if (day.isAfter(today.plusMonths(11))) "MMMM yyyy" else "MMMM", FRENCH).format(day)

    fun relativeDay(day: LocalDate, today: LocalDate, short: Boolean = false): String = when (ChronoUnit.DAYS.between(today, day)) {
        -1L -> "Hier"
        0L -> "Aujourd’hui"
        1L -> "Demain"
        else -> if (short) shortDay(day) else mediumDay(day)
    }

    /** « Ce soir · 21:10 », « Demain · 14:05 », « Jeu. 31 déc. · 21:05 » ou, sur une affiche, « Jeu. 31 · 21:05 ». */
    fun moment(minute: Int, now: Int, short: Boolean = false): String {
        val today = day(now)
        val day = day(minute)
        val hour = TvClock.time(minute, zone).hour
        val label = when {
            TvClock.eveningDay(minute) == TvClock.eveningDay(now) && (hour >= 20 || hour < 1) -> "Ce soir"
            else -> relativeDay(day, today, short)
        }
        return label + " · " + time(minute)
    }

    fun date(text: String): LocalDate? = try {
        LocalDate.parse(text.take(10))
    } catch (e: DateTimeParseException) {
        null
    }

    /** « à l'instant », « il y a 4 min », « il y a 3 h », « le 12 janvier ». */
    fun ago(millis: Long, now: Long = TvClock.millis()): String {
        if (millis <= 0) return "jamais"
        val minutes = ((now - millis) / 60_000L).coerceAtLeast(0)
        return when {
            minutes < 1 -> "à l’instant"
            minutes < 60 -> "il y a $minutes min"
            minutes < 24 * 60 -> "il y a ${minutes / 60} h"
            else -> "le " + DateTimeFormatter.ofPattern("d MMMM", FRENCH).format(java.time.Instant.ofEpochMilli(millis).atZone(zone))
        }
    }

    /** « de 14:32 » le jour même, « du 27 déc. » ensuite. */
    fun stamp(millis: Long): String {
        val minute = (millis / 60_000L).toInt()
        return if (day(minute) == TvClock.today(zone)) "de " + time(minute) else "du " + DateTimeFormatter.ofPattern("d MMM", FRENCH).format(day(minute))
    }

    /** « Film · Aventure · 1 h 56 », sans couper un élément court en fin de ligne. */
    fun facts(items: List<String>): String = items.joinToString(" · ") { if (it.length < 28) it.replace(' ', '\u00A0') else it }

    fun megabytes(bytes: Long): String = if (bytes < 1_000_000) "${bytes / 1000} ko" else "%.0f Mo".format(FRENCH, bytes / 1e6)

    fun score(value: Float): String = "%.1f".format(FRENCH, value)

    fun votes(count: Int): String = when {
        count >= 1_000_000 -> "%.1f M d’avis".format(FRENCH, count / 1e6)
        count >= 1_000 -> "${count / 1000} k avis"
        else -> "$count avis"
    }
}

/** Nature d'un programme en deux ou trois mots : « Film · Science-fiction », « Série · S3 É1 », ou la compétition d'un match. */
fun Programme.kindLine(known: Title? = null): String = if (isUnnamed) "Film pas encore annoncé" else if (genre == Genre.SPORT && context.isNotEmpty()) context else buildList {
    if (genre != Genre.OTHER) add(genre.label)
    val detail = labels.substringBefore(", ").ifEmpty { known?.genres?.firstOrNull().orEmpty() }
    if (episodeCode.isNotEmpty()) add(episodeCode)
    if (detail.isNotEmpty() && (episodeCode.isEmpty() || genre == Genre.OTHER)) add(detail)
    val shownYear = if (year > 0) year else known?.year ?: 0
    if (shownYear > 0 && genre == Genre.FILM) add(shownYear.toString())
}.joinToString(" · ")

val Title.kindLabel: String
    get() = when (kind) {
        TitleKind.MOVIE -> "Film"
        TitleKind.SHOW -> if (seasonCount > 1) "Série · $seasonCount saisons" else "Série"
        TitleKind.SEASON -> if (seasonNumber > 0) "Série · Saison $seasonNumber" else "Série"
    }
