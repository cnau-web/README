package app.grilletv.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import app.grilletv.R

/** Bricolage Grotesque pour les titres d'affiche, Inter pour tout ce qui se lit. */
object Fonts {
    val Poster = FontFamily(
        Font(R.font.bricolage_semibold, FontWeight.SemiBold),
        Font(R.font.bricolage_bold, FontWeight.Bold),
    )
    val Text = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )
}

object Type {
    private val trimmed = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

    private fun poster(size: Float, line: Float, spacing: Float, weight: FontWeight = FontWeight.Bold) = TextStyle(
        fontFamily = Fonts.Poster, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp, lineHeightStyle = trimmed,
    )

    private fun text(size: Float, line: Float, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) = TextStyle(
        fontFamily = Fonts.Text, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp, lineHeightStyle = trimmed,
    )

    val hero = poster(34f, 35f, -0.5f)
    val page = poster(28f, 31f, -0.4f)
    val title = poster(22f, 25f, -0.2f)
    val section = poster(18.5f, 23f, -0.1f, FontWeight.SemiBold)
    val rank = poster(64f, 64f, -3f)

    val card = text(14f, 18f, FontWeight.SemiBold)
    val body = text(15f, 22.5f)
    val label = text(13f, 17f, FontWeight.Medium)
    val strong = text(13f, 17f, FontWeight.SemiBold)
    val small = text(12f, 16f)
    val tiny = text(10.5f, 13f, FontWeight.SemiBold)

    /** Ligne au-dessus d'un titre : date, chaîne. */
    val overline = text(12f, 15f, FontWeight.SemiBold, 0.2f)

    // Heures seules : des chiffres de même largeur s'alignent d'une ligne à l'autre.
    val hour = label.copy(fontFeatureSettings = "tnum")
    val hourStrong = card.copy(fontFeatureSettings = "tnum")
    val hourSmall = small.copy(fontFeatureSettings = "tnum")
}
