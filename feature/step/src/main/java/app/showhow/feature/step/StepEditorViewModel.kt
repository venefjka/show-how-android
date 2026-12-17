package app.showhow.feature.step

import android.os.SystemClock
import app.showhow.designsystem.component.DeletionUndoTiming

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.showhow.data.repo.GuideRepository
import app.showhow.data.repo.InsertAt
import app.showhow.data.repo.PreferencesRepository
import app.showhow.data.repo.StepFullException
import app.showhow.model.Block
import app.showhow.model.Guide
import app.showhow.model.GuideRules
import app.showhow.model.StepPhoto
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** UI state for the step editor (S06). */
data class StepEditorState(
    val guideTitle: String = "",
    val section: String = "",
    /** 0-based position of this step among the guide's steps. */
    val index: Int = 0,
    val count: Int = 1,
    val stepId: String? = null,
    val title: String = "",
    val description: String = "",
    /** The step's photos, without one whose removal can still be undone. */
    val photos: List<StepPhoto> = emptyList(),
    val selected: Int = 0,
    /** «Фото удалено · Отменить» is in the capsule. */
    val undo: Boolean = false,
    /** The once-per-guide «Нажмите на фото» hint is showing. */
    val hint: Boolean = false,
    /** Photos still being imported. */
    val importing: Int = 0,
    val undoVisibleUntil: Long? = null,
    val undoId: Long? = null,
) {
    val isFirst get() = index == 0
    val isLast get() = index >= count - 1
    val isEmpty get() = GuideRules.isStepEmpty(title, description, photos.size)
    val remaining get() = GuideRules.MAX_PHOTOS_PER_STEP - photos.size - importing
}

/**
 * S06 rules: text is saved as it is typed (debounced), so nothing is lost on leave or process death;
 * a new step that stays empty is discarded when it is left; a guide that stays empty leaves no card.
 * A removed photo stays restorable for 2 s and is deleted for good after that or when the step is left.
 */
@HiltViewModel
class StepEditorViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val guides: GuideRepository,
    private val prefs: PreferencesRepository,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {
    private val guideId: String = requireNotNull(saved["guideId"])
    private val startStep: String? = saved["stepId"]
    private val startNew: Boolean = saved["newStep"] ?: false

    private val current = saved.getStateFlow<String?>(KEY_CURRENT, null)
    private val title = saved.getStateFlow(KEY_TITLE, "")
    private val description = saved.getStateFlow(KEY_DESC, "")
    private val selected = saved.getStateFlow(KEY_SEL, 0)
    /** Steps created in this visit: only these are discarded when left empty. */
    private var fresh: Set<String>
        get() = saved.get<ArrayList<String>>(KEY_FRESH)?.toSet().orEmpty()
        set(v) { saved[KEY_FRESH] = ArrayList(v) }

    private val pending = MutableStateFlow<PendingRemoval?>(null)
    private val hint = MutableStateFlow(false)
    private val importing = MutableStateFlow(0)
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice
    fun dismissNotice() { _notice.value = null }

    private data class PendingRemoval(
        val id: Long,
        val photoId: String,
        val index: Int,
        val visibleUntil: Long,
        val committing: Boolean = false,
    )

    private val guide: StateFlow<Guide?> = guides.observeGuide(guideId).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private data class Local(val current: String?, val title: String, val desc: String, val sel: Int, val pending: PendingRemoval?, val hint: Boolean, val importing: Int)

    val state: StateFlow<StepEditorState> = combine(
        guide,
        combine(current, title, description, selected, pending) { c, t, d, s, p -> Local(c, t, d, s, p, false, 0) },
        hint, importing,
    ) { _, l, h, imp ->
        // A local update can reach combine before the matching guide emission is delivered.
        val g = guide.value
        val steps = g?.blocks?.filterIsInstance<Block.Step>().orEmpty()
        val i = steps.indexOfFirst { it.id == l.current }
        val step = steps.getOrNull(i)
        val photos = step?.photos.orEmpty().filter { it.id != l.pending?.photoId }
        val section = g?.blocks?.let { blocks ->
            val at = blocks.indexOfFirst { it.id == l.current }
            (at downTo 0).firstNotNullOfOrNull { blocks.getOrNull(it) as? Block.Section }?.title
        }.orEmpty()
        StepEditorState(
            guideTitle = g?.title?.trim().orEmpty().ifEmpty { UNTITLED },
            section = section, index = i.coerceAtLeast(0), count = steps.size.coerceAtLeast(1), stepId = step?.id,
            title = l.title, description = l.desc, photos = photos,
            selected = l.sel.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
            undo = l.pending?.committing == false, hint = h, importing = imp,
            undoVisibleUntil = l.pending?.visibleUntil,
            undoId = l.pending?.takeUnless { it.committing }?.id,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StepEditorState())

    /** Serialises writes, so a save, a step switch and an import never interleave. */
    private val writes = Mutex()
    private var saveJob: Job? = null
    private var undoJob: Job? = null
    private var nextRemovalId = 0L
    private var finished = false

    init {
        viewModelScope.launch {
            if (current.value != null) {
                // The process may have stopped before the pending text write ran.
                scheduleSave()
                return@launch
            }
            val g = guide.filterNotNull().first()
            val steps = g.blocks.filterIsInstance<Block.Step>()
            val target = when {
                startStep != null && steps.any { it.id == startStep } -> startStep
                !startNew && steps.isNotEmpty() -> steps.first().id
                else -> failSafe(FAIL_SAVE) {
                    val anchor = saved.get<String>("anchorId")
                    val at = when {
                        anchor == null -> InsertAt.End
                        saved.get<Boolean>("before") == true -> InsertAt.Before(anchor)
                        else -> InsertAt.After(anchor)
                    }
                    guides.addStep(guideId, at)
                }?.also { fresh = fresh + it }
            } ?: return@launch
            open(target)
        }
    }

    /* ---------------- text ---------------- */

    fun onTitle(v: String) { saved[KEY_TITLE] = v; scheduleSave() }
    fun onDescription(v: String) { saved[KEY_DESC] = v; scheduleSave() }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SAVE_DELAY_MS)
            writes.withLock {
                saveJob = null
                flushText()
            }
        }
    }

    /** Writes the typed text of the current step; call under [writes]. */
    private suspend fun flushText(): Boolean {
        val id = current.value ?: return true
        return failSafe(FAIL_SAVE) { guides.updateBlockText(id, title.value, description.value) } != null
    }

    /* ---------------- steps ---------------- */

    /** Previous (-1) or next (+1) existing step. */
    fun go(from: String?, delta: Int) = viewModelScope.launch {
        writes.withLock {
            if (finished || from == null || from != current.value) return@withLock
            val steps = stepIds()
            val i = steps.indexOf(from)
            if (i < 0) return@withLock
            val target = steps.getOrNull(i + delta) ?: return@withLock
            if (!leaveCurrent()) return@withLock
            open(target)
        }
    }

    /** «Новый шаг» on the last step: unavailable while the current one is empty. */
    fun newStep() = viewModelScope.launch {
        writes.withLock {
            if (state.value.isEmpty) return@withLock
            val cur = current.value ?: return@withLock
            if (!leaveCurrent()) return@withLock
            val id = failSafe(FAIL_SAVE) { guides.addStep(guideId, InsertAt.After(cur)) } ?: return@withLock
            fresh = fresh + id
            open(id)
        }
    }

    /** Drop empty new steps. Keep the guide itself when opening its constructor. */
    fun leave(keepGuide: Boolean = false, then: (guideRemoved: Boolean) -> Unit) = viewModelScope.launch {
        finish(keepGuide)?.let(then)
    }

    private suspend fun finish(keepGuide: Boolean = false): Boolean? = withContext(NonCancellable) {
        writes.withLock {
            if (finished || !leaveCurrent(leavingEditor = true)) return@withLock null
            finished = true
            fresh.forEach { runCatching { guides.discardStepIfEmpty(it) } }
            !keepGuide && saved.get<Boolean>("fromConstructor") != true &&
                runCatching { guides.discardGuideIfEmpty(guideId) }.getOrDefault(false)
        }
    }

    override fun onCleared() {
        // Left without «Все шаги» or Back (e.g. the task was removed): keep the same rules.
        if (!finished) CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { finish() }
    }

    private suspend fun leaveCurrent(leavingEditor: Boolean = false): Boolean {
        saveJob?.cancel()
        saveJob = null
        if (!flushText()) return false
        commitRemoval(leavingEditor = leavingEditor)
        val cur = current.value ?: return true
        if (cur in fresh && failSafe(FAIL_SAVE) { guides.discardStepIfEmpty(cur) } == true) fresh = fresh - cur
        return true
    }

    private suspend fun open(stepId: String) {
        val step = guide.value?.blocks?.firstOrNull { it.id == stepId } as? Block.Step
            ?: guides.observeGuide(guideId).filterNotNull().first().blocks.firstOrNull { it.id == stepId } as? Block.Step
        saved[KEY_TITLE] = step?.title.orEmpty()
        saved[KEY_DESC] = step?.description.orEmpty()
        saved[KEY_SEL] = 0
        hint.value = false
        saved[KEY_CURRENT] = stepId
    }

    private suspend fun stepIds(): List<String> =
        (guide.value ?: guides.observeGuide(guideId).filterNotNull().first()).blocks.filterIsInstance<Block.Step>().map { it.id }

    /* ---------------- photos ---------------- */

    fun select(index: Int) { saved[KEY_SEL] = index }

    fun openCamera(stepId: String?, onOpen: (String) -> Unit) = viewModelScope.launch {
        writes.withLock {
            if (finished || importing.value > 0 || stepId == null || stepId != current.value) return@withLock
            if (!flushText()) return@withLock
            commitRemoval()
            onOpen(stepId)
        }
    }

    fun onCameraPhotosAdded() = viewModelScope.launch {
        val stepId = current.value ?: return@launch
        val step = guides.observeGuide(guideId).first()?.blocks?.firstOrNull { it.id == stepId } as? Block.Step
        if (step != null && step.photos.isNotEmpty()) {
            saved[KEY_SEL] = step.photos.lastIndex
            showFirstPhotoHint()
        }
    }

    /** Gallery or camera result: added in order, as many as fit; failures are counted and reported. */
    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return // picker cancelled: nothing changes
        viewModelScope.launch {
            importing.value += uris.size
            writes.withLock {
                commitRemoval()
                val stepId = current.value ?: return@withLock
                var lastAddedId: String? = null
                var failed = 0
                for (uri in uris) {
                    try {
                        lastAddedId = withContext(Dispatchers.IO) {
                            guides.addPhoto(stepId) { context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri") }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: StepFullException) {
                        break
                    } catch (e: Exception) {
                        Log.w(TAG, "Photo import failed", e)
                        failed++
                    } finally {
                        importing.value -= 1
                    }
                }
                importing.value = 0
                if (lastAddedId != null) {
                    // The cached guide can still contain only the photos from before this import.
                    val snapshot = guides.observeGuide(guideId).first()
                    val step = snapshot?.blocks?.filterIsInstance<Block.Step>()?.firstOrNull { it.id == stepId }
                    val index = step?.photos?.indexOfFirst { it.id == lastAddedId } ?: -1
                    if (index >= 0) {
                        saved[KEY_SEL] = index
                        showFirstPhotoHint()
                    }
                }
                if (failed > 0) _notice.value = failText(failed)
            }
        }
    }

    private suspend fun showFirstPhotoHint() {
        if (prefs.photoHintShown(guideId).first()) return
        prefs.setPhotoHintShown(guideId)
        viewModelScope.launch {
            hint.value = true
            delay(HINT_MS)
            hint.value = false
        }
    }

    /** The trash on the large photo: hidden at once, deleted for good after the Undo time. */
    fun removeSelected() = viewModelScope.launch {
        val s = state.value
        val photo = s.photos.getOrNull(s.selected) ?: return@launch
        writes.withLock {
            commitRemoval()
            val removal = PendingRemoval(++nextRemovalId, photo.id, s.selected, SystemClock.elapsedRealtime() + UNDO_MS)
            pending.value = removal
            saved[KEY_SEL] = (s.selected - 1).coerceAtLeast(0).takeIf { s.selected >= s.photos.size - 1 } ?: s.selected
            undoJob = viewModelScope.launch {
                delay(UNDO_MS)
                writes.withLock commitCurrent@{
                    if (pending.value !== removal) return@commitCurrent
                    undoJob = null // Do not cancel the timer coroutine from its own commit.
                    commitRemoval()
                }
            }
        }
    }

    fun undoRemoval(removalId: Long) {
        val p = pending.value?.takeIf { it.id == removalId && !it.committing } ?: return
        undoJob?.cancel()
        undoJob = null
        pending.value = null
        saved[KEY_SEL] = p.index
    }

    private suspend fun commitRemoval(leavingEditor: Boolean = false) {
        val p = pending.value ?: return
        undoJob?.cancel(); undoJob = null
        pending.value = p.copy(committing = true)
        if (failSafe(FAIL_REMOVE) { guides.removePhoto(p.photoId) } != null) {
            if (leavingEditor) return
            // Room can finish the write before the editor receives the updated photo list.
            guide.first { snapshot ->
                snapshot?.blocks?.filterIsInstance<Block.Step>()?.none { step ->
                    step.photos.any { it.id == p.photoId }
                } ?: true
            }
        }
        pending.value = null
    }

    /** Drag in the strip or the accessibility move actions. */
    fun movePhoto(from: Int, to: Int) {
        val photos = state.value.photos
        val photo = photos.getOrNull(from) ?: return
        if (from == to) return
        val selId = photos.getOrNull(state.value.selected)?.id
        viewModelScope.launch {
            writes.withLock {
                commitRemoval()
                failSafe(FAIL_SAVE) { guides.movePhoto(photo.id, to) } ?: return@withLock
                val moved = photos.toMutableList().apply { add(to.coerceIn(0, size - 1), removeAt(from)) }
                saved[KEY_SEL] = moved.indexOfFirst { it.id == selId }.coerceAtLeast(0)
            }
        }
    }

    private suspend fun <T> failSafe(failText: String, block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, failText, e)
        _notice.value = failText
        null
    }

    companion object {
        private const val TAG = "StepEditor"
        const val UNTITLED = "Без названия"
        const val SAVE_DELAY_MS = 400L
        const val UNDO_MS = DeletionUndoTiming.TOTAL_MS
        const val HINT_MS = 3_000L
        // Working copy, not in the sources yet (same pattern as the library notices).
        private const val SPACE = "Проверьте, хватает ли места на телефоне."
        const val FAIL_SAVE = "Не удалось сохранить шаг. $SPACE"
        const val FAIL_REMOVE = "Не удалось удалить фото. Попробуйте ещё раз."
        fun failText(n: Int) = if (n == 1) "Не удалось добавить фото. Возможно, файл повреждён — выберите другой."
            else "Не удалось добавить $n фото. Возможно, файлы повреждены — выберите другие."
        private const val KEY_CURRENT = "current"
        private const val KEY_TITLE = "title"
        private const val KEY_DESC = "desc"
        private const val KEY_SEL = "sel"
        private const val KEY_FRESH = "fresh"
    }
}
