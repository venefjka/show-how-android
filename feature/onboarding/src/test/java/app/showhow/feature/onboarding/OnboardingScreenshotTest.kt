package app.showhow.feature.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** S01 pages in both themes (Figma «S01 — Onboarding»). Record: `./gradlew :feature:onboarding:recordRoborazziDebug`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class OnboardingScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Test fun page1() = both(0)
    @Test fun page2() {
        both(1)
        compose.onNodeWithText("Шаг 2 из 6", useUnmergedTree = true).assertIsDisplayed()
    }
    @Test fun page3() = both(2)
    @Test @Config(qualifiers = "w360dp-h640dp-xxhdpi") fun compactPage1() = both(0, "compact_")
    @Test fun replayPage3() = both(2, "replay_", replay = true)

    // Text 200 %, alone and with the largest display size (≈ 290 dp wide).
    @Test fun font200() = big("font200", 3)
    @Test @Config(qualifiers = "w290dp-h640dp-xxxhdpi") fun font200Narrow() = big("font200_narrow", 3)

    private fun big(name: String, pages: Int) {
        var page by mutableStateOf(0)
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, 2f),
            ) { ShowHowTheme(ThemeMode.Light) { androidx.compose.runtime.key(page) { OnboardingContent(false, finish = {}, startPage = page) } } }
        }
        repeat(pages) { i ->
            page = i
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("src/test/screenshots/s01_${name}_page${i + 1}.png")
        }
    }

    private fun both(page: Int, prefix: String = "", replay: Boolean = false) {
        var mode by mutableStateOf(ThemeMode.Light)
        compose.setContent { ShowHowTheme(mode) { OnboardingContent(replay, finish = {}, startPage = page) } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/s01_${prefix}page${page + 1}_light.png")
        mode = ThemeMode.Dark
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/s01_${prefix}page${page + 1}_dark.png")
    }
}
