package app.showhow.feature.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.component.SettingsPage
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class SettingsContentTest {
    @get:Rule val compose = createComposeRule()

    @Test fun scrolledContentPassesBehindPinnedHeaderInDarkTheme() {
        compose.setContent {
            ShowHowTheme(ThemeMode.Dark) {
                val scroll = rememberScrollState(initial = with(LocalDensity.current) { 40.dp.roundToPx() })
                SettingsPage("Настройки", {}, scroll) {
                    Text("Первая строка")
                    Spacer(Modifier.height(960.dp))
                }
            }
        }
        val title = compose.onNodeWithText("Настройки").fetchSemanticsNode().boundsInRoot
        val row = compose.onNodeWithText("Первая строка").fetchSemanticsNode().boundsInRoot
        assertTrue(row.top < title.bottom)
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_scrolled_header_dark.png")
    }

    @Test fun themeAndClearingReflectImmediately() {
        var theme by mutableStateOf(ThemeMode.System)
        var state by mutableStateOf(SettingsState(version = "0.1", bytes = 48L shl 20, loading = false))
        compose.setContent {
            ShowHowTheme(theme) {
                SettingsContent(theme, state, { theme = it }, {}, {}, {}, {}, {}, null,
                    { state = state.copy(bytes = 0L) }, {})
            }
        }
        compose.onNodeWithText("Системная").assertIsSelected()
        compose.onNodeWithText("Копии PDF. Инструкции, черновики, фото и пометки на них не удаляются.")
            .assertIsDisplayed()
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_light.png")
        compose.onNodeWithText("Тёмная").performClick().assertIsSelected()
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_dark.png")
        compose.onNodeWithText("Очистить").performClick()
        compose.onNodeWithText("0 МБ").assertIsDisplayed()
        compose.onNodeWithText("Пусто").assertIsNotEnabled()
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_dark_empty.png")
        compose.onNodeWithText("Светлая").performClick().assertIsSelected()
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_light_empty.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun navigationAndDebugRemainReachableInCompactLayout() {
        var replay = 0
        var contacts = 0
        var privacy = 0
        var licenses = 0
        var debug = 0
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                SettingsContent(ThemeMode.System, SettingsState(version = "0.1", bytes = 0L, loading = false),
                    {}, {}, { replay++ }, { contacts++ }, { privacy++ }, { licenses++ }, { debug++ }, {}, {})
            }
        }
        val headerBounds = compose.onNodeWithText("Настройки").fetchSemanticsNode().boundsInRoot
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_compact_debug_light.png")
        listOf("Показать знакомство", "Написать разработчику", "Политика конфиденциальности", "Лицензии", "Дебаг-настройки")
            .forEach { compose.onNodeWithText(it).performScrollTo().performClick() }
        assertEquals(headerBounds, compose.onNodeWithText("Настройки").fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { assertEquals(listOf(1, 1, 1, 1, 1), listOf(replay, contacts, privacy, licenses, debug)) }
    }
}
