package app.showhow.feature.reader

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.component.*
import app.showhow.designsystem.theme.ShowHow

@Composable
internal fun ContentsCapsule(count: Int, resume: Boolean, onStart: () -> Unit) {
    val action = if (resume) "Продолжить" else "Начать"
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val text = rememberTextMeasurer().measure(action, ShowHow.type.labelLarge).size.width
        val textWidth = with(LocalDensity.current) { text.toDp() }
        val showActionLabel = maxWidth >= textWidth + 132.dp
        Capsule(Modifier.fillMaxWidth(), style = CapsuleStyle.Strong) {
            Text(stepCountLabel(count), Modifier.weight(1f).padding(start = 12.dp),
                style = ShowHow.type.labelMedium, color = ShowHow.colors.textOnCapsuleStrongSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (showActionLabel) {
                PrimaryButton(action, onStart, trailingIcon = ShIcons.Forward, enabled = count > 0, iconSidePadding = 16.dp)
            } else {
                RoundIconButton(ShIcons.Forward, action, onStart, style = RoundButtonStyle.Accent, enabled = count > 0)
            }
        }
    }
}

@Composable
internal fun ReadingCapsule(index: Int, count: Int, previous: () -> Unit, next: () -> Unit) {
    val backLabel = if (index == 0) "Содержание" else "Шаг $index"
    val last = index == count - 1
    val nextLabel = if (last) "Готово" else "Шаг ${index + 2}"
    val nextIcon = if (last) ShIcons.Check else ShIcons.Forward
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val style = ShowHow.type.labelLarge
        val backText = with(LocalDensity.current) { measurer.measure(backLabel, style).size.width.toDp() }
        val nextText = with(LocalDensity.current) { measurer.measure(nextLabel, style).size.width.toDp() }
        val showBackLabel = maxWidth >= backText + nextText + 146.dp
        val showNextLabel = maxWidth >= nextText + 128.dp
        Capsule(Modifier.fillMaxWidth(), style = CapsuleStyle.Strong) {
            CapsuleTool(backLabel, previous, icon = ShIcons.ChevronLeft, onStrong = true, showLabel = showBackLabel)
            Spacer(Modifier.weight(1f))
            if (showNextLabel) PrimaryButton(nextLabel, next, trailingIcon = nextIcon, iconSidePadding = 16.dp)
            else RoundIconButton(nextIcon, nextLabel, next, style = RoundButtonStyle.Accent)
        }
    }
}
