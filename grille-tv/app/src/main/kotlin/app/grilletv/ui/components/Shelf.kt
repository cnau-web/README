package app.grilletv.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.grilletv.data.CardStyle

/** Une rubrique : rangée d'affiches ou liste détaillée, selon la présentation choisie. */
fun LazyListScope.shelf(
    key: String,
    title: String,
    cards: List<Card>,
    style: CardStyle,
    onOpen: (Card) -> Unit,
    hint: String = "",
    wide: Boolean = false,
    /** Nombre de lignes montrées en liste avant « Tout voir ». */
    preview: Int = 5,
    expanded: Boolean = false,
    onExpand: (() -> Unit)? = null,
) {
    if (cards.isEmpty()) return
    val list = style == CardStyle.LIST
    val more = list && !expanded && cards.size > preview && onExpand != null
    item("$key-titre", "titre") {
        SectionHeader(title, Modifier.padding(top = 22.dp, bottom = 8.dp), hint, if (more) "Tout voir" else null, { onExpand?.invoke() })
    }
    if (list) {
        items(if (more) cards.take(preview) else cards, key = { "$key-${it.key}" }, contentType = { "ligne" }) { CardRow(it, onOpen) }
    } else {
        item("$key-rangée", if (wide) "rangée-large" else "rangée") { Rail(cards, onOpen, wide = wide) }
    }
}

fun LazyListScope.gap(key: String, height: Int) = item(key) { Spacer(Modifier.height(height.dp)) }
