package app.showhow.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.Shapes
import app.showhow.designsystem.theme.ShowHow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.showhow.designsystem.theme.elevation

/** Figma Components → Popups & Dialogs → Notice (420:21783). */
@Composable
fun Notice(text: String, modifier: Modifier = Modifier, onDismiss: (() -> Unit)? = null) {
    val colors = ShowHow.colors
    val shape = Shapes.item
    Text(
        text, style = ShowHow.type.menuCaption, color = colors.textPrimary,
        modifier = modifier
            .elevation(if (colors.isDark) Elevation.PopupDark else Elevation.Popup, shape)
            .clip(shape).background(colors.bgSurface)
            .then(if (onDismiss != null) Modifier.clickable(onClickLabel = "Скрыть", onClick = onDismiss) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { liveRegion = if (onDismiss == null) LiveRegionMode.Polite else LiveRegionMode.Assertive },
    )
}

@Composable
fun CapsuleNotice(notice: String?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    NoticeTimeout(notice, onDismiss)
    AnimatedVisibility(
        notice != null, modifier.navigationBarsPadding().imePadding().padding(start = 20.dp, end = 20.dp, bottom = 10.dp + 64.dp + 8.dp),
        enter = fadeIn(tween(200)), exit = fadeOut(tween(200)),
    ) {
        var shown by remember { mutableStateOf("") }
        if (notice != null) shown = notice
        Notice(shown, Modifier.fillMaxWidth(), onDismiss)
    }
}
