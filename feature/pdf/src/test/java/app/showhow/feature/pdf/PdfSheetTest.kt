package app.showhow.feature.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import app.showhow.render.A4_HEIGHT
import app.showhow.render.A4_WIDTH
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class PdfSheetTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val files = TemporaryFolder()

    @Test fun previewAt393dp() = preview("393")

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun previewAt360dp() = preview("360")

    private fun preview(size: String) {
        val file = files.newFile("Кофемашина.pdf")
        val export = PdfExport(file, 1)
        var state by mutableStateOf(PdfPreviewState(name = file.name, export = export))
        var mode by mutableStateOf(ThemeMode.Light)
        var saved = 0
        var shared = 0
        var closed = false
        compose.setContent {
            ShowHowTheme(mode) {
                PdfSheet(state, { closed = true }, { saved++ }, { shared++ }, {},
                    { error("Could not render test PDF") }, { state = state.copy(previewed = true) },
                    loadPage = { _, _, _ -> samplePage() })
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription("Страница 1 из 1").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Стр. 1 из 1").assertIsDisplayed()
        assertEqualActions()
        compose.onRoot().captureRoboImage("src/test/screenshots/s09_${size}_light.png")
        compose.runOnIdle { mode = ThemeMode.Dark }
        assertEqualActions()
        compose.onRoot().captureRoboImage("src/test/screenshots/s09_${size}_dark.png")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Поделиться").performClick()
        compose.onNodeWithContentDescription("Закрыть предпросмотр PDF").performClick()
        compose.runOnIdle {
            assertEquals(1, saved)
            assertEquals(1, shared)
            assertTrue(closed)
        }
    }

    @Test fun exportIsDisabledWhileGeneratingAndFailureCanBeRetried() {
        var mode by mutableStateOf(ThemeMode.Light)
        var state by mutableStateOf(PdfPreviewState(name = "Черновик.pdf"))
        var retries = 0
        compose.setContent {
            ShowHowTheme(mode) { PdfSheet(state, {}, {}, {}, { retries++ }, {}, {}) }
        }
        compose.onNodeWithText("Собираем PDF…").assertIsDisplayed()
        compose.onNodeWithText("Сохранить").assertIsNotEnabled()
        compose.onNodeWithText("Поделиться").assertIsNotEnabled()
        compose.onRoot().captureRoboImage("src/test/screenshots/s09_generating_light.png")
        compose.runOnIdle { mode = ThemeMode.Dark }
        compose.onRoot().captureRoboImage("src/test/screenshots/s09_generating_dark.png")
        compose.runOnIdle { state = state.copy(failure = "Не удалось открыть фото.") }
        compose.onNodeWithText("Повторить").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }

    private fun assertEqualActions() {
        val save = compose.onNodeWithText("Сохранить").fetchSemanticsNode().boundsInRoot
        val share = compose.onNodeWithText("Поделиться").fetchSemanticsNode().boundsInRoot
        assertEquals(save.width, share.width, 1f)
        assertTrue(share.left > save.right)
        for (text in listOf("Сохранить", "Поделиться")) {
            val button = compose.onNodeWithText(text).fetchSemanticsNode()
            val label = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val dp = button.layoutInfo.density.density
            val leadingSpace = label.left - button.boundsInRoot.left - 28f * dp
            val trailingSpace = button.boundsInRoot.right - label.right
            assertEquals(6f * dp, trailingSpace - leadingSpace, 2f)
        }
    }

    private fun samplePage(): Bitmap = Bitmap.createBitmap(A4_WIDTH, A4_HEIGHT, Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.WHITE)
        val canvas = Canvas(this)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 24f }
        canvas.drawText("Кофемашина", 48f, 85f, paint)
        paint.textSize = 12f
        canvas.drawText("Шаг 1. Отключите питание", 48f, 128f, paint)
        canvas.drawText("Show How     Черновик", 48f, 822f, paint)
    }
}
