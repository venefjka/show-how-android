package app.showhow

import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.ShowHow
import kotlinx.coroutines.delay

/**
 * S00 in-app loading (Figma «S00 / Waiting», «S00 / Loading»): shown only when the
 * library is not ready after the ~1 s system splash. Same background and the mark in the same place and
 * pose as the splash, so the handoff is invisible; the paper stack compresses (2.4 s loop). The caption
 * fades in only after one full cycle (~3.4 s from launch), when the mark is back at rest.
 */
@Composable
fun LoadingScreen(launchedAt: Long, animate: Boolean = true) {
    // The system splash follows the phone's theme, not the in-app choice; so does its continuation.
    val dark = isSystemInDarkTheme()
    val bg = if (dark) Color(0xFF151515) else ShowHow.colors.accentPrimary
    val context = LocalContext.current
    val reduced = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    var markReady by remember { mutableStateOf(false) }
    // Keep the open pose until both the system splash and background parsing have finished.
    val cycleReady = animate && (reduced || markReady)
    val progress = if (reduced || !cycleReady) rememberUpdatedState(0f) else rememberInfiniteTransition(label = "paper stack").animateFloat(
        0f, 1f, infiniteRepeatable(tween(CYCLE_MS, easing = LinearEasing)), label = "compression",
    )
    var caption by remember { mutableStateOf(false) }
    LaunchedEffect(cycleReady) {
        if (!cycleReady) return@LaunchedEffect
        // The first cycle starts when this screen appears; the caption waits for it to come back to rest.
        val shownAt = SystemClock.uptimeMillis()
        delay(maxOf(CYCLE_MS.toLong(), CAPTION_AT_MS - (shownAt - launchedAt)))
        caption = true
    }
    Box(Modifier.fillMaxSize().background(bg).semantics { contentDescription = "Show How" }) {
        PaperStack(progress, Modifier.size(288.dp).align(Alignment.Center), onReady = { markReady = true })
        AnimatedVisibility(
            caption,
            Modifier.align(Alignment.Center).padding(top = 80.dp * 2 + 20.dp).fillMaxWidth().padding(horizontal = 24.dp),
            enter = fadeIn(tween(400)) + slideInVertically(tween(400, easing = CubicBezierEasing(.2f, 0f, 0f, 1f))) { 6 },
        ) {
            Column(
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Открываем библиотеку…", style = ShowHow.type.labelMedium, color = Color.White, textAlign = TextAlign.Center)
            }
        }
    }
}

private const val CYCLE_MS = 2400
private const val CAPTION_AT_MS = 3400L

