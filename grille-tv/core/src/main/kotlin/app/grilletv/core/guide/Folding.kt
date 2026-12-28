package app.grilletv.core.guide

import java.text.Normalizer

/** Ramène un texte à une forme comparable : minuscules, sans accent ni ponctuation, espaces simples. */
object Folding {

    fun fold(s: String): String {
        if (s.isEmpty()) return s
        val out = StringBuilder(s.length)
        var pendingSpace = false
        var ascii = true
        for (c in s) if (c.code >= 128) {
            ascii = false
            break
        }
        val text = if (ascii) s else Normalizer.normalize(s, Normalizer.Form.NFD)
        for (c0 in text) {
            val c = Character.toLowerCase(c0)
            when {
                c in 'a'..'z' || c in '0'..'9' -> {
                    if (pendingSpace && out.isNotEmpty()) out.append(' ')
                    pendingSpace = false
                    out.append(c)
                }
                c == 'œ' -> {
                    if (pendingSpace && out.isNotEmpty()) out.append(' ')
                    pendingSpace = false
                    out.append("oe")
                }
                c == 'æ' -> {
                    if (pendingSpace && out.isNotEmpty()) out.append(' ')
                    pendingSpace = false
                    out.append("ae")
                }
                c == '+' -> {
                    if (pendingSpace && out.isNotEmpty()) out.append(' ')
                    pendingSpace = false
                    out.append('+')
                }
                Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> Unit
                Character.isLetterOrDigit(c) -> {
                    if (pendingSpace && out.isNotEmpty()) out.append(' ')
                    pendingSpace = false
                    out.append(c)
                }
                else -> pendingSpace = true
            }
        }
        return out.toString()
    }
}
