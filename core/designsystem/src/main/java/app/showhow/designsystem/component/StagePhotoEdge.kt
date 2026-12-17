package app.showhow.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.StageColors

object StagePhotoFrame {
    val SideInset = 20.dp
    val HeaderGap = 8.dp
    val Radius = 16.dp
}

/** Covers the photo's two cut corners in the fixed header's coordinate space. */
@Composable
fun StagePhotoEdge(
    headerBottom: Dp,
    photoHeight: () -> Dp,
    scrollUpPx: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(modifier.drawWithCache {
        val header = headerBottom.toPx()
        val gap = StagePhotoFrame.HeaderGap.toPx()
        val left = StagePhotoFrame.SideInset.roundToPx().toFloat()
        val right = size.width - left
        val maxRadius = minOf(StagePhotoFrame.Radius.toPx(), (right - left) / 2f)
        val opening = Path()
        onDrawBehind {
            val height = photoHeight().toPx()
            val top = header + gap - scrollUpPx()
            val bottom = top + height
            // Once the photo is gone, leave the thumbnails and sheet to their own drawing.
            if (height <= 0f || bottom <= header || maxRadius <= 0f) return@onDrawBehind
            val radius = minOf(maxRadius, (bottom - header) / 2f)
            if (top >= header + radius) return@onDrawBehind

            opening.reset()
            opening.addRoundRect(RoundRect(
                left = left, top = header, right = right, bottom = header + radius * 2f,
                topLeftCornerRadius = CornerRadius(radius), topRightCornerRadius = CornerRadius(radius),
            ))
            clipPath(opening, ClipOp.Difference) {
                drawRect(StageColors.bgStage, Offset(left, header), Size(radius, radius))
                drawRect(StageColors.bgStage, Offset(right - radius, header), Size(radius, radius))
            }
        }
    })
}
