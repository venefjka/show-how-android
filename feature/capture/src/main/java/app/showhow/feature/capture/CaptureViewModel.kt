package app.showhow.feature.capture

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.repo.GuideRepository
import app.showhow.data.repo.InsertAt
import app.showhow.data.repo.PhotoStepImport
import app.showhow.data.repo.PhotoStepSource
import app.showhow.model.Block
import app.showhow.model.GuideRules
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class CapturePhoto(val id: String, val path: String, val existing: Boolean)

internal data class CaptureState(
    val photos: List<CapturePhoto> = emptyList(),
    val ready: Boolean = false,
    val changed: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val series: Boolean = false,
) {
    val remaining get() = if (series) Int.MAX_VALUE else GuideRules.MAX_PHOTOS_PER_STEP - photos.size
}

@HiltViewModel
class CaptureViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val guides: GuideRepository,
    @param:ApplicationContext context: Context,
) : ViewModel() {
    private val guideId: String = checkNotNull(saved["guideId"])
    private val stepId: String? = saved["stepId"]
    private val sessionId = saved.get<String>("captureSession") ?: UUID.randomUUID().toString().also {
        saved["captureSession"] = it
    }
    private val directory = File(context.cacheDir, "capture/$sessionId")
    private val existing = MutableStateFlow<List<CapturePhoto>?>(null)
    private val captured = saved.getStateFlow("captured", arrayListOf<String>())
    private val removed = saved.getStateFlow("removed", arrayListOf<String>())
    private val busy = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)

    internal val state = combine(existing, captured, removed, busy, error) { originals, shots, deleted, working, notice ->
        CaptureState(
            photos = originals.orEmpty().filterNot { it.id in deleted } + shots.map {
                CapturePhoto(it, File(directory, it).path, existing = false)
            },
            ready = originals != null,
            changed = shots.isNotEmpty() || deleted.isNotEmpty(),
            busy = working,
            error = notice,
            series = stepId == null,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, CaptureState())

    init {
        viewModelScope.launch {
            val guide = guides.observeGuide(guideId).first()
            if (stepId == null && guide != null) {
                val available = withContext(Dispatchers.IO) { captured.value.filter { File(directory, it).isFile } }
                if (available.size < captured.value.size) error.value = "Часть снимков недоступна."
                saved["captured"] = ArrayList(available)
                existing.value = emptyList()
                return@launch
            }
            val step = guide?.blocks?.filterIsInstance<Block.Step>()?.firstOrNull { it.id == stepId }
            if (step == null) {
                error.value = "Этот шаг больше недоступен."
                return@launch
            }
            val originalIds = step.photos.map { it.id }
            val baseline = saved.get<ArrayList<String>>("originalPhotoIds")
            if (baseline != null && baseline != originalIds) {
                error.value = "Фотографии шага изменились. Откройте съёмку снова."
                return@launch
            }
            saved["originalPhotoIds"] = ArrayList(originalIds)
            val available = withContext(Dispatchers.IO) { captured.value.filter { File(directory, it).isFile } }
            if (available.size < captured.value.size) {
                saved["captured"] = ArrayList(available)
                error.value = "Часть снимков недоступна. Их можно снять заново."
            }
            existing.value = step.photos.map { CapturePhoto(it.id, it.imagePath, existing = true) }
        }
    }

    internal fun capture(takePicture: (File, (Boolean) -> Unit) -> Unit) {
        val originals = existing.value ?: return
        val count = originals.size - removed.value.size + captured.value.size
        if (busy.value || (stepId != null && count >= GuideRules.MAX_PHOTOS_PER_STEP)) return
        busy.value = true
        error.value = null
        viewModelScope.launch {
            val file = File(directory, "${UUID.randomUUID()}.jpg")
            try {
                withContext(Dispatchers.IO) {
                    if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create capture directory")
                }
                val result = CompletableDeferred<Boolean>()
                takePicture(file) { result.complete(it) }
                if (!result.await()) throw IOException("Capture failed")
                saved["captured"] = ArrayList(captured.value + file.name)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                withContext(Dispatchers.IO) { file.delete() }
                error.value = "Не удалось сделать снимок. Повторите съёмку."
            } finally {
                busy.value = false
            }
        }
    }

    internal fun remove(photo: CapturePhoto) {
        if (busy.value) return
        if (photo.existing) {
            if (photo.id !in removed.value) saved["removed"] = ArrayList(removed.value + photo.id)
        } else {
            saved["captured"] = ArrayList(captured.value - photo.id)
        }
    }

    internal fun confirm(onApplied: (addedPhotos: Boolean) -> Unit, onSeriesApplied: (PhotoStepImport) -> Unit) {
        val originals = existing.value ?: return
        if (busy.value || (captured.value.isEmpty() && removed.value.isEmpty())) return
        busy.value = true
        error.value = null
        viewModelScope.launch {
            try {
                if (stepId == null) {
                    val anchor = saved.get<String>("anchorId")
                    val at = when {
                        anchor == null -> InsertAt.End
                        saved.get<Boolean>("before") == true -> InsertAt.Before(anchor)
                        else -> InsertAt.After(anchor)
                    }
                    val result = guides.importPhotoSteps(guideId, at, captured.value.map { name ->
                        PhotoStepSource(stepId = name.removeSuffix(".jpg")) { File(directory, name).inputStream() }
                    })
                    if (result.ids.isEmpty()) {
                        error.value = "Не удалось создать шаги из снимков. Повторите попытку."
                    } else {
                        deleteDraft()
                        onSeriesApplied(result)
                    }
                    return@launch
                }
                val inserted = guides.applyStepPhotoChanges(
                    stepId, originals.map { it.id }, removed.value.toSet(),
                    captured.value.map { name -> { File(directory, name).inputStream() } },
                )
                deleteDraft()
                onApplied(inserted.isNotEmpty())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error.value = "Не удалось сохранить снимки. Проверьте, хватает ли места, и повторите."
            } finally {
                busy.value = false
            }
        }
    }

    internal fun close(onClose: () -> Unit) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            deleteDraft()
            onClose()
        }
    }

    internal fun dismissError() { error.value = null }

    private suspend fun deleteDraft() {
        withContext(Dispatchers.IO) { directory.deleteRecursively() }
    }
}
