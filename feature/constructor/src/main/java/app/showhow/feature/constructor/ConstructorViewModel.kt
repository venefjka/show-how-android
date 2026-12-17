package app.showhow.feature.constructor

import app.showhow.designsystem.component.sectionStepCount
import app.showhow.designsystem.component.DeletionUndoTiming

import android.content.Context
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.os.ext.SdkExtensions
import android.provider.MediaStore
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.repo.CompleteResult
import app.showhow.data.repo.FolderRepository
import app.showhow.data.repo.GuideRepository
import app.showhow.data.repo.InsertAt
import app.showhow.data.repo.PhotoStepImport
import app.showhow.data.repo.PhotoStepSource
import app.showhow.model.Block
import app.showhow.model.Folder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class Insertion(val anchorId: String? = null, val before: Boolean = false) {
    fun position(): InsertAt = when {
        anchorId == null -> InsertAt.End
        before -> InsertAt.Before(anchorId)
        else -> InsertAt.After(anchorId)
    }
}

internal data class ConstructorUndo(val label: String, val imported: List<String>, val visibleUntil: Long)
internal data class FolderChoice(val folder: Folder, val coverPath: String?)

@HiltViewModel
class ConstructorViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val guides: GuideRepository,
    folders: FolderRepository,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {
    private val id: String = checkNotNull(saved["guideId"])
    val guide = guides.observeGuide(id).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    internal val folders = combine(folders.observeFolders(), guides.observeLibrary()) { available, library ->
        val newestByFolder = library.groupBy { it.folderId }
        available.map { folder ->
            FolderChoice(folder, newestByFolder[folder.id]?.maxByOrNull { it.updatedAt }?.coverPath)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val title = saved.getStateFlow<String?>("pendingTitle", null)
    val description = saved.getStateFlow<String?>("pendingDescription", null)
    val hidden = saved.getStateFlow("hiddenBlocks", arrayListOf<String>())
    internal val undo = MutableStateFlow<ConstructorUndo?>(null)
    internal val recent = MutableStateFlow<Set<String>>(emptySet())
    internal val busy = MutableStateFlow(false)
    internal val error = MutableStateFlow<String?>(null)
    private val writes = Mutex()
    private var saveJob: Job? = null
    private var undoJob: Job? = null
    private var highlightJob: Job? = null

    init {
        if (title.value != null || description.value != null) scheduleSave()
        if (hidden.value.isNotEmpty()) {
            showUndo(saved.get<String>("deleteLabel") ?: "Удалено", remaining = (
                (saved.get<Long>("deleteDeadline") ?: 0L) - System.currentTimeMillis()
            ).coerceIn(0L, DeletionUndoTiming.TOTAL_MS))
        }
    }

    fun editTitle(value: String) {
        saved["pendingTitle"] = value
        scheduleSave()
    }

    fun editDescription(value: String) {
        saved["pendingDescription"] = value
        scheduleSave()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(300)
            runSafely { writes.withLock { saveMeta() } }
        }
    }

    private suspend fun saveMeta() {
        val name = title.value
        val desc = description.value
        if (name == null && desc == null) return
        val current = guides.observeGuide(id).first() ?: return
        val newTitle = name ?: current.title
        val newDescription = (desc ?: current.description).ifBlank { "" }
        guides.updateMeta(id, newTitle, newDescription)
        guide.first { it == null || (it.title == newTitle && it.description == newDescription) }
        if (title.value == name) saved.set<String?>("pendingTitle", null)
        if (description.value == desc) saved.set<String?>("pendingDescription", null)
    }

    private fun perform(action: suspend () -> Unit) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try {
                runSafely { writes.withLock { action() } }
            } finally {
                busy.value = false
            }
        }
    }

    private suspend fun runSafely(action: suspend () -> Unit) {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error.value = "Не удалось сохранить изменения. Повторите попытку."
        }
    }

    fun navigate(onNavigate: () -> Unit) = perform {
        saveMeta()
        if (undo.value?.imported?.isNotEmpty() == true) {
            undoJob?.cancel()
            undo.value = null
        }
        onNavigate()
    }

    fun leave(onBack: () -> Unit) = perform {
        saveMeta()
        commitDeletion()
        guides.discardGuideIfEmpty(id)
        onBack()
    }

    fun complete(onComplete: () -> Unit, onMissingTitle: () -> Unit) = perform {
        saveMeta()
        commitDeletion()
        when (guides.complete(id)) {
            CompleteResult.DONE -> onComplete()
            CompleteResult.MISSING_TITLE -> onMissingTitle()
            CompleteResult.NO_STEPS -> error.value = "Добавьте хотя бы один шаг."
        }
    }

    fun setFolder(folderId: String?) = perform { guides.setFolder(id, folderId) }

    internal fun saveSection(sectionId: String?, at: Insertion, name: String, onSaved: () -> Unit) = perform {
        if (sectionId == null) guides.addSection(id, name, at.position())
        else guides.updateBlockText(sectionId, name.trim(), "")
        onSaved()
    }

    fun duplicate(stepId: String) = perform { guides.duplicateStep(stepId) }

    internal fun move(blockId: String, targetId: String, before: Boolean, onFailure: () -> Unit = {}) {
        if (busy.value) {
            onFailure()
            return
        }
        perform {
            try {
                if (blockId != targetId) guides.moveBlock(blockId, Insertion(targetId, before).position())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                onFailure()
                throw failure
            }
        }
    }

    fun delete(block: Block) = perform {
        commitDeletion()
        val label = if (block is Block.Step) "Шаг удалён" else "Раздел удалён"
        saved["hiddenBlocks"] = arrayListOf(block.id)
        saved["deleteLabel"] = label
        saved["deleteDeadline"] = System.currentTimeMillis() + DeletionUndoTiming.TOTAL_MS
        showUndo(label)
    }

    private suspend fun commitDeletion() {
        val ids = hidden.value
        if (ids.isEmpty()) return
        // Once the database write starts, this deletion can no longer be undone.
        undo.value = null
        try {
            guides.deleteBlocks(ids)
            guide.first { it == null || it.blocks.none { block -> block.id in ids } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            saved["hiddenBlocks"] = arrayListOf<String>()
            throw e
        }
        saved["hiddenBlocks"] = arrayListOf<String>()
    }

    internal fun undo(action: ConstructorUndo) {
        if (undo.value !== action) return
        if (action.imported.isEmpty()) {
            // Claim the undo on the UI thread, before the timer can start the deletion.
            undoJob?.cancel()
            saved["hiddenBlocks"] = arrayListOf<String>()
            undo.value = null
        } else {
            perform {
                if (undo.value !== action) return@perform
                guides.deleteBlocks(action.imported)
                recent.value = emptySet()
                undoJob?.cancel()
                undo.value = null
            }
        }
    }

    private fun showUndo(label: String, imported: List<String> = emptyList(), remaining: Long = DeletionUndoTiming.TOTAL_MS) {
        undoJob?.cancel()
        val action = ConstructorUndo(label, imported, SystemClock.elapsedRealtime() + remaining)
        undo.value = action
        undoJob = viewModelScope.launch {
            delay(remaining)
            runSafely {
                writes.withLock {
                    if (undo.value !== action) return@withLock
                    if (hidden.value.isNotEmpty()) commitDeletion()
                    else undo.value = null
                }
            }
        }
    }

    internal fun importGallery(at: Insertion, photos: List<Uri>) {
        if (photos.isEmpty()) return
        perform {
            commitDeletion()
            val ordered = if (supportsOrderedSelection()) photos else withContext(Dispatchers.IO) {
                photos.map { uri -> uri to captureTime(uri) }
                    .sortedBy { it.second ?: Long.MAX_VALUE }
                    .map { it.first }
            }
            val result = guides.importPhotoSteps(id, at.position(), ordered.map { uri ->
                PhotoStepSource { context.contentResolver.openInputStream(uri) ?: throw IOException("Photo unavailable") }
            })
            showImport(result)
        }
    }

    private fun supportsOrderedSelection(): Boolean =
        Build.VERSION.SDK_INT >= 35 ||
            (Build.VERSION.SDK_INT >= 30 && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R) >= 12)

    private fun captureTime(uri: Uri): Long? {
        val resolver = context.contentResolver
        val date = runCatching {
            resolver.query(uri, arrayOf(MediaStore.Images.ImageColumns.DATE_TAKEN), null, null, null)?.use {
                if (it.moveToFirst() && !it.isNull(0)) it.getLong(0).takeIf { time -> time > 0 } else null
            }
        }.getOrNull()
        return date ?: runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val value = ExifInterface(stream).getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: return@use null
                LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss"))
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }.getOrNull()
    }

    internal fun acceptCapture(ids: List<String>, failed: Int) = perform {
        commitDeletion()
        showImport(PhotoStepImport(ids, failed))
    }

    private fun showImport(result: PhotoStepImport) {
        val count = result.ids.size
        if (count > 0) {
            val label = if (count == 1) "Добавлен 1 шаг" else "Добавлено ${sectionStepCount(count)}"
            showUndo(label, result.ids, remaining = 4_000L)
            highlightJob?.cancel()
            recent.value = result.ids.toSet()
            highlightJob = viewModelScope.launch {
                delay(2400)
                recent.value = emptySet()
            }
        }
        if (result.failed > 0) error.value = "Не удалось добавить фото: ${result.failed}."
    }
}
