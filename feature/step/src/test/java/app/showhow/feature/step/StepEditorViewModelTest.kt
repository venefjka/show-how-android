package app.showhow.feature.step

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.showhow.data.db.ShowHowDatabase
import app.showhow.data.files.PhotoFiles
import app.showhow.data.files.PhotoImporter
import app.showhow.data.repo.FileSweeper
import app.showhow.data.repo.GuideRepository
import app.showhow.data.repo.PreferencesRepository
import app.showhow.model.Block
import java.io.File
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StepEditorViewModelTest {
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun gallerySelectsTheLastSuccessfullyAddedPhoto() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "step-gallery-${System.nanoTime()}").apply { mkdirs() }
        val files = PhotoFiles(root, File(root, "cache"))
        val prefs = PreferencesRepository(PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(root, "test.preferences_pb")
        })
        val db = Room.inMemoryDatabaseBuilder(context, ShowHowDatabase::class.java).build()
        val guides = GuideRepository(db, files, PhotoImporter(files), FileSweeper(db, files))
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val guideId = guides.createGuide(null)
            val stepId = guides.addStep(guideId)
            val image = File(root, "source.jpg")
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            image.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            bitmap.recycle()
            val first = guides.addPhoto(stepId) { image.inputStream() }
            val editor = StepEditorViewModel(
                SavedStateHandle(mapOf("guideId" to guideId, "stepId" to stepId)), guides, prefs, context,
            )
            try {
                withContext(Dispatchers.IO) {
                    withTimeout(5_000) { editor.state.first { it.photos.singleOrNull()?.id == first } }
                }
                val uri = Uri.fromFile(image)
                for (count in 2..4) {
                    editor.select(0)
                    val sources = if (count == 3) listOf(uri, Uri.fromFile(File(root, "missing.jpg"))) else listOf(uri)
                    editor.addPhotos(sources)
                    val ready = withContext(Dispatchers.IO) {
                        withTimeout(5_000) {
                            editor.state.first { it.photos.size == count && it.selected == count - 1 }
                        }
                    }
                    assertEquals(first, ready.photos.first().id)
                }
                editor.addPhotos(emptyList())
                assertEquals(3, editor.state.value.selected)
            } finally {
                editor.viewModelScope.cancel()
            }
        } finally {
            Dispatchers.resetMain()
            db.close()
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun deletedPhotoStaysHiddenWhenUndoExpires() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "step-removal-${System.nanoTime()}")
        val files = PhotoFiles(root, File(root, "cache"))
        val prefs = PreferencesRepository(PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(root, "test.preferences_pb")
        })
        val db = Room.inMemoryDatabaseBuilder(context, ShowHowDatabase::class.java).build()
        val guides = GuideRepository(db, files, PhotoImporter(files), FileSweeper(db, files))
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val guideId = guides.createGuide(null)
            val stepId = guides.addStep(guideId)
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            val jpeg = ByteArrayOutputStream().use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)
                output.toByteArray()
            }
            bitmap.recycle()
            val photoId = guides.addPhoto(stepId) { ByteArrayInputStream(jpeg) }
            val editor = StepEditorViewModel(
                SavedStateHandle(mapOf("guideId" to guideId, "stepId" to stepId)), guides, prefs, context,
            )
            try {
                withContext(Dispatchers.IO) {
                    withTimeout(5_000) { editor.state.first { it.photos.any { photo -> photo.id == photoId } } }
                }
                editor.removeSelected().join()
                assertTrue(editor.state.value.undo)
                assertTrue(editor.state.value.photos.isEmpty())

                val visibleAfterRemoval = mutableListOf<String>()
                val watch = backgroundScope.launch(dispatcher) {
                    editor.state.collect { state -> visibleAfterRemoval += state.photos.map { it.id } }
                }
                advanceTimeBy(StepEditorViewModel.UNDO_MS - 1)
                assertTrue(editor.state.value.undo)
                advanceTimeBy(1)
                runCurrent()
                // Opening the camera waits for any pending photo write without leaving the step.
                withContext(Dispatchers.IO) {
                    withTimeout(5_000) { editor.openCamera(stepId) {}.join() }
                }
                runCurrent()

                assertFalse(editor.state.value.undo)
                assertTrue(editor.state.value.photos.isEmpty())
                assertTrue("The removed photo reappeared: $visibleAfterRemoval", visibleAfterRemoval.isEmpty())
                val step = guides.observeGuide(guideId).first()!!.blocks.single() as Block.Step
                assertTrue(step.photos.isEmpty())
                watch.cancel()
            } finally {
                editor.viewModelScope.cancel()
            }
        } finally {
            Dispatchers.resetMain()
            db.close()
        }
    }

    @Test
    fun savesTextWhenTypingSwitchingAndRestoringSteps() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "step-test-${System.nanoTime()}")
        val files = PhotoFiles(root, File(root, "cache"))
        val prefs = PreferencesRepository(PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(root, "test.preferences_pb")
        })
        val db = Room.inMemoryDatabaseBuilder(context, ShowHowDatabase::class.java).build()
        val guides = GuideRepository(db, files, PhotoImporter(files), FileSweeper(db, files))
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val guideId = guides.createGuide(null)
            val stepId = guides.addStep(guideId)
            val handle = SavedStateHandle(mapOf("guideId" to guideId, "stepId" to stepId))
            val editor = StepEditorViewModel(handle, guides, prefs, context)
            try {
                withContext(Dispatchers.IO) {
                    withTimeout(5_000) { editor.state.first { it.stepId == stepId } }
                }
                editor.onTitle("Снять крышку")
                editor.onDescription("Потянуть вверх")
                advanceTimeBy(StepEditorViewModel.SAVE_DELAY_MS - 1)
                val before = guides.observeGuide(guideId).first()!!.blocks.single() as Block.Step
                assertEquals("", before.title)

                advanceTimeBy(1)
                runCurrent()
                val saved = withContext(Dispatchers.IO) {
                    withTimeout(5_000) {
                        guides.observeGuide(guideId).first { guide ->
                            (guide?.blocks?.single() as? Block.Step)?.title == "Снять крышку"
                        }!!.blocks.single() as Block.Step
                    }
                }
                assertEquals("Потянуть вверх", saved.description)

                val nextId = guides.addStep(guideId)
                val lastId = guides.addStep(guideId)
                withContext(Dispatchers.IO) {
                    withTimeout(5_000) { editor.state.first { it.count == 3 } }
                }
                editor.onDescription("Сначала ослабить винты")
                editor.go(stepId, 1)
                editor.go(stepId, 1).join()
                val switched = withContext(Dispatchers.IO) {
                    withTimeout(5_000) { editor.state.first { it.stepId != stepId } }
                }
                assertEquals(nextId, switched.stepId)
                val blocks = guides.observeGuide(guideId).first()!!.blocks.filterIsInstance<Block.Step>()
                assertEquals("Сначала ослабить винты", blocks.first { it.id == stepId }.description)
                assertEquals("", blocks.first { it.id == lastId }.description)

                editor.onTitle("Проверить крепления")
                editor.onDescription("С обеих сторон")
                val restoredHandle = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
                editor.viewModelScope.cancel()

                val restored = StepEditorViewModel(restoredHandle, guides, prefs, context)
                try {
                    val restoredState = withContext(Dispatchers.IO) {
                        withTimeout(5_000) { restored.state.first { it.stepId != null } }
                    }
                    assertEquals(nextId, restoredState.stepId)
                    assertEquals("Проверить крепления", restoredState.title)
                    assertEquals("С обеих сторон", restoredState.description)

                    advanceTimeBy(StepEditorViewModel.SAVE_DELAY_MS)
                    runCurrent()
                    val restoredBlock = withContext(Dispatchers.IO) {
                        withTimeout(5_000) {
                            guides.observeGuide(guideId).first { guide ->
                                (guide?.blocks?.firstOrNull { it.id == nextId } as? Block.Step)?.title == "Проверить крепления"
                            }!!.blocks.first { it.id == nextId } as Block.Step
                        }
                    }
                    assertEquals("С обеих сторон", restoredBlock.description)
                } finally {
                    restored.viewModelScope.cancel()
                }
            } finally {
                editor.viewModelScope.cancel()
            }
        } finally {
            Dispatchers.resetMain()
            db.close()
        }
    }
}
