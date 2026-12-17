package app.showhow.data

import app.showhow.data.files.TemporaryFiles
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TemporaryFilesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun clearRemovesDerivedFilesAndIdleExportsIncludingSharedCopies() = runTest {
        val cache = folder.newFolder("cache")
        val originalProcess = TemporaryFiles(cache)
        val orphan = originalProcess.newPdf("Черновик.pdf")
        originalProcess.preparePdf(orphan)
        orphan.writeText("orphan")
        val sent = originalProcess.newPdf("Отправлено.pdf")
        originalProcess.preparePdf(sent)
        sent.writeText("shared")
        originalProcess.protectPdf(sent, TemporaryFiles.PdfUse.SHARE)
        val saving = originalProcess.newPdf("Сохраняется.pdf")
        originalProcess.preparePdf(saving)
        saving.writeText("saving")
        originalProcess.protectPdf(saving, TemporaryFiles.PdfUse.SAVE)

        val capture = File(cache, "capture/session/photo.jpg").apply { parentFile?.mkdirs(); writeText("capture") }
        val importing = File(cache, "import/temp.jpg").apply { parentFile?.mkdirs(); writeText("import") }
        val legacy = File(cache, "export/old/PDF.pdf").apply { parentFile?.mkdirs(); writeText("legacy") }
        val derived = File(cache, "derived/preview.webp").apply { parentFile?.mkdirs(); writeText("derived") }
        val originals = folder.newFolder("originals")
        val original = File(originals, "photo.jpg").apply { writeText("original") }
        val saved = folder.newFile("Пользовательская копия.pdf").apply { writeText("external") }

        val afterRestart = TemporaryFiles(cache)
        val expectedBytes = orphan.length() + derived.length() + sent.length()
        assertEquals(expectedBytes, afterRestart.size())
        val result = afterRestart.clear()
        assertEquals(expectedBytes, result.freedBytes)
        assertEquals(0L, result.remaining)
        assertFalse(result.failed)
        assertFalse(orphan.exists())
        assertFalse(derived.exists())
        assertFalse(sent.parentFile!!.exists())
        listOf(capture, importing, legacy, original, saved, saving).forEach {
            assertTrue(it.path, it.isFile)
        }
    }

    @Test fun clearLeavesTheActivePreviewAndCanRemoveItsSharedCopyAfterClosing() = runTest {
        val files = TemporaryFiles(folder.newFolder("cache"))
        val preview = files.newPdf("Инструкция.pdf")
        files.preparePdf(preview)
        preview.writeText("active")
        assertEquals(0L, files.clear().freedBytes)
        assertTrue(preview.exists())
        files.protectPdf(preview, TemporaryFiles.PdfUse.SHARE)
        assertEquals(0L, files.clear().freedBytes)
        assertTrue(preview.exists())
        files.releasePdf(preview)
        val bytes = preview.length()
        assertEquals(bytes, files.size())
        assertEquals(bytes, files.clear().freedBytes)
        assertFalse(preview.parentFile!!.exists())
    }

    @Test fun sharedPdfsSurviveAnAppRestartAndAreSweptAfterDeviceReboot() = runTest {
        val cache = folder.newFolder("cache")
        val files = TemporaryFiles(cache) { 10 }
        val shared = files.newPdf("Поделиться.pdf")
        files.preparePdf(shared)
        shared.writeText("shared")
        files.protectPdf(shared, TemporaryFiles.PdfUse.SHARE)
        files.releasePdf(shared)

        val legacy = files.newPdf("Старый экспорт.pdf")
        files.preparePdf(legacy)
        legacy.writeText("legacy")
        File(legacy.parentFile, ".shared").createNewFile()
        files.releasePdf(legacy)

        val saved = folder.newFile("Сохранённая копия.pdf")
        saved.writeText("saved")
        val restarted = TemporaryFiles(cache) { 10 }
        restarted.sweepSharedPdfs()
        assertTrue(shared.exists())
        assertTrue(legacy.exists())

        val rebooted = TemporaryFiles(cache) { 11 }
        val current = rebooted.newPdf("Новая отправка.pdf")
        rebooted.preparePdf(current)
        current.writeText("current")
        rebooted.protectPdf(current, TemporaryFiles.PdfUse.SHARE)
        rebooted.releasePdf(current)
        rebooted.sweepSharedPdfs()
        assertFalse(shared.parentFile!!.exists())
        assertFalse(legacy.parentFile!!.exists())
        assertTrue(current.exists())
        assertEquals("saved", saved.readText())
    }
}
