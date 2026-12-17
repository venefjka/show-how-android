package app.showhow.feature.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

internal fun fittedPhoto(viewport: Size, image: Size): Size {
    if (viewport.isEmpty() || image.isEmpty() || !image.width.isFinite() || !image.height.isFinite()) return viewport
    val scale = minOf(viewport.width / image.width, viewport.height / image.height)
    return Size(image.width * scale, image.height * scale)
}

internal fun photoPan(pan: Offset, viewport: Size, photo: Size, zoom: Float): Offset {
    val x = ((photo.width * zoom - viewport.width) / 2).coerceAtLeast(0f)
    val y = ((photo.height * zoom - viewport.height) / 2).coerceAtLeast(0f)
    return Offset(
        if (x == 0f) 0f else pan.x.coerceIn(-x, x),
        if (y == 0f) 0f else pan.y.coerceIn(-y, y),
    )
}

internal fun photoZoomPan(pan: Offset, center: Offset, previousZoom: Float, zoom: Float): Offset =
    center + (pan - center) * (zoom / previousZoom)

internal fun pageDirection(drag: Float, velocity: Float, width: Float, flick: Float): Int = when {
    drag < -width * .2f || drag < 0 && velocity < -flick -> 1
    drag > width * .2f || drag > 0 && velocity > flick -> -1
    else -> 0
}

internal fun photoOrigin(source: Rect, viewport: Rect, photo: Size): Pair<Offset, Float> {
    if (source.isEmpty || viewport.isEmpty || photo.isEmpty()) return Offset.Zero to 1f
    val scale = minOf(source.width / photo.width, source.height / photo.height)
    return (source.center - viewport.center) to scale
}

