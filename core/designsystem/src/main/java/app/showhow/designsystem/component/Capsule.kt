package app.showhow.designsystem.component

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.glassWithoutBlur
import app.showhow.designsystem.theme.Shapes
import app.showhow.designsystem.theme.StageColors
import app.showhow.designsystem.theme.elevation
import app.showhow.designsystem.theme.innerEdge

enum class CapsuleStyle {
    /** Library and constructor: glass on light content. */
    Glass,
    /** Above a scrim (folder chooser, naming): solid surface with the popup shadow. */
    Solid,
    /** Step editor and reader: the strong (ink) capsule. */
    Strong,
}

/**
 * The control a capsule pulls in around while its popup is open.
 * Only the background changes its bounds, the buttons never move, the other buttons fade.
 */
class CapsuleHug internal constructor() {
    internal var capsule by mutableStateOf<LayoutCoordinates?>(null)
    internal var target by mutableStateOf<LayoutCoordinates?>(null)
    internal var extra = 0f
}

@Composable
fun rememberCapsuleHug(): CapsuleHug = remember { CapsuleHug() }

/** Marks the trigger; [extra] widens the pill on each side beyond the capsule's own 8 dp (a bare label). */
fun Modifier.hugTarget(hug: CapsuleHug?, extra: Dp = 0.dp): Modifier =
    if (hug == null) this else composed {
        val px = with(LocalDensity.current) { extra.toPx() }
        onGloballyPositioned { hug.target = it; hug.extra = px }
    }

/** A neighbour of the trigger: fades out first, comes back late, and takes no touches while hidden. */
fun Modifier.hugAway(hugging: Boolean): Modifier = composed {
    val alpha by animateFloatAsState(
        if (hugging) 0f else 1f,
        if (hugging) tween(120) else tween(180, delayMillis = 120),
        label = "hugAway",
    )
    // ModulateAlpha: no offscreen layer, so «Создать»'s shadow is not cut off at its bounds while fading.
    graphicsLayer { this.alpha = alpha; compositingStrategy = CompositingStrategy.ModulateAlpha }.then(
        if (hugging) Modifier.clearAndSetSemantics { }.pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
        } else Modifier,
    )
}

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** The 64 dp bottom capsule. Children are 48 dp tools. */
@Composable
fun Capsule(
    modifier: Modifier = Modifier,
    style: CapsuleStyle = CapsuleStyle.Glass,
    /** Figma: library 0, constructor 2, step capsule 8. */
    spacing: Dp = if (style == CapsuleStyle.Strong) 8.dp else 0.dp,
    /** Overrides [spacing]; use [EvenVisualGaps] for text tools followed by a pill. */
    arrangement: Arrangement.Horizontal = Arrangement.spacedBy(spacing),
    /** With [hugging], the background pulls in around the [hugTarget] and turns into a solid pill. */
    hug: CapsuleHug? = null,
    hugging: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    if (hug != null) {
        HuggingCapsule(modifier, style, arrangement, hug, hugging, content)
        return
    }
    val fade = LocalSurfaceFade.current
    if (fade == null) {
        Row(
            modifier.capsuleSurface(style).heightIn(min = 64.dp).padding(8.dp), // min, not fixed: large fonts and upward growth
            horizontalArrangement = arrangement,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        return
    }
    Box(modifier.heightIn(min = 64.dp), propagateMinConstraints = true) {
        Box(Modifier.matchParentSize().fadeLayer(fade.shadow).capsuleSurface(style, fill = false))
        Box(Modifier.matchParentSize().fadeLayer(fade.fill).capsuleSurface(style, shadow = false))
        Row(
            Modifier.heightIn(min = 64.dp).padding(8.dp),
            horizontalArrangement = arrangement,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * One background, two looks: the capsule's own style and the solid pill (surface + popup shadow) it
 * becomes around the trigger. Both layers share the animated bounds and cross over in opacity, so the
 * shadow never doubles or drops out. Narrowing takes about 280 ms after the neighbours fade, widening 300 ms.
 */
@Composable
private fun HuggingCapsule(
    modifier: Modifier,
    style: CapsuleStyle,
    arrangement: Arrangement.Horizontal,
    hug: CapsuleHug,
    hugging: Boolean,
    content: @Composable RowScope.() -> Unit,
) {
    // Fill first, then narrow; on the way back widen first, then turn translucent again.
    val fill by animateFloatAsState(
        if (hugging) 1f else 0f,
        if (hugging) tween(120) else tween(120, delayMillis = 300),
        label = "hugFill",
    )
    val f by animateFloatAsState(
        if (hugging) 1f else 0f,
        if (hugging) tween(280, delayMillis = 120, easing = Emphasized) else tween(300, easing = Emphasized),
        label = "hug",
    )
    val pad = with(LocalDensity.current) { 8.dp.toPx() }
    val fade = LocalSurfaceFade.current
    val shadowA: () -> Float = fade?.shadow ?: { 1f }
    val fillA: () -> Float = fade?.fill ?: { 1f }
    Box(modifier.heightIn(min = 64.dp).onGloballyPositioned { hug.capsule = it }) {
        Box(
            Modifier.matchParentSize().layout { measurable, constraints ->
                val w = constraints.maxWidth.toFloat()
                val cap = hug.capsule
                val target = hug.target
                val bounds = if (cap != null && target != null && cap.isAttached && target.isAttached) cap.localBoundingBoxOf(target) else null
                val l = if (bounds == null) 0f else (bounds.left - pad - hug.extra).coerceAtLeast(0f)
                val r = if (bounds == null) w else (bounds.right + pad + hug.extra).coerceAtMost(w)
                val left = l * f
                val right = w + (r - w) * f
                val p = measurable.measure(Constraints.fixed((right - left).toInt().coerceAtLeast(0), constraints.maxHeight))
                layout(constraints.maxWidth, constraints.maxHeight) { p.place(left.toInt(), 0) }
            },
        ) {
            // ModulateAlpha keeps the shadows whole: an offscreen layer would clip them to the pill.
            // The solid layer comes in over the glass one before the glass leaves (and back in reverse), so
            // the capsule never turns more see-through halfway, which read as a blink.
            // Both shadows go under both fills: a half-transparent fill over its own shadow showed the
            // shadow through it, a dark flash as the capsule turned back to glass.
            val glass = Modifier.graphicsLayer { alpha = (1f - ((fill - 0.5f) * 2f).coerceIn(0f, 1f)) * fillA(); compositingStrategy = CompositingStrategy.ModulateAlpha }
            val solid = Modifier.graphicsLayer { alpha = (fill * 2f).coerceAtMost(1f) * fillA(); compositingStrategy = CompositingStrategy.ModulateAlpha }
            // Shadows cross over evenly: staggered like the fills, both were full at once — a darker pulse.
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = (1f - fill) * shadowA(); compositingStrategy = CompositingStrategy.ModulateAlpha }.capsuleSurface(style, fill = false))
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = fill * shadowA(); compositingStrategy = CompositingStrategy.ModulateAlpha }.capsuleSurface(CapsuleStyle.Solid, fill = false))
            Box(Modifier.fillMaxSize().then(glass).capsuleSurface(style, shadow = false))
            Box(Modifier.fillMaxSize().then(solid).capsuleSurface(CapsuleStyle.Solid, shadow = false))
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(8.dp),
            horizontalArrangement = arrangement,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Shadow, fill and edge of a capsule style. */
@Composable
fun Modifier.capsuleSurface(style: CapsuleStyle, shadow: Boolean = true, fill: Boolean = true): Modifier {
    val c = ShowHow.colors
    val shape = Shapes.capsule
    fun Modifier.shade(e: Elevation): Modifier = if (shadow) elevation(e, shape) else this
    if (!fill) return when (style) {
        CapsuleStyle.Glass -> shade(Elevation.Floating)
        CapsuleStyle.Solid -> shade(if (c.isDark) Elevation.PopupDark else Elevation.Popup)
        CapsuleStyle.Strong -> shade(Elevation.InverseBar)
    }
    return when (style) {
        CapsuleStyle.Glass -> this.shade(Elevation.Floating)
            .background(c.glassWithoutBlur, shape)
            .innerEdge(shape, if (c.isDark) StageColors.borderGlassDarkEdge else Color(0xB2FFFFFF))
        CapsuleStyle.Solid -> this.shade(if (c.isDark) Elevation.PopupDark else Elevation.Popup)
            .background(c.bgSurface, shape)
        CapsuleStyle.Strong -> this.shade(Elevation.InverseBar).background(c.bgCapsuleStrong, shape)
    }
}

/**
 * Equal *visible* gaps in a capsule of text tools followed by one solid pill («Поиск · Папки · Создать»).
 *
 * Text tools carry [toolPadding] of invisible touch area on each side, the pill shows its edge, so
 * equal box gaps look uneven (28 dp between two tools, 14 dp before the pill). This arrangement
 * places the children so that text-to-text and text-to-pill distances are the same, and spreads
 * the free width evenly. Neighbouring touch areas may overlap slightly; each stays ≥ 48 dp.
 */
class EvenVisualGaps(
    private val toolPadding: Dp = 14.dp,
    /** Optical correction: the pill's coloured edge reads as farther away than text, so it sits this much closer. */
    private val pillPull: Dp = 8.dp,
) : Arrangement.Horizontal {
    override fun Density.arrange(totalSize: Int, sizes: IntArray, layoutDirection: LayoutDirection, outPositions: IntArray) {
        val n = sizes.size
        if (n == 0) return
        if (n == 1) { outPositions[0] = totalSize - sizes[0]; return }
        val p = toolPadding.roundToPx()
        val pull = pillPull.roundToPx()
        val tools = n - 1
        // Visible gap V: tool→tool box gap is V − 2p, tool→pill box gap is V − p.
        val free = totalSize - sizes.sum()
        val visible = (free + (tools - 1) * 2 * p + p + pull) / tools
        var x = 0
        for (i in 0 until n) {
            outPositions[i] = x
            x += sizes[i] + if (i < n - 2) visible - 2 * p else visible - p - pull
        }
        if (layoutDirection == LayoutDirection.Rtl) {
            for (i in 0 until n) outPositions[i] = totalSize - outPositions[i] - sizes[i]
        }
    }
}
