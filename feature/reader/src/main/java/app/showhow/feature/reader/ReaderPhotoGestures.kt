package app.showhow.feature.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private enum class ViewerGesture { Horizontal, Vertical, Transform }

internal fun Modifier.readerPhotoGestures(
    key: String,
    enabled: Boolean,
    isZoomed: () -> Boolean,
    onTransform: (Offset, Offset, Float) -> Unit,
    onDrag: (Offset, Boolean) -> Unit,
    onRelease: (Boolean, Float, Float) -> Unit,
    onCancel: () -> Unit,
): Modifier = composed {
    val zoomed = rememberUpdatedState(isZoomed)
    val transform = rememberUpdatedState(onTransform)
    val drag = rememberUpdatedState(onDrag)
    val release = rememberUpdatedState(onRelease)
    val cancel = rememberUpdatedState(onCancel)
    if (!enabled) return@composed this
    pointerInput(key) {
        val flick = 650.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val velocity = VelocityTracker()
            velocity.addPosition(down.uptimeMillis, down.position)
            var gesture: ViewerGesture? = null
            var distance = Offset.Zero
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val primary = event.changes.firstOrNull { it.id == down.id }
                if (primary != null) velocity.addPosition(primary.uptimeMillis, primary.position)
                val movement = event.calculatePan()
                distance += movement
                if (event.changes.count { it.pressed } > 1 || zoomed.value()) {
                    // Once a pinch starts, the remaining finger pans until all fingers lift.
                    if (event.changes.count { it.pressed } > 1 || distance.getDistance() > viewConfiguration.touchSlop) {
                        gesture = ViewerGesture.Transform
                    }
                } else if (gesture == null && distance.getDistance() > viewConfiguration.touchSlop) {
                    gesture = if (abs(distance.x) > abs(distance.y)) ViewerGesture.Horizontal else ViewerGesture.Vertical
                }

                if (gesture != null) {
                    when (gesture) {
                        ViewerGesture.Transform -> {
                            val center = event.calculateCentroid(useCurrent = false)
                            if (center.isSpecified) transform.value(center, movement, event.calculateZoom())
                        }
                        ViewerGesture.Horizontal, ViewerGesture.Vertical -> drag.value(distance, gesture == ViewerGesture.Horizontal)
                        null -> Unit
                    }
                    // A consumed move cancels the independent single/double tap detector.
                    event.changes.forEach { it.consume() }
                } else if (event.changes.any { it.isConsumed && it.pressed && it.position != it.previousPosition }) {
                    cancel.value()
                    return@awaitEachGesture
                }
            } while (event.changes.any { it.pressed })

            if (gesture == ViewerGesture.Horizontal || gesture == ViewerGesture.Vertical) {
                val speed = velocity.calculateVelocity()
                val horizontal = gesture == ViewerGesture.Horizontal
                release.value(horizontal, if (horizontal) speed.x else speed.y, flick)
            }
        }
    }
}

