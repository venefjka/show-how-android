package app.showhow.feature.capture

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class CaptureScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Test fun ready() = both("ready", CaptureState(ready = true))
    @Test fun unavailable() = both("unavailable", CaptureState(ready = true), CameraStatus.Unavailable)
    @Test fun review() = both("review", CaptureState(photos = shots(2), ready = true, changed = true), review = true)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun compactFull() = both("compact_full", CaptureState(photos = shots(4), ready = true, changed = true))

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun compactReview() = both("compact_review", CaptureState(photos = shots(2), ready = true, changed = true), review = true)

    @Test
    fun shootingControlsWaitForLivePreviewOnReturn() {
        val state = CaptureState(photos = shots(2), ready = true, changed = true)
        var reviewing by mutableStateOf(true)
        var status by mutableStateOf(CameraStatus.Loading)
        var confirmed = false
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                CaptureContent(
                    state = state,
                    status = status,
                    reviewing = reviewing,
                    resumingPreview = status == CameraStatus.Loading,
                    canSwitch = true,
                    hasFlash = true,
                    onResume = { reviewing = false },
                    onDone = { confirmed = true },
                    frozenPreview = { if (status == CameraStatus.Loading) PreviewFixture(Modifier.blur(22.dp)) },
                    preview = {},
                )
            }
        }

        val shootingControls = listOf("Закрыть съёмку", "Включить вспышку", "Переключить камеру", "Снять фото")
        shootingControls.forEach { compose.onNodeWithContentDescription(it).assertIsNotEnabled() }
        compose.onNodeWithText("Готово").assertDoesNotExist()
        compose.onNodeWithContentDescription("Готово").assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(confirmed) }
        compose.onNodeWithText("← К съёмке").assertIsEnabled().performClick()
        compose.onNodeWithText("← К съёмке").assertDoesNotExist()
        shootingControls.forEach { compose.onNodeWithContentDescription(it).assertIsNotEnabled() }

        compose.runOnIdle { status = CameraStatus.Ready }
        shootingControls.forEach { compose.onNodeWithContentDescription(it).assertIsEnabled() }
    }

    @Test
    fun largeFont() = both("font200", CaptureState(photos = shots(2), ready = true, changed = true), font = 2f)

    @Test
    @Config(qualifiers = "w290dp-h640dp-xxxhdpi")
    fun largeFontAndDisplaySize() =
        both("font200_narrow", CaptureState(photos = shots(4), ready = true, changed = true), font = 2f)

    private fun shots(count: Int) = List(count) { index ->
        val file = File.createTempFile("capture", ".jpg")
        val bitmap = Bitmap.createBitmap(if (index % 2 == 0) 96 else 192, 128, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.rgb(73, 82 + index * 12, 104))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bitmap.recycle()
        CapturePhoto("shot-$index", file.path, existing = index == 0)
    }

    private fun both(
        name: String, state: CaptureState, status: CameraStatus = CameraStatus.Ready,
        review: Boolean = false, font: Float? = null,
    ) {
        var theme by mutableStateOf(ThemeMode.Light)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides (font?.let { Density(density.density, it) } ?: density)) {
                ShowHowTheme(theme) {
                    CaptureContent(
                        state, status, reviewing = review, canSwitch = true, hasFlash = true,
                        frozenPreview = { if (review) PreviewFixture(Modifier.blur(22.dp)) },
                    ) {
                        if (!review && status == CameraStatus.Ready) PreviewFixture()
                    }
                }
            }
        }
        if (state.remaining == 0) compose.onNodeWithContentDescription("Снять фото").assertIsNotEnabled()
        if (font != null) {
            val captionText = if (state.remaining == 0) "Шаг заполнен" else "Ещё ${state.remaining} фото"
            val caption = compose.onNodeWithText(captionText)
            val count = compose.onNodeWithText(state.photos.size.toString(), useUnmergedTree = true)
            val shutter = compose.onNodeWithContentDescription("Снять фото")
            assertTextFits(caption)
            assertTextFits(count)
            assertTrue(caption.fetchSemanticsNode().boundsInRoot.bottom < shutter.fetchSemanticsNode().boundsInRoot.top)
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/s04_${name}_light.png")
        theme = ThemeMode.Dark
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/s04_${name}_dark.png")
    }

    @Composable
    private fun PreviewFixture(modifier: Modifier = Modifier) {
        Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2D343F), Color(0xFFC09B72)))))
    }

    private fun assertTextFits(node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        // The paragraph can reserve the full available width even when every line fits.
        val clippedLine = (0 until layout.lineCount).any { line ->
            layout.isLineEllipsized(line) ||
                layout.getLineRight(line) - layout.getLineLeft(line) > layout.size.width
        }
        assertFalse(
            "${layout.layoutInput.text}: size=${layout.size}, constraints=${layout.layoutInput.constraints}, " +
                "paragraph=${layout.multiParagraph.width}×${layout.multiParagraph.height}",
            layout.didOverflowHeight || clippedLine,
        )
    }
}
