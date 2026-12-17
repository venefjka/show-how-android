package app.showhow.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay

object DeletionUndoTiming {
    const val VISIBLE_MS = 1_500L
    const val FADE_MS = 1_500
    const val TOTAL_MS = VISIBLE_MS + FADE_MS
}

@Composable
fun rememberUndoFade(key: Any, visibleMillis: Long, fadeMillis: Int): Modifier {
    val opacity = remember(key) { Animatable((visibleMillis.toFloat() / fadeMillis).coerceIn(0f, 1f)) }
    LaunchedEffect(opacity, visibleMillis, fadeMillis) {
        delay((visibleMillis - fadeMillis).coerceAtLeast(0))
        opacity.animateTo(0f, tween(fadeMillis.coerceAtMost(visibleMillis.toInt()), easing = LinearEasing))
    }
    return Modifier.graphicsLayer { alpha = opacity.value }
}
