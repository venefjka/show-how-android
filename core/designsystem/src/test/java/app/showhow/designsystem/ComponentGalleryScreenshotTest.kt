package app.showhow.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.component.Notice
import app.showhow.designsystem.component.ComponentGallery
import app.showhow.designsystem.component.Header
import app.showhow.designsystem.component.HeaderStyle
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Record with `./gradlew recordRoborazziDebug`, compare with `verifyRoborazziDebug`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h960dp-xxhdpi")
class ComponentGalleryScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Test fun light() = capture(ThemeMode.Light, "light")
    @Test fun dark() = capture(ThemeMode.Dark, "dark")

    @Test fun noticeLight() = captureNotice(ThemeMode.Light, "light")
    @Test fun noticeDark() = captureNotice(ThemeMode.Dark, "dark")

    @Test fun headerStylesHaveTheSameHeightBelowTheStatusBar() {
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                Column {
                    HeaderStyle.entries.forEach { style ->
                        Header(style) {
                            Box(Modifier.matchParentSize().testTag(style.name))
                        }
                    }
                }
            }
        }
        HeaderStyle.entries.forEach { style ->
            compose.onNodeWithTag(style.name).assertHeightIsEqualTo(64.dp)
        }
    }

    private fun captureNotice(mode: ThemeMode, name: String) {
        compose.setContent {
            ShowHowTheme(mode) {
                Notice("Не удалось переместить. Проверьте, хватает ли места на телефоне.")
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/notice_$name.png")
    }

    private fun capture(mode: ThemeMode, name: String) {
        compose.setContent { ShowHowTheme(mode) { ComponentGallery() } }
        compose.onRoot().captureRoboImage("src/test/screenshots/gallery_$name.png")
    }
}
