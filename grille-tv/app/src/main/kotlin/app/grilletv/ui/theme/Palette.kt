package app.grilletv.ui.theme

import androidx.compose.ui.graphics.Color
import app.grilletv.core.guide.Genre

/** Une salle de cinéma : tout est sombre, seuls les programmes éclairent. */
object Palette {
    /** Fond de l'application. */
    val Night = Color(0xFF0B0D14)

    /** Surfaces posées sur le fond : cases de la grille, cartes. */
    val Stage = Color(0xFF141823)

    /** Surfaces relevées : logos, champs, menus. */
    val Seat = Color(0xFF1E2333)

    /** Contours et séparations. */
    val Rail = Color(0xFF2C3347)

    /** Texte principal, blanc chaud d'un écran de projection. */
    val Screen = Color(0xFFF4EFE6)
    val Dim = Color(0xFFACB0BD)
    val Faint = Color(0xFF858B9C)

    /** Accent : ce qui est choisi, ce qui est à l'affiche. */
    val Amber = Color(0xFFF5B544)

    /** L'instant présent et le direct. */
    val Coral = Color(0xFFFF5D4B)
    val Mint = Color(0xFF4CC38A)

    fun of(genre: Genre): Color = when (genre) {
        Genre.FILM -> Color(0xFFE8B04A)
        Genre.SERIES -> Color(0xFF8C7BFF)
        Genre.SPORT -> Color(0xFF4CC38A)
        Genre.NEWS -> Color(0xFF5AA9E6)
        Genre.DOCUMENTARY -> Color(0xFF3FB8AF)
        Genre.ENTERTAINMENT -> Color(0xFFF27BA5)
        Genre.KIDS -> Color(0xFFFF9A5A)
        Genre.MUSIC -> Color(0xFFC58BF2)
        Genre.MAGAZINE -> Color(0xFF8FA3BF)
        Genre.ADULT -> Color(0xFFB0506A)
        Genre.OTHER -> Color(0xFF5C647A)
    }
}
