package app.showhow.designsystem.component

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Opacity of a surface's shadow and fill while one surface turns into another (the library capsule
 * transitions). Kept apart so the shadows cross over evenly (never doubled, never gone) while the fills
 * stay opaque: the new fill is full by half-way, and only then the old one leaves.
 */
class SurfaceFade(val shadow: () -> Float, val fill: () -> Float)

val LocalSurfaceFade = staticCompositionLocalOf<SurfaceFade?> { null }

/** Opacity without an offscreen layer, so shadows are not cut off at the node's bounds. */
internal fun Modifier.fadeLayer(alpha: () -> Float): Modifier =
    graphicsLayer { this.alpha = alpha(); compositingStrategy = CompositingStrategy.ModulateAlpha }
