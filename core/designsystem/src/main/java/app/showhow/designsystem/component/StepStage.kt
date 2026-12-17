package app.showhow.designsystem.component

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors

/** Photo height: min(4:3 of the width, 35 % of the screen), ≥ 160; under 700 tall 25 %, ≥ 120. */
fun photoHeight(width: Dp, screenHeight: Dp): Dp {
    val short = screenHeight < 700.dp
    val share = screenHeight * (if (short) .25f else .35f)
    return maxOf(if (short) 120.dp else 160.dp, minOf(width * .75f, share))
}

@Composable
fun StagePill(
    icon: ShIcon, text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    primary: Boolean = false, leadingPadding: Dp = 16.dp,
) {
    val fg = if (primary) Color(0xFF151515) else StageColors.textOnStage
    Row(
        modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (primary) Color.White else StageColors.bgStageControl)
            .clickable(role = Role.Button, onClick = onClick).padding(start = leadingPadding, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, fg, size = 20.dp)
        Text(text, style = ShowHow.type.labelLarge, color = fg, maxLines = 1)
    }
}

/** The stage is dark in both themes: white status icons while this destination is active. */
@Composable
fun LightStatusIcons() {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = (view.context as? Activity)?.window ?: return
    LifecycleResumeEffect(view) {
        val ctl = WindowCompat.getInsetsController(window, view)
        val before = ctl.isAppearanceLightStatusBars
        ctl.isAppearanceLightStatusBars = false
        onPauseOrDispose { ctl.isAppearanceLightStatusBars = before }
    }
}
