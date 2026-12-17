package app.showhow.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.designsystem.theme.glassWithoutBlur

/** Height of the controls area, below the system status bar. */
val HeaderHeight = 64.dp

enum class HeaderStyle {
    Canvas,
    Scrolled,
    Stage,
}

/** Surface style for actions on light and dark canvas headers. */
fun HeaderStyle.canvasActionStyle(isDark: Boolean): RoundButtonStyle =
    if (this == HeaderStyle.Scrolled && isDark) RoundButtonStyle.Transparent else RoundButtonStyle.Surface

@Composable
fun Header(
    style: HeaderStyle,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = ShowHow.colors
    val isStage = style == HeaderStyle.Stage
    val fill = if (isStage) {
        StageColors.bgStage
    } else {
        // The tint is nearly opaque so controls stay readable without backdrop blur.
        val animated by animateColorAsState(
            if (style == HeaderStyle.Scrolled) colors.glassWithoutBlur else colors.bgCanvas,
            label = "scroll header",
        )
        animated
    }
    val blockRowTouches = if (isStage) Modifier else {
        // Gaps between controls cover tappable rows as the list passes under the header.
        Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
    }

    // Draw the same surface behind the status bar and the controls below it.
    Box(Modifier.fillMaxWidth().background(fill).then(modifier).statusBarsPadding().then(blockRowTouches).height(HeaderHeight)) {
        content()
        if (style == HeaderStyle.Scrolled) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.dp).background(colors.borderDivider))
        }
    }
}
