package app.grilletv.core.xmltv

/** Heures XMLTV (`20261229211000 +0100`), en minutes depuis le 1er janvier 1970 UTC. */
object XmltvTime {
    const val NONE = Int.MIN_VALUE

    fun parse(text: String): Int {
        val b = text.toByteArray()
        return parse(b, 0, b.size)
    }

    fun parse(b: ByteArray, from: Int, to: Int): Int {
        var i = from
        while (i < to && b[i] == ' '.code.toByte()) i++
        val digits = i
        while (i < to && digit(b[i]) >= 0) i++
        val n = i - digits
        if (n < 8) return NONE
        val year = number(b, digits, 4)
        val month = number(b, digits + 4, 2)
        val day = number(b, digits + 6, 2)
        val hour = if (n >= 10) number(b, digits + 8, 2) else 0
        val minute = if (n >= 12) number(b, digits + 10, 2) else 0
        if (year < 1970 || month !in 1..12 || day !in 1..31 || hour > 24 || minute > 59) return NONE

        while (i < to && b[i] == ' '.code.toByte()) i++
        var offset = 0
        if (i < to && (b[i] == '+'.code.toByte() || b[i] == '-'.code.toByte())) {
            val negative = b[i] == '-'.code.toByte()
            i++
            var value = 0
            var count = 0
            while (i < to && count < 4) {
                val d = digit(b[i])
                if (d >= 0) {
                    value = value * 10 + d
                    count++
                } else if (b[i] != ':'.code.toByte()) break
                i++
            }
            offset = if (count <= 2) value * 60 else (value / 100) * 60 + value % 100
            if (negative) offset = -offset
        }
        return (daysFromCivil(year, month, day) * 1440L + hour * 60 + minute - offset).toInt()
    }

    private fun digit(b: Byte): Int {
        val d = b - '0'.code
        return if (d in 0..9) d else -1
    }

    private fun number(b: ByteArray, from: Int, length: Int): Int {
        var v = 0
        for (i in from until from + length) v = v * 10 + digit(b[i])
        return v
    }

    // Algorithme de Howard Hinnant : bien plus rapide que java.time pour des centaines de milliers d'heures.
    private fun daysFromCivil(year: Int, month: Int, day: Int): Int {
        val y = if (month <= 2) year - 1 else year
        val era = y / 400
        val yoe = y - era * 400
        val doy = (153 * (month + (if (month > 2) -3 else 9)) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }
}
