package app.grilletv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.grilletv.ui.theme.Icons
import app.grilletv.ui.theme.Palette
import app.grilletv.ui.theme.Type

/** Pastille de filtre. Choisie, elle s'allume comme un écran. */
@Composable
fun Pill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dot: Color? = null,
) {
    val background by animateColorAsState(if (selected) Palette.Screen else Palette.Seat, label = "fond")
    val foreground by animateColorAsState(if (selected) Palette.Night else Palette.Screen, label = "texte")
    Row(
        modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot != null) Spacer(Modifier.size(8.dp).clip(CircleShape).background(dot))
        if (icon != null) Icon(icon, null, Modifier.size(15.dp), tint = foreground)
        Text(text, style = Type.label, color = foreground, maxLines = 1)
    }
}

/** Choix exclusif compact : pays, présentation. */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier, icon: ((T) -> ImageVector)? = null) {
    Row(modifier.height(34.dp).clip(CircleShape).background(Palette.Seat).padding(3.dp)) {
        for (option in options) {
            val chosen = option == selected
            val background by animateColorAsState(if (chosen) Palette.Amber else Color.Transparent, label = "fond")
            val foreground by animateColorAsState(if (chosen) Palette.Night else Palette.Dim, label = "texte")
            Box(
                Modifier
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(background)
                    .clickable(role = Role.Tab) { onSelect(option) }
                    .semantics { this.selected = chosen }
                    .padding(horizontal = if (icon == null) 12.dp else 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (icon == null) Text(label(option), style = Type.strong, color = foreground, maxLines = 1)
                else Icon(icon(option), label(option), Modifier.size(18.dp), tint = foreground)
            }
        }
    }
}

@Composable
fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Palette.Screen, background: Color = Color.Transparent, size: Dp = 44.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * 0.5f), tint = tint)
    }
}

@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, primary: Boolean = true, hint: String? = null) {
    Row(
        modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (primary) Palette.Amber else Palette.Seat)
            .clickable(role = Role.Button, onClickLabel = hint, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
    ) {
        val color = if (primary) Palette.Night else Palette.Screen
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = color)
        // Sur un petit écran ou en gros caractères, le texte se resserre plutôt que d'être coupé.
        BasicText(text, style = Type.card.copy(color = color), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(10.sp, Type.card.fontSize, 0.5.sp))
    }
}

/** Voile sous les touches de navigation d'Android : le texte qui défile ne s'y mêle pas. */
@Composable
fun BoxScope.NavigationScrim(color: Color) {
    Spacer(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .windowInsetsBottomHeight(WindowInsets.navigationBars)
            .background(Brush.verticalGradient(0f to color.copy(alpha = 0f), 0.4f to color.copy(alpha = 0.9f), 1f to color)),
    )
}

/** Étiquette posée sur une affiche. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color = Palette.Amber, onColor: Color = Palette.Night) {
    Text(
        text,
        style = Type.tiny,
        color = onColor,
        maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(color).padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
fun OutlinedTag(text: String, modifier: Modifier = Modifier, color: Color = Palette.Dim) {
    Text(
        text,
        style = Type.tiny,
        color = color,
        maxLines = 1,
        modifier = modifier.border(1.dp, Palette.Rail, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, hint: String = "", action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.padding(start = 20.dp, end = 12.dp).defaultMinSize(minHeight = 34.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = Type.section, color = Palette.Screen, maxLines = 1)
        if (hint.isNotEmpty()) {
            Spacer(Modifier.width(9.dp))
            Text(hint, style = Type.small, color = Palette.Faint, maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.weight(1f))
        if (action != null) {
            Row(
                Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(action, style = Type.label, color = Palette.Amber)
                Icon(Icons.Forward, null, Modifier.size(13.dp), tint = Palette.Amber)
            }
        }
    }
}

/** Titre d'une partie de l'écran qui regroupe plusieurs rubriques. */
@Composable
fun PartHeader(title: String, note: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = Type.title, color = Palette.Screen)
        Text(note, style = Type.small, color = Palette.Faint)
    }
}

/** Cliquable qui s'enfonce légèrement sous le doigt. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressable(onClick: () -> Unit, onLongClick: (() -> Unit)? = null, label: String? = null): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.965f else 1f, label = "appui")
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(interactionSource = source, indication = null, role = Role.Button, onClickLabel = label, onLongClick = onLongClick, onClick = onClick)
}

/** Avancement du programme à l'antenne. */
@Composable
fun ProgressLine(progress: Float, modifier: Modifier = Modifier, color: Color = Palette.Coral, height: Dp = 3.dp) {
    Box(modifier.height(height).clip(CircleShape).background(Palette.Rail)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).clip(CircleShape).background(color))
    }
}

@Composable
fun RowScope.Push() = Spacer(Modifier.weight(1f))

/** Éteint le bord droit d'une rangée qui se poursuit sous le bouton voisin. */
fun Modifier.fadingEnd(width: Dp = 24.dp): Modifier = drawWithContent {
    drawContent()
    val from = size.width - width.toPx()
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Palette.Night), from, size.width), Offset(from, 0f), Size(width.toPx(), size.height))
}
