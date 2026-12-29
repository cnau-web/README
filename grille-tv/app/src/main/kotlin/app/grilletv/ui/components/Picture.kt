package app.grilletv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import coil3.compose.AsyncImage

/**
 * Image distante. Pendant le chargement, un dégradé dans la couleur du genre ; si l'image manque,
 * une affiche typographique plutôt qu'un cadre vide.
 */
@Composable
fun Picture(
    url: String,
    modifier: Modifier = Modifier,
    tint: Color = Palette.Seat,
    title: String = "",
    titleStyle: TextStyle = Type.title,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
) {
    var failed by remember(url) { mutableStateOf(url.isEmpty()) }
    val glow = remember(tint) { Brush.linearGradient(listOf(lerp(tint, Palette.Night, 0.55f), lerp(tint, Palette.Night, 0.86f))) }
    Box(modifier.background(if (failed) glow else Brush.linearGradient(listOf(Palette.Seat, Palette.Stage)))) {
        if (!failed) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = contentScale,
                alignment = alignment,
                onError = { failed = true },
                modifier = Modifier.matchParentSize(),
            )
        } else if (title.isNotEmpty()) {
            Text(
                title,
                style = titleStyle,
                color = Palette.Screen,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp),
            )
        }
    }
}
