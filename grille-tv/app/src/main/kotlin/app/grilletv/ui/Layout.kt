package app.grilletv.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Place prise par les barres du système et de l'application, et forme générale de l'écran. */
@Immutable
data class ScreenLayout(
    val top: Dp = 0.dp,
    val bottom: Dp = 0.dp,
    /** Écran peu haut : téléphone à l'horizontale. */
    val short: Boolean = false,
    /** Écran large : tablette, ou téléphone à l'horizontale. */
    val wide: Boolean = false,
    val height: Dp = 800.dp,
)

val LocalLayout = staticCompositionLocalOf { ScreenLayout() }
