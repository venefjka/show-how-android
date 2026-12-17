package app.showhow.feature.reader

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import app.showhow.model.Block
import app.showhow.model.Guide
import app.showhow.model.GuideStatus
import app.showhow.model.StepPhoto
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** S08 Photo Viewer and Compact Photo Viewer in both themes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class ReaderPhotoViewerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fullScreen() = capture("full")
    @Test @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun compact() = capture("compact")

    @Test fun stepTextAlignsSectionWithProgressAndSeparatesParagraphs() {
        var mode by mutableStateOf(ThemeMode.Light)
        val step = Block.Step("step", "Название шага", "Первый абзац.\n\nВторой абзац.", emptyList())
        compose.setContent {
            ShowHowTheme(mode) {
                ReaderSheet { StepText(ReadStep(step, "Начало работы"), index = 0, count = 8) }
            }
        }
        for ((theme, suffix) in listOf(ThemeMode.Light to "light", ThemeMode.Dark to "dark")) {
            compose.runOnIdle { mode = theme }
            val section = compose.onNodeWithText("Начало работы").fetchSemanticsNode().boundsInRoot
            val progress = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
                .fetchSemanticsNode().boundsInRoot
            assertTrue(kotlin.math.abs(section.right - progress.right) <= 1f)
            val title = compose.onNodeWithText(step.title).fetchSemanticsNode().boundsInRoot
            val description = compose.onNodeWithText(step.description).fetchSemanticsNode().boundsInRoot
            assertTrue(description.top - title.bottom in title.height * .3f..title.height * .6f)
            compose.onRoot().captureRoboImage("src/test/screenshots/s08_step_text_${suffix}.png")
        }
    }

    @Test fun landscapeFrameExpandsWhenTheStepHasNoText() = withPhotos(width = 320, height = 240) { photos ->
        var description by mutableStateOf("Одна строка")
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                val step = Block.Step("step", "", description, photos.take(1))
                val guide = Guide("guide", "Инструкция", "", GuideStatus.READY, null, 0, 0, false, listOf(step))
                ReaderPage(
                    guide, null, emptyList(), readingSteps(guide.blocks), index = 0, resumeIndex = 0,
                    onBack = {}, onPreview = {}, onEdit = {}, onOpenStep = {},
                    onPrevious = {}, onNext = {}, notice = null, dismissNotice = {},
                )
            }
        }
        val photo = compose.onNodeWithContentDescription("Фото 1 из 1")
        val withText = photo.fetchSemanticsNode().boundsInRoot
        compose.runOnIdle { description = "" }
        val photoOnly = photo.fetchSemanticsNode().boundsInRoot
        assertTrue(photoOnly.height > withText.height)
        org.junit.Assert.assertEquals(withText.top, photoOnly.top, 0.5f)
        compose.onNodeWithText("Шаг 1 из 1").assertIsDisplayed()
    }

    @Test fun coverOpensAsSinglePhotoAndClosesToContents() = withPhotos { photos ->
        val step = Block.Step("step", "Первый шаг", "", photos)
        val guide = Guide("guide", "Инструкция", "", GuideStatus.READY, null, 0, 0, false, listOf(step))
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                ReaderPage(
                    guide, null, emptyList(), readingSteps(guide.blocks), index = -1, resumeIndex = 0,
                    onBack = {}, onPreview = {}, onEdit = {}, onOpenStep = { error("Opened a step") },
                    onPrevious = {}, onNext = {}, notice = null, dismissNotice = {},
                )
            }
        }
        compose.onNodeWithContentDescription("Обложка инструкции").performClick()
        compose.onNodeWithContentDescription("Сохранить фото").assertIsDisplayed()
        compose.onNodeWithText("1 из 2").assertDoesNotExist()
        compose.onNodeWithContentDescription("Закрыть").performClick()
        compose.onNodeWithContentDescription("Закрыть").assertDoesNotExist()
        compose.onNodeWithText("Инструкция").assertIsDisplayed()
        compose.onNodeWithContentDescription("Обложка инструкции").assertIsDisplayed()
    }

    @Test fun opensTappedFrameAndReturnsWithLastViewedFrame() = withPhotos { photos ->
        var index by mutableIntStateOf(0)
        var open by mutableStateOf(false)
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                Box(Modifier.fillMaxSize()) {
                    if (open) ReaderPhotoViewer(photos, index, Rect.Zero, { index = it }, { open = false })
                    else ReaderStage(null, photos, index, 180.dp, 0.dp,
                        onSelect = { index = it }, onOpenPhoto = { open = true })
                }
            }
        }
        compose.onNodeWithContentDescription("Фото 2").performClick()
        compose.onNodeWithContentDescription("Фото 2 из 2").performClick()
        compose.onNodeWithText("2 из 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Фото 1").performClick()
        compose.onNodeWithText("1 из 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Фото 1 из 2").performTouchInput { swipeLeft() }
        compose.onNodeWithText("2 из 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Закрыть").performClick()
        compose.onNodeWithContentDescription("Фото 2 из 2").assertIsDisplayed()
    }

    private fun capture(name: String) = withPhotos { photos ->
        var mode by mutableStateOf(ThemeMode.Light)
        compose.setContent {
            ShowHowTheme(mode) { ReaderPhotoViewer(photos, 0, Rect.Zero, {}, {}) }
        }
        compose.waitUntil(5_000) {
            compose.onNodeWithContentDescription("Сохранить фото").fetchSemanticsNode().config
                .let { SemanticsProperties.Disabled !in it }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/s08_viewer_${name}_light.png")
        compose.runOnIdle { mode = ThemeMode.Dark }
        compose.onRoot().captureRoboImage("src/test/screenshots/s08_viewer_${name}_dark.png")
    }

    private fun withPhotos(width: Int = 240, height: Int = 320, block: (List<StepPhoto>) -> Unit) {
        val files = List(2) { File.createTempFile("reader-photo", ".jpg") }
        try {
            val photos = files.mapIndexed { index, file ->
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(if (index == 0) 0xFF495768.toInt() else 0xFF735A42.toInt())
                    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                } finally {
                    bitmap.recycle()
                }
                val id = "p$index"
                StepPhoto(id, id, file.path, file.path, width, height, null, 0)
            }
            block(photos)
        } finally {
            files.forEach { it.delete() }
        }
    }
}
