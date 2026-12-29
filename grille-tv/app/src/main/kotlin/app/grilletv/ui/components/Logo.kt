package app.grilletv.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.grilletv.core.schedule.Channel
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import java.util.concurrent.ConcurrentHashMap

/** Logos trop sombres pour un fond de nuit, repérés à leur premier affichage. */
private val darkLogos = ConcurrentHashMap<String, Boolean>()

private val LightTile = Color(0xFFE9E5DC)

@Composable
fun ChannelLogo(channel: Channel, width: Dp, height: Dp, modifier: Modifier = Modifier, tile: Color = Palette.Seat) {
    Logo(channel.logo, channel.name, width, height, modifier, tile)
}

/** Logo posé sur une tuile, claire ou sombre selon ses couleurs ; à défaut de logo, le nom de la chaîne. */
@Composable
fun Logo(url: String, name: String, width: Dp, height: Dp, modifier: Modifier = Modifier, tile: Color = Palette.Seat) {
    var failed by remember(url) { mutableStateOf(url.isEmpty()) }
    var dark by remember(url) { mutableStateOf(darkLogos[url] ?: false) }
    val radius = if (height < 30.dp) 6.dp else 9.dp
    Box(
        modifier.size(width, height).clip(RoundedCornerShape(radius)).background(if (dark && !failed) LightTile else tile),
        contentAlignment = Alignment.Center,
    ) {
        if (failed) {
            Text(
                if (height < 30.dp) initials(name) else name,
                style = Type.tiny,
                color = Palette.Screen,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else {
            val context = LocalContext.current
            AsyncImage(
                model = remember(url) { ImageRequest.Builder(context).data(url).allowHardware(false).build() },
                contentDescription = name,
                contentScale = ContentScale.Fit,
                onSuccess = { state -> if (!darkLogos.containsKey(url)) dark = isDark(state.result.image.toBitmap()).also { darkLogos[url] = it } },
                onError = { failed = true },
                modifier = Modifier.fillMaxSize().padding(horizontal = width * 0.11f, vertical = height * 0.15f),
            )
        }
    }
}

/** « Discovery Channel » devient « DC », « TF1 » reste « TF1 ». */
internal fun initials(name: String): String {
    val words = name.split(' ', '-', '’', '\'').filter { it.isNotEmpty() && it[0].isLetterOrDigit() }
    return if (words.size < 2 || name.length <= 5) name.take(5) else words.take(4).joinToString("") { it.take(1).uppercase() }
}

/** Vrai si les pixels visibles du logo sont presque tous sombres. */
internal fun isDark(bitmap: Bitmap): Boolean {
    val steps = 28
    var visible = 0
    var light = 0
    for (i in 0 until steps) {
        for (k in 0 until steps) {
            val pixel = bitmap.getPixel(bitmap.width * i / steps, bitmap.height * k / steps)
            if (android.graphics.Color.alpha(pixel) < 140) continue
            visible++
            val luminance = 0.299f * android.graphics.Color.red(pixel) + 0.587f * android.graphics.Color.green(pixel) + 0.114f * android.graphics.Color.blue(pixel)
            if (luminance > 62f) light++
        }
    }
    return visible > 12 && light < visible * 0.08f
}
