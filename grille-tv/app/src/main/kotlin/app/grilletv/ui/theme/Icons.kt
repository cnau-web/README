package app.grilletv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Pictogrammes au trait, dessinés sur une même trame de 24 points. */
object Icons {
    private fun icon(name: String, vararg strokes: String, fill: String? = null, width: Float = 1.9f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            if (fill != null) addPath(addPathNodes(fill), fill = SolidColor(Color.Black))
            for (path in strokes) {
                addPath(
                    addPathNodes(path),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private const val STAR = "M12 2.8l2.84 5.76 6.36.93-4.6 4.48 1.09 6.33L12 17.31 6.31 20.3l1.09-6.33-4.6-4.48 6.36-.93z"
    private const val CALENDAR = "M5.500 4.500h13a2.500 2.500 0 0 1 2.500 2.500v11.500a2.500 2.500 0 0 1-2.500 2.500h-13a2.500 2.500 0 0 1-2.500-2.500V7a2.500 2.500 0 0 1 2.500-2.500z"

    val Guide = icon("Guide", "M3.500 5.500h6.500", "M14.500 5.500h6", "M3.500 12h9.500", "M17.500 12h3", "M3.500 18.500h4", "M12 18.500h8.500", width = 2.6f)
    val Moon = icon("Ce soir", "M12.200 3.200a6.400 6.400 0 0 0 8.600 8.600 8.900 8.900 0 1 1-8.600-8.600z")
    val Calendar = icon("À venir", CALENDAR, "M8 2.500v4", "M16 2.500v4", "M3 10h18", "M9 15.500l2.200 2.200 4-4.200")
    val Play = icon("Streaming", "M6 3.500h12a3 3 0 0 1 3 3v11a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3v-11a3 3 0 0 1 3-3z", "M10 8.500l5.500 3.500-5.500 3.500z")
    val Search = icon("Recherche", "M11 3.500a7.500 7.500 0 1 0 0 15 7.500 7.500 0 0 0 0-15z", "M20.500 20.500l-4.100-4.100")
    val Settings = icon("Réglages", "M20.500 6H13", "M8.500 6h-5", "M20.500 12h-8", "M8 12H3.500", "M20.500 18h-5.500", "M10.500 18h-7", "M10.750 3.800v4.400", "M10.250 9.800v4.400", "M12.750 15.800v4.400")
    val Star = icon("Favori", STAR)
    val StarFilled = icon("Favori choisi", STAR, fill = STAR)
    val Share = icon("Partager", "M12 15V3.500", "M7.500 7.500L12 3l4.500 4.500", "M5 12.500V18a2.500 2.500 0 0 0 2.500 2.500h9A2.500 2.500 0 0 0 19 18v-5.500")
    val PlayFilled = icon("Lire", fill = "M8 5.140v13.720c0 .800.870 1.300 1.560.880l11.200-6.860a1.030 1.030 0 0 0 0-1.760L9.560 4.260C8.870 3.840 8 4.340 8 5.140z")
    val Close = icon("Fermer", "M18 6L6 18", "M6 6l12 12", width = 2.2f)
    val Back = icon("Retour", "M11.500 18.500L5 12l6.500-6.500", "M5.500 12H19.500", width = 2.1f)
    val Forward = icon("Suivant", "M9 5.500l6.500 6.500L9 18.500", width = 2.1f)
    val Down = icon("Dérouler", "M5.500 9l6.500 6.500L18.500 9", width = 2.1f)
    val List = icon("Liste", "M9 6h11.500", "M9 12h11.500", "M9 18h11.500", "M4 6h.010", "M4 12h.010", "M4 18h.010", width = 2.3f)
    val Mosaic = icon("Mosaïque", "M4 3.500h5.500v7H4z", "M14.500 3.500H20v4.500h-5.500z", "M14.500 13H20v7.500h-5.500z", "M4 15.500h5.500v5H4z")
    val Columns = icon("Colonnes", "M5.500 3.500h13a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2v-13a2 2 0 0 1 2-2z", "M9.200 3.500v17", "M14.800 3.500v17")
    val Posters = icon("Affiches", "M5 4.500h4.500a1.500 1.500 0 0 1 1.500 1.500v12a1.500 1.500 0 0 1-1.500 1.500H5A1.500 1.500 0 0 1 3.500 18V6A1.500 1.500 0 0 1 5 4.500z", "M14.500 4.500H19A1.500 1.500 0 0 1 20.500 6v12a1.500 1.500 0 0 1-1.500 1.500h-4.500A1.500 1.500 0 0 1 13 18V6a1.500 1.500 0 0 1 1.500-1.500z")
    val AddToCalendar = icon("Ajouter à l'agenda", CALENDAR, "M8 2.500v4", "M16 2.500v4", "M3 10h18", "M12 12.800v5", "M9.500 15.300h5")
    val Hide = icon("Masquer", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z", "M8 12h8")
    val Refresh = icon("Mettre à jour", "M20.500 12a8.500 8.500 0 1 1-2.500-6l2.500 2.500", "M20.500 3.500v5h-5")
    val Clock = icon("Heure", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z", "M12 7.500V12l3 2")
    val External = icon("Ouvrir", "M14.500 4h5.500v5.500", "M20 4l-9 9", "M18 14v4a2.500 2.500 0 0 1-2.500 2.500H6.500A2.500 2.500 0 0 1 4 18V8.500A2.500 2.500 0 0 1 6.500 6H10.500")
    val Check = icon("Choisi", "M4.500 12.500l5 5L19.500 7", width = 2.3f)
    val Info = icon("Information", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z", "M12 16v-4.500", "M12 8h.010", width = 2f)
    val Tv = icon("Chaîne", "M5 7.500h14a2 2 0 0 1 2 2V18a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V9.500a2 2 0 0 1 2-2z", "M16.500 3L12 7.500 7.500 3")
}
