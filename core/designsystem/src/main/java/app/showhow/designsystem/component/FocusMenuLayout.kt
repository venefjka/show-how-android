package app.showhow.designsystem.component

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.elevation
import kotlin.math.roundToInt

val FocusMenuEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Place the menu on the side that fits, shifting the card only when neither side has room. */
fun focusMenuCardTop(anchor: Int, cardHeight: Int, panelHeight: Int, top: Int, bottom: Int, gap: Int): Int {
    val below = bottom - (anchor + cardHeight + gap)
    val above = anchor - gap - top
    return if (panelHeight <= below || panelHeight <= above) anchor
    else (bottom - panelHeight - gap - cardHeight).coerceAtLeast(top)
}

@Composable
fun Modifier.focusMenuShadow(): Modifier {
    val level = if (ShowHow.colors.isDark) Elevation.PopupDark else Elevation.Popup
    return elevation(level, RoundedCornerShape(20.dp))
}

/** Draw both shadows first, then both opaque surfaces so neither shadow paints over the other card. */
@Composable
fun FocusMenuLayout(
    anchorTop: Int,
    startInset: Dp,
    endInset: Dp,
    bottomInset: Dp,
    menuWidth: Dp,
    modifier: Modifier = Modifier,
    card: @Composable () -> Unit,
    menu: @Composable () -> Unit,
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(appear) { appear.animateTo(1f, tween(220, easing = FocusMenuEasing)) }
    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            Box { card() }
            Box { menu() }
            Box(Modifier.focusMenuShadow())
            Box(Modifier.focusMenuShadow())
        },
    ) { children, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val x = startInset.roundToPx().coerceAtMost(w)
        val cardWidth = (w - x - endInset.roundToPx()).coerceAtLeast(0)
        val top = 8.dp.roundToPx().coerceAtMost(h)
        val bottom = (h - bottomInset.roundToPx()).coerceAtLeast(top)
        val gap = 8.dp.roundToPx()
        val cardPlaceable = children[0].measure(Constraints(minWidth = w, maxWidth = w, maxHeight = h))
        val anchor = anchorTop.coerceIn(top, (bottom - cardPlaceable.height).coerceAtLeast(top))
        val width = menuWidth.roundToPx().coerceAtMost(cardWidth)
        val maxMenuHeight = (bottom - top - cardPlaceable.height - gap).coerceAtLeast(0)
        val panel = children[1].measure(Constraints(minWidth = width, maxWidth = width, maxHeight = maxMenuHeight))
        val cardTop = focusMenuCardTop(anchor, cardPlaceable.height, panel.height, top, bottom, gap)
        val below = bottom - (cardTop + cardPlaceable.height + gap)
        val panelBelow = panel.height <= below || cardTop != anchor
        val panelTop = if (panelBelow) cardTop + cardPlaceable.height + gap else cardTop - gap - panel.height
        val cardShadow = children[2].measure(Constraints.fixed(cardWidth, cardPlaceable.height))
        val panelShadow = children[3].measure(Constraints.fixed(panel.width, panel.height))
        layout(w, h) {
            val rise = ((1f - appear.value) * panel.height / 8f).roundToInt()
            val animatedTop = if (panelBelow) panelTop + rise else panelTop - rise
            cardShadow.place(x, cardTop)
            panelShadow.place(x, animatedTop)
            cardPlaceable.place(0, cardTop)
            panel.place(x, animatedTop)
        }
    }
}
