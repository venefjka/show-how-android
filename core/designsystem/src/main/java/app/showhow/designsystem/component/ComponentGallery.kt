package app.showhow.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.StageColors
import app.showhow.designsystem.theme.ThemeMode

/** Every foundation component in its states; used by the screenshot tests and the debug screen. */
@Composable
fun ComponentGallery(modifier: Modifier = Modifier) {
    val c = ShowHow.colors
    val t = ShowHow.type
    Column(modifier.background(c.bgCanvas).padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Очистка кофемашины", style = t.constructorGuideTitle, color = c.textPrimary)
            Text("Подготовка", style = t.constructorSection, color = c.textPrimary)
            Text("Выдвиньте поддон для капель на себя и снимите решётку.", style = t.editorStepText, color = c.textPrimary)
            Text("Описание", style = t.editorFieldLabel, color = c.textSecondary)
        }
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundIconButton(ShIcons.Back, "Назад", {})
            RoundIconButton(ShIcons.Settings, "Настройки", {}, style = RoundButtonStyle.Floating)
            RoundIconButton(ShIcons.Trash, "Удалить", {}, size = 40.dp, destructive = true)
            RoundIconButton(ShIcons.Pencil, "Изменить", {}, enabled = false)
            PrimaryButton("Создать", {}, leadingIcon = ShIcons.Plus)
            PrimaryButton("Готово", {}, leadingIcon = ShIcons.Check, enabled = false)
            TextAction("Пропустить", {})
        }
        Row(
            Modifier.fillMaxWidth().background(StageColors.bgStage).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(ShIcons.X, "Закрыть", {}, style = RoundButtonStyle.Stage)
            RoundIconButton(ShIcons.FlashOff, "Вспышка", {}, style = RoundButtonStyle.Glass)
            RoundIconButton(ShIcons.SwitchCam, "Сменить камеру", {}, style = RoundButtonStyle.Glass, size = 56.dp)
        }
        Column {
            GuideRow("Сборка компьютера", GuideMeta.Draft("Сегодня, 14:20"), {}, {})
            GuideRow("Без названия", GuideMeta.Draft("Вчера, 19:05"), {}, {}, untitled = true)
            GuideRow("Настройка роутера", GuideMeta.Ready("Дом", "21 ноября"), {}, {}, showDivider = false)
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ProgressBar(0.5f)
            LibraryCapsule({}, {}, {  }, Modifier)
            Capsule(Modifier.fillMaxWidth(), style = CapsuleStyle.Strong) {
                CapsuleTool("Шаг 2", {}, icon = ShIcons.ChevronLeft, onStrong = true)
                Spacer(Modifier.weight(1f))
                PrimaryButton("Шаг 4", {}, trailingIcon = ShIcons.Forward, iconSidePadding = 16.dp)
            }
        }
        Spacer(Modifier.width(1.dp))
    }
}

@Preview(widthDp = 393, heightDp = 960)
@Composable
private fun GalleryLight() = ShowHowTheme(ThemeMode.Light) { ComponentGallery() }

@Preview(widthDp = 393, heightDp = 960)
@Composable
private fun GalleryDark() = ShowHowTheme(ThemeMode.Dark) { ComponentGallery() }
