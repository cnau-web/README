package app.grilletv.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.grilletv.core.guide.Genre
import app.grilletv.core.schedule.Channel
import app.grilletv.data.CardStyle
import app.grilletv.data.Density
import app.grilletv.data.GuideMode
import app.grilletv.ui.MainViewModel
import app.grilletv.ui.components.ChannelLogo
import app.grilletv.ui.components.Segmented
import app.grilletv.ui.components.pressable
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type

/** Choix de l'affichage : quatre façons de lire le guide, trois tailles. */
@Composable
fun DisplaySheet(model: MainViewModel) {
    val settings by model.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Handle()
        Text("Affichage du guide", style = Type.title, color = Palette.Screen)
        for (pair in GuideMode.values().toList().chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (mode in pair) ModeCard(mode, settings.guideMode == mode, Modifier.weight(1f)) { model.change { it.copy(guideMode = mode) } }
            }
        }
        Labelled("Taille") { Segmented(Density.values().toList(), settings.density, { it.label }, { d -> model.change { it.copy(density = d) } }) }
        Labelled("Ce soir, À venir, Streaming") { Segmented(CardStyle.values().toList(), settings.cardStyle, { it.label }, { c -> model.change { it.copy(cardStyle = c) } }) }
    }
}

@Composable
internal fun Handle() {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalArrangement = Arrangement.Center) {
        Spacer(Modifier.size(38.dp, 4.dp).clip(CircleShape).background(Palette.Rail))
    }
}

@Composable
private fun Labelled(label: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.label, color = Palette.Dim, modifier = Modifier.weight(1f))
        content()
    }
}

@Composable
private fun ModeCard(mode: GuideMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .pressable(onClick)
            .semantics { this.selected = selected }
            .clip(shape)
            .background(if (selected) Palette.Seat else Palette.Night.copy(alpha = 0.5f))
            .border(if (selected) 2.dp else 1.dp, if (selected) Palette.Amber else Palette.Rail, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(74.dp)) { miniature(mode) }
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(mode.label, style = Type.card, color = Palette.Screen)
            if (selected) Icon(Icons.Check, null, Modifier.size(14.dp), tint = Palette.Amber)
        }
        Text(mode.hint, style = Type.small, color = Palette.Faint, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Croquis de l'affichage, aux couleurs des genres. */
private fun DrawScope.miniature(mode: GuideMode) {
    val colors = listOf(Genre.FILM, Genre.SERIES, Genre.NEWS, Genre.SPORT, Genre.DOCUMENTARY, Genre.ENTERTAINMENT).map { Palette.of(it) }
    val gap = 3.dp.toPx()
    val radius = CornerRadius(4.dp.toPx())
    fun block(x: Float, y: Float, w: Float, h: Float, color: Color, alpha: Float = 0.75f) = drawRoundRect(color, Offset(x, y), Size(w - gap, h - gap), radius, alpha = alpha)
    when (mode) {
        GuideMode.GRID -> {
            val h = size.height / 4
            val rows = listOf(listOf(0.42f, 0.3f, 0.28f), listOf(0.22f, 0.5f, 0.28f), listOf(0.6f, 0.4f), listOf(0.3f, 0.26f, 0.44f))
            val head = size.width * 0.15f
            rows.forEachIndexed { r, parts ->
                block(0f, r * h, head, h, Palette.Dim, 0.5f)
                var x = head
                parts.forEachIndexed { i, part ->
                    val w = part * (size.width - head)
                    block(x, r * h, w, h, colors[(r * 2 + i) % colors.size])
                    x += w
                }
            }
            drawLine(Palette.Coral, Offset(size.width * 0.46f, 0f), Offset(size.width * 0.46f, size.height), 2.dp.toPx())
        }
        GuideMode.LIST -> {
            val h = size.height / 3
            repeat(3) { r ->
                block(0f, r * h, size.width * 0.18f, h, Palette.Dim, 0.5f)
                block(size.width * 0.21f, r * h + h * 0.1f, size.width * 0.42f, h * 0.36f, Palette.Screen, 0.8f)
                block(size.width * 0.21f, r * h + h * 0.55f, size.width * 0.3f, h * 0.26f, Palette.Coral, 0.9f)
                block(size.width * 0.7f, r * h, size.width * 0.3f + gap, h, colors[r])
            }
        }
        GuideMode.MOSAIC -> {
            val w = (size.width + gap) / 3
            val h = (size.height + gap) / 2
            repeat(6) { i -> block((i % 3) * w, (i / 3) * h, w, h, colors[i]) }
        }
        GuideMode.COLUMNS -> {
            val w = (size.width + gap) / 4
            val columns = listOf(listOf(0.3f, 0.45f, 0.25f), listOf(0.55f, 0.45f), listOf(0.2f, 0.35f, 0.45f), listOf(0.4f, 0.6f))
            val head = size.height * 0.18f
            columns.forEachIndexed { c, parts ->
                block(c * w, 0f, w, head, Palette.Dim, 0.5f)
                var y = head
                parts.forEachIndexed { i, part ->
                    val h = part * (size.height + gap - head)
                    block(c * w, y, w, h, colors[(c + i * 2) % colors.size])
                    y += h
                }
            }
        }
    }
}

/** Actions sur une chaîne, ouvertes par un appui long. */
@Composable
fun ChannelMenu(channel: Channel, model: MainViewModel, onOpen: () -> Unit, onDone: () -> Unit) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val favourite = channel.key in settings.favourites
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
        Handle()
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ChannelLogo(channel, 72.dp, 46.dp)
            Column {
                Text(channel.name, style = Type.title, color = Palette.Screen, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(channel.identity.themes[0].label + " · " + channel.country.label, style = Type.small, color = Palette.Faint)
            }
        }
        MenuRow(if (favourite) Icons.StarFilled else Icons.Star, if (favourite) "Retirer des favoris" else "Ajouter aux favoris") {
            model.graph.settings.toggleFavourite(channel.key)
            onDone()
        }
        if (favourite && settings.favourites.first() != channel.key) {
            MenuRow(Icons.Star, "Placer en tête des favoris") {
                model.change { it.copy(favourites = listOf(channel.key) + (it.favourites - channel.key)) }
                onDone()
            }
        }
        MenuRow(Icons.Tv, "Voir toute sa programmation", onOpen)
        MenuRow(Icons.Hide, "Masquer cette chaîne") {
            model.graph.settings.setHidden(channel.key, true)
            onDone()
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = Palette.Amber)
        Text(text, style = Type.body, color = Palette.Screen)
    }
}
