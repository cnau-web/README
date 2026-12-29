package app.grilletv.ui.guide

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import app.grilletv.core.guide.Genre
import app.grilletv.core.schedule.Channel
import app.grilletv.core.schedule.Programme
import app.grilletv.ui.Format
import app.grilletv.ui.theme.Palette

/** Couleurs d'une case selon son genre et son état. */
class CellColors(val accent: Color) {
    val rest = lerp(Palette.Stage, accent, 0.09f)
    val airing = lerp(Palette.Stage, accent, 0.17f)
    val played = lerp(Palette.Stage, accent, 0.33f)

    companion object {
        private val ALL = Genre.values().associateWith { CellColors(Palette.of(it)) }
        fun of(genre: Genre): CellColors = ALL.getValue(genre)
    }
}

/** Texte déjà mis en forme, refait seulement si la place disponible change. [brief] le remplace là où il ne tient pas. */
class FittedText(private val text: String, private val brief: String? = null) {
    private var width = -1
    private var lines = 0
    private var style: TextStyle? = null
    private var layout: TextLayoutResult? = null

    fun fit(measurer: TextMeasurer, style: TextStyle, width: Int, lines: Int): TextLayoutResult {
        val known = layout
        if (known != null && this.width == width && this.lines == lines && this.style === style) return known
        val room = Constraints(maxWidth = width)
        var fresh = measurer.measure(text, style, TextOverflow.Ellipsis, maxLines = lines, constraints = room)
        // Plutôt un titre abrégé qu'un mot coupé en deux.
        if (brief != null && fresh.isLineEllipsized(0)) fresh = measurer.measure(brief, style, TextOverflow.Clip, softWrap = false, maxLines = 1, constraints = room)
        else if (fresh.lineCount > 1 && isBroken(fresh)) fresh = measurer.measure(text, style, TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = room)
        this.width = width
        this.lines = lines
        this.style = style
        layout = fresh
        return fresh
    }

    private fun isBroken(layout: TextLayoutResult): Boolean {
        val end = layout.getLineEnd(0)
        return end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
    }
}

/** Ce qu'il faut pour dessiner un programme, lu une seule fois dans le guide. */
class Cell(programme: Programme) {
    val start = programme.start
    val stop = programme.stop
    val live = programme.isLive
    val filler = programme.isFiller
    val colors = CellColors.of(programme.genre)

    // Pour un match, l'affiche compte plus que la compétition.
    private val match = programme.genre == Genre.SPORT && programme.context.isNotEmpty()
    val title = FittedText(programme.headline)
    val detail = FittedText(
        buildString {
            append(Format.time(start))
            val more = when {
                live -> "Direct"
                match -> programme.context
                programme.episodeCode.isNotEmpty() -> programme.episodeCode
                programme.genre != Genre.OTHER -> programme.labels.substringBefore(", ").ifEmpty { programme.genre.label }
                else -> ""
            }
            if (more.isNotEmpty()) append(" · ").append(more)
        },
        brief = Format.time(start),
    )
    val third = FittedText(
        when {
            match -> if (live) programme.context else ""
            programme.episodeTitle.isNotEmpty() -> programme.episodeTitle
            programme.year > 0 -> listOf(programme.year.toString(), programme.country).filter { it.isNotEmpty() }.joinToString(" · ")
            else -> ""
        },
    )
    val hasThird = if (match) live else programme.episodeTitle.isNotEmpty() || programme.year > 0

    /** Résumé, pour les hautes cases du mode colonnes. */
    val synopsis by lazy(LazyThreadSafetyMode.NONE) { FittedText(programme.description) }
    val hasSynopsis = programme.hasDescription
}

/** Cases d'une chaîne, gardées tant que sa ligne est à l'écran. */
class CellRow(val channel: Channel) {
    private val cells = HashMap<Int, Cell>()

    fun cell(position: Int): Cell {
        if (cells.size > 120) cells.clear()
        return cells.getOrPut(position) { Cell(channel.programme(position)) }
    }
}
