package app.grilletv.core.xmltv

/** Décodage du texte XML, et réparation des textes que certains diffuseurs encodent deux fois. */
object XmlText {
    private const val AMP = '&'.code.toByte()
    private const val LT = '<'.code.toByte()

    fun decode(b: ByteArray, from: Int, to: Int): String {
        var a = from
        var z = to
        while (a < z && b[a] <= 32 && b[a] >= 0) a++
        while (z > a && b[z - 1] <= 32 && b[z - 1] >= 0) z--
        if (a == z) return ""
        var special = false
        for (i in a until z) if (b[i] == AMP || b[i] == LT) {
            special = true
            break
        }
        val raw = String(b, a, z - a, Charsets.UTF_8)
        return if (special) entities(cdata(raw)).trim() else raw
    }

    private fun cdata(s: String): String =
        if (s.contains("<![CDATA[")) s.replace("<![CDATA[", "").replace("]]>", "") else s

    fun entities(s: String): String {
        var i = s.indexOf('&')
        if (i < 0) return s
        val out = StringBuilder(s.length)
        var last = 0
        while (i >= 0) {
            val semi = s.indexOf(';', i + 1)
            if (semi < 0) break
            val replacement = if (semi - i <= 12) entity(s.substring(i + 1, semi)) else null
            if (replacement != null) {
                out.append(s, last, i).append(replacement)
                last = semi + 1
                i = s.indexOf('&', last)
            } else {
                i = s.indexOf('&', i + 1)
            }
        }
        return out.append(s, last, s.length).toString()
    }

    private fun entity(name: String): String? {
        if (name.length > 1 && name[0] == '#') {
            val code = if (name[1] == 'x' || name[1] == 'X') name.substring(2).toIntOrNull(16) else name.substring(1).toIntOrNull()
            return if (code != null && Character.isValidCodePoint(code) && code > 0) String(Character.toChars(code)) else null
        }
        return ENTITIES[name]
    }

    private val TAG = Regex("<[^<>]{1,200}>")
    private val UNICODE_ESCAPE = Regex("\\\\u([0-9a-fA-F]{4})")

    /** Retire ce qui reste d'un second encodage : balises HTML, `&eacute;`, `\u00e9`. */
    fun clean(s: String): String {
        if (s.isEmpty()) return s
        var r = s
        if (r.indexOf('&') >= 0) r = entities(r)
        if (r.indexOf('<') >= 0) r = TAG.replace(r, " ")
        if (r.indexOf("\\u") >= 0) r = UNICODE_ESCAPE.replace(r) { it.groupValues[1].toInt(16).toChar().toString() }
        if (r.indexOf('\u00A0') >= 0) r = r.replace('\u00A0', ' ')
        return if (r === s) s else r.trim()
    }

    private val ENTITIES: Map<String, String> = HashMap<String, String>().apply {
        put("amp", "&")
        put("lt", "<")
        put("gt", ">")
        put("quot", "\"")
        put("apos", "'")
        put("nbsp", " ")
        put("rsquo", "’")
        put("lsquo", "‘")
        put("ldquo", "“")
        put("rdquo", "”")
        put("laquo", "«")
        put("raquo", "»")
        put("hellip", "…")
        put("ndash", "–")
        put("mdash", "—")
        put("euro", "€")
        put("deg", "°")
        put("middot", "·")
        put("oelig", "œ")
        put("OElig", "Œ")
        put("iexcl", "¡")
        put("iquest", "¿")
        put("ordf", "ª")
        put("ordm", "º")
        put("szlig", "ß")
        val letters = "ÀÁÂÃÄÅÆÇÈÉÊËÌÍÎÏÐÑÒÓÔÕÖ×ØÙÚÛÜÝÞßàáâãäåæçèéêëìíîïðñòóôõö÷øùúûüýþÿ"
        val names = ("Agrave Aacute Acirc Atilde Auml Aring AElig Ccedil Egrave Eacute Ecirc Euml Igrave Iacute Icirc Iuml " +
            "ETH Ntilde Ograve Oacute Ocirc Otilde Ouml times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig " +
            "agrave aacute acirc atilde auml aring aelig ccedil egrave eacute ecirc euml igrave iacute icirc iuml " +
            "eth ntilde ograve oacute ocirc otilde ouml divide oslash ugrave uacute ucirc uuml yacute thorn yuml").split(' ')
        for (i in names.indices) put(names[i], letters[i].toString())
    }
}
