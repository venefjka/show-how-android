package app.showhow.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.showhow.data.db.ShowHowDatabase
import app.showhow.data.files.PhotoFiles
import app.showhow.data.files.PhotoImporter
import app.showhow.data.files.UnreadableImageException
import app.showhow.data.repo.CompleteResult
import app.showhow.data.repo.FileSweeper
import app.showhow.data.repo.FolderRepository
import app.showhow.data.repo.FolderResult
import app.showhow.data.repo.GuideRepository
import app.showhow.data.repo.InsertAt
import app.showhow.data.repo.StarterGuidePhoto
import app.showhow.data.repo.StarterGuideSection
import app.showhow.data.repo.StarterGuideStep
import app.showhow.data.repo.StepFullException
import app.showhow.model.Block
import app.showhow.model.FolderNameProblem
import app.showhow.model.GuideStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** Content rules tested against a real (in-memory) database and real files. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GuideRepositoryTest {
    private lateinit var db: ShowHowDatabase
    private lateinit var files: PhotoFiles
    private lateinit var repo: GuideRepository
    private lateinit var folders: FolderRepository
    private var now = 1_000L

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, ShowHowDatabase::class.java).allowMainThreadQueries().build()
        val root = File(ctx.filesDir, "t-${System.nanoTime()}")
        files = PhotoFiles(root, File(root, "cache"))
        val importer = PhotoImporter(files)
        repo = GuideRepository(db, files, importer, FileSweeper(db, files), clock = { ++now })
        folders = FolderRepository(db)
    }

    @After fun tearDown() { db.close(); files.root.deleteRecursively() }

    private fun jpeg(w: Int, h: Int, color: Int = Color.RED): () -> ByteArrayInputStream {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        val bytes = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        return { ByteArrayInputStream(bytes) }
    }

    private suspend fun guide(id: String) = repo.observeGuide(id).first()!!
    private fun storedFiles() = files.originals.listFiles().orEmpty().filter { it.extension == "jpg" }

    @Test fun starterGuideKeepsSectionOrderPhotoOrderAndOriginalBytes() = runTest {
        val firstPhoto = jpeg(24, 44)
        val secondPhoto = jpeg(25, 45, Color.BLUE)
        val sections = listOf(
            StarterGuideSection("Начало работы", listOf(
                StarterGuideStep("Создайте инструкцию", "", listOf(
                    StarterGuidePhoto(firstPhoto, "{}"),
                    StarterGuidePhoto(secondPhoto, "{}"),
                )),
            )),
            StarterGuideSection("Перед отправкой", listOf(
                StarterGuideStep("Проверьте PDF", "", listOf(StarterGuidePhoto(firstPhoto, "{}"))),
            )),
        )
        repo.installStarterGuide("Пример", "Описание", sections, folderName = "Важное", render = ::renderStarterPhoto)
        val id = repo.allGuideIds().single()
        val starter = guide(id)
        assertEquals(GuideStatus.READY, starter.status)
        assertTrue(starter.hasRestorePoint)
        assertEquals(starter.folderId, folders.observeFolders().first().single().id)
        assertEquals(listOf("Начало работы", "Создайте инструкцию", "Перед отправкой", "Проверьте PDF"),
            starter.blocks.map { if (it is Block.Section) it.title else (it as Block.Step).title })
        val photos = (starter.blocks[1] as Block.Step).photos
        assertEquals(listOf(24 to 44, 25 to 45), photos.map { it.width to it.height })
        assertTrue(File(photos.first().originalPath).readBytes().contentEquals(firstPhoto().readBytes()))
        assertTrue(photos.all { it.editJson == "{}" && File(it.imagePath).extension == "png" && File(it.imagePath).isFile })
        assertTrue(repo.pendingPhotoEdits(id).isEmpty())

        repo.updateMeta(id, "Моя инструкция", "")
        repo.installStarterGuide("Пример", "", sections, render = ::renderStarterPhoto)
        assertEquals(setOf(id), repo.allGuideIds())
        assertEquals("Моя инструкция", guide(id).title)
        assertEquals(2, storedFiles().size)
    }

    @Test fun debugWelcomeAddsOneCopyAlongsideExistingDrafts() = runTest {
        val draft = repo.createGuide(null)
        repo.updateMeta(draft, "Старый черновик", "")
        val existingFolder = (folders.create("важное") as FolderResult.Ok).id
        val sections = listOf(StarterGuideSection("Начало", listOf(
            StarterGuideStep("Первый шаг", "", listOf(StarterGuidePhoto(jpeg(24, 44), "{}"))),
        )))
        val debugId = "debug-welcome"
        repeat(2) {
            repo.installStarterGuide("Как пользоваться Show How", "", sections, debugId, "Важное", ::renderStarterPhoto)
        }
        assertEquals(setOf(draft, debugId), repo.allGuideIds())
        assertEquals("Старый черновик", guide(draft).title)
        assertEquals(GuideStatus.READY, guide(debugId).status)
        val important = folders.observeFolders().first().single()
        assertEquals(existingFolder, important.id)
        assertEquals(important.id, guide(debugId).folderId)
        assertEquals(1, storedFiles().size)
    }

    @Test fun failedStarterPhotoRenderLeavesNoPartiallyInstalledGuide() = runTest {
        val steps = listOf(StarterGuideStep("Первый шаг", "", listOf(
            StarterGuidePhoto(jpeg(24, 44), "{}"),
            StarterGuidePhoto(jpeg(25, 45), "{}"),
        )))
        try {
            repo.installStarterGuide(
                "Пример", "", listOf(StarterGuideSection("Начало", steps)), folderName = "Важное",
            ) { original, json, target ->
                val size = renderStarterPhoto(original, json, target)
                if (size.first == 25) throw IOException("Storage unavailable")
                size
            }
            throw AssertionError("Expected the photo render to fail")
        } catch (_: IOException) {
            assertTrue(repo.allGuideIds().isEmpty())
            assertTrue(folders.observeFolders().first().isEmpty())
            assertTrue(files.originals.listFiles().orEmpty().isEmpty())
            assertTrue(files.rendered.listFiles().orEmpty().isEmpty())
        }
    }

    private fun renderStarterPhoto(original: File, editJson: String, target: File): Pair<Int, Int> {
        assertEquals("{}", editJson)
        val bitmap = android.graphics.BitmapFactory.decodeFile(original.path)
        try {
            target.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            return bitmap.width to bitmap.height
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun photoEditsKeepOriginalAndOtherPhotosAcrossFailureRetryAndRestore() = runTest {
        val guideId = repo.createGuide(null)
        repo.updateMeta(guideId, "Кофемашина", "")
        val stepId = repo.addStep(guideId)
        repo.updateBlockText(stepId, "Поддон", "Снимите решётку")
        val first = repo.addPhoto(stepId, jpeg(24, 44))
        val second = repo.addPhoto(stepId, jpeg(25, 45))
        suspend fun step() = repo.guideForExport(guideId)!!.blocks.filterIsInstance<Block.Step>().single()
        val initial = step()
        val source = repo.photoEditSource(first)!!
        val originalBytes = source.original.readBytes().toList()
        suspend fun frame(target: File): Pair<Int, Int> {
            jpeg(20, 32)().use { input -> target.outputStream().use { input.copyTo(it) } }
            return 20 to 32
        }
        val firstEdit = repo.commitPhotoEdit(first, 0, """{"rotation":1}""", ::frame)
        val fallback = step().photos.first().imagePath
        assertTrue(fallback != source.original.path)
        assertTrue(File(fallback).isFile)
        try {
            repo.finishPhotoEdit(first, firstEdit) { _, target ->
                File(target.path + ".part").writeText("unfinished")
                throw IOException("Storage full")
            }
            throw AssertionError("Expected render failure")
        } catch (_: IOException) {
            assertEquals(fallback, step().photos.first().imagePath)
            assertTrue(repo.photoEditSource(first)!!.pending)
            assertEquals("""{"rotation":1}""", repo.pendingPhotoEdits().single().editJson)
            assertFalse(files.rendered.listFiles().orEmpty().any { it.name.endsWith(".part") })
        }
        repo.finishPhotoEdit(first, firstEdit) { _, target -> frame(target) }
        val rendered = step().photos.first()
        assertFalse(repo.photoEditSource(first)!!.pending)
        assertEquals(firstEdit, rendered.editRevision)
        assertFalse(File(fallback).exists())
        assertEquals(CompleteResult.DONE, repo.complete(guideId))
        val duplicate = repo.duplicate(guideId, "Без названия")
        val copiedPhoto = repo.guideForExport(duplicate)!!.blocks.filterIsInstance<Block.Step>().single().photos.first()
        assertEquals(rendered.imagePath, copiedPhoto.imagePath)
        assertFalse(repo.photoEditSource(copiedPhoto.id)!!.pending)

        repo.commitPhotoEdit(first, firstEdit, null) { error("Reset needs no rendered frame") }
        val reset = step()
        assertEquals(source.original.path, reset.photos.first().imagePath)
        assertEquals(second, reset.photos[1].id)
        assertEquals(initial.photos[1], reset.photos[1])
        assertEquals(initial.title, reset.title)
        assertEquals(initial.description, reset.description)
        repo.revertToRestorePoint(guideId)
        assertEquals(rendered, step().photos.first())
        assertTrue(File(rendered.imagePath).isFile)
        assertEquals(originalBytes, source.original.readBytes().toList())
    }

    @Test fun failedFirstFrameDoesNotCommitPhotoEdit() = runTest {
        val guideId = repo.createGuide(null)
        val stepId = repo.addStep(guideId)
        val photo = repo.addPhoto(stepId, jpeg(24, 44))
        val before = repo.photoEditSource(photo)
        try {
            repo.commitPhotoEdit(photo, 0, """{"mirror":true}""") { target ->
                File(target.path + ".part").writeText("unfinished")
                throw IOException("Storage full")
            }
            throw AssertionError("Expected frame write failure")
        } catch (_: IOException) {
            assertEquals(before, repo.photoEditSource(photo))
            assertTrue(files.rendered.listFiles().orEmpty().isEmpty())
        }
    }

    @Test fun exportReadsCurrentDraftAndKeepsOrderedBlocksAndPhotos() = runTest {
        val folderId = (folders.create("Кухня") as FolderResult.Ok).id
        val guideId = repo.createGuide(folderId)
        val empty = checkNotNull(repo.guideForExport(guideId))
        assertEquals(GuideStatus.DRAFT, empty.status)
        assertEquals("", empty.title)
        assertTrue(empty.blocks.isEmpty())

        val sectionId = repo.addSection(guideId, "Подготовка", InsertAt.End)
        val stepId = repo.addStep(guideId)
        val first = repo.addPhoto(stepId, jpeg(24, 44))
        val second = repo.addPhoto(stepId, jpeg(25, 45))
        repo.movePhoto(second, 0)
        repo.updateMeta(guideId, "Кофемашина", "")

        val snapshot = checkNotNull(repo.guideForExport(guideId))
        assertEquals("Кофемашина", snapshot.title)
        assertEquals(listOf(sectionId, stepId), snapshot.blocks.map { it.id })
        assertEquals(listOf(second, first), (snapshot.blocks[1] as Block.Step).photos.map { it.id })
        assertEquals(GuideStatus.DRAFT, guide(guideId).status)
        assertEquals(2, storedFiles().size)
    }

    @Test fun cameraConfirmKeepsOrderAndTextAndReleasesRemovedFiles() = runTest {
        val guideId = repo.createGuide(null)
        val stepId = repo.addStep(guideId)
        repo.updateBlockText(stepId, "Снять крышку", "Отложить винты")
        val removed = repo.addPhoto(stepId, jpeg(24, 44))
        val kept = repo.addPhoto(stepId, jpeg(25, 45))

        val added = repo.applyStepPhotoChanges(
            stepId, listOf(removed, kept), setOf(removed), listOf(jpeg(30, 50), jpeg(31, 51)),
        )

        val step = guide(guideId).blocks.single() as Block.Step
        assertEquals("Снять крышку", step.title)
        assertEquals("Отложить винты", step.description)
        assertEquals(listOf(kept) + added, step.photos.map { it.id })
        assertEquals(listOf(25, 30, 31), step.photos.map { it.width })
        assertEquals(3, storedFiles().size)
    }

    @Test fun cameraConfirmWithABrokenShotLeavesAllOldPhotosInPlace() = runTest {
        val guideId = repo.createGuide(null)
        val stepId = repo.addStep(guideId)
        val existing = repo.addPhoto(stepId, jpeg(24, 44))
        val before = storedFiles()
        val result = runCatching {
            repo.applyStepPhotoChanges(
                stepId, listOf(existing), setOf(existing),
                listOf(jpeg(30, 50), { ByteArrayInputStream(byteArrayOf(1, 2)) }),
            )
        }
        assertTrue(result.exceptionOrNull() is UnreadableImageException)
        assertEquals(listOf(existing), (guide(guideId).blocks.single() as Block.Step).photos.map { it.id })
        assertEquals(before, storedFiles())
    }

    @Test fun emptyNewGuideLeavesNoCard() = runTest {
        val g = repo.createGuide(null)
        val s = repo.addStep(g)
        assertTrue(repo.discardStepIfEmpty(s))
        assertTrue(repo.discardGuideIfEmpty(g))
        assertTrue(repo.observeLibrary().first().isEmpty())
    }

    @Test fun leavingConstructorWithoutAddingContentDiscardsNewGuideInFolder() = runTest {
        val folder = (folders.create("Кухня") as FolderResult.Ok).id
        val g = repo.createGuide(folder)

        assertEquals(folder, guide(g).folderId)
        assertTrue(guide(g).blocks.isEmpty())
        assertTrue(repo.discardGuideIfEmpty(g))
        assertTrue(repo.observeLibrary().first().isEmpty())
    }

    @Test fun libraryCountsOnlyStepsVisibleInReader() = runTest {
        val g = repo.createGuide(null)
        repo.addSection(g, "Подготовка", InsertAt.End)
        val step = repo.addStep(g)
        repo.updateBlockText(step, " \n\t", "\u00A0")
        assertEquals(0, repo.observeLibrary().first().single().stepCount)

        repo.updateBlockText(step, "", "Только описание")
        assertEquals(1, repo.observeLibrary().first().single().stepCount)
    }

    @Test fun guideWithContentIsKept() = runTest {
        val g = repo.createGuide(null)
        val s = repo.addStep(g)
        repo.updateBlockText(s, "", "Только описание")
        assertFalse(repo.discardStepIfEmpty(s))
        assertFalse(repo.discardGuideIfEmpty(g))
    }

    @Test fun unnamedGuideWithOnlyASectionStaysInLibraryAsDraft() = runTest {
        val g = repo.createGuide(null)
        val section = repo.addSection(g, "Подготовка", InsertAt.End)

        assertFalse(repo.discardGuideIfEmpty(g))

        val card = repo.observeLibrary().first().single()
        assertEquals(g, card.id)
        assertEquals(GuideStatus.DRAFT, card.status)
        assertEquals(listOf(Block.Section(section, "Подготовка")), guide(g).blocks)
    }

    @Test fun completionNeedsTitleAndStep_andDropsEmptySections() = runTest {
        val g = repo.createGuide(null)
        assertEquals(CompleteResult.MISSING_TITLE, repo.complete(g))
        repo.updateMeta(g, "Очистка", "")
        assertEquals(CompleteResult.NO_STEPS, repo.complete(g))
        val s = repo.addStep(g)
        repo.updateBlockText(s, "Снять поддон", "")
        repo.addSection(g, "Пустой раздел", InsertAt.End)
        repo.addSection(g, "Перед шагом", InsertAt.Before(s))
        assertEquals(CompleteResult.DONE, repo.complete(g))
        val done = guide(g)
        assertEquals(GuideStatus.READY, done.status)
        assertEquals(listOf("Перед шагом", "Снять поддон"), done.blocks.map { (it as? Block.Section)?.title ?: (it as Block.Step).title })
        assertTrue(done.hasRestorePoint)
    }

    @Test fun openingKeepsStatus_changeMakesDraft_revertRestores() = runTest {
        val g = repo.createGuide(null)
        repo.updateMeta(g, "Роутер", "")
        val s = repo.addStep(g)
        repo.updateBlockText(s, "Шаг 1", "")
        repo.addPhoto(s, jpeg(400, 300))
        repo.complete(g)
        val folder = (folders.create("Дом") as FolderResult.Ok).id
        repo.setFolder(g, folder)
        assertEquals("folder is filing, not content", GuideStatus.READY, guide(g).status)

        repo.updateBlockText(s, "Шаг 1 изменён", "")
        val p = (guide(g).blocks[0] as Block.Step).photos[0].id
        repo.removePhoto(p)
        assertEquals(GuideStatus.DRAFT, guide(g).status)
        assertEquals(1, repo.observeLibrary().first().size) // one card
        assertEquals("the restore point still holds the photo", 1, storedFiles().size)

        repo.revertToRestorePoint(g)
        val back = guide(g)
        assertEquals(GuideStatus.READY, back.status)
        assertEquals("Шаг 1", (back.blocks[0] as Block.Step).title)
        assertEquals(1, (back.blocks[0] as Block.Step).photos.size)
        assertEquals("keeps the current folder", folder, back.folderId)
    }

    @Test fun filesAreDeletedOnlyWhenUnreferenced() = runTest {
        val g = repo.createGuide(null)
        repo.updateMeta(g, "А", "")
        val s = repo.addStep(g)
        repo.addPhoto(s, jpeg(200, 200))
        val copy = repo.duplicate(g, "Без названия")
        assertEquals("А — копия", guide(copy).title)
        assertEquals("duplicate shares the original", 1, storedFiles().size)
        repo.deleteGuide(g)
        assertEquals(1, storedFiles().size)
        repo.deleteGuide(copy)
        assertEquals(0, storedFiles().size)
    }

    @Test fun samePhotoTwiceIsStoredOnce_andStepHoldsFour() = runTest {
        val g = repo.createGuide(null)
        val s = repo.addStep(g)
        val src = jpeg(100, 100)
        repeat(4) { repo.addPhoto(s, src) }
        assertEquals(1, storedFiles().size)
        assertEquals(4, (guide(g).blocks[0] as Block.Step).photos.size)
        val thrown = runCatching { repo.addPhoto(s, jpeg(50, 50, Color.BLUE)) }.exceptionOrNull()
        assertTrue(thrown is StepFullException)
        assertEquals("a rejected import leaves no file", 1, storedFiles().size)
    }

    @Test fun importDownscalesToBudget() = runTest {
        val g = repo.createGuide(null)
        val s = repo.addStep(g)
        repo.addPhoto(s, jpeg(4000, 3000))
        val p = (guide(g).blocks[0] as Block.Step).photos[0]
        assertEquals(PhotoImporter.MAX_LONG_SIDE, maxOf(p.width, p.height))
    }

    @Test fun brokenImageChangesNothing() = runTest {
        val g = repo.createGuide(null)
        val s = repo.addStep(g)
        val r = runCatching { repo.addPhoto(s) { ByteArrayInputStream("not an image".toByteArray()) } }
        assertTrue(r.exceptionOrNull() is UnreadableImageException)
        assertTrue((guide(g).blocks[0] as Block.Step).photos.isEmpty())
        assertTrue(storedFiles().isEmpty())
        assertTrue(files.importTmp.listFiles().orEmpty().isEmpty())
    }

    @Test fun deletingFolderUnfilesGuides() = runTest {
        val f = (folders.create("Кухня") as FolderResult.Ok).id
        assertEquals(FolderResult.Invalid(FolderNameProblem.DUPLICATE), folders.create(" кухня "))
        val g = repo.createGuide(f)
        repo.updateMeta(g, "Чайник", "")
        folders.delete(f)
        assertNull(guide(g).folderId)
    }

    @Test fun reorderingManyTimesKeepsOrder() = runTest {
        val g = repo.createGuide(null)
        val a = repo.addStep(g); val b = repo.addStep(g)
        // Squeeze 40 steps between a and b: the gap runs out and the guide is renumbered.
        val inserted = (1..40).map { repo.addStep(g, InsertAt.After(a)) }
        val order = guide(g).blocks.map { it.id }
        assertEquals(a, order.first()); assertEquals(b, order.last())
        assertEquals(inserted.reversed(), order.subList(1, 41))
    }

    @Test fun orphanSweepRemovesStrayFiles() = runTest {
        files.originals.mkdirs()
        val stray = File(files.originals, "stray.jpg").apply { writeText("x") }
        FileSweeper(db, files).sweepOrphans(olderThan = stray.lastModified() + 1)
        assertFalse(stray.exists())
    }

    @Test fun completedGuideIsNeverDiscardedAsEmpty() = runTest {
        val g = repo.createGuide(null)
        repo.updateMeta(g, "Готовая", "")
        val s = repo.addStep(g); repo.updateBlockText(s, "Шаг", "")
        repo.complete(g)
        repo.deleteBlock(s); repo.updateMeta(g, "", "")
        assertFalse(repo.discardGuideIfEmpty(g))
        repo.revertToRestorePoint(g)
        assertEquals("Готовая", guide(g).title)
    }

    @Test fun sweepSparesFilesOfAnImportInProgress() = runTest {
        files.originals.mkdirs()
        val fresh = File(files.originals, "importing.jpg").apply { writeText("x") }
        FileSweeper(db, files).sweepOrphans(olderThan = fresh.lastModified() - 1)
        assertTrue(fresh.exists())
    }

    @Test fun exifRotationIsApplied_andTransparencyTurnsWhite() = runTest {
        val g = repo.createGuide(null)
        val s = repo.addStep(g)
        // 400×300 JPEG marked «rotate 90°» is stored upright as 300×400.
        val tmp = File(files.root, "rot.jpg").apply { parentFile?.mkdirs(); writeBytes(jpeg(400, 300)().readBytes()) }
        androidx.exifinterface.media.ExifInterface(tmp.path).apply {
            setAttribute(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, "6"); saveAttributes()
        }
        repo.addPhoto(s) { tmp.inputStream() }
        val p = (guide(g).blocks[0] as Block.Step).photos[0]
        assertEquals(300 to 400, p.width to p.height)

        val png = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888) // fully transparent
        val bytes = ByteArrayOutputStream().also { png.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        repo.addPhoto(s) { ByteArrayInputStream(bytes) }
        val stored = (guide(g).blocks[0] as Block.Step).photos[1]
        val px = android.graphics.BitmapFactory.decodeFile(stored.imagePath).getPixel(5, 5)
        assertTrue("expected white, got ${Integer.toHexString(px)}", Color.red(px) > 240 && Color.blue(px) > 240)
    }

    @Test fun movingToAnUnknownAnchorFails() = runTest {
        val g = repo.createGuide(null)
        val a = repo.addStep(g)
        assertTrue(runCatching { repo.moveBlock(a, InsertAt.After("нет такого")) }.isFailure)
        assertTrue(runCatching { repo.moveBlock(a, InsertAt.After(a)) }.isFailure)
    }

    /* S02/S03 bulk actions: all or nothing, files only after the commit. */

    private suspend fun readyGuide(title: String, folder: String? = null): String {
        val g = repo.createGuide(folder)
        repo.updateMeta(g, title, "")
        val s = repo.addStep(g); repo.updateBlockText(s, "Шаг", "")
        repo.addPhoto(s, jpeg(120, 120, Color.rgb(title.length * 20, 40, 90)))
        repo.complete(g)
        return g
    }

    @Test fun deletingASelectionRemovesGuidesAndTheirFiles() = runTest {
        val a = readyGuide("А"); val b = readyGuide("Бб"); val keep = readyGuide("Ввв")
        assertEquals(3, storedFiles().size)
        repo.deleteGuides(listOf(a, b))
        assertEquals(listOf(keep), repo.observeLibrary().first().map { it.id })
        assertEquals(1, storedFiles().size)
    }

    @Test fun movingASelectionFilesAllAndKeepsThemReady() = runTest {
        val f = (folders.create("Дом") as FolderResult.Ok).id
        val a = readyGuide("А"); val b = readyGuide("Бб")
        repo.setFolder(listOf(a, b), f)
        listOf(a, b).forEach { assertEquals(f, guide(it).folderId); assertEquals(GuideStatus.READY, guide(it).status) }
        repo.setFolder(listOf(a, b), null)
        listOf(a, b).forEach { assertNull(guide(it).folderId) }
    }

    @Test fun copyOfUntitledStaysUntitled_andCopiesEditApart() = runTest {
        val g = repo.createGuide(null)
        val s = repo.addStep(g); repo.updateBlockText(s, "Шаг", "")
        val copy = repo.duplicate(g, "Без названия")
        assertEquals("", guide(copy).title)
        repo.updateMeta(copy, "Копия", "")
        assertEquals("", guide(g).title)
        assertEquals("Копия", guide(copy).title)
    }
}
