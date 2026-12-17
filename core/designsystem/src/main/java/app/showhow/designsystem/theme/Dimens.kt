package app.showhow.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/* Figma «Spacing» collection. */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val gutter = 20.dp
    val xl = 24.dp
    val section = 32.dp
    val xxl = 40.dp
    val touch = 48.dp
}

/* Figma «Radius» collection. */
object Radius {
    val xs = 8.dp
    val sm = 12.dp
    val item = 14.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val sheet = 28.dp
    val capsule = 32.dp
}

object Shapes {
    val xs = RoundedCornerShape(Radius.xs)
    val sm = RoundedCornerShape(Radius.sm)
    val item = RoundedCornerShape(Radius.item)
    val md = RoundedCornerShape(Radius.md)
    val lg = RoundedCornerShape(Radius.lg)
    val xl = RoundedCornerShape(Radius.xl)
    val sheet = RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet)
    val capsule = RoundedCornerShape(Radius.capsule)
    val full = RoundedCornerShape(percent = 50)
}
