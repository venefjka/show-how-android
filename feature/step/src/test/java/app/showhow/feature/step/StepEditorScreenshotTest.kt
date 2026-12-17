package app.showhow.feature.step

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import app.showhow.model.StepPhoto
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** S06 states in both themes (Figma «S06 — Step editor»). Record: `./gradlew :feature:step:recordRoborazziDebug`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class StepEditorScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun photo(name: String, w: Int, h: Int, a: Int, b: Int): StepPhoto {
        val f = File.createTempFile("photo_$name", ".png")
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), a, b, Shader.TileMode.CLAMP) })
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return StepPhoto(name, name, f.path, f.path, w, h, null, 0)
    }

    private val photos by lazy {
        listOf(photo("p1", 300, 400, 0xFF8A6A4A.toInt(), 0xFF2A2018.toInt()), photo("p2", 400, 300, 0xFF4A6A8A.toInt(), 0xFF182030.toInt()))
    }
    private val base = StepEditorState(guideTitle = "Очистка кофемашины", section = "Очистка", index = 2, count = 6,
        stepId = "s", title = "Снимите поддон", description = "Выдвиньте поддон для капель на себя и снимите решётку. Если внутри осталась вода, вылейте её в раковину.")

    @Test fun photos() = both("photos", base.copy(photos = photos, selected = 0))
    @Test fun empty() = both("empty", base.copy(index = 5, count = 6, title = "", description = ""))
    @Test fun keyboard() = both("keyboard", base.copy(photos = photos), ime = true)
    @Test fun undo() = both("undo", base.copy(photos = photos.take(1), undo = true))
    @Test fun first() = both("first", base.copy(index = 0, photos = photos))
    @Test @Config(qualifiers = "w360dp-h640dp-xxhdpi") fun compactEmpty() = both("compact_empty", base.copy(index = 0, count = 1, title = "", description = ""))
    @Test @Config(qualifiers = "w360dp-h640dp-xxhdpi") fun compactPhotos() = both("compact_photos", base.copy(photos = photos))
    @Test fun font200() = both("font200", base.copy(photos = photos), font = 2f)
    @Test @Config(qualifiers = "w290dp-h640dp-xxxhdpi") fun font200Narrow() = both("font200_narrow", base.copy(index = 0, count = 1, title = "", description = ""), font = 2f)

    @Test
    fun photoAndTextSwipesNavigateWithinTheirOwnAreas() {
        var index by mutableStateOf(0)
        var selected by mutableStateOf(0)
        var opened = 0
        var created = 0
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                StepEditorContent(
                    base.copy(stepId = "step-$index", index = index, count = 2, photos = photos, selected = selected),
                    null,
                    StepEditorActions(
                        onPrev = { index-- }, onNext = { index++ },
                        onSelect = { selected = it },
                        onNewStep = { created++ }, onEditPhoto = { opened++ },
                    ),
                    imeOpenOverride = false,
                )
            }
        }
        val preview = compose.onNodeWithContentDescription("Фото 1 из 2")
        preview.performTouchInput { click(center) }
        preview.performTouchInput { swipeRight() }
        compose.runOnIdle { assertEquals(0, index) }
        preview.performTouchInput { swipeLeft() }
        val nextPreview = compose.onNodeWithContentDescription("Фото 2 из 2")
        nextPreview.performTouchInput { swipeLeft() }
        compose.runOnIdle {
            assertEquals(0, index)
            assertEquals(1, selected)
            assertEquals(1, opened)
        }
        nextPreview.performTouchInput { swipeRight() }
        val title = compose.onNodeWithContentDescription("Заголовок")
        title.performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(1, index) }
        title.performTouchInput { swipeLeft() }
        compose.runOnIdle {
            assertEquals(1, index)
            assertEquals(0, created)
            assertEquals(0, selected)
        }
        title.performMouseInput {
            moveTo(center - Offset(width * .3f, 0f))
            press()
            moveTo(center + Offset(width * .3f, 0f))
            release()
        }
        compose.runOnIdle {
            assertEquals(0, index)
            assertEquals(1, opened)
        }
    }

    @Test
    fun downwardSwipeFromHeaderClearsTextFocus() {
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                StepEditorContent(base, null, StepEditorActions(), imeOpenOverride = true)
            }
        }
        val title = compose.onNodeWithContentDescription("Заголовок")
        title.performClick().assertIsFocused()
        compose.onNodeWithText("Все шаги").performTouchInput {
            swipe(center, center + Offset(0f, 100.dp.toPx()))
        }
        title.assertIsNotFocused()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun keepsTheCaretAboveTheKeyboardAsBothFieldsGrow() {
        var state by mutableStateOf(base.copy(title = "", description = ""))
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                Box(Modifier.height(300.dp).testTag("editing viewport")) {
                    StepEditorContent(
                        state, null,
                        StepEditorActions(
                            onTitle = { state = state.copy(title = it) },
                            onDescription = { state = state.copy(description = it) },
                        ),
                        imeOpenOverride = true,
                    )
                }
            }
        }
        val text = "Проверьте крепления перед сборкой. ".repeat(24)
        fun assertCaretVisible(label: String) {
            val field = compose.onNodeWithContentDescription(label)
            val layouts = mutableListOf<TextLayoutResult>()
            field.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertEquals(text, layout.layoutInput.text.text)
            val caret = layout.getCursorRect(text.length).translate(field.fetchSemanticsNode().positionInRoot)
            val viewport = compose.onNodeWithTag("editing viewport").fetchSemanticsNode().boundsInRoot
            assertTrue("Caret is below the viewport: $caret, $viewport", caret.bottom <= viewport.bottom)
            assertTrue("Caret is behind the header: $caret", caret.top >= viewport.top)
        }
        val title = compose.onNodeWithContentDescription("Заголовок")
        title.performClick().performTextInput(text)
        assertCaretVisible("Заголовок")
        title.performImeAction()
        compose.onNodeWithContentDescription("Описание").performTextInput(text)
        assertCaretVisible("Описание")
    }

    private fun both(name: String, state: StepEditorState, ime: Boolean = false, font: Float = 1f) {
        var mode by mutableStateOf(ThemeMode.Light)
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, font)) {
                ShowHowTheme(mode) { StepEditorContent(state, null, StepEditorActions(), imeOpenOverride = ime) }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/s06_${name}_light.png")
        mode = ThemeMode.Dark
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/s06_${name}_dark.png")
    }
}
