package vg.nat.rover

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal data class RoverPalette(
    val background: Color = Color.White,
    val foreground: Color = Color.Black,
    val accent: Color = Color.Black,
    val pressedFeedback: Boolean = true
)

internal val LocalPalette = staticCompositionLocalOf { RoverPalette() }

internal fun AppSettings.palette(): RoverPalette = RoverPalette(
    background = Color(android.graphics.Color.parseColor(background)),
    foreground = Color(android.graphics.Color.parseColor(foreground)),
    accent = Color(android.graphics.Color.parseColor(accent)),
    pressedFeedback = pressedFeedback == "invert"
)
