package app.showhow.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import app.showhow.model.Block
import app.showhow.model.Guide
import app.showhow.model.GuideStatus
import app.showhow.model.StepPhoto
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
@Config(sdk = [35])
class GuidePdfTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun filenameKeepsCyrillicAndFitsTheFilesystem() {
        assertEquals("Очистка_кофемашины.pdf", pdfFileName("  Очистка кофемашины "))
        assertEquals("Без_названия.pdf", pdfFileName(" \n\t "))
        assertEquals("Кухня_Плита.pdf", pdfFileName("Кухня/Плита"))
        val longest = pdfFileName("😀".repeat(200))
        assertTrue(longest.toByteArray().size <= 255)
        assertFalse(longest.any { it == '\uFFFD' })
    }

    @Test fun blankDraftPlansOnePage() {
        assertEquals(1, layoutGuidePdf(draft(), Typeface.DEFAULT, Typeface.DEFAULT_BOLD).count)
    }

    @Test fun longCyrillicTextFlowsOverMultiplePages() {
        val longStep = Block.Step("s", "Очистка", "Промойте детали тёплой водой.\n".repeat(170), emptyList())
        val guide = draft(listOf(Block.Section("section", "Подготовка"), longStep))
        val count = layoutGuidePdf(guide, Typeface.DEFAULT, Typeface.DEFAULT_BOLD).count
        assertTrue(count > 2)
    }

    @Test fun missingEditedImageDoesNotFallBackToOriginalOrPublishPdf() = runBlocking {
        val original = folder.newFile("original.jpg")
        val photo = StepPhoto("p", "a", original.path, original.path, 10, 10, """{"version":1}""", 1)
        val file = File(folder.root, "result.pdf")
        val result = runCatching { write(draft(listOf(Block.Step("s", "", "", listOf(photo)))), file) }
        assertTrue(result.exceptionOrNull() is PdfPhotoException)
        assertTrue(original.isFile)
        assertFalse(file.exists())
    }

    @Test fun printMarkKeepsItsSquareStackWhenMagnified() {
        val bitmap = Bitmap.createBitmap(140, 140, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap).apply { scale(10f, 10f) }
            PdfPrintMark.draw(canvas, 0f, 0f)
            val ink = (0 until bitmap.width).flatMap { x ->
                (0 until bitmap.height).mapNotNull { y ->
                    (x to y).takeIf { Color.alpha(bitmap.getPixel(x, y)) != 0 }
                }
            }
            assertTrue(ink.isNotEmpty())
            val width = ink.maxOf { it.first } - ink.minOf { it.first } + 1
            val height = ink.maxOf { it.second } - ink.minOf { it.second } + 1
            assertTrue(width in 109..112)
            assertTrue(height in 109..112)
            assertTrue(Color.red(bitmap.getPixel(63, 55)) > Color.green(bitmap.getPixel(63, 55)))
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun sectionAndFirstPhotoStepMoveTogetherWhenTheyDoNotFit() {
        val image = folder.newFile("photo.jpg")
        val bitmap = Bitmap.createBitmap(125, 168, Bitmap.Config.ARGB_8888)
        try {
            image.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
        } finally {
            bitmap.recycle()
        }
        val photo = StepPhoto("p", "a", image.path, image.path, 125, 168, null, 0)
        val guide = draft(listOf(
            Block.Step("first", "", List(28) { "Одна строка" }.joinToString("\n"), emptyList()),
            Block.Section("second", "Следующий раздел"),
            Block.Step("third", "Фото", "", listOf(photo)),
        ))
        val pages = layoutGuidePdf(guide, Typeface.DEFAULT, Typeface.DEFAULT_BOLD)
        assertEquals(2, pages.count)
        val firstPage = Bitmap.createBitmap(A4_WIDTH, A4_HEIGHT, Bitmap.Config.ARGB_8888)
        val secondPage = Bitmap.createBitmap(A4_WIDTH, A4_HEIGHT, Bitmap.Config.ARGB_8888)
        try {
            pages.drawPage(Canvas(firstPage), 0, draft = true)
            pages.drawPage(Canvas(secondPage), 1, draft = true)
            assertEquals(Color.WHITE, firstPage.getPixel(51, 66))
            assertEquals(0xFF151515.toInt(), secondPage.getPixel(51, 66))
            for (page in listOf(firstPage, secondPage)) {
                assertTrue(Color.red(page.getPixel(100, 796)) < 255)
                assertEquals(Color.WHITE, page.getPixel(47, 796))
                assertEquals(Color.WHITE, page.getPixel(100, 797))
            }
        } finally {
            firstPage.recycle()
            secondPage.recycle()
        }
    }

    private suspend fun write(guide: Guide, file: File) =
        writeGuidePdf(guide, file, Typeface.DEFAULT, Typeface.DEFAULT_BOLD, Typeface.DEFAULT, Typeface.DEFAULT_BOLD)

    private fun draft(blocks: List<Block> = emptyList()) =
        Guide("id", "", "", GuideStatus.DRAFT, null, 0, 0, false, blocks)
}
