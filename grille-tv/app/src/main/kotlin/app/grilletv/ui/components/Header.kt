package app.grilletv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import kotlin.math.roundToInt

/** Titre d'écran, avec une ligne d'état et les actions à droite. */
@Composable
fun PageHeader(title: String, modifier: Modifier = Modifier, status: String = "", onStatus: (() -> Unit)? = null, statusColor: Color = Palette.Faint, actions: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 20.dp, end = 10.dp, top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.page, color = Palette.Screen, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (status.isNotEmpty()) {
                Text(
                    status,
                    style = Type.small,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (onStatus != null) Modifier.pressable(onStatus) else Modifier,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) { actions() }
    }
}

/** En-tête qui s'efface quand on descend et revient dès qu'on remonte. */
@Stable
class CollapsingState {
    internal var height by mutableFloatStateOf(0f)
    internal var offset by mutableFloatStateOf(0f)

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (kotlin.math.abs(available.x) > kotlin.math.abs(available.y)) return Offset.Zero
            val before = offset
            offset = (before + available.y).coerceIn(-height, 0f)
            return Offset(0f, offset - before)
        }
    }

    fun show() {
        offset = 0f
    }
}

@Composable
fun rememberCollapsingState(): CollapsingState = remember { CollapsingState() }

@Composable
fun Collapsing(state: CollapsingState, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minHeight = 0))
            state.height = placeable.height.toFloat()
            val offset = state.offset.coerceIn(-state.height, 0f)
            layout(placeable.width, (placeable.height + offset).roundToInt().coerceAtLeast(0)) { placeable.place(0, offset.roundToInt()) }
        }.graphicsLayer { alpha = if (state.height == 0f) 1f else (1f + state.offset / state.height).coerceIn(0f, 1f) },
    ) { content() }
}
