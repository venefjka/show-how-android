package app.showhow.designsystem.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/*
 * Figma effect styles «Elevation/…» as layered Compose shadows. Order matches Figma
 * (first layer drawn first). A 0-radius layer with spread 1 is the fine edge ring.
 */
enum class Elevation { LiftSoft, Popup, PopupDark, Floating, Create, InverseBar, CardRaised, Badge, Chip, Photo, Paper, Knob, Loupe }

private fun ink(alpha: Int) = Color(0x151515).copy(alpha = alpha / 255f)
private fun black(alpha: Int) = Color.Black.copy(alpha = alpha / 255f)
private fun white(alpha: Int) = Color.White.copy(alpha = alpha / 255f)
private fun drop(y: Int, blur: Int, color: Color, spread: Int = 0) =
    Shadow(radius = blur.dp, color = color, spread = spread.dp, offset = DpOffset(0.dp, y.dp))

private fun layers(e: Elevation): List<Shadow> = when (e) {
    Elevation.LiftSoft -> listOf(drop(1, 3, ink(0x0D)), drop(6, 18, ink(0x12)))
    Elevation.Popup -> listOf(drop(0, 0, ink(0x0D), 1), drop(18, 44, ink(0x2E)))
    Elevation.PopupDark -> listOf(drop(0, 0, white(0x0D), 1), drop(12, 32, black(0x47)))
    Elevation.Floating -> listOf(drop(1, 1, ink(0x0A)), drop(12, 32, ink(0x24)))
    Elevation.Create -> listOf(drop(4, 14, Color(0xFFB83B34).copy(alpha = 0x47 / 255f)))
    Elevation.InverseBar -> listOf(drop(14, 34, ink(0x4D)), drop(2, 6, ink(0x33)))
    Elevation.CardRaised -> listOf(drop(1, 3, ink(0x0D)), drop(10, 28, ink(0x1A)))
    Elevation.Badge -> listOf(drop(2, 6, ink(0x29)))
    Elevation.Chip -> listOf(drop(6, 16, ink(0x29)))
    Elevation.Photo -> listOf(drop(10, 28, ink(0x29)))
    Elevation.Paper -> listOf(drop(1, 2, ink(0x0F)), drop(12, 30, ink(0x24)))
    Elevation.Knob -> listOf(drop(0, 0, black(0x1F), 1), drop(1, 4, black(0x73)))
    Elevation.Loupe -> listOf(drop(6, 18, black(0x66)))
}

/** Draws the elevation's shadow layers behind the content. Apply before `background`. */
fun Modifier.elevation(e: Elevation, shape: Shape): Modifier =
    layers(e).fold(this) { m, s -> m.dropShadow(shape, s) }

/** Fine inner edge used by «Lift Soft» and «Material/Glass». Apply after `background`. */
fun Modifier.innerEdge(shape: Shape, color: Color): Modifier =
    innerShadow(shape, Shadow(radius = 0.dp, color = color, spread = 1.dp))
