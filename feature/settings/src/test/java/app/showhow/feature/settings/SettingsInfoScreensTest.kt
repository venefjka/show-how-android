package app.showhow.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontWeight
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class SettingsInfoScreensTest {
    @get:Rule val compose = createComposeRule()

    @Test fun offlinePrivacyPageInBothThemes() {
        var theme by mutableStateOf(ThemeMode.Light)
        compose.setContent { ShowHowTheme(theme) { PrivacyScreen {} } }
        compose.onNodeWithText(POLICY_TITLE).assertIsDisplayed()
        val paragraph = compose.onNodeWithText("venefjka@gmail.com", substring = true)
            .fetchSemanticsNode().config[SemanticsProperties.Text].single()
        val highlight = paragraph.spanStyles.single()
        assertEquals(DEVELOPER_EMAIL, paragraph.text.substring(highlight.start, highlight.end))
        assertEquals(FontWeight.SemiBold, highlight.item.fontWeight)
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_privacy_light.png")
        compose.runOnIdle { theme = ThemeMode.Dark }
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_privacy_dark.png")
    }

    @Test fun licenseListOpensBundledTextInBothThemes() {
        var theme by mutableStateOf(ThemeMode.Light)
        var license by mutableStateOf<String?>(null)
        compose.setContent {
            ShowHowTheme(theme) {
                val selection = license
                if (selection == null) LicensesScreen(onBack = {}, onOpen = { license = it })
                else LicenseScreen(selection) { license = null }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_licenses_light.png")
        compose.runOnIdle { theme = ThemeMode.Dark }
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_licenses_dark.png")
        compose.onNodeWithText("Onest").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Copyright 2021 The Onest Project Authors", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_license_onest_dark.png")
        compose.runOnIdle { theme = ThemeMode.Light }
        compose.onRoot().captureRoboImage("src/test/screenshots/s10_license_onest_light.png")
    }

    @Test fun apacheLibrariesShareOneLicensePage() {
        var license by mutableStateOf<String?>(null)
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                val selection = license
                if (selection == null) LicensesScreen(onBack = {}, onOpen = { license = it })
                else LicenseScreen(selection) { license = null }
            }
        }

        compose.onNodeWithText("Jetpack Compose").assertDoesNotExist()
        compose.onNodeWithText("Библиотеки").assertIsDisplayed()
        compose.onNodeWithText("Apache License 2.0").performClick()
        compose.onNodeWithText("Jetpack Compose").assertIsDisplayed()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("TERMS AND CONDITIONS FOR USE", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }
}
