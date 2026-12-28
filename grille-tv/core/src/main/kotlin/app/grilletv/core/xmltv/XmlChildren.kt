package app.grilletv.core.xmltv

/** Parcourt les éléments enfants directs contenus dans une plage d'octets déjà en mémoire. */
class XmlChildren(private val buf: ByteArray, private val from: Int, private val to: Int) {

    private var nameFrom = 0
    private var nameLength = 0
    private var tagEnd = 0
    private var bodyFrom = 0
    private var bodyTo = 0

    fun named(name: String): Boolean = matches(buf, nameFrom, nameLength, name)

    fun text(): String = XmlText.decode(buf, bodyFrom, bodyTo)

    /** Enfants de l'élément courant (par exemple les `<actor>` de `<credits>`). */
    fun children(): XmlChildren = XmlChildren(buf, bodyFrom, bodyTo)

    fun attribute(name: String): String {
        var i = nameFrom + nameLength
        val n = name.length
        while (i < tagEnd - n) {
            if (isSpace(buf[i]) && matches(buf, i + 1, n, name)) {
                var k = i + 1 + n
                while (k < tagEnd && isSpace(buf[k])) k++
                if (k < tagEnd && buf[k] == '='.code.toByte()) {
                    k++
                    while (k < tagEnd && isSpace(buf[k])) k++
                    val quote = buf[k]
                    val valueFrom = k + 1
                    var valueTo = valueFrom
                    while (valueTo < tagEnd && buf[valueTo] != quote) valueTo++
                    return XmlText.decode(buf, valueFrom, valueTo)
                }
            }
            i++
        }
        return ""
    }

    fun forEach(action: (XmlChildren) -> Unit) {
        var i = from
        while (i < to) {
            if (buf[i] != LT) {
                i++
                continue
            }
            if (i + 1 >= to) return
            val c = buf[i + 1]
            if (c == '!'.code.toByte() || c == '/'.code.toByte() || c == '?'.code.toByte()) {
                i = after(i, GT)
                continue
            }
            nameFrom = i + 1
            var k = nameFrom
            while (k < to && buf[k] != GT && buf[k] != SLASH && buf[k] > SPACE) k++
            nameLength = k - nameFrom
            // Fin de la balise ouvrante, en ignorant les `>` placés entre guillemets
            var quote: Byte = 0
            while (k < to) {
                val b = buf[k]
                if (quote != 0.toByte()) {
                    if (b == quote) quote = 0
                } else if (b == '"'.code.toByte() || b == '\''.code.toByte()) {
                    quote = b
                } else if (b == GT) break
                k++
            }
            if (k >= to) return
            tagEnd = k
            bodyFrom = k + 1
            if (buf[k - 1] == SLASH) {
                bodyTo = bodyFrom
                i = bodyFrom
            } else {
                val close = closing(bodyFrom)
                bodyTo = close
                i = after(close, GT)
            }
            action(this)
        }
    }

    /** Position de la balise fermante `</nom` correspondante. */
    private fun closing(start: Int): Int {
        var i = start
        while (i < to - nameLength - 2) {
            if (buf[i] == LT && buf[i + 1] == SLASH) {
                var k = 0
                while (k < nameLength && buf[i + 2 + k] == buf[nameFrom + k]) k++
                val next = buf[i + 2 + nameLength]
                if (k == nameLength && (next == GT || isSpace(next))) return i
            }
            i++
        }
        return to
    }

    // Les octets négatifs appartiennent à des lettres accentuées, pas à des blancs.
    private fun isSpace(b: Byte): Boolean = b in 0..32

    private fun after(start: Int, byte: Byte): Int {
        var i = start
        while (i < to && buf[i] != byte) i++
        return minOf(i + 1, to)
    }

    private companion object {
        const val LT = '<'.code.toByte()
        const val GT = '>'.code.toByte()
        const val SLASH = '/'.code.toByte()
        const val SPACE = ' '.code.toByte()
    }
}
