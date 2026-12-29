package app.grilletv.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val Colors = darkColorScheme(
    primary = Palette.Amber,
    onPrimary = Palette.Night,
    primaryContainer = Palette.Seat,
    onPrimaryContainer = Palette.Screen,
    secondary = Palette.Amber,
    onSecondary = Palette.Night,
    secondaryContainer = Palette.Rail,
    onSecondaryContainer = Palette.Screen,
    tertiary = Palette.Coral,
    background = Palette.Night,
    onBackground = Palette.Screen,
    surface = Palette.Night,
    onSurface = Palette.Screen,
    surfaceVariant = Palette.Seat,
    onSurfaceVariant = Palette.Dim,
    surfaceContainerLowest = Palette.Night,
    surfaceContainerLow = Palette.Stage,
    surfaceContainer = Palette.Stage,
    surfaceContainerHigh = Palette.Seat,
    surfaceContainerHighest = Palette.Seat,
    outline = Palette.Rail,
    outlineVariant = Palette.Rail,
    error = Palette.Coral,
    onError = Palette.Night,
)

@Composable
fun GrilleTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors) {
        CompositionLocalProvider(
            LocalContentColor provides Palette.Screen,
            LocalIndication provides ripple(color = Palette.Screen),
            content = content,
        )
    }
}
