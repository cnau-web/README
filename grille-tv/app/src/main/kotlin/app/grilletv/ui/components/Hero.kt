package app.grilletv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type
import kotlin.math.absoluteValue

private val Scrim = Brush.verticalGradient(
    0f to Color(0x990B0D14), 0.16f to Color(0x000B0D14), 0.42f to Color(0x000B0D14), 0.72f to Color(0xB80B0D14), 0.92f to Color(0xFF0B0D14), 1f to Color(0xFF0B0D14),
)

private val Waiting = Brush.verticalGradient(listOf(Palette.Seat, Palette.Night))

/** Les programmes à l'affiche, en pleine largeur, à feuilleter. Sans carte, la place est gardée en attendant. */
@Composable
fun Hero(cards: List<Card>, onOpen: (Card) -> Unit, height: Dp, modifier: Modifier = Modifier, wide: Boolean = false) {
    if (cards.isEmpty()) {
        Box(modifier.fillMaxWidth().height(height).background(Waiting))
        return
    }
    val pager = rememberPagerState { cards.size }
    Box(modifier.fillMaxWidth().height(height)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { cards.getOrNull(it)?.key ?: it }) { page ->
            val card = cards[page]
            Box(Modifier.fillMaxSize().clipToBounds().pressable({ onOpen(card) }, label = "Ouvrir la fiche")) {
                val image = if (wide) card.wide else card.image
                Picture(
                    image,
                    Modifier.fillMaxSize().graphicsLayer {
                        // Léger décalage : l'affiche glisse un peu moins vite que le doigt.
                        val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        translationX = offset * size.width * 0.22f
                        alpha = 1f - offset.absoluteValue.coerceIn(0f, 1f) * 0.4f
                    },
                    card.tint,
                    alignment = Alignment.TopCenter,
                )
                Box(Modifier.fillMaxSize().background(Scrim))
                HeroTexts(card, Modifier.align(Alignment.BottomStart))
            }
        }
        Dots(cards.size, pager.currentPage, Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 6.dp))
    }
}

@Composable
private fun HeroTexts(card: Card, modifier: Modifier) {
    Column(modifier.padding(start = 20.dp, end = 20.dp, bottom = 26.dp).widthIn(max = 620.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            card.channel?.let { ChannelLogo(it, 58.dp, 32.dp) }
            for ((name, icon) in card.platforms.take(3)) PlatformIcon(name, icon, 30.dp)
            if (card.overline.isNotEmpty()) Text(card.overline, style = Type.card, color = Palette.Amber, maxLines = 1)
            if (card.badge.isNotEmpty()) Tag(card.badge, color = card.badgeColor)
        }
        Text(card.title, style = Type.hero, color = Palette.Screen, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (card.score > 0f) Score(card.score)
            Text(card.caption, style = Type.label, color = Palette.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (card.synopsis.isNotEmpty()) Text(card.synopsis, style = Type.label.copy(lineHeight = Type.card.lineHeight), color = Palette.Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Dots(count: Int, current: Int, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(count) { index ->
            val width by animateDpAsState(if (index == current) 22.dp else 6.dp, label = "repère")
            val color by animateColorAsState(if (index == current) Palette.Amber else Palette.Rail, label = "repère")
            Spacer(Modifier.size(width, 4.dp).clip(CircleShape).background(color))
        }
    }
}
