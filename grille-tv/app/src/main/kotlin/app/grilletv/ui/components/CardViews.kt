package app.grilletv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.grilletv.ui.Format
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type

private val Frame = RoundedCornerShape(14.dp)
private val Edge = Color(0x14FFFFFF)
private val Fade = Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color(0x330B0D14), 1f to Color(0xE60B0D14))

/** Affiche verticale. Sans affiche officielle, l'image du guide reçoit le titre en lettres d'affiche. */
@Composable
fun PosterCard(card: Card, onOpen: (Card) -> Unit, modifier: Modifier = Modifier, width: Dp = 136.dp) {
    Column(modifier.width(width).pressable({ onOpen(card) }, label = "Ouvrir la fiche"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(Frame).border(1.dp, Edge, Frame)) {
                Picture(card.image, Modifier.fillMaxSize(), card.tint, card.title)
                if (card.portrait.isEmpty() && card.landscape.isNotEmpty()) {
                    Box(Modifier.fillMaxSize().background(Fade))
                    Text(
                        card.title,
                        style = Type.section.copy(shadow = Shadow(Color(0xCC0B0D14), blurRadius = 12f)),
                        color = Palette.Screen,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = 12.dp),
                    )
                }
                if (card.badge.isNotEmpty()) Tag(card.badge, Modifier.align(Alignment.TopStart).padding(8.dp), card.badgeColor)
                Row(Modifier.align(Alignment.BottomEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for ((name, icon) in card.platforms.take(if (card.rank >= 10) 2 else 3)) PlatformIcon(name, icon, 24.dp)
                }
            }
            if (card.rank > 0) {
                Text(
                    card.rank.toString(),
                    style = Type.rank.copy(shadow = Shadow(Color(0xFF0B0D14), blurRadius = 18f)),
                    color = Palette.Screen,
                    modifier = Modifier.align(Alignment.BottomStart).offset(x = 4.dp, y = 12.dp),
                )
            }
        }
        CardTexts(card, brief = true)
    }
}

/** Image horizontale : sport, documentaires, divertissement. */
@Composable
fun WideCard(card: Card, onOpen: (Card) -> Unit, modifier: Modifier = Modifier, width: Dp = 232.dp) {
    Column(modifier.width(width).pressable({ onOpen(card) }, label = "Ouvrir la fiche"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(Frame).border(1.dp, Edge, Frame)) {
            Picture(card.wide, Modifier.fillMaxSize(), card.tint, card.title, Type.section)
            if (card.badge.isNotEmpty()) Tag(card.badge, Modifier.align(Alignment.TopStart).padding(8.dp), card.badgeColor)
        }
        CardTexts(card)
    }
}

@Composable
private fun CardTexts(card: Card, brief: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (card.overline.isNotEmpty() || card.channel != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                card.channel?.let { ChannelLogo(it, 34.dp, 20.dp) }
                Text(card.overline, style = Type.overline, color = Palette.Amber, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(1.dp))
        }
        Text(card.title, style = Type.card, color = Palette.Screen, maxLines = 2, overflow = TextOverflow.Ellipsis)
        CaptionLine(card, brief)
    }
}

@Composable
private fun CaptionLine(card: Card, brief: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // Sur une affiche, les logos des plateformes sont déjà sur l'image.
        if (!brief) for ((name, icon) in card.platforms.take(3)) PlatformIcon(name, icon, 18.dp)
        if (card.score > 0f) Score(card.score)
        Text(if (brief) card.brief else card.caption, style = Type.small, color = Palette.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Score(value: Float, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(Icons.StarFilled, null, Modifier.size(11.dp), tint = Palette.Amber)
        Text(Format.score(value), style = Type.small.copy(fontWeight = Type.strong.fontWeight), color = Palette.Screen)
    }
}

@Composable
fun PlatformIcon(name: String, url: String, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * 0.24f)
    Picture(url, modifier.size(size).clip(shape).border(1.dp, Edge, shape), Palette.Seat, name.take(1), Type.tiny)
}

/** Présentation en liste : tout tient sur une ligne, résumé compris. */
@Composable
fun CardRow(card: Card, onOpen: (Card) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().pressable({ onOpen(card) }, label = "Ouvrir la fiche").padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val shape = RoundedCornerShape(10.dp)
        Box(Modifier.width(72.dp).aspectRatio(2f / 3f).clip(shape).border(1.dp, Edge, shape)) {
            Picture(card.image, Modifier.fillMaxSize(), card.tint, card.title, Type.tiny)
            if (card.rank > 0) Text(card.rank.toString(), style = Type.page.copy(shadow = Shadow(Color(0xFF0B0D14), blurRadius = 14f)), color = Palette.Screen, modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (card.overline.isNotEmpty() || card.channel != null || card.badge.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    card.channel?.let { ChannelLogo(it, 34.dp, 20.dp) }
                    if (card.overline.isNotEmpty()) Text(card.overline, style = Type.overline, color = Palette.Amber, maxLines = 1)
                    if (card.badge.isNotEmpty()) Tag(card.badge, color = card.badgeColor)
                }
            }
            Text(card.title, style = Type.card, color = Palette.Screen, maxLines = 1, overflow = TextOverflow.Ellipsis)
            CaptionLine(card)
            if (card.synopsis.isNotEmpty()) Text(card.synopsis, style = Type.small, color = Palette.Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Rangée d'affiches à faire défiler. */
@Composable
fun Rail(cards: List<Card>, onOpen: (Card) -> Unit, modifier: Modifier = Modifier, wide: Boolean = false) {
    LazyRow(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(cards, key = { it.key }) { card -> if (wide) WideCard(card, onOpen) else PosterCard(card, onOpen) }
    }
}
