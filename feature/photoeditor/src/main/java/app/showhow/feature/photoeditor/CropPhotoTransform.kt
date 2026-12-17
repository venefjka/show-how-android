package app.showhow.feature.photoeditor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/** Pan and scale the photo around a pointer while keeping the crop frame covered. */
internal fun transformCropPhoto(
    photo: Rect,
    frame: Rect,
    anchor: Offset,
    movement: Offset,
    scale: Float,
    maxWidth: Float,
): Rect {
    val minScale = maxOf(frame.width / photo.width, frame.height / photo.height)
    val factor = scale.coerceIn(minScale, (maxWidth / photo.width).coerceAtLeast(minScale))
    val width = (photo.width * factor).coerceAtLeast(frame.width)
    val height = (photo.height * factor).coerceAtLeast(frame.height)
    val origin = anchor + (photo.topLeft - anchor) * factor + movement
    val x = origin.x.coerceIn(minOf(frame.right - width, frame.left), frame.left)
    val y = origin.y.coerceIn(minOf(frame.bottom - height, frame.top), frame.top)
    return Rect(Offset(x, y), Size(width, height))
}

/** Map the stationary frame back through the photo's pan and scale. */
internal fun cropInStartingProjection(frame: Rect, original: Rect, transformed: Rect): Rect {
    val scale = original.width / transformed.width
    return Rect(
        original.topLeft + (frame.topLeft - transformed.topLeft) * scale,
        original.topLeft + (frame.bottomRight - transformed.topLeft) * scale,
    )
}
