package app.showhow.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import app.showhow.designsystem.theme.StageColors

/** Backs the scrolling stage with its own color if overscroll exposes the viewport underneath. */
fun Modifier.stageBackdrop(stageBottomPx: () -> Float): Modifier = drawBehind {
    val bottom = stageBottomPx().coerceIn(0f, size.height)
    if (bottom > 0f) drawRect(StageColors.bgStage, size = Size(size.width, bottom))
}
