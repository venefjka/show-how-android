package app.showhow.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/** One gesture recognizer owns tap, hold and the drag that follows a hold. */
fun Modifier.tapHoldDrag(
    tap: (() -> Unit)?,
    openMenu: () -> Unit,
    startHold: () -> Unit,
    move: (Offset) -> Unit,
    finishHold: (cancelled: Boolean) -> Unit,
): Modifier = composed {
    val currentTap by rememberUpdatedState(tap)
    val currentStart by rememberUpdatedState(startHold)
    val currentMove by rememberUpdatedState(move)
    val currentFinish by rememberUpdatedState(finishHold)
    Modifier.semantics {
        tap?.let { action ->
            role = Role.Button
            onClick(label = "Открыть") { action(); true }
        }
        onLongClick(label = "Открыть действия") { openMenu(); true }
    }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val beforeHold = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                // A cancelled tap and the hold timeout must remain distinguishable.
                Pair(Unit, waitForUpOrCancellation())
            }
            if (beforeHold != null) {
                beforeHold.second?.let { up ->
                    currentTap?.let { action -> up.consume(); action() }
                }
                return@awaitEachGesture
            }
            currentStart()
            try {
                val completed = drag(down.id) { change ->
                    currentMove(change.positionChange())
                    change.consume()
                }
                currentFinish(!completed)
            } catch (e: kotlinx.coroutines.CancellationException) {
                currentFinish(true)
                throw e
            }
        }
    }
}
