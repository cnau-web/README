package app.grilletv.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type

/** Écran sans contenu : ce qui se passe, et ce que l'on peut faire. */
@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(Palette.Stage), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(28.dp), tint = Palette.Amber)
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = Type.title, color = Palette.Screen, textAlign = TextAlign.Center)
        Text(text, style = Type.body, color = Palette.Dim, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 380.dp))
        if (action != null) {
            Spacer(Modifier.height(6.dp))
            MainButton(action, onAction)
        }
    }
}

/** Silhouettes d'affiches pendant le premier chargement. */
@Composable
fun PosterSkeleton(modifier: Modifier = Modifier, count: Int = 4) {
    val pulse by rememberInfiniteTransition(label = "attente").animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "attente")
    Column(modifier.graphicsLayer { alpha = pulse }.padding(horizontal = 20.dp).semantics { contentDescription = "Chargement" }, verticalArrangement = Arrangement.spacedBy(26.dp)) {
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Block(150.dp, 20.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { repeat(count) { Block(132.dp, 198.dp) } }
            }
        }
    }
}

@Composable
private fun Block(width: Dp, height: Dp) = Spacer(Modifier.size(width, height).clip(RoundedCornerShape(12.dp)).background(Palette.Seat))

/** Point corail qui bat : ce qui se passe en ce moment. */
@Composable
fun LiveDot(modifier: Modifier = Modifier, size: Dp = 7.dp) {
    val beat by rememberInfiniteTransition(label = "direct").animateFloat(0.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "direct")
    Spacer(modifier.size(size).drawBehind { drawCircle(Palette.Coral, alpha = beat) })
}

/** Filet de progression sous l'en-tête pendant une mise à jour. */
@Composable
fun UpdateLine(progress: Float?, checking: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(2.dp)) {
        if (progress != null) {
            Box(Modifier.fillMaxWidth(progress.coerceIn(0.03f, 1f)).height(2.dp).background(Palette.Amber))
        } else if (checking) {
            val shift by rememberInfiniteTransition(label = "vérification").animateFloat(-0.3f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "vérification")
            Spacer(
                Modifier.fillMaxWidth().height(2.dp).drawBehind {
                    drawRect(Palette.Amber.copy(alpha = 0.8f), topLeft = androidx.compose.ui.geometry.Offset(size.width * shift, 0f), size = androidx.compose.ui.geometry.Size(size.width * 0.3f, size.height))
                },
            )
        }
    }
}

@Composable
fun Gap(width: Dp) = Spacer(Modifier.width(width))
