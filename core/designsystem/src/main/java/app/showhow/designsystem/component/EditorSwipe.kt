package app.showhow.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun Modifier.editorSwipe(
    contentId: String?,
    dismissKeyboard: Boolean = false,
    onSwipe: (direction: Int) -> Unit,
): Modifier {
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    return pointerInput(contentId, dismissKeyboard) {
        val threshold = 56.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val primaryMouse = down.type == PointerType.Mouse && currentEvent.buttons.isPrimaryPressed
            if (down.type != PointerType.Touch && (dismissKeyboard || !primaryMouse)) return@awaitEachGesture
            var moved = false
            var claimed = false
            var multipleTouches = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val touch = event.changes.singleOrNull { it.id == down.id } ?: break
                multipleTouches = multipleTouches || event.changes.any { it.id != down.id && it.pressed }
                val offset = touch.position - down.position
                if (!touch.pressed) {
                    if (claimed || (!dismissKeyboard && (moved || multipleTouches))) touch.consume()
                    if (claimed && !multipleTouches) {
                        if (dismissKeyboard && offset.y >= threshold) currentOnSwipe(1)
                        if (!dismissKeyboard && abs(offset.x) >= threshold) {
                            currentOnSwipe(if (offset.x < 0) 1 else -1)
                        }
                    }
                    break
                }
                if (!moved && offset.getDistance() > viewConfiguration.touchSlop) {
                    // A long press can belong to text selection or another child control.
                    if (touch.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) break
                    moved = true
                    claimed = if (dismissKeyboard) offset.y > abs(offset.x) else abs(offset.x) > abs(offset.y)
                }
                if (claimed && !multipleTouches && touch.position != touch.previousPosition) touch.consume()
            }
        }
    }
}
