package app.showhow.feature.photoeditor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import app.showhow.render.EditModel
import app.showhow.render.EditObject
import app.showhow.render.NPoint
import app.showhow.render.NRect
import app.showhow.render.PhotoRenderer
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** S07 from the original photo and editable marks, in both app themes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class PhotoEditorScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val photo by lazy { javaClass.getResourceAsStream("/s07-tray.jpg")!!.use { BitmapFactory.decodeStream(it)!! } }
    private val coral = 0xffe75b50.toInt()
    private val label = EditObject.Text(2, NPoint(.59f, .54f), "Поддон", -1, 58f / 1280, true)
    private val example = EditModel(objects = listOf(
        EditObject.Ellipse(1, NRect(.07f, .675f, .80f, .895f), coral, 20f / 1280), label,
    ))

    @Test fun default() = both("default", EditSession(EditModel(), coral))
    @Test fun sizeRailFollowsThePhotoInBothThemes() {
        assertEquals(Color.White, sizeRailTint(Color.Black))
        assertNotEquals(Color.White, sizeRailTint(Color.White))
        val split = Bitmap.createBitmap(393, 540, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(split).apply {
            drawColor(android.graphics.Color.BLACK)
            drawRect(0f, 0f, 393f, 270f, android.graphics.Paint().apply { color = android.graphics.Color.WHITE })
        }
        val mode = mutableStateOf(ThemeMode.Light)
        val session = EditSession(EditModel(), coral)
        compose.setContent {
            ShowHowTheme(mode.value) { PhotoEditorContent(session, split, PhotoRenderer(), {}, {}) }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/s07_rail_contrast_light.png")
        compose.runOnIdle { mode.value = ThemeMode.Dark }
        compose.onRoot().captureRoboImage("src/test/screenshots/s07_rail_contrast_dark.png")
    }
    @Test fun labelSelected() = both("label_selected", EditSession(example, coral).apply { select(label) })
    @Test fun markSelected() = both("mark_selected", EditSession(example, coral).apply { select(example.objects.first()) })
    @Test fun shapes() = both("shapes", EditSession(example, coral).apply {
        select(example.objects.first())
        panel = Panel.Shapes
    })
    @Test fun crop() = both("crop", EditSession(example, coral).apply {
        enterCrop()
        ratio(.75f)
        geometry(current.copy(crop = NRect(.07f, .07f, .93f, .93f)))
    })
    @Test fun eyedropper() = both("eyedropper", EditSession(example, coral).apply { panel = Panel.Eyedropper }) {
        compose.onNodeWithContentDescription("Закрыть редактор").assertIsNotEnabled()
        compose.onNodeWithText("Сбросить").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Применить правки").assertIsNotEnabled()
    }
    @Test fun color() = both("color", EditSession(example, coral).apply { use(Tool.Text); panel = Panel.Color })
    @Test @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun compactColor() = both("compact_color", EditSession(example, coral).apply { panel = Panel.Color })
    @Test fun textEntry() = both("text_entry", EditSession(example, coral).apply { select(label) }) {
        compose.onNodeWithContentDescription("Изменить текст").performClick()
    }
    @Test fun discardChanges() = both("discard", EditSession(example, coral).apply { reset() }) {
        compose.onNodeWithContentDescription("Закрыть редактор").performClick()
    }

    @Test fun selectedLabelCanBeEditedToggleItsBackgroundAndUndoDelete() {
        val session = EditSession(example, coral).apply { select(label) }
        var applied: EditModel? = null
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                PhotoEditorContent(session, photo, PhotoRenderer(), {}, { applied = session.model })
            }
        }
        compose.onNodeWithContentDescription("Изменить текст").performClick()
        compose.onNodeWithContentDescription("Подпись").performTextReplacement("Решётка")
        compose.onNodeWithContentDescription("Подпись").performImeAction()
        compose.onNodeWithContentDescription("Фон подписи").performClick()
        compose.onNodeWithContentDescription("Удалить объект").performClick()
        compose.onNodeWithContentDescription("Отменить действие").performClick()
        compose.onNodeWithContentDescription("Применить правки").performClick()
        compose.runOnIdle {
            val result = applied!!.objects.filterIsInstance<EditObject.Text>().single()
            assertEquals(label.id, result.id)
            assertEquals("Решётка", result.text)
            assertFalse(result.background)
        }
    }

    @Test fun cropCancelAndDiscardLeaveTheCommittedModelIntact() {
        val session = EditSession(example, coral)
        var closed = false
        compose.setContent {
            ShowHowTheme(ThemeMode.Dark) {
                PhotoEditorContent(session, photo, PhotoRenderer(), { closed = true }, {})
            }
        }
        compose.onNodeWithContentDescription("Обрезка").performClick()
        compose.onNodeWithContentDescription("Повернуть вправо").performClick()
        compose.onNodeWithText("Отмена").performClick()
        compose.runOnIdle { assertEquals(example, session.model) }
        compose.onNodeWithText("Сбросить").performClick()
        compose.onNodeWithContentDescription("Закрыть редактор").performClick()
        compose.onNodeWithText("Отмена").performClick()
        compose.runOnIdle { assertFalse(closed) }
        compose.onNodeWithContentDescription("Закрыть редактор").performClick()
        compose.onNodeWithText("Выйти").performClick()
        compose.runOnIdle { assertTrue(closed); assertEquals(example, session.initial) }
    }

    private fun both(name: String, edit: EditSession, enterState: () -> Unit = {}) {
        val mode = mutableStateOf(ThemeMode.Light)
        compose.setContent {
            ShowHowTheme(mode.value) { PhotoEditorContent(edit, photo, PhotoRenderer(), {}, {}) }
        }
        enterState()
        compose.onRoot().captureRoboImage("src/test/screenshots/s07_${name}_light.png")
        compose.runOnIdle { mode.value = ThemeMode.Dark }
        compose.onRoot().captureRoboImage("src/test/screenshots/s07_${name}_dark.png")
    }
}
