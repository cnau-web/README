package app.grilletv.core

import app.grilletv.core.guide.Genre
import app.grilletv.core.guide.GuideBuilder
import app.grilletv.core.guide.GuideSnapshot
import app.grilletv.core.schedule.Schedule
import app.grilletv.core.schedule.TvClock
import app.grilletv.core.source.Dialect
import app.grilletv.core.source.GuideSource
import app.grilletv.core.xmltv.XmltvReader
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalTime

/** Livre les octets par petits paquets, comme un réseau lent. */
class SlowStream(stream: InputStream, private val step: Int) : FilterInputStream(stream) {
    override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, minOf(len, step))
}

fun temporaryDirectory(): File = Files.createTempDirectory("grille").toFile().also { it.deleteOnExit() }

fun xmltv(vararg content: String): String =
    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<!DOCTYPE tv SYSTEM \"xmltv.dtd\">\n<tv generator-info-name=\"essai\">\n" + content.joinToString("\n") + "\n</tv>\n"

fun channel(id: String, name: String = id, logo: String = ""): String =
    "<channel id=\"$id\"><display-name>$name</display-name>${if (logo.isEmpty()) "" else "<icon src=\"$logo\"/>"}</channel>"

fun programme(channel: String, start: String, stop: String?, body: String): String =
    "<programme start=\"$start\"${if (stop == null) "" else " stop=\"$stop\""} channel=\"$channel\">$body</programme>"

/** Instant du 29 décembre 2026 (ou d'un autre jour), à l'heure de Paris. */
fun at(time: String, day: Int = 29): Int = TvClock.minute(LocalDate.of(2026, 12, day), LocalTime.parse(time))

fun snapshot(xml: String, dialect: Dialect, fallback: Genre = Genre.OTHER, step: Int = 1 shl 16, keepAfter: Int = Int.MIN_VALUE): GuideSnapshot {
    val builder = GuideBuilder(dialect, keepAfter, { _, _ -> fallback })
    XmltvReader(SlowStream(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), step)).read(builder)
    val file = File(temporaryDirectory(), "guide.gtv")
    builder.write(file, 1234L)
    return GuideSnapshot.open(file)
}

fun french(vararg content: String): GuideSnapshot = snapshot(xmltv(*content), GuideSource.FRANCE.dialect())
fun spanish(vararg content: String): GuideSnapshot = snapshot(xmltv(*content), GuideSource.SPAIN.dialect())

fun schedule(french: GuideSnapshot? = null, spanish: GuideSnapshot? = null): Schedule {
    val guides = LinkedHashMap<GuideSource, GuideSnapshot>()
    french?.let { guides[GuideSource.FRANCE] = it }
    spanish?.let { guides[GuideSource.SPAIN] = it }
    return Schedule.of(guides)
}
