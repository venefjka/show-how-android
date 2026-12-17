package app.showhow.designsystem.component

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp

/** Scroll to the caret after the keyboard or a new line changes the visible text area. */
@Composable
fun rememberCursorVisibility(input: TextFieldValue, editingViewportHeight: Int?, stickyHeaderHeight: Dp = 0.dp): CursorVisibility {
    val visibility = remember { CursorVisibility() }
    val margin = with(LocalDensity.current) { 8.dp.toPx() }
    val header = with(LocalDensity.current) { stickyHeaderHeight.toPx() }
    LaunchedEffect(visibility.focused, editingViewportHeight, visibility.layout, input.selection.end, margin, header) {
        val layout = visibility.layout ?: return@LaunchedEffect
        if (visibility.focused && editingViewportHeight != null && layout.layoutInput.text.text == input.text) {
            val rect = layout.getCursorRect(input.selection.end).inflate(margin)
            visibility.requester.bringIntoView(Rect(rect.left, rect.top - header, rect.right, rect.bottom))
        }
    }
    return visibility
}

class CursorVisibility internal constructor() {
    internal val requester = BringIntoViewRequester()
    internal var focused by mutableStateOf(false)
    internal var layout by mutableStateOf<TextLayoutResult?>(null)
    val modifier = Modifier.bringIntoViewRequester(requester).onFocusChanged { focused = it.isFocused }
    fun onTextLayout(result: TextLayoutResult) { layout = result }
}
