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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object StepSheetFrame {
    val TopRadius = 28.dp
    val StageOverlap = 24.dp
    val HeaderGap = 12.dp
}

/** Covers the header gap and the two upper corners once the scrolling sheet reaches the header. */
@Composable
fun StepSheetEdge(
    headerBottom: Dp,
    stageColor: Color,
    sheetTopPx: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(modifier.drawWithCache {
        val header = headerBottom.toPx()
        val lip = header + StepSheetFrame.HeaderGap.toPx()
        val radius = StepSheetFrame.TopRadius.toPx().coerceAtMost(size.width / 2f)
        val sheetOpening = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f, top = lip, right = size.width, bottom = lip + radius * 2,
                    topLeftCornerRadius = CornerRadius(radius), topRightCornerRadius = CornerRadius(radius),
                ),
            )
        }
        onDrawBehind {
            if (sheetTopPx() <= lip) clipPath(sheetOpening, ClipOp.Difference) {
                drawRect(stageColor, Offset(0f, header), Size(size.width, lip + radius - header))
            }
        }
    })
}
