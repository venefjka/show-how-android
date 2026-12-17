package app.showhow.feature.constructor

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** One line behind the moving rows, bounded by the translated markers that stay in the list. */
internal fun Modifier.dragRail(
    list: LazyListState,
    ids: List<String>,
    draggedId: String,
    heights: Map<String, Int>,
    shifts: Map<String, State<Float>>,
    color: Color,
): Modifier = drawBehind {
    val first = ids.firstOrNull { it != draggedId } ?: return@drawBehind
    val last = ids.last { it != draggedId }
    if (first == last) return@drawBehind
    val info = list.layoutInfo
    var top = Float.POSITIVE_INFINITY
    var bottom = Float.NEGATIVE_INFINITY
    for (item in info.visibleItemsInfo) {
        val id = item.key as? String ?: continue
        if (id == draggedId) continue
        val height = heights[id] ?: continue
        val center = item.offset - info.viewportStartOffset + height / 2f + (shifts[id]?.value ?: 0f)
        top = minOf(top, center)
        bottom = maxOf(bottom, center)
    }
    val firstVisible = info.visibleItemsInfo.firstOrNull()?.index ?: return@drawBehind
    val lastVisible = info.visibleItemsInfo.last().index
    // The title is item zero. Continue through viewport edges when an endpoint has scrolled out.
    if (ids.indexOf(first) + 1 < firstVisible) top = 0f
    if (ids.indexOf(last) + 1 > lastVisible) bottom = size.height
    val start = top.coerceIn(0f, size.height)
    val end = bottom.coerceIn(0f, size.height)
    if (end > start) {
        val x = 40.dp.toPx()
        drawLine(color, Offset(x, start), Offset(x, end), strokeWidth = 2.dp.toPx())
    }
}
