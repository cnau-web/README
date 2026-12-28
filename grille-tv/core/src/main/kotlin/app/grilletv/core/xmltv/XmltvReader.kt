package app.grilletv.core.xmltv

import java.io.IOException
import java.io.InputStream

/**
 * Lecteur XMLTV en flux, au niveau des octets.
 *
 * Un guide complet pèse près de 80 Mo une fois décompressé : on ne construit donc ni arbre XML
 * ni chaîne de caractères inutile. Chaque `<programme>` est livré sous la forme d'une plage
 * d'octets, que [RawInfo] ne décode que si son contenu n'a pas déjà été rencontré.
 *
 * Convention : `pos` est le début de l'élément en cours et toutes les autres positions lui sont
 * relatives. Elles restent donc valables quand la mémoire tampon glisse pour se remplir.
 */
class XmltvReader(private val input: InputStream) {

    interface Handler {
        fun onChannel(id: String, name: String, logo: String)

        /**
         * [buffer] n'est valable que pendant l'appel ; le contenu du programme occupe
         * les octets de [from] (inclus) à [to] (exclu). Les heures sont en minutes depuis 1970 ;
         * [stop] vaut [XmltvTime.NONE] quand le guide ne l'indique pas.
         */
        fun onProgramme(channelId: String, start: Int, stop: Int, buffer: ByteArray, from: Int, to: Int)
    }

    private var buf = ByteArray(1 shl 18)
    private var pos = 0
    private var end = 0
    private var eof = false

    // Dernier identifiant de chaîne lu : les programmes d'une chaîne se suivent presque toujours.
    private var lastChannelBytes = ByteArray(0)
    private var lastChannel = ""

    private val attributes = Attributes()

    fun read(handler: Handler) {
        while (nextTag()) {
            when {
                startsWith(PROGRAMME) -> programme(handler)
                startsWith(CHANNEL) -> channel(handler)
                startsWith(COMMENT) -> skipPast(COMMENT_END)
                startsWith(CDATA) -> skipPast(CDATA_END)
                else -> skipPast(TAG_END)
            }
        }
    }

    private fun programme(handler: Handler) {
        val bodyFrom = startTag()
        if (bodyFrom < 0) return finish()
        val empty = buf[pos + bodyFrom - 2] == SLASH
        val bodyTo = if (empty) bodyFrom else find(PROGRAMME_END, bodyFrom)
        if (bodyTo < 0) return finish()
        val a = attributes
        val start = XmltvTime.parse(buf, pos + a.startFrom, pos + a.startTo)
        val stop = XmltvTime.parse(buf, pos + a.stopFrom, pos + a.stopTo)
        if (a.channelTo > a.channelFrom && start != XmltvTime.NONE) {
            val id = channelId(pos + a.channelFrom, pos + a.channelTo)
            handler.onProgramme(id, start, stop, buf, pos + bodyFrom, pos + bodyTo)
        }
        pos += bodyTo + if (empty) 0 else PROGRAMME_END.size
    }

    private fun channel(handler: Handler) {
        val bodyFrom = startTag()
        if (bodyFrom < 0) return finish()
        val empty = buf[pos + bodyFrom - 2] == SLASH
        val bodyTo = if (empty) bodyFrom else find(CHANNEL_END, bodyFrom)
        if (bodyTo < 0) return finish()
        val id = XmlText.decode(buf, pos + attributes.idFrom, pos + attributes.idTo)
        var name = ""
        var logo = ""
        XmlChildren(buf, pos + bodyFrom, pos + bodyTo).forEach { child ->
            when {
                child.named("display-name") -> if (name.isEmpty()) name = child.text()
                child.named("icon") -> if (logo.isEmpty()) logo = child.attribute("src")
            }
        }
        pos += bodyTo + if (empty) 0 else CHANNEL_END.size
        if (id.isNotEmpty()) handler.onChannel(id, name, logo)
    }

    private fun channelId(from: Int, to: Int): String {
        val n = to - from
        val last = lastChannelBytes
        if (n == last.size) {
            var i = 0
            while (i < n && buf[from + i] == last[i]) i++
            if (i == n) return lastChannel
        }
        lastChannelBytes = buf.copyOfRange(from, to)
        lastChannel = XmlText.decode(buf, from, to)
        return lastChannel
    }

    /**
     * Lit la balise ouvrante et retient ses attributs.
     * Renvoie la position qui suit le `>`, ou -1 si le fichier s'arrête avant.
     */
    private fun startTag(): Int {
        val a = attributes
        a.clear()
        var i = 1
        while (true) {
            if (!has(i + 1)) return -1
            if (isBreak(buf[pos + i])) break
            i++
        }
        while (true) {
            if (!has(i + 1)) return -1
            if (buf[pos + i] == GT) return i + 1
            if (isBreak(buf[pos + i])) {
                i++
                continue
            }
            val nameFrom = i
            while (true) {
                if (!has(i + 1)) return -1
                if (buf[pos + i] == EQUALS || isBreak(buf[pos + i])) break
                i++
            }
            val nameTo = i
            while (true) {
                if (!has(i + 1)) return -1
                if (!isSpace(buf[pos + i])) break
                i++
            }
            if (buf[pos + i] != EQUALS) continue
            i++
            while (true) {
                if (!has(i + 1)) return -1
                if (!isSpace(buf[pos + i])) break
                i++
            }
            val quote = buf[pos + i]
            if (quote != DOUBLE_QUOTE && quote != SINGLE_QUOTE) continue
            i++
            val valueFrom = i
            while (true) {
                if (!has(i + 1)) return -1
                if (buf[pos + i] == quote) break
                i++
            }
            a.put(buf, pos + nameFrom, nameTo - nameFrom, valueFrom, i)
            i++
        }
    }

    // --- Mémoire tampon glissante -------------------------------------------------------------

    /** Avance jusqu'au prochain `<` ; faux en fin de fichier. */
    private fun nextTag(): Boolean {
        while (true) {
            val b = buf
            val e = end
            var i = pos
            while (i < e && b[i] != LT) i++
            pos = i
            if (i < e) return true
            if (!fill()) return false
        }
    }

    /** Garantit que [count] octets sont disponibles à partir de [pos]. */
    private fun has(count: Int): Boolean {
        while (end - pos < count) if (!fill()) return false
        return true
    }

    private fun fill(): Boolean {
        if (eof) return false
        if (end == buf.size) {
            if (pos > 0) {
                System.arraycopy(buf, pos, buf, 0, end - pos)
                end -= pos
                pos = 0
            } else {
                if (buf.size >= MAX_ELEMENT) throw IOException("Élément XMLTV démesuré")
                buf = buf.copyOf(buf.size * 2)
            }
        }
        val n = input.read(buf, end, buf.size - end)
        if (n < 0) {
            eof = true
            return false
        }
        end += n
        return true
    }

    /** Cherche [pattern] à partir de la position relative [from] ; renvoie une position relative ou -1. */
    private fun find(pattern: ByteArray, from: Int): Int {
        val first = pattern[0]
        val n = pattern.size
        var offset = from
        while (true) {
            val b = buf
            val last = end - n
            var i = pos + offset
            while (i <= last) {
                if (b[i] == first) {
                    var k = 1
                    while (k < n && b[i + k] == pattern[k]) k++
                    if (k == n) return i - pos
                }
                i++
            }
            offset = maxOf(offset, i - pos)
            if (!fill()) return -1
        }
    }

    private fun skipPast(pattern: ByteArray) {
        val at = find(pattern, 1)
        if (at < 0) finish() else pos += at + pattern.size
    }

    private fun startsWith(pattern: ByteArray): Boolean {
        val n = pattern.size
        if (!has(n)) return false
        for (i in 0 until n) if (buf[pos + i] != pattern[i]) return false
        return pattern[1] == BANG || (has(n + 1) && isBreak(buf[pos + n]))
    }

    private fun finish() {
        pos = end
        eof = true
    }

    private fun isSpace(b: Byte) = b == SPACE || b == LF || b == CR || b == TAB

    private fun isBreak(b: Byte) = isSpace(b) || b == GT || b == SLASH

    private class Attributes {
        var idFrom = 0
        var idTo = 0
        var channelFrom = 0
        var channelTo = 0
        var startFrom = 0
        var startTo = 0
        var stopFrom = 0
        var stopTo = 0

        fun clear() {
            idFrom = 0
            idTo = 0
            channelFrom = 0
            channelTo = 0
            startFrom = 0
            startTo = 0
            stopFrom = 0
            stopTo = 0
        }

        fun put(b: ByteArray, name: Int, length: Int, from: Int, to: Int) {
            when {
                matches(b, name, length, "id") -> {
                    idFrom = from
                    idTo = to
                }
                matches(b, name, length, "channel") -> {
                    channelFrom = from
                    channelTo = to
                }
                matches(b, name, length, "start") -> {
                    startFrom = from
                    startTo = to
                }
                matches(b, name, length, "stop") -> {
                    stopFrom = from
                    stopTo = to
                }
            }
        }
    }

    private companion object {
        const val MAX_ELEMENT = 1 shl 25
        const val LT = '<'.code.toByte()
        const val GT = '>'.code.toByte()
        const val BANG = '!'.code.toByte()
        const val SPACE = ' '.code.toByte()
        const val TAB = '\t'.code.toByte()
        const val LF = '\n'.code.toByte()
        const val CR = '\r'.code.toByte()
        const val SLASH = '/'.code.toByte()
        const val EQUALS = '='.code.toByte()
        const val DOUBLE_QUOTE = '"'.code.toByte()
        const val SINGLE_QUOTE = '\''.code.toByte()

        val PROGRAMME = "<programme".toByteArray()
        val PROGRAMME_END = "</programme>".toByteArray()
        val CHANNEL = "<channel".toByteArray()
        val CHANNEL_END = "</channel>".toByteArray()
        val COMMENT = "<!--".toByteArray()
        val COMMENT_END = "-->".toByteArray()
        val CDATA = "<![CDATA[".toByteArray()
        val CDATA_END = "]]>".toByteArray()
        val TAG_END = ">".toByteArray()
    }
}

internal fun matches(b: ByteArray, from: Int, length: Int, name: String): Boolean {
    if (length != name.length) return false
    for (i in 0 until length) if (b[from + i] != name[i].code.toByte()) return false
    return true
}
