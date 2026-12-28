package app.grilletv.core.xmltv

import app.grilletv.core.SlowStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class XmltvReaderTest {

    private class Recorder : XmltvReader.Handler {
        val events = ArrayList<String>()
        override fun onChannel(id: String, name: String, logo: String) {
            events.add("chaîne $id=$name [$logo]")
        }

        override fun onProgramme(channelId: String, start: Int, stop: Int, buffer: ByteArray, from: Int, to: Int) {
            val body = String(buffer, from, to - from, Charsets.UTF_8).replace(Regex("\\s+"), " ").trim()
            events.add("programme $channelId ${if (stop == XmltvTime.NONE) "?" else (stop - start).toString()} $body")
        }
    }

    private fun read(xml: String, step: Int): List<String> = Recorder().also { XmltvReader(SlowStream(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), step)).read(it) }.events

    private val document = """<?xml version="1.0" encoding="UTF-8"?>
        <!-- <channel id="piège"><display-name>Commentaire</display-name></channel> -->
        <tv date="20261229">
          <channel id='TF1.fr'>
            <display-name lang="fr">TF1 &amp; compagnie</display-name>
            <display-name>Autre nom</display-name>
            <icon width="10" src="https://exemple.fr/tf1.png?a=1&amp;b=2" />
          </channel>
          <channel id="vide"/>
          <programme channel="TF1.fr" stop="20261229221000 +0100" start="20261229211000 +0100"><title>L&apos;été &#233;ternel</title></programme>
          <programme start="20261229231000 +0100" channel="TF1.fr"><title><![CDATA[A < B]]></title></programme>
        </tv>"""

    @Test
    fun `lit chaînes et programmes`() {
        assertEquals(
            listOf(
                "chaîne TF1.fr=TF1 & compagnie [https://exemple.fr/tf1.png?a=1&b=2]",
                "chaîne vide= []",
                "programme TF1.fr 60 <title>L&apos;été &#233;ternel</title>",
                "programme TF1.fr ? <title><![CDATA[A < B]]></title>",
            ),
            read(document, 1 shl 16),
        )
    }

    @Test
    fun `le découpage des paquets ne change rien`() {
        val whole = read(document, 1 shl 16)
        for (step in intArrayOf(1, 2, 3, 7, 13, 64)) assertEquals("paquets de $step octets", whole, read(document, step))
    }

    @Test
    fun `un programme plus grand que le tampon est lu en entier`() {
        val long = "x".repeat(700_000)
        val events = read("<tv><channel id=\"a\"/><programme start=\"20261229211000\" stop=\"20261229221000\" channel=\"a\"><desc>$long</desc></programme></tv>", 4096)
        assertEquals(2, events.size)
        assertTrue(events[1].contains(long))
    }

    @Test
    fun `les heures sont ramenées en temps universel`() {
        val paris = XmltvTime.parse("20261229211000 +0100".toByteArray(), 0, 20)
        val utc = XmltvTime.parse("20261229201000 +0000".toByteArray(), 0, 20)
        val bare = XmltvTime.parse("202612292010".toByteArray(), 0, 12)
        assertEquals(utc, paris)
        assertEquals(utc, bare)
        assertEquals(java.time.Instant.parse("2026-12-29T20:10:00Z").epochSecond / 60, utc.toLong())
        assertEquals(XmltvTime.NONE, XmltvTime.parse("n'importe quoi".toByteArray(), 0, 14))
    }
}
