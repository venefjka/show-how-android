package app.showhow.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.ShowHow

/** 4 dp progress bar (reader «Шаг 3 из 6»). [progress] is 0…1. */
@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val c = ShowHow.colors
    Box(
        modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(c.progressTrack)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
    ) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(c.accentPrimary))
    }
}
